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
package com.eblan.launcher.domain.model.userdata

data class SearchSettings(
    val enableAppsAndShortcuts: Boolean,
    val enableShortcuts: Boolean,
    val maxAppResults: Int,
    val quickLaunchOnEnter: Boolean,
    val enableWebSuggestions: Boolean,
    val webSearchProviderType: WebSearchProviderType,
    val customWebSearchName: String,
    val customWebSearchUrl: String,
    val customWebSuggestionsUrl: String,
    val maxWebSuggestionResults: Int,
    val webSuggestionTimeoutMillis: Int,
    val enablePeople: Boolean,
    val maxPeopleResults: Int,
    val enableFiles: Boolean,
    val maxFileResults: Int,
    val enableAndroidSettings: Boolean,
    val maxAndroidSettingsResults: Int,
    val enableRecentApps: Boolean,
    val enableSearchHistory: Boolean,
    val maxSearchHistoryItems: Int,
) {
    companion object {
        const val MIN_WEB_SUGGESTION_TIMEOUT_MILLIS = 500
        const val MAX_WEB_SUGGESTION_TIMEOUT_MILLIS = 5_000
        const val DEFAULT_WEB_SUGGESTION_TIMEOUT_MILLIS = 1_500
    }
}
