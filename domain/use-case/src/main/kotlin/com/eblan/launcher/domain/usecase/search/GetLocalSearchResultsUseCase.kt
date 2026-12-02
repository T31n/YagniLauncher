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
package com.eblan.launcher.domain.usecase.search

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.LocalSearchResults
import com.eblan.launcher.domain.platform.AndroidSettingsSearchWrapper
import com.eblan.launcher.domain.platform.ContactSearchWrapper
import com.eblan.launcher.domain.platform.FileSearchWrapper
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** One-shot search for on-device contacts, media files, and Android settings. */
class GetLocalSearchResultsUseCase @Inject constructor(
    private val contactSearchWrapper: ContactSearchWrapper,
    private val fileSearchWrapper: FileSearchWrapper,
    private val androidSettingsSearchWrapper: AndroidSettingsSearchWrapper,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(query: String): LocalSearchResults = withContext(defaultDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return@withContext LocalSearchResults(
                searchContactItems = emptyList(),
                searchFileItems = emptyList(),
                searchAndroidSettingItems = emptyList(),
            )
        }

        val searchSettings = userDataRepository.userDataFlow.first().searchSettings

        coroutineScope {
            val searchContactItemsDeferred = async {
                if (searchSettings.enablePeople) {
                    contactSearchWrapper.getSearchContactItems(
                        query = trimmedQuery,
                        maxPeopleResults = searchSettings.maxPeopleResults,
                    )
                } else {
                    emptyList()
                }
            }

            val searchFileItemsDeferred = async {
                if (searchSettings.enableFiles) {
                    fileSearchWrapper.getSearchFileItems(
                        query = trimmedQuery,
                        enableVisualMediaFiles = searchSettings.enableVisualMediaFiles,
                        enableAudioFiles = searchSettings.enableAudioFiles,
                        maxFileResults = searchSettings.maxFileResults,
                    )
                } else {
                    emptyList()
                }
            }

            val searchAndroidSettingItemsDeferred = async {
                if (searchSettings.enableAndroidSettings) {
                    androidSettingsSearchWrapper.getSearchAndroidSettingItems(
                        query = trimmedQuery,
                        maxAndroidSettingsResults = searchSettings.maxAndroidSettingsResults,
                    )
                } else {
                    emptyList()
                }
            }

            LocalSearchResults(
                searchContactItems = searchContactItemsDeferred.await(),
                searchFileItems = searchFileItemsDeferred.await(),
                searchAndroidSettingItems = searchAndroidSettingItemsDeferred.await(),
            )
        }
    }
}
