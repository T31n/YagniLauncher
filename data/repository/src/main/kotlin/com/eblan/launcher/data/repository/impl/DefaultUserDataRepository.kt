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
package com.eblan.launcher.data.repository.impl

import com.eblan.launcher.data.datastore.UserDataStore
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.repository.UserDataRepository
import javax.inject.Inject

internal class DefaultUserDataRepository @Inject constructor(private val userDataStore: UserDataStore) : UserDataRepository {
    override val userDataFlow = userDataStore.userDataFlow

    override suspend fun updateHomeSettings(homeSettings: HomeSettings) {
        userDataStore.updateHomeSettings(homeSettings)
    }

    override suspend fun updateAppDrawerSettings(appDrawerSettings: AppDrawerSettings) {
        userDataStore.updateAppDrawerSettings(appDrawerSettings)
    }

    override suspend fun updateGeneralSettings(generalSettings: GeneralSettings) {
        userDataStore.updateGeneralSettings(generalSettings)
    }

    override suspend fun updateGestureSettings(gestureSettings: GestureSettings) {
        userDataStore.updateGestureSettings(gestureSettings)
    }

    override suspend fun updateExperimentalSettings(experimentalSettings: ExperimentalSettings) {
        userDataStore.updateExperimentalSettings(experimentalSettings)
    }

    override suspend fun updateFolderSettings(folderSettings: FolderSettings) {
        userDataStore.updateFolderSettings(folderSettings)
    }

    override suspend fun updateSearchSettings(searchSettings: SearchSettings) {
        userDataStore.updateSearchSettings(searchSettings)
    }

    override suspend fun updateAiOrganizerSettings(aiOrganizerSettings: AiOrganizerSettings) {
        userDataStore.updateAiOrganizerSettings(aiOrganizerSettings)
    }

    override suspend fun updateIconsSettings(iconsSettings: IconsSettings) {
        userDataStore.updateIconsSettings(iconsSettings)
    }
}
