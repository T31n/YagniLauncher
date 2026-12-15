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

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import com.eblan.launcher.domain.model.userdata.AiOrganizerSettings
import com.eblan.launcher.domain.repository.AiIconsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Verifies connectivity against the configured BYOK AI image endpoint. */
class TestAiIconsConnectionUseCase @Inject constructor(
    private val aiIconsRepository: AiIconsRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Resolves effective credentials from [aiIconsSettings] (falling back to [aiOrganizerSettings]
     * when credential reuse is enabled) and tests connectivity.
     */
    suspend operator fun invoke(
        aiIconsSettings: AiIconsSettings,
        aiOrganizerSettings: AiOrganizerSettings,
    ): AiConnectionTestResult = withContext(defaultDispatcher) {
        val resolvedAiIconsCredentials = resolveAiIconsCredentials(
            aiIconsSettings = aiIconsSettings,
            aiOrganizerSettings = aiOrganizerSettings,
        )

        if (resolvedAiIconsCredentials.baseUrl.isEmpty() || resolvedAiIconsCredentials.model.isEmpty()) {
            return@withContext AiConnectionTestResult.Failure("Base URL and model are required")
        }

        aiIconsRepository.testConnection(
            baseUrl = resolvedAiIconsCredentials.baseUrl,
            model = resolvedAiIconsCredentials.model,
            apiKey = resolvedAiIconsCredentials.apiKey,
            apiFormat = resolvedAiIconsCredentials.apiFormat,
        )
    }
}
