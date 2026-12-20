package com.xiaoying.journal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

class YingContextAssembler(
    private val conversation: (String) -> JSONArray = { JSONArray() },
    private val summary: (String) -> String = { "" },
    private val semantic: JournalSemanticRetriever? = null,
    private val clock: () -> ZonedDateTime = {
        ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
    },
    private val timeline: () -> JSONObject,
) {
    fun assemble(request: JSONObject): JSONObject {
        val rawPayload = timeline()
        val payload = JournalAiAccessPolicy.safePayload(rawPayload)
        val page = request.stringOrBlank("page").ifBlank { "timeline" }
        val now = clock()
        val taskMode = request.stringOrBlank("taskMode")
        val insightMode = taskMode == YingInsightContext.TASK_MODE
        val sessionId = request.stringOrBlank("sessionId")
        val entryId = request.stringOrBlank("entryId")
        val excludedTarget = entryId.isNotBlank() &&
            JournalAiAccessPolicy.items(rawPayload).any { entry ->
                entry.stringOrBlank("id") == entryId &&
                    JournalAiAccessPolicy.isExcluded(entry)
            }
        val selection = if (excludedTarget) "" else request.stringOrBlank("selection")
        val blockId = request.stringOrBlank("blockId")
        val postScope = request.stringOrBlank("postScope")
        val conversationMessages = if (sessionId.isBlank() || excludedTarget) {
            JSONArray()
        } else {
            boundedConversation(conversation(sessionId))
        }
        val previousUserTurns = previousUserTurns(
            conversationMessages,
            limit = 2,
        )
        val current = items(payload).firstOrNull {
            it.stringOrBlank("id") == entryId
        } ?: currentFromPrompt(payload, request.stringOrBlank("request"), now)
        val query = (
            listOf(
                request.stringOrBlank("request"),
                selection,
            ) + previousUserTurns
        ).map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(" ")
            .take(MAX_RETRIEVAL_QUERY_CHARS)
        val conversationSummary = if (sessionId.isBlank() || excludedTarget) {
            ""
        } else {
            summary(sessionId)
                .trim()
                .take(MAX_CONVERSATION_SUMMARY_CHARS)
        }
        val retrieved = JSONArray()
        val citations = JSONArray()
        var retrievalMode = "none"
        if (
            query.isNotBlank() &&
            postScope != "current-post" &&
            !insightMode
        ) {
            val result = JournalLocalMemory.search(
                payload,
                query,
                limit = MAX_RETRIEVED,
                semantic = semantic,
            )
            retrievalMode = result.optString("retrieval_mode", "lexical")
            val hits = result.optJSONArray("items") ?: JSONArray()
            for (index in 0 until minOf(hits.length(), MAX_RETRIEVED)) {
                val hit = hits.optJSONObject(index) ?: continue
                val entry = hit.optJSONObject("entry") ?: continue
                val citationId = "J${index + 1}"
                val excerptFit = YingContextBudget.fitPrefix(
                    hit.optString("excerpt"),
                    MAX_EXCERPT_CHARS,
                )
                val excerpt = excerptFit.getString("text")
                retrieved.put(
                    JSONObject()
                        .put("citationId", citationId)
                        .put("entryId", entry.stringOrBlank("id"))
                        .put("text", excerpt)
                        .put(
                            "budget",
                            YingContextBudget.metadata(excerptFit),
                        ),
                )
                citations.put(
                    JSONObject()
                        .put("id", citationId)
                        .put("entryId", entry.stringOrBlank("id"))
                        .put("date", entry.stringOrBlank("local_date"))
                        .put("excerpt", excerpt),
                )
            }
        }
        val context = JSONObject()
            .put("page", page)
            .put(
                "now",
                JSONObject()
                    .put(
                        "localDate",
                        now.format(DateTimeFormatter.ISO_LOCAL_DATE),
                    )
                    .put(
                        "localDateTime",
                        now.format(
                            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
                        ),
                    )
                    .put("timezone", "Asia/Shanghai"),
            )
            .put(
                "selection",
                JSONObject()
                    .put("text", selection)
                    .put("blockId", blockId),
            )
            .put("editorMode", request.stringOrBlank("editorMode"))
            .put("postScope", postScope)
            .put("quickAction", request.optBoolean("quickAction"))
            .put(
                "currentPost",
                current?.let(::currentPost) ?: JSONObject.NULL,
            )
            .put(
                "editorSnapshot",
                if (excludedTarget) {
                    JSONObject.NULL
                } else {
                    boundedEditorSnapshot(request) ?: JSONObject.NULL
                },
            )
            .put(
                "yiLayout",
                if (excludedTarget) {
                    JSONObject.NULL
                } else {
                    boundedYiLayout(request) ?: JSONObject.NULL
                },
            )
            .put(
                "attachmentContext",
                if (excludedTarget) JSONArray() else boundedAttachmentContext(request),
            )
            .put(
                "conversation",
                conversationMessages,
            )
            .put("conversationSummary", conversationSummary)
            .put("retrievalQuery", if (insightMode) "" else query)
            .put("retrieved", retrieved)
            .put("citations", citations)
            .put("retrievalMode", retrievalMode)
            .put("taskMode", taskMode)
            .put("aiAccess", if (excludedTarget) "excluded" else "allowed")
        if (insightMode) {
            context.put(
                "journalInsight",
                YingInsightContext.build(payload, now),
            )
            context.put("retrievalMode", "insight-window")
        }
        return context
    }

    private fun currentPost(entry: JSONObject): JSONObject {
        val bodyFit = YingContextBudget.fit(
            entry.stringOrBlank("body"),
            MAX_BODY_CHARS,
        )
        val transcriptFit = YingContextBudget.fit(
            entry.stringOrBlank("transcript"),
            MAX_BODY_CHARS,
        )
        val htmlFit = YingContextBudget.fitPrefix(
            entry.stringOrBlank("body_html"),
            MAX_BODY_HTML_CHARS,
        )
        return JSONObject()
            .put("id", entry.stringOrBlank("id"))
            .put("date", entry.stringOrBlank("local_date"))
            .put("createdAt", entry.stringOrBlank("created_at_utc"))
            .put(
                "body",
                bodyFit.getString("text"),
            )
            .put("bodyBudget", YingContextBudget.metadata(bodyFit))
            .put(
                "bodyHtml",
                htmlFit.getString("text"),
            )
            .put("bodyHtmlBudget", YingContextBudget.metadata(htmlFit))
            .put(
                "transcript",
                transcriptFit.getString("text"),
            )
            .put(
                "transcriptBudget",
                YingContextBudget.metadata(transcriptFit),
            )
            .put(
                "tags",
                boundedStrings(entry.optJSONArray("tags")),
            )
            .put(
                "place",
                JSONObject()
                    .put(
                        "name",
                        entry.stringOrBlank("place_name").take(240),
                    )
                    .put(
                        "address",
                        entry.stringOrBlank("place_address").take(500),
                    ),
            )
            .put("mood", entry.optInt("journal_mood", 0))
            .put(
                "weather",
                boundedWeather(entry.optJSONObject("journal_weather"))
                    ?: JSONObject.NULL,
            )
            .put(
                "attachments",
                boundedCurrentPostAttachments(
                    entry.optJSONArray("attachments"),
                ),
            )
    }

    private fun boundedStrings(source: JSONArray?): JSONArray {
        val values = JSONArray()
        if (source == null) return values
        for (index in 0 until minOf(source.length(), MAX_TAGS)) {
            val value = source.optString(index).trim().take(80)
            if (value.isNotBlank()) values.put(value)
        }
        return values
    }

    private fun boundedWeather(source: JSONObject?): JSONObject? {
        if (source == null || source.optString("condition_text").isBlank()) {
            return null
        }
        return JSONObject()
            .put("condition", source.optString("condition_text").take(80))
            .put("minC", source.optInt("temperature_min_c"))
            .put("maxC", source.optInt("temperature_max_c"))
            .put("place", source.optString("location_name").take(240))
    }

    private fun boundedCurrentPostAttachments(source: JSONArray?): JSONArray {
        val values = JSONArray()
        if (source == null) return values
        for (index in 0 until minOf(source.length(), MAX_ATTACHMENTS)) {
            val item = source.optJSONObject(index) ?: continue
            val textFit = YingContextBudget.fit(
                item.optString("extracted_text"),
                MAX_CURRENT_POST_ATTACHMENT_TEXT_CHARS,
            )
            values.put(
                JSONObject()
                    .put("id", item.optString("id").take(160))
                    .put(
                        "name",
                        item.optString("file_name").take(240),
                    )
                    .put(
                        "mimeType",
                        item.optString("mime_type").take(120),
                    )
                    .put("size", item.optLong("size").coerceAtLeast(0L))
                    .put(
                        "textSource",
                        item.optString("extracted_source").take(120),
                    )
                    .put("text", textFit.getString("text"))
                    .put(
                        "textBudget",
                        YingContextBudget.metadata(textFit),
                    ),
            )
        }
        return values
    }

    private fun currentFromPrompt(
        payload: JSONObject,
        prompt: String,
        now: ZonedDateTime,
    ): JSONObject? {
        val match = DATE_TIME_REFERENCE.find(prompt) ?: return null
        val month = match.groupValues[1].toIntOrNull() ?: return null
        val day = match.groupValues[2].toIntOrNull() ?: return null
        val hour = match.groupValues[3].toIntOrNull() ?: return null
        val minute = match.groupValues[4].toIntOrNull() ?: return null
        val referencedDate = runCatching {
            LocalDate.of(now.year, month, day)
        }.getOrNull() ?: return null
        val localDate = if (
            referencedDate.isAfter(now.toLocalDate().plusDays(31))
        ) {
            referencedDate.minusYears(1)
        } else {
            referencedDate
        }
        val dateKey = localDate.toString()
        return items(payload).firstOrNull { entry ->
            if (entry.stringOrBlank("local_date") != dateKey) {
                return@firstOrNull false
            }
            val created = runCatching {
                Instant.parse(entry.stringOrBlank("created_at_utc"))
                    .atZone(now.zone)
            }.getOrNull() ?: return@firstOrNull false
            created.hour == hour && created.minute == minute
        }
    }

    private fun items(payload: JSONObject): List<JSONObject> {
        val source = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun JSONObject.stringOrBlank(name: String): String {
        val value = opt(name) as? String ?: return ""
        return value.trim()
    }

    private fun JSONObject.objectOrNull(name: String): JSONObject? =
        opt(name) as? JSONObject

    private fun boundedEditorSnapshot(request: JSONObject): JSONObject? {
        val snapshot = request.objectOrNull("editorSnapshot") ?: return null
        val serialized = snapshot.toString()
        if (serialized.length <= MAX_EDITOR_SNAPSHOT_CHARS) return snapshot
        return JSONObject()
            .put("truncated", true)
            .put("characters", serialized.length)
    }

    private fun boundedYiLayout(request: JSONObject): JSONObject? {
        val layout = request.objectOrNull("yiLayout") ?: return null
        val serialized = layout.toString()
        if (serialized.length <= MAX_YI_LAYOUT_CHARS) return layout
        return JSONObject()
            .put("truncated", true)
            .put("characters", serialized.length)
    }

    private fun boundedAttachmentContext(request: JSONObject): JSONArray {
        val source = request.optJSONArray("attachmentContext") ?: JSONArray()
        val bounded = JSONArray()
        for (index in 0 until minOf(source.length(), MAX_ATTACHMENTS)) {
            val item = source.optJSONObject(index) ?: continue
            val textFit = YingContextBudget.fit(
                item.optString("text"),
                MAX_ATTACHMENT_TEXT_CHARS,
            )
            bounded.put(
                JSONObject()
                    .put("name", item.optString("name").take(240))
                    .put("mimeType", item.optString("mimeType").take(120))
                    .put("source", item.optString("source").take(120))
                    .put(
                        "text",
                        textFit.getString("text"),
                    )
                    .put(
                        "textBudget",
                        YingContextBudget.metadata(textFit),
                    )
                    .put("error", item.optString("error").take(500)),
            )
        }
        return bounded
    }

    private fun boundedConversation(source: JSONArray): JSONArray {
        val bounded = JSONArray()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            val content = item.optString("content")
            val falseToolFailure = item.optString("role") == "assistant" &&
                FALSE_TOOL_FAILURE_REGEX.containsMatchIn(content)
            if (!falseToolFailure) {
                bounded.put(JSONObject(item.toString()))
            }
        }
        return bounded
    }

    private fun previousUserTurns(
        messages: JSONArray,
        limit: Int,
    ): List<String> {
        val turns = mutableListOf<String>()
        for (index in 0 until messages.length()) {
            val item = messages.optJSONObject(index) ?: continue
            if (item.optString("role") != "user") continue
            val content = item.optString("content")
                .trim()
                .replace(Regex("\\s+"), " ")
                .take(MAX_RETRIEVAL_TURN_CHARS)
            if (content.isNotBlank()) turns += content
        }
        return turns.takeLast(limit.coerceAtLeast(0))
    }

    companion object {
        private const val MAX_RETRIEVED = 6
        private const val MAX_BODY_CHARS = 2_000
        private const val MAX_BODY_HTML_CHARS = 4_000
        private const val MAX_EXCERPT_CHARS = 360
        private const val MAX_EDITOR_SNAPSHOT_CHARS = 80_000
        private const val MAX_YI_LAYOUT_CHARS = 4_000
        private const val MAX_ATTACHMENTS = 8
        private const val MAX_ATTACHMENT_TEXT_CHARS = 12_000
        private const val MAX_CURRENT_POST_ATTACHMENT_TEXT_CHARS = 4_000
        private const val MAX_TAGS = 16
        private const val MAX_CONVERSATION_SUMMARY_CHARS = 6_000
        private const val MAX_RETRIEVAL_TURN_CHARS = 600
        private const val MAX_RETRIEVAL_QUERY_CHARS = 2_400
        private val DATE_TIME_REFERENCE = Regex(
            """(\d{1,2})\s*月\s*(\d{1,2})\s*(?:日|号)?\s*""" +
                """(\d{1,2})[:：](\d{2})""",
        )
        private val FALSE_TOOL_FAILURE_REGEX = Regex(
            """(?:工具通道|工具调用|攻击通道).{0,12}""" +
                """(?:(?:没|未)(?:有)?(?:打开|开启|开|走通|跑通|成功|可用|返回)|""" +
                """不可用|不可访问)|""" +
                """(?:tool channel|tool call).{0,40}""" +
                """(?:not available|unavailable|failed|did not work|""" +
                """did not return)|""" +
                """tool_call decision contains no tools""",
            RegexOption.IGNORE_CASE,
        )
    }
}
