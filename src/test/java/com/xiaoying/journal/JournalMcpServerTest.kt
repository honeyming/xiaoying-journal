package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalMcpServerTest {
    private val entry = JSONObject()
        .put("id", "entry-1")
        .put("local_date", "2026-12-03")
        .put("created_at_utc", "2026-12-03T01:00:00Z")
        .put("body", "青岚湖骑行，风很冷。")
        .put("tags", JSONArray().put("骑行"))
        .put("place_name", "青岚湖")
        .put("place_latitude", 39.9)
        .put("place_longitude", 116.7)
        .put(
            "attachments",
            JSONArray().put(
                JSONObject()
                    .put("id", "asset-1")
                    .put("file_name", "river.jpg")
                    .put("mime_type", "image/jpeg")
                    .put("byte_size", 42),
            ),
        )
        .put(
            "route",
            JSONObject()
                .put("name", "Morning ride")
                .put("distance_m", 1_200)
                .put(
                    "preview_points",
                    JSONArray().put(
                        JSONObject()
                            .put("lat", 39.9)
                            .put("lon", 116.7),
                    ),
                ),
        )

    private val server = JournalMcpServer(
        timelineProvider = {
            JSONObject().put("items", JSONArray().put(entry))
        },
        calendarProvider = {
            JSONArray().put(
                JSONObject()
                    .put("id", "calendar-1")
                    .put("date", "2026-12-03")
                    .put("text", "晚上请客"),
            )
        },
        tasksProvider = {
            JSONArray().put(
                JSONObject()
                    .put("title", "Buy milk")
                    .put("done", false),
            )
        },
        version = "test",
    )

    @Test
    fun initializesAndListsOnlyReadTools() {
        val init = server.handle(
            rpc(
                1,
                "initialize",
                JSONObject().put("protocolVersion", "2025-11-25"),
            ),
        )!!
        assertEquals(
            "xiaoying-journal",
            init.getJSONObject("result")
                .getJSONObject("serverInfo")
                .getString("name"),
        )

        val tools = server.handle(
            rpc(2, "tools/list", JSONObject()),
        )!!.getJSONObject("result").getJSONArray("tools")
        val names = (0 until tools.length())
            .map { tools.getJSONObject(it).getString("name") }
        assertTrue("xiaoying_search_notes" in names)
        assertFalse(names.any { it.contains("delete") || it.contains("write") })
        val search = tools.getJSONObject(
            (0 until tools.length()).first {
                tools.getJSONObject(it).getString("name") ==
                    "xiaoying_search_notes"
            },
        )
        val annotations = search.getJSONObject("annotations")
        assertTrue(annotations.getBoolean("readOnlyHint"))
        assertFalse(annotations.getBoolean("destructiveHint"))
        assertTrue(annotations.getBoolean("idempotentHint"))
        assertEquals(
            "READ",
            search.getJSONObject("_meta").getString("xiaoying/effect"),
        )
    }

    @Test
    fun draftToolAdvertisesSharedMutationContract() {
        val draftStore = JournalAgentDraftStore(
            File.createTempFile("mcp-contract-draft-", ".json").apply {
                delete()
            },
        )
        val draftServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            draftStore = draftStore,
        )
        val tools = draftServer.handle(
            rpc(25, "tools/list", JSONObject()),
            allowedTools = setOf("xiaoying_create_note_draft"),
        )!!.getJSONObject("result").getJSONArray("tools")
        val create = tools.getJSONObject(0)
        val annotations = create.getJSONObject("annotations")
        val required = create.getJSONObject("inputSchema")
            .getJSONArray("required")
        val requiredNames = (0 until required.length())
            .map(required::getString)

        assertFalse(annotations.getBoolean("readOnlyHint"))
        assertFalse(annotations.getBoolean("destructiveHint"))
        assertFalse(annotations.getBoolean("idempotentHint"))
        assertEquals(
            "NOTE_MUTATION",
            create.getJSONObject("_meta").getString("xiaoying/effect"),
        )
        assertEquals(
            "DEDUPE_BY_CALL_ID",
            create.getJSONObject("_meta")
                .getString("xiaoying/repeatPolicy"),
        )
        assertTrue("idempotencyKey" in requiredNames)
    }

    @Test
    fun searchesAndReadsAPhoneLocalNote() {
        val searched = server.handle(
            rpc(
                3,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_search_notes")
                    .put("arguments", JSONObject().put("query", "青岚湖")),
            ),
        )!!
        val searchPayload = toolPayload(searched)
        assertEquals(1, searchPayload.getInt("count"))
        assertEquals(
            "entry-1",
            searchPayload.getJSONArray("items")
                .getJSONObject(0)
                .getString("id"),
        )

        val read = server.handle(
            rpc(
                4,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_read_note")
                    .put(
                        "arguments",
                        JSONObject().put("entryId", "entry-1"),
                    ),
            ),
        )!!
        val readPayload = toolPayload(read)
        assertTrue(readPayload.getString("body").contains("青岚湖"))
        assertEquals(
            "river.jpg",
            readPayload.getJSONArray("attachments")
                .getJSONObject(0)
                .getString("name"),
        )
    }

    @Test
    fun listsOnlyToolsEnabledForTheClient() {
        val tools = server.handle(
            rpc(5, "tools/list", JSONObject()),
            allowedTools = setOf("xiaoying_search_notes"),
        )!!.getJSONObject("result").getJSONArray("tools")

        assertEquals(1, tools.length())
        assertEquals(
            "xiaoying_search_notes",
            tools.getJSONObject(0).getString("name"),
        )
    }

    @Test
    fun disabledToolCannotReadTheNote() {
        val response = server.handle(
            rpc(
                6,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_read_note")
                    .put(
                        "arguments",
                        JSONObject().put("entryId", "entry-1"),
                    ),
            ),
            allowedTools = setOf("xiaoying_search_notes"),
        )!!
        val result = response.getJSONObject("result")

        assertTrue(result.getBoolean("isError"))
        assertTrue(
            result.getJSONArray("content")
                .getJSONObject(0)
                .getString("text")
                .contains("disabled"),
        )
    }

    @Test
    fun claimsAndCompletesAnAgentTaskThroughMcp() {
        val root = File.createTempFile("mcp-agent-tasks-", "").apply {
            delete()
            mkdirs()
        }
        try {
            val tasks = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            tasks.record(
                taskId = "YX-TEST1234",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "computer",
                messageId = 77L,
                task = "Inspect the layout",
            )
            val artifactRoot = File(root, "artifacts")
            val workerStatuses = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
            )
            val taskServer = JournalMcpServer(
                timelineProvider = {
                    JSONObject().put("items", JSONArray())
                },
                calendarProvider = { JSONArray() },
                tasksProvider = { JSONArray() },
                version = "test",
                agentTasks = tasks,
                agentArtifactWriter = { taskId, fileName, bytes ->
                    val target = File(
                        File(artifactRoot, taskId),
                        fileName,
                    )
                    target.parentFile?.mkdirs()
                    target.writeBytes(bytes)
                    target.absolutePath
                },
                agentWorkerHeartbeat = {
                        agent,
                        clientId,
                        clientName,
                        arguments,
                    ->
                    workerStatuses.heartbeat(
                        agent = agent,
                        clientId = clientId,
                        clientName = clientName,
                        state = arguments.optString(
                            "state",
                            "online",
                        ),
                        version = arguments.optString("version"),
                        adapter = arguments.optString("adapter"),
                        endpoint = arguments.optString("endpoint"),
                        pollSeconds = arguments.optLong(
                            "pollSeconds",
                            0L,
                        ),
                    )
                },
                agentWorkerTaskPoll = { agent, clientId ->
                    workerStatuses.markTaskPoll(agent, clientId)
                },
            )
            val allowed = setOf(
                "xiaoying_list_agent_tasks",
                "xiaoying_claim_agent_task",
                "xiaoying_complete_agent_task",
                "xiaoying_update_agent_task_progress",
                "xiaoying_agent_heartbeat",
            )

            val heartbeat = taskServer.handle(
                rpc(
                    19,
                    "tools/call",
                    JSONObject()
                        .put("name", "xiaoying_agent_heartbeat")
                        .put(
                            "arguments",
                            JSONObject()
                                .put("agent", "CodeAgent_bot")
                                .put("state", "online")
                                .put("version", "test")
                                .put("adapter", "openclaw")
                                .put(
                                    "endpoint",
                                    "http://phone:8789/mcp",
                                )
                                .put("pollSeconds", 5),
                        ),
                ),
                allowedTools = allowed,
                clientId = "client-code",
                clientName = "CodeAgent",
            )!!
            assertEquals(
                "CodeAgent_bot",
                toolPayload(heartbeat).getString("agent"),
            )
            assertEquals(
                "online",
                workerStatuses.list().getJSONObject(0)
                    .getString("status"),
            )

            val listed = taskServer.handle(
                rpc(
                    20,
                    "tools/call",
                    JSONObject()
                        .put("name", "xiaoying_list_agent_tasks")
                        .put(
                            "arguments",
                            JSONObject()
                                .put("agent", "CodeAgent_bot")
                                .put("status", "waiting"),
                        ),
                ),
                allowedTools = allowed,
                clientId = "client-code",
                clientName = "CodeAgent",
            )!!
            assertEquals(1, toolPayload(listed).getInt("count"))
            assertTrue(
                workerStatuses.list().getJSONObject(0)
                    .getBoolean("taskPolling"),
            )

            val claimed = taskServer.handle(
                rpc(
                    21,
                    "tools/call",
                    JSONObject()
                        .put("name", "xiaoying_claim_agent_task")
                        .put(
                            "arguments",
                            JSONObject()
                                .put("taskId", "YX-TEST1234")
                                .put("agent", "CodeAgent_bot"),
                        ),
                ),
                allowedTools = allowed,
                clientId = "code-client",
                clientName = "CodeAgent",
            )!!
            assertEquals(
                "claimed",
                toolPayload(claimed).getString("status"),
            )

            val progress = taskServer.handle(
                rpc(
                    22,
                    "tools/call",
                    JSONObject()
                        .put(
                            "name",
                            "xiaoying_update_agent_task_progress",
                        )
                        .put(
                            "arguments",
                            JSONObject()
                                .put("taskId", "YX-TEST1234")
                                .put("percent", 42)
                                .put("message", "Inspecting layout"),
                        ),
                ),
                allowedTools = allowed,
                clientId = "code-client",
                clientName = "CodeAgent",
            )!!
            assertEquals(
                42,
                toolPayload(progress).getInt("progressPercent"),
            )
            assertEquals(
                "Inspecting layout",
                toolPayload(progress).getString("progressMessage"),
            )

            val completed = taskServer.handle(
                rpc(
                    23,
                    "tools/call",
                    JSONObject()
                        .put("name", "xiaoying_complete_agent_task")
                        .put(
                            "arguments",
                            JSONObject()
                                .put("taskId", "YX-TEST1234")
                                .put("agent", "CodeAgent_bot")
                                .put("status", "done")
                                .put("result", "Layout checked")
                                .put(
                                    "artifactPath",
                                    "artifacts/layout-report.html",
                                )
                                .put("artifactName", "layout-report.html")
                                .put(
                                    "artifactBase64",
                                    java.util.Base64.getEncoder()
                                        .encodeToString(
                                            "<h1>Layout</h1>"
                                                .toByteArray(),
                                        ),
                                ),
                        ),
                ),
                allowedTools = allowed,
                clientId = "code-client",
                clientName = "CodeAgent",
            )!!
            assertEquals(
                "answered",
                toolPayload(completed).getString("status"),
            )
            assertEquals(
                "Layout checked",
                toolPayload(completed).getString("result"),
            )
            val savedArtifact = File(
                toolPayload(completed).getString("artifactPath"),
            )
            assertTrue(savedArtifact.isFile)
            assertEquals(
                "<h1>Layout</h1>",
                savedArtifact.readText(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun createsAndReadsAnAgentDraftWithoutChangingTheNote() {
        val draftStore = JournalAgentDraftStore(
            File.createTempFile("mcp-agent-draft-", ".json").apply {
                delete()
            },
        )
        val draftServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            draftStore = draftStore,
        )
        val allowed = setOf(
            "xiaoying_create_note_draft",
            "xiaoying_list_agent_drafts",
            "xiaoying_read_agent_draft",
        )
        val before = JSONObject()
            .put("items", JSONArray().put(entry))
            .toString()

        val created = draftServer.handle(
            rpc(
                7,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_note_draft")
                    .put(
                        "arguments",
                        JSONObject()
                            .put("idempotencyKey", "note-7")
                            .put("title", "Draft from Codex")
                            .put("contentMarkdown", "只写入草稿。")
                            .put("tags", JSONArray().put("AI")),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        val draft = toolPayload(created)

        assertFalse(created.getJSONObject("result").getBoolean("isError"))
        assertEquals("draft", draft.getString("status"))
        assertFalse(draft.getBoolean("applied"))
        assertTrue(draft.getBoolean("requiresPhoneApply"))
        assertEquals(
            "ready_for_phone_review",
            draft.getJSONObject("review").getString("state"),
        )
        val changes = draft.getJSONObject("review")
            .getJSONObject("changes")
        assertTrue(changes.getBoolean("title"))
        assertTrue(changes.getBoolean("content"))
        assertTrue(changes.getBoolean("tags"))
        assertEquals(
            before,
            JSONObject()
                .put("items", JSONArray().put(entry))
                .toString(),
        )

        val listed = draftServer.handle(
            rpc(
                8,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_list_agent_drafts")
                    .put("arguments", JSONObject()),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        val listedPayload = toolPayload(listed)
        assertEquals(1, listedPayload.getInt("count"))
        assertFalse(
            listedPayload.getJSONArray("items")
                .getJSONObject(0)
                .getJSONObject("review")
                .has("preview"),
        )

        val hidden = draftServer.handle(
            rpc(
                9,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_read_agent_draft")
                    .put(
                        "arguments",
                        JSONObject().put("draftId", draft.getString("id")),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-b",
            clientName = "Cursor",
        )!!
        assertTrue(hidden.getJSONObject("result").getBoolean("isError"))
    }

    @Test
    fun createsAnEditDraftForAPhoneLocalNoteWithoutServerRevision() {
        val draftStore = JournalAgentDraftStore(
            File.createTempFile("mcp-local-edit-", ".json").apply {
                delete()
            },
        )
        val draftServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            draftStore = draftStore,
        )

        val response = draftServer.handle(
            rpc(
                10,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_edit_draft")
                    .put(
                        "arguments",
                        JSONObject()
                            .put("idempotencyKey", "local-edit-10")
                            .put("entryId", "entry-1")
                            .put(
                                "expectedRevision",
                                JournalAgentDraftProtocol
                                    .entryRevision(entry),
                            )
                            .put(
                                "expectedContentHash",
                                JournalAgentDraftProtocol
                                    .entryContentHash(entry),
                            )
                            .put("contentMarkdown", "Local edit draft"),
                    ),
            ),
            allowedTools = setOf("xiaoying_create_edit_draft"),
            clientId = "client-a",
            clientName = "Codex",
        )!!

        assertFalse(response.getJSONObject("result").getBoolean("isError"))
        assertTrue(
            toolPayload(response).getString("baseRevision")
                .startsWith("local:"),
        )
    }

    @Test
    fun readNoteExposesTheRevisionNeededForSafeEditDrafts() {
        val response = server.handle(
            rpc(
                11,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_read_note")
                    .put(
                        "arguments",
                        JSONObject().put("entryId", "entry-1"),
                    ),
            ),
            allowedTools = setOf("xiaoying_read_note"),
        )!!
        val payload = toolPayload(response)

        assertEquals(
            JournalAgentDraftProtocol.entryRevision(entry),
            payload.getString("revision"),
        )
        assertEquals(
            JournalAgentDraftProtocol.entryContentHash(entry),
            payload.getString("contentHash"),
        )
    }

    @Test
    fun editDraftRejectsAStaleBaseAndReturnsPhoneReviewReceipt() {
        val draftStore = JournalAgentDraftStore(
            File.createTempFile("mcp-stale-edit-", ".json").apply {
                delete()
            },
        )
        val draftServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            draftStore = draftStore,
        )
        val allowed = setOf("xiaoying_create_edit_draft")
        fun editArguments(key: String, body: String): JSONObject =
            JSONObject()
                .put("idempotencyKey", key)
                .put("entryId", "entry-1")
                .put(
                    "expectedRevision",
                    JournalAgentDraftProtocol.entryRevision(entry),
                )
                .put(
                    "expectedContentHash",
                    JournalAgentDraftProtocol.entryContentHash(entry),
                )
                .put("contentMarkdown", body)

        val staleArgs = editArguments("edit-1", "过期的修改")
            .put("expectedContentHash", "hash-from-an-older-note")
        val stale = draftServer.handle(
            rpc(
                12,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_edit_draft")
                    .put("arguments", staleArgs),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        assertTrue(stale.getJSONObject("result").getBoolean("isError"))
        assertTrue(
            stale.getJSONObject("result")
                .getJSONArray("content")
                .getJSONObject(0)
                .getString("text")
                .contains("STALE_BASE"),
        )
        assertEquals(0, draftStore.list().size)

        val first = draftServer.handle(
            rpc(
                13,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_edit_draft")
                    .put(
                        "arguments",
                        editArguments("edit-1", "修改后的正文"),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        val draft = toolPayload(first)
        val review = draft.getJSONObject("review")
        assertFalse(draft.getBoolean("applied"))
        assertTrue(draft.getBoolean("requiresPhoneApply"))
        assertFalse(draft.getBoolean("idempotentReplay"))
        assertEquals("ready_for_phone_review", review.getString("state"))
        assertTrue(
            review.getJSONObject("changes").getBoolean("content"),
        )
        assertEquals(
            "phone",
            review.getJSONObject("confirmation").getString("surface"),
        )

        val replay = draftServer.handle(
            rpc(
                14,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_edit_draft")
                    .put(
                        "arguments",
                        editArguments("edit-1", "修改后的正文"),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        val replayDraft = toolPayload(replay)
        assertEquals(draft.getString("id"), replayDraft.getString("id"))
        assertTrue(replayDraft.getBoolean("idempotentReplay"))
        assertEquals(1, draftStore.list().size)

        val reused = draftServer.handle(
            rpc(
                15,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_create_edit_draft")
                    .put(
                        "arguments",
                        editArguments("edit-1", "同一个键不能换内容"),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        assertTrue(reused.getJSONObject("result").getBoolean("isError"))
        assertEquals(1, draftStore.list().size)
    }

    @Test
    fun savesExternalConversationWithoutChangingTheTimeline() {
        val conversationStore = JournalAiConversationStore(
            File.createTempFile("mcp-conversations-", ".json").apply {
                delete()
            },
        )
        val archiveServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            conversationStore = conversationStore,
        )
        val allowed = setOf("xiaoying_save_conversation")
        val request = JSONObject()
            .put("source", "Codex")
            .put("conversationId", "thread-1")
            .put("title", "Route archive planning")
            .put("participants", JSONArray().put("Codex"))
            .put("occurredAt", "2026-12-04T08:00:00Z")
            .put("summary", "Keep the route notes separate.")
            .put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "Archive this conversation."),
                    )
                    .put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "It will stay separate."),
                    ),
            )
            .put(
                "citationEntryIds",
                JSONArray().put("entry-1"),
            )

        val first = archiveServer.handle(
            rpc(
                11,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_save_conversation")
                    .put("arguments", request),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        val firstPayload = toolPayload(first)
        assertFalse(first.getJSONObject("result").getBoolean("isError"))
        assertEquals(2, firstPayload.getInt("messageCount"))
        assertEquals(1, firstPayload.getInt("citationCount"))
        assertEquals(1, conversationStore.list().size)

        val second = archiveServer.handle(
            rpc(
                12,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_save_conversation")
                    .put(
                        "arguments",
                        JSONObject(request.toString())
                            .put("title", "Updated archive title"),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        assertEquals(
            firstPayload.getString("id"),
            toolPayload(second).getString("id"),
        )
        assertEquals(1, conversationStore.list().size)
        assertEquals(
            "Updated archive title",
            conversationStore.list().single().title,
        )

        val invalidCitation = archiveServer.handle(
            rpc(
                13,
                "tools/call",
                JSONObject()
                    .put("name", "xiaoying_save_conversation")
                    .put(
                        "arguments",
                        JSONObject(request.toString())
                            .put(
                                "citationEntryIds",
                                JSONArray().put("missing-note"),
                            ),
                    ),
            ),
            allowedTools = allowed,
            clientId = "client-a",
            clientName = "Codex",
        )!!
        assertTrue(
            invalidCitation.getJSONObject("result")
                .getBoolean("isError"),
        )
        assertEquals(
            1,
            JSONObject()
                .put("items", JSONArray().put(entry))
                .getJSONArray("items")
                .length(),
        )
    }

    @Test
    fun archiveToolIsAbsentUntilExplicitlyAllowed() {
        val conversationStore = JournalAiConversationStore(
            File.createTempFile("mcp-conversations-hidden-", ".json")
                .apply { delete() },
        )
        val archiveServer = JournalMcpServer(
            timelineProvider = {
                JSONObject().put("items", JSONArray().put(entry))
            },
            calendarProvider = { JSONArray() },
            tasksProvider = { JSONArray() },
            version = "test",
            conversationStore = conversationStore,
        )
        val readTools = archiveServer.handle(
            rpc(14, "tools/list", JSONObject()),
        )!!.getJSONObject("result").getJSONArray("tools")
        val readNames = (0 until readTools.length()).map {
            readTools.getJSONObject(it).getString("name")
        }

        assertFalse("xiaoying_save_conversation" in readNames)
    }

    private fun toolPayload(response: JSONObject): JSONObject {
        val content = response.getJSONObject("result")
            .getJSONArray("content")
        return JSONObject(content.getJSONObject(0).getString("text"))
    }

    private fun rpc(
        id: Int,
        method: String,
        params: JSONObject,
    ): JSONObject = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", id)
        .put("method", method)
        .put("params", params)
}
