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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.util.Base64
import java.util.Locale

internal class AiIconsImageResolver(
    private val httpClient: AiIconsHttpClient,
) {
    fun extractDirectImageResult(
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

    fun extractImageCandidateFromMessage(message: JsonObject): ImageCandidate? {
        val imagesArray = message["images"] as? JsonArray
        if (imagesArray != null) {
            for (element in imagesArray) {
                extractImageCandidateFromElement(element)?.let { candidate -> return candidate }
            }
        }

        when (val content = message["content"]) {
            is JsonArray -> {
                for (element in content) {
                    extractImageCandidateFromElement(element)?.let { candidate -> return candidate }
                }
            }

            is JsonPrimitive -> {
                val text = content.contentOrNull
                if (!text.isNullOrBlank()) {
                    extractImageReferenceFromText(text)?.let { reference ->
                        return ImageCandidate.Reference(reference)
                    }
                }
            }

            else -> Unit
        }

        return null
    }

    fun extractImageCandidateFromElement(element: JsonElement): ImageCandidate? = extractExplicitImageCandidateFromElement(element)
        ?: extractTextImageCandidateFromElement(element)

    fun extractInlineDataImageCandidate(element: JsonElement): ImageCandidate? {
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

    fun extractExplicitImageCandidateFromElement(element: JsonElement): ImageCandidate? {
        if (element !is JsonObject) return null

        extractInlineDataImageCandidate(element)?.let { inlineCandidate ->
            return inlineCandidate
        }

        val imageUrlString = when (val imageUrlElement = element["image_url"]) {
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

    fun extractTextImageCandidateFromElement(element: JsonElement): ImageCandidate? = when (element) {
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

    fun extractTextSnippetFromMessage(message: JsonObject): String? {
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

    suspend fun resolveImageCandidate(candidate: ImageCandidate): AiIconNetworkResult = when (candidate) {
        is ImageCandidate.Reference -> resolveImageReference(candidate.value)

        is ImageCandidate.RawBase64 -> {
            if (candidate.mimeType?.contains("svg", ignoreCase = true) == true) {
                AiIconNetworkResult.Failure(SVG_UNSUPPORTED_MESSAGE)
            } else {
                decodeBase64Image(candidate.base64)
            }
        }
    }

    suspend fun resolveImageReference(reference: String): AiIconNetworkResult {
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

    fun decodeBase64Image(rawBase64: String): AiIconNetworkResult {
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

    private fun extractImageReferenceFromText(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.startsWith("data:image/", ignoreCase = true)) {
            return trimmed
        }

        DATA_URI_REGEX.find(trimmed)?.value?.let { match -> return match }

        extractMarkdownImageUrl(trimmed)?.let { url -> return url }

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

        return when (val httpResult = httpClient.executeDownloadRequest(request)) {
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

    private companion object {
        const val MAX_BASE64_CHARS = 20 * 1024 * 1024

        val DATA_URI_REGEX = Regex(
            pattern = """data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=\s]+""",
            option = RegexOption.IGNORE_CASE,
        )
    }
}

internal sealed interface ImageCandidate {
    data class Reference(val value: String) : ImageCandidate

    data class RawBase64(
        val base64: String,
        val mimeType: String? = null,
    ) : ImageCandidate
}
