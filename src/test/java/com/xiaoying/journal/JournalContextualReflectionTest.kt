package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalContextualReflectionTest {
    @Test
    fun noteReflectionHasHighlightAndCitation() {
        val result = JournalContextualReflection.build(
            payload(),
            JSONObject()
                .put("mode", "note")
                .put("entryId", "a"),
        )

        assertEquals("note", result.getString("mode"))
        assertEquals(1, result.getInt("entry_count"))
        assertTrue(
            result.getJSONObject("highlight").getString("text")
                .contains("家人"),
        )
        assertEquals(
            "J1",
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("label"),
        )
    }

    @Test
    fun dayWeekAndSelectionUseOnlyTheirScope() {
        val entry = payload()
        val day = JournalContextualReflection.build(
            entry,
            JSONObject().put("mode", "day").put("date", "2026-12-02"),
        )
        assertEquals(2, day.getInt("entry_count"))
        assertEquals("b", day.getJSONArray("citations")
            .getJSONObject(0).getString("entry_id"))

        val week = JournalContextualReflection.build(
            entry,
            JSONObject().put("mode", "week").put("date", "2026-12-03"),
        )
        assertEquals(3, week.getInt("entry_count"))
        assertEquals("2026-11-27", week.getString("start_date"))
        assertEquals("2026-12-03", week.getString("end_date"))

        val selected = JournalContextualReflection.build(
            entry,
            JSONObject()
                .put("mode", "selection")
                .put("entryIds", JSONArray().put("a").put("d")),
        )
        assertEquals(2, selected.getInt("entry_count"))
        assertEquals(2, selected.getJSONArray("citations").length())
    }

    @Test
    fun aiPromptRequiresEvidenceAndReviewOnly() {
        val result = JournalContextualReflection.build(
            payload(),
            JSONObject().put("mode", "day").put("date", "2026-12-02"),
        )
        val prompt = result.getString("ai_prompt")

        assertTrue(prompt.contains("[J1]"))
        assertTrue(prompt.contains("Do not save"))
        assertTrue(prompt.contains("Do not invent"))
        assertTrue(result.getJSONArray("go_deeper").length() >= 2)
    }

    @Test
    fun reportsOmittedAndRestrictedNotesWithoutFeedingThemToAi() {
        val items = JSONArray()
        for (index in 0 until 20) {
            items.put(
                entry(
                    "e$index",
                    "2026-12-02",
                    "第${index + 1}篇正常随记，记录今天的片段。",
                    listOf("日常"),
                ).put(
                    "created_at_utc",
                    "2026-12-02T00:%02d:00Z".format(index),
                ),
            )
        }
        items.put(
            entry(
                "restricted",
                "2026-12-02",
                "AI-OFF-SECRET 不应进入提示词",
                listOf("私密"),
            ).put("ai_excluded", true),
        )

        val result = JournalContextualReflection.build(
            JSONObject().put("items", items),
            JSONObject().put("mode", "day").put("date", "2026-12-02"),
        )

        assertEquals(21, result.getInt("entry_count"))
        assertEquals(20, result.getInt("eligible_count"))
        assertEquals(12, result.getInt("included_count"))
        assertEquals(8, result.getInt("omitted_count"))
        assertEquals(1, result.getInt("restricted_count"))
        assertEquals("even-with-latest", result.getString("selection_strategy"))
        assertTrue(result.getString("ai_prompt").contains("[J12] 2026-12-02"))
        assertTrue(
            result.getJSONArray("citations")
                .getJSONObject(11)
                .getString("entry_id") == "e19",
        )
        assertTrue(!result.toString().contains("AI-OFF-SECRET"))

        val week = JournalContextualReflection.build(
            JSONObject().put("items", items),
            JSONObject().put("mode", "week").put("date", "2026-12-02"),
        )
        val localReview = week.getJSONObject("local_review")
        assertEquals(20, localReview.getInt("note_count"))
        assertEquals(1, localReview.getInt("active_days"))
        assertEquals(7, localReview.getJSONArray("days").length())
        assertEquals(
            20,
            localReview.getJSONArray("days")
                .getJSONObject(6)
                .getInt("count"),
        )
        assertEquals(
            "日常",
            localReview.getJSONArray("top_tags")
                .getJSONObject(0)
                .getString("name"),
        )
        assertEquals(1, localReview.getInt("restricted_count"))

        val blocked = JournalContextualReflection.build(
            JSONObject().put(
                "items",
                JSONArray().put(
                    entry(
                        "only",
                        "2026-12-02",
                        "只给 AI 关闭的便签",
                        emptyList(),
                    ).put("ai_excluded", true),
                ),
            ),
            JSONObject().put("mode", "note").put("entryId", "only"),
        )
        assertTrue(blocked.getBoolean("empty"))
        assertEquals(1, blocked.getInt("restricted_count"))
        assertEquals("AI is off for this note.", blocked.getString("message"))
    }

    private fun payload(): JSONObject = JSONObject().put(
        "items",
        JSONArray()
            .put(
                entry(
                    "a",
                    "2026-11-28",
                    "清晨去看家人，突然很想把这一刻记下来。",
                    listOf("家人"),
                ),
            )
            .put(
                entry(
                    "b",
                    "2026-12-02",
                    "今天继续上班，下午给学生讲课，忙碌但踏实。",
                    listOf("工作"),
                ),
            )
            .put(
                entry(
                    "c",
                    "2026-12-02",
                    "晚上给妈妈打电话，心里安静了一些。",
                    listOf("家人"),
                ),
            )
            .put(
                entry(
                    "d",
                    "2026-11-20",
                    "沿青岚湖骑行，风很大，但整个人松下来了。",
                    listOf("骑行"),
                ),
            ),
    )

    private fun entry(
        id: String,
        date: String,
        body: String,
        tags: List<String>,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("local_date", date)
        .put("created_at_utc", "${date}T08:00:00Z")
        .put("body", body)
        .put("transcript", "")
        .put("place_name", "")
        .put("attachments", JSONArray())
        .put("tags", JSONArray(tags))
}
