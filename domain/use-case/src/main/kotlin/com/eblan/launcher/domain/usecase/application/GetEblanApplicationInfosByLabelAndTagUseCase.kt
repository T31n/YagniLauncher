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
import com.eblan.launcher.domain.model.application.AppDrawerGridItem
import com.eblan.launcher.domain.model.application.AppDrawerGridItemData
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabelAndTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.launcherapps.EblanUserPageKey
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.JaroWinklerSimilarityWrapper
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.text.Normalizer
import javax.inject.Inject

/** Produces filtered app-drawer data from application, folder, user, and display settings. */
class GetEblanApplicationInfosByLabelAndTagUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val jaroWinklerSimilarityWrapper: JaroWinklerSimilarityWrapper,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Combines the query and selected tag with repository and user settings to build app-drawer data.
     *
     * @param labelFlow The flow of text entered in the app-drawer search.
     * @param eblanApplicationInfoTagIdFlow The flow of the selected tag ID, or `null` for no tag.
     * @return A flow of filtered application and folder data in the configured drawer layout.
     */
    operator fun invoke(
        labelFlow: Flow<String>,
        eblanApplicationInfoTagIdFlow: Flow<Long?>,
    ): Flow<GetEblanApplicationInfosByLabelAndTag> = combine(
        combine(
            eblanApplicationInfoTagIdFlow,
            labelFlow,
            launcherAppsWrapper.profileStateFlow,
        ) { tagId, label, _ ->
            tagId to label
        },
        userDataRepository.userDataFlow,
        eblanApplicationInfoRepository.eblanApplicationInfosFlow,
        folderEblanApplicationInfoRepository.folderEblanApplicationInfosFlow,
    ) { (tagId, label), userData, eblanApplicationInfos, folderEblanApplicationInfos ->
        val iconPackPackageName = userData.generalSettings.iconPackPackageName
        val appDrawerSettings = userData.appDrawerSettings

        val eblanApplicationInfosByLabel = getEblanApplicationInfos(
            eblanApplicationInfos = eblanApplicationInfos,
            excludeTaggedApps = appDrawerSettings.excludeTaggedApps,
            fuzzySearch = appDrawerSettings.fuzzySearch,
            label = label,
            tagId = tagId,
            sortBy = appDrawerSettings.appDrawerSortBy,
            sortOrder = appDrawerSettings.appDrawerSortOrder,
        )

        val folderEblanApplicationInfosByLabel = getFolderEblanApplicationInfos(
            folderEblanApplicationInfos = folderEblanApplicationInfos,
            fuzzySearch = appDrawerSettings.fuzzySearch,
            label = label,
            tagId = tagId,
        )

        val iconPackFilePaths = getIconPackFilePaths(
            iconPackPackageName = iconPackPackageName,
            componentNames = eblanApplicationInfos.map { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.componentName
            },
            fileManager = fileManager,
            iconKeyGenerator = iconKeyGenerator,
        )

        when (appDrawerSettings.appDrawerType) {
            AppDrawerType.Vertical ->
                getVerticalOrListEblanApplicationInfosByLabel(
                    eblanApplicationInfos = eblanApplicationInfosByLabel,
                    folderEblanApplicationInfos = folderEblanApplicationInfosByLabel,
                    iconPackFilePaths = iconPackFilePaths,
                    sortBy = appDrawerSettings.appDrawerSortBy,
                    sortOrder = appDrawerSettings.appDrawerSortOrder,
                    folderFirst = appDrawerSettings.folderFirst,
                    fuzzySearch = appDrawerSettings.fuzzySearch,
                    label = label,
                )

            AppDrawerType.Horizontal ->
                getHorizontalEblanApplicationInfosByLabel(
                    horizontalAppDrawerColumns = appDrawerSettings.horizontalAppDrawerColumns,
                    horizontalAppDrawerRows = appDrawerSettings.horizontalAppDrawerRows,
                    eblanApplicationInfos = eblanApplicationInfosByLabel,
                    folderEblanApplicationInfos = folderEblanApplicationInfosByLabel,
                    iconPackFilePaths = iconPackFilePaths,
                    sortBy = appDrawerSettings.appDrawerSortBy,
                    sortOrder = appDrawerSettings.appDrawerSortOrder,
                    folderFirst = appDrawerSettings.folderFirst,
                    fuzzySearch = appDrawerSettings.fuzzySearch,
                    label = label,
                )
        }
    }.flowOn(defaultDispatcher)

    /**
     * Groups vertical or list drawer contents by user, adds folders to the personal profile, and
     * builds optional alphabetical scroll-bar entries.
     */
    private suspend fun getVerticalOrListEblanApplicationInfosByLabel(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
        fuzzySearch: Boolean,
        label: String,
    ): GetEblanApplicationInfosByLabelAndTag {
        val groupedUsers = eblanApplicationInfos
            .groupBy { currentEblanApplicationInfo ->
                EblanUserPageKey(
                    eblanUser = launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber),
                    page = 0,
                )
            }
            .toSortedMap(
                nullsLast(
                    compareBy { currentEblanUserPageKey ->
                        currentEblanUserPageKey.eblanUser.serialNumber
                    },
                ),
            )

        val groupedUsersWithFolders =
            if (
                folderEblanApplicationInfos.isNotEmpty() &&
                groupedUsers.keys.none { currentEblanUserPageKey ->
                    currentEblanUserPageKey.eblanUser.eblanUserType == EblanUserType.Personal
                }
            ) {
                val personalEblanUserPageKey = EblanUserPageKey(
                    eblanUser = launcherAppsWrapper.getUser(0L),
                    page = 0,
                )

                groupedUsers + (personalEblanUserPageKey to emptyList())
            } else {
                groupedUsers
            }

        val privateEblanUserPageKey =
            groupedUsersWithFolders.keys.firstOrNull { currentEblanUserPageKey ->
                currentEblanUserPageKey.eblanUser.eblanUserType == EblanUserType.Private
            }

        val appDrawerGridItems = groupedUsersWithFolders
            .filterKeys { currentEblanUserPageKey ->
                currentEblanUserPageKey != privateEblanUserPageKey
            }
            .mapValues { (eblanUserPageKey, currentEblanApplicationInfos) ->
                if (eblanUserPageKey.eblanUser.eblanUserType == EblanUserType.Personal) {
                    buildPersonalAppDrawerGridItems(
                        eblanApplicationInfos = currentEblanApplicationInfos,
                        folderEblanApplicationInfos = folderEblanApplicationInfos,
                        sortBy = sortBy,
                        sortOrder = sortOrder,
                        folderFirst = folderFirst,
                        fuzzySearch = fuzzySearch,
                        label = label,
                    )
                } else {
                    currentEblanApplicationInfos.map {
                        it.toAppDrawerGridItem()
                    }
                }
            }

        return GetEblanApplicationInfosByLabelAndTag(
            eblanApplicationInfos = appDrawerGridItems,
            privateEblanUser = privateEblanUserPageKey?.eblanUser,
            privateEblanApplicationInfos = groupedUsers[privateEblanUserPageKey].orEmpty(),
            iconPackFilePaths = iconPackFilePaths,
        )
    }

    /** Groups horizontal drawer results by user and splits each user's items into pages. */
    private suspend fun getHorizontalEblanApplicationInfosByLabel(
        horizontalAppDrawerColumns: Int,
        horizontalAppDrawerRows: Int,
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
        fuzzySearch: Boolean,
        label: String,
    ): GetEblanApplicationInfosByLabelAndTag {
        val pageSize = (horizontalAppDrawerColumns * horizontalAppDrawerRows).coerceAtLeast(1)

        val groupedUsers = eblanApplicationInfos.groupBy { currentEblanApplicationInfo ->
            launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
        }.filterKeys { currentEblanUser ->
            !(
                currentEblanUser.eblanUserType == EblanUserType.Private &&
                    currentEblanUser.isPrivateSpaceEntryPointHidden &&
                    currentEblanUser.isPrivateSpaceLocked
                )
        }.toSortedMap(
            nullsLast(
                compareBy { currentEblanUser ->
                    currentEblanUser.serialNumber
                },
            ),
        )

        val groupedUsersWithFolders =
            if (
                folderEblanApplicationInfos.isNotEmpty() &&
                groupedUsers.keys.none { currentEblanUser ->
                    currentEblanUser.eblanUserType == EblanUserType.Personal
                }
            ) {
                val personalEblanUser = launcherAppsWrapper.getUser(0L)

                (groupedUsers + (personalEblanUser to emptyList())).toSortedMap(
                    nullsLast(
                        compareBy { currentEblanUser ->
                            currentEblanUser.serialNumber
                        },
                    ),
                )
            } else {
                groupedUsers
            }

        val groupedAppDrawerGridItems = groupedUsersWithFolders
            .flatMap { (eblanUser, currentEblanApplicationInfos) ->
                val appDrawerGridItems =
                    if (eblanUser.eblanUserType == EblanUserType.Personal) {
                        buildPersonalAppDrawerGridItems(
                            eblanApplicationInfos = currentEblanApplicationInfos,
                            folderEblanApplicationInfos = folderEblanApplicationInfos,
                            sortBy = sortBy,
                            sortOrder = sortOrder,
                            folderFirst = folderFirst,
                            fuzzySearch = fuzzySearch,
                            label = label,
                        )
                    } else {
                        currentEblanApplicationInfos.map {
                            it.toAppDrawerGridItem()
                        }
                    }

                appDrawerGridItems.chunked(pageSize)
                    .mapIndexed { index, chunkedAppDrawerGridItems ->
                        EblanUserPageKey(
                            eblanUser = eblanUser,
                            page = index,
                        ) to chunkedAppDrawerGridItems
                    }
            }.toMap()

        return GetEblanApplicationInfosByLabelAndTag(
            eblanApplicationInfos = groupedAppDrawerGridItems,
            privateEblanUser = null,
            privateEblanApplicationInfos = emptyList(),
            iconPackFilePaths = iconPackFilePaths,
        )
    }

    /**
     * Combines personal-profile folders and applications according to the folder-first and sort
     * settings.
     */
    private suspend fun buildPersonalAppDrawerGridItems(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
        fuzzySearch: Boolean,
        label: String,
    ): List<AppDrawerGridItem> {
        val folderGridItems = folderEblanApplicationInfos.map {
            it.toAppDrawerGridItem()
        }
        val applicationGridItems = eblanApplicationInfos.map {
            it.toAppDrawerGridItem()
        }

        if (folderFirst) {
            return folderGridItems + applicationGridItems
        }

        if (sortBy != AppDrawerSortBy.Name) {
            return applicationGridItems + folderGridItems
        }

        val labelComparator = compareBy<AppDrawerGridItem, String>(String.CASE_INSENSITIVE_ORDER) {
            it.getLabel()
        }
        val comparator = when (sortOrder) {
            AppDrawerSortOrder.Ascending -> labelComparator
            AppDrawerSortOrder.Descending -> labelComparator.reversed()
        }

        return getItemsByLabel(
            items = applicationGridItems + folderGridItems,
            fuzzySearch = fuzzySearch,
            label = label,
            getLabel = { currentAppDrawerGridItem ->
                currentAppDrawerGridItem.getLabel()
            },
            comparator = comparator,
        )
    }

    /**
     * Selects eligible applications by tag and search query, omitting hidden and folder-contained
     * applications.
     */
    private suspend fun getEblanApplicationInfos(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        excludeTaggedApps: Boolean,
        fuzzySearch: Boolean,
        label: String,
        tagId: Long?,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
    ): List<EblanApplicationInfo> {
        val eblanApplicationInfosByTag = when {
            tagId != null ->
                eblanApplicationInfoRepository.getEblanApplicationInfosByTagId(tagId)

            excludeTaggedApps ->
                eblanApplicationInfoRepository.getEblanApplicationInfosWithoutTag()

            else -> eblanApplicationInfos
        }.filterNot { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.isHidden || currentEblanApplicationInfo.folderId != null
        }

        return getItemsByLabel(
            items = eblanApplicationInfosByTag,
            fuzzySearch = fuzzySearch,
            label = label,
            getLabel = { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
            },
            comparator = getApplicationComparator(
                sortBy = sortBy,
                sortOrder = sortOrder,
            ),
        )
    }

    /** Selects top-level folders for an untagged search and filters them by folder label. */
    private suspend fun getFolderEblanApplicationInfos(
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        fuzzySearch: Boolean,
        label: String,
        tagId: Long?,
    ): List<FolderEblanApplicationInfo> {
        val folderEblanApplicationInfosByTag = if (tagId == null) {
            folderEblanApplicationInfos.filterNot { currentFolderEblanApplicationInfo ->
                currentFolderEblanApplicationInfo.folderId != null
            }
        } else {
            emptyList()
        }

        return getItemsByLabel(
            items = folderEblanApplicationInfosByTag,
            fuzzySearch = fuzzySearch,
            label = label,
            getLabel = { currentFolderEblanApplicationInfo ->
                currentFolderEblanApplicationInfo.label
            },
            comparator = compareBy(String.CASE_INSENSITIVE_ORDER) { currentFolderEblanApplicationInfo ->
                currentFolderEblanApplicationInfo.label
            },
        ).sortedBy { currentFolderEblanApplicationInfo ->
            currentFolderEblanApplicationInfo.index
        }
    }

    /** Builds the application comparator for the selected sort criterion and direction. */
    private fun getApplicationComparator(
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
    ): Comparator<EblanApplicationInfo> {
        val labelComparator =
            compareBy<EblanApplicationInfo, String>(String.CASE_INSENSITIVE_ORDER) {
                it.customLabel ?: it.label
            }

        return when (sortBy) {
            AppDrawerSortBy.Name -> when (sortOrder) {
                AppDrawerSortOrder.Ascending -> labelComparator
                AppDrawerSortOrder.Descending -> labelComparator.reversed()
            }

            AppDrawerSortBy.Installed -> when (sortOrder) {
                AppDrawerSortOrder.Ascending ->
                    compareBy<EblanApplicationInfo> { it.firstInstallTime }
                        .then(labelComparator)

                AppDrawerSortOrder.Descending ->
                    compareByDescending<EblanApplicationInfo> { it.firstInstallTime }
                        .then(labelComparator)
            }

            AppDrawerSortBy.Update -> when (sortOrder) {
                AppDrawerSortOrder.Ascending ->
                    compareBy<EblanApplicationInfo> { it.lastUpdateTime }
                        .then(labelComparator)

                AppDrawerSortOrder.Descending ->
                    compareByDescending<EblanApplicationInfo> { it.lastUpdateTime }
                        .then(labelComparator)
            }
        }
    }

    /**
     * Returns substring matches followed by sufficiently similar fuzzy matches when enabled.
     *
     * @param items The items to search.
     * @param fuzzySearch Whether to include normalized Jaro-Winkler matches.
     * @param label The search query.
     * @param getLabel Extracts the searchable label from an item.
     * @param comparator Orders unfiltered items and exact substring matches.
     * @return Matching items, with exact substring matches ordered before fuzzy matches.
     */
    private suspend fun <T> getItemsByLabel(
        items: List<T>,
        fuzzySearch: Boolean,
        label: String,
        getLabel: (T) -> String,
        comparator: Comparator<T>,
    ): List<T> {
        val query = label.trim()
        if (query.isEmpty()) {
            return items.sortedWith(comparator)
        }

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

    /**
     * Removes diacritics, lowercases text, and optionally strips non-alphanumeric special
     * characters so plain queries match labels containing punctuation such as apostrophes.
     */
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

    private fun AppDrawerGridItem.getLabel(): String = when (val currentData = data) {
        is AppDrawerGridItemData.ApplicationInfo ->
            currentData.eblanApplicationInfo.customLabel ?: currentData.eblanApplicationInfo.label

        is AppDrawerGridItemData.Folder ->
            currentData.folderEblanApplicationInfo.label
    }

    private fun EblanApplicationInfo.toAppDrawerGridItem(): AppDrawerGridItem = AppDrawerGridItem(
        id = "${serialNumber}_$componentName",
        data = AppDrawerGridItemData.ApplicationInfo(this),
    )

    private fun FolderEblanApplicationInfo.toAppDrawerGridItem(): AppDrawerGridItem = AppDrawerGridItem(
        id = id,
        data = AppDrawerGridItemData.Folder(this),
    )

    companion object {
        private val DIACRITICS_REGEX = "\\p{M}+".toRegex()
        private val SPECIAL_CHARS_REGEX = "[^\\p{L}\\p{M}\\p{N}\\s]+".toRegex()
        private val WHITESPACE_REGEX = "\\s+".toRegex()
        private const val SCORE = 0.85
    }
}
