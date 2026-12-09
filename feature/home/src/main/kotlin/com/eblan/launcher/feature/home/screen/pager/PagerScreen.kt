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

import android.content.ClipDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.UserHandle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.domain.grid.getDockHeight
import com.eblan.launcher.domain.grid.getPageIndicatorHeight
import com.eblan.launcher.domain.model.application.EblanApplicationInfoGroup
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.folder.FolderPopup
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveFolderEblanApplicationInfoGridItemResult
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.PinItemRequestType
import com.eblan.launcher.domain.model.search.SearchZeroState
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.shortcutconfig.EblanShortcutConfig
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfoByGroup
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.domain.model.userdata.GestureSettings
import com.eblan.launcher.domain.model.userdata.HomeSettings
import com.eblan.launcher.domain.model.userdata.PageIndicatorType
import com.eblan.launcher.domain.model.userdata.ScreenOrientation
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.domain.model.widget.EblanAppWidgetProviderInfo
import com.eblan.launcher.feature.home.component.GridLayout
import com.eblan.launcher.feature.home.component.HomeHandler
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.PageIndicator
import com.eblan.launcher.feature.home.component.SparkleGridLayout
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.pagerTransitionEffect
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.GridItemSource
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.pager.griditem.InteractiveGridItem
import com.eblan.launcher.feature.home.util.calculatePage
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.feature.home.util.getTextColor
import com.eblan.launcher.platform.service.EblanNotificationListenerService
import com.eblan.launcher.platform.usermanager.AndroidUserManagerWrapper
import com.eblan.launcher.ui.local.LocalAppWidgetHost
import com.eblan.launcher.ui.local.LocalAppWidgetManager
import com.eblan.launcher.ui.local.LocalImageSerializer
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalPinItemRequest
import com.eblan.launcher.ui.local.LocalUserManager
import com.eblan.launcher.ui.settings.produceIsNotificationAccessGrantedState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun PagerScreen(
    // Screen Dimensions
    screenWidth: Int,
    screenHeight: Int,
    // Settings
    homeSettings: HomeSettings,
    folderSettings: FolderSettings,
    appDrawerSettings: AppDrawerSettings,
    searchSettings: SearchSettings,
    gestureSettings: GestureSettings,
    syncData: Boolean,
    lockMovement: Boolean,
    animations: Boolean,
    textColor: TextColor,
    // System Features
    hasSystemFeatureAppWidgets: Boolean,
    hasShortcutHostPermission: Boolean,
    // Data
    gridItems: List<GridItem>,
    gridItemsByPage: Map<Int, List<GridItem>>,
    dockGridItemsByPage: Map<Int, List<GridItem>>,
    folderGridItemEntries: List<FolderEntry>,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    eblanApplicationInfoTagsFlow: StateFlow<List<EblanApplicationInfoTag>>,
    eblanAppWidgetProviderInfosFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanAppWidgetProviderInfo>>>>,
    eblanAppWidgetProviderInfosGroup: Map<String, List<EblanAppWidgetProviderInfo>>,
    eblanShortcutConfigsFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanShortcutConfig>>>>,
    eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
    folderPopups: Map<String, FolderPopup>,
    folderEblanApplicationInfoPopupsFlow: StateFlow<Map<String, FolderEblanApplicationInfoPopup>>,
    iconPackFilePaths: Map<String, String?>,
    universalSearchResultFlow: StateFlow<UniversalSearchResult>,
    searchZeroStateFlow: StateFlow<SearchZeroState>,
    getEblanApplicationInfosByTagFlow: StateFlow<GetEblanApplicationInfosByTag>,
    // State
    configureResultCode: Int?,
    moveGridItemResult: MoveGridItemResult?,
    moveFolderEblanApplicationInfoGridItemResult: MoveFolderEblanApplicationInfoGridItemResult?,
    pinGridItem: GridItem?,
    resizeGridItem: GridItem?,
    gridItemSource: GridItemSource?,
    isVisibleOverlay: Boolean,
    // Layout
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    // Callbacks - Data Management
    onStartSyncData: () -> Unit,
    onStopSyncData: () -> Unit,
    onResetGrid: () -> Unit,
    onResetConfigureResultCode: () -> Unit,
    onResetPinGridItem: () -> Unit,
    onResetFolderGridItemEntries: () -> Unit,
    onCloseFolderGridItemEntries: () -> Unit,
    onResetFolderEblanApplicationInfoEntries: () -> Unit,
    onCloseFolderEblanApplicationInfoEntries: () -> Unit,
    // Callbacks - Grid Item Actions
    onDeleteGridItem: (GridItem) -> Unit,
    onResetGridAfterDeleteGridItem: (GridItem) -> Unit,
    onUpdateGridItemsAfterMove: (MoveGridItemResult) -> Unit,
    onEditGridItem: (String) -> Unit,
    onMoveGridItem: (
        movingGridItem: GridItem,
        x: Int,
        y: Int,
        columns: Int,
        rows: Int,
        gridWidth: Int,
        gridHeight: Int,
    ) -> Unit,
    onCancelPendingMoveGridItem: () -> Unit,
    onResizeGridItem: (
        gridItem: GridItem,
        columns: Int,
        rows: Int,
    ) -> Unit,
    onResizeCancel: () -> Unit,
    onResizeEnd: () -> Unit,
    onUpdateResizeGridItem: (GridItem) -> Unit,
    onUpdateGridItemSource: (GridItemSource) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    onUpdateGridItemsAfterMoveNewFolder: (
        folderGridItems: List<GridItem>,
        moveGridItemResult: MoveGridItemResult,
    ) -> Unit,
    onUpdateShortcutConfigIntoShortcutInfoGridItem: (
        moveGridItemResult: MoveGridItemResult,
        pinItemRequestType: PinItemRequestType.ShortcutInfo,
    ) -> Unit,
    onUpdateShortcutConfigGridItem: (
        moveGridItemResult: MoveGridItemResult,
        shortcutIntentName: String?,
        shortcutIntentIcon: ByteArray?,
        shortcutIntentUri: String?,
    ) -> Unit,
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
    onShowFolderWhenDragging: (
        folderEntry: FolderEntry,
        movingGridItem: GridItem,
    ) -> Unit,
    onEditFolderApplicationInfo: (String) -> Unit,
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
    onDeleteFolderEblanApplicationInfoGridItems: (String) -> Unit,
    // Callbacks - Application Info Actions
    onEditApplicationInfo: (
        serialNumber: Long,
        componentName: String,
    ) -> Unit,
    onPackageRemoved: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageAdded: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onShortcutsChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    // Callbacks - Page and Widget Actions
    onEditPage: (
        gridItems: List<GridItem>,
        associate: Associate,
    ) -> Unit,
    onGetEblanAppWidgetProviderInfosByLabel: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSaveSearchHistory: (String) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onGetEblanApplicationInfosByTagId: (Long?) -> Unit,
    onGetEblanShortcutConfigsByLabel: (String) -> Unit,
    onGetPinGridItem: (PinItemRequestType) -> Unit,
    // Callbacks - General UI
    onSettings: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val androidLauncherAppsWrapper = LocalLauncherApps.current
    val view = LocalView.current
    val activity = LocalActivity.current as ComponentActivity
    val density = LocalDensity.current
    val context = LocalContext.current
    val androidUserManagerWrapper = LocalUserManager.current
    val androidImageSerializer = LocalImageSerializer.current
    val androidAppWidgetManagerWrapper = LocalAppWidgetManager.current
    val androidAppWidgetHostWrapper = LocalAppWidgetHost.current

    val scope = rememberCoroutineScope()

    val pagerScreenState = rememberPagerScreenState(
        // Settings
        gestureSettings = gestureSettings,
        wallpaperScroll = homeSettings.wallpaperScroll,
        lockMovement = lockMovement,
        pageCount = homeSettings.pageCount,
        infiniteScroll = homeSettings.infiniteScroll,
        initialPage = homeSettings.initialPage,
        dockInfiniteScroll = homeSettings.dockInfiniteScroll,
        dockInitialPage = homeSettings.dockInitialPage,
        dockPageCount = homeSettings.dockPageCount,
        // Dimensions
        screenHeight = screenHeight,
        // Callbacks
        onGetPinGridItem = onGetPinGridItem,
        onResetPinGridItem = onResetPinGridItem,
    )

    val leftPadding = with(density) {
        paddingValues.calculateLeftPadding(layoutDirection).roundToPx()
    }

    val rightPadding = with(density) {
        paddingValues.calculateRightPadding(layoutDirection).roundToPx()
    }

    val topPadding = with(density) {
        paddingValues.calculateTopPadding().roundToPx()
    }

    val bottomPadding = with(density) {
        paddingValues.calculateBottomPadding().roundToPx()
    }

    val horizontalPadding = leftPadding + rightPadding

    val verticalPadding = topPadding + bottomPadding

    val safeDrawingWidth = screenWidth - horizontalPadding

    val safeDrawingHeight = screenHeight - verticalPadding

    val pageIndicatorHeight = getPageIndicatorHeight(homeSettings.pageIndicatorType).dp

    val pageIndicatorHeightPx = with(density) {
        pageIndicatorHeight.roundToPx()
    }

    val dockHeightPx = getDockHeight(
        enableDock = homeSettings.enableDock,
        rows = homeSettings.rows,
        dockRows = homeSettings.dockRows,
        availableHeight = safeDrawingHeight - pageIndicatorHeightPx,
    )

    val dockHeight = with(density) {
        dockHeightPx.toDp()
    }

    val dockTopLeft = safeDrawingHeight - dockHeightPx

    val gridHeight = safeDrawingHeight - pageIndicatorHeightPx - dockHeightPx

    val currentGridItemSource = rememberUpdatedState(gridItemSource)
    val currentIsVisibleOverlay = rememberUpdatedState(isVisibleOverlay)
    val currentMoveGridItemResult = rememberUpdatedState(moveGridItemResult)
    val hasFolderGridItemEntries = rememberUpdatedState(folderGridItemEntries.isNotEmpty())
    val sharedTransitionLayoutCoordinatesHolder = remember { LayoutCoordinatesHolder() }

    val appWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { currentActivityResult ->
        handleAppWidgetLauncherResult(
            // Result and Manager
            androidAppWidgetManagerWrapper = androidAppWidgetManagerWrapper,
            moveGridItemResult = currentMoveGridItemResult.value,
            result = currentActivityResult,
            lastAppWidgetId = pagerScreenState.lastAppWidgetId,
            // Screen and Grid Configuration
            columns = homeSettings.columns,
            density = density,
            rows = homeSettings.rows,
            safeDrawingWidth = safeDrawingWidth,
            safeDrawingHeight = safeDrawingHeight,
            dockHeightPx = dockHeightPx,
            pageIndicatorHeightPx = pageIndicatorHeightPx,
            // Callbacks
            onUpdateWidgetGridItem = pagerScreenState::updateWidgetGridItem,
            onResetGridAfterDeleteGridItem = onResetGridAfterDeleteGridItem,
            onUpdateLastAppWidgetId = pagerScreenState::updateLastAppWidgetId,
        )
    }

    val shortcutConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { currentActivityResult ->
        scope.launch {
            handleShortcutConfigLauncherResult(
                // Result Parameters
                result = currentActivityResult,
                moveGridItemResult = currentMoveGridItemResult.value,
                // Dependencies
                androidImageSerializer = androidImageSerializer,
                // Callbacks
                onDeleteGridItem = onResetGridAfterDeleteGridItem,
                onUpdateShortcutConfigGridItem = onUpdateShortcutConfigGridItem,
            )
        }
    }

    val shortcutConfigIntentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { currentActivityResult ->
        scope.launch {
            handleShortcutConfigIntentSenderLauncherResult(
                // Results
                moveGridItemResult = currentMoveGridItemResult.value,
                result = currentActivityResult,
                // Dependencies
                androidLauncherAppsWrapper = androidLauncherAppsWrapper,
                androidUserManagerWrapper = androidUserManagerWrapper,
                // Callbacks
                onDeleteGridItem = onResetGridAfterDeleteGridItem,
                onUpdateShortcutConfigIntoShortcutInfoGridItem = onUpdateShortcutConfigIntoShortcutInfoGridItem,
            )
        }
    }

    val gridHorizontalPagerState = rememberPagerState(
        initialPage = if (homeSettings.infiniteScroll) {
            (Int.MAX_VALUE / 2) + homeSettings.initialPage
        } else {
            homeSettings.initialPage
        },
        pageCount = {
            if (homeSettings.infiniteScroll) {
                Int.MAX_VALUE
            } else {
                homeSettings.pageCount
            }
        },
    )

    val dockGridHorizontalPagerState = rememberPagerState(
        initialPage = if (homeSettings.dockInfiniteScroll) {
            (Int.MAX_VALUE / 2) + homeSettings.dockInitialPage
        } else {
            homeSettings.dockInitialPage
        },
        pageCount = {
            if (homeSettings.dockInfiniteScroll) {
                Int.MAX_VALUE
            } else {
                homeSettings.dockPageCount
            }
        },
    )

    val hasMenuGeometry =
        pagerScreenState.menuIntOffset != null && pagerScreenState.menuIntSize != null

    val isVisibleGridItemMenu =
        pagerScreenState.selectedGridItem != null &&
            pagerScreenState.showGridItemMenu &&
            hasMenuGeometry

    val isVisibleSettingsMenu =
        pagerScreenState.showSettingsMenu && pagerScreenState.settingsMenuIntOffset != null

    val isVisibleFolderGridItems = folderGridItemEntries.isNotEmpty()

    val isVisibleFolderEblanApplicationInfos = folderEblanApplicationInfoEntries.isNotEmpty()

    val isVisibleFolderGridItemMenu =
        pagerScreenState.selectedGridItem != null &&
            pagerScreenState.showFolderGridItemMenu &&
            hasMenuGeometry

    val isResizing = resizeGridItem != null

    val shouldLockScreenOrientation =
        isVisibleGridItemMenu ||
            isVisibleSettingsMenu ||
            isVisibleFolderGridItems ||
            isVisibleFolderGridItemMenu ||
            isResizing ||
            pagerScreenState.showApplicationScreen ||
            pagerScreenState.showSearchScreen ||
            pagerScreenState.showWidgetScreen ||
            pagerScreenState.showShortcutConfigScreen ||
            pagerScreenState.eblanApplicationInfoGroup != null

    val statusBarNotifications by produceStatusBarNotificationsState()

    val isNotificationAccessGranted by produceIsNotificationAccessGrantedState()

    val isDragOnDock by remember(dockHeightPx, topPadding, safeDrawingHeight, pagerScreenState) {
        derivedStateOf {
            dockHeightPx > 0 &&
                (pagerScreenState.dragIntOffset.y - topPadding) > safeDrawingHeight - dockHeightPx
        }
    }

    val isVisibleSparkle =
        !lockMovement &&
            moveGridItemResult != null &&
            (
                pagerScreenState.drag == Drag.Dragging ||
                    (
                        isVisibleOverlay &&
                            pagerScreenState.isDragging
                        )
                ) &&
            !isVisibleFolderGridItems &&
            !isVisibleFolderEblanApplicationInfos

    val isVisibleSparkleGrid = isVisibleSparkle && !isDragOnDock

    val isVisibleSparkleDockGrid = isVisibleSparkle && isDragOnDock

    val currentHomeSettings by rememberUpdatedState(homeSettings)
    val currentScreenWidth by rememberUpdatedState(screenWidth)
    val currentScreenHeight by rememberUpdatedState(screenHeight)
    val currentDockHeightPx by rememberUpdatedState(dockHeightPx)
    val currentPageIndicatorHeightPx by rememberUpdatedState(pageIndicatorHeightPx)
    val currentLayoutDirection by rememberUpdatedState(layoutDirection)
    val currentLeftPadding by rememberUpdatedState(leftPadding)
    val currentTopPadding by rememberUpdatedState(topPadding)
    val currentRightPadding by rememberUpdatedState(rightPadding)
    val currentBottomPadding by rememberUpdatedState(bottomPadding)
    val currentLockMovement by rememberUpdatedState(lockMovement)

    LaunchedEffect(
        key1 = pinGridItem,
        key2 = pagerScreenState,
    ) {
        pagerScreenState.handlePinGridItemEffect(
            // Item
            pinGridItem = pinGridItem,
            // Callbacks
            onUpdateGridItemSource = onUpdateGridItemSource,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
        )
    }

    SyncDataEffect(
        // Sync Control
        syncData = syncData,
        // Sync Callbacks
        onStartSyncData = onStartSyncData,
        onStopSyncData = onStopSyncData,
        // Package Event Callbacks
        onPackageRemoved = onPackageRemoved,
        onPackageAdded = onPackageAdded,
        onPackageChanged = onPackageChanged,
        onShortcutsChanged = onShortcutsChanged,
    )

    LaunchedEffect(
        key1 = pagerScreenState,
        key2 = lockMovement,
    ) {
        if (lockMovement) return@LaunchedEffect

        snapshotFlow { pagerScreenState.dragIntOffset }.collect { currentDragIntOffset ->
            handleDragGridItem(
                // Grid Dimensions
                columns = currentHomeSettings.columns,
                rows = currentHomeSettings.rows,
                gridIndex = gridHorizontalPagerState.currentPage,
                infiniteScroll = currentHomeSettings.infiniteScroll,
                pageCount = currentHomeSettings.pageCount,
                // Dock Dimensions
                dockColumns = currentHomeSettings.dockColumns,
                dockRows = currentHomeSettings.dockRows,
                dockIndex = dockGridHorizontalPagerState.currentPage,
                dockInfiniteScroll = currentHomeSettings.dockInfiniteScroll,
                dockPageCount = currentHomeSettings.dockPageCount,
                dockHeightPx = currentDockHeightPx,
                // Screen and Layout
                screenWidth = currentScreenWidth,
                screenHeight = currentScreenHeight,
                pageIndicatorHeightPx = currentPageIndicatorHeightPx,
                layoutDirection = currentLayoutDirection,
                leftPadding = currentLeftPadding,
                topPadding = currentTopPadding,
                rightPadding = currentRightPadding,
                bottomPadding = currentBottomPadding,
                // Drag State
                drag = pagerScreenState.drag,
                dragIntOffset = currentDragIntOffset,
                isDragging = pagerScreenState.isDragging,
                isVisibleOverlay = currentIsVisibleOverlay.value,
                lockMovement = currentLockMovement,
                // Grid and Scroll State
                gridItemSource = currentGridItemSource.value,
                moveGridItemResult = currentMoveGridItemResult.value,
                isGridScrollInProgress = gridHorizontalPagerState.isScrollInProgress,
                isDockScrollInProgress = dockGridHorizontalPagerState.isScrollInProgress,
                // Callbacks
                onMoveGridItem = onMoveGridItem,
                onCancelPendingMoveGridItem = onCancelPendingMoveGridItem,
                onUpdateAssociate = pagerScreenState::updateAssociate,
                onUpdateSharedElementKey = pagerScreenState::updateSharedElementKey,
            )

            handleAnimateScrollToPage(
                // State
                isDragging = pagerScreenState.isDragging,
                dragIntOffset = currentDragIntOffset,
                associate = pagerScreenState.associate,
                lockMovement = currentLockMovement,
                // Layout
                screenWidth = currentScreenWidth,
                density = density,
                leftPadding = currentLeftPadding,
                rightPadding = currentRightPadding,
                gridItemSource = currentGridItemSource.value,
                // Callbacks
                onUpdateDockPageDirection = pagerScreenState::updateDockPageDirection,
                onUpdateGridPageDirection = pagerScreenState::updateGridPageDirection,
            )
        }
    }

    LaunchedEffect(
        key1 = pagerScreenState.drag,
        key2 = pagerScreenState,
        key3 = lockMovement,
    ) {
        if (lockMovement) return@LaunchedEffect

        handleDropGridItem(
            // Context and Environment
            context = context,
            density = density,
            // Android System Wrappers
            androidAppWidgetHostWrapper = androidAppWidgetHostWrapper,
            androidAppWidgetManagerWrapper = androidAppWidgetManagerWrapper,
            androidLauncherAppsWrapper = androidLauncherAppsWrapper,
            androidUserManagerWrapper = androidUserManagerWrapper,
            // Grid and Layout Configuration
            columns = homeSettings.columns,
            rows = homeSettings.rows,
            safeDrawingHeight = safeDrawingHeight,
            safeDrawingWidth = safeDrawingWidth,
            dockHeightPx = dockHeightPx,
            pageIndicatorHeightPx = pageIndicatorHeightPx,
            // Drag and Drop State
            drag = pagerScreenState.drag,
            gridItemSource = currentGridItemSource.value,
            isDragging = pagerScreenState.isDragging,
            moveGridItemResult = currentMoveGridItemResult.value,
            lockMovement = currentLockMovement,
            isVisibleOverlay = currentIsVisibleOverlay.value,
            // Grid and Layout Callbacks
            onResetGridAfterDeleteGridItem = onResetGridAfterDeleteGridItem,
            onResetGrid = onResetGrid,
            onUpdateGridItemsAfterMove = onUpdateGridItemsAfterMove,
            onUpdateGridItemsAfterMoveNewFolder = onUpdateGridItemsAfterMoveNewFolder,
            // Intent and Configuration Callbacks
            onLaunchShortcutConfigIntent = shortcutConfigLauncher::launch,
            onLaunchShortcutConfigIntentSenderRequest = shortcutConfigIntentSenderLauncher::launch,
            onLaunchWidgetIntent = appWidgetLauncher::launch,
            onUpdateAppWidgetId = pagerScreenState::updateLastAppWidgetId,
            // State and UI Update Callbacks
            onUpdateIsDragging = pagerScreenState::updateIsDragging,
            onUpdateWidgetGridItem = pagerScreenState::updateWidgetGridItem,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
        )

        if (!currentIsVisibleOverlay.value &&
            (pagerScreenState.drag == Drag.End || pagerScreenState.drag == Drag.Cancel)
        ) {
            delay(500.milliseconds)

            if (!currentIsVisibleOverlay.value &&
                (pagerScreenState.drag == Drag.End || pagerScreenState.drag == Drag.Cancel)
            ) {
                pagerScreenState.updateDrag(Drag.None)
            }
        }
    }

    LaunchedEffect(pagerScreenState.widgetGridItem) {
        handleBoundWidgetEffect(
            // Context and Host
            activity = activity,
            androidAppWidgetHostWrapper = androidAppWidgetHostWrapper,
            // Grid State
            gridItemSource = currentGridItemSource.value,
            moveGridItemResult = currentMoveGridItemResult.value,
            widgetGridItem = pagerScreenState.widgetGridItem,
            // Callbacks
            onDeleteGridItem = onResetGridAfterDeleteGridItem,
            onUpdateGridItemsAfterMove = onUpdateGridItemsAfterMove,
            onResetGrid = onResetGrid,
        )
    }

    LaunchedEffect(gridHorizontalPagerState) {
        pagerScreenState.handleWallpaperScrollEffect(
            horizontalPagerState = gridHorizontalPagerState,
            windowToken = view.windowToken,
        )
    }

    LaunchedEffect(
        key1 = configureResultCode,
        key2 = pagerScreenState.widgetGridItem,
    ) {
        handleConfigureLauncherResultEffect(
            // Result Data
            resultCode = configureResultCode,
            moveGridItemResult = currentMoveGridItemResult.value,
            widgetGridItem = pagerScreenState.widgetGridItem,
            // Callbacks
            onDeleteGridItem = onDeleteGridItem,
            onUpdateGridItemsAfterMove = onUpdateGridItemsAfterMove,
            onResetConfigureResultCode = onResetConfigureResultCode,
            onResetGrid = onResetGrid,
        )
    }

    LaunchedEffect(pagerScreenState.gridPageDirection) {
        handlePageDirection(
            // State
            hasFolderGridItemEntries = hasFolderGridItemEntries,
            // Pagination
            pageDirection = pagerScreenState.gridPageDirection,
            currentPage = gridHorizontalPagerState.currentPage,
            // Callbacks
            onAnimateScrollToPage = gridHorizontalPagerState::animateScrollToPage,
        )
    }

    LaunchedEffect(pagerScreenState.dockPageDirection) {
        handlePageDirection(
            // State
            hasFolderGridItemEntries = hasFolderGridItemEntries,
            // Pagination
            pageDirection = pagerScreenState.dockPageDirection,
            currentPage = dockGridHorizontalPagerState.currentPage,
            // Callbacks
            onAnimateScrollToPage = dockGridHorizontalPagerState::animateScrollToPage,
        )
    }

    LaunchedEffect(homeSettings.infiniteScroll) {
        gridHorizontalPagerState.scrollToPage(
            if (homeSettings.infiniteScroll) {
                (Int.MAX_VALUE / 2) + homeSettings.initialPage
            } else {
                homeSettings.initialPage
            },
        )
    }

    LaunchedEffect(homeSettings.dockInfiniteScroll) {
        dockGridHorizontalPagerState.scrollToPage(
            if (homeSettings.dockInfiniteScroll) {
                (Int.MAX_VALUE / 2) + homeSettings.dockInitialPage
            } else {
                homeSettings.dockInitialPage
            },
        )
    }

    DisposableEffect(
        key1 = activity,
        key2 = pagerScreenState,
    ) {
        val listener = Consumer<Intent> { currentIntent ->
            pagerScreenState.handleEblanActionIntent(currentIntent)
        }

        activity.addOnNewIntentListener(listener)

        onDispose {
            activity.removeOnNewIntentListener(listener)
        }
    }

    val requestedOrientation = when (homeSettings.screenOrientation) {
        ScreenOrientation.System -> {
            if (shouldLockScreenOrientation) {
                ActivityInfo.SCREEN_ORIENTATION_LOCKED
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        ScreenOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        ScreenOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    DisposableEffect(
        key1 = activity,
        key2 = requestedOrientation,
    ) {
        activity.requestedOrientation = requestedOrientation

        onDispose {
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    BackHandler(enabled = pagerScreenState.isAvailableSystemNavigation) {
        pagerScreenState.handleSystemNavigation(
            dockGridHorizontalPagerState = dockGridHorizontalPagerState,
            gridHorizontalPagerState = gridHorizontalPagerState,
            windowToken = view.windowToken,
        )
    }

    HomeHandler(enabled = pagerScreenState.isAvailableSystemNavigation) {
        pagerScreenState.handleSystemNavigation(
            dockGridHorizontalPagerState = dockGridHorizontalPagerState,
            gridHorizontalPagerState = gridHorizontalPagerState,
            windowToken = view.windowToken,
        )
    }

    SharedTransitionLayout(
        modifier = modifier
            .fillMaxSize()
            .captureLayoutCoordinates(sharedTransitionLayoutCoordinatesHolder)
            .run {
                if (!lockMovement) {
                    pointerInput(pagerScreenState) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { pointerOffset ->
                                val rootPointerOffset =
                                    requireNotNull(sharedTransitionLayoutCoordinatesHolder.coordinates)
                                        .localToRoot(pointerOffset)

                                pagerScreenState.dragStart(rootPointerOffset)
                            },
                            onDragEnd = {
                                pagerScreenState.updateDrag(Drag.End)
                            },
                            onDragCancel = {
                                pagerScreenState.updateDrag(Drag.Cancel)
                            },
                            onDrag = { _, dragAmount ->
                                pagerScreenState.drag(dragAmount)
                            },
                        )
                    }.dragAndDropTarget(
                        shouldStartDragAndDrop = { currentDragAndDropEvent ->
                            currentDragAndDropEvent.mimeTypes().contains(ClipDescription.MIMETYPE_TEXT_PLAIN)
                        },
                        target = pagerScreenState.target,
                    )
                } else {
                    this
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .graphicsLayer {
                    alpha = pagerScreenState.pagerScreenAlpha
                }
                .pointerInput(
                    key1 = isVisibleOverlay,
                    key2 = pagerScreenState,
                ) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            pagerScreenState.verticalDragStart()
                        },
                        onVerticalDrag = { _, dragAmount ->
                            pagerScreenState.verticalDrag(dragAmount)
                        },
                        onDragEnd = pagerScreenState::verticalDragEnd,
                        onDragCancel = pagerScreenState::verticalDragCancel,
                    )
                }
                .pointerInput(pagerScreenState) {
                    detectTapGestures(
                        onDoubleTap = {
                            pagerScreenState.handleDoubleTap()
                        },
                        onLongPress = { currentOffset ->
                            pagerScreenState.showSettingsMenu(currentOffset)
                        },
                    )
                },
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (isVisibleSparkleGrid) {
                    SparkleGridLayout(
                        // Grid Structure
                        columns = homeSettings.columns,
                        rows = homeSettings.rows,
                        // Grid Item Text Colors
                        gridItemTextColor = homeSettings.gridItemSettings.textColor,
                        gridItemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
                        // Drag and Style
                        dragIntOffsetProvider = { pagerScreenState.dragIntOffset },
                        textColor = textColor,
                        // Modifier
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = paddingValues.calculateStartPadding(layoutDirection),
                                end = paddingValues.calculateEndPadding(layoutDirection),
                            ),
                    )
                }

                HorizontalPager(
                    state = gridHorizontalPagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_pager"),
                    userScrollEnabled = !isVisibleOverlay,
                ) { index ->
                    val page = calculatePage(
                        index = index,
                        infiniteScroll = homeSettings.infiniteScroll,
                        pageCount = homeSettings.pageCount,
                    )

                    GridLayout(
                        // Grid Properties
                        gridItems = gridItemsByPage[page],
                        columns = homeSettings.columns,
                        rows = homeSettings.rows,
                        // Layout Options
                        animate = (isVisibleOverlay || isResizing) && animations,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = paddingValues.calculateStartPadding(layoutDirection),
                                end = paddingValues.calculateEndPadding(layoutDirection),
                            )
                            .pagerTransitionEffect(
                                pagerState = gridHorizontalPagerState,
                                page = index,
                                effect = homeSettings.pagerTransitionEffect,
                            ),
                        // Content
                        content = { currentGridItem ->
                            InteractiveGridItem(
                                // Item Data
                                gridItem = currentGridItem,
                                gridItemSettings = homeSettings.gridItemSettings,
                                sharedElementParent = SharedElementKey.Parent.Grid,
                                activeSharedElementKey = pagerScreenState.sharedElementKey,
                                isNotificationAccessGranted = isNotificationAccessGranted,
                                statusBarNotifications = statusBarNotifications,
                                moveGridItemResult = moveGridItemResult,
                                folderPopups = folderPopups,
                                // Layout and Dimensions
                                cellWidth = safeDrawingWidth / homeSettings.columns,
                                cellHeight = gridHeight / homeSettings.rows,
                                leftPadding = leftPadding,
                                topOffset = topPadding,
                                // Styling and Appearance
                                textColor = textColor,
                                folderCornerRadius = folderSettings.folderCornerRadius,
                                folderBackgroundColor = folderSettings.folderBackgroundColor,
                                customFolderBackgroundColor = folderSettings.customFolderBackgroundColor,
                                folderBorderColor = folderSettings.folderBorderColor,
                                customFolderBorderColor = folderSettings.customFolderBorderColor,
                                folderBorderWidth = folderSettings.borderWidth,
                                systemCustomTextColor = homeSettings.gridItemSettings.customTextColor,
                                iconPackFilePaths = iconPackFilePaths,
                                // Animation and Transition
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animations = animations,
                                // State and Flags
                                drag = pagerScreenState.drag,
                                hasShortcutHostPermission = hasShortcutHostPermission,
                                isVisibleOverlay = isVisibleOverlay,
                                isVisibleFolderGridItems = isVisibleFolderGridItems,
                                isVisibleFolder = isVisibleFolderGridItems && folderGridItemEntries.any { currentFolderEntry ->
                                    currentFolderEntry.id == currentGridItem.id
                                },
                                lockMovement = lockMovement,
                                isDragging = pagerScreenState.isDragging,
                                // Callbacks
                                onOpenAppDrawer = pagerScreenState::openApplicationScreen,
                                onShowFolderWhenDragging = { folderEntry, gridItem ->
                                    pagerScreenState.showFolderWhenDragging(
                                        // Folder and item being dragged
                                        folderEntry = folderEntry,
                                        movingGridItem = gridItem,
                                        // Callbacks
                                        onShowFolderWhenDragging = onShowFolderWhenDragging,
                                    )
                                },
                                onResetGrid = onResetGrid,
                                onLongPressGridItem = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                                    pagerScreenState.longPressGridItem(
                                        // Grid item details
                                        gridItem = gridItem,
                                        imageBitmap = imageBitmap,
                                        newSharedElementKey = sharedElementKey,
                                        // Grid item position and size
                                        intOffset = intOffset,
                                        intSize = intSize,
                                        // Callbacks
                                        onUpdateGridItemSource = onUpdateGridItemSource,
                                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                        onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                                    )
                                },
                                onTapFolderGridItem = onUpsertFolderGridItemEntry,
                            )
                        },
                    )
                }
            }

            GridPagerIndicator(
                // Pager State
                gridHorizontalPagerState = gridHorizontalPagerState,
                pageCount = homeSettings.pageCount,
                // Indicator Appearance
                color = getTextColor(
                    // Text Colors
                    textColor = textColor,
                    customTextColor = homeSettings.gridItemSettings.customTextColor,
                ),
                pageIndicatorType = homeSettings.pageIndicatorType,
                // Scroll Behavior
                infiniteScroll = homeSettings.infiniteScroll,
                swipeUp = gestureSettings.swipeUp,
                swipeDown = gestureSettings.swipeDown,
                // Layout
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pageIndicatorHeight),
            )

            if (homeSettings.enableDock) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dockHeight + paddingValues.calculateBottomPadding()),
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(
                                start = homeSettings.dockPadding.dp,
                                top = homeSettings.dockPadding.dp,
                                end = homeSettings.dockPadding.dp,
                                bottom = if (homeSettings.addDockBottomPadding) {
                                    homeSettings.dockPadding.dp + paddingValues.calculateBottomPadding()
                                } else {
                                    homeSettings.dockPadding.dp
                                },
                            )
                            .background(
                                color = getBackgroundColor(
                                    backgroundColor = homeSettings.dockBackgroundColor,
                                    customBackgroundColor = homeSettings.dockCustomBackgroundColor,
                                ),
                                shape = RoundedCornerShape(
                                    topStart = homeSettings.dockTopStartCornerRadius.dp,
                                    topEnd = homeSettings.dockTopEndCornerRadius.dp,
                                    bottomStart = homeSettings.dockBottomStartCornerRadius.dp,
                                    bottomEnd = homeSettings.dockBottomEndCornerRadius.dp,
                                ),
                            ),
                    )

                    if (isVisibleSparkleDockGrid) {
                        SparkleGridLayout(
                            // Grid Structure
                            columns = homeSettings.dockColumns,
                            rows = homeSettings.dockRows,
                            // Grid Item Text Colors
                            gridItemTextColor = homeSettings.dockGridItemSettings.textColor,
                            gridItemCustomTextColor = homeSettings.dockGridItemSettings.customTextColor,
                            // Drag and Style
                            dragIntOffsetProvider = { pagerScreenState.dragIntOffset },
                            textColor = textColor,
                            // Modifier
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = paddingValues.calculateStartPadding(layoutDirection),
                                    end = paddingValues.calculateEndPadding(layoutDirection),
                                    bottom = paddingValues.calculateBottomPadding(),
                                ),
                        )
                    }

                    HorizontalPager(
                        state = dockGridHorizontalPagerState,
                        modifier = Modifier
                            .matchParentSize()
                            .padding(
                                bottom = paddingValues.calculateBottomPadding(),
                            ),
                        userScrollEnabled = !isVisibleOverlay,
                    ) { index ->
                        val page = calculatePage(
                            index = index,
                            infiniteScroll = homeSettings.dockInfiniteScroll,
                            pageCount = homeSettings.dockPageCount,
                        )

                        GridLayout(
                            // Grid Properties
                            gridItems = dockGridItemsByPage[page],
                            columns = homeSettings.dockColumns,
                            rows = homeSettings.dockRows,
                            // Layout Options
                            animate = (isVisibleOverlay || isResizing) && animations,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = paddingValues.calculateStartPadding(layoutDirection),
                                    end = paddingValues.calculateEndPadding(layoutDirection),
                                )
                                .pagerTransitionEffect(
                                    pagerState = dockGridHorizontalPagerState,
                                    page = index,
                                    effect = homeSettings.pagerTransitionEffect,
                                ),
                            // Content
                            content = { currentDockGridItem ->
                                InteractiveGridItem(
                                    // Item Data
                                    gridItem = currentDockGridItem,
                                    gridItemSettings = homeSettings.dockGridItemSettings,
                                    sharedElementParent = SharedElementKey.Parent.Dock,
                                    activeSharedElementKey = pagerScreenState.sharedElementKey,
                                    isNotificationAccessGranted = isNotificationAccessGranted,
                                    statusBarNotifications = statusBarNotifications,
                                    moveGridItemResult = moveGridItemResult,
                                    folderPopups = folderPopups,
                                    // Layout and Dimensions
                                    cellWidth = safeDrawingWidth / homeSettings.dockColumns,
                                    cellHeight = dockHeightPx / homeSettings.dockRows,
                                    leftPadding = leftPadding,
                                    topOffset = dockTopLeft,
                                    // Styling and Appearance
                                    textColor = textColor,
                                    folderCornerRadius = folderSettings.folderCornerRadius,
                                    folderBackgroundColor = folderSettings.folderBackgroundColor,
                                    customFolderBackgroundColor = folderSettings.customFolderBackgroundColor,
                                    folderBorderColor = folderSettings.folderBorderColor,
                                    customFolderBorderColor = folderSettings.customFolderBorderColor,
                                    folderBorderWidth = folderSettings.borderWidth,
                                    systemCustomTextColor = homeSettings.dockGridItemSettings.customTextColor,
                                    iconPackFilePaths = iconPackFilePaths,
                                    // Animation and Transition
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animations = animations,
                                    // State and Flags
                                    drag = pagerScreenState.drag,
                                    hasShortcutHostPermission = hasShortcutHostPermission,
                                    isVisibleOverlay = isVisibleOverlay,
                                    isVisibleFolderGridItems = isVisibleFolderGridItems,
                                    isVisibleFolder = isVisibleFolderGridItems && folderGridItemEntries.any { currentFolderEntry ->
                                        currentFolderEntry.id == currentDockGridItem.id
                                    },
                                    lockMovement = lockMovement,
                                    isDragging = pagerScreenState.isDragging,
                                    // Callbacks
                                    onOpenAppDrawer = pagerScreenState::openApplicationScreen,
                                    onShowFolderWhenDragging = { folderEntry, gridItem ->
                                        pagerScreenState.showFolderWhenDragging(
                                            // Folder and item being dragged
                                            folderEntry = folderEntry,
                                            movingGridItem = gridItem,
                                            // Callbacks
                                            onShowFolderWhenDragging = onShowFolderWhenDragging,
                                        )
                                    },
                                    onResetGrid = onResetGrid,
                                    onLongPressGridItem = { gridItem, imageBitmap, intOffset, intSize, sharedElementKey ->
                                        pagerScreenState.longPressGridItem(
                                            // Grid item details
                                            gridItem = gridItem,
                                            imageBitmap = imageBitmap,
                                            newSharedElementKey = sharedElementKey,
                                            // Grid item position and size
                                            intOffset = intOffset,
                                            intSize = intSize,
                                            // Callbacks
                                            onUpdateGridItemSource = onUpdateGridItemSource,
                                            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                            onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                                        )
                                    },
                                    onTapFolderGridItem = onUpsertFolderGridItemEntry,
                                )
                            },
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(paddingValues.calculateBottomPadding()))
            }
        }

        PagerScreenOverlays(
            // Screen Dimensions and Layout
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            safeDrawingWidth = safeDrawingWidth,
            safeDrawingHeight = safeDrawingHeight,
            dockHeightPx = dockHeightPx,
            pageIndicatorHeightPx = pageIndicatorHeightPx,
            paddingValues = paddingValues,
            // Settings
            homeSettings = homeSettings,
            folderSettings = folderSettings,
            appDrawerSettings = appDrawerSettings,
            searchSettings = searchSettings,
            lockMovement = lockMovement,
            animations = animations,
            textColor = textColor,
            hasShortcutHostPermission = hasShortcutHostPermission,
            isNotificationAccessGranted = isNotificationAccessGranted,
            // Data
            folderGridItemEntries = folderGridItemEntries,
            folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
            eblanApplicationInfoTagsFlow = eblanApplicationInfoTagsFlow,
            eblanAppWidgetProviderInfosFlow = eblanAppWidgetProviderInfosFlow,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutConfigsFlow = eblanShortcutConfigsFlow,
            folderPopups = folderPopups,
            folderEblanApplicationInfoPopupsFlow = folderEblanApplicationInfoPopupsFlow,
            iconPackFilePaths = iconPackFilePaths,
            universalSearchResultFlow = universalSearchResultFlow,
            searchZeroStateFlow = searchZeroStateFlow,
            getEblanApplicationInfosByTagFlow = getEblanApplicationInfosByTagFlow,
            statusBarNotifications = statusBarNotifications,
            // State
            pagerScreenState = pagerScreenState,
            moveGridItemResult = moveGridItemResult,
            moveFolderEblanApplicationInfoGridItemResult = moveFolderEblanApplicationInfoGridItemResult,
            resizeGridItem = resizeGridItem,
            isVisibleOverlay = isVisibleOverlay,
            // Callbacks - Data Management
            onResetGrid = onResetGrid,
            onResetFolderGridItemEntries = onResetFolderGridItemEntries,
            onCloseFolderGridItemEntries = onCloseFolderGridItemEntries,
            onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
            onCloseFolderEblanApplicationInfoEntries = onCloseFolderEblanApplicationInfoEntries,
            // Callbacks - Grid Item Actions
            onResizeGridItem = onResizeGridItem,
            onResizeCancel = onResizeCancel,
            onResizeEnd = onResizeEnd,
            onUpdateGridItemSource = onUpdateGridItemSource,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
            // Callbacks - Folder Actions
            onResetGridAfterMoveFolder = onResetGridAfterMoveFolder,
            onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
            onDeleteFolderGridItemEntry = onDeleteFolderGridItemEntry,
            onUpsertFolderEblanApplicationInfoEntry = onUpsertFolderEblanApplicationInfoEntry,
            onDeleteFolderEblanApplicationInfoEntry = onDeleteFolderEblanApplicationInfoEntry,
            onMoveFolderGridItem = onMoveFolderGridItem,
            onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
            onUpdateMoveFolderEblanApplicationInfoGridItemResult = onUpdateMoveFolderEblanApplicationInfoGridItemResult,
            onMoveFolderEblanApplicationInfoGridItem = onMoveFolderEblanApplicationInfoGridItem,
            onDragEndAfterMoveFolderEblanApplicationInfo = onDragEndAfterMoveFolderEblanApplicationInfo,
            onMoveFolderEblanApplicationInfoGridItemOutsideFolder = onMoveFolderEblanApplicationInfoGridItemOutsideFolder,
            onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
            // Callbacks - Search, Widget, and Shortcut Actions
            onGetEblanAppWidgetProviderInfosByLabel = onGetEblanAppWidgetProviderInfosByLabel,
            onUpdateSearchQuery = onUpdateSearchQuery,
            onSaveSearchHistory = onSaveSearchHistory,
            onDeleteSearchHistory = onDeleteSearchHistory,
            onGetEblanApplicationInfosByTagId = onGetEblanApplicationInfosByTagId,
            onGetEblanShortcutConfigsByLabel = onGetEblanShortcutConfigsByLabel,
        )

        PagerScreenPopups(
            // Settings and System Features
            homeSettings = homeSettings,
            appDrawerSettings = appDrawerSettings,
            hasSystemFeatureAppWidgets = hasSystemFeatureAppWidgets,
            hasShortcutHostPermission = hasShortcutHostPermission,
            lockMovement = lockMovement,
            // Data
            gridItems = gridItems,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            // State
            pagerScreenState = pagerScreenState,
            isVisibleOverlay = isVisibleOverlay,
            // Layout
            paddingValues = paddingValues,
            // Callbacks - Data Management
            onResetGrid = onResetGrid,
            onResetFolderGridItemEntries = onResetFolderGridItemEntries,
            onCloseFolderGridItemEntries = onCloseFolderGridItemEntries,
            onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
            onCloseFolderEblanApplicationInfoEntries = onCloseFolderEblanApplicationInfoEntries,
            // Callbacks - Grid Item Actions
            onDeleteGridItem = onDeleteGridItem,
            onEditGridItem = onEditGridItem,
            onUpdateResizeGridItem = onUpdateResizeGridItem,
            onUpdateGridItemSource = onUpdateGridItemSource,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
            // Callbacks - Folder and Application Info Actions
            onEditFolderApplicationInfo = onEditFolderApplicationInfo,
            onDeleteFolderEblanApplicationInfoGridItems = onDeleteFolderEblanApplicationInfoGridItems,
            onEditApplicationInfo = onEditApplicationInfo,
            // Callbacks - Page and General UI
            onEditPage = onEditPage,
            onSettings = onSettings,
        )

        OverlayImage(
            // Overlay Image
            overlayImageBitmap = pagerScreenState.overlayImageBitmap,
            overlayIntOffset = pagerScreenState.overlayIntOffset,
            overlayIntSize = pagerScreenState.overlayIntSize,
            // Overlay State
            isVisibleOverlay = isVisibleOverlay,
            animations = animations,
            lockMovement = lockMovement,
            // Screen Dimensions
            screenWidth = screenWidth,
            // Shared Element
            sharedElementKey = pagerScreenState.sharedElementKey,
            // Callbacks
            onResetOverlay = pagerScreenState::resetOverlay,
        )
    }
}

