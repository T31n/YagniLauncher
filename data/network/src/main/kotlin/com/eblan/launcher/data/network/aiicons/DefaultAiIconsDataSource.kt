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
package com.eblan.launcher.data.network.aiicons

import com.eblan.launcher.data.network.aiicons.client.AiIconsApiClient
import com.eblan.launcher.data.network.aiicons.client.AiIconsHttpClient
import com.eblan.launcher.data.network.aiicons.client.ChatCompletionsAiIconsClient
import com.eblan.launcher.data.network.aiicons.client.GeminiAiIconsClient
import com.eblan.launcher.data.network.aiicons.client.OpenAiImageEditsAiIconsClient
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

internal class DefaultAiIconsDataSource(
    private val promptTemplate: String,
    private val messages: AiIconsNetworkMessages,
    okHttpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
    generateCallTimeoutMillis: Long,
    downloadCallTimeoutMillis: Long,
    private val testCallTimeoutMillis: Long,
    imageValidator: (ByteArray) -> Boolean,
) : AiIconsDataSource {
    private val httpClient = AiIconsHttpClient(
        messages = messages,
        okHttpClient = okHttpClient,
        generateCallTimeoutMillis = generateCallTimeoutMillis,
        downloadCallTimeoutMillis = downloadCallTimeoutMillis,
        testCallTimeoutMillis = testCallTimeoutMillis,
    )

    private val imageResolver = AiIconsImageResolver(
        messages = messages,
        httpClient = httpClient,
        imageValidator = imageValidator,
    )

    private val chatCompletionsClient = ChatCompletionsAiIconsClient(
        messages = messages,
        httpClient = httpClient,
        imageResolver = imageResolver,
    )

    private val openAiImageEditsClient = OpenAiImageEditsAiIconsClient(
        messages = messages,
        httpClient = httpClient,
        imageResolver = imageResolver,
    )

    private val geminiClient = GeminiAiIconsClient(
        messages = messages,
        httpClient = httpClient,
        imageResolver = imageResolver,
    )

    override suspend fun generateIcon(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        stylePrompt: String,
        appLabel: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult = withContext(ioDispatcher) {
        clientFor(apiFormat).generateIcon(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            prompt = buildPrompt(
                appLabel = appLabel,
                stylePrompt = stylePrompt,
            ),
            sourceIconBytes = sourceIconBytes,
        )
    }

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ): AiConnectionTestResult = withContext(ioDispatcher) {
        withTimeoutOrNull(testCallTimeoutMillis.milliseconds) {
            clientFor(apiFormat).testConnection(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
            )
        } ?: AiConnectionTestResult.Failure(messages.requestTimedOut())
    }

    private fun clientFor(apiFormat: AiImageApiFormat): AiIconsApiClient = when (apiFormat) {
        AiImageApiFormat.ChatCompletions -> chatCompletionsClient
        AiImageApiFormat.OpenAiImageEdits -> openAiImageEditsClient
        AiImageApiFormat.Gemini -> geminiClient
    }

    private fun buildPrompt(
        appLabel: String,
        stylePrompt: String,
    ): String = String.format(Locale.US, promptTemplate, appLabel, stylePrompt)
}
