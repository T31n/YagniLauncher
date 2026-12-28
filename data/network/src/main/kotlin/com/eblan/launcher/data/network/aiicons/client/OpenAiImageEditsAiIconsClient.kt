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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

internal class OpenAiImageEditsAiIconsClient(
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
        val endpointUrl = buildImageEditsUrl(baseUrl)
            ?: return AiIconNetworkResult.Failure(messages.invalidBaseUrl())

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

        val request = httpClient.buildBearerPostRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = "$JSON_MEDIA_TYPE, image/*",
            requestBody = multipartBody,
        ) ?: return AiIconNetworkResult.Failure(messages.invalidApiKey())

        val generationDeadlineNanos = httpClient.createGenerationDeadlineNanos()
        return when (val httpResult = httpClient.executeGenerateRequest(request, restrictRedirectsToSameOrigin = false)) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> parseImageEditsResponse(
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
        val endpointUrl = buildModelsUrl(baseUrl)
            ?: return AiConnectionTestResult.Failure(messages.invalidBaseUrl())

        val request = httpClient.buildBearerGetRequest(
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            acceptHeader = JSON_MEDIA_TYPE,
        ) ?: return AiConnectionTestResult.Failure(messages.invalidApiKey())

        return when (val httpResult = httpClient.executeTestRequest(request, restrictRedirectsToSameOrigin = false)) {
            is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val bodyText = httpResult.bytes.toString(Charsets.UTF_8)
                val providerError = extractProviderErrorMessage(bodyText)
                val listedModels = parseModelsResponse(bodyText)

                when {
                    !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                    listedModels == null -> AiConnectionTestResult.Failure(
                        messages.invalidModelsResponse(),
                    )

                    containsModel(listedModels = listedModels, targetModel = model) -> {
                        AiConnectionTestResult.Success
                    }

                    else -> AiConnectionTestResult.EndpointConnected
                }
            }
        }
    }

    private fun buildImageEditsUrl(baseUrl: String): String? = rewriteProviderUrl(baseUrl) { currentPath ->
        when {
            currentPath.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> currentPath

            currentPath.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(CHAT_COMPLETIONS_SUFFIX.length) + IMAGE_EDITS_SUFFIX
            }

            currentPath.endsWith(MODELS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(MODELS_SUFFIX.length) + IMAGE_EDITS_SUFFIX
            }

            else -> "$currentPath$IMAGE_EDITS_SUFFIX"
        }
    }

    private fun buildModelsUrl(baseUrl: String): String? = rewriteProviderUrl(baseUrl) { currentPath ->
        when {
            currentPath.endsWith(MODELS_SUFFIX, ignoreCase = true) -> currentPath

            currentPath.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(CHAT_COMPLETIONS_SUFFIX.length) + MODELS_SUFFIX
            }

            currentPath.endsWith(IMAGE_EDITS_SUFFIX, ignoreCase = true) -> {
                currentPath.dropLast(IMAGE_EDITS_SUFFIX.length) + MODELS_SUFFIX
            }

            else -> "$currentPath$MODELS_SUFFIX"
        }
    }

    private suspend fun parseImageEditsResponse(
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

        val firstItem = (root["data"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: return AiIconNetworkResult.Failure(messages.responseMissingImageData())

        val candidates = buildList {
            val b64Json = firstItem["b64_json"].stringOrNull()
            if (!b64Json.isNullOrBlank()) {
                add(ImageCandidate.RawBase64(base64 = b64Json, mimeType = null))
            }

            val url = firstItem["url"].stringOrNull()
            if (!url.isNullOrBlank()) {
                add(ImageCandidate.Reference(url.trim()))
            }
        }

        if (candidates.isEmpty()) {
            return AiIconNetworkResult.Failure(
                messages.responseMissingBase64OrUrlImageData(),
            )
        }

        val downloadDeadlineNanos =
            httpClient.createDownloadDeadlineNanos(generationDeadlineNanos)
        return imageResolver.resolveFirstValidCandidate(
            candidates = candidates,
            downloadDeadlineNanos = downloadDeadlineNanos,
        ) ?: AiIconNetworkResult.Failure(
            messages.responseMissingBase64OrUrlImageData(),
        )
    }

    private fun parseModelsResponse(responseBody: String): Set<String>? {
        val root = parseJsonObjectOrNull(responseBody) ?: return null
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
        return modelIdentifiers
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

    private companion object {
        const val DEFAULT_IMAGE_SIZE = "1024x1024"
    }
}
