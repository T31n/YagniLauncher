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

data class AiIconsGeneratedItem(
    val componentName: String,
    val label: String,
    val filePath: String,
)

data class AiIconsPreviewItem(
    val aiIconsGeneratedItem: AiIconsGeneratedItem,
    val lastModified: Long,
)

data class AiIconsFailedItem(
    val componentName: String,
    val label: String,
    val message: AiIconsFailureMessage,
)

data class AiIconsGenerationProgress(
    val completed: Int,
    val total: Int,
    val currentAppLabel: String,
    val generatedItems: List<AiIconsGeneratedItem>,
    val aiIconsPreviewItems: List<AiIconsPreviewItem>,
    val failedItems: List<AiIconsFailedItem>,
) {
    val progress: Float
        get() = if (total > 0) completed.toFloat() / total else 0f
}
