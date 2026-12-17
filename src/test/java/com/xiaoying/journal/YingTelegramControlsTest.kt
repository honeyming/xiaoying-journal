package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTelegramControlsTest {
    @Test
    fun recordsApprovalAndUndoControlsForTheOwner() {
        val root = Files.createTempDirectory("ying-controls").toFile()
        try {
            val store = YingTelegramControlStore(
                File(root, "controls.json"),
            )
            val payload = JSONObject()
                .put("runId", "run-1")
                .put("sessionId", "telegram--1001")
                .put(
                    "result",
                    JSONObject().put(
                        "staged",
                        JSONArray()
                            .put(
                                staged(
                                    callId = "approval-call",
                                    tool = "create_task",
                                    effect = "NOTE_MUTATION",
                                    applied = false,
                                    reversible = true,
                                    requiresConfirmation = true,
                                    preview = "Create task: buy milk",
                                    undoKind = "staged",
                                ),
                            )
                            .put(
                                staged(
                                    callId = "undo-call",
                                    tool = "workspace_write_text",
                                    effect = "ARTIFACT",
                                    applied = true,
                                    reversible = true,
                                    requiresConfirmation = false,
                                    preview = "Update report.md",
                                    undoKind = "workspace_text",
                                ),
                            ),
                    ),
                )

            val actions = store.recordTerminal(payload)
            val text = YingTelegramControlFormatter.format(actions)

            assertEquals(2, actions.length())
            assertTrue(text.contains("/approve "))
            assertTrue(text.contains("/reject "))
            assertTrue(text.contains("/undo "))
            assertNotNull(store.latest("approve"))
            assertNotNull(store.latest("undo"))
            val latest = store.latest("approve")!!
            val controlId = latest.getString("id")
            store.markStatus(controlId, "approved")
            val persistedItems = store.list(20)
            val persisted = (0 until persistedItems.length())
                .map(persistedItems::getJSONObject)
                .first { it.getString("id") == controlId }
            assertEquals("approved", persisted.getString("status"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun parsesOwnerControlCommandsAndIgnoresOtherSlashCommands() {
        assertEquals(
            YingTelegramControlCommand("approve", "AB12CD"),
            YingTelegramControlCommandParser.parse(
                "/approve@JournalAgent_bot ab12cd",
            ),
        )
        assertEquals(
            "undo",
            YingTelegramControlCommandParser.parse("/undo")?.action,
        )
        assertEquals(
            null,
            YingTelegramControlCommandParser.parse("/status"),
        )
    }

    private fun staged(
        callId: String,
        tool: String,
        effect: String,
        applied: Boolean,
        reversible: Boolean,
        requiresConfirmation: Boolean,
        preview: String,
        undoKind: String,
    ): JSONObject = JSONObject().put(
        "mutation",
        JSONObject()
            .put("callId", callId)
            .put("tool", tool)
            .put("effect", effect)
            .put("applied", applied)
            .put("reversible", reversible)
            .put("requiresConfirmation", requiresConfirmation)
            .put("preview", preview)
            .put("undoKind", undoKind),
    )
}
