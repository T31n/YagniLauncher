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

import android.content.Intent.parseUri
import android.graphics.Rect
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest.Builder
import coil3.request.addLastModifiedToFileCacheKey
import coil3.size.Size
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.PreviewFolderGridLayout
import com.eblan.launcher.feature.home.component.captureGraphicsLayer
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.gridItemSharedElement
import com.eblan.launcher.feature.home.component.swipeGestures
import com.eblan.launcher.feature.home.component.toImageBitmapOrNull
import com.eblan.launcher.feature.home.gridlabel.toGridLabelTextStyle
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.feature.home.util.getFolderBorderColor
import com.eblan.launcher.feature.home.util.getGridItemBackgroundColor
import com.eblan.launcher.feature.home.util.getGridItemTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.getHorizontalAlignment
import com.eblan.launcher.feature.home.util.getTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.getVerticalArrangement
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalStatusBarManager
import kotlinx.coroutines.launch

@Composable
internal fun InteractiveFolderGridItem(
    // Grid Item
    gridItem: GridItem,
    gridItemSettings: GridItemSettings,
    isVisibleFolder: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    drag: Drag,
    hasShortcutHostPermission: Boolean,
    isNotificationAccessGranted: Boolean,
    isScrollInProgress: Boolean,
    statusBarNotifications: Map<String, Int>,
    isVisibleOverlay: Boolean,
    movingGridItemId: String?,
    progress: Float,
    startSlotSizePx: Float,
    showFolderGridItemMenu: Boolean,
    nestedFolderFirstPageGridItems: List<GridItem>?,
    nestedFolderColumns: Int,
    nestedFolderRows: Int,
    minCellWidthPx: Int,
    minCellHeightPx: Int,
    leftPadding: Int,
    topPadding: Int,
    sharedElementKey: SharedElementKey,
    isInProgress: Boolean,
    iconPackFilePaths: Map<String, String?>,
    animations: Boolean,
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
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onDragFolderGridItem: () -> Unit,
) {
    val isSelected = movingGridItemId == gridItem.id

    val currentGridItemSettings = if (gridItem.override) {
        gridItem.gridItemSettings
    } else {
        gridItemSettings
    }

    val currentTextColor = getGridItemTextColorFromBackgroundColor(
        // Container Background Color
        backgroundColor = folderBackgroundColor,
        customBackgroundColor = customFolderBackgroundColor,
        // Grid Item Colors
        gridItemTextColor = currentGridItemSettings.textColor,
        gridItemCustomTextColor = currentGridItemSettings.customTextColor,
        gridItemBackgroundColor = currentGridItemSettings.backgroundColor,
        gridItemCustomBackgroundColor = currentGridItemSettings.customBackgroundColor,
        // Text Color
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        defaultColor = Color.Unspecified,
    )

    val padding = if (animations) {
        lerp(1.dp, currentGridItemSettings.padding.dp, progress)
    } else {
        currentGridItemSettings.padding.dp
    }

    val iconPadding = if (animations) {
        lerp(0.dp, currentGridItemSettings.iconPadding.dp, progress)
    } else {
        currentGridItemSettings.iconPadding.dp
    }

    val textPadding = if (animations) {
        lerp(0.dp, currentGridItemSettings.textPadding.dp, progress)
    } else {
        currentGridItemSettings.textPadding.dp
    }

    val density = LocalDensity.current
    val startIconSize = (with(density) { startSlotSizePx.toDp() } - 2.dp).coerceAtLeast(0.dp)

    val iconSize = if (animations) {
        lerp(
            startIconSize,
            currentGridItemSettings.iconSize.dp,
            progress,
        )
    } else {
        currentGridItemSettings.iconSize.dp
    }

    val hasInteraction = isSelected && isVisibleOverlay

    val sourceBounds = getSourceBounds(
        // Layout
        leftPadding = leftPadding,
        topPadding = topPadding,
        // Position
        startColumn = gridItem.startColumn,
        startRow = gridItem.startRow,
        // Dimensions
        cellWidth = minCellWidthPx,
        cellHeight = minCellHeightPx,
    )

    val horizontalAlignment =
        getHorizontalAlignment(currentGridItemSettings.horizontalAlignment)
    val verticalArrangement =
        getVerticalArrangement(currentGridItemSettings.verticalArrangement)

    val maxLines = if (currentGridItemSettings.singleLineLabel) 1 else Int.MAX_VALUE

    LaunchedEffect(
        key1 = drag,
        key2 = hasInteraction,
        key3 = showFolderGridItemMenu,
    ) {
        if (drag == Drag.Dragging && hasInteraction && showFolderGridItemMenu) {
            onDragFolderGridItem()
        }
    }

    when (val data = gridItem.data) {
        is GridItemData.ApplicationInfo -> {
            InteractiveApplicationInfoGridItem(
                // Item Data and Configuration
                data = data,
                gridItem = gridItem,
                gridItemSettings = currentGridItemSettings,
                // State and Appearance
                statusBarNotifications = statusBarNotifications,
                isNotificationAccessGranted = isNotificationAccessGranted,
                iconPackFilePaths = iconPackFilePaths,
                isScrollInProgress = isScrollInProgress,
                isSelected = isSelected,
                isVisibleOverlay = isVisibleOverlay,
                isInProgress = isInProgress,
                animations = animations,
                // Dimensions and Layout
                padding = padding,
                iconSize = iconSize,
                iconPadding = iconPadding,
                textPadding = textPadding,
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                maxLines = maxLines,
                textColor = currentTextColor,
                // Transitions and Modifier
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                sourceBounds = sourceBounds,
                modifier = modifier,
                // Callbacks
                onDismiss = onDismiss,
                onOpenAppDrawer = onOpenAppDrawer,
                onLongPressFolderGridItem = onLongPressFolderGridItem,
            )
        }

        is GridItemData.ShortcutInfo -> {
            InteractiveShortcutInfoGridItem(
                // Item Data
                gridItem = gridItem,
                data = data,
                gridItemSettings = currentGridItemSettings,
                hasShortcutHostPermission = hasShortcutHostPermission,
                // State
                isScrollInProgress = isScrollInProgress,
                isSelected = isSelected,
                isVisibleOverlay = isVisibleOverlay,
                isInProgress = isInProgress,
                animations = animations,
                // Animation and Layout
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                sourceBounds = sourceBounds,
                // Styling and Dimensions
                padding = padding,
                iconSize = iconSize,
                textColor = currentTextColor,
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                maxLines = maxLines,
                iconPadding = iconPadding,
                textPadding = textPadding,
                // Modifier
                modifier = modifier,
                // Callbacks
                onDismiss = onDismiss,
                onOpenAppDrawer = onOpenAppDrawer,
                onLongPressFolderGridItem = onLongPressFolderGridItem,
            )
        }

        is GridItemData.ShortcutConfig -> {
            InteractiveShortcutConfigGridItem(
                // Item Data
                gridItem = gridItem,
                data = data,
                gridItemSettings = currentGridItemSettings,
                // State
                isSelected = isSelected,
                isVisibleOverlay = isVisibleOverlay,
                isScrollInProgress = isScrollInProgress,
                isInProgress = isInProgress,
                animations = animations,
                // Layout and Sizing
                padding = padding,
                iconSize = iconSize,
                iconPadding = iconPadding,
                textPadding = textPadding,
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                maxLines = maxLines,
                textColor = currentTextColor,
                // Shared Transition
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                // Modifier
                modifier = modifier,
                // Callbacks
                onDismiss = onDismiss,
                onOpenAppDrawer = onOpenAppDrawer,
                onLongPressFolderGridItem = onLongPressFolderGridItem,
            )
        }

        is GridItemData.Folder -> {
            InteractiveNestedFolderGridItem(
                // Grid Item Data
                data = data,
                gridItem = gridItem,
                gridItemSettings = currentGridItemSettings,
                // State
                isScrollInProgress = isScrollInProgress,
                isSelected = isSelected,
                isVisibleOverlay = isVisibleOverlay,
                sharedElementKey = sharedElementKey,
                nestedFolderFirstPageGridItems = nestedFolderFirstPageGridItems,
                nestedFolderColumns = nestedFolderColumns,
                nestedFolderRows = nestedFolderRows,
                hasShortcutHostPermission = hasShortcutHostPermission,
                isInProgress = isInProgress,
                animations = animations,
                isVisibleFolder = isVisibleFolder,
                sharedTransitionScope = sharedTransitionScope,
                // Appearance and Styling
                padding = padding,
                iconSize = iconSize,
                iconPackFilePaths = iconPackFilePaths,
                textColor = currentTextColor,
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
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                maxLines = maxLines,
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                iconPadding = iconPadding,
                textPadding = textPadding,
                // Modifier
                modifier = modifier,
                // Callbacks
                onOpenAppDrawer = onOpenAppDrawer,
                onUpsertFolderGridItemEntry = onUpsertFolderGridItemEntry,
                onLongPressFolderGridItem = onLongPressFolderGridItem,
            )
        }

        else -> error("Unsupported Folder Grid Item")
    }
}

