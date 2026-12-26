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
package com.eblan.launcher.feature.settings.folder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.domain.model.userdata.FolderPreviewStyle
import com.eblan.launcher.domain.model.userdata.FolderSettings
import com.eblan.launcher.feature.settings.folder.model.FolderSettingsUiState
import com.eblan.launcher.ui.dialog.ColorPickerDialog
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsSliderItem
import com.eblan.launcher.ui.settings.getTitle
import com.eblan.launcher.common.R as commonR

@Composable
internal fun FolderSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: FolderSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val folderSettingsUiState by viewModel.folderSettingsUiState.collectAsStateWithLifecycle()

    FolderSettingsScreen(
        modifier = modifier,
        folderSettingsUiState = folderSettingsUiState,
        onNavigateUp = onNavigateUp,
        onUpdateFolderSettings = viewModel::updateFolderSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderSettingsScreen(
    modifier: Modifier = Modifier,
    folderSettingsUiState: FolderSettingsUiState,
    onNavigateUp: () -> Unit,
    onUpdateFolderSettings: (FolderSettings) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.folder))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = EblanLauncherIcons.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (folderSettingsUiState is FolderSettingsUiState.Success) {
                Success(
                    folderSettings = folderSettingsUiState.folderSettings,
                    onUpdateFolderSettings = onUpdateFolderSettings,
                )
            }
        }
    }
}

