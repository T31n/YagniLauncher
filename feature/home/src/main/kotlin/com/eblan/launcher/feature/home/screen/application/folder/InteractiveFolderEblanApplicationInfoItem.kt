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
package com.eblan.launcher.feature.home.screen.application.folder

import android.graphics.Rect
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.folder.FolderEntry
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.PreviewFolderGridLayout
import com.eblan.launcher.feature.home.component.captureGraphicsLayer
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.gridItemSharedElement
import com.eblan.launcher.feature.home.component.toImageBitmapOrNull
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.getBackgroundColor
import com.eblan.launcher.feature.home.util.getFolderBorderColor
import com.eblan.launcher.feature.home.util.getGridItemBackgroundColor
import com.eblan.launcher.feature.home.util.getGridItemTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.getHorizontalAlignment
import com.eblan.launcher.feature.home.util.getIconPath
import com.eblan.launcher.feature.home.util.getLabel
import com.eblan.launcher.feature.home.util.getTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.getVerticalArrangement
import com.eblan.launcher.ui.local.LocalLauncherApps
import kotlinx.coroutines.launch

@Composable
internal fun InteractiveFolderEblanApplicationInfoItem(
    // Scope and Animation
    sharedTransitionScope: SharedTransitionScope,
    animations: Boolean,
    // Folder Item and Content
    folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
    nestedFolderFirstPageGridItems: List<FolderEblanApplicationInfoGridItem>?,
    nestedFolderColumns: Int,
    nestedFolderRows: Int,
    isVisibleFolder: Boolean,
    // Styling and Colors
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    folderCornerRadius: Int,
    // Layout and Settings
    gridItemSettings: GridItemSettings,
    leftPadding: Int,
    topPadding: Int,
    iconPackFilePaths: Map<String, String?>,
    // State and Progress
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    progress: Float,
    startSlotSizePx: Float,
    movingFolderEblanApplicationInfoGridItemId: String?,
    drag: Drag,
    showFolderEblanApplicationInfoGridItemMenu: Boolean,
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onLongPressFolderEblanApplicationInfoGridItem: (
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onDragFolderEblanApplicationInfoGridItem: () -> Unit,
    onTapFolderEblanApplicationInfoItem: (FolderEntry) -> Unit,
) {
    val isSelected =
        movingFolderEblanApplicationInfoGridItemId == folderEblanApplicationInfoGridItem.id

    val textColor = getGridItemTextColorFromBackgroundColor(
        // Container Background Color
        backgroundColor = folderBackgroundColor,
        customBackgroundColor = customFolderBackgroundColor,
        // Grid Item Colors
        gridItemTextColor = gridItemSettings.textColor,
        gridItemCustomTextColor = gridItemSettings.customTextColor,
        gridItemBackgroundColor = gridItemSettings.backgroundColor,
        gridItemCustomBackgroundColor = gridItemSettings.customBackgroundColor,
        // Text Color
        systemTextColor = systemTextColor,
        systemCustomTextColor = systemCustomTextColor,
        defaultColor = Color.Unspecified,
    )

    val animationProgress = progress.coerceIn(0f, 1f)

    val padding = if (animations) {
        lerp(
            1.dp,
            gridItemSettings.padding.dp,
            animationProgress,
        )
    } else {
        gridItemSettings.padding.dp
    }

    val iconPadding = if (animations) {
        lerp(
            0.dp,
            gridItemSettings.iconPadding.dp,
            animationProgress,
        )
    } else {
        gridItemSettings.iconPadding.dp
    }

    val textPadding = if (animations) {
        lerp(
            0.dp,
            gridItemSettings.textPadding.dp,
            animationProgress,
        )
    } else {
        gridItemSettings.textPadding.dp
    }

    val density = LocalDensity.current
    val startIconSize = with(density) { startSlotSizePx.toDp() }

    val iconSize = if (animations) {
        lerp(
            startIconSize,
            gridItemSettings.iconSize.dp,
            animationProgress,
        )
    } else {
        gridItemSettings.iconSize.dp
    }

    val hasInteraction = isSelected && isVisibleOverlay

    val horizontalAlignment =
        getHorizontalAlignment(gridItemSettings.horizontalAlignment)
    val verticalArrangement =
        getVerticalArrangement(gridItemSettings.verticalArrangement)

    val maxLines = if (gridItemSettings.singleLineLabel) 1 else Int.MAX_VALUE

    val sharedElementKey = SharedElementKey(
        id = folderEblanApplicationInfoGridItem.id,
        parent = SharedElementKey.Parent.Folder,
    )

    LaunchedEffect(
        key1 = drag,
        key2 = hasInteraction,
        key3 = showFolderEblanApplicationInfoGridItemMenu,
    ) {
        if (drag == Drag.Dragging && hasInteraction && showFolderEblanApplicationInfoGridItemMenu) {
            onDragFolderEblanApplicationInfoGridItem()
        }
    }

    when (val data = folderEblanApplicationInfoGridItem.data) {
        is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> {
            InteractiveEblanApplicationInfoItem(
                // Scope and Animation
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                animations = animations,
                // Item and Data
                folderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem,
                data = data,
                gridItemSettings = gridItemSettings,
                iconPackFilePath = iconPackFilePaths[data.componentName],
                // Layout and Alignment
                leftPadding = leftPadding,
                topPadding = topPadding,
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                padding = padding,
                iconSize = iconSize,
                iconPadding = iconPadding,
                textPadding = textPadding,
                // Appearance and Style
                textColor = textColor,
                maxLines = maxLines,
                // State
                isVisibleOverlay = isVisibleOverlay,
                isScrollInProgress = isScrollInProgress,
                isInProgress = isInProgress,
                hasInteraction = hasInteraction,
                // Modifier
                modifier = modifier,
                // Callbacks
                onDismiss = onDismiss,
                onLongPressFolderEblanApplicationInfoGridItem = onLongPressFolderEblanApplicationInfoGridItem,
            )
        }

        is FolderEblanApplicationInfoGridItemData.Folder -> {
            InteractiveNestedFolderEblanApplicationInfoItem(
                // Data
                data = data,
                folderEblanApplicationInfoGridItem = folderEblanApplicationInfoGridItem,
                nestedFolderFirstPageGridItems = nestedFolderFirstPageGridItems,
                nestedFolderColumns = nestedFolderColumns,
                nestedFolderRows = nestedFolderRows,
                gridItemSettings = gridItemSettings,
                iconPackFilePaths = iconPackFilePaths,
                // Animation
                sharedTransitionScope = sharedTransitionScope,
                sharedElementKey = sharedElementKey,
                animations = animations,
                // State
                isVisibleOverlay = isVisibleOverlay,
                isScrollInProgress = isScrollInProgress,
                isInProgress = isInProgress,
                hasInteraction = hasInteraction,
                isVisibleFolder = isVisibleFolder,
                // Appearance
                customFolderBackgroundColor = customFolderBackgroundColor,
                folderBorderColor = folderBorderColor,
                customFolderBorderColor = customFolderBorderColor,
                folderBorderWidth = folderBorderWidth,
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewColumns = folderPreviewColumns,
                folderPreviewRows = folderPreviewRows,
                folderPreviewItemCount = folderPreviewItemCount,
                folderBackgroundColor = folderBackgroundColor,
                folderCornerRadius = folderCornerRadius,
                systemCustomTextColor = systemCustomTextColor,
                systemTextColor = systemTextColor,
                textColor = textColor,
                // Layout
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement,
                padding = padding,
                iconSize = iconSize,
                iconPadding = iconPadding,
                textPadding = textPadding,
                modifier = modifier,
                // Callbacks
                onLongPressFolderEblanApplicationInfoGridItem = onLongPressFolderEblanApplicationInfoGridItem,
                onTapFolderEblanApplicationInfoItem = onTapFolderEblanApplicationInfoItem,
            )
        }
    }
}

@Composable
private fun InteractiveEblanApplicationInfoItem(
    // Scope and Animation
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    animations: Boolean,
    // Item and Data
    folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
    data: FolderEblanApplicationInfoGridItemData.ApplicationInfo,
    gridItemSettings: GridItemSettings,
    iconPackFilePath: String?,
    // Layout and Alignment
    leftPadding: Int,
    topPadding: Int,
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    padding: Dp,
    iconSize: Dp,
    iconPadding: Dp,
    textPadding: Dp,
    // Appearance and Style
    textColor: Color,
    maxLines: Int,
    // State
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    hasInteraction: Boolean,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onLongPressFolderEblanApplicationInfoGridItem: (
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val context = LocalContext.current
    val launcherApps = LocalLauncherApps.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val scope = rememberCoroutineScope()

    val itemAlpha = if (hasInteraction) 0f else 1f

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val graphicsLayer = rememberGraphicsLayer()

    val iconPath = getIconPath(
        iconPackFilePath = iconPackFilePath,
        customIcon = data.customIcon,
        icon = data.icon,
    )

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
                            onTap = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()
                                val left = intOffset.x + leftPadding
                                val top = intOffset.y + topPadding
                                val sourceBounds = Rect(
                                    left,
                                    top,
                                    left + intSize.width,
                                    top + intSize.height,
                                )

                                if (launcherApps.startMainActivity(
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
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    keyboardController?.hide()

                                    onLongPressFolderEblanApplicationInfoGridItem(
                                        folderEblanApplicationInfoGridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                        )
                    }
                } else {
                    this
                }
            },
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
                .alpha(itemAlpha)
                .captureGraphicsLayer(graphicsLayer),
        )

        Text(
            modifier = Modifier
                .padding(textPadding)
                .alpha(itemAlpha),
            text = getLabel(
                customLabel = data.customLabel,
                label = data.label,
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            fontSize = gridItemSettings.textSize.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InteractiveNestedFolderEblanApplicationInfoItem(
    // Data
    data: FolderEblanApplicationInfoGridItemData.Folder,
    folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
    nestedFolderFirstPageGridItems: List<FolderEblanApplicationInfoGridItem>?,
    nestedFolderColumns: Int,
    nestedFolderRows: Int,
    gridItemSettings: GridItemSettings,
    iconPackFilePaths: Map<String, String?>,
    // Animation
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    animations: Boolean,
    // State
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isInProgress: Boolean,
    hasInteraction: Boolean,
    isVisibleFolder: Boolean,
    // Appearance
    customFolderBackgroundColor: Int,
    folderBorderColor: BackgroundColor,
    customFolderBorderColor: Int,
    folderBorderWidth: Int,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    folderBackgroundColor: BackgroundColor,
    folderCornerRadius: Int,
    systemCustomTextColor: Int,
    systemTextColor: TextColor,
    textColor: Color,
    // Layout
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    padding: Dp,
    iconSize: Dp,
    iconPadding: Dp,
    textPadding: Dp,
    modifier: Modifier = Modifier,
    // Callbacks
    onLongPressFolderEblanApplicationInfoGridItem: (
        folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
    onTapFolderEblanApplicationInfoItem: (FolderEntry) -> Unit,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val scope = rememberCoroutineScope()

    val maxLines = if (gridItemSettings.singleLineLabel) 1 else Int.MAX_VALUE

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

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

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
                            onTap = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                onTapFolderEblanApplicationInfoItem(
                                    FolderEntry(
                                        id = folderEblanApplicationInfoGridItem.id,
                                        x = intOffset.x,
                                        y = intOffset.y,
                                        width = intSize.width,
                                        height = intSize.height,
                                        isCloseFolder = false,
                                    ),
                                )
                            },
                            onLongPress = {
                                val intOffset = coordinatesHolder.positionInRootOrZero()
                                val intSize = coordinatesHolder.sizeOrZero()

                                scope.launch {
                                    val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                    keyboardController?.hide()

                                    onLongPressFolderEblanApplicationInfoGridItem(
                                        folderEblanApplicationInfoGridItem,
                                        imageBitmap,
                                        intOffset,
                                        intSize,
                                        sharedElementKey,
                                    )
                                }
                            },
                        )
                    }
                } else {
                    this
                }
            },
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
    ) {
        val commonModifier =
            Modifier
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
                    slotId = { currentPreviewFolderEblanApplicationInfoGridItem ->
                        currentPreviewFolderEblanApplicationInfoGridItem.id
                    },
                    content = { currentPreviewFolderEblanApplicationInfoGridItem ->
                        PreviewFolderEblanApplicationInfoItem(
                            // Item Data
                            folderEblanApplicationInfoGridItem = currentPreviewFolderEblanApplicationInfoGridItem,
                            gridItemTextColor = gridItemSettings.textColor,
                            gridItemCustomTextColor = gridItemSettings.customTextColor,
                            // Appearance
                            itemAlpha = iconAlpha,
                            folderBackgroundColor = folderBackgroundColor,
                            customFolderBackgroundColor = customFolderBackgroundColor,
                            systemTextColor = systemTextColor,
                            systemCustomTextColor = systemCustomTextColor,
                            // Icons
                            iconPackFilePaths = iconPackFilePaths,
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
            fontSize = gridItemSettings.textSize.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewFolderEblanApplicationInfoItem(
    // Item Data
    folderEblanApplicationInfoGridItem: FolderEblanApplicationInfoGridItem,
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    // Appearance
    itemAlpha: Float,
    folderBackgroundColor: BackgroundColor,
    customFolderBackgroundColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    // Icons
    iconPackFilePaths: Map<String, String?>,
    // Layout
    modifier: Modifier = Modifier,
) {
    key(folderEblanApplicationInfoGridItem.id) {
        val context = LocalContext.current

        val folderIconTint = getTextColorFromBackgroundColor(
            // Background Color
            backgroundColor = folderBackgroundColor,
            customBackgroundColor = customFolderBackgroundColor,
            // Text Color
            textColor = gridItemTextColor,
            customTextColor = gridItemCustomTextColor,
            systemCustomTextColor = systemCustomTextColor,
            systemTextColor = systemTextColor,
            // Default Color
            defaultColor = MaterialTheme.colorScheme.onSurface,
        )

        val commonModifier = modifier
            .fillMaxSize()
            .padding(1.dp)
            .alpha(itemAlpha)

        when (val data = folderEblanApplicationInfoGridItem.data) {
            is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> {
                val iconPath = getIconPath(
                    iconPackFilePath = iconPackFilePaths[data.componentName],
                    customIcon = data.customIcon,
                    icon = data.icon,
                )

                AsyncImage(
                    model = Builder(context).data(iconPath)
                        .addLastModifiedToFileCacheKey(true).size(Size.ORIGINAL).build(),
                    contentDescription = null,
                    modifier = commonModifier,
                )
            }

            is FolderEblanApplicationInfoGridItemData.Folder -> {
                val icon = data.icon

                if (icon != null) {
                    AsyncImage(
                        model = Builder(context).data(icon).addLastModifiedToFileCacheKey(true)
                            .size(Size.ORIGINAL).build(),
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
        }
    }
}
