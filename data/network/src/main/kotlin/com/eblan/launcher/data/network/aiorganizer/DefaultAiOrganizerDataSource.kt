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
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.organizer.AiOrganizerNetworkResult
import com.eblan.launcher.domain.model.organizer.AppClassificationItem
import com.eblan.launcher.domain.model.organizer.AppOrganizationTarget
import com.eblan.launcher.domain.model.organizer.RawAiOrganizationResult
import com.eblan.launcher.domain.model.organizer.RawProposedGroup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal class DefaultAiOrganizerDataSource(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
) : AiOrganizerDataSource {
    override suspend fun organizeApps(
        baseUrl: String,
        model: String,
        apiKey: String,
        userPrompt: String,
        customSystemPrompt: String,
        forcedTarget: AppOrganizationTarget?,
        apps: List<AppClassificationItem>,
        existingTagNames: List<String>,
        existingFolderNames: List<String>,
    ): AiOrganizerNetworkResult {
        return withContext(ioDispatcher) {
            val endpointUrl = buildChatCompletionsUrl(baseUrl)
                ?: return@withContext AiOrganizerNetworkResult.Failure("Invalid base URL")

            val systemInstruction = buildSystemInstruction(customSystemPrompt)
            val userPayload = buildUserPayload(
                userPrompt = userPrompt,
                forcedTarget = forcedTarget,
                apps = apps,
                existingTagNames = existingTagNames,
                existingFolderNames = existingFolderNames,
            )
            val requestBodyJson = buildChatRequestBody(
                model = model,
                systemInstruction = systemInstruction,
                userMessage = userPayload,
                maxTokens = null,
            )

            val httpResult = executeChatRequest(
                endpointUrl = endpointUrl,
                apiKey = apiKey,
                requestBodyJson = requestBodyJson,
                connectTimeoutSeconds = ORGANIZE_CONNECT_TIMEOUT_SECONDS,
                readTimeoutSeconds = ORGANIZE_READ_TIMEOUT_SECONDS,
            )

            when (httpResult) {
                is HttpExecutionResult.Failure -> AiOrganizerNetworkResult.Failure(httpResult.message)

                is HttpExecutionResult.Success -> parseOrganizationResponse(
                    responseBody = httpResult.body,
                    forcedTarget = forcedTarget,
                )
            }
        }
    }

    override suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiConnectionTestResult {
        return withContext(ioDispatcher) {
            val endpointUrl = buildChatCompletionsUrl(baseUrl)
                ?: return@withContext AiConnectionTestResult.Failure("Invalid base URL")

            val requestBodyJson = buildChatRequestBody(
                model = model,
                systemInstruction = "Reply with OK.",
                userMessage = "ping",
                maxTokens = 8,
            )

            val httpResult = executeChatRequest(
                endpointUrl = endpointUrl,
                apiKey = apiKey,
                requestBodyJson = requestBodyJson,
                connectTimeoutSeconds = TEST_CONNECT_TIMEOUT_SECONDS,
                readTimeoutSeconds = TEST_READ_TIMEOUT_SECONDS,
            )

            when (httpResult) {
                is HttpExecutionResult.Success -> {
                    val providerError = extractProviderErrorMessage(httpResult.body)
                    val assistantContent = extractAssistantContent(httpResult.body)

                    when {
                        !providerError.isNullOrBlank() -> AiConnectionTestResult.Failure(providerError)

                        assistantContent.isNullOrBlank() -> AiConnectionTestResult.Failure(
                            "Endpoint did not return a valid chat completion response. Check your base URL and model.",
                        )

                        else -> AiConnectionTestResult.Success
                    }
                }

                is HttpExecutionResult.Failure -> AiConnectionTestResult.Failure(httpResult.message)
            }
        }
    }

    private fun buildSystemInstruction(customSystemPrompt: String): String {
        val baseInstruction = context.getString(R.string.ai_organizer_system_instruction)
        return if (customSystemPrompt.isEmpty()) {
            baseInstruction
        } else {
            "$baseInstruction\n\nAdditional user instructions:\n$customSystemPrompt"
        }
    }

    private fun buildUserPayload(
        userPrompt: String,
        forcedTarget: AppOrganizationTarget?,
        apps: List<AppClassificationItem>,
        existingTagNames: List<String>,
        existingFolderNames: List<String>,
    ): String {
        val payload = buildJsonObject {
            put("userPrompt", userPrompt)
            forcedTarget?.let { currentAppOrganizationTarget ->
                put("forcedTarget", currentAppOrganizationTarget.toWireValue())
            }
            if (existingTagNames.isNotEmpty()) {
                put(
                    "existingTags",
                    buildJsonArray {
                        existingTagNames.forEach { currentExistingTagName ->
                            add(JsonPrimitive(currentExistingTagName))
                        }
                    },
                )
            }
            if (existingFolderNames.isNotEmpty()) {
                put(
                    "existingFolders",
                    buildJsonArray {
                        existingFolderNames.forEach { currentExistingFolderName ->
                            add(JsonPrimitive(currentExistingFolderName))
                        }
                    },
                )
            }
            put(
                "apps",
                buildJsonArray {
                    apps.forEach { currentAppClassificationItem ->
                        add(
                            buildJsonObject {
                                put("id", currentAppClassificationItem.indexId)
                                put("label", currentAppClassificationItem.label)
                                put("pkg", currentAppClassificationItem.eblanApplicationInfo.packageName)
                                put("isPersonal", currentAppClassificationItem.isPersonalProfile)
                            },
                        )
                    }
                },
            )
        }

        return payload.toString()
    }

    private fun buildChatRequestBody(
        model: String,
        systemInstruction: String,
        userMessage: String,
        maxTokens: Int?,
    ): String {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", DEFAULT_TEMPERATURE)
            maxTokens?.let { limit -> put("max_tokens", limit) }
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", systemInstruction)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", userMessage)
                        },
                    )
                },
            )
        }

        return body.toString()
    }

    private fun buildChatCompletionsUrl(baseUrl: String): String? {
        val urlWithoutTrailingSlash = baseUrl

        val candidate = if (urlWithoutTrailingSlash.endsWith(CHAT_COMPLETIONS_SUFFIX, ignoreCase = true)) {
            urlWithoutTrailingSlash
        } else {
            "$urlWithoutTrailingSlash$CHAT_COMPLETIONS_SUFFIX"
        }

        val parsedUrl = candidate.toHttpUrlOrNull() ?: return null
        val validScheme = parsedUrl.scheme.equals("https", ignoreCase = true) ||
            parsedUrl.scheme.equals("http", ignoreCase = true)

        return if (validScheme) parsedUrl.toString() else null
    }

    private suspend fun executeChatRequest(
        endpointUrl: String,
        apiKey: String,
        requestBodyJson: String,
        connectTimeoutSeconds: Long,
        readTimeoutSeconds: Long,
    ): HttpExecutionResult {
        val request = try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", JSON_MEDIA_TYPE)
                .post(requestBodyJson.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
                .apply {
                    if (apiKey.isNotEmpty()) {
                        header("Authorization", "Bearer $apiKey")
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            return HttpExecutionResult.Failure(
                "Invalid API key. Remove any unsupported characters or line breaks.",
            )
        }

        return suspendCancellableCoroutine { continuation ->
            val client = okHttpClient.newBuilder()
                .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()

            val call = client.newCall(request)

            continuation.invokeOnCancellation {
                call.cancel()
            }

            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (!continuation.isActive) return
                        continuation.resume(
                            HttpExecutionResult.Failure(
                                e.message ?: "Network error. Check your connection and base URL.",
                            ),
                        )
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val result = try {
                            response.use { currentResponse ->
                                val responseBody = currentResponse.body.string()
                                if (currentResponse.isSuccessful) {
                                    HttpExecutionResult.Success(responseBody)
                                } else {
                                    HttpExecutionResult.Failure(
                                        formatHttpError(
                                            code = currentResponse.code,
                                            responseBody = responseBody,
                                        ),
                                    )
                                }
                            }
                        } catch (e: IOException) {
                            if (call.isCanceled() || !continuation.isActive) return
                            HttpExecutionResult.Failure(
                                e.message ?: "Network error while reading AI response.",
                            )
                        }

                        if (!continuation.isActive) return
                        continuation.resume(result)
                    }
                },
            )
        }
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
        when (val errorElement = root?.get("error")) {
            is JsonObject -> errorElement["message"]?.jsonPrimitive?.contentOrNull
            is JsonPrimitive -> errorElement.contentOrNull
            else -> null
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun parseOrganizationResponse(
        responseBody: String,
        forcedTarget: AppOrganizationTarget?,
    ): AiOrganizerNetworkResult {
        val assistantContent = extractAssistantContent(responseBody)
            ?: return AiOrganizerNetworkResult.Failure("AI response was empty.")

        val cleanedJson = extractJsonObjectString(assistantContent)
            ?: return AiOrganizerNetworkResult.Failure("AI response did not contain valid JSON.")

        return parsePlanJson(
            cleanedJson = cleanedJson,
            forcedTarget = forcedTarget,
        )
    }

    private fun extractAssistantContent(responseBody: String): String? = try {
        val root = json.parseToJsonElement(responseBody).jsonObject
        val firstChoice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
        val message = firstChoice?.get("message")?.jsonObject

        when (val contentElement = message?.get("content")) {
            is JsonPrimitive -> contentElement.contentOrNull?.ifBlank { null }

            is JsonArray ->
                contentElement
                    .mapNotNull { part -> (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
                    .joinToString(separator = "\n")
                    .ifBlank { null }

            else -> null
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun extractJsonObjectString(rawContent: String): String? {
        val trimmed = rawContent.trim()
        val startIndex = trimmed.indexOf('{')
        val endIndex = trimmed.lastIndexOf('}')

        return if (startIndex in 0..<endIndex) {
            trimmed.substring(startIndex, endIndex + 1)
        } else {
            null
        }
    }

    private fun parsePlanJson(
        cleanedJson: String,
        forcedTarget: AppOrganizationTarget?,
    ): AiOrganizerNetworkResult = try {
        val root = json.parseToJsonElement(cleanedJson).jsonObject
        val targetString = root["target"]?.jsonPrimitive?.contentOrNull
        val resolvedTarget = forcedTarget ?: parseTarget(targetString)
        val groupsArray = root["groups"]?.jsonArray
            ?: return AiOrganizerNetworkResult.Failure("AI response is missing the groups field.")

        val groups = groupsArray.mapNotNull { groupElement ->
            parseGroup(groupElement as? JsonObject)
        }

        AiOrganizerNetworkResult.Success(
            RawAiOrganizationResult(
                target = resolvedTarget,
                groups = groups,
            ),
        )
    } catch (_: SerializationException) {
        AiOrganizerNetworkResult.Failure("Failed to parse AI JSON response.")
    } catch (_: IllegalArgumentException) {
        AiOrganizerNetworkResult.Failure("Failed to parse AI JSON response.")
    }

    private fun parseGroup(groupObject: JsonObject?): RawProposedGroup? {
        val nonNullGroup = groupObject ?: return null
        val name = nonNullGroup["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (name.isEmpty()) return null

        val appIds = (nonNullGroup["appIds"] as? JsonArray)
            ?.mapNotNull { idElement -> (idElement as? JsonPrimitive)?.intOrNull }
            .orEmpty()

        return RawProposedGroup(
            name = name,
            appIds = appIds,
        )
    }

    private fun parseTarget(targetString: String?): AppOrganizationTarget = when {
        targetString.equals("FOLDERS", ignoreCase = true) -> AppOrganizationTarget.Folders
        else -> AppOrganizationTarget.Tags
    }

    private fun AppOrganizationTarget.toWireValue(): String = when (this) {
        AppOrganizationTarget.Tags -> "TAGS"
        AppOrganizationTarget.Folders -> "FOLDERS"
    }

    private sealed interface HttpExecutionResult {
        data class Success(val body: String) : HttpExecutionResult

        data class Failure(val message: String) : HttpExecutionResult
    }

    private companion object {
        const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
        const val JSON_MEDIA_TYPE = "application/json"
        const val DEFAULT_TEMPERATURE = 0.2
        const val ORGANIZE_CONNECT_TIMEOUT_SECONDS = 15L
        const val ORGANIZE_READ_TIMEOUT_SECONDS = 90L
        const val TEST_CONNECT_TIMEOUT_SECONDS = 10L
        const val TEST_READ_TIMEOUT_SECONDS = 20L
        const val WRITE_TIMEOUT_SECONDS = 15L

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
