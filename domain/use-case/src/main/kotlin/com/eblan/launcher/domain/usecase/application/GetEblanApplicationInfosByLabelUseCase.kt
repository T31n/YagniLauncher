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
package com.eblan.launcher.domain.usecase.application

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabel
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.text.Normalizer
import javax.inject.Inject

/** Produces consolidated cross-profile application search results for the search screen. */
class GetEblanApplicationInfosByLabelUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Searches applications across all active profiles for [labelFlow], grouped by [EblanUser].
     *
     * Returns an empty result when the trimmed query is blank or apps search is disabled.
     */
    operator fun invoke(
        labelFlow: Flow<String>,
    ): Flow<GetEblanApplicationInfosByLabel> = combine(
        labelFlow,
        launcherAppsWrapper.profileStateFlow,
        userDataRepository.userDataFlow,
        eblanApplicationInfoRepository.eblanApplicationInfosFlow,
    ) { label, _, userData, eblanApplicationInfos ->
        val query = label.trim()
        val searchSettings = userData.searchSettings
        if (query.isEmpty() || !searchSettings.enableAppsAndShortcuts) {
            return@combine GetEblanApplicationInfosByLabel(
                eblanApplicationInfos = emptyMap(),
                iconPackFilePaths = emptyMap(),
            )
        }

        val iconPackPackageName = userData.generalSettings.iconPackPackageName
        val appDrawerSettings = userData.appDrawerSettings

        val usersBySerialNumber = mutableMapOf<Long, EblanUser>()

        val searchableApplicationInfos = eblanApplicationInfos.filter { currentEblanApplicationInfo ->
            if (currentEblanApplicationInfo.isHidden) {
                return@filter false
            }

            val eblanUser = usersBySerialNumber.getOrPut(currentEblanApplicationInfo.serialNumber) {
                launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
            }

            !eblanUser.isQuietModeEnabled &&
                !(eblanUser.eblanUserType == EblanUserType.Private && eblanUser.isPrivateSpaceLocked)
        }

        val matchedApplicationInfos = getItemsByLabel(
            items = searchableApplicationInfos,
            fuzzySearch = appDrawerSettings.fuzzySearch,
            query = query,
            getLabel = { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
            },
            comparator = getApplicationComparator(
                sortBy = appDrawerSettings.appDrawerSortBy,
                sortOrder = appDrawerSettings.appDrawerSortOrder,
            ),
        ).take(searchSettings.maxAppResults.coerceAtLeast(1))

        val groupedApplicationInfos = matchedApplicationInfos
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

        val iconPackFilePaths = getIconPackFilePaths(
            iconPackPackageName = iconPackPackageName,
            componentNames = matchedApplicationInfos.map { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.componentName
            },
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
        )

        GetEblanApplicationInfosByLabel(
            eblanApplicationInfos = groupedApplicationInfos,
            iconPackFilePaths = iconPackFilePaths,
        )
    }.flowOn(defaultDispatcher)

    /**
     * Returns substring matches followed by sufficiently similar fuzzy matches when enabled.
     */
    private suspend fun <T> getItemsByLabel(
        items: List<T>,
        fuzzySearch: Boolean,
        query: String,
        getLabel: (T) -> String,
        comparator: Comparator<T>,
    ): List<T> {
        val stripSpecialCharacters = !hasSpecialCharacters(query)

        if (!fuzzySearch) {
            return items
                .filter { currentItem ->
                    val candidateLabel = if (stripSpecialCharacters) {
                        getLabel(currentItem).replace(SPECIAL_CHARS_REGEX, "")
                    } else {
                        getLabel(currentItem)
                    }

                    candidateLabel.contains(
                        other = query,
                        ignoreCase = true,
                    )
                }
                .sortedWith(comparator)
        }

        val normalizedQuery = normalize(
            text = query,
            stripSpecialCharacters = stripSpecialCharacters,
        )
        val exactMatches = mutableListOf<T>()
        val fuzzyMatches = mutableListOf<Pair<T, Double>>()

        for (currentItem in items) {
            val normalizedLabel = normalize(
                text = getLabel(currentItem),
                stripSpecialCharacters = stripSpecialCharacters,
            )
            if (normalizedLabel.contains(normalizedQuery)) {
                exactMatches += currentItem
            } else {
                val score = getFuzzyScore(
                    normalizedQuery = normalizedQuery,
                    normalizedLabel = normalizedLabel,
                )
                if (score >= SCORE) {
                    fuzzyMatches += currentItem to score
                }
            }
        }

        return exactMatches.sortedWith(comparator) +
            fuzzyMatches
                .sortedByDescending { (_, score) -> score }
                .map { (item, _) -> item }
    }

    private suspend fun getFuzzyScore(
        normalizedQuery: String,
        normalizedLabel: String,
    ): Double {
        var bestScore = jaroWinklerSimilarityWrapper.apply(
            left = normalizedQuery,
            right = normalizedLabel,
        )

        if (normalizedQuery.any(Char::isWhitespace)) {
            return bestScore
        }

        val words = normalizedLabel.split(WHITESPACE_REGEX)
        if (words.size > 1) {
            for (word in words) {
                if (word.isEmpty()) continue

                val wordScore = jaroWinklerSimilarityWrapper.apply(
                    left = normalizedQuery,
                    right = word,
                )
                if (wordScore > bestScore) {
                    bestScore = wordScore
                }
            }
        }

        return bestScore
    }

    private fun hasSpecialCharacters(text: String): Boolean = SPECIAL_CHARS_REGEX.containsMatchIn(text)

    private fun normalize(
        text: String,
        stripSpecialCharacters: Boolean,
    ): String {
        val normalizedText = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")
            .lowercase()

        return if (stripSpecialCharacters) {
            normalizedText.replace(SPECIAL_CHARS_REGEX, "")
        } else {
            normalizedText
        }
    }

    companion object {
        private val DIACRITICS_REGEX = "\\p{M}+".toRegex()
        private val SPECIAL_CHARS_REGEX = "[^\\p{L}\\p{M}\\p{N}\\s]+".toRegex()
        private val WHITESPACE_REGEX = "\\s+".toRegex()
        private const val SCORE = 0.85
    }
}
