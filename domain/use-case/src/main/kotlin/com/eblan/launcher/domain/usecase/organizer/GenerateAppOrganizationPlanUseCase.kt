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
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.model.organizer.AiOrganizerNetworkResult
import com.eblan.launcher.domain.model.organizer.AppClassificationItem
import com.eblan.launcher.domain.model.organizer.AppOrganizationTarget
import com.eblan.launcher.domain.model.organizer.GenerateOrganizationPlanResult
import com.eblan.launcher.domain.model.organizer.RawProposedGroup
import com.eblan.launcher.domain.platform.LauncherAppsWrapper
import com.eblan.launcher.domain.repository.AiOrganizerRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagCrossRefRepository
import com.eblan.launcher.domain.repository.EblanApplicationInfoTagRepository
import com.eblan.launcher.domain.repository.FolderEblanApplicationInfoRepository
import com.eblan.launcher.domain.usecase.util.PERSONAL_USER_SERIAL_NUMBER
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Generates a validated, reviewable app-drawer organization plan using the configured BYOK AI endpoint. */
class GenerateAppOrganizationPlanUseCase @Inject constructor(
    private val eblanApplicationInfoRepository: EblanApplicationInfoRepository,
    private val eblanApplicationInfoTagRepository: EblanApplicationInfoTagRepository,
    private val eblanApplicationInfoTagCrossRefRepository: EblanApplicationInfoTagCrossRefRepository,
    private val folderEblanApplicationInfoRepository: FolderEblanApplicationInfoRepository,
    private val launcherAppsWrapper: LauncherAppsWrapper,
    private val aiOrganizerRepository: AiOrganizerRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Collects visible applications, queries the AI provider in chunks, and reconciles the output
     * into either a tag or folder plan.
     */
    suspend operator fun invoke(
        baseUrl: String,
        model: String,
        apiKey: String,
        customSystemPrompt: String,
        prompt: String,
        onlyUnorganized: Boolean,
        reuseExistingGroups: Boolean,
        onBatchProgress: (currentBatch: Int, totalBatches: Int) -> Unit = { _, _ -> },
    ): GenerateOrganizationPlanResult = withContext(defaultDispatcher) {
        require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
        require(baseUrl == baseUrl.trim()) {
            "baseUrl must already be sanitized"
        }
        require(model.isNotBlank()) { "model must not be blank" }
        require(model == model.trim()) {
            "model must already be sanitized"
        }
        require(apiKey == apiKey.trim()) {
            "apiKey must already be sanitized"
        }
        require(prompt.isNotBlank()) { "prompt must not be blank" }
        require(prompt == prompt.trim()) { "prompt must already be sanitized" }
        require(
            customSystemPrompt == customSystemPrompt.trim(),
        ) { "customSystemPrompt must already be sanitized" }

        val usersBySerialNumber = mutableMapOf<Long, EblanUser>()
        val visibleEblanApplicationInfos = eblanApplicationInfoRepository.getEblanApplicationInfos()
            .filter { currentEblanApplicationInfo ->
                if (currentEblanApplicationInfo.isHidden) {
                    return@filter false
                }

                val eblanUser = usersBySerialNumber.getOrPut(
                    currentEblanApplicationInfo.serialNumber,
                ) {
                    launcherAppsWrapper.getUser(currentEblanApplicationInfo.serialNumber)
                }

                !eblanUser.isPrivateSpaceLocked
            }

        if (visibleEblanApplicationInfos.isEmpty()) {
            return@withContext GenerateOrganizationPlanResult.NoEligibleApps
        }

        val eblanApplicationInfoTags = if (reuseExistingGroups) {
            eblanApplicationInfoTagRepository.getEblanApplicationInfoTags()
        } else {
            emptyList()
        }
        val taggedEblanApplicationInfoKeys = eblanApplicationInfoTagCrossRefRepository
            .getEblanApplicationInfoTagCrossRefs()
            .mapTo(mutableSetOf()) { currentEblanApplicationInfoTagCrossRef ->
                currentEblanApplicationInfoTagCrossRef.serialNumber to currentEblanApplicationInfoTagCrossRef.componentName
            }

        val topLevelFolderEblanApplicationInfos = if (reuseExistingGroups) {
            folderEblanApplicationInfoRepository
                .getFolderEblanApplicationInfos()
                .filter { currentFolderEblanApplicationInfo ->
                    currentFolderEblanApplicationInfo.folderId == null
                }
        } else {
            emptyList()
        }

        val appClassificationItems = visibleEblanApplicationInfos
            .mapIndexed { index, currentEblanApplicationInfo ->
                AppClassificationItem(
                    indexId = index,
                    eblanApplicationInfo = currentEblanApplicationInfo,
                    label = currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label,
                    isPersonalProfile = currentEblanApplicationInfo.serialNumber == PERSONAL_USER_SERIAL_NUMBER,
                    hasTag = (currentEblanApplicationInfo.serialNumber to currentEblanApplicationInfo.componentName) in taggedEblanApplicationInfoKeys,
                    inFolder = currentEblanApplicationInfo.folderId != null,
                )
            }
            .filter { currentAppClassificationItem ->
                !onlyUnorganized || !currentAppClassificationItem.hasTag || !currentAppClassificationItem.inFolder
            }

        if (appClassificationItems.isEmpty()) {
            return@withContext GenerateOrganizationPlanResult.NoEligibleApps
        }

        val existingTagNames = eblanApplicationInfoTags.map { currentEblanApplicationInfoTag ->
            currentEblanApplicationInfoTag.name
        }

        val existingFolderNames = topLevelFolderEblanApplicationInfos.map { currentFolderEblanApplicationInfo ->
            currentFolderEblanApplicationInfo.label
        }

        val appClassificationItemChunks = appClassificationItems.chunked(BATCH_SIZE)
        var resolvedAppOrganizationTarget: AppOrganizationTarget? = null
        val collectedRawProposedGroups = mutableListOf<RawProposedGroup>()
        val carriedGroupNames = linkedSetOf<String>()

        appClassificationItemChunks.forEachIndexed { batchIndex, currentAppClassificationItemChunk ->
            onBatchProgress(batchIndex + 1, appClassificationItemChunks.size)

            val unlockedChunk = filterUnlockedItems(currentAppClassificationItemChunk)
            if (unlockedChunk.isEmpty()) return@forEachIndexed

            val aiOrganizerNetworkResult = aiOrganizerRepository.organizeApps(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                userPrompt = prompt,
                customSystemPrompt = customSystemPrompt,
                forcedTarget = resolvedAppOrganizationTarget,
                apps = unlockedChunk,
                existingTagNames = (existingTagNames + carriedGroupNames).distinct(),
                existingFolderNames = (existingFolderNames + carriedGroupNames).distinct(),
            )

            when (aiOrganizerNetworkResult) {
                is AiOrganizerNetworkResult.Failure -> {
                    return@withContext GenerateOrganizationPlanResult.Failure(aiOrganizerNetworkResult.message)
                }

                is AiOrganizerNetworkResult.Success -> {
                    resolvedAppOrganizationTarget = resolvedAppOrganizationTarget
                        ?: aiOrganizerNetworkResult.result.target
                    collectedRawProposedGroups += aiOrganizerNetworkResult.result.groups
                    aiOrganizerNetworkResult.result.groups
                        .map { currentRawProposedGroup -> currentRawProposedGroup.name.trim() }
                        .filter { currentGroupName -> currentGroupName.isNotEmpty() }
                        .forEach { currentGroupName -> carriedGroupNames += currentGroupName }
                }
            }
        }

        val unlockedAppClassificationItems = filterUnlockedItems(appClassificationItems)
        val finalAppOrganizationTarget = resolvedAppOrganizationTarget ?: AppOrganizationTarget.Tags
        val appOrganizationPlan = buildAppOrganizationPlan(
            appOrganizationTarget = finalAppOrganizationTarget,
            rawProposedGroups = collectedRawProposedGroups,
            appClassificationItems = unlockedAppClassificationItems,
            eblanApplicationInfoTags = eblanApplicationInfoTags,
            topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
            onlyUnorganized = onlyUnorganized,
        )

        if (appOrganizationPlan.groups.isEmpty()) {
            GenerateOrganizationPlanResult.NoEligibleApps
        } else {
            GenerateOrganizationPlanResult.Success(appOrganizationPlan)
        }
    }

    private suspend fun filterUnlockedItems(
        appClassificationItems: List<AppClassificationItem>,
    ): List<AppClassificationItem> {
        val usersBySerialNumber = mutableMapOf<Long, EblanUser>()
        return appClassificationItems.filter { currentAppClassificationItem ->
            val eblanUser = usersBySerialNumber.getOrPut(
                currentAppClassificationItem.eblanApplicationInfo.serialNumber,
            ) {
                launcherAppsWrapper.getUser(
                    currentAppClassificationItem.eblanApplicationInfo.serialNumber,
                )
            }

            !eblanUser.isPrivateSpaceLocked
        }
    }

    private companion object {
        const val BATCH_SIZE = 70
    }
}
