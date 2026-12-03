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
import com.eblan.launcher.domain.grid.getGridItemByCoordinates
import com.eblan.launcher.domain.grid.getGridItemSection
import com.eblan.launcher.domain.grid.getRelativeResolveDirection
import com.eblan.launcher.domain.grid.rectanglesOverlap
import com.eblan.launcher.domain.grid.resolveConflicts
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSection
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.grid.ResolveDirection
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.usecase.util.isTopLevel
import com.eblan.launcher.domain.usecase.util.toGridItems
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Moves a grid item and resolves any item it overlaps on the same page and association. */
class MoveGridItemUseCase @Inject constructor(
    private val gridRepository: GridRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Moves [movingGridItem] to the requested pixel position and persists conflict resolution.
     *
     * @param movingGridItem The item being moved.
     * @param x The horizontal pointer coordinate in grid pixels.
     * @param y The vertical pointer coordinate in grid pixels.
     * @param columns The number of columns in the grid.
     * @param rows The number of rows in the grid.
     * @param gridWidth The grid width in pixels.
     * @param gridHeight The grid height in pixels.
     * @return The move result, including whether the move succeeded and any item to combine.
     */
    suspend operator fun invoke(
        movingGridItem: GridItem,
        x: Int,
        y: Int,
        columns: Int,
        rows: Int,
        gridWidth: Int,
        gridHeight: Int,
    ): MoveGridItemResult {
        require(columns > 0) { "columns must be greater than 0" }
        require(rows > 0) { "rows must be greater than 0" }
        require(gridWidth >= columns) { "gridWidth must be at least columns" }
        require(gridHeight >= rows) { "gridHeight must be at least rows" }
        require(movingGridItem.columnSpan > 0 && movingGridItem.rowSpan > 0) {
            "movingGridItem span must be greater than 0"
        }

        return withContext(defaultDispatcher) {
            gridRepository.withTransaction {
                val gridItemsByPage = gridRepository.getGridItems().toGridItems().filter { currentGridItem ->
                    currentGridItem.isTopLevel() &&
                        currentGridItem.page == movingGridItem.page &&
                        currentGridItem.associate == movingGridItem.associate
                }.toMutableList()

                val index =
                    gridItemsByPage.indexOfFirst { currentGridItem ->
                        currentGridItem.id == movingGridItem.id
                    }

                if (index != -1) {
                    gridItemsByPage[index] = movingGridItem
                } else {
                    gridItemsByPage.add(movingGridItem)
                }

                val conflictingGridItemByCoordinates = getGridItemByCoordinates(
                    id = movingGridItem.id,
                    gridItems = gridItemsByPage,
                    columns = columns,
                    rows = rows,
                    x = x,
                    y = y,
                    gridWidth = gridWidth,
                    gridHeight = gridHeight,
                )

                if (conflictingGridItemByCoordinates != null) {
                    return@withTransaction resolveCoordinateConflict(
                        gridItems = gridItemsByPage,
                        movingGridItem = movingGridItem,
                        conflictingGridItem = conflictingGridItemByCoordinates,
                        x = x,
                        columns = columns,
                        rows = rows,
                        gridWidth = gridWidth,
                    )
                }

                val conflictingGridItemBySpan = gridItemsByPage.find { currentGridItem ->
                    currentGridItem.id != movingGridItem.id && rectanglesOverlap(
                        moving = movingGridItem,
                        other = currentGridItem,
                    )
                }

                if (conflictingGridItemBySpan != null) {
                    return@withTransaction resolveSpanConflict(
                        movingGridItem = movingGridItem,
                        conflictingGridItem = conflictingGridItemBySpan,
                        gridItems = gridItemsByPage,
                        columns = columns,
                        rows = rows,
                    )
                }

                gridRepository.upsertGridItems(gridItemsByPage)

                MoveGridItemResult(
                    isSuccess = true,
                    movingGridItem = movingGridItem,
                    conflictingGridItem = null,
                )
            }
        }
    }

    /** Resolves a pointer hit according to the horizontal section of the conflicting item. */
    private suspend fun resolveCoordinateConflict(
        gridItems: List<GridItem>,
        movingGridItem: GridItem,
        conflictingGridItem: GridItem,
        x: Int,
        columns: Int,
        rows: Int,
        gridWidth: Int,
    ): MoveGridItemResult {
        val gridItemSection = getGridItemSection(
            gridItem = conflictingGridItem,
            x = x,
            columns = columns,
            gridWidth = gridWidth,
        )

        return when (gridItemSection) {
            GridItemSection.Left -> resolveAndPersistConflicts(
                gridItems = gridItems,
                movingGridItem = movingGridItem,
                resolveDirection = ResolveDirection.Left,
                columns = columns,
                rows = rows,
            )

            GridItemSection.Right -> resolveAndPersistConflicts(
                gridItems = gridItems,
                movingGridItem = movingGridItem,
                resolveDirection = ResolveDirection.Right,
                columns = columns,
                rows = rows,
            )

            GridItemSection.Center -> {
                if (movingGridItem.data is GridItemData.Widget ||
                    conflictingGridItem.data is GridItemData.Widget
                ) {
                    return MoveGridItemResult(
                        isSuccess = false,
                        movingGridItem = movingGridItem,
                        conflictingGridItem = null,
                    )
                }

                gridRepository.upsertGridItems(gridItems)

                MoveGridItemResult(
                    isSuccess = true,
                    movingGridItem = movingGridItem,
                    conflictingGridItem = conflictingGridItem,
                )
            }
        }
    }

    /** Resolves a span overlap using the relative positions of the moving and conflicting items. */
    private suspend fun resolveSpanConflict(
        movingGridItem: GridItem,
        conflictingGridItem: GridItem,
        gridItems: List<GridItem>,
        columns: Int,
        rows: Int,
    ): MoveGridItemResult {
        val resolveDirection = getRelativeResolveDirection(
            moving = movingGridItem,
            other = conflictingGridItem,
        ) ?: return MoveGridItemResult(
            isSuccess = false,
            movingGridItem = movingGridItem,
            conflictingGridItem = null,
        )

        return resolveAndPersistConflicts(
            gridItems = gridItems,
            movingGridItem = movingGridItem,
            resolveDirection = resolveDirection,
            columns = columns,
            rows = rows,
        )
    }

    /** Resolves grid conflicts in [resolveDirection] and persists the layout when successful. */
    private suspend fun resolveAndPersistConflicts(
        gridItems: List<GridItem>,
        movingGridItem: GridItem,
        resolveDirection: ResolveDirection,
        columns: Int,
        rows: Int,
    ): MoveGridItemResult {
        val resolvedGridItems = resolveConflicts(
            gridItems = gridItems,
            resolveDirection = resolveDirection,
            movingGridItem = movingGridItem,
            columns = columns,
            rows = rows,
        )

        if (resolvedGridItems != null) {
            gridRepository.upsertGridItems(resolvedGridItems)
        }

        return MoveGridItemResult(
            isSuccess = resolvedGridItems != null,
            movingGridItem = movingGridItem,
            conflictingGridItem = null,
        )
    }
}