@Composable
private fun InteractiveApplicationInfoGridItem(
    // Item Data and Configuration
    data: GridItemData.ApplicationInfo,
    gridItem: GridItem,
    gridItemSettings: GridItemSettings,
    // State and Appearance
    statusBarNotifications: Map<String, Int>,
    isNotificationAccessGranted: Boolean,
    iconPackFilePaths: Map<String, String?>,
    isScrollInProgress: Boolean,
    isSelected: Boolean,
    isVisibleOverlay: Boolean,
    isInProgress: Boolean,
    animations: Boolean,
    // Dimensions and Layout
    padding: Dp,
    iconSize: Dp,
    iconPadding: Dp,
    textPadding: Dp,
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    maxLines: Int,
    textColor: Color,
    // Transitions and Modifier
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    sourceBounds: Rect,
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val launcherApps = LocalLauncherApps.current
    val androidLauncherAppsWrapper = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val hasNotifications =
        (statusBarNotifications[data.packageName] ?: 0) > 0

    val hasInteraction = isSelected && isVisibleOverlay

    val alpha = if (hasInteraction) 0f else 1f

    val graphicsLayer = rememberGraphicsLayer()

    val iconPackFilePath = iconPackFilePaths[data.componentName] ?: data.icon
    val icon = data.icon
    val customIcon = data.customIcon

    val iconPath = when {
        customIcon != null -> customIcon
        iconPackFilePath != null -> iconPackFilePath
        icon != null -> icon
        else -> null
    }

    val iconImageRequest = remember(context, iconPath) {
        Builder(context)
            .data(iconPath)
            .addLastModifiedToFileCacheKey(true)
            .size(Size.ORIGINAL)
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .background(
                color = getGridItemBackgroundColor(
                    backgroundColor = gridItemSettings.backgroundColor,
                    customBackgroundColor = gridItemSettings.customBackgroundColor,
                ),
                shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
            )
            .run {
                if (!isVisibleOverlay && !isInProgress) {
                    pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = if (gridItem.doubleTap.eblanActionType != EblanActionType.None) {
                                {
                                    handleEblanAction(
                                        // Context and Action
                                        context = context,
                                        eblanAction = gridItem.doubleTap,
                                        // System Wrappers
                                        launcherApps = launcherApps,
                                        statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                        // Callbacks
                                        onOpenAppDrawer = onOpenAppDrawer,
                                        onRecordAppLaunch = currentOnRecordAppLaunch,
                                    )

                                    if (gridItem.doubleTap.eblanActionType == EblanActionType.OpenApp) {
                                        currentOnDismiss()
                                    }
                                }
                            } else {
                                null
                            },
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    onLongPressFolderGridItem(
                                        gridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                            onTap = {
                                if (androidLauncherAppsWrapper.startMainActivity(
                                        serialNumber = data.serialNumber,
                                        componentName = data.componentName,
                                        sourceBounds = sourceBounds,
                                    )
                                ) {
                                    currentOnRecordAppLaunch(
                                        data.serialNumber,
                                        data.componentName,
                                    )
                                }

                                currentOnDismiss()
                            },
                        )
                    }
                } else {
                    this
                }
            }
            .swipeGestures(
                // State
                enabled = !isInProgress,
                // Gestures
                swipeDown = gridItem.swipeDown,
                swipeUp = gridItem.swipeUp,
                // Actions
                onOpenAppDrawer = onOpenAppDrawer,
            ),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .alpha(alpha),
        ) {
            AsyncImage(
                model = iconImageRequest,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .padding(iconPadding)
                    .captureLayoutCoordinates(coordinatesHolder)
                    .gridItemSharedElement(
                        // Transition State
                        sharedTransitionScope = sharedTransitionScope,
                        sharedElementKey = sharedElementKey,
                        // Visibility Control
                        enabled = animations && !isInProgress,
                        visible = !isScrollInProgress && !hasInteraction,
                    )
                    .captureGraphicsLayer(graphicsLayer),
            )

            if (isNotificationAccessGranted && hasNotifications) {
                Box(
                    modifier = Modifier
                        .size(iconSize * 0.3f)
                        .align(Alignment.TopEnd)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        ),
                )
            }
        }

        Text(
            modifier = Modifier
                .padding(textPadding)
                .alpha(alpha),
            text = data.customLabel ?: data.label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InteractiveShortcutInfoGridItem(
    // Item Data
    gridItem: GridItem,
    data: GridItemData.ShortcutInfo,
    gridItemSettings: GridItemSettings,
    hasShortcutHostPermission: Boolean,
    // State
    isScrollInProgress: Boolean,
    isSelected: Boolean,
    isVisibleOverlay: Boolean,
    isInProgress: Boolean,
    animations: Boolean,
    // Animation and Layout
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    sourceBounds: Rect,
    // Styling and Dimensions
    padding: Dp,
    iconSize: Dp,
    textColor: Color,
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    maxLines: Int,
    iconPadding: Dp,
    textPadding: Dp,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val androidLauncherAppsWrapper = LocalLauncherApps.current
    val launcherApps = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val customShortLabel = data.customShortLabel ?: data.shortLabel

    val hasInteraction = isSelected && isVisibleOverlay

    val visibilityAlpha = if (hasInteraction) 0f else 1f
    val contentAlpha = if (hasShortcutHostPermission && data.isEnabled) 1f else 0.3f
    val alpha = visibilityAlpha * contentAlpha

    val graphicsLayer = rememberGraphicsLayer()

    val icon = data.icon
    val customIcon = data.customIcon

    val iconPath = when {
        customIcon != null -> customIcon
        icon != null -> icon
        else -> null
    }

    val iconImageRequest = remember(context, iconPath) {
        Builder(context)
            .data(iconPath)
            .addLastModifiedToFileCacheKey(true)
            .size(Size.ORIGINAL)
            .build()
    }
    val badgeImageRequest = remember(context, data.eblanApplicationInfoIcon) {
        Builder(context)
            .data(data.eblanApplicationInfoIcon)
            .size(Size.ORIGINAL)
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .background(
                color = getGridItemBackgroundColor(
                    backgroundColor = gridItemSettings.backgroundColor,
                    customBackgroundColor = gridItemSettings.customBackgroundColor,
                ),
                shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
            )
            .run {
                if (!isVisibleOverlay && !isInProgress) {
                    pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = if (gridItem.doubleTap.eblanActionType != EblanActionType.None) {
                                {
                                    handleEblanAction(
                                        // Context and Action
                                        context = context,
                                        eblanAction = gridItem.doubleTap,
                                        // System Wrappers
                                        launcherApps = launcherApps,
                                        statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                        // Callbacks
                                        onOpenAppDrawer = onOpenAppDrawer,
                                        onRecordAppLaunch = currentOnRecordAppLaunch,
                                    )

                                    if (gridItem.doubleTap.eblanActionType == EblanActionType.OpenApp) {
                                        currentOnDismiss()
                                    }
                                }
                            } else {
                                null
                            },
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    onLongPressFolderGridItem(
                                        gridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                            onTap = {
                                if (
                                    hasShortcutHostPermission &&
                                    data.isEnabled
                                ) {
                                    androidLauncherAppsWrapper.startShortcut(
                                        serialNumber = data.serialNumber,
                                        packageName = data.packageName,
                                        id = data.shortcutId,
                                        sourceBounds = sourceBounds,
                                    )

                                    currentOnDismiss()
                                }
                            },
                        )
                    }
                } else {
                    this
                }
            }
            .swipeGestures(
                // State
                enabled = !isInProgress,
                // Gestures
                swipeDown = gridItem.swipeDown,
                swipeUp = gridItem.swipeUp,
                // Actions
                onOpenAppDrawer = onOpenAppDrawer,
            ),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .alpha(visibilityAlpha),
        ) {
            AsyncImage(
                model = iconImageRequest,
                modifier = Modifier
                    .matchParentSize()
                    .padding(iconPadding)
                    .captureLayoutCoordinates(coordinatesHolder)
                    .gridItemSharedElement(
                        // Transition State
                        sharedTransitionScope = sharedTransitionScope,
                        sharedElementKey = sharedElementKey,
                        // Visibility Control
                        enabled = animations && !isInProgress,
                        visible = !isScrollInProgress && !hasInteraction,
                    )
                    .captureGraphicsLayer(graphicsLayer)
                    .alpha(contentAlpha),
                contentDescription = null,
            )

            AsyncImage(
                model = badgeImageRequest,
                modifier = Modifier
                    .size(iconSize * 0.25f)
                    .alpha(contentAlpha)
                    .align(Alignment.BottomEnd),
                contentDescription = null,
            )
        }

        Text(
            modifier = Modifier
                .padding(textPadding)
                .alpha(alpha),
            text = customShortLabel,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InteractiveShortcutConfigGridItem(
    // Item Data
    gridItem: GridItem,
    data: GridItemData.ShortcutConfig,
    gridItemSettings: GridItemSettings,
    // State
    isSelected: Boolean,
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    animations: Boolean,
    // Layout and Sizing
    padding: Dp,
    iconSize: Dp,
    iconPadding: Dp,
    textPadding: Dp,
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    maxLines: Int,
    textColor: Color,
    // Shared Transition
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val launcherApps = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val customIcon = data.customIcon
    val shortcutIntentIcon = data.shortcutIntentIcon
    val activityIcon = data.activityIcon
    val applicationIcon = data.applicationIcon

    val iconPath = when {
        customIcon != null -> customIcon
        shortcutIntentIcon != null -> shortcutIntentIcon
        activityIcon != null -> activityIcon
        applicationIcon != null -> applicationIcon
        else -> null
    }

    val label = when {
        data.customLabel != null -> data.customLabel
        data.shortcutIntentName != null -> data.shortcutIntentName
        data.activityLabel != null -> data.activityLabel
        else -> data.applicationLabel
    }

    val hasInteraction = isSelected && isVisibleOverlay

    val alpha = if (hasInteraction) 0f else 1f

    val graphicsLayer = rememberGraphicsLayer()

    val iconImageRequest = remember(context, iconPath) {
        Builder(context)
            .data(iconPath)
            .addLastModifiedToFileCacheKey(true)
            .size(Size.ORIGINAL)
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .background(
                color = getGridItemBackgroundColor(
                    backgroundColor = gridItemSettings.backgroundColor,
                    customBackgroundColor = gridItemSettings.customBackgroundColor,
                ),
                shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
            )
            .run {
                if (!isVisibleOverlay && !isInProgress) {
                    pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = if (gridItem.doubleTap.eblanActionType != EblanActionType.None) {
                                {
                                    handleEblanAction(
                                        // Context and Action
                                        context = context,
                                        eblanAction = gridItem.doubleTap,
                                        // System Wrappers
                                        launcherApps = launcherApps,
                                        statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                        // Callbacks
                                        onOpenAppDrawer = onOpenAppDrawer,
                                        onRecordAppLaunch = currentOnRecordAppLaunch,
                                    )

                                    if (gridItem.doubleTap.eblanActionType == EblanActionType.OpenApp) {
                                        currentOnDismiss()
                                    }
                                }
                            } else {
                                null
                            },
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    onLongPressFolderGridItem(
                                        gridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                            onTap = {
                                data.shortcutIntentUri?.let { currentShortcutIntentUri ->
                                    context.startActivity(parseUri(currentShortcutIntentUri, 0))

                                    currentOnDismiss()
                                }
                            },
                        )
                    }
                } else {
                    this
                }
            }
            .swipeGestures(
                // State
                enabled = !isInProgress,
                // Gestures
                swipeDown = gridItem.swipeDown,
                swipeUp = gridItem.swipeUp,
                // Actions
                onOpenAppDrawer = onOpenAppDrawer,
            ),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
    ) {
        AsyncImage(
            model = iconImageRequest,
            contentDescription = null,
            modifier = Modifier
                .size(iconSize)
                .padding(iconPadding)
                .captureLayoutCoordinates(coordinatesHolder)
                .gridItemSharedElement(
                    // Transition State
                    sharedTransitionScope = sharedTransitionScope,
                    sharedElementKey = sharedElementKey,
                    // Visibility Control
                    enabled = animations && !isInProgress,
                    visible = !isScrollInProgress && !hasInteraction,
                )
                .alpha(alpha)
                .captureGraphicsLayer(graphicsLayer),
        )

        Text(
            modifier = Modifier
                .padding(textPadding)
                .alpha(alpha),
            text = label.toString(),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InteractiveNestedFolderGridItem(
    // Grid Item Data
    data: GridItemData.Folder,
    gridItem: GridItem,
    gridItemSettings: GridItemSettings,
    // State
    isScrollInProgress: Boolean,
    isSelected: Boolean,
    isVisibleOverlay: Boolean,
    sharedElementKey: SharedElementKey,
    nestedFolderFirstPageGridItems: List<GridItem>?,
    nestedFolderColumns: Int,
    nestedFolderRows: Int,
    hasShortcutHostPermission: Boolean,
    isInProgress: Boolean,
    animations: Boolean,
    isVisibleFolder: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    // Appearance and Styling
    padding: Dp,
    iconSize: Dp,
    iconPackFilePaths: Map<String, String?>,
    textColor: Color,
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
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    maxLines: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    iconPadding: Dp,
    textPadding: Dp,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onOpenAppDrawer: () -> Unit,
    onUpsertFolderGridItemEntry: (FolderEntry) -> Unit,
    onLongPressFolderGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val launcherApps = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val hasInteraction = isSelected && isVisibleOverlay

    val textAlpha = if (hasInteraction) 0f else 1f
    val iconAlpha = if (hasInteraction || isVisibleFolder) 0f else 1f
    val icon = data.icon
    val iconImageRequest = remember(context, icon) {
        icon?.let { currentIcon ->
            Builder(context)
                .data(currentIcon)
                .addLastModifiedToFileCacheKey(true)
                .size(Size.ORIGINAL)
                .build()
        }
    }

    val graphicsLayer = rememberGraphicsLayer()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .background(
                color = getGridItemBackgroundColor(
                    backgroundColor = gridItemSettings.backgroundColor,
                    customBackgroundColor = gridItemSettings.customBackgroundColor,
                ),
                shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
            )
            .run {
                if (!isVisibleOverlay && !isInProgress) {
                    pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = if (gridItem.doubleTap.eblanActionType != EblanActionType.None) {
                                {
                                    handleEblanAction(
                                        // Context and Action
                                        context = context,
                                        eblanAction = gridItem.doubleTap,
                                        // System Wrappers
                                        launcherApps = launcherApps,
                                        statusBarManagerWrapper = androidStatusBarManagerWrapper,
                                        // Callbacks
                                        onOpenAppDrawer = onOpenAppDrawer,
                                        onRecordAppLaunch = currentOnRecordAppLaunch,
                                    )
                                }
                            } else {
                                null
                            },
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    onLongPressFolderGridItem(
                                        gridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                            onTap = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                onUpsertFolderGridItemEntry(
                                    FolderEntry(
                                        id = gridItem.id,
                                        x = intOffset.x,
                                        y = intOffset.y,
                                        width = intSize.width,
                                        height = intSize.height,
                                        isCloseFolder = false,
                                    ),
                                )
                            },
                        )
                    }
                } else {
                    this
                }
            }
            .swipeGestures(
                // State
                enabled = !isInProgress,
                // Gestures
                swipeDown = gridItem.swipeDown,
                swipeUp = gridItem.swipeUp,
                // Actions
                onOpenAppDrawer = onOpenAppDrawer,
            ),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
    ) {
        val commonModifier = Modifier
            .size(iconSize)
            .padding(iconPadding)
            .captureLayoutCoordinates(coordinatesHolder)
            .gridItemSharedElement(
                // Transition State
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                // Visibility Control
                enabled = animations && !isInProgress,
                visible = !isScrollInProgress && !hasInteraction,
            )
            .alpha(iconAlpha)
            .captureGraphicsLayer(graphicsLayer)

        if (iconImageRequest != null) {
            AsyncImage(
                model = iconImageRequest,
                contentDescription = null,
                modifier = commonModifier,
            )
        } else {
            Surface(
                modifier = commonModifier,
                shape = RoundedCornerShape(folderCornerRadius.dp),
                border = BorderStroke(
                    width = folderBorderWidth.dp,
                    color = getFolderBorderColor(
                        folderBorderColor = folderBorderColor,
                        customFolderBorderColor = customFolderBorderColor,
                    ),
                ),
                color = getBackgroundColor(
                    backgroundColor = folderBackgroundColor,
                    customBackgroundColor = customFolderBackgroundColor,
                    defaultColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                PreviewFolderGridLayout(
                    // Data
                    gridItems = nestedFolderFirstPageGridItems,
                    columns = nestedFolderColumns,
                    rows = nestedFolderRows,
                    // Preview Style
                    folderPreviewStyle = folderPreviewStyle,
                    folderPreviewColumns = folderPreviewColumns,
                    folderPreviewRows = folderPreviewRows,
                    folderPreviewItemCount = folderPreviewItemCount,
                    // Layout
                    modifier = Modifier.fillMaxSize(),
                    // Callbacks
                    slotId = { currentPreviewNestedFolderGridItem -> currentPreviewNestedFolderGridItem.id },
                    content = { currentPreviewNestedFolderGridItem ->
                        PreviewNestedFolderGridItem(
                            // Item Data
                            gridItem = currentPreviewNestedFolderGridItem,
                            gridItemTextColor = gridItemSettings.textColor,
                            gridItemCustomTextColor = gridItemSettings.customTextColor,
                            // Permissions
                            hasShortcutHostPermission = hasShortcutHostPermission,
                            // Assets and Styling
                            iconPackFilePaths = iconPackFilePaths,
                            alpha = iconAlpha,
                            folderBackgroundColor = folderBackgroundColor,
                            customFolderBackgroundColor = customFolderBackgroundColor,
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                        )
                    },
                )
            }
        }

        Text(
            modifier = Modifier
                .padding(textPadding)
                .alpha(textAlpha),
            text = data.label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewNestedFolderGridItem(
    // Item Data
    gridItem: GridItem,
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    // Permissions
    hasShortcutHostPermission: Boolean,
    // Assets and Styling
    iconPackFilePaths: Map<String, String?>,
    alpha: Float,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Layout
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    key(gridItem.id) {
        val (currentGridItemTextColor, currentGridItemCustomTextColor) = if (gridItem.override) {
            gridItem.gridItemSettings.textColor to gridItem.gridItemSettings.customTextColor
        } else {
            gridItemTextColor to gridItemCustomTextColor
        }

        val itemAlpha = when (val data = gridItem.data) {
            is GridItemData.ApplicationInfo,
            is GridItemData.Folder,
            is GridItemData.ShortcutConfig,
            is GridItemData.Widget,
            -> alpha

            is GridItemData.ShortcutInfo -> {
                if (hasShortcutHostPermission && data.isEnabled) 1f else 0.3f
            }
        }

        val folderIconTint = getTextColorFromBackgroundColor(
            // Background Color
            backgroundColor = folderBackgroundColor,
            customBackgroundColor = customFolderBackgroundColor,
            // Text Color
            textColor = currentGridItemTextColor,
            customTextColor = currentGridItemCustomTextColor,
            systemCustomTextColor = systemCustomTextColor,
            systemTextColor = systemTextColor,
            // Default Color
            defaultColor = MaterialTheme.colorScheme.onSurface,
        )

        val commonModifier = modifier
            .fillMaxSize()
            .padding(1.dp)
            .alpha(itemAlpha)

        when (val data = gridItem.data) {
            is GridItemData.ApplicationInfo -> {
                val iconPackFilePath = iconPackFilePaths[data.componentName] ?: data.icon
                val icon = data.icon
                val customIcon = data.customIcon

                val iconPath = when {
                    customIcon != null -> customIcon
                    iconPackFilePath != null -> iconPackFilePath
                    icon != null -> icon
                    else -> null
                }
                val imageRequest = remember(context, iconPath) {
                    Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build()
                }

                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = commonModifier,
                )
            }

            is GridItemData.ShortcutConfig -> {
                val icon = when {
                    data.customIcon != null -> data.customIcon
                    data.shortcutIntentIcon != null -> data.shortcutIntentIcon
                    data.activityIcon != null -> data.activityIcon
                    else -> data.applicationIcon
                }
                val imageRequest = remember(context, icon) {
                    Builder(context)
                        .data(icon)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build()
                }

                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = commonModifier,
                )
            }

            is GridItemData.ShortcutInfo -> {
                val iconPath = data.customIcon ?: data.icon
                val imageRequest = remember(context, iconPath) {
                    Builder(context)
                        .data(iconPath)
                        .addLastModifiedToFileCacheKey(true)
                        .size(Size.ORIGINAL)
                        .build()
                }

                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = commonModifier,
                )
            }

            is GridItemData.Folder -> {
                if (data.icon != null) {
                    val imageRequest = remember(context, data.icon) {
                        Builder(context)
                            .data(data.icon)
                            .addLastModifiedToFileCacheKey(true)
                            .size(Size.ORIGINAL)
                            .build()
                    }

                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        modifier = commonModifier,
                    )
                } else {
                    Icon(
                        imageVector = EblanLauncherIcons.Folder,
                        contentDescription = null,
                        modifier = commonModifier,
                        tint = folderIconTint,
                    )
                }
            }

            else -> Unit
        }
    }
}

private fun getSourceBounds(
    // Layout
    leftPadding: Int,
    topPadding: Int,
    // Position
    startColumn: Int,
    startRow: Int,
    // Dimensions
    cellWidth: Int,
    cellHeight: Int,
): Rect {
    val x = startColumn * cellWidth

    val y = startRow * cellHeight

    val left = x + leftPadding

    val top = y + topPadding

    return Rect(
        left,
        top,
        left + cellWidth,
        top + cellHeight,
    )
}
