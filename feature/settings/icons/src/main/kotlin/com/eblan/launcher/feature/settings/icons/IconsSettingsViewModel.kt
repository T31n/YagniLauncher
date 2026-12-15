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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.GenerateAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.TestAiIconsConnectionUseCase
import com.eblan.launcher.domain.usecase.iconpack.DeleteIconPackUseCase
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.feature.settings.icons.model.AiIconsGenerationUiState
import com.eblan.launcher.feature.settings.icons.model.AiIconsPreviewItem
import com.eblan.launcher.feature.settings.icons.model.IconPackCacheProgress
import com.eblan.launcher.feature.settings.icons.model.IconsSettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
internal class IconsSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val aiIconsRepository: AiIconsRepository,
    private val updateIconPacksUseCase: UpdateIconPacksUseCase,
    private val deleteIconPackUseCase: DeleteIconPackUseCase,
    private val generateAiIconsUseCase: GenerateAiIconsUseCase,
    private val deleteAiIconsUseCase: DeleteAiIconsUseCase,
    private val testAiIconsConnectionUseCase: TestAiIconsConnectionUseCase,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _iconPackCacheProgress = MutableStateFlow(IconPackCacheProgress())

    private val _aiConnectionTestResult = MutableStateFlow<AiConnectionTestResult?>(null)

    private val _isTestingConnection = MutableStateFlow(false)

    private val _aiIconsGenerationUiState =
        MutableStateFlow<AiIconsGenerationUiState>(AiIconsGenerationUiState.Idle)

    private val repositoryDataFlow = combine(
        userDataRepository.userDataFlow,
        eblanIconPackInfoRepository.eblanIconPacksFlow,
        aiIconsRepository.aiIconsFlow,
    ) { currentUserData, currentEblanIconPackInfos, currentAiIconsList ->
        IconsRepositoryData(
            iconsSettings = currentUserData.iconsSettings,
            aiOrganizerSettings = currentUserData.aiOrganizerSettings,
            eblanIconPackInfos = currentEblanIconPackInfos,
            aiIconsList = currentAiIconsList,
        )
    }

    private val transientUiStateFlow = combine(
        _iconPackCacheProgress,
        _aiConnectionTestResult,
        _isTestingConnection,
        _aiIconsGenerationUiState,
    ) {
            currentIconPackCacheProgress,
            currentAiConnectionTestResult,
            currentIsTestingConnection,
            currentAiIconsGenerationUiState,
        ->
        IconsTransientUiState(
            iconPackCacheProgress = currentIconPackCacheProgress,
            aiConnectionTestResult = currentAiConnectionTestResult,
            isTestingConnection = currentIsTestingConnection,
            aiIconsGenerationUiState = currentAiIconsGenerationUiState,
        )
    }

    val iconsSettingsUiState = combine(
        repositoryDataFlow,
        transientUiStateFlow,
    ) { currentIconsRepositoryData, currentIconsTransientUiState ->
        IconsSettingsUiState.Success(
            iconsSettings = currentIconsRepositoryData.iconsSettings,
            aiOrganizerSettings = currentIconsRepositoryData.aiOrganizerSettings,
            eblanIconPackInfos = currentIconsRepositoryData.eblanIconPackInfos,
            aiIconsList = currentIconsRepositoryData.aiIconsList,
            iconPackCacheProgress = currentIconsTransientUiState.iconPackCacheProgress,
            aiConnectionTestResult = currentIconsTransientUiState.aiConnectionTestResult,
            isTestingConnection = currentIconsTransientUiState.isTestingConnection,
            aiIconsGenerationUiState = currentIconsTransientUiState.aiIconsGenerationUiState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = IconsSettingsUiState.Loading,
    )

    private var iconPackInfoJob: Job? = null

    private var testConnectionJob: Job? = null

    private var generateAiIconsJob: Job? = null

    fun updateIconsSettings(iconsSettings: IconsSettings) {
        viewModelScope.launch {
            userDataRepository.updateIconsSettings(iconsSettings)
        }
    }

    fun updateIconPackInfo(iconPackPackageName: String) {
        iconPackInfoJob?.cancel()

        _iconPackCacheProgress.update {
            IconPackCacheProgress(
                isInProgress = true,
                progress = 0f,
            )
        }

        iconPackInfoJob = viewModelScope.launch {
            updateIconPacksUseCase(
                iconPackPackageName = iconPackPackageName,
                onProgress = { currentProgress ->
                    _iconPackCacheProgress.update { currentIconPackCacheProgress ->
                        currentIconPackCacheProgress.copy(progress = currentProgress)
                    }
                },
            )

            _iconPackCacheProgress.update { IconPackCacheProgress() }
        }
    }

    fun cancelUpdateIconPackInfo() {
        iconPackInfoJob?.cancel()
        iconPackInfoJob = null
        _iconPackCacheProgress.update { IconPackCacheProgress() }
    }

    fun deleteIconPackInfo(eblanIconPackInfo: EblanIconPackInfo) {
        viewModelScope.launch {
            deleteIconPackUseCase(eblanIconPackInfo)
        }
    }

    fun testAiIconsConnection(
        aiIconsSettings: AiIconsSettings,
        aiOrganizerSettings: AiOrganizerSettings,
    ) {
        testConnectionJob?.cancel()
        testConnectionJob = viewModelScope.launch {
            _isTestingConnection.update { true }
            _aiConnectionTestResult.update { null }

            val aiConnectionTestResult = testAiIconsConnectionUseCase(
                aiIconsSettings = aiIconsSettings,
                aiOrganizerSettings = aiOrganizerSettings,
            )

            _aiConnectionTestResult.update { aiConnectionTestResult }
            _isTestingConnection.update { false }
        }
    }

    fun resetAiConnectionTestResult() {
        testConnectionJob?.cancel()
        _isTestingConnection.update { false }
        _aiConnectionTestResult.update { null }
    }

    fun generateAiIcons(
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        existedBeforeGeneration: Boolean? = null,
    ) {
        val trimmedName = name.trim()
        val trimmedStylePrompt = stylePrompt.trim()
        val isSample = aiIconsScope is AiIconsScope.Sample

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            _aiIconsGenerationUiState.update {
                AiIconsGenerationUiState.Error(
                    message = throwable.message.orEmpty(),
                )
            }
        }

        generateAiIconsJob?.cancel()
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val resolvedExistedBeforeGeneration = existedBeforeGeneration
                ?: (aiIconsRepository.getAiIconsByName(trimmedName) != null)

            _aiIconsGenerationUiState.update {
                AiIconsGenerationUiState.Generating(
                    name = trimmedName,
                    stylePrompt = trimmedStylePrompt,
                    isSample = isSample,
                    existedBeforeGeneration = resolvedExistedBeforeGeneration,
                )
            }

            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = trimmedName,
                stylePrompt = trimmedStylePrompt,
                aiIconsScope = aiIconsScope,
                overwriteExisting = false,
                saveMetadata = false,
                onProgress = { currentAiIconsGenerationProgress ->
                    _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                        if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Generating) {
                            currentAiIconsGenerationUiState.copy(
                                aiIconsGenerationProgress = currentAiIconsGenerationProgress,
                            )
                        } else {
                            currentAiIconsGenerationUiState
                        }
                    }
                },
            )

            when (aiIconsGenerationResult) {
                is AiIconsGenerationResult.Completed -> {
                    val aiIconsPreviewItems = aiIconsGenerationResult.generatedItems.map { currentAiIconsGeneratedItem ->
                        AiIconsPreviewItem(
                            aiIconsGeneratedItem = currentAiIconsGeneratedItem,
                        )
                    }

                    _aiIconsGenerationUiState.update {
                        AiIconsGenerationUiState.Preview(
                            name = aiIconsGenerationResult.name,
                            stylePrompt = trimmedStylePrompt,
                            isSample = isSample,
                            existedBeforeGeneration = resolvedExistedBeforeGeneration,
                            aiIconsPreviewItems = aiIconsPreviewItems,
                            aiIconsFailedItems = aiIconsGenerationResult.failedItems,
                            skippedCount = aiIconsGenerationResult.skippedCount,
                        )
                    }
                }

                is AiIconsGenerationResult.Error -> {
                    _aiIconsGenerationUiState.update {
                        AiIconsGenerationUiState.Error(
                            message = aiIconsGenerationResult.message,
                        )
                    }
                }
            }
        }
    }

    fun cancelGenerateAiIcons(aiIconsGenerationGenerating: AiIconsGenerationUiState.Generating) {
        generateAiIconsJob?.cancel()
        generateAiIconsJob = null

        val generatedItems = aiIconsGenerationGenerating.aiIconsGenerationProgress.generatedItems
        if (generatedItems.isNotEmpty()) {
            _aiIconsGenerationUiState.update {
                AiIconsGenerationUiState.Preview(
                    name = aiIconsGenerationGenerating.name,
                    stylePrompt = aiIconsGenerationGenerating.stylePrompt,
                    isSample = aiIconsGenerationGenerating.isSample,
                    existedBeforeGeneration = aiIconsGenerationGenerating.existedBeforeGeneration,
                    aiIconsPreviewItems = generatedItems.map { currentAiIconsGeneratedItem ->
                        AiIconsPreviewItem(aiIconsGeneratedItem = currentAiIconsGeneratedItem)
                    },
                    aiIconsFailedItems = aiIconsGenerationGenerating.aiIconsGenerationProgress.failedItems,
                    skippedCount = 0,
                )
            }
        } else {
            _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
            if (!aiIconsGenerationGenerating.existedBeforeGeneration) {
                viewModelScope.launch {
                    deleteAiIconsUseCase(aiIconsGenerationGenerating.name)
                }
            }
        }
    }

    fun regenerateSingleAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        componentName: String,
    ) {
        if (aiIconsGenerationPreview.regeneratingComponentName != null) return

        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            updateAiIconsPreview { currentPreview ->
                currentPreview.copy(regeneratingComponentName = null)
            }
        }

        generateAiIconsJob?.cancel()
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            updateAiIconsPreview { currentPreview ->
                currentPreview.copy(regeneratingComponentName = componentName)
            }

            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = aiIconsGenerationPreview.name,
                stylePrompt = aiIconsGenerationPreview.stylePrompt,
                aiIconsScope = AiIconsScope.Selected(setOf(componentName)),
                overwriteExisting = true,
                saveMetadata = false,
            )

            updateAiIconsPreview { currentPreview ->
                when (aiIconsGenerationResult) {
                    is AiIconsGenerationResult.Completed -> {
                        val regeneratedItem = aiIconsGenerationResult.generatedItems.firstOrNull()
                        val updatedPreviewItems = if (regeneratedItem != null) {
                            currentPreview.aiIconsPreviewItems.map { currentAiIconsPreviewItem ->
                                if (currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName == componentName) {
                                    currentAiIconsPreviewItem.copy(
                                        aiIconsGeneratedItem = regeneratedItem,
                                        revision = currentAiIconsPreviewItem.revision + 1,
                                    )
                                } else {
                                    currentAiIconsPreviewItem
                                }
                            }
                        } else {
                            currentPreview.aiIconsPreviewItems
                        }

                        val remainingFailedItems = currentPreview.aiIconsFailedItems
                            .filterNot { currentAiIconsFailedItem ->
                                currentAiIconsFailedItem.componentName == componentName
                            } + aiIconsGenerationResult.failedItems

                        currentPreview.copy(
                            aiIconsPreviewItems = updatedPreviewItems,
                            aiIconsFailedItems = remainingFailedItems,
                            regeneratingComponentName = null,
                        )
                    }

                    is AiIconsGenerationResult.Error -> {
                        currentPreview.copy(regeneratingComponentName = null)
                    }
                }
            }
        }
    }

    fun removePreviewAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        aiIconsPreviewItem: AiIconsPreviewItem,
    ) {
        if (aiIconsGenerationPreview.regeneratingComponentName != null) return

        viewModelScope.launch {
            withContext(ioDispatcher) {
                File(aiIconsPreviewItem.aiIconsGeneratedItem.filePath).delete()
            }

            updateAiIconsPreview { currentPreview ->
                currentPreview.copy(
                    aiIconsPreviewItems = currentPreview.aiIconsPreviewItems
                        .filterNot { currentAiIconsPreviewItem ->
                            currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName ==
                                aiIconsPreviewItem.aiIconsGeneratedItem.componentName
                        },
                )
            }
        }
    }

    fun discardAiIconsPreview(aiIconsGenerationPreview: AiIconsGenerationUiState.Preview) {
        generateAiIconsJob?.cancel()
        generateAiIconsJob = null

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }

        if (!aiIconsGenerationPreview.existedBeforeGeneration) {
            viewModelScope.launch {
                deleteAiIconsUseCase(aiIconsGenerationPreview.name)
            }
        }
    }

    fun applyAiIconsPreview(aiIconsGenerationPreview: AiIconsGenerationUiState.Preview) {
        if (aiIconsGenerationPreview.aiIconsPreviewItems.isEmpty() ||
            aiIconsGenerationPreview.regeneratingComponentName != null
        ) {
            return
        }

        viewModelScope.launch {
            val existingAiIcons = aiIconsRepository.getAiIconsByName(aiIconsGenerationPreview.name)
            val previewIcon = aiIconsGenerationPreview.aiIconsPreviewItems
                .first()
                .aiIconsGeneratedItem
                .filePath

            aiIconsRepository.upsertAiIcons(
                AiIcons(
                    name = aiIconsGenerationPreview.name,
                    stylePrompt = aiIconsGenerationPreview.stylePrompt,
                    previewIcon = previewIcon,
                    createdAt = existingAiIcons?.createdAt ?: System.currentTimeMillis(),
                ),
            )

            val currentIconsSettings = userDataRepository.userDataFlow.first().iconsSettings
            userDataRepository.updateIconsSettings(
                currentIconsSettings.copy(
                    aiIconsName = aiIconsGenerationPreview.name,
                    iconPackPackageName = "",
                ),
            )

            _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
        }
    }

    fun dismissAiIconsError() {
        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
    }

    fun deleteAiIcons(aiIcons: AiIcons) {
        viewModelScope.launch {
            deleteAiIconsUseCase(aiIcons.name)
        }
    }

    private inline fun updateAiIconsPreview(
        transform: (AiIconsGenerationUiState.Preview) -> AiIconsGenerationUiState.Preview,
    ) {
        _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
            if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview) {
                transform(currentAiIconsGenerationUiState)
            } else {
                currentAiIconsGenerationUiState
            }
        }
    }

    private data class IconsRepositoryData(
        val iconsSettings: IconsSettings,
        val aiOrganizerSettings: AiOrganizerSettings,
        val eblanIconPackInfos: List<EblanIconPackInfo>,
        val aiIconsList: List<AiIcons>,
    )

    private data class IconsTransientUiState(
        val iconPackCacheProgress: IconPackCacheProgress,
        val aiConnectionTestResult: AiConnectionTestResult?,
        val isTestingConnection: Boolean,
        val aiIconsGenerationUiState: AiIconsGenerationUiState,
    )
}
