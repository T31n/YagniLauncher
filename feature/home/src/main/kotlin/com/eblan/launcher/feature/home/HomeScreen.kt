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
package com.eblan.launcher.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawn
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.domain.model.application.EblanApplicationInfoGroup
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.MoveFolderEblanApplicationInfoGridItemResult
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.home.PageItem
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.PinItemRequestType
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.search.SearchZeroState
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.shortcutconfig.EblanShortcutConfig
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfoByGroup
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.HomeData
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.domain.model.widget.EblanAppWidgetProviderInfo
import com.eblan.launcher.feature.home.model.AiOrganizerUiState
import com.eblan.launcher.feature.home.model.GridItemSource
import com.eblan.launcher.feature.home.model.HomeUiState
import com.eblan.launcher.feature.home.model.Screen
import com.eblan.launcher.feature.home.screen.editpage.EditDockGridPageScreen
import com.eblan.launcher.feature.home.screen.editpage.EditGridPageScreen
import com.eblan.launcher.feature.home.screen.loading.LoadingScreen
import com.eblan.launcher.feature.home.screen.pager.PagerScreen
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.ui.local.LocalWallpaperManager
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.flow.StateFlow
import com.eblan.launcher.common.R as commonR

@Composable
internal fun HomeRoute(
    // State and Modifier
    configureResultCode: Int?,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    // Actions
    onResetConfigureResultCode: () -> Unit,
    onEditApplicationInfo: (
        serialNumber: Long,
        componentName: String,
    ) -> Unit,
    onEditGridItem: (String) -> Unit,
    onSettings: () -> Unit,
    onEditFolderApplicationInfo: (String) -> Unit,
) {
    val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsState()
    val movedGridItemResult by viewModel.movedGridItemResult.collectAsState()
    val pageItems by viewModel.pageItems.collectAsState()
    val pinGridItem by viewModel.pinGridItem.collectAsState()
    val eblanShortcutInfosGroup by viewModel.eblanShortcutInfosGroup.collectAsStateWithLifecycle()
    val eblanAppWidgetProviderInfosGroup by viewModel.eblanAppWidgetProviderInfosGroup.collectAsStateWithLifecycle()
    val folderGridItemEntries by viewModel.folderGridItemEntries.collectAsStateWithLifecycle()
    val resizeGridItem by viewModel.resizeGridItem.collectAsState()
    val gridItemSource by viewModel.gridItemSource.collectAsState()
    val isVisibleOverlay by viewModel.isVisibleOverlay.collectAsState()
    val folderEblanApplicationInfoEntries by viewModel.folderEblanApplicationInfoEntries.collectAsStateWithLifecycle()
    val moveFolderEblanApplicationInfoGridItemResult by viewModel.moveFolderEblanApplicationInfoGridItemResult.collectAsState()

    CompositionLocalProvider(
        LocalRecordAppLaunch provides viewModel::recordAppLaunch,
    ) {
        HomeScreen(
            // General State
            homeUiState = homeUiState,
            screen = screen,
            isVisibleOverlay = isVisibleOverlay,
            configureResultCode = configureResultCode,
            modifier = modifier,
            // Pages and Grid Data
            pageItems = pageItems,
            gridItemSource = gridItemSource,
            pinGridItem = pinGridItem,
            resizeGridItem = resizeGridItem,
            movedGridItemResult = movedGridItemResult,
            // Folders Data
            folderGridItemEntries = folderGridItemEntries,
            folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
            folderEblanApplicationInfoPopupsFlow = viewModel.folderEblanApplicationInfoPopups,
            moveFolderEblanApplicationInfoGridItemResult = moveFolderEblanApplicationInfoGridItemResult,
            // App Widgets Shortcuts and Applications Data
            eblanAppWidgetProviderInfosFlow = viewModel.eblanAppWidgetProviderInfos,
            eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
            eblanApplicationInfoTagsFlow = viewModel.eblanApplicationInfoTags,
            eblanShortcutConfigsFlow = viewModel.eblanShortcutConfigs,
            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
            universalSearchResultFlow = viewModel.universalSearchResult,
            searchZeroStateFlow = viewModel.searchZeroState,
            getEblanApplicationInfosByTagFlow = viewModel.getEblanApplicationInfosByTag,
            aiOrganizerUiStateFlow = viewModel.aiOrganizerUiState,
            // Screen and Settings Callbacks
            onUpdateScreen = viewModel::updateScreen,
            onSettings = onSettings,
            // Sync and Configure Callbacks
            onStartSyncData = viewModel::startSyncData,
            onStopSyncData = viewModel::stopSyncData,
            onResetConfigureResultCode = onResetConfigureResultCode,
            // Package and Shortcut Change Callbacks
            onPackageAdded = viewModel::packageAdded,
            onPackageChanged = viewModel::packageChanged,
            onPackageRemoved = viewModel::packageRemove,
            onShortcutsChanged = viewModel::shortcutsChanged,
            // Page Editing Callbacks
            onEditPage = viewModel::showPageCache,
            onSaveEditPage = viewModel::saveEditPage,
            // Application and Widget Queries Callbacks
            onGetEblanAppWidgetProviderInfosByLabel = viewModel::getEblanAppWidgetProviderInfosByLabel,
            onUpdateSearchQuery = viewModel::updateSearchQuery,
            onSaveSearchHistory = viewModel::saveSearchHistory,
            onDeleteSearchHistory = viewModel::deleteSearchHistory,
            onGetEblanApplicationInfosByTagId = viewModel::getEblanApplicationInfosByTagId,
            onGetEblanShortcutConfigsByLabel = viewModel::getEblanShortcutConfigsByLabel,
            // Grid and Application Management Callbacks
            onEditApplicationInfo = onEditApplicationInfo,
            onResetGrid = viewModel::resetGrid,
            onDeleteGridItem = viewModel::deleteGridItem,
            onResetGridAfterDeleteGridItem = viewModel::resetGridAfterDeleteGridItem,
            onEditGridItem = onEditGridItem,
            onGetPinGridItem = viewModel::getPinGridItem,
            onResetPinGridItem = viewModel::resetPinGridItem,
            onMoveGridItem = viewModel::moveGridItem,
            onCancelPendingMoveGridItem = viewModel::cancelPendingMoveGridItem,
            onUpdateMoveGridItemResult = viewModel::updateMoveGridItemResult,
            onUpdateGridItemsAfterMove = viewModel::updateGridItemsAfterMove,
            onResizeGridItem = viewModel::resizeGridItem,
            onUpdateResizeGridItem = viewModel::updateResizeGridItem,
            onResetGridAfterResize = viewModel::resetGridAfterResize,
            onUpdateGridItemSource = viewModel::updateGridItemSource,
            onUpdateIsVisibleOverlay = viewModel::updateIsVisibleOverlay,
            onUpdateShortcutConfigIntoShortcutInfoGridItem = viewModel::updateShortcutConfigIntoShortcutInfoGridItem,
            onUpdateShortcutConfigGridItem = viewModel::updateShortcutConfigGridItem,
            // Folder Management Callbacks
            onMoveFolderGridItem = viewModel::moveFolderGridItem,
            onMoveFolderGridItemOutsideFolder = viewModel::moveFolderGridItemOutsideFolder,
            onResetGridAfterMoveFolder = viewModel::resetGridAfterMoveFolder,
            onUpsertFolderGridItemEntry = viewModel::upsertFolderGridItemEntry,
            onDeleteFolderEntry = viewModel::deleteFolderGridItemEntry,
            onResetFolderGridItemEntries = viewModel::resetFolderGridItemEntries,
            onCloseFolderGridItemEntries = viewModel::closeFolderGridItemEntries,
            onShowFolderWhenDragging = viewModel::showFolderWhenDragging,
            onUpsertFolderEblanApplicationInfoEntry = viewModel::upsertFolderEblanApplicationInfoEntry,
            onDeleteFolderEblanApplicationInfoEntry = viewModel::deleteFolderEblanApplicationInfoEntry,
            onEditFolderApplicationInfo = onEditFolderApplicationInfo,
            onUpdateMoveFolderEblanApplicationInfoGridItemResult = viewModel::updateMoveFolderEblanApplicationInfoGridItemResult,
            onMoveFolderEblanApplicationInfoGridItem = viewModel::moveFolderEblanApplicationInfoGridItem,
            onResetGridAfterMoveFolderEblanApplicationInfo = viewModel::resetGridAfterMoveFolderEblanApplicationInfo,
            onMoveFolderEblanApplicationInfoGridItemOutsideFolder = viewModel::moveFolderEblanApplicationInfoGridItemOutsideFolder,
            onDragFolderEblanApplicationInfo = viewModel::dragFolderEblanApplicationInfoToGrid,
            onResetFolderEblanApplicationInfoEntries = viewModel::resetFolderEblanApplicationInfoEntries,
            onCloseFolderEblanApplicationInfoEntries = viewModel::closeFolderEblanApplicationInfoEntries,
            onDeleteFolderEblanApplicationInfoGridItems = viewModel::deleteFolderEblanApplicationInfoGridItems,
            onUpdateGridItemsAfterMoveNewFolder = viewModel::updateGridItemsAfterMoveNewFolder,
            // AI Organizer Callbacks
            onGenerateAppOrganizationPlan = viewModel::generateAppOrganizationPlan,
            onCancelAppOrganizationPlan = viewModel::cancelAppOrganizationPlan,
            onApplyAppOrganizationPlan = viewModel::applyAppOrganizationPlan,
            onResetAppOrganizationPlan = viewModel::resetAppOrganizationPlan,
            onClearAppDrawerOrganization = viewModel::clearAppDrawerOrganization,
        )
    }
}

