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
package com.eblan.launcher.feature.home.screen.folder

import androidx.activity.compose.BackHandler
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.folder.FolderPopup
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.FolderGridLayout
import com.eblan.launcher.feature.home.component.FolderTitle
import com.eblan.launcher.feature.home.component.HomeHandler
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.PageDirection
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.getAnimatedRect
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.feature.home.util.getFolderBorderColor
import com.eblan.launcher.feature.home.util.getFolderPopupLayoutInfo
import com.eblan.launcher.feature.home.util.handleAnimateScrollToPage
import com.eblan.launcher.feature.home.util.handleDropFolderGridItem
import com.eblan.launcher.feature.home.util.handlePageDirection
import kotlin.math.roundToInt

@Composable
internal fun FolderScreen(
    // Transition and Layout
    sharedTransitionScope: SharedTransitionScope,
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues,
    safeDrawingHeight: Int,
    safeDrawingWidth: Int,
    screenHeight: Int,
    screenWidth: Int,
    // Folder Content and Settings
    folderEntry: FolderEntry,
    folderGridItemEntries: List<FolderEntry>,
    gridItemSettings: GridItemSettings,
    folderCellWidth: Int,
    folderCellHeight: Int,
    folderPopups: Map<String, FolderPopup>,
    iconPackFilePaths: Map<String, String?>,
    statusBarNotifications: Map<String, Int>,
    // Appearance and Style
    animations: Boolean,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    folderBackgroundColor: BackgroundColor,
    folderCornerRadius: Int,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    // Drag and Drop State
    drag: Drag,
    moveGridItemResult: MoveGridItemResult?,
    isDragging: Boolean,
    dragIntOffset: IntOffset,
    lockMovement: Boolean,
    // Overlay and Permission State
    isVisibleOverlay: Boolean,
    hasShortcutHostPermission: Boolean,
    isNotificationAccessGranted: Boolean,
    showFolderGridItemMenu: Boolean,
    // Folder Actions
    onCloseFolder: (FolderEntry) -> Unit,
    onDismiss: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onResetGrid: () -> Unit,
    onResetGridAfterMoveFolder: () -> Unit,
    onUpdateIsDragging: (Boolean) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDismissFolderGridItemMenu: () -> Unit,
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onDragFolderGridItem: () -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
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
    onMoveFolderGridItemOutsideFolder: (
        gridItem: GridItem,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val folderPopup = folderPopups[folderEntry.id] ?: return

    val folderPopupIntOffset = IntOffset(
        x = folderEntry.x,
        y = folderEntry.y,
    )
    val folderPopupIntSize = IntSize(
        width = folderEntry.width,
        height = folderEntry.height,
    )

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    val leftPadding = with(density) {
        paddingValues.calculateLeftPadding(layoutDirection).roundToPx()
    }
    val topPadding = with(density) {
        paddingValues.calculateTopPadding().roundToPx()
    }
    val rightPadding = with(density) {
        paddingValues.calculateRightPadding(layoutDirection).roundToPx()
    }
    val bottomPadding = with(density) {
        paddingValues.calculateBottomPadding().roundToPx()
    }

    val folderPopupLayoutInfo = getFolderPopupLayoutInfo(
        // Environment
        density = density,
        // Layout
        leftPadding = leftPadding,
        topPadding = topPadding,
        safeDrawingWidth = safeDrawingWidth,
        safeDrawingHeight = safeDrawingHeight,
        // Popup
        folderPopupIntOffset = folderPopupIntOffset,
        folderPopupIntSize = folderPopupIntSize,
        // Grid
        folderCellWidth = folderCellWidth,
        folderCellHeight = folderCellHeight,
        columns = folderPopup.columns,
        rows = folderPopup.rows,
    )

    val progress = remember { Animatable(0f) }

    val folderProgressAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    val animatedFolderRect = getAnimatedRect(
        // Animation Progress
        progress = progress.value,
        // Dimensions
        startWidth = folderPopupLayoutInfo.startWidth,
        startHeight = folderPopupLayoutInfo.startHeight,
        endWidth = folderPopupLayoutInfo.folderGridWidthPx.toFloat(),
        endHeight = folderPopupLayoutInfo.endHeight.toFloat(),
        // Center Coordinates
        startCenterX = folderPopupLayoutInfo.startCenterX,
        startCenterY = folderPopupLayoutInfo.startCenterY,
        endCenterX = folderPopupLayoutInfo.endCenterX,
        endCenterY = folderPopupLayoutInfo.endCenterY,
    )

    val folderGridHorizontalPagerState = rememberPagerState(
        pageCount = {
            folderPopup.folderGridItemsByPage.size
        },
    )

    var pageDirection by remember { mutableStateOf<PageDirection?>(null) }

    val isLastFolderGridItem =
        folderGridItemEntries.lastOrNull()?.id == folderEntry.id

    val currentDrag = rememberUpdatedState(drag)
    val currentIsDragging = rememberUpdatedState(isDragging)
    val currentIsVisibleOverlay = rememberUpdatedState(isVisibleOverlay)
    val currentMovingGridItem = rememberUpdatedState(moveGridItemResult?.movingGridItem)
    val currentLockMovement = rememberUpdatedState(lockMovement)

    val isInProgress by remember {
        derivedStateOf { progress.isRunning || progress.value != 1f }
    }

    LaunchedEffect(animations) {
        if (animations) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = folderProgressAnimationSpec,
            )
            progress.snapTo(1f)
        } else {
            progress.snapTo(1f)
        }
    }

    LaunchedEffect(
        folderEntry,
        animations,
        isLastFolderGridItem,
    ) {
        handleIsCloseFolder(
            // State Parameters
            drag = currentDrag,
            isDragging = currentIsDragging,
            isVisibleOverlay = currentIsVisibleOverlay,
            movingGridItem = currentMovingGridItem,
            // Item and Animation Properties
            folderEntry = folderEntry,
            progress = progress,
            progressAnimationSpec = folderProgressAnimationSpec,
            animations = animations,
            isLastFolderGridItem = isLastFolderGridItem,
            folderGridItemPage = folderPopup.folderGridItem.page,
            folderGridItemAssociate = folderPopup.folderGridItem.associate,
            // Callbacks
            onAnimateToScrollToPage = folderGridHorizontalPagerState::animateScrollToPage,
            onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
            onCloseFolder = onCloseFolder,
        )
    }

    LaunchedEffect(
        drag,
        dragIntOffset,
        moveGridItemResult,
        folderEntry,
        isLastFolderGridItem,
        isInProgress,
    ) {
        handleDragFolderGridItem(
            // Environment
            density = density,
            layoutDirection = layoutDirection,
            // Screen
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            leftPadding = leftPadding,
            topPadding = topPadding,
            rightPadding = rightPadding,
            bottomPadding = bottomPadding,
            // State
            currentPage = folderGridHorizontalPagerState.currentPage,
            isDragging = currentIsDragging.value,
            isInProgress = isInProgress,
            isScrollInProgress = folderGridHorizontalPagerState.isScrollInProgress,
            isVisibleOverlay = currentIsVisibleOverlay.value,
            lockMovement = currentLockMovement.value,
            isLastFolderGridItem = isLastFolderGridItem,
            // Drag And Position
            drag = drag,
            dragIntOffset = dragIntOffset,
            movingGridItem = moveGridItemResult?.movingGridItem,
            // Folder
            folderEntry = folderEntry,
            columns = folderPopup.columns,
            rows = folderPopup.rows,
            folderGridItems = folderPopup.folderGridItems,
            folderPopupIntOffset = folderPopupIntOffset,
            folderCellWidth = folderCellWidth,
            folderCellHeight = folderCellHeight,
            // Callbacks
            onMoveFolderGridItem = onMoveFolderGridItem,
            onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
        )
    }

    LaunchedEffect(
        key1 = drag,
        key2 = isLastFolderGridItem,
    ) {
        handleDropFolderGridItem(
            // Drag State
            drag = drag,
            isDragging = currentIsDragging.value,
            lockMovement = currentLockMovement.value,
            isVisibleOverlay = currentIsVisibleOverlay.value,
            isLastFolderGridItem = isLastFolderGridItem,
            // Callbacks
            onResetGrid = onResetGrid,
            onResetGridAfterMoveFolder = onResetGridAfterMoveFolder,
            onUpdateIsDragging = onUpdateIsDragging,
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
        )
    }

    LaunchedEffect(
        key1 = pageDirection,
        key2 = isInProgress,
    ) {
        handlePageDirection(
            // Page State
            pageDirection = pageDirection,
            currentPage = folderGridHorizontalPagerState.currentPage,
            isInProgress = isInProgress,
            // Actions
            onAnimateScrollToPage = folderGridHorizontalPagerState::animateScrollToPage,
        )
    }

    LaunchedEffect(folderGridHorizontalPagerState.isScrollInProgress) {
        if (folderGridHorizontalPagerState.isScrollInProgress) {
            onDismissFolderGridItemMenu()
        }
    }

    LaunchedEffect(
        drag,
        dragIntOffset,
        moveGridItemResult,
        folderEntry,
        isLastFolderGridItem,
        isInProgress,
    ) {
        handleAnimateScrollToPage(
            // Environment and Layout
            density = density,
            screenWidth = screenWidth,
            columns = folderPopup.columns,
            leftPadding = leftPadding,
            rightPadding = rightPadding,
            // Drag and Gesture
            drag = drag,
            isDragging = currentIsDragging.value,
            dragIntOffset = dragIntOffset,
            // Grid and Folder State
            hasMoveGridItemResult = moveGridItemResult != null,
            folderPopupIntOffset = folderPopupIntOffset,
            folderCellWidth = folderCellWidth,
            isLastFolderGridItem = isLastFolderGridItem,
            isVisibleOverlay = currentIsVisibleOverlay.value,
            lockMovement = currentLockMovement.value,
            isInProgress = isInProgress,
            // Callbacks
            onUpdateFolderPageDirection = { currentPageDirection ->
                pageDirection = currentPageDirection
            },
        )
    }

    BackHandler(
        enabled = !folderEntry.isCloseFolder &&
            isLastFolderGridItem &&
            !isInProgress,
    ) {
        onUpsertFolderGridItemEntry(folderEntry.copy(isCloseFolder = true))
    }

    HomeHandler(
        enabled = !folderEntry.isCloseFolder &&
            isLastFolderGridItem &&
            !isInProgress,
    ) {
        onUpsertFolderGridItemEntry(folderEntry.copy(isCloseFolder = true))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isLastFolderGridItem) {
                if (isLastFolderGridItem) {
                    detectTapGestures(
                        onPress = {
                            awaitRelease()

                            onUpsertFolderGridItemEntry(
                                folderEntry.copy(
                                    isCloseFolder = true,
                                ),
                            )
                        },
                    )
                }
            },
    ) {
        Surface(
            modifier = Modifier
                .size(
                    width = with(density) { animatedFolderRect.width().toDp() },
                    height = with(density) { animatedFolderRect.height().toDp() },
                )
                .offset {
                    IntOffset(
                        x = when (layoutDirection) {
                            LayoutDirection.Ltr -> animatedFolderRect.left.roundToInt()

                            LayoutDirection.Rtl -> screenWidth - animatedFolderRect.width()
                                .roundToInt() - animatedFolderRect.left.roundToInt()
                        },
                        y = animatedFolderRect.top.roundToInt(),
                    )
                }
                .clipToBounds(),
            shape = RoundedCornerShape(folderCornerRadius.dp),
            color = getBackgroundColor(
                backgroundColor = folderBackgroundColor,
                customBackgroundColor = customFolderBackgroundColor,
                defaultColor = MaterialTheme.colorScheme.surface,
            ),
            shadowElevation = 2.dp,
            border = BorderStroke(
                width = folderBorderWidth.dp,
                color = getFolderBorderColor(
                    folderBorderColor = folderBorderColor,
                    customFolderBorderColor = customFolderBorderColor,
                ),
            ),
        ) {
            Column(
                modifier = Modifier.size(
                    width = with(density) { folderPopupLayoutInfo.folderGridWidthPx.toDp() },
                    height = with(density) { folderPopupLayoutInfo.endHeight.toDp() },
                ),
            ) {
                HorizontalPager(
                    modifier = Modifier.weight(1f),
                    state = folderGridHorizontalPagerState,
                    userScrollEnabled = !isVisibleOverlay && !isInProgress,
                ) { index ->
                    FolderGridLayout(
                        // Grid Configuration
                        gridItems = folderPopup.folderGridItemsByPage[index],
                        columns = folderPopup.columns,
                        rows = folderPopup.rows,
                        startWidth = folderPopupLayoutInfo.startWidth,
                        startHeight = folderPopupLayoutInfo.startHeight,
                        endWidth = folderPopupLayoutInfo.folderGridWidthPx,
                        endHeight = folderPopupLayoutInfo.folderGridHeightPx,
                        // Preview Style and Transition
                        progress = if (index == 0) progress.value else 1f,
                        folderPreviewStyle = folderPreviewStyle,
                        folderPreviewColumns = folderPreviewColumns,
                        folderPreviewRows = folderPreviewRows,
                        folderPreviewItemCount = folderPreviewItemCount,
                        // Animation and Modifier
                        animate = isVisibleOverlay && !isInProgress && animations,
                        modifier = Modifier.fillMaxSize(),
                        // Callbacks
                        slotId = { currentFolderGridItem -> currentFolderGridItem.id },
                        content = { currentFolderGridItem, startSlotSizePx ->
                            val nestedFolderPopup = folderPopups[currentFolderGridItem.id]

                            InteractiveFolderGridItem(
                                // Grid Item
                                gridItem = currentFolderGridItem,
                                gridItemSettings = gridItemSettings,
                                isVisibleFolder = folderGridItemEntries.any { currentFolderEntry ->
                                    currentFolderEntry.id == currentFolderGridItem.id
                                },
                                sharedTransitionScope = sharedTransitionScope,
                                drag = drag,
                                hasShortcutHostPermission = hasShortcutHostPermission,
                                isNotificationAccessGranted = isNotificationAccessGranted,
                                isScrollInProgress = folderGridHorizontalPagerState.isScrollInProgress,
                                statusBarNotifications = statusBarNotifications,
                                isVisibleOverlay = isVisibleOverlay,
                                movingGridItemId = moveGridItemResult?.movingGridItem?.id,
                                progress = progress.value,
                                startSlotSizePx = startSlotSizePx,
                                showFolderGridItemMenu = showFolderGridItemMenu,
                                nestedFolderFirstPageGridItems = nestedFolderPopup?.folderGridItemsByPage?.get(0),
                                nestedFolderColumns = nestedFolderPopup?.columns ?: 0,
                                nestedFolderRows = nestedFolderPopup?.rows ?: 0,
                                minCellWidthPx = folderPopupLayoutInfo.minCellWidthPx,
                                minCellHeightPx = folderPopupLayoutInfo.minCellHeightPx,
                                leftPadding = leftPadding,
                                topPadding = topPadding,
                                sharedElementKey = SharedElementKey(
                                    id = currentFolderGridItem.id,
                                    parent = SharedElementKey.Parent.Folder,
                                ),
                                isInProgress = isInProgress,
                                iconPackFilePaths = iconPackFilePaths,
                                animations = animations,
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
                                // Callbacks
                                onDismiss = onDismiss,
                                onOpenAppDrawer = onOpenAppDrawer,
                                onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
                                onLongPressFolderGridItem = onLongPressFolderGridItem,
                                onDragFolderGridItem = onDragFolderGridItem,
                            )
                        },
                    )
                }

                FolderTitle(
                    // Content
                    label = folderPopup.folderGridItem.label,
                    pageCount = folderPopup.folderGridItemsByPage.size,
                    progress = progress.value,
                    // State
                    folderGridHorizontalPagerState = folderGridHorizontalPagerState,
                    // Appearance
                    folderBackgroundColor = folderBackgroundColor,
                    customFolderBackgroundColor = customFolderBackgroundColor,
                    textColor = gridItemSettings.textColor,
                    customTextColor = gridItemSettings.customTextColor,
                    systemTextColor = systemTextColor,
                    systemCustomTextColor = systemCustomTextColor,
                )
            }
        }
    }
}

