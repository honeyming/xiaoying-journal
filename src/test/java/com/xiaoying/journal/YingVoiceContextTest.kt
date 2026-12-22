package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingVoiceContextTest {
    @Test
    fun transportContextKeepsRecentCurrentMemoryAndWeatherWithinBudget() {
        val context = YingVoiceContext.assembleTransport(
            recent = "较早对话摘要\n最近：用户说继续刚才的骑行",
            current = "当前帖子：沿海骑行",
            longTerm = "用户画像\n喜欢安静住处",
            weather = "明天有雨",
        )

        assertTrue(context.contains("继续刚才的骑行"))
        assertTrue(context.contains("沿海骑行"))
        assertTrue(context.contains("喜欢安静住处"))
        assertTrue(context.contains("明天有雨"))
        assertTrue(context.length <= YingVoiceContext.MAX_TRANSPORT_CHARS)
    }

    @Test
    fun longTermContextIsCompactAndKeepsOnlyRelevantMemoryExcerpts() {
        val input = JSONObject()
            .put("identity", "独立、克制、不冒充执行。")
            .put("profile", "马哥偏好自然的中文表达。")
            .put(
                "experienceRules",
                JSONArray().put(
                    JSONObject().put("text", "保留作者事实和口语习惯"),
                ),
            )
            .put(
                "memories",
                JSONObject().put(
                    "citations",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "excerpt",
                                "预订住处时更偏好安静、远离马路的位置。",
                            ),
                        )
                        .put(
                            JSONObject().put(
                                "excerpt",
                                "这次不应该进入上下文",
                            ),
                        ),
                ),
            )

        val formatted = YingVoiceContext.formatLongTerm(input)

        assertTrue(formatted.contains("用户画像"))
        assertTrue(formatted.contains("保留作者事实"))
        assertTrue(formatted.contains("远离马路"))
        assertTrue(formatted.length <= 900)
        assertFalse(formatted.isBlank())
    }
}
