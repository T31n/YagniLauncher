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
import com.eblan.launcher.domain.model.launcherapps.EblanUser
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
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import com.eblan.launcher.domain.usecase.util.getApplicationComparator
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

        val eblanApplicationInfosByTag = filterAndSortApplications(
            eblanApplicationInfos = eblanApplicationInfos,
            excludeTaggedApps = appDrawerSettings.excludeTaggedApps,
            tagId = tagId,
            sortBy = appDrawerSettings.appDrawerSortBy,
            sortOrder = appDrawerSettings.appDrawerSortOrder,
        )

        val folderEblanApplicationInfosByTag = getTopLevelSortedFolders(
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
                buildVerticalDrawerLayout(
                    eblanApplicationInfos = eblanApplicationInfosByTag,
                    folderEblanApplicationInfos = folderEblanApplicationInfosByTag,
                    iconPackFilePaths = iconPackFilePaths,
                    sortBy = appDrawerSettings.appDrawerSortBy,
                    sortOrder = appDrawerSettings.appDrawerSortOrder,
                    folderFirst = appDrawerSettings.folderFirst,
                )

            AppDrawerType.Horizontal ->
                buildHorizontalDrawerLayout(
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
    private suspend fun buildVerticalDrawerLayout(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        iconPackFilePaths: Map<String, String?>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
    ): GetEblanApplicationInfosByTag {
        val eblanApplicationInfosByEblanUser = groupApplicationsByUser(
            eblanApplicationInfos = eblanApplicationInfos,
            folderEblanApplicationInfos = folderEblanApplicationInfos,
        )

        val privateEblanUser = eblanApplicationInfosByEblanUser.keys.firstOrNull { currentEblanUser ->
            currentEblanUser.eblanUserType == EblanUserType.Private
        }

        val appDrawerGridItems = eblanApplicationInfosByEblanUser
            .filterKeys { currentEblanUser -> currentEblanUser != privateEblanUser }
            .entries
            .associate { (eblanUser, currentEblanApplicationInfos) ->
                EblanUserPageKey(
                    eblanUser = eblanUser,
                    page = 0,
                ) to buildUserAppDrawerGridItems(
                    eblanUser = eblanUser,
                    eblanApplicationInfos = currentEblanApplicationInfos,
                    folderEblanApplicationInfos = folderEblanApplicationInfos,
                    sortBy = sortBy,
                    sortOrder = sortOrder,
                    folderFirst = folderFirst,
                )
            }

        return GetEblanApplicationInfosByTag(
            eblanApplicationInfos = appDrawerGridItems,
            privateEblanUser = privateEblanUser,
            privateEblanApplicationInfos = privateEblanUser?.let(eblanApplicationInfosByEblanUser::get).orEmpty(),
            iconPackFilePaths = iconPackFilePaths,
        )
    }

    /** Groups horizontal drawer results by user and splits each user's items into pages. */
    private suspend fun buildHorizontalDrawerLayout(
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

        val eblanApplicationInfosByEblanUser = groupApplicationsByUser(
            eblanApplicationInfos = eblanApplicationInfos,
            folderEblanApplicationInfos = folderEblanApplicationInfos,
            hideLockedPrivateEntryPoint = true,
        )

        val groupedAppDrawerGridItems = eblanApplicationInfosByEblanUser
            .flatMap { (eblanUser, currentEblanApplicationInfos) ->
                val appDrawerGridItems = buildUserAppDrawerGridItems(
                    eblanUser = eblanUser,
                    eblanApplicationInfos = currentEblanApplicationInfos,
                    folderEblanApplicationInfos = folderEblanApplicationInfos,
                    sortBy = sortBy,
                    sortOrder = sortOrder,
                    folderFirst = folderFirst,
                )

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

    /** Groups applications by user sorted by serial number, ensuring the personal user exists for folders. */
    private suspend fun groupApplicationsByUser(
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        hideLockedPrivateEntryPoint: Boolean = false,
    ): Map<EblanUser, List<EblanApplicationInfo>> {
        val eblanUsersBySerialNumber = mutableMapOf<Long, EblanUser>()
        val eblanUserComparator = compareBy<EblanUser> { currentEblanUser ->
            currentEblanUser.serialNumber
        }

        val eblanApplicationInfosByEblanUser = eblanApplicationInfos
            .groupBy { currentEblanApplicationInfo ->
                eblanUsersBySerialNumber.getOrPut(currentEblanApplicationInfo.serialNumber) {
                    launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
                }
            }
            .let { eblanApplicationInfosByEblanUserMap ->
                if (hideLockedPrivateEntryPoint) {
                    eblanApplicationInfosByEblanUserMap.filterKeys { currentEblanUser ->
                        !(
                            currentEblanUser.eblanUserType == EblanUserType.Private &&
                                currentEblanUser.isPrivateSpaceEntryPointHidden &&
                                currentEblanUser.isPrivateSpaceLocked
                            )
                    }
                } else {
                    eblanApplicationInfosByEblanUserMap
                }
            }
            .toSortedMap(eblanUserComparator)

        val needsPersonalProfile = folderEblanApplicationInfos.isNotEmpty() &&
            eblanApplicationInfosByEblanUser.keys.none { currentEblanUser ->
                currentEblanUser.eblanUserType == EblanUserType.Personal
            }

        return if (needsPersonalProfile) {
            val personalEblanUser = eblanUsersBySerialNumber.getOrPut(PERSONAL_USER_SERIAL_NUMBER) {
                launcherAppsWrapper.getUser(PERSONAL_USER_SERIAL_NUMBER)
            }
            (eblanApplicationInfosByEblanUser + (personalEblanUser to emptyList())).toSortedMap(eblanUserComparator)
        } else {
            eblanApplicationInfosByEblanUser
        }
    }

    /** Builds the drawer grid items for a user, merging folders into the personal profile. */
    private fun buildUserAppDrawerGridItems(
        eblanUser: EblanUser,
        eblanApplicationInfos: List<EblanApplicationInfo>,
        folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
        sortBy: AppDrawerSortBy,
        sortOrder: AppDrawerSortOrder,
        folderFirst: Boolean,
    ): List<AppDrawerGridItem> = if (eblanUser.eblanUserType == EblanUserType.Personal) {
        buildPersonalAppDrawerGridItems(
            eblanApplicationInfos = eblanApplicationInfos,
            folderEblanApplicationInfos = folderEblanApplicationInfos,
            sortBy = sortBy,
            sortOrder = sortOrder,
            folderFirst = folderFirst,
        )
    } else {
        eblanApplicationInfos.map { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.toAppDrawerGridItem()
        }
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
        val folderAppDrawerGridItems = folderEblanApplicationInfos.map { currentFolderEblanApplicationInfo ->
            currentFolderEblanApplicationInfo.toAppDrawerGridItem()
        }
        val applicationAppDrawerGridItems = eblanApplicationInfos.map { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.toAppDrawerGridItem()
        }

        if (folderFirst) {
            return folderAppDrawerGridItems + applicationAppDrawerGridItems
        }

        if (sortBy != AppDrawerSortBy.Name) {
            return applicationAppDrawerGridItems + folderAppDrawerGridItems
        }

        val labelComparator = compareBy<AppDrawerGridItem, String>(String.CASE_INSENSITIVE_ORDER) { currentAppDrawerGridItem ->
            currentAppDrawerGridItem.getLabel()
        }
        val appDrawerGridItemComparator = when (sortOrder) {
            AppDrawerSortOrder.Ascending -> labelComparator
            AppDrawerSortOrder.Descending -> labelComparator.reversed()
        }

        return (applicationAppDrawerGridItems + folderAppDrawerGridItems).sortedWith(appDrawerGridItemComparator)
    }

    /** Selects eligible applications by tag, omitting hidden and folder-contained applications. */
    private suspend fun filterAndSortApplications(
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
    private fun getTopLevelSortedFolders(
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

    private fun AppDrawerGridItem.getLabel(): String = when (val currentAppDrawerGridItemData = data) {
        is AppDrawerGridItemData.ApplicationInfo ->
            currentAppDrawerGridItemData.eblanApplicationInfo.customLabel
                ?: currentAppDrawerGridItemData.eblanApplicationInfo.label

        is AppDrawerGridItemData.Folder ->
            currentAppDrawerGridItemData.folderEblanApplicationInfo.label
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
