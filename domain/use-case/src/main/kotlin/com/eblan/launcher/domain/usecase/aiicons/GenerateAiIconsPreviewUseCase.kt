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

import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationProgress
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.usecase.util.isValidPathSegment
import javax.inject.Inject

class GenerateAiIconsPreviewUseCase @Inject constructor(
    private val generateAiIconsUseCase: GenerateAiIconsUseCase,
) {
    suspend operator fun invoke(name: String, stylePrompt: String, aiIconsScope: AiIconsScope, baseUrl: String, model: String, apiKey: String, apiFormat: AiImageApiFormat, previewSessionId: String, excludedComponentNames: Set<String>, skipPublishedExisting: Boolean, priorPreviewItems: List<AiIconsPreviewItem>, onProgress: (AiIconsGenerationProgress) -> Unit): AiIconsPreviewGenerationResult = when (
        val generationResult = generateAiIconsUseCase(
            name = name,
            stylePrompt = stylePrompt,
            aiIconsScope = aiIconsScope,
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
            overwriteExisting = false,
            saveMetadata = false,
            previewSessionId = previewSessionId,
            excludedComponentNames = excludedComponentNames,
            skipPublishedExisting = skipPublishedExisting,
            onProgress = { progress ->
                onProgress(
                    progress.copy(
                        aiIconsPreviewItems = toAiIconsPreviewItems(
                            generatedItems = progress.generatedItems,
                            priorPreviewItems = priorPreviewItems,
                        ),
                    ),
                )
            },
        )
    ) {
        is AiIconsGenerationResult.Completed -> {
            val previewItems = toAiIconsPreviewItems(
                generatedItems = generationResult.generatedItems,
                priorPreviewItems = priorPreviewItems,
            )
            AiIconsPreviewGenerationResult.Completed(
                name = generationResult.name,
                previewItems = previewItems,
                skippedCount = generationResult.skippedCount,
                failedItems = generationResult.failedItems,
            )
        }

        is AiIconsGenerationResult.Error ->
            AiIconsPreviewGenerationResult.Error(generationResult.message)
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
}
