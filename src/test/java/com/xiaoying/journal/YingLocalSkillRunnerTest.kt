package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingLocalSkillRunnerTest {
    @Test
    fun travelRecapUsesRealRoutePlaceAndCitations() {
        val timeline = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "route-1")
                        .put("local_date", "2026-11-26")
                        .put("created_at_utc", "2026-11-26T02:00:00Z")
                        .put("body", "青岚湖湖滨路小摩旅")
                        .put("place_name", "青岚湖")
                        .put(
                            "route",
                            JSONObject()
                                .put("distance_m", 56_000)
                                .put("duration_s", 13_020)
                                .put(
                                    "preview_points",
                                    JSONArray().put(JSONObject())
                                        .put(JSONObject()),
                                ),
                        ),
                )
                .put(
                    JSONObject()
                        .put("id", "route-2")
                        .put("local_date", "2026-11-20")
                        .put("created_at_utc", "2026-11-20T02:00:00Z")
                        .put("body", "另一段路线")
                        .put("place_name", "柳岸")
                        .put(
                            "route",
                            JSONObject()
                                .put("distance_m", 10_000)
                                .put("duration_s", 1_800),
                        ),
                ),
        )
        val answer = YingLocalSkillRunner { timeline }.run(
            setOf("travel-recap"),
            "整理青岚湖摩旅路线",
            JSONObject(),
        )

        requireNotNull(answer)
        assertEquals("travel-recap", answer.skillId)
        assertTrue(answer.message.contains("青岚湖"))
        assertTrue(answer.message.contains("56.0 km"))
        assertTrue(answer.message.contains("[J1]"))
        assertTrue(answer.message.contains("Coverage: 2 of 2"))
        assertEquals(2, answer.citations.length())
        assertEquals(2, answer.coverage?.optInt("total_entry_count"))
        assertEquals(2, answer.coverage?.optInt("eligible_count"))
        assertEquals(2, answer.coverage?.optInt("included_count"))
        assertEquals(0, answer.coverage?.optInt("omitted_count"))
        assertEquals("all", answer.coverage?.optString("selection_strategy"))
        assertTrue(
            (0 until answer.citations.length()).any {
                answer.citations.getJSONObject(it)
                    .getString("entryId") == "route-1"
            },
        )
    }

    @Test
    fun dailyReflectionReturnsTodayCitations() {
        val timeline = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "note-1")
                    .put("local_date", "2026-12-02")
                    .put("created_at_utc", "2026-12-02T02:00:00Z")
                    .put("body", "今天完成了随记测试")
                    .put("transcript", "")
                    .put("attachments", JSONArray())
                    .put("tags", JSONArray()),
            ),
        )
        val answer = YingLocalSkillRunner { timeline }.run(
            setOf("daily-reflection"),
            "总结今天",
            JSONObject().put(
                "now",
                JSONObject().put("localDate", "2026-12-02"),
            ),
        )

        requireNotNull(answer)
        assertTrue(answer.message.contains("今天完成了随记测试"))
        assertEquals(
            "note-1",
            answer.citations.getJSONObject(0).getString("entryId"),
        )
    }

    @Test
    fun weeklyReviewUsesBoundedDatesAndFocus() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-weekly-review").toFile(),
        )
        store.install(
            YingSkillCatalog.bundle("weekly-review").toString(),
        )
        val timeline = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "recent")
                        .put("local_date", "2026-12-02")
                        .put("created_at_utc", "2026-12-02T02:00:00Z")
                        .put("body", "睡眠不错，完成随记验收")
                        .put("transcript", "")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "older")
                        .put("local_date", "2026-11-20")
                        .put("created_at_utc", "2026-11-20T02:00:00Z")
                        .put("body", "很早以前的记录")
                        .put("transcript", "")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray()),
                ),
        )
        val answer = YingLocalSkillRunner(store) { timeline }.run(
            setOf("weekly-review"),
            "Weekly Review for the last 3 days. Focus: 睡眠",
            JSONObject().put(
                "now",
                JSONObject().put("localDate", "2026-12-02"),
            ),
        )

        requireNotNull(answer)
        assertEquals("weekly-review", answer.skillId)
        assertTrue(answer.message.contains("last 3 days"))
        assertTrue(answer.message.contains("2026-11-30 – 2026-12-02"))
        assertTrue(answer.message.contains("睡眠不错"))
        assertFalse(answer.message.contains("很早以前的记录"))
        assertTrue(answer.message.contains("Focus matched 1 of 1 entries"))
        assertEquals(1, answer.citations.length())
        assertEquals(1, answer.coverage?.optInt("included_count"))
        assertEquals(0, answer.coverage?.optInt("omitted_count"))
    }

    @Test
    fun weeklyReviewCoversEachDayBeforeRecentFillAndReportsOmissions() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-weekly-coverage").toFile(),
        )
        store.install(
            YingSkillCatalog.bundle("weekly-review").toString(),
        )
        val items = JSONArray()
        for (day in 1..5) {
            for (item in 1..5) {
                items.put(
                    JSONObject()
                        .put("id", "d${day}-i${item}")
                        .put("local_date", "2026-12-0$day")
                        .put(
                            "created_at_utc",
                            "2026-12-0${day}T0${item}:00:00Z",
                        )
                        .put("body", "day $day item $item")
                        .put("transcript", "")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray()),
                )
            }
        }
        val answer = YingLocalSkillRunner(store) {
            JSONObject().put("items", items)
        }.run(
            setOf("weekly-review"),
            "Weekly Review",
            JSONObject().put(
                "now",
                JSONObject().put("localDate", "2026-12-05"),
            ),
        )

        requireNotNull(answer)
        assertEquals(20, answer.citations.length())
        val ids = (0 until answer.citations.length()).map {
            answer.citations.getJSONObject(it).getString("entryId")
        }.toSet()
        for (day in 1..5) {
            assertTrue("latest entry from day $day", "d$day-i5" in ids)
        }
        assertTrue(answer.message.contains("Coverage: 20 of 25"))
        assertTrue(answer.message.contains("5 extra entries omitted"))
        assertEquals(25, answer.coverage?.optInt("total_entry_count"))
        assertEquals(25, answer.coverage?.optInt("eligible_count"))
        assertEquals(20, answer.coverage?.optInt("included_count"))
        assertEquals(5, answer.coverage?.optInt("omitted_count"))
        assertEquals(
            "daily-coverage-plus-recent",
            answer.coverage?.optString("selection_strategy"),
        )
    }

    @Test
    fun researchNoteCreatesCitedSummaryTodoTagsAndDraft() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-research-note").toFile(),
        )
        store.install(
            YingSkillCatalog.bundle("research-note-studio").toString(),
        )
        val timeline = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "research-related")
                        .put("local_date", "2026-12-08")
                        .put("created_at_utc", "2026-12-08T02:00:00Z")
                        .put("body", "River restoration field notes")
                        .put("transcript", "")
                        .put("tags", JSONArray().put("research"))
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "research-unrelated")
                        .put("local_date", "2026-12-07")
                        .put("created_at_utc", "2026-12-07T02:00:00Z")
                        .put("body", "Vibe coding expense notes")
                        .put("transcript", "")
                        .put("tags", JSONArray().put("coding"))
                        .put("attachments", JSONArray()),
                ),
        )
        val context = JSONObject()
            .put(
                "now",
                JSONObject().put("localDate", "2026-12-09"),
            )
            .put(
                "attachmentContext",
                JSONArray().put(
                    JSONObject()
                        .put("name", "field-notes.txt")
                        .put(
                            "text",
                            "The river restoration project began in spring. " +
                                "Volunteers planted native reeds. " +
                                "The team must review water quality next week. " +
                                "Remember to compare the 2025 survey.",
                        ),
                ),
            )
            .put(
                "retrieved",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("citationId", "J1")
                            .put("entryId", "research-related")
                            .put(
                                "text",
                                "River restoration field notes",
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("citationId", "J2")
                            .put("entryId", "research-unrelated")
                            .put("text", "Vibe coding expense notes"),
                    ),
            )
            .put(
                "citations",
                JSONArray().put(
                    JSONObject()
                        .put("id", "J1")
                        .put("entryId", "research-related")
                        .put("date", "2026-12-08")
                        .put(
                            "excerpt",
                            "River restoration field notes",
                        ),
                ),
            )

        val answer = YingLocalSkillRunner(store) { timeline }.run(
            setOf("research-note-studio"),
            "把这份资料整理成可继续编辑的帖子",
            context,
        )

        requireNotNull(answer)
        assertTrue(answer.message.contains("摘要"))
        assertTrue(answer.message.contains("待办"))
        assertTrue(answer.message.contains("相关帖子"))
        val draft = requireNotNull(answer.draft)
        assertTrue(draft.body.contains("Volunteers planted native reeds"))
        assertTrue(draft.body.contains("- [ ]"))
        assertTrue(draft.body.contains("research-related") || draft.body.contains("12-08"))
        assertFalse(draft.body.contains("research-unrelated"))
        assertFalse(draft.body.contains("Vibe coding"))
        assertTrue(draft.tags.contains("research"))
        assertEquals(1, answer.citations.length())
    }
}
