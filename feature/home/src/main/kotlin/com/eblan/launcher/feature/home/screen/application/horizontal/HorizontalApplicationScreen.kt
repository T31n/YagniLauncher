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
package com.eblan.launcher.feature.home.screen.application.horizontal

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.BottomSheetDefaults.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import com.eblan.launcher.feature.home.component.HorizontalAppDrawerGridLayout
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.application.ApplicationSearchBar
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.EblanApplicationInfoTabRow
import com.eblan.launcher.feature.home.screen.application.FolderEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.PrivateSpaceEblanApplicationInfoItem
import com.eblan.launcher.feature.home.screen.application.PrivateSpaceStickyHeader
import com.eblan.launcher.feature.home.screen.application.QuiteModeScreen
import com.eblan.launcher.feature.home.screen.application.TagElevatedFilterChip
import com.eblan.launcher.feature.home.util.getApplicationScreenTextColor
import com.eblan.launcher.ui.local.LocalUserManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HorizontalApplicationScreen(
    // Layout and Transition
    sharedTransitionScope: SharedTransitionScope,
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    // Application Info and Data
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    eblanApplicationInfos: Map<EblanUserPageKey, List<AppDrawerGridItem>>,
    iconPackFilePaths: Map<String, String?>,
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
    // Theme and Appearance
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Settings and Interaction
    animations: Boolean,
    isSearchSharedBoundsEnabled: Boolean,
    horizontalAppDrawerRows: Int,
    horizontalAppDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    searchBarPosition: SearchBarPosition,
    gridItemSettings: GridItemSettings,
    drag: Drag,
    isSwiping: Boolean,
    isVisibleOverlay: Boolean,
    isVisibleSearchScreen: Boolean,
    enableAiOrganizer: Boolean,
    onUpdateSelectedEblanApplicationInfoTagId: (Long?) -> Unit,
    onDismiss: () -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = paddingValues.calculateStartPadding(layoutDirection),
                end = paddingValues.calculateEndPadding(layoutDirection),
                bottom = paddingValues.calculateBottomPadding(),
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
                items(eblanApplicationInfoTags) { eblanApplicationInfoTag ->
                    TagElevatedFilterChip(
                        // Data
                        eblanApplicationInfoTag = eblanApplicationInfoTag,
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
                // Application Info and Drawer
                horizontalAppDrawerRows = horizontalAppDrawerRows,
                horizontalAppDrawerColumns = horizontalAppDrawerColumns,
                appDrawerRowsHeight = appDrawerRowsHeight,
                backgroundColor = backgroundColor,
                customBackgroundColor = customBackgroundColor,
                gridItemSettings = gridItemSettings,
                eblanApplicationInfos = eblanApplicationInfos,
                iconPackFilePaths = iconPackFilePaths,
                index = index,
                // Folder Configuration
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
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
                isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                // State and UI Flags
                isVisibleOverlay = isVisibleOverlay,
                isScrollInProgress = horizontalPagerState.isScrollInProgress,
                animations = animations,
                // Appearance and Theming
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                // Drag and Gesture State
                drag = drag,
                isSwiping = isSwiping,
                // Callbacks
                onDismiss = onDismiss,
                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                onDragApplicationInfo = onDragApplicationInfo,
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
    modifier: Modifier = Modifier,
    // Application Info and Drawer
    horizontalAppDrawerRows: Int,
    horizontalAppDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    gridItemSettings: GridItemSettings,
    eblanApplicationInfos: Map<EblanUserPageKey, List<AppDrawerGridItem>>,
    iconPackFilePaths: Map<String, String?>,
    index: Int,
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
    // State and UI Flags
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    animations: Boolean,
    // Appearance and Theming
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Drag and Gesture State
    drag: Drag,
    isSwiping: Boolean,
    // Callbacks
    onDismiss: () -> Unit,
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
    val userManager = LocalUserManager.current

    val eblanUserPageKey =
        remember(key1 = eblanApplicationInfos, key2 = index) {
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

    val appDrawerGridItems = eblanApplicationInfos[eblanUserPageKey]

    Box(modifier = modifier.fillMaxSize()) {
        when (eblanUserPageKey.eblanUser.eblanUserType) {
            EblanUserType.Private -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    PrivateSpaceStickyHeader(
                        // Device State
                        serialNumber = eblanUserPageKey.eblanUser.serialNumber,
                        isQuietModeEnabled = isQuietModeEnabled,
                        // Appearance
                        backgroundColor = backgroundColor,
                        customBackgroundColor = customBackgroundColor,
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                    )

                    if (!isQuietModeEnabled) {
                        EblanApplicationInfosGrid(
                            // Navigation and Layout
                            eblanUserType = eblanUserPageKey.eblanUser.eblanUserType,
                            sharedTransitionScope = sharedTransitionScope,
                            horizontalAppDrawerRows = horizontalAppDrawerRows,
                            horizontalAppDrawerColumns = horizontalAppDrawerColumns,
                            appDrawerRowsHeight = appDrawerRowsHeight,
                            backgroundColor = backgroundColor,
                            customBackgroundColor = customBackgroundColor,
                            gridItemSettings = gridItemSettings,
                            leftPadding = leftPadding,
                            topPadding = topPadding,
                            // Folder Configuration
                            folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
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
                            isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                            folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                            // System Appearance
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                            animations = animations,
                            // Data and State
                            appDrawerGridItems = appDrawerGridItems,
                            iconPackFilePaths = iconPackFilePaths,
                            isVisibleOverlay = isVisibleOverlay,
                            drag = drag,
                            isSwiping = isSwiping,
                            isScrollInProgress = isScrollInProgress,
                            modifier = Modifier.weight(1f),
                            // Callbacks
                            onDismiss = onDismiss,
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

            else -> {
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
                        // Navigation and Layout
                        eblanUserType = eblanUserPageKey.eblanUser.eblanUserType,
                        sharedTransitionScope = sharedTransitionScope,
                        horizontalAppDrawerRows = horizontalAppDrawerRows,
                        horizontalAppDrawerColumns = horizontalAppDrawerColumns,
                        appDrawerRowsHeight = appDrawerRowsHeight,
                        backgroundColor = backgroundColor,
                        customBackgroundColor = customBackgroundColor,
                        gridItemSettings = gridItemSettings,
                        leftPadding = leftPadding,
                        topPadding = topPadding,
                        // Folder Configuration
                        folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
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
                        isVisibleFolderEblanApplicationInfos = isVisibleFolderEblanApplicationInfos,
                        folderEblanApplicationInfoEntries = folderEblanApplicationInfoEntries,
                        // System Appearance
                        systemTextColor = systemTextColor,
                        systemCustomTextColor = systemCustomTextColor,
                        animations = animations,
                        // Data and State
                        appDrawerGridItems = appDrawerGridItems,
                        iconPackFilePaths = iconPackFilePaths,
                        isVisibleOverlay = isVisibleOverlay,
                        drag = drag,
                        isSwiping = isSwiping,
                        isScrollInProgress = isScrollInProgress,
                        // Callbacks
                        onDismiss = onDismiss,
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
    }
}

@Composable
private fun EblanApplicationInfosGrid(
    // Navigation and Layout
    eblanUserType: EblanUserType,
    sharedTransitionScope: SharedTransitionScope,
    horizontalAppDrawerRows: Int,
    horizontalAppDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    gridItemSettings: GridItemSettings,
    leftPadding: Int,
    topPadding: Int,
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
    // System Appearance
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    animations: Boolean,
    // Data and State
    appDrawerGridItems: List<AppDrawerGridItem>?,
    iconPackFilePaths: Map<String, String?>,
    isVisibleOverlay: Boolean,
    drag: Drag,
    isSwiping: Boolean,
    isScrollInProgress: Boolean,
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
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
    HorizontalAppDrawerGridLayout(
        // Data
        appDrawerGridItems = appDrawerGridItems,
        // Layout
        rows = horizontalAppDrawerRows,
        columns = horizontalAppDrawerColumns,
        // Modifier
        modifier = modifier.fillMaxSize(),
        // Content
        content = { currentAppDrawerGridItem ->
            when (val data = currentAppDrawerGridItem.data) {
                is AppDrawerGridItemData.ApplicationInfo -> {
                    when (eblanUserType) {
                        EblanUserType.Personal,
                        EblanUserType.Clone,
                        EblanUserType.Work,
                        -> {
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
                                isScrollInProgress = isScrollInProgress,
                                isSwiping = isSwiping,
                                backgroundColor = backgroundColor,
                                customBackgroundColor = customBackgroundColor,
                                systemTextColor = systemTextColor,
                                systemCustomTextColor = systemCustomTextColor,
                                modifier = Modifier.fillMaxSize(),
                                // Callbacks
                                onDismiss = onDismiss,
                                onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                                onDragApplicationInfo = onDragApplicationInfo,
                                onLongPressApplicationInfo = onLongPressApplicationInfo,
                            )
                        }

                        EblanUserType.Private -> {
                            PrivateSpaceEblanApplicationInfoItem(
                                // Application Info
                                eblanApplicationInfo = data.eblanApplicationInfo,
                                // Settings and Styling
                                gridItemSettings = gridItemSettings,
                                appDrawerRowsHeight = appDrawerRowsHeight,
                                iconPackFilePath = iconPackFilePaths[data.eblanApplicationInfo.componentName],
                                isVisibleOverlay = isVisibleOverlay,
                                backgroundColor = backgroundColor,
                                customBackgroundColor = customBackgroundColor,
                                systemTextColor = systemTextColor,
                                systemCustomTextColor = systemCustomTextColor,
                                leftPadding = leftPadding,
                                topPadding = topPadding,
                                modifier = Modifier.fillMaxSize(),
                                // Actions
                                onDismiss = onDismiss,
                                onLongPressPrivateSpaceApplicationInfoItem = onLongPressPrivateSpaceApplicationInfoItem,
                            )
                        }
                    }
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
                        isScrollInProgress = isScrollInProgress,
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
                        modifier = Modifier.fillMaxSize(),
                        // Callbacks
                        onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
                        onDragFolderEblanApplicationInfo = onDragFolderEblanApplicationInfo,
                        onLongPressFolderApplicationInfo = onLongPressFolderApplicationInfo,
                        onTapFolderApplicationInfo = onTapFolderApplicationInfo,
                    )
                }
            }
        },
    )
}
