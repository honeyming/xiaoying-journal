package com.xiaoying.journal

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

class JournalMcpServer(
    private val timelineProvider: () -> JSONObject,
    private val calendarProvider: () -> JSONArray,
    private val tasksProvider: () -> JSONArray,
    private val version: String,
    private val draftStore: JournalAgentDraftStore? = null,
    private val conversationStore: JournalAiConversationStore? = null,
    private val semantic: JournalSemanticRetriever? = null,
    private val agentTasks: YingTelegramDelegationStore? = null,
    private val agentArtifactWriter:
        ((String, String, ByteArray) -> String)? = null,
    private val agentWorkerHeartbeat:
        ((String, String, String, JSONObject) -> JSONObject)? = null,
    private val agentWorkerTaskPoll:
        ((String, String) -> Unit)? = null,
) {
    fun handle(
        request: JSONObject,
        allowedTools: Set<String> = READ_TOOL_NAMES,
        clientId: String = "",
        clientName: String = "",
    ): JSONObject? {
        if (request.optString("jsonrpc") != "2.0") {
            return error(request.opt("id"), -32600, "Invalid Request")
        }
        val method = request.optString("method").trim()
        val id = request.opt("id")
        if (id == null && method.startsWith("notifications/")) return null
        return when (method) {
            "initialize" -> result(
                id,
                JSONObject()
                    .put("protocolVersion", protocolVersion(request))
                    .put(
                        "capabilities",
                        JSONObject().put(
                            "tools",
                            JSONObject().put("listChanged", false),
                        ),
                    )
                    .put(
                        "serverInfo",
                        JSONObject()
                            .put("name", "xiaoying-journal")
                            .put("version", version),
                    )
                    .put(
                        "instructions",
                        if (
                            allowedTools.any {
                                it in JournalMcpAccessStore.DRAFT_TOOL_NAMES
                            } &&
                            allowedTools.any {
                                it in JournalMcpAccessStore.ARCHIVE_TOOL_NAMES
                            }
                        ) {
                            "Phone-backed access to the user's Xiaoying " +
                                "Journal. You may create draft-only changes " +
                                "and save external AI conversations to a " +
                                "separate archive for phone review. You cannot " +
                                "publish, modify or delete timeline notes. " +
                                "For edits, use read_note's revision and " +
                                "contentHash, send an idempotencyKey, and " +
                                "reuse the same request when retrying."
                        } else if (
                            allowedTools.any {
                                it in JournalMcpAccessStore.AGENT_TASK_TOOL_NAMES
                            }
                        ) {
                            "Phone-backed access to the user's Xiaoying " +
                                "Journal and Agent task inbox. Claim only " +
                                "tasks assigned to your agent, complete them " +
                                "with evidence, and never change timeline " +
                                "notes directly."
                        } else if (
                            allowedTools.any {
                                it in JournalMcpAccessStore.DRAFT_TOOL_NAMES
                            }
                        ) {
                            "Phone-backed access to the user's Xiaoying " +
                                "Journal. You may create draft-only changes " +
                                "for phone review, but cannot publish or " +
                                "modify timeline notes. Search before " +
                                "reading, preserve citations, never claim a " +
                                "draft has been applied, and reuse the same " +
                                "idempotencyKey when retrying."
                        } else if (
                            allowedTools.any {
                                it in JournalMcpAccessStore.ARCHIVE_TOOL_NAMES
                            }
                        ) {
                            "Phone-backed access to the user's Xiaoying " +
                                "Journal. You may save external AI " +
                                "conversations to a separate archive, but " +
                                "cannot modify timeline notes."
                        } else {
                            "Read-only access to the user's Xiaoying " +
                                "Journal. Search before reading full notes, " +
                                "preserve citations, and never claim to have " +
                                "changed journal content."
                        },
                    ),
            )
            "ping" -> result(id, JSONObject())
            "tools/list" -> result(
                id,
                JSONObject().put(
                    "tools",
                    toolDefinitions(allowedTools),
                ),
            )
            "tools/call" -> result(
                id,
                callTool(
                    request.optJSONObject("params")
                        ?.optString("name")
                        .orEmpty(),
                    request.optJSONObject("params")
                        ?.optJSONObject("arguments")
                        ?: JSONObject(),
                    allowedTools,
                    clientId,
                    clientName,
                ),
            )
            else -> error(id, -32601, "Method not found")
        }
    }

    private fun protocolVersion(request: JSONObject): String {
        val requested = request.optJSONObject("params")
            ?.optString("protocolVersion")
            .orEmpty()
        return requested.ifBlank { DEFAULT_PROTOCOL_VERSION }
    }

    private fun toolDefinitions(
        allowedTools: Set<String>,
    ): JSONArray = JSONArray().apply {
        if ("xiaoying_list_notes" in allowedTools) {
            put(
                tool(
                    "xiaoying_list_notes",
                    "List journal notes, optionally for one local date.",
                    JSONObject()
                        .put("date", STRING_PROPERTY)
                        .put("limit", INTEGER_PROPERTY),
                ),
            )
        }
        if ("xiaoying_search_notes" in allowedTools) {
            put(
                tool(
                    "xiaoying_search_notes",
                    "Search journal text, OCR, voice transcripts, tags and places.",
                    JSONObject()
                        .put("query", STRING_PROPERTY)
                        .put("limit", INTEGER_PROPERTY),
                    required = listOf("query"),
                ),
            )
        }
        if ("xiaoying_read_note" in allowedTools) {
            put(
                tool(
                    "xiaoying_read_note",
                    "Read one journal note with bounded text and attachment metadata.",
                    JSONObject()
                        .put("entryId", STRING_PROPERTY)
                        .put("maxChars", INTEGER_PROPERTY),
                    required = listOf("entryId"),
                ),
            )
        }
        if ("xiaoying_get_day_context" in allowedTools) {
            put(
                tool(
                    "xiaoying_get_day_context",
                    "Read notes, calendar events and tasks for a journal date.",
                    JSONObject().put("date", STRING_PROPERTY),
                ),
            )
        }
        if ("xiaoying_list_calendar" in allowedTools) {
            put(
                tool(
                    "xiaoying_list_calendar",
                    "List dated calendar notes in an inclusive date range.",
                    JSONObject()
                        .put("startDate", STRING_PROPERTY)
                        .put("endDate", STRING_PROPERTY),
                ),
            )
        }
        if ("xiaoying_list_tasks" in allowedTools) {
            put(
                tool(
                    "xiaoying_list_tasks",
                    "List journal and standalone tasks.",
                    JSONObject().put(
                        "status",
                        JSONObject()
                            .put("type", "string")
                            .put(
                                "enum",
                                JSONArray(listOf("all", "open", "done")),
                            ),
                    ),
                ),
            )
        }
        if ("xiaoying_search_media" in allowedTools) {
            put(
                tool(
                    "xiaoying_search_media",
                    "Search attachment metadata without exposing phone file paths.",
                    JSONObject()
                        .put("query", STRING_PROPERTY)
                        .put("kind", STRING_PROPERTY),
                ),
            )
        }
        if ("xiaoying_get_entry_place_route" in allowedTools) {
            put(
                tool(
                    "xiaoying_get_entry_place_route",
                    "Read the place and route summary attached to one note.",
                    JSONObject().put("entryId", STRING_PROPERTY),
                    required = listOf("entryId"),
                ),
            )
        }
        if (draftStore != null) {
            if ("xiaoying_create_note_draft" in allowedTools) {
                put(
                    tool(
                        "xiaoying_create_note_draft",
                        "Create an unapplied new-note draft for phone " +
                            "review. Retry with the same idempotencyKey " +
                            "and payload to recover the same draft.",
                        JSONObject()
                            .put("idempotencyKey", STRING_PROPERTY)
                            .put("title", STRING_PROPERTY)
                            .put("contentMarkdown", STRING_PROPERTY)
                            .put(
                                "tags",
                                JSONObject()
                                    .put("type", "array")
                                    .put("items", STRING_PROPERTY),
                            )
                            .put("localDate", STRING_PROPERTY),
                        required = listOf(
                            "idempotencyKey",
                            "title",
                            "contentMarkdown",
                        ),
                    ),
                )
            }
            if ("xiaoying_create_edit_draft" in allowedTools) {
                put(
                    tool(
                        "xiaoying_create_edit_draft",
                        "Create an unapplied edit draft based on the " +
                            "exact revision returned by read_note. " +
                            "Never applies the change; the phone must " +
                            "review it. Retry with the same " +
                            "idempotencyKey and payload to recover the " +
                            "same draft.",
                        JSONObject()
                            .put("idempotencyKey", STRING_PROPERTY)
                            .put("entryId", STRING_PROPERTY)
                            .put("expectedRevision", STRING_PROPERTY)
                            .put("expectedContentHash", STRING_PROPERTY)
                            .put("title", STRING_PROPERTY)
                            .put("contentMarkdown", STRING_PROPERTY)
                            .put(
                                "tags",
                                JSONObject()
                                    .put("type", "array")
                                    .put("items", STRING_PROPERTY),
                            )
                            .put("summary", STRING_PROPERTY),
                        required = listOf(
                            "idempotencyKey",
                            "entryId",
                            "expectedRevision",
                            "expectedContentHash",
                            "contentMarkdown",
                        ),
                    ),
                )
            }
            if ("xiaoying_list_agent_drafts" in allowedTools) {
                put(
                    tool(
                        "xiaoying_list_agent_drafts",
                        "List drafts created by this MCP client.",
                        JSONObject().put("limit", INTEGER_PROPERTY),
                    ),
                )
            }
            if ("xiaoying_read_agent_draft" in allowedTools) {
                put(
                    tool(
                        "xiaoying_read_agent_draft",
                        "Read one draft created by this MCP client.",
                        JSONObject().put("draftId", STRING_PROPERTY),
                        required = listOf("draftId"),
                    ),
                )
            }
        }
        if (
            conversationStore != null &&
            "xiaoying_save_conversation" in allowedTools
        ) {
            put(
                tool(
                    "xiaoying_save_conversation",
                    "Save an external AI conversation to a separate phone-local archive. This never creates or edits a journal post.",
                    JSONObject()
                        .put("source", STRING_PROPERTY)
                        .put("conversationId", STRING_PROPERTY)
                        .put("title", STRING_PROPERTY)
                        .put(
                            "participants",
                            stringArrayProperty(),
                        )
                        .put("occurredAt", STRING_PROPERTY)
                        .put("summary", STRING_PROPERTY)
                        .put(
                            "messages",
                            JSONObject()
                                .put("type", "array")
                                .put(
                                    "items",
                                    JSONObject()
                                        .put("type", "object")
                                        .put(
                                            "properties",
                                            JSONObject()
                                                .put(
                                                    "role",
                                                    STRING_PROPERTY,
                                                )
                                                .put(
                                                    "content",
                                                    STRING_PROPERTY,
                                                )
                                                .put(
                                                    "timestamp",
                                                    STRING_PROPERTY,
                                                ),
                                        )
                                        .put(
                                            "required",
                                            JSONArray(
                                                listOf(
                                                    "role",
                                                    "content",
                                                ),
                                            ),
                                        )
                                        .put(
                                            "additionalProperties",
                                            false,
                                        ),
                                ),
                        )
                        .put(
                            "citationEntryIds",
                            stringArrayProperty(),
                        ),
                    required = listOf("source", "messages"),
                ),
            )
        }
        if (agentTasks != null) {
            if ("xiaoying_list_agent_tasks" in allowedTools) {
                put(
                    tool(
                        "xiaoying_list_agent_tasks",
                        "List delegated Ying tasks for one agent or all agents.",
                        JSONObject()
                            .put(
                                "status",
                                JSONObject()
                                    .put("type", "string")
                                    .put(
                                        "enum",
                                        JSONArray(
                                            listOf(
                                                "all",
                                                "waiting",
                                                "claimed",
                                                "answered",
                                                "failed",
                                                "timed_out",
                                                "blocked",
                                                "cancelled",
                                            ),
                                        ),
                                    ),
                            )
                            .put("agent", STRING_PROPERTY)
                            .put("limit", INTEGER_PROPERTY),
                    ),
                )
            }
            if ("xiaoying_claim_agent_task" in allowedTools) {
                put(
                    tool(
                        "xiaoying_claim_agent_task",
                        "Claim a waiting task assigned to this agent.",
                        JSONObject()
                            .put("taskId", STRING_PROPERTY)
                            .put("agent", STRING_PROPERTY),
                        required = listOf("taskId", "agent"),
                    ),
                )
            }
            if ("xiaoying_complete_agent_task" in allowedTools) {
                put(
                    tool(
                        "xiaoying_complete_agent_task",
                        "Submit the result of a claimed agent task.",
                        JSONObject()
                            .put("taskId", STRING_PROPERTY)
                            .put("agent", STRING_PROPERTY)
                            .put(
                                "status",
                                JSONObject()
                                    .put("type", "string")
                                    .put(
                                        "enum",
                                        JSONArray(listOf("done", "failed")),
                                    ),
                            )
                            .put("result", STRING_PROPERTY)
                            .put("artifactPath", STRING_PROPERTY)
                            .put("artifactBase64", STRING_PROPERTY)
                            .put("artifactName", STRING_PROPERTY),
                        required = listOf("taskId", "agent", "status"),
                    ),
                )
            }
            if (
                "xiaoying_update_agent_task_progress" in allowedTools
            ) {
                put(
                    tool(
                        "xiaoying_update_agent_task_progress",
                        "Record a checkpoint while working on a claimed task.",
                        JSONObject()
                            .put("taskId", STRING_PROPERTY)
                            .put(
                                "percent",
                                JSONObject()
                                    .put("type", "integer")
                                    .put("minimum", 0)
                                    .put("maximum", 100),
                            )
                            .put("message", STRING_PROPERTY),
                        required = listOf("taskId"),
                    ),
                )
            }
            if (
                "xiaoying_agent_heartbeat" in allowedTools &&
                agentWorkerHeartbeat != null
            ) {
                put(
                    tool(
                        "xiaoying_agent_heartbeat",
                        "Report this Worker's connection and current task.",
                        JSONObject()
                            .put("agent", STRING_PROPERTY)
                            .put(
                                "state",
                                JSONObject()
                                    .put("type", "string")
                                    .put(
                                        "enum",
                                        JSONArray(
                                            listOf(
                                                "online",
                                                "busy",
                                                "error",
                                            ),
                                        ),
                                    ),
                            )
                            .put("version", STRING_PROPERTY)
                            .put("adapter", STRING_PROPERTY)
                            .put("endpoint", STRING_PROPERTY)
                            .put("pollSeconds", INTEGER_PROPERTY)
                            .put("taskId", STRING_PROPERTY)
                            .put("lastError", STRING_PROPERTY),
                        required = listOf("agent"),
                    ),
                )
            }
        }
    }

    private fun tool(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList(),
    ): JSONObject {
        val contract = JournalMcpToolContract.describe(name)
        return JSONObject()
            .put("name", name)
            .put("description", description)
            .put(
                "inputSchema",
                JSONObject()
                    .put("type", "object")
                    .put("properties", properties)
                    .put("required", JSONArray(required))
                    .put("additionalProperties", false),
            )
            .put(
                "annotations",
                JSONObject()
                    .put("readOnlyHint", contract.readOnly)
                    .put("destructiveHint", contract.destructive)
                    .put("idempotentHint", contract.idempotent)
                    .put("openWorldHint", false),
            )
            .put(
                "_meta",
                JSONObject()
                    .put("xiaoying/surface", "MCP")
                    .put(
                        "xiaoying/effect",
                        contract.effect.name,
                    )
                    .put(
                        "xiaoying/repeatPolicy",
                        contract.repeatPolicy.name,
                    )
                    .put(
                        "xiaoying/maxBatchItems",
                        contract.maxBatchItems,
                    ),
            )
    }

    private fun callTool(
        name: String,
        arguments: JSONObject,
        allowedTools: Set<String>,
        clientId: String,
        clientName: String,
    ): JSONObject {
        if (name !in allowedTools) {
            return toolError("Tool is disabled for this client.")
        }
        return runCatching {
        val payload = when (name) {
            "xiaoying_list_notes" -> listNotes(arguments)
            "xiaoying_search_notes" -> searchNotes(arguments)
            "xiaoying_read_note" -> readNote(arguments)
            "xiaoying_get_day_context" -> dayContext(arguments)
            "xiaoying_list_calendar" -> listCalendar(arguments)
            "xiaoying_list_tasks" -> listTasks(arguments)
            "xiaoying_search_media" -> searchMedia(arguments)
            "xiaoying_get_entry_place_route" ->
                entryPlaceRoute(arguments)
            "xiaoying_create_note_draft" ->
                createNoteDraft(arguments, clientId, clientName)
            "xiaoying_create_edit_draft" ->
                createEditDraft(arguments, clientId, clientName)
            "xiaoying_list_agent_drafts" ->
                listAgentDrafts(arguments, clientId)
            "xiaoying_read_agent_draft" ->
                readAgentDraft(arguments, clientId)
            "xiaoying_save_conversation" ->
                saveConversation(arguments, clientId, clientName)
            "xiaoying_list_agent_tasks" -> listAgentTasks(
                arguments,
                clientId,
            )
            "xiaoying_claim_agent_task" -> claimAgentTask(
                arguments,
                clientId,
                clientName,
            )
            "xiaoying_complete_agent_task" -> completeAgentTask(
                arguments,
                clientId,
            )
            "xiaoying_update_agent_task_progress" ->
                updateAgentTaskProgress(arguments, clientId)
            "xiaoying_agent_heartbeat" -> agentHeartbeat(
                arguments,
                clientId,
                clientName,
            )
            else -> throw IllegalArgumentException("Unknown tool: $name")
        }
        JSONObject()
            .put(
                "content",
                JSONArray().put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", payload.toString()),
                ),
            )
            .put("isError", false)
    }.getOrElse { error ->
        toolError(error.message ?: "Tool failed.")
    }
    }

    private fun toolError(message: String): JSONObject =
        JSONObject()
            .put(
                "content",
                JSONArray().put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", message),
                ),
            )
            .put("isError", true)

    private fun listNotes(arguments: JSONObject): JSONObject {
        val date = arguments.optString("date").trim()
        if (date.isNotBlank()) LocalDate.parse(date)
        val limit = boundedLimit(arguments.optInt("limit", 40))
        val notes = JSONArray()
        items().forEach { entry ->
            if (date.isNotBlank() && entry.optString("local_date") != date) {
                return@forEach
            }
            if (notes.length() >= limit) return@forEach
            notes.put(noteSummary(entry))
        }
        return JSONObject()
            .put("date", date)
            .put("items", notes)
            .put("count", notes.length())
    }

    private fun searchNotes(arguments: JSONObject): JSONObject {
        val query = arguments.optString("query").trim()
        require(query.isNotBlank()) { "query is required" }
        val limit = boundedLimit(arguments.optInt("limit", 12))
        val search = JournalLocalMemory.search(
            JournalAiAccessPolicy.safePayload(timelineProvider()),
            query,
            limit,
            semantic = semantic,
        )
        val hits = search.optJSONArray("items") ?: JSONArray()
        val items = JSONArray()
        for (index in 0 until hits.length()) {
            val hit = hits.optJSONObject(index) ?: continue
            val entry = hit.optJSONObject("entry") ?: continue
            items.put(
                noteSummary(entry)
                    .put("excerpt", hit.optString("excerpt"))
                    .put("score", hit.optDouble("score")),
            )
        }
        return JSONObject()
            .put("query", query)
            .put(
                "retrieval_mode",
                search.optString("retrieval_mode", "lexical"),
            )
            .put("items", items)
            .put("count", items.length())
    }

    private fun readNote(arguments: JSONObject): JSONObject {
        val entryId = arguments.optString("entryId").trim()
        require(entryId.isNotBlank()) { "entryId is required" }
        val entry = findEntry(entryId)
            ?: throw IllegalArgumentException("Journal note not found.")
        val maxChars = arguments.optInt("maxChars", 30_000)
            .coerceIn(1_000, 100_000)
        return noteSummary(entry)
            .put(
                "body",
                entry.optString("body").take(maxChars),
            )
            .put(
                "transcript",
                entry.optString("transcript").take(maxChars),
            )
    }

    private fun dayContext(arguments: JSONObject): JSONObject {
        val requested = arguments.optString("date").trim()
        val date = requested.ifBlank {
            LocalDate.now(ZONE).toString()
        }
        val parsed = LocalDate.parse(date)
        val notes = JSONArray()
        items().forEach { entry ->
            if (entry.optString("local_date") == date) {
                notes.put(noteSummary(entry))
            }
        }
        val events = JSONArray()
        val calendar = calendarProvider()
        for (index in 0 until calendar.length()) {
            val event = calendar.optJSONObject(index) ?: continue
            if (event.optString("date") == date) events.put(event)
        }
        val now = ZonedDateTime.now(ZONE)
        return JSONObject()
            .put("date", parsed.toString())
            .put(
                "now",
                JSONObject()
                    .put(
                        "localDateTime",
                        now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    )
                    .put("timezone", ZONE.id),
            )
            .put("notes", notes)
            .put("calendarEvents", events)
            .put("tasks", tasksProvider())
    }

    private fun listCalendar(arguments: JSONObject): JSONObject {
        val start = arguments.optString("startDate").trim()
            .ifBlank { LocalDate.now(ZONE).withDayOfMonth(1).toString() }
        val end = arguments.optString("endDate").trim()
            .ifBlank { start }
        val startDate = LocalDate.parse(start)
        val endDate = LocalDate.parse(end)
        require(!endDate.isBefore(startDate)) {
            "endDate must not be before startDate"
        }
        val items = JSONArray()
        val source = calendarProvider()
        for (index in 0 until source.length()) {
            val event = source.optJSONObject(index) ?: continue
            val date = event.optString("date")
            if (
                date.isNotBlank() &&
                date >= startDate.toString() &&
                date <= endDate.toString()
            ) {
                items.put(event)
            }
        }
        return JSONObject()
            .put("startDate", startDate.toString())
            .put("endDate", endDate.toString())
            .put("items", items)
            .put("count", items.length())
    }

    private fun listTasks(arguments: JSONObject): JSONObject {
        val status = arguments.optString("status", "all").lowercase()
        require(status in setOf("all", "open", "done")) {
            "status must be all, open or done"
        }
        val items = JSONArray()
        val source = tasksProvider()
        for (index in 0 until source.length()) {
            val task = source.optJSONObject(index) ?: continue
            val done = task.optBoolean("done")
            if (
                (status == "open" && done) ||
                (status == "done" && !done)
            ) {
                continue
            }
            items.put(task)
        }
        return JSONObject()
            .put("status", status)
            .put("items", items)
            .put("count", items.length())
    }

    private fun searchMedia(arguments: JSONObject): JSONObject {
        val query = arguments.optString("query").trim().lowercase()
        val kind = arguments.optString("kind").trim().lowercase()
        val items = JSONArray()
        items().forEach { entry ->
            val attachments = entry.optJSONArray("attachments") ?: return@forEach
            for (index in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(index)
                    ?: continue
                val mime = attachment.optString("mime_type")
                val role = when {
                    mime.startsWith("image/") -> "image"
                    mime.startsWith("audio/") -> "audio"
                    mime.startsWith("video/") -> "video"
                    else -> "file"
                }
                if (kind.isNotBlank() && role != kind) continue
                val haystack = listOf(
                    attachment.optString("file_name"),
                    mime,
                ).joinToString(" ").lowercase()
                if (query.isNotBlank() && !haystack.contains(query)) continue
                items.put(
                    JSONObject()
                        .put("entryId", entry.optString("id"))
                        .put("date", entry.optString("local_date"))
                        .put("kind", role)
                        .put("id", attachment.optString("id"))
                        .put("name", attachment.optString("file_name"))
                        .put("mimeType", mime)
                        .put("size", attachment.optLong("byte_size")),
                )
            }
        }
        return JSONObject().put("items", items).put("count", items.length())
    }

    private fun entryPlaceRoute(arguments: JSONObject): JSONObject {
        val entryId = arguments.optString("entryId").trim()
        require(entryId.isNotBlank()) { "entryId is required" }
        val entry = findEntry(entryId)
            ?: throw IllegalArgumentException("Journal note not found.")
        return JSONObject()
            .put(
                "place",
                if (entry.optString("place_name").isBlank()) {
                    JSONObject.NULL
                } else {
                    JSONObject()
                        .put("name", entry.optString("place_name"))
                        .put("country", entry.optString("place_country"))
                        .put("region", entry.optString("place_region"))
                        .put("city", entry.optString("place_city"))
                        .put("address", entry.optString("place_address"))
                        .put("latitude", entry.opt("place_latitude"))
                        .put("longitude", entry.opt("place_longitude"))
                },
            )
            .put(
                "route",
                routeSummary(entry.optJSONObject("route")),
            )
    }

    private fun createNoteDraft(
        arguments: JSONObject,
        clientId: String,
        clientName: String,
    ): JSONObject {
        val store = draftStore
            ?: throw IllegalStateException("Draft storage is unavailable.")
        val localDate = arguments.optString("localDate").trim()
            .ifBlank { LocalDate.now(ZONE).toString() }
        LocalDate.parse(localDate)
        val idempotencyKey = requiredIdempotencyKey(arguments)
        val draft = store.createNew(
            clientId = clientId,
            clientName = clientName,
            title = arguments.optString("title").trim()
                .ifBlank { "Agent draft" },
            contentMarkdown = arguments.optString("contentMarkdown"),
            tags = stringList(arguments.optJSONArray("tags")),
            localDate = localDate,
            idempotencyKey = idempotencyKey,
        )
        return draftPayload(draft)
    }

    private fun createEditDraft(
        arguments: JSONObject,
        clientId: String,
        clientName: String,
    ): JSONObject {
        val store = draftStore
            ?: throw IllegalStateException("Draft storage is unavailable.")
        val idempotencyKey = requiredIdempotencyKey(arguments)
        val entryId = arguments.optString("entryId").trim()
        require(entryId.isNotBlank()) { "entryId is required" }
        val entry = findEntry(entryId)
            ?: throw IllegalArgumentException("Journal note not found.")
        val expectedRevision =
            arguments.optString("expectedRevision").trim()
        val expectedContentHash =
            arguments.optString("expectedContentHash").trim()
        require(expectedRevision.isNotBlank()) {
            "expectedRevision is required"
        }
        require(expectedContentHash.isNotBlank()) {
            "expectedContentHash is required"
        }
        val baseRevision = JournalAgentDraftProtocol.entryRevision(entry)
        require(baseRevision.isNotBlank()) {
            "The selected note has no revision."
        }
        val baseContentHash =
            JournalAgentDraftProtocol.entryContentHash(entry)
        if (
            expectedRevision != baseRevision ||
            expectedContentHash != baseContentHash
        ) {
            throw IllegalStateException(
                "STALE_BASE: The note changed after it was read. " +
                    "Read the note again before creating an edit draft.",
            )
        }
        val draftTags = arguments.optJSONArray("tags")
            ?.let(::stringList)
            ?: stringList(entry.optJSONArray("tags"))
        val proposedTitle = arguments.optString("title").trim()
            .ifBlank { entry.optString("title").trim() }
        val draft = store.createEdit(
            clientId = clientId,
            clientName = clientName,
            targetEntryId = entryId,
            baseRevision = baseRevision,
            baseContentHash = baseContentHash,
            title = proposedTitle,
            contentMarkdown = arguments.optString("contentMarkdown"),
            tags = draftTags,
            summary = arguments.optString("summary"),
            idempotencyKey = idempotencyKey,
        )
        return draftPayload(draft)
    }

    private fun listAgentDrafts(
        arguments: JSONObject,
        clientId: String,
    ): JSONObject {
        val store = draftStore
            ?: throw IllegalStateException("Draft storage is unavailable.")
        val limit = boundedLimit(arguments.optInt("limit", 40))
        val items = JSONArray()
        store.listForClient(clientId, limit).forEach { draft ->
            items.put(
                draftPayload(draft, includeBody = false),
            )
        }
        return JSONObject()
            .put("items", items)
            .put("count", items.length())
    }

    private fun readAgentDraft(
        arguments: JSONObject,
        clientId: String,
    ): JSONObject {
        val store = draftStore
            ?: throw IllegalStateException("Draft storage is unavailable.")
        val draftId = arguments.optString("draftId").trim()
        require(draftId.isNotBlank()) { "draftId is required" }
        val draft = store.getForClient(draftId, clientId)
            ?: throw IllegalArgumentException("Agent draft not found.")
        return draftPayload(draft)
    }

    private fun saveConversation(
        arguments: JSONObject,
        clientId: String,
        clientName: String,
    ): JSONObject {
        val store = conversationStore
            ?: throw IllegalStateException(
                "Conversation archive storage is unavailable.",
            )
        val messages = mutableListOf<JournalAiConversationMessage>()
        val sourceMessages = arguments.optJSONArray("messages")
            ?: throw IllegalArgumentException("messages is required")
        for (index in 0 until sourceMessages.length()) {
            val message = sourceMessages.optJSONObject(index)
                ?: throw IllegalArgumentException(
                    "messages must contain objects",
                )
            messages +=
                JournalAiConversationMessage(
                    role = message.optString("role"),
                    content = message.optString("content"),
                    timestamp = message.optString("timestamp"),
                )
        }
        val citationIds = stringList(
            arguments.optJSONArray("citationEntryIds"),
        ).distinct()
        val citations = citationIds.map { entryId ->
            val entry = findEntry(entryId)
                ?: throw IllegalArgumentException(
                    "Citation note not found: $entryId",
                )
            JournalAiConversationCitation(
                entryId = entryId,
                date = entry.optString("local_date"),
                excerpt = listOf(
                    entry.optString("body"),
                    entry.optString("transcript"),
                ).firstOrNull(String::isNotBlank)
                    .orEmpty()
                    .take(480),
            )
        }
        val saved = store.save(
            source = arguments.optString("source"),
            externalConversationId = arguments.optString(
                "conversationId",
            ),
            title = arguments.optString("title"),
            participants = stringList(
                arguments.optJSONArray("participants"),
            ),
            occurredAt = arguments.optString("occurredAt"),
            summary = arguments.optString("summary"),
            messages = messages,
            citations = citations,
            clientId = clientId,
            clientName = clientName,
        )
        return saved.summaryJson()
            .put("saved", true)
            .put("timelineChanged", false)
    }

    private fun listAgentTasks(
        arguments: JSONObject,
        clientId: String,
    ): JSONObject {
        val store = agentTasks
            ?: throw IllegalStateException(
                "Agent task inbox is unavailable.",
            )
        val status = arguments.optString("status", "all")
        val agent = arguments.optString("agent")
        val limit = boundedLimit(arguments.optInt("limit", 40))
        val items = store.list(status, agent, limit)
        if (agent.isNotBlank()) {
            runCatching {
                agentWorkerTaskPoll?.invoke(agent, clientId)
            }
        }
        return JSONObject()
            .put("status", status.ifBlank { "all" })
            .put("agent", agent)
            .put("items", items)
            .put("count", items.length())
    }

    private fun claimAgentTask(
        arguments: JSONObject,
        clientId: String,
        clientName: String,
    ): JSONObject {
        val store = agentTasks
            ?: throw IllegalStateException(
                "Agent task inbox is unavailable.",
            )
        return store.claim(
            taskId = arguments.optString("taskId"),
            agent = arguments.optString("agent"),
            clientId = clientId,
            clientName = clientName,
        ).put("claimed", true)
    }

    private fun completeAgentTask(
        arguments: JSONObject,
        clientId: String,
    ): JSONObject {
        val store = agentTasks
            ?: throw IllegalStateException(
                "Agent task inbox is unavailable.",
            )
        val taskId = arguments.optString("taskId")
        val artifactBase64 = arguments.optString("artifactBase64")
        val artifactPath = if (artifactBase64.isNotBlank()) {
            val bytes = Base64.getDecoder().decode(artifactBase64)
            require(bytes.size <= MAX_AGENT_ARTIFACT_BYTES) {
                "Agent artifact is larger than 15 MB."
            }
            val writer = agentArtifactWriter
                ?: throw IllegalStateException(
                    "Agent artifact storage is unavailable.",
                )
            writer(
                taskId,
                arguments.optString("artifactName")
                    .ifBlank { "agent-result.bin" },
                bytes,
            )
        } else {
            arguments.optString("artifactPath")
        }
        return store.complete(
            taskId = taskId,
            agent = arguments.optString("agent"),
            clientId = clientId,
            status = arguments.optString("status"),
            result = arguments.optString("result"),
            artifactPath = artifactPath,
        )
            .put("submitted", true)
            .put("artifactPath", artifactPath)
    }

    private fun updateAgentTaskProgress(
        arguments: JSONObject,
        clientId: String,
    ): JSONObject {
        val store = agentTasks
            ?: throw IllegalStateException(
                "Agent task inbox is unavailable.",
            )
        val task = store.recordCheckpoint(
            taskId = arguments.optString("taskId"),
            clientId = clientId,
            percent = arguments.optInt("percent", 0),
            message = arguments.optString("message"),
        ) ?: throw IllegalArgumentException(
            "Claimed agent task not found for this client.",
        )
        return task.put("updated", true)
    }

    private fun agentHeartbeat(
        arguments: JSONObject,
        clientId: String,
        clientName: String,
    ): JSONObject = requireNotNull(agentWorkerHeartbeat).invoke(
        arguments.optString("agent"),
        clientId,
        clientName,
        arguments,
    )

    private fun draftPayload(
        draft: JournalAgentDraft,
        includeBody: Boolean = true,
    ): JSONObject {
        val baseEntry =
            if (draft.kind == "edit") {
                findEntry(draft.targetEntryId)
            } else {
                null
            }
        return JSONObject()
            .put("id", draft.id)
            .put("kind", draft.kind)
            .put("status", draft.status)
            .put("clientId", draft.clientId)
            .put("clientName", draft.clientName)
            .put("targetEntryId", draft.targetEntryId)
            .put("baseRevision", draft.baseRevision)
            .put("baseContentHash", draft.baseContentHash)
            .put("title", draft.title)
            .put("tags", JSONArray(draft.tags))
            .put("summary", draft.summary)
            .put("localDate", draft.localDate)
            .put("createdAt", draft.createdAt)
            .put("applied", draft.status == "applied")
            .put("requiresPhoneApply", true)
            .put("idempotencyKey", draft.idempotencyKey)
            .put("idempotentReplay", draft.idempotentReplay)
            .put(
                "review",
                JournalMcpDraftReview.build(
                    draft,
                    baseEntry,
                    includePreview = includeBody,
                ),
            )
            .apply {
                if (includeBody) {
                    put("contentMarkdown", draft.contentMarkdown)
                }
            }
    }

    private fun requiredIdempotencyKey(arguments: JSONObject): String {
        val key = arguments.optString("idempotencyKey").trim()
        require(key.isNotBlank()) { "idempotencyKey is required" }
        require(key.length <= 200) {
            "idempotencyKey must be 200 characters or fewer"
        }
        return key
    }

    private fun stringList(source: JSONArray?): List<String> {
        if (source == null) return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optString(index)
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun stringArrayProperty(): JSONObject = JSONObject()
        .put("type", "array")
        .put("items", STRING_PROPERTY)

    private fun noteSummary(entry: JSONObject): JSONObject {
        val attachments = JSONArray()
        entry.optJSONArray("attachments")?.let { source ->
            for (index in 0 until source.length()) {
                val attachment = source.optJSONObject(index) ?: continue
                attachments.put(
                    JSONObject()
                        .put("id", attachment.optString("id"))
                        .put("name", attachment.optString("file_name"))
                        .put("mimeType", attachment.optString("mime_type"))
                        .put("size", attachment.optLong("byte_size")),
                )
            }
        }
        val tags = entry.optJSONArray("tags") ?: JSONArray()
        return JSONObject()
            .put("id", entry.optString("id"))
            .put(
                "revision",
                JournalAgentDraftProtocol.entryRevision(entry),
            )
            .put(
                "contentHash",
                JournalAgentDraftProtocol.entryContentHash(entry),
            )
            .put("date", entry.optString("local_date"))
            .put("createdAt", entry.optString("created_at_utc"))
            .put(
                "excerpt",
                listOf(
                    entry.optString("body"),
                    entry.optString("transcript"),
                ).firstOrNull(String::isNotBlank)
                    .orEmpty()
                    .take(360),
            )
            .put("tags", tags)
            .put("favorite", entry.optBoolean("is_favorite"))
            .put("pinned", entry.optBoolean("is_pinned"))
            .put("place", entry.optString("place_name"))
            .put("attachments", attachments)
            .put("attachmentCount", attachments.length())
            .put("hasRoute", entry.optJSONObject("route") != null)
    }

    private fun routeSummary(route: JSONObject?): Any {
        if (route == null) return JSONObject.NULL
        val preview = route.optJSONArray("preview_points") ?: JSONArray()
        val bounded = JSONArray()
        for (index in 0 until minOf(preview.length(), 500)) {
            preview.optJSONObject(index)?.let(bounded::put)
        }
        return JSONObject()
            .put("name", route.optString("name"))
            .put("distanceMeters", route.optDouble("distance_m"))
            .put(
                "durationSeconds",
                route.optDouble("duration_seconds"),
            )
            .put(
                "coordinateSystem",
                route.optString("coordinate_system"),
            )
            .put("previewPoints", bounded)
    }

    private fun findEntry(entryId: String): JSONObject? =
        items().firstOrNull { it.optString("id") == entryId }

    private fun items(): List<JSONObject> {
        val source = JournalAiAccessPolicy.safePayload(timelineProvider())
            .optJSONArray("items")
            ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun boundedLimit(value: Int): Int = value.coerceIn(1, 100)

    private fun result(id: Any?, payload: JSONObject): JSONObject =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
            .put("result", payload)

    private fun error(
        id: Any?,
        code: Int,
        message: String,
    ): JSONObject = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", id ?: JSONObject.NULL)
        .put(
            "error",
            JSONObject().put("code", code).put("message", message),
        )

    companion object {
        private const val MAX_AGENT_ARTIFACT_BYTES =
            15 * 1024 * 1024
        val READ_TOOL_NAMES = JournalMcpAccessStore.READ_TOOL_NAMES
        private val ZONE = ZoneId.of("Asia/Shanghai")
        private const val DEFAULT_PROTOCOL_VERSION = "2025-11-25"
        private val STRING_PROPERTY = JSONObject().put("type", "string")
        private val INTEGER_PROPERTY = JSONObject()
            .put("type", "integer")
            .put("minimum", 1)
            .put("maximum", 100)
    }
}
