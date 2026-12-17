package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiNanoProviderTest {
    @Test
    fun writingRequestsUseFocusedCurrentPostPrompt() {
        val messages = JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "FULL AGENT PROTOCOL"),
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put(
                        "content",
                        JSONObject()
                            .put("prompt", "根据这篇帖子写一篇 200 字的小文")
                            .put(
                                "context",
                                JSONObject().put(
                                    "currentPost",
                                    JSONObject()
                                        .put("date", "2026-12-05")
                                        .put(
                                            "body",
                                            "清晨、雨巷，走着去上班，吃个早点。" +
                                                "\n\n![photo.jpg](attachment:local-1)",
                                        ),
                                ),
                            )
                            .toString(),
                    ),
            )

        val method = GeminiNanoProvider::class.java.getDeclaredMethod(
            "focusedWritingPrompt",
            JSONArray::class.java,
        ).apply { isAccessible = true }
        val prompt = method.invoke(GeminiNanoProvider(), messages) as String

        assertTrue(prompt.contains("清晨、雨巷"))
        assertTrue(prompt.contains("CURRENT_POST_DATE: 2026-12-05"))
        assertTrue(prompt.contains("actual finished text"))
        assertTrue(!prompt.contains("attachment:local-1"))
        assertTrue(!prompt.contains("FULL AGENT PROTOCOL"))
    }

    @Test
    fun compactPromptKeepsDecisionProtocolWithLongJournalContext() {
        val messages = JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put(
                        "content",
                        "SYSTEM_HEAD " + "policy ".repeat(2_000) +
                            "SYSTEM_TAIL_PROTOCOL Return JSON only using " +
                            "kind=plan|tool_call|answer|clarify|final|error.",
                    ),
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "journal-context ".repeat(2_000)),
            )

        val method = GeminiNanoProvider::class.java.getDeclaredMethod(
            "compactPrompt",
            JSONArray::class.java,
        ).apply { isAccessible = true }
        val prompt = method.invoke(GeminiNanoProvider(), messages) as String

        assertTrue(prompt.contains("SYSTEM_HEAD"))
        assertTrue(prompt.contains("SYSTEM_TAIL_PROTOCOL"))
        assertTrue(prompt.contains("kind=plan|tool_call|answer|clarify|final|error"))
        assertTrue(prompt.contains("Return exactly one JSON object"))
    }
}
