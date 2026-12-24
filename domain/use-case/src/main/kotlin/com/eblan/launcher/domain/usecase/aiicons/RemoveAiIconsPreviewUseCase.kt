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

import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewRemovalResult
import javax.inject.Inject

class RemoveAiIconsPreviewUseCase @Inject constructor(
    private val deleteAiIconsPreviewItemUseCase: DeleteAiIconsPreviewItemUseCase,
) {
    suspend operator fun invoke(
        previewSessionId: String,
        componentName: String,
        previewItems: List<AiIconsPreviewItem>,
        removedComponentNames: Set<String>,
    ): AiIconsPreviewRemovalResult {
        val deleted = deleteAiIconsPreviewItemUseCase(
            previewSessionId = previewSessionId,
            componentName = componentName,
        )
        if (!deleted) return AiIconsPreviewRemovalResult.NotDeleted

        return AiIconsPreviewRemovalResult.Deleted(
            previewItems = previewItems.filterNot { previewItem ->
                previewItem.aiIconsGeneratedItem.componentName == componentName
            },
            removedComponentNames = removedComponentNames + componentName,
        )
    }
}
