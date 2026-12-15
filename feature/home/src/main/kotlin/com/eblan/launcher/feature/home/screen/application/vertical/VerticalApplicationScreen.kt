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
package com.eblan.launcher.feature.home.screen.application.vertical

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.BottomSheetDefaults.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.application.AppDrawerGridItem
import com.eblan.launcher.domain.model.application.AppDrawerGridItemData
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserPageKey
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.SearchBarPosition
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.rememberNestedScrollConnectionEffect
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.ApplicationSearchBar
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoTabRow
import com.eblan.launcher.feature.home.screen.application.FolderEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.QuiteModeScreen
import com.eblan.launcher.feature.home.screen.application.TagElevatedFilterChip
import com.eblan.launcher.feature.home.screen.application.privateSpace
import com.eblan.launcher.feature.home.util.getApplicationScreenTextColor
import com.eblan.launcher.ui.local.LocalUserManager
import com.eblan.launcher.ui.settings.produceIsDefaultLauncherState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerticalApplicationScreen(
    // Layout and Transition
    sharedTransitionScope: SharedTransitionScope,
    screenHeight: Int,
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    // Application Info
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    eblanApplicationInfos: Map<EblanUserPageKey, List<AppDrawerGridItem>>,
    iconPackFilePaths: Map<String, String?>,
    privateSerialNumber: Long?,
    isPrivateSpaceVisible: Boolean,
    isPrivateQuietModeEnabled: Boolean,
    privateEblanApplicationInfos: List<EblanApplicationInfo>,
    horizontalPagerState: PagerState,
    selectedEblanApplicationInfoTagId: Long?,
    // Folder Configuration
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    isVisibleFolderEblanApplicationInfos: Boolean,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    // System and Appearance
    appDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    searchBarPosition: SearchBarPosition,
    gridItemSettings: GridItemSettings,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    animations: Boolean,
    isSearchSharedBoundsEnabled: Boolean,
    // Gesture and Interaction State
    drag: Drag,
    swipeYProvider: () -> Float,
    isSwiping: Boolean,
    isVisibleOverlay: Boolean,
    isVisibleSearchScreen: Boolean,
    enableAiOrganizer: Boolean,
    // Callbacks
    onDismiss: () -> Unit,
    onDragEnd: () -> Unit,
    onUpdateSelectedEblanApplicationInfoTagId: (Long?) -> Unit,
    onVerticalDrag: (Float) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onTapSearchBar: () -> Unit,
    onTapAiOrganizer: () -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressFolderApplicationInfo: (
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
    onTapFolderApplicationInfo: (folderEntry: FolderEntry) -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val eblanUsers =
        remember(eblanApplicationInfos) {
            eblanApplicationInfos.keys.map { currentEblanUserPageKey ->
                currentEblanUserPageKey.eblanUser
            }.distinctBy { currentEblanUser ->
                currentEblanUser.serialNumber
            }
        }

    val leftPadding = with(density) {
        paddingValues.calculateLeftPadding(layoutDirection).roundToPx()
    }

    val topPadding = with(density) {
        paddingValues.calculateTopPadding().roundToPx()
    }

    val contentPadding = PaddingValues(
        bottom = when (searchBarPosition) {
            SearchBarPosition.Top, SearchBarPosition.None -> {
                paddingValues.calculateBottomPadding()
            }

            SearchBarPosition.Bottom -> 0.dp
        },
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = paddingValues.calculateStartPadding(layoutDirection),
                end = paddingValues.calculateEndPadding(layoutDirection),
                bottom = when (searchBarPosition) {
                    SearchBarPosition.Top, SearchBarPosition.None -> 0.dp
                    SearchBarPosition.Bottom -> paddingValues.calculateBottomPadding()
                },
            ),
    ) {
        DragHandle(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = getApplicationScreenTextColor(
                // Background Colors
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                // Text Colors
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Defaults
                defaultColor = MaterialTheme.colorScheme.onSurface,
            ),
        )

        if (searchBarPosition == SearchBarPosition.Top) {
            ApplicationSearchBar(
                // Layout and Transition
                sharedTransitionScope = sharedTransitionScope,
                // State
                sharedBoundsEnabled = isSearchSharedBoundsEnabled,
                isVisibleOverlay = isVisibleOverlay,
                isVisibleSearchScreen = isVisibleSearchScreen,
                enableAiOrganizer = enableAiOrganizer,
                // Appearance
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Callbacks
                onTapSearchBar = onTapSearchBar,
                onTapAiOrganizer = onTapAiOrganizer,
            )
        }

        if (eblanApplicationInfoTags.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = EblanSpacing.medium),
                horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
            ) {
                items(
                    items = eblanApplicationInfoTags,
                    key = { currentEblanApplicationInfoTag -> currentEblanApplicationInfoTag.id },
                    contentType = { "tag" },
                ) { currentEblanApplicationInfoTag ->
                    TagElevatedFilterChip(
                        // Data
                        eblanApplicationInfoTag = currentEblanApplicationInfoTag,
                        selectedEblanApplicationInfoTag = selectedEblanApplicationInfoTagId,
                        // Callbacks
                        onUpdateEblanApplicationInfoTag = onUpdateSelectedEblanApplicationInfoTagId,
                    )
                }
            }
        }

        if (eblanUsers.size > 1) {
            EblanApplicationInfoTabRow(
                // Data
                eblanUsers = eblanUsers,
                eblanApplicationInfoKeys = eblanApplicationInfos.keys,
                // State
                currentPage = horizontalPagerState.currentPage,
                // Appearance
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Callbacks
                onAnimateScrollToPage = horizontalPagerState::animateScrollToPage,
            )
        }

        HorizontalPager(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            state = horizontalPagerState,
            userScrollEnabled = !isVisibleOverlay,
        ) { index ->
            EblanApplicationInfosPage(
                // Scope and Layout
                sharedTransitionScope = sharedTransitionScope,
                leftPadding = leftPadding,
                topPadding = topPadding,
                contentPadding = contentPadding,
                screenHeight = screenHeight,
                index = index,
                // Animation and State
                isVisibleOverlay = isVisibleOverlay,
                swipeYProvider = swipeYProvider,
                isSwiping = isSwiping,
                animations = animations,
                isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                // Settings and Data
                appDrawerColumns = appDrawerColumns,
                appDrawerRowsHeight = appDrawerRowsHeight,
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                gridItemSettings = gridItemSettings,
                eblanApplicationInfos = eblanApplicationInfos,
                iconPackFilePaths = iconPackFilePaths,
                privateSerialNumber = privateSerialNumber,
                isPrivateSpaceVisible = isPrivateSpaceVisible,
                isPrivateQuietModeEnabled = isPrivateQuietModeEnabled,
                privateEblanApplicationInfos = privateEblanApplicationInfos,
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                // Folder Appearance
                folderCornerRadius = folderCornerRadius,
                folderBackgroundColor = folderBackgroundColor,
                customFolderBackgroundColor = customFolderBackgroundColor,
                folderBorderColor = folderBorderColor,
                customFolderBorderColor = customFolderBorderColor,
                folderBorderWidth = folderBorderWidth,
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewColumns = folderPreviewColumns,
                folderPreviewRows = folderPreviewRows,
                folderPreviewItemCount = folderPreviewItemCount,
                folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                // System Colors
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Drag and Drop State
                drag = drag,
                // Drag and Drop Callbacks
                onDismiss = onDismiss,
                onDragEnd = onDragEnd,
                onVerticalDrag = onVerticalDrag,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                onDragApplicationInfo = onDragApplicationInfo,
                // Long Press and Tap Callbacks
                onLongPressApplicationInfo = onLongPressApplicationInfo,
                onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
                onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                onTapFolderApplicationInfo = onTapFolderApplicationInfo,
            )
        }

        if (searchBarPosition == SearchBarPosition.Bottom) {
            ApplicationSearchBar(
                // Layout and Transition
                sharedTransitionScope = sharedTransitionScope,
                // State
                sharedBoundsEnabled = isSearchSharedBoundsEnabled,
                isVisibleOverlay = isVisibleOverlay,
                isVisibleSearchScreen = isVisibleSearchScreen,
                enableAiOrganizer = enableAiOrganizer,
                // Appearance
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Callbacks
                onTapSearchBar = onTapSearchBar,
                onTapAiOrganizer = onTapAiOrganizer,
            )
        }
    }
}

