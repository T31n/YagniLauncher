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
package com.eblan.launcher.domain.usecase.organizer

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Clears app drawer tags and/or app drawer folders atomically without uninstalling applications. */
class ClearAppDrawerOrganizationUseCase @Inject constructor(
    private val eblanApplicationInfoTagRepository: EblanApplicationInfoTagRepository,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val folderGridItemTransaction: FolderGridItemTransaction,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Deletes app drawer tags when [clearTags] is true and removes all app drawer folders while
     * restoring contained apps to the top level when [clearFolders] is true.
     */
    suspend operator fun invoke(
        clearTags: Boolean,
        clearFolders: Boolean,
    ) {
        if (!clearTags && !clearFolders) return

        withContext(defaultDispatcher) {
            folderGridItemTransaction.withTransaction {
                if (clearTags) {
                    eblanApplicationInfoTagRepository.deleteAllEblanApplicationInfoTags()
                }

                if (clearFolders) {
                    val updatedEblanApplicationInfos = eblanApplicationInfoRepository
                        .getEblanApplicationInfos()
                        .filter { currentEblanApplicationInfo ->
                            currentEblanApplicationInfo.folderId != null
                        }
                        .map { currentEblanApplicationInfo ->
                            currentEblanApplicationInfo.copy(
                                folderIndex = -1,
                                folderId = null,
                            )
                        }

                    if (updatedEblanApplicationInfos.isNotEmpty()) {
                        eblanApplicationInfoRepository.updateEblanApplicationInfos(
                            updatedEblanApplicationInfos,
                        )
                    }

                    val folderEblanApplicationInfos =
                        folderEblanApplicationInfoRepository.getFolderEblanApplicationInfos()

                    if (folderEblanApplicationInfos.isNotEmpty()) {
                        folderEblanApplicationInfoRepository.deleteFolderEblanApplicationInfos(
                            folderEblanApplicationInfos,
                        )
                    }
                }
            }
        }
    }
}
