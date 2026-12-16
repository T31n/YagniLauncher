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
import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.usecase.util.isValidPathSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Publishes staged preview icons from a preview session into the published AI icons directory,
 * replacing any prior files not present in the preview, saves Room metadata pointing to the
 * published icon files, and cleans up the preview folder.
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
        generatedItems: List<AiIconsGeneratedItem>,
    ): Boolean {
        require(isValidPathSegment(name)) { "name must be a valid path segment" }
        require(stylePrompt.isNotBlank()) { "stylePrompt must not be blank" }
        require(isValidPathSegment(previewSessionId)) {
            "previewSessionId must be a valid path segment"
        }
        require(generatedItems.isNotEmpty()) { "generatedItems must not be empty" }

        return withContext(ioDispatcher) {
            val previewDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
                previewSessionId,
            )
            val publishedDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
                name,
            )
            if (!ensureUsableDirectory(publishedDirectory)) {
                return@withContext false
            }

            val stagedEntries = mutableListOf<Pair<String, ByteArray>>()
            val targetHashedNames = LinkedHashSet<String>()
            for (currentGeneratedItem in generatedItems) {
                val hashedName = iconKeyGenerator.getHashedName(currentGeneratedItem.componentName)
                val stagedFile = File(previewDirectory, hashedName)
                val stagedByteArray = readFileBytesSafely(stagedFile)?.takeIf(ByteArray::isNotEmpty)
                    ?: return@withContext false
                if (targetHashedNames.add(hashedName)) {
                    stagedEntries += hashedName to stagedByteArray
                }
            }

            var firstPublishedIconPath: String? = null
            for ((hashedName, stagedByteArray) in stagedEntries) {
                val publishedFilePath = fileManager.updateAndGetFilePath(
                    directory = publishedDirectory,
                    name = hashedName,
                    byteArray = stagedByteArray,
                ) ?: return@withContext false

                if (firstPublishedIconPath == null) {
                    firstPublishedIconPath = publishedFilePath
                }
            }

            val resolvedPreviewIcon = firstPublishedIconPath ?: return@withContext false

            publishedDirectory.listFiles().orEmpty().forEach { existingEntry ->
                if (existingEntry.name in targetHashedNames) return@forEach

                val deleted = if (existingEntry.isDirectory) {
                    fileManager.deleteDirectory(existingEntry)
                } else {
                    existingEntry.delete()
                }
                if (!deleted && existingEntry.exists()) {
                    return@withContext false
                }
            }

            val existingAiIcons = aiIconsRepository.getAiIconsByName(name)

            aiIconsRepository.upsertAiIcons(
                AiIcons(
                    name = name,
                    stylePrompt = stylePrompt.trim(),
                    previewIcon = resolvedPreviewIcon,
                    createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                ),
            )

            fileManager.deleteDirectory(previewDirectory)
            true
        }
    }
}
