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
package com.eblan.launcher.feature.settings.icons.util

import com.eblan.launcher.domain.model.userdata.AiIconsSettings
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal fun AiIconsSettings.sanitized(): AiIconsSettings = copy(
    baseUrl = baseUrl.trim(),
    model = model.trim(),
    apiKey = apiKey.trim(),
)

internal fun isValidPathSegment(value: String): Boolean = value.isNotBlank() &&
    value == value.trim() &&
    value != "." &&
    value != ".." &&
    !value.contains('/') &&
    !value.contains('\\')

internal fun isValidHttpUrl(value: String): Boolean = try {
    val uri = URI(value)
    val scheme = uri.scheme?.lowercase(Locale.US)
    val host = uri.host
    val validScheme = scheme == "https" ||
        (scheme == "http" && host != null && isLoopbackHost(host))
    validScheme &&
        !host.isNullOrBlank() &&
        (uri.port == -1 || uri.port in 1..65535)
} catch (_: URISyntaxException) {
    false
}

private fun isLoopbackHost(host: String): Boolean {
    val normalizedHost = host.lowercase(Locale.US).removePrefix("[").removeSuffix("]")
    return normalizedHost == "localhost" ||
        normalizedHost == "127.0.0.1" ||
        normalizedHost == "::1" ||
        normalizedHost == "0:0:0:0:0:0:0:1"
}

internal fun isValidHeaderValue(value: String): Boolean = value.all { currentChar ->
    currentChar in '\u0020'..'\u007E'
}
