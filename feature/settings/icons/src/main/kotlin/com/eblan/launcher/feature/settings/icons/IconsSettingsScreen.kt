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
package com.eblan.launcher.feature.settings.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.addLastModifiedToFileCacheKey
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsFailureMessage
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationErrorMessage
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.model.userdata.IconShape
import com.eblan.launcher.domain.model.userdata.IconSource
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.feature.settings.icons.model.AiConnectionTestState
import com.eblan.launcher.feature.settings.icons.model.AiIconsApplyErrorMessage
import com.eblan.launcher.feature.settings.icons.model.AiIconsErrorMessage
import com.eblan.launcher.feature.settings.icons.model.AiIconsGenerationUiState
import com.eblan.launcher.feature.settings.icons.model.IconPackCacheProgress
import com.eblan.launcher.feature.settings.icons.model.IconsSettingsUiState
import com.eblan.launcher.feature.settings.icons.util.isValidHeaderValue
import com.eblan.launcher.feature.settings.icons.util.isValidHttpUrl
import com.eblan.launcher.feature.settings.icons.util.isValidPathSegment
import com.eblan.launcher.ui.local.LocalImageSerializer
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsDropdownItem
import com.eblan.launcher.ui.settings.SettingsItemCard
import com.eblan.launcher.ui.settings.SettingsSwitchItem
import com.eblan.launcher.ui.settings.produceIconPackInfosState
import com.eblan.launcher.common.R as commonR

@Composable
internal fun IconsSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: IconsSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val iconsSettingsUiState by viewModel.iconsSettingsUiState.collectAsStateWithLifecycle()
    val iconPackCacheProgress by viewModel.iconPackCacheProgress.collectAsStateWithLifecycle()
    val aiConnectionTestState by viewModel.aiConnectionTestState.collectAsStateWithLifecycle()
    val aiIconsGenerationUiState by viewModel.aiIconsGenerationUiState.collectAsStateWithLifecycle()

    IconsSettingsScreen(
        iconsSettingsUiState = iconsSettingsUiState,
        iconPackCacheProgress = iconPackCacheProgress,
        aiConnectionTestState = aiConnectionTestState,
        aiIconsGenerationUiState = aiIconsGenerationUiState,
        modifier = modifier,
        onNavigateUp = onNavigateUp,
        onUpdateIconsSettings = viewModel::updateIconsSettings,
        onUpdateIconPackInfo = viewModel::updateIconPackInfo,
        onCancelUpdateIconPackInfo = viewModel::cancelUpdateIconPackInfo,
        onDeleteEblanIconPackInfo = viewModel::deleteIconPackInfo,
        onTestAiIconsConnection = viewModel::testAiIconsConnection,
        onResetAiConnectionTestResult = viewModel::resetAiConnectionTestResult,
        onGenerateAiIcons = viewModel::generateAiIcons,
        onGenerateHomeScreenFromPreview = viewModel::generateHomeScreenFromPreview,
        onGenerateMissingAiIcons = viewModel::generateMissingAiIcons,
        onCancelGenerateAiIcons = viewModel::cancelGenerateAiIcons,
        onDiscardAiIconsPreview = viewModel::discardAiIconsPreview,
        onApplyAiIconsPreview = viewModel::applyAiIconsPreview,
        onDismissAiIconsMessage = viewModel::dismissAiIconsMessage,
        onDeleteAiIcons = viewModel::deleteAiIcons,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IconsSettingsScreen(
    iconsSettingsUiState: IconsSettingsUiState,
    iconPackCacheProgress: IconPackCacheProgress,
    aiConnectionTestState: AiConnectionTestState,
    aiIconsGenerationUiState: AiIconsGenerationUiState,
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit,
    onUpdateIconsSettings: (IconsSettings) -> Unit,
    onUpdateIconPackInfo: (String) -> Unit,
    onCancelUpdateIconPackInfo: () -> Unit,
    onDeleteEblanIconPackInfo: (EblanIconPackInfo) -> Unit,
    onTestAiIconsConnection: (
        baseUrl: String,
        model: String,
        apiFormat: AiImageApiFormat,
        apiKey: String,
    ) -> Unit,
    onResetAiConnectionTestResult: () -> Unit,
    onGenerateAiIcons: (
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onGenerateHomeScreenFromPreview: (
        currentPreview: AiIconsGenerationUiState.Preview,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onGenerateMissingAiIcons: (
        aiIcons: AiIcons,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onCancelGenerateAiIcons: (AiIconsGenerationUiState.Generating) -> Unit,
    onDiscardAiIconsPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onApplyAiIconsPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onDismissAiIconsMessage: () -> Unit,
    onDeleteAiIcons: (AiIcons) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.icons))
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
            if (iconsSettingsUiState is IconsSettingsUiState.Success) {
                Success(
                    iconsSettings = iconsSettingsUiState.iconsSettings,
                    eblanIconPackInfos = iconsSettingsUiState.eblanIconPackInfos,
                    aiIconsList = iconsSettingsUiState.aiIconsList,
                    showAiFeatures = iconsSettingsUiState.showAiFeatures,
                    iconPackCacheProgress = iconPackCacheProgress,
                    aiConnectionTestResult = aiConnectionTestState.result,
                    isTestingConnection = aiConnectionTestState.isTesting,
                    aiIconsGenerationUiState = aiIconsGenerationUiState,
                    onUpdateIconsSettings = onUpdateIconsSettings,
                    onUpdateIconPackInfo = onUpdateIconPackInfo,
                    onCancelUpdateIconPackInfo = onCancelUpdateIconPackInfo,
                    onDeleteEblanIconPackInfo = onDeleteEblanIconPackInfo,
                    onTestAiIconsConnection = onTestAiIconsConnection,
                    onResetAiConnectionTestResult = onResetAiConnectionTestResult,
                    onGenerateAiIcons = onGenerateAiIcons,
                    onGenerateHomeScreenFromPreview = onGenerateHomeScreenFromPreview,
                    onGenerateMissingAiIcons = onGenerateMissingAiIcons,
                    onCancelGenerateAiIcons = onCancelGenerateAiIcons,
                    onDiscardAiIconsPreview = onDiscardAiIconsPreview,
                    onApplyAiIconsPreview = onApplyAiIconsPreview,
                    onDismissAiIconsMessage = onDismissAiIconsMessage,
                    onDeleteAiIcons = onDeleteAiIcons,
                )
            }
        }
    }
}

