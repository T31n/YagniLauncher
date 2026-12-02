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
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.AppDrawerSettings
import com.eblan.launcher.domain.model.userdata.SearchBarType
import com.eblan.launcher.domain.model.userdata.SearchSettings
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.feature.settings.search.dialog.AndroidSettingsSearchDialog
import com.eblan.launcher.feature.settings.search.dialog.AppsAndShortcutsSettingsDialog
import com.eblan.launcher.feature.settings.search.dialog.FilesSettingsDialog
import com.eblan.launcher.feature.settings.search.dialog.PeopleSettingsDialog
import com.eblan.launcher.feature.settings.search.dialog.WebSuggestionsSettingsDialog
import com.eblan.launcher.feature.settings.search.dialog.getTitle
import com.eblan.launcher.feature.settings.search.model.SearchSettingsUiState
import com.eblan.launcher.ui.settings.SettingsCategoryText
import com.eblan.launcher.ui.settings.SettingsDropdownItem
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
) {
    val context = LocalContext.current

    var showAppsAndShortcutsDialog by remember { mutableStateOf(false) }
    var showWebSuggestionsDialog by remember { mutableStateOf(false) }
    var showPeopleDialog by remember { mutableStateOf(false) }
    var showFilesDialog by remember { mutableStateOf(false) }
    var showAndroidSettingsDialog by remember { mutableStateOf(false) }
    var hasContactsPermission by remember {
        mutableStateOf(hasReadContactsPermission(context = context))
    }
    var hasVisualMediaPermission by remember {
        mutableStateOf(hasVisualMediaFilesPermission(context = context))
    }
    var hasAudioPermission by remember {
        mutableStateOf(hasAudioFilesPermission(context = context))
    }
    var pendingEnablePeopleOnPermissionResult by remember { mutableStateOf(false) }
    var enablePeopleOnResumeIfGranted by remember { mutableStateOf(false) }
    var wasContactsRationaleShownBeforeRequest by remember { mutableStateOf(false) }
    var pendingEnableFilesOnPermissionResult by remember { mutableStateOf(false) }
    var enableFilesOnResumeIfGranted by remember { mutableStateOf(false) }
    var lastRequestedFilesPermissions by remember { mutableStateOf<List<String>>(emptyList()) }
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

    val requestFilesPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val currentHasVisualMediaPermission = hasVisualMediaFilesPermission(context = context)
        val currentHasAudioPermission = hasAudioFilesPermission(context = context)
        hasVisualMediaPermission = currentHasVisualMediaPermission
        hasAudioPermission = currentHasAudioPermission

        val currentHasAnyFilesPermission =
            currentHasVisualMediaPermission || currentHasAudioPermission
        if (currentHasAnyFilesPermission) {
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
                lastRequestedFilesPermissions.any { permission ->
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                }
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

    val requestFilesPermissions: (List<String>, Boolean) -> Unit =
        { permissions, shouldEnableFilesOnGrant ->
            val activity = context.findActivity()
            lastRequestedFilesPermissions = permissions
            wasFilesRationaleShownBeforeRequest = activity != null &&
                permissions.any { permission ->
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                }
            pendingEnableFilesOnPermissionResult = shouldEnableFilesOnGrant
            requestFilesPermissionsLauncher.launch(permissions.toTypedArray())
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

        val currentHasVisualMediaPermission = hasVisualMediaFilesPermission(context = context)
        val currentHasAudioPermission = hasAudioFilesPermission(context = context)
        hasVisualMediaPermission = currentHasVisualMediaPermission
        hasAudioPermission = currentHasAudioPermission
        val currentHasAnyFilesPermission =
            currentHasVisualMediaPermission || currentHasAudioPermission
        if (currentHasAnyFilesPermission && enableFilesOnResumeIfGranted) {
            enableFilesOnResumeIfGranted = false
            onUpdateSearchSettings(
                searchSettings.copy(enableFiles = true),
            )
        } else if (!currentHasAnyFilesPermission) {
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
            title = stringResource(R.string.search_bar_type),
            options = SearchBarType.entries,
            selected = appDrawerSettings.searchBarType,
            label = { currentSearchBarType ->
                currentSearchBarType.getTitle()
            },
            shape = EblanShapes.first,
            onSelectedChange = { currentSearchBarType ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(searchBarType = currentSearchBarType),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.show_keyboard),
            subtitle = stringResource(R.string.show_keyboard_when_app_drawer_opens),
            checked = appDrawerSettings.showKeyboard,
            shape = EblanShapes.middle,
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
            shape = EblanShapes.last,
            onCheckedChange = { currentFuzzySearch ->
                onUpdateAppDrawerSettings(
                    appDrawerSettings.copy(
                        fuzzySearch = currentFuzzySearch,
                    ),
                )
            },
        )

        SettingsCategoryText(text = stringResource(R.string.search_sources))

        SettingsTwoTargetSwitchItem(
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

        SettingsTwoTargetSwitchItem(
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

        SettingsTwoTargetSwitchItem(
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

        val hasAnyFilesPermission = hasVisualMediaPermission || hasAudioPermission

        SettingsTwoTargetSwitchItem(
            title = stringResource(R.string.files),
            subtitle = if (hasAnyFilesPermission) {
                stringResource(R.string.files_summary, searchSettings.maxFileResults)
            } else {
                stringResource(R.string.media_permission_required)
            },
            checked = searchSettings.enableFiles && hasAnyFilesPermission,
            shape = EblanShapes.middle,
            imageVector = EblanLauncherIcons.Description,
            onClick = { showFilesDialog = true },
            onCheckedChange = { currentEnableFiles ->
                if (currentEnableFiles && !hasAnyFilesPermission) {
                    requestFilesPermissions(
                        getRequiredFilePermissions(
                            enableVisualMediaFiles = searchSettings.enableVisualMediaFiles,
                            enableAudioFiles = searchSettings.enableAudioFiles,
                        ),
                        true,
                    )
                } else {
                    onUpdateSearchSettings(
                        searchSettings.copy(
                            enableFiles = currentEnableFiles,
                        ),
                    )
                }
            },
        )

        SettingsTwoTargetSwitchItem(
            title = stringResource(R.string.android_settings),
            subtitle = stringResource(
                R.string.android_settings_summary,
                searchSettings.maxAndroidSettingsResults,
            ),
            checked = searchSettings.enableAndroidSettings,
            shape = EblanShapes.last,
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
            enableVisualMediaFiles = searchSettings.enableVisualMediaFiles,
            enableAudioFiles = searchSettings.enableAudioFiles,
            hasVisualMediaPermission = hasVisualMediaPermission,
            hasAudioPermission = hasAudioPermission,
            maxFileResults = searchSettings.maxFileResults,
            onRequestVisualMediaPermission = {
                requestFilesPermissions(
                    getVisualMediaPermissions(),
                    false,
                )
            },
            onRequestAudioPermission = {
                requestFilesPermissions(
                    getAudioPermissions(),
                    false,
                )
            },
            onDismissRequest = { showFilesDialog = false },
            onUpdateFilesSettings = {
                    currentEnableVisualMediaFiles,
                    currentEnableAudioFiles,
                    currentMaxFileResults,
                ->
                onUpdateSearchSettings(
                    searchSettings.copy(
                        enableVisualMediaFiles = currentEnableVisualMediaFiles,
                        enableAudioFiles = currentEnableAudioFiles,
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
}

@Composable
private fun SettingsTwoTargetSwitchItem(
    // Content
    title: String,
    subtitle: String,
    imageVector: ImageVector,
    // State
    checked: Boolean,
    // Appearance
    shape: Shape,
    modifier: Modifier = Modifier,
    // Callbacks
    onClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onClick)
                    .padding(
                        start = EblanSpacing.large,
                        top = EblanSpacing.large,
                        end = EblanSpacing.medium,
                        bottom = EblanSpacing.large,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                )

                Spacer(modifier = Modifier.width(20.dp))

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            VerticalDivider(
                modifier = Modifier.padding(vertical = EblanSpacing.medium),
            )

            Box(
                modifier = Modifier.padding(horizontal = EblanSpacing.large),
                contentAlignment = Alignment.Center,
            ) {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    thumbContent = {
                        Icon(
                            imageVector = if (checked) EblanLauncherIcons.Done else EblanLauncherIcons.Close,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchBarType.getTitle(): String = when (this) {
    SearchBarType.Top -> stringResource(uiR.string.top)
    SearchBarType.Bottom -> stringResource(uiR.string.bottom)
    SearchBarType.None -> stringResource(commonR.string.none)
}

private fun hasReadContactsPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.READ_CONTACTS,
) == PackageManager.PERMISSION_GRANTED

private fun hasVisualMediaFilesPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
        isPermissionGranted(context = context, permission = Manifest.permission.READ_MEDIA_IMAGES) ||
            isPermissionGranted(context = context, permission = Manifest.permission.READ_MEDIA_VIDEO) ||
            isPermissionGranted(
                context = context,
                permission = Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
    }

    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        isPermissionGranted(context = context, permission = Manifest.permission.READ_MEDIA_IMAGES) ||
            isPermissionGranted(context = context, permission = Manifest.permission.READ_MEDIA_VIDEO)
    }

    else -> {
        isPermissionGranted(context = context, permission = Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun hasAudioFilesPermission(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    isPermissionGranted(context = context, permission = Manifest.permission.READ_MEDIA_AUDIO)
} else {
    isPermissionGranted(context = context, permission = Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun isPermissionGranted(
    context: Context,
    permission: String,
): Boolean = ContextCompat.checkSelfPermission(
    context,
    permission,
) == PackageManager.PERMISSION_GRANTED

private fun getVisualMediaPermissions(): List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    listOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
} else {
    listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun getAudioPermissions(): List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    listOf(Manifest.permission.READ_MEDIA_AUDIO)
} else {
    listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun getRequiredFilePermissions(
    enableVisualMediaFiles: Boolean,
    enableAudioFiles: Boolean,
): List<String> {
    val permissions = LinkedHashSet<String>()
    if (enableVisualMediaFiles || !enableAudioFiles) {
        permissions += getVisualMediaPermissions()
    }
    if (enableAudioFiles) {
        permissions += getAudioPermissions()
    }
    return permissions.toList()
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
