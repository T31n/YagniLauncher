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
package com.eblan.launcher.feature.settings.settings

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.ui.local.LocalRoleManager
import com.eblan.launcher.ui.settings.SettingsRowItem
import com.eblan.launcher.ui.settings.produceIsDefaultLauncherState
import com.eblan.launcher.common.R as commonR

@Composable
internal fun SettingsRoute(
    // Layout
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    // Navigation Actions
    onAiOrganizer: () -> Unit,
    onAppDrawer: () -> Unit,
    onExperimental: () -> Unit,
    onFinish: () -> Unit,
    onGeneral: () -> Unit,
    onGestures: () -> Unit,
    onHome: () -> Unit,
    onIcons: () -> Unit,
    onFolder: () -> Unit,
    onSearch: () -> Unit,
) {
    val showAiFeatures by viewModel.showAiFeatures.collectAsStateWithLifecycle()

    SettingsScreen(
        // Layout
        modifier = modifier,
        // State
        showAiFeatures = showAiFeatures,
        // Navigation Actions
        onAiOrganizer = onAiOrganizer,
        onAppDrawer = onAppDrawer,
        onExperimental = onExperimental,
        onFinish = onFinish,
        onGeneral = onGeneral,
        onGestures = onGestures,
        onHome = onHome,
        onIcons = onIcons,
        onFolder = onFolder,
        onSearch = onSearch,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    // Layout
    modifier: Modifier = Modifier,
    // State
    showAiFeatures: Boolean,
    // Navigation Actions
    onAiOrganizer: () -> Unit,
    onAppDrawer: () -> Unit,
    onExperimental: () -> Unit,
    onFinish: () -> Unit,
    onGeneral: () -> Unit,
    onGestures: () -> Unit,
    onHome: () -> Unit,
    onIcons: () -> Unit,
    onFolder: () -> Unit,
    onSearch: () -> Unit,
) {
    val context = LocalContext.current
    val androidRoleManagerWrapper = LocalRoleManager.current

    var shouldOpenHomeSettingsOnNextClick by remember { mutableStateOf(false) }

    val requestHomeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK &&
            !androidRoleManagerWrapper.isHomeRoleHeld()
        ) {
            shouldOpenHomeSettingsOnNextClick = true
        }
    }

    val isDefaultLauncher by produceIsDefaultLauncherState()

    BackHandler {
        onFinish()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.settings))
                },
                navigationIcon = {
                    IconButton(onClick = onFinish) {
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
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxSize()
                    .padding(EblanSpacing.large),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AlphaWarningCard()

                Spacer(modifier = Modifier.height(EblanSpacing.small))

                if (!isDefaultLauncher) {
                    SettingsRowItem(
                        // Content
                        title = stringResource(R.string.default_launcher),
                        subtitle = stringResource(R.string.choose_yagni_launcher),
                        imageVector = EblanLauncherIcons.Info,
                        // Appearance
                        shape = EblanShapes.first,
                        // Action
                        onClick = {
                            if (shouldOpenHomeSettingsOnNextClick ||
                                !androidRoleManagerWrapper.isHomeRoleAvailable()
                            ) {
                                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                            } else {
                                requestHomeRoleLauncher.launch(
                                    androidRoleManagerWrapper.createRequestHomeRoleIntent(),
                                )
                            }
                        },
                    )
                }

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.general),
                    subtitle = stringResource(R.string.themes_icon_packs),
                    imageVector = EblanLauncherIcons.Settings,
                    // Appearance
                    shape = if (!isDefaultLauncher) EblanShapes.middle else EblanShapes.first,
                    // Action
                    onClick = onGeneral,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.icons),
                    subtitle = stringResource(R.string.icons_subtitle),
                    imageVector = EblanLauncherIcons.Image,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onIcons,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.home),
                    subtitle = stringResource(R.string.grid_icon_dock_and_more),
                    imageVector = EblanLauncherIcons.Home,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onHome,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.folder),
                    subtitle = stringResource(R.string.corner_radius_background_color_and_more),
                    imageVector = EblanLauncherIcons.Folder,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onFolder,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.app_drawer),
                    subtitle = stringResource(R.string.columns_and_rows_count),
                    imageVector = EblanLauncherIcons.Apps,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onAppDrawer,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.search),
                    subtitle = stringResource(R.string.apps_shortcuts_and_more),
                    imageVector = EblanLauncherIcons.Search,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onSearch,
                )

                if (showAiFeatures) {
                    SettingsRowItem(
                        // Content
                        title = stringResource(commonR.string.ai_organizer),
                        subtitle = stringResource(R.string.ai_organizer_subtitle),
                        imageVector = EblanLauncherIcons.AutoAwesome,
                        // Appearance
                        shape = EblanShapes.middle,
                        // Action
                        onClick = onAiOrganizer,
                    )
                }

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.gestures),
                    subtitle = stringResource(R.string.swipe_gesture_actions),
                    imageVector = EblanLauncherIcons.Gesture,
                    // Appearance
                    shape = EblanShapes.middle,
                    // Action
                    onClick = onGestures,
                )

                SettingsRowItem(
                    // Content
                    title = stringResource(commonR.string.experimental),
                    subtitle = stringResource(R.string.advanced_options_for_power_users),
                    imageVector = EblanLauncherIcons.DeveloperMode,
                    // Appearance
                    shape = EblanShapes.last,
                    // Action
                    onClick = onExperimental,
                )
            }
        }
    }
}

@Composable
private fun AlphaWarningCard(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    val repoUrl = "https://github.com/JackEblan/YagniLauncher"

    val kofiUrl = "https://ko-fi.com/I3I01OJG21"

    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(EblanSpacing.extraLarge)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.large),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.thank_you_for_using_yagni_launcher_alpha),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(R.string.about_development_description),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(R.string.support_message),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(0.9f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { uriHandler.openUri(kofiUrl) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.support_on_ko_fi),
                        textAlign = TextAlign.Center,
                    )
                }

                OutlinedButton(
                    onClick = { uriHandler.openUri(repoUrl) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.star_on_github),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Text(
                text = stringResource(R.string.note_this_informational_card_will_be_removed_in_future_stable_releases),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