@Composable
private fun EblanApplicationInfosPage(
    // Scope and Layout
    sharedTransitionScope: SharedTransitionScope,
    leftPadding: Int,
    topPadding: Int,
    contentPadding: PaddingValues,
    screenHeight: Int,
    index: Int,
    modifier: Modifier = Modifier,
    // Animation and State
    isVisibleOverlay: Boolean,
    swipeYProvider: () -> Float,
    isSwiping: Boolean,
    animations: Boolean,
    isVisibleFolderEblanApplicationInfos: Boolean,
    // Settings and Data
    appDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    gridItemSettings: GridItemSettings,
    eblanApplicationInfos: Map<EblanUserPageKey, List<AppDrawerGridItem>>,
    iconPackFilePaths: Map<String, String?>,
    privateSerialNumber: Long?,
    isPrivateSpaceVisible: Boolean,
    isPrivateQuietModeEnabled: Boolean,
    privateEblanApplicationInfos: List<EblanApplicationInfo>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    // Folder Appearance
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    // System Colors
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Drag and Drop State
    drag: Drag,
    // Drag and Drop Callbacks
    onDismiss: () -> Unit,
    onDragEnd: () -> Unit,
    onVerticalDrag: (Float) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    // Long Press and Tap Callbacks
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressFolderApplicationInfo: (
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
    onTapFolderApplicationInfo: (folderEntry: FolderEntry) -> Unit,
) {
    val userManager = LocalUserManager.current

    val eblanUserPageKey = remember(key1 = eblanApplicationInfos, key2 = index) {
        eblanApplicationInfos.keys.toList()
            .getOrElse(
                index = index,
                defaultValue = {
                    EblanUserPageKey(
                        eblanUser = EblanUser(
                            serialNumber = 0L,
                            eblanUserType = EblanUserType.Personal,
                            isPrivateSpaceEntryPointHidden = false,
                            isPrivateSpaceLocked = false,
                            isQuietModeEnabled = false,
                        ),
                        page = 0,
                    )
                },
            )
    }

    val userHandle =
        userManager.getUserForSerialNumber(eblanUserPageKey.eblanUser.serialNumber)

    val isQuietModeEnabled = eblanUserPageKey.eblanUser.isQuietModeEnabled

    Box(modifier = modifier.fillMaxSize()) {
        if (isQuietModeEnabled) {
            QuiteModeScreen(
                // User
                userHandle = userHandle,
                // Appearance
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
            )
        } else {
            EblanApplicationInfosGrid(
                // Layout
                sharedTransitionScope = sharedTransitionScope,
                leftPadding = leftPadding,
                topPadding = topPadding,
                contentPadding = contentPadding,
                screenHeight = screenHeight,
                // State
                swipeYProvider = swipeYProvider,
                isSwiping = isSwiping,
                animations = animations,
                appDrawerColumns = appDrawerColumns,
                appDrawerRowsHeight = appDrawerRowsHeight,
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                gridItemSettings = gridItemSettings,
                eblanUserType = eblanUserPageKey.eblanUser.eblanUserType,
                appDrawerGridItems = eblanApplicationInfos[eblanUserPageKey].orEmpty(),
                iconPackFilePaths = iconPackFilePaths,
                privateSerialNumber = privateSerialNumber,
                isPrivateSpaceVisible = isPrivateSpaceVisible,
                isPrivateQuietModeEnabled = isPrivateQuietModeEnabled,
                privateEblanApplicationInfos = privateEblanApplicationInfos,
                isVisibleOverlay = isVisibleOverlay,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                folderCornerRadius = folderCornerRadius,
                folderBackgroundColor = folderBackgroundColor,
                customFolderBackgroundColor = customFolderBackgroundColor,
                folderBorderColor = folderBorderColor,
                customFolderBorderColor = customFolderBorderColor,
                folderBorderWidth = folderBorderWidth,
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewColumns = folderPreviewColumns,
                folderPreviewRows = folderPreviewRows,
                folderPreviewItemCount = folderPreviewItemCount,
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                drag = drag,
                // Callbacks
                onDismiss = onDismiss,
                onDragEnd = onDragEnd,
                onVerticalDrag = onVerticalDrag,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                onDragApplicationInfo = onDragApplicationInfo,
                onLongPressApplicationInfo = onLongPressApplicationInfo,
                onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
                onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                onTapFolderApplicationInfo = onTapFolderApplicationInfo,
            )
        }
    }
}

@Composable
private fun EblanApplicationInfosGrid(
    // Layout
    sharedTransitionScope: SharedTransitionScope,
    leftPadding: Int,
    topPadding: Int,
    contentPadding: PaddingValues,
    screenHeight: Int,
    modifier: Modifier = Modifier,
    // State
    swipeYProvider: () -> Float,
    isSwiping: Boolean,
    animations: Boolean,
    appDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    gridItemSettings: GridItemSettings,
    eblanUserType: EblanUserType,
    appDrawerGridItems: List<AppDrawerGridItem>,
    iconPackFilePaths: Map<String, String?>,
    privateSerialNumber: Long?,
    isPrivateSpaceVisible: Boolean,
    isPrivateQuietModeEnabled: Boolean,
    privateEblanApplicationInfos: List<EblanApplicationInfo>,
    isVisibleOverlay: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    isVisibleFolderEblanApplicationInfos: Boolean,
    folderEblanApplicationInfoEntries: List<FolderEntry>,
    drag: Drag,
    // Callbacks
    onDismiss: () -> Unit,
    onDragEnd: () -> Unit,
    onVerticalDrag: (Float) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragFolderEblanApplicationInfo: (
        folderId: String,
        movingGridItem: GridItem,
    ) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressFolderApplicationInfo: (
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
    onLongPressPrivateSpaceApplicationInfoItem: (
        eblanApplicationInfo: EblanApplicationInfo,
        intOffset: IntOffset,
        intSize: IntSize,
    ) -> Unit,
    onTapFolderApplicationInfo: (folderEntry: FolderEntry) -> Unit,
) {
    val lazyGridState = rememberLazyGridState()

    val canScroll = lazyGridState.canScrollForward || lazyGridState.canScrollBackward

    val nestedScrollConnection = rememberNestedScrollConnectionEffect(
        // Scroll State
        canScrollBackward = lazyGridState.canScrollBackward,
        swipeYProvider = swipeYProvider,
        // Drag Callbacks
        onVerticalDrag = onVerticalDrag,
        onDragEnd = onDragEnd,
    )

    val isDefaultLauncher by produceIsDefaultLauncherState()
    val isScreenDismissed by remember(screenHeight, swipeYProvider) {
        derivedStateOf { swipeYProvider().toInt() == screenHeight }
    }

    LaunchedEffect(isScreenDismissed) {
        if (isScreenDismissed) {
            lazyGridState.scrollToItem(0)
        }
    }

    Row(
        modifier = modifier
            .nestedScroll(nestedScrollConnection)
            .fillMaxSize(),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(appDrawerColumns),
            state = lazyGridState,
            modifier = Modifier
                .weight(1f)
                .testTag("app_drawer_list"),
            contentPadding = contentPadding,
            userScrollEnabled = !isVisibleOverlay,
        ) {
            when (eblanUserType) {
                EblanUserType.Personal -> {
                    items(
                        items = appDrawerGridItems,
                        key = { currentAppDrawerGridItem ->
                            currentAppDrawerGridItem.id
                        },
                        contentType = { currentAppDrawerGridItem ->
                            currentAppDrawerGridItem.data::class
                        },
                    ) { currentAppDrawerGridItem ->
                        when (val data = currentAppDrawerGridItem.data) {
                            is AppDrawerGridItemData.ApplicationInfo -> {
                                EblanApplicationInfoItem(
                                    // Application Data and Settings
                                    eblanApplicationInfo = data.eblanApplicationInfo,
                                    gridItemSettings = gridItemSettings,
                                    iconPackFilePath = iconPackFilePaths[data.eblanApplicationInfo.componentName],
                                    // Layout and UI State
                                    sharedTransitionScope = sharedTransitionScope,
                                    parent = SharedElementKey.Parent.SwipeY,
                                    drag = drag,
                                    leftPadding = leftPadding,
                                    topPadding = topPadding,
                                    animations = animations,
                                    isVisibleOverlay = isVisibleOverlay,
                                    isScrollInProgress = lazyGridState.isScrollInProgress,
                                    isSwiping = isSwiping,
                                    backgroundColor = backgroundColor,
                                    customBackgroundColor = customBackgroundColor,
                                    systemTextColor = systemTextColor,
                                    systemCustomTextColor = systemCustomTextColor,
                                    modifier = Modifier.height(appDrawerRowsHeight.dp),
                                    // Callbacks
                                    onDismiss = onDismiss,
                                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                    onDragApplicationInfo = onDragApplicationInfo,
                                    onLongPressApplicationInfo = onLongPressApplicationInfo,
                                )
                            }

                            is AppDrawerGridItemData.Folder -> {
                                val currentFolderPopup =
                                    folderEblanApplicationInfoPopups[data.folderEblanApplicationInfo.id]

                                FolderEblanApplicationInfoItem(
                                    // Core Data
                                    folderEblanApplicationInfo = data.folderEblanApplicationInfo,
                                    gridItemSettings = gridItemSettings,
                                    firstPageFolderEblanApplicationInfoGridItems = currentFolderPopup?.folderEblanApplicationInfoGridItemsByPage?.get(0),
                                    folderColumns = currentFolderPopup?.columns ?: 0,
                                    folderRows = currentFolderPopup?.rows ?: 0,
                                    iconPackFilePaths = iconPackFilePaths,
                                    // Animation and Transition
                                    sharedTransitionScope = sharedTransitionScope,
                                    parent = SharedElementKey.Parent.SwipeY,
                                    animations = animations,
                                    // Visibility and State
                                    isVisibleOverlay = isVisibleOverlay,
                                    isVisibleFolder = isVisibleFolderEblanApplicationInfos &&
                                        folderEblanApplicationInfoEntries.any { currentFolderEntry ->
                                            currentFolderEntry.id == data.folderEblanApplicationInfo.id
                                        },
                                    isScrollInProgress = lazyGridState.isScrollInProgress,
                                    isSwiping = isSwiping,
                                    // Styling and Appearance
                                    backgroundColor = backgroundColor,
                                    customBackgroundColor = customBackgroundColor,
                                    systemTextColor = systemTextColor,
                                    systemCustomTextColor = systemCustomTextColor,
                                    folderCornerRadius = folderCornerRadius,
                                    folderBackgroundColor = folderBackgroundColor,
                                    customFolderBackgroundColor = customFolderBackgroundColor,
                                    folderBorderColor = folderBorderColor,
                                    customFolderBorderColor = customFolderBorderColor,
                                    folderBorderWidth = folderBorderWidth,
                                    folderPreviewStyle = folderPreviewStyle,
                                    folderPreviewColumns = folderPreviewColumns,
                                    folderPreviewRows = folderPreviewRows,
                                    folderPreviewItemCount = folderPreviewItemCount,
                                    // Interaction
                                    drag = drag,
                                    modifier = Modifier.height(appDrawerRowsHeight.dp),
                                    // Callbacks
                                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                    onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                                    onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
                                    onTapFolderApplicationInfo = onTapFolderApplicationInfo,
                                )
                            }
                        }
                    }

                    privateSpace(
                        // User and Application Data
                        privateSerialNumber = privateSerialNumber,
                        isPrivateSpaceVisible = isPrivateSpaceVisible,
                        privateEblanApplicationInfos = privateEblanApplicationInfos,
                        // App Drawer and Appearance Settings
                        gridItemSettings = gridItemSettings,
                        appDrawerRowsHeight = appDrawerRowsHeight,
                        iconPackFilePaths = iconPackFilePaths,
                        // Space State
                        isQuietModeEnabled = isPrivateQuietModeEnabled,
                        isVisibleOverlay = isVisibleOverlay,
                        // Layout and Colors
                        leftPadding = leftPadding,
                        topPadding = topPadding,
                        backgroundColor = backgroundColor,
                        customBackgroundColor = customBackgroundColor,
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        // Callbacks
                        onDismiss = onDismiss,
                        onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                    )
                }

                else -> {
                    items(
                        items = appDrawerGridItems,
                        key = { currentAppDrawerGridItem ->
                            currentAppDrawerGridItem.id
                        },
                        contentType = { currentAppDrawerGridItem ->
                            currentAppDrawerGridItem.data::class
                        },
                    ) { currentAppDrawerGridItem ->
                        when (val data = currentAppDrawerGridItem.data) {
                            is AppDrawerGridItemData.ApplicationInfo -> {
                                EblanApplicationInfoItem(
                                    // Application Data and Settings
                                    eblanApplicationInfo = data.eblanApplicationInfo,
                                    gridItemSettings = gridItemSettings,
                                    iconPackFilePath = iconPackFilePaths[data.eblanApplicationInfo.componentName],
                                    // Layout and UI State
                                    sharedTransitionScope = sharedTransitionScope,
                                    parent = SharedElementKey.Parent.SwipeY,
                                    drag = drag,
                                    leftPadding = leftPadding,
                                    topPadding = topPadding,
                                    animations = animations,
                                    isVisibleOverlay = isVisibleOverlay,
                                    isScrollInProgress = lazyGridState.isScrollInProgress,
                                    isSwiping = isSwiping,
                                    backgroundColor = backgroundColor,
                                    customBackgroundColor = customBackgroundColor,
                                    systemTextColor = systemTextColor,
                                    systemCustomTextColor = systemCustomTextColor,
                                    modifier = Modifier.height(appDrawerRowsHeight.dp),
                                    // Callbacks
                                    onDismiss = onDismiss,
                                    onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                    onDragApplicationInfo = onDragApplicationInfo,
                                    onLongPressApplicationInfo = onLongPressApplicationInfo,
                                )
                            }

                            is AppDrawerGridItemData.Folder -> Unit
                        }
                    }
                }
            }
        }

        ScrollBarThumb(
            // Scroll and List
            lazyGridState = lazyGridState,
            canScroll = canScroll,
            appDrawerColumns = appDrawerColumns,
            // UI Settings
            isPrivateSpaceEntryPointHidden = isDefaultLauncher &&
                eblanUserType == EblanUserType.Personal &&
                isPrivateSpaceVisible,
        )
    }
}
