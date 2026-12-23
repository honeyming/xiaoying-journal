package com.xiaoying.journal

enum class JournalVoiceRecorderPhase {
    IDLE,
    RECORDING,
    PAUSED,
    FINISHING,
}

enum class JournalVoiceRecorderAction {
    NONE,
    START_CAPTURE,
    FINISH_AND_SAVE,
    CANCEL,
}

class JournalVoiceRecorderPolicy(
    private val maxDurationMs: Long = 30L * 60L * 1_000L,
) {
    var phase: JournalVoiceRecorderPhase =
        JournalVoiceRecorderPhase.IDLE
        private set

    private var startedAtMs = 0L
    private var pausedAtMs = 0L
    private var pausedTotalMs = 0L
    private var finishedElapsedMs = 0L

    fun start(nowMs: Long): Boolean {
        if (phase != JournalVoiceRecorderPhase.IDLE) return false
        startedAtMs = nowMs
        pausedAtMs = 0L
        pausedTotalMs = 0L
        finishedElapsedMs = 0L
        phase = JournalVoiceRecorderPhase.RECORDING
        return true
    }

    fun pause(nowMs: Long): Boolean {
        if (phase != JournalVoiceRecorderPhase.RECORDING) return false
        pausedAtMs = nowMs.coerceAtLeast(startedAtMs)
        phase = JournalVoiceRecorderPhase.PAUSED
        return true
    }

    fun resume(nowMs: Long): Boolean {
        if (phase != JournalVoiceRecorderPhase.PAUSED) return false
        val pauseEndedAt = nowMs.coerceAtLeast(pausedAtMs)
        pausedTotalMs += pauseEndedAt - pausedAtMs
        pausedAtMs = 0L
        phase = JournalVoiceRecorderPhase.RECORDING
        return true
    }

    fun elapsedMs(nowMs: Long): Long {
        if (phase == JournalVoiceRecorderPhase.IDLE) return 0L
        if (phase == JournalVoiceRecorderPhase.FINISHING) {
            return finishedElapsedMs
        }
        val effectiveNow = if (
            phase == JournalVoiceRecorderPhase.PAUSED
        ) {
            pausedAtMs
        } else {
            nowMs.coerceAtLeast(startedAtMs)
        }
        return (
            effectiveNow - startedAtMs - pausedTotalMs
            ).coerceAtLeast(0L)
    }

    fun shouldAutoFinish(nowMs: Long): Boolean =
        phase == JournalVoiceRecorderPhase.RECORDING &&
            elapsedMs(nowMs) >= maxDurationMs

    fun onAudioFocusLost(nowMs: Long): JournalVoiceRecorderAction =
        finishAndSave(nowMs)

    fun onMicrophoneUnavailable(
        nowMs: Long,
    ): JournalVoiceRecorderAction = finishAndSave(nowMs)

    fun tailCaptureEndMs(
        nowMs: Long,
        lastAudibleAtMs: Long,
    ): Long {
        if (lastAudibleAtMs <= 0L) return nowMs
        val sinceLastSound = nowMs - lastAudibleAtMs
        return if (sinceLastSound in 0L..TAIL_GUARD_MS) {
            nowMs + TAIL_GUARD_MS
        } else {
            nowMs
        }
    }

    fun finish(nowMs: Long): JournalVoiceRecorderAction =
        finishAndSave(nowMs)

    fun cancel(): JournalVoiceRecorderAction {
        if (phase == JournalVoiceRecorderPhase.IDLE) {
            return JournalVoiceRecorderAction.NONE
        }
        reset()
        return JournalVoiceRecorderAction.CANCEL
    }

    fun reset() {
        phase = JournalVoiceRecorderPhase.IDLE
        startedAtMs = 0L
        pausedAtMs = 0L
        pausedTotalMs = 0L
        finishedElapsedMs = 0L
    }

    private fun finishAndSave(
        nowMs: Long,
    ): JournalVoiceRecorderAction {
        if (
            phase != JournalVoiceRecorderPhase.RECORDING &&
            phase != JournalVoiceRecorderPhase.PAUSED
        ) {
            return JournalVoiceRecorderAction.NONE
        }
        finishedElapsedMs = elapsedMs(nowMs)
        pausedAtMs = 0L
        phase = JournalVoiceRecorderPhase.FINISHING
        return JournalVoiceRecorderAction.FINISH_AND_SAVE
    }

    companion object {
        const val TAIL_GUARD_MS = 200L
    }
}
