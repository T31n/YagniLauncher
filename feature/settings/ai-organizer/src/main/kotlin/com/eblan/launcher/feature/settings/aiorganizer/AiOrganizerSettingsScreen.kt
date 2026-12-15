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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanShapes
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerSettingsUiState
import com.eblan.launcher.ui.settings.SettingsCategoryText
import com.eblan.launcher.ui.settings.SettingsColumnItem
import com.eblan.launcher.ui.settings.SettingsItemCard
import com.eblan.launcher.ui.settings.SettingsSwitchItem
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
                    onUpdateAiOrganizerSettings = onUpdateAiOrganizerSettings,
                    onTestConnection = onTestConnection,
                    onResetConnectionTestResult = onResetConnectionTestResult,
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
    onUpdateAiOrganizerSettings: (AiOrganizerSettings) -> Unit,
    onTestConnection: (AiOrganizerSettings) -> Unit,
    onResetConnectionTestResult: () -> Unit,
) {
    var showBaseUrlDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showCustomInstructionsDialog by remember { mutableStateOf(false) }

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

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxSize()
            .padding(EblanSpacing.large),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsSwitchItem(
            title = stringResource(R.string.enable_ai_organizer),
            subtitle = stringResource(R.string.enable_ai_organizer_subtitle),
            checked = aiOrganizerSettings.enableAiOrganizer,
            shape = EblanShapes.single,
            imageVector = EblanLauncherIcons.AutoAwesome,
            onClick = {
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        enableAiOrganizer = !aiOrganizerSettings.enableAiOrganizer,
                    ),
                )
            },
            onCheckedChange = { currentEnableAiOrganizer ->
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        enableAiOrganizer = currentEnableAiOrganizer,
                    ),
                )
            },
        )

        SettingsCategoryText(text = stringResource(R.string.provider_configuration))

        SettingsColumnItem(
            title = stringResource(R.string.base_url),
            subtitle = baseUrlSubtitle,
            shape = EblanShapes.first,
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

        SettingsCategoryText(text = stringResource(R.string.behavior))

        SettingsSwitchItem(
            title = stringResource(R.string.only_unorganized_apps),
            subtitle = stringResource(R.string.only_unorganized_apps_subtitle),
            checked = aiOrganizerSettings.onlyUnorganizedApps,
            shape = EblanShapes.first,
            onClick = {
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        onlyUnorganizedApps = !aiOrganizerSettings.onlyUnorganizedApps,
                    ),
                )
            },
            onCheckedChange = { currentOnlyUnorganizedApps ->
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        onlyUnorganizedApps = currentOnlyUnorganizedApps,
                    ),
                )
            },
        )

        SettingsSwitchItem(
            title = stringResource(R.string.reuse_existing_groups),
            subtitle = stringResource(R.string.reuse_existing_groups_subtitle),
            checked = aiOrganizerSettings.reuseExistingGroups,
            shape = EblanShapes.middle,
            onClick = {
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        reuseExistingGroups = !aiOrganizerSettings.reuseExistingGroups,
                    ),
                )
            },
            onCheckedChange = { currentReuseExistingGroups ->
                onUpdateAiOrganizerSettings(
                    aiOrganizerSettings.copy(
                        reuseExistingGroups = currentReuseExistingGroups,
                    ),
                )
            },
        )

        SettingsItemCard(
            shape = EblanShapes.last,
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

        Spacer(modifier = Modifier.height(EblanSpacing.medium))

        Text(
            modifier = Modifier.padding(horizontal = EblanSpacing.large),
            text = stringResource(R.string.ai_organizer_privacy_notice),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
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
