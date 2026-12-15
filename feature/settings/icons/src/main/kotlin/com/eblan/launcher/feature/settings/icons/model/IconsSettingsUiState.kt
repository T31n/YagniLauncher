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

import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings

internal sealed interface IconsSettingsUiState {
    data object Loading : IconsSettingsUiState

    data class Success(
        val iconsSettings: IconsSettings,
        val aiOrganizerSettings: AiOrganizerSettings,
        val eblanIconPackInfos: List<EblanIconPackInfo>,
        val aiIconsList: List<AiIcons>,
        val iconPackCacheProgress: IconPackCacheProgress,
        val aiConnectionTestResult: AiConnectionTestResult?,
        val isTestingConnection: Boolean,
        val aiIconsGenerationUiState: AiIconsGenerationUiState,
    ) : IconsSettingsUiState
}
