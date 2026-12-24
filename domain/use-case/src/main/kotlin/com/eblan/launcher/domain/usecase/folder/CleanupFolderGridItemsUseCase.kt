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
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.usecase.util.folderIdOrNull
import com.eblan.launcher.domain.usecase.util.toGridItems
import com.eblan.launcher.domain.usecase.util.withFolderPlacement
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Removes empty grid folders and collapses single-item folders into their remaining child. */
class CleanupFolderGridItemsUseCase @Inject constructor(
    private val gridRepository: GridRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Deletes any empty folders and replaces any folder containing a single child with that child
     * at the folder's position, resolving nested folders recursively.
     */
    suspend operator fun invoke() = withContext(defaultDispatcher) {
        gridRepository.withTransaction {
            val gridItems = gridRepository.getGridItems().toGridItems()

            val folderGridItemCleanupState = FolderGridItemCleanupState(
                gridItemsByFolderId = gridItems
                    .groupBy { currentGridItem -> currentGridItem.data.folderIdOrNull() }
                    .mapValues { (_, currentGridItems) -> currentGridItems.toMutableList() }
                    .toMutableMap(),
                gridItemsToUpsertById = mutableMapOf(),
                gridItemsToDeleteById = mutableMapOf(),
                visitedFolderGridItemIds = mutableSetOf(),
            )

            gridItems
                .filter { currentGridItem -> currentGridItem.data is GridItemData.Folder }
                .forEach { folderGridItem ->
                    collapseFolderIfNeeded(
                        folderGridItem = folderGridItem,
                        folderGridItemCleanupState = folderGridItemCleanupState,
                    )
                }

            if (folderGridItemCleanupState.gridItemsToUpsertById.isNotEmpty()) {
                gridRepository.upsertGridItems(folderGridItemCleanupState.gridItemsToUpsertById.values.toList())
            }

            if (folderGridItemCleanupState.gridItemsToDeleteById.isNotEmpty()) {
                gridRepository.deleteGridItems(folderGridItemCleanupState.gridItemsToDeleteById.values.toList())
            }
        }
    }

    private fun collapseFolderIfNeeded(
        folderGridItem: GridItem,
        folderGridItemCleanupState: FolderGridItemCleanupState,
    ) {
        val folderGridItemData = folderGridItem.data as? GridItemData.Folder ?: return
        if (!folderGridItemCleanupState.visitedFolderGridItemIds.add(folderGridItem.id)) return

        folderGridItemCleanupState.gridItemsByFolderId[folderGridItem.id]
            ?.toList()
            .orEmpty()
            .filter { currentGridItem -> currentGridItem.data is GridItemData.Folder }
            .forEach { childFolderGridItem ->
                collapseFolderIfNeeded(
                    folderGridItem = childFolderGridItem,
                    folderGridItemCleanupState = folderGridItemCleanupState,
                )
            }

        val childGridItems = folderGridItemCleanupState.gridItemsByFolderId[folderGridItem.id].orEmpty()
        if (childGridItems.size > 1) return

        folderGridItemCleanupState.gridItemsByFolderId[folderGridItemData.folderId]?.removeAll { currentGridItem ->
            currentGridItem.id == folderGridItem.id
        }

        val singleChildGridItem = childGridItems.singleOrNull()
        if (singleChildGridItem != null && singleChildGridItem.id != folderGridItem.id) {
            val promotedChildGridItem = singleChildGridItem.promoteToFolderPosition(
                folderGridItem = folderGridItem,
                folderGridItemData = folderGridItemData,
            )

            folderGridItemCleanupState.gridItemsToUpsertById[promotedChildGridItem.id] = promotedChildGridItem
            folderGridItemCleanupState.gridItemsByFolderId
                .getOrPut(folderGridItemData.folderId) { mutableListOf() }
                .add(promotedChildGridItem)
        }

        folderGridItemCleanupState.gridItemsByFolderId.remove(folderGridItem.id)
        folderGridItemCleanupState.gridItemsToUpsertById.remove(folderGridItem.id)
        folderGridItemCleanupState.gridItemsToDeleteById[folderGridItem.id] = folderGridItem
    }

    private fun GridItem.promoteToFolderPosition(
        folderGridItem: GridItem,
        folderGridItemData: GridItemData.Folder,
    ): GridItem {
        val targetFolderId = folderGridItemData.folderId
        val targetGridItemIndex = if (targetFolderId == null) -1 else folderGridItemData.index

        val updatedGridItemData = if (data is GridItemData.Widget) {
            data
        } else {
            data.withFolderPlacement(
                folderId = targetFolderId,
                index = targetGridItemIndex,
            )
        }

        return if (targetFolderId == null) {
            copy(
                page = folderGridItem.page,
                startColumn = folderGridItem.startColumn,
                startRow = folderGridItem.startRow,
                columnSpan = folderGridItem.columnSpan,
                rowSpan = folderGridItem.rowSpan,
                associate = folderGridItem.associate,
                data = updatedGridItemData,
            )
        } else {
            copy(
                page = folderGridItem.page,
                startColumn = -1,
                startRow = -1,
                columnSpan = 1,
                rowSpan = 1,
                associate = folderGridItem.associate,
                data = updatedGridItemData,
            )
        }
    }

    private data class FolderGridItemCleanupState(
        val gridItemsByFolderId: MutableMap<String?, MutableList<GridItem>>,
        val gridItemsToUpsertById: MutableMap<String, GridItem>,
        val gridItemsToDeleteById: MutableMap<String, GridItem>,
        val visitedFolderGridItemIds: MutableSet<String>,
    )
}
