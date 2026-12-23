package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPlaybackRulesTest {
    @Test
    fun seekAndSkipStayInsideTheRecording() {
        assertEquals(0, JournalPlaybackRules.seek(-1_000, 30_000))
        assertEquals(30_000, JournalPlaybackRules.seek(45_000, 30_000))
        assertEquals(0, JournalPlaybackRules.skip(5_000, -10_000, 30_000))
        assertEquals(22_000, JournalPlaybackRules.skip(12_000, 10_000, 30_000))
    }

    @Test
    fun speedCyclesThroughTheThreeSupportedValues() {
        assertEquals(1.25f, JournalPlaybackRules.nextSpeed(1.0f))
        assertEquals(1.5f, JournalPlaybackRules.nextSpeed(1.25f))
        assertEquals(1.0f, JournalPlaybackRules.nextSpeed(1.5f))
        assertEquals(1.0f, JournalPlaybackRules.normalizeSpeed(9.0f))
    }

    @Test
    fun completedAudioDoesNotResumeAtTheEnd() {
        assertFalse(JournalPlaybackRules.shouldResume(29_500, 30_000))
        assertTrue(JournalPlaybackRules.shouldResume(12_000, 30_000))
        assertEquals(
            0,
            JournalPlaybackRules.resumePosition(29_500, 30_000),
        )
    }
}
