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
package com.eblan.launcher.feature.home.screen.application.organizer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eblan.launcher.designsystem.component.EblanDialog
import com.eblan.launcher.designsystem.icon.EblanLauncherIcons
import com.eblan.launcher.designsystem.theme.EblanSpacing
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.GenerateOrganizationPlanResult
import com.eblan.launcher.domain.model.organizer.ProposedAppGroup
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.feature.home.R
import com.eblan.launcher.feature.home.model.AiOrganizerFailedAction
import com.eblan.launcher.feature.home.model.AiOrganizerUiState
import com.eblan.launcher.common.R as commonR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiOrganizerBottomSheet(
    aiOrganizerSettings: AiOrganizerSettings,
    aiOrganizerUiState: AiOrganizerUiState,
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onGenerateAppOrganizationPlan: (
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var prompt by remember { mutableStateOf("") }

    var showResetDialog by remember { mutableStateOf(false) }

    var onlyUnorganized by remember { mutableStateOf(true) }

    var reuseExistingGroups by remember { mutableStateOf(true) }

    val isProviderConfigured =
        aiOrganizerSettings.baseUrl.isNotBlank() && aiOrganizerSettings.model.isNotBlank()

    LaunchedEffect(aiOrganizerUiState) {
        if (aiOrganizerUiState is AiOrganizerUiState.Applied) {
            onResetAppOrganizationPlan()
            onDismissRequest()
        }
    }

    ModalBottomSheet(
        modifier = modifier,
        sheetState = sheetState,
        onDismissRequest = {
            when (aiOrganizerUiState) {
                AiOrganizerUiState.Applying -> Unit

                is AiOrganizerUiState.Generating -> {
                    onCancelAppOrganizationPlan()
                    onDismissRequest()
                }

                else -> {
                    onResetAppOrganizationPlan()
                    onDismissRequest()
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(
                    start = EblanSpacing.large,
                    end = EblanSpacing.large,
                    bottom = EblanSpacing.large,
                ),
            verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
        ) {
            AiOrganizerSheetHeader(
                isResetEnabled = aiOrganizerUiState !is AiOrganizerUiState.Generating &&
                    aiOrganizerUiState !is AiOrganizerUiState.Applying,
                onResetClick = { showResetDialog = true },
            )

            when (aiOrganizerUiState) {
                AiOrganizerUiState.Idle -> {
                    if (isProviderConfigured) {
                        AiOrganizerPromptContent(
                            prompt = prompt,
                            onlyUnorganized = onlyUnorganized,
                            reuseExistingGroups = reuseExistingGroups,
                            onPromptChange = { currentPrompt -> prompt = currentPrompt },
                            onToggleOnlyUnorganized = { onlyUnorganized = !onlyUnorganized },
                            onToggleReuseExistingGroups = {
                                reuseExistingGroups = !reuseExistingGroups
                            },
                            onOrganize = {
                                onGenerateAppOrganizationPlan(
                                    prompt.trim(),
                                    onlyUnorganized,
                                    reuseExistingGroups,
                                )
                            },
                        )
                    } else {
                        AiOrganizerNotConfiguredContent(
                            onOpenSettings = {
                                onDismissRequest()
                                onOpenSettings()
                            },
                        )
                    }
                }

                is AiOrganizerUiState.Generating -> {
                    AiOrganizerGeneratingContent(
                        currentBatch = aiOrganizerUiState.currentBatch,
                        totalBatches = aiOrganizerUiState.totalBatches,
                        onCancel = onCancelAppOrganizationPlan,
                    )
                }

                is AiOrganizerUiState.Generated -> {
                    when (
                        val generateOrganizationPlanResult =
                            aiOrganizerUiState.generateOrganizationPlanResult
                    ) {
                        is GenerateOrganizationPlanResult.Success -> {
                            AiOrganizerPreviewContent(
                                modifier = Modifier.weight(1f, fill = false),
                                appOrganizationPlan = generateOrganizationPlanResult.plan,
                                onBack = onResetAppOrganizationPlan,
                                onApply = onApplyAppOrganizationPlan,
                            )
                        }

                        GenerateOrganizationPlanResult.NoEligibleApps -> {
                            AiOrganizerNoEligibleAppsContent(
                                onBack = onResetAppOrganizationPlan,
                            )
                        }

                        is GenerateOrganizationPlanResult.Failure -> {
                            AiOrganizerErrorContent(
                                message = generateOrganizationPlanResult.message,
                                canRetry = prompt.isNotBlank() && isProviderConfigured,
                                onBack = onResetAppOrganizationPlan,
                                onRetry = {
                                    onGenerateAppOrganizationPlan(
                                        prompt.trim(),
                                        onlyUnorganized,
                                        reuseExistingGroups,
                                    )
                                },
                            )
                        }
                    }
                }

                AiOrganizerUiState.Applying -> {
                    AiOrganizerApplyingContent()
                }

                is AiOrganizerUiState.ApplyFailed -> {
                    AiOrganizerErrorContent(
                        message = aiOrganizerUiState.message,
                        canRetry = true,
                        onBack = onResetAppOrganizationPlan,
                        onRetry = {
                            when (val failedAction = aiOrganizerUiState.failedAction) {
                                is AiOrganizerFailedAction.Apply -> {
                                    onApplyAppOrganizationPlan(failedAction.appOrganizationPlan)
                                }

                                is AiOrganizerFailedAction.Clear -> {
                                    onClearAppDrawerOrganization(
                                        failedAction.clearTags,
                                        failedAction.clearFolders,
                                    )
                                }
                            }
                        },
                    )
                }

                AiOrganizerUiState.Applied -> Unit
            }
        }
    }

    if (showResetDialog) {
        AiOrganizerResetDialog(
            onDismissRequest = { showResetDialog = false },
            onConfirm = { clearTags, clearFolders ->
                showResetDialog = false
                onClearAppDrawerOrganization(clearTags, clearFolders)
            },
        )
    }
}

@Composable
private fun AiOrganizerSheetHeader(
    isResetEnabled: Boolean,
    onResetClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = EblanLauncherIcons.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.width(EblanSpacing.small))

        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(commonR.string.ai_organizer),
            style = MaterialTheme.typography.titleLarge,
        )

        IconButton(
            enabled = isResetEnabled,
            onClick = onResetClick,
        ) {
            Icon(
                imageVector = EblanLauncherIcons.RestartAlt,
                contentDescription = stringResource(R.string.ai_organizer_reset),
            )
        }
    }
}

