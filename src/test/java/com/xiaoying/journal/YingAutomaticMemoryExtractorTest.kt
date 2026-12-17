package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YingAutomaticMemoryExtractorTest {
    @Test
    fun extractsExplicitRememberRequestsAndStablePreferences() {
        val explicit = YingAutomaticMemoryExtractor.fromUserPrompt(
            "请记住，我喜欢简洁的排版。",
        )
        val stable = YingAutomaticMemoryExtractor.fromUserPrompt(
            "以后都用浅色模板",
        )

        assertEquals("preference", explicit?.category)
        assertEquals("我喜欢简洁的排版。", explicit?.text)
        assertEquals("preference", stable?.category)
        assertEquals("以后都用浅色模板", stable?.text)
    }

    @Test
    fun rejectsTransientSensitiveAndQuestionLikeMessages() {
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "今天我喜欢这个颜色",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "请记住我的银行卡密码",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "以后是不是都这样？",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "帮我总结这篇帖子",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "默认模板怎么用",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "以后怎么办",
            ),
        )
    }
}
