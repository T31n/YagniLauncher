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
package com.eblan.launcher.domain.usecase.application

import com.eblan.launcher.domain.model.application.EblanApplicationInfoGroup
import com.eblan.launcher.domain.model.launcherapps.EblanUser
import com.eblan.launcher.domain.platform.LauncherAppsWrapper

/**
 * Filters items by application label, sorts by user serial number and label, and groups them by
 * user profile and application metadata.
 */
internal suspend fun <T> List<T>.filterAndGroupByUserAndApplication(
    label: String,
    launcherAppsWrapper: LauncherAppsWrapper,
    getSerialNumber: (T) -> Long,
    getPackageName: (T) -> String,
    getApplicationLabel: (T) -> String?,
    getApplicationIcon: (T) -> String?,
): Map<EblanUser, Map<EblanApplicationInfoGroup, List<T>>> {
    val eblanUsersBySerialNumber = mutableMapOf<Long, EblanUser>()

    return filter { currentItem ->
        getApplicationLabel(currentItem)?.contains(
            other = label,
            ignoreCase = true,
        ) == true
    }.sortedWith(
        compareBy(
            { currentItem -> getSerialNumber(currentItem) },
            { currentItem -> getApplicationLabel(currentItem)?.lowercase() },
        ),
    ).groupBy { currentItem ->
        val serialNumber = getSerialNumber(currentItem)
        eblanUsersBySerialNumber.getOrPut(serialNumber) {
            launcherAppsWrapper.getUser(serialNumber)
        }
    }.mapValues { (_, itemsByUser) ->
        itemsByUser.groupBy { currentItem ->
            EblanApplicationInfoGroup(
                serialNumber = getSerialNumber(currentItem),
                packageName = getPackageName(currentItem),
                icon = getApplicationIcon(currentItem),
                label = getApplicationLabel(currentItem),
            )
        }
    }
}
