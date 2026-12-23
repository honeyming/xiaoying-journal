package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalVoiceRecorderPolicyTest {
    @Test
    fun pauseTimeIsExcludedAndThirtyMinutesFinishesRecording() {
        val policy = JournalVoiceRecorderPolicy(maxDurationMs = 1_800_000)
        assertTrue(policy.start(nowMs = 0))
        assertTrue(policy.pause(nowMs = 10_000))
        assertTrue(policy.resume(nowMs = 25_000))

        assertEquals(25_000, policy.elapsedMs(nowMs = 40_000))
        assertTrue(policy.shouldAutoFinish(nowMs = 1_815_000))
    }

    @Test
    fun interruptionStopsToSavedStateInsteadOfDiscarding() {
        val policy = JournalVoiceRecorderPolicy()
        policy.start(nowMs = 0)

        assertEquals(
            JournalVoiceRecorderAction.FINISH_AND_SAVE,
            policy.onAudioFocusLost(nowMs = 5_000),
        )
        assertEquals(
            JournalVoiceRecorderPhase.FINISHING,
            policy.phase,
        )
    }

    @Test
    fun duplicatePauseAndResumeTransitionsAreIgnored() {
        val policy = JournalVoiceRecorderPolicy()
        policy.start(nowMs = 100)

        assertFalse(policy.resume(nowMs = 200))
        assertTrue(policy.pause(nowMs = 300))
        assertFalse(policy.pause(nowMs = 400))
        assertTrue(policy.resume(nowMs = 500))
        assertEquals(400, policy.elapsedMs(nowMs = 700))
    }

    @Test
    fun keepsCapturingBrieflyOnlyWhenVoiceWasHeardJustBeforeStop() {
        val policy = JournalVoiceRecorderPolicy()

        assertEquals(
            10_200L,
            policy.tailCaptureEndMs(
                nowMs = 10_000L,
                lastAudibleAtMs = 9_850L,
            ),
        )
        assertEquals(
            10_000L,
            policy.tailCaptureEndMs(
                nowMs = 10_000L,
                lastAudibleAtMs = 9_700L,
            ),
        )
        assertEquals(
            10_000L,
            policy.tailCaptureEndMs(
                nowMs = 10_000L,
                lastAudibleAtMs = 0L,
            ),
        )
    }
}
