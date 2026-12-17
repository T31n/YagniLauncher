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
package com.eblan.launcher.feature.settings.icons.model

import com.eblan.launcher.domain.model.aiicons.AiIconsFailedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationProgress

internal data class AiIconsPreviewItem(
    val aiIconsGeneratedItem: AiIconsGeneratedItem,
    val revision: Int = 0,
)

internal sealed interface AiIconsGenerationUiState {
    data object Idle : AiIconsGenerationUiState

    data class Generating(
        val name: String,
        val stylePrompt: String,
        val isSample: Boolean,
        val isUpdateExisting: Boolean = false,
        val previewSessionId: String,
        val removedComponentNames: Set<String> = emptySet(),
        val priorPreview: Preview? = null,
        val aiIconsGenerationProgress: AiIconsGenerationProgress = AiIconsGenerationProgress(),
    ) : AiIconsGenerationUiState

    data class Preview(
        val name: String,
        val stylePrompt: String,
        val isSample: Boolean,
        val isUpdateExisting: Boolean = false,
        val previewSessionId: String,
        val aiIconsPreviewItems: List<AiIconsPreviewItem>,
        val aiIconsFailedItems: List<AiIconsFailedItem>,
        val skippedCount: Int,
        val removedComponentNames: Set<String> = emptySet(),
        val regeneratingComponentName: String? = null,
        val removingComponentName: String? = null,
        val applyErrorMessage: String? = null,
        val isPublished: Boolean = false,
    ) : AiIconsGenerationUiState

    data object Applying : AiIconsGenerationUiState

    data class UpToDate(
        val name: String,
    ) : AiIconsGenerationUiState

    data class Error(
        val message: String,
    ) : AiIconsGenerationUiState
}
