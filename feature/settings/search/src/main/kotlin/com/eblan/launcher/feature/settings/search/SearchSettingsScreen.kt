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
package com.eblan.launcher.feature.settings.search

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.SearchBarPosition
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.feature.settings.search.model.SearchSettingsUiState
import com.eblan.launcher.ui.settings.LabeledSlider
import com.eblan.launcher.ui.settings.SettingsCategoryText
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsSwitch
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.common.R as commonR
import com.eblan.launcher.ui.R as uiR

@Composable
internal fun SearchSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SearchSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val searchSettingsUiState by viewModel.searchSettingsUiState.collectAsStateWithLifecycle()

    SearchSettingsScreen(
        modifier = modifier,
        searchSettingsUiState = searchSettingsUiState,
        onNavigateUp = onNavigateUp,
        onUpdateSearchSettings = viewModel::updateSearchSettings,
        onUpdateAppDrawerSettings = viewModel::updateAppDrawerSettings,
        onClearSearchHistory = viewModel::clearSearchHistory,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchSettingsScreen(
    modifier: Modifier = Modifier,
    searchSettingsUiState: SearchSettingsUiState,
    onNavigateUp: () -> Unit,
    onUpdateSearchSettings: (SearchSettings) -> Unit,
    onUpdateAppDrawerSettings: (AppDrawerSettings) -> Unit,
    onClearSearchHistory: () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.search))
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
            if (searchSettingsUiState is SearchSettingsUiState.Success) {
                Success(
                    searchSettings = searchSettingsUiState.searchSettings,
                    appDrawerSettings = searchSettingsUiState.appDrawerSettings,
                    onUpdateSearchSettings = onUpdateSearchSettings,
                    onUpdateAppDrawerSettings = onUpdateAppDrawerSettings,
                    onClearSearchHistory = onClearSearchHistory,
                )
            }
        }
    }
}