@Composable
private fun AiOrganizerResetDialog(
    onDismissRequest: () -> Unit,
    onConfirm: (clearTags: Boolean, clearFolders: Boolean) -> Unit,
) {
    var clearTags by remember { mutableStateOf(true) }
    var clearFolders by remember { mutableStateOf(true) }

    EblanDialog(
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

            Spacer(modifier = Modifier.width(EblanSpacing.small))

            Button(
                enabled = clearTags || clearFolders,
                onClick = { onConfirm(clearTags, clearFolders) },
            ) {
                Text(text = stringResource(R.string.ai_organizer_reset))
            }
        }
    }
}

@Composable
private fun AiOrganizerNotConfiguredContent(
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        Text(
            text = stringResource(R.string.ai_organizer_not_configured),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenSettings,
        ) {
            Text(text = stringResource(R.string.ai_organizer_open_settings))
        }
    }
}

@Composable
private fun AiOrganizerPromptContent(
    prompt: String,
    onlyUnorganized: Boolean,
    reuseExistingGroups: Boolean,
    onPromptChange: (String) -> Unit,
    onToggleOnlyUnorganized: () -> Unit,
    onToggleReuseExistingGroups: () -> Unit,
    onOrganize: () -> Unit,
) {
    val starterPrompts = listOf(
        stringResource(R.string.ai_organizer_starter_by_category),
        stringResource(R.string.ai_organizer_starter_folders_by_category),
        stringResource(R.string.ai_organizer_starter_games_and_social),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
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
                    onClick = { onPromptChange(currentStarterPrompt) },
                    label = {
                        Text(text = currentStarterPrompt)
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            FilterChip(
                selected = onlyUnorganized,
                onClick = onToggleOnlyUnorganized,
                label = {
                    Text(text = stringResource(R.string.ai_organizer_only_unorganized))
                },
            )

            FilterChip(
                selected = reuseExistingGroups,
                onClick = onToggleReuseExistingGroups,
                label = {
                    Text(text = stringResource(R.string.ai_organizer_reuse_existing))
                },
            )
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = prompt.isNotBlank(),
            onClick = onOrganize,
        ) {
            Icon(
                imageVector = EblanLauncherIcons.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )

            Spacer(modifier = Modifier.width(EblanSpacing.small))

            Text(text = stringResource(R.string.ai_organizer_organize))
        }
    }
}

@Composable
private fun AiOrganizerGeneratingContent(
    currentBatch: Int,
    totalBatches: Int,
    onCancel: () -> Unit,
) {
    val statusText = if (totalBatches > 1) {
        stringResource(R.string.ai_organizer_generating_batch, currentBatch, totalBatches)
    } else {
        stringResource(R.string.ai_organizer_generating)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = EblanSpacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        CircularProgressIndicator()

        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )

        OutlinedButton(onClick = onCancel) {
            Text(text = stringResource(commonR.string.cancel))
        }
    }
}

@Composable
private fun AiOrganizerPreviewContent(
    appOrganizationPlan: AppOrganizationPlan,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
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

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.small),
    ) {
        Text(
            text = targetTitle,
            style = MaterialTheme.typography.titleMedium,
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
                .heightIn(max = 360.dp),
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

        Spacer(modifier = Modifier.height(EblanSpacing.extraSmall))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onBack,
            ) {
                Text(text = stringResource(R.string.ai_organizer_back))
            }

            Button(
                modifier = Modifier.weight(1f),
                enabled = enabledGroups.isNotEmpty(),
                onClick = { onApply(currentAppOrganizationPlan) },
            ) {
                Text(text = stringResource(R.string.ai_organizer_apply))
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
private fun AiOrganizerApplyingContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = EblanSpacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        CircularProgressIndicator()

        Text(
            text = stringResource(R.string.ai_organizer_applying),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun AiOrganizerNoEligibleAppsContent(
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        Text(
            text = stringResource(R.string.ai_organizer_no_eligible_apps),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onBack,
        ) {
            Text(text = stringResource(R.string.ai_organizer_back))
        }
    }
}

@Composable
private fun AiOrganizerErrorContent(
    message: String,
    canRetry: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val displayMessage = message.ifBlank {
        stringResource(R.string.ai_organizer_unknown_error)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EblanSpacing.medium),
    ) {
        Text(
            text = displayMessage,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EblanSpacing.small),
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onBack,
            ) {
                Text(text = stringResource(R.string.ai_organizer_back))
            }

            if (canRetry) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onRetry,
                ) {
                    Text(text = stringResource(R.string.ai_organizer_retry))
                }
            }
        }
    }
}
