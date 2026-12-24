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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ParentDataModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.eblan.launcher.domain.model.application.AppDrawerGridItem
import com.eblan.launcher.domain.model.grid.GridItem
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.TextColor
import com.eblan.launcher.feature.home.util.getGridItemTextColor
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
internal fun GridLayout(
    // Grid Properties
    gridItems: List<GridItem>?,
    columns: Int,
    rows: Int,
    // Layout Options
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Content
    content: @Composable BoxScope.(GridItem) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            gridItems?.forEach { gridItem ->
                key(gridItem.id) {
                    GridLayoutItem(
                        gridItem = gridItem,
                        animate = animate,
                        content = content,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val cellWidth = constraints.maxWidth / columns
        val cellHeight = constraints.maxHeight / rows

        val placeables = measurables.map { measurable ->
            val parentData = measurable.parentData as GridItemParentData
            val width = if (animate) {
                (parentData.animState.columnSpan.value * cellWidth).roundToInt().coerceAtLeast(0)
            } else {
                parentData.columnSpan * cellWidth
            }
            val height = if (animate) {
                (parentData.animState.rowSpan.value * cellHeight).roundToInt().coerceAtLeast(0)
            } else {
                parentData.rowSpan * cellHeight
            }
            val placeable = measurable.measure(
                Constraints.fixed(
                    width = width,
                    height = height,
                ),
            )
            placeable to parentData
        }

        layout(width = constraints.maxWidth, height = constraints.maxHeight) {
            placeables.forEach { (placeable, parentData) ->
                val x = if (animate) {
                    (parentData.animState.startColumn.value * cellWidth).roundToInt()
                } else {
                    parentData.startColumn * cellWidth
                }
                val y = if (animate) {
                    (parentData.animState.startRow.value * cellHeight).roundToInt()
                } else {
                    parentData.startRow * cellHeight
                }
                placeable.placeRelative(x = x, y = y)
            }
        }
    }
}

@Composable
internal fun SparkleGridLayout(
    // Grid Structure
    columns: Int,
    rows: Int,
    // Grid Item Text Colors
    gridItemTextColor: TextColor,
    gridItemCustomTextColor: Int,
    // Drag and Style
    dragIntOffsetProvider: () -> IntOffset,
    textColor: TextColor,
    // Modifier
    modifier: Modifier = Modifier,
) {
    val layoutCoordinatesHolder = remember { LayoutCoordinatesHolder() }

    val currentTextColor = getGridItemTextColor(
        // Grid Item Text Colors
        gridItemTextColor = gridItemTextColor,
        gridItemCustomTextColor = gridItemCustomTextColor,
        // System Text Colors
        systemTextColor = textColor,
        systemCustomTextColor = gridItemCustomTextColor,
        // Background Color
        backgroundColor = BackgroundColor.System,
        customBackgroundColor = 0,
        // Default Color
        defaultColor = Color.Unspecified,
    )

    Box(
        modifier = modifier
            .captureLayoutCoordinates(layoutCoordinatesHolder)
            .drawWithCache {
                val cellWidth = size.width / columns
                val cellHeight = size.height / rows
                val fadeRadius = maxOf(cellWidth, cellHeight) * 2.5f
                val sparkleRadius = 8.dp.toPx()
                val sparkleInset = sparkleRadius * 0.2f
                // Control points near the center pull each side inward, giving the sparkle its concave arms.
                val sparklePath = Path().apply {
                    moveTo(0f, -sparkleRadius)
                    quadraticTo(sparkleInset, -sparkleInset, sparkleRadius, 0f)
                    quadraticTo(sparkleInset, sparkleInset, 0f, sparkleRadius)
                    quadraticTo(-sparkleInset, sparkleInset, -sparkleRadius, 0f)
                    quadraticTo(-sparkleInset, -sparkleInset, 0f, -sparkleRadius)
                    close()
                }

                onDrawBehind {
                    val gridPositionInRoot = layoutCoordinatesHolder.coordinates
                        ?.takeIf { it.isAttached }
                        ?.positionInRoot()
                        ?: Offset.Zero
                    val dragIntOffset = dragIntOffsetProvider()
                    val dragPositionX = dragIntOffset.x - gridPositionInRoot.x
                    val dragPositionY = dragIntOffset.y - gridPositionInRoot.y

                    for (row in 0..rows) {
                        val centerY = row * cellHeight
                        for (column in 0..columns) {
                            val centerX = column * cellWidth
                            val distance = hypot(
                                x = (centerX - dragPositionX).toDouble(),
                                y = (centerY - dragPositionY).toDouble(),
                            ).toFloat()
                            val alpha = (1f - distance / fadeRadius).coerceIn(0f, 1f) * 0.85f
                            if (alpha > 0f) {
                                translate(left = centerX, top = centerY) {
                                    drawPath(
                                        path = sparklePath,
                                        color = currentTextColor,
                                        alpha = alpha,
                                    )
                                }
                            }
                        }
                    }
                }
            },
    )
}

@Composable
internal fun HorizontalAppDrawerGridLayout(
    // Data
    appDrawerGridItems: List<AppDrawerGridItem>?,
    // Layout
    rows: Int,
    columns: Int,
    // Modifier
    modifier: Modifier = Modifier,
    // Content
    content: @Composable BoxScope.(AppDrawerGridItem) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            appDrawerGridItems?.forEach { appDrawerGridItem ->
                key(appDrawerGridItem.id) {
                    Box {
                        content(appDrawerGridItem)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val cellWidth = constraints.maxWidth / columns
        val cellHeight = constraints.maxHeight / rows
        val itemConstraints = Constraints.fixed(
            width = cellWidth,
            height = cellHeight,
        )
        val placeables = measurables.map { measurable ->
            measurable.measure(itemConstraints)
        }

        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                val row = index / columns
                val column = index % columns
                placeable.placeRelative(
                    x = column * cellWidth,
                    y = row * cellHeight,
                )
            }
        }
    }
}

@Composable
private fun GridLayoutItem(
    // Item and Dimensions
    gridItem: GridItem,
    // Behavior and Modifier
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Content
    content: @Composable (BoxScope.(GridItem) -> Unit),
) {
    val animState = remember {
        GridItemAnimState(
            startColumn = gridItem.startColumn.toFloat(),
            startRow = gridItem.startRow.toFloat(),
            columnSpan = gridItem.columnSpan.toFloat(),
            rowSpan = gridItem.rowSpan.toFloat(),
        )
    }

    val targetStartColumn = gridItem.startColumn.toFloat()
    val targetStartRow = gridItem.startRow.toFloat()
    val targetColumnSpan = gridItem.columnSpan.toFloat()
    val targetRowSpan = gridItem.rowSpan.toFloat()

    LaunchedEffect(targetStartColumn, animate) {
        if (animState.startColumn.value != targetStartColumn || animState.startColumn.isRunning) {
            if (animate) {
                animState.startColumn.animateTo(
                    targetValue = targetStartColumn,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.startColumn.snapTo(targetStartColumn)
            }
        }
    }

    LaunchedEffect(targetStartRow, animate) {
        if (animState.startRow.value != targetStartRow || animState.startRow.isRunning) {
            if (animate) {
                animState.startRow.animateTo(
                    targetValue = targetStartRow,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.startRow.snapTo(targetStartRow)
            }
        }
    }

    LaunchedEffect(targetColumnSpan, animate) {
        if (animState.columnSpan.value != targetColumnSpan || animState.columnSpan.isRunning) {
            if (animate) {
                animState.columnSpan.animateTo(
                    targetValue = targetColumnSpan,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.columnSpan.snapTo(targetColumnSpan)
            }
        }
    }

    LaunchedEffect(targetRowSpan, animate) {
        if (animState.rowSpan.value != targetRowSpan || animState.rowSpan.isRunning) {
            if (animate) {
                animState.rowSpan.animateTo(
                    targetValue = targetRowSpan,
                    animationSpec = spring(visibilityThreshold = 0.01f),
                )
            } else {
                animState.rowSpan.snapTo(targetRowSpan)
            }
        }
    }

    Box(
        modifier = modifier.gridItemParentData(
            startColumn = gridItem.startColumn,
            startRow = gridItem.startRow,
            columnSpan = gridItem.columnSpan,
            rowSpan = gridItem.rowSpan,
            animState = animState,
        ),
        content = {
            content(gridItem)
        },
    )
}

private fun Modifier.gridItemParentData(
    startColumn: Int,
    startRow: Int,
    columnSpan: Int,
    rowSpan: Int,
    animState: GridItemAnimState,
): Modifier = then(
    GridItemParentDataElement(
        startColumn = startColumn,
        startRow = startRow,
        columnSpan = columnSpan,
        rowSpan = rowSpan,
        animState = animState,
    ),
)

private class GridItemAnimState(
    startColumn: Float,
    startRow: Float,
    columnSpan: Float,
    rowSpan: Float,
) {
    val startColumn = Animatable(startColumn)
    val startRow = Animatable(startRow)
    val columnSpan = Animatable(columnSpan)
    val rowSpan = Animatable(rowSpan)
}

private data class GridItemParentData(
    val startColumn: Int,
    val startRow: Int,
    val columnSpan: Int,
    val rowSpan: Int,
    val animState: GridItemAnimState,
)

private data class GridItemParentDataElement(
    val startColumn: Int,
    val startRow: Int,
    val columnSpan: Int,
    val rowSpan: Int,
    val animState: GridItemAnimState,
) : ModifierNodeElement<GridItemParentDataNode>() {
    override fun create() = GridItemParentDataNode(
        parentData = GridItemParentData(
            startColumn = startColumn,
            startRow = startRow,
            columnSpan = columnSpan,
            rowSpan = rowSpan,
            animState = animState,
        ),
    )

    override fun update(node: GridItemParentDataNode) {
        node.parentData = GridItemParentData(
            startColumn = startColumn,
            startRow = startRow,
            columnSpan = columnSpan,
            rowSpan = rowSpan,
            animState = animState,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "gridItemParentData"
    }
}

private class GridItemParentDataNode(
    var parentData: GridItemParentData,
) : Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): Any = this@GridItemParentDataNode.parentData
}
