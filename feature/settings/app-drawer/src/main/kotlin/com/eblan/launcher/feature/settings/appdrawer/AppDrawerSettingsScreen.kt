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
package com.eblan.launcher.feature.settings.appdrawer

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.model.userdata.BackgroundColor
import com.eblan.launcher.feature.settings.appdrawer.model.AppDrawerSettingsUiState
import com.eblan.launcher.ui.dialog.ColorPickerDialog
import com.eblan.launcher.ui.lazylist.DraggableColumnItem
import com.eblan.launcher.ui.lazylist.dragColumnContainer
import com.eblan.launcher.ui.lazylist.rememberLazyColumnDragDropState
import com.eblan.launcher.ui.settings.GridItemSettings
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.ui.settings.getTitle
import com.eblan.launcher.common.R as commonR
import com.eblan.launcher.ui.R as uiR

@Composable
internal fun AppDrawerSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: AppDrawerSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val appDrawerSettingsUiState by viewModel.appDrawerSettingsUiState.collectAsStateWithLifecycle()
    val eblanApplicationInfoTags by viewModel.eblanApplicationInfoTags.collectAsStateWithLifecycle()
    val folderEblanApplicationInfos by viewModel.folderEblanApplicationInfos.collectAsStateWithLifecycle()

    AppDrawerSettingsScreen(
        // State
        appDrawerSettingsUiState = appDrawerSettingsUiState,
        eblanApplicationInfoTags = eblanApplicationInfoTags,
        folderEblanApplicationInfos = folderEblanApplicationInfos,
        modifier = modifier,
        // Actions
        onNavigateUp = onNavigateUp,
        onUpdateAppDrawerSettings = viewModel::updateAppDrawerSettings,
        onUpdateEblanApplicationInfo = viewModel::updateEblanApplicationInfo,
        onUpdateEblanApplicationInfoTags = viewModel::updateEblanApplicationInfoTags,
        onUpdateFolderEblanApplicationInfos = viewModel::updateFolderEblanApplicationInfos,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppDrawerSettingsScreen(
    // State
    appDrawerSettingsUiState: AppDrawerSettingsUiState,
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    modifier: Modifier = Modifier,
    // Actions
    onNavigateUp: () -> Unit,
    onUpdateAppDrawerSettings: (AppDrawerSettings) -> Unit,
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
    onUpdateEblanApplicationInfoTags: (List<EblanApplicationInfoTag>) -> Unit,
    onUpdateFolderEblanApplicationInfos: (List<FolderEblanApplicationInfo>) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.app_drawer))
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
            if (appDrawerSettingsUiState is AppDrawerSettingsUiState.Success) {
                Success(
                    // Data
                    eblanApplicationInfos = appDrawerSettingsUiState.eblanApplicationInfos,
                    folderEblanApplicationInfos = folderEblanApplicationInfos,
                    eblanApplicationInfoTags = eblanApplicationInfoTags,
                    appDrawerSettings = appDrawerSettingsUiState.appDrawerSettings,
                    // Callbacks
                    onUpdateAppDrawerSettings = onUpdateAppDrawerSettings,
                    onUpdateEblanApplicationInfo = onUpdateEblanApplicationInfo,
                    onUpdateEblanApplicationInfoTags = onUpdateEblanApplicationInfoTags,
                    onUpdateFolderEblanApplicationInfos = onUpdateFolderEblanApplicationInfos,
                )
            }
        }
    }
}

