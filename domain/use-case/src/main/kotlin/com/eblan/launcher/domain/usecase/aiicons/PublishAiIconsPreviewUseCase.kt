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
 * preserving previously saved icons (deleting only icons explicitly removed via
 * `removedComponentNames`), saves Room metadata pointing to the published icon files, cleans up
 * the preview folder, and returns the published items with their updated file paths (or `null` if
 * publishing fails).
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
        removedComponentNames: Set<String> = emptySet(),
        allowExisting: Boolean = false,
    ): List<AiIconsGeneratedItem>? {
        require(isValidPathSegment(name)) { "name must be a valid path segment" }
        require(stylePrompt.isNotBlank()) { "stylePrompt must not be blank" }
        require(stylePrompt == stylePrompt.trim()) { "stylePrompt must already be sanitized" }
        require(isValidPathSegment(previewSessionId)) {
            "previewSessionId must be a valid path segment"
        }
        require(generatedItems.isNotEmpty()) { "generatedItems must not be empty" }

        return withContext(ioDispatcher) {
            val existingAiIcons = aiIconsRepository.getAiIcons()
                .firstOrNull { currentAiIcons ->
                    currentAiIcons.name.equals(name, ignoreCase = true)
                }
            if (allowExisting) {
                if (existingAiIcons == null) {
                    return@withContext null
                }
            } else if (existingAiIcons != null) {
                return@withContext null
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
            if (!ensureUsableDirectory(publishedDirectory)) {
                return@withContext null
            }

            val stagedEntries = mutableListOf<Pair<String, ByteArray>>()
            val targetHashedNames = LinkedHashSet<String>()
            val hashedNameByItem = mutableListOf<Pair<AiIconsGeneratedItem, String>>()
            for (currentGeneratedItem in generatedItems) {
                val hashedName = iconKeyGenerator.getHashedName(currentGeneratedItem.componentName)
                val stagedFile = File(previewDirectory, hashedName)
                val stagedByteArray = readFileBytesSafely(stagedFile)?.takeIf(ByteArray::isNotEmpty)
                    ?: return@withContext null
                hashedNameByItem += currentGeneratedItem to hashedName
                if (targetHashedNames.add(hashedName)) {
                    stagedEntries += hashedName to stagedByteArray
                }
            }

            val removedHashedNames = removedComponentNames
                .map { componentName -> iconKeyGenerator.getHashedName(componentName) }
                .filterNot { hashedName -> hashedName in targetHashedNames }
                .toSet()

            val existingEntries = if (removedHashedNames.isNotEmpty()) {
                publishedDirectory.listFiles() ?: return@withContext null
            } else {
                null
            }

            val publishedFilePathsByHashedName = LinkedHashMap<String, String>(stagedEntries.size)
            for ((hashedName, stagedByteArray) in stagedEntries) {
                val publishedFilePath = fileManager.updateAndGetFilePath(
                    directory = publishedDirectory,
                    name = hashedName,
                    byteArray = stagedByteArray,
                ) ?: return@withContext null

                publishedFilePathsByHashedName[hashedName] = publishedFilePath
            }

            existingEntries?.forEach { existingEntry ->
                if (existingEntry.name !in removedHashedNames) return@forEach

                val deleted = if (existingEntry.isDirectory) {
                    fileManager.deleteDirectory(existingEntry)
                } else {
                    existingEntry.delete()
                }
                if (!deleted && existingEntry.exists()) {
                    return@withContext null
                }
            }

            val resolvedPreviewIcon = existingAiIcons?.previewIcon
                ?.takeIf { currentPreviewIcon -> File(currentPreviewIcon).isFile }
                ?: publishedFilePathsByHashedName.values.firstOrNull()
                ?: return@withContext null

            aiIconsRepository.upsertAiIcons(
                AiIcons(
                    name = resolvedName,
                    stylePrompt = stylePrompt,
                    previewIcon = resolvedPreviewIcon,
                    createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                ),
            )

            fileManager.deleteDirectory(previewDirectory)
            hashedNameByItem.map { (currentGeneratedItem, hashedName) ->
                currentGeneratedItem.copy(
                    filePath = publishedFilePathsByHashedName.getValue(hashedName),
                )
            }
        }
    }
}
