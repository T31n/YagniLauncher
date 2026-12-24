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
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewPublishResult
import javax.inject.Inject

class PublishAndGetAiIconsPreviewResultUseCase @Inject constructor(
    private val publishAiIconsPreviewUseCase: PublishAiIconsPreviewUseCase,
) {
    suspend operator fun invoke(
        name: String,
        stylePrompt: String,
        previewSessionId: String,
        previewItems: List<AiIconsPreviewItem>,
        removedComponentNames: Set<String>,
        allowExisting: Boolean,
    ): AiIconsPreviewPublishResult {
        val publishedItems = publishAiIconsPreviewUseCase(
            name = name,
            stylePrompt = stylePrompt,
            previewSessionId = previewSessionId,
            generatedItems = previewItems.map {
                it.aiIconsGeneratedItem
            },
            removedComponentNames = removedComponentNames,
            allowExisting = allowExisting,
        ) ?: return AiIconsPreviewPublishResult.Failed

        return AiIconsPreviewPublishResult.Completed(
            previewItems = previewItems.withPublishedAiIconsPreviewItems(publishedItems),
        )
    }

    private fun List<AiIconsPreviewItem>.withPublishedAiIconsPreviewItems(publishedItems: List<AiIconsGeneratedItem>): List<AiIconsPreviewItem> {
        if (publishedItems.isEmpty()) return this
        val publishedPathByComponentName = publishedItems.associateBy(
            keySelector = AiIconsGeneratedItem::componentName,
            valueTransform = AiIconsGeneratedItem::filePath,
        )
        return map { previewItem ->
            val publishedPath =
                publishedPathByComponentName[previewItem.aiIconsGeneratedItem.componentName]
            if (publishedPath == null) {
                previewItem
            } else {
                previewItem.copy(
                    aiIconsGeneratedItem = previewItem.aiIconsGeneratedItem.copy(
                        filePath = publishedPath,
                    ),
                    revision = previewItem.revision + 1,
                )
            }
        }
    }
}
