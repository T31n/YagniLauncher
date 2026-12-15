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
import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.uuid.Uuid

/** Applies an approved folder organization plan atomically to personal-profile drawer applications. */
class ApplyFolderOrganizationPlanUseCase @Inject constructor(
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val folderGridItemTransaction: FolderGridItemTransaction,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Creates any new top-level drawer folders and updates folder assignments for all enabled groups
     * in [appOrganizationPlan].
     *
     * @param appOrganizationPlan The reviewed folder organization plan to apply.
     */
    suspend operator fun invoke(
        appOrganizationPlan: AppOrganizationPlan.Folders,
    ) = withContext(defaultDispatcher) {
        val enabledProposedAppGroups = appOrganizationPlan.groups.filter { currentProposedAppGroup ->
            currentProposedAppGroup.isEnabled && currentProposedAppGroup.apps.isNotEmpty()
        }

        if (enabledProposedAppGroups.isEmpty()) return@withContext

        folderGridItemTransaction.withTransaction {
            val folderEblanApplicationInfos =
                folderEblanApplicationInfoRepository.getFolderEblanApplicationInfos()
            val existingFolderIds =
                folderEblanApplicationInfos.mapTo(mutableSetOf()) { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.id
                }
            val eblanApplicationInfos = eblanApplicationInfoRepository.getEblanApplicationInfos()
            val currentEblanApplicationInfosByKey =
                eblanApplicationInfos.associateBy { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.componentName to
                        currentEblanApplicationInfo.serialNumber
                }

            var nextFolderOrderIndex = folderEblanApplicationInfos
                .filter { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.folderId == null
                }
                .maxOfOrNull { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.index + 1
                } ?: 0

            val newFolderEblanApplicationInfos = mutableListOf<FolderEblanApplicationInfo>()
            val updatedEblanApplicationInfos = mutableListOf<EblanApplicationInfo>()

            enabledProposedAppGroups.forEach { currentProposedAppGroup ->
                val currentEblanApplicationInfos =
                    currentProposedAppGroup.apps.mapNotNull { proposedEblanApplicationInfo ->
                        currentEblanApplicationInfosByKey[
                            proposedEblanApplicationInfo.componentName to
                                proposedEblanApplicationInfo.serialNumber,
                        ]
                    }

                if (currentEblanApplicationInfos.isEmpty()) return@forEach

                val folderId = currentProposedAppGroup.existingFolderId
                    ?.takeIf { currentExistingFolderId ->
                        currentExistingFolderId in existingFolderIds
                    }
                    ?: Uuid.random().toHexString().also { currentFolderId ->
                        newFolderEblanApplicationInfos += FolderEblanApplicationInfo(
                            id = currentFolderId,
                            icon = null,
                            label = currentProposedAppGroup.name.trim(),
                            index = nextFolderOrderIndex++,
                            folderIndex = 0,
                            folderId = null,
                        )
                    }

                val maxApplicationIndex = eblanApplicationInfos
                    .asSequence()
                    .filter { currentEblanApplicationInfo ->
                        currentEblanApplicationInfo.folderId == folderId
                    }
                    .maxOfOrNull { currentEblanApplicationInfo ->
                        currentEblanApplicationInfo.folderIndex + 1
                    } ?: 0

                val maxSubFolderIndex = folderEblanApplicationInfos
                    .asSequence()
                    .filter { currentFolderEblanApplicationInfo ->
                        currentFolderEblanApplicationInfo.folderId == folderId
                    }
                    .maxOfOrNull { currentFolderEblanApplicationInfo ->
                        currentFolderEblanApplicationInfo.folderIndex + 1
                    } ?: 0

                val startIndex = maxOf(maxApplicationIndex, maxSubFolderIndex)

                currentEblanApplicationInfos.forEachIndexed { index, currentEblanApplicationInfo ->
                    updatedEblanApplicationInfos += currentEblanApplicationInfo.copy(
                        folderId = folderId,
                        folderIndex = startIndex + index,
                    )
                }
            }

            if (newFolderEblanApplicationInfos.isNotEmpty()) {
                folderEblanApplicationInfoRepository.upsertFolderEblanApplicationInfos(
                    newFolderEblanApplicationInfos,
                )
            }

            if (updatedEblanApplicationInfos.isNotEmpty()) {
                eblanApplicationInfoRepository.updateEblanApplicationInfos(
                    updatedEblanApplicationInfos,
                )
            }
        }
    }
}
