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
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.organizer.TestAiOrganizerConnectionUseCase
import com.eblan.launcher.feature.settings.aiorganizer.model.AiOrganizerSettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val testAiOrganizerConnectionUseCase: TestAiOrganizerConnectionUseCase,
) : ViewModel() {
    private val _aiConnectionTestResult = MutableStateFlow<AiConnectionTestResult?>(null)

    private val _isTestingConnection = MutableStateFlow(false)

    val aiOrganizerSettingsUiState = combine(
        userDataRepository.userDataFlow,
        _aiConnectionTestResult,
        _isTestingConnection,
    ) { currentUserData, currentAiConnectionTestResult, currentIsTestingConnection ->
        AiOrganizerSettingsUiState.Success(
            aiOrganizerSettings = currentUserData.aiOrganizerSettings,
            aiConnectionTestResult = currentAiConnectionTestResult,
            isTestingConnection = currentIsTestingConnection,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiOrganizerSettingsUiState.Loading,
    )

    private var testConnectionJob: Job? = null

    fun updateAiOrganizerSettings(aiOrganizerSettings: AiOrganizerSettings) {
        viewModelScope.launch {
            userDataRepository.updateAiOrganizerSettings(aiOrganizerSettings)
        }
    }

    fun testConnection(aiOrganizerSettings: AiOrganizerSettings) {
        testConnectionJob?.cancel()
        testConnectionJob = viewModelScope.launch {
            _isTestingConnection.update { true }
            _aiConnectionTestResult.update { null }

            val aiConnectionTestResult = testAiOrganizerConnectionUseCase(
                baseUrl = aiOrganizerSettings.baseUrl,
                model = aiOrganizerSettings.model,
                apiKey = aiOrganizerSettings.apiKey,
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
}
