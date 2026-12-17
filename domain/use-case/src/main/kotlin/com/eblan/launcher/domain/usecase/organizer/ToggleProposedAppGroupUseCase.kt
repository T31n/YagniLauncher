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
import com.eblan.launcher.domain.model.organizer.AppOrganizationPlan
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Toggles a proposed group in an [AppOrganizationPlan] and recomputes [AppOrganizationPlan.uncategorizedApps],
 * [AppOrganizationPlan.enabledGroupsCount], and [AppOrganizationPlan.enabledAppsCount].
 */
class ToggleProposedAppGroupUseCase @Inject constructor(
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        appOrganizationPlan: AppOrganizationPlan,
        groupId: String,
    ): AppOrganizationPlan = withContext(defaultDispatcher) {
        var enabledGroupsCount = 0
        val updatedProposedAppGroups = appOrganizationPlan.groups.map { currentProposedAppGroup ->
            val updatedGroup = if (currentProposedAppGroup.id == groupId) {
                currentProposedAppGroup.copy(isEnabled = !currentProposedAppGroup.isEnabled)
            } else {
                currentProposedAppGroup
            }
            if (updatedGroup.isEnabled) {
                enabledGroupsCount++
            }
            updatedGroup
        }

        val enabledAppKeys = updatedProposedAppGroups
            .asSequence()
            .filter { currentProposedAppGroup -> currentProposedAppGroup.isEnabled }
            .flatMap { currentProposedAppGroup -> currentProposedAppGroup.apps.asSequence() }
            .map { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber
            }
            .toSet()

        val updatedUncategorizedApps = (
            appOrganizationPlan.uncategorizedApps.asSequence() +
                updatedProposedAppGroups.asSequence().flatMap { currentProposedAppGroup ->
                    currentProposedAppGroup.apps.asSequence()
                }
            )
            .distinctBy { currentEblanApplicationInfo ->
                currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber
            }
            .filterNot { currentEblanApplicationInfo ->
                (currentEblanApplicationInfo.componentName to currentEblanApplicationInfo.serialNumber) in
                    enabledAppKeys
            }
            .toList()

        when (appOrganizationPlan) {
            is AppOrganizationPlan.Tags -> appOrganizationPlan.copy(
                groups = updatedProposedAppGroups,
                uncategorizedApps = updatedUncategorizedApps,
                enabledGroupsCount = enabledGroupsCount,
                enabledAppsCount = enabledAppKeys.size,
            )

            is AppOrganizationPlan.Folders -> appOrganizationPlan.copy(
                groups = updatedProposedAppGroups,
                uncategorizedApps = updatedUncategorizedApps,
                enabledGroupsCount = enabledGroupsCount,
                enabledAppsCount = enabledAppKeys.size,
            )
        }
    }
}
