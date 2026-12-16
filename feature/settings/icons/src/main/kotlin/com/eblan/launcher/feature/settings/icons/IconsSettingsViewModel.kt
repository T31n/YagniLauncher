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
import com.eblan.launcher.domain.model.aiicons.AiIconsApplyResult
import com.eblan.launcher.domain.model.aiicons.AiIconsGenerationResult
import com.eblan.launcher.domain.model.aiicons.AiIconsScope
import com.eblan.launcher.domain.model.iconpackinfo.EblanIconPackInfo
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.aiicons.ApplyAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsPreviewItemUseCase
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.DiscardAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.aiicons.GenerateAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.TestAiIconsConnectionUseCase
import com.eblan.launcher.domain.usecase.iconpack.DeleteIconPackUseCase
import com.eblan.launcher.domain.usecase.iconpack.UpdateIconPacksUseCase
import com.eblan.launcher.feature.settings.icons.model.AiConnectionTestState
import com.eblan.launcher.feature.settings.icons.model.AiIconsGenerationUiState
import com.eblan.launcher.feature.settings.icons.model.AiIconsPreviewItem
import com.eblan.launcher.feature.settings.icons.model.IconPackCacheProgress
import com.eblan.launcher.feature.settings.icons.model.IconsSettingsUiState
import com.eblan.launcher.feature.settings.icons.util.isValidPathSegment
import com.eblan.launcher.feature.settings.icons.util.sanitized
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    private val applyAiIconsPreviewUseCase: ApplyAiIconsPreviewUseCase,
    private val deleteAiIconsPreviewItemUseCase: DeleteAiIconsPreviewItemUseCase,
    private val discardAiIconsPreviewUseCase: DiscardAiIconsPreviewUseCase,
    private val deleteAiIconsUseCase: DeleteAiIconsUseCase,
    private val testAiIconsConnectionUseCase: TestAiIconsConnectionUseCase,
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
        val currentSettings = currentUserData.iconsSettings.aiIconsSettings.sanitized()
        if (currentAiConnectionTestState.settings == currentSettings) {
            currentAiConnectionTestState
        } else {
            AiConnectionTestState()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiConnectionTestState(),
    )

    private val _aiIconsGenerationState = MutableStateFlow(AiIconsGenerationState())
    val aiIconsGenerationUiState = _aiIconsGenerationState
        .map(AiIconsGenerationState::toUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AiIconsGenerationUiState.Idle,
        )

    private val _deleteErrorMessage = MutableStateFlow<String?>(null)
    val deleteErrorMessage = _deleteErrorMessage.asStateFlow()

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
        val trimmedPackageName = eblanIconPackInfo.packageName.trim()
        val label = eblanIconPackInfo.label
            ?.takeIf(String::isNotBlank)
            ?: trimmedPackageName.ifEmpty { eblanIconPackInfo.packageName }
        if (!isValidPathSegment(trimmedPackageName)) {
            _deleteErrorMessage.update {
                "Failed to delete \"$label\". Please try again."
            }
            return
        }

        viewModelScope.launch {
            val deleted = deleteIconPackUseCase(
                eblanIconPackInfo.copy(packageName = trimmedPackageName),
            )
            if (!deleted) {
                _deleteErrorMessage.update {
                    "Failed to delete \"$label\". Please try again."
                }
            }
        }
    }

    fun testAiIconsConnection(aiIconsSettings: AiIconsSettings) {
        val sanitizedAiIconsSettings = aiIconsSettings.sanitized()
        if (sanitizedAiIconsSettings.baseUrl.isEmpty() || sanitizedAiIconsSettings.model.isEmpty()) {
            return
        }

        testConnectionJob?.cancel()
        testConnectionJob = viewModelScope.launch {
            _aiConnectionTestState.update {
                AiConnectionTestState(
                    settings = sanitizedAiIconsSettings,
                    isTesting = true,
                    result = null,
                )
            }

            val aiConnectionTestResult = testAiIconsConnectionUseCase(
                aiIconsSettings = sanitizedAiIconsSettings,
            )

            _aiConnectionTestState.update { currentState ->
                if (currentState.settings == sanitizedAiIconsSettings) {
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
        previewSessionId: String? = null,
    ) {
        val currentState = _aiIconsGenerationState.value
        if (currentState.isApplying) return

        val priorPreview = if (previewSessionId != null) {
            val currentPreview = currentState.preview
            if (currentPreview == null ||
                currentPreview.previewSessionId != previewSessionId ||
                currentPreview.regeneratingComponentName != null ||
                currentPreview.removingComponentName != null ||
                currentPreview.isPublished
            ) {
                return
            }
            currentPreview.copy(applyErrorMessage = null)
        } else {
            null
        }

        val trimmedName = name.trim()
        val trimmedStylePrompt = stylePrompt.trim()
        val isSample = when (aiIconsScope) {
            is AiIconsScope.Sample -> true

            AiIconsScope.HomeScreen,
            AiIconsScope.AllApps,
            is AiIconsScope.Selected,
            -> false
        }
        val resolvedPreviewSessionId = previewSessionId?.trim() ?: UUID.randomUUID().toString()
        if (!isValidPathSegment(trimmedName) ||
            trimmedStylePrompt.isEmpty() ||
            !isValidPathSegment(resolvedPreviewSessionId)
        ) {
            return
        }

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            val errorMessage = throwable.message.orEmpty()
            _aiIconsGenerationState.update {
                if (priorPreview != null) {
                    AiIconsGenerationState(
                        preview = priorPreview.copy(
                            applyErrorMessage = errorMessage.ifBlank { null },
                        ),
                    )
                } else {
                    AiIconsGenerationState(
                        errorMessage = errorMessage,
                    )
                }
            }
        }

        val carriedRemovedComponentNames = priorPreview?.removedComponentNames.orEmpty()

        generateAiIconsJob?.cancel()
        _aiIconsGenerationState.update {
            AiIconsGenerationState(
                generating = AiIconsGenerationUiState.Generating(
                    name = trimmedName,
                    stylePrompt = trimmedStylePrompt,
                    isSample = isSample,
                    previewSessionId = resolvedPreviewSessionId,
                    hasExistingSavedSet = priorPreview?.hasExistingSavedSet ?: false,
                    removedComponentNames = carriedRemovedComponentNames,
                    priorPreview = priorPreview,
                ),
            )
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val initialHasExistingSavedSet = aiIconsRepository.getAiIconsByName(trimmedName) != null
            _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                val currentGenerating = currentAiIconsGenerationState.generating
                if (currentGenerating != null &&
                    currentGenerating.previewSessionId == resolvedPreviewSessionId
                ) {
                    currentAiIconsGenerationState.copy(
                        generating = currentGenerating.copy(
                            hasExistingSavedSet = initialHasExistingSavedSet,
                        ),
                    )
                } else {
                    currentAiIconsGenerationState
                }
            }

            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = trimmedName,
                stylePrompt = trimmedStylePrompt,
                aiIconsScope = aiIconsScope,
                overwriteExisting = false,
                saveMetadata = false,
                previewSessionId = resolvedPreviewSessionId,
                excludedComponentNames = carriedRemovedComponentNames,
                onProgress = { currentAiIconsGenerationProgress ->
                    _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                        val currentGenerating = currentAiIconsGenerationState.generating
                        if (currentGenerating != null &&
                            currentGenerating.previewSessionId == resolvedPreviewSessionId
                        ) {
                            currentAiIconsGenerationState.copy(
                                generating = currentGenerating.copy(
                                    aiIconsGenerationProgress = currentAiIconsGenerationProgress,
                                ),
                            )
                        } else {
                            currentAiIconsGenerationState
                        }
                    }
                },
            )

            when (aiIconsGenerationResult) {
                is AiIconsGenerationResult.Completed -> {
                    val priorPreviewItemsByComponentName = priorPreview?.aiIconsPreviewItems
                        ?.associateBy { currentPreviewItem ->
                            currentPreviewItem.aiIconsGeneratedItem.componentName
                        }
                        .orEmpty()
                    val aiIconsPreviewItems = aiIconsGenerationResult.generatedItems
                        .map { currentAiIconsGeneratedItem ->
                            val priorPreviewItem = priorPreviewItemsByComponentName[
                                currentAiIconsGeneratedItem.componentName,
                            ]
                            val revision = when {
                                priorPreviewItem == null -> 0

                                priorPreviewItem.aiIconsGeneratedItem.filePath ==
                                    currentAiIconsGeneratedItem.filePath ->
                                    priorPreviewItem.revision

                                else -> priorPreviewItem.revision + 1
                            }
                            AiIconsPreviewItem(
                                aiIconsGeneratedItem = currentAiIconsGeneratedItem,
                                revision = revision,
                            )
                        }

                    if (priorPreview != null && aiIconsPreviewItems.isEmpty()) {
                        val extensionFailureMessage = aiIconsGenerationResult.failedItems
                            .firstOrNull()
                            ?.let { failedItem -> "${failedItem.label}: ${failedItem.message}" }
                            ?: "No icons could be generated for the selected scope."
                        _aiIconsGenerationState.update {
                            AiIconsGenerationState(
                                preview = priorPreview.copy(
                                    applyErrorMessage = extensionFailureMessage,
                                ),
                            )
                        }
                    } else {
                        val hasExistingSavedSet =
                            aiIconsRepository.getAiIconsByName(aiIconsGenerationResult.name) != null
                        _aiIconsGenerationState.update {
                            AiIconsGenerationState(
                                preview = AiIconsGenerationUiState.Preview(
                                    name = aiIconsGenerationResult.name,
                                    stylePrompt = trimmedStylePrompt,
                                    isSample = isSample,
                                    previewSessionId = resolvedPreviewSessionId,
                                    aiIconsPreviewItems = aiIconsPreviewItems,
                                    aiIconsFailedItems = aiIconsGenerationResult.failedItems,
                                    skippedCount = aiIconsGenerationResult.skippedCount,
                                    hasExistingSavedSet = hasExistingSavedSet,
                                    removedComponentNames = carriedRemovedComponentNames,
                                ),
                            )
                        }
                    }
                }

                is AiIconsGenerationResult.Error -> {
                    if (priorPreview != null) {
                        _aiIconsGenerationState.update {
                            AiIconsGenerationState(
                                preview = priorPreview.copy(
                                    applyErrorMessage = aiIconsGenerationResult.message,
                                ),
                            )
                        }
                    } else {
                        discardAiIconsPreviewUseCase(resolvedPreviewSessionId)
                        _aiIconsGenerationState.update {
                            AiIconsGenerationState(
                                errorMessage = aiIconsGenerationResult.message,
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelGenerateAiIcons(aiIconsGenerationGenerating: AiIconsGenerationUiState.Generating) {
        val currentGenerating = _aiIconsGenerationState.value.generating
        if (currentGenerating == null ||
            currentGenerating.previewSessionId != aiIconsGenerationGenerating.previewSessionId
        ) {
            return
        }

        val activeGenerateAiIconsJob = generateAiIconsJob
        generateAiIconsJob = null
        activeGenerateAiIconsJob?.cancel()

        val generatedItems = currentGenerating.aiIconsGenerationProgress.generatedItems
        if (generatedItems.isNotEmpty()) {
            val priorPreviewItemsByComponentName = currentGenerating.priorPreview
                ?.aiIconsPreviewItems
                ?.associateBy { currentPreviewItem ->
                    currentPreviewItem.aiIconsGeneratedItem.componentName
                }
                .orEmpty()
            _aiIconsGenerationState.update {
                AiIconsGenerationState(
                    preview = AiIconsGenerationUiState.Preview(
                        name = currentGenerating.name,
                        stylePrompt = currentGenerating.stylePrompt,
                        isSample = currentGenerating.isSample,
                        previewSessionId = currentGenerating.previewSessionId,
                        aiIconsPreviewItems = generatedItems.map { currentAiIconsGeneratedItem ->
                            val priorPreviewItem = priorPreviewItemsByComponentName[
                                currentAiIconsGeneratedItem.componentName,
                            ]
                            val revision = when {
                                priorPreviewItem == null -> 0

                                priorPreviewItem.aiIconsGeneratedItem.filePath ==
                                    currentAiIconsGeneratedItem.filePath ->
                                    priorPreviewItem.revision

                                else -> priorPreviewItem.revision + 1
                            }
                            AiIconsPreviewItem(
                                aiIconsGeneratedItem = currentAiIconsGeneratedItem,
                                revision = revision,
                            )
                        },
                        aiIconsFailedItems = currentGenerating.aiIconsGenerationProgress.failedItems,
                        skippedCount = 0,
                        hasExistingSavedSet = currentGenerating.hasExistingSavedSet,
                        removedComponentNames = currentGenerating.removedComponentNames,
                    ),
                )
            }
        } else if (currentGenerating.priorPreview != null) {
            _aiIconsGenerationState.update {
                AiIconsGenerationState(preview = currentGenerating.priorPreview)
            }
        } else {
            _aiIconsGenerationState.update { AiIconsGenerationState() }
            viewModelScope.launch {
                activeGenerateAiIconsJob?.join()
                discardAiIconsPreviewUseCase(currentGenerating.previewSessionId)
            }
        }
    }

    fun regenerateSingleAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        componentName: String,
    ) {
        val currentPreview = _aiIconsGenerationState.value.preview
        if (currentPreview == null ||
            currentPreview.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentPreview.regeneratingComponentName != null ||
            currentPreview.removingComponentName != null ||
            currentPreview.isPublished
        ) {
            return
        }

        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                val preview = currentAiIconsGenerationState.preview
                if (preview != null &&
                    preview.previewSessionId == aiIconsGenerationPreview.previewSessionId
                ) {
                    currentAiIconsGenerationState.copy(
                        preview = preview.copy(regeneratingComponentName = null),
                    )
                } else {
                    currentAiIconsGenerationState
                }
            }
        }

        generateAiIconsJob?.cancel()
        _aiIconsGenerationState.update { currentAiIconsGenerationState ->
            val preview = currentAiIconsGenerationState.preview
            if (preview != null &&
                preview.previewSessionId == aiIconsGenerationPreview.previewSessionId
            ) {
                currentAiIconsGenerationState.copy(
                    preview = preview.copy(
                        regeneratingComponentName = componentName,
                        applyErrorMessage = null,
                    ),
                )
            } else {
                currentAiIconsGenerationState
            }
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = currentPreview.name,
                stylePrompt = currentPreview.stylePrompt,
                aiIconsScope = AiIconsScope.Selected(setOf(componentName)),
                overwriteExisting = true,
                saveMetadata = false,
                previewSessionId = currentPreview.previewSessionId,
            )

            _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                val preview = currentAiIconsGenerationState.preview
                if (preview == null ||
                    preview.previewSessionId != aiIconsGenerationPreview.previewSessionId
                ) {
                    return@update currentAiIconsGenerationState
                }

                val updatedPreview = when (aiIconsGenerationResult) {
                    is AiIconsGenerationResult.Completed -> {
                        val regeneratedItem = aiIconsGenerationResult.generatedItems.firstOrNull()
                        val updatedPreviewItems = if (regeneratedItem != null) {
                            preview.aiIconsPreviewItems.map { currentAiIconsPreviewItem ->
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
                            preview.aiIconsPreviewItems
                        }

                        val remainingFailedItems = preview.aiIconsFailedItems
                            .filterNot { currentAiIconsFailedItem ->
                                currentAiIconsFailedItem.componentName == componentName
                            } + aiIconsGenerationResult.failedItems

                        preview.copy(
                            aiIconsPreviewItems = updatedPreviewItems,
                            aiIconsFailedItems = remainingFailedItems,
                            removedComponentNames = preview.removedComponentNames - componentName,
                            regeneratingComponentName = null,
                        )
                    }

                    is AiIconsGenerationResult.Error -> {
                        preview.copy(regeneratingComponentName = null)
                    }
                }

                currentAiIconsGenerationState.copy(preview = updatedPreview)
            }
        }
    }

    fun removePreviewAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        aiIconsPreviewItem: AiIconsPreviewItem,
    ) {
        val currentPreview = _aiIconsGenerationState.value.preview
        if (currentPreview == null ||
            currentPreview.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentPreview.regeneratingComponentName != null ||
            currentPreview.removingComponentName != null ||
            currentPreview.isPublished
        ) {
            return
        }

        val removedComponentName = aiIconsPreviewItem.aiIconsGeneratedItem.componentName
        val removeFailureMessage =
            "Failed to remove \"${aiIconsPreviewItem.aiIconsGeneratedItem.label}\". Please try again."

        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                val preview = currentAiIconsGenerationState.preview
                if (preview != null &&
                    preview.previewSessionId == aiIconsGenerationPreview.previewSessionId
                ) {
                    currentAiIconsGenerationState.copy(
                        preview = preview.copy(
                            removingComponentName = null,
                            applyErrorMessage = removeFailureMessage,
                        ),
                    )
                } else {
                    currentAiIconsGenerationState
                }
            }
        }

        _aiIconsGenerationState.update { currentAiIconsGenerationState ->
            val preview = currentAiIconsGenerationState.preview
            if (preview != null &&
                preview.previewSessionId == aiIconsGenerationPreview.previewSessionId
            ) {
                currentAiIconsGenerationState.copy(
                    preview = preview.copy(
                        removingComponentName = removedComponentName,
                        applyErrorMessage = null,
                    ),
                )
            } else {
                currentAiIconsGenerationState
            }
        }

        viewModelScope.launch(exceptionHandler) {
            val deleted = deleteAiIconsPreviewItemUseCase(
                previewSessionId = currentPreview.previewSessionId,
                componentName = removedComponentName,
            )

            _aiIconsGenerationState.update { currentAiIconsGenerationState ->
                val preview = currentAiIconsGenerationState.preview
                if (preview == null ||
                    preview.previewSessionId != aiIconsGenerationPreview.previewSessionId
                ) {
                    return@update currentAiIconsGenerationState
                }

                val updatedPreview = if (deleted) {
                    preview.copy(
                        aiIconsPreviewItems = preview.aiIconsPreviewItems
                            .filterNot { currentAiIconsPreviewItem ->
                                currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName ==
                                    removedComponentName
                            },
                        removedComponentNames =
                        preview.removedComponentNames + removedComponentName,
                        removingComponentName = null,
                        applyErrorMessage = null,
                    )
                } else {
                    preview.copy(
                        removingComponentName = null,
                        applyErrorMessage = removeFailureMessage,
                    )
                }

                currentAiIconsGenerationState.copy(preview = updatedPreview)
            }
        }
    }

    fun discardAiIconsPreview(aiIconsGenerationPreview: AiIconsGenerationUiState.Preview) {
        val currentPreview = _aiIconsGenerationState.value.preview
        if (currentPreview == null ||
            currentPreview.previewSessionId != aiIconsGenerationPreview.previewSessionId
        ) {
            return
        }

        val activeGenerateAiIconsJob = generateAiIconsJob
        generateAiIconsJob = null
        activeGenerateAiIconsJob?.cancel()

        _aiIconsGenerationState.update { AiIconsGenerationState() }

        viewModelScope.launch {
            activeGenerateAiIconsJob?.join()
            discardAiIconsPreviewUseCase(currentPreview.previewSessionId)
        }
    }

    fun applyAiIconsPreview(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        replaceExisting: Boolean = false,
    ) {
        val currentPreview = _aiIconsGenerationState.value.preview
        if (currentPreview == null ||
            currentPreview.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentPreview.aiIconsPreviewItems.isEmpty() ||
            currentPreview.regeneratingComponentName != null ||
            currentPreview.removingComponentName != null
        ) {
            return
        }

        _aiIconsGenerationState.update { AiIconsGenerationState(isApplying = true) }

        viewModelScope.launch {
            val applyResult = applyAiIconsPreviewUseCase(
                name = currentPreview.name,
                stylePrompt = currentPreview.stylePrompt,
                previewSessionId = currentPreview.previewSessionId,
                generatedItems = currentPreview.aiIconsPreviewItems
                    .map { currentAiIconsPreviewItem ->
                        currentAiIconsPreviewItem.aiIconsGeneratedItem
                    },
                removedComponentNames = currentPreview.removedComponentNames,
                replaceExisting = replaceExisting,
                alreadyPublished = currentPreview.isPublished,
            )

            when (applyResult) {
                AiIconsApplyResult.Applied -> {
                    _aiIconsGenerationState.update { AiIconsGenerationState() }
                }

                is AiIconsApplyResult.Failed -> {
                    val publishedPathByComponentName = applyResult.publishedItems
                        ?.associate { publishedItem ->
                            publishedItem.componentName to publishedItem.filePath
                        }
                        .orEmpty()
                    val updatedPreviewItems = if (publishedPathByComponentName.isNotEmpty()) {
                        currentPreview.aiIconsPreviewItems.map { currentAiIconsPreviewItem ->
                            val publishedPath = publishedPathByComponentName[
                                currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName,
                            ]
                            if (publishedPath != null) {
                                currentAiIconsPreviewItem.copy(
                                    aiIconsGeneratedItem = currentAiIconsPreviewItem.aiIconsGeneratedItem
                                        .copy(filePath = publishedPath),
                                    revision = currentAiIconsPreviewItem.revision + 1,
                                )
                            } else {
                                currentAiIconsPreviewItem
                            }
                        }
                    } else {
                        currentPreview.aiIconsPreviewItems
                    }

                    _aiIconsGenerationState.update {
                        AiIconsGenerationState(
                            preview = currentPreview.copy(
                                aiIconsPreviewItems = updatedPreviewItems,
                                applyErrorMessage = applyResult.message,
                                isPublished = applyResult.isPublished,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun dismissAiIconsError() {
        _aiIconsGenerationState.update { currentAiIconsGenerationState ->
            if (currentAiIconsGenerationState.errorMessage != null) {
                currentAiIconsGenerationState.copy(errorMessage = null)
            } else {
                currentAiIconsGenerationState
            }
        }
    }

    fun dismissDeleteError() {
        _deleteErrorMessage.update { null }
    }

    fun deleteAiIcons(aiIcons: AiIcons) {
        val trimmedName = aiIcons.name.trim()
        if (!isValidPathSegment(trimmedName)) {
            _deleteErrorMessage.update {
                "Failed to delete \"${aiIcons.name}\". Please try again."
            }
            return
        }

        viewModelScope.launch {
            val deleted = deleteAiIconsUseCase(trimmedName)
            if (!deleted) {
                _deleteErrorMessage.update {
                    "Failed to delete \"$trimmedName\". Please try again."
                }
            }
        }
    }

    private data class AiIconsGenerationState(
        val generating: AiIconsGenerationUiState.Generating? = null,
        val preview: AiIconsGenerationUiState.Preview? = null,
        val isApplying: Boolean = false,
        val errorMessage: String? = null,
    ) {
        fun toUiState(): AiIconsGenerationUiState = when {
            isApplying -> AiIconsGenerationUiState.Applying
            generating != null -> generating
            preview != null -> preview
            errorMessage != null -> AiIconsGenerationUiState.Error(errorMessage)
            else -> AiIconsGenerationUiState.Idle
        }
    }
}
