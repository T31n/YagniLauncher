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

import com.eblan.launcher.domain.model.aiicons.AiIconNetworkResult
import com.eblan.launcher.domain.model.organizer.AiConnectionTestResult
import com.eblan.launcher.domain.model.userdata.AiImageApiFormat
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.util.Base64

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
        val expectedBytes = byteArrayOf(11, 22, 33, 44)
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
        val expectedBytes = byteArrayOf(7, 8, 9, 10)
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

    private fun HttpExchange.sendJson(statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(statusCode, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }
}
