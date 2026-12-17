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
package com.eblan.launcher.domain.repository

import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.UserData
import kotlinx.coroutines.flow.Flow

interface UserDataRepository {
    val userDataFlow: Flow<UserData>

    suspend fun updateHomeSettings(homeSettings: HomeSettings)

    suspend fun updateAppDrawerSettings(appDrawerSettings: AppDrawerSettings)

    suspend fun updateGeneralSettings(generalSettings: GeneralSettings)

    suspend fun updateGestureSettings(gestureSettings: GestureSettings)

    suspend fun updateExperimentalSettings(experimentalSettings: ExperimentalSettings)

    suspend fun updateFolderSettings(folderSettings: FolderSettings)

    suspend fun updateSearchSettings(searchSettings: SearchSettings)

    suspend fun updateAiOrganizerSettings(aiOrganizerSettings: AiOrganizerSettings)

    suspend fun updateIconsSettings(iconsSettings: IconsSettings)
}
