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
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsFailedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationProgress
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.ImageSerializer
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import com.eblan.launcher.domain.usecase.util.isValidPathSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * Generates AI-redesigned launcher icons from cached original app PNGs and saves normalized
 * 256x256 PNG outputs under [FileManager.AI_ICONS_DIR].
 */
class GenerateAiIconsUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val applicationInfoGridItemRepository: ApplicationInfoGridItemRepository,
    private val aiIconsRepository: AiIconsRepository,
    private val fileManager: FileManager,
    private val imageSerializer: ImageSerializer,
    private val iconKeyGenerator: IconKeyGenerator,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        overwriteExisting: Boolean,
        saveMetadata: Boolean,
        previewSessionId: String?,
        excludedComponentNames: Set<String>,
        skipPublishedExisting: Boolean,
        priorPreviewItems: List<AiIconsPreviewItem>,
        onProgress: (AiIconsGenerationProgress) -> Unit,
    ): AiIconsGenerationResult {
        require(isValidPathSegment(name)) { "name must be a valid path segment" }
        require(stylePrompt.isNotBlank()) { "stylePrompt must not be blank" }
        require(stylePrompt == stylePrompt.trim()) { "stylePrompt must already be sanitized" }
        require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
        require(baseUrl == baseUrl.trim()) { "baseUrl must already be sanitized" }
        require(model.isNotBlank()) { "model must not be blank" }
        require(model == model.trim()) { "model must already be sanitized" }
        require(apiKey == apiKey.trim()) { "apiKey must already be sanitized" }
        if (previewSessionId != null) {
            require(isValidPathSegment(previewSessionId)) {
                "previewSessionId must be a valid path segment"
            }
        }

        return withContext(ioDispatcher) {
            val existingSavedAiIcons = aiIconsRepository.getAiIcons()
                .firstOrNull { currentAiIcons ->
                    currentAiIcons.name.equals(name, ignoreCase = true)
                }
            if (skipPublishedExisting) {
                if (existingSavedAiIcons == null) {
                    return@withContext AiIconsGenerationResult.Error(
                        "AI icons set \"$name\" was not found.",
                    )
                }
            } else if (existingSavedAiIcons != null) {
                return@withContext AiIconsGenerationResult.Error(
                    "An AI icons set named \"$name\" already exists.",
                )
            }

            val resolvedName = existingSavedAiIcons?.name ?: name

            val eblanApplicationInfoSourceIcons = resolveEblanApplicationInfoSourceIcons(
                aiIconsScope = aiIconsScope,
                excludedComponentNames = excludedComponentNames,
            )
            if (eblanApplicationInfoSourceIcons.isEmpty()) {
                return@withContext AiIconsGenerationResult.Error(
                    "No eligible apps with cached icons were found for the selected scope.",
                )
            }

            val publishedAiIconsDirectory = File(
                fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
                resolvedName,
            )

            val publishedSkippedCount: Int
            val targetSourceIcons = if (skipPublishedExisting && !overwriteExisting) {
                val (existingPublished, missing) =
                    eblanApplicationInfoSourceIcons.partition { currentSourceIcon ->
                        val publishedFile = File(
                            publishedAiIconsDirectory,
                            iconKeyGenerator.getHashedName(currentSourceIcon.componentName),
                        )
                        publishedFile.isFile && publishedFile.length() > 0L
                    }
                publishedSkippedCount = existingPublished.size
                missing
            } else {
                publishedSkippedCount = 0
                eblanApplicationInfoSourceIcons
            }

            if (targetSourceIcons.isEmpty()) {
                return@withContext AiIconsGenerationResult.Completed(
                    name = resolvedName,
                    generatedItems = emptyList(),
                    previewItems = emptyList(),
                    skippedCount = publishedSkippedCount,
                    failedItems = emptyList(),
                )
            }

            val usePreviewDirectory = previewSessionId != null || !saveMetadata
            val aiIconsDirectory = if (usePreviewDirectory) {
                val resolvedPreviewSessionId = previewSessionId ?: UUID.randomUUID().toString()

                File(
                    fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
                    resolvedPreviewSessionId,
                )
            } else {
                publishedAiIconsDirectory
            }
            if (!ensureUsableDirectory(aiIconsDirectory)) {
                return@withContext AiIconsGenerationResult.Error(
                    "Failed to prepare AI icons output directory.",
                )
            }

            val aiIconsGeneratedItems = mutableListOf<AiIconsGeneratedItem>()
            val aiIconsFailedItems = mutableListOf<AiIconsFailedItem>()
            var skippedCount = publishedSkippedCount

            targetSourceIcons.forEachIndexed { index, currentEblanApplicationInfoSourceIcon ->
                currentCoroutineContext().ensureActive()

                onProgress(
                    AiIconsGenerationProgress(
                        completed = index,
                        total = targetSourceIcons.size,
                        currentAppLabel = currentEblanApplicationInfoSourceIcon.label,
                        generatedItems = aiIconsGeneratedItems.toList(),
                        aiIconsPreviewItems = toAiIconsPreviewItems(generatedItems = aiIconsGeneratedItems.toList(), priorPreviewItems = priorPreviewItems),
                        failedItems = aiIconsFailedItems.toList(),
                    ),
                )

                val hashedName = iconKeyGenerator.getHashedName(
                    currentEblanApplicationInfoSourceIcon.componentName,
                )
                val existingAiIconFile = File(aiIconsDirectory, hashedName)

                val reusedFilePath = if (
                    !overwriteExisting &&
                    existingAiIconFile.isFile &&
                    existingAiIconFile.length() > 0L
                ) {
                    existingAiIconFile.absolutePath
                } else {
                    null
                }

                if (reusedFilePath != null) {
                    skippedCount++
                    aiIconsGeneratedItems += AiIconsGeneratedItem(
                        componentName = currentEblanApplicationInfoSourceIcon.componentName,
                        label = currentEblanApplicationInfoSourceIcon.label,
                        filePath = reusedFilePath,
                    )
                } else {
                    val sourceIconByteArray = readFileBytesSafely(
                        currentEblanApplicationInfoSourceIcon.sourceIconFile,
                    )
                    if (sourceIconByteArray == null || sourceIconByteArray.isEmpty()) {
                        aiIconsFailedItems += AiIconsFailedItem(
                            componentName = currentEblanApplicationInfoSourceIcon.componentName,
                            label = currentEblanApplicationInfoSourceIcon.label,
                            message = "Failed to read cached source icon.",
                        )
                    } else {
                        when (
                            val aiIconNetworkResult = aiIconsRepository.generateIcon(
                                baseUrl = baseUrl,
                                model = model,
                                apiKey = apiKey,
                                apiFormat = apiFormat,
                                stylePrompt = stylePrompt,
                                appLabel = currentEblanApplicationInfoSourceIcon.label,
                                sourceIconBytes = sourceIconByteArray,
                            )
                        ) {
                            is AiIconNetworkResult.Failure -> {
                                aiIconsFailedItems += AiIconsFailedItem(
                                    componentName = currentEblanApplicationInfoSourceIcon.componentName,
                                    label = currentEblanApplicationInfoSourceIcon.label,
                                    message = aiIconNetworkResult.message,
                                )
                            }

                            is AiIconNetworkResult.Success -> {
                                val normalizedIconByteArray = imageSerializer.createNormalizedIconByteArray(
                                    byteArray = aiIconNetworkResult.imageBytes,
                                    sizePx = ImageSerializer.DEFAULT_ICON_SIZE_PX,
                                )

                                if (normalizedIconByteArray == null) {
                                    aiIconsFailedItems += AiIconsFailedItem(
                                        componentName = currentEblanApplicationInfoSourceIcon.componentName,
                                        label = currentEblanApplicationInfoSourceIcon.label,
                                        message = "AI returned an invalid or empty image.",
                                    )
                                } else {
                                    val savedFilePath = fileManager.updateAndGetFilePath(
                                        directory = aiIconsDirectory,
                                        name = hashedName,
                                        byteArray = normalizedIconByteArray,
                                    )

                                    if (savedFilePath == null) {
                                        aiIconsFailedItems += AiIconsFailedItem(
                                            componentName = currentEblanApplicationInfoSourceIcon.componentName,
                                            label = currentEblanApplicationInfoSourceIcon.label,
                                            message = "Failed to save generated icon.",
                                        )
                                    } else {
                                        aiIconsGeneratedItems += AiIconsGeneratedItem(
                                            componentName = currentEblanApplicationInfoSourceIcon.componentName,
                                            label = currentEblanApplicationInfoSourceIcon.label,
                                            filePath = savedFilePath,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                onProgress(
                    AiIconsGenerationProgress(
                        completed = index + 1,
                        total = targetSourceIcons.size,
                        currentAppLabel = currentEblanApplicationInfoSourceIcon.label,
                        generatedItems = aiIconsGeneratedItems.toList(),
                        aiIconsPreviewItems = toAiIconsPreviewItems(generatedItems = aiIconsGeneratedItems.toList(), priorPreviewItems = priorPreviewItems),
                        failedItems = aiIconsFailedItems.toList(),
                    ),
                )
            }

            if (saveMetadata && !usePreviewDirectory && aiIconsGeneratedItems.isNotEmpty()) {
                val existingAiIcons = aiIconsRepository.getAiIconsByName(resolvedName)
                val previewIcon = existingAiIcons?.previewIcon
                    ?.takeIf { currentPreviewIcon -> File(currentPreviewIcon).isFile }
                    ?: aiIconsGeneratedItems.first().filePath

                aiIconsRepository.upsertAiIcons(
                    AiIcons(
                        name = resolvedName,
                        stylePrompt = stylePrompt,
                        previewIcon = previewIcon,
                        createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                    ),
                )
            }

            AiIconsGenerationResult.Completed(
                name = resolvedName,
                generatedItems = aiIconsGeneratedItems,
                previewItems = toAiIconsPreviewItems(
                    generatedItems = aiIconsGeneratedItems.toList(),
                    priorPreviewItems = priorPreviewItems,
                ),
                skippedCount = skippedCount,
                failedItems = aiIconsFailedItems,
            )
        }
    }

    private suspend fun resolveEblanApplicationInfoSourceIcons(
        aiIconsScope: AiIconsScope,
        excludedComponentNames: Set<String>,
    ): List<EblanApplicationInfoSourceIcon> {
        val iconsDirectory = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        val includeHidden = aiIconsScope is AiIconsScope.Selected

        val eligibleEblanApplicationInfoSourceIcons = eblanApplicationInfoRepository
            .getEblanApplicationInfos()
            .filter { currentEblanApplicationInfo ->
                (includeHidden || !currentEblanApplicationInfo.isHidden) &&
                    currentEblanApplicationInfo.componentName !in excludedComponentNames
            }
            .sortedWith(
                compareBy<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.serialNumber != PERSONAL_USER_SERIAL_NUMBER
                }.thenBy(String.CASE_INSENSITIVE_ORDER) { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
                },
            )
            .mapNotNull { currentEblanApplicationInfo ->
                val sourceIconFile = resolveSourceIconFile(
                    iconsDirectory = iconsDirectory,
                    eblanApplicationInfo = currentEblanApplicationInfo,
                ) ?: return@mapNotNull null

                EblanApplicationInfoSourceIcon(
                    serialNumber = currentEblanApplicationInfo.serialNumber,
                    componentName = currentEblanApplicationInfo.componentName,
                    label = currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label,
                    sourceIconFile = sourceIconFile,
                )
            }

        return when (aiIconsScope) {
            AiIconsScope.AllApps -> {
                eligibleEblanApplicationInfoSourceIcons.distinctBy { currentEblanApplicationInfoSourceIcon ->
                    currentEblanApplicationInfoSourceIcon.componentName
                }
            }

            AiIconsScope.HomeScreen -> {
                val homeScreenActivityKeys = applicationInfoGridItemRepository
                    .getApplicationInfoGridItems()
                    .mapTo(hashSetOf()) { currentApplicationInfoGridItem ->
                        currentApplicationInfoGridItem.serialNumber to
                            currentApplicationInfoGridItem.componentName
                    }

                eligibleEblanApplicationInfoSourceIcons
                    .filter { currentEblanApplicationInfoSourceIcon ->
                        (
                            currentEblanApplicationInfoSourceIcon.serialNumber to
                                currentEblanApplicationInfoSourceIcon.componentName
                            ) in homeScreenActivityKeys
                    }
                    .distinctBy { currentEblanApplicationInfoSourceIcon ->
                        currentEblanApplicationInfoSourceIcon.componentName
                    }
            }

            is AiIconsScope.Sample -> {
                val sampleCount = aiIconsScope.count.coerceAtLeast(1)
                val homeScreenActivityKeys = applicationInfoGridItemRepository
                    .getApplicationInfoGridItems()
                    .mapTo(hashSetOf()) { currentApplicationInfoGridItem ->
                        currentApplicationInfoGridItem.serialNumber to
                            currentApplicationInfoGridItem.componentName
                    }

                val (homeScreenSourceIcons, otherSourceIcons) =
                    eligibleEblanApplicationInfoSourceIcons.partition { currentEblanApplicationInfoSourceIcon ->
                        (
                            currentEblanApplicationInfoSourceIcon.serialNumber to
                                currentEblanApplicationInfoSourceIcon.componentName
                            ) in homeScreenActivityKeys
                    }

                (homeScreenSourceIcons + otherSourceIcons)
                    .distinctBy { currentEblanApplicationInfoSourceIcon ->
                        currentEblanApplicationInfoSourceIcon.componentName
                    }
                    .take(sampleCount)
            }

            is AiIconsScope.Selected -> {
                eligibleEblanApplicationInfoSourceIcons
                    .filter { currentEblanApplicationInfoSourceIcon ->
                        currentEblanApplicationInfoSourceIcon.componentName in aiIconsScope.componentNames
                    }
                    .distinctBy { currentEblanApplicationInfoSourceIcon ->
                        currentEblanApplicationInfoSourceIcon.componentName
                    }
            }
        }
    }

    private suspend fun resolveSourceIconFile(
        iconsDirectory: File,
        eblanApplicationInfo: EblanApplicationInfo,
    ): File? {
        val originalIconFile = File(
            iconsDirectory,
            iconKeyGenerator.getActivityIconKey(
                serialNumber = eblanApplicationInfo.serialNumber,
                componentName = eblanApplicationInfo.componentName,
            ),
        )
        if (originalIconFile.isFile && originalIconFile.length() > 0L) {
            return originalIconFile
        }

        val fallbackIconPath = eblanApplicationInfo.icon?.takeIf(String::isNotBlank) ?: return null
        return File(fallbackIconPath).takeIf { currentFile ->
            currentFile.isFile && currentFile.length() > 0L
        }
    }

    private fun toAiIconsPreviewItems(generatedItems: List<AiIconsGeneratedItem>, priorPreviewItems: List<AiIconsPreviewItem>): List<AiIconsPreviewItem> {
        val priorItemsByComponentName = priorPreviewItems.associateBy {
            it.aiIconsGeneratedItem.componentName
        }
        return generatedItems.map { generatedItem ->
            val priorItem = priorItemsByComponentName[generatedItem.componentName]
            val revision = when {
                priorItem == null -> 0

                priorItem.aiIconsGeneratedItem.filePath == generatedItem.filePath ->
                    priorItem.revision

                else -> priorItem.revision + 1
            }
            AiIconsPreviewItem(
                aiIconsGeneratedItem = generatedItem,
                revision = revision,
            )
        }
    }

    private data class EblanApplicationInfoSourceIcon(
        val serialNumber: Long,
        val componentName: String,
        val label: String,
        val sourceIconFile: File,
    )
}
