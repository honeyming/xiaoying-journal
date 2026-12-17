package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMemoryReviewServiceTest {
    @Test
    fun classifiesEvidenceAsSupportedOutdatedOrUnverifiableWithoutChangingFacts() {
        val now = 2_000_000_000_000L
        val personal = YingPersonalContextStore(
            Files.createTempDirectory("ying-memory-review-evidence").toFile(),
        )
        val supported = personal.remember(
            category = "preference",
            text = "Prefers light paper templates for long journals.",
            sourceRunId = "run-supported",
            nowMillis = now,
        )
        val changed = personal.remember(
            category = "preference",
            text = "Prefers dark paper templates for long journals.",
            sourceRunId = "run-changed",
            nowMillis = now,
        )
        val unverifiable = personal.remember(
            category = "fact",
            text = "Uses a compact journal header.",
            nowMillis = now,
        )
        val expired = personal.remember(
            category = "decision",
            text = "The winter cover is rose.",
            sourceRunId = "run-expired",
            validUntil = now + 1_000L,
            nowMillis = now,
        )
        personal.bindRunEvidence(
            runId = "run-supported",
            sessionId = "session-review",
            request = "以后长日记请记住用浅色纸张模板。",
            response = "已记住偏好浅色纸张模板。",
            events = JSONArray(),
            nowMillis = now,
        )
        personal.bindRunEvidence(
            runId = "run-changed",
            sessionId = "session-review",
            request = "以后请记住我喜欢深色纸张模板。",
            response = "已记住深色纸张模板。",
            events = JSONArray(),
            nowMillis = now,
        )
        personal.bindRunEvidence(
            runId = "run-expired",
            sessionId = "session-review",
            request = "记住冬季封面用玫瑰色。",
            response = "已记住冬季封面用玫瑰色。",
            events = JSONArray(),
            nowMillis = now,
        )
        val runs = mapOf(
            "run-supported" to runEvidence(
                request = "以后长日记请记住用浅色纸张模板。",
                response = "已记住偏好浅色纸张模板。",
            ),
            "run-changed" to runEvidence(
                request = "我后来改成喜欢浅色纸张模板了。",
                response = "已更新为浅色纸张模板。",
            ),
            "run-expired" to runEvidence(
                request = "记住冬季封面用玫瑰色。",
                response = "已记住冬季封面用玫瑰色。",
            ),
        )
        val service = YingMemoryReviewService(
            personal = personal,
            runEvidence = { runId -> runs[runId] ?: JSONObject() },
            journalEntry = { null },
        )

        val report = service.review(limit = 10, nowMillis = now + 2_000L)
        val items = report.getJSONArray("items")
        val byId = (0 until items.length())
            .map { items.getJSONObject(it) }
            .associateBy { it.getString("memoryId") }

        assertEquals(
            "supported",
            byId.getValue(supported.getString("id")).getString("outcome"),
        )
        assertEquals(
            "outdated",
            byId.getValue(changed.getString("id")).getString("outcome"),
        )
        assertEquals(
            "unverifiable",
            byId.getValue(unverifiable.getString("id"))
                .getString("outcome"),
        )
        assertEquals(
            "outdated",
            byId.getValue(expired.getString("id")).getString("outcome"),
        )
        val summary = report.getJSONObject("summary")
        assertEquals(4, summary.getInt("checked"))
        assertEquals(1, summary.getInt("supported"))
        assertEquals(2, summary.getInt("outdated"))
        assertEquals(1, summary.getInt("unverifiable"))

        val persisted = personal.snapshotMemories()
        val persistedById = (0 until persisted.length())
            .map { persisted.getJSONObject(it) }
            .associateBy { it.getString("id") }
        assertEquals(
            "supported",
            persistedById.getValue(supported.getString("id"))
                .getString("reviewOutcome"),
        )
        assertEquals(
            "outdated",
            persistedById.getValue(changed.getString("id"))
                .getString("reviewOutcome"),
        )
        assertEquals(
            "Prefers dark paper templates for long journals.",
            persistedById.getValue(changed.getString("id")).getString("text"),
        )
        assertTrue(
            persistedById.getValue(supported.getString("id"))
                .getLong("lastReviewedAt") > 0L,
        )
    }

    private fun runEvidence(
        request: String,
        response: String,
    ): JSONObject = JSONObject()
        .put("sessionId", "session-review")
        .put("request", request)
        .put("response", response)
        .put("events", JSONArray())
}
