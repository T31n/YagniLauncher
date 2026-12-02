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

import com.eblan.launcher.data.room.dao.SearchHistoryDao
import com.eblan.launcher.data.room.entity.SearchHistoryEntity
import com.eblan.launcher.domain.model.search.SearchHistoryItem
import com.eblan.launcher.domain.repository.SearchHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DefaultSearchHistoryRepository @Inject constructor(
    private val searchHistoryDao: SearchHistoryDao,
) : SearchHistoryRepository {
    override val searchHistoryItemsFlow: Flow<List<SearchHistoryItem>> =
        searchHistoryDao.getSearchHistoryEntitiesFlow().map { entities ->
            entities.map { currentSearchHistoryEntity ->
                currentSearchHistoryEntity.asModel()
            }
        }

    override suspend fun upsertSearchHistoryItem(searchHistoryItem: SearchHistoryItem) {
        searchHistoryDao.upsertSearchHistoryEntity(searchHistoryItem.asEntity())
    }

    override suspend fun deleteSearchHistoryItem(normalizedQuery: String) {
        searchHistoryDao.deleteSearchHistoryEntity(normalizedQuery)
    }

    override suspend fun clearSearchHistoryItems() {
        searchHistoryDao.clearSearchHistoryEntities()
    }

    override suspend fun pruneSearchHistoryItems(limit: Int) {
        searchHistoryDao.pruneSearchHistoryEntities(limit)
    }

    private fun SearchHistoryEntity.asModel(): SearchHistoryItem = SearchHistoryItem(
        normalizedQuery = normalizedQuery,
        query = query,
        timestamp = timestamp,
    )

    private fun SearchHistoryItem.asEntity(): SearchHistoryEntity = SearchHistoryEntity(
        normalizedQuery = normalizedQuery,
        query = query,
        timestamp = timestamp,
    )
}
