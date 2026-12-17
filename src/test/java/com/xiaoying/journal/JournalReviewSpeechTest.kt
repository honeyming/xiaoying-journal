package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalReviewSpeechTest {
    @Test
    fun removesCitationMarkersAndKeepsShortReview() {
        val script = JournalReviewSpeech.script(
            period = "month",
            entryCount = 2,
            activeDays = 2,
            summary = "2026-11-22 至 2026-11-23 的随记要点：\n" +
                "- [J1] 2026-11-22：今天去医院。\n" +
                "- [J2] 2026-11-23：晚上好好休息。",
            prompt = "这段经历带给你什么？",
        )

        assertTrue(script.startsWith("这是本月的随记回顾。"))
        assertTrue(script.contains("你记录了 2 条随记"))
        assertTrue(script.contains("今天去医院"))
        assertFalse(script.contains("[J1]"))
        assertTrue(script.endsWith("这段经历带给你什么？"))
    }

    @Test
    fun limitsLongReviewsAndIgnoresBlankFacts() {
        val script = JournalReviewSpeech.script(
            period = "quarter",
            entryCount = 8,
            activeDays = 4,
            summary = (1..12).joinToString("\n") { "- [J$it] 第 $it 条记录" },
            prompt = "",
        )

        assertTrue(script.startsWith("这是这一季的随记回顾。"))
        assertTrue(script.contains("第 6 条记录"))
        assertFalse(script.contains("第 7 条记录"))
        assertTrue(script.length <= 1_000)
    }

    @Test
    fun usesEnglishScaffoldingForEnglishReview() {
        val script = JournalReviewSpeech.script(
            period = "month",
            entryCount = 3,
            activeDays = 2,
            summary = "2026-11 journal highlights:\n" +
                "- [J1] A calm week with family.",
            prompt = "What do you want to remember?",
        )

        assertTrue(script.startsWith("This is your monthly journal review."))
        assertTrue(script.contains("A calm week with family"))
        assertFalse(script.contains("这是本月"))
    }
}
