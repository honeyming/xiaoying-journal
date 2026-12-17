package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalLocationCandidateTest {
    @Test
    fun choosesBestAccuracyRegardlessOfProviderOrder() {
        val candidates = listOf(
            candidate("network", ageMillis = 6_000L, accuracy = 120f),
            candidate("gps", ageMillis = 16_000L, accuracy = 8f),
            candidate("fused", ageMillis = 2_000L, accuracy = 35f),
        )

        assertEquals(
            1,
            JournalLocationCandidateRules.bestIndex(candidates, NOW),
        )
        assertEquals(
            1,
            JournalLocationCandidateRules.bestIndex(
                candidates.reversed(),
                NOW,
            ),
        )
    }

    @Test
    fun rejectsStaleOrFutureLocations() {
        assertNull(
            JournalLocationCandidateRules.bestIndex(
                listOf(
                    candidate("old", ageMillis = 121_000L, accuracy = 2f),
                    candidate("future", ageMillis = -6_000L, accuracy = 2f),
                ),
                NOW,
            ),
        )
    }

    @Test
    fun usesNewestLocationWhenAccuracyIsUnavailable() {
        assertEquals(
            0,
            JournalLocationCandidateRules.bestIndex(
                listOf(
                    candidate("new", ageMillis = 1_000L, accuracy = 0f),
                    candidate("old", ageMillis = 20_000L, accuracy = 0f),
                ),
                NOW,
            ),
        )
    }

    private fun candidate(
        provider: String,
        ageMillis: Long,
        accuracy: Float,
    ): JournalLocationCandidate =
        JournalLocationCandidate(
            provider = provider,
            timeMillis = NOW - ageMillis,
            accuracyMeters = accuracy,
        )

    private companion object {
        const val NOW = 1_000_000L
    }
}