@Composable
private fun Success(
    modifier: Modifier = Modifier,
    searchSettings: SearchSettings,
    appDrawerSettings: AppDrawerSettings,
    onUpdateSearchSettings: (SearchSettings) -> Unit,
    onUpdateAppDrawerSettings: (AppDrawerSettings) -> Unit,
    onClearSearchHistory: () -> Unit,
) {
    val context = LocalContext.current

    var showAppsAndShortcutsDialog by remember { mutableStateOf(false) }
    var showWebSuggestionsDialog by remember { mutableStateOf(false) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var showFilesDialog by remember { mutableStateOf(false) }
    var showAndroidSettingsDialog by remember { mutableStateOf(false) }
    var showSearchHistoryDialog by remember { mutableStateOf(false) }
    var hasContactsPermission by remember {
        mutableStateOf(hasReadContactsPermission(context = context))
    }
    var hasFilesPermission by remember {
        mutableStateOf(hasAllFilesAccessPermission(context = context))
    }
    var pendingEnablePeopleOnPermissionResult by remember { mutableStateOf(false) }
    var enablePeopleOnResumeIfGranted by remember { mutableStateOf(false) }
    var wasContactsRationaleShownBeforeRequest by remember { mutableStateOf(false) }
    var pendingEnableFilesOnPermissionResult by remember { mutableStateOf(false) }
    var enableFilesOnResumeIfGranted by remember { mutableStateOf(false) }
    var wasFilesRationaleShownBeforeRequest by remember { mutableStateOf(false) }

    val requestContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        hasContactsPermission = isGranted

        if (isGranted) {
            if (pendingEnablePeopleOnPermissionResult) {
                onUpdateSearchSettings(
                    searchSettings.copy(enablePeople = true),
                )
            }
            pendingEnablePeopleOnPermissionResult = false
            enablePeopleOnResumeIfGranted = false
        } else {
            val activity = context.findActivity()
            val canShowRationaleAfter = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.READ_CONTACTS,
                )
            if (!wasContactsRationaleShownBeforeRequest && !canShowRationaleAfter) {
                enablePeopleOnResumeIfGranted = pendingEnablePeopleOnPermissionResult
                openAppDetailsSettings(context = context)
            }
            pendingEnablePeopleOnPermissionResult = false
        }
    }

    val requestLegacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        hasFilesPermission = isGranted

        if (isGranted) {
            if (pendingEnableFilesOnPermissionResult) {
                onUpdateSearchSettings(
                    searchSettings.copy(enableFiles = true),
                )
            }
            pendingEnableFilesOnPermissionResult = false
            enableFilesOnResumeIfGranted = false
        } else {
            val activity = context.findActivity()
            val canShowRationaleAfter = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                )
            if (!wasFilesRationaleShownBeforeRequest && !canShowRationaleAfter) {
                enableFilesOnResumeIfGranted = pendingEnableFilesOnPermissionResult
                openAppDetailsSettings(context = context)
            }
            pendingEnableFilesOnPermissionResult = false
        }
    }

    val requestContactsPermission: (Boolean) -> Unit = { shouldEnablePeopleOnGrant ->
        val activity = context.findActivity()
        wasContactsRationaleShownBeforeRequest = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CONTACTS,
            )
        pendingEnablePeopleOnPermissionResult = shouldEnablePeopleOnGrant
        requestContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    val requestFilesPermission: (Boolean) -> Unit = { shouldEnableFilesOnGrant ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            enableFilesOnResumeIfGranted = shouldEnableFilesOnGrant
            openAllFilesAccessSettings(context = context)
        } else {
            val activity = context.findActivity()
            wasFilesRationaleShownBeforeRequest = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                )
            pendingEnableFilesOnPermissionResult = shouldEnableFilesOnGrant
            requestLegacyStoragePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val currentHasContactsPermission = hasReadContactsPermission(context = context)
        hasContactsPermission = currentHasContactsPermission
        if (currentHasContactsPermission && enablePeopleOnResumeIfGranted) {
            enablePeopleOnResumeIfGranted = false
            onUpdateSearchSettings(
                searchSettings.copy(enablePeople = true),
            )
        } else if (!currentHasContactsPermission) {
            enablePeopleOnResumeIfGranted = false
        }

        val currentHasFilesPermission = hasAllFilesAccessPermission(context = context)
        hasFilesPermission = currentHasFilesPermission
        if (currentHasFilesPermission && enableFilesOnResumeIfGranted) {
            enableFilesOnResumeIfGranted = false
            onUpdateSearchSettings(
                searchSettings.copy(enableFiles = true),
            )
        } else if (!currentHasFilesPermission) {
            enableFilesOnResumeIfGranted = false
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsDropdownItem(
            title = stringResource(R.string.search_bar_position),
            options = SearchBarPosition.entries,
            selected = appDrawerSettings.searchBarPosition,
            label = { currentSearchBarPosition ->
                currentSearchBarPosition.getTitle()
            },
            shape = EblanShapes.first,
            onSelectedChange = { currentSearchBarPosition ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(searchBarPosition = currentSearchBarPosition),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.show_keyboard),
            subtitle = stringResource(R.string.show_keyboard_when_app_drawer_opens),
            checked = appDrawerSettings.showKeyboard,
            shape = EblanShapes.middle,
            onClick = {
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        showKeyboard = !appDrawerSettings.showKeyboard,
                    ),
                )
            },
            onCheckedChange = { currentShowKeyboard ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        showKeyboard = currentShowKeyboard,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.quick_launch_on_enter),
            subtitle = stringResource(R.string.launch_top_result_when_pressing_enter),
            checked = searchSettings.quickLaunchOnEnter,
            shape = EblanShapes.middle,
            onClick = {
                onUpdateSearchSettings(
                    searchSettings.copy(
                        quickLaunchOnEnter = !searchSettings.quickLaunchOnEnter,
                    ),
                )
            },
            onCheckedChange = { currentQuickLaunchOnEnter ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        quickLaunchOnEnter = currentQuickLaunchOnEnter,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.fuzzy_search),
            subtitle = stringResource(R.string.find_apps_even_with_typos_or_accented_characters),
            checked = appDrawerSettings.fuzzySearch,
            shape = EblanShapes.middle,
            onClick = {
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        fuzzySearch = !appDrawerSettings.fuzzySearch,
                    ),
                )
            },
            onCheckedChange = { currentFuzzySearch ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        fuzzySearch = currentFuzzySearch,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.recent_apps),
            subtitle = stringResource(R.string.show_recently_launched_apps_when_search_is_empty),
            checked = searchSettings.enableRecentApps,
            shape = EblanShapes.last,
            onClick = {
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableRecentApps = !searchSettings.enableRecentApps,
                    ),
                )
            },
            onCheckedChange = { currentEnableRecentApps ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableRecentApps = currentEnableRecentApps,
                    ),
                )
            },
        )

        SettingsCategoryText(text = stringResource(R.string.search_sources))

        SettingsSwitchItem(
            title = stringResource(R.string.apps_and_shortcuts),
            subtitle = if (searchSettings.enableShortcuts) {
                stringResource(R.string.apps_and_shortcuts_summary_on, searchSettings.maxAppResults)
            } else {
                stringResource(R.string.apps_and_shortcuts_summary_off, searchSettings.maxAppResults)
            },
            checked = searchSettings.enableAppsAndShortcuts,
            shape = EblanShapes.first,
            imageVector = EblanLauncherIcons.Apps,
            onClick = { showAppsAndShortcutsDialog = true },
            onCheckedChange = { currentEnableAppsAndShortcuts ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableAppsAndShortcuts = currentEnableAppsAndShortcuts,
                    ),
                )
            },
        )

        val webSearchProviderTitle = if (
            searchSettings.webSearchProviderType == WebSearchProviderType.Custom &&
            searchSettings.customWebSearchName.isNotBlank()
        ) {
            searchSettings.customWebSearchName
        } else {
            searchSettings.webSearchProviderType.getTitle()
        }

        SettingsSwitchItem(
            title = stringResource(R.string.web_suggestions),
            subtitle = stringResource(
                R.string.web_suggestions_summary,
                webSearchProviderTitle,
                searchSettings.maxWebSuggestionResults,
            ),
            checked = searchSettings.enableWebSuggestions,
            shape = EblanShapes.middle,
            imageVector = EblanLauncherIcons.Public,
            onClick = { showWebSuggestionsDialog = true },
            onCheckedChange = { currentEnableWebSuggestions ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableWebSuggestions = currentEnableWebSuggestions,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.people),
            subtitle = if (hasContactsPermission) {
                stringResource(R.string.people_summary, searchSettings.maxPeopleResults)
            } else {
                stringResource(R.string.contacts_permission_required)
            },
            checked = searchSettings.enablePeople && hasContactsPermission,
            shape = EblanShapes.middle,
            imageVector = EblanLauncherIcons.Person,
            onClick = { showPeopleDialog = true },
            onCheckedChange = { currentEnablePeople ->
                if (currentEnablePeople && !hasContactsPermission) {
                    requestContactsPermission(true)
                } else {
                    onUpdateSearchSettings(
                        searchSettings.copy(
                            enablePeople = currentEnablePeople,
                        ),
                    )
                }
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.files),
            subtitle = if (hasFilesPermission) {
                stringResource(R.string.files_summary, searchSettings.maxFileResults)
            } else {
                stringResource(R.string.files_permission_required)
            },
            checked = searchSettings.enableFiles && hasFilesPermission,
            shape = EblanShapes.middle,
            imageVector = EblanLauncherIcons.Description,
            onClick = { showFilesDialog = true },
            onCheckedChange = { currentEnableFiles ->
                if (currentEnableFiles && !hasFilesPermission) {
                    requestFilesPermission(true)
                } else {
                    onUpdateSearchSettings(
                        searchSettings.copy(
                            enableFiles = currentEnableFiles,
                        ),
                    )
                }
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.android_settings),
            subtitle = stringResource(
                R.string.android_settings_summary,
                searchSettings.maxAndroidSettingsResults,
            ),
            checked = searchSettings.enableAndroidSettings,
            shape = EblanShapes.middle,
            imageVector = EblanLauncherIcons.Settings,
            onClick = { showAndroidSettingsDialog = true },
            onCheckedChange = { currentEnableAndroidSettings ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableAndroidSettings = currentEnableAndroidSettings,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.search_history),
            subtitle = stringResource(
                R.string.search_history_summary,
                searchSettings.maxSearchHistoryItems,
            ),
            checked = searchSettings.enableSearchHistory,
            shape = EblanShapes.last,
            imageVector = EblanLauncherIcons.History,
            onClick = { showSearchHistoryDialog = true },
            onCheckedChange = { currentEnableSearchHistory ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableSearchHistory = currentEnableSearchHistory,
                    ),
                )
            },
        )
    }

    if (showAppsAndShortcutsDialog) {
        AppsAndShortcutsSettingsDialog(
            enableShortcuts = searchSettings.enableShortcuts,
            maxAppResults = searchSettings.maxAppResults,
            onDismissRequest = { showAppsAndShortcutsDialog = false },
            onUpdateAppsAndShortcutsSettings = { currentEnableShortcuts, currentMaxAppResults ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableShortcuts = currentEnableShortcuts,
                        maxAppResults = currentMaxAppResults,
                    ),
                )
            },
        )
    }

    if (showWebSuggestionsDialog) {
        WebSuggestionsSettingsDialog(
            webSearchProviderType = searchSettings.webSearchProviderType,
            customWebSearchName = searchSettings.customWebSearchName,
            customWebSearchUrl = searchSettings.customWebSearchUrl,
            customWebSuggestionsUrl = searchSettings.customWebSuggestionsUrl,
            maxWebSuggestionResults = searchSettings.maxWebSuggestionResults,
            webSuggestionTimeoutMillis = searchSettings.webSuggestionTimeoutMillis,
            onDismissRequest = { showWebSuggestionsDialog = false },
            onUpdateWebSuggestionsSettings = {
                    currentWebSearchProviderType,
                    currentCustomWebSearchName,
                    currentCustomWebSearchUrl,
                    currentCustomWebSuggestionsUrl,
                    currentMaxWebSuggestionResults,
                    currentWebSuggestionTimeoutMillis,
                ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        webSearchProviderType = currentWebSearchProviderType,
                        customWebSearchName = currentCustomWebSearchName,
                        customWebSearchUrl = currentCustomWebSearchUrl,
                        customWebSuggestionsUrl = currentCustomWebSuggestionsUrl,
                        maxWebSuggestionResults = currentMaxWebSuggestionResults,
                        webSuggestionTimeoutMillis = currentWebSuggestionTimeoutMillis,
                    ),
                )
            },
        )
    }

    if (showPeopleDialog) {
        PeopleSettingsDialog(
            hasContactsPermission = hasContactsPermission,
            maxPeopleResults = searchSettings.maxPeopleResults,
            onRequestContactsPermission = {
                requestContactsPermission(false)
            },
            onDismissRequest = { showPeopleDialog = false },
            onUpdatePeopleSettings = { currentMaxPeopleResults ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        maxPeopleResults = currentMaxPeopleResults,
                    ),
                )
            },
        )
    }

    if (showFilesDialog) {
        FilesSettingsDialog(
            hasFilesPermission = hasFilesPermission,
            maxFileResults = searchSettings.maxFileResults,
            onRequestFilesPermission = {
                requestFilesPermission(false)
            },
            onDismissRequest = { showFilesDialog = false },
            onUpdateFilesSettings = { currentMaxFileResults ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        maxFileResults = currentMaxFileResults,
                    ),
                )
            },
        )
    }

    if (showAndroidSettingsDialog) {
        AndroidSettingsSearchDialog(
            maxAndroidSettingsResults = searchSettings.maxAndroidSettingsResults,
            onDismissRequest = { showAndroidSettingsDialog = false },
            onUpdateAndroidSettingsSearch = { currentMaxAndroidSettingsResults ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        maxAndroidSettingsResults = currentMaxAndroidSettingsResults,
                    ),
                )
            },
        )
    }

    if (showSearchHistoryDialog) {
        SearchHistorySettingsDialog(
            maxSearchHistoryItems = searchSettings.maxSearchHistoryItems,
            onClearSearchHistory = onClearSearchHistory,
            onDismissRequest = { showSearchHistoryDialog = false },
            onUpdateSearchHistorySettings = { currentMaxSearchHistoryItems ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        maxSearchHistoryItems = currentMaxSearchHistoryItems,
                    ),
                )
            },
        )
    }
}

