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
package com.eblan.launcher.feature.editapplicationinfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.common.R.string.custom_label
import com.eblan.launcher.common.R.string.none
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTagUi
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.model.userdata.ColorSchemeSettings
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.feature.editapplicationinfo.R.string.hide_from_drawer
import com.eblan.launcher.feature.editapplicationinfo.R.string.view_hidden_apps_in_app_drawer_settings
import com.eblan.launcher.feature.editapplicationinfo.model.EditApplicationInfoUiState
import com.eblan.launcher.ui.dialog.AddFolderDialog
import com.eblan.launcher.ui.dialog.EditCustomLabelDialog
import com.eblan.launcher.ui.dialog.IconPackInfoFilesDialog
import com.eblan.launcher.ui.settings.CustomIcon
import com.eblan.launcher.ui.settings.SettingsCategoryText
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.common.R as commonR

@Composable
internal fun EditApplicationInfoRoute(
    modifier: Modifier = Modifier,
    viewModel: EditApplicationInfoViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val editApplicationInfoUiState by viewModel.editApplicationInfoUiState.collectAsStateWithLifecycle()
    val eblanApplicationInfoTagsUi by viewModel.eblanApplicationInfoTagsUi.collectAsStateWithLifecycle()
    val folderEblanApplicationInfos by viewModel.folderEblanApplicationInfos.collectAsStateWithLifecycle()
    val folderEblanApplicationInfoPopups by viewModel.folderEblanApplicationInfoPopups.collectAsStateWithLifecycle()
    val topLevelFolderEblanApplicationInfos by viewModel.topLevelFolderEblanApplicationInfos.collectAsStateWithLifecycle()

    EditApplicationInfoScreen(
        // State
        editApplicationInfoUiState = editApplicationInfoUiState,
        eblanApplicationInfoTagsUi = eblanApplicationInfoTagsUi,
        folderEblanApplicationInfos = folderEblanApplicationInfos,
        topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
        folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
        // Modifier
        modifier = modifier,
        // Callbacks
        onNavigateUp = onNavigateUp,
        onUpdateEblanApplicationInfo = viewModel::updateEblanApplicationInfo,
        onUpdateEblanApplicationInfoCustomIcon = viewModel::updateEblanApplicationInfoCustomIcon,
        onUpdateEblanApplicationInfoCustomIconByteArray = viewModel::updateEblanApplicationInfoCustomIconByteArray,
        onAddEblanApplicationInfoCrossRef = viewModel::addEblanApplicationInfoTagCrossRef,
        onDeleteEblanApplicationInfoCrossRef = viewModel::deleteEblanApplicationInfoTagCrossRef,
        onAddEblanApplicationInfoTag = viewModel::addEblanApplicationInfoTag,
        onUpdateEblanApplicationInfoTag = viewModel::updateEblanApplicationInfoTag,
        onDeleteEblanApplicationInfoTag = viewModel::deleteEblanApplicationInfoTag,
        onAddFolderEblanApplicationInfo = viewModel::addFolderEblanApplicationInfo,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditApplicationInfoScreen(
    // State
    editApplicationInfoUiState: EditApplicationInfoUiState,
    eblanApplicationInfoTagsUi: List<EblanApplicationInfoTagUi>,
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    topLevelFolderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onNavigateUp: () -> Unit,
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
    onUpdateEblanApplicationInfoCustomIcon: (
        eblanApplicationInfo: EblanApplicationInfo,
        uri: String,
    ) -> Unit,
    onUpdateEblanApplicationInfoCustomIconByteArray: (
        eblanApplicationInfo: EblanApplicationInfo,
        byteArray: ByteArray,
    ) -> Unit,
    onAddEblanApplicationInfoCrossRef: (Long) -> Unit,
    onDeleteEblanApplicationInfoCrossRef: (Long) -> Unit,
    onAddEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onUpdateEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onDeleteEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onAddFolderEblanApplicationInfo: (FolderEblanApplicationInfo) -> Unit,
) {
    if (editApplicationInfoUiState is EditApplicationInfoUiState.Success && editApplicationInfoUiState.eblanApplicationInfo != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(
                                commonR.string.edit,
                                editApplicationInfoUiState.eblanApplicationInfo.label,
                            ),
                        )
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
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                Success(
                    // Application Info
                    eblanApplicationInfo = editApplicationInfoUiState.eblanApplicationInfo,
                    eblanApplicationInfoTagsUi = eblanApplicationInfoTagsUi,
                    folderEblanApplicationInfos = folderEblanApplicationInfos,
                    folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                    topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
                    iconTint = editApplicationInfoUiState.iconsSettings.iconTint,
                    colorSource = editApplicationInfoUiState.generalSettings.colorSource,
                    customSeedColor = editApplicationInfoUiState.generalSettings.customSeedColor,
                    iconShape = editApplicationInfoUiState.iconsSettings.iconShape,
                    theme = editApplicationInfoUiState.generalSettings.theme,
                    colorSchemeSettings = editApplicationInfoUiState.generalSettings.colorSchemeSettings,
                    // Callbacks
                    onAddEblanApplicationInfoCrossRef = onAddEblanApplicationInfoCrossRef,
                    onAddEblanApplicationInfoTag = onAddEblanApplicationInfoTag,
                    onDeleteEblanApplicationInfoCrossRef = onDeleteEblanApplicationInfoCrossRef,
                    onDeleteEblanApplicationInfoTag = onDeleteEblanApplicationInfoTag,
                    onUpdateEblanApplicationInfo = onUpdateEblanApplicationInfo,
                    onUpdateEblanApplicationInfoTag = onUpdateEblanApplicationInfoTag,
                    onUpdateEblanApplicationInfoCustomIcon = onUpdateEblanApplicationInfoCustomIcon,
                    onUpdateEblanApplicationInfoCustomIconByteArray = onUpdateEblanApplicationInfoCustomIconByteArray,
                    onAddFolderEblanApplicationInfo = onAddFolderEblanApplicationInfo,
                )
            }
        }
    }
}

