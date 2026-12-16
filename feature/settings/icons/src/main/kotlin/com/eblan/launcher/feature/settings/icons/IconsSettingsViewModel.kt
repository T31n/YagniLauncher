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
import com.eblan.launcher.domain.model.userdata.IconSource
import com.eblan.launcher.domain.model.userdata.IconsSettings
import com.eblan.launcher.domain.repository.AiIconsRepository
import com.eblan.launcher.domain.repository.EblanIconPackInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.aiicons.DeleteAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.DiscardAiIconsPreviewUseCase
import com.eblan.launcher.domain.usecase.aiicons.GenerateAiIconsUseCase
import com.eblan.launcher.domain.usecase.aiicons.PublishAiIconsPreviewUseCase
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
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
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
    private val discardAiIconsPreviewUseCase: DiscardAiIconsPreviewUseCase,
    private val deleteAiIconsUseCase: DeleteAiIconsUseCase,
    private val testAiIconsConnectionUseCase: TestAiIconsConnectionUseCase,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _iconPackCacheProgress = MutableStateFlow(IconPackCacheProgress())

    private val _aiConnectionTestState = MutableStateFlow(AiConnectionTestState())

    private val _aiIconsGenerationUiState =
        MutableStateFlow<AiIconsGenerationUiState>(AiIconsGenerationUiState.Idle)

    private val _deleteErrorMessage = MutableStateFlow<String?>(null)

    private val repositoryDataFlow = combine(
        userDataRepository.userDataFlow,
        eblanIconPackInfoRepository.eblanIconPacksFlow,
        aiIconsRepository.aiIconsFlow,
    ) { currentUserData, currentEblanIconPackInfos, currentAiIconsList ->
        IconsRepositoryData(
            iconsSettings = currentUserData.iconsSettings,
            eblanIconPackInfos = currentEblanIconPackInfos,
            aiIconsList = currentAiIconsList,
        )
    }

    private val transientUiStateFlow = combine(
        _iconPackCacheProgress,
        _aiConnectionTestState,
        _aiIconsGenerationUiState,
        _deleteErrorMessage,
    ) {
            currentIconPackCacheProgress,
            currentAiConnectionTestState,
            currentAiIconsGenerationUiState,
            currentDeleteErrorMessage,
        ->
        IconsTransientUiState(
            iconPackCacheProgress = currentIconPackCacheProgress,
            aiConnectionTestState = currentAiConnectionTestState,
            aiIconsGenerationUiState = currentAiIconsGenerationUiState,
            deleteErrorMessage = currentDeleteErrorMessage,
        )
    }

    val iconsSettingsUiState = combine(
        repositoryDataFlow,
        transientUiStateFlow,
    ) { currentIconsRepositoryData, currentIconsTransientUiState ->
        val currentSanitizedAiIconsSettings =
            currentIconsRepositoryData.iconsSettings.aiIconsSettings.sanitized()
        val matchingTestState = currentIconsTransientUiState.aiConnectionTestState
            .takeIf { currentTestState ->
                currentTestState.settings == currentSanitizedAiIconsSettings
            }
        IconsSettingsUiState.Success(
            iconsSettings = currentIconsRepositoryData.iconsSettings,
            eblanIconPackInfos = currentIconsRepositoryData.eblanIconPackInfos,
            aiIconsList = currentIconsRepositoryData.aiIconsList,
            iconPackCacheProgress = currentIconsTransientUiState.iconPackCacheProgress,
            aiConnectionTestResult = matchingTestState?.result,
            isTestingConnection = matchingTestState?.isTesting == true,
            aiIconsGenerationUiState = currentIconsTransientUiState.aiIconsGenerationUiState,
            deleteErrorMessage = currentIconsTransientUiState.deleteErrorMessage,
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
        val currentState = _aiIconsGenerationUiState.value
        if (currentState is AiIconsGenerationUiState.Applying) return
        if (previewSessionId != null && (
                currentState !is AiIconsGenerationUiState.Preview ||
                    currentState.previewSessionId != previewSessionId ||
                    currentState.regeneratingComponentName != null ||
                    currentState.isPublished
                )
        ) {
            return
        }

        val trimmedName = name.trim()
        val trimmedStylePrompt = stylePrompt.trim()
        val isSample = aiIconsScope is AiIconsScope.Sample
        val resolvedPreviewSessionId = previewSessionId?.trim() ?: UUID.randomUUID().toString()
        if (!isValidPathSegment(trimmedName) ||
            trimmedStylePrompt.isEmpty() ||
            !isValidPathSegment(resolvedPreviewSessionId)
        ) {
            return
        }

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            _aiIconsGenerationUiState.update {
                AiIconsGenerationUiState.Error(
                    message = throwable.message.orEmpty(),
                )
            }
        }

        val hasExistingSavedSetSnapshot =
            (iconsSettingsUiState.value as? IconsSettingsUiState.Success)
                ?.aiIconsList
                ?.any { currentAiIcons -> currentAiIcons.name == trimmedName } == true
        val carriedRemovedComponentNames =
            if (previewSessionId != null && currentState is AiIconsGenerationUiState.Preview) {
                currentState.removedComponentNames
            } else {
                emptySet()
            }

        generateAiIconsJob?.cancel()
        _aiIconsGenerationUiState.update {
            AiIconsGenerationUiState.Generating(
                name = trimmedName,
                stylePrompt = trimmedStylePrompt,
                isSample = isSample,
                previewSessionId = resolvedPreviewSessionId,
                hasExistingSavedSet = hasExistingSavedSetSnapshot,
                removedComponentNames = carriedRemovedComponentNames,
            )
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = trimmedName,
                stylePrompt = trimmedStylePrompt,
                aiIconsScope = aiIconsScope,
                overwriteExisting = false,
                saveMetadata = false,
                previewSessionId = resolvedPreviewSessionId,
                excludedComponentNames = carriedRemovedComponentNames,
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
                    val hasExistingSavedSet =
                        aiIconsRepository.getAiIconsByName(aiIconsGenerationResult.name) != null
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
                            previewSessionId = resolvedPreviewSessionId,
                            aiIconsPreviewItems = aiIconsPreviewItems,
                            aiIconsFailedItems = aiIconsGenerationResult.failedItems,
                            skippedCount = aiIconsGenerationResult.skippedCount,
                            hasExistingSavedSet = hasExistingSavedSet,
                            removedComponentNames = carriedRemovedComponentNames,
                        )
                    }
                }

                is AiIconsGenerationResult.Error -> {
                    discardAiIconsPreviewUseCase(resolvedPreviewSessionId)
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
        val currentState = _aiIconsGenerationUiState.value
        if (currentState !is AiIconsGenerationUiState.Generating ||
            currentState.previewSessionId != aiIconsGenerationGenerating.previewSessionId
        ) {
            return
        }

        val activeGenerateAiIconsJob = generateAiIconsJob
        generateAiIconsJob = null
        activeGenerateAiIconsJob?.cancel()

        val generatedItems = currentState.aiIconsGenerationProgress.generatedItems
        if (generatedItems.isNotEmpty()) {
            _aiIconsGenerationUiState.update {
                AiIconsGenerationUiState.Preview(
                    name = currentState.name,
                    stylePrompt = currentState.stylePrompt,
                    isSample = currentState.isSample,
                    previewSessionId = currentState.previewSessionId,
                    aiIconsPreviewItems = generatedItems.map { currentAiIconsGeneratedItem ->
                        AiIconsPreviewItem(aiIconsGeneratedItem = currentAiIconsGeneratedItem)
                    },
                    aiIconsFailedItems = currentState.aiIconsGenerationProgress.failedItems,
                    skippedCount = 0,
                    hasExistingSavedSet = currentState.hasExistingSavedSet,
                    removedComponentNames = currentState.removedComponentNames,
                )
            }
        } else {
            _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
            viewModelScope.launch {
                activeGenerateAiIconsJob?.join()
                discardAiIconsPreviewUseCase(currentState.previewSessionId)
            }
        }
    }

    fun regenerateSingleAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        componentName: String,
    ) {
        val currentState = _aiIconsGenerationUiState.value
        if (currentState !is AiIconsGenerationUiState.Preview ||
            currentState.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentState.regeneratingComponentName != null ||
            currentState.isPublished
        ) {
            return
        }

        val exceptionHandler = CoroutineExceptionHandler { _, _ ->
            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview) {
                    currentAiIconsGenerationUiState.copy(regeneratingComponentName = null)
                } else {
                    currentAiIconsGenerationUiState
                }
            }
        }

        generateAiIconsJob?.cancel()
        _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
            if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Preview) {
                currentAiIconsGenerationUiState.copy(
                    regeneratingComponentName = componentName,
                    applyErrorMessage = null,
                )
            } else {
                currentAiIconsGenerationUiState
            }
        }
        generateAiIconsJob = viewModelScope.launch(exceptionHandler) {
            val aiIconsGenerationResult = generateAiIconsUseCase(
                name = currentState.name,
                stylePrompt = currentState.stylePrompt,
                aiIconsScope = AiIconsScope.Selected(setOf(componentName)),
                overwriteExisting = true,
                saveMetadata = false,
                previewSessionId = currentState.previewSessionId,
            )

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState !is AiIconsGenerationUiState.Preview) {
                    return@update currentAiIconsGenerationUiState
                }

                when (aiIconsGenerationResult) {
                    is AiIconsGenerationResult.Completed -> {
                        val regeneratedItem = aiIconsGenerationResult.generatedItems.firstOrNull()
                        val updatedPreviewItems = if (regeneratedItem != null) {
                            currentAiIconsGenerationUiState.aiIconsPreviewItems
                                .map { currentAiIconsPreviewItem ->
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
                            currentAiIconsGenerationUiState.aiIconsPreviewItems
                        }

                        val remainingFailedItems = currentAiIconsGenerationUiState.aiIconsFailedItems
                            .filterNot { currentAiIconsFailedItem ->
                                currentAiIconsFailedItem.componentName == componentName
                            } + aiIconsGenerationResult.failedItems

                        currentAiIconsGenerationUiState.copy(
                            aiIconsPreviewItems = updatedPreviewItems,
                            aiIconsFailedItems = remainingFailedItems,
                            removedComponentNames =
                            currentAiIconsGenerationUiState.removedComponentNames - componentName,
                            regeneratingComponentName = null,
                        )
                    }

                    is AiIconsGenerationResult.Error -> {
                        currentAiIconsGenerationUiState.copy(regeneratingComponentName = null)
                    }
                }
            }
        }
    }

    fun removePreviewAiIcon(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        aiIconsPreviewItem: AiIconsPreviewItem,
    ) {
        val currentState = _aiIconsGenerationUiState.value
        if (currentState !is AiIconsGenerationUiState.Preview ||
            currentState.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentState.regeneratingComponentName != null ||
            currentState.isPublished
        ) {
            return
        }

        viewModelScope.launch {
            withContext(ioDispatcher) {
                File(aiIconsPreviewItem.aiIconsGeneratedItem.filePath).delete()
            }

            _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
                if (currentAiIconsGenerationUiState !is AiIconsGenerationUiState.Preview ||
                    currentAiIconsGenerationUiState.previewSessionId !=
                    aiIconsGenerationPreview.previewSessionId
                ) {
                    return@update currentAiIconsGenerationUiState
                }

                val removedComponentName = aiIconsPreviewItem.aiIconsGeneratedItem.componentName
                currentAiIconsGenerationUiState.copy(
                    aiIconsPreviewItems = currentAiIconsGenerationUiState.aiIconsPreviewItems
                        .filterNot { currentAiIconsPreviewItem ->
                            currentAiIconsPreviewItem.aiIconsGeneratedItem.componentName ==
                                removedComponentName
                        },
                    removedComponentNames =
                    currentAiIconsGenerationUiState.removedComponentNames + removedComponentName,
                    applyErrorMessage = null,
                )
            }
        }
    }

    fun discardAiIconsPreview(aiIconsGenerationPreview: AiIconsGenerationUiState.Preview) {
        val currentState = _aiIconsGenerationUiState.value
        if (currentState !is AiIconsGenerationUiState.Preview ||
            currentState.previewSessionId != aiIconsGenerationPreview.previewSessionId
        ) {
            return
        }

        val activeGenerateAiIconsJob = generateAiIconsJob
        generateAiIconsJob = null
        activeGenerateAiIconsJob?.cancel()

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }

        viewModelScope.launch {
            activeGenerateAiIconsJob?.join()
            discardAiIconsPreviewUseCase(currentState.previewSessionId)
        }
    }

    fun applyAiIconsPreview(
        aiIconsGenerationPreview: AiIconsGenerationUiState.Preview,
        replaceExisting: Boolean = false,
    ) {
        val currentState = _aiIconsGenerationUiState.value
        if (currentState !is AiIconsGenerationUiState.Preview ||
            currentState.previewSessionId != aiIconsGenerationPreview.previewSessionId ||
            currentState.aiIconsPreviewItems.isEmpty() ||
            currentState.regeneratingComponentName != null
        ) {
            return
        }

        _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Applying }

        var isPublished = currentState.isPublished
        var previewItems = currentState.aiIconsPreviewItems
        val fallbackFailureMessage = "Failed to save \"${currentState.name}\". Please try again."

        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            val errorMessage = throwable.message
                ?.takeIf(String::isNotBlank)
                ?: fallbackFailureMessage
            _aiIconsGenerationUiState.update {
                currentState.copy(
                    aiIconsPreviewItems = previewItems,
                    applyErrorMessage = errorMessage,
                    isPublished = isPublished,
                )
            }
        }

        viewModelScope.launch(exceptionHandler) {
            if (!isPublished) {
                val publishedItems = publishAiIconsPreviewUseCase(
                    name = currentState.name,
                    stylePrompt = currentState.stylePrompt,
                    previewSessionId = currentState.previewSessionId,
                    generatedItems = currentState.aiIconsPreviewItems.map { currentAiIconsPreviewItem ->
                        currentAiIconsPreviewItem.aiIconsGeneratedItem
                    },
                    removedComponentNames = currentState.removedComponentNames,
                    replaceExisting = replaceExisting,
                )
                if (publishedItems != null) {
                    val publishedPathByComponentName = publishedItems.associate { publishedItem ->
                        publishedItem.componentName to publishedItem.filePath
                    }
                    previewItems = currentState.aiIconsPreviewItems.map { currentAiIconsPreviewItem ->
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
                    isPublished = true
                }
            }

            if (isPublished) {
                val currentIconsSettings = userDataRepository.userDataFlow.first().iconsSettings
                userDataRepository.updateIconsSettings(
                    currentIconsSettings.copy(
                        iconSource = IconSource.AiIcons,
                        aiIconsName = currentState.name,
                    ),
                )
                _aiIconsGenerationUiState.update { AiIconsGenerationUiState.Idle }
            } else {
                _aiIconsGenerationUiState.update {
                    currentState.copy(
                        applyErrorMessage = fallbackFailureMessage,
                        isPublished = false,
                    )
                }
            }
        }
    }

    fun dismissAiIconsError() {
        _aiIconsGenerationUiState.update { currentAiIconsGenerationUiState ->
            if (currentAiIconsGenerationUiState is AiIconsGenerationUiState.Error) {
                AiIconsGenerationUiState.Idle
            } else {
                currentAiIconsGenerationUiState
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

    private data class IconsRepositoryData(
        val iconsSettings: IconsSettings,
        val eblanIconPackInfos: List<EblanIconPackInfo>,
        val aiIconsList: List<AiIcons>,
    )

    private data class IconsTransientUiState(
        val iconPackCacheProgress: IconPackCacheProgress,
        val aiConnectionTestState: AiConnectionTestState,
        val aiIconsGenerationUiState: AiIconsGenerationUiState,
        val deleteErrorMessage: String?,
    )

    private data class AiConnectionTestState(
        val settings: AiIconsSettings? = null,
        val isTesting: Boolean = false,
        val result: AiConnectionTestResult? = null,
    )

    private fun AiIconsSettings.sanitized(): AiIconsSettings = copy(
        baseUrl = baseUrl.trim(),
        model = model.trim(),
        apiKey = apiKey.trim(),
    )
}

internal fun isValidPathSegment(value: String): Boolean = value.isNotBlank() &&
    value == value.trim() &&
    value != "." &&
    value != ".." &&
    !value.contains('/') &&
    !value.contains('\\')

internal fun isValidHttpUrl(value: String): Boolean = try {
    val uri = URI(value)
    val scheme = uri.scheme?.lowercase(Locale.US)
    val host = uri.host
    val validScheme = scheme == "https" ||
        (scheme == "http" && host != null && isLoopbackHost(host))
    validScheme &&
        !host.isNullOrBlank() &&
        (uri.port == -1 || uri.port in 1..65535)
} catch (_: URISyntaxException) {
    false
}

private fun isLoopbackHost(host: String): Boolean {
    val normalizedHost = host.lowercase(Locale.US).removePrefix("[").removeSuffix("]")
    return normalizedHost == "localhost" ||
        normalizedHost == "127.0.0.1" ||
        normalizedHost == "::1" ||
        normalizedHost == "0:0:0:0:0:0:0:1"
}

internal fun isValidHeaderValue(value: String): Boolean = value.all { currentChar ->
    currentChar in '\u0020'..'\u007E'
}