@Composable
private fun SearchBarPosition.getTitle(): String = when (this) {
    SearchBarPosition.Top -> stringResource(uiR.string.top)
    SearchBarPosition.Bottom -> stringResource(uiR.string.bottom)
    SearchBarPosition.None -> stringResource(commonR.string.none)
}

@Composable
private fun AndroidSettingsSearchDialog(
    maxAndroidSettingsResults: Int,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateAndroidSettingsSearch: (maxAndroidSettingsResults: Int) -> Unit,
) {
    var currentMaxAndroidSettingsResults by remember(maxAndroidSettingsResults) {
        mutableIntStateOf(
            maxAndroidSettingsResults.coerceIn(
                MAX_ANDROID_SETTINGS_RESULTS_RANGE.first,
                MAX_ANDROID_SETTINGS_RESULTS_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.android_settings),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.max_android_settings_results),
            value = currentMaxAndroidSettingsResults,
            valueRange = MAX_ANDROID_SETTINGS_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxAndroidSettingsResults = value
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateAndroidSettingsSearch(currentMaxAndroidSettingsResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun AppsAndShortcutsSettingsDialog(
    enableShortcuts: Boolean,
    maxAppResults: Int,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateAppsAndShortcutsSettings: (
        enableShortcuts: Boolean,
        maxAppResults: Int,
    ) -> Unit,
) {
    var currentEnableShortcuts by remember(enableShortcuts) {
        mutableStateOf(enableShortcuts)
    }
    var currentMaxAppResults by remember(maxAppResults) {
        mutableIntStateOf(
            maxAppResults.coerceIn(MAX_APP_RESULTS_RANGE.first, MAX_APP_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.apps_and_shortcuts),
            style = MaterialTheme.typography.titleLarge,
        )

        SettingsSwitch(
            title = stringResource(R.string.app_shortcuts),
            subtitle = stringResource(R.string.include_matching_app_shortcuts_in_search_results),
            checked = currentEnableShortcuts,
            onCheckedChange = { checked ->
                currentEnableShortcuts = checked
            },
        )

        LabeledSlider(
            label = stringResource(R.string.max_app_results),
            value = currentMaxAppResults,
            valueRange = MAX_APP_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxAppResults = value
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateAppsAndShortcutsSettings(currentEnableShortcuts, currentMaxAppResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun FilesSettingsDialog(
    hasFilesPermission: Boolean,
    maxFileResults: Int,
    modifier: Modifier = Modifier,
    onRequestFilesPermission: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdateFilesSettings: (maxFileResults: Int) -> Unit,
) {
    var currentMaxFileResults by remember(maxFileResults) {
        mutableIntStateOf(
            maxFileResults.coerceIn(MAX_FILE_RESULTS_RANGE.first, MAX_FILE_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.files),
            style = MaterialTheme.typography.titleLarge,
        )

        if (hasFilesPermission) {
            Text(
                text = stringResource(R.string.files_permission_granted),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                text = stringResource(R.string.files_permission_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )

            FilledTonalButton(
                onClick = onRequestFilesPermission,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.grant_permission))
            }
        }

        LabeledSlider(
            label = stringResource(R.string.max_file_results),
            value = currentMaxFileResults,
            valueRange = MAX_FILE_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxFileResults = value
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdateFilesSettings(currentMaxFileResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun PeopleSettingsDialog(
    hasContactsPermission: Boolean,
    maxPeopleResults: Int,
    modifier: Modifier = Modifier,
    onRequestContactsPermission: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdatePeopleSettings: (maxPeopleResults: Int) -> Unit,
) {
    var currentMaxPeopleResults by remember(maxPeopleResults) {
        mutableIntStateOf(
            maxPeopleResults.coerceIn(MAX_PEOPLE_RESULTS_RANGE.first, MAX_PEOPLE_RESULTS_RANGE.last),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.people),
            style = MaterialTheme.typography.titleLarge,
        )

        if (hasContactsPermission) {
            Text(
                text = stringResource(R.string.contacts_permission_granted),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                text = stringResource(R.string.contacts_permission_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )

            FilledTonalButton(
                onClick = onRequestContactsPermission,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.grant_permission))
            }
        }

        LabeledSlider(
            label = stringResource(R.string.max_people_results),
            value = currentMaxPeopleResults,
            valueRange = MAX_PEOPLE_RESULTS_RANGE,
            onValueChange = { value ->
                currentMaxPeopleResults = value
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                onClick = {
                    onUpdatePeopleSettings(currentMaxPeopleResults)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun SearchHistorySettingsDialog(
    maxSearchHistoryItems: Int,
    modifier: Modifier = Modifier,
    onClearSearchHistory: () -> Unit,
    onDismissRequest: () -> Unit,
    onUpdateSearchHistorySettings: (maxSearchHistoryItems: Int) -> Unit,
) {
    var currentMaxSearchHistoryItems by remember(maxSearchHistoryItems) {
        mutableIntStateOf(
            maxSearchHistoryItems.coerceIn(
                MAX_SEARCH_HISTORY_ITEMS_RANGE.first,
                MAX_SEARCH_HISTORY_ITEMS_RANGE.last,
            ),
        )
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.search_history),
            style = MaterialTheme.typography.titleLarge,
        )

        LabeledSlider(
            label = stringResource(R.string.max_search_history_items),
            value = currentMaxSearchHistoryItems,
            valueRange = MAX_SEARCH_HISTORY_ITEMS_RANGE,
            onValueChange = { value ->
                currentMaxSearchHistoryItems = value
            },
        )

        OutlinedButton(
            onClick = onClearSearchHistory,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.clear_search_history))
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
                    onUpdateSearchHistorySettings(currentMaxSearchHistoryItems)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

@Composable
private fun WebSuggestionsSettingsDialog(
    webSearchProviderType: WebSearchProviderType,
    customWebSearchName: String,
    customWebSearchUrl: String,
    customWebSuggestionsUrl: String,
    maxWebSuggestionResults: Int,
    webSuggestionTimeoutMillis: Int,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateWebSuggestionsSettings: (
        webSearchProviderType: WebSearchProviderType,
        customWebSearchName: String,
        customWebSearchUrl: String,
        customWebSuggestionsUrl: String,
        maxWebSuggestionResults: Int,
        webSuggestionTimeoutMillis: Int,
    ) -> Unit,
) {
    var currentWebSearchProviderType by remember(webSearchProviderType) {
        mutableStateOf(webSearchProviderType)
    }
    var currentCustomWebSearchName by remember(customWebSearchName) {
        mutableStateOf(customWebSearchName)
    }
    var currentCustomWebSearchUrl by remember(customWebSearchUrl) {
        mutableStateOf(customWebSearchUrl)
    }
    var currentCustomWebSuggestionsUrl by remember(customWebSuggestionsUrl) {
        mutableStateOf(customWebSuggestionsUrl)
    }
    var currentMaxWebSuggestionResults by remember(maxWebSuggestionResults) {
        mutableIntStateOf(
            maxWebSuggestionResults.coerceIn(
                MAX_WEB_SUGGESTION_RESULTS_RANGE.first,
                MAX_WEB_SUGGESTION_RESULTS_RANGE.last,
            ),
        )
    }
    var currentWebSuggestionTimeoutMillis by remember(webSuggestionTimeoutMillis) {
        mutableIntStateOf(
            webSuggestionTimeoutMillis.coerceIn(
                WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE.first,
                WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE.last,
            ),
        )
    }
    var isProviderDropdownExpanded by remember { mutableStateOf(false) }

    val trimmedCustomWebSearchUrl = currentCustomWebSearchUrl.trim()
    val trimmedCustomWebSuggestionsUrl = currentCustomWebSuggestionsUrl.trim()
    val isCustomWebSearchUrlError =
        currentWebSearchProviderType == WebSearchProviderType.Custom &&
            trimmedCustomWebSearchUrl.isNotEmpty() &&
            !trimmedCustomWebSearchUrl.startsWith("https://")
    val isCustomWebSuggestionsUrlError =
        currentWebSearchProviderType == WebSearchProviderType.Custom &&
            trimmedCustomWebSuggestionsUrl.isNotEmpty() &&
            !trimmedCustomWebSuggestionsUrl.startsWith("https://")

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.web_suggestions),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isProviderDropdownExpanded = true }
                    .padding(vertical = EblanSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.web_search_provider),
                    style = MaterialTheme.typography.titleMedium,
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentWebSearchProviderType.getTitle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        Icon(
                            imageVector = EblanLauncherIcons.ArrowDropDown,
                            contentDescription = null,
                        )
                    }

                    DropdownMenu(
                        expanded = isProviderDropdownExpanded,
                        onDismissRequest = { isProviderDropdownExpanded = false },
                    ) {
                        WebSearchProviderType.entries.forEach { currentOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(text = currentOption.getTitle())
                                },
                                onClick = {
                                    isProviderDropdownExpanded = false
                                    currentWebSearchProviderType = currentOption
                                },
                                trailingIcon = if (currentOption == currentWebSearchProviderType) {
                                    {
                                        Icon(
                                            imageVector = EblanLauncherIcons.Done,
                                            contentDescription = null,
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }

            if (currentWebSearchProviderType == WebSearchProviderType.Custom) {
                OutlinedTextField(
                    value = currentCustomWebSearchName,
                    onValueChange = { updatedCustomWebSearchName ->
                        currentCustomWebSearchName = updatedCustomWebSearchName
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_search_name))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = currentCustomWebSearchUrl,
                    onValueChange = { updatedCustomWebSearchUrl ->
                        currentCustomWebSearchUrl = updatedCustomWebSearchUrl
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_search_url))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.custom_web_search_url_placeholder))
                    },
                    isError = isCustomWebSearchUrlError,
                    supportingText = if (isCustomWebSearchUrlError) {
                        {
                            Text(text = stringResource(R.string.custom_web_url_https_error))
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = currentCustomWebSuggestionsUrl,
                    onValueChange = { updatedCustomWebSuggestionsUrl ->
                        currentCustomWebSuggestionsUrl = updatedCustomWebSuggestionsUrl
                    },
                    label = {
                        Text(text = stringResource(R.string.custom_web_suggestions_url))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.custom_web_suggestions_url_placeholder))
                    },
                    isError = isCustomWebSuggestionsUrlError,
                    supportingText = if (isCustomWebSuggestionsUrlError) {
                        {
                            Text(text = stringResource(R.string.custom_web_url_https_error))
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LabeledSlider(
                label = stringResource(R.string.max_web_suggestion_results),
                value = currentMaxWebSuggestionResults,
                valueRange = MAX_WEB_SUGGESTION_RESULTS_RANGE,
                onValueChange = { updatedMaxWebSuggestionResults ->
                    currentMaxWebSuggestionResults = updatedMaxWebSuggestionResults
                },
            )

            LabeledSlider(
                label = stringResource(R.string.web_suggestion_timeout),
                value = currentWebSuggestionTimeoutMillis,
                valueRange = WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE,
                step = WEB_SUGGESTION_TIMEOUT_STEP,
                valueLabel = { timeoutMillis ->
                    "$timeoutMillis ms"
                },
                onValueChange = { updatedWebSuggestionTimeoutMillis ->
                    currentWebSuggestionTimeoutMillis = updatedWebSuggestionTimeoutMillis
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                enabled = !isCustomWebSearchUrlError && !isCustomWebSuggestionsUrlError,
                onClick = {
                    onUpdateWebSuggestionsSettings(
                        currentWebSearchProviderType,
                        currentCustomWebSearchName.trim(),
                        trimmedCustomWebSearchUrl,
                        trimmedCustomWebSuggestionsUrl,
                        currentMaxWebSuggestionResults,
                        currentWebSuggestionTimeoutMillis,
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
private fun WebSearchProviderType.getTitle(): String = when (this) {
    WebSearchProviderType.Google -> stringResource(R.string.web_search_provider_google)
    WebSearchProviderType.DuckDuckGo -> stringResource(R.string.web_search_provider_duckduckgo)
    WebSearchProviderType.Startpage -> stringResource(R.string.web_search_provider_startpage)
    WebSearchProviderType.StartpageEu -> stringResource(R.string.web_search_provider_startpage_eu)
    WebSearchProviderType.Kagi -> stringResource(R.string.web_search_provider_kagi)
    WebSearchProviderType.Custom -> stringResource(R.string.web_search_provider_custom)
}

private fun hasReadContactsPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.READ_CONTACTS,
) == PackageManager.PERMISSION_GRANTED

private fun hasAllFilesAccessPermission(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    Environment.isExternalStorageManager()
} else {
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Ignore when no settings activity can handle the intent.
    }
}

private fun openAllFilesAccessSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return

    val appIntent = Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.fromParts("package", context.packageName, null),
    )
    try {
        context.startActivity(appIntent)
    } catch (_: ActivityNotFoundException) {
        val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        try {
            context.startActivity(fallbackIntent)
        } catch (_: ActivityNotFoundException) {
            // Ignore when no settings activity can handle the intent.
        }
    }
}

private val MAX_ANDROID_SETTINGS_RESULTS_RANGE = 2..10
private val MAX_APP_RESULTS_RANGE = 2..20
private val MAX_FILE_RESULTS_RANGE = 2..10
private val MAX_PEOPLE_RESULTS_RANGE = 2..10
private val MAX_SEARCH_HISTORY_ITEMS_RANGE = 2..10
private val MAX_WEB_SUGGESTION_RESULTS_RANGE = 2..10
private val WEB_SUGGESTION_TIMEOUT_MILLIS_RANGE =
    SearchSettings.MIN_WEB_SUGGESTION_TIMEOUT_MILLIS..SearchSettings.MAX_WEB_SUGGESTION_TIMEOUT_MILLIS
private const val WEB_SUGGESTION_TIMEOUT_STEP = 250
