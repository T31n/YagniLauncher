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
package com.eblan.launcher.domain.usecase.search

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabel
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.search.SearchContactItem
import com.eblan.launcher.domain.model.search.SearchShortcutItem
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.model.search.UniversalSearchResult
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfoByGroup
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import com.eblan.launcher.domain.platform.ContactSearchWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.repository.WebSuggestionRepository
import com.eblan.launcher.domain.usecase.application.GetEblanApplicationInfosByLabelUseCase
import com.eblan.launcher.domain.usecase.application.GetEblanShortcutInfosUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/** Orchestrates universal search results across enabled providers for the app drawer search bar. */
class UniversalSearchUseCase @Inject constructor(
    private val getEblanApplicationInfosByLabelUseCase: GetEblanApplicationInfosByLabelUseCase,
    private val getEblanShortcutInfosUseCase: GetEblanShortcutInfosUseCase,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val contactSearchWrapper: ContactSearchWrapper,
    private val webSuggestionRepository: WebSuggestionRepository,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Produces consolidated [UniversalSearchResult] snapshots for [queryFlow].
     *
     * Includes profile-grouped applications, launcher shortcuts (both single-app shortcut
     * expansion and direct shortcut label matches across available apps), matching contacts,
     * and progressive web autocomplete suggestions.
     */
    operator fun invoke(
        queryFlow: Flow<String>,
    ): Flow<UniversalSearchResult> = combine(
        getAppsAndShortcutsFlow(queryFlow = queryFlow),
        getPeopleFlow(queryFlow = queryFlow),
        getWebSuggestionsFlow(queryFlow = queryFlow),
    ) { appsAndShortcutsResult, peopleResult, webSuggestionsResult ->
        UniversalSearchResult(
            query = appsAndShortcutsResult.query,
            getEblanApplicationInfosByLabel = appsAndShortcutsResult.getEblanApplicationInfosByLabel,
            searchShortcutItems = appsAndShortcutsResult.searchShortcutItems,
            searchContactItems = if (
                appsAndShortcutsResult.query.isNotEmpty() &&
                peopleResult.query == appsAndShortcutsResult.query
            ) {
                peopleResult.searchContactItems
            } else {
                emptyList()
            },
            searchWebSuggestionItems = if (
                appsAndShortcutsResult.query.isNotEmpty() &&
                webSuggestionsResult.query == appsAndShortcutsResult.query
            ) {
                webSuggestionsResult.searchWebSuggestionItems
            } else {
                emptyList()
            },
        )
    }.flowOn(defaultDispatcher)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getAppsAndShortcutsFlow(
        queryFlow: Flow<String>,
    ): Flow<AppsAndShortcutsResult> {
        val labeledApplicationInfosByQueryFlow = queryFlow
            .map { query -> query.trim() }
            .distinctUntilChanged()
            .flatMapLatest { trimmedQuery ->
                if (trimmedQuery.isEmpty()) {
                    flowOf(
                        LabeledApplicationInfosByQuery(
                            query = "",
                            getEblanApplicationInfosByLabel = GetEblanApplicationInfosByLabel(
                                eblanApplicationInfos = emptyMap(),
                                iconPackFilePaths = emptyMap(),
                            ),
                        ),
                    )
                } else {
                    getEblanApplicationInfosByLabelUseCase(flowOf(trimmedQuery))
                        .map { getEblanApplicationInfosByLabel ->
                            LabeledApplicationInfosByQuery(
                                query = trimmedQuery,
                                getEblanApplicationInfosByLabel = getEblanApplicationInfosByLabel,
                            )
                        }
                }
            }

        return combine(
            labeledApplicationInfosByQueryFlow,
            getEblanShortcutInfosUseCase(),
            eblanApplicationInfoRepository.eblanApplicationInfosFlow,
            userDataRepository.userDataFlow,
        ) { labeledApplicationInfosByQuery, eblanShortcutInfosGroup, eblanApplicationInfos, userData ->
            val trimmedQuery = labeledApplicationInfosByQuery.query
            val getEblanApplicationInfosByLabel =
                labeledApplicationInfosByQuery.getEblanApplicationInfosByLabel

            if (trimmedQuery.isEmpty()) {
                return@combine AppsAndShortcutsResult(
                    query = "",
                    getEblanApplicationInfosByLabel = getEblanApplicationInfosByLabel,
                    searchShortcutItems = emptyList(),
                )
            }

            val searchSettings = userData.searchSettings
            val searchShortcutItems = if (
                searchSettings.enableAppsAndShortcuts &&
                searchSettings.enableShortcuts &&
                launcherAppsWrapper.hasShortcutHostPermission
            ) {
                getSearchShortcutItems(
                    query = trimmedQuery,
                    matchedEblanApplicationInfos = getEblanApplicationInfosByLabel.eblanApplicationInfos.values.flatten(),
                    iconPackFilePaths = getEblanApplicationInfosByLabel.iconPackFilePaths,
                    eblanShortcutInfosGroup = eblanShortcutInfosGroup,
                    eblanApplicationInfos = eblanApplicationInfos,
                )
            } else {
                emptyList()
            }

            AppsAndShortcutsResult(
                query = trimmedQuery,
                getEblanApplicationInfosByLabel = getEblanApplicationInfosByLabel,
                searchShortcutItems = searchShortcutItems,
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getPeopleFlow(
        queryFlow: Flow<String>,
    ): Flow<PeopleResult> {
        val peopleConfigFlow = userDataRepository.userDataFlow
            .map { userData ->
                val searchSettings = userData.searchSettings
                PeopleConfig(
                    enablePeople = searchSettings.enablePeople,
                    maxPeopleResults = searchSettings.maxPeopleResults,
                )
            }
            .distinctUntilChanged()

        return combine(
            queryFlow
                .map { query -> query.trim() }
                .distinctUntilChanged(),
            peopleConfigFlow,
        ) { trimmedQuery, peopleConfig ->
            trimmedQuery to peopleConfig
        }.flatMapLatest { (trimmedQuery, peopleConfig) ->
            if (trimmedQuery.isEmpty() || !peopleConfig.enablePeople) {
                flowOf(
                    PeopleResult(
                        query = trimmedQuery,
                        searchContactItems = emptyList(),
                    ),
                )
            } else {
                flow {
                    emit(
                        PeopleResult(
                            query = trimmedQuery,
                            searchContactItems = contactSearchWrapper.getSearchContactItems(
                                query = trimmedQuery,
                                maxPeopleResults = peopleConfig.maxPeopleResults,
                            ),
                        ),
                    )
                }
            }
        }.onStart {
            emit(
                PeopleResult(
                    query = "",
                    searchContactItems = emptyList(),
                ),
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getWebSuggestionsFlow(
        queryFlow: Flow<String>,
    ): Flow<WebSuggestionsResult> {
        val webSuggestionsConfigFlow = userDataRepository.userDataFlow
            .map { userData ->
                val searchSettings = userData.searchSettings
                WebSuggestionsConfig(
                    enableWebSuggestions = searchSettings.enableWebSuggestions,
                    webSearchProviderType = searchSettings.webSearchProviderType,
                    customWebSearchUrl = searchSettings.customWebSearchUrl,
                    customWebSuggestionsUrl = searchSettings.customWebSuggestionsUrl,
                    maxWebSuggestionResults = searchSettings.maxWebSuggestionResults,
                    webSuggestionTimeoutMillis = searchSettings.webSuggestionTimeoutMillis,
                )
            }
            .distinctUntilChanged()

        return combine(
            queryFlow
                .map { query -> query.trim() }
                .distinctUntilChanged(),
            webSuggestionsConfigFlow,
        ) { trimmedQuery, webSuggestionsConfig ->
            trimmedQuery to webSuggestionsConfig
        }.flatMapLatest { (trimmedQuery, webSuggestionsConfig) ->
            if (trimmedQuery.isEmpty() || !webSuggestionsConfig.enableWebSuggestions) {
                flowOf(
                    WebSuggestionsResult(
                        query = trimmedQuery,
                        searchWebSuggestionItems = emptyList(),
                    ),
                )
            } else {
                flow {
                    delay(WEB_SUGGESTIONS_DEBOUNCE_MILLIS.milliseconds)
                    emit(
                        WebSuggestionsResult(
                            query = trimmedQuery,
                            searchWebSuggestionItems = webSuggestionRepository.getSearchWebSuggestionItems(
                                query = trimmedQuery,
                                webSearchProviderType = webSuggestionsConfig.webSearchProviderType,
                                customWebSearchUrl = webSuggestionsConfig.customWebSearchUrl,
                                customWebSuggestionsUrl = webSuggestionsConfig.customWebSuggestionsUrl,
                                maxWebSuggestionResults = webSuggestionsConfig.maxWebSuggestionResults,
                                webSuggestionTimeoutMillis = webSuggestionsConfig.webSuggestionTimeoutMillis,
                            ),
                        ),
                    )
                }
            }
        }.onStart {
            emit(
                WebSuggestionsResult(
                    query = "",
                    searchWebSuggestionItems = emptyList(),
                ),
            )
        }
    }

    private suspend fun getSearchShortcutItems(
        query: String,
        matchedEblanApplicationInfos: List<EblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
        eblanApplicationInfos: List<EblanApplicationInfo>,
    ): List<SearchShortcutItem> {
        val searchShortcutItems = LinkedHashMap<EblanShortcutInfoKey, SearchShortcutItem>()

        // 1. Single-app shortcut expansion: when exactly one app matches, surface its shortcuts.
        if (matchedEblanApplicationInfos.size == 1) {
            val singleEblanApplicationInfo = matchedEblanApplicationInfos.first()
            val eblanShortcutInfoByGroup = EblanShortcutInfoByGroup(
                serialNumber = singleEblanApplicationInfo.serialNumber,
                packageName = singleEblanApplicationInfo.packageName,
            )
            val eblanApplicationInfoLabel = singleEblanApplicationInfo.customLabel
                ?: singleEblanApplicationInfo.label
            val eblanApplicationInfoIcon = iconPackFilePaths[singleEblanApplicationInfo.componentName]
                ?: singleEblanApplicationInfo.customIcon
                ?: singleEblanApplicationInfo.icon

            eblanShortcutInfosGroup[eblanShortcutInfoByGroup].orEmpty()
                .filter { currentEblanShortcutInfo ->
                    currentEblanShortcutInfo.isEnabled &&
                        (
                            currentEblanShortcutInfo.activityComponentName == null ||
                                currentEblanShortcutInfo.activityComponentName == singleEblanApplicationInfo.componentName
                            )
                }
                .forEach { currentEblanShortcutInfo ->
                    val eblanShortcutInfoKey = EblanShortcutInfoKey(
                        serialNumber = currentEblanShortcutInfo.serialNumber,
                        packageName = currentEblanShortcutInfo.packageName,
                        shortcutId = currentEblanShortcutInfo.shortcutId,
                    )
                    searchShortcutItems.putIfAbsent(
                        eblanShortcutInfoKey,
                        SearchShortcutItem(
                            eblanShortcutInfo = currentEblanShortcutInfo,
                            eblanApplicationInfoLabel = eblanApplicationInfoLabel,
                            eblanApplicationInfoIcon = eblanApplicationInfoIcon,
                        ),
                    )
                }
        }

        // 2. Direct shortcut label matching across all visible, unlocked apps.
        if (searchShortcutItems.size < MAX_SHORTCUT_RESULTS) {
            val usersBySerialNumber = mutableMapOf<Long, EblanUser>()
            val availableEblanApplicationInfosByGroup = eblanApplicationInfos
                .filter { currentEblanApplicationInfo ->
                    if (currentEblanApplicationInfo.isHidden) {
                        return@filter false
                    }
                    val eblanUser = usersBySerialNumber.getOrPut(currentEblanApplicationInfo.serialNumber) {
                        launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
                    }
                    !eblanUser.isQuietModeEnabled &&
                        !(eblanUser.eblanUserType == EblanUserType.Private && eblanUser.isPrivateSpaceLocked)
                }
                .groupBy { currentEblanApplicationInfo ->
                    EblanShortcutInfoByGroup(
                        serialNumber = currentEblanApplicationInfo.serialNumber,
                        packageName = currentEblanApplicationInfo.packageName,
                    )
                }

            for ((eblanShortcutInfoByGroup, currentEblanShortcutInfos) in eblanShortcutInfosGroup) {
                val owningEblanApplicationInfos =
                    availableEblanApplicationInfosByGroup[eblanShortcutInfoByGroup] ?: continue

                for (currentEblanShortcutInfo in currentEblanShortcutInfos) {
                    if (searchShortcutItems.size >= MAX_SHORTCUT_RESULTS) break
                    if (!currentEblanShortcutInfo.isEnabled) continue

                    val matchesQuery = currentEblanShortcutInfo.shortLabel.contains(query, ignoreCase = true) ||
                        currentEblanShortcutInfo.longLabel.contains(query, ignoreCase = true)
                    if (!matchesQuery) continue

                    val owningEblanApplicationInfo = owningEblanApplicationInfos.firstOrNull { currentEblanApplicationInfo ->
                        currentEblanShortcutInfo.activityComponentName != null &&
                            currentEblanApplicationInfo.componentName == currentEblanShortcutInfo.activityComponentName
                    } ?: owningEblanApplicationInfos.first()

                    val eblanShortcutInfoKey = EblanShortcutInfoKey(
                        serialNumber = currentEblanShortcutInfo.serialNumber,
                        packageName = currentEblanShortcutInfo.packageName,
                        shortcutId = currentEblanShortcutInfo.shortcutId,
                    )
                    searchShortcutItems.putIfAbsent(
                        eblanShortcutInfoKey,
                        SearchShortcutItem(
                            eblanShortcutInfo = currentEblanShortcutInfo,
                            eblanApplicationInfoLabel = owningEblanApplicationInfo.customLabel
                                ?: owningEblanApplicationInfo.label,
                            eblanApplicationInfoIcon = iconPackFilePaths[owningEblanApplicationInfo.componentName]
                                ?: owningEblanApplicationInfo.customIcon
                                ?: owningEblanApplicationInfo.icon,
                        ),
                    )
                }
                if (searchShortcutItems.size >= MAX_SHORTCUT_RESULTS) break
            }
        }

        return searchShortcutItems.values.take(MAX_SHORTCUT_RESULTS)
    }

    private data class LabeledApplicationInfosByQuery(
        val query: String,
        val getEblanApplicationInfosByLabel: GetEblanApplicationInfosByLabel,
    )

    private data class AppsAndShortcutsResult(
        val query: String,
        val getEblanApplicationInfosByLabel: GetEblanApplicationInfosByLabel,
        val searchShortcutItems: List<SearchShortcutItem>,
    )

    private data class PeopleResult(
        val query: String,
        val searchContactItems: List<SearchContactItem>,
    )

    private data class PeopleConfig(
        val enablePeople: Boolean,
        val maxPeopleResults: Int,
    )

    private data class WebSuggestionsResult(
        val query: String,
        val searchWebSuggestionItems: List<SearchWebSuggestionItem>,
    )

    private data class WebSuggestionsConfig(
        val enableWebSuggestions: Boolean,
        val webSearchProviderType: WebSearchProviderType,
        val customWebSearchUrl: String,
        val customWebSuggestionsUrl: String,
        val maxWebSuggestionResults: Int,
        val webSuggestionTimeoutMillis: Int,
    )

    private data class EblanShortcutInfoKey(
        val serialNumber: Long,
        val packageName: String,
        val shortcutId: String,
    )

    companion object {
        private const val MAX_SHORTCUT_RESULTS = 8
        private const val WEB_SUGGESTIONS_DEBOUNCE_MILLIS = 250L
    }
}
