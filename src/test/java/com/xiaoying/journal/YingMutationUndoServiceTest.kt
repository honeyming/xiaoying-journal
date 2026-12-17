package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMutationUndoServiceTest {
    @Test
    fun undoRemovesADocumentCreatedThroughYing() {
        val root = createTempDir("ying-undo-document")
        try {
            val workspace = YingWorkspaceStore(root)
            val workspaceTools = YingWorkspaceTools(workspace)
            val documentTools = YingDocumentTools(
                workspace,
                mutationTools = workspaceTools,
            )
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "document-create",
                    "document_create",
                    JSONObject()
                        .put("format", "docx")
                        .put("path", "documents/undo.docx")
                        .put("title", "Undo")
                        .put("body", "Created by Ying."),
                ),
            )
            val result = YingMutationContract.decorate(
                validated,
                documentTools.executeUndoable(validated),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(1, result)),
            )

            assertTrue(
                workspace.canonicalFile("documents/undo.docx").isFile,
            )
            val undone = YingMutationUndoService(
                runStore,
                workspaceTools,
            ).undoOne("run-1", "document-create")

            assertTrue(undone.getBoolean("ok"))
            assertFalse(
                workspace.canonicalFile("documents/undo.docx").exists(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunRestoresAppliedMutationsInReverseOrder() {
        val root = createTempDir("ying-undo-run")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/a.md", "a-before")
            workspace.writeText("notes/b.md", "b-before")
            val first = mutationResult(
                tools,
                "c1",
                "notes/a.md",
                "a-after",
            )
            val second = mutationResult(
                tools,
                "c2",
                "notes/b.md",
                "b-after",
            )
            val runStore = FakeUndoRunStore(
                JSONArray()
                    .put(event(1, first))
                    .put(event(2, second)),
            )

            val result = YingMutationUndoService(
                runStore,
                tools,
            ).undoRun("run-1")

            assertTrue(result.getBoolean("ok"))
            assertEquals(2, result.getInt("undone"))
            assertEquals("a-before", workspace.readText("notes/a.md"))
            assertEquals("b-before", workspace.readText("notes/b.md"))
            assertEquals(listOf(2L, 1L), runStore.markedUndone)
            assertEquals(
                2,
                runStore.changeSets.last().getInt("undoneCount"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunStopsBeforeEarlierChangesWhenLatestEditConflicts() {
        val root = createTempDir("ying-undo-conflict")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/a.md", "a-before")
            workspace.writeText("notes/b.md", "b-before")
            val first = mutationResult(
                tools,
                "c1",
                "notes/a.md",
                "a-after",
            )
            val second = mutationResult(
                tools,
                "c2",
                "notes/b.md",
                "b-after",
            )
            workspace.writeText("notes/b.md", "newer manual edit")
            val runStore = FakeUndoRunStore(
                JSONArray()
                    .put(event(1, first))
                    .put(event(2, second)),
            )

            val result = YingMutationUndoService(
                runStore,
                tools,
            ).undoRun("run-1")

            assertFalse(result.getBoolean("ok"))
            assertEquals(0, result.getInt("undone"))
            assertEquals("a-after", workspace.readText("notes/a.md"))
            assertEquals(
                "newer manual edit",
                workspace.readText("notes/b.md"),
            )
            assertTrue(result.getString("error").contains("changed"))
            assertEquals(emptyList<Long>(), runStore.markedUndone)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunReversesWorkspaceDirectoryCopyAndMove() {
        val root = createTempDir("ying-undo-files")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("source.txt", "source")
            val mkdir = executeMutation(
                tools,
                "c1",
                "workspace_mkdir",
                JSONObject().put("path", "empty"),
            )
            val copy = executeMutation(
                tools,
                "c2",
                "workspace_copy",
                JSONObject()
                    .put("sourcePath", "source.txt")
                    .put("destinationPath", "copied.txt"),
            )
            val move = executeMutation(
                tools,
                "c3",
                "workspace_move",
                JSONObject()
                    .put("sourcePath", "source.txt")
                    .put("destinationPath", "moved.txt"),
            )
            val runStore = FakeUndoRunStore(
                JSONArray()
                    .put(event(1, mkdir))
                    .put(event(2, copy))
                    .put(event(3, move)),
            )

            val result = YingMutationUndoService(
                runStore,
                tools,
            ).undoRun("run-files")

            assertTrue(result.getBoolean("ok"))
            assertEquals(3, result.getInt("undone"))
            assertEquals("source", workspace.readText("source.txt"))
            assertFalse(workspace.canonicalFile("copied.txt").exists())
            assertFalse(workspace.canonicalFile("moved.txt").exists())
            assertFalse(workspace.canonicalFile("empty").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunRestoresADeletedSmallFile() {
        val root = createTempDir("ying-undo-delete")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/delete-me.md", "restore me")
            val deleted = executeMutation(
                tools,
                "delete-1",
                "workspace_delete",
                JSONObject().put("path", "notes/delete-me.md"),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(1, deleted)),
            )

            val result = YingMutationUndoService(
                runStore,
                tools,
            ).undoRun("run-delete")

            assertTrue(result.getBoolean("ok"))
            assertEquals(
                "restore me",
                workspace.readText("notes/delete-me.md"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunRestoresPersonalContext() {
        val root = createTempDir("ying-undo-personal")
        try {
            val workspace = YingWorkspaceStore(root.resolve("workspace"))
            val workspaceTools = YingWorkspaceTools(workspace)
            val personal = YingPersonalContextStore(root.resolve("runtime"))
            val extensionTools = YingExtensionTools(personal = personal)
            val before = personal.profile()
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "profile-1",
                    "profile_update",
                    JSONObject().put("text", "New profile"),
                ),
            )
            val result = YingMutationContract.decorate(
                validated,
                extensionTools.executeUndoable(validated),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(1, result)),
            )

            val undone = YingMutationUndoService(
                runStore,
                workspaceTools,
                extensionTools,
            ).undoRun("run-personal")

            assertTrue(undone.getBoolean("ok"))
            assertEquals(before, personal.profile())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoRunRestoresKnowledgeAfterStoresAreRecreated() {
        val root = createTempDir("ying-undo-knowledge-restart")
        try {
            val workspace = YingWorkspaceStore(root.resolve("workspace"))
            val workspaceTools = YingWorkspaceTools(workspace)
            val beforeRoot = root.resolve("runtime")
            val knowledge = YingKnowledgeStore(beforeRoot)
            knowledge.createCollection("Rides", "Keep route names.")
            val tools = YingExtensionTools(knowledge = knowledge)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "knowledge-rename",
                    "knowledge_rename_collection",
                    JSONObject()
                        .put("collectionId", "rides")
                        .put("name", "Trips"),
                ),
            )
            val result = YingMutationContract.decorate(
                validated,
                tools.executeUndoable(validated),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(1, result)),
            )

            val reopenedKnowledge = YingKnowledgeStore(beforeRoot)
            val reopenedTools = YingExtensionTools(
                knowledge = reopenedKnowledge,
            )
            val undone = YingMutationUndoService(
                runStore,
                workspaceTools,
                reopenedTools,
            ).undoRun("run-knowledge-restart")

            assertTrue(undone.getBoolean("ok"))
            val restored = reopenedKnowledge.listCollections()
                .let { collections ->
                    (0 until collections.length())
                        .map { collections.getJSONObject(it) }
                        .first { it.getString("id") == "rides" }
                }
            assertEquals("Rides", restored.getString("name"))
            assertEquals(
                "Keep route names.",
                restored.getString("instructions"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun dangerousWorkspaceDeleteWaitsForExplicitConfirmation() {
        val root = createTempDir("ying-danger-confirm")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/delete-me.md", "keep")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "delete-danger",
                    "workspace_delete",
                    JSONObject().put("path", "notes/delete-me.md"),
                ),
            )
            val staged = YingMutationContract.decorate(
                validated,
                JSONObject()
                    .put("staged", true)
                    .put("tool", validated.call.tool)
                    .put("effect", validated.effect.name)
                    .put(
                        "arguments",
                        JSONObject(validated.call.arguments.toString()),
                    ),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(7, staged)),
            )
            val service = YingMutationUndoService(runStore, tools)

            val applied = service.applyDangerous("run-danger", "delete-danger")

            assertTrue(applied.getBoolean("ok"))
            assertFalse(workspace.canonicalFile("notes/delete-me.md").exists())
            assertEquals(listOf(7L), runStore.markedApplied)
            assertTrue(
                applied.getJSONObject("result")
                    .getJSONObject("mutation")
                    .getBoolean("applied"),
            )
            assertEquals(
                "applied",
                runStore.changeSets.last().getString("status"),
            )

            val repeated = service.applyDangerous(
                "run-danger",
                "delete-danger",
            )
            assertFalse(repeated.getBoolean("ok"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun expiredDangerousConfirmationIsRejected() {
        val root = createTempDir("ying-danger-expired")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/delete-me.md", "keep")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "delete-expired",
                    "workspace_delete",
                    JSONObject().put("path", "notes/delete-me.md"),
                ),
            )
            val staged = YingMutationContract.decorate(
                validated,
                JSONObject()
                    .put("staged", true)
                    .put("tool", validated.call.tool)
                    .put("effect", validated.effect.name)
                    .put(
                        "arguments",
                        JSONObject(validated.call.arguments.toString()),
                    ),
            )
            staged.getJSONObject("mutation")
                .put("confirmationExpiresAt", 10L)
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(9, staged)),
            )
            val service = YingMutationUndoService(
                runStore,
                tools,
                clock = { 20L },
            )

            val applied = service.applyDangerous(
                "run-expired",
                "delete-expired",
            )

            assertFalse(applied.getBoolean("ok"))
            assertTrue(workspace.canonicalFile("notes/delete-me.md").isFile)
            assertEquals(listOf(9L), runStore.markedRejected)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun skipsOnePendingDangerousMutationWithoutApplyingIt() {
        val root = createTempDir("ying-skip-one")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/keep.md", "keep")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "delete-skip",
                    "workspace_delete",
                    JSONObject().put("path", "notes/keep.md"),
                ),
            )
            val staged = YingMutationContract.decorate(
                validated,
                JSONObject()
                    .put("staged", true)
                    .put("tool", validated.call.tool)
                    .put("effect", validated.effect.name)
                    .put(
                        "arguments",
                        JSONObject(validated.call.arguments.toString()),
                    ),
            )
            val runStore = FakeUndoRunStore(
                JSONArray().put(event(10, staged)),
            )
            val service = YingMutationUndoService(runStore, tools)

            val skipped = service.skipOne("run-skip", "delete-skip")

            assertTrue(skipped.getBoolean("ok"))
            assertEquals(1, skipped.getInt("skipped"))
            assertTrue(workspace.canonicalFile("notes/keep.md").isFile)
            assertEquals(listOf(10L), runStore.markedRejected)
            assertEquals(
                "skipped",
                runStore.resultMutation(10).getString("status"),
            )
            assertEquals(
                "skipped",
                runStore.changeSets.last().getString("status"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun skipsAllPendingMutationsAsOneBatch() {
        val root = createTempDir("ying-skip-run")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/a.md", "a")
            workspace.writeText("notes/b.md", "b")
            val first = YingMutationContract.decorate(
                YingToolRegistry.validate(
                    YingToolCall(
                        "skip-a",
                        "workspace_delete",
                        JSONObject().put("path", "notes/a.md"),
                    ),
                ),
                JSONObject().put("staged", true),
            )
            val second = YingMutationContract.decorate(
                YingToolRegistry.validate(
                    YingToolCall(
                        "skip-b",
                        "workspace_delete",
                        JSONObject().put("path", "notes/b.md"),
                    ),
                ),
                JSONObject().put("staged", true),
            )
            val runStore = FakeUndoRunStore(
                JSONArray()
                    .put(event(11, first))
                    .put(event(12, second)),
            )
            val service = YingMutationUndoService(runStore, tools)

            val skipped = service.skipRun("run-skip-all")

            assertTrue(skipped.getBoolean("ok"))
            assertEquals(2, skipped.getInt("skipped"))
            assertTrue(workspace.canonicalFile("notes/a.md").isFile)
            assertTrue(workspace.canonicalFile("notes/b.md").isFile)
            assertEquals(listOf(11L, 12L), runStore.markedRejected)
            assertEquals(
                "skipped",
                runStore.changeSets.last().getString("status"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun mutationResult(
        tools: YingWorkspaceTools,
        callId: String,
        path: String,
        text: String,
    ): JSONObject {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                callId,
                "workspace_write_text",
                JSONObject()
                    .put("path", path)
                    .put("text", text),
            ),
        )
        return YingMutationContract.decorate(
            validated,
            tools.executeUndoable(validated),
        )
    }

    private fun executeMutation(
        tools: YingWorkspaceTools,
        callId: String,
        tool: String,
        arguments: JSONObject,
    ): JSONObject {
        val validated = YingToolRegistry.validate(
            YingToolCall(callId, tool, arguments),
        )
        return YingMutationContract.decorate(
            validated,
            tools.executeUndoable(validated),
        )
    }

    private fun event(
        id: Long,
        result: JSONObject,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("tool", result.getJSONObject("mutation").getString("tool"))
        .put("effect", "ARTIFACT")
        .put("arguments", JSONObject())
        .put("result", result)
        .put("createdAt", id)

    private fun createTempDir(prefix: String): File =
        kotlin.io.path.createTempDirectory(prefix).toFile()

    private class FakeUndoRunStore(
        private val events: JSONArray,
    ) : YingRunStore {
        val markedUndone = mutableListOf<Long>()
        val markedApplied = mutableListOf<Long>()
        val markedRejected = mutableListOf<Long>()
        val changeSets = mutableListOf<JSONObject>()

        override fun createSession(title: String, entryId: String): String =
            "session-1"

        override fun startRun(
            sessionId: String,
            request: String,
            contextJson: String,
        ): String = "run-1"

        override fun updateRunProgress(
            runId: String,
            provider: String,
            rounds: Int,
        ) = Unit

        override fun finishRun(
            runId: String,
            status: String,
            resultJson: String,
        ) = Unit

        override fun appendToolEvent(
            runId: String,
            toolName: String,
            effect: String,
            argsJson: String,
            resultJson: String,
        ): Long = 0L

        override fun listSessions(): JSONArray = JSONArray()

        override fun listRuns(sessionId: String): JSONArray = JSONArray()

        override fun listSessionDetails(sessionId: String): JSONObject =
            JSONObject()

        override fun searchSessions(query: String, limit: Int): JSONArray =
            JSONArray()

        override fun listEvents(runId: String): JSONArray =
            JSONArray(events.toString())

        override fun hasRun(runId: String): Boolean = true

        override fun hasSession(sessionId: String): Boolean = true

        override fun recentConversation(
            sessionId: String,
            limit: Int,
        ): JSONArray = JSONArray()

        override fun deleteSession(sessionId: String) = Unit

        override fun deleteAllSessions() = Unit

        override fun markToolEventUndone(
            eventId: Long,
            resultJson: String,
        ) {
            JSONObject(resultJson)
            markedUndone += eventId
            updateEvent(eventId, resultJson)
        }

        override fun markToolEventApplied(
            eventId: Long,
            resultJson: String,
        ) {
            JSONObject(resultJson)
            markedApplied += eventId
            updateEvent(eventId, resultJson)
        }

        override fun markToolEventRejected(
            eventId: Long,
            resultJson: String,
        ) {
            JSONObject(resultJson)
            markedRejected += eventId
            updateEvent(eventId, resultJson)
        }

        override fun updateRunChangeSet(
            runId: String,
            changeSet: JSONObject,
        ) {
            changeSets += JSONObject(changeSet.toString())
        }

        fun resultMutation(eventId: Long): JSONObject {
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                if (event.optLong("id") != eventId) continue
                return event.getJSONObject("result")
                    .getJSONObject("mutation")
            }
            throw AssertionError("Missing event $eventId")
        }

        private fun updateEvent(eventId: Long, resultJson: String) {
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                if (event.optLong("id") != eventId) continue
                event.put("result", JSONObject(resultJson))
                return
            }
        }
    }
}
