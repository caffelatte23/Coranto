package io.github.caffelatte23.coranto.data.digest

import io.github.caffelatte23.coranto.core.DigestSystemPrompt
import io.github.caffelatte23.coranto.core.Pick
import io.github.caffelatte23.coranto.data.readResponse
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_ENTITY_TOO_LARGE
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_OK
import java.net.HttpURLConnection.HTTP_PAYMENT_REQUIRED
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.util.concurrent.TimeUnit

sealed interface ClaudeResult {
    data class Ok(
        val title: String,
        val lead: String,
        val picks: List<Pick>,
    ) : ClaudeResult

    data class Stop(
        val reason: StopReason,
    ) : ClaudeResult

    data object Retry : ClaudeResult
}

enum class StopReason { Key, Billing, Bad }

private const val THROTTLED = 429
private const val TIMEOUT = 90L
private const val LIMIT = 1024L * 1024
private const val TOKENS = 4000
private val json = Json { ignoreUnknownKeys = true }
private val format =
    Json.parseToJsonElement(
        """
        {
          "effort": "low",
          "format": {
            "type": "json_schema",
            "schema": {
              "type": "object",
              "properties": {
                "title": {
                  "type": "string"
                },
                "lead": {
                  "type": "string"
                },
                "picks": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "n": {
                        "type": "integer"
                      },
                      "why": {
                        "type": "string"
                      }
                    },
                    "required": [
                      "n",
                      "why"
                    ],
                    "additionalProperties": false
                  }
                }
              },
              "required": [
                "title",
                "lead",
                "picks"
              ],
              "additionalProperties": false
            }
          }
        }
        """.trimIndent(),
    )

private fun requestBody(input: String) =
    buildJsonObject {
        put("model", "claude-haiku-5-5")
        put("max_tokens", TOKENS)
        put("system", DigestSystemPrompt)
        putJsonArray("messages") {
            addJsonObject {
                put("role", "user")
                put("content", input)
            }
        }
        put("output_config", format)
    }.toString().toRequestBody("application/json".toMediaType())

@Serializable
private data class Message(
    @SerialName("stop_reason") val reason: String,
    val content: List<Block>,
)

@Serializable
private data class Block(
    val type: String,
    val text: String? = null,
)

@Serializable
private data class Answer(
    val title: String,
    val lead: String,
    val picks: List<Selection>,
)

@Serializable
private data class Selection(
    val n: Int,
    val why: String,
)

class ClaudeClient(
    http: OkHttpClient,
    baseUrl: HttpUrl,
) {
    private val endpoint = checkNotNull(baseUrl.resolve("/v1/messages"))
    private val client =
        http
            .newBuilder()
            .readTimeout(TIMEOUT, TimeUnit.SECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()

    suspend fun digest(
        apiKey: String,
        input: String,
    ): ClaudeResult =
        try {
            val request =
                Request
                    .Builder()
                    .url(endpoint)
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2026-10-21")
                    .post(requestBody(input))
                    .build()
            client.newCall(request).readResponse { response ->
                when (response.code) {
                    HTTP_OK -> answer(response, apiKey)
                    HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> ClaudeResult.Stop(StopReason.Key)
                    HTTP_PAYMENT_REQUIRED -> ClaudeResult.Stop(StopReason.Billing)
                    THROTTLED -> rateLimit(response)
                    HTTP_BAD_REQUEST, HTTP_NOT_FOUND, HTTP_ENTITY_TOO_LARGE -> ClaudeResult.Stop(StopReason.Bad)
                    else -> ClaudeResult.Retry
                }
            }
        } catch (_: IOException) {
            ClaudeResult.Retry
        } catch (_: IllegalArgumentException) {
            ClaudeResult.Retry
        }

    private fun rateLimit(response: Response): ClaudeResult =
        if (response.header("retry-after") == null) ClaudeResult.Stop(StopReason.Billing) else ClaudeResult.Retry

    private fun answer(
        response: Response,
        key: String,
    ): ClaudeResult {
        if (response.body.source().request(LIMIT + 1)) return ClaudeResult.Retry
        return decode(response.body.string(), key)
    }

    private fun decode(
        body: String,
        key: String,
    ): ClaudeResult {
        val message = json.decodeFromString<Message>(body)
        if (message.reason != "end_turn") return ClaudeResult.Retry
        val text = message.content.filter { it.type == "text" }.joinToString("") { requireNotNull(it.text) }
        val answer = Json.decodeFromString<Answer>(text)
        val result = ClaudeResult.Ok(answer.title, answer.lead, answer.picks.map { Pick(it.n, it.why) })
        return if (key in result.title || key in result.lead ||
            result.picks.any { key in it.why }
        ) {
            ClaudeResult.Retry
        } else {
            result
        }
    }
}
