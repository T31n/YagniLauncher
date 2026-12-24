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
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.repository.FolderGridItemRepository
import com.eblan.launcher.domain.repository.GridRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.folder.CleanupFolderGridItemsUseCase
import com.eblan.launcher.domain.usecase.util.asPreviewFolders
import com.eblan.launcher.domain.usecase.util.folderIndexOrNull
import com.eblan.launcher.domain.usecase.util.getRecursiveFolderGridItems
import com.eblan.launcher.domain.usecase.util.withFolderPlacement
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.uuid.Uuid

/** Applies the result of a grid move, including combining items into folders when requested. */
class UpdateGridItemsAfterMoveUseCase @Inject constructor(
    private val gridRepository: GridRepository,
    private val folderGridItemRepository: FolderGridItemRepository,
    private val userDataRepository: UserDataRepository,
    private val cleanupFolderGridItemsUseCase: CleanupFolderGridItemsUseCase,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Saves the move or applies the requested folder operation for the conflicting item.
     *
     * @param moveGridItemResult The result returned by the grid-item move operation.
     */
    suspend operator fun invoke(moveGridItemResult: MoveGridItemResult) {
        require(moveGridItemResult.isSuccess) { "moveGridItemResult must be successful" }
        require(moveGridItemResult.conflictingGridItem?.id != moveGridItemResult.movingGridItem.id) {
            "conflictingGridItem must not have the same id as movingGridItem"
        }

        withContext(defaultDispatcher) {
            val userData = userDataRepository.userDataFlow.first()

            val conflictingGridItem = moveGridItemResult.conflictingGridItem

            val movingGridItem = moveGridItemResult.movingGridItem

            gridRepository.withTransaction {
                if (conflictingGridItem != null) {
                    when (conflictingGridItem.data) {
                        is GridItemData.Folder -> {
                            val folderPopupGridItems =
                                folderGridItemRepository.getFolderGridItemWrappers()
                                    .asPreviewFolders(
                                        maxFolderColumns = userData.folderSettings.maxFolderColumns,
                                        maxFolderRows = userData.folderSettings.maxFolderRows,
                                    )

                            val folderGridItems = getRecursiveFolderGridItems(
                                folderPopupGridItems = folderPopupGridItems,
                                folderId = conflictingGridItem.id,
                                gridItem = null,
                                visitedFolderIds = mutableSetOf(),
                            )

                            appendItemToFolder(
                                folderId = conflictingGridItem.id,
                                movingGridItem = movingGridItem,
                                folderGridItems = folderGridItems,
                            )
                        }

                        is GridItemData.ApplicationInfo,
                        is GridItemData.ShortcutConfig,
                        is GridItemData.ShortcutInfo,
                        is GridItemData.Widget,
                        -> {
                            createFolderFromItems(
                                conflictingGridItem = conflictingGridItem,
                                movingGridItem = movingGridItem,
                            )
                        }
                    }
                } else {
                    gridRepository.updateGridItem(movingGridItem)
                }

                cleanupFolderGridItemsUseCase()
            }
        }
    }

    /** Adds the moved item to an existing folder and assigns it the next child index. */
    private suspend fun appendItemToFolder(
        folderId: String,
        movingGridItem: GridItem,
        folderGridItems: List<GridItem>,
    ) {
        val nextIndex = folderGridItems.maxOfOrNull { currentGridItem ->
            val currentIndex = currentGridItem.data.folderIndexOrNull()
                ?: error("Unsupported appendItemToFolder")
            currentIndex + 1
        } ?: 0

        val updatedGridItemData = movingGridItem.data.withFolderPlacement(
            folderId = folderId,
            index = nextIndex,
        )

        gridRepository.updateGridItem(movingGridItem.copy(data = updatedGridItemData))
    }

    /** Creates a new folder containing the conflicting item followed by the moved item. */
    private suspend fun createFolderFromItems(
        conflictingGridItem: GridItem,
        movingGridItem: GridItem,
    ) {
        val folderId = Uuid.random().toHexString()

        val conflictingGridItemData = conflictingGridItem.data.withFolderPlacement(
            folderId = folderId,
            index = 0,
        )

        val movingGridItemData = movingGridItem.data.withFolderPlacement(
            folderId = folderId,
            index = 1,
        )

        gridRepository.upsertGridItems(
            listOf(
                conflictingGridItem.copy(
                    id = folderId,
                    data = GridItemData.Folder(
                        label = "New Folder",
                        icon = null,
                        index = -1,
                        folderId = null,
                    ),
                ),
                conflictingGridItem.copy(data = conflictingGridItemData),
                movingGridItem.copy(data = movingGridItemData),
            ),
        )
    }
}
