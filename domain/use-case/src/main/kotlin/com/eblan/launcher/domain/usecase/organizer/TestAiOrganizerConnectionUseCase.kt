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
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.repository.AiOrganizerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Verifies connectivity against the configured BYOK AI endpoint. */
class TestAiOrganizerConnectionUseCase @Inject constructor(
    private val aiOrganizerRepository: AiOrganizerRepository,
    @param:Dispatcher(EblanDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher,
) {
    /**
     * Validates required fields and sends a minimal request to [baseUrl] using [model] and [apiKey].
     */
    suspend operator fun invoke(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult = withContext(defaultDispatcher) {
        if (baseUrl.isBlank() || model.isBlank()) {
            return@withContext AiConnectionTestResult.Failure("Base URL and model are required")
        }

        aiOrganizerRepository.testConnection(
            baseUrl = baseUrl.trim(),
            model = model.trim(),
            apiKey = apiKey.trim(),
        )
    }
}
