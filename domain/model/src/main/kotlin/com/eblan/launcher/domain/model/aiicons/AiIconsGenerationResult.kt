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
package com.eblan.launcher.domain.model.aiicons

sealed interface AiIconsGenerationResult {
    data class Completed(val name: String, val generatedItems: List<AiIconsGeneratedItem>, val skippedCount: Int, val failedItems: List<AiIconsFailedItem>) : AiIconsGenerationResult

    data class Error(val message: String) : AiIconsGenerationResult
}

sealed interface AiIconsPreviewGenerationResult {
    data class Completed(val name: String, val previewItems: List<AiIconsPreviewItem>, val skippedCount: Int, val failedItems: List<AiIconsFailedItem>) : AiIconsPreviewGenerationResult

    data class Error(val message: String) : AiIconsPreviewGenerationResult
}

sealed interface AiIconsPreviewRegenerationResult {
    data class Completed(val previewItems: List<AiIconsPreviewItem>, val failedItems: List<AiIconsFailedItem>, val removedComponentNames: Set<String>) : AiIconsPreviewRegenerationResult

    data class Error(val message: String) : AiIconsPreviewRegenerationResult
}

sealed interface AiIconsPreviewRemovalResult {
    data class Deleted(val previewItems: List<AiIconsPreviewItem>, val removedComponentNames: Set<String>) : AiIconsPreviewRemovalResult

    data object NotDeleted : AiIconsPreviewRemovalResult
}

sealed interface AiIconsPreviewPublishResult {
    data class Completed(val previewItems: List<AiIconsPreviewItem>) : AiIconsPreviewPublishResult

    data object Failed : AiIconsPreviewPublishResult
}
