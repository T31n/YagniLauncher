/*
 *
 *   Copyright 2023 Einstein Blanco
 *
 *   Licensed under the GNU General Public License v3.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       https://www.gnu.org/licenses/gpl-3.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */
package com.eblan.launcher.domain.usecase.aiicons

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.usecase.util.isValidPathSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

/**
 * Publishes staged preview icons from a preview session into the published AI icons directory,
 * preserving previously saved icons, saves Room metadata pointing to the published icon files,
 * cleans up the preview folder, and returns whether publishing succeeded.
 */
class PublishAiIconsPreviewUseCase @Inject constructor(
    private val aiIconsRepository: AiIconsRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        name: String,
        stylePrompt: String,
        previewSessionId: String,
        previewItems: List<AiIconsPreviewItem>,
        allowExisting: Boolean,
    ): Boolean {
        require(isValidPathSegment(name)) { "name must be a valid path segment" }
        require(stylePrompt.isNotBlank()) { "stylePrompt must not be blank" }
        require(stylePrompt == stylePrompt.trim()) { "stylePrompt must already be sanitized" }
        require(isValidPathSegment(previewSessionId)) {
            "previewSessionId must be a valid path segment"
        }
        require(previewItems.isNotEmpty()) { "previewItems must not be empty" }

        return withContext(ioDispatcher) {
            val existingAiIcons = aiIconsRepository.getAiIcons()
                .firstOrNull { currentAiIcons ->
                    currentAiIcons.name.equals(name, ignoreCase = true)
                }
            if (allowExisting) {
                if (existingAiIcons == null) {
                    return@withContext false
                }
            } else if (existingAiIcons != null) {
                return@withContext false
            }

            val resolvedName = existingAiIcons?.name ?: name
            val previewDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
                previewSessionId,
            )
            val publishedDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
                resolvedName,
            )
            val publishedParentDirectory = publishedDirectory.parentFile ?: return@withContext false
            if (!ensureUsableDirectory(publishedParentDirectory)) {
                return@withContext false
            }

            val stagedEntries = mutableListOf<Pair<String, ByteArray>>()
            val targetHashedNames = LinkedHashSet<String>()
            for ((aiIconsGeneratedItem, _) in previewItems) {
                val hashedName = iconKeyGenerator.getHashedName(
                    aiIconsGeneratedItem.componentName,
                )
                val stagedFile = File(previewDirectory, hashedName)
                val stagedByteArray = readFileBytesSafely(stagedFile)?.takeIf(ByteArray::isNotEmpty)
                    ?: return@withContext false
                if (targetHashedNames.add(hashedName)) {
                    stagedEntries += hashedName to stagedByteArray
                }
            }

            val stagingDirectory = File(
                publishedParentDirectory,
                "$resolvedName.staging-${UUID.randomUUID()}",
            )
            if (!writeStagingDirectory(publishedDirectory, stagingDirectory, stagedEntries)) {
                return@withContext false
            }
            if (!replaceDirectoryWithStaging(publishedDirectory, stagingDirectory)) {
                stagingDirectory.deleteRecursively()
                return@withContext false
            }

            val publishedFilePathsByHashedName = stagedEntries.associate { (hashedName, _) ->
                hashedName to File(publishedDirectory, hashedName).absolutePath
            }

            val resolvedPreviewIcon = existingAiIcons?.previewIcon
                ?.takeIf { currentPreviewIcon -> File(currentPreviewIcon).isFile }
                ?: publishedFilePathsByHashedName.values.firstOrNull()
                ?: return@withContext false

            aiIconsRepository.upsertAiIcons(
                AiIcons(
                    name = resolvedName,
                    stylePrompt = stylePrompt,
                    previewIcon = resolvedPreviewIcon,
                    createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                ),
            )

            fileManager.deleteDirectory(previewDirectory)
            true
        }
    }

    /** Copies the existing published icons and the staged icons into [stagingDirectory], without touching [publishedDirectory]. */
    private fun writeStagingDirectory(
        publishedDirectory: File,
        stagingDirectory: File,
        stagedEntries: List<Pair<String, ByteArray>>,
    ): Boolean = stagingDirectory.mkdirs() && try {
        if (publishedDirectory.isDirectory) {
            publishedDirectory.listFiles()
                ?.filter(File::isFile)
                ?.forEach { currentExistingFile ->
                    currentExistingFile.copyTo(File(stagingDirectory, currentExistingFile.name))
                }
        }
        stagedEntries.forEach { (hashedName, stagedByteArray) ->
            File(stagingDirectory, hashedName).writeBytes(stagedByteArray)
        }
        true
    } catch (_: IOException) {
        stagingDirectory.deleteRecursively()
        false
    }

    /** Swaps [stagingDirectory] into place as [targetDirectory], restoring the previous directory if the swap fails. */
    private fun replaceDirectoryWithStaging(targetDirectory: File, stagingDirectory: File): Boolean {
        val hadExistingTarget = targetDirectory.exists()
        val backupDirectory = File(
            targetDirectory.parentFile,
            "${targetDirectory.name}.backup-${UUID.randomUUID()}",
        )
        if (hadExistingTarget && !targetDirectory.renameTo(backupDirectory)) return false

        if (stagingDirectory.renameTo(targetDirectory)) {
            if (hadExistingTarget) backupDirectory.deleteRecursively()
            return true
        }

        if (hadExistingTarget) backupDirectory.renameTo(targetDirectory)
        return false
    }
}
