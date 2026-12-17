package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

data class YingMemoryEvidence(
    val id: String,
    val kind: String,
    val sessionId: String = "",
    val runId: String = "",
    val eventId: Long = 0,
    val entryId: String = "",
    val quote: String = "",
    val quoteDigest: String = "",
    val observedAt: Long = 0,
)

object YingMemoryEvidenceRules {
    const val MAX_QUOTE_CHARS = 600
    const val KIND_USER_REQUEST = "user_request"
    const val KIND_RUN_RESULT = "run_result"
    const val KIND_TOOL_EVENT = "tool_event"
    const val KIND_JOURNAL_ENTRY = "journal_entry"

    fun normalize(text: String): String =
        text.trim().replace(Regex("\\s+"), " ")

    fun quote(text: String, maxChars: Int = MAX_QUOTE_CHARS): String =
        normalize(text).take(maxChars.coerceIn(1, MAX_QUOTE_CHARS))

    fun digest(quote: String): String =
        YingMutationContract.digest(normalize(quote))

    fun fromText(
        kind: String,
        text: String,
        sessionId: String = "",
        runId: String = "",
        eventId: Long = 0,
        entryId: String = "",
        observedAt: Long = System.currentTimeMillis(),
    ): YingMemoryEvidence? {
        val cleanKind = kind.trim().lowercase()
        val cleanQuote = quote(text)
        if (cleanQuote.isBlank()) return null
        val cleanDigest = digest(cleanQuote)
        return YingMemoryEvidence(
            id = "ev-" + YingMutationContract.digest(
                listOf(
                    cleanKind,
                    sessionId.trim(),
                    runId.trim(),
                    eventId.toString(),
                    entryId.trim(),
                    cleanDigest,
                ).joinToString("|"),
            ).take(24),
            kind = cleanKind,
            sessionId = sessionId.trim().take(120),
            runId = runId.trim().take(120),
            eventId = eventId.coerceAtLeast(0),
            entryId = entryId.trim().take(160),
            quote = cleanQuote,
            quoteDigest = cleanDigest,
            observedAt = observedAt.coerceAtLeast(0),
        )
    }
}

