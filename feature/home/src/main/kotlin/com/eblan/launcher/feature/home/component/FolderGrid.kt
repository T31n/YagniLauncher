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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import com.eblan.launcher.domain.usecase.util.FOLDER_PREVIEW_COLUMNS
import com.eblan.launcher.domain.usecase.util.FOLDER_PREVIEW_ROWS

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
    SubcomposeLayout(modifier = modifier.clipToBounds()) { constraints ->
        val previewCellSize = minOf(
            constraints.maxWidth,
            constraints.maxHeight,
        ) / maxOf(
            previewColumns,
            previewRows,
        )

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            gridItems?.forEachIndexed { index, gridItem ->
                subcompose(slotId(gridItem)) {
                    val x = (index % previewColumns) * previewCellSize
                    val y = (index / previewColumns) * previewCellSize

                    Box(
                        modifier = Modifier.folderGridItem(
                            x = x,
                            y = y,
                            width = previewCellSize,
                            height = previewCellSize,
                        ),
                    ) {
                        content(gridItem)
                    }
                }.forEach { measurable ->
                    val parentData = measurable.parentData as FolderGridItemParentData

                    measurable.measure(
                        Constraints.fixed(
                            width = parentData.width,
                            height = parentData.height,
                        ),
                    ).placeRelative(
                        x = parentData.x,
                        y = parentData.y,
                    )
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
    width: Int,
    height: Int,
    // Animation and Modifier
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Callbacks
    slotId: (T) -> String,
    content: @Composable BoxScope.(T) -> Unit,
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val cellWidth = width / columns
        val cellHeight = height / rows

        layout(
            width = constraints.maxWidth,
            height = constraints.maxHeight,
        ) {
            gridItems?.forEachIndexed { index, gridItem ->
                subcompose(slotId(gridItem)) {
                    FolderGridLayoutContent(
                        // Item Data
                        gridItem = gridItem,
                        index = index,
                        // Dimensions
                        columns = columns,
                        cellWidth = cellWidth,
                        cellHeight = cellHeight,
                        // Appearance and Behavior
                        animate = animate,
                        // Content
                        content = content,
                    )
                }.forEach { measurable ->
                    val parentData = measurable.parentData as FolderGridItemParentData

                    measurable.measure(
                        Constraints.fixed(
                            width = parentData.width,
                            height = parentData.height,
                        ),
                    ).placeRelativeWithLayer(
                        x = parentData.x,
                        y = parentData.y,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> FolderGridLayoutContent(
    // Item Data
    gridItem: T,
    index: Int,
    // Dimensions
    columns: Int,
    cellWidth: Int,
    cellHeight: Int,
    // Appearance and Behavior
    animate: Boolean,
    modifier: Modifier = Modifier,
    // Content
    content: @Composable (BoxScope.(T) -> Unit),
) {
    val x = (index % columns) * cellWidth
    val y = (index / columns) * cellHeight

    val animatedX = animateGridIntAsState(targetValue = x, animate = animate)
    val animatedY = animateGridIntAsState(targetValue = y, animate = animate)

    Box(
        modifier = modifier.folderGridItem(
            x = animatedX,
            y = animatedY,
            width = cellWidth,
            height = cellHeight,
        ),
    ) {
        content(gridItem)
    }
}

private fun Modifier.folderGridItem(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
) = then(
    object : ParentDataModifier {
        override fun Density.modifyParentData(parentData: Any?) = FolderGridItemParentData(
            x = x,
            y = y,
            width = width,
            height = height,
        )
    },
)

private data class FolderGridItemParentData(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)
