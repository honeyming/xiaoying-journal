package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMutationContractTest {
    @Test
    fun everyWriteResultCarriesAReviewableMutationContract() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "calendar-1",
                "create_calendar_event",
                JSONObject()
                    .put("date", "2026-12-05")
                    .put("text", "晚上请客"),
            ),
        )

        val decorated = YingMutationContract.decorate(
            validated,
            JSONObject().put("staged", true),
        )
        val mutation = decorated.getJSONObject("mutation")

        assertEquals("calendar-1", mutation.getString("callId"))
        assertEquals("create_calendar_event", mutation.getString("tool"))
        assertEquals("NOTE_MUTATION", mutation.getString("effect"))
        assertEquals("calendar", mutation.getString("writableScope"))
        assertTrue(mutation.getJSONArray("targets").length() > 0)
        assertTrue(mutation.getString("preview").isNotBlank())
        assertTrue(mutation.getString("beforeDigest").isNotBlank())
        assertTrue(mutation.getString("afterDigest").isNotBlank())
        assertTrue(mutation.getString("undoKind").isNotBlank())
        assertTrue(mutation.has("undoData"))
        assertTrue(mutation.getBoolean("requiresConfirmation"))
        assertFalse(mutation.getBoolean("applied"))
        assertTrue(mutation.has("createdAt"))
        assertTrue(mutation.has("idempotencyKey"))
        assertTrue(mutation.has("confirmationExpiresAt"))
    }

    @Test
    fun groupsStagedResultsIntoOneReviewableChangeSet() {
        val staged = YingMutationContract.decorate(
            YingToolRegistry.validate(
                YingToolCall(
                    "calendar-1",
                    "create_calendar_event",
                    JSONObject()
                        .put("date", "2026-12-05")
                        .put("text", "晚上请客"),
                ),
            ),
            JSONObject().put("staged", true),
        )
        val applied = YingMutationContract.decorate(
            YingToolRegistry.validate(
                YingToolCall(
                    "write-1",
                    "workspace_write_text",
                    JSONObject()
                        .put("path", "notes/a.md")
                        .put("text", "after"),
                ),
            ),
            JSONObject()
                .put("applied", true)
                .put("path", "notes/a.md"),
        )

        val changeSet = YingMutationContract.changeSet(
            JSONArray().put(staged).put(applied),
        )

        assertEquals("needs_confirmation", changeSet.getString("status"))
        assertEquals(2, changeSet.getJSONArray("items").length())
        assertEquals(
            "pending_confirmation",
            changeSet.getJSONArray("items")
                .getJSONObject(0)
                .getString("status"),
        )
        assertEquals(
            "applied",
            changeSet.getJSONArray("items")
                .getJSONObject(1)
                .getString("status"),
        )
        assertEquals(0, changeSet.getInt("pendingCount"))
        assertEquals(1, changeSet.getInt("pendingConfirmationCount"))
        assertEquals(1, changeSet.getInt("appliedCount"))
    }

    @Test
    fun workspaceTextWriteCanBeUndoneWithoutChangingOtherFiles() {
        val root = createTempDir("ying-mutation-undo")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/keep.md", "untouched")
            workspace.writeText("notes/a.md", "before")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "write-1",
                    "workspace_write_text",
                    JSONObject()
                        .put("path", "notes/a.md")
                        .put("text", "after"),
                ),
            )

            val executed = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                executed,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("workspace_text", mutation.getString("undoKind"))
            assertNotEquals(
                mutation.getString("beforeDigest"),
                mutation.getString("afterDigest"),
            )
            assertEquals("after", workspace.readText("notes/a.md"))

            tools.undoMutation(mutation.getJSONObject("undoData"))

            assertEquals("before", workspace.readText("notes/a.md"))
            assertEquals("untouched", workspace.readText("notes/keep.md"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun workspaceTextUndoRefusesToOverwriteANewerEdit() {
        val root = createTempDir("ying-mutation-conflict")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/a.md", "before")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "write-2",
                    "workspace_write_text",
                    JSONObject()
                        .put("path", "notes/a.md")
                        .put("text", "after"),
                ),
            )
            val executed = tools.executeUndoable(validated)
            val undoData = YingMutationContract.decorate(
                validated,
                executed,
            ).getJSONObject("mutation").getJSONObject("undoData")
            workspace.writeText("notes/a.md", "newer manual edit")

            assertThrows(IllegalStateException::class.java) {
                tools.undoMutation(undoData)
            }
            assertEquals(
                "newer manual edit",
                workspace.readText("notes/a.md"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun largeWorkspaceTextWriteDoesNotEmbedAnUndoCopy() {
        val root = createTempDir("ying-mutation-large")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "write-large",
                    "workspace_write_text",
                    JSONObject()
                        .put("path", "notes/large.txt")
                        .put("text", "x".repeat(1_048_577)),
                ),
            )

            val mutation = YingMutationContract.decorate(
                validated,
                tools.executeUndoable(validated),
            ).getJSONObject("mutation")

            assertFalse(mutation.getBoolean("reversible"))
            assertEquals("none", mutation.getString("undoKind"))
            assertTrue(mutation.get("undoData") === JSONObject.NULL)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun fileArtifactUndoRestoresOverwrittenFileAndRemovesNewFile() {
        val root = createTempDir("ying-artifact-undo")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("documents/report.html", "old report")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "artifact-1",
                    "spreadsheet_report",
                    JSONObject()
                        .put("path", "documents/rides.xlsx")
                        .put(
                            "pathOut",
                            "documents/report.html",
                        ),
                ),
            )

            val result = tools.executeFileMutation(
                listOf(
                    "documents/report.html",
                    "documents/new.html",
                ),
            ) {
                workspace.writeText(
                    "documents/report.html",
                    "new report",
                )
                workspace.writeText(
                    "documents/new.html",
                    "new file",
                )
                JSONObject()
                    .put("reportPath", "documents/report.html")
                    .put("newPath", "documents/new.html")
            }
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            tools.undoMutation(mutation.getJSONObject("undoData"))

            assertEquals(
                "old report",
                workspace.readText("documents/report.html"),
            )
            assertFalse(
                workspace.canonicalFile("documents/new.html").exists(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun documentToolsDeclareTheirWritableWorkspaceTargets() {
        val report = YingToolRegistry.validate(
            YingToolCall(
                "report-1",
                "spreadsheet_report",
                JSONObject()
                    .put("path", "documents/rides.xlsx")
                    .put("pathOut", "reports/rides.html"),
            ),
        )
        val update = YingToolRegistry.validate(
            YingToolCall(
                "sheet-1",
                "spreadsheet_update",
                JSONObject().put("path", "documents/rides.xlsx"),
            ),
        )
        val mindMap = YingToolRegistry.validate(
            YingToolCall(
                "map-1",
                "mind_map_create",
                JSONObject()
                    .put("title", "Ride")
                    .put("outline", "- River")
                    .put("path", "maps/ride"),
            ),
        )
        val mindMapUpdate = YingToolRegistry.validate(
            YingToolCall(
                "map-update-1",
                "mind_map_update",
                JSONObject()
                    .put("path", "maps/ride.html")
                    .put("expectedRevision", "revision-1")
                    .put(
                        "operations",
                        org.json.JSONArray().put(
                            JSONObject()
                                .put("action", "rename")
                                .put("nodeId", "n1")
                                .put("text", "Riverbank"),
                        ),
                    ),
            ),
        )

        assertEquals(
            listOf("reports/rides.html"),
            YingDocumentTools.mutationTargets(report),
        )
        assertEquals(
            listOf("documents/rides.xlsx"),
            YingDocumentTools.mutationTargets(update),
        )
        assertEquals(
            listOf(
                "maps/ride.map.json",
                "maps/ride.md",
                "maps/ride.html",
            ),
            YingDocumentTools.mutationTargets(mindMap),
        )
        assertEquals(
            listOf(
                "maps/ride.map.json",
                "maps/ride.md",
                "maps/ride.html",
            ),
            YingDocumentTools.mutationTargets(mindMapUpdate),
        )
    }

    @Test
    fun personalContextUpdateCanBeUndone() {
        val root = createTempDir("ying-personal-undo")
        try {
            val personal = YingPersonalContextStore(root)
            val tools = YingExtensionTools(personal = personal)
            val before = personal.identity()
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "identity-1",
                    "identity_update",
                    JSONObject().put("text", "A newer phone copilot."),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("personal_context", mutation.getString("undoKind"))
            tools.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(before, personal.identity())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun experienceRuleCreationCanBeUndone() {
        val root = createTempDir("ying-experience-undo")
        try {
            val personal = YingPersonalContextStore(root)
            val tools = YingExtensionTools(personal = personal)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "rule-1",
                    "experience_remember",
                    JSONObject()
                        .put("text", "Use route evidence.")
                        .put(
                            "taskTypes",
                            org.json.JSONArray().put("travel"),
                        ),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertEquals(1, personal.experienceRules().length())
            assertTrue(mutation.getBoolean("reversible"))
            assertEquals(
                "experience_rules",
                mutation.getString("undoKind"),
            )
            tools.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(0, personal.experienceRules().length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun memoryForgetCanBeUndone() {
        val root = createTempDir("ying-memory-undo")
        try {
            val personal = YingPersonalContextStore(root)
            val tools = YingExtensionTools(personal = personal)
            val memory = personal.remember(
                "fact",
                "Uses a Test Phone.",
            )
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "memory-1",
                    "memory_forget",
                    JSONObject().put(
                        "id",
                        memory.getString("id"),
                    ),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertEquals(0, personal.list().length())
            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("memory", mutation.getString("undoKind"))
            tools.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(1, personal.list().length())
            assertEquals(
                "Uses a Test Phone.",
                personal.list().getJSONObject(0).getString("text"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun standaloneReminderIsExplicitlyNonReversible() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "reminder-1",
                "create_reminder",
                JSONObject()
                    .put("text", "取快递")
                    .put("dueAt", "2026-12-06T18:00:00+08:00"),
            ),
        )

        val mutation = YingMutationContract.decorate(
            validated,
            JSONObject().put("staged", true),
        ).getJSONObject("mutation")

        assertFalse(mutation.getBoolean("reversible"))
        assertEquals("none", mutation.getString("undoKind"))
        assertTrue(mutation.getBoolean("requiresConfirmation"))
    }

    @Test
    fun knowledgeCollectionRenameCanBeUndone() {
        val root = createTempDir("ying-knowledge-collection-undo")
        try {
            val knowledge = YingKnowledgeStore(root)
            knowledge.createCollection("Rides", "Keep route names.")
            val tools = YingExtensionTools(knowledge = knowledge)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "knowledge-rename",
                    "knowledge_rename_collection",
                    JSONObject()
                        .put("collectionId", "rides")
                        .put("name", "Motorcycle rides"),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("extension_state", mutation.getString("undoKind"))
            assertEquals(
                "Motorcycle rides",
                collection(knowledge, "rides").getString("name"),
            )

            tools.undoMutation(mutation.getJSONObject("undoData"))

            val restored = collection(knowledge, "rides")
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
    fun knowledgeSourceRemovalCanBeUndone() {
        val root = createTempDir("ying-knowledge-source-undo")
        try {
            val knowledge = YingKnowledgeStore(root)
            val ingested = knowledge.ingest(
                title = "River route",
                path = "notes/river.md",
                mimeType = "text/markdown",
                text = "Ride along the real river road.",
            )
            val sourceId = ingested
                .getJSONObject("source")
                .getString("id")
            val tools = YingExtensionTools(knowledge = knowledge)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "knowledge-remove",
                    "knowledge_remove",
                    JSONObject().put("sourceId", sourceId),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertEquals(0, knowledge.list().length())
            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("extension_state", mutation.getString("undoKind"))

            tools.undoMutation(mutation.getJSONObject("undoData"))

            assertEquals(1, knowledge.list().length())
            assertEquals(
                "Ride along the real river road.",
                knowledge.read(sourceId).getString("text"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun skillEnablementCanBeUndone() {
        val root = createTempDir("ying-skill-state-undo")
        try {
            val skills = YingSkillStore(root)
            skills.install(skillBundle("editor").toString())
            skills.setEnabled("editor", false)
            val tools = YingExtensionTools(skills = skills)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "skill-enable",
                    "skill_enable",
                    JSONObject().put("id", "editor"),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("extension_state", mutation.getString("undoKind"))
            assertTrue(skillEnabled(skills, "editor"))

            tools.undoMutation(mutation.getJSONObject("undoData"))

            assertFalse(skillEnabled(skills, "editor"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun failedSkillInstallRestoresPreviousIndex() {
        val root = createTempDir("ying-skill-install-rollback")
        try {
            val skills = YingSkillStore(root)
            val bundleFile = root.resolve("skills/editor.json")
            bundleFile.mkdirs()
            val tools = YingExtensionTools(skills = skills)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "skill-install-fail",
                    "skill_install",
                    JSONObject().put(
                        "bundle",
                        skillBundle("editor"),
                    ),
                ),
            )

            assertThrows(Exception::class.java) {
                tools.executeUndoable(validated)
            }
            assertEquals(0, skills.list().length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun failedKnowledgeIngestDoesNotLeaveANewSource() {
        val root = createTempDir("ying-knowledge-ingest-rollback")
        try {
            val knowledge = YingKnowledgeStore(root)
            root.resolve("knowledge/chunks.json").mkdirs()
            val tools = YingExtensionTools(knowledge = knowledge)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "knowledge-ingest-fail",
                    "knowledge_ingest",
                    JSONObject()
                        .put("path", "notes/route.md")
                        .put("mimeType", "text/markdown")
                        .put("collectionId", YingKnowledgeStore.DEFAULT_COLLECTION_ID),
                ),
            )

            assertThrows(Exception::class.java) {
                tools.executeUndoable(validated)
            }

            assertEquals(0, knowledge.list().length())
            assertEquals(emptyList<String>(), knowledge.sourceIds())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mcpEnablementCanBeUndone() {
        val root = createTempDir("ying-mcp-state-undo")
        try {
            val mcp = YingMcpStore(root)
            mcp.install(
                "Remote",
                "https://mcp.example.com/mcp",
                JSONObject().put("Authorization", "secret-token"),
                "Authenticate remote MCP requests.",
            )
            val tools = YingExtensionTools(mcpStore = mcp)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "mcp-disable",
                    "mcp_disable",
                    JSONObject().put("serverId", "remote"),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals("extension_state", mutation.getString("undoKind"))
            assertFalse(mcp.servers().first().enabled)

            tools.undoMutation(mutation.getJSONObject("undoData"))

            val restored = mcp.servers().first()
            assertTrue(restored.enabled)
            assertEquals(
                "secret-token",
                restored.headers.getString("Authorization"),
            )
            assertFalse(
                mutation.getJSONObject("undoData").toString()
                    .contains("secret-token"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun imageUiActionsAreExplicitNonReversibleExternalActions() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "image-edit",
                "image_edit",
                JSONObject().put("attachmentId", "image-1"),
            ),
        )
        val mutation = YingMutationContract.decorate(
            validated,
            JSONObject().put("staged", true),
        ).getJSONObject("mutation")

        assertEquals("EXTERNAL_ACTION", mutation.getString("effect"))
        assertTrue(mutation.getBoolean("requiresConfirmation"))
        assertFalse(mutation.getBoolean("reversible"))
        assertEquals("none", mutation.getString("undoKind"))
    }

    @Test
    fun workspaceTerminalFileMutationCanBeUndone() {
        val root = createTempDir("ying-terminal-mutation-undo")
        try {
            val workspace = YingWorkspaceStore(root)
            val tools = YingWorkspaceTools(workspace)
            workspace.writeText("notes/source.md", "keep me")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "terminal-copy",
                    "workspace_terminal",
                    JSONObject().put(
                        "command",
                        "cp notes/source.md notes/copy.md",
                    ),
                ),
            )

            val result = tools.executeUndoable(validated)
            val mutation = YingMutationContract.decorate(
                validated,
                result,
            ).getJSONObject("mutation")

            assertTrue(mutation.getBoolean("reversible"))
            assertEquals(
                "workspace_created_path",
                mutation.getString("undoKind"),
            )
            assertEquals(
                "keep me",
                workspace.readText("notes/copy.md"),
            )

            tools.undoMutation(mutation.getJSONObject("undoData"))

            assertFalse(
                workspace.canonicalFile("notes/copy.md").exists(),
            )
            assertEquals(
                "keep me",
                workspace.readText("notes/source.md"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun skillBundle(id: String): JSONObject =
        JSONObject()
            .put("id", id)
            .put("version", "1")
            .put("title", "Editor")
            .put("instructions", "Keep paragraphs concise.")
            .put("allowedTools", org.json.JSONArray())

    private fun skillEnabled(
        store: YingSkillStore,
        id: String,
    ): Boolean {
        val items = store.list()
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            if (item.getString("id") == id) {
                return item.getBoolean("enabled")
            }
        }
        return false
    }

    private fun collection(
        store: YingKnowledgeStore,
        id: String,
    ): JSONObject {
        val items = store.listCollections()
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            if (item.getString("id") == id) return item
        }
        throw AssertionError("Missing collection $id")
    }

    private fun createTempDir(prefix: String): File =
        kotlin.io.path.createTempDirectory(prefix).toFile()
}
