package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingContextBudgetTest {
    @Test
    fun keepsShortTextIntact() {
        val fitted = YingContextBudget.fit("短文本", 2_000)

        assertEquals("短文本", fitted.getString("text"))
        assertFalse(fitted.getBoolean("truncated"))
        assertEquals("full", fitted.getString("strategy"))
        assertEquals(0, fitted.getInt("omittedChars"))
        assertEquals(1, fitted.getJSONArray("segments").length())
    }

    @Test
    fun preservesHeadMiddleAndTailWithinTheCharacterBudget() {
        val text = "HEAD-" + "a".repeat(990) +
            "MIDDLE-UNIQUE-" + "b".repeat(470) +
            "TAIL-UNIQUE-" + "c".repeat(509)
        val budget = 900
        val fitted = YingContextBudget.fit(text, budget)
        val rendered = fitted.getString("text")

        assertTrue(fitted.getBoolean("truncated"))
        assertEquals("head-middle-tail", fitted.getString("strategy"))
        assertTrue(rendered.startsWith("【正文开头】"))
        assertTrue(rendered.contains("HEAD-"))
        assertTrue(rendered.contains("MIDDLE-UNIQUE-"))
        assertTrue(rendered.contains("【正文结尾】"))
        assertTrue(rendered.endsWith("c".repeat(80)))
        assertTrue(
            fitted.getInt("includedChars") +
                fitted.getInt("omittedChars") == text.length,
        )
        assertTrue(fitted.getInt("omittedChars") > 0)
        assertTrue(rendered.length <= budget)
        assertEquals(3, fitted.getJSONArray("segments").length())
        val metadata = YingContextBudget.metadata(fitted)
        assertFalse(metadata.has("text"))
        assertTrue(metadata.getBoolean("truncated"))
    }

    @Test
    fun prefixBudgetKeepsMarkupIntactAndReportsWhatWasOmitted() {
        val fitted = YingContextBudget.fitPrefix(
            "<p>青岚湖</p>".repeat(20),
            48,
        )

        assertTrue(fitted.getBoolean("truncated"))
        assertEquals("prefix", fitted.getString("strategy"))
        assertEquals(48, fitted.getString("text").length)
        assertEquals(48, fitted.getInt("includedChars"))
        assertTrue(fitted.getInt("omittedChars") > 0)
        assertEquals(
            fitted.getInt("includedChars") +
                fitted.getInt("omittedChars"),
            fitted.getInt("originalChars"),
        )
        assertFalse(YingContextBudget.metadata(fitted).has("text"))
    }
}
