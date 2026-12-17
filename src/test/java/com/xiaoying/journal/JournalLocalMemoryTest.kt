package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalLocalMemoryTest {
    private val payload = JSONObject()
        .put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "a")
                        .put("local_date", "2026-11-22")
                        .put("created_at_utc", "2026-11-22T01:00:00Z")
                        .put("body", "明天10点提醒我点外卖包子。今天陪家人去医院复查")
                        .put("transcript", "")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray().put("医院")),
                )
                .put(
                    JSONObject()
                        .put("id", "b")
                        .put("local_date", "2026-11-23")
                        .put("created_at_utc", "2026-11-23T01:00:00Z")
                        .put("body", "晚上吃了热汤面")
                        .put("transcript", "")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray().put("生活")),
                ),
        )

    @Test
    fun searchesAndAnswersWithLocalCitations() {
        val search = JournalLocalMemory.search(payload, "医院")
        val answer = JournalLocalMemory.ask(payload, "家人去了哪里？")

        assertEquals(1, search.getJSONArray("items").length())
        assertTrue(answer.getString("answer").contains("[J1]"))
        assertEquals(1, answer.getJSONArray("citations").length())
    }

    @Test
    fun buildsDateSummaryAndTagIndex() {
        val summary = JournalLocalMemory.summary(
            payload,
            "2026-11-22",
            "2026-11-23",
        )
        val entities = JournalLocalMemory.entities(payload)

        assertEquals(2, summary.getJSONArray("citations").length())
        assertEquals(2, entities.getJSONArray("topics").length())
        assertEquals("家人", entities.getJSONArray("people").getJSONObject(0).getString("name"))
        assertTrue(entities.getJSONArray("places").length() > 0)
    }

    @Test
    fun buildsLongTermReviewWithStatsTagsAndPrompts() {
        val review = JournalLocalMemory.review(
            payload,
            "2026-11-22",
            "2026-11-23",
        )

        assertEquals(2, review.getInt("entry_count"))
        assertEquals(2, review.getInt("active_days"))
        assertEquals(2, review.getJSONArray("top_tags").length())
        assertEquals(3, review.getJSONArray("prompts").length())
        assertTrue(review.getString("summary").contains("[J1]"))
        assertEquals("local", review.getString("theme_mode"))
        assertTrue(review.getJSONArray("themes").length() > 0)
        assertTrue(
            review.getJSONArray("themes")
                .getJSONObject(0)
                .getJSONArray("citations")
                .length() > 0,
        )
    }

    @Test
    fun extractsLocalRemindersAndFollowUps() {
        val actions = JournalLocalMemory.actions(
            payload,
            "2026-11-22",
            "2026-11-22",
        )

        assertTrue(actions.getJSONArray("items").length() >= 2)
        assertTrue(
            (0 until actions.getJSONArray("items").length()).any {
                actions.getJSONArray("items")
                    .getJSONObject(it)
                    .getString("kind") == "reminder"
            },
        )
    }

    @Test
    fun buildsOneCitedEntryInsight() {
        val insight = JournalLocalMemory.entryInsight(payload, "a")

        assertEquals("a", insight.getString("entry_id"))
        assertTrue(insight.getString("summary").contains("医院"))
        assertEquals("家人", insight.getJSONArray("people").getJSONObject(0).getString("name"))
        assertTrue(insight.getJSONArray("actions").length() >= 2)
        assertEquals(
            "a",
            insight.getJSONArray("citations").getJSONObject(0).getString("entry_id"),
        )
    }

    @Test
    fun surfacesRelatedPlaceTagAndOnThisDayMemories() {
        val data = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "target")
                        .put("local_date", "2026-12-06")
                        .put("created_at_utc", "2026-12-06T02:00:00Z")
                        .put("body", "沿青岚湖骑行，河边风很安静")
                        .put("place_name", "青岚湖")
                        .put("tags", JSONArray().put("骑行"))
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "same-day")
                        .put("local_date", "2025-12-06")
                        .put("created_at_utc", "2025-12-06T02:00:00Z")
                        .put("body", "冬天在河边走了一圈")
                        .put("place_name", "")
                        .put("tags", JSONArray())
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "same-place")
                        .put("local_date", "2026-11-20")
                        .put("created_at_utc", "2026-11-20T02:00:00Z")
                        .put("body", "下午沿堤顶路回家")
                        .put("place_name", "青岚湖")
                        .put("tags", JSONArray())
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "private")
                        .put("local_date", "2025-12-06")
                        .put("created_at_utc", "2025-12-06T03:00:00Z")
                        .put("body", "不应出现在相关记忆")
                        .put("place_name", "青岚湖")
                        .put("is_private", true)
                        .put("tags", JSONArray().put("骑行"))
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "archived")
                        .put("local_date", "2025-12-06")
                        .put("created_at_utc", "2025-12-06T04:00:00Z")
                        .put("body", "归档内容也不应出现")
                        .put("place_name", "青岚湖")
                        .put("is_archived", true)
                        .put("tags", JSONArray().put("骑行"))
                        .put("attachments", JSONArray()),
                ),
        )

        val related = JournalLocalMemory.related(
            data,
            "target",
            limit = 2,
        )
        val items = related.getJSONArray("items")

        assertTrue(items.length() >= 2)
        assertEquals(
            "same-day",
            items.getJSONObject(0).getString("id"),
        )
        assertTrue(
            items.getJSONObject(0)
                .getString("reason")
                .contains("往年同一天"),
        )
        assertTrue(
            (0 until items.length()).any {
                items.getJSONObject(it).getString("id") == "same-place"
            },
        )
        assertTrue(
            (0 until items.length()).none {
                items.getJSONObject(it).getString("id") in
                    setOf("private", "archived")
            },
        )
    }

    @Test
    fun relatedExcerptsKeepTextAndOmitMarkdownPhotos() {
        val data = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "target")
                        .put("local_date", "2026-12-06")
                        .put("body", "沿青岚湖骑行")
                        .put("place_name", "青岚湖")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "candidate")
                        .put("local_date", "2026-11-20")
                        .put(
                            "body",
                            ":::gallery layout=\"carousel\"\n" +
                                "![河面](attachment:image-1)\n" +
                                ":::\n\n" +
                                "傍晚的河堤很安静。",
                        )
                        .put("place_name", "青岚湖")
                        .put("attachments", JSONArray())
                        .put("tags", JSONArray()),
                ),
        )

        val item = JournalLocalMemory.related(data, "target", limit = 1)
            .getJSONArray("items")
            .getJSONObject(0)
        val excerpt = item.getString("excerpt")

        assertTrue(excerpt.contains("傍晚的河堤很安静"))
        assertTrue(!excerpt.contains("![") && !excerpt.contains("attachment:"))
        assertTrue(!excerpt.contains(":::gallery") && !excerpt.contains(":::"))
    }

    @Test
    fun counselsWithoutAddingAssistantTextToTheNote() {
        val messages = JSONArray()
            .put(JSONObject().put("role", "user").put("content", "我有些担心。"))

        val result = JournalLocalMemory.counsel(messages)

        assertEquals("local", result.getString("mode"))
        assertTrue(result.getString("reply").contains("悬着"))
        assertEquals(false, result.has("draft"))
    }

    @Test
    fun searchIncludesAttachmentTextAndPlaceDetails() {
        val data = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "scan")
                    .put("local_date", "2026-12-02")
                    .put("created_at_utc", "2026-12-02T03:00:00Z")
                    .put("body", "")
                    .put("transcript", "")
                    .put("place_name", "青岚湖")
                    .put(
                        "attachments",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("id", "pdf-1")
                                    .put("file_name", "report.pdf")
                                    .put(
                                        "extracted_text",
                                        "肺部复查 CT 结果正常",
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "audio-1")
                                    .put("file_name", "engine.m4a")
                                    .put("mime_type", "audio/mp4")
                                    .put(
                                        "transcript",
                                        "发动机怠速声音正常",
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "video-1")
                                    .put("file_name", "river.mp4")
                                    .put("mime_type", "video/mp4")
                                    .put(
                                        "transcript",
                                        "青岚湖堤顶道路和河面",
                                    ),
                            ),
                    )
                    .put("tags", JSONArray()),
            ),
        )

        val result = JournalLocalMemory.search(data, "肺部复查")

        assertEquals(
            "scan",
            result.getJSONArray("items")
                .getJSONObject(0)
                .getJSONObject("entry")
                .getString("id"),
        )
        assertTrue(
            JournalLocalMemory.search(data, "青岚湖")
                .getJSONArray("items")
                .length() == 1,
        )
        assertTrue(
            JournalLocalMemory.search(data, "发动机怠速")
                .getJSONArray("items")
                .length() == 1,
        )
        assertTrue(
            JournalLocalMemory.entryInsight(data, "scan")
                .getString("summary")
                .contains("发动机怠速"),
        )
    }
}
