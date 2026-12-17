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
package com.eblan.launcher.domain.model.organizer

import com.eblan.launcher.domain.model.application.EblanApplicationInfo

sealed interface AppOrganizationPlan {
    val groups: List<ProposedAppGroup>
    val uncategorizedApps: List<EblanApplicationInfo>
    val enabledGroupsCount: Int
    val enabledAppsCount: Int

    data class Tags(
        override val groups: List<ProposedAppGroup>,
        override val uncategorizedApps: List<EblanApplicationInfo>,
        override val enabledGroupsCount: Int = groups.size,
        override val enabledAppsCount: Int = 0,
    ) : AppOrganizationPlan

    data class Folders(
        override val groups: List<ProposedAppGroup>,
        override val uncategorizedApps: List<EblanApplicationInfo>,
        override val enabledGroupsCount: Int = groups.size,
        override val enabledAppsCount: Int = 0,
    ) : AppOrganizationPlan
}
