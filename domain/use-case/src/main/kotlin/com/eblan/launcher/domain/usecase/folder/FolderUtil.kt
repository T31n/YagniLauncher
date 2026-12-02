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

import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoWrapper
import com.eblan.launcher.domain.usecase.util.getGridDimension
import com.eblan.launcher.domain.usecase.util.getGridItemsByPage
import com.eblan.launcher.domain.usecase.util.getPreviewFolderGridItems

/** Reorders a folder child list by mapping pixel drag coordinates to a target index on the page. */
internal fun <T> List<T>.reorderFolderItemByDrag(
    movingItemId: String,
    idSelector: (T) -> String,
    columns: Int,
    rows: Int,
    dragX: Int,
    dragY: Int,
    gridWidth: Int,
    gridHeight: Int,
    currentPage: Int,
): List<T> {
    if (isEmpty() || columns <= 0 || rows <= 0) return this

    val cellWidth = gridWidth / columns
    val cellHeight = gridHeight / rows
    if (cellWidth <= 0 || cellHeight <= 0) return this

    val targetColumn = dragX / cellWidth
    val targetRow = dragY / cellHeight
    val targetIndex = currentPage * (columns * rows) + targetRow * columns + targetColumn

    val updatedItems = toMutableList()
    val movingIndex = updatedItems.indexOfFirst { currentItem ->
        idSelector(currentItem) == movingItemId
    }

    if (movingIndex != -1) {
        updatedItems.add(
            targetIndex.coerceIn(0, updatedItems.lastIndex),
            updatedItems.removeAt(movingIndex),
        )
    }

    return updatedItems
}

/** Converts a stored folder record to its folder-grid-item representation. */
private fun FolderEblanApplicationInfo.asFolderEblanApplicationInfoGridItem(): FolderEblanApplicationInfoGridItem = FolderEblanApplicationInfoGridItem(
    id = id,
    data = FolderEblanApplicationInfoGridItemData.Folder(
        icon = icon,
        label = label,
        index = index,
        folderIndex = folderIndex,
        folderId = folderId,
    ),
)

/** Converts a stored application record to its folder-grid-item representation. */
private fun EblanApplicationInfo.asFolderEblanApplicationInfoGridItem(): FolderEblanApplicationInfoGridItem = FolderEblanApplicationInfoGridItem(
    id = "$componentName $serialNumber",
    data = FolderEblanApplicationInfoGridItemData.ApplicationInfo(
        componentName = componentName,
        serialNumber = serialNumber,
        packageName = packageName,
        icon = icon,
        label = label,
        customIcon = customIcon,
        customLabel = customLabel,
        isHidden = isHidden,
        firstInstallTime = firstInstallTime,
        lastUpdateTime = lastUpdateTime,
        flags = flags,
        folderIndex = folderIndex,
        folderId = folderId,
    ),
)

/** Builds a preview popup for each stored folder and indexes the results by folder ID. */
internal suspend fun List<FolderEblanApplicationInfoWrapper>.asPreviewFolderEblanApplicationInfos(
    maxFolderColumns: Int,
    maxFolderRows: Int,
): Map<String, FolderEblanApplicationInfoPopup> = associate { currentFolderEblanApplicationInfoWrapper ->
    currentFolderEblanApplicationInfoWrapper.folderEblanApplicationInfo.id to
        currentFolderEblanApplicationInfoWrapper.asPreviewFolderEblanApplicationInfo(
            maxFolderColumns = maxFolderColumns,
            maxFolderRows = maxFolderRows,
        )
}

/** Converts an application-folder wrapper into a popup with its nested folder contents. */
private suspend fun FolderEblanApplicationInfoWrapper.asPreviewFolderEblanApplicationInfo(
    maxFolderColumns: Int,
    maxFolderRows: Int,
): FolderEblanApplicationInfoPopup {
    val folderEblanApplicationInfoGridItems = (
        folderEblanApplicationInfos.map { currentFolderEblanApplicationInfo ->
            currentFolderEblanApplicationInfo.asFolderEblanApplicationInfoGridItem()
        } + eblanApplicationInfos.map { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.asFolderEblanApplicationInfoGridItem()
        }
        ).sortedBy { currentFolderEblanApplicationInfoGridItem ->
        when (val currentFolderEblanApplicationInfoGridItemData = currentFolderEblanApplicationInfoGridItem.data) {
            is FolderEblanApplicationInfoGridItemData.ApplicationInfo ->
                currentFolderEblanApplicationInfoGridItemData.folderIndex

            is FolderEblanApplicationInfoGridItemData.Folder ->
                currentFolderEblanApplicationInfoGridItemData.folderIndex
        }
    }

    val (columns, rows) = getGridDimension(
        count = folderEblanApplicationInfoGridItems.size,
        maxFolderColumns = maxFolderColumns,
        maxFolderRows = maxFolderRows,
    )

    val folderEblanApplicationInfoGridItemsByPage =
        folderEblanApplicationInfoGridItems.getGridItemsByPage(
            columns = columns,
            rows = rows,
        )

    val previewFolderEblanApplicationInfoGridItems = getPreviewFolderGridItems(
        columns = columns,
        rows = rows,
        gridItems = folderEblanApplicationInfoGridItems,
    )

    return FolderEblanApplicationInfoPopup(
        folderEblanApplicationInfo = folderEblanApplicationInfo,
        previewFolderEblanApplicationInfoGridItems = previewFolderEblanApplicationInfoGridItems,
        folderEblanApplicationInfoGridItems = folderEblanApplicationInfoGridItems,
        folderEblanApplicationInfoGridItemsByPage = folderEblanApplicationInfoGridItemsByPage,
        columns = columns,
        rows = rows,
    )
}
