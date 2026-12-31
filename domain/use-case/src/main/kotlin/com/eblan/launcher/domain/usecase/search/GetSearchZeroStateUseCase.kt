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
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.search.RecentSearchApplicationItem
import com.eblan.launcher.domain.model.search.SearchZeroState
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.RecentEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.SearchHistoryRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** Produces zero-state search content (recent apps and recent search history) for the search screen. */
class GetSearchZeroStateUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val recentEblanApplicationInfoRepository: RecentEblanApplicationInfoRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    operator fun invoke(): Flow<SearchZeroState> = combine(
        launcherAppsWrapper.profileStateFlow,
        userDataRepository.userDataFlow,
        eblanApplicationInfoRepository.eblanApplicationInfosFlow,
        recentEblanApplicationInfoRepository.recentEblanApplicationInfosFlow,
        searchHistoryRepository.searchHistoryItemsFlow,
    ) { _, userData, eblanApplicationInfos, recentEblanApplicationInfos, searchHistoryItems ->
        val searchSettings = userData.searchSettings

        val recentEblanApplicationItems = if (searchSettings.enableRecentApps) {
            val maxRecentApps = userData.appDrawerSettings.appDrawerColumns.coerceAtLeast(1)
            val eblanApplicationInfosByKey = eblanApplicationInfos.associateBy { currentEblanApplicationInfo ->
                EblanApplicationInfoKey(
                    serialNumber = currentEblanApplicationInfo.serialNumber,
                    componentName = currentEblanApplicationInfo.componentName,
                )
            }
            val usersBySerialNumber = mutableMapOf<Long, EblanUser>()
            val visibleRecentItems = mutableListOf<RecentSearchApplicationItem>()

            for ((componentName, serialNumber) in recentEblanApplicationInfos) {
                if (visibleRecentItems.size >= maxRecentApps) break

                val eblanApplicationInfo = eblanApplicationInfosByKey[
                    EblanApplicationInfoKey(
                        serialNumber = serialNumber,
                        componentName = componentName,
                    ),
                ] ?: continue

                if (eblanApplicationInfo.isHidden) continue

                val eblanUser = usersBySerialNumber.getOrPut(eblanApplicationInfo.serialNumber) {
                    launcherAppsWrapper.getUser(eblanApplicationInfo.serialNumber)
                }

                if (eblanUser.isQuietModeEnabled ||
                    (eblanUser.eblanUserType == EblanUserType.Private && eblanUser.isPrivateSpaceLocked)
                ) {
                    continue
                }

                visibleRecentItems += RecentSearchApplicationItem(
                    eblanUser = eblanUser,
                    eblanApplicationInfo = eblanApplicationInfo,
                )
            }

            visibleRecentItems
        } else {
            emptyList()
        }

        val iconPackFilePaths = if (recentEblanApplicationItems.isNotEmpty()) {
            getIconPackFilePaths(
                activeIconSource = userData.iconsSettings.activeIconSource,
                componentNames = recentEblanApplicationItems.map { currentItem ->
                    currentItem.eblanApplicationInfo.componentName
                }.distinct(),
                fileManager = fileManager,
                iconKeyGenerator = iconKeyGenerator,
            )
        } else {
            emptyMap()
        }

        val visibleSearchHistoryItems = if (searchSettings.enableSearchHistory) {
            searchHistoryItems.take(searchSettings.maxSearchHistoryItems.coerceAtLeast(1))
        } else {
            emptyList()
        }

        SearchZeroState(
            recentEblanApplicationItems = recentEblanApplicationItems,
            iconPackFilePaths = iconPackFilePaths,
            searchHistoryItems = visibleSearchHistoryItems,
            isLoaded = true,
        )
    }.flowOn(defaultDispatcher)

    private data class EblanApplicationInfoKey(
        val serialNumber: Long,
        val componentName: String,
    )
}
