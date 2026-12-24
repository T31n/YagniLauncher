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
package com.eblan.launcher.domain.usecase.folder

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItem
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoGridItemData
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfoPopup
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import com.eblan.launcher.domain.repository.UserDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Deletes a folder tree and clears child application folder links. */
class DeleteFolderEblanApplicationInfoGridItemsUseCase @Inject constructor(
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val userDataRepository: UserDataRepository,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val folderGridItemTransaction: FolderGridItemTransaction,
    private val cleanupFolderEblanApplicationInfosUseCase: CleanupFolderEblanApplicationInfosUseCase,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Removes all descendants of [folderId], restores contained applications to the top level, and
     * deletes the folder.
     *
     * @param folderId The ID of the folder to delete.
     */
    suspend operator fun invoke(
        folderId: String,
    ) = withContext(defaultDispatcher) {
        val userData = userDataRepository.userDataFlow.first()

        folderGridItemTransaction.withTransaction {
            val folderEblanApplicationInfoPopups =
                folderEblanApplicationInfoRepository.getFolderEblanApplicationInfoWrappers()
                    .asPreviewFolderEblanApplicationInfos(
                        maxFolderColumns = userData.folderSettings.maxFolderColumns,
                        maxFolderRows = userData.folderSettings.maxFolderRows,
                    )

            collectDescendantItems(
                folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                folderId = folderId,
                visitedFolderIds = mutableSetOf(),
            ).forEach { currentFolderEblanApplicationInfoGridItem ->
                when (val currentFolderEblanApplicationInfoGridItemData = currentFolderEblanApplicationInfoGridItem.data) {
                    is FolderEblanApplicationInfoGridItemData.ApplicationInfo -> {
                        val eblanApplicationInfos =
                            eblanApplicationInfoRepository.getEblanApplicationInfosByPackageName(
                                serialNumber = currentFolderEblanApplicationInfoGridItemData.serialNumber,
                                packageName = currentFolderEblanApplicationInfoGridItemData.packageName,
                            ).filter { currentEblanApplicationInfo ->
                                currentEblanApplicationInfo.componentName == currentFolderEblanApplicationInfoGridItemData.componentName &&
                                    currentEblanApplicationInfo.folderId != null
                            }.map { currentEblanApplicationInfo ->
                                currentEblanApplicationInfo.copy(
                                    folderIndex = -1,
                                    folderId = null,
                                )
                            }

                        eblanApplicationInfoRepository.updateEblanApplicationInfos(eblanApplicationInfos)
                    }

                    is FolderEblanApplicationInfoGridItemData.Folder -> Unit
                }
            }

            val deletedFolderEblanApplicationInfo =
                folderEblanApplicationInfoRepository.getFolderEblanApplicationInfoById(folderId)

            folderEblanApplicationInfoRepository.deleteFolderEblanApplicationInfoById(folderId)

            if (deletedFolderEblanApplicationInfo?.folderId != null) {
                cleanupFolderEblanApplicationInfosUseCase()
            }
        }
    }

    /** Collects all nested descendants of [folderId] from the preview-folder map. */
    private fun collectDescendantItems(
        folderEblanApplicationInfoPopups: Map<String, FolderEblanApplicationInfoPopup>,
        folderId: String,
        visitedFolderIds: MutableSet<String>,
    ): List<FolderEblanApplicationInfoGridItem> = buildList {
        if (!visitedFolderIds.add(folderId)) return@buildList

        val folderEblanApplicationInfoPopup =
            folderEblanApplicationInfoPopups[folderId] ?: return@buildList

        folderEblanApplicationInfoPopup.folderEblanApplicationInfoGridItems.forEach { currentFolderEblanApplicationInfoGridItem ->
            add(currentFolderEblanApplicationInfoGridItem)

            if (currentFolderEblanApplicationInfoGridItem.data is FolderEblanApplicationInfoGridItemData.Folder) {
                addAll(
                    collectDescendantItems(
                        folderEblanApplicationInfoPopups = folderEblanApplicationInfoPopups,
                        folderId = currentFolderEblanApplicationInfoGridItem.id,
                        visitedFolderIds = visitedFolderIds,
                    ),
                )
            }
        }
    }
}
