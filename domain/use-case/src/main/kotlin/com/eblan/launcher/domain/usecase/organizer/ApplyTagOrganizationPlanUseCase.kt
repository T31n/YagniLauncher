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
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.application.EblanApplicationInfoTagCrossRef
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagCrossRefRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagRepository
import com.eblan.launcher.domain.repository.FolderGridItemTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Applies an approved tag organization plan atomically to the app drawer. */
class ApplyTagOrganizationPlanUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val eblanApplicationInfoTagRepository: EblanApplicationInfoTagRepository,
    private val eblanApplicationInfoTagCrossRefRepository: EblanApplicationInfoTagCrossRefRepository,
    private val folderGridItemTransaction: FolderGridItemTransaction,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Persists any new tags and inserts tag cross-references for all enabled groups in [appOrganizationPlan].
     *
     * @param appOrganizationPlan The reviewed tag organization plan to apply.
     */
    suspend operator fun invoke(
        appOrganizationPlan: AppOrganizationPlan.Tags,
    ) = withContext(defaultDispatcher) {
        val enabledProposedAppGroups = appOrganizationPlan.groups.filter { currentProposedAppGroup ->
            currentProposedAppGroup.isEnabled && currentProposedAppGroup.apps.isNotEmpty()
        }

        if (enabledProposedAppGroups.isEmpty()) return@withContext

        folderGridItemTransaction.withTransaction {
            val currentApplicationKeys = eblanApplicationInfoRepository.getEblanApplicationInfos()
                .mapTo(mutableSetOf()) { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.componentName to
                        currentEblanApplicationInfo.serialNumber
                }

            val eblanApplicationInfoTags =
                eblanApplicationInfoTagRepository.getEblanApplicationInfoTags()
            val existingTagIds =
                eblanApplicationInfoTags.mapTo(mutableSetOf()) { currentEblanApplicationInfoTag ->
                    currentEblanApplicationInfoTag.id
                }

            var nextTagIndex = eblanApplicationInfoTags
                .maxOfOrNull { currentEblanApplicationInfoTag ->
                    currentEblanApplicationInfoTag.index + 1
                } ?: 0

            val eblanApplicationInfoTagCrossRefs = buildList {
                enabledProposedAppGroups.forEach { currentProposedAppGroup ->
                    val currentApps = currentProposedAppGroup.apps.filter { proposedApp ->
                        (proposedApp.componentName to proposedApp.serialNumber) in
                            currentApplicationKeys
                    }

                    if (currentApps.isEmpty()) return@forEach

                    val tagId = currentProposedAppGroup.existingTagId
                        ?.takeIf { currentExistingTagId ->
                            currentExistingTagId in existingTagIds
                        }
                        ?: eblanApplicationInfoTagRepository.insertEblanApplicationInfoTag(
                            EblanApplicationInfoTag(
                                id = 0L,
                                name = currentProposedAppGroup.name.trim(),
                                index = nextTagIndex++,
                            ),
                        )

                    currentApps.forEach { currentEblanApplicationInfo ->
                        add(
                            EblanApplicationInfoTagCrossRef(
                                componentName = currentEblanApplicationInfo.componentName,
                                serialNumber = currentEblanApplicationInfo.serialNumber,
                                id = tagId,
                            ),
                        )
                    }
                }
            }

            if (eblanApplicationInfoTagCrossRefs.isNotEmpty()) {
                eblanApplicationInfoTagCrossRefRepository.insertEblanApplicationInfoTagCrossRefs(
                    eblanApplicationInfoTagCrossRefs,
                )
            }
        }
    }
}
