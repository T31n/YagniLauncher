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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.folder_preview_style),
            options = FolderPreviewStyle.entries,
            selected = folderSettings.folderPreviewStyle,
            label = { currentFolderPreviewStyle ->
                currentFolderPreviewStyle.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentFolderPreviewStyle ->
                onUpdateFolderSettings(
                    folderSettings.copy(folderPreviewStyle = currentFolderPreviewStyle),
                )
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

private val FOLDER_CELL_DIMENSION_RANGE = 40..160
private const val FOLDER_CELL_DIMENSION_STEP = 4
private val FOLDER_MAX_GRID_RANGE = 1..10
private val FOLDER_PREVIEW_GRID_RANGE = 1..5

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
