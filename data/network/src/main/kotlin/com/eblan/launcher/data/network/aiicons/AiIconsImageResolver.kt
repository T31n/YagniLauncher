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

import com.eblan.launcher.data.network.aiicons.client.AiIconsHttpClient
import com.eblan.launcher.data.network.aiicons.client.HttpExecutionResult
import com.eblan.launcher.data.network.aiicons.client.MAX_TEXT_SNIPPET_LENGTH
import com.eblan.launcher.data.network.aiicons.client.stringOrNull
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.platform.ImageSerializer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    private val messages: AiIconsNetworkMessages,
    private val httpClient: AiIconsHttpClient,
    private val imageValidator: (ByteArray) -> Boolean,
) {
    fun extractDirectImageResult(
        httpResult: HttpExecutionResult.Success,
    ): AiIconNetworkResult? {
        val contentType = httpResult.contentType?.lowercase(Locale.US) ?: return null
        if (!contentType.startsWith("image/")) return null

        if (contentType.contains("svg")) {
            return AiIconNetworkResult.Failure(messages.svgUnsupported())
        }

        return validateImageBytes(httpResult.bytes)
    }

    fun extractImageCandidatesFromMessage(message: JsonObject): List<ImageCandidate> {
        val candidates = mutableListOf<ImageCandidate>()

        val imagesArray = message["images"] as? JsonArray
        if (imagesArray != null) {
            for (element in imagesArray) {
                candidates += extractImageCandidatesFromElement(element)
            }
        }

        when (val content = message["content"]) {
            is JsonArray -> {
                for (element in content) {
                    candidates += extractImageCandidatesFromElement(element)
                }
            }

            is JsonPrimitive -> {
                val text = content.contentOrNull
                if (!text.isNullOrBlank()) {
                    extractImageReferenceFromText(text)?.let { reference ->
                        candidates += ImageCandidate.Reference(reference)
                    }
                }
            }

            else -> Unit
        }

        return candidates
    }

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

    fun extractExplicitImageCandidatesFromElement(element: JsonElement): List<ImageCandidate> {
        if (element !is JsonObject) return emptyList()

        val candidates = mutableListOf<ImageCandidate>()

        val imageUrlString = when (val imageUrlElement = element["image_url"]) {
            is JsonObject -> imageUrlElement["url"].stringOrNull()
            is JsonPrimitive -> imageUrlElement.contentOrNull
            else -> null
        }
        if (!imageUrlString.isNullOrBlank()) {
            candidates += ImageCandidate.Reference(imageUrlString.trim())
        }

        val directUrl = element["url"].stringOrNull()
        if (!directUrl.isNullOrBlank()) {
            candidates += ImageCandidate.Reference(directUrl.trim())
        }

        val b64Json = element["b64_json"].stringOrNull()
        if (!b64Json.isNullOrBlank()) {
            candidates += ImageCandidate.RawBase64(base64 = b64Json, mimeType = null)
        }

        val dataField = element["data"].stringOrNull()
        if (!dataField.isNullOrBlank()) {
            candidates += ImageCandidate.RawBase64(base64 = dataField, mimeType = null)
        }

        return candidates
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

    suspend fun resolveFirstValidCandidate(
        candidates: List<ImageCandidate>,
        downloadDeadlineNanos: Long,
    ): AiIconNetworkResult? {
        var firstFailure: AiIconNetworkResult.Failure? = null

        for (candidate in candidates) {
            currentCoroutineContext().ensureActive()
            when (
                val resolved = resolveImageCandidate(
                    candidate = candidate,
                    downloadDeadlineNanos = downloadDeadlineNanos,
                )
            ) {
                is AiIconNetworkResult.Success -> {
                    currentCoroutineContext().ensureActive()
                    return resolved
                }

                is AiIconNetworkResult.Failure -> {
                    if (firstFailure == null) {
                        firstFailure = resolved
                    }
                }
            }
        }

        return firstFailure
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

    private fun extractImageCandidatesFromElement(element: JsonElement): List<ImageCandidate> {
        val candidates = mutableListOf<ImageCandidate>()
        candidates += extractExplicitImageCandidatesFromElement(element)
        extractInlineDataImageCandidate(element)?.let { inlineCandidate ->
            candidates += inlineCandidate
        }
        extractTextImageCandidateFromElement(element)?.let { textCandidate ->
            candidates += textCandidate
        }
        return candidates
    }

    private suspend fun resolveImageCandidate(
        candidate: ImageCandidate,
        downloadDeadlineNanos: Long,
    ): AiIconNetworkResult = when (candidate) {
        is ImageCandidate.Reference -> resolveImageReference(
            reference = candidate.value,
            downloadDeadlineNanos = downloadDeadlineNanos,
        )

        is ImageCandidate.RawBase64 -> {
            if (candidate.mimeType?.contains("svg", ignoreCase = true) == true) {
                AiIconNetworkResult.Failure(messages.svgUnsupported())
            } else {
                decodeBase64Image(candidate.base64)
            }
        }
    }

    private suspend fun resolveImageReference(
        reference: String,
        downloadDeadlineNanos: Long,
    ): AiIconNetworkResult {
        val trimmed = reference.trim()

        if (trimmed.startsWith("data:", ignoreCase = true)) {
            val commaIndex = trimmed.indexOf(',')
            if (commaIndex <= 0) {
                return AiIconNetworkResult.Failure(messages.malformedImageDataUri())
            }

            val metadata = trimmed.substring(5, commaIndex).lowercase(Locale.US)
            if (!metadata.startsWith("image/") || !metadata.contains(";base64")) {
                return AiIconNetworkResult.Failure(messages.unsupportedImageDataUriFormat())
            }

            if (metadata.contains("svg")) {
                return AiIconNetworkResult.Failure(messages.svgUnsupported())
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
            return downloadImageBytes(
                imageUrl = parsedUrl.toString(),
                downloadDeadlineNanos = downloadDeadlineNanos,
            )
        }

        return decodeBase64Image(trimmed)
    }

    private fun decodeBase64Image(rawBase64: String): AiIconNetworkResult {
        val cleaned = rawBase64.filterNot(Char::isWhitespace)
        if (cleaned.isEmpty()) {
            return AiIconNetworkResult.Failure(messages.emptyImageData())
        }

        if (cleaned.length > MAX_BASE64_CHARS) {
            return AiIconNetworkResult.Failure(messages.imageSizeLimitExceeded())
        }

        val decoded = try {
            Base64.getDecoder().decode(cleaned)
        } catch (_: IllegalArgumentException) {
            return AiIconNetworkResult.Failure(messages.invalidBase64ImageData())
        }

        return validateImageBytes(decoded)
    }

    private fun validateImageBytes(bytes: ByteArray): AiIconNetworkResult = when {
        bytes.isEmpty() -> AiIconNetworkResult.Failure(messages.emptyImage())

        bytes.size > ImageSerializer.MAX_IMAGE_BYTES -> AiIconNetworkResult.Failure(messages.imageSizeLimitExceeded())

        isSvgPayload(bytes) -> AiIconNetworkResult.Failure(messages.svgUnsupported())

        !hasSupportedRasterImageSignature(bytes) || !imageValidator(bytes) -> {
            AiIconNetworkResult.Failure(messages.invalidImage())
        }

        else -> AiIconNetworkResult.Success(bytes)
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

    private suspend fun downloadImageBytes(
        imageUrl: String,
        downloadDeadlineNanos: Long,
    ): AiIconNetworkResult {
        val remainingMillis = httpClient.remainingMillis(downloadDeadlineNanos)
        if (remainingMillis <= 0L) {
            return AiIconNetworkResult.Failure(messages.requestTimedOut())
        }

        val request = try {
            Request.Builder()
                .url(imageUrl)
                .header("Accept", "image/*")
                .get()
                .build()
        } catch (_: IllegalArgumentException) {
            return AiIconNetworkResult.Failure(messages.invalidImageUrl())
        }

        val cappedTimeoutMillis = minOf(httpClient.downloadCallTimeoutMillis, remainingMillis)
        val httpResult = httpClient.executeDownloadRequest(
            request = request,
            callTimeoutMillis = cappedTimeoutMillis,
        )

        return when (httpResult) {
            is HttpExecutionResult.Failure -> AiIconNetworkResult.Failure(httpResult.message)

            is HttpExecutionResult.Success -> {
                val contentType = httpResult.contentType?.lowercase(Locale.US)
                when {
                    contentType != null && contentType.contains("svg") -> {
                        AiIconNetworkResult.Failure(messages.svgUnsupported())
                    }

                    contentType != null &&
                        !contentType.startsWith("image/") &&
                        !contentType.startsWith("application/octet-stream") -> {
                        AiIconNetworkResult.Failure(messages.downloadedUrlNotImage())
                    }

                    httpResult.bytes.isEmpty() -> {
                        AiIconNetworkResult.Failure(messages.downloadedImageEmpty())
                    }

                    else -> validateImageBytes(httpResult.bytes)
                }
            }
        }
    }

    companion object {
        private const val MAX_BASE64_CHARS = 20 * 1024 * 1024
        private const val SVG_SNIFF_PREFIX_BYTES = 512

        private val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        )
        private val JPEG_SIGNATURE = byteArrayOf(
            0xFF.toByte(),
            0xD8.toByte(),
            0xFF.toByte(),
        )
        private val GIF87A_SIGNATURE = "GIF87a".toByteArray(Charsets.US_ASCII)
        private val GIF89A_SIGNATURE = "GIF89a".toByteArray(Charsets.US_ASCII)
        private val RIFF_SIGNATURE = "RIFF".toByteArray(Charsets.US_ASCII)
        private val WEBP_SIGNATURE = "WEBP".toByteArray(Charsets.US_ASCII)
        private val BMP_SIGNATURE = "BM".toByteArray(Charsets.US_ASCII)
        private val ICO_SIGNATURE = byteArrayOf(0x00, 0x00, 0x01, 0x00)
        private val FTYP_SIGNATURE = "ftyp".toByteArray(Charsets.US_ASCII)
        private val SUPPORTED_ISOBMFF_IMAGE_BRANDS = setOf(
            "heic",
            "heix",
            "hevc",
            "hevx",
            "mif1",
            "msf1",
            "avif",
            "avis",
        )

        private val DATA_URI_REGEX = Regex(
            pattern = """data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=\s]+""",
            option = RegexOption.IGNORE_CASE,
        )

        fun hasSupportedRasterImageSignature(bytes: ByteArray): Boolean = hasBytesAt(bytes, 0, PNG_SIGNATURE) ||
            hasBytesAt(bytes, 0, JPEG_SIGNATURE) ||
            hasBytesAt(bytes, 0, GIF87A_SIGNATURE) ||
            hasBytesAt(bytes, 0, GIF89A_SIGNATURE) ||
            (hasBytesAt(bytes, 0, RIFF_SIGNATURE) && hasBytesAt(bytes, 8, WEBP_SIGNATURE)) ||
            (bytes.size >= 14 && hasBytesAt(bytes, 0, BMP_SIGNATURE)) ||
            (bytes.size >= 6 && hasBytesAt(bytes, 0, ICO_SIGNATURE)) ||
            hasSupportedIsobmffImageSignature(bytes)

        private fun isSvgPayload(bytes: ByteArray): Boolean {
            if (bytes.isEmpty()) return false
            val prefixLength = minOf(bytes.size, SVG_SNIFF_PREFIX_BYTES)
            var offset = 0
            if (prefixLength >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            ) {
                offset = 3
            }

            val header = String(bytes, offset, prefixLength - offset, Charsets.UTF_8)
                .trimStart()
                .lowercase(Locale.US)
            return header.startsWith("<svg") ||
                (
                    (
                        header.startsWith("<?xml") ||
                            header.startsWith("<!--") ||
                            header.startsWith("<!doctype svg")
                        ) &&
                        header.contains("<svg")
                    )
        }

        private fun hasSupportedIsobmffImageSignature(bytes: ByteArray): Boolean {
            if (bytes.size < 12 || !hasBytesAt(bytes, 4, FTYP_SIGNATURE)) {
                return false
            }

            val brand = String(bytes, 8, 4, Charsets.US_ASCII)
            return brand in SUPPORTED_ISOBMFF_IMAGE_BRANDS
        }

        private fun hasBytesAt(
            bytes: ByteArray,
            offset: Int,
            expected: ByteArray,
        ): Boolean {
            if (offset < 0 || bytes.size < offset + expected.size) {
                return false
            }

            for (index in expected.indices) {
                if (bytes[offset + index] != expected[index]) {
                    return false
                }
            }
            return true
        }
    }
}

internal sealed interface ImageCandidate {
    data class Reference(val value: String) : ImageCandidate

    data class RawBase64(
        val base64: String,
        val mimeType: String?,
    ) : ImageCandidate
}
