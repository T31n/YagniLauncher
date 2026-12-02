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
import com.eblan.launcher.domain.model.search.SearchHistoryItem
import com.eblan.launcher.domain.repository.SearchHistoryRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/** Normalizes, persists, and prunes a search query in search history when enabled. */
class SaveSearchHistoryUseCase @Inject constructor(
    private val searchHistoryRepository: SearchHistoryRepository,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(query: String) = withContext(ioDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return@withContext

        if (!userDataRepository.userDataFlow.first().searchSettings.enableSearchHistory) {
            return@withContext
        }

        val normalizedQuery = trimmedQuery.lowercase(Locale.getDefault())

        searchHistoryRepository.upsertSearchHistoryItem(
            searchHistoryItem = SearchHistoryItem(
                normalizedQuery = normalizedQuery,
                query = trimmedQuery,
                timestamp = System.currentTimeMillis(),
            ),
        )

        searchHistoryRepository.pruneSearchHistoryItems(limit = MAX_STORED_HISTORY_ITEMS)
    }

    companion object {
        private const val MAX_STORED_HISTORY_ITEMS = 20
    }
}
