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
package com.eblan.launcher.domain.usecase.page

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.grid.isGridItemSpanWithinBounds
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.home.PageItem
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Builds the configured page list and assigns valid grid items to their pages. */
class CachePageItemsUseCase @Inject constructor(
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Returns all pages for the selected grid association, including empty pages.
     *
     * Only items that fit within the association's configured grid dimensions are included.
     *
     * @param gridItems The candidate grid items.
     * @param associate Whether to build home-grid pages or dock pages.
     * @return The page list with each page's matching items.
     */
    suspend operator fun invoke(
        gridItems: List<GridItem>,
        associate: Associate,
    ): List<PageItem> = withContext(defaultDispatcher) {
        val homeSettings = userDataRepository.userDataFlow.first().homeSettings

        val pageLayoutConfig = when (associate) {
            Associate.Grid -> PageLayoutConfig(
                columns = homeSettings.columns,
                rows = homeSettings.rows,
                pageCount = homeSettings.pageCount,
            )

            Associate.Dock -> PageLayoutConfig(
                columns = homeSettings.dockColumns,
                rows = homeSettings.dockRows,
                pageCount = homeSettings.dockPageCount,
            )
        }

        val gridItemsByPage = gridItems.filter { currentGridItem ->
            isGridItemSpanWithinBounds(
                gridItem = currentGridItem,
                columns = pageLayoutConfig.columns,
                rows = pageLayoutConfig.rows,
            ) && currentGridItem.associate == associate
        }.groupBy { currentGridItem ->
            currentGridItem.page
        }

        (0 until pageLayoutConfig.pageCount).map { currentPage ->
            PageItem(
                id = currentPage,
                gridItems = gridItemsByPage[currentPage].orEmpty(),
            )
        }
    }

    private data class PageLayoutConfig(
        val columns: Int,
        val rows: Int,
        val pageCount: Int,
    )
}