@Composable
private fun Success(
    modifier: Modifier = Modifier,
    folderSettings: FolderSettings,
    onUpdateFolderSettings: (FolderSettings) -> Unit,
) {
    var showFolderCellDimensionDialog by remember { mutableStateOf(false) }

    var showFolderMaxGridDialog by remember { mutableStateOf(false) }

    var showFolderPreviewStyleDialog by remember { mutableStateOf(false) }

    var showFolderPreviewGridDialog by remember { mutableStateOf(false) }

    var showFolderBackgroundColorPickerDialog by remember { mutableStateOf(false) }

    var showFolderBorderColorDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsColumnItem(
            // Content
            title = stringResource(R.string.folder_cell_dimension),
            subtitle = "${folderSettings.folderCellWidth}x${folderSettings.folderCellHeight}",
            // Layout
            shape = EblanShapes.first,
            // Actions
            onClick = {
                showFolderCellDimensionDialog = true
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.folder_max_grid),
            subtitle = "${folderSettings.maxFolderColumns}x${folderSettings.maxFolderRows}",
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showFolderMaxGridDialog = true
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.folder_preview_style),
            subtitle = folderSettings.folderPreviewStyle.getTitle(),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showFolderPreviewStyleDialog = true
            },
        )

        when (folderSettings.folderPreviewStyle) {
            FolderPreviewStyle.Grid -> {
                SettingsColumnItem(
                    // Content
                    title = stringResource(R.string.folder_preview_grid),
                    subtitle = "${folderSettings.folderPreviewColumns}x${folderSettings.folderPreviewRows}",
                    // Layout
                    shape = EblanShapes.middle,
                    // Actions
                    onClick = {
                        showFolderPreviewGridDialog = true
                    },
                )
            }

            FolderPreviewStyle.Stack,
            FolderPreviewStyle.Fan,
            -> {
                SettingsSliderItem(
                    // Content
                    title = stringResource(R.string.folder_preview_item_count),
                    value = folderSettings.folderPreviewItemCount,
                    valueRange = 2..6,
                    // Layout
                    shape = EblanShapes.middle,
                    // Actions
                    onValueChange = { currentFolderPreviewItemCount ->
                        onUpdateFolderSettings(
                            folderSettings.copy(
                                folderPreviewItemCount = currentFolderPreviewItemCount,
                            ),
                        )
                    },
                )
            }

            FolderPreviewStyle.FullGrid,
            FolderPreviewStyle.SingleIcon,
            -> Unit
        }

        SettingsSliderItem(
            // Content
            title = stringResource(R.string.folder_corner_radius),
            value = folderSettings.folderCornerRadius,
            valueRange = 0..50,
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onValueChange = { currentFolderCornerRadius ->
                onUpdateFolderSettings(
                    folderSettings.copy(folderCornerRadius = currentFolderCornerRadius),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.folder_background_color),
            options = BackgroundColor.entries,
            selected = folderSettings.folderBackgroundColor,
            label = { currentFolderBackgroundColor ->
                currentFolderBackgroundColor.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentFolderBackgroundColor ->
                if (currentFolderBackgroundColor == BackgroundColor.Custom) {
                    showFolderBackgroundColorPickerDialog = true
                } else {
                    onUpdateFolderSettings(
                        folderSettings.copy(folderBackgroundColor = currentFolderBackgroundColor),
                    )
                }
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.folder_border_color),
            options = BackgroundColor.entries,
            selected = folderSettings.folderBorderColor,
            label = { currentFolderBorderColor ->
                currentFolderBorderColor.getTitle()
            },
            // Layout
            shape = if (folderSettings.folderBorderColor == BackgroundColor.System) {
                EblanShapes.last
            } else {
                EblanShapes.middle
            },
            // Actions
            onSelectedChange = { currentFolderBorderColor ->
                if (currentFolderBorderColor == BackgroundColor.Custom) {
                    showFolderBorderColorDialog = true
                } else {
                    onUpdateFolderSettings(
                        folderSettings.copy(folderBorderColor = currentFolderBorderColor),
                    )
                }
            },
        )

        if (folderSettings.folderBorderColor == BackgroundColor.Custom) {
            SettingsSliderItem(
                // Content
                title = stringResource(R.string.folder_border_width),
                value = folderSettings.borderWidth,
                valueRange = 0..16,
                // Layout
                shape = EblanShapes.last,
                // Actions
                onValueChange = { currentBorderWidth ->
                    onUpdateFolderSettings(
                        folderSettings.copy(borderWidth = currentBorderWidth),
                    )
                },
            )
        }
    }

    if (showFolderCellDimensionDialog) {
        EditFolderCellDimensionDialog(
            // Dimensions
            folderCellWidth = folderSettings.folderCellWidth,
            folderCellHeight = folderSettings.folderCellHeight,
            // Callbacks
            onDismissRequest = {
                showFolderCellDimensionDialog = false
            },
            onUpdateFolderCellDimension = { folderCellWidth, folderCellHeight ->
                onUpdateFolderSettings(
                    folderSettings.copy(
                        folderCellWidth = folderCellWidth,
                        folderCellHeight = folderCellHeight,
                    ),
                )
            },
        )
    }

    if (showFolderMaxGridDialog) {
        EditFolderMaxGridDialog(
            // Grid Dimensions
            maxFolderColumns = folderSettings.maxFolderColumns,
            maxFolderRows = folderSettings.maxFolderRows,
            // Actions
            onDismissRequest = {
                showFolderMaxGridDialog = false
            },
            onUpdateFolderMaxGrid = { maxFolderColumns, maxFolderRows ->
                onUpdateFolderSettings(
                    folderSettings.copy(
                        maxFolderColumns = maxFolderColumns,
                        maxFolderRows = maxFolderRows,
                    ),
                )
            },
        )
    }

    if (showFolderBackgroundColorPickerDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(commonR.string.background_color),
            // State
            customColor = folderSettings.customFolderBackgroundColor,
            showAlphaSlider = true,
            // Actions
            onDismissRequest = {
                showFolderBackgroundColorPickerDialog = false
            },
            onSelectColor = { currentCustomFolderBackgroundColor ->
                onUpdateFolderSettings(
                    folderSettings.copy(
                        folderBackgroundColor = BackgroundColor.Custom,
                        customFolderBackgroundColor = currentCustomFolderBackgroundColor,
                    ),
                )
            },
        )
    }

    if (showFolderPreviewStyleDialog) {
        SelectFolderPreviewStyleDialog(
            selectedFolderPreviewStyle = folderSettings.folderPreviewStyle,
            onDismissRequest = {
                showFolderPreviewStyleDialog = false
            },
            onUpdateFolderPreviewStyle = { currentFolderPreviewStyle ->
                onUpdateFolderSettings(
                    folderSettings.copy(folderPreviewStyle = currentFolderPreviewStyle),
                )
            },
        )
    }

    if (showFolderPreviewGridDialog) {
        EditFolderPreviewGridDialog(
            // Grid Dimensions
            folderPreviewColumns = folderSettings.folderPreviewColumns,
            folderPreviewRows = folderSettings.folderPreviewRows,
            // Actions
            onDismissRequest = {
                showFolderPreviewGridDialog = false
            },
            onUpdateFolderPreviewGrid = { folderPreviewColumns, folderPreviewRows ->
                onUpdateFolderSettings(
                    folderSettings.copy(
                        folderPreviewColumns = folderPreviewColumns,
                        folderPreviewRows = folderPreviewRows,
                    ),
                )
            },
        )
    }

    if (showFolderBorderColorDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(R.string.folder_border_color),
            // State
            customColor = folderSettings.customFolderBorderColor,
            showAlphaSlider = true,
            // Callbacks
            onDismissRequest = {
                showFolderBorderColorDialog = false
            },
            onSelectColor = { currentCustomFolderBorderColor ->
                onUpdateFolderSettings(
                    folderSettings.copy(
                        folderBorderColor = BackgroundColor.Custom,
                        customFolderBorderColor = currentCustomFolderBorderColor,
                    ),
                )
            },
        )
    }
}

