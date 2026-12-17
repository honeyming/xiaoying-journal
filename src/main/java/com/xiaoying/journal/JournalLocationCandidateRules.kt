package com.xiaoying.journal

data class JournalLocationCandidate(
    val provider: String,
    val timeMillis: Long,
    val accuracyMeters: Float,
)

object JournalLocationCandidateRules {
    fun bestIndex(
        candidates: List<JournalLocationCandidate>,
        nowMillis: Long,
        maxAgeMillis: Long = 2L * 60L * 1000L,
        futureToleranceMillis: Long = 5_000L,
    ): Int? {
        if (candidates.isEmpty()) return null
        val valid = candidates.indices.filter { index ->
            val age = nowMillis - candidates[index].timeMillis
            age in -futureToleranceMillis..maxAgeMillis
        }
        if (valid.isEmpty()) return null
        val accurate = valid.filter {
            candidates[it].accuracyMeters.isFinite() &&
                candidates[it].accuracyMeters > 0f
        }
        val pool = accurate.ifEmpty { valid }
        return pool.minWithOrNull(
            compareBy<Int> {
                if (accurate.isEmpty()) 0f
                else candidates[it].accuracyMeters
            }.thenBy {
                nowMillis - candidates[it].timeMillis
            }.thenBy {
                candidates[it].provider
            },
        )
    }
}
