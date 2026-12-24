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
import com.eblan.launcher.domain.model.search.SearchAndroidSettingItem
import com.eblan.launcher.domain.platform.AndroidSettingsSearchWrapper
import com.eblan.launcher.domain.platform.ContactSearchWrapper
import com.eblan.launcher.domain.platform.FileSearchWrapper
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/** Local search for on-device contacts, media files, and Android settings. */
class GetLocalSearchResultsUseCase @Inject constructor(
    private val contactSearchWrapper: ContactSearchWrapper,
    private val fileSearchWrapper: FileSearchWrapper,
    private val androidSettingsSearchWrapper: AndroidSettingsSearchWrapper,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(query: String): LocalSearchResults {
        require(query.isNotBlank()) { "Query must not be blank" }
        require(query == query.trim()) { "Query must already be sanitized" }
        require(!query.contains('\\')) { "Query must not contain backslashes" }
        require(!query.contains('%')) { "Query must not contain percent signs" }
        require(!query.contains('_')) { "Query must not contain underscores" }

        return withContext(defaultDispatcher) {
            val searchSettings = userDataRepository.userDataFlow.first().searchSettings

            val searchContactItemsDeferred = async {
                if (searchSettings.enablePeople &&
                    searchSettings.maxPeopleResults > 0 &&
                    contactSearchWrapper.hasReadContactsPermission
                ) {
                    contactSearchWrapper.getSearchContactItems(
                        query = query,
                        maxPeopleResults = searchSettings.maxPeopleResults,
                    )
                } else {
                    emptyList()
                }
            }

            val searchFileItemsDeferred = async {
                if (searchSettings.enableFiles &&
                    searchSettings.maxFileResults > 0 &&
                    fileSearchWrapper.hasAllFilesAccessPermission
                ) {
                    fileSearchWrapper.getSearchFileItems(
                        query = query,
                        maxFileResults = searchSettings.maxFileResults,
                    )
                } else {
                    emptyList()
                }
            }

            val searchAndroidSettingItemsDeferred = async {
                val normalizedQuery = normalizeForSearch(query)
                if (searchSettings.enableAndroidSettings &&
                    searchSettings.maxAndroidSettingsResults > 0 &&
                    normalizedQuery.isNotEmpty()
                ) {
                    val allItems = androidSettingsSearchWrapper.getSearchAndroidSettingItems()
                    val prefixMatches = mutableListOf<SearchAndroidSettingItem>()
                    val containsMatches = mutableListOf<SearchAndroidSettingItem>()

                    for (searchAndroidSettingItem in allItems) {
                        ensureActive()

                        val normalizedTitle = normalizeForSearch(searchAndroidSettingItem.title)
                        when {
                            normalizedTitle.startsWith(prefix = normalizedQuery) -> {
                                prefixMatches += searchAndroidSettingItem
                            }

                            normalizedTitle.contains(other = normalizedQuery) -> {
                                containsMatches += searchAndroidSettingItem
                            }
                        }
                    }

                    (prefixMatches + containsMatches).take(searchSettings.maxAndroidSettingsResults)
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

    private fun normalizeForSearch(text: String): String = text
        .lowercase(Locale.ROOT)
        .filter { currentChar -> currentChar.isLetterOrDigit() }
}
