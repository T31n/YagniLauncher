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
package com.eblan.launcher.feature.home.screen.pager.griditem

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
import com.eblan.launcher.domain.model.grid.LayoutType
import com.eblan.launcher.domain.model.grid.MoveGridItemResult
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.GridItemLayoutType
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.PreviewFolderGridLayout
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.gridItemSharedElement
import com.eblan.launcher.feature.home.component.swipeGestures
import com.eblan.launcher.feature.home.component.whiteBox
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.OverlayContent
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.screen.pager.handleConflictingGridItem
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.createGridItemFolderPreviewOverlay
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.feature.home.util.getFolderBorderColor
import com.eblan.launcher.feature.home.util.getGridItemBackgroundColor
import com.eblan.launcher.feature.home.util.getGridItemIconPath
import com.eblan.launcher.feature.home.util.getTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalStatusBarManager

@Composable
internal fun InteractiveFolderGridItem(
    // Item Data
    data: GridItemData.Folder,
    gridItem: GridItem,
    // Transition
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    isSharedElementTarget: Boolean,
    activeFolderPreviewSharedElementId: String?,
    // Configuration
    iconPackFilePaths: Map<String, String?>,
    folderGridItems: List<GridItem>?,
    previewFolderGridItems: List<GridItem>?,
    gridItemSettings: GridItemSettings,
    // State
    isVisibleFolder: Boolean,
    isVisibleOverlay: Boolean,
    isDragging: Boolean,
    hasInteraction: Boolean,
    isVisibleWhiteBox: Boolean,
    hasShortcutHostPermission: Boolean,
    animations: Boolean,
    moveGridItemResult: MoveGridItemResult?,
    drag: Drag,
    lockMovement: Boolean,
    // Appearance
    textColor: Color,
    folderCornerRadius: Int,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    maxLines: Int,
    // Layout
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    horizontalArrangement: Arrangement.Horizontal,
    verticalAlignment: Alignment.Vertical,
    modifier: Modifier = Modifier,
    // Callbacks
    onOpenAppDrawer: () -> Unit,
    onShowFolderWhenDragging: (
        folderEntry: FolderEntry,
        gridItem: GridItem,
    ) -> Unit,
    onResetGrid: () -> Unit,
    onLongPressGridItem: (
        gridItem: GridItem,
        overlayContent: OverlayContent,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onTapFolderGridItem: (FolderEntry) -> Unit,
) {
    val launcherApps = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val currentDrag = rememberUpdatedState(drag)
    val currentIsDragging = rememberUpdatedState(isDragging)
    val currentIsVisibleOverlay = rememberUpdatedState(isVisibleOverlay)
    val currentGridItemId = rememberUpdatedState(gridItem.id)
    val currentLockMovement = rememberUpdatedState(lockMovement)
    val currentFolderGridItems = rememberUpdatedState(folderGridItems)
    val currentOnOpenAppDrawer by rememberUpdatedState(onOpenAppDrawer)
    val currentOnLongPressGridItem by rememberUpdatedState(onLongPressGridItem)
    val currentOnTapFolderGridItem by rememberUpdatedState(onTapFolderGridItem)
    val currentOnShowFolderWhenDragging by rememberUpdatedState(onShowFolderWhenDragging)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val textAlpha = if (hasInteraction) 0f else 1f
    val iconAlpha = if (hasInteraction || isVisibleFolder) 0f else 1f

    val movingGridItemId = moveGridItemResult?.movingGridItem?.id

    val isMovingItemInFolder = remember(
        key1 = folderGridItems,
        key2 = movingGridItemId,
    ) {
        movingGridItemId != null &&
            folderGridItems?.any { currentFolderGridItem -> currentFolderGridItem.id == movingGridItemId } == true
    }

    val icon = data.icon
    val iconImageRequest = remember(
        key1 = context,
        key2 = icon,
    ) {
        icon?.let { currentIcon ->
            Builder(context)
                .data(currentIcon)
                .addLastModifiedToFileCacheKey(true)
                .size(Size.ORIGINAL)
                .build()
        }
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    val currentCreateOverlayContent by rememberUpdatedState {
        if (gridItemSettings.layoutType == LayoutType.LabelOnly) {
            OverlayContent.Label(
                text = data.label,
                color = textColor,
                fontSize = gridItemSettings.textSize.sp,
                maxLines = maxLines,
            )
        } else if (iconImageRequest != null) {
            OverlayContent.Icon(model = iconImageRequest)
        } else {
            createGridItemFolderPreviewOverlay(
                context = context,
                previewFolderGridItems = previewFolderGridItems,
                iconPackFilePaths = iconPackFilePaths,
                hasShortcutHostPermission = hasShortcutHostPermission,
                gridItemTextColor = gridItemSettings.textColor,
                gridItemCustomTextColor = gridItemSettings.customTextColor,
                folderCornerRadius = folderCornerRadius,
                folderBorderWidth = folderBorderWidth,
                folderBorderColor = getFolderBorderColor(
                    folderBorderColor = folderBorderColor,
                    customFolderBorderColor = customFolderBorderColor,
                ),
                folderBackgroundColor = folderBackgroundColor,
                customFolderBackgroundColor = customFolderBackgroundColor,
                resolvedFolderBackgroundColor = getBackgroundColor(
                    backgroundColor = folderBackgroundColor,
                    customBackgroundColor = customFolderBackgroundColor,
                    defaultColor = surfaceColor,
                ),
                systemTextColor = systemTextColor,
                systemCustomTextColor = systemCustomTextColor,
                defaultFolderIconTint = onSurfaceColor,
            )
        }
    }

    if (moveGridItemResult?.conflictingGridItem?.id == gridItem.id) {
        LaunchedEffect(moveGridItemResult) {
            handleConflictingGridItem(
                // Grid Item State
                gridItemId = currentGridItemId,
                folderGridItems = currentFolderGridItems,
                moveGridItemResult = moveGridItemResult,
                // Drag State
                drag = currentDrag,
                isDragging = currentIsDragging,
                isVisibleOverlay = currentIsVisibleOverlay,
                lockMovement = currentLockMovement,
                // Layout Dimensions
                intOffsetProvider = coordinatesHolder::positionInRootOrZero,
                intSizeProvider = coordinatesHolder::sizeOrZero,
                // Callbacks
                onShowFolderWhenDragging = currentOnShowFolderWhenDragging,
            )
        }
    }

    if (isMovingItemInFolder && !isVisibleFolder && (drag == Drag.Cancel || drag == Drag.End)) {
        LaunchedEffect(drag) {
            onResetGrid()
        }
    }

    val itemModifier = modifier
        .fillMaxSize()
        .padding(gridItemSettings.padding.dp)
        .background(
            color = getGridItemBackgroundColor(
                backgroundColor = gridItemSettings.backgroundColor,
                customBackgroundColor = gridItemSettings.customBackgroundColor,
            ),
            shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
        )
        .whiteBox(
            textColor = textColor,
            visible = isVisibleWhiteBox && !isVisibleFolder,
        )
        .run {
            if (!isVisibleOverlay) {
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
                                    onOpenAppDrawer = currentOnOpenAppDrawer,
                                    onRecordAppLaunch = currentOnRecordAppLaunch,
                                )
                            }
                        } else {
                            null
                        },
                        onLongPress = {
                            currentOnLongPressGridItem(
                                gridItem,
                                currentCreateOverlayContent(),
                                coordinatesHolder.positionInRootOrZero(),
                                coordinatesHolder.sizeOrZero(),
                                sharedElementKey,
                            )
                        },
                        onTap = {
                            val intOffset = coordinatesHolder.positionInRootOrZero()
                            val intSize = coordinatesHolder.sizeOrZero()
                            currentOnTapFolderGridItem(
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
            // Gestures
            swipeDown = gridItem.swipeDown,
            swipeUp = gridItem.swipeUp,
            // Actions
            onOpenAppDrawer = onOpenAppDrawer,
        )

    val sharedElementModifier = Modifier
        .captureLayoutCoordinates(coordinatesHolder)
        .gridItemSharedElement(
            // Transition State
            sharedTransitionScope = sharedTransitionScope,
            sharedElementKey = sharedElementKey,
            // Visibility Control
            enabled = animations,
            visible = !hasInteraction,
            isTarget = isSharedElementTarget,
        )

    val iconContent: @Composable () -> Unit = {
        val commonModifier = Modifier
            .size(gridItemSettings.iconSize.dp)
            .padding(gridItemSettings.iconPadding.dp)
            .then(sharedElementModifier)
            .graphicsLayer {
                this.alpha = iconAlpha
            }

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
                    gridItems = previewFolderGridItems,
                    // Layout
                    modifier = Modifier.fillMaxSize(),
                    // Callbacks
                    slotId = { currentPreviewFolderGridItem -> currentPreviewFolderGridItem.id },
                    content = { currentPreviewFolderGridItem ->
                        PreviewFolderGridItem(
                            // Grid Item
                            sharedTransitionScope = sharedTransitionScope,
                            gridItem = currentPreviewFolderGridItem,
                            parent = sharedElementKey.parent,
                            gridItemTextColor = gridItemSettings.textColor,
                            gridItemCustomTextColor = gridItemSettings.customTextColor,
                            movingGridItemId = movingGridItemId,
                            isSharedElementTarget = activeFolderPreviewSharedElementId == currentPreviewFolderGridItem.id,
                            // State
                            isVisibleOverlay = isVisibleOverlay,
                            hasShortcutHostPermission = hasShortcutHostPermission,
                            animations = animations,
                            // Appearance
                            folderBackgroundColor = folderBackgroundColor,
                            customFolderBackgroundColor = customFolderBackgroundColor,
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                            iconPackFilePath = (currentPreviewFolderGridItem.data as? GridItemData.ApplicationInfo)?.componentName?.let(
                                iconPackFilePaths::get,
                            ),
                        )
                    },
                )
            }
        }
    }

    val labelContent: @Composable () -> Unit = {
        Text(
            modifier = Modifier
                .padding(gridItemSettings.textPadding.dp)
                .graphicsLayer {
                    this.alpha = textAlpha
                },
            text = data.label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            fontSize = gridItemSettings.textSize.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }

    val labelOnlyContent: @Composable () -> Unit = {
        Text(
            modifier = Modifier
                .padding(gridItemSettings.textPadding.dp)
                .then(sharedElementModifier)
                .graphicsLayer {
                    this.alpha = textAlpha
                },
            text = data.label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            fontSize = gridItemSettings.textSize.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }

    GridItemLayoutType(
        // Layout and Modifier
        layoutType = gridItemSettings.layoutType,
        modifier = itemModifier,
        // Alignment and Arrangement
        horizontalAlignment = horizontalAlignment,
        verticalAlignment = verticalAlignment,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        // Content
        iconContent = iconContent,
        labelContent = labelContent,
        labelOnlyContent = labelOnlyContent,
    )
}

@Composable
private fun PreviewFolderGridItem(
    // Grid Item
    sharedTransitionScope: SharedTransitionScope,
    gridItem: GridItem,
    parent: SharedElementKey.Parent,
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    movingGridItemId: String?,
    isSharedElementTarget: Boolean,
    // State
    isVisibleOverlay: Boolean,
    hasShortcutHostPermission: Boolean,
    animations: Boolean,
    // Appearance
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    iconPackFilePath: String?,
    // Modifier
    modifier: Modifier = Modifier,
) {
    key(gridItem.id) {
        val context = LocalContext.current

        val currentGridItemTextColor = if (gridItem.override) {
            gridItem.gridItemSettings.textColor
        } else {
            gridItemTextColor
        }

        val currentGridItemCustomTextColor = if (gridItem.override) {
            gridItem.gridItemSettings.customTextColor
        } else {
            gridItemCustomTextColor
        }

        val isSelected = movingGridItemId == gridItem.id

        val hasInteraction = isSelected && isVisibleOverlay

        val alpha = when (val data = gridItem.data) {
            is GridItemData.ApplicationInfo,
            is GridItemData.Folder,
            is GridItemData.ShortcutConfig,
            is GridItemData.Widget,
            -> if (hasInteraction) 0f else 1f

            is GridItemData.ShortcutInfo -> {
                if (hasInteraction) {
                    0f
                } else if (hasShortcutHostPermission && data.isEnabled) {
                    1f
                } else {
                    0.3f
                }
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
            .gridItemSharedElement(
                // Transition State
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = SharedElementKey(
                    id = gridItem.id,
                    parent = parent,
                ),
                // Visibility Control
                enabled = animations,
                visible = !hasInteraction,
                isTarget = isSharedElementTarget,
            )
            .graphicsLayer {
                this.alpha = alpha
            }

        when (val data = gridItem.data) {
            is GridItemData.ApplicationInfo -> {
                val iconPath = getGridItemIconPath(
                    data = data,
                    iconPackFilePath = iconPackFilePath,
                )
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
                val iconPath = getGridItemIconPath(data = data)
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

            is GridItemData.ShortcutInfo -> {
                val iconPath = getGridItemIconPath(data = data)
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
                val icon = data.icon

                if (icon != null) {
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
                } else {
                    Icon(
                        modifier = commonModifier,
                        imageVector = EblanLauncherIcons.Folder,
                        contentDescription = null,
                        tint = folderIconTint,
                    )
                }
            }

            else -> {
                Unit
            }
        }
    }
}