@Composable
private fun Success(
    iconsSettings: IconsSettings,
    eblanIconPackInfos: List<EblanIconPackInfo>,
    aiIconsList: List<AiIcons>,
    showAiFeatures: Boolean,
    iconPackCacheProgress: IconPackCacheProgress,
    aiConnectionTestResult: AiConnectionTestResult?,
    isTestingConnection: Boolean,
    aiIconsGenerationUiState: AiIconsGenerationUiState,
    modifier: Modifier = Modifier,
    onUpdateIconsSettings: (IconsSettings) -> Unit,
    onUpdateIconPackInfo: (String) -> Unit,
    onCancelUpdateIconPackInfo: () -> Unit,
    onDeleteEblanIconPackInfo: (EblanIconPackInfo) -> Unit,
    onTestAiIconsConnection: (
        baseUrl: String,
        model: String,
        apiFormat: AiImageApiFormat,
        apiKey: String,
    ) -> Unit,
    onResetAiConnectionTestResult: () -> Unit,
    onGenerateAiIcons: (
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onGenerateHomeScreenFromPreview: (
        currentPreview: AiIconsGenerationUiState.Preview,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onGenerateMissingAiIcons: (
        aiIcons: AiIcons,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onCancelGenerateAiIcons: (AiIconsGenerationUiState.Generating) -> Unit,
    onDiscardAiIconsPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onApplyAiIconsPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onDismissAiIconsMessage: () -> Unit,
    onDeleteAiIcons: (AiIcons) -> Unit,
) {
    val aiIconsSettings = iconsSettings.aiIconsSettings

    var showImportIconPackDialog by remember { mutableStateOf(false) }
    var showSelectIconPackDialog by remember { mutableStateOf(false) }
    var showGenerateAiIconsDialog by remember { mutableStateOf(false) }
    var showSelectAiIconsDialog by remember { mutableStateOf(false) }
    var showSelectIconShapeDialog by remember { mutableStateOf(false) }
    var aiIconsToGenerateMissing by remember { mutableStateOf<AiIcons?>(null) }
    var showBaseUrlDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    val selectedIconPackSubtitle = eblanIconPackInfos
        .firstOrNull { currentEblanIconPackInfo ->
            currentEblanIconPackInfo.packageName == iconsSettings.iconPackPackageName
        }
        ?.label
        ?.takeIf { currentLabel -> currentLabel.isNotBlank() }
        ?: iconsSettings.iconPackPackageName.ifEmpty {
            stringResource(R.string.not_set)
        }

    val selectedAiIconsSubtitle = iconsSettings.aiIconsName.ifEmpty {
        stringResource(R.string.not_set)
    }

    val isProviderConfigured = aiIconsSettings.baseUrl.isNotBlank() &&
        aiIconsSettings.model.isNotBlank()

    val baseUrlSubtitle = aiIconsSettings.baseUrl.ifBlank {
        stringResource(R.string.not_set)
    }

    val modelSubtitle = aiIconsSettings.model.ifBlank {
        stringResource(R.string.not_set)
    }

    val apiKeySubtitle = if (aiIconsSettings.apiKey.isBlank()) {
        stringResource(R.string.not_set)
    } else {
        stringResource(R.string.api_key_configured)
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsDropdownItem(
            title = stringResource(R.string.icon_source),
            options = if (showAiFeatures) {
                IconSource.entries
            } else {
                IconSource.entries.filter { currentIconSource -> currentIconSource != IconSource.AiIcons }
            },
            selected = iconsSettings.iconSource,
            label = { currentIconSource ->
                currentIconSource.getTitle()
            },
            shape = EblanShapes.first,
            onSelectedChange = { currentIconSource ->
                onUpdateIconsSettings(iconsSettings.copy(iconSource = currentIconSource))
            },
        )

        if (iconsSettings.iconSource == IconSource.IconPack) {
            SettingsColumnItem(
                title = stringResource(R.string.import_icon_pack),
                subtitle = stringResource(R.string.apply_icons_from_supported_icon_packs),
                shape = EblanShapes.middle,
                onClick = {
                    showImportIconPackDialog = true
                },
            )

            SettingsColumnItem(
                title = stringResource(R.string.select_icon_pack),
                subtitle = selectedIconPackSubtitle,
                shape = EblanShapes.middle,
                onClick = {
                    showSelectIconPackDialog = true
                },
            )
        }

        if (iconsSettings.iconSource != IconSource.AiIcons) {
            SettingsSwitchItem(
                title = stringResource(R.string.icon_tint),
                subtitle = stringResource(R.string.tint_icons_using_the_selected_color_source),
                checked = iconsSettings.iconTint,
                shape = EblanShapes.middle,
                onClick = {
                    onUpdateIconsSettings(iconsSettings.copy(iconTint = !iconsSettings.iconTint))
                },
                onCheckedChange = { currentIconTint ->
                    onUpdateIconsSettings(iconsSettings.copy(iconTint = currentIconTint))
                },
            )

            SettingsColumnItem(
                title = stringResource(R.string.icon_shape),
                subtitle = iconsSettings.iconShape.getTitle(),
                shape = EblanShapes.last,
                onClick = {
                    showSelectIconShapeDialog = true
                },
            )
        } else if (showAiFeatures) {
            SettingsColumnItem(
                title = stringResource(R.string.generate_ai_icons),
                subtitle = stringResource(R.string.generate_ai_icons_subtitle),
                shape = EblanShapes.middle,
                onClick = {
                    showGenerateAiIconsDialog = true
                },
            )

            SettingsColumnItem(
                title = stringResource(R.string.select_ai_icons),
                subtitle = selectedAiIconsSubtitle,
                shape = EblanShapes.middle,
                onClick = {
                    showSelectAiIconsDialog = true
                },
            )

            SettingsColumnItem(
                title = stringResource(R.string.base_url),
                subtitle = baseUrlSubtitle,
                shape = EblanShapes.middle,
                onClick = { showBaseUrlDialog = true },
            )

            SettingsColumnItem(
                title = stringResource(R.string.api_key),
                subtitle = apiKeySubtitle,
                shape = EblanShapes.middle,
                onClick = { showApiKeyDialog = true },
            )

            SettingsColumnItem(
                title = stringResource(R.string.image_model),
                subtitle = modelSubtitle,
                shape = EblanShapes.middle,
                onClick = { showModelDialog = true },
            )

            SettingsDropdownItem(
                title = stringResource(R.string.api_format),
                options = AiImageApiFormat.entries,
                selected = aiIconsSettings.apiFormat,
                label = { currentAiImageApiFormat ->
                    currentAiImageApiFormat.getTitle()
                },
                shape = EblanShapes.middle,
                onSelectedChange = { currentAiImageApiFormat ->
                    onResetAiConnectionTestResult()
                    onUpdateIconsSettings(
                        iconsSettings.copy(
                            aiIconsSettings = aiIconsSettings.copy(
                                apiFormat = currentAiImageApiFormat,
                            ),
                        ),
                    )
                },
            )

            AiIconsTestConnectionItem(
                isProviderConfigured = isProviderConfigured,
                aiConnectionTestResult = aiConnectionTestResult,
                isTestingConnection = isTestingConnection,
                onClick = {
                    if (isProviderConfigured && !isTestingConnection) {
                        onTestAiIconsConnection(
                            aiIconsSettings.baseUrl,
                            aiIconsSettings.model,
                            aiIconsSettings.apiFormat,
                            aiIconsSettings.apiKey,
                        )
                    }
                },
            )

            Spacer(modifier = Modifier.height(EblanSpacing.medium))

            Text(
                modifier = Modifier.padding(horizontal = EblanSpacing.large),
                text = stringResource(R.string.ai_icons_privacy_notice),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (showImportIconPackDialog) {
        ImportIconPackInfoDialog(
            onDismissRequest = { showImportIconPackDialog = false },
            onUpdateIconPackInfo = onUpdateIconPackInfo,
        )
    }

    if (iconPackCacheProgress.isInProgress) {
        CachingIconPackDialog(
            progress = iconPackCacheProgress.progress,
            onCancel = onCancelUpdateIconPackInfo,
        )
    }

    if (showSelectIconPackDialog) {
        SelectIconPackInfoDialog(
            eblanIconPackInfos = eblanIconPackInfos,
            iconPackPackageName = iconsSettings.iconPackPackageName,
            onDeleteEblanIconPackInfo = onDeleteEblanIconPackInfo,
            onDismissRequest = { showSelectIconPackDialog = false },
            onReset = {
                onUpdateIconsSettings(iconsSettings.copy(iconPackPackageName = ""))
            },
            onUpdateIconPackPackageName = { currentIconPackPackageName ->
                onUpdateIconsSettings(
                    iconsSettings.copy(
                        iconSource = IconSource.IconPack,
                        iconPackPackageName = currentIconPackPackageName,
                    ),
                )
            },
        )
    }

    if (showAiFeatures && showSelectAiIconsDialog) {
        SelectAiIconsDialog(
            aiIconsList = aiIconsList,
            activeAiIconsName = iconsSettings.aiIconsName,
            isProviderConfigured = isProviderConfigured,
            onGenerateMissingAiIcons = { currentAiIcons ->
                showSelectAiIconsDialog = false
                aiIconsToGenerateMissing = currentAiIcons
            },
            onDeleteAiIcons = onDeleteAiIcons,
            onDismissRequest = { showSelectAiIconsDialog = false },
            onReset = {
                onUpdateIconsSettings(iconsSettings.copy(aiIconsName = ""))
            },
            onSelectAiIcons = { currentAiIcons ->
                onUpdateIconsSettings(
                    iconsSettings.copy(
                        iconSource = IconSource.AiIcons,
                        aiIconsName = currentAiIcons.name,
                    ),
                )
            },
        )
    }

    aiIconsToGenerateMissing?.let { currentAiIcons ->
        if (showAiFeatures) {
            GenerateMissingAiIconsDialog(
                aiIcons = currentAiIcons,
                isProviderConfigured = isProviderConfigured,
                onDismissRequest = { aiIconsToGenerateMissing = null },
                onGenerate = { currentAiIconsScope ->
                    aiIconsToGenerateMissing = null
                    onGenerateMissingAiIcons(
                        currentAiIcons,
                        currentAiIconsScope,
                        iconsSettings.aiIconsSettings.baseUrl,
                        iconsSettings.aiIconsSettings.model,
                        iconsSettings.aiIconsSettings.apiKey,
                        iconsSettings.aiIconsSettings.apiFormat,
                    )
                },
            )
        }
    }

    if (showAiFeatures && showGenerateAiIconsDialog) {
        GenerateAiIconsDialog(
            existingNames = aiIconsList.map(AiIcons::name),
            isProviderConfigured = isProviderConfigured,
            onDismissRequest = { showGenerateAiIconsDialog = false },
            onGenerate = { currentName, currentStylePrompt, currentAiIconsScope ->
                showGenerateAiIconsDialog = false
                onGenerateAiIcons(
                    currentName,
                    currentStylePrompt,
                    currentAiIconsScope,
                    iconsSettings.aiIconsSettings.baseUrl,
                    iconsSettings.aiIconsSettings.model,
                    iconsSettings.aiIconsSettings.apiKey,
                    iconsSettings.aiIconsSettings.apiFormat,
                )
            },
        )
    }

    if (showAiFeatures && aiIconsGenerationUiState !is AiIconsGenerationUiState.Idle) {
        AiIconsGenerationDialog(
            aiIconsGenerationUiState = aiIconsGenerationUiState,
            onCancelGenerate = onCancelGenerateAiIcons,
            onGenerateHomeScreen = onGenerateHomeScreenFromPreview,
            onDiscardPreview = onDiscardAiIconsPreview,
            onApplyPreview = onApplyAiIconsPreview,
            onDismissMessage = onDismissAiIconsMessage,
            baseUrl = iconsSettings.aiIconsSettings.baseUrl,
            model = iconsSettings.aiIconsSettings.model,
            apiKey = iconsSettings.aiIconsSettings.apiKey,
            apiFormat = iconsSettings.aiIconsSettings.apiFormat,
        )
    }

    if (showSelectIconShapeDialog) {
        SelectIconShapeDialog(
            selectedIconShape = iconsSettings.iconShape,
            onUpdateIconShape = { currentIconShape ->
                onUpdateIconsSettings(iconsSettings.copy(iconShape = currentIconShape))
            },
            onDismissRequest = { showSelectIconShapeDialog = false },
        )
    }

    if (showAiFeatures && showBaseUrlDialog) {
        IconsTextFieldDialog(
            title = stringResource(R.string.base_url),
            label = stringResource(R.string.base_url),
            initialValue = aiIconsSettings.baseUrl,
            placeholder = stringResource(R.string.base_url_placeholder),
            errorText = stringResource(R.string.base_url_error),
            isValueValid = { currentBaseUrl ->
                currentBaseUrl.isEmpty() || isValidHttpUrl(currentBaseUrl)
            },
            onDismissRequest = { showBaseUrlDialog = false },
            onSave = { currentBaseUrl ->
                onResetAiConnectionTestResult()
                onUpdateIconsSettings(
                    iconsSettings.copy(
                        aiIconsSettings = aiIconsSettings.copy(baseUrl = currentBaseUrl),
                    ),
                )
            },
        )
    }

    if (showAiFeatures && showModelDialog) {
        IconsTextFieldDialog(
            title = stringResource(R.string.image_model),
            label = stringResource(R.string.image_model),
            initialValue = aiIconsSettings.model,
            placeholder = stringResource(R.string.image_model_placeholder),
            onDismissRequest = { showModelDialog = false },
            onSave = { currentModel ->
                onResetAiConnectionTestResult()
                onUpdateIconsSettings(
                    iconsSettings.copy(
                        aiIconsSettings = aiIconsSettings.copy(model = currentModel),
                    ),
                )
            },
        )
    }

    if (showAiFeatures && showApiKeyDialog) {
        IconsTextFieldDialog(
            title = stringResource(R.string.api_key),
            label = stringResource(R.string.api_key),
            initialValue = aiIconsSettings.apiKey,
            placeholder = stringResource(R.string.api_key_placeholder),
            errorText = stringResource(R.string.api_key_error),
            isSecret = true,
            isValueValid = { currentApiKey ->
                currentApiKey.isEmpty() || isValidHeaderValue(currentApiKey)
            },
            onDismissRequest = { showApiKeyDialog = false },
            onSave = { currentApiKey ->
                onResetAiConnectionTestResult()
                onUpdateIconsSettings(
                    iconsSettings.copy(
                        aiIconsSettings = aiIconsSettings.copy(apiKey = currentApiKey),
                    ),
                )
            },
        )
    }
}

@Composable
private fun SelectIconShapeDialog(
    selectedIconShape: IconShape,
    modifier: Modifier = Modifier,
    onUpdateIconShape: (IconShape) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val imageSerializer = LocalImageSerializer.current
    val previewColor = MaterialTheme.colorScheme.primary
    var pendingIconShape by remember { mutableStateOf(selectedIconShape) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.icon_shape),
            style = MaterialTheme.typography.titleLarge,
        )

        val pendingPreviewPath = remember(pendingIconShape) {
            imageSerializer.getIconShapePath(
                iconShape = pendingIconShape,
                width = ICON_SHAPE_PREVIEW_SIZE_PX,
                height = ICON_SHAPE_PREVIEW_SIZE_PX,
            )?.asComposePath()
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = EblanSpacing.small)
                .size(96.dp),
        ) {
            scale(scale = size.width / ICON_SHAPE_PREVIEW_SIZE_PX, pivot = Offset.Zero) {
                pendingPreviewPath?.let { drawPath(it, color = previewColor) }
            }
        }

        LazyColumn(
            modifier = Modifier
                .selectableGroup()
                .weight(weight = 1f, fill = false),
        ) {
            items(IconShape.entries) { currentIconShape ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = currentIconShape == pendingIconShape,
                            onClick = { pendingIconShape = currentIconShape },
                            role = Role.RadioButton,
                        )
                        .padding(
                            horizontal = EblanSpacing.large,
                            vertical = EblanSpacing.small,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentIconShape == pendingIconShape,
                        onClick = null,
                    )

                    Text(
                        text = currentIconShape.getTitle(),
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
                    onUpdateIconShape(pendingIconShape)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.update))
            }
        }
    }
}

private const val ICON_SHAPE_PREVIEW_SIZE_PX = 100f

@Composable
private fun AiIconsErrorMessage.toDisplayText(): String = when (this) {
    is AiIconsErrorMessage.Raw -> text
    is AiIconsErrorMessage.Generation -> message.toDisplayText()
}

@Composable
private fun AiIconsApplyErrorMessage.Generation.toDisplayText(): String = message.toDisplayText()

@Composable
private fun AiIconsGenerationErrorMessage.toDisplayText(): String = when (this) {
    is AiIconsGenerationErrorMessage.AiIconsSetNotFound -> stringResource(R.string.ai_icons_set_not_found, name)
    is AiIconsGenerationErrorMessage.AiIconsSetAlreadyExists -> stringResource(R.string.ai_icons_set_already_exists, name)
    AiIconsGenerationErrorMessage.NoEligibleAppsWithCachedIcons -> stringResource(R.string.ai_icons_no_eligible_apps)
    AiIconsGenerationErrorMessage.OutputDirectoryPreparationFailed -> stringResource(R.string.ai_icons_output_directory_preparation_failed)
}

@Composable
private fun AiIconsFailureMessage.toDisplayText(): String = when (this) {
    is AiIconsFailureMessage.Raw -> text
    AiIconsFailureMessage.ReadCachedSourceIconFailed -> stringResource(R.string.ai_icons_read_cached_source_icon_failed)
    AiIconsFailureMessage.InvalidGeneratedImage -> stringResource(R.string.ai_icons_invalid_generated_image)
    AiIconsFailureMessage.SaveGeneratedIconFailed -> stringResource(R.string.ai_icons_save_generated_icon_failed)
}

@Composable
private fun IconShape.getTitle() = when (this) {
    IconShape.None -> stringResource(commonR.string.none)
    IconShape.Circle -> stringResource(R.string.circle)
    IconShape.Squircle -> stringResource(R.string.squircle)
    IconShape.RoundedSquare -> stringResource(R.string.rounded_square)
    IconShape.Square -> stringResource(R.string.square)
    IconShape.TearDrop -> stringResource(R.string.tear_drop)
    IconShape.Leaf -> stringResource(R.string.leaf)
    IconShape.Arch -> stringResource(R.string.arch)
    IconShape.Hexagon -> stringResource(R.string.hexagon)
    IconShape.Octagon -> stringResource(R.string.octagon)
    IconShape.Pentagon -> stringResource(R.string.pentagon)
    IconShape.Diamond -> stringResource(R.string.diamond)
    IconShape.Clover -> stringResource(R.string.clover)
    IconShape.Cookie -> stringResource(R.string.cookie)
    IconShape.Flower -> stringResource(R.string.flower)
    IconShape.Scallop -> stringResource(R.string.scallop)
    IconShape.Shield -> stringResource(R.string.shield)
    IconShape.Heart -> stringResource(R.string.heart)
    IconShape.Star -> stringResource(R.string.star)
    IconShape.Cloud -> stringResource(R.string.cloud)
    IconShape.Cat -> stringResource(R.string.cat)
    IconShape.Ghost -> stringResource(R.string.ghost)
    IconShape.PacMan -> stringResource(R.string.pac_man)
}

@Composable
private fun IconSource.getTitle() = when (this) {
    IconSource.Default -> stringResource(R.string.icon_source_default)
    IconSource.IconPack -> stringResource(R.string.icon_source_icon_pack)
    IconSource.AiIcons -> stringResource(R.string.icon_source_ai_icons)
}

@Composable
private fun AiImageApiFormat.getTitle() = when (this) {
    AiImageApiFormat.ChatCompletions -> stringResource(R.string.api_format_chat_completions)
    AiImageApiFormat.OpenAiImageEdits -> stringResource(R.string.api_format_openai_image_edits)
    AiImageApiFormat.Gemini -> stringResource(R.string.api_format_gemini)
}

@Composable
private fun AiIconsTestConnectionItem(
    isProviderConfigured: Boolean,
    aiConnectionTestResult: AiConnectionTestResult?,
    isTestingConnection: Boolean,
    onClick: () -> Unit,
) {
    val subtitle = when {
        isTestingConnection -> stringResource(R.string.test_connection_testing)

        aiConnectionTestResult is AiConnectionTestResult.Success -> {
            stringResource(R.string.test_connection_success)
        }

        aiConnectionTestResult is AiConnectionTestResult.EndpointConnected -> {
            stringResource(R.string.test_connection_endpoint_only)
        }

        aiConnectionTestResult is AiConnectionTestResult.Failure -> aiConnectionTestResult.message

        isProviderConfigured -> stringResource(R.string.test_connection_idle)

        else -> stringResource(R.string.test_connection_missing_fields)
    }

    val subtitleColor = when {
        isTestingConnection -> MaterialTheme.colorScheme.onSurfaceVariant

        aiConnectionTestResult is AiConnectionTestResult.Success ||
            aiConnectionTestResult is AiConnectionTestResult.EndpointConnected -> {
            MaterialTheme.colorScheme.primary
        }

        aiConnectionTestResult is AiConnectionTestResult.Failure -> MaterialTheme.colorScheme.error

        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    SettingsItemCard(
        shape = EblanShapes.last,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.test_connection),
                style = MaterialTheme.typography.titleMedium,
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        when {
            isTestingConnection -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                )
            }

            aiConnectionTestResult is AiConnectionTestResult.Success ||
                aiConnectionTestResult is AiConnectionTestResult.EndpointConnected -> {
                Icon(
                    imageVector = EblanLauncherIcons.Done,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            aiConnectionTestResult is AiConnectionTestResult.Failure -> {
                Icon(
                    imageVector = EblanLauncherIcons.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun CachingIconPackDialog(
    progress: Float,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
) {
    EblanDialog(
        modifier = modifier,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        onDismissRequest = {},
    ) {
        Text(
            text = stringResource(R.string.caching_icon_pack),
            style = MaterialTheme.typography.titleLarge,
        )

        Text(
            text = stringResource(R.string.caching_icon_pack_description),
            style = MaterialTheme.typography.bodyMedium,
        )

        if (progress > 0f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "${(progress * 100).toInt()}%",
                modifier = Modifier.align(Alignment.End),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(commonR.string.cancel))
            }
        }
    }
}

@Composable
private fun ImportIconPackInfoDialog(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onUpdateIconPackInfo: (String) -> Unit,
) {
    val packageManagerIconPacks by produceIconPackInfosState()

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.import_icon_pack),
            style = MaterialTheme.typography.titleLarge,
        )

        val currentPackageManagerIconPacks = packageManagerIconPacks

        when {
            currentPackageManagerIconPacks == null -> {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(EblanSpacing.medium),
                )
            }

            currentPackageManagerIconPacks.isEmpty() -> {
                Text(text = stringResource(R.string.no_icon_packs))
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(
                        weight = 1f,
                        fill = false,
                    ),
                ) {
                    items(currentPackageManagerIconPacks) { currentPackageManagerIconPack ->
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(text = currentPackageManagerIconPack.label)
                            },
                            leadingContent = {
                                AsyncImage(
                                    model = currentPackageManagerIconPack.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                )
                            },
                            modifier = Modifier
                                .clickable {
                                    onUpdateIconPackInfo(currentPackageManagerIconPack.packageName)
                                    onDismissRequest()
                                }
                                .fillMaxWidth(),
                        )
                    }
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
        }
    }
}

