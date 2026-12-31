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
package com.eblan.launcher.domain.model.search

import com.eblan.launcher.domain.model.application.EblanApplicationInfo
import com.eblan.launcher.domain.model.launcherapps.EblanUser

data class SearchZeroState(
    val recentEblanApplicationItems: List<RecentSearchApplicationItem>,
    val iconPackFilePaths: Map<String, String?>,
    val searchHistoryItems: List<SearchHistoryItem>,
    val isLoaded: Boolean,
)

data class RecentSearchApplicationItem(
    val eblanUser: EblanUser,
    val eblanApplicationInfo: EblanApplicationInfo,
)
