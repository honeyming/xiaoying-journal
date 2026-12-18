package com.xiaoying.journal

import java.io.IOException
import java.util.concurrent.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingProviderRouterTest {
    private val messages = JSONArray().put(
        JSONObject()
            .put("role", "user")
            .put("content", "hello"),
    )

    @Test
    fun returnsDeepSeekContent() {
        val router = YingProviderRouter(
            providerName = "minimax",
            deepSeek = { "deepseek response" },
        )

        val result = router.step(messages)

        assertEquals("minimax", result.provider)
        assertEquals("deepseek response", result.content)
    }

    @Test
    fun reportsDeepSeekFailureWithoutServerFallback() {
        val router = YingProviderRouter(
            deepSeek = { throw IOException("deepseek down") },
        )

        val error = assertThrows(IOException::class.java) {
            router.step(messages)
        }
        assertTrue(error.message.orEmpty().contains("Online AI"))
        assertTrue(error.message.orEmpty().contains("deepseek down"))
    }

    @Test
    fun fallsBackToTheNextProviderWhenThePreferredProviderFails() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt("deepseek") {
                    throw IOException("deepseek down")
                },
                YingProviderAttempt("minimax") {
                    "minimax response"
                },
            ),
        )

        val result = router.step(messages)

        assertEquals("minimax", result.provider)
        assertEquals("minimax response", result.content)
    }

    @Test
    fun continuesAfterBlankProviderContent() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt("deepseek") { " " },
                YingProviderAttempt("minimax") { "fallback" },
            ),
        )

        assertEquals("minimax", router.step(messages).provider)
    }

    @Test
    fun fallsBackWhenAProviderReturnsAnInvalidYingDecision() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt(
                    name = "invalid",
                    request = { _, _ -> YingModelReply("not json") },
                    validate = {
                        throw IllegalArgumentException(
                            "Invalid Ying decision",
                        )
                    },
                ),
                YingProviderAttempt(
                    name = "valid",
                    request = {
                            _,
                            _,
                        ->
                        YingModelReply(
                            """{"kind":"answer","message":"ok"}""",
                        )
                    },
                    validate = {
                        YingProtocol.parseDecision(it.content)
                    },
                ),
            ),
        )

        val result = router.step(messages)

        assertEquals("valid", result.provider)
        assertTrue(
            result.degradations.any {
                it.contains("Invalid Ying decision")
            },
        )
    }

    @Test
    fun fallsBackFromProseToAProviderWithAValidDecision() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt(
                    name = "deepseek",
                    request = { _, _ ->
                        YingModelReply("I can help with that.")
                    },
                    validate = {
                        YingProtocol.parseDecision(it.content)
                    },
                ),
                YingProviderAttempt(
                    name = "minimax",
                    request = { _, _ ->
                        YingModelReply(
                            """{"kind":"answer","message":"ok"}""",
                        )
                    },
                    validate = {
                        YingProtocol.parseDecision(it.content)
                    },
                ),
            ),
        )

        val result = router.step(messages)

        assertEquals("minimax", result.provider)
        assertTrue(
            result.degradations.any {
                it.contains("no JSON decision")
            },
        )
    }

    @Test
    fun returnsMalformedReplyForAgentLoopCorrectionWhenNoProviderIsValid() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt(
                    name = "deepseek",
                    request = { _, _ ->
                        YingModelReply("Plain prose instead of JSON.")
                    },
                    validate = {
                        YingProtocol.parseDecision(it.content)
                    },
                ),
                YingProviderAttempt(
                    name = "minimax",
                    request = { _, _ ->
                        YingModelReply("""{"message":"Missing kind"}""")
                    },
                    validate = {
                        YingProtocol.parseDecision(it.content)
                    },
                ),
            ),
        )

        val result = router.step(messages)

        assertEquals("deepseek", result.provider)
        assertEquals("Plain prose instead of JSON.", result.content)
        assertTrue(
            result.degradations.any {
                it.contains("without kind")
            },
        )
    }

    @Test
    fun skipsProvidersWithoutVisionCapabilityForImageMessages() {
        val imageMessages = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    """{"images":["data:image/png;base64,AA=="]}""",
                ),
        )
        var textOnlyCalled = false
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt(
                    name = "text-only",
                    request = { _, _ ->
                        textOnlyCalled = true
                        YingModelReply("must not run")
                    },
                    capabilities = setOf(
                        JournalModelCapability.STRUCTURED_OUTPUT,
                        JournalModelCapability.TOOL_CALLING,
                    ),
                ),
                YingProviderAttempt(
                    name = "vision",
                    request = { _, _ ->
                        YingModelReply(
                            """{"kind":"answer","message":"seen"}""",
                        )
                    },
                    capabilities = setOf(
                        JournalModelCapability.STRUCTURED_OUTPUT,
                        JournalModelCapability.TOOL_CALLING,
                        JournalModelCapability.VISION,
                    ),
                ),
            ),
        )

        assertEquals("vision", router.step(imageMessages).provider)
        assertTrue(!textOnlyCalled)
    }

    @Test
    fun skipsProvidersWhoseContextIsTooSmall() {
        val largeMessages = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("content", "x".repeat(2_000)),
        )
        var smallCalled = false
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt(
                    name = "small-context",
                    request = { _, _ ->
                        smallCalled = true
                        YingModelReply("must not run")
                    },
                    contextLength = 500,
                ),
                YingProviderAttempt(
                    name = "large-context",
                    request = { _, _ ->
                        YingModelReply(
                            """{"kind":"answer","message":"ok"}""",
                        )
                    },
                    contextLength = 10_000,
                ),
            ),
        )

        assertEquals("large-context", router.step(largeMessages).provider)
        assertTrue(!smallCalled)
    }

    @Test
    fun rejectsBlankDeepSeekContentWithoutLeakingUnexpectedData() {
        val router = YingProviderRouter(
            deepSeek = { throw IOException("secret-token-123 failed") },
        )

        val error = assertThrows(IOException::class.java) {
            router.step(messages)
        }

        assertTrue(error.message.orEmpty().contains("Online AI"))
        assertTrue(!error.message.orEmpty().contains("secret-token-123"))
    }

    @Test
    fun rejectsMissingProviders() {
        val error = assertThrows(IOException::class.java) {
            YingProviderRouter(null).step(messages)
        }

        assertTrue(error.message.orEmpty().contains("not available"))
    }

    @Test
    fun rejectsInvalidMaxTokens() {
        val router = YingProviderRouter(
            deepSeek = { "unused" },
        )

        assertThrows(IllegalArgumentException::class.java) {
            router.step(messages, maxTokens = 127)
        }
    }

    @Test
    fun cancellationDoesNotFallThroughToAnotherProvider() {
        var fallbackCalled = false
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt("deepseek") {
                    throw CancellationException("cancelled")
                },
                YingProviderAttempt("minimax") {
                    fallbackCalled = true
                    "must not run"
                },
            ),
        )

        assertThrows(CancellationException::class.java) {
            router.step(messages)
        }
        assertTrue(!fallbackCalled)
    }
}
