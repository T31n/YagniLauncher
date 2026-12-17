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
package com.eblan.launcher.feature.settings.aiorganizer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.GenerateOrganizationPlanResult
import com.eblan.launcher.domain.model.organizer.ProposedAppGroup
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerFailedAction
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerSettingsUiState
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerUiState
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsItemCard
import com.eblan.launcher.common.R as commonR

@Composable
internal fun AiOrganizerSettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: AiOrganizerSettingsViewModel = hiltViewModel(),
    onNavigateUp: () -> Unit,
) {
    val aiOrganizerSettingsUiState by viewModel.aiOrganizerSettingsUiState.collectAsStateWithLifecycle()

    AiOrganizerSettingsScreen(
        modifier = modifier,
        aiOrganizerSettingsUiState = aiOrganizerSettingsUiState,
        onNavigateUp = onNavigateUp,
        onUpdateAiOrganizerSettings = viewModel::updateAiOrganizerSettings,
        onTestConnection = viewModel::testConnection,
        onResetConnectionTestResult = viewModel::resetConnectionTestResult,
        onGenerateAppOrganizationPlan = viewModel::generateAppOrganizationPlan,
        onCancelAppOrganizationPlan = viewModel::cancelAppOrganizationPlan,
        onApplyAppOrganizationPlan = viewModel::applyAppOrganizationPlan,
        onResetAppOrganizationPlan = viewModel::resetAppOrganizationPlan,
        onClearAppDrawerOrganization = viewModel::clearAppDrawerOrganization,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiOrganizerSettingsScreen(
    modifier: Modifier = Modifier,
    aiOrganizerSettingsUiState: AiOrganizerSettingsUiState,
    onNavigateUp: () -> Unit,
    onUpdateAiOrganizerSettings: (AiOrganizerSettings) -> Unit,
    onTestConnection: (AiOrganizerSettings) -> Unit,
    onResetConnectionTestResult: () -> Unit,
    onGenerateAppOrganizationPlan: (
        aiOrganizerSettings: AiOrganizerSettings,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) -> Unit,
    onCancelAppOrganizationPlan: () -> Unit,
    onApplyAppOrganizationPlan: (AppOrganizationPlan) -> Unit,
    onResetAppOrganizationPlan: () -> Unit,
    onClearAppDrawerOrganization: (
        clearTags: Boolean,
        clearFolders: Boolean,
    ) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(commonR.string.ai_organizer))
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
            if (aiOrganizerSettingsUiState is AiOrganizerSettingsUiState.Success) {
                Success(
                    aiOrganizerSettings = aiOrganizerSettingsUiState.aiOrganizerSettings,
                    aiConnectionTestResult = aiOrganizerSettingsUiState.aiConnectionTestResult,
                    isTestingConnection = aiOrganizerSettingsUiState.isTestingConnection,
                    aiOrganizerUiState = aiOrganizerSettingsUiState.aiOrganizerUiState,
                    onUpdateAiOrganizerSettings = onUpdateAiOrganizerSettings,
                    onTestConnection = onTestConnection,
                    onResetConnectionTestResult = onResetConnectionTestResult,
                    onGenerateAppOrganizationPlan = onGenerateAppOrganizationPlan,
                    onCancelAppOrganizationPlan = onCancelAppOrganizationPlan,
                    onApplyAppOrganizationPlan = onApplyAppOrganizationPlan,
                    onResetAppOrganizationPlan = onResetAppOrganizationPlan,
                    onClearAppDrawerOrganization = onClearAppDrawerOrganization,
                )
            }
        }
    }
}