@Composable
private fun SelectIconPackInfoDialog(
    eblanIconPackInfos: List<EblanIconPackInfo>,
    iconPackPackageName: String,
    modifier: Modifier = Modifier,
    onDeleteEblanIconPackInfo: (EblanIconPackInfo) -> Unit,
    onDismissRequest: () -> Unit,
    onReset: () -> Unit,
    onUpdateIconPackPackageName: (String) -> Unit,
) {
    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.select_icon_pack),
            style = MaterialTheme.typography.titleLarge,
        )

        when {
            eblanIconPackInfos.isEmpty() -> {
                Text(text = stringResource(R.string.please_import_an_icon_pack_first))
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(
                        weight = 1f,
                        fill = false,
                    ),
                ) {
                    items(eblanIconPackInfos) { currentEblanIconPackInfo ->
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(text = currentEblanIconPackInfo.label.toString())
                            },
                            leadingContent = {
                                AsyncImage(
                                    model = currentEblanIconPackInfo.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                )
                            },
                            trailingContent = {
                                IconButton(
                                    onClick = {
                                        onDeleteEblanIconPackInfo(currentEblanIconPackInfo)
                                    },
                                    enabled = iconPackPackageName != currentEblanIconPackInfo.packageName,
                                ) {
                                    Icon(
                                        imageVector = EblanLauncherIcons.Delete,
                                        contentDescription = null,
                                    )
                                }
                            },
                            modifier = Modifier
                                .clickable {
                                    onUpdateIconPackPackageName(
                                        currentEblanIconPackInfo.packageName,
                                    )
                                    onDismissRequest()
                                }
                                .fillMaxWidth(),
                        )
                    }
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
                    onReset()
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(R.string.reset))
            }
        }
    }
}

