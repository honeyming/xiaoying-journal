package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingConversationRollupTest {
    @Test
    fun compressesOlderTurnsAndKeepsTheMostRecentOnesWithinBudget() {
        val turns = (0 until 20).map { index ->
            YingConversationRollup.Turn(
                request = "request-$index " + "背景".repeat(150),
                response = "answer-$index " + "细节".repeat(240),
            )
        }

        val summary = YingConversationRollup.summarize(turns)

        assertTrue(summary.contains("answer-19"))
        assertFalse(summary.contains("answer-0 "))
        assertTrue(summary.length <= 6_100)
        assertTrue(summary.contains("用户：request-19"))
    }

    @Test
    fun ignoresTurnsWithoutAnAssistantResponse() {
        val summary = YingConversationRollup.summarize(
            listOf(
                YingConversationRollup.Turn("没有回复", ""),
                YingConversationRollup.Turn("继续旅行计划", "好的，继续。"),
            ),
        )

        assertTrue(summary.contains("继续旅行计划"))
        assertFalse(summary.contains("没有回复"))
    }
}
