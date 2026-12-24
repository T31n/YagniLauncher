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
package com.eblan.launcher.feature.home.util

import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle

internal data class FolderPreviewSlot(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val alpha: Float,
    val rotationZ: Float,
    val zIndex: Float,
    val visibleInClosedPreview: Boolean,
)

internal fun isVisibleInClosedFolderPreview(
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    columns: Int,
    index: Int,
): Boolean = columns > 0 && when (folderPreviewStyle) {
    FolderPreviewStyle.Grid -> {
        val previewCols = folderPreviewColumns.coerceAtLeast(1)
        val previewRows = folderPreviewRows.coerceAtLeast(1)
        val column = index % columns
        val row = index / columns
        column < previewCols && row < previewRows
    }

    FolderPreviewStyle.FullGrid -> true

    FolderPreviewStyle.SingleIcon -> index == 0

    FolderPreviewStyle.Stack,
    FolderPreviewStyle.Fan,
    -> index < folderPreviewItemCount.coerceAtLeast(1)
}

internal fun calculateFolderPreviewSlot(
    folderPreviewStyle: FolderPreviewStyle,
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    folderPreviewItemCount: Int,
    columns: Int,
    rows: Int,
    itemCount: Int,
    index: Int,
    containerWidth: Float,
    containerHeight: Float,
): FolderPreviewSlot {
    val safeWidth = containerWidth.coerceAtLeast(0f)
    val safeHeight = containerHeight.coerceAtLeast(0f)
    val safeCols = columns.coerceAtLeast(1)
    val safeRows = rows.coerceAtLeast(1)
    val column = index % safeCols
    val row = index / safeCols

    return when (folderPreviewStyle) {
        FolderPreviewStyle.Grid -> {
            val previewCols = folderPreviewColumns.coerceAtLeast(1)
            val previewRows = folderPreviewRows.coerceAtLeast(1)
            val cellSize = minOf(safeWidth / previewCols, safeHeight / previewRows)
            val offsetX = (safeWidth - previewCols * cellSize) / 2f
            val offsetY = (safeHeight - previewRows * cellSize) / 2f
            val isVisible = column < previewCols && row < previewRows

            FolderPreviewSlot(
                x = offsetX + column * cellSize,
                y = offsetY + row * cellSize,
                width = cellSize,
                height = cellSize,
                alpha = if (isVisible) 1f else 0f,
                rotationZ = 0f,
                zIndex = 0f,
                visibleInClosedPreview = isVisible,
            )
        }

        FolderPreviewStyle.FullGrid -> {
            val cellSize = minOf(safeWidth / safeCols, safeHeight / safeRows)
            val offsetX = (safeWidth - safeCols * cellSize) / 2f
            val offsetY = (safeHeight - safeRows * cellSize) / 2f

            FolderPreviewSlot(
                x = offsetX + column * cellSize,
                y = offsetY + row * cellSize,
                width = cellSize,
                height = cellSize,
                alpha = 1f,
                rotationZ = 0f,
                zIndex = 0f,
                visibleInClosedPreview = true,
            )
        }

        FolderPreviewStyle.SingleIcon -> {
            val size = minOf(safeWidth, safeHeight)
            val offsetX = (safeWidth - size) / 2f
            val offsetY = (safeHeight - size) / 2f
            val isFirst = index == 0

            FolderPreviewSlot(
                x = offsetX,
                y = offsetY,
                width = size,
                height = size,
                alpha = if (isFirst) 1f else 0f,
                rotationZ = 0f,
                zIndex = if (isFirst) 1f else 0f,
                visibleInClosedPreview = isFirst,
            )
        }

        FolderPreviewStyle.Stack -> {
            val visibleCount = minOf(itemCount.coerceAtLeast(1), folderPreviewItemCount.coerceAtLeast(1))
            val minDim = minOf(safeWidth, safeHeight)

            if (visibleCount <= 1) {
                val offsetX = (safeWidth - minDim) / 2f
                val offsetY = (safeHeight - minDim) / 2f
                val isFirst = index == 0

                FolderPreviewSlot(
                    x = offsetX,
                    y = offsetY,
                    width = minDim,
                    height = minDim,
                    alpha = if (isFirst) 1f else 0f,
                    rotationZ = 0f,
                    zIndex = if (isFirst) 1f else 0f,
                    visibleInClosedPreview = isFirst,
                )
            } else {
                val iconFraction = (0.72f - (visibleCount - 2) * 0.05f).coerceIn(0.45f, 0.72f)
                val itemSize = minDim * iconFraction
                val maxShiftX = (safeWidth - itemSize).coerceAtLeast(0f)
                val maxShiftY = (safeHeight - itemSize).coerceAtLeast(0f)

                if (index < visibleCount) {
                    val step = index.toFloat() / (visibleCount - 1)
                    FolderPreviewSlot(
                        x = maxShiftX * step,
                        y = maxShiftY * step,
                        width = itemSize,
                        height = itemSize,
                        alpha = 1f - step * 0.15f,
                        rotationZ = 0f,
                        zIndex = (visibleCount - index).toFloat(),
                        visibleInClosedPreview = true,
                    )
                } else {
                    FolderPreviewSlot(
                        x = maxShiftX,
                        y = maxShiftY,
                        width = itemSize,
                        height = itemSize,
                        alpha = 0f,
                        rotationZ = 0f,
                        zIndex = 0f,
                        visibleInClosedPreview = false,
                    )
                }
            }
        }

        FolderPreviewStyle.Fan -> {
            val visibleCount = minOf(itemCount.coerceAtLeast(1), folderPreviewItemCount.coerceAtLeast(1))
            val minDim = minOf(safeWidth, safeHeight)

            if (visibleCount <= 1) {
                val offsetX = (safeWidth - minDim) / 2f
                val offsetY = (safeHeight - minDim) / 2f
                val isFirst = index == 0

                FolderPreviewSlot(
                    x = offsetX,
                    y = offsetY,
                    width = minDim,
                    height = minDim,
                    alpha = if (isFirst) 1f else 0f,
                    rotationZ = 0f,
                    zIndex = if (isFirst) 1f else 0f,
                    visibleInClosedPreview = isFirst,
                )
            } else {
                val iconFraction = (0.68f - (visibleCount - 2) * 0.04f).coerceIn(0.44f, 0.68f)
                val itemSize = minDim * iconFraction
                val centerX = (safeWidth - itemSize) / 2f
                val centerY = (safeHeight - itemSize) / 2f

                if (index < visibleCount) {
                    val t = (index.toFloat() / (visibleCount - 1)) * 2f - 1f
                    val horizontalSpread = (safeWidth - itemSize) * 0.45f
                    val verticalArc = (safeHeight - itemSize) * 0.25f

                    FolderPreviewSlot(
                        x = centerX + t * horizontalSpread,
                        y = centerY + (t * t) * verticalArc,
                        width = itemSize,
                        height = itemSize,
                        alpha = 1f,
                        rotationZ = t * 14f,
                        zIndex = (index + 1).toFloat(),
                        visibleInClosedPreview = true,
                    )
                } else {
                    FolderPreviewSlot(
                        x = centerX,
                        y = centerY,
                        width = itemSize,
                        height = itemSize,
                        alpha = 0f,
                        rotationZ = 0f,
                        zIndex = 0f,
                        visibleInClosedPreview = false,
                    )
                }
            }
        }
    }
}
