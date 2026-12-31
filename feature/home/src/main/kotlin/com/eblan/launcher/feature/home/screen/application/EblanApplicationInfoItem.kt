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
package com.eblan.launcher.feature.home.screen.application

import android.graphics.Rect
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.addLastModifiedToFileCacheKey
import coil3.request.crossfade
import coil3.size.Size
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.component.GridItemLayoutType
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.captureGraphicsLayer
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.gridItemSharedElement
import com.eblan.launcher.feature.home.component.toImageBitmapOrNull
import com.eblan.launcher.feature.home.gridlabel.toGridLabelTextStyle
import com.eblan.launcher.feature.home.model.Drag
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.getGridItemBackgroundColor
import com.eblan.launcher.feature.home.util.getGridItemTextColorFromBackgroundColor
import com.eblan.launcher.feature.home.util.getHorizontalAlignment
import com.eblan.launcher.feature.home.util.getHorizontalArrangement
import com.eblan.launcher.feature.home.util.getIconPath
import com.eblan.launcher.feature.home.util.getLabel
import com.eblan.launcher.feature.home.util.getVerticalAlignment
import com.eblan.launcher.feature.home.util.getVerticalArrangement
import com.eblan.launcher.platform.launcherapps.AndroidLauncherAppsWrapper
import com.eblan.launcher.ui.local.LocalLauncherApps
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