@Composable
private fun Success(
    // Data
    eblanApplicationInfos: List<EblanApplicationInfo>,
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    appDrawerSettings: AppDrawerSettings,
    // Modifiers
    modifier: Modifier = Modifier,
    // Callbacks
    onUpdateAppDrawerSettings: (AppDrawerSettings) -> Unit,
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
    onUpdateEblanApplicationInfoTags: (List<EblanApplicationInfoTag>) -> Unit,
    onUpdateFolderEblanApplicationInfos: (List<FolderEblanApplicationInfo>) -> Unit,
) {
    var showVerticalGridDialog by remember { mutableStateOf(false) }
    var showHorizontalGridDialog by remember { mutableStateOf(false) }
    var showHiddenEblanApplicationInfosDialog by remember { mutableStateOf(false) }
    var showBackgroundColorPickerDialog by remember { mutableStateOf(false) }
    var showManageTagsDialog by remember { mutableStateOf(false) }
    var showManageFoldersDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsColumnItem(
            // Content
            title = stringResource(R.string.manage_tags),
            subtitle = stringResource(R.string.sort_update_and_delete_tags),
            // Layout
            shape = EblanShapes.first,
            // Actions
            onClick = {
                showManageTagsDialog = true
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.manage_folders),
            subtitle = stringResource(R.string.sort_update_and_delete_folders),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showManageFoldersDialog = true
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.app_drawer_type),
            options = AppDrawerType.entries,
            selected = appDrawerSettings.appDrawerType,
            label = { currentAppDrawerType ->
                currentAppDrawerType.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentAppDrawerType ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(appDrawerType = currentAppDrawerType),
                )
            },
        )

        when (appDrawerSettings.appDrawerType) {
            AppDrawerType.Vertical -> SettingsColumnItem(
                // Content
                title = stringResource(commonR.string.grid),
                subtitle = "${appDrawerSettings.appDrawerColumns}x${appDrawerSettings.appDrawerRowsHeight}",
                // Layout
                shape = EblanShapes.middle,
                // Actions
                onClick = {
                    showVerticalGridDialog = true
                },
            )

            AppDrawerType.Horizontal -> SettingsColumnItem(
                // Content
                title = stringResource(commonR.string.grid),
                subtitle = "${appDrawerSettings.horizontalAppDrawerColumns}x${appDrawerSettings.horizontalAppDrawerRows}",
                // Layout
                shape = EblanShapes.middle,
                // Actions
                onClick = {
                    showHorizontalGridDialog = true
                },
            )
        }

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.sort_by),
            options = AppDrawerSortBy.entries,
            selected = appDrawerSettings.appDrawerSortBy,
            label = { currentSortBy ->
                currentSortBy.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentSortBy ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(appDrawerSortBy = currentSortBy),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(R.string.sort_order),
            options = AppDrawerSortOrder.entries,
            selected = appDrawerSettings.appDrawerSortOrder,
            label = { currentSortOrder ->
                currentSortOrder.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentSortOrder ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(appDrawerSortOrder = currentSortOrder),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.folder_first),
            subtitle = stringResource(R.string.show_folders_before_applications_in_the_app_drawer),
            // State
            checked = appDrawerSettings.folderFirst,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        folderFirst = !appDrawerSettings.folderFirst,
                    ),
                )
            },
            onCheckedChange = { currentFolderFirst ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        folderFirst = currentFolderFirst,
                    ),
                )
            },
        )

        SettingsDropdownItem(
            // Content
            title = stringResource(commonR.string.background_color),
            options = BackgroundColor.entries,
            selected = appDrawerSettings.backgroundColor,
            label = { currentBackgroundColor ->
                currentBackgroundColor.getTitle()
            },
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onSelectedChange = { currentBackgroundColor ->
                if (currentBackgroundColor == BackgroundColor.Custom) {
                    showBackgroundColorPickerDialog = true
                } else {
                    onUpdateAppDrawerSettings(
                        appDrawerSettings.copy(backgroundColor = currentBackgroundColor),
                    )
                }
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(R.string.hidden_applications),
            subtitle = stringResource(R.string.hide_selected_apps_from_the_app_drawer),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showHiddenEblanApplicationInfosDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.exclude_tagged_apps),
            subtitle = stringResource(R.string.hide_apps_marked_with_selected_tags),
            // State
            checked = appDrawerSettings.excludeTaggedApps,
            // Appearance
            shape = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                EblanShapes.last
            } else {
                EblanShapes.middle
            },
            // Callbacks
            onClick = {
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        excludeTaggedApps = !appDrawerSettings.excludeTaggedApps,
                    ),
                )
            },
            onCheckedChange = { currentExcludeTaggedApps ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        excludeTaggedApps = currentExcludeTaggedApps,
                    ),
                )
            },
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsSwitchItem(
                // Content
                title = stringResource(R.string.blur_behind),
                subtitle = stringResource(R.string.blurs_the_wallpaper_when_app_drawer_opens),
                // State
                checked = appDrawerSettings.blurBehind,
                // Appearance
                shape = EblanShapes.last,
                // Callbacks
                onClick = {
                    onUpdateAppDrawerSettings(
                        appDrawerSettings.copy(
                            blurBehind = !appDrawerSettings.blurBehind,
                        ),
                    )
                },
                onCheckedChange = { currentBlurBehind ->
                    onUpdateAppDrawerSettings(
                        appDrawerSettings.copy(
                            blurBehind = currentBlurBehind,
                        ),
                    )
                },
            )
        }

        GridItemSettings(
            // Grid item
            gridItemSettings = appDrawerSettings.gridItemSettings,
            // Content
            title = stringResource(uiR.string.grid_item),
            // Actions
            onUpdateGridItemSettings = { currentGridItemSettings ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        gridItemSettings = currentGridItemSettings,
                    ),
                )
            },
        )
    }

    if (showVerticalGridDialog) {
        EditVerticalGridDialog(
            // Grid Properties
            appDrawerColumns = appDrawerSettings.appDrawerColumns,
            appDrawerRowsHeight = appDrawerSettings.appDrawerRowsHeight,
            // Callbacks
            onDismissRequest = {
                showVerticalGridDialog = false
            },
            onUpdateVerticalGrid = { appDrawerColumns, appDrawerRowsHeight ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        appDrawerColumns = appDrawerColumns,
                        appDrawerRowsHeight = appDrawerRowsHeight,
                    ),
                )
            },
        )
    }

    if (showHorizontalGridDialog) {
        EditHorizontalGridDialog(
            // Grid Dimensions
            horizontalAppDrawerColumns = appDrawerSettings.horizontalAppDrawerColumns,
            horizontalAppDrawerRows = appDrawerSettings.horizontalAppDrawerRows,
            // Callbacks
            onDismissRequest = {
                showHorizontalGridDialog = false
            },
            onUpdateHorizontalGrid = { horizontalAppDrawerColumns, horizontalAppDrawerRows ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        horizontalAppDrawerColumns = horizontalAppDrawerColumns,
                        horizontalAppDrawerRows = horizontalAppDrawerRows,
                    ),
                )
            },
        )
    }

    if (showHiddenEblanApplicationInfosDialog) {
        HiddenEblanApplicationInfosDialog(
            // Data
            eblanApplicationInfos = eblanApplicationInfos,
            // Callbacks
            onDismissRequest = {
                showHiddenEblanApplicationInfosDialog = false
            },
            onUpdateEblanApplicationInfo = onUpdateEblanApplicationInfo,
        )
    }

    if (showBackgroundColorPickerDialog) {
        ColorPickerDialog(
            // Content
            title = stringResource(commonR.string.background_color),
            // State
            customColor = appDrawerSettings.customBackgroundColor,
            showAlphaSlider = true,
            // Actions
            onDismissRequest = {
                showBackgroundColorPickerDialog = false
            },
            onSelectColor = { currentCustomBackgroundColor ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        backgroundColor = BackgroundColor.Custom,
                        customBackgroundColor = currentCustomBackgroundColor,
                    ),
                )
            },
        )
    }

    if (showManageTagsDialog) {
        ManageTagsDialog(
            // Tags
            eblanApplicationInfoTags = eblanApplicationInfoTags,
            // Callbacks
            onDismissRequest = {
                showManageTagsDialog = false
            },
            onUpdateEblanApplicationInfoTags = onUpdateEblanApplicationInfoTags,
        )
    }

    if (showManageFoldersDialog) {
        ManageFoldersDialog(
            // Data
            folderEblanApplicationInfos = folderEblanApplicationInfos,
            // Callbacks
            onUpdateFolderEblanApplicationInfos = onUpdateFolderEblanApplicationInfos,
            onDismissRequest = {
                showManageFoldersDialog = false
            },
        )
    }
}