@Composable
private fun Success(
    // Application Info
    eblanApplicationInfo: EblanApplicationInfo,
    eblanApplicationInfoTagsUi: List<EblanApplicationInfoTagUi>,
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    topLevelFolderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    iconTint: Boolean,
    colorSource: ColorSource,
    customSeedColor: Int,
    iconShape: IconShape,
    theme: Theme,
    colorSchemeSettings: ColorSchemeSettings,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onAddEblanApplicationInfoCrossRef: (Long) -> Unit,
    onAddEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onDeleteEblanApplicationInfoCrossRef: (Long) -> Unit,
    onDeleteEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
    onUpdateEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onUpdateEblanApplicationInfoCustomIcon: (
        eblanApplicationInfo: EblanApplicationInfo,
        uri: String,
    ) -> Unit,
    onUpdateEblanApplicationInfoCustomIconByteArray: (
        eblanApplicationInfo: EblanApplicationInfo,
        byteArray: ByteArray,
    ) -> Unit,
    onAddFolderEblanApplicationInfo: (FolderEblanApplicationInfo) -> Unit,
) {
    var showCustomIconDialog by remember { mutableStateOf(false) }
    var showCustomLabelDialog by remember { mutableStateOf(false) }

    var iconPackPackageName by remember { mutableStateOf<String?>(null) }
    var iconPackInfoLabel by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsCategoryText(text = stringResource(R.string.tags))

        Tags(
            // Data
            eblanApplicationInfoTagsUi = eblanApplicationInfoTagsUi,
            // Callbacks
            onAddEblanApplicationInfoCrossRef = onAddEblanApplicationInfoCrossRef,
            onAddEblanApplicationInfoTag = onAddEblanApplicationInfoTag,
            onDeleteEblanApplicationInfoCrossRef = onDeleteEblanApplicationInfoCrossRef,
            onDeleteEblanApplicationInfoTag = onDeleteEblanApplicationInfoTag,
            onUpdateEblanApplicationInfoTag = onUpdateEblanApplicationInfoTag,
        )

        SettingsCategoryText(text = stringResource(commonR.string.folders))

        Folders(
            // Application Info
            eblanApplicationInfo = eblanApplicationInfo,
            // Folder Info
            topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
            folderEblanApplicationInfos = folderEblanApplicationInfos,
            folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
            // Callbacks
            onUpdateEblanApplicationInfo = onUpdateEblanApplicationInfo,
            onAddFolderEblanApplicationInfo = onAddFolderEblanApplicationInfo,
        )

        CustomIcon(
            customIcon = eblanApplicationInfo.customIcon,
            shape = EblanShapes.first,
            onUpdateIconPackPackageName = { packageName, label ->
                iconPackPackageName = packageName
                iconPackInfoLabel = label
                showCustomIconDialog = true
            },
            onUpdateUri = { currentIconUri ->
                onUpdateEblanApplicationInfoCustomIcon(eblanApplicationInfo, currentIconUri)
            },
            onResetCustomIcon = {
                onUpdateEblanApplicationInfo(eblanApplicationInfo.copy(customIcon = null))
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(custom_label),
            subtitle = eblanApplicationInfo.customLabel
                ?: stringResource(none),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                showCustomLabelDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(hide_from_drawer),
            subtitle = stringResource(view_hidden_apps_in_app_drawer_settings),
            // State
            checked = eblanApplicationInfo.isHidden,
            // Appearance
            shape = EblanShapes.last,
            // Callbacks
            onClick = {
                onUpdateEblanApplicationInfo(
                    eblanApplicationInfo.copy(
                        isHidden = !eblanApplicationInfo.isHidden,
                    ),
                )
            },
            onCheckedChange = { currentIsHidden ->
                onUpdateEblanApplicationInfo(
                    eblanApplicationInfo.copy(
                        isHidden = currentIsHidden,
                    ),
                )
            },
        )
    }

    if (showCustomIconDialog) {
        IconPackInfoFilesDialog(
            // Icon Information
            iconPackPackageName = iconPackPackageName,
            iconPackInfoLabel = iconPackInfoLabel,
            iconTint = iconTint,
            colorSource = colorSource,
            customSeedColor = customSeedColor,
            iconShape = iconShape,
            theme = theme,
            colorSchemeSettings = colorSchemeSettings,
            // Callbacks
            onDismissRequest = {
                showCustomIconDialog = false
            },
            onUpdateIcon = { currentIconByteArray ->
                onUpdateEblanApplicationInfoCustomIconByteArray(
                    eblanApplicationInfo,
                    currentIconByteArray,
                )
            },
        )
    }

    if (showCustomLabelDialog) {
        EditCustomLabelDialog(
            // Content
            customLabel = eblanApplicationInfo.customLabel,
            // Callbacks
            onDismissRequest = {
                showCustomLabelDialog = false
            },
            onUpdateCustomLabel = { currentCustomLabel ->
                onUpdateEblanApplicationInfo(eblanApplicationInfo.copy(customLabel = currentCustomLabel))
            },
        )
    }
}