@Composable
internal fun EblanApplicationInfoItem(
    // Application Data and Settings
    eblanApplicationInfo: EblanApplicationInfo,
    gridItemSettings: GridItemSettings,
    iconPackFilePath: String?,
    // Layout and UI State
    sharedTransitionScope: SharedTransitionScope,
    parent: SharedElementKey.Parent,
    drag: Drag,
    leftPadding: Int,
    topPadding: Int,
    animations: Boolean,
    isVisibleOverlay: Boolean,
    isScrollInProgress: Boolean,
    isSwiping: Boolean,
    backgroundColor: BackgroundColor,
    customBackgroundColor: Int,
    systemTextColor: TextColor,
    systemCustomTextColor: Int,
    modifier: Modifier = Modifier,
    // Callbacks
    onDismiss: () -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
    onLongPressApplicationInfo: (
        eblanApplicationInfo: EblanApplicationInfo,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Boolean,
) {
    val context = LocalContext.current
    val launcherApps = LocalLauncherApps.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val scope = rememberCoroutineScope()

    val graphicsLayer = rememberGraphicsLayer()

    var isLongPress by remember { mutableStateOf(false) }

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val hasInteraction = isLongPress && isVisibleOverlay

    val alpha = if (hasInteraction) 0f else 1f

    val currentOnLongPressApplicationInfo by rememberUpdatedState(onLongPressApplicationInfo)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val textColor = getGridItemTextColorFromBackgroundColor(
        // Container Background Color
        backgroundColor = backgroundColor,
        customBackgroundColor = customBackgroundColor,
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

    val maxLines = if (gridItemSettings.singleLineLabel) 1 else Int.MAX_VALUE

    val iconPath = getIconPath(
        iconPackFilePath = iconPackFilePath,
        customIcon = eblanApplicationInfo.customIcon,
        icon = eblanApplicationInfo.icon,
    )

    val label = getLabel(
        customLabel = eblanApplicationInfo.customLabel,
        label = eblanApplicationInfo.label,
    )

    val horizontalAlignment =
        getHorizontalAlignment(gridItemSettings.horizontalAlignment)
    val verticalArrangement =
        getVerticalArrangement(gridItemSettings.verticalArrangement)
    val horizontalArrangement =
        getHorizontalArrangement(gridItemSettings.horizontalArrangement)
    val verticalAlignment =
        getVerticalAlignment(gridItemSettings.verticalAlignment)

    val iconImageRequest = remember(
        key1 = context,
        key2 = iconPath,
    ) {
        ImageRequest.Builder(context)
            .data(iconPath)
            .addLastModifiedToFileCacheKey(true)
            .size(Size.ORIGINAL)
            .crossfade(false)
            .build()
    }

    val sharedElementKey = SharedElementKey(
        id = "${eblanApplicationInfo.serialNumber} ${eblanApplicationInfo.packageName} ${eblanApplicationInfo.componentName}",
        parent = parent,
    )

    LaunchedEffect(
        key1 = drag,
        key2 = isLongPress,
        key3 = isVisibleOverlay,
    ) {
        handleDragEblanApplicationInfoItem(
            // Application Info
            eblanApplicationInfo = eblanApplicationInfo,
            gridItemSettings = gridItemSettings,
            // Drag State
            drag = drag,
            isLongPress = isLongPress,
            isVisibleOverlay = isVisibleOverlay,
            isSwiping = isSwiping,
            // Callbacks
            onUpdateIsLongPress = { currentIsLongPress -> isLongPress = currentIsLongPress },
            onUpdateIsVisibleOverlay = onUpdateIsVisibleOverlay,
            onDragApplicationInfo = onDragApplicationInfo,
        )
    }

    val itemModifier = modifier
        .padding(gridItemSettings.padding.dp)
        .background(
            color = getGridItemBackgroundColor(
                backgroundColor = gridItemSettings.backgroundColor,
                customBackgroundColor = gridItemSettings.customBackgroundColor,
            ),
            shape = RoundedCornerShape(gridItemSettings.cornerRadius.dp),
        )
        .run {
            if (!isVisibleOverlay) {
                pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            handleOnTapEblanApplicationInfoItem(
                                // Application Info
                                serialNumber = eblanApplicationInfo.serialNumber,
                                componentName = eblanApplicationInfo.componentName,
                                launcherApps = launcherApps,
                                // Position and Size
                                intOffset = coordinatesHolder.positionInRootOrZero(),
                                intSize = coordinatesHolder.sizeOrZero(),
                                // Padding
                                leftPadding = leftPadding,
                                topPadding = topPadding,
                                // Controller
                                keyboardController = keyboardController,
                                // Callbacks
                                onRecordAppLaunch = currentOnRecordAppLaunch,
                            )

                            currentOnDismiss()
                        },
                        onLongPress = {
                            val intOffset = coordinatesHolder.positionInRootOrZero()
                            val intSize = coordinatesHolder.sizeOrZero()

                            scope.launch {
                                val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                keyboardController?.hide()

                                val isShowingOverlay = currentOnLongPressApplicationInfo(
                                    eblanApplicationInfo,
                                    imageBitmap,
                                    intOffset,
                                    intSize,
                                    sharedElementKey,
                                )

                                if (isShowingOverlay) {
                                    isLongPress = true
                                }
                            }
                        },
                    )
                }
            } else {
                this
            }
        }

    val sharedElementModifier = Modifier
        .captureLayoutCoordinates(coordinatesHolder)
        .gridItemSharedElement(
            // Transition State
            sharedTransitionScope = sharedTransitionScope,
            sharedElementKey = sharedElementKey,
            // Visibility Control
            enabled = animations,
            visible = !isSwiping &&
                !isScrollInProgress &&
                !hasInteraction &&
                !isVisibleOverlay,
        )
        .captureGraphicsLayer(graphicsLayer)

    val iconContent: @Composable () -> Unit = {
        AsyncImage(
            model = iconImageRequest,
            contentDescription = null,
            modifier = Modifier
                .size(gridItemSettings.iconSize.dp)
                .padding(gridItemSettings.iconPadding.dp)
                .alpha(alpha)
                .then(sharedElementModifier),
        )
    }

    val labelContent: @Composable () -> Unit = {
        Text(
            modifier = Modifier
                .padding(gridItemSettings.textPadding.dp)
                .alpha(alpha),
            text = label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
            overflow = TextOverflow.Ellipsis,
        )
    }

    val labelOnlyContent: @Composable () -> Unit = {
        Text(
            modifier = Modifier
                .padding(gridItemSettings.textPadding.dp)
                .alpha(alpha)
                .then(sharedElementModifier),
            text = label,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            style = gridItemSettings.toGridLabelTextStyle(),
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

internal fun handleOnTapEblanApplicationInfoItem(
    // Application Info
    serialNumber: Long,
    componentName: String,
    launcherApps: AndroidLauncherAppsWrapper,
    // Position and Size
    intOffset: IntOffset,
    intSize: IntSize,
    // Padding
    leftPadding: Int,
    topPadding: Int,
    // Controller
    keyboardController: SoftwareKeyboardController?,
    // Callbacks
    onRecordAppLaunch: (serialNumber: Long, componentName: String) -> Unit,
) {
    val left = intOffset.x + leftPadding
    val top = intOffset.y + topPadding

    keyboardController?.hide()

    if (launcherApps.startMainActivity(
            serialNumber = serialNumber,
            componentName = componentName,
            sourceBounds = Rect(
                left,
                top,
                left + intSize.width,
                top + intSize.height,
            ),
        )
    ) {
        onRecordAppLaunch(
            serialNumber,
            componentName,
        )
    }
}

private fun handleDragEblanApplicationInfoItem(
    // Application Info
    eblanApplicationInfo: EblanApplicationInfo,
    gridItemSettings: GridItemSettings,
    // Drag State
    drag: Drag,
    isLongPress: Boolean,
    isVisibleOverlay: Boolean,
    isSwiping: Boolean,
    // Callbacks
    onUpdateIsLongPress: (Boolean) -> Unit,
    onUpdateIsVisibleOverlay: (Boolean) -> Unit,
    onDragApplicationInfo: (GridItem) -> Unit,
) {
    if (!isLongPress) return

    when (drag) {
        Drag.Dragging -> {
            if (!isVisibleOverlay) return

            val data = GridItemData.ApplicationInfo(
                serialNumber = eblanApplicationInfo.serialNumber,
                componentName = eblanApplicationInfo.componentName,
                packageName = eblanApplicationInfo.packageName,
                icon = eblanApplicationInfo.icon,
                label = eblanApplicationInfo.label,
                customIcon = eblanApplicationInfo.customIcon,
                customLabel = eblanApplicationInfo.customLabel,
                index = -1,
                folderId = null,
            )

            val eblanAction = EblanAction(
                eblanActionType = EblanActionType.None,
                serialNumber = 0L,
                componentName = "",
            )

            val gridItem = GridItem(
                id = Uuid.random().toHexString(),
                page = 0,
                startColumn = -1,
                startRow = -1,
                columnSpan = 1,
                rowSpan = 1,
                data = data,
                associate = Associate.Grid,
                override = false,
                gridItemSettings = gridItemSettings,
                doubleTap = eblanAction,
                swipeUp = eblanAction,
                swipeDown = eblanAction,
            )

            onDragApplicationInfo(gridItem)
        }

        Drag.Cancel, Drag.End -> {
            onUpdateIsLongPress(false)
            if (!isSwiping) {
                onUpdateIsVisibleOverlay(false)
            }
        }

        else -> Unit
    }
}
