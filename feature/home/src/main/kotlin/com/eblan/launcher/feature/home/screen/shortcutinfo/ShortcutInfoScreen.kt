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
package com.eblan.launcher.feature.home.screen.shortcutinfo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.eblan.launcher.domain.model.grid.Associate
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.grid.GridItemData
import com.eblan.launcher.domain.model.grid.GridItemSettings
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.userdata.EblanAction
import com.eblan.launcher.domain.model.userdata.EblanActionType
import com.eblan.launcher.feature.home.component.LayoutCoordinatesHolder
import com.eblan.launcher.feature.home.component.captureGraphicsLayer
import com.eblan.launcher.feature.home.component.captureLayoutCoordinates
import com.eblan.launcher.feature.home.component.toImageBitmapOrNull
import com.eblan.launcher.feature.home.model.SharedElementKey
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

@Composable
internal fun ShortcutInfoScreen(
    // Data
    eblanShortcutInfosGroup: List<EblanShortcutInfo>,
    gridItemSettings: GridItemSettings,
    // Appearance
    icon: String?,
    isVisibleOverlay: Boolean,
    lockMovement: Boolean,
    modifier: Modifier = Modifier,
    // Actions
    onTapShortcutInfo: (
        serialNumber: Long,
        packageName: String,
        shortcutId: String,
    ) -> Unit,
    onDragShortcutInfo: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    Column(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .heightIn(max = 400.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        eblanShortcutInfosGroup.forEach { eblanShortcutInfo ->
            ShortcutInfoMenuItem(
                // Shortcut Info
                eblanShortcutInfo = eblanShortcutInfo,
                // Item Appearance
                icon = icon,
                isVisibleOverlay = isVisibleOverlay,
                lockMovement = lockMovement,
                // Grid Settings
                gridItemSettings = gridItemSettings,
                // Actions
                onTapShortcutInfo = onTapShortcutInfo,
                onDragShortcutInfo = onDragShortcutInfo,
            )
        }
    }
}

@Composable
internal fun PrivateShortcutInfoMenu(
    // Shortcut Data
    eblanShortcutInfosGroup: List<EblanShortcutInfo>,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onTapShortcutInfo: (
        serialNumber: Long,
        packageName: String,
        shortcutId: String,
    ) -> Unit,
) {
    Column(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .verticalScroll(rememberScrollState()),
    ) {
        eblanShortcutInfosGroup.forEach { eblanShortcutInfo ->
            PrivateShortcutInfoMenuItem(
                // Shortcut Info
                eblanShortcutInfo = eblanShortcutInfo,
                // Callbacks
                onTapShortcutInfo = onTapShortcutInfo,
            )
        }
    }
}

@Composable
private fun ShortcutInfoMenuItem(
    // Shortcut Info
    eblanShortcutInfo: EblanShortcutInfo,
    // Item Appearance
    icon: String?,
    isVisibleOverlay: Boolean,
    lockMovement: Boolean,
    // Grid Settings
    gridItemSettings: GridItemSettings,
    modifier: Modifier = Modifier,
    // Actions
    onTapShortcutInfo: (Long, String, String) -> Unit,
    onDragShortcutInfo: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val scope = rememberCoroutineScope()

    val coordinatesHolder = remember { LayoutCoordinatesHolder() }

    val graphicsLayer = rememberGraphicsLayer()

    ListItem(
        modifier = modifier
            .clickable {
                onTapShortcutInfo(
                    eblanShortcutInfo.serialNumber,
                    eblanShortcutInfo.packageName,
                    eblanShortcutInfo.shortcutId,
                )
            },
        headlineContent = {
            Text(text = eblanShortcutInfo.shortLabel)
        },
        leadingContent = {
            AsyncImage(
                model = eblanShortcutInfo.icon,
                contentDescription = null,
                modifier = Modifier
                    .size(30.dp)
                    .captureLayoutCoordinates(coordinatesHolder)
                    .captureGraphicsLayer(graphicsLayer)
                    .run {
                        if (!isVisibleOverlay && !lockMovement) {
                            pointerInput(
                                gridItemSettings,
                                eblanShortcutInfo,
                                icon,
                                onDragShortcutInfo,
                            ) {
                                detectTapGestures(
                                    onLongPress = {
                                        val intOffset = coordinatesHolder.positionInRootOrZero()
                                        val intSize = coordinatesHolder.sizeOrZero()

                                        scope.launch {
                                            handleOnLongPress(
                                                // Shortcut Information
                                                eblanShortcutInfo = eblanShortcutInfo,
                                                // Item Appearance and Settings
                                                icon = icon,
                                                gridItemSettings = gridItemSettings,
                                                // Graphics and Positioning
                                                imageBitmap = graphicsLayer.toImageBitmapOrNull(),
                                                intOffset = intOffset,
                                                intSize = intSize,
                                                // Drag Callback
                                                onDragShortcutInfo = onDragShortcutInfo,
                                            )
                                        }
                                    },
                                )
                            }
                        } else {
                            this
                        }
                    },
            )
        },
    )
}

@Composable
private fun PrivateShortcutInfoMenuItem(
    // Shortcut Info
    eblanShortcutInfo: EblanShortcutInfo,
    // Modifiers
    modifier: Modifier = Modifier,
    // Callbacks
    onTapShortcutInfo: (Long, String, String) -> Unit,
) {
    ListItem(
        modifier = modifier
            .clickable {
                onTapShortcutInfo(
                    eblanShortcutInfo.serialNumber,
                    eblanShortcutInfo.packageName,
                    eblanShortcutInfo.shortcutId,
                )
            },
        headlineContent = {
            Text(text = eblanShortcutInfo.shortLabel)
        },
        leadingContent = {
            AsyncImage(
                model = eblanShortcutInfo.icon,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
            )
        },
    )
}

private fun handleOnLongPress(
    // Shortcut Information
    eblanShortcutInfo: EblanShortcutInfo,
    // Item Appearance and Settings
    icon: String?,
    gridItemSettings: GridItemSettings,
    // Graphics and Positioning
    imageBitmap: ImageBitmap?,
    intOffset: IntOffset,
    intSize: IntSize,
    // Drag Callback
    onDragShortcutInfo: (
        gridItem: GridItem,
        imageBitmap: ImageBitmap?,
        intOffset: IntOffset,
        intSize: IntSize,
        sharedElementKey: SharedElementKey,
    ) -> Unit,
) {
    val id = Uuid.random().toHexString()

    val gridItem = getShortcutInfoGridItem(
        // Identification
        id = id,
        // Shortcut Data
        eblanShortcutInfo = eblanShortcutInfo,
        // Appearance
        icon = icon,
        // Settings
        gridItemSettings = gridItemSettings,
    )

    onDragShortcutInfo(
        gridItem,
        imageBitmap,
        intOffset,
        intSize,
        SharedElementKey(
            id = id,
            parent = SharedElementKey.Parent.Grid,
        ),
    )
}

private fun getShortcutInfoGridItem(
    // Identification
    id: String,
    // Shortcut Data
    eblanShortcutInfo: EblanShortcutInfo,
    // Appearance
    icon: String?,
    // Settings
    gridItemSettings: GridItemSettings,
): GridItem {
    val data = GridItemData.ShortcutInfo(
        shortcutId = eblanShortcutInfo.shortcutId,
        packageName = eblanShortcutInfo.packageName,
        serialNumber = eblanShortcutInfo.serialNumber,
        shortLabel = eblanShortcutInfo.shortLabel,
        longLabel = eblanShortcutInfo.longLabel,
        icon = eblanShortcutInfo.icon,
        isEnabled = eblanShortcutInfo.isEnabled,
        eblanApplicationInfoIcon = icon,
        customIcon = null,
        customShortLabel = null,
        index = -1,
        folderId = null,
    )

    val eblanAction = EblanAction(
        eblanActionType = EblanActionType.None,
        serialNumber = 0L,
        componentName = "",
    )

    return GridItem(
        id = id,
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
}