@Composable
private fun AppDrawerType.getTitle(): String = when (this) {
    AppDrawerType.Vertical -> stringResource(R.string.vertical)
    AppDrawerType.Horizontal -> stringResource(R.string.horizontal)
}

@Composable
private fun AppDrawerSortBy.getTitle(): String = when (this) {
    AppDrawerSortBy.Name -> stringResource(R.string.sort_by_name)
    AppDrawerSortBy.Installed -> stringResource(R.string.sort_by_installed)
    AppDrawerSortBy.Update -> stringResource(R.string.sort_by_update)
}

@Composable
private fun AppDrawerSortOrder.getTitle(): String = when (this) {
    AppDrawerSortOrder.Ascending -> stringResource(R.string.ascending)
    AppDrawerSortOrder.Descending -> stringResource(R.string.descending)
}

@Composable
private fun EditHorizontalGridDialog(
    // Grid Dimensions
    horizontalAppDrawerColumns: Int,
    horizontalAppDrawerRows: Int,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateHorizontalGrid: (
        horizontalAppDrawerColumns: Int,
        horizontalAppDrawerRows: Int,
    ) -> Unit,
) {
    var currentHorizontalAppDrawerColumns by remember(horizontalAppDrawerColumns) {
        mutableIntStateOf(
            horizontalAppDrawerColumns.coerceIn(
                HORIZONTAL_GRID_RANGE.first,
                HORIZONTAL_GRID_RANGE.last,
            ),
        )
    }
    var currentHorizontalAppDrawerRows by remember(horizontalAppDrawerRows) {
        mutableIntStateOf(
            horizontalAppDrawerRows.coerceIn(
                HORIZONTAL_GRID_RANGE.first,
                HORIZONTAL_GRID_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.horizontal_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(commonR.string.columns),
            value = currentHorizontalAppDrawerColumns,
            valueRange = HORIZONTAL_GRID_RANGE,
            onValueChange = { currentHorizontalAppDrawerColumns = it },
        )

        LabeledSlider(
            label = stringResource(commonR.string.rows),
            value = currentHorizontalAppDrawerRows,
            valueRange = HORIZONTAL_GRID_RANGE,
            onValueChange = { currentHorizontalAppDrawerRows = it },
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
                    onUpdateHorizontalGrid(
                        currentHorizontalAppDrawerColumns,
                        currentHorizontalAppDrawerRows,
                    )

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun EditVerticalGridDialog(
    // Grid Properties
    appDrawerColumns: Int,
    appDrawerRowsHeight: Int,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateVerticalGrid: (
        appDrawerColumns: Int,
        appDrawerRowsHeight: Int,
    ) -> Unit,
) {
    var currentAppDrawerColumns by remember(appDrawerColumns) {
        mutableIntStateOf(
            appDrawerColumns.coerceIn(VERTICAL_COLUMNS_RANGE.first, VERTICAL_COLUMNS_RANGE.last),
        )
    }
    var currentAppDrawerRowsHeight by remember(appDrawerRowsHeight) {
        mutableIntStateOf(
            appDrawerRowsHeight.coerceIn(
                VERTICAL_ROWS_HEIGHT_RANGE.first,
                VERTICAL_ROWS_HEIGHT_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.vertical_grid),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(commonR.string.columns),
            value = currentAppDrawerColumns,
            valueRange = VERTICAL_COLUMNS_RANGE,
            onValueChange = { currentAppDrawerColumns = it },
        )

        LabeledSlider(
            label = stringResource(R.string.rows_height),
            value = currentAppDrawerRowsHeight,
            valueRange = VERTICAL_ROWS_HEIGHT_RANGE,
            step = VERTICAL_ROWS_HEIGHT_STEP,
            onValueChange = { currentAppDrawerRowsHeight = it },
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
                    onUpdateVerticalGrid(
                        currentAppDrawerColumns,
                        currentAppDrawerRowsHeight,
                    )

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun HiddenEblanApplicationInfosDialog(
    // Data
    eblanApplicationInfos: List<EblanApplicationInfo>,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
) {
    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.hidden_applications),
            style = MaterialTheme.typography.titleLarge,
        )

        when {
            eblanApplicationInfos.isEmpty() -> {
                Text(
                    text = stringResource(R.string.no_hidden_applications),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(
                        weight = 1f,
                        fill = false,
                    ),
                ) {
                    items(eblanApplicationInfos) { eblanApplicationInfo ->
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(text = eblanApplicationInfo.label)
                            },
                            leadingContent = {
                                AsyncImage(
                                    model = eblanApplicationInfo.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                )
                            },
                            trailingContent = {
                                IconButton(
                                    onClick = {
                                        onUpdateEblanApplicationInfo(
                                            eblanApplicationInfo.copy(
                                                isHidden = false,
                                            ),
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = EblanLauncherIcons.Delete,
                                        contentDescription = null,
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDismissRequest,
            ) {
                Text(text = stringResource(commonR.string.okay))
            }
        }
    }
}

@Composable
private fun ManageFoldersDialog(
    // Modifiers
    modifier: Modifier = Modifier,
    // Data
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    // Callbacks
    onUpdateFolderEblanApplicationInfos: (List<FolderEblanApplicationInfo>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var currentFolderEblanApplicationInfos by remember { mutableStateOf(folderEblanApplicationInfos) }

    val lazyListState = rememberLazyListState()

    val lazyColumnDragDropState = rememberLazyColumnDragDropState(lazyListState) { from, to ->
        currentFolderEblanApplicationInfos =
            currentFolderEblanApplicationInfos.toMutableList().apply {
                add(
                    index = to,
                    element = removeAt(from),
                )
            }
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.manage_folders),
            style = MaterialTheme.typography.titleLarge,
        )

        when {
            currentFolderEblanApplicationInfos.isEmpty() -> {
                Text(
                    text = stringResource(R.string.no_folders),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .dragColumnContainer(lazyColumnDragDropState)
                        .weight(
                            weight = 1f,
                            fill = false,
                        ),
                    state = lazyListState,
                    verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
                    userScrollEnabled = lazyColumnDragDropState.draggingItemIndex == null,
                ) {
                    itemsIndexed(
                        items = currentFolderEblanApplicationInfos,
                        key = { _, folderEblanApplicationInfo -> folderEblanApplicationInfo.id },
                    ) { index, folderEblanApplicationInfo ->
                        DraggableColumnItem(
                            modifier = Modifier.fillMaxWidth(),
                            lazyColumnDragDropState = lazyColumnDragDropState,
                            index = index,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(EblanSpacing.medium),
                            ) {
                                Text(
                                    text = folderEblanApplicationInfo.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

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
                    val indexedFolderEblanApplicationInfos =
                        currentFolderEblanApplicationInfos.mapIndexed { index, folderEblanApplicationInfo ->
                            folderEblanApplicationInfo.copy(index = index)
                        }

                    if (folderEblanApplicationInfos != indexedFolderEblanApplicationInfos) {
                        onUpdateFolderEblanApplicationInfos(indexedFolderEblanApplicationInfos)
                    }

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun ManageTagsDialog(
    // Modifier
    modifier: Modifier = Modifier,
    // Tags
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    // Callbacks
    onDismissRequest: () -> Unit,
    onUpdateEblanApplicationInfoTags: (List<EblanApplicationInfoTag>) -> Unit,
) {
    var currentEblanApplicationInfoTags by remember { mutableStateOf(eblanApplicationInfoTags) }

    val lazyListState = rememberLazyListState()

    val lazyColumnDragDropState = rememberLazyColumnDragDropState(lazyListState) { from, to ->
        currentEblanApplicationInfoTags = currentEblanApplicationInfoTags.toMutableList().apply {
            add(
                index = to,
                element = removeAt(from),
            )
        }
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.manage_tags),
            style = MaterialTheme.typography.titleLarge,
        )

        when {
            currentEblanApplicationInfoTags.isEmpty() -> {
                Text(
                    text = stringResource(R.string.no_tags),
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .dragColumnContainer(lazyColumnDragDropState)
                        .weight(
                            weight = 1f,
                            fill = false,
                        ),
                    state = lazyListState,
                    verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
                    userScrollEnabled = lazyColumnDragDropState.draggingItemIndex == null,
                ) {
                    itemsIndexed(
                        items = currentEblanApplicationInfoTags,
                        key = { _, eblanApplicationInfoTag -> eblanApplicationInfoTag.id },
                    ) { index, eblanApplicationInfoTag ->
                        DraggableColumnItem(
                            modifier = Modifier.fillMaxWidth(),
                            lazyColumnDragDropState = lazyColumnDragDropState,
                            index = index,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(EblanSpacing.medium),
                            ) {
                                Text(
                                    text = eblanApplicationInfoTag.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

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
                    val indexedEblanApplicationInfoTags =
                        currentEblanApplicationInfoTags.mapIndexed { index, eblanApplicationInfoTag ->
                            eblanApplicationInfoTag.copy(index = index)
                        }

                    if (eblanApplicationInfoTags != indexedEblanApplicationInfoTags) {
                        onUpdateEblanApplicationInfoTags(indexedEblanApplicationInfoTags)
                    }

                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private val HORIZONTAL_GRID_RANGE = 3..12
private val VERTICAL_COLUMNS_RANGE = 1..12
private val VERTICAL_ROWS_HEIGHT_RANGE = 48..200
private const val VERTICAL_ROWS_HEIGHT_STEP = 4
