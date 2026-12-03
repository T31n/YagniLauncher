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
package com.eblan.launcher.domain.usecase.folder

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.usecase.util.folderIdOrNull
import com.eblan.launcher.domain.usecase.util.withFolderPlacement
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Reorders grid-folder items and persists their updated child indices. */
class MoveFolderGridItemUseCase @Inject constructor(
    private val gridRepository: GridRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Moves a folder child to the index indicated by its drag position on the current page.
     *
     * @param columns The number of columns in the folder popup grid.
     * @param rows The number of rows in the folder popup grid.
     * @param folderGridItems The ordered child items in the folder popup.
     * @param movingGridItem The child item being moved.
     * @param dragX The horizontal drag coordinate in pixels.
     * @param dragY The vertical drag coordinate in pixels.
     * @param gridWidth The popup grid width in pixels.
     * @param gridHeight The popup grid height in pixels.
     * @param currentPage The page containing the drop position.
     * @return A successful move result for the moved child.
     */
    suspend operator fun invoke(
        columns: Int,
        rows: Int,
        folderGridItems: List<GridItem>,
        movingGridItem: GridItem,
        dragX: Int,
        dragY: Int,
        gridWidth: Int,
        gridHeight: Int,
        currentPage: Int,
    ): MoveGridItemResult {
        require(columns > 0) { "columns must be greater than 0" }
        require(rows > 0) { "rows must be greater than 0" }
        require(gridWidth >= columns) { "gridWidth must be at least columns" }
        require(gridHeight >= rows) { "gridHeight must be at least rows" }
        require(currentPage >= 0) { "currentPage must be non-negative" }

        return withContext(defaultDispatcher) {
            val updatedFolderGridItems = folderGridItems.reorderFolderItemByDrag(
                movingItemId = movingGridItem.id,
                idSelector = { currentGridItem -> currentGridItem.id },
                columns = columns,
                rows = rows,
                dragX = dragX,
                dragY = dragY,
                gridWidth = gridWidth,
                gridHeight = gridHeight,
                currentPage = currentPage,
            )

            val indexedFolderGridItems = updatedFolderGridItems.mapIndexed { index, currentGridItem ->
                currentGridItem.copy(
                    data = currentGridItem.data.withFolderPlacement(
                        folderId = currentGridItem.data.folderIdOrNull(),
                        index = index,
                    ),
                )
            }

            gridRepository.upsertGridItems(indexedFolderGridItems)

            MoveGridItemResult(
                isSuccess = true,
                movingGridItem = movingGridItem,
                conflictingGridItem = null,
            )
        }
    }
}
