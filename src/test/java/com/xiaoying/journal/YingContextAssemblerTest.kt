package com.xiaoying.journal

import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingContextAssemblerTest {
    @Test
    fun resolvesReferencedPostByMonthDayAndTime() {
        val timeline = timelineWith(
            entry(
                id = "target",
                date = "2026-12-05",
                body = "清晨、雨巷，走着去上班，吃个早点，准备开工",
            ).put("created_at_utc", "2026-12-04T23:27:00Z"),
        )
        val assembler = YingContextAssembler { timeline }

        val current = assembler.assemble(
            JSONObject()
                .put("page", "timeline")
                .put(
                    "request",
                    "根据我 12 月 5 号 7:27 的帖子写一篇 200 字的小文",
                ),
        ).getJSONObject("currentPost")

        assertEquals("target", current.getString("id"))
        assertEquals("2026-12-05", current.getString("date"))
        assertTrue(current.getString("body").contains("雨巷"))
    }

    @Test
    fun includesCurrentPostMetadataAndSafeAttachmentContext() {
        val timeline = timelineWith(
            entry(
                id = "target",
                date = "2026-12-06",
                body = "青岚湖半日游",
            )
                .put("transcript", "语音里说到傍晚回家。")
                .put("tags", JSONArray().put("旅行").put("骑行"))
                .put("place_name", "青岚湖")
                .put("place_address", "北京市通州区")
                .put("journal_mood", 12)
                .put(
                    "journal_weather",
                    JSONObject()
                        .put("condition_text", "阴")
                        .put("temperature_min_c", 3)
                        .put("temperature_max_c", 8)
                        .put("location_name", "北京"),
                )
                .put(
                    "attachments",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "a1")
                            .put("file_name", "河岸.png")
                            .put("mime_type", "image/png")
                            .put("extracted_text", "河岸步道")
                            .put("extracted_source", "image-ocr")
                            .put("cached_path", "/private/phone/path.png"),
                    ),
                ),
        )
        val assembler = YingContextAssembler { timeline }

        val current = assembler.assemble(
            JSONObject()
                .put("page", "timeline-post")
                .put("entryId", "target"),
        ).getJSONObject("currentPost")

        assertEquals("语音里说到傍晚回家。", current.getString("transcript"))
        assertEquals("旅行", current.getJSONArray("tags").getString(0))
        assertEquals("青岚湖", current.getJSONObject("place").getString("name"))
        assertEquals(12, current.getInt("mood"))
        assertEquals(
            "阴",
            current.getJSONObject("weather").getString("condition"),
        )
        val attachment = current.getJSONArray("attachments").getJSONObject(0)
        assertEquals("河岸.png", attachment.getString("name"))
        assertEquals("河岸步道", attachment.getString("text"))
        assertFalse(attachment.has("cached_path"))
    }

    @Test
    fun includesCurrentPostSelectionAndCitedSearchHit() {
        val timeline = timelineWith(
            entry(
                id = "e1",
                date = "2026-11-29",
                body = "我去青岚湖骑车",
            ),
        )
        val assembler = YingContextAssembler { timeline }

        val context = assembler.assemble(
            JSONObject()
                .put("page", "editor")
                .put("entryId", "e1")
                .put("selection", "青岚湖")
                .put("blockId", "block-1")
                .put("editorMode", "layout")
                .put("request", "我之前什么时候去过青岚湖")
                .put(
                    "editorSnapshot",
                    JSONObject().put("revision", "r1"),
                ),
        )

        assertEquals("editor", context.getString("page"))
        assertEquals("", context.getString("taskMode"))
        assertFalse(context.has("journalInsight"))
        assertEquals(
            "Asia/Shanghai",
            context.getJSONObject("now").getString("timezone"),
        )
        assertTrue(
            context.getJSONObject("now")
                .getString("localDate")
                .matches(Regex("\\d{4}-\\d{2}-\\d{2}")),
        )
        assertEquals(
            "青岚湖",
            context.getJSONObject("selection").getString("text"),
        )
        assertEquals(
            "block-1",
            context.getJSONObject("selection").getString("blockId"),
        )
        assertEquals("layout", context.getString("editorMode"))
        assertEquals(
            "e1",
            context.getJSONObject("currentPost").getString("id"),
        )
        assertEquals(
            "r1",
            context.getJSONObject("editorSnapshot").getString("revision"),
        )
        assertEquals(1, context.getJSONArray("retrieved").length())
        assertEquals(1, context.getJSONArray("citations").length())
        assertEquals(
            "e1",
            context.getJSONArray("citations")
                .getJSONObject(0)
                .getString("entryId"),
        )
        assertEquals(
            "J1",
            context.getJSONArray("retrieved")
                .getJSONObject(0)
                .getString("citationId"),
        )
    }

    @Test
    fun currentPostScopeSkipsCrossPostRetrieval() {
        val timeline = timelineWith(
            entry(
                id = "e1",
                date = "2026-11-29",
                body = "我去青岚湖骑车",
            ),
        )
        val assembler = YingContextAssembler { timeline }

        val context = assembler.assemble(
            JSONObject()
                .put("page", "editor")
                .put("entryId", "e1")
                .put("postScope", "current-post")
                .put("quickAction", true)
                .put("request", "青岚湖"),
        )

        assertEquals("current-post", context.getString("postScope"))
        assertEquals(true, context.getBoolean("quickAction"))
        assertEquals("e1", context.getJSONObject("currentPost").getString("id"))
        assertEquals(0, context.getJSONArray("retrieved").length())
        assertEquals(0, context.getJSONArray("citations").length())
        assertEquals("none", context.getString("retrievalMode"))
    }

    @Test
    fun returnsEmptyRetrievalWhenTimelineIsEmpty() {
        val assembler = YingContextAssembler { JSONObject() }

        val context = assembler.assemble(
            JSONObject()
                .put("entryId", "missing")
                .put("request", "青岚湖"),
        )

        assertEquals("timeline", context.getString("page"))
        assertTrue(context.isNull("currentPost"))
        assertEquals(0, context.getJSONArray("retrieved").length())
        assertEquals(0, context.getJSONArray("citations").length())
    }

    @Test
    fun boundsCurrentPostAndRetrievedText() {
        val longBody = "青岚湖".repeat(1_000)
        val longHtml = "<p>青岚湖</p>".repeat(500)
        val timeline = timelineWith(
            entry(
                id = "long",
                date = "2026-11-30",
                body = longBody,
                bodyHtml = longHtml,
            ),
        )
        val assembler = YingContextAssembler { timeline }

        val context = assembler.assemble(
            JSONObject()
                .put("entryId", "long")
                .put("request", "青岚湖"),
        )

        val current = context.getJSONObject("currentPost")
        val budgetedBody = current.getString("body")
        assertTrue(budgetedBody.length <= 2_000)
        assertTrue(budgetedBody.contains("【正文开头】"))
        assertTrue(budgetedBody.contains("【正文结尾】"))
        val bodyBudget = current.getJSONObject("bodyBudget")
        assertTrue(bodyBudget.getBoolean("truncated"))
        assertTrue(bodyBudget.getInt("omittedChars") > 0)
        assertEquals(
            3,
            bodyBudget.getJSONArray("segments").length(),
        )
        assertEquals(
            4_000,
            current.getString("bodyHtml").length,
        )
        val htmlBudget = current.getJSONObject("bodyHtmlBudget")
        assertTrue(htmlBudget.getBoolean("truncated"))
        assertEquals("prefix", htmlBudget.getString("strategy"))
        val retrieved = context.getJSONArray("retrieved")
            .getJSONObject(0)
        assertTrue(retrieved.getString("text").length <= 360)
        assertTrue(retrieved.has("budget"))
    }

    @Test
    fun ignoresInvalidEditorSnapshotAndDoesNotMutateTimeline() {
        val timeline = timelineWith(
            entry(id = "e1", date = "2026-11-29", body = "普通随记"),
        )
        val original = timeline.toString()
        val assembler = YingContextAssembler { timeline }

        val context = assembler.assemble(
            JSONObject()
                .put("entryId", "e1")
                .put("editorSnapshot", "not-an-object"),
        )

        assertTrue(context.isNull("editorSnapshot"))
        assertEquals(original, timeline.toString())
        assertFalse(context.has("not-an-object"))
    }

    @Test
    fun replacesOversizedEditorSnapshotWithBoundedMetadata() {
        val assembler = YingContextAssembler { JSONObject() }
        val oversized = JSONObject().put("body", "x".repeat(80_100))

        val context = assembler.assemble(
            JSONObject().put("editorSnapshot", oversized),
        )

        val snapshot = context.getJSONObject("editorSnapshot")
        assertTrue(snapshot.getBoolean("truncated"))
        assertTrue(snapshot.getInt("characters") > 80_000)
        assertFalse(snapshot.has("body"))
    }

    @Test
    fun includesBoundedYiLayoutContext() {
        val assembler = YingContextAssembler { JSONObject() }

        val context = assembler.assemble(
            JSONObject().put(
                "yiLayout",
                JSONObject()
                    .put("status", "applied")
                    .put("toLabel", "Paper"),
            ),
        )

        val layout = context.getJSONObject("yiLayout")
        assertEquals("applied", layout.getString("status"))
        assertEquals("Paper", layout.getString("toLabel"))
    }

    @Test
    fun replacesOversizedYiLayoutWithBoundedMetadata() {
        val assembler = YingContextAssembler { JSONObject() }

        val context = assembler.assemble(
            JSONObject().put(
                "yiLayout",
                JSONObject().put("note", "x".repeat(4_100)),
            ),
        )

        val layout = context.getJSONObject("yiLayout")
        assertTrue(layout.getBoolean("truncated"))
        assertTrue(layout.getInt("characters") > 4_000)
        assertFalse(layout.has("note"))
    }

    @Test
    fun deduplicatesRequestAndSelectionSearchText() {
        val timeline = timelineWith(
            entry(id = "e1", date = "2026-11-29", body = "青岚湖"),
        )
        val assembler = YingContextAssembler { timeline }

        val context = assembler.assemble(
            JSONObject()
                .put("selection", "青岚湖")
                .put("request", "青岚湖"),
        )

        assertEquals(1, context.getJSONArray("retrieved").length())
    }

    @Test
    fun includesBoundedPhoneAttachmentTextWithoutOriginalPaths() {
        val assembler = YingContextAssembler { JSONObject() }

        val context = assembler.assemble(
            JSONObject().put(
                "attachmentContext",
                JSONArray().put(
                    JSONObject()
                        .put("name", "report.pdf")
                        .put("mimeType", "application/pdf")
                        .put("source", "pdf-ocr")
                        .put("text", "检查结果"),
                ),
            ),
        )

        val attachment = context.getJSONArray("attachmentContext")
            .getJSONObject(0)
        assertEquals("report.pdf", attachment.getString("name"))
        assertEquals("检查结果", attachment.getString("text"))
        assertFalse(attachment.has("path"))
    }

    @Test
    fun includesRecentConversationForResumedSession() {
        val assembler = YingContextAssembler(
            timeline = { JSONObject() },
            conversation = { sessionId ->
                if (sessionId == "session-1") {
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "先记一个提醒"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "assistant")
                                .put("content", "提醒已准备"),
                        )
                } else {
                    JSONArray()
                }
            },
        )

        val context = assembler.assemble(
            JSONObject().put("sessionId", "session-1"),
        )

        assertEquals(2, context.getJSONArray("conversation").length())
        assertEquals(
            "先记一个提醒",
            context.getJSONArray("conversation")
                .getJSONObject(0)
                .getString("content"),
        )
    }

    @Test
    fun excludesFalseToolChannelFailuresFromConversationContext() {
        val assembler = YingContextAssembler(
            timeline = { JSONObject() },
            conversation = {
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "帮我排版布局"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "assistant")
                            .put(
                                "content",
                                "工具通道这次没走通，还没提交到编辑器。",
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("role", "assistant")
                            .put(
                                "content",
                                "这轮工具通道没返回路线和地点记录。",
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "这轮工具通道没开。"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "就这样"),
                    )
            },
        )

        val conversation = assembler.assemble(
            JSONObject().put("sessionId", "session-1"),
        ).getJSONArray("conversation")

        assertEquals(2, conversation.length())
        assertEquals("帮我排版布局", conversation.getJSONObject(0).getString("content"))
        assertEquals("就这样", conversation.getJSONObject(1).getString("content"))
    }

    @Test
    fun buildsRetrievalQueryFromRecentUserTurnsAndCarriesRollingSummary() {
        val assembler = YingContextAssembler(
            timeline = { JSONObject() },
            conversation = { sessionId ->
                if (sessionId == "session-1") {
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "第一轮内容"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "assistant")
                                .put("content", "助手旧回复"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "我在整理摩旅路线"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "assistant")
                                .put("content", "路线已整理"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "再看一下住宿安排"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "assistant")
                                .put("content", "住宿在青溪河附近"),
                        )
                } else {
                    JSONArray()
                }
            },
            summary = { sessionId ->
                if (sessionId == "session-1") "较早对话摘要" else ""
            },
        )

        val context = assembler.assemble(
            JSONObject()
                .put("sessionId", "session-1")
                .put("request", "那它呢"),
        )

        val query = context.getString("retrievalQuery")
        assertTrue(query.contains("我在整理摩旅路线"))
        assertTrue(query.contains("再看一下住宿安排"))
        assertTrue(query.contains("那它呢"))
        assertFalse(query.contains("助手旧回复"))
        assertFalse(query.contains("第一轮内容"))
        assertEquals(
            "较早对话摘要",
            context.getString("conversationSummary"),
        )
    }

    @Test
    fun buildsThirtyDayInsightPackWithoutGenericSearch() {
        val now = ZonedDateTime.parse("2026-12-17T12:00:00+08:00")
        val timeline = timelineWith(
            entry("recent", "2026-12-03", "去青岚湖骑行，心情平静")
                .put("tags", JSONArray().put("骑行"))
                .put("place_name", "青岚湖")
                .put("journal_mood", 4),
            entry("old", "2026-10-01", "不在三十天窗口"),
        )
        val assembler = YingContextAssembler(
            clock = { now },
            timeline = { timeline },
        )

        val context = assembler.assemble(
            JSONObject()
                .put("request", "请回顾最近三十天的随记")
                .put("taskMode", "journal-insight"),
        )

        val pack = context.getJSONObject("journalInsight")
        assertEquals("2026-11-18", pack.getString("startDate"))
        assertEquals("2026-12-17", pack.getString("endDate"))
        assertEquals(1, pack.getInt("totalEntries"))
        assertEquals("insight-window", context.getString("retrievalMode"))
        assertEquals(0, context.getJSONArray("retrieved").length())
        assertEquals("journal-insight", context.getString("taskMode"))

        val normal = assembler.assemble(
            JSONObject().put("request", "我们什么时候去过青岚湖"),
        )
        assertFalse(normal.has("journalInsight"))
    }

    private fun timelineWith(vararg entries: JSONObject): JSONObject =
        JSONObject().put("items", JSONArray(entries.toList()))

    private fun entry(
        id: String,
        date: String,
        body: String,
        bodyHtml: String = "",
    ): JSONObject =
        JSONObject()
            .put("id", id)
            .put("local_date", date)
            .put("created_at_utc", "${date}T01:00:00Z")
            .put("body", body)
            .put("body_html", bodyHtml)
            .put("transcript", "")
            .put("attachments", JSONArray())
            .put("tags", JSONArray())
}
