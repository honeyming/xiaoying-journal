package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

class YingLocalReadTools(
    private val timeline: () -> JSONObject,
    private val entry: (String) -> JSONObject?,
    private val tasks: (JSONObject) -> JSONArray,
    private val calendarEvents: () -> JSONArray = { JSONArray() },
    private val semantic: JournalSemanticRetriever? = null,
    private val conversationSearch:
        ((String, Int) -> JSONArray)? = null,
) {
    fun execute(
        validated: YingValidatedToolCall,
        context: JSONObject,
    ): JSONObject {
        require(validated.effect == YingToolEffect.READ) {
            "${validated.call.tool} is not a read tool"
        }
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "search_notes" -> JournalLocalMemory.search(
                timeline(),
                args.optString("query"),
                args.optInt("limit", 8).coerceIn(1, 20),
                semantic = semantic,
            )
            "read_note" -> readNote(args.optString("entryId"))
            "read_media_index" -> readMediaIndex(
                args.optString("query"),
                args.optString("kind"),
            )
            "read_transcript_or_ocr" -> readTranscriptOrOcr(
                args.optString("entryId"),
            )
            "conversation_search" -> searchConversations(
                args.optString("query"),
                args.optInt("limit", 6).coerceIn(1, 20),
            )
            "list_calendar" -> listCalendar(
                args.optString("startDate"),
                args.optString("endDate"),
            )
            "list_calendar_events" -> listCalendarEvents(
                args.optString("startDate"),
                args.optString("endDate"),
            )
            "list_tasks" -> JSONObject().put(
                "items",
                tasks(timeline()),
            )
            "list_places" -> listPlaces()
            "list_routes" -> listRoutes()
            "get_editor_snapshot" -> readEditorSnapshot(
                context,
                args.optJSONObject("snapshot"),
            )
            else -> JSONObject()
                .put("available", false)
                .put("tool", validated.call.tool)
        }
    }

    private fun readEditorSnapshot(
        context: JSONObject,
        selector: JSONObject?,
    ): JSONObject {
        val snapshot = context.optJSONObject("editorSnapshot")
            ?: return JSONObject()
                .put("available", false)
                .put("error", "No current editor snapshot.")
        val requested = selector?.optString("documentId").orEmpty().trim()
        val actual = snapshot.optString("documentId").trim()
        if (
            requested.isNotBlank() &&
            actual.isNotBlank() &&
            requested != actual
        ) {
            return JSONObject()
                .put("available", false)
                .put("error", "The current snapshot belongs to another post.")
                .put("documentId", actual)
        }
        return JSONObject(snapshot.toString()).put("available", true)
    }

    private fun searchConversations(
        query: String,
        limit: Int,
    ): JSONObject {
        val clean = query.trim()
        val items = JSONArray()
        val citations = JSONArray()
        val search = conversationSearch
        if (clean.isNotBlank() && search != null) {
            val source = runCatching {
                search.invoke(clean, limit)
            }.getOrDefault(JSONArray())
            for (index in 0 until source.length()) {
                if (items.length() >= limit) break
                val item = source.optJSONObject(index) ?: continue
                val citationId = "C${items.length() + 1}"
                val copy = JSONObject(item.toString())
                    .put("citationId", citationId)
                items.put(copy)
                citations.put(
                    JSONObject()
                        .put("id", citationId)
                        .put("sessionId", item.optString("sessionId"))
                        .put("runId", item.optString("runId"))
                        .put("title", item.optString("title"))
                        .put("updatedAt", item.optLong("updatedAt"))
                        .put(
                            "excerpt",
                            item.optString("snippet")
                                .ifBlank {
                                    item.optString("request")
                                }
                                .take(500),
                        )
                        .put("via", "conversation"),
                )
            }
        }
        return JSONObject()
            .put("query", clean)
            .put("items", items)
            .put("citations", citations)
    }

    private fun readNote(entryId: String): JSONObject =
        entry(entryId)
            ?.let { JSONObject(it.toString()) }
            ?: JSONObject()
                .put("available", false)
                .put("entryId", entryId)

    private fun readMediaIndex(
        query: String,
        kind: String,
    ): JSONObject {
        val needle = query.trim().lowercase()
        val kindNeedle = kind.trim().lowercase()
        val result = JSONArray()
        entries(timeline()).forEach { current ->
            val attachments = current.optJSONArray("attachments") ?: return@forEach
            for (index in 0 until attachments.length()) {
                val file = attachments.optJSONObject(index) ?: continue
                val mime = file.optString("mime_type")
                if (kindNeedle.isNotBlank() && !mime.lowercase().contains(kindNeedle)) {
                    continue
                }
                val text = listOf(
                    file.optString("file_name"),
                    file.optString("extracted_text"),
                    file.optString("transcript"),
                    file.optString("summary"),
                ).joinToString(" ")
                if (needle.isNotBlank() && !text.lowercase().contains(needle)) {
                    continue
                }
                result.put(
                    JSONObject()
                        .put("entryId", current.optString("id"))
                        .put("attachmentId", file.optString("id"))
                        .put("fileName", file.optString("file_name"))
                        .put("mimeType", mime)
                        .put(
                            "text",
                            listOf(
                                file.optString("extracted_text"),
                                file.optString("transcript"),
                                file.optString("summary"),
                            ).filter(String::isNotBlank)
                                .joinToString("\n")
                                .take(1_000),
                        )
                        .put("date", current.optString("local_date")),
                )
            }
        }
        return JSONObject()
            .put("query", query.trim())
            .put("items", result)
    }

    private fun readTranscriptOrOcr(entryId: String): JSONObject {
        val current = entry(entryId) ?: return JSONObject()
            .put("available", false)
            .put("entryId", entryId)
        val media = JSONArray()
        val attachments = current.optJSONArray("attachments") ?: JSONArray()
        for (index in 0 until attachments.length()) {
            val file = attachments.optJSONObject(index) ?: continue
            val text = listOf(
                file.optString("extracted_text"),
                file.optString("transcript"),
                file.optString("summary"),
            ).filter(String::isNotBlank)
                .joinToString("\n")
                .trim()
            if (text.isBlank()) continue
            media.put(
                JSONObject()
                    .put("attachmentId", file.optString("id"))
                    .put("fileName", file.optString("file_name"))
                    .put(
                        "source",
                        file.optString("extracted_source").ifBlank {
                            if (file.optString("transcript").isNotBlank()) {
                                "media-transcript"
                            } else {
                                ""
                            }
                        },
                    )
                    .put("text", text.take(8_000)),
            )
        }
        return JSONObject()
            .put("entryId", current.optString("id"))
            .put("transcript", current.optString("transcript").take(8_000))
            .put("media", media)
    }

    private fun listCalendar(startDate: String, endDate: String): JSONObject {
        val counts = linkedMapOf<String, Int>()
        entries(timeline()).forEach { current ->
            val date = current.optString("local_date")
            if (date.isBlank()) return@forEach
            if (startDate.isNotBlank() && date < startDate) return@forEach
            if (endDate.isNotBlank() && date > endDate) return@forEach
            counts[date] = (counts[date] ?: 0) + 1
        }
        return JSONObject()
            .put("startDate", startDate)
            .put("endDate", endDate)
            .put(
                "items",
                JSONArray().apply {
                    counts.forEach { (date, count) ->
                        put(JSONObject().put("date", date).put("count", count))
                    }
                },
            )
    }

    private fun listPlaces(): JSONObject {
        val names = linkedSetOf<String>()
        entries(timeline()).forEach { current ->
            val name = current.optString("place_name").trim()
            if (name.isNotBlank()) names += name
        }
        return JSONObject().put(
            "items",
            JSONArray(names.sorted()),
        )
    }

    private fun listCalendarEvents(
        startDate: String,
        endDate: String,
    ): JSONObject {
        val events = calendarEvents()
        val filtered = JSONArray()
        for (index in 0 until events.length()) {
            val event = events.optJSONObject(index) ?: continue
            val date = event.optString("date")
            if (startDate.isNotBlank() && date < startDate) continue
            if (endDate.isNotBlank() && date > endDate) continue
            filtered.put(JSONObject(event.toString()))
        }
        return JSONObject()
            .put("startDate", startDate)
            .put("endDate", endDate)
            .put("items", filtered)
    }

    private fun listRoutes(): JSONObject {
        val routes = JSONArray()
        entries(timeline()).forEach { current ->
            val route = current.optJSONObject("route")
                ?: current.optJSONObject("route_metadata")
                ?: return@forEach
            routes.put(
                JSONObject(route.toString())
                    .put("entryId", current.optString("id"))
                    .put("date", current.optString("local_date")),
            )
        }
        return JSONObject().put("items", routes)
    }

    private fun entries(payload: JSONObject): List<JSONObject> {
        val items = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until items.length()) {
                items.optJSONObject(index)?.let(::add)
            }
        }
    }
}
