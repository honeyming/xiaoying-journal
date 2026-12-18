package com.xiaoying.journal

import java.util.concurrent.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingModelProtocolAdapterTest {
    private val messages = JSONArray()
        .put(
            JSONObject()
                .put("role", "system")
                .put("content", "system prompt"),
        )
        .put(
            JSONObject()
                .put("role", "user")
                .put("content", "hello"),
        )

    @Test
    fun buildsOpenAiChatRequest() {
        val request = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.OPENAI_CHAT),
            messages,
            1_000,
        )

        assertEquals("https://example.test/v1/chat/completions", request.url)
        assertEquals(
            "Bearer key",
            request.headers["Authorization"],
        )
        assertEquals(
            "hello",
            request.body.optJSONArray("messages")
                ?.optJSONObject(1)
                ?.optString("content"),
        )
    }

    @Test
    fun buildsOpenAiResponsesRequest() {
        val request = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.OPENAI_RESPONSES),
            messages,
            1_000,
        )

        assertEquals("https://example.test/v1/responses", request.url)
        assertEquals("system prompt", request.body.optString("instructions"))
        assertEquals(
            "user",
            request.body.optJSONArray("input")
                ?.optJSONObject(0)
                ?.optString("role"),
        )
    }

    @Test
    fun buildsAnthropicRequestWithNativeHeaders() {
        val request = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.ANTHROPIC_MESSAGES),
            messages,
            1_000,
        )

        assertEquals("https://example.test/v1/messages", request.url)
        assertEquals("key", request.headers["x-api-key"])
        assertEquals(
            "2023-06-01",
            request.headers["anthropic-version"],
        )
        assertEquals("system prompt", request.body.optString("system"))
        assertEquals(
            1,
            request.body.optJSONArray("messages")?.length(),
        )
    }

    @Test
    fun buildsGeminiRequestWithModelPathAndApiKeyHeader() {
        val request = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.GEMINI_GENERATE_CONTENT),
            messages,
            1_000,
        )

        assertTrue(request.url.endsWith("/models/model:generateContent"))
        assertEquals("key", request.headers["x-goog-api-key"])
        assertTrue(
            request.body.has("systemInstruction"),
        )
        assertEquals(
            1,
            request.body.optJSONArray("contents")?.length(),
        )
    }

    @Test
    fun enablesNativeJsonModeForStructuredYingRequests() {
        val chat = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.OPENAI_CHAT),
            messages,
            1_000,
            structuredOutput = true,
        )
        val responses = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.OPENAI_RESPONSES),
            messages,
            1_000,
            structuredOutput = true,
        )
        val gemini = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.GEMINI_GENERATE_CONTENT),
            messages,
            1_000,
            structuredOutput = true,
        )
        val anthropic = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.ANTHROPIC_MESSAGES),
            messages,
            1_000,
            structuredOutput = true,
        )

        assertEquals(
            "json_object",
            chat.body.getJSONObject("response_format").getString("type"),
        )
        assertEquals(
            "json_object",
            responses.body.getJSONObject("text")
                .getJSONObject("format")
                .getString("type"),
        )
        assertEquals(
            "application/json",
            gemini.body.getJSONObject("generationConfig")
                .getString("responseMimeType"),
        )
        assertFalse(anthropic.body.has("response_format"))
    }

    @Test
    fun leavesNonYingRequestsAndUndeclaredProfilesInPlainTextMode() {
        val plain = YingModelProtocolAdapter.prepare(
            endpoint(JournalModelProtocol.OPENAI_CHAT),
            messages,
            1_000,
        )
        val undeclared = YingModelProtocolAdapter.prepare(
            endpoint(
                JournalModelProtocol.GEMINI_GENERATE_CONTENT,
                capabilities = setOf(JournalModelCapability.VISION),
            ),
            messages,
            1_000,
            structuredOutput = true,
        )

        assertFalse(plain.body.has("response_format"))
        assertFalse(
            undeclared.body.getJSONObject("generationConfig")
                .has("responseMimeType"),
        )
    }

    @Test
    fun omitsImagesWhenVisionIsNotDeclared() {
        val withImage = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "text")
                                .put("text", "describe"),
                        )
                        .put(
                            JSONObject()
                                .put("type", "image_url")
                                .put(
                                    "image_url",
                                    "data:image/png;base64,AAAA",
                                ),
                        ),
                ),
        )
        val withoutVision = endpoint(
            JournalModelProtocol.OPENAI_CHAT,
            capabilities = setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
                JournalModelCapability.TOOL_CALLING,
            ),
        )
        val withVision = withoutVision.copy(
            capabilities = withoutVision.capabilities +
                JournalModelCapability.VISION,
        )

        val stripped = YingModelProtocolAdapter.prepare(
            withoutVision,
            withImage,
            500,
        )
        val preserved = YingModelProtocolAdapter.prepare(
            withVision,
            withImage,
            500,
        )

        assertFalse(stripped.body.toString().contains("data:image"))
        assertTrue(preserved.body.toString().contains("data:image"))
        assertEquals(
            1,
            YingModelProtocolAdapter
                .degradations(withoutVision, withImage)
                .size,
        )
    }

    @Test
    fun parsesEveryNativeTextShape() {
        assertEquals(
            "chat",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.OPENAI_CHAT,
                """
                {"choices":[{"message":{"content":"chat"}}],
                 "usage":{"total_tokens":9}}
                """.trimIndent(),
            ).first,
        )
        assertEquals(
            "responses",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.OPENAI_RESPONSES,
                """{"output_text":"responses"}""",
            ).first,
        )
        assertEquals(
            "anthropic",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.ANTHROPIC_MESSAGES,
                """{"content":[{"type":"text","text":"anthropic"}]}""",
            ).first,
        )
        assertEquals(
            "gemini",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.GEMINI_GENERATE_CONTENT,
                """
                {"candidates":[{"content":{"parts":[
                  {"text":"gemini"}
                ]}}]}
                """.trimIndent(),
            ).first,
        )
    }

    @Test
    fun parsesStreamingDeltasForNativeProtocols() {
        assertEquals(
            "ab",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.OPENAI_CHAT,
                "data: {\"choices\":[{\"delta\":{\"content\":\"a\"}}]}\n" +
                    "data: {\"choices\":[{\"delta\":{\"content\":\"b\"}}]}\n" +
                    "data: [DONE]",
            ).first,
        )
        assertEquals(
            "ab",
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.ANTHROPIC_MESSAGES,
                "data: {\"type\":\"content_block_delta\"," +
                    "\"delta\":{\"text\":\"a\"}}\n" +
                    "data: {\"type\":\"content_block_delta\"," +
                    "\"delta\":{\"text\":\"b\"}}",
            ).first,
        )
    }

    @Test
    fun rejectsInvalidJsonAndClassifiesHttpFailures() {
        assertThrows(YingModelProtocolException::class.java) {
            YingModelProtocolAdapter.parse(
                JournalModelProtocol.OPENAI_CHAT,
                "not-json",
            )
        }
        assertEquals("rate limited", YingModelApiClient.errorKind(429))
        assertEquals("server error", YingModelApiClient.errorKind(503))
        assertEquals(
            "authentication failed",
            YingModelApiClient.errorKind(401),
        )
    }

    @Test
    fun detectsTruncatedResponses() {
        assertTrue(
            YingModelProtocolAdapter.truncated(
                JournalModelProtocol.OPENAI_CHAT,
                """{"choices":[{"finish_reason":"length"}]}""",
            ),
        )
        assertTrue(
            YingModelProtocolAdapter.truncated(
                JournalModelProtocol.ANTHROPIC_MESSAGES,
                """{"stop_reason":"max_tokens"}""",
            ),
        )
        assertTrue(
            YingModelProtocolAdapter.truncated(
                JournalModelProtocol.GEMINI_GENERATE_CONTENT,
                """{"candidates":[{"finishReason":"MAX_TOKENS"}]}""",
            ),
        )
    }

    @Test
    fun surfacesRateLimitAndServerErrorsFromTheHttpLayer() {
        val endpoint = endpoint(JournalModelProtocol.OPENAI_CHAT)
        val rateLimited = YingModelApiClient {
                _,
                _,
            ->
            YingHttpResult(
                429,
                """{"error":{"message":"slow down"}}""",
            )
        }
        val rateError = assertThrows(
            YingModelProtocolException::class.java,
        ) {
            rateLimited.request(endpoint, messages, 500)
        }
        assertEquals(429, rateError.status)
        assertTrue(rateError.message.orEmpty().contains("rate limited"))

        val serverError = YingModelApiClient {
                _,
                _,
            ->
            YingHttpResult(503, """{"error":{"message":"down"}}""")
        }
        val serverFailure = assertThrows(
            YingModelProtocolException::class.java,
        ) {
            serverError.request(endpoint, messages, 500)
        }
        assertEquals(503, serverFailure.status)
        assertTrue(serverFailure.message.orEmpty().contains("server error"))
    }

    @Test
    fun cancellationDoesNotBecomeAProviderFallback() {
        val endpoint = endpoint(JournalModelProtocol.OPENAI_CHAT)
        val cancelled = YingModelApiClient {
                _,
                _,
            ->
            throw CancellationException("cancelled")
        }

        assertThrows(CancellationException::class.java) {
            cancelled.request(
                endpoint,
                messages,
                500,
            ) { true }
        }
    }

    private fun endpoint(
        protocol: JournalModelProtocol,
        capabilities: Set<JournalModelCapability> = setOf(
            JournalModelCapability.STRUCTURED_OUTPUT,
            JournalModelCapability.TOOL_CALLING,
            JournalModelCapability.VISION,
        ),
    ): OnlineAiEndpoint = OnlineAiEndpoint(
        profileId = "test",
        provider = "test",
        label = "Test model",
        apiKey = "key",
        baseUrl = "https://example.test/v1",
        model = "model",
        capabilities = capabilities,
        protocol = protocol,
        contextLength = 128_000,
        maxOutput = 8_192,
    )
}
