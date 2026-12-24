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

import com.eblan.launcher.domain.model.application.EblanApplicationInfoTag
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo
import com.eblan.launcher.domain.model.organizer.AppClassificationItem
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.AppOrganizationTarget
import com.eblan.launcher.domain.model.organizer.ProposedAppGroup
import com.eblan.launcher.domain.model.organizer.RawProposedGroup
import kotlin.uuid.Uuid

/** Reconciles raw AI groups against installed apps and existing drawer tags or folders. */
internal fun buildAppOrganizationPlan(
    appOrganizationTarget: AppOrganizationTarget,
    rawProposedGroups: List<RawProposedGroup>,
    appClassificationItems: List<AppClassificationItem>,
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    topLevelFolderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    onlyUnorganized: Boolean,
): AppOrganizationPlan {
    val appClassificationItemById = appClassificationItems.associateBy { currentAppClassificationItem ->
        currentAppClassificationItem.indexId
    }
    val mergedRawProposedGroups = mergeRawProposedGroups(
        rawProposedGroups = rawProposedGroups,
        validIds = appClassificationItemById.keys,
    )

    return when (appOrganizationTarget) {
        AppOrganizationTarget.Tags -> buildTagPlan(
            mergedRawProposedGroups = mergedRawProposedGroups,
            appClassificationItemById = appClassificationItemById,
            appClassificationItems = appClassificationItems,
            eblanApplicationInfoTags = eblanApplicationInfoTags,
            onlyUnorganized = onlyUnorganized,
        )

        AppOrganizationTarget.Folders -> buildFolderPlan(
            mergedRawProposedGroups = mergedRawProposedGroups,
            appClassificationItemById = appClassificationItemById,
            appClassificationItems = appClassificationItems,
            topLevelFolderEblanApplicationInfos = topLevelFolderEblanApplicationInfos,
            onlyUnorganized = onlyUnorganized,
        )
    }
}

private fun mergeRawProposedGroups(
    rawProposedGroups: List<RawProposedGroup>,
    validIds: Set<Int>,
): Collection<Pair<String, LinkedHashSet<Int>>> {
    val mergedByKey = linkedMapOf<String, Pair<String, LinkedHashSet<Int>>>()

    rawProposedGroups.forEach { currentRawProposedGroup ->
        val displayName = currentRawProposedGroup.name.trim()
        if (displayName.isEmpty()) return@forEach

        val normalizedKey = displayName.lowercase()
        val entry = mergedByKey.getOrPut(normalizedKey) {
            displayName to linkedSetOf()
        }

        currentRawProposedGroup.appIds.forEach { currentAppId ->
            if (currentAppId in validIds) {
                entry.second += currentAppId
            }
        }
    }

    return mergedByKey.values
}

private fun buildTagPlan(
    mergedRawProposedGroups: Collection<Pair<String, LinkedHashSet<Int>>>,
    appClassificationItemById: Map<Int, AppClassificationItem>,
    appClassificationItems: List<AppClassificationItem>,
    eblanApplicationInfoTags: List<EblanApplicationInfoTag>,
    onlyUnorganized: Boolean,
): AppOrganizationPlan.Tags {
    val eblanApplicationInfoTagByName = eblanApplicationInfoTags.associateBy { currentEblanApplicationInfoTag ->
        currentEblanApplicationInfoTag.name.trim().lowercase()
    }
    val assignedIds = mutableSetOf<Int>()

    val proposedAppGroups = mergedRawProposedGroups.mapNotNull { (groupName, appIds) ->
        val eblanApplicationInfos = appIds
            .mapNotNull { currentAppId -> appClassificationItemById[currentAppId] }
            .filter { currentAppClassificationItem ->
                !onlyUnorganized || !currentAppClassificationItem.hasTag
            }
            .onEach { currentAppClassificationItem ->
                assignedIds += currentAppClassificationItem.indexId
            }
            .map { currentAppClassificationItem ->
                currentAppClassificationItem.eblanApplicationInfo
            }

        if (eblanApplicationInfos.isEmpty()) return@mapNotNull null

        val eblanApplicationInfoTag = eblanApplicationInfoTagByName[groupName.lowercase()]

        ProposedAppGroup(
            id = Uuid.random().toHexString(),
            name = eblanApplicationInfoTag?.name ?: groupName,
            existingTagId = eblanApplicationInfoTag?.id,
            existingFolderId = null,
            isEnabled = true,
            apps = eblanApplicationInfos,
        )
    }

    val uncategorizedEblanApplicationInfos = appClassificationItems
        .filter { currentAppClassificationItem ->
            (!onlyUnorganized || !currentAppClassificationItem.hasTag) &&
                currentAppClassificationItem.indexId !in assignedIds
        }
        .map { currentAppClassificationItem ->
            currentAppClassificationItem.eblanApplicationInfo
        }

    return AppOrganizationPlan.Tags(
        groups = proposedAppGroups,
        uncategorizedApps = uncategorizedEblanApplicationInfos,
        enabledGroupsCount = proposedAppGroups.size,
        enabledAppsCount = assignedIds.size,
    )
}

private fun buildFolderPlan(
    mergedRawProposedGroups: Collection<Pair<String, LinkedHashSet<Int>>>,
    appClassificationItemById: Map<Int, AppClassificationItem>,
    appClassificationItems: List<AppClassificationItem>,
    topLevelFolderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    onlyUnorganized: Boolean,
): AppOrganizationPlan.Folders {
    val folderEblanApplicationInfoByLabel = topLevelFolderEblanApplicationInfos.associateBy { currentFolderEblanApplicationInfo ->
        currentFolderEblanApplicationInfo.label.trim().lowercase()
    }
    val assignedIds = mutableSetOf<Int>()

    val proposedAppGroups = mergedRawProposedGroups.mapNotNull { (groupName, appIds) ->
        val eblanApplicationInfos = appIds
            .mapNotNull { currentAppId -> appClassificationItemById[currentAppId] }
            .filter { currentAppClassificationItem ->
                currentAppClassificationItem.isPersonalProfile &&
                    (!onlyUnorganized || !currentAppClassificationItem.inFolder) &&
                    assignedIds.add(currentAppClassificationItem.indexId)
            }
            .map { currentAppClassificationItem ->
                currentAppClassificationItem.eblanApplicationInfo
            }

        if (eblanApplicationInfos.isEmpty()) return@mapNotNull null

        val folderEblanApplicationInfo = folderEblanApplicationInfoByLabel[groupName.lowercase()]

        ProposedAppGroup(
            id = Uuid.random().toHexString(),
            name = folderEblanApplicationInfo?.label ?: groupName,
            existingFolderId = folderEblanApplicationInfo?.id,
            existingTagId = null,
            isEnabled = true,
            apps = eblanApplicationInfos,
        )
    }

    val uncategorizedEblanApplicationInfos = appClassificationItems
        .filter { currentAppClassificationItem ->
            currentAppClassificationItem.isPersonalProfile &&
                (!onlyUnorganized || !currentAppClassificationItem.inFolder) &&
                currentAppClassificationItem.indexId !in assignedIds
        }
        .map { currentAppClassificationItem ->
            currentAppClassificationItem.eblanApplicationInfo
        }

    return AppOrganizationPlan.Folders(
        groups = proposedAppGroups,
        uncategorizedApps = uncategorizedEblanApplicationInfos,
        enabledGroupsCount = proposedAppGroups.size,
        enabledAppsCount = assignedIds.size,
    )
}
