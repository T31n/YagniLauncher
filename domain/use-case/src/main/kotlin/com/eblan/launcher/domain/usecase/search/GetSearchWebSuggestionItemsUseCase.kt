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
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.repository.WebSuggestionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** One-shot fetch for web search autocomplete suggestions. */
class GetSearchWebSuggestionItemsUseCase @Inject constructor(
    private val webSuggestionRepository: WebSuggestionRepository,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(query: String): List<SearchWebSuggestionItem> {
        require(query.isNotBlank()) { "Query must not be blank" }

        return withContext(defaultDispatcher) {
            val searchSettings = userDataRepository.userDataFlow.first().searchSettings
            if (!searchSettings.enableWebSuggestions) {
                return@withContext emptyList()
            }

            webSuggestionRepository.getSearchWebSuggestionItems(
                query = query,
                webSearchProviderType = searchSettings.webSearchProviderType,
                customWebSearchUrl = searchSettings.customWebSearchUrl,
                customWebSuggestionsUrl = searchSettings.customWebSuggestionsUrl,
                maxWebSuggestionResults = searchSettings.maxWebSuggestionResults,
                webSuggestionTimeoutMillis = searchSettings.webSuggestionTimeoutMillis,
            )
        }
    }
}
