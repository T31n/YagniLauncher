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

import com.eblan.launcher.domain.model.aiicons.AiIconsFailedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewRegenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import javax.inject.Inject
import kotlin.collections.filterNot

class RegenerateAiIconsPreviewUseCase @Inject constructor(
    private val generateAiIconsUseCase: GenerateAiIconsUseCase,
) {
    suspend operator fun invoke(
        name: String,
        stylePrompt: String,
        componentName: String,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        previewSessionId: String,
        previewItems: List<AiIconsPreviewItem>,
        failedItems: List<AiIconsFailedItem>,
        removedComponentNames: Set<String>,
        isUpdateExisting: Boolean,
    ): AiIconsPreviewRegenerationResult = when (
        val generationResult = generateAiIconsUseCase(
            name = name,
            stylePrompt = stylePrompt,
            aiIconsScope = AiIconsScope.Selected(setOf(componentName)),
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
            overwriteExisting = true,
            saveMetadata = false,
            previewSessionId = previewSessionId,
            excludedComponentNames = emptySet(),
            skipPublishedExisting = isUpdateExisting,
            priorPreviewItems = previewItems,
            onProgress = {},
        )
    ) {
        is AiIconsGenerationResult.Completed -> {
            val regeneratedItem = generationResult.generatedItems.firstOrNull()
            val updatedPreviewItems = if (regeneratedItem == null) {
                previewItems
            } else {
                previewItems.map { previewItem ->
                    if (previewItem.aiIconsGeneratedItem.componentName == componentName) {
                        previewItem.copy(
                            aiIconsGeneratedItem = regeneratedItem,
                            revision = previewItem.revision + 1,
                        )
                    } else {
                        previewItem
                    }
                }
            }
            AiIconsPreviewRegenerationResult.Completed(
                previewItems = updatedPreviewItems,
                failedItems = failedItems.filterNot {
                    it.componentName == componentName
                } + generationResult.failedItems,
                removedComponentNames = removedComponentNames - componentName,
            )
        }

        is AiIconsGenerationResult.Error ->
            AiIconsPreviewRegenerationResult.Error(generationResult.message)
    }
}
