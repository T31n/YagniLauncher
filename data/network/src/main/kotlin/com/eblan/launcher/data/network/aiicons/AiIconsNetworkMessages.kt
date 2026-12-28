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

internal interface AiIconsNetworkMessages {
    fun invalidBaseUrl(): String

    fun invalidBaseUrlOrModel(): String

    fun invalidApiKey(): String

    fun requestTimedOut(): String

    fun connectionError(): String

    fun responseReadError(): String

    fun imageSizeLimitExceeded(): String

    fun svgUnsupported(): String

    fun invalidImage(): String

    fun crossOriginRedirectNotAllowed(): String

    fun invalidRedirectUrl(): String

    fun requestFailedWithHttpCode(code: Int): String

    fun responseNotJsonOrImageData(): String

    fun responseMissingMessage(): String

    fun responseMissingImageData(): String

    fun responseMissingBase64OrUrlImageData(): String

    fun responseMissingImageSupport(): String

    fun textInsteadOfImage(textSnippet: String): String

    fun geminiBlockedRequest(blockReason: String): String

    fun geminiNoImageForFinishReason(finishReason: String): String

    fun emptyImage(): String

    fun emptyImageData(): String

    fun invalidBase64ImageData(): String

    fun malformedImageDataUri(): String

    fun unsupportedImageDataUriFormat(): String

    fun invalidImageUrl(): String

    fun downloadedUrlNotImage(): String

    fun downloadedImageEmpty(): String

    fun tooManyRedirects(): String

    fun authenticationFailed(code: Int): String

    fun endpointNotFound(): String

    fun rateLimitExceeded(code: Int): String

    fun providerError(code: Int, providerMessage: String): String

    fun invalidChatCompletionResponse(): String

    fun invalidGeminiModelResponse(): String

    fun invalidModelsResponse(): String
}
