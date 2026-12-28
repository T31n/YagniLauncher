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

import com.eblan.launcher.domain.model.aiicons.AiIconsFailureMessage
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationErrorMessage

internal sealed interface AiIconsApplyErrorMessage {
    data class Raw(val text: String) : AiIconsApplyErrorMessage

    data object NoIconsGenerated : AiIconsApplyErrorMessage

    data class FailedToSave(val name: String) : AiIconsApplyErrorMessage

    data class FailedToPublish(val name: String) : AiIconsApplyErrorMessage

    data class Generation(val message: AiIconsGenerationErrorMessage) : AiIconsApplyErrorMessage

    data class FailedItem(
        val label: String,
        val message: AiIconsFailureMessage,
    ) : AiIconsApplyErrorMessage
}
