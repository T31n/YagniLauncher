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

import android.graphics.Rect
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.feature.home.component.GridItemLayoutType
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.captureGraphicsLayer
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.gridItemSharedElement
import com.eblan.launcher.feature.home.component.swipeGestures
import com.eblan.launcher.feature.home.component.toImageBitmapOrNull
import com.eblan.launcher.feature.home.component.whiteBox
import com.eblan.launcher.feature.home.gridlabel.toGridLabelTextStyle
import com.eblan.launcher.feature.home.model.SharedElementKey
import com.eblan.launcher.feature.home.util.LocalRecordAppLaunch
import com.eblan.launcher.feature.home.util.getGridItemBackgroundColor
import com.eblan.launcher.feature.home.util.getGridItemIconPath
import com.eblan.launcher.feature.home.util.getGridItemLabel
import com.eblan.launcher.feature.home.util.handleEblanAction
import com.eblan.launcher.ui.local.LocalLauncherApps
import com.eblan.launcher.ui.local.LocalStatusBarManager
import kotlinx.coroutines.launch

@Composable
internal fun InteractiveApplicationInfoGridItem(
    // Item Data
    gridItem: GridItem,
    data: GridItemData.ApplicationInfo,
    gridItemSettings: GridItemSettings,
    // State
    hasInteraction: Boolean,
    animations: Boolean,
    hasNotifications: Boolean,
    iconPackFilePath: String?,
    // Appearance
    textColor: Color,
    maxLines: Int,
    isVisibleFolders: Boolean,
    isVisibleOverlay: Boolean,
    isVisibleWhiteBox: Boolean,
    // Shared Transition
    sharedTransitionScope: SharedTransitionScope,
    sharedElementKey: SharedElementKey,
    sourceBounds: Rect,
    // Layout
    horizontalAlignment: Alignment.Horizontal,
    verticalArrangement: Arrangement.Vertical,
    horizontalArrangement: Arrangement.Horizontal,
    verticalAlignment: Alignment.Vertical,
    modifier: Modifier = Modifier,
    // Callbacks
    onOpenAppDrawer: () -> Unit,
    onLongPressGridItem: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val androidLauncherAppsWrapper = LocalLauncherApps.current
    val androidStatusBarManagerWrapper = LocalStatusBarManager.current
    val onRecordAppLaunch = LocalRecordAppLaunch.current
    val context = LocalContext.current

    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val graphicsLayer = rememberGraphicsLayer()

    val alpha = if (hasInteraction) 0f else 1f

    val currentOnOpenAppDrawer by rememberUpdatedState(onOpenAppDrawer)
    val currentOnLongPressGridItem by rememberUpdatedState(onLongPressGridItem)
    val currentOnRecordAppLaunch by rememberUpdatedState(onRecordAppLaunch)

    val iconPath = getGridItemIconPath(
        data = data,
        iconPackFilePath = iconPackFilePath,
    )
    val iconImageRequest = remember(
        key1 = context,
        key2 = iconPath,
    ) {
        Builder(context)
            .data(iconPath)
            .addLastModifiedToFileCacheKey(true)
            .size(Size.ORIGINAL)
            .build()
    }
    val label = getGridItemLabel(data).toString()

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
            visible = isVisibleWhiteBox && !isVisibleFolders,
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
                                    launcherApps = androidLauncherAppsWrapper,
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
                            val intOffset = coordinatesHolder.positionInRootOrZero()
                            val intSize = coordinatesHolder.sizeOrZero()

                            scope.launch {
                                val imageBitmap = graphicsLayer.toImageBitmapOrNull()

                                currentOnLongPressGridItem(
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
        )
        .captureGraphicsLayer(graphicsLayer)

    val iconContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(gridItemSettings.iconSize.dp)
                .padding(gridItemSettings.iconPadding.dp)
                .graphicsLayer {
                    this.alpha = alpha
                },
        ) {
            AsyncImage(
                model = iconImageRequest,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .then(sharedElementModifier),
            )

            if (hasNotifications) {
                Box(
                    modifier = Modifier
                        .size(gridItemSettings.iconSize.dp * 0.3f)
                        .align(Alignment.TopEnd)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        ),
                )
            }
        }
    }

    val labelContent: @Composable () -> Unit = {
        Text(
            modifier = Modifier
                .padding(gridItemSettings.textPadding.dp)
                .graphicsLayer {
                    this.alpha = alpha
                },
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
                .graphicsLayer {
                    this.alpha = alpha
                }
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
