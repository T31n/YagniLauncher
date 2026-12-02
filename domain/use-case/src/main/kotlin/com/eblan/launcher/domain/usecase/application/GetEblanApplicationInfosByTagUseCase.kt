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
import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.launcherapps.EblanUserPageKey
import com.eblan.launcher.domain.model.launcherapps.EblanUserType
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder
import com.eblan.launcher.domain.model.userdata.AppDrawerType
import com.eblan.launcher.domain.platform.FileManager
import com.eblan.launcher.domain.platform.IconKeyGenerator
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.UserDataRepository
import com.eblan.launcher.domain.usecase.util.getIconPackFilePaths
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** Produces tag-filtered app-drawer data from application, folder, user, and display settings. */
class GetEblanApplicationInfosByTagUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val userDataRepository: UserDataRepository,
    private val fileManager: FileManager,
    private val iconKeyGenerator: IconKeyGenerator,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Combines the selected tag with repository and user settings to build app-drawer data.
     *
     * @param eblanApplicationInfoTagIdFlow The flow of the selected tag ID, or `null` for no tag.
     * @return A flow of filtered application and folder data in the configured drawer layout.
     */
    operator fun invoke(
        eblanApplicationInfoTagIdFlow: Flow<Long?>,
    ): Flow<GetEblanApplicationInfosByTag> = combine(
        eblanApplicationInfoTagIdFlow,
        launcherAppsWrapper.profileStateFlow,
        userDataRepository.userDataFlow,
        eblanApplicationInfoRepository.eblanApplicationInfosFlow,
        folderEblanApplicationInfoRepository.folderEblanApplicationInfosFlow,
    ) { tagId, _, userData, eblanApplicationInfos, folderEblanApplicationInfos ->
        val iconPackPackageName = userData.generalSettings.iconPackPackageName
        val appDrawerSettings = userData.appDrawerSettings

        val eblanApplicationInfosByTag = getEblanApplicationInfos(
            eblanApplicationInfos = eblanApplicationInfos,
            excludeTaggedApps = appDrawerSettings.excludeTaggedApps,
            tagId = tagId,
            sortBy = appDrawerSettings.appDrawerSortBy,
            sortOrder = appDrawerSettings.appDrawerSortOrder,
        )

        val folderEblanApplicationInfosByTag = getFolderEblanApplicationInfos(
            folderEblanApplicationInfos = folderEblanApplicationInfos,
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
                getVerticalEblanApplicationInfos(
                    eblanApplicationInfos = eblanApplicationInfosByTag,
                    folderEblanApplicationInfos = folderEblanApplicationInfosByTag,
                    iconPackFilePaths = iconPackFilePaths,
                    sortBy = appDrawerSettings.appDrawerSortBy,
                    sortOrder = appDrawerSettings.appDrawerSortOrder,
                    folderFirst = appDrawerSettings.folderFirst,
                )

            AppDrawerType.Horizontal ->
                getHorizontalEblanApplicationInfos(
                    horizontalAppDrawerColumns = appDrawerSettings.horizontalAppDrawerColumns,
                    horizontalAppDrawerRows = appDrawerSettings.horizontalAppDrawerRows,
                    eblanApplicationInfos = eblanApplicationInfosByTag,
                    folderEblanApplicationInfos = folderEblanApplicationInfosByTag,
                    iconPackFilePaths = iconPackFilePaths,
                    sortBy = appDrawerSettings.appDrawerSortBy,
                    sortOrder = appDrawerSettings.appDrawerSortOrder,
                    folderFirst = appDrawerSettings.folderFirst,
                )
        }
    }.flowOn(defaultDispatcher)

    /** Groups vertical drawer contents by user and adds folders to the personal profile. */
    private suspend fun getVerticalEblanApplicationInfos(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
    ): GetEblanApplicationInfosByTag {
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
                    )
                } else {
                    currentEblanApplicationInfos.map {
                        it.toAppDrawerGridItem()
                    }
                }
            }

        return GetEblanApplicationInfosByTag(
            eblanApplicationInfos = appDrawerGridItems,
            privateEblanUser = privateEblanUserPageKey?.eblanUser,
            privateEblanApplicationInfos = groupedUsers[privateEblanUserPageKey].orEmpty(),
            iconPackFilePaths = iconPackFilePaths,
        )
    }

    /** Groups horizontal drawer results by user and splits each user's items into pages. */
    private suspend fun getHorizontalEblanApplicationInfos(
        horizontalAppDrawerColumns: Int,
        horizontalAppDrawerRows: Int,
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
    ): GetEblanApplicationInfosByTag {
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

        return GetEblanApplicationInfosByTag(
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
    private fun buildPersonalAppDrawerGridItems(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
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

        return (applicationGridItems + folderGridItems).sortedWith(comparator)
    }

    /** Selects eligible applications by tag, omitting hidden and folder-contained applications. */
    private suspend fun getEblanApplicationInfos(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        excludeTaggedApps: Boolean,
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

        return eblanApplicationInfosByTag.sortedWith(
            getApplicationComparator(
                sortBy = sortBy,
                sortOrder = sortOrder,
            ),
        )
    }

    /** Selects top-level folders for an untagged drawer view ordered by folder index. */
    private fun getFolderEblanApplicationInfos(
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        tagId: Long?,
    ): List<FolderEblanApplicationInfo> {
        if (tagId != null) return emptyList()

        return folderEblanApplicationInfos
            .filterNot { currentFolderEblanApplicationInfo ->
                currentFolderEblanApplicationInfo.folderId != null
            }
            .sortedWith(
                compareBy<FolderEblanApplicationInfo> { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.index
                }.thenBy(String.CASE_INSENSITIVE_ORDER) { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.label
                },
            )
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
}

/** Builds the application comparator for the selected sort criterion and direction. */
internal fun getApplicationComparator(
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