@Composable
private fun Success(
    modifier: Modifier = Modifier,
    aiOrganizerSettings: AiOrganizerSettings,
    aiConnectionTestResult: AiConnectionTestResult?,
    isTestingConnection: Boolean,
    aiOrganizerUiState: AiOrganizerUiState,
    onUpdateAiOrganizerSettings: (AiOrganizerSettings) -> Unit,
    onTestConnection: (AiOrganizerSettings) -> Unit,
    onResetConnectionTestResult: () -> Unit,
    onGenerateAppOrganizationPlan: (
        aiOrganizerSettings: AiOrganizerSettings,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) -> Unit,
    onCancelAppOrganizationPlan: () -> Unit,
    onApplyAppOrganizationPlan: (AppOrganizationPlan) -> Unit,
    onResetAppOrganizationPlan: () -> Unit,
    onClearAppDrawerOrganization: (
        clearTags: Boolean,
        clearFolders: Boolean,
    ) -> Unit,
) {
    var showOrganizeAppsDialog by remember { mutableStateOf(false) }
    var showResetOrganizationDialog by remember { mutableStateOf(false) }
    var showBaseUrlDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showCustomInstructionsDialog by remember { mutableStateOf(false) }

    var lastPrompt by rememberSaveable { mutableStateOf("") }
    var lastOnlyUnorganized by rememberSaveable { mutableStateOf(true) }
    var lastReuseExistingGroups by rememberSaveable { mutableStateOf(true) }

    val baseUrlSubtitle = aiOrganizerSettings.baseUrl.ifBlank {
        stringResource(R.string.not_set)
    }

    val modelSubtitle = aiOrganizerSettings.model.ifBlank {
        stringResource(R.string.not_set)
    }

    val apiKeySubtitle = if (aiOrganizerSettings.apiKey.isBlank()) {
        stringResource(R.string.not_set)
    } else {
        stringResource(R.string.api_key_configured)
    }

    val customInstructionsSubtitle = aiOrganizerSettings.customSystemPrompt.ifBlank {
        stringResource(commonR.string.none)
    }

    val isProviderConfigured =
        aiOrganizerSettings.baseUrl.isNotBlank() && aiOrganizerSettings.model.isNotBlank()

    LaunchedEffect(aiOrganizerUiState) {
        if (aiOrganizerUiState is AiOrganizerUiState.Applied) {
            onResetAppOrganizationPlan()
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsColumnItem(
            title = stringResource(R.string.organize_apps),
            subtitle = stringResource(R.string.organize_apps_subtitle),
            shape = EblanShapes.first,
            onClick = { showOrganizeAppsDialog = true },
        )

        SettingsColumnItem(
            title = stringResource(R.string.reset_organization),
            subtitle = stringResource(R.string.reset_organization_subtitle),
            shape = EblanShapes.middle,
            onClick = { showResetOrganizationDialog = true },
        )

        SettingsColumnItem(
            title = stringResource(R.string.base_url),
            subtitle = baseUrlSubtitle,
            shape = EblanShapes.middle,
            onClick = { showBaseUrlDialog = true },
        )

        SettingsColumnItem(
            title = stringResource(R.string.model),
            subtitle = modelSubtitle,
            shape = EblanShapes.middle,
            onClick = { showModelDialog = true },
        )

        SettingsColumnItem(
            title = stringResource(R.string.api_key),
            subtitle = apiKeySubtitle,
            shape = EblanShapes.middle,
            onClick = { showApiKeyDialog = true },
        )

        SettingsItemCard(
            shape = EblanShapes.middle,
            onClick = { showCustomInstructionsDialog = true },
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.custom_instructions),
                    style = MaterialTheme.typography.titleMedium,
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = customInstructionsSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        TestConnectionItem(
            isProviderConfigured = isProviderConfigured,
            aiConnectionTestResult = aiConnectionTestResult,
            isTestingConnection = isTestingConnection,
            onClick = {
                if (!isTestingConnection) {
                    onTestConnection(aiOrganizerSettings)
                }
            },
        )

        Spacer(modifier = Modifier.height(EblanSpacing.medium))

        Text(
            modifier = Modifier.padding(horizontal = EblanSpacing.large),
            text = stringResource(R.string.ai_organizer_privacy_notice),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    if (showOrganizeAppsDialog) {
        OrganizeAppsDialog(
            isProviderConfigured = isProviderConfigured,
            initialPrompt = lastPrompt,
            initialOnlyUnorganized = lastOnlyUnorganized,
            initialReuseExistingGroups = lastReuseExistingGroups,
            onDismissRequest = { showOrganizeAppsDialog = false },
            onOrganize = { currentPrompt, currentOnlyUnorganized, currentReuseExistingGroups ->
                lastPrompt = currentPrompt
                lastOnlyUnorganized = currentOnlyUnorganized
                lastReuseExistingGroups = currentReuseExistingGroups
                showOrganizeAppsDialog = false
                onGenerateAppOrganizationPlan(
                    aiOrganizerSettings,
                    currentPrompt,
                    currentOnlyUnorganized,
                    currentReuseExistingGroups,
                )
            },
        )
    }

    if (aiOrganizerUiState !is AiOrganizerUiState.Idle) {
        AiOrganizerDialog(
            aiOrganizerUiState = aiOrganizerUiState,
            canRetryGenerate = lastPrompt.isNotBlank() && isProviderConfigured,
            onCancelGenerate = onCancelAppOrganizationPlan,
            onApply = onApplyAppOrganizationPlan,
            onDismiss = onResetAppOrganizationPlan,
            onRetryGenerate = {
                onGenerateAppOrganizationPlan(
                    aiOrganizerSettings,
                    lastPrompt,
                    lastOnlyUnorganized,
                    lastReuseExistingGroups,
                )
            },
            onRetryClear = onClearAppDrawerOrganization,
        )
    }

    if (showResetOrganizationDialog) {
        AiOrganizerResetDialog(
            onDismissRequest = { showResetOrganizationDialog = false },
            onConfirm = { clearTags, clearFolders ->
                showResetOrganizationDialog = false
                onClearAppDrawerOrganization(clearTags, clearFolders)
            },
        )
    }

    if (showBaseUrlDialog) {
        AiOrganizerTextFieldDialog(
            title = stringResource(R.string.base_url),
            label = stringResource(R.string.base_url),
            initialValue = aiOrganizerSettings.baseUrl,
            placeholder = stringResource(R.string.base_url_placeholder),
            errorText = stringResource(R.string.base_url_error),
            isValueValid = { currentBaseUrl ->
                currentBaseUrl.isEmpty() ||
                    currentBaseUrl.startsWith("https://") ||
                    currentBaseUrl.startsWith("http://")
            },
            onDismissRequest = { showBaseUrlDialog = false },
            onSave = { currentBaseUrl ->
                onResetConnectionTestResult()
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(baseUrl = currentBaseUrl),
                )
            },
        )
    }

    if (showModelDialog) {
        AiOrganizerTextFieldDialog(
            title = stringResource(R.string.model),
            label = stringResource(R.string.model),
            initialValue = aiOrganizerSettings.model,
            placeholder = stringResource(R.string.model_placeholder),
            onDismissRequest = { showModelDialog = false },
            onSave = { currentModel ->
                onResetConnectionTestResult()
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(model = currentModel),
                )
            },
        )
    }

    if (showApiKeyDialog) {
        AiOrganizerTextFieldDialog(
            title = stringResource(R.string.api_key),
            label = stringResource(R.string.api_key),
            initialValue = aiOrganizerSettings.apiKey,
            placeholder = stringResource(R.string.api_key_placeholder),
            isSecret = true,
            onDismissRequest = { showApiKeyDialog = false },
            onSave = { currentApiKey ->
                onResetConnectionTestResult()
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(apiKey = currentApiKey),
                )
            },
        )
    }

    if (showCustomInstructionsDialog) {
        AiOrganizerTextFieldDialog(
            title = stringResource(R.string.custom_instructions),
            label = stringResource(R.string.custom_instructions),
            initialValue = aiOrganizerSettings.customSystemPrompt,
            placeholder = stringResource(R.string.custom_instructions_placeholder),
            singleLine = false,
            onDismissRequest = { showCustomInstructionsDialog = false },
            onSave = { currentCustomSystemPrompt ->
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(customSystemPrompt = currentCustomSystemPrompt),
                )
            },
        )
    }
}

