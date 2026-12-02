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

import com.eblan.launcher.domain.model.application.GetEblanApplicationInfosByLabel
import com.eblan.launcher.domain.model.folder.FolderEblanApplicationInfo

data class UniversalSearchResult(
    val query: String,
    val getEblanApplicationInfosByLabel: GetEblanApplicationInfosByLabel,
    val folderEblanApplicationInfos: List<FolderEblanApplicationInfo>,
    val searchShortcutItems: List<SearchShortcutItem>,
    val searchContactItems: List<SearchContactItem>,
    val searchFileItems: List<SearchFileItem>,
    val searchAndroidSettingItems: List<SearchAndroidSettingItem>,
    val searchWebSuggestionItems: List<SearchWebSuggestionItem>,
)
