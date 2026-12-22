package com.xiaoying.journal

data class YingVoiceDailyBudget(
    val dayKey: String,
    val usedMs: Long,
) {
    fun rollover(currentDayKey: String): YingVoiceDailyBudget =
        if (dayKey == currentDayKey) {
            this
        } else {
            YingVoiceDailyBudget(currentDayKey, 0L)
        }

    fun allowsStart(limitMs: Long): Boolean =
        usedMs < limitMs

    fun record(
        dayKey: String,
        elapsedMs: Long,
        limitMs: Long,
    ): YingVoiceDailyBudget {
        val current = rollover(dayKey)
        return current.copy(
            usedMs = (current.usedMs + elapsedMs.coerceAtLeast(0L))
                .coerceAtMost(limitMs.coerceAtLeast(0L)),
        )
    }
}
