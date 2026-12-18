package com.xiaoying.journal

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class YingMemoryRetrievalInput(
    val memory: YingLongTermMemory,
    val lifecycle: String,
    val lexicalScore: Double,
    val matchedTerms: Int,
    val semanticScore: Double = 0.0,
)

data class YingMemoryRetrievalResult(
    val memory: YingLongTermMemory,
    val lifecycle: String,
    val score: Double,
    val lexicalScore: Double,
    val semanticScore: Double,
    val authority: Double,
    val recency: Double,
    val outcome: Double,
    val halfLifeDays: Double,
    val ranks: Map<String, Int>,
)

object YingMemoryRetrievalV3 {
    const val MODE = "rrf_memory_v4"
    const val MIN_SEMANTIC_SCORE = 0.42

    private const val RRF_K = 60.0
    private const val SCORE_SCALE = RRF_K + 1.0

    fun halfLifeDays(memoryType: String): Double = when (memoryType) {
        "profile", "boundary" -> 365.0
        "decision", "fact" -> 180.0
        "preference", "general" -> 120.0
        "workflow", "agent_case" -> 60.0
        "open_loop" -> 21.0
        else -> 90.0
    }

    fun authority(memory: YingLongTermMemory): Double {
        val importance = memory.importance.coerceIn(1, 5) / 5.0
        val evidence = minOf(memory.evidence.size, 4) / 4.0
        val verified = if (
            memory.verifiedAt > 0 ||
            memory.evidence.isNotEmpty()
        ) {
            1.0
        } else {
            0.0
        }
        val outcomes = memory.successCount + memory.failureCount
        val reliability = when {
            outcomes <= 0 -> 0.5
            memory.failureCount == 0 -> 1.0
            else -> memory.successCount.toDouble() / outcomes
        }
        return (
            importance * 0.45 +
                evidence * 0.20 +
                verified * 0.15 +
                reliability * 0.20
            ).coerceIn(0.0, 1.0)
    }

    fun recency(
        memory: YingLongTermMemory,
        nowMillis: Long,
    ): Double {
        val anchor = maxOf(
            memory.lastUsedAt,
            memory.verifiedAt,
            memory.updatedAt,
            memory.createdAt,
        )
        if (anchor <= 0L) return 0.0
        val ageDays = (
            (nowMillis - anchor).coerceAtLeast(0L) /
                MILLIS_PER_DAY
            )
        return 0.5.pow(ageDays / halfLifeDays(memory.memoryType))
    }

    fun outcome(memory: YingLongTermMemory): Double {
        val usage = ln(1.0 + memory.useCount.coerceAtLeast(0)) * 0.20
        val success = memory.successCount.coerceAtLeast(0) * 0.35
        val failure = memory.failureCount.coerceAtLeast(0) * 0.50
        val verified = if (
            memory.outcome == "verified_success" ||
            memory.outcome == "verified_fix"
        ) {
            0.25
        } else {
            0.0
        }
        return usage + success - failure + verified
    }

    fun rank(
        inputs: List<YingMemoryRetrievalInput>,
        nowMillis: Long,
    ): List<YingMemoryRetrievalResult> {
        if (inputs.isEmpty()) return emptyList()
        val lexicalRanks = ranks(
            inputs.filter { it.lexicalScore > 0.0 },
        ) { it.lexicalScore }
        val semanticRanks = ranks(
            inputs.filter { it.semanticScore >= MIN_SEMANTIC_SCORE },
        ) { it.semanticScore }
        val authorityRanks = ranks(inputs) { authority(it.memory) }
        val recencyRanks = ranks(inputs) { recency(it.memory, nowMillis) }
        val outcomeRanks = ranks(inputs) { outcome(it.memory) }
        return inputs.map { input ->
            val memory = input.memory
            val routeRanks = linkedMapOf(
                "lexical" to (lexicalRanks[memory.id] ?: 0),
                "semantic" to (semanticRanks[memory.id] ?: 0),
                "authority" to (authorityRanks[memory.id] ?: inputs.size),
                "recency" to (recencyRanks[memory.id] ?: inputs.size),
                "outcome" to (outcomeRanks[memory.id] ?: inputs.size),
            )
            val rrf = ROUTE_WEIGHTS.entries.sumOf { (route, weight) ->
                val rank = routeRanks[route] ?: 0
                if (rank <= 0) 0.0
                else weight / (RRF_K + rank.toDouble())
            }
            val lifecycleMultiplier = when (input.lifecycle) {
                "active" -> 1.0
                "review_due" -> 0.82
                "expired" -> 0.40
                else -> 0.25
            }
            YingMemoryRetrievalResult(
                memory = memory,
                lifecycle = input.lifecycle,
                score = round4(
                    rrf * SCORE_SCALE * lifecycleMultiplier,
                ),
                lexicalScore = input.lexicalScore,
                semanticScore = input.semanticScore,
                authority = round4(authority(memory)),
                recency = round4(recency(memory, nowMillis)),
                outcome = round4(outcome(memory)),
                halfLifeDays = halfLifeDays(memory.memoryType),
                ranks = routeRanks,
            )
        }.sortedWith(
            compareByDescending<YingMemoryRetrievalResult> { it.score }
                .thenByDescending { it.lexicalScore }
                .thenByDescending { it.semanticScore }
                .thenByDescending { it.authority }
                .thenByDescending { it.memory.updatedAt },
        )
    }

    private fun ranks(
        inputs: List<YingMemoryRetrievalInput>,
        score: (YingMemoryRetrievalInput) -> Double,
    ): Map<String, Int> {
        val ordered = inputs.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<YingMemoryRetrievalInput>> {
                    score(it.value)
                }.thenBy { it.index },
            )
        val result = linkedMapOf<String, Int>()
        var previousScore: Double? = null
        var previousRank = 0
        ordered.forEachIndexed { index, value ->
            val currentScore = score(value.value)
            val rank = if (
                previousScore != null &&
                currentScore == previousScore
            ) {
                previousRank
            } else {
                index + 1
            }
            result[value.value.memory.id] = rank
            previousScore = currentScore
            previousRank = rank
        }
        return result
    }

    private fun round4(value: Double): Double =
        (value * 10_000).roundToInt() / 10_000.0

    private val ROUTE_WEIGHTS = linkedMapOf(
        "semantic" to 1.00,
        "lexical" to 0.90,
        "authority" to 0.28,
        "recency" to 0.22,
        "outcome" to 0.16,
    )

    private const val MILLIS_PER_DAY = 86_400_000.0
}
