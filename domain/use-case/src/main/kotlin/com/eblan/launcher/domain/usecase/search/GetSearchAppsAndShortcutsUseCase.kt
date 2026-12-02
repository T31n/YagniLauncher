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
import com.eblan.launcher.domain.model.search.SearchAppsAndShortcutsResult
import com.eblan.launcher.domain.model.search.SearchShortcutItem
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfo
import com.eblan.launcher.domain.model.shortcutinfo.EblanShortcutInfoByGroup
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.application.GetEblanShortcutInfosUseCase
import com.eblan.launcher.domain.usecase.application.getApplicationComparator
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import com.eblan.launcher.domain.usecase.util.getItemsByLabel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Reactive search stream for profile-grouped applications, app drawer folders, and launcher shortcuts. */
class GetSearchAppsAndShortcutsUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val getEblanShortcutInfosUseCase: GetEblanShortcutInfosUseCase,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(
        queryFlow: Flow<String>,
    ): Flow<SearchAppsAndShortcutsResult> = queryFlow
        .map { query -> query.trim() }
        .distinctUntilChanged()
        .flatMapLatest { trimmedQuery ->
            if (trimmedQuery.isEmpty()) {
                flowOf(emptyResult(query = ""))
            } else {
                combine(
                    launcherAppsWrapper.profileStateFlow,
                    userDataRepository.userDataFlow,
                    eblanApplicationInfoRepository.eblanApplicationInfosFlow,
                    folderEblanApplicationInfoRepository.folderEblanApplicationInfosFlow,
                    getEblanShortcutInfosUseCase(),
                ) { _, userData, eblanApplicationInfos, folderEblanApplicationInfos, eblanShortcutInfosGroup ->
                    val searchSettings = userData.searchSettings
                    if (!searchSettings.enableAppsAndShortcuts) {
                        return@combine emptyResult(query = trimmedQuery)
                    }

                    val appDrawerSettings = userData.appDrawerSettings
                    val maxAppResults = searchSettings.maxAppResults.coerceAtLeast(1)
                    val usersBySerialNumber = mutableMapOf<Long, EblanUser>()

                    val searchableEblanApplicationInfos = eblanApplicationInfos.filter { currentEblanApplicationInfo ->
                        if (currentEblanApplicationInfo.isHidden) {
                            return@filter false
                        }

                        val eblanUser = usersBySerialNumber.getOrPut(currentEblanApplicationInfo.serialNumber) {
                            launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
                        }

                        !eblanUser.isQuietModeEnabled &&
                            !(eblanUser.eblanUserType == EblanUserType.Private && eblanUser.isPrivateSpaceLocked)
                    }

                    val matchedEblanApplicationInfos = getItemsByLabel(
                        items = searchableEblanApplicationInfos,
                        fuzzySearch = appDrawerSettings.fuzzySearch,
                        query = trimmedQuery,
                        jaroWinklerSimilarityWrapper = jaroWinklerSimilarityWrapper,
                        getLabel = { currentEblanApplicationInfo ->
                            currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
                        },
                        comparator = getApplicationComparator(
                            sortBy = appDrawerSettings.appDrawerSortBy,
                            sortOrder = appDrawerSettings.appDrawerSortOrder,
                        ),
                    ).take(maxAppResults)

                    val groupedEblanApplicationInfos = matchedEblanApplicationInfos
                        .groupBy { currentEblanApplicationInfo ->
                            usersBySerialNumber.getValue(currentEblanApplicationInfo.serialNumber)
                        }
                        .entries
                        .sortedWith(
                            compareBy<Map.Entry<EblanUser, List<EblanApplicationInfo>>> { (eblanUser, _) ->
                                eblanUser.eblanUserType.ordinal
                            }.thenBy { (eblanUser, _) ->
                                eblanUser.serialNumber
                            },
                        )
                        .associate { (eblanUser, groupedEblanApplicationInfos) ->
                            eblanUser to groupedEblanApplicationInfos
                        }

                    val matchedFolderEblanApplicationInfos = getItemsByLabel(
                        items = folderEblanApplicationInfos,
                        fuzzySearch = appDrawerSettings.fuzzySearch,
                        query = trimmedQuery,
                        jaroWinklerSimilarityWrapper = jaroWinklerSimilarityWrapper,
                        getLabel = { currentFolderEblanApplicationInfo ->
                            currentFolderEblanApplicationInfo.label
                        },
                        comparator = compareBy { currentFolderEblanApplicationInfo ->
                            currentFolderEblanApplicationInfo.label.lowercase()
                        },
                    ).take(maxAppResults)

                    val matchedShortcutMatches = if (
                        searchSettings.enableShortcuts &&
                        launcherAppsWrapper.hasShortcutHostPermission
                    ) {
                        getMatchedShortcuts(
                            query = trimmedQuery,
                            matchedEblanApplicationInfos = matchedEblanApplicationInfos,
                            searchableEblanApplicationInfos = searchableEblanApplicationInfos,
                            eblanShortcutInfosGroup = eblanShortcutInfosGroup,
                        )
                    } else {
                        emptyList()
                    }

                    val iconPackFilePaths = getIconPackFilePaths(
                        iconPackPackageName = userData.generalSettings.iconPackPackageName,
                        componentNames = (
                            matchedEblanApplicationInfos.map { currentEblanApplicationInfo ->
                                currentEblanApplicationInfo.componentName
                            } + matchedShortcutMatches.map { currentMatchedShortcut ->
                                currentMatchedShortcut.eblanApplicationInfo.componentName
                            }
                            ).distinct(),
                        fileManager = fileManager,
                        iconKeyGenerator = iconKeyGenerator,
                    )

                    val searchShortcutItems = matchedShortcutMatches.map { currentMatchedShortcut ->
                        val owningEblanApplicationInfo = currentMatchedShortcut.eblanApplicationInfo
                        SearchShortcutItem(
                            eblanShortcutInfo = currentMatchedShortcut.eblanShortcutInfo,
                            eblanApplicationInfoLabel = owningEblanApplicationInfo.customLabel
                                ?: owningEblanApplicationInfo.label,
                            eblanApplicationInfoIcon = iconPackFilePaths[owningEblanApplicationInfo.componentName]
                                ?: owningEblanApplicationInfo.customIcon
                                ?: owningEblanApplicationInfo.icon,
                        )
                    }

                    SearchAppsAndShortcutsResult(
                        query = trimmedQuery,
                        getEblanApplicationInfosByLabel = GetEblanApplicationInfosByLabel(
                            eblanApplicationInfos = groupedEblanApplicationInfos,
                            iconPackFilePaths = iconPackFilePaths,
                        ),
                        folderEblanApplicationInfos = matchedFolderEblanApplicationInfos,
                        searchShortcutItems = searchShortcutItems,
                    )
                }
            }
        }.flowOn(defaultDispatcher)

    private fun emptyResult(query: String): SearchAppsAndShortcutsResult = SearchAppsAndShortcutsResult(
        query = query,
        getEblanApplicationInfosByLabel = GetEblanApplicationInfosByLabel(
            eblanApplicationInfos = emptyMap(),
            iconPackFilePaths = emptyMap(),
        ),
        folderEblanApplicationInfos = emptyList(),
        searchShortcutItems = emptyList(),
    )

    private fun getMatchedShortcuts(
        query: String,
        matchedEblanApplicationInfos: List<EblanApplicationInfo>,
        searchableEblanApplicationInfos: List<EblanApplicationInfo>,
        eblanShortcutInfosGroup: Map<EblanShortcutInfoByGroup, List<EblanShortcutInfo>>,
    ): List<MatchedShortcut> {
        val matchedShortcuts = LinkedHashMap<EblanShortcutInfoKey, MatchedShortcut>()

        // 1. Single-app shortcut expansion: when exactly one app matches, surface its shortcuts.
        if (matchedEblanApplicationInfos.size == 1) {
            val singleEblanApplicationInfo = matchedEblanApplicationInfos.first()
            val eblanShortcutInfoByGroup = EblanShortcutInfoByGroup(
                serialNumber = singleEblanApplicationInfo.serialNumber,
                packageName = singleEblanApplicationInfo.packageName,
            )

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
                    matchedShortcuts.putIfAbsent(
                        eblanShortcutInfoKey,
                        MatchedShortcut(
                            eblanShortcutInfo = currentEblanShortcutInfo,
                            eblanApplicationInfo = singleEblanApplicationInfo,
                        ),
                    )
                }
        }

        // 2. Direct shortcut label matching across all visible, unlocked apps.
        if (matchedShortcuts.size < MAX_SHORTCUT_RESULTS) {
            val searchableEblanApplicationInfosByGroup = searchableEblanApplicationInfos
                .groupBy { currentEblanApplicationInfo ->
                    EblanShortcutInfoByGroup(
                        serialNumber = currentEblanApplicationInfo.serialNumber,
                        packageName = currentEblanApplicationInfo.packageName,
                    )
                }

            for ((eblanShortcutInfoByGroup, currentEblanShortcutInfos) in eblanShortcutInfosGroup) {
                val owningEblanApplicationInfos =
                    searchableEblanApplicationInfosByGroup[eblanShortcutInfoByGroup] ?: continue

                for (currentEblanShortcutInfo in currentEblanShortcutInfos) {
                    if (matchedShortcuts.size >= MAX_SHORTCUT_RESULTS) break
                    if (!currentEblanShortcutInfo.isEnabled) continue

                    val matchesQuery = currentEblanShortcutInfo.shortLabel.contains(query, ignoreCase = true) ||
                        currentEblanShortcutInfo.longLabel.contains(query, ignoreCase = true)
                    if (!matchesQuery) continue

                    val activityComponentName = currentEblanShortcutInfo.activityComponentName
                    val owningEblanApplicationInfo = if (activityComponentName != null) {
                        owningEblanApplicationInfos.firstOrNull { currentEblanApplicationInfo ->
                            currentEblanApplicationInfo.componentName == activityComponentName
                        } ?: continue
                    } else {
                        owningEblanApplicationInfos.first()
                    }

                    val eblanShortcutInfoKey = EblanShortcutInfoKey(
                        serialNumber = currentEblanShortcutInfo.serialNumber,
                        packageName = currentEblanShortcutInfo.packageName,
                        shortcutId = currentEblanShortcutInfo.shortcutId,
                    )
                    matchedShortcuts.putIfAbsent(
                        eblanShortcutInfoKey,
                        MatchedShortcut(
                            eblanShortcutInfo = currentEblanShortcutInfo,
                            eblanApplicationInfo = owningEblanApplicationInfo,
                        ),
                    )
                }
                if (matchedShortcuts.size >= MAX_SHORTCUT_RESULTS) break
            }
        }

        return matchedShortcuts.values.take(MAX_SHORTCUT_RESULTS)
    }

    private data class EblanShortcutInfoKey(
        val serialNumber: Long,
        val packageName: String,
        val shortcutId: String,
    )

    private data class MatchedShortcut(
        val eblanShortcutInfo: EblanShortcutInfo,
        val eblanApplicationInfo: EblanApplicationInfo,
    )

    companion object {
        private const val MAX_SHORTCUT_RESULTS = 8
    }
}
