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
import com.eblan.launcher.domain.model.aiicons.AiIconsGeneratedItem
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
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
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsPreviewItemUseCase
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.GenerateAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.PublishAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.iconpack.DeleteIconPackUseCase
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.feature.settings.icons.model.AiConnectionTestState
import com.eblan.launcher.feature.settings.icons.model.AiIconsGenerationUiState
import com.eblan.launcher.feature.settings.icons.model.AiIconsPreviewItem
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
    private val publishAiIconsPreviewUseCase: PublishAiIconsPreviewUseCase,
    private val deleteAiIconsPreviewItemUseCase: DeleteAiIconsPreviewItemUseCase,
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

    private val _iconPackCacheProgress = MutableStateFlow(IconPackCacheProgress())
    val iconPackCacheProgress = _iconPackCacheProgress.asStateFlow()

    private val _aiConnectionTestState = MutableStateFlow(AiConnectionTestState())
    val aiConnectionTestState = combine(
        userDataRepository.userDataFlow,
        _aiConnectionTestState,
    ) { currentUserData, currentAiConnectionTestState ->
        if (currentAiConnectionTestState.settings == currentUserData.iconsSettings.aiIconsSettings) {
            currentAiConnectionTestState
        } else {
            AiConnectionTestState()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiConnectionTestState(),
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
        _aiConnectionTestState.update { AiConnectionTestState() }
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
            )
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsGenerationResult = generateAiIconsUseCase(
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

            when (aiIconsGenerationResult) {
                is AiIconsGenerationResult.Completed -> {
                    val aiIconsPreviewItems = aiIconsGenerationResult.generatedItems.toPreviewItems(
                        priorPreviewItems = priorPreview?.aiIconsPreviewItems.orEmpty(),
                    )

                    when {
                        isUpdateExisting &&
                            aiIconsPreviewItems.isEmpty() &&
                            aiIconsGenerationResult.failedItems.isEmpty() &&
                            aiIconsGenerationResult.skippedCount > 0 -> {
                            discardAiIconsPreviewSession(previewSessionId)
                            _aiIconsGenerationUiState.update {
                                AiIconsGenerationUiState.UpToDate(aiIconsGenerationResult.name)
                            }
                        }

                        priorPreview != null && aiIconsPreviewItems.isEmpty() -> {
                            val failureMessage = aiIconsGenerationResult.failedItems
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
                                    name = aiIconsGenerationResult.name,
                                    stylePrompt = stylePrompt,
                                    isSample = isSample,
                                    isUpdateExisting = isUpdateExisting,
                                    previewSessionId = previewSessionId,
                                    aiIconsPreviewItems = aiIconsPreviewItems,
                                    aiIconsFailedItems = aiIconsGenerationResult.failedItems,
                                    skippedCount = aiIconsGenerationResult.skippedCount,
                                    removedComponentNames = carriedRemovedComponentNames,
                                )
                            }
                        }
                    }
                }

                is AiIconsGenerationResult.Error -> {
                    if (priorPreview != null) {
                        _aiIconsGenerationUiState.update {
                            priorPreview.copy(applyErrorMessage = aiIconsGenerationResult.message)
                        }
                    } else {
                        discardAiIconsPreviewSession(previewSessionId)
                        _aiIconsGenerationUiState.update {
                            AiIconsGenerationUiState.Error(aiIconsGenerationResult.message)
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

        val generatedItems = currentGenerating.aiIconsGenerationProgress.generatedItems
        when {
            generatedItems.isNotEmpty() -> {
                _aiIconsGenerationUiState.update {
                    AiIconsGenerationUiState.Preview(
                        name = currentGenerating.name,
                        stylePrompt = currentGenerating.stylePrompt,
                        isSample = currentGenerating.isSample,
                        isUpdateExisting = currentGenerating.isUpdateExisting,
                        previewSessionId = currentGenerating.previewSessionId,
                        aiIconsPreviewItems = generatedItems.toPreviewItems(
                            priorPreviewItems = currentGenerating.priorPreview
                                ?.aiIconsPreviewItems
                                .orEmpty(),
                        ),
                        aiIconsFailedItems = currentGenerating.aiIconsGenerationProgress.failedItems,
                        skippedCount = 0,
                        removedComponentNames = currentGenerating.removedComponentNames,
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
            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = currentPreview.name,
                stylePrompt = currentPreview.stylePrompt,
                aiIconsScope = AiIconsScope.Selected(setOf(componentName)),
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                apiFormat = apiFormat,
                overwriteExisting = true,
                saveMetadata = false,
                previewSessionId = previewSessionId,
                skipPublishedExisting = currentPreview.isUpdateExisting,
            )

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    when (aiIconsGenerationResult) {
                        is AiIconsGenerationResult.Completed -> {
                            val regeneratedItem =
                                aiIconsGenerationResult.generatedItems.firstOrNull()
                            val updatedPreviewItems = if (regeneratedItem != null) {
                                currentAiIconsGenerationUiState.aiIconsPreviewItems
                                    .withRegeneratedItem(
                                        componentName = componentName,
                                        regeneratedItem = regeneratedItem,
                                    )
                            } else {
                                currentAiIconsGenerationUiState.aiIconsPreviewItems
                            }
                            val remainingFailedItems =
                                currentAiIconsGenerationUiState.aiIconsFailedItems
                                    .filterNot { failedItem ->
                                        failedItem.componentName == componentName
                                    } + aiIconsGenerationResult.failedItems

                            currentAiIconsGenerationUiState.copy(
                                aiIconsPreviewItems = updatedPreviewItems,
                                aiIconsFailedItems = remainingFailedItems,
                                removedComponentNames =
                                currentAiIconsGenerationUiState.removedComponentNames -
                                    componentName,
                                regeneratingComponentName = null,
                            )
                        }

                        is AiIconsGenerationResult.Error -> {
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
            val deleted = deleteAiIconsPreviewItemUseCase(
                previewSessionId = previewSessionId,
                componentName = removedComponentName,
            )

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview &&
                    currentAiIconsGenerationUiState.previewSessionId == previewSessionId
                ) {
                    if (deleted) {
                        currentAiIconsGenerationUiState.copy(
                            aiIconsPreviewItems =
                            currentAiIconsGenerationUiState.aiIconsPreviewItems.filterNot { item ->
                                item.aiIconsGeneratedItem.componentName == removedComponentName
                            },
                            removedComponentNames =
                            currentAiIconsGenerationUiState.removedComponentNames +
                                removedComponentName,
                            removingComponentName = null,
                            applyErrorMessage = null,
                        )
                    } else {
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

        var publishedItems: List<AiIconsGeneratedItem>? =
            if (currentPreview.isPublished) {
                currentPreview.aiIconsPreviewItems.map(AiIconsPreviewItem::aiIconsGeneratedItem)
            } else {
                null
            }

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            val errorMessage = throwable.message
                ?.takeIf(String::isNotBlank)
                ?: "Failed to save \"${currentPreview.name}\". Please try again."

            _aiIconsGenerationUiState.update {
                currentPreview.copy(
                    aiIconsPreviewItems = currentPreview.aiIconsPreviewItems.withPublishedPaths(
                        publishedItems.orEmpty(),
                    ),
                    applyErrorMessage = errorMessage,
                    isPublished = publishedItems != null,
                )
            }
        }

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Applying }

        previewActionJob = viewModelScope.launch(exceptionHandler) {
            if (!currentPreview.isPublished) {
                publishedItems = publishAiIconsPreviewUseCase(
                    name = currentPreview.name,
                    stylePrompt = currentPreview.stylePrompt,
                    previewSessionId = currentPreview.previewSessionId,
                    generatedItems = currentPreview.aiIconsPreviewItems
                        .map(AiIconsPreviewItem::aiIconsGeneratedItem),
                    removedComponentNames = currentPreview.removedComponentNames,
                    allowExisting = currentPreview.isUpdateExisting,
                )

                if (publishedItems == null) {
                    _aiIconsGenerationUiState.update {
                        currentPreview.copy(
                            applyErrorMessage =
                            "Failed to publish \"${currentPreview.name}\". Please try again.",
                        )
                    }
                    return@launch
                }

                _aiIconsGenerationUiState.update {
                    currentPreview.copy(
                        aiIconsPreviewItems = currentPreview.aiIconsPreviewItems.withPublishedPaths(
                            publishedItems.orEmpty(),
                        ),
                        isPublished = true,
                    )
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
    private fun List<AiIconsGeneratedItem>.toPreviewItems(
        priorPreviewItems: List<AiIconsPreviewItem> = emptyList(),
    ): List<AiIconsPreviewItem> {
        if (priorPreviewItems.isEmpty()) {
            return map { currentGeneratedItem ->
                AiIconsPreviewItem(aiIconsGeneratedItem = currentGeneratedItem)
            }
        }

        val priorByComponentName = priorPreviewItems.associateBy { (aiIconsGeneratedItem) ->
            aiIconsGeneratedItem.componentName
        }

        return map { currentGeneratedItem ->
            val priorItem = priorByComponentName[currentGeneratedItem.componentName]
            val revision = when {
                priorItem == null -> 0

                priorItem.aiIconsGeneratedItem.filePath == currentGeneratedItem.filePath ->
                    priorItem.revision

                else -> priorItem.revision + 1
            }
            AiIconsPreviewItem(
                aiIconsGeneratedItem = currentGeneratedItem,
                revision = revision,
            )
        }
    }

    private fun List<AiIconsPreviewItem>.withRegeneratedItem(
        componentName: String,
        regeneratedItem: AiIconsGeneratedItem,
    ): List<AiIconsPreviewItem> = map { currentPreviewItem ->
        if (currentPreviewItem.aiIconsGeneratedItem.componentName == componentName) {
            currentPreviewItem.copy(
                aiIconsGeneratedItem = regeneratedItem,
                revision = currentPreviewItem.revision + 1,
            )
        } else {
            currentPreviewItem
        }
    }

    private fun List<AiIconsPreviewItem>.withPublishedPaths(
        publishedItems: List<AiIconsGeneratedItem>,
    ): List<AiIconsPreviewItem> {
        if (publishedItems.isEmpty()) return this

        val publishedPathByComponentName = publishedItems.associateBy(
            keySelector = AiIconsGeneratedItem::componentName,
            valueTransform = AiIconsGeneratedItem::filePath,
        )

        return map { currentPreviewItem ->
            val publishedPath = publishedPathByComponentName[
                currentPreviewItem.aiIconsGeneratedItem.componentName,
            ]
            if (publishedPath != null) {
                currentPreviewItem.copy(
                    aiIconsGeneratedItem = currentPreviewItem.aiIconsGeneratedItem.copy(
                        filePath = publishedPath,
                    ),
                    revision = currentPreviewItem.revision + 1,
                )
            } else {
                currentPreviewItem
            }
        }
    }
}