class YingMemoryReviewService(
    private val personal: YingPersonalContextStore,
    private val runEvidence: (String) -> JSONObject = { JSONObject() },
    private val journalEntry: (String) -> JSONObject? = { null },
) {
    private data class Assessment(
        val outcome: String,
        val reason: String,
        val supportedEvidence: Int,
        val sourceEvidence: Int,
    )

    fun review(
        limit: Int = 6,
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject {
        val candidates = personal.reviewCandidates(limit, nowMillis)
        val runs = mutableMapOf<String, JSONObject>()
        val items = JSONArray()
        var supported = 0
        var outdated = 0
        var unverifiable = 0
        var conflicts = 0

        candidates.forEach { memory ->
            val assessment = assess(memory, nowMillis, runs)
            if (
                personal.recordEvidenceReview(
                    id = memory.id,
                    outcome = assessment.outcome,
                    note = assessment.reason,
                    nowMillis = nowMillis,
                )
            ) {
                when (assessment.outcome) {
                    OUTCOME_SUPPORTED -> supported += 1
                    OUTCOME_OUTDATED -> outdated += 1
                    OUTCOME_CONFLICT -> conflicts += 1
                    else -> unverifiable += 1
                }
                items.put(
                    JSONObject()
                        .put("memoryId", memory.id)
                        .put("text", memory.text)
                        .put("memoryType", memory.memoryType)
                        .put(
                            "lifecycle",
                            personal.reviewLifecycle(memory, nowMillis),
                        )
                        .put("outcome", assessment.outcome)
                        .put("reason", assessment.reason)
                        .put(
                            "evidenceCount",
                            memory.evidence.size,
                        )
                        .put(
                            "supportedEvidence",
                            assessment.supportedEvidence,
                        )
                        .put(
                            "sourceEvidence",
                            assessment.sourceEvidence,
                        )
                        .put("checkedAt", nowMillis),
                )
            }
        }
        return JSONObject()
            .put("reviewedAt", nowMillis)
            .put(
                "summary",
                JSONObject()
                    .put("checked", items.length())
                    .put("supported", supported)
                    .put("outdated", outdated)
                    .put("unverifiable", unverifiable)
                    .put("conflict", conflicts),
            )
            .put("items", items)
    }

    private fun assess(
        memory: YingLongTermMemory,
        now: Long,
        runs: MutableMap<String, JSONObject>,
    ): Assessment {
        if (memory.validUntil in 1..now) {
            return Assessment(
                OUTCOME_OUTDATED,
                "validity_period_ended",
                supportedEvidence = 0,
                sourceEvidence = memory.evidence.size,
            )
        }
        if (memory.evidence.isEmpty()) {
            return Assessment(
                OUTCOME_UNVERIFIABLE,
                "no_linked_evidence",
                supportedEvidence = 0,
                sourceEvidence = 0,
            )
        }
        var supported = 0
        var stale = 0
        var missing = 0
        var integrityFailed = 0
        memory.evidence.forEach { evidence ->
            val expectedDigest =
                YingMemoryEvidenceRules.digest(evidence.quote)
            if (
                evidence.quote.isBlank() ||
                evidence.quoteDigest != expectedDigest
            ) {
                integrityFailed += 1
                return@forEach
            }
            val source = sourceText(evidence, runs)
            if (source == null) {
                missing += 1
            } else if (
                YingMemoryEvidenceRules.normalize(source).contains(
                    YingMemoryEvidenceRules.normalize(evidence.quote),
                )
            ) {
                supported += 1
            } else {
                stale += 1
            }
        }
        val available = supported + stale
        return when {
            integrityFailed > 0 -> Assessment(
                OUTCOME_UNVERIFIABLE,
                "evidence_integrity_failed",
                supported,
                available,
            )
            stale > 0 -> Assessment(
                OUTCOME_OUTDATED,
                "source_changed_or_removed",
                supported,
                available,
            )
            supported == 0 -> Assessment(
                OUTCOME_UNVERIFIABLE,
                "source_unavailable",
                0,
                0,
            )
            missing > 0 -> Assessment(
                OUTCOME_UNVERIFIABLE,
                "partial_source_unavailable",
                supported,
                available,
            )
            else -> Assessment(
                OUTCOME_SUPPORTED,
                "evidence_matches_source",
                supported,
                available,
            )
        }
    }

    private fun sourceText(
        evidence: YingMemoryEvidence,
        runs: MutableMap<String, JSONObject>,
    ): String? = when (evidence.kind) {
        YingMemoryEvidenceRules.KIND_USER_REQUEST -> {
            val run = runFor(evidence.runId, runs)
            run.optString("request").takeIf(String::isNotBlank)
        }
        YingMemoryEvidenceRules.KIND_RUN_RESULT -> {
            val run = runFor(evidence.runId, runs)
            run.optString("response").takeIf(String::isNotBlank)
        }
        YingMemoryEvidenceRules.KIND_TOOL_EVENT -> {
            val run = runFor(evidence.runId, runs)
            val events = run.optJSONArray("events") ?: JSONArray()
            var found: String? = null
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                if (event.optLong("id") != evidence.eventId) continue
                found = buildString {
                    append(event.optJSONObject("arguments")?.toString().orEmpty())
                    append('\n')
                    append(event.optJSONObject("result")?.toString().orEmpty())
                }
                break
            }
            found
        }
        YingMemoryEvidenceRules.KIND_JOURNAL_ENTRY -> {
            val entry = journalEntry(evidence.entryId) ?: return null
            listOf("title", "body", "body_html", "transcript")
                .mapNotNull { key ->
                    entry.optString(key).takeIf(String::isNotBlank)
                }
                .joinToString("\n")
                .takeIf(String::isNotBlank)
        }
        else -> null
    }

    private fun runFor(
        runId: String,
        runs: MutableMap<String, JSONObject>,
    ): JSONObject {
        if (runId.isBlank()) return JSONObject()
        return runs.getOrPut(runId) {
            runCatching { runEvidence(runId) }.getOrDefault(JSONObject())
        }
    }

    companion object {
        const val OUTCOME_SUPPORTED = "supported"
        const val OUTCOME_OUTDATED = "outdated"
        const val OUTCOME_UNVERIFIABLE = "unverifiable"
        const val OUTCOME_CONFLICT = "conflict"
    }
}
