package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingToolRegistryTest {
    @Test
    fun acceptsKnownReadTool() {
        val call = YingToolCall(
            "c1",
            "search_notes",
            JSONObject().put("query", "青岚湖"),
        )

        val validated = YingToolRegistry.validate(call)

        assertEquals(YingToolEffect.READ, validated.effect)
    }

    @Test
    fun rejectsShellTool() {
        assertThrows(IllegalArgumentException::class.java) {
            YingToolRegistry.validate(
                YingToolCall("c1", "run_shell", JSONObject()),
            )
        }
    }

    @Test
    fun rejectsMissingRequiredField() {
        assertThrows(IllegalArgumentException::class.java) {
            YingToolRegistry.validate(
                YingToolCall("c1", "search_notes", JSONObject()),
            )
        }
    }

    @Test
    fun requiresPlanObject() {
        assertThrows(IllegalArgumentException::class.java) {
            YingToolRegistry.validate(
                YingToolCall(
                    "c1",
                    "stage_editor_plan",
                    JSONObject().put("plan", "not-an-object"),
                ),
            )
        }
    }

    @Test
    fun rejectsUnknownArguments() {
        assertThrows(IllegalArgumentException::class.java) {
            YingToolRegistry.validate(
                YingToolCall(
                    "c1",
                    "search_notes",
                    JSONObject()
                        .put("query", "青岚湖")
                        .put("command", "rm -rf"),
                ),
            )
        }
    }

    @Test
    fun describesToolArgumentsForTheModel() {
        val prompt = YingToolRegistry.promptDescription()

        assertTrue(prompt.contains("search_notes(query:a string"))
        assertTrue(prompt.contains("stage_editor_plan(plan:an object"))
        assertTrue(prompt.contains("-> read"))
        assertTrue(prompt.contains("-> note_mutation"))
        assertTrue(prompt.contains("workspace_terminal(command:a string"))
        assertTrue(prompt.contains("skill_install(bundle:an object"))
        assertTrue(prompt.contains("mcp_refresh(serverId:a string"))
        assertTrue(prompt.contains("experience_update(text:a string"))
        assertTrue(
            prompt.contains(
                "experience_remember(text:a string",
            ),
        )
        assertTrue(
            prompt.contains(
                "experience_rule_update(id:a string",
            ),
        )
        assertTrue(
            prompt.contains(
                "experience_forget(id:a string",
            ),
        )
    }

    @Test
    fun exposesWorkflowTemplatesOutsideTelegram() {
        val save = YingToolRegistry.validate(
            YingToolCall(
                "workflow-save",
                "workflow_save",
                JSONObject().put("workflow", JSONObject()),
            ),
        )
        val prompt = YingToolRegistry.promptDescription(
            source = "timeline",
        )

        assertEquals(YingToolEffect.ARTIFACT, save.effect)
        assertTrue(prompt.contains("workflow_list()"))
        assertTrue(prompt.contains("workflow_save(workflow:an object"))
        assertTrue(prompt.contains("workflow_run(workflowId:a string"))
    }

    @Test
    fun acceptsWorkspaceTerminalAndBooleanArguments() {
        val terminal = YingToolRegistry.validate(
            YingToolCall(
                "c1",
                "workspace_terminal",
                JSONObject().put("command", "find . notes"),
            ),
        )
        val append = YingToolRegistry.validate(
            YingToolCall(
                "c2",
                "workspace_write_text",
                JSONObject()
                    .put("path", "notes/a.md")
                    .put("text", "more")
                    .put("append", true),
            ),
        )

        assertEquals(YingToolEffect.DANGEROUS, terminal.effect)
        assertEquals(YingToolEffect.ARTIFACT, append.effect)
    }

    @Test
    fun acceptsMarkdownExportForTheCurrentPost() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "export-md",
                "export_markdown",
                JSONObject().put("entryId", "entry-1"),
            ),
        )

        assertEquals(YingToolEffect.ARTIFACT, validated.effect)
        assertTrue(
            YingToolRegistry.promptDescription()
                .contains("export_markdown(entryId:a string"),
        )
    }

    @Test
    fun acceptsStructuredDocumentArtifacts() {
        val extract = YingToolRegistry.validate(
            YingToolCall(
                "document-extract",
                "document_extract",
                JSONObject()
                    .put("path", "documents/scan.pdf")
                    .put("maxChars", 20000),
            ),
        )
        val preview = YingToolRegistry.validate(
            YingToolCall(
                "document-preview",
                "document_preview",
                JSONObject()
                    .put("title", "周报")
                    .put("body", "本周完成情况")
                    .put("template", "report")
                    .put("style", "quiet"),
            ),
        )
        val read = YingToolRegistry.validate(
            YingToolCall(
                "sheet-read",
                "spreadsheet_read",
                JSONObject().put("path", "documents/rides.xlsx"),
            ),
        )
        val update = YingToolRegistry.validate(
            YingToolCall(
                "sheet-update",
                "spreadsheet_update",
                JSONObject()
                    .put("path", "documents/rides.xlsx")
                    .put(
                        "updates",
                        org.json.JSONArray().put(
                            JSONObject()
                                .put("cell", "B2")
                                .put("value", "24 km"),
                        ),
                    ),
            ),
        )
        val mindMap = YingToolRegistry.validate(
            YingToolCall(
                "mind-map",
                "mind_map_create",
                JSONObject()
                    .put("title", "Ride")
                    .put("outline", "- River"),
            ),
        )
        val mindMapRead = YingToolRegistry.validate(
            YingToolCall(
                "mind-map-read",
                "mind_map_read",
                JSONObject().put("path", "maps/ride"),
            ),
        )
        val mindMapUpdate = YingToolRegistry.validate(
            YingToolCall(
                "mind-map-update",
                "mind_map_update",
                JSONObject()
                    .put("path", "maps/ride")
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

        assertEquals(YingToolEffect.READ, extract.effect)
        assertEquals(YingToolEffect.READ, preview.effect)
        assertEquals(YingToolEffect.READ, read.effect)
        assertEquals(YingToolEffect.ARTIFACT, update.effect)
        assertEquals(YingToolEffect.ARTIFACT, mindMap.effect)
        assertEquals(YingToolEffect.READ, mindMapRead.effect)
        assertEquals(YingToolEffect.ARTIFACT, mindMapUpdate.effect)
        val prompt = YingToolRegistry.promptDescription()
        assertTrue(prompt.contains("document_extract(path:a string"))
        assertTrue(prompt.contains("document_preview(title:a string"))
        assertTrue(prompt.contains("document_create(format:a string"))
        assertTrue(prompt.contains("spreadsheet_read(path:a string"))
        assertTrue(prompt.contains("spreadsheet_update(path:a string"))
        assertTrue(prompt.contains("spreadsheet_report(path:a string"))
        assertTrue(prompt.contains("mind_map_create(title:a string"))
        assertTrue(prompt.contains("mind_map_read(path:a string"))
        assertTrue(prompt.contains("mind_map_update(path:a string"))
    }

    @Test
    fun focusesTheToolPromptForStructuredDocumentTasks() {
        val prompt = YingToolRegistry.promptDescription(
            "读取 XLSX 表格并导出 HTML 报告和思维导图",
        )

        assertTrue(prompt.contains("document_create(format:a string"))
        assertTrue(prompt.contains("spreadsheet_read(path:a string"))
        assertTrue(prompt.contains("spreadsheet_update(path:a string"))
        assertTrue(prompt.contains("spreadsheet_report(path:a string"))
        assertTrue(prompt.contains("mind_map_create(title:a string"))
        assertTrue(prompt.contains("mind_map_read(path:a string"))
        assertTrue(prompt.contains("mind_map_update(path:a string"))
        assertFalse(prompt.contains("skill_install(bundle:an object"))
        assertFalse(prompt.contains("mcp_install(server:an object"))
        assertFalse(prompt.contains("image_sticker(attachmentId:a string"))
    }

    @Test
    fun acceptsAnAgentCreatedJournalDraft() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "new-note",
                "stage_new_note",
                JSONObject()
                    .put("body", "A new journal draft.")
                    .put("tags", org.json.JSONArray().put("draft")),
            ),
        )

        assertEquals(YingToolEffect.NOTE_MUTATION, validated.effect)
    }

    @Test
    fun acceptsScreenshotTemplateReferenceCapture() {
        val validated = YingToolRegistry.validate(
            YingToolCall(
                "reference-1",
                "capture_style_reference",
                JSONObject()
                    .put("path", "/phone/cache/reference.jpg")
                    .put("requestedName", "Quiet card")
                    .put("scope", "component")
                    .put("autoSave", true),
            ),
        )

        assertEquals(YingToolEffect.ARTIFACT, validated.effect)
    }

    @Test
    fun doesNotExposePublishingWithoutARealPublishTarget() {
        assertFalse("stage_publish_note" in YingToolRegistry.tools())
    }
}
