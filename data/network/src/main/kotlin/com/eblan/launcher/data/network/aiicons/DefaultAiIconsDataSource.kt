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
    okHttpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
    generateCallTimeoutMillis: Long = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
    downloadCallTimeoutMillis: Long = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
    private val testCallTimeoutMillis: Long = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
    imageValidator: (ByteArray) -> Boolean = AiIconsImageResolver::hasSupportedRasterImageSignature,
) : AiIconsDataSource {
    private val httpClient = AiIconsHttpClient(
        okHttpClient = okHttpClient,
        generateCallTimeoutMillis = generateCallTimeoutMillis,
        downloadCallTimeoutMillis = downloadCallTimeoutMillis,
        testCallTimeoutMillis = testCallTimeoutMillis,
    )

    private val imageResolver = AiIconsImageResolver(
        httpClient = httpClient,
        imageValidator = imageValidator,
    )

    private val chatCompletionsClient = ChatCompletionsAiIconsClient(
        httpClient = httpClient,
        imageResolver = imageResolver,
    )

    private val openAiImageEditsClient = OpenAiImageEditsAiIconsClient(
        httpClient = httpClient,
        imageResolver = imageResolver,
    )

    private val geminiClient = GeminiAiIconsClient(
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
    ): AiIconNetworkResult {
        require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
        require(model.isNotBlank()) { "model must not be blank" }
        require(sourceIconBytes.isNotEmpty()) { "sourceIconBytes must not be empty" }

        return withContext(ioDispatcher) {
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
    }

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ): AiConnectionTestResult {
        require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
        require(model.isNotBlank()) { "model must not be blank" }

        return withContext(ioDispatcher) {
            withTimeoutOrNull(testCallTimeoutMillis.milliseconds) {
                clientFor(apiFormat).testConnection(
                    baseUrl = baseUrl,
                    model = model,
                    apiKey = apiKey,
                )
            } ?: AiConnectionTestResult.Failure(REQUEST_TIMED_OUT_MESSAGE)
        }
    }

    private fun clientFor(apiFormat: AiImageApiFormat): AiIconsApiClient = when (apiFormat) {
        AiImageApiFormat.ChatCompletions -> chatCompletionsClient
        AiImageApiFormat.OpenAiImageEdits -> openAiImageEditsClient
        AiImageApiFormat.Gemini -> geminiClient
    }

    private fun buildPrompt(
        appLabel: String,
        stylePrompt: String,
    ): String {
        val effectiveLabel = appLabel.trim().ifEmpty { "App" }
        val effectiveStyle = stylePrompt.trim().ifEmpty { DEFAULT_STYLE_PROMPT }
        return String.format(Locale.US, promptTemplate, effectiveLabel, effectiveStyle)
    }

    private companion object {
        const val DEFAULT_STYLE_PROMPT = "modern minimal vector icon"
    }
}
