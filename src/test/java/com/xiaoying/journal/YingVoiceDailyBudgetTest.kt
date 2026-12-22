package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingVoiceDailyBudgetTest {
    @Test
    fun freshDayResetsUsageAndAllowsVoice() {
        val previous = YingVoiceDailyBudget(
            dayKey = "2026-12-21",
            usedMs = 1_800_000L,
        )
        val current = previous.rollover("2026-12-22")

        assertEquals("2026-12-22", current.dayKey)
        assertEquals(0L, current.usedMs)
        assertTrue(current.allowsStart(30L * 60L * 1_000L))
    }

    @Test
    fun exhaustedBudgetFailsClosedUntilNextDay() {
        val budget = YingVoiceDailyBudget(
            dayKey = "2026-12-22",
            usedMs = 1_800_000L,
        )

        assertFalse(budget.allowsStart(1_800_000L))
    }

    @Test
    fun recordingClampsToTheDailyLimit() {
        val budget = YingVoiceDailyBudget(
            dayKey = "2026-12-22",
            usedMs = 1_790_000L,
        ).record(
            dayKey = "2026-12-22",
            elapsedMs = 60_000L,
            limitMs = 1_800_000L,
        )

        assertEquals(1_800_000L, budget.usedMs)
    }
}
