package io.github.caffelatte23.coranto.data.digest

import io.github.caffelatte23.coranto.core.Pick
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.concurrent.TimeUnit

class ClaudeClientTest {
    private val server = MockWebServer().apply { start() }
    private val client = ClaudeClient(OkHttpClient(), server.url("/"))
    private val key = "unit-test-secret"
    private val success =
        """
        {"stop_reason":"end_turn","content":[{"type":"thinking","thinking":"ignored"},
        {"type":"text","text":"{\"title\":\"A\",\"lead\":\"B\",\"picks\":[{\"n\":1,\"why\":\"C\"}]}"}]}
        """.trimIndent()

    @After fun close() = server.close()

    private suspend fun digest(body: String): ClaudeResult {
        server.enqueue(MockResponse.Builder().body(body).build())
        return client.digest(key, "input")
    }

    @Test fun sendsSchemaAndSkipsThinkingBlocks() =
        runBlocking {
            assertEquals(ClaudeResult.Ok("A", "B", listOf(Pick(1, "C"))), digest(success))
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/v1/messages", request.url.encodedPath)
            assertEquals(key, request.headers["x-api-key"])
            assertEquals("2026-10-21", request.headers["anthropic-version"])
            val expected = checkNotNull(javaClass.getResource("/digest/request.json")).readText()
            assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(checkNotNull(request.body).utf8()))
        }

    @Test fun incompleteAndBrokenResponsesAreRetry() =
        runBlocking {
            for (reason in listOf("max_tokens", "refusal", "unknown")) {
                assertEquals(ClaudeResult.Retry, digest(success.replace("end_turn", reason)))
            }
            for (body in listOf("{", "{}", success.replace("title", "bad"), "x".repeat(1024 * 1024 + 1))) {
                assertEquals(ClaudeResult.Retry, digest(body))
            }
        }

    @Test fun mapsHttpErrorsWithoutExposingKey() =
        runBlocking {
            val stops =
                mapOf(
                    StopReason.Key to listOf(401, 403),
                    StopReason.Billing to listOf(402, 429),
                    StopReason.Bad to listOf(400, 404, 413),
                )
            for ((reason, codes) in stops) {
                for (code in codes) {
                    server.enqueue(
                        MockResponse
                            .Builder()
                            .code(code)
                            .body(key)
                            .build(),
                    )
                    val result = client.digest(key, "input")
                    assertEquals(ClaudeResult.Stop(reason), result)
                    assertFalse(result.toString().contains(key))
                }
            }
            for (code in listOf(429, 500, 504, 529, 302)) {
                server.enqueue(
                    MockResponse
                        .Builder()
                        .code(code)
                        .addHeader("retry-after", "1")
                        .addHeader("Location", "/other")
                        .build(),
                )
                assertEquals(ClaudeResult.Retry, client.digest(key, "input"))
            }
            assertEquals(12, server.requestCount)
        }

    @Test fun invalidHeaderAndReflectedKeyAreNotExposed() =
        runBlocking {
            assertEquals(ClaudeResult.Retry, client.digest("$key\n", "input"))
            assertEquals(ClaudeResult.Retry, digest(success.replace("A", key)))
        }

    @Test fun timeoutIsRetry() =
        runBlocking {
            val http = OkHttpClient.Builder().callTimeout(200, TimeUnit.MILLISECONDS).build()
            server.enqueue(
                MockResponse
                    .Builder()
                    .headersDelay(1, TimeUnit.SECONDS)
                    .body(success)
                    .build(),
            )
            assertEquals(ClaudeResult.Retry, ClaudeClient(http, server.url("/")).digest(key, "input"))
        }
}
