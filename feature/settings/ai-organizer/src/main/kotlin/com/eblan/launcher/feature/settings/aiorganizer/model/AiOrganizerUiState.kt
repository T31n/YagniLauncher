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
package com.eblan.launcher.feature.settings.aiorganizer.model

import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.GenerateOrganizationPlanResult

internal sealed interface AiOrganizerUiState {
    data object Idle : AiOrganizerUiState

    data class Generating(
        val currentBatch: Int,
        val totalBatches: Int,
    ) : AiOrganizerUiState

    data class Generated(
        val generateOrganizationPlanResult: GenerateOrganizationPlanResult,
    ) : AiOrganizerUiState

    data object Applying : AiOrganizerUiState

    data class ApplyFailed(
        val message: String,
        val failedAction: AiOrganizerFailedAction,
    ) : AiOrganizerUiState

    data object Applied : AiOrganizerUiState
}

internal sealed interface AiOrganizerFailedAction {
    data class Apply(
        val appOrganizationPlan: AppOrganizationPlan,
    ) : AiOrganizerFailedAction

    data class Clear(
        val clearTags: Boolean,
        val clearFolders: Boolean,
    ) : AiOrganizerFailedAction
}