@Composable
private fun SelectAiIconsDialog(
    aiIconsList: List<AiIcons>,
    activeAiIconsName: String,
    isProviderConfigured: Boolean,
    modifier: Modifier = Modifier,
    onGenerateMissingAiIcons: (AiIcons) -> Unit,
    onDeleteAiIcons: (AiIcons) -> Unit,
    onDismissRequest: () -> Unit,
    onReset: () -> Unit,
    onSelectAiIcons: (AiIcons) -> Unit,
) {
    val context = LocalContext.current

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.select_ai_icons),
            style = MaterialTheme.typography.titleLarge,
        )

        if (aiIconsList.isEmpty()) {
            Text(text = stringResource(R.string.no_ai_icons))
        } else {
            LazyColumn(
                modifier = Modifier.weight(
                    weight = 1f,
                    fill = false,
                ),
            ) {
                items(
                    items = aiIconsList,
                    key = { currentAiIcons -> currentAiIcons.name },
                ) { currentAiIcons ->
                    val previewImageRequest = remember(context, currentAiIcons.previewIcon) {
                        ImageRequest.Builder(context)
                            .data(currentAiIcons.previewIcon)
                            .addLastModifiedToFileCacheKey(true)
                            .build()
                    }

                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                text = currentAiIcons.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = currentAiIcons.stylePrompt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            AsyncImage(
                                model = previewImageRequest,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                            )
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onGenerateMissingAiIcons(currentAiIcons) },
                                    enabled = isProviderConfigured,
                                ) {
                                    Icon(
                                        imageVector = EblanLauncherIcons.AutoAwesome,
                                        contentDescription = stringResource(R.string.generate_missing_ai_icons),
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteAiIcons(currentAiIcons) },
                                    enabled = activeAiIconsName != currentAiIcons.name,
                                ) {
                                    Icon(
                                        imageVector = EblanLauncherIcons.Delete,
                                        contentDescription = null,
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .clickable {
                                onSelectAiIcons(currentAiIcons)
                                onDismissRequest()
                            }
                            .fillMaxWidth(),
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
                    onReset()
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(R.string.reset))
            }
        }
    }
}