@Composable
internal fun HomeScreen(
    // General State
    homeUiState: HomeUiState,
    screen: Screen,
    isVisibleOverlay: Boolean,
    configureResultCode: Int?,
    modifier: Modifier = Modifier,
    // Pages and Grid Data
    pageItems: List<PageItem>?,
    gridItemSource: GridItemSource?,
    pinGridItem: GridItem?,
    resizeGridItem: GridItem?,
    movedGridItemResult: MoveGridItemResult?,
    // Folders Data
    folderGridItemEntries: List<FolderEntry>,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    folderEblanApplicationInfoPopupsFlow: StateFlow<Map<String, FolderEblanApplicationInfoPopup>>,
    moveFolderEblanApplicationInfoGridItemResult: MoveFolderEblanApplicationInfoGridItemResult?,
    // App Widgets Shortcuts and Applications Data
    eblanAppWidgetProviderInfosFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanAppWidgetProviderInfo>>>>,
    eblanAppWidgetProviderInfosGroup: Map<String, List<EblanAppWidgetProviderInfo>>,
    eblanApplicationInfoTagsFlow: StateFlow<List<EblanApplicationInfoTag>>,
    eblanShortcutConfigsFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanShortcutConfig>>>>,
    eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
    universalSearchResultFlow: StateFlow<UniversalSearchResult>,
    searchZeroStateFlow: StateFlow<SearchZeroState>,
    getEblanApplicationInfosByTagFlow: StateFlow<GetEblanApplicationInfosByTag>,
    aiOrganizerUiStateFlow: StateFlow<AiOrganizerUiState>,
    // Screen and Settings Callbacks
    onUpdateScreen: (Screen) -> Unit,
    onSettings: () -> Unit,
    // Sync and Configure Callbacks
    onStartSyncData: () -> Unit,
    onStopSyncData: () -> Unit,
    onResetConfigureResultCode: () -> Unit,
    // Package and Shortcut Change Callbacks
    onPackageAdded: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageRemoved: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onShortcutsChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    // Page Editing Callbacks
    onEditPage: (
        gridItems: List<GridItem>,
        associate: Associate,
    ) -> Unit,
    onSaveEditPage: (
        id: Int,
        pageItems: List<PageItem>,
        pageItemsToDelete: List<PageItem>,
        associate: Associate,
    ) -> Unit,
    // Application and Widget Queries Callbacks
    onGetEblanAppWidgetProviderInfosByLabel: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSaveSearchHistory: (String) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onGetEblanApplicationInfosByTagId: (Long?) -> Unit,
    onGetEblanShortcutConfigsByLabel: (String) -> Unit,
    // Grid and Application Management Callbacks
    onEditApplicationInfo: (
        serialNumber: Long,
        componentName: String,
    ) -> Unit,
    onResetGrid: () -> Unit,
    onDeleteGridItem: (GridItem) -> Unit,
    onResetGridAfterDeleteGridItem: (GridItem) -> Unit,
    onEditGridItem: (String) -> Unit,
    onGetPinGridItem: (PinItemRequestType) -> Unit,
    onResetPinGridItem: () -> Unit,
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
    onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    onUpdateGridItemsAfterMove: (MoveGridItemResult) -> Unit,
    onResizeGridItem: (
        gridItem: GridItem,
        columns: Int,
        rows: Int,
    ) -> Unit,
    onUpdateResizeGridItem: (GridItem) -> Unit,
    onResetGridAfterResize: () -> Unit,
    onUpdateGridItemSource: (GridItemSource) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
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
    // Folder Management Callbacks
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
    onResetGridAfterMoveFolder: () -> Unit,
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onDeleteFolderEntry: (FolderEntry) -> Unit,
    onResetFolderGridItemEntries: () -> Unit,
    onCloseFolderGridItemEntries: () -> Unit,
    onShowFolderWhenDragging: (
        folderEntry: FolderEntry,
        movingGridItem: GridItem,
    ) -> Unit,
    onUpsertFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
    onDeleteFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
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
    onResetGridAfterMoveFolderEblanApplicationInfo: () -> Unit,
    onMoveFolderEblanApplicationInfoGridItemOutsideFolder: (
        folderId: String,
        isFolder: Boolean,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onResetFolderEblanApplicationInfoEntries: () -> Unit,
    onCloseFolderEblanApplicationInfoEntries: () -> Unit,
    onDeleteFolderEblanApplicationInfoGridItems: (String) -> Unit,
    onUpdateGridItemsAfterMoveNewFolder: (
        folderGridItems: List<GridItem>,
        moveGridItemResult: MoveGridItemResult,
    ) -> Unit,
    // AI Organizer Callbacks
    onGenerateAppOrganizationPlan: (
        aiOrganizerSettings: AiOrganizerSettings,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) -> Unit,
    onCancelAppOrganizationPlan: () -> Unit,
    onApplyAppOrganizationPlan: (AppOrganizationPlan) -> Unit,
    onResetAppOrganizationPlan: () -> Unit,
    onClearAppDrawerOrganization: (
        clearTags: Boolean,
        clearFolders: Boolean,
    ) -> Unit,
) {
    val paddingValues = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .asPaddingValues()

    val screenIntSize = LocalWindowInfo.current.containerSize

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        if (homeUiState is HomeUiState.Success && screenIntSize != IntSize.Zero) {
            Success(
                // State
                homeData = homeUiState.homeData,
                screen = screen,
                screenWidth = screenIntSize.width,
                screenHeight = screenIntSize.height,
                paddingValues = paddingValues,
                isVisibleOverlay = isVisibleOverlay,
                configureResultCode = configureResultCode,
                pageItems = pageItems,
                // Data Providers
                eblanAppWidgetProviderInfosFlow = eblanAppWidgetProviderInfosFlow,
                eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
                eblanApplicationInfoTagsFlow = eblanApplicationInfoTagsFlow,
                eblanShortcutConfigsFlow = eblanShortcutConfigsFlow,
                eblanShortcutInfosGroup = eblanShortcutInfosGroup,
                universalSearchResultFlow = universalSearchResultFlow,
                searchZeroStateFlow = searchZeroStateFlow,
                getEblanApplicationInfosByTagFlow = getEblanApplicationInfosByTagFlow,
                aiOrganizerUiStateFlow = aiOrganizerUiStateFlow,
                // Folder Entries
                folderGridItemEntries = folderGridItemEntries,
                folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                folderEblanApplicationInfoPopupsFlow = folderEblanApplicationInfoPopupsFlow,
                // Grid Interaction State
                pinGridItem = pinGridItem,
                resizeGridItem = resizeGridItem,
                gridItemSource = gridItemSource,
                movedGridItemResult = movedGridItemResult,
                moveFolderEblanApplicationInfoGridItemResult = moveFolderEblanApplicationInfoGridItemResult,
                // Screen and Overlay Actions
                onUpdateScreen = onUpdateScreen,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onResetConfigureResultCode = onResetConfigureResultCode,
                onSettings = onSettings,
                onStartSyncData = onStartSyncData,
                onStopSyncData = onStopSyncData,
                // Grid Management Actions
                onResetGrid = onResetGrid,
                onEditPage = onEditPage,
                onSaveEditPage = onSaveEditPage,
                // Application Info Query Actions
                onUpdateSearchQuery = onUpdateSearchQuery,
                onSaveSearchHistory = onSaveSearchHistory,
                onDeleteSearchHistory = onDeleteSearchHistory,
                onGetEblanApplicationInfosByTagId = onGetEblanApplicationInfosByTagId,
                onGetEblanAppWidgetProviderInfosByLabel = onGetEblanAppWidgetProviderInfosByLabel,
                onGetEblanShortcutConfigsByLabel = onGetEblanShortcutConfigsByLabel,
                // Grid Item Actions
                onEditApplicationInfo = onEditApplicationInfo,
                onEditGridItem = onEditGridItem,
                onDeleteGridItem = onDeleteGridItem,
                onResetGridAfterDeleteGridItem = onResetGridAfterDeleteGridItem,
                onMoveGridItem = onMoveGridItem,
                onCancelPendingMoveGridItem = onCancelPendingMoveGridItem,
                onUpdateGridItemsAfterMove = onUpdateGridItemsAfterMove,
                onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                // Pin Item Actions
                onGetPinGridItem = onGetPinGridItem,
                onResetPinGridItem = onResetPinGridItem,
                onUpdateShortcutConfigIntoShortcutInfoGridItem = onUpdateShortcutConfigIntoShortcutInfoGridItem,
                onUpdateShortcutConfigGridItem = onUpdateShortcutConfigGridItem,
                // Resize Grid Item Actions
                onResizeGridItem = onResizeGridItem,
                onUpdateResizeGridItem = onUpdateResizeGridItem,
                onResetGridAfterResize = onResetGridAfterResize,
                // Grid Item Source Actions
                onUpdateGridItemSource = onUpdateGridItemSource,
                // Folder Grid Item Actions
                onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
                onDeleteFolderEntry = onDeleteFolderEntry,
                onResetFolderGridItemEntries = onResetFolderGridItemEntries,
                onCloseFolderGridItemEntries = onCloseFolderGridItemEntries,
                onShowFolderWhenDragging = onShowFolderWhenDragging,
                onMoveFolderGridItem = onMoveFolderGridItem,
                onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
                onResetGridAfterMoveFolder = onResetGridAfterMoveFolder,
                // Folder Application Info Actions
                onUpsertFolderEblanApplicationInfoEntry = onUpsertFolderEblanApplicationInfoEntry,
                onDeleteFolderEblanApplicationInfoEntry = onDeleteFolderEblanApplicationInfoEntry,
                onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
                onCloseFolderEblanApplicationInfoEntries = onCloseFolderEblanApplicationInfoEntries,
                onEditFolderApplicationInfo = onEditFolderApplicationInfo,
                onUpdateMoveFolderEblanApplicationInfoGridItemResult = onUpdateMoveFolderEblanApplicationInfoGridItemResult,
                onMoveFolderEblanApplicationInfoGridItem = onMoveFolderEblanApplicationInfoGridItem,
                onResetGridAfterMoveFolderEblanApplicationInfo = onResetGridAfterMoveFolderEblanApplicationInfo,
                onMoveFolderEblanApplicationInfoGridItemOutsideFolder = onMoveFolderEblanApplicationInfoGridItemOutsideFolder,
                onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                onDeleteFolderEblanApplicationInfoGridItems = onDeleteFolderEblanApplicationInfoGridItems,
                // Package Lifecycle Actions
                onPackageAdded = onPackageAdded,
                onPackageChanged = onPackageChanged,
                onPackageRemoved = onPackageRemoved,
                onShortcutsChanged = onShortcutsChanged,
                // New Folder Actions
                onUpdateGridItemsAfterMoveNewFolder = onUpdateGridItemsAfterMoveNewFolder,
                // AI Organizer Actions
                onGenerateAppOrganizationPlan = onGenerateAppOrganizationPlan,
                onCancelAppOrganizationPlan = onCancelAppOrganizationPlan,
                onApplyAppOrganizationPlan = onApplyAppOrganizationPlan,
                onResetAppOrganizationPlan = onResetAppOrganizationPlan,
                onClearAppDrawerOrganization = onClearAppDrawerOrganization,
            )
        }
    }
}

