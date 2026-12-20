package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingLocalReadToolsTest {
    private val timeline = JSONObject().put(
        "items",
        JSONArray()
            .put(
                JSONObject()
                    .put("id", "e1")
                    .put("local_date", "2026-11-29")
                    .put("body", "青岚湖骑行")
                    .put("transcript", "语音内容")
                    .put("place_name", "青岚湖")
                    .put("route", JSONObject().put("distance_m", 12_000))
                    .put(
                        "attachments",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("id", "a1")
                                    .put("file_name", "report.pdf")
                                    .put("mime_type", "application/pdf")
                                    .put("extracted_text", "医院检查结果"),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "a2")
                                    .put("file_name", "engine.m4a")
                                    .put("mime_type", "audio/mp4")
                                    .put(
                                        "transcript",
                                        "发动机怠速声音正常",
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "a3")
                                    .put("file_name", "river.mp4")
                                    .put("mime_type", "video/mp4")
                                    .put(
                                        "transcript",
                                        "青岚湖堤顶道路",
                                    ),
                            ),
                    ),
            )
            .put(
                JSONObject()
                    .put("id", "e2")
                    .put("local_date", "2026-11-30")
                    .put("body", "今天休息")
                    .put("attachments", JSONArray()),
            ),
    )
    private val tools = YingLocalReadTools(
        timeline = { timeline },
        entry = { id ->
            timeline.getJSONArray("items")
                .let { items ->
                    (0 until items.length())
                        .mapNotNull(items::optJSONObject)
                        .firstOrNull { it.optString("id") == id }
                }
        },
        tasks = { JSONArray().put(JSONObject().put("title", "取快递")) },
        calendarEvents = {
            JSONArray().put(
                JSONObject()
                    .put("id", "event-1")
                    .put("date", "2026-12-08")
                    .put("text", "Dentist"),
            )
        },
    )

    @Test
    fun searchNotesUsesLocalMemory() {
        val result = tools.execute(
            call("search_notes", JSONObject().put("query", "青岚湖")),
            JSONObject(),
        )

        assertTrue(result.getJSONArray("items").length() >= 1)
    }

    @Test
    fun searchesYingConversationHistoryAndReturnsCitations() {
        val searchTools = YingLocalReadTools(
            timeline = { timeline },
            entry = { null },
            tasks = { JSONArray() },
            conversationSearch = { query, limit ->
                assertEquals("上周路线", query)
                assertEquals(4, limit)
                JSONArray().put(
                    JSONObject()
                        .put("sessionId", "s1")
                        .put("runId", "r1")
                        .put("title", "青溪河路线")
                        .put("updatedAt", 100L)
                        .put("request", "上次青溪河怎么走")
                        .put("response", "走北线")
                        .put("snippet", "上次青溪河怎么走 走北线"),
                )
            },
        )

        val result = searchTools.execute(
            call(
                "conversation_search",
                JSONObject()
                    .put("query", "上周路线")
                    .put("limit", 4),
            ),
            JSONObject(),
        )

        assertEquals(1, result.getJSONArray("items").length())
        assertEquals(
            "C1",
            result.getJSONArray("items")
                .getJSONObject(0)
                .getString("citationId"),
        )
        val citation = result.getJSONArray("citations")
            .getJSONObject(0)
        assertEquals("C1", citation.getString("id"))
        assertEquals("conversation", citation.getString("via"))
        assertEquals("s1", citation.getString("sessionId"))
    }

    @Test
    fun readsNoteTranscriptOcrTasksPlacesAndRoutes() {
        assertEquals(
            "青岚湖骑行",
            tools.execute(
                call("read_note", JSONObject().put("entryId", "e1")),
                JSONObject(),
            ).getString("body"),
        )
        val transcript = tools.execute(
            call("read_transcript_or_ocr", JSONObject().put("entryId", "e1")),
            JSONObject(),
        )
        assertEquals("语音内容", transcript.getString("transcript"))
        assertTrue(transcript.getJSONArray("media").length() == 3)
        assertEquals(
            1,
            tools.execute(call("list_tasks", JSONObject()), JSONObject())
                .getJSONArray("items").length(),
        )
        assertEquals(
            "青岚湖",
            tools.execute(call("list_places", JSONObject()), JSONObject())
                .getJSONArray("items").getString(0),
        )
        assertTrue(
            tools.execute(call("list_routes", JSONObject()), JSONObject())
                .getJSONArray("items").length() == 1,
        )
    }

    @Test
    fun calendarAndMediaIndexAreReadOnlyAndFiltered() {
        val calendar = tools.execute(
            call(
                "list_calendar",
                JSONObject()
                    .put("startDate", "2026-11-30")
                    .put("endDate", "2026-11-30"),
            ),
            JSONObject(),
        )
        assertEquals(
            "2026-11-30",
            calendar.getJSONArray("items").getJSONObject(0).getString("date"),
        )
        val media = tools.execute(
            call("read_media_index", JSONObject().put("query", "医院")),
            JSONObject(),
        )
        assertEquals(
            "a1",
            media.getJSONArray("items").getJSONObject(0).getString("attachmentId"),
        )
        assertEquals(
            "a2",
            tools.execute(
                call(
                    "read_media_index",
                    JSONObject().put("query", "发动机"),
                ),
                JSONObject(),
            ).getJSONArray("items")
                .getJSONObject(0)
                .getString("attachmentId"),
        )
        assertFalse(timeline.toString().contains("mutated"))
    }

    @Test
    fun missingNoteIsExplicitlyUnavailable() {
        val result = tools.execute(
            call("read_note", JSONObject().put("entryId", "missing")),
            JSONObject(),
        )

        assertFalse(result.getBoolean("available"))
    }

    @Test
    fun listsStandaloneCalendarEvents() {
        val result = tools.execute(
            call(
                "list_calendar_events",
                JSONObject()
                    .put("startDate", "2026-12-08")
                    .put("endDate", "2026-12-08"),
            ),
            JSONObject(),
        )

        assertEquals("event-1", result.getJSONArray("items")
            .getJSONObject(0).getString("id"))
    }

    @Test
    fun editorSnapshotToolReturnsTheSnapshotInsteadOfItsSelector() {
        val context = JSONObject().put(
            "editorSnapshot",
            JSONObject()
                .put("documentId", "post-1")
                .put(
                    "blocks",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "block-1")
                            .put("type", "paragraph")
                            .put("text", "青岚湖骑行"),
                    ),
                )
                .put(
                    "finishGuidance",
                    JSONObject().put("bodyChars", 5),
                ),
        )
        val result = tools.execute(
            call(
                "get_editor_snapshot",
                JSONObject().put(
                    "snapshot",
                    JSONObject()
                        .put("documentId", "post-1")
                        .put("includeBlocks", true)
                        .put("includeFinishGuidance", true),
                ),
            ),
            context,
        )

        assertTrue(result.getBoolean("available"))
        assertEquals("post-1", result.getString("documentId"))
        assertEquals(1, result.getJSONArray("blocks").length())
        assertEquals(
            "青岚湖骑行",
            result.getJSONArray("blocks")
                .getJSONObject(0).getString("text"),
        )
        assertEquals(
            5,
            result.getJSONObject("finishGuidance").getInt("bodyChars"),
        )

        val mismatch = tools.execute(
            call(
                "get_editor_snapshot",
                JSONObject().put(
                    "snapshot",
                    JSONObject().put("documentId", "post-2"),
                ),
            ),
            context,
        )
        assertFalse(mismatch.getBoolean("available"))
    }

    private fun call(tool: String, args: JSONObject): YingValidatedToolCall =
        YingValidatedToolCall(
            YingToolCall("c1", tool, args),
            YingToolEffect.READ,
        )
}