@Composable
private fun Tags(
    // Data
    eblanApplicationInfoTagsUi: List<EblanApplicationInfoTagUi>,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onAddEblanApplicationInfoCrossRef: (Long) -> Unit,
    onAddEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onDeleteEblanApplicationInfoCrossRef: (Long) -> Unit,
    onDeleteEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onUpdateEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
) {
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showUpdateTagDialog by remember { mutableStateOf(false) }

    var selectedEblanApplicationInfoTagUi by remember {
        mutableStateOf<EblanApplicationInfoTagUi?>(null)
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        eblanApplicationInfoTagsUi.forEach { eblanApplicationInfoTagUi ->
            EblanApplicationInfoTagItem(
                // Content
                eblanApplicationInfoTagUi = eblanApplicationInfoTagUi,
                // Actions
                onAddEblanApplicationInfoCrossRef = onAddEblanApplicationInfoCrossRef,
                onDeleteEblanApplicationInfoCrossRef = onDeleteEblanApplicationInfoCrossRef,
                onShowUpdateTagDialog = { currentEblanApplicationInfoTagUi ->
                    showUpdateTagDialog = true

                    selectedEblanApplicationInfoTagUi = currentEblanApplicationInfoTagUi
                },
            )
        }

        AddTag(
            onClick = {
                showAddTagDialog = true
            },
        )
    }

    if (showAddTagDialog) {
        AddTagDialog(
            // State
            eblanApplicationInfoTagsUi = eblanApplicationInfoTagsUi,
            // Callbacks
            onDismissRequest = {
                showAddTagDialog = false
            },
            onAddEblanApplicationInfoTag = onAddEblanApplicationInfoTag,
        )
    }

    if (showUpdateTagDialog) {
        selectedEblanApplicationInfoTagUi?.let { currentEblanApplicationInfoTagUi ->
            UpdateTagDialog(
                id = currentEblanApplicationInfoTagUi.id,
                name = currentEblanApplicationInfoTagUi.name,
                index = currentEblanApplicationInfoTagUi.index,
                onDeleteEblanApplicationInfoTag = onDeleteEblanApplicationInfoTag,
                onDismissRequest = {
                    showUpdateTagDialog = false
                },
                onUpdateEblanApplicationInfoTag = onUpdateEblanApplicationInfoTag,
            )
        }
    }
}

