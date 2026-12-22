package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingQwenBackupTtsClientTest {
    @Test
    fun payloadTargetsQwen3FlashWithStableChineseVoice() {
        val payload = JSONObject(
            YingQwenBackupTtsClient.payload(
                "今天有点累，但晚风很好。",
            ),
        )
        val input = payload.getJSONObject("input")

        assertEquals("qwen3-tts-flash", payload.getString("model"))
        assertEquals("Cherry", input.getString("voice"))
        assertEquals("Chinese", input.getString("language_type"))
        assertEquals("今天有点累，但晚风很好。", input.getString("text"))
        assertTrue(
            YingQwenBackupTtsClient.DEFAULT_ENDPOINT.startsWith(
                "https://dashscope.aliyuncs.com/",
            ),
        )
    }

    @Test
    fun payloadUsesAutoForNonChineseTextAndCapsAt600Chars() {
        val payload = JSONObject(
            YingQwenBackupTtsClient.payload("a".repeat(700)),
        )
        val input = payload.getJSONObject("input")

        assertEquals("Auto", input.getString("language_type"))
        assertEquals(600, input.getString("text").length)
    }
}
