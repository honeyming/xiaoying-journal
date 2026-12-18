package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMemoryRetrievalV3Test {
    private val now = 2_000_000_000_000L
    private val day = 86_400_000L

    private fun memory(
        id: String,
        importance: Int = 3,
        memoryType: String = "fact",
        createdAt: Long = now,
        useCount: Int = 0,
        successCount: Int = 0,
        failureCount: Int = 0,
        outcome: String = "",
    ) = YingLongTermMemory(
        id = id,
        category = "fact",
        text = "project atlas notes",
        source = "conversation",
        importance = importance,
        createdAt = createdAt,
        updatedAt = createdAt,
        memoryType = memoryType,
        verifiedAt = createdAt,
        useCount = useCount,
        successCount = successCount,
        failureCount = failureCount,
        outcome = outcome,
    )

    private fun input(
        memory: YingLongTermMemory,
        lifecycle: String = "active",
        lexical: Double = 10.0,
        semantic: Double = 0.0,
    ) = YingMemoryRetrievalInput(
        memory = memory,
        lifecycle = lifecycle,
        lexicalScore = lexical,
        matchedTerms = 2,
        semanticScore = semantic,
    )

    @Test
    fun rrfRanksAuthorityAboveAnEqualLexicalTie() {
        val low = memory("low", importance = 1)
        val high = memory("high", importance = 5)
        val ranked = YingMemoryRetrievalV3.rank(
            listOf(input(low), input(high)),
            now,
        )

        assertEquals("high", ranked.first().memory.id)
        assertEquals(1, ranked.first().ranks["authority"])
        assertEquals(2, ranked.last().ranks["authority"])
        assertEquals(ranked.first().ranks["lexical"], ranked.last().ranks["lexical"])
        assertTrue(ranked.first().score > ranked.last().score)
    }

    @Test
    fun lifecycleMultiplierKeepsCurrentMemoryAheadOfHistory() {
        val ranked = YingMemoryRetrievalV3.rank(
            listOf(
                input(memory("expired"), lifecycle = "expired"),
                input(memory("due"), lifecycle = "review_due"),
                input(memory("active"), lifecycle = "active"),
            ),
            now,
        )

        assertEquals(
            listOf("active", "review_due", "expired"),
            ranked.map { it.lifecycle },
        )
        assertTrue(ranked[0].score > ranked[1].score)
        assertTrue(ranked[1].score > ranked[2].score)
    }

    @Test
    fun recencyUsesDifferentHalfLivesForStableAndVolatileMemories() {
        val old = now - 21L * day
        val profile = memory(
            "profile",
            memoryType = "profile",
            createdAt = old,
        )
        val openLoop = memory(
            "open-loop",
            memoryType = "open_loop",
            createdAt = old,
        )

        assertEquals(365.0, YingMemoryRetrievalV3.halfLifeDays("profile"), 0.001)
        assertEquals(21.0, YingMemoryRetrievalV3.halfLifeDays("open_loop"), 0.001)
        assertTrue(
            YingMemoryRetrievalV3.recency(profile, now) >
                YingMemoryRetrievalV3.recency(openLoop, now),
        )
    }

    @Test
    fun outcomeRouteRewardsSuccessfulUseAndPenalizesFailure() {
        val successful = memory(
            "successful",
            useCount = 4,
            successCount = 3,
            outcome = "verified_success",
        )
        val failed = memory(
            "failed",
            useCount = 4,
            failureCount = 2,
            outcome = "lesson",
        )
        val ranked = YingMemoryRetrievalV3.rank(
            listOf(input(failed), input(successful)),
            now,
        )

        assertEquals("successful", ranked.first().memory.id)
        assertEquals(1, ranked.first().ranks["outcome"])
        assertTrue(
            YingMemoryRetrievalV3.outcome(successful) >
                YingMemoryRetrievalV3.outcome(failed),
        )
    }

    @Test
    fun semanticAndLexicalRoutesRewardConsensusWithoutKeywordGate() {
        val semanticOnly = memory("semantic")
        val lexicalOnly = memory("lexical")
        val hybrid = memory("hybrid")
        val ranked = YingMemoryRetrievalV3.rank(
            listOf(
                input(semanticOnly, lexical = 0.0, semantic = 0.86),
                input(lexicalOnly, lexical = 12.0, semantic = 0.0),
                input(hybrid, lexical = 8.0, semantic = 0.82),
            ),
            now,
        )

        assertEquals("hybrid", ranked.first().memory.id)
        assertTrue(
            ranked.first().score >
                ranked.firstOrNull { it.memory.id == "semantic" }!!.score,
        )
        assertTrue(
            ranked.firstOrNull { it.memory.id == "semantic" }!!.score > 0.0,
        )
        assertEquals(
            0,
            ranked.first { it.memory.id == "semantic" }.ranks["lexical"],
        )
        assertEquals(
            1,
            ranked.first { it.memory.id == "semantic" }
                .ranks["semantic"],
        )
    }
}
