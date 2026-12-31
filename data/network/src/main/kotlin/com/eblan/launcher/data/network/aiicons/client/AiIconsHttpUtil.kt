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

import com.eblan.launcher.data.network.aiicons.AiIconsNetworkMessages
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

internal const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
internal const val IMAGE_EDITS_SUFFIX = "/images/edits"
internal const val MODELS_SUFFIX = "/models"
internal const val JSON_MEDIA_TYPE = "application/json"
internal const val PNG_MEDIA_TYPE = "image/png"
internal const val MAX_TEXT_SNIPPET_LENGTH = 120

internal val aiIconsJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

internal fun validateHttpUrl(candidate: String): String? {
    val parsedUrl = candidate.toHttpUrlOrNull() ?: return null
    val validScheme = parsedUrl.scheme.equals("https", ignoreCase = true) ||
        (parsedUrl.scheme.equals("http", ignoreCase = true) && isLoopbackHost(parsedUrl.host))
    return if (validScheme) parsedUrl.toString() else null
}

internal fun rewriteProviderUrl(
    baseUrl: String,
    transformPath: (String) -> String?,
): String? {
    val validatedUrl = validateHttpUrl(baseUrl)?.toHttpUrlOrNull() ?: return null
    val rawPath = validatedUrl.encodedPath.trimEnd('/')
    val newPath = transformPath(rawPath) ?: return null
    val normalizedPath = if (newPath.startsWith("/")) newPath else "/$newPath"

    val updatedUrl = try {
        validatedUrl.newBuilder()
            .encodedPath(normalizedPath)
            .build()
    } catch (_: IllegalArgumentException) {
        return null
    }
    return validateHttpUrl(updatedUrl.toString())
}

internal fun parseJsonObjectOrNull(text: String): JsonObject? = try {
    aiIconsJson.parseToJsonElement(text) as? JsonObject
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

internal fun formatHttpError(
    code: Int,
    responseBody: String,
    messages: AiIconsNetworkMessages,
): String {
    val providerMessage = extractProviderErrorMessage(responseBody)

    return when {
        !providerMessage.isNullOrBlank() -> messages.providerError(code, providerMessage)
        code == 401 || code == 403 -> messages.authenticationFailed(code)
        code == 404 -> messages.endpointNotFound()
        code == 429 -> messages.rateLimitExceeded(code)
        else -> messages.requestFailedWithHttpCode(code)
    }
}

internal fun extractProviderErrorMessage(responseBody: String): String? = extractProviderErrorMessage(parseJsonObjectOrNull(responseBody))

internal fun extractProviderErrorMessage(root: JsonObject?): String? = when (val errorElement = root?.get("error")) {
    is JsonObject -> errorElement["message"].stringOrNull()
    is JsonPrimitive -> errorElement.contentOrNull
    else -> null
}

internal fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun isLoopbackHost(host: String): Boolean {
    val normalizedHost = host.lowercase(Locale.US).removePrefix("[").removeSuffix("]")
    return normalizedHost == "localhost" ||
        normalizedHost == "127.0.0.1" ||
        normalizedHost == "::1" ||
        normalizedHost == "0:0:0:0:0:0:0:1"
}
