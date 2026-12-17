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

import com.eblan.launcher.domain.platform.ImageSerializer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ProtocolException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

internal class AiIconsHttpClient(
    private val okHttpClient: OkHttpClient,
    private val generateCallTimeoutMillis: Long = DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
    val downloadCallTimeoutMillis: Long = DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
    private val testCallTimeoutMillis: Long = DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
) {
    fun buildBearerPostRequest(
        endpointUrl: String,
        apiKey: String,
        acceptHeader: String,
        requestBody: RequestBody,
    ): Request? {
        val trimmedApiKey = apiKey.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", acceptHeader)
                .post(requestBody)
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header("Authorization", "Bearer $trimmedApiKey")
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun buildBearerGetRequest(
        endpointUrl: String,
        apiKey: String,
        acceptHeader: String = JSON_MEDIA_TYPE,
    ): Request? {
        val trimmedApiKey = apiKey.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", acceptHeader)
                .get()
                .apply {
                    if (trimmedApiKey.isNotEmpty()) {
                        header("Authorization", "Bearer $trimmedApiKey")
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun buildHeaderPostRequest(
        endpointUrl: String,
        headerName: String,
        headerValue: String,
        acceptHeader: String,
        requestBody: RequestBody,
    ): Request? {
        val trimmedHeaderValue = headerValue.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", acceptHeader)
                .post(requestBody)
                .apply {
                    if (trimmedHeaderValue.isNotEmpty()) {
                        header(headerName, trimmedHeaderValue)
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun buildHeaderGetRequest(
        endpointUrl: String,
        headerName: String,
        headerValue: String,
        acceptHeader: String = JSON_MEDIA_TYPE,
    ): Request? {
        val trimmedHeaderValue = headerValue.trim()
        return try {
            Request.Builder()
                .url(endpointUrl)
                .header("Accept", acceptHeader)
                .get()
                .apply {
                    if (trimmedHeaderValue.isNotEmpty()) {
                        header(headerName, trimmedHeaderValue)
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    suspend fun executeGenerateRequest(
        request: Request,
        restrictRedirectsToSameOrigin: Boolean = false,
    ): HttpExecutionResult = executeRequest(
        request = request,
        connectTimeoutSeconds = GENERATE_CONNECT_TIMEOUT_SECONDS,
        readTimeoutSeconds = GENERATE_READ_TIMEOUT_SECONDS,
        writeTimeoutSeconds = GENERATE_WRITE_TIMEOUT_SECONDS,
        callTimeoutMillis = generateCallTimeoutMillis,
        maxResponseBytes = MAX_JSON_RESPONSE_BYTES,
        restrictRedirectsToSameOrigin = restrictRedirectsToSameOrigin,
    )

    suspend fun executeTestRequest(
        request: Request,
        restrictRedirectsToSameOrigin: Boolean = false,
    ): HttpExecutionResult = executeRequest(
        request = request,
        connectTimeoutSeconds = TEST_CONNECT_TIMEOUT_SECONDS,
        readTimeoutSeconds = TEST_READ_TIMEOUT_SECONDS,
        writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
        callTimeoutMillis = testCallTimeoutMillis,
        maxResponseBytes = MAX_TEST_RESPONSE_BYTES,
        restrictRedirectsToSameOrigin = restrictRedirectsToSameOrigin,
    )

    fun createGenerationDeadlineNanos(): Long = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(generateCallTimeoutMillis)

    fun createDownloadDeadlineNanos(generationDeadlineNanos: Long? = null): Long {
        val downloadDeadlineNanos =
            System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(downloadCallTimeoutMillis)
        return if (generationDeadlineNanos != null &&
            generationDeadlineNanos - downloadDeadlineNanos < 0L
        ) {
            generationDeadlineNanos
        } else {
            downloadDeadlineNanos
        }
    }

    fun remainingMillis(deadlineNanos: Long): Long {
        val remainingNanos = deadlineNanos - System.nanoTime()
        return if (remainingNanos <= 0L) 0L else TimeUnit.NANOSECONDS.toMillis(remainingNanos)
    }

    suspend fun executeDownloadRequest(
        request: Request,
        callTimeoutMillis: Long = downloadCallTimeoutMillis,
    ): HttpExecutionResult = executeRequest(
        request = request,
        connectTimeoutSeconds = DOWNLOAD_CONNECT_TIMEOUT_SECONDS,
        readTimeoutSeconds = DOWNLOAD_READ_TIMEOUT_SECONDS,
        writeTimeoutSeconds = TEST_WRITE_TIMEOUT_SECONDS,
        callTimeoutMillis = minOf(downloadCallTimeoutMillis, callTimeoutMillis).coerceAtLeast(1L),
        maxResponseBytes = ImageSerializer.MAX_IMAGE_BYTES,
    )

    private suspend fun executeRequest(
        request: Request,
        connectTimeoutSeconds: Long,
        readTimeoutSeconds: Long,
        writeTimeoutSeconds: Long,
        callTimeoutMillis: Long,
        maxResponseBytes: Int,
        restrictRedirectsToSameOrigin: Boolean = false,
    ): HttpExecutionResult = withTimeoutOrNull(callTimeoutMillis.milliseconds) {
        suspendCancellableCoroutine { continuation ->
            val client = okHttpClient.newBuilder()
                .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
                .callTimeout(callTimeoutMillis, TimeUnit.MILLISECONDS)
                .apply {
                    if (restrictRedirectsToSameOrigin) {
                        followRedirects(false)
                        followSslRedirects(false)
                        addInterceptor(
                            createSameOriginRedirectInterceptor(
                                allowedOrigin = request.url,
                                allowSameOriginRedirects = okHttpClient.followRedirects,
                            ),
                        )
                    }
                }
                .build()

            val call = client.newCall(request)
            val cancelledByCoroutine = AtomicBoolean(false)

            continuation.invokeOnCancellation {
                cancelledByCoroutine.set(true)
                call.cancel()
            }

            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cancelledByCoroutine.get() || !continuation.isActive) return
                        val message = if (call.isCanceled()) {
                            REQUEST_TIMED_OUT_MESSAGE
                        } else {
                            e.message ?: "Network error. Check your connection and base URL."
                        }
                        continuation.resume(HttpExecutionResult.Failure(message))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val result = try {
                            response.use { currentResponse ->
                                if (currentResponse.isSuccessful) {
                                    readBodyBytesWithLimit(
                                        response = currentResponse,
                                        maxBytes = maxResponseBytes,
                                    )
                                } else {
                                    val errorBody = readErrorBodyTextSafely(currentResponse)
                                    HttpExecutionResult.Failure(
                                        formatHttpError(
                                            code = currentResponse.code,
                                            responseBody = errorBody,
                                        ),
                                    )
                                }
                            }
                        } catch (e: IOException) {
                            if (cancelledByCoroutine.get() || !continuation.isActive) return
                            val message = if (call.isCanceled()) {
                                REQUEST_TIMED_OUT_MESSAGE
                            } else {
                                e.message ?: "Network error while reading AI response."
                            }
                            HttpExecutionResult.Failure(message)
                        }

                        if (cancelledByCoroutine.get() || !continuation.isActive) return
                        continuation.resume(result)
                    }
                },
            )
        }
    } ?: HttpExecutionResult.Failure(REQUEST_TIMED_OUT_MESSAGE)

    private fun createSameOriginRedirectInterceptor(
        allowedOrigin: HttpUrl,
        allowSameOriginRedirects: Boolean,
    ): Interceptor = Interceptor { chain ->
        var currentRequest = chain.request()

        repeat(MAX_SAME_ORIGIN_REDIRECTS + 1) { attempt ->
            val response = chain.proceed(currentRequest)

            if (!isRedirectStatusCode(response.code)) {
                return@Interceptor response
            }

            val location = response.header("Location")
            if (location.isNullOrBlank()) {
                return@Interceptor response
            }

            val redirectUrl = currentRequest.url.resolve(location)
            if (redirectUrl == null) {
                response.close()
                throw ProtocolException("Invalid redirect URL.")
            }

            if (!isSameOrigin(expectedOrigin = allowedOrigin, candidateUrl = redirectUrl)) {
                response.close()
                throw ProtocolException(CROSS_ORIGIN_REDIRECT_MESSAGE)
            }

            if (!allowSameOriginRedirects) {
                return@Interceptor response
            }

            if (attempt == MAX_SAME_ORIGIN_REDIRECTS) {
                response.close()
                throw ProtocolException("Too many redirects.")
            }

            val nextRequest = buildSameOriginRedirectRequest(
                currentRequest = currentRequest,
                redirectUrl = redirectUrl,
                statusCode = response.code,
            )
            response.close()
            currentRequest = nextRequest
        }

        throw ProtocolException("Too many redirects.")
    }

    private fun isRedirectStatusCode(statusCode: Int): Boolean = statusCode == HTTP_MULT_CHOICE ||
        statusCode == HTTP_MOVED_PERM ||
        statusCode == HTTP_MOVED_TEMP ||
        statusCode == HTTP_SEE_OTHER ||
        statusCode == HTTP_TEMP_REDIRECT ||
        statusCode == HTTP_PERM_REDIRECT

    private fun isSameOrigin(
        expectedOrigin: HttpUrl,
        candidateUrl: HttpUrl,
    ): Boolean = expectedOrigin.scheme == candidateUrl.scheme &&
        expectedOrigin.host == candidateUrl.host &&
        expectedOrigin.port == candidateUrl.port

    private fun buildSameOriginRedirectRequest(
        currentRequest: Request,
        redirectUrl: HttpUrl,
        statusCode: Int,
    ): Request {
        val requestBuilder = currentRequest.newBuilder().url(redirectUrl)
        val method = currentRequest.method
        val preserveMethodAndBody = statusCode == HTTP_TEMP_REDIRECT ||
            statusCode == HTTP_PERM_REDIRECT ||
            method == "GET" ||
            method == "HEAD"

        if (!preserveMethodAndBody) {
            requestBuilder.method("GET", null)
            requestBuilder.removeHeader("Transfer-Encoding")
            requestBuilder.removeHeader("Content-Length")
            requestBuilder.removeHeader("Content-Type")
        }

        return requestBuilder.build()
    }

    private fun readBodyBytesWithLimit(
        response: Response,
        maxBytes: Int,
    ): HttpExecutionResult {
        val body = response.body
        val contentLength = body.contentLength()
        if (contentLength > maxBytes) {
            return HttpExecutionResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
        }

        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var totalBytes = 0

        body.byteStream().use { inputStream ->
            while (true) {
                val read = inputStream.read(buffer)
                if (read == -1) break
                totalBytes += read
                if (totalBytes > maxBytes) {
                    return HttpExecutionResult.Failure(IMAGE_SIZE_LIMIT_MESSAGE)
                }
                output.write(buffer, 0, read)
            }
        }

        return HttpExecutionResult.Success(
            bytes = output.toByteArray(),
            contentType = body.contentType()?.toString(),
        )
    }

    private fun readErrorBodyTextSafely(response: Response): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var totalBytes = 0

        response.body.byteStream().use { inputStream ->
            while (totalBytes < MAX_ERROR_BODY_BYTES) {
                val toRead = minOf(buffer.size, MAX_ERROR_BODY_BYTES - totalBytes)
                val read = inputStream.read(buffer, 0, toRead)
                if (read == -1) break
                output.write(buffer, 0, read)
                totalBytes += read
            }
        }

        return output.toByteArray().toString(Charsets.UTF_8)
    }

    companion object {
        const val DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS = 180_000L
        const val DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS = 60_000L
        const val DEFAULT_TEST_CALL_TIMEOUT_MILLIS = 30_000L

        private const val GENERATE_CONNECT_TIMEOUT_SECONDS = 15L
        private const val GENERATE_READ_TIMEOUT_SECONDS = 120L
        private const val GENERATE_WRITE_TIMEOUT_SECONDS = 30L
        private const val DOWNLOAD_CONNECT_TIMEOUT_SECONDS = 15L
        private const val DOWNLOAD_READ_TIMEOUT_SECONDS = 45L
        private const val TEST_CONNECT_TIMEOUT_SECONDS = 10L
        private const val TEST_READ_TIMEOUT_SECONDS = 20L
        private const val TEST_WRITE_TIMEOUT_SECONDS = 15L

        private const val MAX_JSON_RESPONSE_BYTES = 25 * 1024 * 1024
        private const val MAX_TEST_RESPONSE_BYTES = 2 * 1024 * 1024
        private const val MAX_ERROR_BODY_BYTES = 64 * 1024
        private const val STREAM_BUFFER_SIZE = 8 * 1024

        private const val HTTP_MULT_CHOICE = 300
        private const val HTTP_MOVED_PERM = 301
        private const val HTTP_MOVED_TEMP = 302
        private const val HTTP_SEE_OTHER = 303
        private const val HTTP_TEMP_REDIRECT = 307
        private const val HTTP_PERM_REDIRECT = 308
        private const val MAX_SAME_ORIGIN_REDIRECTS = 20
        private const val CROSS_ORIGIN_REDIRECT_MESSAGE =
            "Cross-origin redirects are not allowed for Gemini requests."
    }
}

internal sealed interface HttpExecutionResult {
    class Success(
        val bytes: ByteArray,
        val contentType: String?,
    ) : HttpExecutionResult

    data class Failure(val message: String) : HttpExecutionResult
}

internal const val CHAT_COMPLETIONS_SUFFIX = "/chat/completions"
internal const val IMAGE_EDITS_SUFFIX = "/images/edits"
internal const val MODELS_SUFFIX = "/models"
internal const val JSON_MEDIA_TYPE = "application/json"
internal const val PNG_MEDIA_TYPE = "image/png"
internal const val INVALID_API_KEY_MESSAGE =
    "Invalid API key. Remove any unsupported characters or line breaks."
internal const val REQUEST_TIMED_OUT_MESSAGE = "Request timed out."
internal const val IMAGE_SIZE_LIMIT_MESSAGE = "Image response exceeded the 15 MB size limit."
internal const val SVG_UNSUPPORTED_MESSAGE = "AI returned an SVG image, which is not supported."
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
    val trimmed = baseUrl.trim()
    if (trimmed.isEmpty()) return null

    val validatedUrl = validateHttpUrl(trimmed)?.toHttpUrlOrNull() ?: return null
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
