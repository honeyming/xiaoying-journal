package com.xiaoying.journal

object JournalPlaybackRules {
    val speeds = listOf(1.0f, 1.25f, 1.5f)
    private const val RESUME_END_MARGIN_MS = 1_000

    fun seek(positionMs: Int, durationMs: Int): Int {
        if (durationMs <= 0) return positionMs.coerceAtLeast(0)
        return positionMs.coerceIn(0, durationMs)
    }

    fun skip(
        positionMs: Int,
        deltaMs: Int,
        durationMs: Int,
    ): Int = seek(positionMs + deltaMs, durationMs)

    fun normalizeSpeed(speed: Float): Float =
        speeds.firstOrNull {
            kotlin.math.abs(it - speed) < 0.001f
        } ?: 1.0f

    fun nextSpeed(speed: Float): Float {
        val normalized = normalizeSpeed(speed)
        val index = speeds.indexOf(normalized)
        return speeds[(index + 1) % speeds.size]
    }

    fun shouldResume(positionMs: Int, durationMs: Int): Boolean {
        if (positionMs <= 0) return false
        if (durationMs <= 0) return true
        return positionMs < durationMs - RESUME_END_MARGIN_MS
    }

    fun resumePosition(positionMs: Int, durationMs: Int): Int =
        if (shouldResume(positionMs, durationMs)) {
            seek(positionMs, durationMs)
        } else {
            0
        }
}
