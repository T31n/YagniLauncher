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
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.emptyEblanAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.uuid.Uuid

/** Builds grid-item models for every application and nested folder inside a selected folder. */
class GetRecursiveFolderEblanApplicationInfosUseCase @Inject constructor(
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Loads folder contents recursively and returns them as grid items associated with [id].
     *
     * @param id The ID assigned to generated child grid items.
     * @param folderId The ID of the folder whose descendants should be loaded.
     * @return The descendant applications and folders as grid items.
     */
    suspend operator fun invoke(
        id: String,
        folderId: String,
    ): List<GridItem> = withContext(defaultDispatcher) {
        val userData = userDataRepository.userDataFlow.first()

        val folderEblanApplicationInfoPopups =
            folderEblanApplicationInfoRepository.getFolderEblanApplicationInfoWrappers()
                .asPreviewFolderEblanApplicationInfos(
                    maxFolderColumns = userData.folderSettings.maxFolderColumns,
                    maxFolderRows = userData.folderSettings.maxFolderRows,
                )

        collectDescendantGridItems(
            gridItemSettings = userData.appDrawerSettings.gridItemSettings,
            emptyEblanAction = emptyEblanAction(),
            folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
            parentGridItemId = id,
            folderId = folderId,
            visitedFolderIds = mutableSetOf(),
        )
    }

    /** Recursively maps a folder popup's descendants to transient grid items. */
    private fun collectDescendantGridItems(
        gridItemSettings: GridItemSettings,
        emptyEblanAction: EblanAction,
        folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
        parentGridItemId: String,
        folderId: String,
        visitedFolderIds: MutableSet<String>,
    ): List<GridItem> = buildList {
        if (!visitedFolderIds.add(folderId)) return@buildList

        val folderEblanApplicationInfoPopup =
            folderEblanApplicationInfoPopups[folderId] ?: return@buildList

        folderEblanApplicationInfoPopup.folderEblanApplicationInfoGridItems.forEach { currentFolderEblanApplicationInfoGridItem ->
            when (val currentFolderEblanApplicationInfoGridItemData = currentFolderEblanApplicationInfoGridItem.data) {
                is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> {
                    add(
                        createFolderChildGridItem(
                            gridItemData = GridItemData.ApplicationInfo(
                                serialNumber = currentFolderEblanApplicationInfoGridItemData.serialNumber,
                                componentName = currentFolderEblanApplicationInfoGridItemData.componentName,
                                packageName = currentFolderEblanApplicationInfoGridItemData.packageName,
                                icon = currentFolderEblanApplicationInfoGridItemData.icon,
                                label = currentFolderEblanApplicationInfoGridItemData.label,
                                customIcon = currentFolderEblanApplicationInfoGridItemData.customIcon,
                                customLabel = currentFolderEblanApplicationInfoGridItemData.customLabel,
                                index = currentFolderEblanApplicationInfoGridItemData.folderIndex,
                                folderId = parentGridItemId,
                            ),
                            gridItemSettings = gridItemSettings,
                            emptyEblanAction = emptyEblanAction,
                        ),
                    )
                }

                is FolderEblanApplicationInfoGridItemData.Folder -> {
                    if (currentFolderEblanApplicationInfoGridItem.id in visitedFolderIds) {
                        return@forEach
                    }

                    val childFolderGridItem = createFolderChildGridItem(
                        gridItemData = GridItemData.Folder(
                            label = currentFolderEblanApplicationInfoGridItemData.label,
                            icon = currentFolderEblanApplicationInfoGridItemData.icon,
                            index = currentFolderEblanApplicationInfoGridItemData.folderIndex,
                            folderId = parentGridItemId,
                        ),
                        gridItemSettings = gridItemSettings,
                        emptyEblanAction = emptyEblanAction,
                    )

                    add(childFolderGridItem)

                    addAll(
                        collectDescendantGridItems(
                            gridItemSettings = gridItemSettings,
                            emptyEblanAction = emptyEblanAction,
                            folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                            parentGridItemId = childFolderGridItem.id,
                            folderId = currentFolderEblanApplicationInfoGridItem.id,
                            visitedFolderIds = visitedFolderIds,
                        ),
                    )
                }
            }
        }
    }

    private fun createFolderChildGridItem(
        gridItemData: GridItemData,
        gridItemSettings: GridItemSettings,
        emptyEblanAction: EblanAction,
    ): GridItem = GridItem(
        id = Uuid.random().toHexString(),
        page = 0,
        startColumn = -1,
        startRow = -1,
        columnSpan = 1,
        rowSpan = 1,
        data = gridItemData,
        associate = Associate.Grid,
        override = false,
        gridItemSettings = gridItemSettings,
        doubleTap = emptyEblanAction,
        swipeUp = emptyEblanAction,
        swipeDown = emptyEblanAction,
    )
}
