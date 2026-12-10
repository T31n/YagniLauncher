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
package com.eblan.launcher.feature.home.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ParentDataModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.feature.home.util.FolderPreviewSlot
import com.eblan.launcher.feature.home.util.calculateFolderPreviewSlot
import com.eblan.launcher.feature.home.util.isVisibleInClosedFolderPreview
import kotlin.math.roundToInt

@Composable
internal fun <T> PreviewFolderGridLayout(
    // Data
    gridItems: List<T>?,
    columns: Int,
    rows: Int,
    // Preview Style
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    slotId: (T) -> String,
    content: @Composable BoxScope.(T) -> Unit,
) {
    val itemCount = gridItems?.size ?: 0
    val visibleItems = remember(
        gridItems,
        columns,
        folderPreviewStyle,
        folderPreviewColumns,
        folderPreviewRows,
        folderPreviewItemCount,
    ) {
        gridItems?.mapIndexedNotNull { index, item ->
            if (isVisibleInClosedFolderPreview(
                    folderPreviewStyle = folderPreviewStyle,
                    folderPreviewColumns = folderPreviewColumns,
                    folderPreviewRows = folderPreviewRows,
                    folderPreviewItemCount = folderPreviewItemCount,
                    columns = columns,
                    index = index,
                )
            ) {
                index to item
            } else {
                null
            }
        }.orEmpty()
    }

    Layout(
        modifier = modifier,
        content = {
            visibleItems.forEach { (index, gridItem) ->
                key(slotId(gridItem)) {
                    Box(modifier = Modifier.previewFolderItemIndex(index)) {
                        content(gridItem)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val placedSlots = measurables.map { measurable ->
            val originalIndex = measurable.parentData as Int

            val slot = calculateFolderPreviewSlot(
                folderPreviewStyle = folderPreviewStyle,
                folderPreviewColumns = folderPreviewColumns,
                folderPreviewRows = folderPreviewRows,
                folderPreviewItemCount = folderPreviewItemCount,
                columns = columns,
                rows = rows,
                itemCount = itemCount,
                index = originalIndex,
                containerWidth = constraints.maxWidth.toFloat(),
                containerHeight = constraints.maxHeight.toFloat(),
            )

            val placeable = measurable.measure(
                Constraints.fixed(
                    width = slot.width.roundToInt().coerceAtLeast(0),
                    height = slot.height.roundToInt().coerceAtLeast(0),
                ),
            )
            placeable to slot
        }

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            placedSlots.forEach { (placeable, slot) ->
                placeable.placeRelativeWithLayer(
                    x = slot.x.roundToInt(),
                    y = slot.y.roundToInt(),
                    zIndex = slot.zIndex,
                ) {
                    alpha = slot.alpha
                    rotationZ = slot.rotationZ
                }
            }
        }
    }
}

@Composable
internal fun <T> FolderGridLayout(
    // Grid Configuration
    gridItems: List<T>?,
    columns: Int,
    rows: Int,
    startWidth: Float,
    startHeight: Float,
    endWidth: Int,
    endHeight: Int,
    // Preview Style and Transition
    progress: Float,
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    // Animation and Modifier
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Callbacks
    slotId: (T) -> String,
    content: @Composable BoxScope.(item: T, startSlotSizePx: Float) -> Unit,
) {
    val itemCount = gridItems?.size ?: 0

    Layout(
        modifier = modifier,
        content = {
            if (columns > 0 && rows > 0) {
                gridItems?.forEachIndexed { index, gridItem ->
                    key(slotId(gridItem)) {
                        val startSlot = calculateFolderPreviewSlot(
                            folderPreviewStyle = folderPreviewStyle,
                            folderPreviewColumns = folderPreviewColumns,
                            folderPreviewRows = folderPreviewRows,
                            folderPreviewItemCount = folderPreviewItemCount,
                            columns = columns,
                            rows = rows,
                            itemCount = itemCount,
                            index = index,
                            containerWidth = startWidth,
                            containerHeight = startHeight,
                        )

                        FolderGridLayoutItem(
                            gridItem = gridItem,
                            column = index % columns,
                            row = index / columns,
                            startSlot = startSlot,
                            animate = animate,
                            content = content,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val endCellWidth = endWidth / columns
        val endCellHeight = endHeight / rows
        val isTransitioning = progress < 1f

        val placeables = measurables.map { measurable ->
            val parentData = measurable.parentData as FolderGridItemParentData
            val itemConstraints = if (isTransitioning) {
                val width = lerp(
                    parentData.startSlot.width,
                    endCellWidth.toFloat(),
                    progress,
                ).roundToInt().coerceAtLeast(0)
                val height = lerp(
                    parentData.startSlot.height,
                    endCellHeight.toFloat(),
                    progress,
                ).roundToInt().coerceAtLeast(0)

                Constraints.fixed(width = width, height = height)
            } else {
                Constraints.fixed(
                    width = endCellWidth.coerceAtLeast(0),
                    height = endCellHeight.coerceAtLeast(0),
                )
            }

            measurable.measure(itemConstraints) to parentData
        }

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            placeables.forEach { (placeable, parentData) ->
                if (isTransitioning) {
                    val startSlot = parentData.startSlot

                    val x = lerp(
                        startSlot.x,
                        (parentData.column * endCellWidth).toFloat(),
                        progress,
                    ).roundToInt()

                    val y = lerp(
                        startSlot.y,
                        (parentData.row * endCellHeight).toFloat(),
                        progress,
                    ).roundToInt()

                    placeable.placeRelativeWithLayer(
                        x = x,
                        y = y,
                        zIndex = startSlot.zIndex,
                    ) {
                        alpha = lerp(startSlot.alpha, 1f, progress)
                        rotationZ = lerp(startSlot.rotationZ, 0f, progress)
                    }
                } else {
                    val x = if (animate) {
                        (parentData.animState.column.value * endCellWidth).roundToInt()
                    } else {
                        parentData.column * endCellWidth
                    }
                    val y = if (animate) {
                        (parentData.animState.row.value * endCellHeight).roundToInt()
                    } else {
                        parentData.row * endCellHeight
                    }

                    placeable.placeRelativeWithLayer(x = x, y = y)
                }
            }
        }
    }
}

private class FolderGridItemAnimState(
    column: Float,
    row: Float,
) {
    val column = Animatable(column)
    val row = Animatable(row)
}

@Composable
private fun <T> FolderGridLayoutItem(
    // Item Data
    gridItem: T,
    column: Int,
    row: Int,
    startSlot: FolderPreviewSlot,
    // Appearance and Behavior
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Content
    content: @Composable (BoxScope.(item: T, startSlotSizePx: Float) -> Unit),
) {
    val animState = remember {
        FolderGridItemAnimState(
            column = column.toFloat(),
            row = row.toFloat(),
        )
    }

    val targetColumn = column.toFloat()
    val targetRow = row.toFloat()

    LaunchedEffect(
        key1 = targetColumn,
        key2 = animate,
    ) {
        if (animState.column.value != targetColumn || animState.column.isRunning) {
            if (animate) {
                animState.column.animateTo(
                    targetValue = targetColumn,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.column.snapTo(targetColumn)
            }
        }
    }

    LaunchedEffect(
        key1 = targetRow,
        key2 = animate,
    ) {
        if (animState.row.value != targetRow || animState.row.isRunning) {
            if (animate) {
                animState.row.animateTo(
                    targetValue = targetRow,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.row.snapTo(targetRow)
            }
        }
    }

    Box(
        modifier = modifier.folderGridItemParentData(
            column = column,
            row = row,
            startSlot = startSlot,
            animState = animState,
        ),
    ) {
        content(
            gridItem,
            minOf(
                startSlot.width,
                startSlot.height,
            ),
        )
    }
}

private fun Modifier.previewFolderItemIndex(index: Int): Modifier = then(
    PreviewFolderItemIndexElement(index = index),
)

private data class PreviewFolderItemIndexElement(
    val index: Int,
) : ModifierNodeElement<PreviewFolderItemIndexNode>() {
    override fun create() = PreviewFolderItemIndexNode(index = index)

    override fun update(node: PreviewFolderItemIndexNode) {
        node.index = index
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "previewFolderItemIndex"
    }
}

private class PreviewFolderItemIndexNode(
    var index: Int,
) : Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): Any = index
}

private fun Modifier.folderGridItemParentData(
    column: Int,
    row: Int,
    startSlot: FolderPreviewSlot,
    animState: FolderGridItemAnimState,
): Modifier = then(
    FolderGridItemParentDataElement(
        column = column,
        row = row,
        startSlot = startSlot,
        animState = animState,
    ),
)

private data class FolderGridItemParentData(
    val column: Int,
    val row: Int,
    val startSlot: FolderPreviewSlot,
    val animState: FolderGridItemAnimState,
)

private data class FolderGridItemParentDataElement(
    val column: Int,
    val row: Int,
    val startSlot: FolderPreviewSlot,
    val animState: FolderGridItemAnimState,
) : ModifierNodeElement<FolderGridItemParentDataNode>() {
    override fun create() = FolderGridItemParentDataNode(
        parentData = FolderGridItemParentData(
            column = column,
            row = row,
            startSlot = startSlot,
            animState = animState,
        ),
    )

    override fun update(node: FolderGridItemParentDataNode) {
        node.parentData = FolderGridItemParentData(
            column = column,
            row = row,
            startSlot = startSlot,
            animState = animState,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "folderGridItemParentData"
    }
}

private class FolderGridItemParentDataNode(
    var parentData: FolderGridItemParentData,
) : Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): Any = this@FolderGridItemParentDataNode.parentData
}