@Composable
private fun GenerateMissingAiIconsDialog(
    aiIcons: AiIcons,
    isProviderConfigured: Boolean,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onGenerate: (AiIconsScope) -> Unit,
) {
    var selectedAiIconsScope by remember { mutableStateOf<AiIconsScope>(AiIconsScope.HomeScreen) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.generate_missing_ai_icons),
            style = MaterialTheme.typography.titleLarge,
        )

        if (!isProviderConfigured) {
            Text(
                text = stringResource(R.string.ai_icons_not_configured),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            text = stringResource(
                R.string.generate_missing_ai_icons_description,
                aiIcons.name,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = stringResource(R.string.scope),
            style = MaterialTheme.typography.labelLarge,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            FilterChip(
                selected = selectedAiIconsScope is AiIconsScope.HomeScreen,
                onClick = { selectedAiIconsScope = AiIconsScope.HomeScreen },
                label = { Text(text = stringResource(R.string.scope_home_screen)) },
            )

            FilterChip(
                selected = selectedAiIconsScope is AiIconsScope.AllApps,
                onClick = { selectedAiIconsScope = AiIconsScope.AllApps },
                label = { Text(text = stringResource(R.string.scope_all_apps)) },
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
                enabled = isProviderConfigured,
                onClick = { onGenerate(selectedAiIconsScope) },
            ) {
                Text(text = stringResource(R.string.generate))
            }
        }
    }
}

