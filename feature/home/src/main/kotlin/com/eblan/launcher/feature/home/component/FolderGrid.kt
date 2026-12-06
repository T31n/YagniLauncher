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
import com.eblan.launcher.domain.usecase.util.FOLDER_PREVIEW_COLUMNS
import com.eblan.launcher.domain.usecase.util.FOLDER_PREVIEW_ROWS
import kotlin.math.roundToInt

@Composable
internal fun <T> PreviewFolderGridLayout(
    // Data
    gridItems: List<T>?,
    // Layout
    modifier: Modifier = Modifier,
    previewColumns: Int = FOLDER_PREVIEW_COLUMNS,
    previewRows: Int = FOLDER_PREVIEW_ROWS,
    // Callbacks
    slotId: (T) -> String,
    content: @Composable BoxScope.(T) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            gridItems?.forEach { gridItem ->
                key(slotId(gridItem)) {
                    Box {
                        content(gridItem)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val previewCellSize = minOf(
            constraints.maxWidth,
            constraints.maxHeight,
        ) / maxOf(
            previewColumns,
            previewRows,
        )
        val itemConstraints = Constraints.fixed(
            width = previewCellSize,
            height = previewCellSize,
        )
        val placeables = measurables.map { measurable ->
            measurable.measure(itemConstraints)
        }

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            placeables.forEachIndexed { index, placeable ->
                val x = (index % previewColumns) * previewCellSize
                val y = (index / previewColumns) * previewCellSize
                placeable.placeRelative(x = x, y = y)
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
    width: Int,
    height: Int,
    // Animation and Modifier
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Callbacks
    slotId: (T) -> String,
    content: @Composable BoxScope.(T) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            gridItems?.forEachIndexed { index, gridItem ->
                key(slotId(gridItem)) {
                    FolderGridLayoutItem(
                        gridItem = gridItem,
                        column = index % columns,
                        row = index / columns,
                        animate = animate,
                        content = content,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val cellWidth = width / columns
        val cellHeight = height / rows
        val itemConstraints = Constraints.fixed(
            width = cellWidth.coerceAtLeast(0),
            height = cellHeight.coerceAtLeast(0),
        )
        val placeables = measurables.map { measurable ->
            val parentData = measurable.parentData as FolderGridItemParentData
            measurable.measure(itemConstraints) to parentData
        }

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            placeables.forEach { (placeable, parentData) ->
                val x = if (animate) {
                    (parentData.animState.column.value * cellWidth).roundToInt()
                } else {
                    parentData.column * cellWidth
                }
                val y = if (animate) {
                    (parentData.animState.row.value * cellHeight).roundToInt()
                } else {
                    parentData.row * cellHeight
                }
                placeable.placeRelativeWithLayer(x = x, y = y)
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
    // Appearance and Behavior
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Content
    content: @Composable (BoxScope.(T) -> Unit),
) {
    val animState = remember {
        FolderGridItemAnimState(
            column = column.toFloat(),
            row = row.toFloat(),
        )
    }

    val targetColumn = column.toFloat()
    val targetRow = row.toFloat()

    LaunchedEffect(targetColumn, animate) {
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

    LaunchedEffect(targetRow, animate) {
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
            animState = animState,
        ),
    ) {
        content(gridItem)
    }
}

private fun Modifier.folderGridItemParentData(
    column: Int,
    row: Int,
    animState: FolderGridItemAnimState,
): Modifier = then(
    FolderGridItemParentDataElement(
        column = column,
        row = row,
        animState = animState,
    ),
)

private data class FolderGridItemParentData(
    val column: Int,
    val row: Int,
    val animState: FolderGridItemAnimState,
)

private data class FolderGridItemParentDataElement(
    val column: Int,
    val row: Int,
    val animState: FolderGridItemAnimState,
) : ModifierNodeElement<FolderGridItemParentDataNode>() {
    override fun create() = FolderGridItemParentDataNode(
        parentData = FolderGridItemParentData(
            column = column,
            row = row,
            animState = animState,
        ),
    )

    override fun update(node: FolderGridItemParentDataNode) {
        node.parentData = FolderGridItemParentData(
            column = column,
            row = row,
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
