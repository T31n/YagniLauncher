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
package com.eblan.launcher.domain.usecase.aiicons

import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings

internal data class ResolvedAiIconsCredentials(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val apiFormat: AiImageApiFormat,
)

internal fun resolveAiIconsCredentials(
    aiIconsSettings: AiIconsSettings,
    aiOrganizerSettings: AiOrganizerSettings,
): ResolvedAiIconsCredentials {
    val baseUrl = if (aiIconsSettings.useOrganizerCredentials) {
        aiOrganizerSettings.baseUrl
    } else {
        aiIconsSettings.baseUrl
    }.trim()

    val apiKey = if (aiIconsSettings.useOrganizerCredentials) {
        aiOrganizerSettings.apiKey
    } else {
        aiIconsSettings.apiKey
    }.trim()

    val model = aiIconsSettings.model.trim().ifEmpty {
        if (aiIconsSettings.useOrganizerCredentials) {
            aiOrganizerSettings.model.trim()
        } else {
            ""
        }
    }

    return ResolvedAiIconsCredentials(
        baseUrl = baseUrl,
        model = model,
        apiKey = apiKey,
        apiFormat = aiIconsSettings.apiFormat,
    )
}
