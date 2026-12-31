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
package com.eblan.launcher.feature.settings.general

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.userdata.ColorSchemeContrastPreset
import com.eblan.launcher.domain.model.userdata.ColorSchemePaletteStyle
import com.eblan.launcher.domain.model.userdata.ColorSource
import com.eblan.launcher.domain.model.userdata.GeneralSettings
import com.eblan.launcher.domain.model.userdata.Theme
import com.eblan.launcher.feature.settings.general.model.GeneralSettingsUiState
import com.eblan.launcher.ui.dialog.ColorPickerDialog
import com.eblan.launcher.ui.local.LocalAndroidCustomFontWrapper
import com.eblan.launcher.ui.local.LocalLocaleWrapper
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.ui.settings.produceIsNotificationAccessGrantedState
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import com.eblan.launcher.common.R as commonR

@Composable
internal fun GeneralSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: GeneralSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val generalSettingsUiState by viewModel.generalSettingsUiState.collectAsStateWithLifecycle()

    GeneralSettingsScreen(
        generalSettingsUiState = generalSettingsUiState,
        modifier = modifier,
        onNavigateUp = onNavigateUp,
        onUpdateGeneralSettings = viewModel::updateGeneralSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeneralSettingsScreen(
    generalSettingsUiState: GeneralSettingsUiState,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit,
    onUpdateGeneralSettings: (GeneralSettings) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.general))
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
            if (generalSettingsUiState is GeneralSettingsUiState.Success) {
                Success(
                    generalSettings = generalSettingsUiState.generalSettings,
                    onUpdateGeneralSettings = onUpdateGeneralSettings,
                )
            }
        }
    }
}

