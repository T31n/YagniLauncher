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
package com.eblan.launcher.feature.settings.experimental

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.cache.CacheInfo
import com.eblan.launcher.domain.model.userdata.ExperimentalSettings
import com.eblan.launcher.feature.settings.experimental.model.ExperimentalSettingsUiState
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsSwitch
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.common.R as commonR

@Composable
internal fun ExperimentalSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: ExperimentalSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val experimentalSettingsUiState by viewModel.experimentalSettingsUiState.collectAsStateWithLifecycle()

    ExperimentalSettingsScreen(
        modifier = modifier,
        experimentalSettingsUiState = experimentalSettingsUiState,
        onNavigateUp = onNavigateUp,
        onUpdateExperimentalSettings = viewModel::updateExperimentalSettings,
        onRefreshCacheInfo = viewModel::refreshCacheInfo,
        onCleanUpCache = viewModel::cleanUpCache,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExperimentalSettingsScreen(
    modifier: Modifier = Modifier,
    experimentalSettingsUiState: ExperimentalSettingsUiState,
    onNavigateUp: () -> Unit,
    onUpdateExperimentalSettings: (ExperimentalSettings) -> Unit,
    onRefreshCacheInfo: () -> Unit,
    onCleanUpCache: () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.experimental))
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
            if (experimentalSettingsUiState is ExperimentalSettingsUiState.Success) {
                Success(
                    experimentalSettings = experimentalSettingsUiState.experimentalSettings,
                    cacheInfo = experimentalSettingsUiState.cacheInfo,
                    isCleaningUp = experimentalSettingsUiState.isCleaningUp,
                    onUpdateExperimentalSettings = onUpdateExperimentalSettings,
                    onRefreshCacheInfo = onRefreshCacheInfo,
                    onCleanUpCache = onCleanUpCache,
                )
            }
        }
    }
}

@Composable
private fun Success(
    modifier: Modifier = Modifier,
    experimentalSettings: ExperimentalSettings,
    cacheInfo: CacheInfo,
    isCleaningUp: Boolean,
    onUpdateExperimentalSettings: (ExperimentalSettings) -> Unit,
    onRefreshCacheInfo: () -> Unit,
    onCleanUpCache: () -> Unit,
) {
    var showSyncDataDialog by remember { mutableStateOf(false) }

    var showCleanCacheDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsColumnItem(
            // Content
            title = stringResource(R.string.sync_data),
            subtitle = stringResource(R.string.enable_or_disable_sync_data),
            // Layout
            shape = EblanShapes.first,
            // Actions
            onClick = {
                showSyncDataDialog = true
            },
        )

        SettingsColumnItem(
            // Content
            title = stringResource(commonR.string.cache),
            subtitle = stringResource(R.string.clean_up_unused_icons_and_previews),
            // Layout
            shape = EblanShapes.middle,
            // Actions
            onClick = {
                onRefreshCacheInfo()
                showCleanCacheDialog = true
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.lock_movement),
            subtitle = stringResource(R.string.prevent_other_grid_items_from_moving),
            // State
            checked = experimentalSettings.lockMovement,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        lockMovement = !experimentalSettings.lockMovement,
                    ),
                )
            },
            onCheckedChange = { currentLockMovement ->
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        lockMovement = currentLockMovement,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.animations),
            subtitle = stringResource(R.string.enable_or_disable_animations),
            // State
            checked = experimentalSettings.animations,
            // Appearance
            shape = EblanShapes.middle,
            // Callbacks
            onClick = {
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        animations = !experimentalSettings.animations,
                    ),
                )
            },
            onCheckedChange = { currentAnimations ->
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        animations = currentAnimations,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            // Content
            title = stringResource(R.string.show_ai_features),
            subtitle = stringResource(R.string.show_or_hide_ai_features),
            // State
            checked = experimentalSettings.showAiFeatures,
            // Appearance
            shape = EblanShapes.last,
            // Callbacks
            onClick = {
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        showAiFeatures = !experimentalSettings.showAiFeatures,
                    ),
                )
            },
            onCheckedChange = { currentShowAiFeatures ->
                onUpdateExperimentalSettings(
                    experimentalSettings.copy(
                        showAiFeatures = currentShowAiFeatures,
                    ),
                )
            },
        )
    }

    if (showSyncDataDialog) {
        SyncDataDialog(
            // State
            syncData = experimentalSettings.syncData,
            // Actions
            onDismissRequest = {
                showSyncDataDialog = false
            },
            onUpdateSyncData = { currentSyncData ->
                onUpdateExperimentalSettings(experimentalSettings.copy(syncData = currentSyncData))
            },
        )
    }

    if (showCleanCacheDialog) {
        CleanCacheDialog(
            // State
            cleanCache = experimentalSettings.cleanCache,
            cacheInfo = cacheInfo,
            isCleaningUp = isCleaningUp,
            // Actions
            onDismissRequest = {
                showCleanCacheDialog = false
            },
            onUpdateCleanCache = { currentCleanCache ->
                onUpdateExperimentalSettings(experimentalSettings.copy(cleanCache = currentCleanCache))
            },
            onCleanUpCache = onCleanUpCache,
        )
    }
}

@Composable
private fun CleanCacheDialog(
    // State
    cleanCache: Boolean,
    cacheInfo: CacheInfo,
    isCleaningUp: Boolean,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onDismissRequest: () -> Unit,
    onUpdateCleanCache: (Boolean) -> Unit,
    onCleanUpCache: () -> Unit,
) {
    val context = LocalContext.current

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(commonR.string.cache),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.large),
        ) {
            SettingsSwitch(
                // Content
                title = stringResource(R.string.clean_cache),
                subtitle = stringResource(R.string.clean_cache_on_launch),
                // State
                checked = cleanCache,
                // Callbacks
                onCheckedChange = onUpdateCleanCache,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(EblanSpacing.large),
                    verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
                ) {
                    CacheSizeRow(
                        label = stringResource(R.string.total_cache),
                        size = Formatter.formatShortFileSize(context, cacheInfo.totalSize),
                    )

                    CacheSizeRow(
                        label = stringResource(R.string.can_be_freed),
                        size = Formatter.formatShortFileSize(context, cacheInfo.reclaimableSize),
                    )
                }
            }

            Text(
                text = stringResource(R.string.cache_description),
                style = MaterialTheme.typography.bodyMedium,
            )

            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !isCleaningUp && cacheInfo.reclaimableSize > 0L,
                onClick = onCleanUpCache,
            ) {
                if (isCleaningUp) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                        strokeWidth = 2.dp,
                    )

                    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))

                    Text(text = stringResource(R.string.cleaning_up))
                } else if (cacheInfo.reclaimableSize > 0L) {
                    Text(text = stringResource(R.string.clean_up))
                } else {
                    Text(text = stringResource(R.string.nothing_to_clean_up))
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
private fun CacheSizeRow(
    modifier: Modifier = Modifier,
    label: String,
    size: String,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )

        Text(
            text = size,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun SyncDataDialog(
    // State
    syncData: Boolean,
    // Layout
    modifier: Modifier = Modifier,
    // Actions
    onDismissRequest: () -> Unit,
    onUpdateSyncData: (Boolean) -> Unit,
) {
    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.warning),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.disable_background_sync_description),
            )

            SettingsSwitch(
                // Content
                title = stringResource(R.string.sync_data),
                subtitle = stringResource(R.string.keep_data_up_to_date),
                // State
                checked = syncData,
                // Callbacks
                onCheckedChange = onUpdateSyncData,
            )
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
