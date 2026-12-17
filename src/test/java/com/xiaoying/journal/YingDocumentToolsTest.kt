package com.xiaoying.journal

import java.nio.file.Files
import java.util.zip.ZipFile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingDocumentToolsTest {
    @Test
    fun createsOfficePackagesWithRequiredParts() {
        val root = Files.createTempDirectory("ying-documents").toFile()
        val workspace = YingWorkspaceStore(root)
        val tools = YingDocumentTools(workspace)
        val requirements = mapOf(
            "docx" to listOf(
                "[Content_Types].xml",
                "word/document.xml",
            ),
            "xlsx" to listOf(
                "[Content_Types].xml",
                "xl/workbook.xml",
                "xl/worksheets/sheet1.xml",
            ),
            "pptx" to listOf(
                "[Content_Types].xml",
                "ppt/presentation.xml",
                "ppt/slides/slide1.xml",
                "ppt/slideMasters/slideMaster1.xml",
                "ppt/theme/theme1.xml",
            ),
        )

        requirements.forEach { (format, entries) ->
            val result = tools.execute(
                call(
                    JSONObject()
                        .put("format", format)
                        .put("path", "documents/test.$format")
                        .put("title", "小樱报告")
                        .put("body", "第一段\n第二段"),
                ),
            )
            val file = workspace.canonicalFile(
                result.getString("path"),
            )
            assertTrue(file.isFile)
            ZipFile(file).use { zip ->
                entries.forEach { entry ->
                    assertTrue("$format missing $entry", zip.getEntry(entry) != null)
                }
            }
        }
    }

    @Test
    fun usesTheAndroidPdfWriterAndRejectsWrongExtensions() {
        val root = Files.createTempDirectory("ying-pdf-documents").toFile()
        val workspace = YingWorkspaceStore(root)
        val tools = YingDocumentTools(
            workspace,
            pdfWriter = { document ->
                "${document.title}|${document.plainText}".toByteArray()
            },
        )

        val result = tools.execute(
            call(
                JSONObject()
                    .put("format", "pdf")
                    .put("path", "documents/report.pdf")
                    .put("title", "周报")
                    .put("body", "完成内容"),
            ),
        )

        assertEquals("pdf", result.getString("format"))
        assertEquals(
            "周报|完成内容",
            workspace.canonicalFile(
                result.getString("path"),
            ).readText(),
        )
        val mismatch = runCatching {
            tools.execute(
                call(
                    JSONObject()
                        .put("format", "pdf")
                        .put("path", "documents/report.docx")
                        .put("title", "周报")
                        .put("body", "完成内容"),
                ),
            )
        }
        assertTrue(mismatch.isFailure)
    }

    @Test
    fun extractsAWorkspaceDocumentThroughTheReadOnlyTool() {
        val root = Files.createTempDirectory("ying-document-extract").toFile()
        val workspace = YingWorkspaceStore(root)
        workspace.writeText(
            "documents/meeting.md",
            "# Meeting\n\nDecide the next route.",
        )
        val tools = YingDocumentTools(workspace)

        val result = tools.execute(
            YingValidatedToolCall(
                YingToolCall(
                    "extract",
                    "document_extract",
                    JSONObject().put("path", "documents/meeting.md"),
                ),
                YingToolEffect.READ,
            ),
        )

        assertEquals("documents/meeting.md", result.getString("path"))
        assertTrue(result.getString("text").contains("Decide the next route"))
        assertTrue(result.getJSONArray("blocks").length() >= 2)
    }

    @Test
    fun createsAnUndoableDocumentWhenYingChoosesThePath() {
        val root = Files.createTempDirectory("ying-default-document").toFile()
        val workspace = YingWorkspaceStore(root)
        val tools = YingDocumentTools(
            workspace,
            mutationTools = YingWorkspaceTools(workspace),
        )

        val result = tools.executeUndoable(
            call(
                JSONObject()
                    .put("format", "docx")
                    .put("title", "无路径文档")
                    .put("body", "由 Ying 选择本地路径。"),
            ),
        )

        assertTrue(result.getBoolean("_mutationReversible"))
        assertTrue(
            workspace.canonicalFile(result.getString("path")).isFile,
        )
        val undo = result.getJSONObject("_mutationUndoData")
        assertTrue(
            undo.getJSONArray("files")
                .getJSONObject(0)
                .getBoolean("existed")
                .not(),
        )
    }

    private fun call(arguments: JSONObject): YingValidatedToolCall =
        YingValidatedToolCall(
            YingToolCall(
                "document",
                "document_create",
                arguments,
            ),
            YingToolEffect.ARTIFACT,
        )
}