@Composable
private fun Success(
    generalSettings: GeneralSettings,
    modifier: Modifier = Modifier,
    onUpdateGeneralSettings: (GeneralSettings) -> Unit,
) {
    val context = LocalContext.current
    val localeWrapper = LocalLocaleWrapper.current
    val supportedLanguageTags by produceSupportedLanguageTagsState()
    val applicationLanguageTags = remember(supportedLanguageTags) {
        listOf("") + supportedLanguageTags
    }

    val isNotificationAccessGranted by produceIsNotificationAccessGrantedState()

    val androidCustomFontWrapper = LocalAndroidCustomFontWrapper.current
    val customFontCoroutineScope = rememberCoroutineScope()
    val customFontFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { selectedCustomFontFileUri ->
        if (selectedCustomFontFileUri != null) {
            customFontCoroutineScope.launch {
                val copiedCustomFontFilePath = androidCustomFontWrapper.copyCustomFontFile(
                    sourceUri = selectedCustomFontFileUri.toString(),
                )

                if (copiedCustomFontFilePath != null) {
                    onUpdateGeneralSettings(
                        generalSettings.copy(customFontFilePath = copiedCustomFontFilePath),
                    )

                    androidCustomFontWrapper.deleteCustomFontFilesExcept(
                        keptCustomFontFilePath = copiedCustomFontFilePath,
                    )
                }
            }
        }
    }

    var showCustomSeedColorPickerDialog by remember { mutableStateOf(false) }
    val applicationLanguageTag = localeWrapper.getApplicationLanguageTag()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsDropdownItem(
            title = stringResource(R.string.language),
            options = applicationLanguageTags,
            selected = applicationLanguageTag,
            label = { currentLanguageTag ->
                getLanguageLabel(currentLanguageTag)
            },
            shape = EblanShapes.first,
            onSelectedChange = { currentLanguageTag ->
                localeWrapper.setApplicationLanguageTag(currentLanguageTag)
            },
        )

        SettingsDropdownItem(
            title = stringResource(R.string.theme),
            options = Theme.entries,
            selected = generalSettings.theme,
            label = { currentTheme ->
                currentTheme.getTitle()
            },
            shape = EblanShapes.middle,
            onSelectedChange = { currentTheme ->
                onUpdateGeneralSettings(generalSettings.copy(theme = currentTheme))
            },
        )

        SettingsDropdownItem(
            title = stringResource(R.string.system_bars_theme),
            options = Theme.entries,
            selected = generalSettings.systemBarsTheme,
            label = { currentSystemBarsTheme ->
                currentSystemBarsTheme.getTitle()
            },
            shape = EblanShapes.middle,
            onSelectedChange = { currentSystemBarsTheme ->
                onUpdateGeneralSettings(generalSettings.copy(systemBarsTheme = currentSystemBarsTheme))
            },
        )

        SettingsDropdownItem(
            title = stringResource(R.string.color_source),
            options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ColorSource.entries
            } else {
                ColorSource.entries.filterNot { currentColorSource ->
                    currentColorSource == ColorSource.Wallpaper
                }
            },
            selected = generalSettings.colorSource,
            label = { currentColorSource ->
                currentColorSource.getTitle()
            },
            shape = if (generalSettings.colorSource != ColorSource.Custom && isNotificationAccessGranted) {
                EblanShapes.last
            } else {
                EblanShapes.middle
            },
            onSelectedChange = { currentColorSource ->
                if (currentColorSource == ColorSource.Custom) {
                    showCustomSeedColorPickerDialog = true
                } else {
                    onUpdateGeneralSettings(generalSettings.copy(colorSource = currentColorSource))
                }
            },
        )

        if (generalSettings.colorSource == ColorSource.Custom) {
            SettingsDropdownItem(
                title = stringResource(R.string.palette_style),
                options = ColorSchemePaletteStyle.entries,
                selected = generalSettings.colorSchemeSettings.paletteStyle,
                label = { currentColorSchemePaletteStyle ->
                    currentColorSchemePaletteStyle.getTitle()
                },
                shape = EblanShapes.middle,
                onSelectedChange = { currentColorSchemePaletteStyle ->
                    onUpdateGeneralSettings(
                        generalSettings.copy(
                            colorSchemeSettings = generalSettings.colorSchemeSettings.copy(
                                paletteStyle = currentColorSchemePaletteStyle,
                            ),
                        ),
                    )
                },
            )

            SettingsDropdownItem(
                title = stringResource(R.string.contrast_preset),
                options = ColorSchemeContrastPreset.entries,
                selected = generalSettings.colorSchemeSettings.contrastPreset,
                label = { currentColorSchemeContrastPreset ->
                    currentColorSchemeContrastPreset.getTitle()
                },
                shape = EblanShapes.middle,
                onSelectedChange = { currentColorSchemeContrastPreset ->
                    onUpdateGeneralSettings(
                        generalSettings.copy(
                            colorSchemeSettings = generalSettings.colorSchemeSettings.copy(
                                contrastPreset = currentColorSchemeContrastPreset,
                            ),
                        ),
                    )
                },
            )

            SettingsSwitchItem(
                title = stringResource(R.string.amoled_black),
                subtitle = stringResource(R.string.use_pure_black_surfaces_in_dark_mode),
                checked = generalSettings.colorSchemeSettings.amoledBlack,
                shape = if (isNotificationAccessGranted) {
                    EblanShapes.last
                } else {
                    EblanShapes.middle
                },
                onClick = {
                    onUpdateGeneralSettings(
                        generalSettings.copy(
                            colorSchemeSettings = generalSettings.colorSchemeSettings.copy(
                                amoledBlack = !generalSettings.colorSchemeSettings.amoledBlack,
                            ),
                        ),
                    )
                },
                onCheckedChange = { currentAmoledBlack ->
                    onUpdateGeneralSettings(
                        generalSettings.copy(
                            colorSchemeSettings = generalSettings.colorSchemeSettings.copy(
                                amoledBlack = currentAmoledBlack,
                            ),
                        ),
                    )
                },
            )
        }

        SettingsColumnItem(
            title = stringResource(R.string.custom_font),
            subtitle = generalSettings.customFontFilePath?.let { customFontFilePath ->
                File(customFontFilePath).name
            } ?: stringResource(R.string.custom_font_choose_file),
            shape = EblanShapes.middle,
            onClick = {
                customFontFilePickerLauncher.launch(
                    arrayOf(
                        "font/ttf",
                        "font/otf",
                        "application/x-font-ttf",
                        "application/x-font-otf",
                        "application/font-sfnt",
                    ),
                )
            },
        )

        if (generalSettings.customFontFilePath != null) {
            SettingsColumnItem(
                title = stringResource(R.string.reset_font),
                subtitle = stringResource(R.string.custom_font_default),
                shape = EblanShapes.middle,
                onClick = {
                    onUpdateGeneralSettings(generalSettings.copy(customFontFilePath = null))

                    customFontCoroutineScope.launch {
                        androidCustomFontWrapper.deleteCustomFontFilesExcept(
                            keptCustomFontFilePath = null,
                        )
                    }
                },
            )
        }

        if (!isNotificationAccessGranted) {
            SettingsColumnItem(
                title = stringResource(R.string.notification_dots),
                subtitle = stringResource(R.string.show_notification_dots),
                shape = EblanShapes.last,
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            )
        }
    }

    if (showCustomSeedColorPickerDialog) {
        ColorPickerDialog(
            title = stringResource(R.string.color_source),
            customColor = generalSettings.customSeedColor,
            showAlphaSlider = false,
            onDismissRequest = {
                showCustomSeedColorPickerDialog = false
            },
            onSelectColor = { currentCustomSeedColor ->
                onUpdateGeneralSettings(
                    generalSettings.copy(
                        colorSource = ColorSource.Custom,
                        customSeedColor = currentCustomSeedColor,
                    ),
                )
            },
        )
    }
}