@Composable
private fun EblanApplicationInfoTagItem(
    // Content
    eblanApplicationInfoTagUi: EblanApplicationInfoTagUi,
    // Appearance
    modifier: Modifier = Modifier,
    // Actions
    onAddEblanApplicationInfoCrossRef: (Long) -> Unit,
    onDeleteEblanApplicationInfoCrossRef: (Long) -> Unit,
    onShowUpdateTagDialog: (EblanApplicationInfoTagUi) -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = eblanApplicationInfoTagUi.selected,
            onClick = {
                if (eblanApplicationInfoTagUi.selected) {
                    onDeleteEblanApplicationInfoCrossRef(eblanApplicationInfoTagUi.id)
                } else {
                    onAddEblanApplicationInfoCrossRef(eblanApplicationInfoTagUi.id)
                }
            },
            label = {
                Text(text = eblanApplicationInfoTagUi.name)
            },
            leadingIcon = if (eblanApplicationInfoTagUi.selected) {
                {
                    Icon(
                        imageVector = EblanLauncherIcons.Done,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            } else {
                null
            },
        )

        IconButton(
            onClick = {
                onShowUpdateTagDialog(eblanApplicationInfoTagUi)
            },
        ) {
            Icon(
                imageVector = EblanLauncherIcons.Edit,
                contentDescription = stringResource(
                    commonR.string.edit,
                    eblanApplicationInfoTagUi.name,
                ),
            )
        }
    }
}