@Composable
private fun GenerateAiIconsDialog(
    existingNames: List<String>,
    isProviderConfigured: Boolean,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onGenerate: (
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var stylePrompt by remember { mutableStateOf("") }
    var selectedAiIconsScope by remember { mutableStateOf<AiIconsScope>(AiIconsScope.HomeScreen) }

    val trimmedName = name.trim()
    val trimmedStylePrompt = stylePrompt.trim()

    val isNameInvalid = trimmedName.isNotEmpty() && !isValidPathSegment(trimmedName)
    val isNameDuplicate = trimmedName.isNotEmpty() && existingNames.any { existingName ->
        existingName.equals(trimmedName, ignoreCase = true)
    }

    val canSubmit = isProviderConfigured &&
        isValidPathSegment(trimmedName) &&
        !isNameDuplicate &&
        trimmedStylePrompt.isNotEmpty()

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.generate_ai_icons),
            style = MaterialTheme.typography.titleLarge,
        )

        if (!isProviderConfigured) {
            Text(
                text = stringResource(R.string.ai_icons_not_configured),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = { currentName -> name = currentName },
            label = { Text(text = stringResource(R.string.ai_icons_name)) },
            placeholder = { Text(text = stringResource(R.string.ai_icons_name_placeholder)) },
            isError = isNameInvalid || isNameDuplicate,
            supportingText = when {
                isNameInvalid -> {
                    { Text(text = stringResource(R.string.ai_icons_name_error)) }
                }

                isNameDuplicate -> {
                    { Text(text = stringResource(R.string.ai_icons_name_exists_error)) }
                }

                else -> null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = stylePrompt,
            onValueChange = { currentStylePrompt -> stylePrompt = currentStylePrompt },
            label = { Text(text = stringResource(R.string.style_prompt)) },
            placeholder = { Text(text = stringResource(R.string.style_prompt_placeholder)) },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.scope),
            style = MaterialTheme.typography.labelLarge,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            FilterChip(
                selected = selectedAiIconsScope is AiIconsScope.HomeScreen,
                onClick = { selectedAiIconsScope = AiIconsScope.HomeScreen },
                label = { Text(text = stringResource(R.string.scope_home_screen)) },
            )

            FilterChip(
                selected = selectedAiIconsScope is AiIconsScope.AllApps,
                onClick = { selectedAiIconsScope = AiIconsScope.AllApps },
                label = { Text(text = stringResource(R.string.scope_all_apps)) },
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
                enabled = canSubmit,
                onClick = {
                    onGenerate(trimmedName, trimmedStylePrompt, AiIconsScope.Sample(count = 3))
                },
            ) {
                Text(text = stringResource(R.string.preview_sample))
            }

            TextButton(
                enabled = canSubmit,
                onClick = {
                    onGenerate(trimmedName, trimmedStylePrompt, selectedAiIconsScope)
                },
            ) {
                Text(text = stringResource(R.string.generate))
            }
        }
    }
}

