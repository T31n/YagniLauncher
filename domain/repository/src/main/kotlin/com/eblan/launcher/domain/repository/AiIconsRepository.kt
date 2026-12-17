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
package com.eblan.launcher.domain.repository

import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.aiicons.AiIcons
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import kotlinx.coroutines.flow.Flow

interface AiIconsRepository {
    val aiIconsFlow: Flow<List<AiIcons>>

    suspend fun getAiIcons(): List<AiIcons>

    suspend fun getAiIconsByName(name: String): AiIcons?

    suspend fun upsertAiIcons(aiIcons: AiIcons): Long

    suspend fun deleteAiIcons(aiIcons: AiIcons)

    suspend fun deleteAiIconsByName(name: String)

    suspend fun generateIcon(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        stylePrompt: String,
        appLabel: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult

    suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ): AiConnectionTestResult
}