@Composable
private fun SyncDataEffect(
    // Sync Control
    syncData: Boolean,
    // Sync Callbacks
    onStartSyncData: () -> Unit,
    onStopSyncData: () -> Unit,
    // Package Event Callbacks
    onPackageRemoved: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageAdded: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onShortcutsChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val appWidgetHost = LocalAppWidgetHost.current
    val pinItemRequestWrapper = LocalPinItemRequest.current
    val launcherAppsWrapper = LocalLauncherApps.current
    val userManagerWrapper = LocalUserManager.current

    DisposableEffect(
        key1 = lifecycleOwner,
        key2 = syncData,
    ) {
        val launcherAppsCallback = getLauncherAppsCallback(
            // Dependencies
            userManagerWrapper = userManagerWrapper,
            // Package change callbacks
            onPackageRemoved = onPackageRemoved,
            onPackageAdded = onPackageAdded,
            onPackageChanged = onPackageChanged,
            // Shortcut change callbacks
            onShortcutsChanged = onShortcutsChanged,
        )

        val lifecycleEventObserver = LifecycleEventObserver { lifecycleOwner, event ->
            lifecycleOwner.lifecycleScope.launch {
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        if (syncData &&
                            pinItemRequestWrapper.getPinItemRequest() == null
                        ) {
                            launcherAppsWrapper.registerCallback(
                                callback = launcherAppsCallback,
                                handler = Handler(Looper.getMainLooper()),
                            )

                            onStartSyncData()
                        }

                        appWidgetHost.startListening()
                    }

                    Lifecycle.Event.ON_STOP -> {
                        if (syncData &&
                            pinItemRequestWrapper.getPinItemRequest() == null
                        ) {
                            launcherAppsWrapper.unregisterCallback(launcherAppsCallback)

                            onStopSyncData()
                        }

                        appWidgetHost.stopListening()
                    }

                    else -> Unit
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(lifecycleEventObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleEventObserver)

            launcherAppsWrapper.unregisterCallback(launcherAppsCallback)

            onStopSyncData()

            appWidgetHost.stopListening()
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun GridPagerIndicator(
    // Pager State
    gridHorizontalPagerState: PagerState,
    pageCount: Int,
    // Indicator Appearance
    color: Color,
    pageIndicatorType: PageIndicatorType,
    // Scroll Behavior
    infiniteScroll: Boolean,
    swipeUp: EblanAction,
    swipeDown: EblanAction,
    // Layout
    modifier: Modifier = Modifier,
) {
    if (pageIndicatorType == PageIndicatorType.None) return

    var isScrollInProgress by remember { mutableStateOf(false) }

    LaunchedEffect(gridHorizontalPagerState) {
        snapshotFlow { gridHorizontalPagerState.isScrollInProgress }
            .debounce(100L.milliseconds)
            .onEach { currentIsScrollInProgress -> isScrollInProgress = currentIsScrollInProgress }
            .collect()
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (isScrollInProgress) {
            PageIndicator(
                // Pager State and Pagination
                gridHorizontalPagerState = gridHorizontalPagerState,
                pageCount = pageCount,
                infiniteScroll = infiniteScroll,
                // Appearance and Layout
                color = color,
                pageIndicatorType = pageIndicatorType,
            )
        } else if (swipeUp.eblanActionType == EblanActionType.OpenAppDrawer) {
            Image(
                imageVector = EblanLauncherIcons.KeyboardArrowUp,
                contentDescription = null,
                colorFilter = ColorFilter.tint(color = color),
            )
        } else if (swipeDown.eblanActionType == EblanActionType.OpenAppDrawer) {
            Image(
                imageVector = EblanLauncherIcons.KeyboardArrowDown,
                contentDescription = null,
                colorFilter = ColorFilter.tint(color = color),
            )
        }
    }
}

@Composable
private fun produceStatusBarNotificationsState(): State<Map<String, Int>> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    return produceState(
        initialValue = emptyMap(),
        key1 = context,
        key2 = lifecycleOwner,
    ) {
        val serviceConnection = object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName,
                service: IBinder,
            ) {
                val listener =
                    (service as EblanNotificationListenerService.LocalBinder).getService()

                launch {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        listener.statusBarNotifications.collect { currentStatusBarNotifications ->
                            value = currentStatusBarNotifications
                        }
                    }
                }
            }

            override fun onServiceDisconnected(name: ComponentName) = Unit
        }

        context.bindService(
            Intent(
                context,
                EblanNotificationListenerService::class.java,
            ),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )

        awaitDispose {
            context.unbindService(serviceConnection)
        }
    }
}

