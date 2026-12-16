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
package com.eblan.launcher.data.repository.impl

import com.eblan.launcher.data.network.aiorganizer.AiOrganizerDataSource
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.organizer.AiOrganizerNetworkResult
import com.eblan.launcher.domain.model.organizer.AppClassificationItem
import com.eblan.launcher.domain.model.organizer.AppOrganizationTarget
import com.eblan.launcher.domain.repository.AiOrganizerRepository
import javax.inject.Inject

internal class DefaultAiOrganizerRepository @Inject constructor(
    private val aiOrganizerDataSource: AiOrganizerDataSource,
) : AiOrganizerRepository {
    override suspend fun organizeApps(
        baseUrl: String,
        model: String,
        apiKey: String,
        userPrompt: String,
        customSystemPrompt: String,
        forcedTarget: AppOrganizationTarget?,
        apps: List<AppClassificationItem>,
        existingTagNames: List<String>,
        existingFolderNames: List<String>,
    ): AiOrganizerNetworkResult = aiOrganizerDataSource.organizeApps(
        baseUrl = baseUrl,
        model = model,
        apiKey = apiKey,
        userPrompt = userPrompt,
        customSystemPrompt = customSystemPrompt,
        forcedTarget = forcedTarget,
        apps = apps,
        existingTagNames = existingTagNames,
        existingFolderNames = existingFolderNames,
    )

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult = aiOrganizerDataSource.testConnection(
        baseUrl = baseUrl,
        model = model,
        apiKey = apiKey,
    )
}
