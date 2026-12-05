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

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.eblan.launcher.domain.model.application.EblanApplicationInfoGroup
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.folder.FolderPopup
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveFolderEblanApplicationInfoGridItemResult
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.search.SearchZeroState
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.shortcutconfig.EblanShortcutConfig
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.domain.model.widget.EblanAppWidgetProviderInfo
import com.eblan.launcher.feature.home.model.GridItemSource
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.ApplicationScreen
import com.eblan.launcher.feature.home.screen.application.folder.FolderApplicationScreen
import com.eblan.launcher.feature.home.screen.folder.FolderScreen
import com.eblan.launcher.feature.home.screen.resize.ResizeScreen
import com.eblan.launcher.feature.home.screen.shortcutconfig.ShortcutConfigScreen
import com.eblan.launcher.feature.home.screen.widget.AppWidgetScreen
import com.eblan.launcher.feature.home.screen.widget.WidgetScreen

@Composable
internal fun SharedTransitionScope.PagerScreenOverlays(
    // Screen Dimensions and Layout
    screenWidth: Int,
    screenHeight: Int,
    safeDrawingWidth: Int,
    safeDrawingHeight: Int,
    dockHeightPx: Int,
    pageIndicatorHeightPx: Int,
    paddingValues: PaddingValues,
    // Settings
    homeSettings: HomeSettings,
    folderSettings: FolderSettings,
    appDrawerSettings: AppDrawerSettings,
    searchSettings: SearchSettings,
    lockMovement: Boolean,
    animations: Boolean,
    textColor: TextColor,
    hasShortcutHostPermission: Boolean,
    // Data
    folderGridItemEntries: List<FolderEntry>,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    eblanAppWidgetProviderInfos: Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanAppWidgetProviderInfo>>>,
    eblanAppWidgetProviderInfosGroup: Map<String, List<EblanAppWidgetProviderInfo>>,
    eblanShortcutConfigs: Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanShortcutConfig>>>,
    folderPopups: Map<String, FolderPopup>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    iconPackFilePaths: Map<String, String?>,
    universalSearchResult: UniversalSearchResult,
    searchZeroState: SearchZeroState,
    getEblanApplicationInfosByTag: GetEblanApplicationInfosByTag,
    statusBarNotifications: Map<String, Int>,
    // State
    pagerScreenState: PagerScreenState,
    moveGridItemResult: MoveGridItemResult?,
    moveFolderEblanApplicationInfoGridItemResult: MoveFolderEblanApplicationInfoGridItemResult?,
    resizeGridItem: GridItem?,
    isVisibleOverlay: Boolean,
    // Callbacks - Data Management
    onResetGrid: () -> Unit,
    onResetFolderGridItemEntries: () -> Unit,
    onCloseFolderGridItemEntries: () -> Unit,
    onResetFolderEblanApplicationInfoEntries: () -> Unit,
    onCloseFolderEblanApplicationInfoEntries: () -> Unit,
    // Callbacks - Grid Item Actions
    onResizeGridItem: (
        gridItem: GridItem,
        columns: Int,
        rows: Int,
    ) -> Unit,
    onResizeCancel: () -> Unit,
    onResizeEnd: () -> Unit,
    onUpdateGridItemSource: (GridItemSource) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    // Callbacks - Folder Actions
    onResetGridAfterMoveFolder: () -> Unit,
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onDeleteFolderGridItemEntry: (FolderEntry) -> Unit,
    onUpsertFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
    onDeleteFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
    onMoveFolderGridItem: (
        columns: Int,
        rows: Int,
        folderGridItems: List<GridItem>,
        movingGridItem: GridItem,
        dragX: Int,
        dragY: Int,
        gridWidth: Int,
        gridHeight: Int,
        currentPage: Int,
    ) -> Unit,
    onMoveFolderGridItemOutsideFolder: (GridItem) -> Unit,
    onUpdateMoveFolderEblanApplicationInfoGridItemResult: (MoveFolderEblanApplicationInfoGridItemResult) -> Unit,
    onMoveFolderEblanApplicationInfoGridItem: (
        columns: Int,
        rows: Int,
        folderEblanApplicationInfoGridItems: List<FolderEblanApplicationInfoGridItem>,
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        dragX: Int,
        dragY: Int,
        gridWidth: Int,
        gridHeight: Int,
        currentPage: Int,
    ) -> Unit,
    onDragEndAfterMoveFolderEblanApplicationInfo: () -> Unit,
    onMoveFolderEblanApplicationInfoGridItemOutsideFolder: (
        folderId: String,
        isFolder: Boolean,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    // Callbacks - Search, Widget, and Shortcut Actions
    onGetEblanAppWidgetProviderInfosByLabel: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSaveSearchHistory: (String) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onGetEblanApplicationInfosByTagId: (Long?) -> Unit,
    onGetEblanShortcutConfigsByLabel: (String) -> Unit,
) {
    val isVisibleFolderGridItems = folderGridItemEntries.isNotEmpty()
    val isVisibleFolderEblanApplicationInfos = folderEblanApplicationInfoEntries.isNotEmpty()
    val isResizing = resizeGridItem != null

    if (isVisibleFolderGridItems) {
        folderGridItemEntries.forEach { currentFolderEntry ->
            FolderScreen(
                // Transition and Layout
                sharedTransitionScope = this,
                paddingValues = paddingValues,
                safeDrawingHeight = safeDrawingHeight,
                safeDrawingWidth = safeDrawingWidth,
                screenHeight = screenHeight,
                screenWidth = screenWidth,
                // Folder Content and Settings
                folderEntry = currentFolderEntry,
                folderGridItemEntries = folderGridItemEntries,
                gridItemSettings = homeSettings.gridItemSettings,
                folderCellWidth = folderSettings.folderCellWidth,
                folderCellHeight = folderSettings.folderCellHeight,
                folderPopups = folderPopups,
                iconPackFilePaths = iconPackFilePaths,
                statusBarNotifications = statusBarNotifications,
                // Appearance and Style
                animations = animations,
                systemTextColor = textColor,
                systemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
                folderBackgroundColor = folderSettings.folderBackgroundColor,
                folderCornerRadius = folderSettings.folderCornerRadius,
                customFolderBackgroundColor = folderSettings.customFolderBackgroundColor,
                folderBorderColor = folderSettings.folderBorderColor,
                customFolderBorderColor = folderSettings.customFolderBorderColor,
                folderBorderWidth = folderSettings.borderWidth,
                // Drag and Drop State
                drag = pagerScreenState.drag,
                moveGridItemResult = moveGridItemResult,
                isDragging = pagerScreenState.isDragging,
                dragIntOffset = pagerScreenState.dragIntOffset,
                lockMovement = lockMovement,
                // Overlay and Permission State
                isVisibleOverlay = isVisibleOverlay,
                hasShortcutHostPermission = hasShortcutHostPermission,
                showFolderGridItemMenu = pagerScreenState.showFolderGridItemMenu,
                // Folder Actions
                onCloseFolder = onDeleteFolderGridItemEntry,
                onDismiss = onCloseFolderGridItemEntries,
                onOpenAppDrawer = pagerScreenState::openApplicationScreen,
                onResetGrid = onResetGrid,
                onResetGridAfterMoveFolder = onResetGridAfterMoveFolder,
                onUpdateIsDragging = pagerScreenState::updateIsDragging,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onDismissFolderGridItemMenu = pagerScreenState::dismissFolderGridItemMenu,
                onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
                onDragFolderGridItem = pagerScreenState::dragFolderGridItem,
                onLongPressFolderGridItem = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                    pagerScreenState.longPressFolderGridItem(
                        // Item details
                        gridItem = gridItem,
                        imageBitmap = imageBitmap,
                        // Position and size
                        intOffset = intOffset,
                        intSize = intSize,
                        // Shared element
                        newSharedElementKey = sharedElementKey,
                        // Callbacks
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                        onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                    )
                },
                onMoveFolderGridItem = onMoveFolderGridItem,
                onMoveFolderGridItemOutsideFolder = { gridItem, sharedElementKey ->
                    pagerScreenState.moveFolderGridItemOutsideFolder(
                        // Item to move
                        gridItem = gridItem,
                        // New location
                        newSharedElementKey = sharedElementKey,
                        // Callbacks
                        onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
                    )
                },
            )
        }
    }

    if (pagerScreenState.showApplicationScreen) {
        ApplicationScreen(
            // Layout and Transition
            sharedTransitionScope = this,
            screenHeight = screenHeight,
            paddingValues = paddingValues,
            // Visual and Animation
            animations = animations,
            alpha = pagerScreenState.applicationScreenAlpha,
            systemTextColor = textColor,
            systemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
            // Application Data
            eblanApplicationInfoTags = eblanApplicationInfoTags,
            getEblanApplicationInfosByTag = getEblanApplicationInfosByTag,
            universalSearchResult = universalSearchResult,
            searchZeroState = searchZeroState,
            appDrawerSettings = appDrawerSettings,
            searchSettings = searchSettings,
            // Folder Settings
            folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
            folderCornerRadius = folderSettings.folderCornerRadius,
            folderBackgroundColor = folderSettings.folderBackgroundColor,
            customFolderBackgroundColor = folderSettings.customFolderBackgroundColor,
            folderBorderColor = folderSettings.folderBorderColor,
            customFolderBorderColor = folderSettings.customFolderBorderColor,
            folderBorderWidth = folderSettings.borderWidth,
            isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
            folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
            // Gesture and State
            isVisibleOverlay = isVisibleOverlay,
            isVisibleSearchScreen = pagerScreenState.showSearchScreen,
            swipeY = pagerScreenState.applicationScreenSwipeY.value,
            swipeYTargetValue = pagerScreenState.applicationScreenSwipeY.targetValue,
            drag = pagerScreenState.drag,
            // Actions and Callbacks
            onDismiss = pagerScreenState::dismissApplicationScreen,
            onDragEnd = pagerScreenState::handleOnDragEndApplicationScreen,
            onGetEblanApplicationInfosByTagId = onGetEblanApplicationInfosByTagId,
            onVerticalDrag = pagerScreenState::verticalDragApplicationScreen,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onTapSearchBar = pagerScreenState::openSearchScreen,
            onCloseSearchScreen = pagerScreenState::closeSearchScreen,
            onUpdateSearchQuery = onUpdateSearchQuery,
            onSaveSearchHistory = onSaveSearchHistory,
            onDeleteSearchHistory = onDeleteSearchHistory,
            onDragFolderEblanApplicationInfo = { folderId, movingGridItem ->
                pagerScreenState.dragFolderEblanApplicationInfo(
                    // Data
                    folderId = folderId,
                    gridItem = movingGridItem,
                    // Callbacks
                    onDragFolderEblanApplicationInfoToGrid = onDragFolderEblanApplicationInfo,
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                )
            },
            onDragApplicationInfo = { currentApplicationGridItem ->
                pagerScreenState.dragEblanApplicationInfo(
                    gridItem = currentApplicationGridItem,
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                )
            },
            onLongPressApplicationInfo = { eblanApplicationInfo, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.longPressEblanApplicationInfo(
                    // Application Info
                    eblanApplicationInfo = eblanApplicationInfo,
                    // Layout Bounds
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                )
            },
            onLongPressFolderApplicationInfo = { folderEblanApplicationInfo: FolderEblanApplicationInfo, imageBitmap: ImageBitmap, intOffset: IntOffset, intSize: IntSize, sharedElementKey: SharedElementKey ->
                pagerScreenState.longPressFolderEblanApplicationInfo(
                    // Target Data
                    folderEblanApplicationInfo = folderEblanApplicationInfo,
                    newSharedElementKey = sharedElementKey,
                    // Visual Data
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    // Callbacks
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                )
            },
            onLongPressPrivateSpaceApplicationInfoItem = { eblanApplicationInfo, intOffset, intSize ->
                pagerScreenState.longPressPrivateSpaceEblanApplicationInfoItem(
                    eblanApplicationInfo = eblanApplicationInfo,
                    intOffset = intOffset,
                    intSize = intSize,
                )
            },
            onTapFolderApplicationInfo = onUpsertFolderEblanApplicationInfoEntry,
        )
    }

    if (pagerScreenState.showWidgetScreen) {
        WidgetScreen(
            // Grid Configuration
            columns = homeSettings.columns,
            rows = homeSettings.rows,
            gridItemSettings = homeSettings.gridItemSettings,
            // Dimensions
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            paddingValues = paddingValues,
            // State
            alpha = pagerScreenState.widgetScreenAlpha,
            isVisibleOverlay = isVisibleOverlay,
            swipeY = pagerScreenState.widgetScreenSwipeY.value,
            eblanAppWidgetProviderInfos = eblanAppWidgetProviderInfos,
            // Interaction
            drag = pagerScreenState.drag,
            // Actions
            onDismiss = pagerScreenState::dismissWidgetScreen,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onVerticalDrag = pagerScreenState::verticalDragWidgetScreen,
            onDragEnd = pagerScreenState::handleOnDragEndWidgetScreen,
            onGetEblanAppWidgetProviderInfosByLabel = onGetEblanAppWidgetProviderInfosByLabel,
            onDragWidget = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragWidget(
                    // Drag details
                    gridItem = gridItem,
                    newSharedElementKey = sharedElementKey,
                    imageBitmap = imageBitmap,
                    intOffset = intOffset,
                    intSize = intSize,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                )
            },
        )
    }

    if (pagerScreenState.showShortcutConfigScreen) {
        ShortcutConfigScreen(
            // Configuration
            eblanShortcutConfigs = eblanShortcutConfigs,
            gridItemSettings = homeSettings.gridItemSettings,
            // Layout
            paddingValues = paddingValues,
            screenHeight = screenHeight,
            // State
            swipeY = pagerScreenState.shortcutConfigScreenSwipeY.value,
            alpha = pagerScreenState.shortcutConfigScreenAlpha,
            isVisibleOverlay = isVisibleOverlay,
            drag = pagerScreenState.drag,
            // Callbacks
            onDismiss = pagerScreenState::dismissShortcutConfigScreen,
            onGetEblanShortcutConfigsByLabel = onGetEblanShortcutConfigsByLabel,
            onVerticalDrag = pagerScreenState::verticalDragShortcutConfigScreen,
            onDragEnd = pagerScreenState::handleOnDragEndShortcutConfigScreen,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onDragShortcutConfig = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragShortcutConfig(
                    // Drag item details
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

    if (isResizing) {
        ResizeScreen(
            // Layout
            paddingValues = paddingValues,
            // Content
            dockHeightPx = dockHeightPx,
            pageIndicatorHeightPx = pageIndicatorHeightPx,
            columns = homeSettings.columns,
            rows = homeSettings.rows,
            gridItemTextColor = homeSettings.gridItemSettings.textColor,
            gridItemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
            gridItemBackgroundColor = homeSettings.gridItemSettings.backgroundColor,
            gridItemCustomBackgroundColor = homeSettings.gridItemSettings.customBackgroundColor,
            dockColumns = homeSettings.dockColumns,
            dockRows = homeSettings.dockRows,
            dockGridItemTextColor = homeSettings.dockGridItemSettings.textColor,
            dockGridItemCustomTextColor = homeSettings.dockGridItemSettings.customTextColor,
            dockGridItemBackgroundColor = homeSettings.dockGridItemSettings.backgroundColor,
            dockGridItemCustomBackgroundColor = homeSettings.dockGridItemSettings.customBackgroundColor,
            resizeGridItem = resizeGridItem,
            // Appearance
            textColor = textColor,
            lockMovement = lockMovement,
            // Callbacks
            onResizeCancel = onResizeCancel,
            onResizeEnd = onResizeEnd,
            onResizeGridItem = onResizeGridItem,
        )
    }

    if (isVisibleFolderEblanApplicationInfos) {
        folderEblanApplicationInfoEntries.forEach { currentFolderEntry ->
            FolderApplicationScreen(
                // Core State and Layout
                sharedTransitionScope = this,
                folderEntry = currentFolderEntry,
                paddingValues = paddingValues,
                safeDrawingHeight = safeDrawingHeight,
                safeDrawingWidth = safeDrawingWidth,
                isVisibleOverlay = isVisibleOverlay,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                // Folder Content and Appearance
                folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                animations = animations,
                systemTextColor = textColor,
                systemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                folderBackgroundColor = folderSettings.folderBackgroundColor,
                customFolderBackgroundColor = folderSettings.customFolderBackgroundColor,
                folderBorderColor = folderSettings.folderBorderColor,
                customFolderBorderColor = folderSettings.customFolderBorderColor,
                folderBorderWidth = folderSettings.borderWidth,
                gridItemSettings = appDrawerSettings.gridItemSettings,
                folderCornerRadius = folderSettings.folderCornerRadius,
                folderCellWidth = folderSettings.folderCellWidth,
                folderCellHeight = folderSettings.folderCellHeight,
                iconPackFilePaths = getEblanApplicationInfosByTag.iconPackFilePaths,
                // Drag and Drop State
                moveFolderEblanApplicationInfoGridItemResult = moveFolderEblanApplicationInfoGridItemResult,
                drag = pagerScreenState.drag,
                isDragging = pagerScreenState.isDragging,
                lockMovement = lockMovement,
                dragIntOffset = pagerScreenState.dragIntOffset,
                showFolderEblanApplicationInfoGridItemMenu = pagerScreenState.showFolderEblanApplicationInfoGridItemMenu,
                // Actions and Callbacks
                onUpsertFolderEblanApplicationInfoEntry = onUpsertFolderEblanApplicationInfoEntry,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onMoveFolderEblanApplicationInfoGridItem = onMoveFolderEblanApplicationInfoGridItem,
                onDismissFolderEblanApplicationGridItemPopup = pagerScreenState::dismissFolderEblanApplicationInfoGridItemMenu,
                onResetGrid = onResetGrid,
                onResetGridAfterMoveFolderEblanApplicationInfo = onDragEndAfterMoveFolderEblanApplicationInfo,
                onUpdateIsDragging = pagerScreenState::updateIsDragging,
                onMoveFolderEblanApplicationInfoGridItemOutsideFolder = { folderId, isFolder, movingGridItem ->
                    pagerScreenState.moveFolderEblanApplicationInfoGridItemOutsideFolder(
                        // Grid Items
                        folderId = folderId,
                        isFolder = isFolder,
                        movingGridItem = movingGridItem,
                        // Actions
                        onMoveFolderEblanApplicationInfoGridItemOutsideFolder = onMoveFolderEblanApplicationInfoGridItemOutsideFolder,
                    )
                },
                onLongPressFolderEblanApplicationInfoGridItem = { folderEblanApplicationInfoGridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                    pagerScreenState.longPressFolderEblanApplicationInfoGridItem(
                        // Item
                        folderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem,
                        // Visuals
                        newSharedElementKey = sharedElementKey,
                        imageBitmap = imageBitmap,
                        // Layout
                        intOffset = intOffset,
                        intSize = intSize,
                        // Callbacks
                        onUpdateMoveFolderEblanApplicationInfoGridItemResult = onUpdateMoveFolderEblanApplicationInfoGridItemResult,
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    )
                },
                onDragFolderEblanApplicationInfoGridItem = pagerScreenState::dragFolderEblanApplicationInfoGridItem,
                onCloseFolder = onDeleteFolderEblanApplicationInfoEntry,
                onDismiss = {
                    onCloseFolderEblanApplicationInfoEntries()

                    pagerScreenState.dismissApplicationScreen()
                },
                onTapFolderEblanApplicationInfoItem = onUpsertFolderEblanApplicationInfoEntry,
            )
        }
    }

    if (pagerScreenState.eblanApplicationInfoGroup != null) {
        AppWidgetScreen(
            // Data
            eblanApplicationInfoGroup = pagerScreenState.eblanApplicationInfoGroup,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            // Grid
            columns = homeSettings.columns,
            rows = homeSettings.rows,
            gridItemSettings = homeSettings.gridItemSettings,
            // Layout
            paddingValues = paddingValues,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            // Interaction
            swipeY = pagerScreenState.appWidgetScreenSwipeY.value,
            isVisibleOverlay = isVisibleOverlay,
            // Callbacks
            onDismiss = pagerScreenState::dismissAppWidgetScreen,
            onVerticalDrag = pagerScreenState::verticalDragAppWidgetScreen,
            onDragEnd = pagerScreenState::handleOnDragEndAppWidgetScreen,
            onDragAppWidget = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                pagerScreenState.dragAppWidget(
                    // Widget details
                    gridItem = gridItem,
                    imageBitmap = imageBitmap,
                    // Drag position and size
                    intOffset = intOffset,
                    intSize = intSize,
                    // Shared element
                    newSharedElementKey = sharedElementKey,
                    // Callbacks
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                    onResetFolderGridItemEntries = onResetFolderGridItemEntries,
                    onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
                )
            },
        )
    }
}

@Composable
internal fun SharedTransitionScope.OverlayImage(
    // Overlay Image
    overlayImageBitmap: ImageBitmap?,
    overlayIntOffset: IntOffset?,
    overlayIntSize: IntSize?,
    // Overlay State
    isVisibleOverlay: Boolean,
    animations: Boolean,
    // Screen Dimensions
    screenWidth: Int,
    // Shared Element
    sharedElementKey: SharedElementKey?,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onResetOverlay: () -> Unit,
) {
    if (overlayImageBitmap == null ||
        sharedElementKey == null ||
        overlayIntOffset == null ||
        overlayIntSize == null
    ) {
        return
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val size = with(density) {
        DpSize(width = overlayIntSize.width.toDp(), height = overlayIntSize.height.toDp())
    }

    LaunchedEffect(isVisibleOverlay) {
        if (!isVisibleOverlay) {
            onResetOverlay()
        }
    }

    Image(
        modifier = modifier
            .offset {
                when (layoutDirection) {
                    LayoutDirection.Ltr -> overlayIntOffset

                    LayoutDirection.Rtl -> IntOffset(
                        x = screenWidth - overlayIntSize.width - overlayIntOffset.x,
                        y = overlayIntOffset.y,
                    )
                }
            }
            .size(size)
            .run {
                if (animations) {
                    sharedElementWithCallerManagedVisibility(
                        rememberSharedContentState(sharedElementKey),
                        visible = isVisibleOverlay,
                    )
                } else {
                    this
                }
            },
        bitmap = overlayImageBitmap,
        contentDescription = null,
    )
}
