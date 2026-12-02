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

import com.eblan.launcher.domain.common.Dispatcher
import com.eblan.launcher.domain.common.EblanDispatchers
import com.eblan.launcher.domain.model.search.SearchWebSuggestionItem
import com.eblan.launcher.domain.model.userdata.WebSearchProviderType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class WebSuggestionDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @param:Dispatcher(EblanDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun getSearchWebSuggestionItems(
        query: String,
        webSearchProviderType: WebSearchProviderType,
        customWebSearchUrl: String,
        customWebSuggestionsUrl: String,
        maxWebSuggestionResults: Int,
        webSuggestionTimeoutMillis: Int,
    ): List<SearchWebSuggestionItem> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() || maxWebSuggestionResults <= 0) {
            return emptyList()
        }

        val searchUrlTemplate = getSearchUrlTemplate(
            webSearchProviderType = webSearchProviderType,
            customWebSearchUrl = customWebSearchUrl,
        )
        if (!isValidHttpUrlTemplate(searchUrlTemplate)) {
            return emptyList()
        }

        val suggestionsUrlTemplate = getSuggestionsUrlTemplate(
            webSearchProviderType = webSearchProviderType,
            customWebSuggestionsUrl = customWebSuggestionsUrl,
        )
        val suggestionsUrl = formatUrlTemplate(
            urlTemplate = suggestionsUrlTemplate,
            query = trimmedQuery,
        ) ?: return emptyList()

        val timeoutMillis = webSuggestionTimeoutMillis.coerceIn(
            minimumValue = MIN_TIMEOUT_MILLIS,
            maximumValue = MAX_TIMEOUT_MILLIS,
        )

        return withContext(ioDispatcher) {
            val responseBody = fetchResponseBody(
                suggestionsUrl = suggestionsUrl,
                timeoutMillis = timeoutMillis,
            ) ?: return@withContext emptyList()

            parseSuggestions(responseBody)
                .asSequence()
                .map { currentSuggestion -> currentSuggestion.trim() }
                .filter { currentSuggestion -> currentSuggestion.isNotEmpty() }
                .distinct()
                .take(maxWebSuggestionResults)
                .mapNotNull { currentSuggestion ->
                    val searchUrl = formatUrlTemplate(
                        urlTemplate = searchUrlTemplate,
                        query = currentSuggestion,
                    ) ?: return@mapNotNull null

                    SearchWebSuggestionItem(
                        suggestion = currentSuggestion,
                        searchUrl = searchUrl,
                    )
                }
                .toList()
        }
    }

    fun buildSearchUrl(
        query: String,
        webSearchProviderType: WebSearchProviderType,
        customWebSearchUrl: String,
    ): String? {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return null
        }

        val searchUrlTemplate = getSearchUrlTemplate(
            webSearchProviderType = webSearchProviderType,
            customWebSearchUrl = customWebSearchUrl,
        )

        return formatUrlTemplate(
            urlTemplate = searchUrlTemplate,
            query = trimmedQuery,
        )
    }

    private suspend fun fetchResponseBody(
        suggestionsUrl: String,
        timeoutMillis: Int,
    ): String? {
        val request = try {
            Request.Builder()
                .url(suggestionsUrl)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
        } catch (_: IllegalArgumentException) {
            return null
        }

        val client = okHttpClient.newBuilder()
            .callTimeout(timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .connectTimeout(timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMillis.toLong(), TimeUnit.MILLISECONDS)
            .build()

        val call = client.newCall(request)

        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                call.cancel()
            }

            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) {
                            continuation.resume(null)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val responseBody = try {
                            response.use { currentResponse ->
                                if (currentResponse.isSuccessful) {
                                    currentResponse.body.string()
                                } else {
                                    null
                                }
                            }
                        } catch (_: IOException) {
                            null
                        }

                        if (continuation.isActive) {
                            continuation.resume(responseBody)
                        }
                    }
                },
            )
        }
    }

    private fun parseSuggestions(responseBody: String): List<String> = try {
        val rootJsonElement = Json.parseToJsonElement(responseBody)
        if (rootJsonElement !is JsonArray) {
            emptyList()
        } else {
            val openSearchSuggestions = rootJsonElement.getOrNull(1) as? JsonArray
            openSearchSuggestions?.mapNotNull { currentJsonElement ->
                (currentJsonElement as? JsonPrimitive)?.contentOrNull
            } ?: rootJsonElement.mapNotNull { currentJsonElement ->
                ((currentJsonElement as? JsonObject)?.get("phrase") as? JsonPrimitive)?.contentOrNull
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun getSearchUrlTemplate(
        webSearchProviderType: WebSearchProviderType,
        customWebSearchUrl: String,
    ): String = when (webSearchProviderType) {
        WebSearchProviderType.Google -> GOOGLE_SEARCH_URL
        WebSearchProviderType.DuckDuckGo -> DUCKDUCKGO_SEARCH_URL
        WebSearchProviderType.Startpage -> STARTPAGE_SEARCH_URL
        WebSearchProviderType.StartpageEu -> STARTPAGE_EU_SEARCH_URL
        WebSearchProviderType.Kagi -> KAGI_SEARCH_URL
        WebSearchProviderType.Custom -> customWebSearchUrl.trim()
    }

    private fun getSuggestionsUrlTemplate(
        webSearchProviderType: WebSearchProviderType,
        customWebSuggestionsUrl: String,
    ): String = when (webSearchProviderType) {
        WebSearchProviderType.Google -> GOOGLE_SUGGESTIONS_URL
        WebSearchProviderType.DuckDuckGo -> DUCKDUCKGO_SUGGESTIONS_URL
        WebSearchProviderType.Startpage -> STARTPAGE_SUGGESTIONS_URL
        WebSearchProviderType.StartpageEu -> STARTPAGE_EU_SUGGESTIONS_URL
        WebSearchProviderType.Kagi -> KAGI_SUGGESTIONS_URL
        WebSearchProviderType.Custom -> customWebSuggestionsUrl.trim()
    }

    private fun isValidHttpUrlTemplate(urlTemplate: String): Boolean = urlTemplate.startsWith("http://") || urlTemplate.startsWith("https://")

    private fun formatUrlTemplate(
        urlTemplate: String,
        query: String,
    ): String? {
        if (!isValidHttpUrlTemplate(urlTemplate)) {
            return null
        }

        val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
        return if (urlTemplate.contains(QUERY_PLACEHOLDER)) {
            urlTemplate.replace(QUERY_PLACEHOLDER, encodedQuery)
        } else {
            urlTemplate + encodedQuery
        }
    }

    companion object {
        private const val MIN_TIMEOUT_MILLIS = 500
        private const val MAX_TIMEOUT_MILLIS = 5000
        private const val QUERY_PLACEHOLDER = "%s"
        private const val USER_AGENT = "Mozilla/5.0"

        private const val GOOGLE_SEARCH_URL = "https://www.google.com/search?q=%s"
        private const val GOOGLE_SUGGESTIONS_URL =
            "https://www.google.com/complete/search?client=firefox&q=%s"

        private const val DUCKDUCKGO_SEARCH_URL = "https://duckduckgo.com/?q=%s"
        private const val DUCKDUCKGO_SUGGESTIONS_URL =
            "https://ac.duckduckgo.com/ac/?q=%s&type=list"

        private const val STARTPAGE_SEARCH_URL = "https://www.startpage.com/do/dsearch?query=%s"
        private const val STARTPAGE_SUGGESTIONS_URL =
            "https://www.startpage.com/osuggestions?q=%s"

        private const val STARTPAGE_EU_SEARCH_URL =
            "https://eu-browse.startpage.com/do/dsearch?query=%s"
        private const val STARTPAGE_EU_SUGGESTIONS_URL =
            "https://eu-browse.startpage.com/osuggestions?q=%s"

        private const val KAGI_SEARCH_URL = "https://kagi.com/search?q=%s"
        private const val KAGI_SUGGESTIONS_URL = "https://kagi.com/api/autosuggest?q=%s"
    }
}
