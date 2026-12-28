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
package com.eblan.launcher.data.network.aiorganizer

import android.content.Context
import com.eblan.launcher.data.network.R

internal class AndroidAiOrganizerNetworkMessages(
    private val context: Context,
) : AiOrganizerNetworkMessages {
    override fun invalidBaseUrl(): String = context.getString(R.string.ai_organizer_network_invalid_base_url)

    override fun invalidApiKey(): String = context.getString(R.string.ai_organizer_network_invalid_api_key)

    override fun endpointInvalidChatResponse(): String = context.getString(R.string.ai_organizer_network_endpoint_invalid_chat_response)

    override fun networkErrorFallback(): String = context.getString(R.string.ai_organizer_network_network_error_fallback)

    override fun responseReadErrorFallback(): String = context.getString(R.string.ai_organizer_network_response_read_error_fallback)

    override fun providerHttpError(
        code: Int,
        providerMessage: String,
    ): String = context.getString(R.string.ai_organizer_network_provider_http_error, code, providerMessage)

    override fun authenticationFailed(code: Int): String = context.getString(R.string.ai_organizer_network_authentication_failed, code)

    override fun endpointOrModelNotFound(): String = context.getString(R.string.ai_organizer_network_endpoint_or_model_not_found)

    override fun rateLimitExceeded(): String = context.getString(R.string.ai_organizer_network_rate_limit_exceeded)

    override fun requestFailedWithHttpCode(code: Int): String = context.getString(R.string.ai_organizer_network_request_failed_http, code)

    override fun aiResponseEmpty(): String = context.getString(R.string.ai_organizer_network_response_empty)

    override fun aiResponseNotJson(): String = context.getString(R.string.ai_organizer_network_response_not_json)

    override fun aiResponseMissingGroupsField(): String = context.getString(R.string.ai_organizer_network_response_missing_groups)

    override fun failedToParseAiJsonResponse(): String = context.getString(R.string.ai_organizer_network_parse_failed)
}
