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
package com.eblan.launcher.domain.usecase.grid

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.grid.getRelativeResolveDirection
import com.eblan.launcher.domain.grid.rectanglesOverlap
import com.eblan.launcher.domain.grid.resolveConflicts
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.usecase.util.isTopLevel
import com.eblan.launcher.domain.usecase.util.toGridItems
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Resizes a top-level grid item and resolves any resulting overlap. */
class ResizeGridItemUseCase @Inject constructor(
    private val gridRepository: GridRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Persists the resized item when it fits or when all conflicts can be resolved.
     *
     * @param resizingGridItem The item with its requested position and span.
     * @param columns The number of columns in the grid.
     * @param rows The number of rows in the grid.
     * @return The resized item on success, or the original item if the resize cannot be resolved.
     */
    suspend operator fun invoke(
        resizingGridItem: GridItem,
        columns: Int,
        rows: Int,
    ): GridItem {
        require(columns > 0) { "columns must be greater than 0" }
        require(rows > 0) { "rows must be greater than 0" }
        require(resizingGridItem.columnSpan > 0 && resizingGridItem.rowSpan > 0) {
            "resizingGridItem span must be greater than 0"
        }
        require(resizingGridItem.startColumn >= 0 && resizingGridItem.startRow >= 0) {
            "resizingGridItem start position must be non-negative"
        }
        require(resizingGridItem.startColumn + resizingGridItem.columnSpan <= columns) {
            "resizingGridItem exceeds grid columns"
        }
        require(resizingGridItem.startRow + resizingGridItem.rowSpan <= rows) {
            "resizingGridItem exceeds grid rows"
        }

        return withContext(defaultDispatcher) {
            gridRepository.withTransaction {
                val gridItems =
                    gridRepository.getGridItems().toGridItems().filter { currentGridItem ->
                        currentGridItem.isTopLevel() &&
                            currentGridItem.page == resizingGridItem.page &&
                            currentGridItem.associate == resizingGridItem.associate
                    }.toMutableList()

                val index =
                    gridItems.indexOfFirst { currentGridItem ->
                        currentGridItem.id == resizingGridItem.id
                    }

                if (index == -1) return@withTransaction resizingGridItem

                val oldGridItem = gridItems[index]

                gridItems[index] = resizingGridItem

                val gridItemBySpan = gridItems.find { currentGridItem ->
                    currentGridItem.id != resizingGridItem.id && rectanglesOverlap(
                        moving = resizingGridItem,
                        other = currentGridItem,
                    )
                }

                if (gridItemBySpan != null) {
                    resolveSpanConflict(
                        oldGridItem = oldGridItem,
                        conflictingGridItem = gridItemBySpan,
                        gridItems = gridItems,
                        resizingGridItem = resizingGridItem,
                        columns = columns,
                        rows = rows,
                    )
                } else {
                    gridRepository.upsertGridItems(gridItems)

                    resizingGridItem
                }
            }
        }
    }

    /** Moves conflicting items away from the resized span, restoring the original item on failure. */
    private suspend fun resolveSpanConflict(
        oldGridItem: GridItem,
        conflictingGridItem: GridItem,
        gridItems: List<GridItem>,
        resizingGridItem: GridItem,
        columns: Int,
        rows: Int,
    ): GridItem {
        val resolveDirection = getRelativeResolveDirection(
            moving = oldGridItem,
            other = conflictingGridItem,
        ) ?: return oldGridItem

        val resolvedGridItems = resolveConflicts(
            gridItems = gridItems,
            resolveDirection = resolveDirection,
            movingGridItem = resizingGridItem,
            columns = columns,
            rows = rows,
        )

        return if (resolvedGridItems != null) {
            gridRepository.upsertGridItems(resolvedGridItems)

            resizingGridItem
        } else {
            oldGridItem
        }
    }
}
