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
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.application.GetEblanApplicationInfosByLabelUseCase
import com.eblan.launcher.domain.usecase.application.GetEblanShortcutInfosUseCase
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

/** Reactive search stream for profile-grouped applications and launcher shortcuts. */
class GetSearchAppsAndShortcutsUseCase @Inject constructor(
    private val getEblanApplicationInfosByLabelUseCase: GetEblanApplicationInfosByLabelUseCase,
    private val getEblanShortcutInfosUseCase: GetEblanShortcutInfosUseCase,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(
        queryFlow: Flow<String>,
    ): Flow<SearchAppsAndShortcutsResult> {
        val searchSettingsFlow = userDataRepository.userDataFlow
            .map { userData -> userData.searchSettings }
            .distinctUntilChanged()

        return queryFlow
            .map { query -> query.trim() }
            .distinctUntilChanged()
            .flatMapLatest { trimmedQuery ->
                if (trimmedQuery.isEmpty()) {
                    flowOf(
                        SearchAppsAndShortcutsResult(
                            query = "",
                            getEblanApplicationInfosByLabel = GetEblanApplicationInfosByLabel(
                                eblanApplicationInfos = emptyMap(),
                                iconPackFilePaths = emptyMap(),
                            ),
                            searchShortcutItems = emptyList(),
                        ),
                    )
                } else {
                    combine(
                        getEblanApplicationInfosByLabelUseCase(flowOf(trimmedQuery)),
                        getEblanShortcutInfosUseCase(),
                        eblanApplicationInfoRepository.eblanApplicationInfosFlow,
                        searchSettingsFlow,
                    ) { getEblanApplicationInfosByLabel, eblanShortcutInfosGroup, eblanApplicationInfos, searchSettings ->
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

                        SearchAppsAndShortcutsResult(
                            query = trimmedQuery,
                            getEblanApplicationInfosByLabel = getEblanApplicationInfosByLabel,
                            searchShortcutItems = searchShortcutItems,
                        )
                    }
                }
            }.flowOn(defaultDispatcher)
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

    private data class EblanShortcutInfoKey(
        val serialNumber: Long,
        val packageName: String,
        val shortcutId: String,
    )

    companion object {
        private const val MAX_SHORTCUT_RESULTS = 8
    }
}
