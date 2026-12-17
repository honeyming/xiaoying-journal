package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSearchBenchmarkTest {
    @Test
    fun lexicalSearchStaysFastOnFiveThousandEntries() {
        val payload = timelinePayload(5_000)
        payload
            .getJSONArray("items")
            .getJSONObject(4_321)
            .put("body", "周末骑车去了青岚湖，风很大但河岸很安静")

        val startedAt = System.nanoTime()
        val result = JournalLocalMemory.search(
            payload = payload,
            query = "青岚湖",
            limit = 80,
        )
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L

        val items = result.getJSONArray("items")
        assertTrue(items.length() > 0)
        assertEquals(
            "entry-4321",
            items.getJSONObject(0).getJSONObject("entry").getString("id"),
        )
        assertTrue(
            "Lexical search took ${elapsedMs}ms for 5000 entries",
            elapsedMs < 1_000L,
        )
    }

    @Test
    fun semanticDocumentsDescribeFiveThousandEntriesWithinBudget() {
        val payload = timelinePayload(5_000)
        val startedAt = System.nanoTime()
        val documents = semanticDocuments(payload)
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L

        assertEquals(5_000, documents.size)
        assertTrue(
            "Semantic document extraction took ${elapsedMs}ms",
            elapsedMs < 1_000L,
        )
    }

    private fun timelinePayload(count: Int): JSONObject {
        val items = JSONArray()
        repeat(count) { index ->
            items.put(
                JSONObject()
                    .put("id", "entry-$index")
                    .put(
                        "created_at_utc",
                        "2026-12-14T%02d:%02d:00Z".format(
                            (index / 60) % 24,
                            index % 60,
                        ),
                    )
                    .put("local_date", "2026-12-14")
                    .put("body", "普通的一天，记录第 $index 条生活片段")
                    .put(
                        "tags",
                        JSONArray().put("日常").put("记录"),
                    )
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("file_name", "photo-$index.jpg")
                                .put("mime_type", "image/jpeg"),
                        ),
                    ),
            )
        }
        return JSONObject().put("items", items)
    }
}
