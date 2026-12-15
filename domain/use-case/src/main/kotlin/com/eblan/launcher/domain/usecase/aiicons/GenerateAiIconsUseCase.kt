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
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.ImageSerializer
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.ApplicationInfoGridItemRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Generates AI-redesigned launcher icons from cached original app PNGs and saves normalized
 * 256x256 PNG outputs under [FileManager.AI_ICONS_DIR].
 */
class GenerateAiIconsUseCase @Inject constructor(
    private val userDataRepository: UserDataRepository,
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
        overwriteExisting: Boolean = false,
        saveMetadata: Boolean = true,
        onProgress: (AiIconsGenerationProgress) -> Unit = {},
    ): AiIconsGenerationResult = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        val validationError = validateAiIconsName(trimmedName)
        if (validationError != null) {
            return@withContext AiIconsGenerationResult.Error(validationError)
        }

        val trimmedStylePrompt = stylePrompt.trim()
        if (trimmedStylePrompt.isEmpty()) {
            return@withContext AiIconsGenerationResult.Error("Style prompt cannot be empty.")
        }

        val userData = userDataRepository.userDataFlow.first()
        val resolvedAiIconsCredentials = resolveAiIconsCredentials(
            aiIconsSettings = userData.iconsSettings.aiIconsSettings,
            aiOrganizerSettings = userData.aiOrganizerSettings,
        )
        if (resolvedAiIconsCredentials.baseUrl.isEmpty() || resolvedAiIconsCredentials.model.isEmpty()) {
            return@withContext AiIconsGenerationResult.Error(
                "AI Icons base URL and model must be configured first.",
            )
        }

        val eblanApplicationInfoSourceIcons = resolveEblanApplicationInfoSourceIcons(aiIconsScope)
        if (eblanApplicationInfoSourceIcons.isEmpty()) {
            return@withContext AiIconsGenerationResult.Error(
                "No eligible apps with cached icons were found for the selected scope.",
            )
        }

        val aiIconsDirectory = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_DIR),
            trimmedName,
        ).apply {
            if (!exists()) mkdirs()
        }

        val aiIconsGeneratedItems = mutableListOf<AiIconsGeneratedItem>()
        val aiIconsFailedItems = mutableListOf<AiIconsFailedItem>()
        var skippedCount = 0

        eblanApplicationInfoSourceIcons.forEachIndexed { index, currentEblanApplicationInfoSourceIcon ->
            currentCoroutineContext().ensureActive()

            onProgress(
                AiIconsGenerationProgress(
                    completed = index,
                    total = eblanApplicationInfoSourceIcons.size,
                    currentAppLabel = currentEblanApplicationInfoSourceIcon.label,
                    generatedItems = aiIconsGeneratedItems.toList(),
                    failedItems = aiIconsFailedItems.toList(),
                ),
            )

            val hashedName = iconKeyGenerator.getHashedName(
                currentEblanApplicationInfoSourceIcon.componentName,
            )
            val existingAiIconFile = File(aiIconsDirectory, hashedName)

            if (!overwriteExisting && existingAiIconFile.isFile && existingAiIconFile.length() > 0L) {
                skippedCount++
                aiIconsGeneratedItems += AiIconsGeneratedItem(
                    componentName = currentEblanApplicationInfoSourceIcon.componentName,
                    label = currentEblanApplicationInfoSourceIcon.label,
                    filePath = existingAiIconFile.absolutePath,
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
                            baseUrl = resolvedAiIconsCredentials.baseUrl,
                            model = resolvedAiIconsCredentials.model,
                            apiKey = resolvedAiIconsCredentials.apiKey,
                            apiFormat = resolvedAiIconsCredentials.apiFormat,
                            stylePrompt = trimmedStylePrompt,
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
                    total = eblanApplicationInfoSourceIcons.size,
                    currentAppLabel = currentEblanApplicationInfoSourceIcon.label,
                    generatedItems = aiIconsGeneratedItems.toList(),
                    failedItems = aiIconsFailedItems.toList(),
                ),
            )
        }

        if (saveMetadata && aiIconsGeneratedItems.isNotEmpty()) {
            val existingAiIcons = aiIconsRepository.getAiIconsByName(trimmedName)
            val previewIcon = existingAiIcons?.previewIcon
                ?.takeIf { currentPreviewIcon -> File(currentPreviewIcon).isFile }
                ?: aiIconsGeneratedItems.first().filePath

            aiIconsRepository.upsertAiIcons(
                AiIcons(
                    name = trimmedName,
                    stylePrompt = trimmedStylePrompt,
                    previewIcon = previewIcon,
                    createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                ),
            )
        }

        AiIconsGenerationResult.Completed(
            name = trimmedName,
            generatedItems = aiIconsGeneratedItems,
            skippedCount = skippedCount,
            failedItems = aiIconsFailedItems,
        )
    }

    private suspend fun resolveEblanApplicationInfoSourceIcons(
        aiIconsScope: AiIconsScope,
    ): List<EblanApplicationInfoSourceIcon> {
        val iconsDirectory = fileManager.getFilesDirectory(FileManager.ICONS_DIR)
        val includeHidden = aiIconsScope is AiIconsScope.Selected

        val deduplicatedEblanApplicationInfos = eblanApplicationInfoRepository
            .getEblanApplicationInfos()
            .filter { currentEblanApplicationInfo ->
                includeHidden || !currentEblanApplicationInfo.isHidden
            }
            .sortedWith(
                compareBy<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.serialNumber != PERSONAL_USER_SERIAL_NUMBER
                }.thenBy(String.CASE_INSENSITIVE_ORDER) { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
                },
            )
            .distinctBy { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.componentName
            }

        val eligibleEblanApplicationInfoSourceIcons = deduplicatedEblanApplicationInfos.mapNotNull { currentEblanApplicationInfo ->
            val sourceIconFile = resolveSourceIconFile(
                iconsDirectory = iconsDirectory,
                eblanApplicationInfo = currentEblanApplicationInfo,
            ) ?: return@mapNotNull null

            EblanApplicationInfoSourceIcon(
                componentName = currentEblanApplicationInfo.componentName,
                label = currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label,
                sourceIconFile = sourceIconFile,
            )
        }

        return when (aiIconsScope) {
            AiIconsScope.AllApps -> eligibleEblanApplicationInfoSourceIcons

            AiIconsScope.HomeScreen -> {
                val homeScreenComponentNames = applicationInfoGridItemRepository
                    .getApplicationInfoGridItems()
                    .mapTo(hashSetOf()) { currentApplicationInfoGridItem ->
                        currentApplicationInfoGridItem.componentName
                    }

                eligibleEblanApplicationInfoSourceIcons.filter { currentEblanApplicationInfoSourceIcon ->
                    currentEblanApplicationInfoSourceIcon.componentName in homeScreenComponentNames
                }
            }

            is AiIconsScope.Sample -> {
                val sampleCount = aiIconsScope.count.coerceAtLeast(1)
                val homeScreenComponentNames = applicationInfoGridItemRepository
                    .getApplicationInfoGridItems()
                    .mapTo(hashSetOf()) { currentApplicationInfoGridItem ->
                        currentApplicationInfoGridItem.componentName
                    }

                val (homeScreenSourceIcons, otherSourceIcons) =
                    eligibleEblanApplicationInfoSourceIcons.partition { currentEblanApplicationInfoSourceIcon ->
                        currentEblanApplicationInfoSourceIcon.componentName in homeScreenComponentNames
                    }

                (homeScreenSourceIcons + otherSourceIcons).take(sampleCount)
            }

            is AiIconsScope.Selected -> {
                eligibleEblanApplicationInfoSourceIcons.filter { currentEblanApplicationInfoSourceIcon ->
                    currentEblanApplicationInfoSourceIcon.componentName in aiIconsScope.componentNames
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

    private fun validateAiIconsName(name: String): String? = when {
        name.isEmpty() -> "AI icons name cannot be empty."

        name == "." || name == ".." || name.contains('/') || name.contains('\\') -> {
            "AI icons name contains invalid characters."
        }

        else -> null
    }

    private fun readFileBytesSafely(file: File): ByteArray? = try {
        file.readBytes()
    } catch (_: IOException) {
        null
    }

    private data class EblanApplicationInfoSourceIcon(
        val componentName: String,
        val label: String,
        val sourceIconFile: File,
    )
}
