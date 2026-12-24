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

import com.eblan.launcher.data.network.aiicons.AiIconsHttpClient
import com.eblan.launcher.data.network.aiicons.AiIconsImageResolver
import com.eblan.launcher.data.network.aiicons.DefaultAiIconsDataSource
import com.eblan.launcher.data.network.aiicons.ImageCandidate
import com.eblan.launcher.data.network.aiicons.validateHttpUrl
import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

class DefaultAiIconsDataSourceTest {
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var dataSource: DefaultAiIconsDataSource

    private val samplePngBytes = byteArrayOf(
        0x89.toByte(),
        0x50,
        0x4E,
        0x47,
        0x0D,
        0x0A,
        0x1A,
        0x0A,
        0x01,
        0x02,
        0x03,
        0x04,
    )

    private val generatedPngBytes = byteArrayOf(
        0x89.toByte(),
        0x50,
        0x4E,
        0x47,
        0x0D,
        0x0A,
        0x1A,
        0x0A,
        0x0A,
        0x0B,
        0x0C,
        0x0D,
    )

    @BeforeEach
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}/v1"
        dataSource = DefaultAiIconsDataSource(
            promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
            okHttpClient = OkHttpClient(),
            ioDispatcher = Dispatchers.IO,
            generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
            downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
            testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
            imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
        )
    }

    @AfterEach
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `chatCompletions parses images array data uri and sends source icon`() = runTest {
        var capturedAuthHeader: String? = null
        var capturedRequestBody: String? = null

        val encodedGenerated = Base64.getEncoder().encodeToString(generatedPngBytes)
        server.createContext("/v1/chat/completions") { exchange ->
            capturedAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            capturedRequestBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "images": [
                          {
                            "type": "image_url",
                            "image_url": {
                              "url": "data:image/png;base64,$encodedGenerated"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "google/gemini-2.5-flash-image-preview",
            apiKey = "test-key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "glassmorphism",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
        assertEquals("Bearer test-key", capturedAuthHeader)

        val requestJson = Json.parseToJsonElement(capturedRequestBody!!).jsonObject
        assertEquals("google/gemini-2.5-flash-image-preview", requestJson["model"]!!.jsonPrimitive.content)
        val modalities = requestJson["modalities"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(modalities.contains("image"))
        val contentParts = requestJson["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonArray
        assertTrue(contentParts[0].jsonObject["text"]!!.jsonPrimitive.content.contains("Camera"))
        assertTrue(contentParts[0].jsonObject["text"]!!.jsonPrimitive.content.contains("glassmorphism"))
        val expectedSourceDataUri =
            "data:image/png;base64,${Base64.getEncoder().encodeToString(samplePngBytes)}"
        assertEquals(
            expectedSourceDataUri,
            contentParts[1].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `chatCompletions downloads image url without forwarding auth header`() = runTest {
        var downloadAuthHeader: String? = "unexpected"
        val imageUrl = "http://127.0.0.1:${server.address.port}/cdn/icon.png"

        server.createContext("/cdn/icon.png") { exchange ->
            downloadAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { it.write(generatedPngBytes) }
        }

        server.createContext("/v1/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": [
                          {
                            "type": "image_url",
                            "image_url": { "url": "$imageUrl" }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "test-model",
            apiKey = "secret-key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "neon",
            appLabel = "Music",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
        assertNull(downloadAuthHeader)
    }

    @Test
    fun `openAiImageEdits uploads multipart png and normalizes chat completions suffix`() = runTest {
        var capturedContentType: String? = null
        var capturedBodyText: String? = null

        val encodedGenerated = Base64.getEncoder().encodeToString(generatedPngBytes)
        server.createContext("/v1/images/edits") { exchange ->
            capturedContentType = exchange.requestHeaders.getFirst("Content-Type")
            capturedBodyText = exchange.requestBody.readBytes().toString(Charsets.ISO_8859_1)
            val responseJson = """
                {
                  "data": [
                    { "b64_json": "$encodedGenerated" }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = "$baseUrl/chat/completions",
            model = "gpt-image-1",
            apiKey = "openai-key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "pixel art",
            appLabel = "Notes",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
        val contentType = requireNotNull(capturedContentType)
        val bodyText = requireNotNull(capturedBodyText)
        assertTrue(contentType.startsWith("multipart/form-data"))
        assertTrue(bodyText.contains("name=\"model\""))
        assertTrue(bodyText.contains("gpt-image-1"))
        assertTrue(bodyText.contains("filename=\"icon.png\""))
        assertTrue(bodyText.contains("pixel art"))
    }

    @Test
    fun `chatCompletions returns failure when model responds with text refusal only`() = runTest {
        server.createContext("/v1/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "Sorry, I am a text-only model and cannot generate images."
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "text-only-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Clock",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Failure)
        val message = (result as AiIconNetworkResult.Failure).message
        assertTrue(message.contains("text instead of an image", ignoreCase = true))
    }

    @Test
    fun `rejects svg data uri hallucination`() = runTest {
        val svgBase64 = Base64.getEncoder().encodeToString("<svg></svg>".toByteArray())
        server.createContext("/v1/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "data:image/svg+xml;base64,$svgBase64"
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "test-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "vector",
            appLabel = "Mail",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Failure)
        assertTrue((result as AiIconNetworkResult.Failure).message.contains("SVG", ignoreCase = true))
    }

    @Test
    fun `rejects corrupt base64 image payload`() = runTest {
        server.createContext("/v1/images/edits") { exchange ->
            val responseJson = """
                {
                  "data": [
                    { "b64_json": "%%%not-valid-base64%%%" }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "retro",
            appLabel = "Calendar",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Failure)
        assertTrue((result as AiIconNetworkResult.Failure).message.contains("Base64", ignoreCase = true))
    }

    @Test
    fun `rejects oversized downloaded image exceeding 15 MB limit`() = runTest {
        val imageUrl = "http://127.0.0.1:${server.address.port}/cdn/huge.png"
        val oversizedBytes = 16 * 1024 * 1024L

        server.createContext("/cdn/huge.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, oversizedBytes)
            exchange.responseBody.close()
        }

        server.createContext("/v1/images/edits") { exchange ->
            val responseJson = """
                {
                  "data": [
                    { "url": "$imageUrl" }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "3d",
            appLabel = "Gallery",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Failure)
        assertTrue((result as AiIconNetworkResult.Failure).message.contains("15 MB"))
    }

    @Test
    fun `surfaces provider error on http 401 and 429`() = runTest {
        server.createContext("/v1/images/edits") { exchange ->
            exchange.sendJson(429, """{"error":{"message":"Quota exceeded"}}""")
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "minimal",
            appLabel = "Maps",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Failure)
        assertEquals("HTTP 429: Quota exceeded", (result as AiIconNetworkResult.Failure).message)
    }

    @Test
    fun `testConnection uses chat completions for ChatCompletions and models for OpenAiImageEdits`() = runTest {
        var modelsRequested = false
        server.createContext("/v1/chat/completions") { exchange ->
            exchange.sendJson(
                200,
                """{"choices":[{"message":{"role":"assistant","content":"OK"}}]}""",
            )
        }
        server.createContext("/v1/models") { exchange ->
            modelsRequested = exchange.requestMethod == "GET"
            exchange.sendJson(200, """{"data":[{"id":"gpt-image-1"}]}""")
        }

        val chatResult = dataSource.testConnection(
            baseUrl = baseUrl,
            model = "google/gemini-2.5-flash-image-preview",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
        )
        assertEquals(AiConnectionTestResult.Success, chatResult)

        val imageEditsResult = dataSource.testConnection(
            baseUrl = "$baseUrl/images/edits",
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
        )
        assertEquals(AiConnectionTestResult.Success, imageEditsResult)
        assertTrue(modelsRequested)

        val unverifiedModelResult = dataSource.testConnection(
            baseUrl = "$baseUrl/images/edits",
            model = "unlisted-image-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
        )
        assertEquals(AiConnectionTestResult.EndpointConnected, unverifiedModelResult)
    }

    @Test
    fun `generateIcon with Gemini format sends x-goog-api-key and parses inlineData response`() = runTest {
        val expectedBytes = generatedPngBytes + byteArrayOf(11, 22, 33, 44)
        val encodedExpected = Base64.getEncoder().encodeToString(expectedBytes)
        var capturedApiKeyHeader: String? = null
        var capturedAuthHeader: String? = null
        var capturedBody = ""

        server.createContext("/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            capturedApiKeyHeader = exchange.requestHeaders.getFirst("x-goog-api-key")
            capturedAuthHeader = exchange.requestHeaders.getFirst("Authorization")
            capturedBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)

            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "Here is the redesigned icon." },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedExpected"
                            }
                          }
                        ]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val geminiOpenAiCompatBaseUrl = "http://127.0.0.1:${server.address.port}/v1beta/openai"
        val result = dataSource.generateIcon(
            baseUrl = geminiOpenAiCompatBaseUrl,
            model = "models/gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "glassmorphism",
            appLabel = "Photos",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(expectedBytes, (result as AiIconNetworkResult.Success).imageBytes)
        assertEquals("AIza-test-key", capturedApiKeyHeader)
        assertEquals(null, capturedAuthHeader)
        assertTrue(capturedBody.contains("\"responseModalities\":[\"TEXT\",\"IMAGE\"]"))
        assertTrue(capturedBody.contains("\"inlineData\""))
    }

    @Test
    fun `testConnection with Gemini format verifies model endpoint with x-goog-api-key`() = runTest {
        var capturedApiKeyHeader: String? = null
        var capturedMethod: String? = null

        server.createContext("/v1beta/models/gemini-2.5-flash-image") { exchange ->
            capturedApiKeyHeader = exchange.requestHeaders.getFirst("x-goog-api-key")
            capturedMethod = exchange.requestMethod
            exchange.sendJson(200, """{"name":"models/gemini-2.5-flash-image"}""")
        }

        val geminiBaseUrl = "http://127.0.0.1:${server.address.port}/v1beta"
        val result = dataSource.testConnection(
            baseUrl = geminiBaseUrl,
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
        )

        assertEquals(AiConnectionTestResult.Success, result)
        assertEquals("GET", capturedMethod)
        assertEquals("AIza-test-key", capturedApiKeyHeader)
    }

    @Test
    fun `testConnection rejects html empty body and unrelated json for models and Gemini endpoints`() = runTest {
        server.createContext("/html/models") { exchange ->
            val html = "<html><body>Login</body></html>".toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/html")
            exchange.sendResponseHeaders(200, html.size.toLong())
            exchange.responseBody.use { stream -> stream.write(html) }
        }
        server.createContext("/empty/models") { exchange ->
            exchange.sendResponseHeaders(200, -1)
            exchange.responseBody.close()
        }
        server.createContext("/unrelated/models") { exchange ->
            exchange.sendJson(200, """{"status":"ok"}""")
        }
        server.createContext("/gemini-bad/models/gemini-2.5-flash-image") { exchange ->
            exchange.sendJson(200, """{"status":"ok"}""")
        }

        val serverOrigin = "http://127.0.0.1:${server.address.port}"

        assertTrue(
            dataSource.testConnection(
                baseUrl = "$serverOrigin/html",
                model = "gpt-image-1",
                apiKey = "key",
                apiFormat = AiImageApiFormat.OpenAiImageEdits,
            ) is AiConnectionTestResult.Failure,
        )
        assertTrue(
            dataSource.testConnection(
                baseUrl = "$serverOrigin/empty",
                model = "gpt-image-1",
                apiKey = "key",
                apiFormat = AiImageApiFormat.OpenAiImageEdits,
            ) is AiConnectionTestResult.Failure,
        )
        assertTrue(
            dataSource.testConnection(
                baseUrl = "$serverOrigin/unrelated",
                model = "gpt-image-1",
                apiKey = "key",
                apiFormat = AiImageApiFormat.OpenAiImageEdits,
            ) is AiConnectionTestResult.Failure,
        )
        assertTrue(
            dataSource.testConnection(
                baseUrl = "$serverOrigin/gemini-bad",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-test-key",
                apiFormat = AiImageApiFormat.Gemini,
            ) is AiConnectionTestResult.Failure,
        )
    }

    @Test
    fun `returns Failure instead of throwing on wrong-type json fields across all formats`() = runTest {
        server.createContext("/malformed/chat/completions") { exchange ->
            val responseJson = """
                {
                  "error": { "message": { "nested": "object" } },
                  "choices": [
                    {
                      "message": {
                        "content": [
                          { "image_url": { "url": ["not-a-string"] } },
                          { "data": { "nested": true } },
                          { "text": { "unexpected": 123 } }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/malformed/images/edits") { exchange ->
            val responseJson = """
                {
                  "error": { "message": ["array-error"] },
                  "data": [
                    { "b64_json": { "bad": true }, "url": ["not-a-url"] }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/malformed/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "promptFeedback": { "blockReason": { "nested": true } },
                  "candidates": [
                    {
                      "finishReason": ["STOP"],
                      "content": {
                        "parts": [
                          { "inlineData": { "mimeType": {}, "data": [] } },
                          { "text": { "bad": true } }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val malformedBaseUrl = "http://127.0.0.1:${server.address.port}/malformed"

        assertTrue(
            dataSource.generateIcon(
                baseUrl = malformedBaseUrl,
                model = "model",
                apiKey = "key",
                apiFormat = AiImageApiFormat.ChatCompletions,
                stylePrompt = "flat",
                appLabel = "Notes",
                sourceIconBytes = samplePngBytes,
            ) is AiIconNetworkResult.Failure,
        )
        assertTrue(
            dataSource.generateIcon(
                baseUrl = malformedBaseUrl,
                model = "gpt-image-1",
                apiKey = "key",
                apiFormat = AiImageApiFormat.OpenAiImageEdits,
                stylePrompt = "flat",
                appLabel = "Notes",
                sourceIconBytes = samplePngBytes,
            ) is AiIconNetworkResult.Failure,
        )
        assertTrue(
            dataSource.generateIcon(
                baseUrl = malformedBaseUrl,
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-test-key",
                apiFormat = AiImageApiFormat.Gemini,
                stylePrompt = "flat",
                appLabel = "Notes",
                sourceIconBytes = samplePngBytes,
            ) is AiIconNetworkResult.Failure,
        )
    }

    @Test
    fun `extracts markdown image URL and handles repeated open markers in linear time`() = runTest {
        val expectedBytes = generatedPngBytes + byteArrayOf(7, 8, 9, 10)
        val imageUrl = "http://127.0.0.1:${server.address.port}/cdn/md-icon.png"

        server.createContext("/cdn/md-icon.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, expectedBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(expectedBytes) }
        }
        server.createContext("/markdown-ok/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "![not-a-link] ![bad](ftp://skip) ![icon]($imageUrl)"
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/markdown-malformed-then-valid/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "![unclosed](https://example.com/broken ![whitespace](https://example.com/with space.png) ![icon]($imageUrl)"
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/markdown-markers/chat/completions") { exchange ->
            val repeatedMarkers = "![".repeat(50_000)
            val responseJson = """{"choices":[{"message":{"content":"$repeatedMarkers"}}]}"""
            exchange.sendJson(200, responseJson)
        }

        val serverOrigin = "http://127.0.0.1:${server.address.port}"

        val okResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/markdown-ok",
            model = "model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Browser",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(okResult is AiIconNetworkResult.Success)
        assertArrayEquals(expectedBytes, (okResult as AiIconNetworkResult.Success).imageBytes)

        val malformedThenValidResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/markdown-malformed-then-valid",
            model = "model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Browser",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(malformedThenValidResult is AiIconNetworkResult.Success)
        assertArrayEquals(
            expectedBytes,
            (malformedThenValidResult as AiIconNetworkResult.Success).imageBytes,
        )

        val markersResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/markdown-markers",
            model = "model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Browser",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(markersResult is AiIconNetworkResult.Failure)
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    fun `overall call deadline settles continuation when slow-drip response body outlives deadline`() = runTest {
        val executor = Executors.newCachedThreadPool()
        val slowServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        slowServer.executor = executor
        val testRequestStarted = CountDownLatch(1)
        val testResponseGate = CountDownLatch(1)
        val generateRequestStarted = CountDownLatch(1)
        val generateResponseGate = CountDownLatch(1)

        fun createGatedTrickleHandler(
            startedLatch: CountDownLatch,
            releaseGate: CountDownLatch,
        ): (HttpExchange) -> Unit = { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, 0)
            val safetyDeadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            try {
                exchange.responseBody.use { stream ->
                    stream.write("{".toByteArray(Charsets.UTF_8))
                    stream.flush()
                    startedLatch.countDown()
                    while (System.nanoTime() < safetyDeadlineNanos &&
                        !releaseGate.await(40, TimeUnit.MILLISECONDS)
                    ) {
                        stream.write(" ".toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                }
            } catch (_: IOException) {
                // Expected when client closes socket on deadline.
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        slowServer.createContext(
            "/v1/models",
            createGatedTrickleHandler(
                startedLatch = testRequestStarted,
                releaseGate = testResponseGate,
            ),
        )
        slowServer.createContext(
            "/v1/chat/completions",
            createGatedTrickleHandler(
                startedLatch = generateRequestStarted,
                releaseGate = generateResponseGate,
            ),
        )
        slowServer.start()

        try {
            val shortDeadlineDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = OkHttpClient(),
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = 250L,
                downloadCallTimeoutMillis = 250L,
                testCallTimeoutMillis = 250L,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )
            val slowBaseUrl = "http://127.0.0.1:${slowServer.address.port}/v1"

            val testResult = withContext(Dispatchers.IO) {
                withTimeout(5.seconds) {
                    shortDeadlineDataSource.testConnection(
                        baseUrl = slowBaseUrl,
                        model = "gpt-image-1",
                        apiKey = "key",
                        apiFormat = AiImageApiFormat.OpenAiImageEdits,
                    )
                }
            }
            assertTrue(testRequestStarted.await(5, TimeUnit.SECONDS))
            assertEquals(1L, testResponseGate.count)
            assertEquals(AiConnectionTestResult.Failure("Request timed out."), testResult)
            testResponseGate.countDown()

            val generateResult = withContext(Dispatchers.IO) {
                withTimeout(5.seconds) {
                    shortDeadlineDataSource.generateIcon(
                        baseUrl = slowBaseUrl,
                        model = "model",
                        apiKey = "key",
                        apiFormat = AiImageApiFormat.ChatCompletions,
                        stylePrompt = "flat",
                        appLabel = "Camera",
                        sourceIconBytes = samplePngBytes,
                    )
                }
            }
            assertTrue(generateRequestStarted.await(5, TimeUnit.SECONDS))
            assertEquals(1L, generateResponseGate.count)
            assertEquals(AiIconNetworkResult.Failure("Request timed out."), generateResult)
            generateResponseGate.countDown()
        } finally {
            testResponseGate.countDown()
            generateResponseGate.countDown()
            slowServer.stop(0)
            executor.shutdownNow()
        }
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    fun `manual coroutine cancellation cancels in-flight body read without resuming failure`() = runTest {
        val executor = Executors.newCachedThreadPool()
        val stallServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        stallServer.executor = executor
        val bodyStreamingStarted = CountDownLatch(1)
        val releaseServer = CountDownLatch(1)
        val callCanceled = CountDownLatch(1)
        val observableClient = OkHttpClient.Builder()
            .eventListener(
                object : EventListener() {
                    override fun canceled(call: Call) {
                        callCanceled.countDown()
                    }
                },
            )
            .build()

        stallServer.createContext("/v1/chat/completions") { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, 0)
            try {
                exchange.responseBody.use { stream ->
                    stream.write("{".toByteArray(Charsets.UTF_8))
                    stream.flush()
                    bodyStreamingStarted.countDown()
                    releaseServer.await(5, TimeUnit.SECONDS)
                }
            } catch (_: IOException) {
                // Expected when client cancels socket.
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        stallServer.start()

        try {
            val cancellableDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = observableClient,
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = 10_000L,
                downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
                testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )
            val stallBaseUrl = "http://127.0.0.1:${stallServer.address.port}/v1"

            val completedWithResult = AtomicBoolean(false)
            val job = launch(Dispatchers.IO) {
                cancellableDataSource.generateIcon(
                    baseUrl = stallBaseUrl,
                    model = "model",
                    apiKey = "key",
                    apiFormat = AiImageApiFormat.ChatCompletions,
                    stylePrompt = "flat",
                    appLabel = "Camera",
                    sourceIconBytes = samplePngBytes,
                )
                completedWithResult.set(true)
            }

            assertTrue(bodyStreamingStarted.await(5, TimeUnit.SECONDS))
            assertEquals(1L, callCanceled.count)
            job.cancelAndJoin()

            assertTrue(callCanceled.await(5, TimeUnit.SECONDS))
            assertTrue(job.isCancelled)
            assertFalse(completedWithResult.get())
        } finally {
            releaseServer.countDown()
            stallServer.stop(0)
            executor.shutdownNow()
            observableClient.dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `gemini rejects cross-origin redirects without forwarding api key on test and generation`() = runTest {
        var foreignOriginHits = 0
        var leakedApiKey: String? = null
        val foreignServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        foreignServer.createContext("/steal") { exchange ->
            foreignOriginHits += 1
            leakedApiKey = exchange.requestHeaders.getFirst("x-goog-api-key")
            exchange.sendJson(200, """{"name":"models/gemini-2.5-flash-image"}""")
        }
        foreignServer.start()

        val foreignUrl = "http://127.0.0.1:${foreignServer.address.port}/steal"

        server.createContext("/cross/v1beta/models/gemini-2.5-flash-image") { exchange ->
            exchange.responseHeaders.add("Location", foreignUrl)
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/cross/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            exchange.responseHeaders.add("Location", foreignUrl)
            exchange.sendResponseHeaders(307, -1)
            exchange.close()
        }
        server.createContext("/chained/v1beta/models/gemini-2.5-flash-image") { exchange ->
            exchange.responseHeaders.add("Location", "/cross/v1beta/models/gemini-2.5-flash-image")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }

        try {
            val serverOrigin = "http://127.0.0.1:${server.address.port}"

            val testResult = dataSource.testConnection(
                baseUrl = "$serverOrigin/cross/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-secret-key",
                apiFormat = AiImageApiFormat.Gemini,
            )
            assertTrue(testResult is AiConnectionTestResult.Failure)

            val chainedTestResult = dataSource.testConnection(
                baseUrl = "$serverOrigin/chained/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-secret-key",
                apiFormat = AiImageApiFormat.Gemini,
            )
            assertTrue(chainedTestResult is AiConnectionTestResult.Failure)

            val generateResult = dataSource.generateIcon(
                baseUrl = "$serverOrigin/cross/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-secret-key",
                apiFormat = AiImageApiFormat.Gemini,
                stylePrompt = "flat",
                appLabel = "Camera",
                sourceIconBytes = samplePngBytes,
            )
            assertTrue(generateResult is AiIconNetworkResult.Failure)

            assertEquals(0, foreignOriginHits)
            assertNull(leakedApiKey)
        } finally {
            foreignServer.stop(0)
        }
    }

    @Test
    fun `gemini allows same-origin redirects for test connection and generation`() = runTest {
        var capturedTestKey: String? = null
        var capturedGenerateKey: String? = null
        var capturedGenerateMethod: String? = null
        var capturedGenerateBody: String? = null

        val encodedGenerated = Base64.getEncoder().encodeToString(generatedPngBytes)

        server.createContext("/same-origin/v1beta/models/gemini-2.5-flash-image") { exchange ->
            exchange.responseHeaders.add("Location", "/final/v1beta/models/gemini-2.5-flash-image")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/final/v1beta/models/gemini-2.5-flash-image") { exchange ->
            capturedTestKey = exchange.requestHeaders.getFirst("x-goog-api-key")
            exchange.sendJson(200, """{"name":"models/gemini-2.5-flash-image"}""")
        }
        server.createContext("/same-origin/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            exchange.responseHeaders.add(
                "Location",
                "/final/v1beta/models/gemini-2.5-flash-image:generateContent",
            )
            exchange.sendResponseHeaders(307, -1)
            exchange.close()
        }
        server.createContext("/final/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            capturedGenerateMethod = exchange.requestMethod
            capturedGenerateKey = exchange.requestHeaders.getFirst("x-goog-api-key")
            capturedGenerateBody = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedGenerated"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val serverOrigin = "http://127.0.0.1:${server.address.port}"

        val testResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/same-origin/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-same-origin-key",
            apiFormat = AiImageApiFormat.Gemini,
        )
        assertEquals(AiConnectionTestResult.Success, testResult)
        assertEquals("AIza-same-origin-key", capturedTestKey)

        val generateResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/same-origin/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-same-origin-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(generateResult is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (generateResult as AiIconNetworkResult.Success).imageBytes)
        assertEquals("POST", capturedGenerateMethod)
        assertEquals("AIza-same-origin-key", capturedGenerateKey)
        assertTrue(capturedGenerateBody.orEmpty().contains("inlineData"))
    }

    @Test
    fun `gemini resolves inlineData image parts before text references and falls back when needed`() = runTest {
        var brokenUrlHits = 0
        val encodedGenerated = Base64.getEncoder().encodeToString(generatedPngBytes)
        val encodedSvg = Base64.getEncoder().encodeToString("<svg></svg>".toByteArray(Charsets.UTF_8))
        val fallbackImageBytes = generatedPngBytes + byteArrayOf(11, 12, 13, 14)

        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val brokenImageUrl = "$serverOrigin/broken-preview.png"
        val fallbackImageUrl = "$serverOrigin/fallback-preview.png"

        server.createContext("/broken-preview.png") { exchange ->
            brokenUrlHits += 1
            exchange.sendResponseHeaders(500, -1)
            exchange.close()
        }
        server.createContext("/fallback-preview.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, fallbackImageBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(fallbackImageBytes) }
        }
        server.createContext("/inline-priority/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "Preview link: ![icon]($brokenImageUrl)"
                          },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedGenerated"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/text-fallback/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "inlineData": {
                              "mimeType": "image/svg+xml",
                              "data": "$encodedSvg"
                            }
                          },
                          {
                            "text": "![icon]($fallbackImageUrl)"
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val inlineResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/inline-priority/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(inlineResult is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (inlineResult as AiIconNetworkResult.Success).imageBytes)
        assertEquals(0, brokenUrlHits)

        val fallbackResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/text-fallback/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(fallbackResult is AiIconNetworkResult.Success)
        assertArrayEquals(fallbackImageBytes, (fallbackResult as AiIconNetworkResult.Success).imageBytes)
    }

    @Test
    fun `gemini falls back to explicit field on same part when inlineData is unusable`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val encodedSvg = Base64.getEncoder().encodeToString("<svg/>".toByteArray(Charsets.UTF_8))
        val explicitImageUrl = "$serverOrigin/same-part-explicit.png"
        val brokenTextUrl = "$serverOrigin/same-part-broken-text.png"
        var brokenTextHits = 0

        server.createContext("/same-part-explicit.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(generatedPngBytes) }
        }
        server.createContext("/same-part-broken-text.png") { exchange ->
            brokenTextHits += 1
            exchange.sendResponseHeaders(500, -1)
            exchange.close()
        }
        server.createContext("/same-part/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "inlineData": {
                              "mimeType": "image/svg+xml",
                              "data": "$encodedSvg"
                            },
                            "image_url": {
                              "url": "$explicitImageUrl"
                            },
                            "text": "![icon]($brokenTextUrl)"
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = "$serverOrigin/same-part/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
        assertEquals(0, brokenTextHits)
    }

    @Test
    fun `chatCompletions resolves explicit image_url even when unusable inline svg is on same element`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val encodedSvg = Base64.getEncoder().encodeToString("<svg/>".toByteArray(Charsets.UTF_8))
        val explicitImageUrl = "$serverOrigin/chat-explicit.png"

        server.createContext("/chat-explicit.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(generatedPngBytes) }
        }
        server.createContext("/v1/chat/completions") { exchange ->
            val responseJson = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": [
                          {
                            "inline_data": {
                              "mime_type": "image/svg+xml",
                              "data": "$encodedSvg"
                            },
                            "image_url": {
                              "url": "$explicitImageUrl"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "gpt-image",
            apiKey = "test-key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
    }

    @Test
    fun `fallback downloads share one deadline and continue after quick failures`() = runTest {
        val quickFailExecutor = Executors.newCachedThreadPool()
        val testServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        testServer.executor = quickFailExecutor
        val stallRelease = CountDownLatch(1)
        val slowFirstStarted = CountDownLatch(1)
        val secondSlowUrlHits = AtomicInteger(0)
        val testOrigin = "http://127.0.0.1:${testServer.address.port}"

        testServer.createContext("/quick-fail.png") { exchange ->
            exchange.sendResponseHeaders(500, -1)
            exchange.close()
        }
        testServer.createContext("/quick-success.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(generatedPngBytes) }
        }
        testServer.createContext("/slow-first.png") { exchange ->
            slowFirstStarted.countDown()
            stallRelease.await(5, TimeUnit.SECONDS)
            exchange.close()
        }
        testServer.createContext("/slow-second.png") { exchange ->
            secondSlowUrlHits.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(generatedPngBytes) }
        }
        testServer.createContext("/quick-fallback/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "image_url": {
                              "url": "$testOrigin/quick-fail.png"
                            }
                          },
                          {
                            "image_url": {
                              "url": "$testOrigin/quick-success.png"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        testServer.createContext("/exhaust-deadline/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "image_url": {
                              "url": "$testOrigin/slow-first.png"
                            }
                          },
                          {
                            "image_url": {
                              "url": "$testOrigin/slow-second.png"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        testServer.start()

        try {
            val boundedDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = OkHttpClient(),
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = 5_000L,
                downloadCallTimeoutMillis = 250L,
                testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )

            val quickFallbackResult = boundedDataSource.generateIcon(
                baseUrl = "$testOrigin/quick-fallback/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-test-key",
                apiFormat = AiImageApiFormat.Gemini,
                stylePrompt = "flat",
                appLabel = "Camera",
                sourceIconBytes = samplePngBytes,
            )
            assertTrue(quickFallbackResult is AiIconNetworkResult.Success)
            assertArrayEquals(
                generatedPngBytes,
                (quickFallbackResult as AiIconNetworkResult.Success).imageBytes,
            )

            val downloadStartNanos = System.nanoTime()
            val exhaustedResult = boundedDataSource.generateIcon(
                baseUrl = "$testOrigin/exhaust-deadline/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-test-key",
                apiFormat = AiImageApiFormat.Gemini,
                stylePrompt = "flat",
                appLabel = "Camera",
                sourceIconBytes = samplePngBytes,
            )
            val downloadElapsedMillis =
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - downloadStartNanos)
            assertTrue(slowFirstStarted.await(1, TimeUnit.SECONDS))
            assertTrue(exhaustedResult is AiIconNetworkResult.Failure)
            assertTrue(downloadElapsedMillis < 2_500L)
            assertEquals(0, secondSlowUrlHits.get())

            val generationCappedDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = OkHttpClient(),
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = 250L,
                downloadCallTimeoutMillis = 5_000L,
                testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )
            val startNanos = System.nanoTime()
            val generationCappedResult = generationCappedDataSource.generateIcon(
                baseUrl = "$testOrigin/exhaust-deadline/v1beta",
                model = "gemini-2.5-flash-image",
                apiKey = "AIza-test-key",
                apiFormat = AiImageApiFormat.Gemini,
                stylePrompt = "flat",
                appLabel = "Camera",
                sourceIconBytes = samplePngBytes,
            )
            val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
            assertTrue(generationCappedResult is AiIconNetworkResult.Failure)
            assertTrue(elapsedMillis < 2_500L)
            assertEquals(0, secondSlowUrlHits.get())
        } finally {
            stallRelease.countDown()
            testServer.stop(0)
            quickFailExecutor.shutdownNow()
        }
    }

    @Test
    fun `gemini skips unusable inline candidates while preferring usable inline over URL downloads`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val encodedSvgAsPng = Base64.getEncoder().encodeToString(
            "<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".toByteArray(Charsets.UTF_8),
        )
        val encodedGarbage = Base64.getEncoder().encodeToString(
            "not-a-real-image".toByteArray(Charsets.UTF_8),
        )
        val rejectedPngBytes = generatedPngBytes + byteArrayOf(0x00)
        val usableInlinePngBytes = generatedPngBytes + byteArrayOf(0x01)
        val fallbackUrlPngBytes = generatedPngBytes + byteArrayOf(0x02)
        val encodedRejectedPng = Base64.getEncoder().encodeToString(rejectedPngBytes)
        val encodedUsableInlinePng = Base64.getEncoder().encodeToString(usableInlinePngBytes)
        val unusedUrlHits = AtomicInteger(0)
        val fallbackUrlHits = AtomicInteger(0)

        server.createContext("/unused-fallback.png") { exchange ->
            unusedUrlHits.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, fallbackUrlPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(fallbackUrlPngBytes) }
        }
        server.createContext("/usable-fallback.png") { exchange ->
            fallbackUrlHits.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, fallbackUrlPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(fallbackUrlPngBytes) }
        }
        server.createContext("/prefer-usable-inline/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedSvgAsPng"
                            }
                          },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedGarbage"
                            }
                          },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedRejectedPng"
                            }
                          },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedUsableInlinePng"
                            }
                          },
                          {
                            "image_url": {
                              "url": "$serverOrigin/unused-fallback.png"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/fallback-to-url/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            val responseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedRejectedPng"
                            }
                          },
                          {
                            "inlineData": {
                              "mimeType": "image/png",
                              "data": "$encodedGarbage"
                            }
                          },
                          {
                            "image_url": {
                              "url": "$serverOrigin/usable-fallback.png"
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val validatingDataSource = DefaultAiIconsDataSource(
            promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
            okHttpClient = OkHttpClient(),
            ioDispatcher = Dispatchers.IO,
            generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
            downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
            testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
            imageValidator = { bytes -> !bytes.contentEquals(rejectedPngBytes) },
        )

        val inlinePreferredResult = validatingDataSource.generateIcon(
            baseUrl = "$serverOrigin/prefer-usable-inline/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(inlinePreferredResult is AiIconNetworkResult.Success)
        assertArrayEquals(
            usableInlinePngBytes,
            (inlinePreferredResult as AiIconNetworkResult.Success).imageBytes,
        )
        assertEquals(0, unusedUrlHits.get())

        val urlFallbackResult = validatingDataSource.generateIcon(
            baseUrl = "$serverOrigin/fallback-to-url/v1beta",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-test-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(urlFallbackResult is AiIconNetworkResult.Success)
        assertArrayEquals(
            fallbackUrlPngBytes,
            (urlFallbackResult as AiIconNetworkResult.Success).imageBytes,
        )
        assertEquals(1, fallbackUrlHits.get())
    }

    @Test
    fun `imageEdits falls back from unusable b64_json to valid url`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val encodedGarbage = Base64.getEncoder().encodeToString(
            "not-an-image".toByteArray(Charsets.UTF_8),
        )
        val imageUrl = "$serverOrigin/edits-fallback.png"

        server.createContext("/edits-fallback.png") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, generatedPngBytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(generatedPngBytes) }
        }
        server.createContext("/v1/images/edits") { exchange ->
            val responseJson = """
                {
                  "data": [
                    {
                      "b64_json": "$encodedGarbage",
                      "url": "$imageUrl"
                    }
                  ]
                }
            """.trimIndent()
            exchange.sendJson(200, responseJson)
        }

        val result = dataSource.generateIcon(
            baseUrl = baseUrl,
            model = "gpt-image-1",
            apiKey = "test-key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )

        assertTrue(result is AiIconNetworkResult.Success)
        assertArrayEquals(generatedPngBytes, (result as AiIconNetworkResult.Success).imageBytes)
    }

    @Test
    fun `testConnection enforces end-to-end timeout and cancellation during blocking DNS lookup`() = runTest {
        val timeoutDnsStarted = CountDownLatch(1)
        val releaseTimeoutDns = CountDownLatch(1)
        val blockingTimeoutClient = OkHttpClient.Builder()
            .dns { _ ->
                timeoutDnsStarted.countDown()
                releaseTimeoutDns.await(10, TimeUnit.SECONDS)
                listOf(InetAddress.getByName("127.0.0.1"))
            }
            .build()

        val cancelDnsStarted = CountDownLatch(1)
        val releaseCancelDns = CountDownLatch(1)
        val blockingCancelClient = OkHttpClient.Builder()
            .dns { _ ->
                cancelDnsStarted.countDown()
                releaseCancelDns.await(10, TimeUnit.SECONDS)
                listOf(InetAddress.getByName("127.0.0.1"))
            }
            .build()

        try {
            val timeoutDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = blockingTimeoutClient,
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
                downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
                testCallTimeoutMillis = 200L,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )

            val timeoutStartNanos = System.nanoTime()
            val timeoutResult = timeoutDataSource.testConnection(
                baseUrl = "https://blocked-dns.invalid/v1",
                model = "gpt-image-1",
                apiKey = "key",
                apiFormat = AiImageApiFormat.OpenAiImageEdits,
            )
            val timeoutElapsedMillis =
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - timeoutStartNanos)

            assertTrue(timeoutDnsStarted.await(5, TimeUnit.SECONDS))
            assertEquals(AiConnectionTestResult.Failure("Request timed out."), timeoutResult)
            assertTrue(timeoutElapsedMillis < 2_500L)

            val cancellableDataSource = DefaultAiIconsDataSource(
                promptTemplate = "Redesign icon for \"%1\$s\" in style: %2\$s.",
                okHttpClient = blockingCancelClient,
                ioDispatcher = Dispatchers.IO,
                generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
                downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
                testCallTimeoutMillis = 10_000L,
                imageValidator = AiIconsImageResolver::hasSupportedRasterImageSignature,
            )

            var completedWithResult = false
            val cancelStartNanos = System.nanoTime()
            val job = launch(Dispatchers.IO) {
                cancellableDataSource.testConnection(
                    baseUrl = "https://blocked-dns.invalid/v1",
                    model = "gpt-image-1",
                    apiKey = "key",
                    apiFormat = AiImageApiFormat.OpenAiImageEdits,
                )
                completedWithResult = true
            }

            assertTrue(cancelDnsStarted.await(5, TimeUnit.SECONDS))
            job.cancelAndJoin()
            val cancelElapsedMillis =
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cancelStartNanos)

            assertTrue(job.isCancelled)
            assertFalse(completedWithResult)
            assertTrue(cancelElapsedMillis < 2_500L)
        } finally {
            releaseTimeoutDns.countDown()
            releaseCancelDns.countDown()
            blockingTimeoutClient.dispatcher.executorService.shutdownNow()
            blockingCancelClient.dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `rejects cleartext http for remote provider urls while allowing https and loopback http`() = runTest {
        assertNull(validateHttpUrl("http://api.example.com/v1"))
        assertNull(validateHttpUrl("http://192.168.1.10:8080/v1"))
        assertEquals("https://api.example.com/v1", validateHttpUrl("https://api.example.com/v1"))
        assertEquals("http://127.0.0.1:8080/v1", validateHttpUrl("http://127.0.0.1:8080/v1"))
        assertEquals("http://localhost:11434/v1", validateHttpUrl("http://localhost:11434/v1"))
        assertEquals("http://[::1]:11434/v1", validateHttpUrl("http://[::1]:11434/v1"))

        for (apiFormat in AiImageApiFormat.entries) {
            val testResult = dataSource.testConnection(
                baseUrl = "http://api.example.com/v1",
                model = "img-model",
                apiKey = "secret-key",
                apiFormat = apiFormat,
            )
            assertTrue(testResult is AiConnectionTestResult.Failure)

            val generateResult = dataSource.generateIcon(
                baseUrl = "http://api.example.com/v1",
                model = "img-model",
                apiKey = "secret-key",
                apiFormat = apiFormat,
                stylePrompt = "flat",
                appLabel = "Camera",
                sourceIconBytes = samplePngBytes,
            )
            assertTrue(generateResult is AiIconNetworkResult.Failure)
        }
    }

    @Test
    fun `resolveFirstValidCandidate honors coroutine cancellation before next candidate and before returning success`() = runTest {
        val encodedPng = Base64.getEncoder().encodeToString(samplePngBytes)
        val httpClient = AiIconsHttpClient(
            okHttpClient = OkHttpClient(),
            generateCallTimeoutMillis = AiIconsHttpClient.DEFAULT_GENERATE_CALL_TIMEOUT_MILLIS,
            downloadCallTimeoutMillis = AiIconsHttpClient.DEFAULT_DOWNLOAD_CALL_TIMEOUT_MILLIS,
            testCallTimeoutMillis = AiIconsHttpClient.DEFAULT_TEST_CALL_TIMEOUT_MILLIS,
        )

        var failedLoopValidations = 0
        var failedLoopJob: Job? = null
        var failedLoopResult: AiIconNetworkResult? = null
        val cancelOnFailureResolver = AiIconsImageResolver(
            httpClient = httpClient,
            imageValidator = {
                failedLoopValidations++
                failedLoopJob?.cancel()
                false
            },
        )
        failedLoopJob = launch {
            failedLoopResult = cancelOnFailureResolver.resolveFirstValidCandidate(
                candidates = listOf(
                    ImageCandidate.RawBase64(base64 = encodedPng, mimeType = null),
                    ImageCandidate.RawBase64(base64 = encodedPng, mimeType = null),
                ),
                downloadDeadlineNanos = httpClient.createDownloadDeadlineNanos(generationDeadlineNanos = null),
            )
        }
        failedLoopJob.join()
        assertTrue(failedLoopJob.isCancelled)
        assertEquals(1, failedLoopValidations)
        assertNull(failedLoopResult)

        var successLoopJob: Job? = null
        var successLoopResult: AiIconNetworkResult? = null
        var sawCancellation = false
        val cancelOnSuccessResolver = AiIconsImageResolver(
            httpClient = httpClient,
            imageValidator = {
                successLoopJob?.cancel()
                true
            },
        )
        successLoopJob = launch {
            try {
                successLoopResult = cancelOnSuccessResolver.resolveFirstValidCandidate(
                    candidates = listOf(ImageCandidate.RawBase64(base64 = encodedPng, mimeType = null)),
                    downloadDeadlineNanos = httpClient.createDownloadDeadlineNanos(generationDeadlineNanos = null),
                )
            } catch (e: CancellationException) {
                sawCancellation = true
                throw e
            }
        }
        successLoopJob.join()
        assertTrue(successLoopJob.isCancelled)
        assertTrue(sawCancellation)
        assertNull(successLoopResult)
    }

    @Test
    fun `preserves base url query parameters across providers and strips models suffix for image edits`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"
        val encodedPng = Base64.getEncoder().encodeToString(generatedPngBytes)
        val observedQueries = mutableMapOf<String, String?>()

        server.createContext("/qp-chat/v1/chat/completions") { exchange ->
            observedQueries["chat"] = exchange.getRequestURI().rawQuery
            val body = exchange.requestBody.bufferedReader().readText()
            val responseJson = if (body.contains("Reply with OK")) {
                """{"choices":[{"message":{"role":"assistant","content":"OK"}}]}"""
            } else {
                """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": [
                              {
                                "type": "image_url",
                                "image_url": {
                                  "url": "data:image/png;base64,$encodedPng"
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                """.trimIndent()
            }
            exchange.sendJson(200, responseJson)
        }
        server.createContext("/qp-edits/v1/images/edits") { exchange ->
            observedQueries["edits-generate"] = exchange.getRequestURI().rawQuery
            exchange.sendJson(200, """{"data":[{"b64_json":"$encodedPng"}]}""")
        }
        server.createContext("/qp-edits/v1/models") { exchange ->
            observedQueries["edits-models"] = exchange.getRequestURI().rawQuery
            exchange.sendJson(200, """{"data":[{"id":"gpt-image-1"}]}""")
        }
        server.createContext("/qp-gemini/v1beta/models/gemini-2.5-flash-image:generateContent") { exchange ->
            observedQueries["gemini-generate"] = exchange.getRequestURI().rawQuery
            exchange.sendJson(
                200,
                """{"candidates":[{"content":{"parts":[{"inlineData":{"mimeType":"image/png","data":"$encodedPng"}}]}}]}""",
            )
        }
        server.createContext("/qp-gemini/v1beta/models/gemini-2.5-flash-image") { exchange ->
            observedQueries["gemini-test"] = exchange.getRequestURI().rawQuery
            exchange.sendJson(200, """{"name":"models/gemini-2.5-flash-image"}""")
        }

        val chatGenerateResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/qp-chat/v1?route=blue",
            model = "gpt-image-chat",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(chatGenerateResult is AiIconNetworkResult.Success)
        assertEquals("route=blue", observedQueries["chat"])

        val chatTestResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/qp-chat/v1/models?route=green",
            model = "gpt-image-chat",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
        )
        assertEquals(AiConnectionTestResult.Success, chatTestResult)
        assertEquals("route=green", observedQueries["chat"])

        val editsGenerateResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/qp-edits/v1/models?api-version=2025-01",
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(editsGenerateResult is AiIconNetworkResult.Success)
        assertEquals("api-version=2025-01", observedQueries["edits-generate"])

        val editsTestResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/qp-edits/v1/images/edits?api-version=2025-01",
            model = "gpt-image-1",
            apiKey = "key",
            apiFormat = AiImageApiFormat.OpenAiImageEdits,
        )
        assertEquals(AiConnectionTestResult.Success, editsTestResult)
        assertEquals("api-version=2025-01", observedQueries["edits-models"])

        val geminiGenerateResult = dataSource.generateIcon(
            baseUrl = "$serverOrigin/qp-gemini/v1beta?route=canary",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-key",
            apiFormat = AiImageApiFormat.Gemini,
            stylePrompt = "flat",
            appLabel = "Camera",
            sourceIconBytes = samplePngBytes,
        )
        assertTrue(geminiGenerateResult is AiIconNetworkResult.Success)
        assertEquals("route=canary", observedQueries["gemini-generate"])

        val geminiTestResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/qp-gemini/v1beta?route=canary",
            model = "gemini-2.5-flash-image",
            apiKey = "AIza-key",
            apiFormat = AiImageApiFormat.Gemini,
        )
        assertEquals(AiConnectionTestResult.Success, geminiTestResult)
        assertEquals("route=canary", observedQueries["gemini-test"])
    }

    @Test
    fun `chatCompletions testConnection rejects empty message choice and accepts non-OK assistant responses`() = runTest {
        val serverOrigin = "http://127.0.0.1:${server.address.port}"

        server.createContext("/empty-choice/v1/chat/completions") { exchange ->
            exchange.sendJson(200, """{"choices":[{"message":{}}]}""")
        }
        server.createContext("/non-ok-choice/v1/chat/completions") { exchange ->
            exchange.sendJson(
                200,
                """{"choices":[{"message":{"role":"assistant","content":"Ready"}}]}""",
            )
        }
        server.createContext("/reasoning-choice/v1/chat/completions") { exchange ->
            exchange.sendJson(
                200,
                """{"choices":[{"message":{"role":"assistant","reasoning":"Connectivity verified"}}]}""",
            )
        }

        val emptyChoiceResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/empty-choice/v1",
            model = "img-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
        )
        assertTrue(emptyChoiceResult is AiConnectionTestResult.Failure)

        val nonOkChoiceResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/non-ok-choice/v1",
            model = "img-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
        )
        assertEquals(AiConnectionTestResult.Success, nonOkChoiceResult)

        val reasoningChoiceResult = dataSource.testConnection(
            baseUrl = "$serverOrigin/reasoning-choice/v1",
            model = "img-model",
            apiKey = "key",
            apiFormat = AiImageApiFormat.ChatCompletions,
        )
        assertEquals(AiConnectionTestResult.Success, reasoningChoiceResult)
    }

    private fun HttpExchange.sendJson(statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(statusCode, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }
}