@Composable
private fun Success(
    // State
    homeData: HomeData,
    screen: Screen,
    screenWidth: Int,
    screenHeight: Int,
    paddingValues: PaddingValues,
    isVisibleOverlay: Boolean,
    configureResultCode: Int?,
    pageItems: List<PageItem>?,
    // Data Providers
    eblanAppWidgetProviderInfosFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanAppWidgetProviderInfo>>>>,
    eblanAppWidgetProviderInfosGroup: Map<String, List<EblanAppWidgetProviderInfo>>,
    eblanApplicationInfoTagsFlow: StateFlow<List<EblanApplicationInfoTag>>,
    eblanShortcutConfigsFlow: StateFlow<Map<EblanUser, Map<EblanApplicationInfoGroup, List<EblanShortcutConfig>>>>,
    eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
    universalSearchResultFlow: StateFlow<UniversalSearchResult>,
    searchZeroStateFlow: StateFlow<SearchZeroState>,
    getEblanApplicationInfosByTagFlow: StateFlow<GetEblanApplicationInfosByTag>,
    aiOrganizerUiStateFlow: StateFlow<AiOrganizerUiState>,
    // Folder Entries
    folderGridItemEntries: List<FolderEntry>,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    folderEblanApplicationInfoPopupsFlow: StateFlow<Map<String, FolderEblanApplicationInfoPopup>>,
    // Grid Interaction State
    pinGridItem: GridItem?,
    resizeGridItem: GridItem?,
    gridItemSource: GridItemSource?,
    movedGridItemResult: MoveGridItemResult?,
    moveFolderEblanApplicationInfoGridItemResult: MoveFolderEblanApplicationInfoGridItemResult?,
    // Modifier
    modifier: Modifier = Modifier,
    // Screen and Overlay Actions
    onUpdateScreen: (Screen) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onResetConfigureResultCode: () -> Unit,
    onSettings: () -> Unit,
    onStartSyncData: () -> Unit,
    onStopSyncData: () -> Unit,
    // Grid Management Actions
    onResetGrid: () -> Unit,
    onEditPage: (
        gridItems: List<GridItem>,
        associate: Associate,
    ) -> Unit,
    onSaveEditPage: (
        id: Int,
        pageItems: List<PageItem>,
        pageItemsToDelete: List<PageItem>,
        associate: Associate,
    ) -> Unit,
    // Application Info Query Actions
    onUpdateSearchQuery: (String) -> Unit,
    onSaveSearchHistory: (String) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onGetEblanApplicationInfosByTagId: (Long?) -> Unit,
    onGetEblanAppWidgetProviderInfosByLabel: (String) -> Unit,
    onGetEblanShortcutConfigsByLabel: (String) -> Unit,
    // Grid Item Actions
    onEditApplicationInfo: (
        serialNumber: Long,
        componentName: String,
    ) -> Unit,
    onEditGridItem: (String) -> Unit,
    onDeleteGridItem: (GridItem) -> Unit,
    onResetGridAfterDeleteGridItem: (GridItem) -> Unit,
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
    onUpdateGridItemsAfterMove: (MoveGridItemResult) -> Unit,
    onUpdateMoveGridItemResult: (MoveGridItemResult) -> Unit,
    // Pin Item Actions
    onGetPinGridItem: (PinItemRequestType) -> Unit,
    onResetPinGridItem: () -> Unit,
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
    // Resize Grid Item Actions
    onResizeGridItem: (
        gridItem: GridItem,
        columns: Int,
        rows: Int,
    ) -> Unit,
    onUpdateResizeGridItem: (GridItem) -> Unit,
    onResetGridAfterResize: () -> Unit,
    // Grid Item Source Actions
    onUpdateGridItemSource: (GridItemSource) -> Unit,
    // Folder Grid Item Actions
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onDeleteFolderEntry: (FolderEntry) -> Unit,
    onResetFolderGridItemEntries: () -> Unit,
    onCloseFolderGridItemEntries: () -> Unit,
    onShowFolderWhenDragging: (
        folderEntry: FolderEntry,
        movingGridItem: GridItem,
    ) -> Unit,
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
    onResetGridAfterMoveFolder: () -> Unit,
    // Folder Application Info Actions
    onUpsertFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
    onDeleteFolderEblanApplicationInfoEntry: (FolderEntry) -> Unit,
    onResetFolderEblanApplicationInfoEntries: () -> Unit,
    onCloseFolderEblanApplicationInfoEntries: () -> Unit,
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
    onResetGridAfterMoveFolderEblanApplicationInfo: () -> Unit,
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
    // Package Lifecycle Actions
    onPackageAdded: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onPackageRemoved: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    onShortcutsChanged: (
        serialNumber: Long,
        packageName: String,
    ) -> Unit,
    // New Folder Actions
    onUpdateGridItemsAfterMoveNewFolder: (
        folderGridItems: List<GridItem>,
        moveGridItemResult: MoveGridItemResult,
    ) -> Unit,
    // AI Organizer Actions
    onGenerateAppOrganizationPlan: (
        aiOrganizerSettings: AiOrganizerSettings,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) -> Unit,
    onCancelAppOrganizationPlan: () -> Unit,
    onApplyAppOrganizationPlan: (AppOrganizationPlan) -> Unit,
    onResetAppOrganizationPlan: () -> Unit,
    onClearAppDrawerOrganization: (
        clearTags: Boolean,
        clearFolders: Boolean,
    ) -> Unit,
) {
    val activity = LocalActivity.current
    val homeSettings = homeData.userData.homeSettings

    val textColor by produceHomeTextColorState(
        theme = homeData.userData.generalSettings.theme,
    )

    DisposableEffect(
        key1 = activity,
        key2 = homeSettings.showStatusBar,
        key3 = homeSettings.showNavigationBar,
    ) {
        val window = activity?.window ?: return@DisposableEffect onDispose {}

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)

        val systemBars = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()

        val hiddenSystemBars = (if (!homeSettings.showStatusBar) WindowInsetsCompat.Type.statusBars() else 0) or
            (if (!homeSettings.showNavigationBar) WindowInsetsCompat.Type.navigationBars() else 0)

        if (hiddenSystemBars != 0) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(hiddenSystemBars)
        } else {
            insetsController.show(systemBars)
        }

        onDispose {
            insetsController.show(systemBars)
        }
    }

    AnimatedContent(
        modifier = modifier,
        targetState = screen,
    ) { targetState ->
        when (targetState) {
            Screen.Pager -> {
                ReportDrawn()

                PagerScreen(
                    // Screen Dimensions
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    // Settings
                    homeSettings = homeData.userData.homeSettings,
                    folderSettings = homeData.userData.folderSettings,
                    appDrawerSettings = homeData.userData.appDrawerSettings,
                    searchSettings = homeData.userData.searchSettings,
                    aiOrganizerSettings = homeData.userData.aiOrganizerSettings,
                    gestureSettings = homeData.userData.gestureSettings,
                    syncData = homeData.userData.experimentalSettings.syncData,
                    lockMovement = homeData.userData.experimentalSettings.lockMovement,
                    animations = homeData.userData.experimentalSettings.animations,
                    textColor = textColor,
                    // System Features
                    hasSystemFeatureAppWidgets = homeData.hasSystemFeatureAppWidgets,
                    hasShortcutHostPermission = homeData.hasShortcutHostPermission,
                    // Data
                    gridItems = homeData.gridItems,
                    gridItemsByPage = homeData.gridItemsByPage,
                    dockGridItemsByPage = homeData.dockGridItemsByPage,
                    folderGridItemEntries = folderGridItemEntries,
                    folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                    eblanApplicationInfoTagsFlow = eblanApplicationInfoTagsFlow,
                    eblanAppWidgetProviderInfosFlow = eblanAppWidgetProviderInfosFlow,
                    eblanAppWidgetProviderInfosGroup = eblanAppWidgetProviderInfosGroup,
                    eblanShortcutConfigsFlow = eblanShortcutConfigsFlow,
                    eblanShortcutInfosGroup = eblanShortcutInfosGroup,
                    folderPopups = homeData.folderPopups,
                    folderEblanApplicationInfoPopupsFlow = folderEblanApplicationInfoPopupsFlow,
                    iconPackFilePaths = homeData.iconPackFilePaths,
                    universalSearchResultFlow = universalSearchResultFlow,
                    searchZeroStateFlow = searchZeroStateFlow,
                    getEblanApplicationInfosByTagFlow = getEblanApplicationInfosByTagFlow,
                    aiOrganizerUiStateFlow = aiOrganizerUiStateFlow,
                    // State
                    configureResultCode = configureResultCode,
                    moveGridItemResult = movedGridItemResult,
                    moveFolderEblanApplicationInfoGridItemResult = moveFolderEblanApplicationInfoGridItemResult,
                    pinGridItem = pinGridItem,
                    resizeGridItem = resizeGridItem,
                    gridItemSource = gridItemSource,
                    isVisibleOverlay = isVisibleOverlay,
                    // Layout
                    paddingValues = paddingValues,
                    // Callbacks - Data Management
                    onStartSyncData = onStartSyncData,
                    onStopSyncData = onStopSyncData,
                    onResetGrid = onResetGrid,
                    onResetConfigureResultCode = onResetConfigureResultCode,
                    onResetPinGridItem = onResetPinGridItem,
                    onResetFolderGridItemEntries = onResetFolderGridItemEntries,
                    onCloseFolderGridItemEntries = onCloseFolderGridItemEntries,
                    onResetFolderEblanApplicationInfoEntries = onResetFolderEblanApplicationInfoEntries,
                    onCloseFolderEblanApplicationInfoEntries = onCloseFolderEblanApplicationInfoEntries,
                    // Callbacks - Grid Item Actions
                    onDeleteGridItem = onDeleteGridItem,
                    onResetGridAfterDeleteGridItem = onResetGridAfterDeleteGridItem,
                    onUpdateGridItemsAfterMove = onUpdateGridItemsAfterMove,
                    onEditGridItem = onEditGridItem,
                    onMoveGridItem = onMoveGridItem,
                    onCancelPendingMoveGridItem = onCancelPendingMoveGridItem,
                    onResizeGridItem = onResizeGridItem,
                    onResizeCancel = onResetGridAfterResize,
                    onResizeEnd = onResetGridAfterResize,
                    onUpdateResizeGridItem = onUpdateResizeGridItem,
                    onUpdateGridItemSource = onUpdateGridItemSource,
                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                    onUpdateMoveGridItemResult = onUpdateMoveGridItemResult,
                    onUpdateGridItemsAfterMoveNewFolder = onUpdateGridItemsAfterMoveNewFolder,
                    onUpdateShortcutConfigIntoShortcutInfoGridItem = onUpdateShortcutConfigIntoShortcutInfoGridItem,
                    onUpdateShortcutConfigGridItem = onUpdateShortcutConfigGridItem,
                    // Callbacks - Folder Actions
                    onResetGridAfterMoveFolder = onResetGridAfterMoveFolder,
                    onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
                    onDeleteFolderGridItemEntry = onDeleteFolderEntry,
                    onUpsertFolderEblanApplicationInfoEntry = onUpsertFolderEblanApplicationInfoEntry,
                    onDeleteFolderEblanApplicationInfoEntry = onDeleteFolderEblanApplicationInfoEntry,
                    onMoveFolderGridItem = onMoveFolderGridItem,
                    onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
                    onShowFolderWhenDragging = onShowFolderWhenDragging,
                    onEditFolderApplicationInfo = onEditFolderApplicationInfo,
                    onUpdateMoveFolderEblanApplicationInfoGridItemResult = onUpdateMoveFolderEblanApplicationInfoGridItemResult,
                    onMoveFolderEblanApplicationInfoGridItem = onMoveFolderEblanApplicationInfoGridItem,
                    onDragEndAfterMoveFolderEblanApplicationInfo = onResetGridAfterMoveFolderEblanApplicationInfo,
                    onMoveFolderEblanApplicationInfoGridItemOutsideFolder = onMoveFolderEblanApplicationInfoGridItemOutsideFolder,
                    onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                    onDeleteFolderEblanApplicationInfoGridItems = onDeleteFolderEblanApplicationInfoGridItems,
                    // Callbacks - Application Info Actions
                    onEditApplicationInfo = onEditApplicationInfo,
                    onPackageRemoved = onPackageRemoved,
                    onPackageAdded = onPackageAdded,
                    onPackageChanged = onPackageChanged,
                    onShortcutsChanged = onShortcutsChanged,
                    // Callbacks - Page and Widget Actions
                    onEditPage = onEditPage,
                    onGetEblanAppWidgetProviderInfosByLabel = onGetEblanAppWidgetProviderInfosByLabel,
                    onUpdateSearchQuery = onUpdateSearchQuery,
                    onSaveSearchHistory = onSaveSearchHistory,
                    onDeleteSearchHistory = onDeleteSearchHistory,
                    onGetEblanApplicationInfosByTagId = onGetEblanApplicationInfosByTagId,
                    onGetEblanShortcutConfigsByLabel = onGetEblanShortcutConfigsByLabel,
                    onGetPinGridItem = onGetPinGridItem,
                    // Callbacks - General UI
                    onSettings = onSettings,
                    onGenerateAppOrganizationPlan = onGenerateAppOrganizationPlan,
                    onCancelAppOrganizationPlan = onCancelAppOrganizationPlan,
                    onApplyAppOrganizationPlan = onApplyAppOrganizationPlan,
                    onResetAppOrganizationPlan = onResetAppOrganizationPlan,
                    onClearAppDrawerOrganization = onClearAppDrawerOrganization,
                )
            }

            Screen.Loading -> LoadingScreen()

            Screen.EditGridPage -> {
                EditGridPageScreen(
                    // Content
                    pageItems = pageItems,
                    folderPopupGridItems = homeData.folderPopups,
                    iconPackFilePaths = homeData.iconPackFilePaths,
                    // Layout
                    paddingValues = paddingValues,
                    screenWidth = screenWidth,
                    screenHeight = screenHeight,
                    // Configuration
                    hasShortcutHostPermission = homeData.hasShortcutHostPermission,
                    initialPage = homeData.userData.homeSettings.initialPage,
                    columns = homeData.userData.homeSettings.columns,
                    rows = homeData.userData.homeSettings.rows,
                    gridItemSettings = homeData.userData.homeSettings.gridItemSettings,
                    folderCornerRadius = homeData.userData.folderSettings.folderCornerRadius,
                    // Appearance
                    textColor = textColor,
                    folderBackgroundColor = homeData.userData.folderSettings.folderBackgroundColor,
                    customFolderBackgroundColor = homeData.userData.folderSettings.customFolderBackgroundColor,
                    folderBorderColor = homeData.userData.folderSettings.folderBorderColor,
                    customFolderBorderColor = homeData.userData.folderSettings.customFolderBorderColor,
                    folderBorderWidth = homeData.userData.folderSettings.borderWidth,
                    folderPreviewStyle = homeData.userData.folderSettings.folderPreviewStyle,
                    folderPreviewColumns = homeData.userData.folderSettings.folderPreviewColumns,
                    folderPreviewRows = homeData.userData.folderSettings.folderPreviewRows,
                    folderPreviewItemCount = homeData.userData.folderSettings.folderPreviewItemCount,
                    systemCustomTextColor = homeData.userData.homeSettings.gridItemSettings.customTextColor,
                    // Actions
                    onSaveEditPage = onSaveEditPage,
                    onUpdateScreen = onUpdateScreen,
                )
            }

            Screen.EditDockGridPage -> {
                EditDockGridPageScreen(
                    // Content
                    pageItems = pageItems,
                    folderPopupGridItems = homeData.folderPopups,
                    hasShortcutHostPermission = homeData.hasShortcutHostPermission,
                    // Settings
                    dockInitialPage = homeData.userData.homeSettings.dockInitialPage,
                    rows = homeData.userData.homeSettings.rows,
                    dockColumns = homeData.userData.homeSettings.dockColumns,
                    dockRows = homeData.userData.homeSettings.dockRows,
                    pageIndicatorType = homeData.userData.homeSettings.pageIndicatorType,
                    dockGridItemSettings = homeData.userData.homeSettings.dockGridItemSettings,
                    folderCornerRadius = homeData.userData.folderSettings.folderCornerRadius,
                    // Appearance
                    textColor = textColor,
                    systemCustomTextColor = homeData.userData.homeSettings.dockGridItemSettings.customTextColor,
                    folderBackgroundColor = homeData.userData.folderSettings.folderBackgroundColor,
                    customFolderBackgroundColor = homeData.userData.folderSettings.customFolderBackgroundColor,
                    folderBorderColor = homeData.userData.folderSettings.folderBorderColor,
                    customFolderBorderColor = homeData.userData.folderSettings.customFolderBorderColor,
                    folderBorderWidth = homeData.userData.folderSettings.borderWidth,
                    folderPreviewStyle = homeData.userData.folderSettings.folderPreviewStyle,
                    folderPreviewColumns = homeData.userData.folderSettings.folderPreviewColumns,
                    folderPreviewRows = homeData.userData.folderSettings.folderPreviewRows,
                    folderPreviewItemCount = homeData.userData.folderSettings.folderPreviewItemCount,
                    iconPackFilePaths = homeData.iconPackFilePaths,
                    // Layout
                    paddingValues = paddingValues,
                    screenHeight = screenHeight,
                    // Callbacks
                    onSaveEditPage = onSaveEditPage,
                    onUpdateScreen = onUpdateScreen,
                )
            }
        }
    }

    RequestPermissionsEffect()
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun RequestPermissionsEffect(modifier: Modifier = Modifier) {
    val permissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            add(Manifest.permission.CALL_PHONE)
        }
    }

    val notificationsPermissionState =
        rememberMultiplePermissionsState(
            permissions = permissions,
        )

    var showTextDialog by remember { mutableStateOf(false) }

    LaunchedEffect(notificationsPermissionState) {
        if (notificationsPermissionState.shouldShowRationale) {
            showTextDialog = true
        } else {
            notificationsPermissionState.launchMultiplePermissionRequest()
        }
    }

    if (showTextDialog) {
        TextDialog(
            // Content
            title = stringResource(R.string.request_permissions),
            text = stringResource(R.string.allow_permissions_so_we_can_inform_you_about_important_crash_reports_and_make_phone_shortcuts),
            // Layout
            modifier = modifier,
            // Callbacks
            onDismissRequest = {
                showTextDialog = false
            },
            onClick = {
                notificationsPermissionState.launchMultiplePermissionRequest()

                showTextDialog = false
            },
        )
    }
}

@Composable
private fun produceHomeTextColorState(
    theme: Theme,
): State<TextColor> {
    val wallpaperManager = LocalWallpaperManager.current
    val isSystemDarkTheme = isSystemInDarkTheme()

    return produceState(
        TextColor.System,
        theme,
        wallpaperManager,
        isSystemDarkTheme,
    ) {
        wallpaperManager.getColorsChanged().collect { colorHints ->
            value = if (colorHints != null) {
                if (colorHints and wallpaperManager.hintSupportsDarkText != 0) {
                    TextColor.Dark
                } else {
                    TextColor.Light
                }
            } else {
                when (theme) {
                    Theme.Light -> TextColor.Light

                    Theme.Dark -> TextColor.Dark

                    Theme.System,
                    Theme.Wallpaper,
                    -> if (isSystemDarkTheme) TextColor.Dark else TextColor.Light
                }
            }
        }
    }
}

@Composable
private fun TextDialog(
    // Content
    title: String,
    text: String,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onClick: () -> Unit,
) {
    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = text,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(R.string.later))
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onClick,
            ) {
                Text(text = stringResource(commonR.string.okay))
            }
        }
    }
}
