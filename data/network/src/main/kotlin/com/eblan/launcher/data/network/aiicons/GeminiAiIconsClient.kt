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
        ) ?: return AiIconNetworkResult.Failure("Invalid base URL or model")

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
        ) ?: return AiIconNetworkResult.Failure(INVALID_API_KEY_MESSAGE)

        val httpResult = httpClient.executeGenerateRequest(
            request = request,
            restrictRedirectsToSameOrigin = true,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)
            is HttpExecutionResult.Success -> parseGeminiGenerateContentResponse(httpResult)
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
        ) ?: return AiConnectionTestResult.Failure("Invalid base URL or model")

        val request = httpClient.buildHeaderGetRequest(
            endpointUrl = endpointUrl,
            headerName = GEMINI_API_KEY_HEADER,
            headerValue = apiKey,
        ) ?: return AiConnectionTestResult.Failure(INVALID_API_KEY_MESSAGE)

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
                        "Endpoint did not return a valid Gemini model response. Check your base URL and model.",
                    )

                    else -> AiConnectionTestResult.Success
                }
            }
        }
    }

    private fun buildGeminiGenerateContentUrl(
        baseUrl: String,
        model: String,
    ): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        if (trimmed.endsWith(GEMINI_GENERATE_CONTENT_SUFFIX, ignoreCase = true)) {
            return validateHttpUrl(trimmed)
        }

        val normalizedModel = normalizeGeminiModelName(model) ?: return null
        val root = normalizeGeminiRootUrl(trimmed)
        if (root.isEmpty()) return null

        return validateHttpUrl("$root$MODELS_SUFFIX/$normalizedModel$GEMINI_GENERATE_CONTENT_SUFFIX")
    }

    private fun buildGeminiModelUrl(
        baseUrl: String,
        model: String,
    ): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        if (trimmed.endsWith(GEMINI_GENERATE_CONTENT_SUFFIX, ignoreCase = true)) {
            val withoutAction = trimmed.dropLast(GEMINI_GENERATE_CONTENT_SUFFIX.length)
            return validateHttpUrl(withoutAction)
        }

        val normalizedModel = normalizeGeminiModelName(model) ?: return null
        val root = normalizeGeminiRootUrl(trimmed)
        if (root.isEmpty()) return null

        return validateHttpUrl("$root$MODELS_SUFFIX/$normalizedModel")
    }

    private fun normalizeGeminiRootUrl(trimmedBaseUrl: String): String {
        var root = when {
            trimmedBaseUrl.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                trimmedBaseUrl.dropLast(CHAT_COMPLETIONS_SUFFIX.length)
            }

            trimmedBaseUrl.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                trimmedBaseUrl.dropLast(IMAGE_EDITS_SUFFIX.length)
            }

            trimmedBaseUrl.endsWith(MODELS_SUFFIX, ignoreCase = true) -> {
                trimmedBaseUrl.dropLast(MODELS_SUFFIX.length)
            }

            else -> trimmedBaseUrl
        }.trimEnd('/')

        if (root.endsWith(OPENAI_COMPAT_SUFFIX, ignoreCase = true)) {
            root = root.dropLast(OPENAI_COMPAT_SUFFIX.length).trimEnd('/')
        }

        return root
    }

    private fun normalizeGeminiModelName(model: String): String? {
        val normalized = model.trim().removePrefix("models/")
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
    ): AiIconNetworkResult {
        imageResolver.extractDirectImageResult(httpResult)?.let { directResult ->
            return directResult
        }

        val responseText = httpResult.bytes.toString(Charsets.UTF_8)
        val root = parseJsonObjectOrNull(responseText)
            ?: return AiIconNetworkResult.Failure("AI response was not valid JSON or image data.")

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
                    val inlineCandidate = imageResolver.extractInlineDataImageCandidate(part)
                    if (inlineCandidate != null) {
                        inlineImageCandidates += inlineCandidate
                    } else {
                        imageResolver.extractExplicitImageCandidateFromElement(part)?.let { explicitCandidate ->
                            otherExplicitImageCandidates += explicitCandidate
                        }
                    }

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

        var firstFailure: AiIconNetworkResult.Failure? = null
        val orderedCandidates =
            inlineImageCandidates + otherExplicitImageCandidates + textImageCandidates

        for (imageCandidate in orderedCandidates) {
            when (val resolved = imageResolver.resolveImageCandidate(imageCandidate)) {
                is AiIconNetworkResult.Success -> return resolved

                is AiIconNetworkResult.Failure -> {
                    if (firstFailure == null) {
                        firstFailure = resolved
                    }
                }
            }
        }

        if (firstFailure != null) {
            return firstFailure
        }

        val blockReason = (root["promptFeedback"] as? JsonObject)
            ?.get("blockReason")
            .stringOrNull()

        return when {
            !blockReason.isNullOrBlank() -> {
                AiIconNetworkResult.Failure("Gemini blocked the request: $blockReason")
            }

            !fallbackTextSnippet.isNullOrBlank() -> {
                AiIconNetworkResult.Failure(
                    "AI returned text instead of an image: $fallbackTextSnippet",
                )
            }

            !fallbackFinishReason.isNullOrBlank() &&
                !fallbackFinishReason.equals("STOP", ignoreCase = true) -> {
                AiIconNetworkResult.Failure(
                    "Gemini did not return an image (finishReason: $fallbackFinishReason).",
                )
            }

            else -> {
                AiIconNetworkResult.Failure(
                    "AI response did not contain an image. Check that your model supports image generation.",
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
