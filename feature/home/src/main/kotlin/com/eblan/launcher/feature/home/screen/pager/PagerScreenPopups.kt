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
package com.eblan.launcher.feature.home.screen.pager

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfoByGroup
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.widget.EblanAppWidgetProviderInfo
import com.eblan.launcher.feature.home.model.GridItemSource
import com.eblan.launcher.feature.home.screen.application.ApplicationInfoPopup
import com.eblan.launcher.feature.home.screen.application.PrivateApplicationInfoPopup
import com.eblan.launcher.feature.home.screen.application.folder.FolderApplicationInfoGridItemPopup
import com.eblan.launcher.feature.home.screen.application.folder.FolderApplicationInfoPopup
import com.eblan.launcher.feature.home.screen.folder.FolderGridItemPopup

@Composable
internal fun PagerScreenPopups(
    // Settings and System Features
    homeSettings: HomeSettings,
    appDrawerSettings: AppDrawerSettings,
    hasSystemFeatureAppWidgets: Boolean,
    hasShortcutHostPermission: Boolean,
    lockMovement: Boolean,
    // Data
    gridItems: List<GridItem>,
    eblanAppWidgetProviderInfosGroup: Map<String, List<EblanAppWidgetProviderInfo>>,
    eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
    // State
    pagerScreenState: PagerScreenState,
    isVisibleOverlay: Boolean,
    // Layout
    paddingValues: PaddingValues,
    // Callbacks - Data Management
    onResetGrid: () -> Unit,
    onResetFolderGridItemEntries: () -> Unit,
    onCloseFolderGridItemEntries: () -> Unit,
    onResetFolderEblanApplicationInfoEntries: () -> Unit,
    onCloseFolderEblanApplicationInfoEntries: () -> Unit,
    // Callbacks - Grid Item Actions
    onDeleteGridItem: (GridItem) -> Unit,
    onEditGridItem: (String) -> Unit,
    onUpdateResizeGridItem: (GridItem) -> Unit,
    onUpdateGridItemSource: (GridItemSource) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    // Callbacks - Folder and Application Info Actions
    onEditFolderApplicationInfo: (String) -> Unit,
    onDeleteFolderEblanApplicationInfoGridItems: (String) -> Unit,
    onEditApplicationInfo: (
        serialNumber: Long,
        componentName: String,
    ) -> Unit,
    // Callbacks - Page and General UI
    onEditPage: (
        gridItems: List<GridItem>,
        associate: Associate,
    ) -> Unit,
    onSettings: () -> Unit,
) {
    val hasMenuGeometry =
        pagerScreenState.menuIntOffset != null && pagerScreenState.menuIntSize != null

    val isVisibleGridItemMenu =
        pagerScreenState.selectedGridItem != null &&
            pagerScreenState.showGridItemMenu &&
            hasMenuGeometry

    val isVisibleSettingsMenu =
        pagerScreenState.showSettingsMenu && pagerScreenState.settingsMenuIntOffset != null

    val isVisibleFolderGridItemMenu =
        pagerScreenState.selectedGridItem != null &&
            pagerScreenState.showFolderGridItemMenu &&
            hasMenuGeometry

    val isVisibleEblanApplicationInfoMenu =
        pagerScreenState.showEblanApplicationInfoMenu &&
            pagerScreenState.selectedEblanApplicationInfo != null &&
            hasMenuGeometry

    val isVisiblePrivateEblanApplicationInfoMenu =
        pagerScreenState.showPrivateEblanApplicationInfoMenu &&
            pagerScreenState.selectedEblanApplicationInfo != null &&
            hasMenuGeometry

    val isVisibleFolderEblanApplicationInfoMenu =
        pagerScreenState.showFolderEblanApplicationInfoMenu &&
            pagerScreenState.selectedFolderEblanApplicationInfo != null &&
            hasMenuGeometry

    val isVisibleFolderEblanApplicationInfoGridItemMenu =
        pagerScreenState.selectedFolderEblanApplicationInfoGridItem != null &&
            pagerScreenState.showFolderEblanApplicationInfoGridItemMenu &&
            hasMenuGeometry

    if (isVisibleGridItemMenu) {
        GridItemPopup(
            // Grid Item Details
            gridItem = pagerScreenState.selectedGridItem,
            gridItemSettings = when (pagerScreenState.selectedGridItem?.associate) {
                Associate.Dock -> homeSettings.dockGridItemSettings
                else -> homeSettings.gridItemSettings
            },
            isCloseGridItemPopup = pagerScreenState.isCloseGridItemMenu,
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            isVisibleOverlay = isVisibleOverlay,
            paddingValues = paddingValues,
            // Shortcut and Widget Data
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            hasShortcutHostPermission = hasShortcutHostPermission,
            lockMovement = lockMovement,
            // Callbacks
            onDeleteGridItem = onDeleteGridItem,
            onDismissRequest = pagerScreenState::dismissGridItemMenu,
            onEdit = { id ->
                onResetGrid()

                onEditGridItem(id)
            },
            onResize = onUpdateResizeGridItem,
            onWidgets = pagerScreenState::openAppWidgetScreen,
            onDragShortcutInfo = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragShortcutInfoFromGridItemMenu(
                    // Drag source information
                    gridItem = gridItem,
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                )
            },
        )
    }

    if (isVisibleSettingsMenu) {
        SettingsPopup(
            // Content
            gridItems = gridItems,
            // State
            hasSystemFeatureAppWidgets = hasSystemFeatureAppWidgets,
            isEnableDock = homeSettings.enableDock,
            lockMovement = lockMovement,
            popupSettingsIntOffset = pagerScreenState.settingsMenuIntOffset,
            // Actions
            onDismissRequest = pagerScreenState::dismissSettingsMenu,
            onEditPage = onEditPage,
            onSettings = onSettings,
            onShortcutConfigActivities = pagerScreenState::openShortcutConfigScreen,
            onWidgets = pagerScreenState::openWidgetScreen,
        )
    }

    if (isVisibleFolderGridItemMenu) {
        FolderGridItemPopup(
            // Grid Item
            gridItemSettings = homeSettings.gridItemSettings,
            folderGridItem = pagerScreenState.selectedGridItem,
            // Permission and Visibility
            hasShortcutHostPermission = hasShortcutHostPermission,
            isVisibleOverlay = isVisibleOverlay,
            isCloseFolderGridItemPopup = pagerScreenState.isCloseFolderGridItemMenu,
            lockMovement = lockMovement,
            // Popup Layout
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            paddingValues = paddingValues,
            // Widget and Shortcut Data
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            // Actions
            onDeleteGridItem = onDeleteGridItem,
            onDismissRequest = pagerScreenState::dismissFolderGridItemMenu,
            onDismissScreen = onCloseFolderGridItemEntries,
            onEdit = { id ->
                onResetGrid()

                onEditGridItem(id)
            },
            onWidgets = pagerScreenState::openAppWidgetScreen,
            onDragShortcutInfo = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragShortcutInfoFromFolderGridItemMenu(
                    // Grid item details
                    gridItem = gridItem,
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    // Shared element key
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                    onResetFolderGridItemEntries = onResetFolderGridItemEntries,
                )
            },
        )
    }

    if (isVisibleEblanApplicationInfoMenu) {
        ApplicationInfoPopup(
            // Application Data
            eblanApplicationInfo = pagerScreenState.selectedEblanApplicationInfo,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            // Settings and State
            gridItemSettings = appDrawerSettings.gridItemSettings,
            hasShortcutHostPermission = hasShortcutHostPermission,
            isVisibleOverlay = isVisibleOverlay,
            isCloseEblanApplicationInfoMenu = pagerScreenState.isCloseEblanApplicationInfoMenu,
            lockMovement = lockMovement,
            // Layout and Positioning
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            paddingValues = paddingValues,
            // Callbacks
            onDismissRequest = pagerScreenState::dismissEblanApplicationInfoMenu,
            onDismissScreen = pagerScreenState::dismissApplicationScreen,
            onEditApplicationInfo = onEditApplicationInfo,
            onWidgets = pagerScreenState::openAppWidgetScreen,
            onDragShortcutInfo = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragShortcutInfoFromApplicationMenu(
                    // Drag information
                    gridItem = gridItem,
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                )
            },
        )
    }

    if (isVisiblePrivateEblanApplicationInfoMenu) {
        PrivateApplicationInfoPopup(
            // Application Info
            eblanApplicationInfo = pagerScreenState.selectedEblanApplicationInfo,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            hasShortcutHostPermission = hasShortcutHostPermission,
            // Popup Layout
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            paddingValues = paddingValues,
            isClosePrivateEblanApplicationInfoMenu = pagerScreenState.isClosePrivateEblanApplicationInfoMenu,
            // Callbacks
            onDismissRequest = pagerScreenState::dismissPrivateEblanApplicationInfoMenu,
            onDismissScreen = pagerScreenState::dismissApplicationScreen,
            onEditApplicationInfo = onEditApplicationInfo,
        )
    }

    if (isVisibleFolderEblanApplicationInfoMenu) {
        FolderApplicationInfoPopup(
            // Application Info
            folderEblanApplicationInfoId = pagerScreenState.selectedFolderEblanApplicationInfo?.id,
            isCloseFolderEblanApplicationInfoMenu = pagerScreenState.isCloseFolderEblanApplicationInfoMenu,
            // Layout and Positioning
            paddingValues = paddingValues,
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            // Actions
            onDismissRequest = pagerScreenState::dismissFolderEblanApplicationMenu,
            onEditFolderApplicationInfo = onEditFolderApplicationInfo,
            onDeleteFolderEblanApplicationInfoGridItems = onDeleteFolderEblanApplicationInfoGridItems,
        )
    }

    if (isVisibleFolderEblanApplicationInfoGridItemMenu) {
        FolderApplicationInfoGridItemPopup(
            // Folder Data
            folderEblanApplicationInfoGridItem = pagerScreenState.selectedFolderEblanApplicationInfoGridItem,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            gridItemSettings = appDrawerSettings.gridItemSettings,
            // Popup Configuration
            popupIntOffset = pagerScreenState.menuIntOffset,
            popupIntSize = pagerScreenState.menuIntSize,
            paddingValues = paddingValues,
            hasShortcutHostPermission = hasShortcutHostPermission,
            isVisibleOverlay = isVisibleOverlay,
            isCloseFolderEblanApplicationInfoGridItemMenu = pagerScreenState.isCloseFolderEblanApplicationInfoGridItemMenu,
            lockMovement = lockMovement,
            // Actions
            onDismissRequest = pagerScreenState::dismissFolderEblanApplicationInfoGridItemMenu,
            onDismissScreen = {
                onCloseFolderEblanApplicationInfoEntries()

                pagerScreenState.dismissApplicationScreen()
            },
            onEditFolderApplicationInfo = onEditFolderApplicationInfo,
            onEditApplicationInfo = onEditApplicationInfo,
            onWidgets = pagerScreenState::openAppWidgetScreen,
            onDeleteFolderEblanApplicationInfoGridItems = onDeleteFolderEblanApplicationInfoGridItems,
            onDragShortcutInfo = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragShortcutInfoFromFolderApplicationGridItemMenu(
                    // Grid item details
                    gridItem = gridItem,
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    // Shared element key
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                    onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
                )
            },
        )
    }
}