@Composable
private fun AddTag(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AssistChip(
        modifier = modifier,
        onClick = onClick,
        label = {
            Text(text = stringResource(commonR.string.add))
        },
        leadingIcon = {
            Icon(
                imageVector = EblanLauncherIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

@Composable
private fun Folders(
    // Application Info
    eblanApplicationInfo: EblanApplicationInfo,
    // Folder Info
    topLevelFolderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    // Modifier
    modifier: Modifier = Modifier,
    // Callbacks
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
    onAddFolderEblanApplicationInfo: (FolderEblanApplicationInfo) -> Unit,
) {
    var showAddFolderDialog by remember { mutableStateOf(false) }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        folderEblanApplicationInfos.forEach { currentFolderEblanApplicationInfo ->
            FolderEblanApplicationInfoItem(
                // Application Info
                id = currentFolderEblanApplicationInfo.id,
                label = currentFolderEblanApplicationInfo.label,
                eblanApplicationInfo = eblanApplicationInfo,
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                // Callbacks
                onUpdateEblanApplicationInfo = onUpdateEblanApplicationInfo,
            )
        }

        AddFolder(
            onClick = {
                showAddFolderDialog = true
            },
        )
    }

    if (showAddFolderDialog) {
        AddFolderDialog(
            // Data
            topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
            // Callbacks
            onDismissRequest = {
                showAddFolderDialog = false
            },
            onAddFolderEblanApplicationInfo = onAddFolderEblanApplicationInfo,
        )
    }
}

@Composable
private fun FolderEblanApplicationInfoItem(
    // Application Info
    id: String,
    label: String,
    eblanApplicationInfo: EblanApplicationInfo,
    folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
    // Layout
    modifier: Modifier = Modifier,
    // Callbacks
    onUpdateEblanApplicationInfo: (EblanApplicationInfo) -> Unit,
) {
    val folderIndex = remember(
        key1 = folderEblanApplicationInfoPopups,
        key2 = id,
    ) {
        folderEblanApplicationInfoPopups[id]?.folderEblanApplicationInfoGridItems?.maxOfOrNull { currentFolderEblanApplicationInfoGridItem ->
            when (val data = currentFolderEblanApplicationInfoGridItem.data) {
                is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> data.folderIndex + 1
                is FolderEblanApplicationInfoGridItemData.Folder -> data.folderIndex + 1
            }
        } ?: 0
    }

    val selected = id == eblanApplicationInfo.folderId

    FilterChip(
        modifier = modifier,
        selected = selected,
        onClick = {
            if (selected) {
                onUpdateEblanApplicationInfo(eblanApplicationInfo.copy(folderId = null))
            } else {
                onUpdateEblanApplicationInfo(
                    eblanApplicationInfo.copy(
                        folderIndex = folderIndex,
                        folderId = id,
                    ),
                )
            }
        },
        label = {
            Text(text = label)
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = EblanLauncherIcons.Done,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun AddFolder(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AssistChip(
        modifier = modifier,
        onClick = onClick,
        label = {
            Text(text = stringResource(commonR.string.add))
        },
        leadingIcon = {
            Icon(
                imageVector = EblanLauncherIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

@Composable
private fun AddTagDialog(
    // Modifier
    modifier: Modifier = Modifier,
    // State
    eblanApplicationInfoTagsUi: List<EblanApplicationInfoTagUi>,
    // Callbacks
    onDismissRequest: () -> Unit,
    onAddEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
) {
    val maxIndex = remember(eblanApplicationInfoTagsUi) {
        eblanApplicationInfoTagsUi.maxOfOrNull { currentEblanApplicationInfoTagUi ->
            currentEblanApplicationInfoTagUi.index
        } ?: 0
    }

    var value by remember { mutableStateOf("") }

    var isError by remember { mutableStateOf(false) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.add_tag),
            style = MaterialTheme.typography.titleLarge,
        )

        TextField(
            value = value,
            onValueChange = { currentTagName ->
                value = currentTagName
                isError = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(text = stringResource(R.string.add_tag))
            },
            isError = isError,
            supportingText = if (isError) {
                {
                    Text(text = stringResource(R.string.tag_is_not_valid))
                }
            } else {
                null
            },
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
                    val trimmedValue = value.trim()
                    if (trimmedValue.isNotEmpty()) {
                        onAddEblanApplicationInfoTag(
                            EblanApplicationInfoTag(
                                name = trimmedValue,
                                index = maxIndex + 1,
                                id = 0L,
                            ),
                        )

                        onDismissRequest()
                    } else {
                        isError = true
                    }
                },
            ) {
                Text(text = stringResource(commonR.string.add))
            }
        }
    }
}

@Composable
private fun UpdateTagDialog(
    modifier: Modifier = Modifier,
    id: Long,
    name: String,
    index: Int,
    onDeleteEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
    onDismissRequest: () -> Unit,
    onUpdateEblanApplicationInfoTag: (EblanApplicationInfoTag) -> Unit,
) {
    var value by remember { mutableStateOf(name) }

    var isError by remember { mutableStateOf(false) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.update_tag),
                style = MaterialTheme.typography.titleLarge,
            )

            IconButton(
                onClick = {
                    onDeleteEblanApplicationInfoTag(
                        EblanApplicationInfoTag(
                            id = id,
                            name = name,
                            index = index,
                        ),
                    )

                    onDismissRequest()
                },
            ) {
                Icon(
                    imageVector = EblanLauncherIcons.Delete,
                    contentDescription = null,
                )
            }
        }

        TextField(
            value = value,
            onValueChange = { currentTagName ->
                value = currentTagName
                isError = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(text = stringResource(R.string.update_tag))
            },
            supportingText = {
                if (isError) {
                    Text(text = stringResource(R.string.tag_is_not_valid))
                }
            },
            isError = isError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
            ),
            singleLine = true,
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
                    val trimmedValue = value.trim()
                    if (trimmedValue.isNotEmpty()) {
                        onUpdateEblanApplicationInfoTag(
                            EblanApplicationInfoTag(
                                id = id,
                                name = trimmedValue,
                                index = index,
                            ),
                        )

                        onDismissRequest()
                    } else {
                        isError = true
                    }
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}
