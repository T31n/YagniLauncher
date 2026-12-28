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

import android.content.Context
import com.eblan.launcher.data.network.R

internal class AndroidAiIconsNetworkMessages(
    private val context: Context,
) : AiIconsNetworkMessages {
    override fun invalidBaseUrl(): String = context.getString(R.string.ai_icons_network_invalid_base_url)

    override fun invalidBaseUrlOrModel(): String = context.getString(R.string.ai_icons_network_invalid_base_url_or_model)

    override fun invalidApiKey(): String = context.getString(R.string.ai_icons_network_invalid_api_key)

    override fun requestTimedOut(): String = context.getString(R.string.ai_icons_network_request_timed_out)

    override fun connectionError(): String = context.getString(R.string.ai_icons_network_connection_error)

    override fun responseReadError(): String = context.getString(R.string.ai_icons_network_response_read_error)

    override fun imageSizeLimitExceeded(): String = context.getString(R.string.ai_icons_network_image_size_limit)

    override fun svgUnsupported(): String = context.getString(R.string.ai_icons_network_svg_unsupported)

    override fun invalidImage(): String = context.getString(R.string.ai_icons_network_invalid_image)

    override fun crossOriginRedirectNotAllowed(): String = context.getString(R.string.ai_icons_network_cross_origin_redirect)

    override fun invalidRedirectUrl(): String = context.getString(R.string.ai_icons_network_invalid_redirect_url)

    override fun requestFailedWithHttpCode(code: Int): String = context.getString(R.string.ai_icons_network_request_failed_http, code)

    override fun responseNotJsonOrImageData(): String = context.getString(R.string.ai_icons_network_response_not_json_or_image)

    override fun responseMissingMessage(): String = context.getString(R.string.ai_icons_network_response_missing_message)

    override fun responseMissingImageData(): String = context.getString(R.string.ai_icons_network_response_missing_image_data)

    override fun responseMissingBase64OrUrlImageData(): String = context.getString(R.string.ai_icons_network_response_missing_b64_or_url)

    override fun responseMissingImageSupport(): String = context.getString(R.string.ai_icons_network_response_missing_image_support)

    override fun textInsteadOfImage(textSnippet: String): String = context.getString(R.string.ai_icons_network_text_instead_of_image, textSnippet)

    override fun geminiBlockedRequest(blockReason: String): String = context.getString(R.string.ai_icons_network_gemini_blocked, blockReason)

    override fun geminiNoImageForFinishReason(finishReason: String): String = context.getString(R.string.ai_icons_network_gemini_no_image, finishReason)

    override fun emptyImage(): String = context.getString(R.string.ai_icons_network_empty_image)

    override fun emptyImageData(): String = context.getString(R.string.ai_icons_network_empty_image_data)

    override fun invalidBase64ImageData(): String = context.getString(R.string.ai_icons_network_invalid_base64)

    override fun malformedImageDataUri(): String = context.getString(R.string.ai_icons_network_malformed_data_uri)

    override fun unsupportedImageDataUriFormat(): String = context.getString(R.string.ai_icons_network_unsupported_data_uri)

    override fun invalidImageUrl(): String = context.getString(R.string.ai_icons_network_invalid_image_url)

    override fun downloadedUrlNotImage(): String = context.getString(R.string.ai_icons_network_downloaded_not_image)

    override fun downloadedImageEmpty(): String = context.getString(R.string.ai_icons_network_downloaded_empty)

    override fun tooManyRedirects(): String = context.getString(R.string.ai_icons_network_too_many_redirects)

    override fun authenticationFailed(code: Int): String = context.getString(R.string.ai_icons_network_authentication_failed, code)

    override fun endpointNotFound(): String = context.getString(R.string.ai_icons_network_endpoint_not_found)

    override fun rateLimitExceeded(code: Int): String = context.getString(R.string.ai_icons_network_rate_limit_exceeded, code)

    override fun providerError(code: Int, providerMessage: String): String = context.getString(R.string.ai_icons_network_provider_error, code, providerMessage)

    override fun invalidChatCompletionResponse(): String = context.getString(R.string.ai_icons_network_invalid_chat_completion_response)

    override fun invalidGeminiModelResponse(): String = context.getString(R.string.ai_icons_network_invalid_gemini_model_response)

    override fun invalidModelsResponse(): String = context.getString(R.string.ai_icons_network_invalid_models_response)
}