@Composable
private fun FolderPreviewStyle.getTitle(): String = when (this) {
    FolderPreviewStyle.Grid -> stringResource(R.string.folder_preview_style_grid)
    FolderPreviewStyle.FullGrid -> stringResource(R.string.folder_preview_style_full_grid)
    FolderPreviewStyle.SingleIcon -> stringResource(R.string.folder_preview_style_single_icon)
    FolderPreviewStyle.Stack -> stringResource(R.string.folder_preview_style_stack)
    FolderPreviewStyle.Fan -> stringResource(R.string.folder_preview_style_fan)
}

@Composable
private fun SelectFolderPreviewStyleDialog(
    selectedFolderPreviewStyle: FolderPreviewStyle,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateFolderPreviewStyle: (FolderPreviewStyle) -> Unit,
) {
    var pendingFolderPreviewStyle by remember { mutableStateOf(selectedFolderPreviewStyle) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.folder_preview_style),
            style = MaterialTheme.typography.titleLarge,
        )

        FolderPreviewStylePreview(
            folderPreviewStyle = pendingFolderPreviewStyle,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(FolderPreviewStyle.entries) { currentFolderPreviewStyle ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = currentFolderPreviewStyle == pendingFolderPreviewStyle,
                            onClick = { pendingFolderPreviewStyle = currentFolderPreviewStyle },
                            role = Role.RadioButton,
                        )
                        .padding(
                            horizontal = EblanSpacing.large,
                            vertical = EblanSpacing.small,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentFolderPreviewStyle == pendingFolderPreviewStyle,
                        onClick = null,
                    )

                    Text(
                        text = currentFolderPreviewStyle.getTitle(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = EblanSpacing.large),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFolderPreviewStyle(pendingFolderPreviewStyle)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun FolderPreviewStylePreview(
    folderPreviewStyle: FolderPreviewStyle,
    modifier: Modifier = Modifier,
) {
    val folderBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val previewItemColor = MaterialTheme.colorScheme.primary
    val previewItemBorderColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier.size(120.dp),
    ) {
        drawRoundRect(
            color = folderBackgroundColor,
            cornerRadius = CornerRadius(size.minDimension * 0.12f),
        )

        val previewInnerSide = size.minDimension * 0.76f
        val previewInnerOrigin = (size.minDimension - previewInnerSide) / 2f

        fun drawPreviewItem(
            centerX: Float,
            centerY: Float,
            side: Float,
            rotationDegrees: Float = 0f,
            alpha: Float = 1f,
        ) {
            rotate(degrees = rotationDegrees, pivot = Offset(centerX, centerY)) {
                drawRoundRect(
                    color = previewItemColor,
                    topLeft = Offset(centerX - side / 2f, centerY - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.2f),
                    alpha = alpha,
                )
                drawRoundRect(
                    color = previewItemBorderColor,
                    topLeft = Offset(centerX - side / 2f, centerY - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.2f),
                    style = Stroke(width = 1.dp.toPx()),
                    alpha = alpha,
                )
            }
        }

        fun positionInInner(fraction: Float): Float = previewInnerOrigin + previewInnerSide * fraction

        when (folderPreviewStyle) {
            FolderPreviewStyle.Grid -> {
                val gridSide = previewInnerSide * 0.4f
                for (row in 0..1) {
                    for (column in 0..1) {
                        drawPreviewItem(
                            centerX = positionInInner(0.25f + column * 0.5f),
                            centerY = positionInInner(0.25f + row * 0.5f),
                            side = gridSide,
                        )
                    }
                }
            }

            FolderPreviewStyle.FullGrid -> {
                val fullGridSide = previewInnerSide / 3.2f
                for (row in 0..2) {
                    for (column in 0..2) {
                        drawPreviewItem(
                            centerX = positionInInner((column + 0.5f) / 3f),
                            centerY = positionInInner((row + 0.5f) / 3f),
                            side = fullGridSide,
                        )
                    }
                }
            }

            FolderPreviewStyle.SingleIcon -> {
                drawPreviewItem(
                    centerX = positionInInner(0.5f),
                    centerY = positionInInner(0.5f),
                    side = previewInnerSide * 0.6f,
                )
            }

            FolderPreviewStyle.Stack -> {
                val stackVisibleCount = 3
                val stackItemSide = size.minDimension * 0.67f
                val stackMaxShift = size.minDimension - stackItemSide
                for (index in stackVisibleCount - 1 downTo 0) {
                    val step = index.toFloat() / (stackVisibleCount - 1)
                    drawPreviewItem(
                        centerX = stackMaxShift * step + stackItemSide / 2f,
                        centerY = stackMaxShift * step + stackItemSide / 2f,
                        side = stackItemSide,
                        alpha = 1f - step * 0.15f,
                    )
                }
            }

            FolderPreviewStyle.Fan -> {
                val fanVisibleCount = 3
                val fanItemSide = size.minDimension * 0.64f
                val fanItemOrigin = (size.minDimension - fanItemSide) / 2f
                val fanHorizontalSpread = (size.minDimension - fanItemSide) * 0.45f
                val fanVerticalArc = (size.minDimension - fanItemSide) * 0.25f
                for (index in 0 until fanVisibleCount) {
                    val t = (index.toFloat() / (fanVisibleCount - 1)) * 2f - 1f
                    drawPreviewItem(
                        centerX = fanItemOrigin + t * fanHorizontalSpread + fanItemSide / 2f,
                        centerY = fanItemOrigin + t * t * fanVerticalArc + fanItemSide / 2f,
                        side = fanItemSide,
                        rotationDegrees = t * 14f,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditFolderCellDimensionDialog(
    // Dimensions
    folderCellWidth: Int,
    folderCellHeight: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateFolderCellDimension: (
        folderCellWidth: Int,
        folderCellHeight: Int,
    ) -> Unit,
) {
    var currentFolderCellWidth by remember(folderCellWidth) {
        mutableIntStateOf(
            folderCellWidth.coerceIn(
                FOLDER_CELL_DIMENSION_RANGE.first,
                FOLDER_CELL_DIMENSION_RANGE.last,
            ),
        )
    }
    var currentFolderCellHeight by remember(folderCellHeight) {
        mutableIntStateOf(
            folderCellHeight.coerceIn(
                FOLDER_CELL_DIMENSION_RANGE.first,
                FOLDER_CELL_DIMENSION_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.folder_cell_dimension),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.cell_width),
            value = currentFolderCellWidth,
            valueRange = FOLDER_CELL_DIMENSION_RANGE,
            step = FOLDER_CELL_DIMENSION_STEP,
            onValueChange = { currentFolderCellWidth = it },
        )

        LabeledSlider(
            label = stringResource(R.string.cell_height),
            value = currentFolderCellHeight,
            valueRange = FOLDER_CELL_DIMENSION_RANGE,
            step = FOLDER_CELL_DIMENSION_STEP,
            onValueChange = { currentFolderCellHeight = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFolderCellDimension(currentFolderCellWidth, currentFolderCellHeight)

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun EditFolderMaxGridDialog(
    // Grid Dimensions
    maxFolderColumns: Int,
    maxFolderRows: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onDismissRequest: () -> Unit,
    onUpdateFolderMaxGrid: (
        maxFolderColumns: Int,
        maxFolderRows: Int,
    ) -> Unit,
) {
    var currentMaxFolderColumns by remember(maxFolderColumns) {
        mutableIntStateOf(
            maxFolderColumns.coerceIn(FOLDER_MAX_GRID_RANGE.first, FOLDER_MAX_GRID_RANGE.last),
        )
    }
    var currentMaxFolderRows by remember(maxFolderRows) {
        mutableIntStateOf(
            maxFolderRows.coerceIn(FOLDER_MAX_GRID_RANGE.first, FOLDER_MAX_GRID_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.folder_max_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.max_columns),
            value = currentMaxFolderColumns,
            valueRange = FOLDER_MAX_GRID_RANGE,
            onValueChange = { currentMaxFolderColumns = it },
        )

        LabeledSlider(
            label = stringResource(R.string.max_rows),
            value = currentMaxFolderRows,
            valueRange = FOLDER_MAX_GRID_RANGE,
            onValueChange = { currentMaxFolderRows = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFolderMaxGrid(currentMaxFolderColumns, currentMaxFolderRows)

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun EditFolderPreviewGridDialog(
    // Grid Dimensions
    folderPreviewColumns: Int,
    folderPreviewRows: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onDismissRequest: () -> Unit,
    onUpdateFolderPreviewGrid: (
        folderPreviewColumns: Int,
        folderPreviewRows: Int,
    ) -> Unit,
) {
    var currentFolderPreviewColumns by remember(folderPreviewColumns) {
        mutableIntStateOf(
            folderPreviewColumns.coerceIn(
                FOLDER_PREVIEW_GRID_RANGE.first,
                FOLDER_PREVIEW_GRID_RANGE.last,
            ),
        )
    }
    var currentFolderPreviewRows by remember(folderPreviewRows) {
        mutableIntStateOf(
            folderPreviewRows.coerceIn(
                FOLDER_PREVIEW_GRID_RANGE.first,
                FOLDER_PREVIEW_GRID_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.folder_preview_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.preview_columns),
            value = currentFolderPreviewColumns,
            valueRange = FOLDER_PREVIEW_GRID_RANGE,
            onValueChange = { currentFolderPreviewColumns = it },
        )

        LabeledSlider(
            label = stringResource(R.string.preview_rows),
            value = currentFolderPreviewRows,
            valueRange = FOLDER_PREVIEW_GRID_RANGE,
            onValueChange = { currentFolderPreviewRows = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFolderPreviewGrid(
                        currentFolderPreviewColumns,
                        currentFolderPreviewRows,
                    )

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private val FOLDER_CELL_DIMENSION_RANGE = 40..160
private const val FOLDER_CELL_DIMENSION_STEP = 4
private val FOLDER_MAX_GRID_RANGE = 1..10
private val FOLDER_PREVIEW_GRID_RANGE = 1..5
