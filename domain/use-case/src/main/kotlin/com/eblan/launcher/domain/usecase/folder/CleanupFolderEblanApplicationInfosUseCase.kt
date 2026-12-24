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
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Removes empty app-drawer folders and collapses single-item app-drawer folders into their
 * remaining child.
 */
class CleanupFolderEblanApplicationInfosUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val folderGridItemTransaction: FolderGridItemTransaction,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Deletes empty app-drawer folders and promotes any single remaining application or nested
     * folder to take the collapsed folder's parent and position.
     */
    suspend operator fun invoke() = withContext(defaultDispatcher) {
        folderGridItemTransaction.withTransaction {
            val eblanApplicationInfos =
                eblanApplicationInfoRepository.getEblanApplicationInfos()

            val folderEblanApplicationInfos =
                folderEblanApplicationInfoRepository.getFolderEblanApplicationInfos()

            val folderEblanApplicationInfoCleanupState = FolderEblanApplicationInfoCleanupState(
                eblanApplicationInfosByFolderId = eblanApplicationInfos
                    .groupBy { currentEblanApplicationInfo -> currentEblanApplicationInfo.folderId }
                    .mapValues { (_, currentEblanApplicationInfos) -> currentEblanApplicationInfos.toMutableList() }
                    .toMutableMap(),
                folderEblanApplicationInfosByFolderId = folderEblanApplicationInfos
                    .groupBy { currentFolderEblanApplicationInfo -> currentFolderEblanApplicationInfo.folderId }
                    .mapValues { (_, currentFolderEblanApplicationInfos) -> currentFolderEblanApplicationInfos.toMutableList() }
                    .toMutableMap(),
                eblanApplicationInfosToUpdateByKey = mutableMapOf(),
                folderEblanApplicationInfosToUpdateById = mutableMapOf(),
                folderEblanApplicationInfoIdsToDelete = mutableSetOf(),
                visitedFolderEblanApplicationInfoIds = mutableSetOf(),
            )

            folderEblanApplicationInfos.forEach { currentFolderEblanApplicationInfo ->
                collapseFolderIfNeeded(
                    folderEblanApplicationInfo = currentFolderEblanApplicationInfo,
                    folderEblanApplicationInfoCleanupState = folderEblanApplicationInfoCleanupState,
                )
            }

            if (folderEblanApplicationInfoCleanupState.eblanApplicationInfosToUpdateByKey.isNotEmpty()) {
                eblanApplicationInfoRepository.updateEblanApplicationInfos(
                    folderEblanApplicationInfoCleanupState.eblanApplicationInfosToUpdateByKey.values.toList(),
                )
            }

            if (folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosToUpdateById.isNotEmpty()) {
                folderEblanApplicationInfoRepository.updateFolderEblanApplicationInfos(
                    folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosToUpdateById.values.toList(),
                )
            }

            folderEblanApplicationInfoCleanupState.folderEblanApplicationInfoIdsToDelete.forEach { folderEblanApplicationInfoId ->
                folderEblanApplicationInfoRepository.deleteFolderEblanApplicationInfoById(folderEblanApplicationInfoId)
            }
        }
    }

    private fun collapseFolderIfNeeded(
        folderEblanApplicationInfo: FolderEblanApplicationInfo,
        folderEblanApplicationInfoCleanupState: FolderEblanApplicationInfoCleanupState,
    ) {
        if (!folderEblanApplicationInfoCleanupState.visitedFolderEblanApplicationInfoIds.add(folderEblanApplicationInfo.id)) {
            return
        }

        folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosByFolderId[folderEblanApplicationInfo.id]
            ?.toList()
            .orEmpty()
            .forEach { childFolderEblanApplicationInfo ->
                collapseFolderIfNeeded(
                    folderEblanApplicationInfo = childFolderEblanApplicationInfo,
                    folderEblanApplicationInfoCleanupState = folderEblanApplicationInfoCleanupState,
                )
            }

        val childEblanApplicationInfos =
            folderEblanApplicationInfoCleanupState.eblanApplicationInfosByFolderId[folderEblanApplicationInfo.id].orEmpty()
        val childFolderEblanApplicationInfos =
            folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosByFolderId[folderEblanApplicationInfo.id].orEmpty()

        if (childEblanApplicationInfos.size + childFolderEblanApplicationInfos.size > 1) return

        val targetFolderId = folderEblanApplicationInfo.folderId
        val targetFolderIndex =
            if (targetFolderId == null) -1 else folderEblanApplicationInfo.folderIndex

        folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosByFolderId[targetFolderId]?.removeAll { currentFolderEblanApplicationInfo ->
            currentFolderEblanApplicationInfo.id == folderEblanApplicationInfo.id
        }

        when {
            childEblanApplicationInfos.size == 1 && childFolderEblanApplicationInfos.isEmpty() -> {
                val childEblanApplicationInfo = childEblanApplicationInfos.single()
                val updatedEblanApplicationInfo = childEblanApplicationInfo.copy(
                    folderIndex = targetFolderIndex,
                    folderId = targetFolderId,
                )

                val eblanApplicationInfoKey = EblanApplicationInfoKey(
                    serialNumber = updatedEblanApplicationInfo.serialNumber,
                    componentName = updatedEblanApplicationInfo.componentName,
                )
                folderEblanApplicationInfoCleanupState.eblanApplicationInfosToUpdateByKey[eblanApplicationInfoKey] =
                    updatedEblanApplicationInfo
                folderEblanApplicationInfoCleanupState.eblanApplicationInfosByFolderId
                    .getOrPut(targetFolderId) { mutableListOf() }
                    .add(updatedEblanApplicationInfo)
            }

            childFolderEblanApplicationInfos.size == 1 && childEblanApplicationInfos.isEmpty() -> {
                val childFolderEblanApplicationInfo = childFolderEblanApplicationInfos.single()

                if (childFolderEblanApplicationInfo.id != folderEblanApplicationInfo.id) {
                    val updatedChildFolderEblanApplicationInfo = childFolderEblanApplicationInfo.copy(
                        index = if (targetFolderId == null) {
                            folderEblanApplicationInfo.index
                        } else {
                            childFolderEblanApplicationInfo.index
                        },
                        folderIndex = targetFolderIndex,
                        folderId = targetFolderId,
                    )

                    folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosToUpdateById[updatedChildFolderEblanApplicationInfo.id] =
                        updatedChildFolderEblanApplicationInfo
                    folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosByFolderId
                        .getOrPut(targetFolderId) { mutableListOf() }
                        .add(updatedChildFolderEblanApplicationInfo)
                }
            }
        }

        folderEblanApplicationInfoCleanupState.eblanApplicationInfosByFolderId.remove(folderEblanApplicationInfo.id)
        folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosByFolderId.remove(folderEblanApplicationInfo.id)
        folderEblanApplicationInfoCleanupState.folderEblanApplicationInfosToUpdateById.remove(folderEblanApplicationInfo.id)
        folderEblanApplicationInfoCleanupState.folderEblanApplicationInfoIdsToDelete.add(folderEblanApplicationInfo.id)
    }

    private data class EblanApplicationInfoKey(
        val serialNumber: Long,
        val componentName: String,
    )

    private data class FolderEblanApplicationInfoCleanupState(
        val eblanApplicationInfosByFolderId: MutableMap<String?, MutableList<EblanApplicationInfo>>,
        val folderEblanApplicationInfosByFolderId: MutableMap<String?, MutableList<FolderEblanApplicationInfo>>,
        val eblanApplicationInfosToUpdateByKey: MutableMap<EblanApplicationInfoKey, EblanApplicationInfo>,
        val folderEblanApplicationInfosToUpdateById: MutableMap<String, FolderEblanApplicationInfo>,
        val folderEblanApplicationInfoIdsToDelete: MutableSet<String>,
        val visitedFolderEblanApplicationInfoIds: MutableSet<String>,
    )
}
