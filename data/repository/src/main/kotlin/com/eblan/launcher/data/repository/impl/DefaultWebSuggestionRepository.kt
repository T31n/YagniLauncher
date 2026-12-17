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

import com.eblan.launcher.data.network.websuggestion.WebSuggestionDataSource
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.domain.repository.WebSuggestionRepository
import javax.inject.Inject

internal class DefaultWebSuggestionRepository @Inject constructor(
    private val webSuggestionDataSource: WebSuggestionDataSource,
) : WebSuggestionRepository {
    override suspend fun getSearchWebSuggestionItems(
        query: String,
        webSearchProviderType: WebSearchProviderType,
        customWebSearchUrl: String,
        customWebSuggestionsUrl: String,
        maxWebSuggestionResults: Int,
        webSuggestionTimeoutMillis: Int,
    ): List<SearchWebSuggestionItem> = webSuggestionDataSource.getSearchWebSuggestionItems(
        query = query,
        webSearchProviderType = webSearchProviderType,
        customWebSearchUrl = customWebSearchUrl,
        customWebSuggestionsUrl = customWebSuggestionsUrl,
        maxWebSuggestionResults = maxWebSuggestionResults,
        webSuggestionTimeoutMillis = webSuggestionTimeoutMillis,
    )

    override fun buildSearchUrl(
        query: String,
        webSearchProviderType: WebSearchProviderType,
        customWebSearchUrl: String,
    ): String? = webSuggestionDataSource.buildSearchUrl(
        query = query,
        webSearchProviderType = webSearchProviderType,
        customWebSearchUrl = customWebSearchUrl,
    )
}
