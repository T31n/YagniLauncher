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

import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.organizer.AppClassificationItem
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import com.eblan.launcher.domain.model.organizer.AppOrganizationTarget
import com.eblan.launcher.domain.model.organizer.ProposedAppGroup
import com.eblan.launcher.domain.model.organizer.RawProposedGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToggleProposedAppGroupUseCaseTest {
    private val toggleProposedAppGroupUseCase = ToggleProposedAppGroupUseCase(
        defaultDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `toggling tag group updates counts and moves only orphaned apps to uncategorized`() = runTest {
        val alpha = eblanApplicationInfo("com.app.a/.Main", "Alpha")
        val shared = eblanApplicationInfo("com.app.b/.Main", "Beta")
        val gamma = eblanApplicationInfo("com.app.c/.Main", "Gamma")
        val uncategorized = eblanApplicationInfo("com.app.d/.Main", "Delta")

        val initialPlan = AppOrganizationPlan.Tags(
            groups = listOf(
                ProposedAppGroup(id = "g1", name = "Social", apps = listOf(alpha, shared)),
                ProposedAppGroup(id = "g2", name = "Work", apps = listOf(shared, gamma)),
            ),
            uncategorizedApps = listOf(uncategorized),
            enabledGroupsCount = 2,
            enabledAppsCount = 3,
        )

        val afterDisableFirst = toggleProposedAppGroupUseCase(initialPlan, "g1")
        assertTrue(afterDisableFirst is AppOrganizationPlan.Tags)
        assertFalse(afterDisableFirst.groups.first { it.id == "g1" }.isEnabled)
        assertTrue(afterDisableFirst.groups.first { it.id == "g2" }.isEnabled)
        assertEquals(1, afterDisableFirst.enabledGroupsCount)
        assertEquals(2, afterDisableFirst.enabledAppsCount)
        assertEquals(
            listOf(uncategorized.componentName, alpha.componentName),
            afterDisableFirst.uncategorizedApps.map(EblanApplicationInfo::componentName),
        )

        val afterDisableSecond = toggleProposedAppGroupUseCase(afterDisableFirst, "g2")
        assertEquals(0, afterDisableSecond.enabledGroupsCount)
        assertEquals(0, afterDisableSecond.enabledAppsCount)
        assertEquals(
            setOf(
                uncategorized.componentName,
                alpha.componentName,
                shared.componentName,
                gamma.componentName,
            ),
            afterDisableSecond.uncategorizedApps.map(EblanApplicationInfo::componentName).toSet(),
        )

        val afterReEnableFirst = toggleProposedAppGroupUseCase(afterDisableSecond, "g1")
        assertEquals(1, afterReEnableFirst.enabledGroupsCount)
        assertEquals(2, afterReEnableFirst.enabledAppsCount)
        assertEquals(
            setOf(uncategorized.componentName, gamma.componentName),
            afterReEnableFirst.uncategorizedApps.map(EblanApplicationInfo::componentName).toSet(),
        )
    }

    @Test
    fun `toggling folder group preserves Folders plan type and updates counts`() = runTest {
        val alpha = eblanApplicationInfo("com.app.a/.Main", "Alpha")
        val beta = eblanApplicationInfo("com.app.b/.Main", "Beta")

        val initialPlan = AppOrganizationPlan.Folders(
            groups = listOf(
                ProposedAppGroup(id = "f1", name = "Tools", apps = listOf(alpha)),
                ProposedAppGroup(id = "f2", name = "Media", apps = listOf(beta)),
            ),
            uncategorizedApps = emptyList(),
            enabledGroupsCount = 2,
            enabledAppsCount = 2,
        )

        val updated = toggleProposedAppGroupUseCase(initialPlan, "f1")
        assertTrue(updated is AppOrganizationPlan.Folders)
        assertEquals(1, updated.enabledGroupsCount)
        assertEquals(1, updated.enabledAppsCount)
        assertEquals(listOf(alpha), updated.uncategorizedApps)
    }

    @Test
    fun `buildAppOrganizationPlan populates enabled group and distinct app counts`() {
        val alpha = eblanApplicationInfo("com.app.a/.Main", "Alpha")
        val beta = eblanApplicationInfo("com.app.b/.Main", "Beta")
        val gamma = eblanApplicationInfo("com.app.c/.Main", "Gamma")

        val items = listOf(
            AppClassificationItem(
                indexId = 0,
                eblanApplicationInfo = alpha,
                label = "Alpha",
                isPersonalProfile = true,
                hasTag = false,
                inFolder = false,
            ),
            AppClassificationItem(
                indexId = 1,
                eblanApplicationInfo = beta,
                label = "Beta",
                isPersonalProfile = true,
                hasTag = false,
                inFolder = false,
            ),
            AppClassificationItem(
                indexId = 2,
                eblanApplicationInfo = gamma,
                label = "Gamma",
                isPersonalProfile = true,
                hasTag = false,
                inFolder = false,
            ),
        )

        val tagsPlan = buildAppOrganizationPlan(
            appOrganizationTarget = AppOrganizationTarget.Tags,
            rawProposedGroups = listOf(
                RawProposedGroup(name = "Social", appIds = listOf(0, 1)),
                RawProposedGroup(name = "Work", appIds = listOf(1)),
            ),
            appClassificationItems = items,
            eblanApplicationInfoTags = emptyList(),
            topLevelFolderEblanApplicationInfos = emptyList(),
            onlyUnorganized = false,
        )

        assertEquals(2, tagsPlan.enabledGroupsCount)
        assertEquals(2, tagsPlan.enabledAppsCount)
        assertEquals(listOf(gamma), tagsPlan.uncategorizedApps)

        val foldersPlan = buildAppOrganizationPlan(
            appOrganizationTarget = AppOrganizationTarget.Folders,
            rawProposedGroups = listOf(
                RawProposedGroup(name = "Social", appIds = listOf(0, 1)),
                RawProposedGroup(name = "Work", appIds = listOf(1, 2)),
            ),
            appClassificationItems = items,
            eblanApplicationInfoTags = emptyList(),
            topLevelFolderEblanApplicationInfos = emptyList(),
            onlyUnorganized = false,
        )

        assertEquals(2, foldersPlan.enabledGroupsCount)
        assertEquals(3, foldersPlan.enabledAppsCount)
        assertTrue(foldersPlan.uncategorizedApps.isEmpty())
    }

    private fun eblanApplicationInfo(
        componentName: String,
        label: String,
        serialNumber: Long = 0L,
    ): EblanApplicationInfo = EblanApplicationInfo(
        componentName = componentName,
        serialNumber = serialNumber,
        packageName = componentName.substringBefore('/'),
        icon = null,
        label = label,
        customIcon = null,
        customLabel = null,
        isHidden = false,
        firstInstallTime = 0L,
        lastUpdateTime = 0L,
        flags = 0,
        folderIndex = 0,
        folderId = null,
    )
}
