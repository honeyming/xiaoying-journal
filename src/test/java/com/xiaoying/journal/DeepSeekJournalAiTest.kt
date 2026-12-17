package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekJournalAiTest {
    @Test
    fun fallbackRequestContainsOnlyLocalImageContext() {
        val request = DeepSeekJournalAi.buildRequest(
            fileName = "receipt.jpg",
            task = "explain",
            prompt = "这张图能报销吗？",
            labels = listOf("Receipt", "Paper", "Document"),
            recognizedText = "门诊收费 128.00 元",
        )

        assertEquals("deepseek-chat", request.getString("model"))
        assertFalse(request.getBoolean("stream"))
        val user = request.getJSONArray("messages")
            .getJSONObject(1)
            .getString("content")
        assertTrue(user.contains("Receipt, Paper, Document"))
        assertTrue(user.contains("门诊收费 128.00 元"))
        assertTrue(user.contains("这张图能报销吗？"))
        assertFalse(user.contains("image_data_url"))
        assertFalse(user.contains("base64"))
    }

    @Test
    fun extractsDeepSeekChatContent() {
        val response = JSONObject()
            .put(
                "choices",
                JSONArray().put(
                    JSONObject().put(
                        "message",
                        JSONObject()
                            .put("role", "assistant")
                            .put(
                                "content",
                                "这看起来是一张门诊收费凭证。",
                            ),
                    ),
                ),
            )
            .toString()

        assertEquals(
            "这看起来是一张门诊收费凭证。",
            DeepSeekJournalAi.extractText(response),
        )
    }

    @Test
    fun buildsTheRequestWithTheSelectedProfileModel() {
        val request = DeepSeekJournalAi.buildRequest(
            model = "qwen-plus",
            fileName = "note.jpg",
            task = "explain",
            prompt = "What is here?",
            labels = emptyList(),
            recognizedText = "",
        )

        assertEquals("qwen-plus", request.getString("model"))
    }

    @Test
    fun parsesDirectJournalInsightJson() {
        val entry = JSONObject()
            .put("id", "local-note")
            .put("local_date", "2026-11-28")
        val insight = DeepSeekJournalAi.parseInsight(
            """
                ```json
                {"title":"休息与项目","summary":"示例用户下午休息并继续做小樱随记。",
                "people":["示例用户"],"places":[],"events":[],"topics":["小樱随记"]}
                ```
            """.trimIndent(),
            entry,
        )

        assertEquals("cloud", insight.getString("mode"))
        assertEquals("local-note", insight.getString("entry_id"))
        assertEquals("休息与项目", insight.getString("title"))
        assertEquals(
            "示例用户",
            insight.getJSONArray("people").getJSONObject(0).getString("name"),
        )
        assertTrue(insight.getBoolean("cloud_available"))
    }
}
