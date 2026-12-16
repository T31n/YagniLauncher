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
package com.eblan.launcher.data.network

import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ProtocolException
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

internal class DefaultAiIconsDataSource(
    private val promptTemplate: String,
    private val okHttpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
    private val generateCallTimeoutMillis: Long = GENERATE_CALL_TIMEOUT_MILLIS,
    private val downloadCallTimeoutMillis: Long = DOWNLOAD_CALL_TIMEOUT_MILLIS,
    private val testCallTimeoutMillis: Long = TEST_CALL_TIMEOUT_MILLIS,
) : AiIconsDataSource {
    override suspend fun generateIcon(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
        stylePrompt: String,
        appLabel: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult = withContext(ioDispatcher) {
        if (sourceIconBytes.isEmpty()) {
            return@withContext AiIconNetworkResult.Failure("Source app icon is empty.")
        }

        val trimmedModel = model.trim()
        if (trimmedModel.isEmpty()) {
            return@withContext AiIconNetworkResult.Failure("Model cannot be empty.")
        }

        val prompt = buildPrompt(
            appLabel = appLabel,
            stylePrompt = stylePrompt,
        )

        when (apiFormat) {
            AiImageApiFormat.ChatCompletions -> generateViaChatCompletions(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
                prompt = prompt,
                sourceIconBytes = sourceIconBytes,
            )

            AiImageApiFormat.OpenAiImageEdits -> generateViaImageEdits(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
                prompt = prompt,
                sourceIconBytes = sourceIconBytes,
            )

            AiImageApiFormat.Gemini -> generateViaGemini(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
                prompt = prompt,
                sourceIconBytes = sourceIconBytes,
            )
        }
    }

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
        apiFormat: AiImageApiFormat,
    ): AiConnectionTestResult = withContext(ioDispatcher) {
        val trimmedModel = model.trim()
        if (trimmedModel.isEmpty()) {
            return@withContext AiConnectionTestResult.Failure("Model cannot be empty.")
        }

        when (apiFormat) {
            AiImageApiFormat.ChatCompletions -> testChatCompletionsConnection(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
            )

            AiImageApiFormat.OpenAiImageEdits -> testModelsEndpointConnection(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
            )

            AiImageApiFormat.Gemini -> testGeminiConnection(
                baseUrl = baseUrl,
                model = trimmedModel,
                apiKey = apiKey,
            )
        }
    }

    private suspend fun generateViaChatCompletions(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult {
        val endpointUrl = buildChatCompletionsUrl(baseUrl)
            ?: return AiIconNetworkResult.Failure("Invalid base URL")

        val encodedSourceIcon = Base64.getEncoder().encodeToString(sourceIconBytes)
        val requestBodyJson = buildChatCompletionsImageRequest(
            model = model,
            prompt = prompt,
            dataUri = "data:$PNG_MEDIA_TYPE;base64,$encodedSourceIcon",
        )

        val request = buildPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = "$JSON_MEDIA_TYPE, image/*",
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiIconNetworkResult.Failure(INVALID_API_KEY_MESSAGE)

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = GENERATE_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = GENERATE_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = GENERATE_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = generateCallTimeoutMillis,
            maxResponseBytes = MAX_JSON_RESPONSE_BYTES,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)
            is HttpExecutionResult.Success -> parseChatCompletionsResponse(httpResult)
        }
    }

    private suspend fun generateViaImageEdits(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        sourceIconBytes: ByteArray,
    ): AiIconNetworkResult {
        val endpointUrl = buildImageEditsUrl(baseUrl)
            ?: return AiIconNetworkResult.Failure("Invalid base URL")

        val multipartBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .addFormDataPart("prompt", prompt)
            .addFormDataPart("size", DEFAULT_IMAGE_SIZE)
            .addFormDataPart(
                name = "image",
                filename = "icon.png",
                body = sourceIconBytes.toRequestBody(PNG_MEDIA_TYPE.toMediaType()),
            )
            .build()

        val request = buildPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = "$JSON_MEDIA_TYPE, image/*",
            requestBody = multipartBody,
        ) ?: return AiIconNetworkResult.Failure(INVALID_API_KEY_MESSAGE)

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = GENERATE_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = GENERATE_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = GENERATE_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = generateCallTimeoutMillis,
            maxResponseBytes = MAX_JSON_RESPONSE_BYTES,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)
            is HttpExecutionResult.Success -> parseImageEditsResponse(httpResult)
        }
    }

    private suspend fun generateViaGemini(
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

        val request = buildGeminiPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiIconNetworkResult.Failure(INVALID_API_KEY_MESSAGE)

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = GENERATE_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = GENERATE_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = GENERATE_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = generateCallTimeoutMillis,
            maxResponseBytes = MAX_JSON_RESPONSE_BYTES,
            restrictRedirectsToSameOrigin = true,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)
            is HttpExecutionResult.Success -> parseGeminiGenerateContentResponse(httpResult)
        }
    }

    private suspend fun testChatCompletionsConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult {
        val endpointUrl = buildChatCompletionsUrl(baseUrl)
            ?: return AiConnectionTestResult.Failure("Invalid base URL")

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

        val request = buildPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = JSON_MEDIA_TYPE,
            requestBody = requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()),
        ) ?: return AiConnectionTestResult.Failure(INVALID_API_KEY_MESSAGE)

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = TEST_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = TEST_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = testCallTimeoutMillis,
            maxResponseBytes = MAX_TEST_RESPONSE_BYTES,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val bodyText = httpResult.bytes.toString(Charsets.UTF_8)
                val providerError = extractProviderErrorMessage(bodyText)
                val hasChoices = hasValidChatChoices(bodyText)

                when {
                    !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                    !hasChoices -> AiConnectionTestResult.Failure(
                        "Endpoint did not return a valid chat completion response. Check your base URL and model.",
                    )

                    else -> AiConnectionTestResult.Success
                }
            }
        }
    }

    private suspend fun testModelsEndpointConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult {
        val endpointUrl = buildModelsUrl(baseUrl)
            ?: return AiConnectionTestResult.Failure("Invalid base URL")

        val trimmedApiKey = apiKey.trim()
        val request = try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", JSON_MEDIA_TYPE)
                .get()
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header("Authorization", "Bearer $trimmedApiKey")
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            return AiConnectionTestResult.Failure(INVALID_API_KEY_MESSAGE)
        }

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = TEST_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = TEST_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = testCallTimeoutMillis,
            maxResponseBytes = MAX_TEST_RESPONSE_BYTES,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val bodyText = httpResult.bytes.toString(Charsets.UTF_8)
                val providerError = extractProviderErrorMessage(bodyText)
                val listedModels = parseModelsResponse(bodyText)

                when {
                    !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                    listedModels == null -> AiConnectionTestResult.Failure(
                        "Endpoint did not return a valid models response. Check your base URL.",
                    )

                    containsModel(listedModels = listedModels, targetModel = model) -> {
                        AiConnectionTestResult.Success
                    }

                    else -> AiConnectionTestResult.EndpointConnected
                }
            }
        }
    }

    private suspend fun testGeminiConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult {
        val endpointUrl = buildGeminiModelUrl(
            baseUrl = baseUrl,
            model = model,
        ) ?: return AiConnectionTestResult.Failure("Invalid base URL or model")

        val trimmedApiKey = apiKey.trim()
        val request = try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", JSON_MEDIA_TYPE)
                .get()
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header(GEMINI_API_KEY_HEADER, trimmedApiKey)
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            return AiConnectionTestResult.Failure(INVALID_API_KEY_MESSAGE)
        }

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = TEST_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = TEST_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = testCallTimeoutMillis,
            maxResponseBytes = MAX_TEST_RESPONSE_BYTES,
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

    private fun buildPrompt(
        appLabel: String,
        stylePrompt: String,
    ): String {
        val effectiveLabel = appLabel.trim().ifEmpty { "App" }
        val effectiveStyle = stylePrompt.trim().ifEmpty { DEFAULT_STYLE_PROMPT }
        return String.format(Locale.US, promptTemplate, effectiveLabel, effectiveStyle)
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

    private suspend fun parseChatCompletionsResponse(
        httpResult: HttpExecutionResult.Success,
    ): AiIconNetworkResult {
        extractDirectImageResult(httpResult)?.let { return it }

        val responseText = httpResult.bytes.toString(Charsets.UTF_8)
        val root = try {
            json.parseToJsonElement(responseText) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return AiIconNetworkResult.Failure("AI response was not valid JSON or image data.")

        extractProviderErrorMessage(root)?.let { errorMessage ->
            return AiIconNetworkResult.Failure(errorMessage)
        }

        val firstChoice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        val message = firstChoice?.get("message") as? JsonObject
            ?: return AiIconNetworkResult.Failure("AI response did not contain a message.")

        extractImageCandidateFromMessage(message)?.let { candidate ->
            return resolveImageCandidate(candidate)
        }

        val textSnippet = extractTextSnippetFromMessage(message)
        return if (!textSnippet.isNullOrBlank()) {
            AiIconNetworkResult.Failure("AI returned text instead of an image: $textSnippet")
        } else {
            AiIconNetworkResult.Failure(
                "AI response did not contain an image. Check that your model supports image generation.",
            )
        }
    }

    private suspend fun parseImageEditsResponse(
        httpResult: HttpExecutionResult.Success,
    ): AiIconNetworkResult {
        extractDirectImageResult(httpResult)?.let { return it }

        val responseText = httpResult.bytes.toString(Charsets.UTF_8)
        val root = try {
            json.parseToJsonElement(responseText) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return AiIconNetworkResult.Failure("AI response was not valid JSON or image data.")

        extractProviderErrorMessage(root)?.let { errorMessage ->
            return AiIconNetworkResult.Failure(errorMessage)
        }

        val firstItem = (root["data"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: return AiIconNetworkResult.Failure("AI response did not contain image data.")

        val b64Json = firstItem["b64_json"].stringOrNull()
        if (!b64Json.isNullOrBlank()) {
            return decodeBase64Image(b64Json)
        }

        val url = firstItem["url"].stringOrNull()
        if (!url.isNullOrBlank()) {
            return resolveImageReference(url)
        }

        return AiIconNetworkResult.Failure("AI response did not contain b64_json or url image data.")
    }

    private suspend fun parseGeminiGenerateContentResponse(
        httpResult: HttpExecutionResult.Success,
    ): AiIconNetworkResult {
        extractDirectImageResult(httpResult)?.let { return it }

        val responseText = httpResult.bytes.toString(Charsets.UTF_8)
        val root = try {
            json.parseToJsonElement(responseText) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return AiIconNetworkResult.Failure("AI response was not valid JSON or image data.")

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
                    val inlineCandidate = extractInlineDataImageCandidate(part)
                    if (inlineCandidate != null) {
                        inlineImageCandidates += inlineCandidate
                    } else {
                        extractExplicitImageCandidateFromElement(part)?.let { explicitCandidate ->
                            otherExplicitImageCandidates += explicitCandidate
                        }
                    }

                    extractTextImageCandidateFromElement(part)?.let { textCandidate ->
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
            when (val resolved = resolveImageCandidate(imageCandidate)) {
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

    private fun extractDirectImageResult(
        httpResult: HttpExecutionResult.Success,
    ): AiIconNetworkResult? {
        val contentType = httpResult.contentType?.lowercase(Locale.US) ?: return null
        if (!contentType.startsWith("image/")) return null

        if (contentType.contains("svg")) {
            return AiIconNetworkResult.Failure(SVG_UNSUPPORTED_MESSAGE)
        }

        if (httpResult.bytes.isEmpty()) {
            return AiIconNetworkResult.Failure("AI returned an empty image.")
        }

        if (httpResult.bytes.size > MAX_IMAGE_BYTES) {
            return AiIconNetworkResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
        }

        return AiIconNetworkResult.Success(httpResult.bytes)
    }

    private fun extractImageCandidateFromMessage(message: JsonObject): ImageCandidate? {
        val imagesArray = message["images"] as? JsonArray
        if (imagesArray != null) {
            for (element in imagesArray) {
                extractImageCandidateFromElement(element)?.let { return it }
            }
        }

        when (val content = message["content"]) {
            is JsonArray -> {
                for (element in content) {
                    extractImageCandidateFromElement(element)?.let { return it }
                }
            }

            is JsonPrimitive -> {
                val text = content.contentOrNull
                if (!text.isNullOrBlank()) {
                    extractImageReferenceFromText(text)?.let { return ImageCandidate.Reference(it) }
                }
            }

            else -> Unit
        }

        return null
    }

    private fun extractImageCandidateFromElement(element: JsonElement): ImageCandidate? = extractExplicitImageCandidateFromElement(element)
        ?: extractTextImageCandidateFromElement(element)

    private fun extractInlineDataImageCandidate(element: JsonElement): ImageCandidate? {
        if (element !is JsonObject) return null

        val inlineData = (element["inline_data"] as? JsonObject)
            ?: (element["inlineData"] as? JsonObject)
            ?: return null

        val mimeType = inlineData["mime_type"].stringOrNull()
            ?: inlineData["mimeType"].stringOrNull()
        if (!mimeType.isNullOrBlank() && !mimeType.startsWith("image/", ignoreCase = true)) {
            return null
        }

        val data = inlineData["data"].stringOrNull()
        return if (!data.isNullOrBlank()) {
            ImageCandidate.RawBase64(
                base64 = data,
                mimeType = mimeType,
            )
        } else {
            null
        }
    }

    private fun extractExplicitImageCandidateFromElement(element: JsonElement): ImageCandidate? {
        if (element !is JsonObject) return null

        extractInlineDataImageCandidate(element)?.let { inlineCandidate ->
            return inlineCandidate
        }

        val imageUrlElement = element["image_url"]
        val imageUrlString = when (imageUrlElement) {
            is JsonObject -> imageUrlElement["url"].stringOrNull()
            is JsonPrimitive -> imageUrlElement.contentOrNull
            else -> null
        }
        if (!imageUrlString.isNullOrBlank()) {
            return ImageCandidate.Reference(imageUrlString.trim())
        }

        val directUrl = element["url"].stringOrNull()
        if (!directUrl.isNullOrBlank()) {
            return ImageCandidate.Reference(directUrl.trim())
        }

        val b64Json = element["b64_json"].stringOrNull()
        if (!b64Json.isNullOrBlank()) {
            return ImageCandidate.RawBase64(b64Json)
        }

        val dataField = element["data"].stringOrNull()
        if (!dataField.isNullOrBlank()) {
            return ImageCandidate.RawBase64(dataField)
        }

        return null
    }

    private fun extractTextImageCandidateFromElement(element: JsonElement): ImageCandidate? = when (element) {
        is JsonPrimitive -> {
            val value = element.contentOrNull?.trim()
            if (!value.isNullOrEmpty()) {
                extractImageReferenceFromText(value)?.let(ImageCandidate::Reference)
            } else {
                null
            }
        }

        is JsonObject -> {
            val textField = element["text"].stringOrNull()
            if (!textField.isNullOrBlank()) {
                extractImageReferenceFromText(textField)?.let(ImageCandidate::Reference)
            } else {
                null
            }
        }

        else -> null
    }

    private fun extractImageReferenceFromText(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.startsWith("data:image/", ignoreCase = true)) {
            return trimmed
        }

        DATA_URI_REGEX.find(trimmed)?.value?.let { return it }

        extractMarkdownImageUrl(trimmed)?.let { return it }

        if ((
                trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true)
                ) &&
            trimmed.none(Char::isWhitespace)
        ) {
            return trimmed
        }

        return null
    }

    private fun extractMarkdownImageUrl(text: String): String? {
        var searchIndex = 0
        while (searchIndex < text.length) {
            val openAltIndex = text.indexOf("![", startIndex = searchIndex)
            if (openAltIndex == -1) return null

            val closeAltIndex = text.indexOf(']', startIndex = openAltIndex + 2)
            if (closeAltIndex == -1) return null

            if (closeAltIndex + 1 < text.length && text[closeAltIndex + 1] == '(') {
                val urlStartIndex = closeAltIndex + 2
                var cursor = urlStartIndex
                while (cursor < text.length && text[cursor] != ')' && !text[cursor].isWhitespace()) {
                    cursor += 1
                }

                if (cursor == text.length) return null

                if (text[cursor] == ')') {
                    val url = text.substring(urlStartIndex, cursor)
                    val hasValidHttpUrl = (
                        url.startsWith("https://", ignoreCase = true) &&
                            url.length > "https://".length
                        ) ||
                        (
                            url.startsWith("http://", ignoreCase = true) &&
                                url.length > "http://".length
                            )

                    if (hasValidHttpUrl) {
                        return url
                    }
                }

                searchIndex = cursor + 1
            } else {
                searchIndex = closeAltIndex + 1
            }
        }

        return null
    }

    private fun extractTextSnippetFromMessage(message: JsonObject): String? {
        val rawText = when (val content = message["content"]) {
            is JsonPrimitive -> content.contentOrNull

            is JsonArray -> content.mapNotNull { part ->
                (part as? JsonObject)?.get("text").stringOrNull()
            }.joinToString(separator = " ")

            else -> null
        }?.trim()

        if (rawText.isNullOrEmpty()) return null

        val singleLine = rawText.replace(Regex("\\s+"), " ")
        return if (singleLine.length > MAX_TEXT_SNIPPET_LENGTH) {
            "${singleLine.take(MAX_TEXT_SNIPPET_LENGTH)}..."
        } else {
            singleLine
        }
    }

    private suspend fun resolveImageCandidate(candidate: ImageCandidate): AiIconNetworkResult = when (candidate) {
        is ImageCandidate.Reference -> resolveImageReference(candidate.value)

        is ImageCandidate.RawBase64 -> {
            if (candidate.mimeType?.contains("svg", ignoreCase = true) == true) {
                AiIconNetworkResult.Failure(SVG_UNSUPPORTED_MESSAGE)
            } else {
                decodeBase64Image(candidate.base64)
            }
        }
    }

    private suspend fun resolveImageReference(reference: String): AiIconNetworkResult {
        val trimmed = reference.trim()

        if (trimmed.startsWith("data:", ignoreCase = true)) {
            val commaIndex = trimmed.indexOf(',')
            if (commaIndex <= 0) {
                return AiIconNetworkResult.Failure("AI returned a malformed image data URI.")
            }

            val metadata = trimmed.substring(5, commaIndex).lowercase(Locale.US)
            if (!metadata.startsWith("image/") || !metadata.contains(";base64")) {
                return AiIconNetworkResult.Failure("AI returned an unsupported data URI format.")
            }

            if (metadata.contains("svg")) {
                return AiIconNetworkResult.Failure(SVG_UNSUPPORTED_MESSAGE)
            }

            val base64Payload = trimmed.substring(commaIndex + 1)
            return decodeBase64Image(base64Payload)
        }

        val parsedUrl = trimmed.toHttpUrlOrNull()
        val isHttpUrl = parsedUrl != null && (
            parsedUrl.scheme.equals("https", ignoreCase = true) ||
                parsedUrl.scheme.equals("http", ignoreCase = true)
            )
        if (isHttpUrl) {
            return downloadImageBytes(parsedUrl.toString())
        }

        return decodeBase64Image(trimmed)
    }

    private fun decodeBase64Image(rawBase64: String): AiIconNetworkResult {
        val cleaned = rawBase64.filterNot(Char::isWhitespace)
        if (cleaned.isEmpty()) {
            return AiIconNetworkResult.Failure("AI returned empty image data.")
        }

        if (cleaned.length > MAX_BASE64_CHARS) {
            return AiIconNetworkResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
        }

        val decoded = try {
            Base64.getDecoder().decode(cleaned)
        } catch (_: IllegalArgumentException) {
            return AiIconNetworkResult.Failure("AI returned invalid Base64 image data.")
        }

        if (decoded.isEmpty()) {
            return AiIconNetworkResult.Failure("AI returned empty image data.")
        }

        if (decoded.size > MAX_IMAGE_BYTES) {
            return AiIconNetworkResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
        }

        return AiIconNetworkResult.Success(decoded)
    }

    private suspend fun downloadImageBytes(imageUrl: String): AiIconNetworkResult {
        val request = try {
            Request.Builder()
                .url(imageUrl)
                .header("Accept", "image/*")
                .get()
                .build()
        } catch (_: IllegalArgumentException) {
            return AiIconNetworkResult.Failure("AI returned an invalid image URL.")
        }

        val httpResult = executeRequest(
            request = request,
            connectTimeoutSeconds = DOWNLOAD_CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = DOWNLOAD_READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
            callTimeoutMillis = downloadCallTimeoutMillis,
            maxResponseBytes = MAX_IMAGE_BYTES,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val contentType = httpResult.contentType?.lowercase(Locale.US)
                when {
                    contentType != null && contentType.contains("svg") -> {
                        AiIconNetworkResult.Failure(SVG_UNSUPPORTED_MESSAGE)
                    }

                    contentType != null &&
                        !contentType.startsWith("image/") &&
                        !contentType.startsWith("application/octet-stream") -> {
                        AiIconNetworkResult.Failure("Downloaded URL did not return an image.")
                    }

                    httpResult.bytes.isEmpty() -> {
                        AiIconNetworkResult.Failure("Downloaded image was empty.")
                    }

                    else -> AiIconNetworkResult.Success(httpResult.bytes)
                }
            }
        }
    }

    private fun buildPostRequest(
        endpointUrl: String,
        apiKey: String,
        acceptHeader: String,
        requestBody: RequestBody,
    ): Request? {
        val trimmedApiKey = apiKey.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", acceptHeader)
                .post(requestBody)
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header("Authorization", "Bearer $trimmedApiKey")
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun buildGeminiPostRequest(
        endpointUrl: String,
        apiKey: String,
        requestBody: RequestBody,
    ): Request? {
        val trimmedApiKey = apiKey.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", "$JSON_MEDIA_TYPE, image/*")
                .post(requestBody)
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header(GEMINI_API_KEY_HEADER, trimmedApiKey)
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private suspend fun executeRequest(
        request: Request,
        connectTimeoutSeconds: Long,
        readTimeoutSeconds: Long,
        writeTimeoutSeconds: Long,
        callTimeoutMillis: Long,
        maxResponseBytes: Int,
        restrictRedirectsToSameOrigin: Boolean = false,
    ): HttpExecutionResult = suspendCancellableCoroutine { continuation ->
        val client = okHttpClient.newBuilder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(callTimeoutMillis, TimeUnit.MILLISECONDS)
            .apply {
                if (restrictRedirectsToSameOrigin) {
                    followRedirects(false)
                    followSslRedirects(false)
                    addInterceptor(
                        createSameOriginRedirectInterceptor(
                            allowedOrigin = request.url,
                            allowSameOriginRedirects = okHttpClient.followRedirects,
                        ),
                    )
                }
            }
            .build()

        val call = client.newCall(request)
        val cancelledByCoroutine = AtomicBoolean(false)

        continuation.invokeOnCancellation {
            cancelledByCoroutine.set(true)
            call.cancel()
        }

        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cancelledByCoroutine.get() || !continuation.isActive) return
                    continuation.resume(
                        HttpExecutionResult.Failure(
                            e.message ?: "Network error. Check your connection and base URL.",
                        ),
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use { currentResponse ->
                            if (currentResponse.isSuccessful) {
                                readBodyBytesWithLimit(
                                    response = currentResponse,
                                    maxBytes = maxResponseBytes,
                                )
                            } else {
                                val errorBody = readErrorBodyTextSafely(currentResponse)
                                HttpExecutionResult.Failure(
                                    formatHttpError(
                                        code = currentResponse.code,
                                        responseBody = errorBody,
                                    ),
                                )
                            }
                        }
                    } catch (e: IOException) {
                        if (cancelledByCoroutine.get() || !continuation.isActive) return
                        val message = if (call.isCanceled()) {
                            "Request timed out."
                        } else {
                            e.message ?: "Network error while reading AI response."
                        }
                        HttpExecutionResult.Failure(message)
                    }

                    if (cancelledByCoroutine.get() || !continuation.isActive) return
                    continuation.resume(result)
                }
            },
        )
    }

    private fun createSameOriginRedirectInterceptor(
        allowedOrigin: HttpUrl,
        allowSameOriginRedirects: Boolean,
    ): Interceptor = Interceptor { chain ->
        var currentRequest = chain.request()

        repeat(MAX_SAME_ORIGIN_REDIRECTS + 1) { attempt ->
            val response = chain.proceed(currentRequest)

            if (!isRedirectStatusCode(response.code)) {
                return@Interceptor response
            }

            val location = response.header("Location")
            if (location.isNullOrBlank()) {
                return@Interceptor response
            }

            val redirectUrl = currentRequest.url.resolve(location)
            if (redirectUrl == null) {
                response.close()
                throw ProtocolException("Invalid redirect URL.")
            }

            if (!isSameOrigin(expectedOrigin = allowedOrigin, candidateUrl = redirectUrl)) {
                response.close()
                throw ProtocolException(CROSS_ORIGIN_REDIRECT_MESSAGE)
            }

            if (!allowSameOriginRedirects) {
                return@Interceptor response
            }

            if (attempt == MAX_SAME_ORIGIN_REDIRECTS) {
                response.close()
                throw ProtocolException("Too many redirects.")
            }

            val nextRequest = buildSameOriginRedirectRequest(
                currentRequest = currentRequest,
                redirectUrl = redirectUrl,
                statusCode = response.code,
            )
            response.close()
            currentRequest = nextRequest
        }

        throw ProtocolException("Too many redirects.")
    }

    private fun isRedirectStatusCode(statusCode: Int): Boolean = statusCode == HTTP_MULT_CHOICE ||
        statusCode == HTTP_MOVED_PERM ||
        statusCode == HTTP_MOVED_TEMP ||
        statusCode == HTTP_SEE_OTHER ||
        statusCode == HTTP_TEMP_REDIRECT ||
        statusCode == HTTP_PERM_REDIRECT

    private fun isSameOrigin(
        expectedOrigin: HttpUrl,
        candidateUrl: HttpUrl,
    ): Boolean = expectedOrigin.scheme == candidateUrl.scheme &&
        expectedOrigin.host == candidateUrl.host &&
        expectedOrigin.port == candidateUrl.port

    private fun buildSameOriginRedirectRequest(
        currentRequest: Request,
        redirectUrl: HttpUrl,
        statusCode: Int,
    ): Request {
        val requestBuilder = currentRequest.newBuilder().url(redirectUrl)
        val method = currentRequest.method
        val preserveMethodAndBody = statusCode == HTTP_TEMP_REDIRECT ||
            statusCode == HTTP_PERM_REDIRECT ||
            method == "GET" ||
            method == "HEAD"

        if (!preserveMethodAndBody) {
            requestBuilder.method("GET", null)
            requestBuilder.removeHeader("Transfer-Encoding")
            requestBuilder.removeHeader("Content-Length")
            requestBuilder.removeHeader("Content-Type")
        }

        return requestBuilder.build()
    }

    private fun readBodyBytesWithLimit(
        response: Response,
        maxBytes: Int,
    ): HttpExecutionResult {
        val body = response.body
        val contentLength = body.contentLength()
        if (contentLength > maxBytes) {
            return HttpExecutionResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
        }

        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var totalBytes = 0

        body.byteStream().use { inputStream ->
            while (true) {
                val read = inputStream.read(buffer)
                if (read == -1) break
                totalBytes += read
                if (totalBytes > maxBytes) {
                    return HttpExecutionResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
                }
                output.write(buffer, 0, read)
            }
        }

        return HttpExecutionResult.Success(
            bytes = output.toByteArray(),
            contentType = body.contentType()?.toString(),
        )
    }

    private fun readErrorBodyTextSafely(response: Response): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var totalBytes = 0

        response.body.byteStream().use { inputStream ->
            while (totalBytes < MAX_ERROR_BODY_BYTES) {
                val toRead = minOf(buffer.size, MAX_ERROR_BODY_BYTES - totalBytes)
                val read = inputStream.read(buffer, 0, toRead)
                if (read == -1) break
                output.write(buffer, 0, read)
                totalBytes += read
            }
        }

        return output.toByteArray().toString(Charsets.UTF_8)
    }

    private fun buildChatCompletionsUrl(baseUrl: String): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        val candidate = when {
            trimmed.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> trimmed

            trimmed.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                trimmed.dropLast(IMAGE_EDITS_SUFFIX.length) + CHAT_COMPLETIONS_SUFFIX
            }

            else -> "$trimmed$CHAT_COMPLETIONS_SUFFIX"
        }

        return validateHttpUrl(candidate)
    }

    private fun buildImageEditsUrl(baseUrl: String): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        val candidate = when {
            trimmed.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> trimmed

            trimmed.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                trimmed.dropLast(CHAT_COMPLETIONS_SUFFIX.length) + IMAGE_EDITS_SUFFIX
            }

            else -> "$trimmed$IMAGE_EDITS_SUFFIX"
        }

        return validateHttpUrl(candidate)
    }

    private fun buildModelsUrl(baseUrl: String): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        val root = when {
            trimmed.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                trimmed.dropLast(CHAT_COMPLETIONS_SUFFIX.length)
            }

            trimmed.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                trimmed.dropLast(IMAGE_EDITS_SUFFIX.length)
            }

            trimmed.endsWith(MODELS_SUFFIX, ignoreCase = true) -> {
                return validateHttpUrl(trimmed)
            }

            else -> trimmed
        }.trimEnd('/')

        if (root.isEmpty()) return null
        return validateHttpUrl("$root$MODELS_SUFFIX")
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

    private fun validateHttpUrl(candidate: String): String? {
        val parsedUrl = candidate.toHttpUrlOrNull() ?: return null
        val validScheme = parsedUrl.scheme.equals("https", ignoreCase = true) ||
            parsedUrl.scheme.equals("http", ignoreCase = true)
        return if (validScheme) parsedUrl.toString() else null
    }

    private fun hasValidChatChoices(responseBody: String): Boolean = try {
        val root = json.parseToJsonElement(responseBody) as? JsonObject
        val firstChoice = (root?.get("choices") as? JsonArray)?.firstOrNull() as? JsonObject
        firstChoice?.get("message") is JsonObject
    } catch (_: SerializationException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun parseModelsResponse(responseBody: String): Set<String>? = try {
        val root = json.parseToJsonElement(responseBody) as? JsonObject ?: return null
        val modelsArray = (root["data"] as? JsonArray) ?: (root["models"] as? JsonArray)
            ?: return null

        val modelIdentifiers = mutableSetOf<String>()
        for (element in modelsArray) {
            if (element !is JsonObject) return null
            val id = element["id"].stringOrNull()?.trim().orEmpty()
            val name = element["name"].stringOrNull()?.trim().orEmpty()
            if (id.isEmpty() && name.isEmpty()) return null
            if (id.isNotEmpty()) modelIdentifiers += id
            if (name.isNotEmpty()) modelIdentifiers += name
        }
        modelIdentifiers
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun containsModel(
        listedModels: Set<String>,
        targetModel: String,
    ): Boolean {
        val normalizedTarget = targetModel.removePrefix("models/")
        return listedModels.any { listedModel ->
            listedModel.equals(targetModel, ignoreCase = true) ||
                listedModel.removePrefix("models/").equals(normalizedTarget, ignoreCase = true)
        }
    }

    private fun hasValidGeminiModelResponse(responseBody: String): Boolean = try {
        val root = json.parseToJsonElement(responseBody) as? JsonObject
        val modelName = root?.get("name").stringOrNull()
        !modelName.isNullOrBlank()
    } catch (_: SerializationException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun formatHttpError(
        code: Int,
        responseBody: String,
    ): String {
        val providerMessage = extractProviderErrorMessage(responseBody)

        return when {
            !providerMessage.isNullOrBlank() -> "HTTP $code: $providerMessage"
            code == 401 || code == 403 -> "Authentication failed (HTTP $code). Check your API key."
            code == 404 -> "Endpoint or model not found (HTTP 404). Check your base URL and model."
            code == 429 -> "Rate limit exceeded (HTTP 429). Please try again later."
            else -> "Request failed (HTTP $code)."
        }
    }

    private fun extractProviderErrorMessage(responseBody: String): String? = try {
        val root = json.parseToJsonElement(responseBody) as? JsonObject
        extractProviderErrorMessage(root)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun extractProviderErrorMessage(root: JsonObject?): String? = when (val errorElement = root?.get("error")) {
        is JsonObject -> errorElement["message"].stringOrNull()
        is JsonPrimitive -> errorElement.contentOrNull
        else -> null
    }

    private fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    private sealed interface ImageCandidate {
        data class Reference(val value: String) : ImageCandidate

        data class RawBase64(
            val base64: String,
            val mimeType: String? = null,
        ) : ImageCandidate
    }

    private sealed interface HttpExecutionResult {
        class Success(
            val bytes: ByteArray,
            val contentType: String?,
        ) : HttpExecutionResult

        data class Failure(val message: String) : HttpExecutionResult
    }

    private companion object {
        const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
        const val IMAGE_EDITS_SUFFIX = "/images/edits"
        const val MODELS_SUFFIX = "/models"
        const val OPENAI_COMPAT_SUFFIX = "/openai"
        const val GEMINI_GENERATE_CONTENT_SUFFIX = ":generateContent"
        const val GEMINI_API_KEY_HEADER = "x-goog-api-key"
        const val JSON_MEDIA_TYPE = "application/json"
        const val PNG_MEDIA_TYPE = "image/png"
        const val DEFAULT_IMAGE_SIZE = "1024x1024"
        const val DEFAULT_STYLE_PROMPT = "modern minimal vector icon"
        const val INVALID_API_KEY_MESSAGE =
            "Invalid API key. Remove any unsupported characters or line breaks."
        const val CROSS_ORIGIN_REDIRECT_MESSAGE =
            "Cross-origin redirects are not allowed for Gemini requests."
        const val IMAGE_SIZE_LIMIT_MESSAGE = "Image response exceeded the 15 MB size limit."
        const val SVG_UNSUPPORTED_MESSAGE = "AI returned an SVG image, which is not supported."

        const val HTTP_MULT_CHOICE = 300
        const val HTTP_MOVED_PERM = 301
        const val HTTP_MOVED_TEMP = 302
        const val HTTP_SEE_OTHER = 303
        const val HTTP_TEMP_REDIRECT = 307
        const val HTTP_PERM_REDIRECT = 308
        const val MAX_SAME_ORIGIN_REDIRECTS = 20

        const val GENERATE_CONNECT_TIMEOUT_SECONDS = 15L
        const val GENERATE_READ_TIMEOUT_SECONDS = 120L
        const val GENERATE_WRITE_TIMEOUT_SECONDS = 30L
        const val GENERATE_CALL_TIMEOUT_MILLIS = 180_000L
        const val DOWNLOAD_CONNECT_TIMEOUT_SECONDS = 15L
        const val DOWNLOAD_READ_TIMEOUT_SECONDS = 45L
        const val DOWNLOAD_CALL_TIMEOUT_MILLIS = 60_000L
        const val TEST_CONNECT_TIMEOUT_SECONDS = 10L
        const val TEST_READ_TIMEOUT_SECONDS = 20L
        const val TEST_WRITE_TIMEOUT_SECONDS = 15L
        const val TEST_CALL_TIMEOUT_MILLIS = 30_000L

        const val MAX_IMAGE_BYTES = 15 * 1024 * 1024
        const val MAX_BASE64_CHARS = 20 * 1024 * 1024
        const val MAX_JSON_RESPONSE_BYTES = 25 * 1024 * 1024
        const val MAX_TEST_RESPONSE_BYTES = 2 * 1024 * 1024
        const val MAX_ERROR_BODY_BYTES = 64 * 1024
        const val STREAM_BUFFER_SIZE = 8 * 1024
        const val MAX_TEXT_SNIPPET_LENGTH = 120

        val DATA_URI_REGEX = Regex(
            pattern = """data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=\s]+""",
            option = RegexOption.IGNORE_CASE,
        )

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
