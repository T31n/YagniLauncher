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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.GenerateOrganizationPlanResult
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.repository.AiOrganizerRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.organizer.ApplyFolderOrganizationPlanUseCase
import com.eblan.launcher.domain.usecase.organizer.ApplyTagOrganizationPlanUseCase
import com.eblan.launcher.domain.usecase.organizer.ClearAppDrawerOrganizationUseCase
import com.eblan.launcher.domain.usecase.organizer.GenerateAppOrganizationPlanUseCase
import com.eblan.launcher.domain.usecase.organizer.ToggleProposedAppGroupUseCase
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerFailedAction
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerSettingsUiState
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class AiOrganizerSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    private val aiOrganizerRepository: AiOrganizerRepository,
    private val generateAppOrganizationPlanUseCase: GenerateAppOrganizationPlanUseCase,
    private val applyTagOrganizationPlanUseCase: ApplyTagOrganizationPlanUseCase,
    private val applyFolderOrganizationPlanUseCase: ApplyFolderOrganizationPlanUseCase,
    private val clearAppDrawerOrganizationUseCase: ClearAppDrawerOrganizationUseCase,
    private val toggleProposedAppGroupUseCase: ToggleProposedAppGroupUseCase,
) : ViewModel() {
    private val _aiConnectionTestResult = MutableStateFlow<AiConnectionTestResult?>(null)

    private val _isTestingConnection = MutableStateFlow(false)

    private val _aiOrganizerUiState = MutableStateFlow<AiOrganizerUiState>(AiOrganizerUiState.Idle)

    val aiOrganizerSettingsUiState = combine(
        userDataRepository.userDataFlow,
        _aiConnectionTestResult,
        _isTestingConnection,
        _aiOrganizerUiState,
    ) {
            currentUserData,
            currentAiConnectionTestResult,
            currentIsTestingConnection,
            currentAiOrganizerUiState,
        ->
        AiOrganizerSettingsUiState.Success(
            aiOrganizerSettings = currentUserData.aiOrganizerSettings,
            aiConnectionTestResult = currentAiConnectionTestResult,
            isTestingConnection = currentIsTestingConnection,
            aiOrganizerUiState = currentAiOrganizerUiState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiOrganizerSettingsUiState.Loading,
    )

    private var testConnectionJob: Job? = null

    private var aiOrganizerGenerateJob: Job? = null

    private var aiOrganizerApplyJob: Job? = null

    fun updateAiOrganizerSettings(aiOrganizerSettings: AiOrganizerSettings) {
        viewModelScope.launch {
            userDataRepository.updateAiOrganizerSettings(aiOrganizerSettings)
        }
    }

    fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ) {
        testConnectionJob?.cancel()
        testConnectionJob = viewModelScope.launch {
            _isTestingConnection.update { true }
            _aiConnectionTestResult.update { null }

            val aiConnectionTestResult = aiOrganizerRepository.testConnection(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
            )

            _aiConnectionTestResult.update { aiConnectionTestResult }
            _isTestingConnection.update { false }
        }
    }

    fun resetConnectionTestResult() {
        testConnectionJob?.cancel()
        _isTestingConnection.update { false }
        _aiConnectionTestResult.update { null }
    }

    fun generateAppOrganizationPlan(
        baseUrl: String,
        model: String,
        apiKey: String,
        customSystemPrompt: String,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
    ) {
        if (aiOrganizerApplyJob?.isActive == true) return

        aiOrganizerGenerateJob?.cancel()
        aiOrganizerGenerateJob = viewModelScope.launch {
            _aiOrganizerUiState.update {
                AiOrganizerUiState.Generating(
                    currentBatch = 1,
                    totalBatches = 1,
                )
            }

            val generateOrganizationPlanResult = generateAppOrganizationPlanUseCase(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                customSystemPrompt = customSystemPrompt,
                prompt = prompt,
                onlyUnorganized = onlyUnorganized,
                reuseExistingGroups = reuseExistingGroups,
                onBatchProgress = { currentBatch, totalBatches ->
                    _aiOrganizerUiState.update {
                        AiOrganizerUiState.Generating(
                            currentBatch = currentBatch,
                            totalBatches = totalBatches,
                        )
                    }
                },
            )

            _aiOrganizerUiState.update {
                AiOrganizerUiState.Generated(generateOrganizationPlanResult)
            }
        }
    }

    fun cancelAppOrganizationPlan() {
        aiOrganizerGenerateJob?.cancel()
        aiOrganizerGenerateJob = null

        if (aiOrganizerApplyJob?.isActive != true) {
            _aiOrganizerUiState.update { AiOrganizerUiState.Idle }
        }
    }

    fun toggleProposedAppGroup(groupId: String) {
        viewModelScope.launch {
            val currentAiOrganizerUiState = _aiOrganizerUiState.value
            if (currentAiOrganizerUiState is AiOrganizerUiState.Generated &&
                currentAiOrganizerUiState.generateOrganizationPlanResult is GenerateOrganizationPlanResult.Success
            ) {
                val updatedAppOrganizationPlan = toggleProposedAppGroupUseCase(
                    appOrganizationPlan = currentAiOrganizerUiState.generateOrganizationPlanResult.plan,
                    groupId = groupId,
                )

                _aiOrganizerUiState.update { latestAiOrganizerUiState ->
                    if (latestAiOrganizerUiState == currentAiOrganizerUiState) {
                        AiOrganizerUiState.Generated(
                            GenerateOrganizationPlanResult.Success(updatedAppOrganizationPlan),
                        )
                    } else {
                        latestAiOrganizerUiState
                    }
                }
            }
        }
    }

    fun applyAppOrganizationPlan(appOrganizationPlan: AppOrganizationPlan) {
        if (aiOrganizerApplyJob?.isActive == true) return

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            _aiOrganizerUiState.update {
                AiOrganizerUiState.ApplyFailed(
                    message = throwable.message.orEmpty(),
                    failedAction = AiOrganizerFailedAction.Apply(appOrganizationPlan),
                )
            }
        }

        aiOrganizerGenerateJob?.cancel()
        aiOrganizerGenerateJob = null
        aiOrganizerApplyJob = viewModelScope.launch(exceptionHandler) {
            _aiOrganizerUiState.update { AiOrganizerUiState.Applying }

            when (appOrganizationPlan) {
                is AppOrganizationPlan.Tags -> {
                    applyTagOrganizationPlanUseCase(appOrganizationPlan)
                }

                is AppOrganizationPlan.Folders -> {
                    applyFolderOrganizationPlanUseCase(appOrganizationPlan)
                }
            }

            _aiOrganizerUiState.update { AiOrganizerUiState.Applied }
        }
    }

    fun resetAppOrganizationPlan() {
        aiOrganizerGenerateJob?.cancel()
        aiOrganizerGenerateJob = null

        if (aiOrganizerApplyJob?.isActive != true) {
            _aiOrganizerUiState.update { AiOrganizerUiState.Idle }
        }
    }

    fun clearAppDrawerOrganization(
        clearTags: Boolean,
        clearFolders: Boolean,
    ) {
        if (aiOrganizerApplyJob?.isActive == true) return

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            _aiOrganizerUiState.update {
                AiOrganizerUiState.ApplyFailed(
                    message = throwable.message.orEmpty(),
                    failedAction = AiOrganizerFailedAction.Clear(
                        clearTags = clearTags,
                        clearFolders = clearFolders,
                    ),
                )
            }
        }

        aiOrganizerGenerateJob?.cancel()
        aiOrganizerGenerateJob = null
        aiOrganizerApplyJob = viewModelScope.launch(exceptionHandler) {
            _aiOrganizerUiState.update { AiOrganizerUiState.Applying }

            clearAppDrawerOrganizationUseCase(
                clearTags = clearTags,
                clearFolders = clearFolders,
            )

            _aiOrganizerUiState.update { AiOrganizerUiState.Applied }
        }
    }
}
