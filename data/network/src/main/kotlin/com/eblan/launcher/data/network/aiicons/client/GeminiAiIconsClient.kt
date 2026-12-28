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
import com.eblan.launcher.data.network.aiicons.ImageCandidate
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

internal class GeminiAiIconsClient(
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
        val endpointUrl = buildGeminiGenerateContentUrl(
            baseUrl = baseUrl,
            model = model,
        ) ?: return AiIconNetworkResult.Failure(messages.invalidBaseUrlOrModel())

        val encodedSourceIcon = Base64.getEncoder().encodeToString(sourceIconBytes)
        val requestBodyJson = buildGeminiGenerateContentRequest(
            prompt = prompt,
            encodedSourceIcon = encodedSourceIcon,
        )

        val request = httpClient.buildHeaderPostRequest(
            endpointUrl = endpointUrl,
            headerName = GEMINI_API_KEY_HEADER,
            headerValue = apiKey,
            acceptHeader = "$JSON_MEDIA_TYPE, image/*",
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiIconNetworkResult.Failure(messages.invalidApiKey())

        val generationDeadlineNanos = httpClient.createGenerationDeadlineNanos()
        val httpResult = httpClient.executeGenerateRequest(
            request = request,
            restrictRedirectsToSameOrigin = true,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> parseGeminiGenerateContentResponse(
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
        val endpointUrl = buildGeminiModelUrl(
            baseUrl = baseUrl,
            model = model,
        ) ?: return AiConnectionTestResult.Failure(messages.invalidBaseUrlOrModel())

        val request = httpClient.buildHeaderGetRequest(
            endpointUrl = endpointUrl,
            headerName = GEMINI_API_KEY_HEADER,
            headerValue = apiKey,
            acceptHeader = JSON_MEDIA_TYPE,
        ) ?: return AiConnectionTestResult.Failure(messages.invalidApiKey())

        val httpResult = httpClient.executeTestRequest(
            request = request,
            restrictRedirectsToSameOrigin = true,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val bodyText = httpResult.bytes.toString(Charsets.UTF_8)
                val providerError = extractProviderErrorMessage(bodyText)

                when {
                    !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                    !hasValidGeminiModelResponse(bodyText) -> AiConnectionTestResult.Failure(
                        messages.invalidGeminiModelResponse(),
                    )

                    else -> AiConnectionTestResult.Success
                }
            }
        }
    }

    private fun buildGeminiGenerateContentUrl(
        baseUrl: String,
        model: String,
    ): String? = rewriteProviderUrl(baseUrl) { currentPath ->
        if (currentPath.endsWith(GEMINI_GENERATE_CONTENT_SUFFIX, ignoreCase = true)) {
            currentPath
        } else {
            val normalizedModel = normalizeGeminiModelName(model) ?: return@rewriteProviderUrl null
            val rootPath = normalizeGeminiRootPath(currentPath)
            "$rootPath$MODELS_SUFFIX/$normalizedModel$GEMINI_GENERATE_CONTENT_SUFFIX"
        }
    }

    private fun buildGeminiModelUrl(
        baseUrl: String,
        model: String,
    ): String? = rewriteProviderUrl(baseUrl) { currentPath ->
        if (currentPath.endsWith(GEMINI_GENERATE_CONTENT_SUFFIX, ignoreCase = true)) {
            currentPath.dropLast(GEMINI_GENERATE_CONTENT_SUFFIX.length)
        } else {
            val normalizedModel = normalizeGeminiModelName(model) ?: return@rewriteProviderUrl null
            val rootPath = normalizeGeminiRootPath(currentPath)
            "$rootPath$MODELS_SUFFIX/$normalizedModel"
        }
    }

    private fun normalizeGeminiRootPath(rawPath: String): String {
        var root = when {
            rawPath.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                rawPath.dropLast(CHAT_COMPLETIONS_SUFFIX.length)
            }

            rawPath.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                rawPath.dropLast(IMAGE_EDITS_SUFFIX.length)
            }

            rawPath.endsWith(MODELS_SUFFIX, ignoreCase = true) -> {
                rawPath.dropLast(MODELS_SUFFIX.length)
            }

            else -> rawPath
        }.trimEnd('/')

        if (root.endsWith(OPENAI_COMPAT_SUFFIX, ignoreCase = true)) {
            root = root.dropLast(OPENAI_COMPAT_SUFFIX.length).trimEnd('/')
        }

        return root
    }

    private fun normalizeGeminiModelName(model: String): String? {
        val normalized = model.removePrefix("models/")
        if (normalized.isEmpty()) return null
        if (normalized.any { character ->
                character.isWhitespace() ||
                    character == '/' ||
                    character == '?' ||
                    character == '#'
            }
        ) {
            return null
        }
        return normalized
    }

    private fun buildGeminiGenerateContentRequest(
        prompt: String,
        encodedSourceIcon: String,
    ): String = buildJsonObject {
        put(
            "contents",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put(
                            "parts",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("text", prompt)
                                    },
                                )
                                add(
                                    buildJsonObject {
                                        put(
                                            "inlineData",
                                            buildJsonObject {
                                                put("mimeType", PNG_MEDIA_TYPE)
                                                put("data", encodedSourceIcon)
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
        put(
            "generationConfig",
            buildJsonObject {
                put(
                    "responseModalities",
                    buildJsonArray {
                        add(JsonPrimitive("TEXT"))
                        add(JsonPrimitive("IMAGE"))
                    },
                )
            },
        )
    }.toString()

    private suspend fun parseGeminiGenerateContentResponse(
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

        val candidates = root["candidates"] as? JsonArray
        var fallbackTextSnippet: String? = null
        var fallbackFinishReason: String? = null
        val inlineImageCandidates = mutableListOf<ImageCandidate>()
        val otherExplicitImageCandidates = mutableListOf<ImageCandidate>()
        val textImageCandidates = mutableListOf<ImageCandidate>()

        if (candidates != null) {
            for (candidateElement in candidates) {
                val candidateObject = candidateElement as? JsonObject ?: continue
                if (fallbackFinishReason == null) {
                    fallbackFinishReason = candidateObject["finishReason"].stringOrNull()
                }

                val content = candidateObject["content"] as? JsonObject ?: continue
                val parts = content["parts"] as? JsonArray ?: continue

                for (part in parts) {
                    imageResolver.extractInlineDataImageCandidate(part)?.let { inlineCandidate ->
                        inlineImageCandidates += inlineCandidate
                    }

                    otherExplicitImageCandidates +=
                        imageResolver.extractExplicitImageCandidatesFromElement(part)

                    imageResolver.extractTextImageCandidateFromElement(part)?.let { textCandidate ->
                        textImageCandidates += textCandidate
                    }

                    if (fallbackTextSnippet == null && part is JsonObject) {
                        val partText = part["text"].stringOrNull()?.trim()
                        if (!partText.isNullOrEmpty()) {
                            fallbackTextSnippet = partText.take(MAX_TEXT_SNIPPET_LENGTH)
                        }
                    }
                }
            }
        }

        val orderedCandidates =
            inlineImageCandidates + otherExplicitImageCandidates + textImageCandidates
        val downloadDeadlineNanos = httpClient.createDownloadDeadlineNanos(generationDeadlineNanos)
        imageResolver.resolveFirstValidCandidate(
            candidates = orderedCandidates,
            downloadDeadlineNanos = downloadDeadlineNanos,
        )?.let { resolvedResult ->
            return resolvedResult
        }

        val blockReason = (root["promptFeedback"] as? JsonObject)
            ?.get("blockReason")
            .stringOrNull()

        return when {
            !blockReason.isNullOrBlank() -> {
                AiIconNetworkResult.Failure(messages.geminiBlockedRequest(blockReason))
            }

            !fallbackTextSnippet.isNullOrBlank() -> {
                AiIconNetworkResult.Failure(
                    messages.textInsteadOfImage(fallbackTextSnippet),
                )
            }

            !fallbackFinishReason.isNullOrBlank() &&
                !fallbackFinishReason.equals("STOP", ignoreCase = true) -> {
                AiIconNetworkResult.Failure(
                    messages.geminiNoImageForFinishReason(fallbackFinishReason),
                )
            }

            else -> {
                AiIconNetworkResult.Failure(
                    messages.responseMissingImageSupport(),
                )
            }
        }
    }

    private fun hasValidGeminiModelResponse(responseBody: String): Boolean {
        val root = parseJsonObjectOrNull(responseBody)
        val modelName = root?.get("name").stringOrNull()
        return !modelName.isNullOrBlank()
    }

    private companion object {
        const val OPENAI_COMPAT_SUFFIX = "/openai"
        const val GEMINI_GENERATE_CONTENT_SUFFIX = ":generateContent"
        const val GEMINI_API_KEY_HEADER = "x-goog-api-key"
    }
}
