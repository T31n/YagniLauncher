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
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationProgress
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewItem
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewPublishResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewRegenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsPreviewRemovalResult
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.model.userdata.IconSource
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.GenerateAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.PublishAndGetAiIconsPreviewResultUseCase
import com.eblan.launcher.domain.usecase.aiicons.RegenerateAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.aiicons.RemoveAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.iconpack.DeleteIconPackUseCase
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.feature.settings.icons.model.AiConnectionTestState
import com.eblan.launcher.feature.settings.icons.model.AiIconsGenerationUiState
import com.eblan.launcher.feature.settings.icons.model.IconPackCacheProgress
import com.eblan.launcher.feature.settings.icons.model.IconsSettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
internal class IconsSettingsViewModel @Inject constructor(
    private val userDataRepository: UserDataRepository,
    eblanIconPackInfoRepository: EblanIconPackInfoRepository,
    private val aiIconsRepository: AiIconsRepository,
    private val updateIconPacksUseCase: UpdateIconPacksUseCase,
    private val deleteIconPackUseCase: DeleteIconPackUseCase,
    private val generateAiIconsUseCase: GenerateAiIconsUseCase,
    private val regenerateAiIconsPreviewUseCase: RegenerateAiIconsPreviewUseCase,
    private val publishAndGetAiIconsPreviewResultUseCase: PublishAndGetAiIconsPreviewResultUseCase,
    private val removeAiIconsPreviewUseCase: RemoveAiIconsPreviewUseCase,
    private val fileManager: FileManager,
    private val deleteAiIconsUseCase: DeleteAiIconsUseCase,
) : ViewModel() {
    val iconsSettingsUiState = combine(
        userDataRepository.userDataFlow,
        eblanIconPackInfoRepository.eblanIconPacksFlow,
        aiIconsRepository.aiIconsFlow,
    ) { currentUserData, currentEblanIconPackInfos, currentAiIconsList ->
        IconsSettingsUiState.Success(
            iconsSettings = currentUserData.iconsSettings,
            eblanIconPackInfos = currentEblanIconPackInfos,
            aiIconsList = currentAiIconsList,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = IconsSettingsUiState.Loading,
    )

    private val _iconPackCacheProgress = MutableStateFlow(
        IconPackCacheProgress(
            isInProgress = false,
            progress = 0f,
        ),
    )
    val iconPackCacheProgress = _iconPackCacheProgress.asStateFlow()

    private val _aiConnectionTestState = MutableStateFlow(
        AiConnectionTestState(
            settings = null,
            isTesting = false,
            result = null,
        ),
    )
    val aiConnectionTestState = combine(
        userDataRepository.userDataFlow,
        _aiConnectionTestState,
    ) { currentUserData, currentAiConnectionTestState ->
        if (currentAiConnectionTestState.settings == currentUserData.iconsSettings.aiIconsSettings) {
            currentAiConnectionTestState
        } else {
            AiConnectionTestState(
                settings = null,
                isTesting = false,
                result = null,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiConnectionTestState(
            settings = null,
            isTesting = false,
            result = null,
        ),
    )

    private val _aiIconsGenerationUiState =
        MutableStateFlow<AiIconsGenerationUiState>(AiIconsGenerationUiState.Idle)
    val aiIconsGenerationUiState = _aiIconsGenerationUiState.asStateFlow()

    private var iconPackInfoJob: Job? = null

    private var testConnectionJob: Job? = null

    private var generateAiIconsJob: Job? = null

    private var previewActionJob: Job? = null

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

            _iconPackCacheProgress.update {
                IconPackCacheProgress(
                    isInProgress = false,
                    progress = 0f,
                )
            }
        }
    }

    fun cancelUpdateIconPackInfo() {
        iconPackInfoJob?.cancel()
        iconPackInfoJob = null
        _iconPackCacheProgress.update {
            IconPackCacheProgress(
                isInProgress = false,
                progress = 0f,
            )
        }
    }

    fun deleteIconPackInfo(eblanIconPackInfo: EblanIconPackInfo) {
        viewModelScope.launch {
            deleteIconPackUseCase(eblanIconPackInfo)
        }
    }

    fun testAiIconsConnection(
        baseUrl: String,
        model: String,
        apiFormat: AiImageApiFormat,
        apiKey: String,
    ) {
        val aiIconsSettings = AiIconsSettings(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
        )
        testConnectionJob?.cancel()
        testConnectionJob = viewModelScope.launch {
            _aiConnectionTestState.update {
                AiConnectionTestState(
                    settings = aiIconsSettings,
                    isTesting = true,
                    result = null,
                )
            }

            val aiConnectionTestResult = aiIconsRepository.testConnection(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                apiFormat = apiFormat,
            )

            _aiConnectionTestState.update { currentState ->
                if (currentState.settings == aiIconsSettings) {
                    currentState.copy(
                        isTesting = false,
                        result = aiConnectionTestResult,
                    )
                } else {
                    currentState
                }
            }
        }
    }

    fun resetAiConnectionTestResult() {
        testConnectionJob?.cancel()
        _aiConnectionTestState.update {
            AiConnectionTestState(
                settings = null,
                isTesting = false,
                result = null,
            )
        }
    }

    fun generateAiIcons(
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) {
        startAiIconsGeneration(
            name = name,
            stylePrompt = stylePrompt,
            aiIconsScope = aiIconsScope,
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
            isUpdateExisting = false,
            priorPreview = null,
        )
    }

    fun generateHomeScreenFromPreview(
        currentPreview: AiIconsGenerationUiState.Preview,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) {
        if (previewActionJob?.isActive == true) return

        startAiIconsGeneration(
            name = currentPreview.name,
            stylePrompt = currentPreview.stylePrompt,
            aiIconsScope = AiIconsScope.HomeScreen,
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
            isUpdateExisting = currentPreview.isUpdateExisting,
            priorPreview = currentPreview.copy(applyErrorMessage = null),
        )
    }

    fun generateMissingAiIcons(
        aiIcons: AiIcons,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) {
        startAiIconsGeneration(
            name = aiIcons.name,
            stylePrompt = aiIcons.stylePrompt,
            aiIconsScope = aiIconsScope,
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            apiFormat = apiFormat,
            isUpdateExisting = true,
            priorPreview = null,
        )
    }

    private fun startAiIconsGeneration(
        name: String,
        stylePrompt: String,
        aiIconsScope: AiIconsScope,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        isUpdateExisting: Boolean,
        priorPreview: AiIconsGenerationUiState.Preview?,
    ) {
        if (generateAiIconsJob?.isActive == true) return

        val previewSessionId = priorPreview?.previewSessionId ?: UUID.randomUUID().toString()
        val isSample = aiIconsScope is AiIconsScope.Sample
        val carriedRemovedComponentNames = priorPreview?.removedComponentNames.orEmpty()

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            val errorMessage = throwable.message.orEmpty()
            _aiIconsGenerationUiState.update {
                priorPreview?.copy(applyErrorMessage = errorMessage.ifBlank { null })
                    ?: AiIconsGenerationUiState.Error(errorMessage)
            }
        }

        generateAiIconsJob?.cancel()
        _aiIconsGenerationUiState.update {
            AiIconsGenerationUiState.Generating(
                name = name,
                stylePrompt = stylePrompt,
                isSample = isSample,
                isUpdateExisting = isUpdateExisting,
                previewSessionId = previewSessionId,
                removedComponentNames = carriedRemovedComponentNames,
                priorPreview = priorPreview,
                aiIconsGenerationProgress = AiIconsGenerationProgress(
                    completed = 0,
                    total = 0,
                    currentAppLabel = "",
                    generatedItems = emptyList(),
                    aiIconsPreviewItems = emptyList(),
                    failedItems = emptyList(),
                ),
            )
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsPreviewGenerationResult = generateAiIconsUseCase(
                name = name,
                stylePrompt = stylePrompt,
                aiIconsScope = aiIconsScope,
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                apiFormat = apiFormat,
                overwriteExisting = false,
                saveMetadata = false,
                previewSessionId = previewSessionId,
                excludedComponentNames = carriedRemovedComponentNames,
                skipPublishedExisting = isUpdateExisting,
                priorPreviewItems = priorPreview?.aiIconsPreviewItems.orEmpty(),
                onProgress = { currentProgress ->
                    _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                        if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Generating &&
                            currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                        ) {
                            currentAiIconsGenerationUiState.copy(
                                aiIconsGenerationProgress = currentProgress,
                            )
                        } else {
                            currentAiIconsGenerationUiState
                        }
                    }
                },
            )

            when (aiIconsPreviewGenerationResult) {
                is AiIconsGenerationResult.Completed -> {
                    val aiIconsPreviewItems = aiIconsPreviewGenerationResult.previewItems
                    when {
                        isUpdateExisting &&
                            aiIconsPreviewItems.isEmpty() &&
                            aiIconsPreviewGenerationResult.failedItems.isEmpty() &&
                            aiIconsPreviewGenerationResult.skippedCount > 0 -> {
                            discardAiIconsPreviewSession(previewSessionId)
                            _aiIconsGenerationUiState.update {
                                AiIconsGenerationUiState.UpToDate(aiIconsPreviewGenerationResult.name)
                            }
                        }

                        priorPreview != null && aiIconsPreviewItems.isEmpty() -> {
                            val failureMessage = aiIconsPreviewGenerationResult.failedItems
                                .firstOrNull()
                                ?.let { failedItem -> "${failedItem.label}: ${failedItem.message}" }
                                ?: "No icons could be generated for the selected scope."
                            _aiIconsGenerationUiState.update {
                                priorPreview.copy(applyErrorMessage = failureMessage)
                            }
                        }

                        else -> {
                            _aiIconsGenerationUiState.update {
                                AiIconsGenerationUiState.Preview(
                                    name = aiIconsPreviewGenerationResult.name,
                                    stylePrompt = stylePrompt,
                                    isSample = isSample,
                                    isUpdateExisting = isUpdateExisting,
                                    previewSessionId = previewSessionId,
                                    aiIconsPreviewItems = aiIconsPreviewItems,
                                    aiIconsFailedItems = aiIconsPreviewGenerationResult.failedItems,
                                    skippedCount = aiIconsPreviewGenerationResult.skippedCount,
                                    removedComponentNames = carriedRemovedComponentNames,
                                    regeneratingComponentName = null,
                                    removingComponentName = null,
                                    applyErrorMessage = null,
                                    isPublished = false,
                                )
                            }
                        }
                    }
                }

                is AiIconsGenerationResult.Error -> {
                    if (priorPreview != null) {
                        _aiIconsGenerationUiState.update {
                            priorPreview.copy(applyErrorMessage = aiIconsPreviewGenerationResult.message)
                        }
                    } else {
                        discardAiIconsPreviewSession(previewSessionId)
                        _aiIconsGenerationUiState.update {
                            AiIconsGenerationUiState.Error(aiIconsPreviewGenerationResult.message)
                        }
                    }
                }
            }
        }
    }

    fun cancelGenerateAiIcons(currentGenerating: AiIconsGenerationUiState.Generating) {
        val activeGenerateAiIconsJob = generateAiIconsJob
        generateAiIconsJob = null
        activeGenerateAiIconsJob?.cancel()

        val aiIconsPreviewItems = currentGenerating.aiIconsGenerationProgress.aiIconsPreviewItems
        when {
            aiIconsPreviewItems.isNotEmpty() -> {
                _aiIconsGenerationUiState.update {
                    AiIconsGenerationUiState.Preview(
                        name = currentGenerating.name,
                        stylePrompt = currentGenerating.stylePrompt,
                        isSample = currentGenerating.isSample,
                        isUpdateExisting = currentGenerating.isUpdateExisting,
                        previewSessionId = currentGenerating.previewSessionId,
                        aiIconsPreviewItems = aiIconsPreviewItems,
                        aiIconsFailedItems = currentGenerating.aiIconsGenerationProgress.failedItems,
                        skippedCount = 0,
                        removedComponentNames = currentGenerating.removedComponentNames,
                        regeneratingComponentName = null,
                        removingComponentName = null,
                        applyErrorMessage = null,
                        isPublished = false,
                    )
                }
            }

            currentGenerating.priorPreview != null -> {
                _aiIconsGenerationUiState.update { currentGenerating.priorPreview }
            }

            else -> {
                _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
                viewModelScope.launch {
                    activeGenerateAiIconsJob?.join()
                    discardAiIconsPreviewSession(currentGenerating.previewSessionId)
                }
            }
        }
    }

    fun regenerateSingleAiIcon(
        currentPreview: AiIconsGenerationUiState.Preview,
        componentName: String,
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ) {
        if (previewActionJob?.isActive == true) return

        val previewSessionId = currentPreview.previewSessionId
        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    currentAiIconsGenerationUiState.copy(regeneratingComponentName = null)
                } else {
                    currentAiIconsGenerationUiState
                }
            }
        }

        _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
            if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                currentAiIconsGenerationUiState.previewSessionId == previewSessionId
            ) {
                currentAiIconsGenerationUiState.copy(
                    regeneratingComponentName = componentName,
                    applyErrorMessage = null,
                )
            } else {
                currentAiIconsGenerationUiState
            }
        }

        previewActionJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsPreviewRegenerationResult = regenerateAiIconsPreviewUseCase(
                name = currentPreview.name,
                stylePrompt = currentPreview.stylePrompt,
                componentName = componentName,
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                apiFormat = apiFormat,
                previewSessionId = previewSessionId,
                previewItems = currentPreview.aiIconsPreviewItems,
                failedItems = currentPreview.aiIconsFailedItems,
                removedComponentNames = currentPreview.removedComponentNames,
                isUpdateExisting = currentPreview.isUpdateExisting,
            )

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    when (aiIconsPreviewRegenerationResult) {
                        is AiIconsPreviewRegenerationResult.Completed -> {
                            currentAiIconsGenerationUiState.copy(
                                aiIconsPreviewItems = aiIconsPreviewRegenerationResult.previewItems,
                                aiIconsFailedItems = aiIconsPreviewRegenerationResult.failedItems,
                                removedComponentNames =
                                aiIconsPreviewRegenerationResult.removedComponentNames,
                                regeneratingComponentName = null,
                            )
                        }

                        is AiIconsPreviewRegenerationResult.Error -> {
                            currentAiIconsGenerationUiState.copy(
                                regeneratingComponentName = null,
                            )
                        }
                    }
                } else {
                    currentAiIconsGenerationUiState
                }
            }
        }
    }

    fun removePreviewAiIcon(
        currentPreview: AiIconsGenerationUiState.Preview,
        aiIconsPreviewItem: AiIconsPreviewItem,
    ) {
        if (previewActionJob?.isActive == true) return

        val previewSessionId = currentPreview.previewSessionId
        val removedComponentName = aiIconsPreviewItem.aiIconsGeneratedItem.componentName
        val removeFailureMessage =
            "Failed to remove \"${aiIconsPreviewItem.aiIconsGeneratedItem.label}\". Please try again."

        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    currentAiIconsGenerationUiState.copy(
                        removingComponentName = null,
                        applyErrorMessage = removeFailureMessage,
                    )
                } else {
                    currentAiIconsGenerationUiState
                }
            }
        }

        _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
            if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                currentAiIconsGenerationUiState.previewSessionId == previewSessionId
            ) {
                currentAiIconsGenerationUiState.copy(
                    removingComponentName = removedComponentName,
                    applyErrorMessage = null,
                )
            } else {
                currentAiIconsGenerationUiState
            }
        }

        previewActionJob = viewModelScope.launch(exceptionHandler) {
            val removalResult = removeAiIconsPreviewUseCase(
                previewSessionId = previewSessionId,
                componentName = removedComponentName,
                previewItems = currentPreview.aiIconsPreviewItems,
                removedComponentNames = currentPreview.removedComponentNames,
            )

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    when (removalResult) {
                        is AiIconsPreviewRemovalResult.Deleted ->
                            currentAiIconsGenerationUiState.copy(
                                aiIconsPreviewItems = removalResult.previewItems,
                                removedComponentNames = removalResult.removedComponentNames,
                                removingComponentName = null,
                                applyErrorMessage = null,
                            )

                        AiIconsPreviewRemovalResult.NotDeleted ->
                            currentAiIconsGenerationUiState.copy(
                                removingComponentName = null,
                                applyErrorMessage = removeFailureMessage,
                            )
                    }
                } else {
                    currentAiIconsGenerationUiState
                }
            }
        }
    }

    fun discardAiIconsPreview(currentPreview: AiIconsGenerationUiState.Preview) {
        val activeGenerateJob = generateAiIconsJob
        val activePreviewActionJob = previewActionJob
        generateAiIconsJob = null
        previewActionJob = null
        activeGenerateJob?.cancel()
        activePreviewActionJob?.cancel()

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }

        viewModelScope.launch {
            activeGenerateJob?.join()
            activePreviewActionJob?.join()
            discardAiIconsPreviewSession(currentPreview.previewSessionId)
        }
    }

    fun applyAiIconsPreview(currentPreview: AiIconsGenerationUiState.Preview) {
        if (previewActionJob?.isActive == true) return

        var publishedPreviewItems: List<AiIconsPreviewItem>? =
            if (currentPreview.isPublished) currentPreview.aiIconsPreviewItems else null

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            val errorMessage = throwable.message
                ?.takeIf(String::isNotBlank)
                ?: "Failed to save \"${currentPreview.name}\". Please try again."

            _aiIconsGenerationUiState.update {
                currentPreview.copy(
                    aiIconsPreviewItems = publishedPreviewItems
                        ?: currentPreview.aiIconsPreviewItems,
                    applyErrorMessage = errorMessage,
                    isPublished = publishedPreviewItems != null,
                )
            }
        }

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Applying }

        previewActionJob = viewModelScope.launch(exceptionHandler) {
            if (!currentPreview.isPublished) {
                val publishResult = publishAndGetAiIconsPreviewResultUseCase(
                    name = currentPreview.name,
                    stylePrompt = currentPreview.stylePrompt,
                    previewSessionId = currentPreview.previewSessionId,
                    previewItems = currentPreview.aiIconsPreviewItems,
                    removedComponentNames = currentPreview.removedComponentNames,
                    allowExisting = currentPreview.isUpdateExisting,
                )

                when (publishResult) {
                    is AiIconsPreviewPublishResult.Completed -> {
                        publishedPreviewItems = publishResult.previewItems
                        _aiIconsGenerationUiState.update {
                            currentPreview.copy(
                                aiIconsPreviewItems = publishResult.previewItems,
                                isPublished = true,
                            )
                        }
                    }

                    AiIconsPreviewPublishResult.Failed -> {
                        _aiIconsGenerationUiState.update {
                            currentPreview.copy(
                                applyErrorMessage =
                                "Failed to publish \"${currentPreview.name}\". Please try again.",
                            )
                        }
                        return@launch
                    }
                }
            }

            val currentIconsSettings = userDataRepository.userDataFlow.first().iconsSettings
            userDataRepository.updateIconsSettings(
                currentIconsSettings.copy(
                    iconSource = IconSource.AiIcons,
                    aiIconsName = currentPreview.name,
                ),
            )

            _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
        }
    }

    fun dismissAiIconsMessage() {
        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
    }

    fun deleteAiIcons(aiIcons: AiIcons) {
        viewModelScope.launch {
            deleteAiIconsUseCase(aiIcons.name)
        }
    }

    private suspend fun discardAiIconsPreviewSession(previewSessionId: String) {
        val previewDirectory = File(
            fileManager.getFilesDirectory(FileManager.AI_ICONS_PREVIEW_DIR),
            previewSessionId,
        )
        fileManager.deleteDirectory(previewDirectory)
    }
}