private fun getLauncherAppsCallback(
    // Dependencies
    userManagerWrapper: AndroidUserManagerWrapper,
    // Package change callbacks
    onPackageRemoved: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageAdded: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    // Shortcut change callbacks
    onShortcutsChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
): LauncherApps.Callback = object : LauncherApps.Callback() {
    override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
        if (packageName != null && user != null) {
            onPackageRemoved(
                userManagerWrapper.getSerialNumberForUser(user),
                packageName,
            )
        }
    }

    override fun onPackageAdded(packageName: String?, user: UserHandle?) {
        if (packageName != null && user != null) {
            onPackageAdded(
                userManagerWrapper.getSerialNumberForUser(user),
                packageName,
            )
        }
    }

    override fun onPackageChanged(packageName: String?, user: UserHandle?) {
        if (packageName != null && user != null) {
            onPackageChanged(
                userManagerWrapper.getSerialNumberForUser(user),
                packageName,
            )
        }
    }

    override fun onPackagesAvailable(
        packageNames: Array<out String>?,
        user: UserHandle?,
        replacing: Boolean,
    ) {
    }

    override fun onPackagesUnavailable(
        packageNames: Array<out String>?,
        user: UserHandle?,
        replacing: Boolean,
    ) {
    }

    override fun onShortcutsChanged(
        packageName: String,
        shortcuts: MutableList<ShortcutInfo>,
        user: UserHandle,
    ) {
        onShortcutsChanged(
            userManagerWrapper.getSerialNumberForUser(user),
            packageName,
        )
    }
}
