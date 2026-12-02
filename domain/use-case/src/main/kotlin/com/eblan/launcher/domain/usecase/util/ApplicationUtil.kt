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
package com.eblan.launcher.domain.usecase.util

import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.userdata.AppDrawerSortBy
import com.eblan.launcher.domain.model.userdata.AppDrawerSortOrder

/** Builds the application comparator for the selected sort criterion and direction. */
internal fun getApplicationComparator(
    sortBy: AppDrawerSortBy,
    sortOrder: AppDrawerSortOrder,
): Comparator<EblanApplicationInfo> {
    val labelComparator =
        compareBy<EblanApplicationInfo, String>(String.CASE_INSENSITIVE_ORDER) { currentEblanApplicationInfo ->
            currentEblanApplicationInfo.customLabel ?: currentEblanApplicationInfo.label
        }

    return when (sortBy) {
        AppDrawerSortBy.Name -> when (sortOrder) {
            AppDrawerSortOrder.Ascending -> labelComparator
            AppDrawerSortOrder.Descending -> labelComparator.reversed()
        }

        AppDrawerSortBy.Installed -> when (sortOrder) {
            AppDrawerSortOrder.Ascending ->
                compareBy<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.firstInstallTime
                }.then(labelComparator)

            AppDrawerSortOrder.Descending ->
                compareByDescending<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.firstInstallTime
                }.then(labelComparator)
        }

        AppDrawerSortBy.Update -> when (sortOrder) {
            AppDrawerSortOrder.Ascending ->
                compareBy<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.lastUpdateTime
                }.then(labelComparator)

            AppDrawerSortOrder.Descending ->
                compareByDescending<EblanApplicationInfo> { currentEblanApplicationInfo ->
                    currentEblanApplicationInfo.lastUpdateTime
                }.then(labelComparator)
        }
    }
}