@Composable
private fun AiIconsGenerationDialog(
    aiIconsGenerationUiState: AiIconsGenerationUiState,
    modifier: Modifier = Modifier,
    onCancelGenerate: (AiIconsGenerationUiState.Generating) -> Unit,
    onGenerateHomeScreen: (
        currentPreview: AiIconsGenerationUiState.Preview,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onDiscardPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onApplyPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onDismissMessage: () -> Unit,
    baseUrl: String,
    model: String,
    apiKey: String,
    apiFormat: AiImageApiFormat,
) {
    when (aiIconsGenerationUiState) {
        AiIconsGenerationUiState.Idle -> Unit

        is AiIconsGenerationUiState.Generating -> {
            AiIconsGeneratingDialog(
                aiIconsGenerationUiState = aiIconsGenerationUiState,
                modifier = modifier,
                onCancelGenerate = onCancelGenerate,
            )
        }

        is AiIconsGenerationUiState.Preview -> {
            AiIconsPreviewDialog(
                aiIconsGenerationUiState = aiIconsGenerationUiState,
                modifier = modifier,
                onGenerateHomeScreen = onGenerateHomeScreen,
                onDiscardPreview = onDiscardPreview,
                onApplyPreview = onApplyPreview,
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                apiFormat = apiFormat,
            )
        }

        AiIconsGenerationUiState.Applying -> {
            EblanDialog(
                modifier = modifier,
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ),
                onDismissRequest = {},
            ) {
                Text(
                    text = stringResource(R.string.applying_ai_icons),
                    style = MaterialTheme.typography.titleLarge,
                )

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        is AiIconsGenerationUiState.UpToDate -> {
            EblanDialog(
                modifier = modifier,
                onDismissRequest = onDismissMessage,
            ) {
                Text(
                    text = stringResource(R.string.ai_icons_up_to_date_title),
                    style = MaterialTheme.typography.titleLarge,
                )

                Text(
                    text = stringResource(
                        R.string.ai_icons_up_to_date_message,
                        aiIconsGenerationUiState.name,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismissMessage) {
                        Text(text = stringResource(commonR.string.okay))
                    }
                }
            }
        }

        is AiIconsGenerationUiState.Error -> {
            EblanDialog(
                modifier = modifier,
                onDismissRequest = onDismissMessage,
            ) {
                Text(
                    text = stringResource(R.string.ai_icons_error),
                    style = MaterialTheme.typography.titleLarge,
                )

                Text(
                    text = aiIconsGenerationUiState.message.toDisplayText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismissMessage) {
                        Text(text = stringResource(commonR.string.okay))
                    }
                }
            }
        }
    }
}

@Composable
private fun AiIconsGeneratingDialog(
    aiIconsGenerationUiState: AiIconsGenerationUiState.Generating,
    modifier: Modifier = Modifier,
    onCancelGenerate: (AiIconsGenerationUiState.Generating) -> Unit,
) {
    val context = LocalContext.current
    val aiIconsGenerationProgress = aiIconsGenerationUiState.aiIconsGenerationProgress

    EblanDialog(
        modifier = modifier,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        onDismissRequest = {},
    ) {
        Text(
            text = if (aiIconsGenerationUiState.isSample) {
                stringResource(R.string.generating_sample_ai_icons)
            } else {
                stringResource(R.string.generating_ai_icons)
            },
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            if (aiIconsGenerationProgress.currentAppLabel.isNotEmpty()) {
                Text(
                    text = aiIconsGenerationProgress.currentAppLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (aiIconsGenerationProgress.total > 0) {
                LinearProgressIndicator(
                    progress = { aiIconsGenerationProgress.progress },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(
                        R.string.generating_progress_count,
                        aiIconsGenerationProgress.completed,
                        aiIconsGenerationProgress.total,
                    ),
                    modifier = Modifier.align(Alignment.End),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (aiIconsGenerationProgress.aiIconsPreviewItems.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
                    verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
                ) {
                    items(
                        items = aiIconsGenerationProgress.aiIconsPreviewItems,
                        key = { currentAiIconsPreviewItem ->
                            currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName
                        },
                    ) { currentAiIconsPreviewItem ->
                        val generatedItem = currentAiIconsPreviewItem.aiIconsGeneratedItem
                        val iconImageRequest = remember(
                            context,
                            generatedItem.filePath,
                        ) {
                            ImageRequest.Builder(context)
                                .data(generatedItem.filePath)
                                .addLastModifiedToFileCacheKey(true)
                                .build()
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(4.dp),
                        ) {
                            AsyncImage(
                                model = iconImageRequest,
                                contentDescription = generatedItem.label,
                                modifier = Modifier.size(48.dp),
                            )

                            Text(
                                text = generatedItem.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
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
                onClick = {
                    onCancelGenerate(aiIconsGenerationUiState)
                },
            ) {
                Text(text = stringResource(commonR.string.cancel))
            }
        }
    }
}

@Composable
private fun AiIconsPreviewDialog(
    aiIconsGenerationUiState: AiIconsGenerationUiState.Preview,
    modifier: Modifier = Modifier,
    onGenerateHomeScreen: (
        currentPreview: AiIconsGenerationUiState.Preview,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) -> Unit,
    onDiscardPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    onApplyPreview: (AiIconsGenerationUiState.Preview) -> Unit,
    baseUrl: String,
    model: String,
    apiKey: String,
    apiFormat: AiImageApiFormat,
) {
    val summaryText = if (aiIconsGenerationUiState.aiIconsFailedItems.isEmpty()) {
        stringResource(
            R.string.preview_summary,
            aiIconsGenerationUiState.aiIconsPreviewItems.size,
        )
    } else {
        stringResource(
            R.string.preview_summary_with_failures,
            aiIconsGenerationUiState.aiIconsPreviewItems.size,
            aiIconsGenerationUiState.aiIconsFailedItems.size,
        )
    }

    EblanDialog(
        modifier = modifier,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        onDismissRequest = {},
    ) {
        Text(
            text = stringResource(R.string.preview_ai_icons),
            style = MaterialTheme.typography.titleLarge,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(weight = 1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (aiIconsGenerationUiState.aiIconsPreviewItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_icons_remaining),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
                    verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
                ) {
                    items(
                        items = aiIconsGenerationUiState.aiIconsPreviewItems,
                        key = { currentAiIconsPreviewItem ->
                            currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName
                        },
                    ) { currentAiIconsPreviewItem ->
                        AiIconsPreviewTile(aiIconsPreviewItem = currentAiIconsPreviewItem)
                    }
                }
            }
        }

        aiIconsGenerationUiState.aiIconsFailedItems.firstOrNull()?.let { firstAiIconsFailedItem ->
            Text(
                text = "${firstAiIconsFailedItem.label}: ${firstAiIconsFailedItem.message.toDisplayText()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        aiIconsGenerationUiState.applyErrorMessage?.let { applyErrorMessage ->
            Text(
                text = when (applyErrorMessage) {
                    is AiIconsApplyErrorMessage.Raw -> applyErrorMessage.text

                    is AiIconsApplyErrorMessage.Generation -> applyErrorMessage.toDisplayText()

                    AiIconsApplyErrorMessage.NoIconsGenerated -> stringResource(R.string.ai_icons_no_icons_generated)

                    is AiIconsApplyErrorMessage.FailedToSave -> stringResource(
                        R.string.ai_icons_failed_to_save,
                        applyErrorMessage.name,
                    )

                    is AiIconsApplyErrorMessage.FailedItem -> "${applyErrorMessage.label}: ${applyErrorMessage.message.toDisplayText()}"

                    is AiIconsApplyErrorMessage.FailedToPublish -> stringResource(
                        R.string.ai_icons_failed_to_publish,
                        applyErrorMessage.name,
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    onDiscardPreview(aiIconsGenerationUiState)
                },
            ) {
                Text(text = stringResource(R.string.discard))
            }

            if (aiIconsGenerationUiState.isSample) {
                TextButton(
                    enabled = !aiIconsGenerationUiState.isPublished,
                    onClick = {
                        onGenerateHomeScreen(
                            aiIconsGenerationUiState,
                            baseUrl,
                            model,
                            apiKey,
                            apiFormat,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.generate_home_screen))
                }
            }

            TextButton(
                enabled = aiIconsGenerationUiState.aiIconsPreviewItems.isNotEmpty(),
                onClick = {
                    onApplyPreview(aiIconsGenerationUiState)
                },
            ) {
                Text(text = stringResource(R.string.save_and_apply))
            }
        }
    }
}

@Composable
private fun AiIconsPreviewTile(
    aiIconsPreviewItem: AiIconsPreviewItem,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val aiIconsGeneratedItem = aiIconsPreviewItem.aiIconsGeneratedItem
    val tileShape = RoundedCornerShape(12.dp)

    val iconImageRequest = remember(
        context,
        aiIconsGeneratedItem.filePath,
        aiIconsPreviewItem.lastModified,
    ) {
        ImageRequest.Builder(context)
            .data(aiIconsGeneratedItem.filePath)
            .memoryCacheKey("${aiIconsGeneratedItem.filePath}_${aiIconsPreviewItem.lastModified}")
            .addLastModifiedToFileCacheKey(true)
            .build()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(tileShape)
            .padding(6.dp),
    ) {
        AsyncImage(
            model = iconImageRequest,
            contentDescription = aiIconsGeneratedItem.label,
            modifier = Modifier.size(48.dp),
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = aiIconsGeneratedItem.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun IconsTextFieldDialog(
    title: String,
    label: String,
    initialValue: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    singleLine: Boolean = true,
    isSecret: Boolean = false,
    isValueValid: (String) -> Boolean = { true },
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }

    var isSecretVisible by remember { mutableStateOf(false) }

    val trimmedValue = value.trim()

    val isError = !isValueValid(trimmedValue)

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )

        OutlinedTextField(
            value = value,
            onValueChange = { currentValue ->
                value = currentValue
            },
            label = {
                Text(text = label)
            },
            placeholder = {
                Text(text = placeholder)
            },
            isError = isError,
            supportingText = if (isError && errorText != null) {
                {
                    Text(text = errorText)
                }
            } else {
                null
            },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            maxLines = if (singleLine) 1 else 6,
            visualTransformation = if (isSecret && !isSecretVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            trailingIcon = if (isSecret) {
                {
                    IconButton(
                        onClick = { isSecretVisible = !isSecretVisible },
                    ) {
                        Icon(
                            imageVector = if (isSecretVisible) {
                                EblanLauncherIcons.VisibilityOff
                            } else {
                                EblanLauncherIcons.Visibility
                            },
                            contentDescription = stringResource(R.string.toggle_api_key_visibility),
                        )
                    }
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                enabled = !isError,
                onClick = {
                    onSave(trimmedValue)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(commonR.string.save))
            }
        }
    }
}
