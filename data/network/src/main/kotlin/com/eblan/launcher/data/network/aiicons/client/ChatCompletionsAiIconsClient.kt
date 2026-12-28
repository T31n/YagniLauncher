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
package com.eblan.launcher.data.network.aiicons.client

import com.eblan.launcher.data.network.aiicons.AiIconsImageResolver
import com.eblan.launcher.data.network.aiicons.AiIconsNetworkMessages
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64

internal class ChatCompletionsAiIconsClient(
    private val messages: AiIconsNetworkMessages,
    private val httpClient: AiIconsHttpClient,
    private val imageResolver: AiIconsImageResolver,
) : AiIconsApiClient {
    override suspend fun generateIcon(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult {
        val endpointUrl = buildChatCompletionsUrl(baseUrl)
            ?: return AiIconNetworkResult.Failure(messages.invalidBaseUrl())

        val encodedSourceIcon = Base64.getEncoder().encodeToString(sourceIconBytes)
        val requestBodyJson = buildChatCompletionsImageRequest(
            model = model,
            prompt = prompt,
            dataUri = "data:$PNG_MEDIA_TYPE;base64,$encodedSourceIcon",
        )

        val request = httpClient.buildBearerPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = "$JSON_MEDIA_TYPE, image/*",
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiIconNetworkResult.Failure(messages.invalidApiKey())

        val generationDeadlineNanos = httpClient.createGenerationDeadlineNanos()
        return when (val httpResult = httpClient.executeGenerateRequest(request, restrictRedirectsToSameOrigin = false)) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> parseChatCompletionsResponse(
                httpResult = httpResult,
                generationDeadlineNanos = generationDeadlineNanos,
            )
        }
    }

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult {
        val endpointUrl = buildChatCompletionsUrl(baseUrl)
            ?: return AiConnectionTestResult.Failure(messages.invalidBaseUrl())

        val requestBodyJson = buildJsonObject {
            put("model", model)
            put("max_tokens", 8)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", "Reply with OK.")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", "ping")
                        },
                    )
                },
            )
        }.toString()

        val request = httpClient.buildBearerPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = JSON_MEDIA_TYPE,
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiConnectionTestResult.Failure(messages.invalidApiKey())

        return when (val httpResult = httpClient.executeTestRequest(request, restrictRedirectsToSameOrigin = false)) {
            is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val bodyText = httpResult.bytes.toString(Charsets.UTF_8)
                val providerError = extractProviderErrorMessage(bodyText)
                val hasChoices = hasValidChatChoices(bodyText)

                when {
                    !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                    !hasChoices -> AiConnectionTestResult.Failure(
                        messages.invalidChatCompletionResponse(),
                    )

                    else -> AiConnectionTestResult.Success
                }
            }
        }
    }

    private fun buildChatCompletionsUrl(baseUrl: String): String? = rewriteProviderUrl(baseUrl) { currentPath ->
        when {
            currentPath.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> currentPath

            currentPath.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(IMAGE_EDITS_SUFFIX.length) + CHAT_COMPLETIONS_SUFFIX
            }

            currentPath.endsWith(MODELS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(MODELS_SUFFIX.length) + CHAT_COMPLETIONS_SUFFIX
            }

            else -> "$currentPath$CHAT_COMPLETIONS_SUFFIX"
        }
    }

    private fun buildChatCompletionsImageRequest(
        model: String,
        prompt: String,
        dataUri: String,
    ): String = buildJsonObject {
        put("model", model)
        put(
            "modalities",
            buildJsonArray {
                add(JsonPrimitive("image"))
                add(JsonPrimitive("text"))
            },
        )
        put(
            "messages",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "user")
                        put(
                            "content",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("type", "text")
                                        put("text", prompt)
                                    },
                                )
                                add(
                                    buildJsonObject {
                                        put("type", "image_url")
                                        put(
                                            "image_url",
                                            buildJsonObject {
                                                put("url", dataUri)
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }.toString()

    private suspend fun parseChatCompletionsResponse(
        httpResult: HttpExecutionResult.Success,
        generationDeadlineNanos: Long,
    ): AiIconNetworkResult {
        imageResolver.extractDirectImageResult(httpResult)?.let { directResult ->
            return directResult
        }

        val responseText = httpResult.bytes.toString(Charsets.UTF_8)
        val root = parseJsonObjectOrNull(responseText)
            ?: return AiIconNetworkResult.Failure(messages.responseNotJsonOrImageData())

        extractProviderErrorMessage(root)?.let { errorMessage ->
            return AiIconNetworkResult.Failure(errorMessage)
        }

        val firstChoice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        val message = firstChoice?.get("message") as? JsonObject
            ?: return AiIconNetworkResult.Failure(messages.responseMissingMessage())

        val candidates = imageResolver.extractImageCandidatesFromMessage(message)
        val downloadDeadlineNanos = httpClient.createDownloadDeadlineNanos(generationDeadlineNanos)
        imageResolver.resolveFirstValidCandidate(
            candidates = candidates,
            downloadDeadlineNanos = downloadDeadlineNanos,
        )?.let { resolvedResult ->
            return resolvedResult
        }

        val textSnippet = imageResolver.extractTextSnippetFromMessage(message)
        return if (!textSnippet.isNullOrBlank()) {
            AiIconNetworkResult.Failure(messages.textInsteadOfImage(textSnippet))
        } else {
            AiIconNetworkResult.Failure(
                messages.responseMissingImageSupport(),
            )
        }
    }

    private fun hasValidChatChoices(responseBody: String): Boolean {
        val root = parseJsonObjectOrNull(responseBody)
        val firstChoice = (root?.get("choices") as? JsonArray)?.firstOrNull() as? JsonObject
        val message = firstChoice?.get("message") as? JsonObject ?: return false

        if (!imageResolver.extractTextSnippetFromMessage(message).isNullOrBlank()) {
            return true
        }

        if (imageResolver.extractImageCandidatesFromMessage(message).isNotEmpty()) {
            return true
        }

        val reasoning = message["reasoning"].stringOrNull()
            ?: message["reasoning_content"].stringOrNull()
        if (!reasoning.isNullOrBlank()) {
            return true
        }

        val refusal = message["refusal"].stringOrNull()
        if (!refusal.isNullOrBlank()) {
            return true
        }

        val toolCalls = message["tool_calls"] as? JsonArray
        return !toolCalls.isNullOrEmpty()
    }
}