private suspend fun handleIsCloseFolder(
    // State Parameters
    drag: State<Drag>,
    isDragging: State<Boolean>,
    isVisibleOverlay: State<Boolean>,
    movingGridItem: State<GridItem?>,
    // Item and Animation Properties
    folderEntry: FolderEntry,
    progress: Animatable<Float, AnimationVector1D>,
    progressAnimationSpec: AnimationSpec<Float>,
    animations: Boolean,
    isLastFolderGridItem: Boolean,
    folderGridItemPage: Int,
    folderGridItemAssociate: Associate,
    // Callbacks
    onAnimateToScrollToPage: suspend (Int) -> Unit,
    onMoveFolderGridItemOutsideFolder: (
        gridItem: GridItem,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onCloseFolder: (FolderEntry) -> Unit,
) {
    if (!folderEntry.isCloseFolder || !isLastFolderGridItem) return

    onAnimateToScrollToPage(0)

    if (animations) {
        progress.animateTo(
            targetValue = 0f,
            animationSpec = progressAnimationSpec,
        )
        progress.snapTo(0f)
    } else {
        progress.snapTo(0f)
    }

    handleMoveFolderGridItemOutsideFolder(
        // State
        drag = drag,
        isDragging = isDragging,
        movingGridItem = movingGridItem,
        isVisibleOverlay = isVisibleOverlay,
        // UI
        folderGridItemPage = folderGridItemPage,
        folderGridItemAssociate = folderGridItemAssociate,
        // Callbacks
        onMoveFolderGridItemOutsideFolder = onMoveFolderGridItemOutsideFolder,
    )

    onCloseFolder(folderEntry)
}

private fun handleMoveFolderGridItemOutsideFolder(
    // State
    drag: State<Drag>,
    isDragging: State<Boolean>,
    movingGridItem: State<GridItem?>,
    isVisibleOverlay: State<Boolean>,
    // UI
    folderGridItemPage: Int,
    folderGridItemAssociate: Associate,
    // Callbacks
    onMoveFolderGridItemOutsideFolder: (
        gridItem: GridItem,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val gridItem = movingGridItem.value ?: return

    if (drag.value != Drag.Dragging ||
        !isDragging.value ||
        !isVisibleOverlay.value
    ) {
        return
    }

    val newGridItem = when (val data = gridItem.data) {
        is GridItemData.ApplicationInfo -> {
            gridItem.copy(
                page = folderGridItemPage,
                startColumn = -1,
                startRow = -1,
                data = data.copy(
                    index = -1,
                    folderId = null,
                ),
            )
        }

        is GridItemData.Folder -> {
            gridItem.copy(
                page = folderGridItemPage,
                startColumn = -1,
                startRow = -1,
                data = data.copy(
                    index = -1,
                    folderId = null,
                ),
            )
        }

        is GridItemData.ShortcutConfig -> {
            gridItem.copy(
                page = folderGridItemPage,
                startColumn = -1,
                startRow = -1,
                data = data.copy(
                    index = -1,
                    folderId = null,
                ),
            )
        }

        is GridItemData.ShortcutInfo -> {
            gridItem.copy(
                page = folderGridItemPage,
                startColumn = -1,
                startRow = -1,
                data = data.copy(
                    index = -1,
                    folderId = null,
                ),
            )
        }

        is GridItemData.Widget -> error("Unsupported Folder Grid Item")
    }

    onMoveFolderGridItemOutsideFolder(
        newGridItem,
        SharedElementKey(
            id = gridItem.id,
            parent = when (folderGridItemAssociate) {
                Associate.Grid -> SharedElementKey.Parent.Grid
                Associate.Dock -> SharedElementKey.Parent.Dock
            },
        ),
    )
}