@Composable
private fun OrganizeAppsDialog(
    isProviderConfigured: Boolean,
    initialPrompt: String,
    initialOnlyUnorganized: Boolean,
    initialReuseExistingGroups: Boolean,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onOrganize: (
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) -> Unit,
) {
    var prompt by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var onlyUnorganized by remember(initialOnlyUnorganized) {
        mutableStateOf(initialOnlyUnorganized)
    }
    var reuseExistingGroups by remember(initialReuseExistingGroups) {
        mutableStateOf(initialReuseExistingGroups)
    }

    val starterPrompts = listOf(
        stringResource(R.string.ai_organizer_starter_by_category),
        stringResource(R.string.ai_organizer_starter_folders_by_category),
        stringResource(R.string.ai_organizer_starter_games_and_social),
    )

    val trimmedPrompt = prompt.trim()

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.organize_apps),
            style = MaterialTheme.typography.titleLarge,
        )

        if (!isProviderConfigured) {
            Text(
                text = stringResource(R.string.ai_organizer_not_configured),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { currentPrompt -> prompt = currentPrompt },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(text = stringResource(R.string.ai_organizer_prompt_label))
            },
            placeholder = {
                Text(text = stringResource(R.string.ai_organizer_prompt_placeholder))
            },
            minLines = 2,
            maxLines = 4,
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            items(starterPrompts) { currentStarterPrompt ->
                SuggestionChip(
                    onClick = { prompt = currentStarterPrompt },
                    label = {
                        Text(text = currentStarterPrompt)
                    },
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
        ) {
            FilterChip(
                selected = onlyUnorganized,
                onClick = { onlyUnorganized = !onlyUnorganized },
                label = {
                    Text(text = stringResource(R.string.ai_organizer_only_unorganized))
                },
            )

            FilterChip(
                selected = reuseExistingGroups,
                onClick = { reuseExistingGroups = !reuseExistingGroups },
                label = {
                    Text(text = stringResource(R.string.ai_organizer_reuse_existing))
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
                enabled = isProviderConfigured && trimmedPrompt.isNotEmpty(),
                onClick = {
                    onOrganize(
                        trimmedPrompt,
                        onlyUnorganized,
                        reuseExistingGroups,
                    )
                },
            ) {
                Text(text = stringResource(R.string.ai_organizer_organize))
            }
        }
    }
}

@Composable
private fun AiOrganizerDialog(
    aiOrganizerUiState: AiOrganizerUiState,
    canRetryGenerate: Boolean,
    modifier: Modifier = Modifier,
    onCancelGenerate: () -> Unit,
    onApply: (AppOrganizationPlan) -> Unit,
    onDismiss: () -> Unit,
    onRetryGenerate: () -> Unit,
    onRetryClear: (clearTags: Boolean, clearFolders: Boolean) -> Unit,
) {
    when (aiOrganizerUiState) {
        AiOrganizerUiState.Idle,
        AiOrganizerUiState.Applied,
        -> Unit

        is AiOrganizerUiState.Generating -> {
            val statusText = if (aiOrganizerUiState.totalBatches > 1) {
                stringResource(
                    R.string.ai_organizer_generating_batch,
                    aiOrganizerUiState.currentBatch,
                    aiOrganizerUiState.totalBatches,
                )
            } else {
                stringResource(R.string.ai_organizer_generating)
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
                    text = stringResource(R.string.organize_apps),
                    style = MaterialTheme.typography.titleLarge,
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (aiOrganizerUiState.totalBatches > 1) {
                    LinearProgressIndicator(
                        progress = {
                            aiOrganizerUiState.currentBatch.toFloat() /
                                aiOrganizerUiState.totalBatches.toFloat()
                        },
                        modifier = Modifier.fillMaxWidth(),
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
                    TextButton(onClick = onCancelGenerate) {
                        Text(text = stringResource(commonR.string.cancel))
                    }
                }
            }
        }

        is AiOrganizerUiState.Generated -> {
            when (
                val generateOrganizationPlanResult =
                    aiOrganizerUiState.generateOrganizationPlanResult
            ) {
                is GenerateOrganizationPlanResult.Success -> {
                    AiOrganizerPreviewDialog(
                        appOrganizationPlan = generateOrganizationPlanResult.plan,
                        modifier = modifier,
                        onDismiss = onDismiss,
                        onApply = onApply,
                    )
                }

                GenerateOrganizationPlanResult.NoEligibleApps -> {
                    EblanDialog(
                        modifier = modifier,
                        onDismissRequest = onDismiss,
                    ) {
                        Text(
                            text = stringResource(commonR.string.ai_organizer),
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Text(
                            text = stringResource(R.string.ai_organizer_no_eligible_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(text = stringResource(commonR.string.okay))
                            }
                        }
                    }
                }

                is GenerateOrganizationPlanResult.Failure -> {
                    AiOrganizerErrorDialog(
                        message = generateOrganizationPlanResult.message,
                        canRetry = canRetryGenerate,
                        modifier = modifier,
                        onDismiss = onDismiss,
                        onRetry = onRetryGenerate,
                    )
                }
            }
        }

        AiOrganizerUiState.Applying -> {
            EblanDialog(
                modifier = modifier,
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ),
                onDismissRequest = {},
            ) {
                Text(
                    text = stringResource(commonR.string.ai_organizer),
                    style = MaterialTheme.typography.titleLarge,
                )

                Text(
                    text = stringResource(R.string.ai_organizer_applying),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        is AiOrganizerUiState.ApplyFailed -> {
            AiOrganizerErrorDialog(
                message = aiOrganizerUiState.message,
                canRetry = true,
                modifier = modifier,
                onDismiss = onDismiss,
                onRetry = {
                    when (val failedAction = aiOrganizerUiState.failedAction) {
                        is AiOrganizerFailedAction.Apply -> {
                            onApply(failedAction.appOrganizationPlan)
                        }

                        is AiOrganizerFailedAction.Clear -> {
                            onRetryClear(
                                failedAction.clearTags,
                                failedAction.clearFolders,
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun AiOrganizerPreviewDialog(
    appOrganizationPlan: AppOrganizationPlan,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onApply: (AppOrganizationPlan) -> Unit,
) {
    var currentAppOrganizationPlan by remember(appOrganizationPlan) {
        mutableStateOf(appOrganizationPlan)
    }

    val targetTitle = when (currentAppOrganizationPlan) {
        is AppOrganizationPlan.Tags -> stringResource(R.string.ai_organizer_proposed_tags)
        is AppOrganizationPlan.Folders -> stringResource(R.string.ai_organizer_proposed_folders)
    }

    val enabledGroups = currentAppOrganizationPlan.groups.filter { currentProposedAppGroup ->
        currentProposedAppGroup.isEnabled
    }

    val enabledAppsCount = enabledGroups
        .asSequence()
        .flatMap { currentProposedAppGroup -> currentProposedAppGroup.apps.asSequence() }
        .distinctBy { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber
        }
        .count()

    EblanDialog(
        modifier = modifier,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        onDismissRequest = {},
    ) {
        Text(
            text = targetTitle,
            style = MaterialTheme.typography.titleLarge,
        )

        Text(
            text = stringResource(
                R.string.ai_organizer_preview_summary,
                enabledGroups.size,
                currentAppOrganizationPlan.groups.size,
                enabledAppsCount,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )

        if (currentAppOrganizationPlan is AppOrganizationPlan.Folders) {
            Text(
                text = stringResource(R.string.ai_organizer_folders_personal_profile_note),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            items(
                items = currentAppOrganizationPlan.groups,
                key = { currentProposedAppGroup -> currentProposedAppGroup.id },
            ) { currentProposedAppGroup ->
                ProposedAppGroupCard(
                    proposedAppGroup = currentProposedAppGroup,
                    onToggle = {
                        currentAppOrganizationPlan = toggleProposedAppGroup(
                            appOrganizationPlan = currentAppOrganizationPlan,
                            groupId = currentProposedAppGroup.id,
                        )
                    },
                )
            }
        }

        if (currentAppOrganizationPlan.uncategorizedApps.isNotEmpty()) {
            Text(
                text = stringResource(
                    R.string.ai_organizer_uncategorized_count,
                    currentAppOrganizationPlan.uncategorizedApps.size,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(commonR.string.cancel))
            }

            TextButton(
                enabled = enabledGroups.isNotEmpty(),
                onClick = { onApply(currentAppOrganizationPlan) },
            ) {
                Text(text = stringResource(R.string.ai_organizer_apply))
            }
        }
    }
}

@Composable
private fun ProposedAppGroupCard(
    proposedAppGroup: ProposedAppGroup,
    onToggle: () -> Unit,
) {
    val isNewGroup =
        proposedAppGroup.existingTagId == null && proposedAppGroup.existingFolderId == null

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onToggle,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(EblanSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
            ) {
                Checkbox(
                    checked = proposedAppGroup.isEnabled,
                    onCheckedChange = { onToggle() },
                )

                Text(
                    modifier = Modifier.weight(1f),
                    text = proposedAppGroup.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isNewGroup) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            modifier = Modifier.padding(
                                horizontal = EblanSpacing.small,
                                vertical = 2.dp,
                            ),
                            text = stringResource(R.string.ai_organizer_new_badge),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Text(
                    text = proposedAppGroup.apps.size.toString(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
                verticalArrangement = Arrangement.spacedBy(EblanSpacing.extraSmall),
            ) {
                proposedAppGroup.apps.forEach { currentEblanApplicationInfo ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            modifier = Modifier.padding(
                                horizontal = EblanSpacing.small,
                                vertical = EblanSpacing.extraSmall,
                            ),
                            text = currentEblanApplicationInfo.customLabel
                                ?: currentEblanApplicationInfo.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiOrganizerErrorDialog(
    message: String,
    canRetry: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    val displayMessage = message.ifBlank {
        stringResource(R.string.ai_organizer_unknown_error)
    }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.ai_organizer_error),
            style = MaterialTheme.typography.titleLarge,
        )

        Text(
            text = displayMessage,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(
                        if (canRetry) commonR.string.cancel else commonR.string.okay,
                    ),
                )
            }

            if (canRetry) {
                TextButton(onClick = onRetry) {
                    Text(text = stringResource(R.string.ai_organizer_retry))
                }
            }
        }
    }
}

@Composable
private fun AiOrganizerResetDialog(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onConfirm: (clearTags: Boolean, clearFolders: Boolean) -> Unit,
) {
    var clearTags by remember { mutableStateOf(true) }
    var clearFolders by remember { mutableStateOf(true) }

    EblanDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
    ) {
        Text(
            text = stringResource(R.string.ai_organizer_reset_title),
            style = MaterialTheme.typography.titleLarge,
        )

        Text(
            text = stringResource(R.string.ai_organizer_reset_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { clearTags = !clearTags }
                    .padding(vertical = EblanSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = clearTags,
                    onCheckedChange = { currentClearTags -> clearTags = currentClearTags },
                )

                Spacer(modifier = Modifier.width(EblanSpacing.small))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_organizer_reset_tags),
                        style = MaterialTheme.typography.titleSmall,
                    )

                    Text(
                        text = stringResource(R.string.ai_organizer_reset_tags_subtitle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { clearFolders = !clearFolders }
                    .padding(vertical = EblanSpacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = clearFolders,
                    onCheckedChange = { currentClearFolders -> clearFolders = currentClearFolders },
                )

                Spacer(modifier = Modifier.width(EblanSpacing.small))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_organizer_reset_folders),
                        style = MaterialTheme.typography.titleSmall,
                    )

                    Text(
                        text = stringResource(R.string.ai_organizer_reset_folders_subtitle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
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
                enabled = clearTags || clearFolders,
                onClick = { onConfirm(clearTags, clearFolders) },
            ) {
                Text(text = stringResource(R.string.ai_organizer_reset))
            }
        }
    }
}

@Composable
private fun TestConnectionItem(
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

        aiConnectionTestResult is AiConnectionTestResult.Failure -> aiConnectionTestResult.message

        isProviderConfigured -> stringResource(R.string.test_connection_idle)

        else -> stringResource(R.string.test_connection_missing_fields)
    }

    val subtitleColor = when {
        isTestingConnection -> MaterialTheme.colorScheme.onSurfaceVariant
        aiConnectionTestResult is AiConnectionTestResult.Success -> MaterialTheme.colorScheme.primary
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

            aiConnectionTestResult is AiConnectionTestResult.Success -> {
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
private fun AiOrganizerTextFieldDialog(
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

    val visualTransformation = if (isSecret && !isSecretVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    val trailingIcon: (@Composable () -> Unit)? = if (isSecret) {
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
    }

    val supportingText: (@Composable () -> Unit)? = if (isError && errorText != null) {
        {
            Text(text = errorText)
        }
    } else {
        null
    }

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
            supportingText = supportingText,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            maxLines = if (singleLine) 1 else 6,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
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

private fun toggleProposedAppGroup(
    appOrganizationPlan: AppOrganizationPlan,
    groupId: String,
): AppOrganizationPlan {
    val updatedProposedAppGroups = appOrganizationPlan.groups.map { currentProposedAppGroup ->
        if (currentProposedAppGroup.id == groupId) {
            currentProposedAppGroup.copy(isEnabled = !currentProposedAppGroup.isEnabled)
        } else {
            currentProposedAppGroup
        }
    }

    val enabledAppKeys = updatedProposedAppGroups
        .asSequence()
        .filter { currentProposedAppGroup -> currentProposedAppGroup.isEnabled }
        .flatMap { currentProposedAppGroup -> currentProposedAppGroup.apps.asSequence() }
        .map { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber
        }
        .toSet()

    val updatedUncategorizedApps = (
        appOrganizationPlan.uncategorizedApps.asSequence() +
            updatedProposedAppGroups.asSequence().flatMap { currentProposedAppGroup ->
                currentProposedAppGroup.apps.asSequence()
            }
        )
        .distinctBy { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber
        }
        .filterNot { currentEblanApplicationInfo ->
            (currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber) in
                enabledAppKeys
        }
        .toList()

    return when (appOrganizationPlan) {
        is AppOrganizationPlan.Tags -> appOrganizationPlan.copy(
            groups = updatedProposedAppGroups,
            uncategorizedApps = updatedUncategorizedApps,
        )

        is AppOrganizationPlan.Folders -> appOrganizationPlan.copy(
            groups = updatedProposedAppGroups,
            uncategorizedApps = updatedUncategorizedApps,
        )
    }
}