@Composable
private fun Theme.getTitle() = when (this) {
    Theme.System -> stringResource(commonR.string.system)
    Theme.Light -> stringResource(commonR.string.light)
    Theme.Dark -> stringResource(commonR.string.dark)
    Theme.Wallpaper -> stringResource(R.string.wallpaper)
}

@Composable
private fun ColorSource.getTitle() = when (this) {
    ColorSource.None -> stringResource(commonR.string.none)
    ColorSource.Wallpaper -> stringResource(R.string.wallpaper)
    ColorSource.Custom -> stringResource(commonR.string.custom)
}

@Composable
private fun ColorSchemePaletteStyle.getTitle() = when (this) {
    ColorSchemePaletteStyle.TonalSpot -> stringResource(R.string.tonal_spot)
    ColorSchemePaletteStyle.Neutral -> stringResource(R.string.neutral)
    ColorSchemePaletteStyle.Vibrant -> stringResource(R.string.vibrant)
    ColorSchemePaletteStyle.Expressive -> stringResource(R.string.expressive)
    ColorSchemePaletteStyle.Rainbow -> stringResource(R.string.rainbow)
    ColorSchemePaletteStyle.FruitSalad -> stringResource(R.string.fruit_salad)
    ColorSchemePaletteStyle.Monochrome -> stringResource(R.string.monochrome)
    ColorSchemePaletteStyle.Fidelity -> stringResource(R.string.fidelity)
    ColorSchemePaletteStyle.Content -> stringResource(R.string.content)
}

@Composable
private fun ColorSchemeContrastPreset.getTitle() = when (this) {
    ColorSchemeContrastPreset.Standard -> stringResource(R.string.standard)
    ColorSchemeContrastPreset.Reduced -> stringResource(R.string.reduced)
    ColorSchemeContrastPreset.Medium -> stringResource(R.string.medium)
    ColorSchemeContrastPreset.High -> stringResource(R.string.high)
}

@Composable
private fun getLanguageLabel(languageTag: String): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    return if (languageTag.isEmpty()) {
        stringResource(R.string.system_default)
    } else {
        val languageConfiguration = Configuration(configuration).apply {
            setLocale(Locale.forLanguageTag(languageTag))
        }

        context.createConfigurationContext(languageConfiguration).getString(R.string.language_name)
    }
}

@Composable
private fun produceSupportedLanguageTagsState(): State<List<String>> {
    val localeWrapper = LocalLocaleWrapper.current

    return produceState(
        initialValue = emptyList(),
        key1 = localeWrapper,
    ) {
        value = localeWrapper.getSupportedLanguageTags()
    }
}
