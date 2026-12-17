package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingStructuredDocumentToolsTest {
    @Test
    fun readsBoundedCellsFromAGeneratedWorkbook() {
        val fixture = fixture()
        val created = fixture.tools.execute(
            call(
                "document_create",
                JSONObject()
                    .put("format", "xlsx")
                    .put("path", "documents/rides.xlsx")
                    .put("title", "Rides")
                    .put("body", "Morning\n\nEvening"),
            ),
        )

        val sheet = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject()
                    .put("path", created.getString("path"))
                    .put("maxRows", 10),
            ),
        ).getJSONArray("sheets").getJSONObject(0)

        assertEquals("Overview", sheet.getString("name"))
        assertTrue(sheet.getJSONArray("rows").length() >= 6)
        assertEquals(
            "Rides",
            sheet.getJSONArray("rows")
                .getJSONArray(0)
                .getString(0),
        )
        val rows = sheet.getJSONArray("rows")
        assertTrue(
            (0 until rows.length()).any { index ->
                rows.getJSONArray(index).toString().contains("Evening")
            },
        )
    }

    @Test
    fun updatesCellsAndAppendsRowsWithoutLosingOtherParts() {
        val fixture = fixture()
        fixture.tools.execute(
            call(
                "document_create",
                JSONObject()
                    .put("format", "xlsx")
                    .put("path", "documents/rides.xlsx")
                    .put("title", "Rides")
                    .put("body", "Morning"),
            ),
        )

        val updated = fixture.tools.execute(
            call(
                "spreadsheet_update",
                JSONObject()
                    .put("path", "documents/rides.xlsx")
                    .put(
                        "updates",
                        JSONArray().put(
                            JSONObject()
                                .put("cell", "B2")
                                .put("value", "24 km"),
                        ),
                    )
                    .put(
                        "appendRows",
                        JSONArray().put(
                            JSONArray()
                                .put("Afternoon")
                                .put("18 km"),
                        ),
                    ),
            ),
        )

        assertEquals(1, updated.getInt("updatedCells"))
        assertEquals(1, updated.getInt("appendedRows"))
        val rows = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject().put("path", "documents/rides.xlsx"),
            ),
        ).getJSONArray("sheets")
            .getJSONObject(0)
            .getJSONArray("rows")
        assertEquals("24 km", rows.getJSONArray(1).getString(1))
        val appended = rows.getJSONArray(rows.length() - 1)
        assertEquals("Afternoon", appended.getString(0))
        assertEquals("18 km", appended.getString(1))
    }

    @Test
    fun readsQuotedCsvCellsAsAStructuredSheet() {
        val fixture = fixture()
        fixture.workspace.writeText(
            "documents/rides.csv",
            "route,note\nRiver,\"Bridge, north\"\n",
        )

        val rows = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject().put("path", "documents/rides.csv"),
            ),
        ).getJSONArray("sheets")
            .getJSONObject(0)
            .getJSONArray("rows")

        assertEquals("route", rows.getJSONArray(0).getString(0))
        assertEquals("Bridge, north", rows.getJSONArray(1).getString(1))
    }

    @Test
    fun exportsAnEscapedHtmlReportAndMindMapPair() {
        val fixture = fixture()
        fixture.tools.execute(
            call(
                "document_create",
                JSONObject()
                    .put("format", "xlsx")
                    .put("path", "documents/rides.xlsx")
                    .put("title", "Rides")
                    .put("body", "River <north>"),
            ),
        )

        val report = fixture.tools.execute(
            call(
                "spreadsheet_report",
                JSONObject()
                    .put("path", "documents/rides.xlsx")
                    .put("pathOut", "reports/rides.html")
                    .put("title", "Ride report"),
            ),
        )
        val reportHtml = fixture.workspace.readText(
            report.getString("path"),
        )
        assertTrue(reportHtml.contains("Ride report"))
        assertTrue(reportHtml.contains("River &lt;north&gt;"))

        val mindMap = fixture.tools.execute(
            call(
                "mind_map_create",
                JSONObject()
                    .put("title", "Ride plan")
                    .put("outline", "# Route\n- River\n  - Bridge\n- Stop")
                    .put("path", "maps/ride"),
            ),
        )
        val markdown = fixture.workspace.readText(
            mindMap.getString("markdownPath"),
        )
        val html = fixture.workspace.readText(
            mindMap.getString("htmlPath"),
        )
        assertTrue(markdown.contains("# Ride plan"))
        assertTrue(markdown.contains("Bridge"))
        assertTrue(html.contains("Ride plan"))
        assertTrue(html.contains("Bridge"))
    }

    @Test
    fun readsUpdatesAndReportsANamedWorksheetWithoutTouchingOtherSheets() {
        val fixture = fixture()
        writeMultiSheetWorkbook(fixture.workspace)

        val all = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject().put("path", "documents/budget.xlsx"),
            ),
        )
        assertEquals(2, all.getJSONArray("sheets").length())

        val expenses = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject()
                    .put("path", "documents/budget.xlsx")
                    .put("sheet", "expenses"),
            ),
        )
        assertEquals(1, expenses.getJSONArray("sheets").length())
        assertEquals(
            "Expenses",
            expenses.getJSONArray("sheets")
                .getJSONObject(0)
                .getString("name"),
        )

        val updated = fixture.tools.execute(
            call(
                "spreadsheet_update",
                JSONObject()
                    .put("path", "documents/budget.xlsx")
                    .put("sheet", "Expenses")
                    .put(
                        "updates",
                        JSONArray().put(
                            JSONObject()
                                .put("cell", "B2")
                                .put("value", "150"),
                        ),
                    )
                    .put(
                        "appendRows",
                        JSONArray().put(
                            JSONArray().put("Parking").put("20"),
                        ),
                    ),
            ),
        )
        assertEquals("Expenses", updated.getString("sheet"))
        assertEquals(1, updated.getInt("updatedCells"))
        assertEquals(1, updated.getInt("appendedRows"))

        val after = fixture.tools.execute(
            call(
                "spreadsheet_read",
                JSONObject().put("path", "documents/budget.xlsx"),
            ),
        ).getJSONArray("sheets")
        val summaryRows = after.getJSONObject(0).getJSONArray("rows")
        val expenseRows = after.getJSONObject(1).getJSONArray("rows")
        assertEquals("900", summaryRows.getJSONArray(0).getString(1))
        assertEquals("150", expenseRows.getJSONArray(1).getString(1))
        assertEquals(
            "Parking",
            expenseRows.getJSONArray(expenseRows.length() - 1)
                .getString(0),
        )

        val report = fixture.tools.execute(
            call(
                "spreadsheet_report",
                JSONObject()
                    .put("path", "documents/budget.xlsx")
                    .put("sheet", "Expenses")
                    .put("pathOut", "reports/expenses.html")
                    .put("title", "Trip expenses"),
            ),
        )
        assertEquals("Expenses", report.getString("sheet"))
        val reportHtml = fixture.workspace.readText("reports/expenses.html")
        assertTrue(reportHtml.contains("Trip expenses"))
        assertTrue(reportHtml.contains("Parking"))
        assertFalse(reportHtml.contains("900"))

        assertThrows(IllegalArgumentException::class.java) {
            fixture.tools.execute(
                call(
                    "spreadsheet_update",
                    JSONObject()
                        .put("path", "documents/budget.xlsx")
                        .put("sheet", "Missing")
                        .put(
                            "updates",
                            JSONArray().put(
                                JSONObject()
                                    .put("cell", "A1")
                                    .put("value", "x"),
                            ),
                        ),
                ),
            )
        }
    }

    @Test
    fun mindMapsUseRevisionBoundNodeOperationsAndUndo() {
        val fixture = fixture()
        val created = fixture.tools.executeUndoable(
            call(
                "mind_map_create",
                JSONObject()
                    .put("title", "Ride plan")
                    .put(
                        "outline",
                        "# Route\n- River\n  - Bridge\n- Stop\n- Old stop",
                    )
                    .put("path", "maps/ride"),
            ),
        )
        val initialRevision = created.getString("revision")
        assertTrue(created.getBoolean("_mutationReversible"))
        assertTrue(
            fixture.workspace.canonicalFile("maps/ride.map.json").isFile,
        )
        assertEquals(
            "n2",
            created.getJSONObject("root")
                .getJSONArray("children")
                .getJSONObject(0)
                .getJSONArray("children")
                .getJSONObject(0)
                .getString("id"),
        )

        val read = fixture.tools.execute(
            call(
                "mind_map_read",
                JSONObject().put("path", "maps/ride.html"),
            ),
        )
        assertEquals(initialRevision, read.getString("revision"))

        assertThrows(IllegalArgumentException::class.java) {
            fixture.tools.execute(
                call(
                    "mind_map_update",
                    JSONObject()
                        .put("path", "maps/ride")
                        .put("expectedRevision", initialRevision)
                        .put(
                            "operations",
                            JSONArray().put(
                                JSONObject()
                                    .put("action", "move")
                                    .put("nodeId", "n1")
                                    .put("parentId", "n3"),
                            ),
                        ),
                ),
            )
        }

        val updated = fixture.tools.executeUndoable(
            call(
                "mind_map_update",
                JSONObject()
                    .put("path", "maps/ride.md")
                    .put("expectedRevision", initialRevision)
                    .put(
                        "operations",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("action", "rename")
                                    .put("nodeId", "n2")
                                    .put("text", "Riverbank"),
                            )
                            .put(
                                JSONObject()
                                    .put("action", "move")
                                    .put("nodeId", "n3")
                                    .put("parentId", "n4")
                                    .put("index", 0),
                            )
                            .put(
                                JSONObject()
                                    .put("action", "insert")
                                    .put("parentId", "n4")
                                    .put("index", 1)
                                    .put("text", "Tea"),
                            )
                            .put(
                                JSONObject()
                                    .put("action", "delete")
                                    .put("nodeId", "n5"),
                            ),
                    ),
            ),
        )
        assertTrue(updated.getBoolean("_mutationReversible"))
        assertEquals(4, updated.getInt("operationCount"))
        val newRevision = updated.getString("revision")
        assertTrue(newRevision != initialRevision)

        val route = updated.getJSONObject("root")
            .getJSONArray("children")
            .getJSONObject(0)
        val river = route.getJSONArray("children").getJSONObject(0)
        val stop = route.getJSONArray("children").getJSONObject(1)
        assertEquals("Riverbank", river.getString("text"))
        assertEquals(0, river.getJSONArray("children").length())
        assertEquals("Stop", stop.getString("text"))
        assertEquals(
            "Bridge",
            stop.getJSONArray("children").getJSONObject(0).getString("text"),
        )
        assertEquals(
            "Tea",
            stop.getJSONArray("children").getJSONObject(1).getString("text"),
        )
        val markdown = fixture.workspace.readText("maps/ride.md")
        assertTrue(markdown.contains("Riverbank"))
        assertTrue(markdown.contains("  - Bridge"))
        assertTrue(markdown.contains("Tea"))
        assertFalse(markdown.contains("Old stop"))

        assertThrows(IllegalStateException::class.java) {
            fixture.tools.execute(
                call(
                    "mind_map_update",
                    JSONObject()
                        .put("path", "maps/ride")
                        .put("expectedRevision", initialRevision)
                        .put(
                            "operations",
                            JSONArray().put(
                                JSONObject()
                                    .put("action", "rename")
                                    .put("nodeId", "n1")
                                    .put("text", "Stale edit"),
                            ),
                        ),
                ),
            )
        }

        val undo = updated.getJSONObject("_mutationUndoData")
        fixture.mutationTools.undoMutation(undo)
        val restored = fixture.tools.execute(
            call(
                "mind_map_read",
                JSONObject().put("path", "maps/ride"),
            ),
        )
        assertEquals(initialRevision, restored.getString("revision"))
        assertFalse(fixture.workspace.readText("maps/ride.md").contains("Tea"))

        fixture.workspace.writeText(
            "maps/ride.md",
            "# Ride plan\n\n- Changed outside Ying\n",
        )
        assertThrows(IllegalStateException::class.java) {
            fixture.tools.execute(
                call(
                    "mind_map_read",
                    JSONObject().put("path", "maps/ride"),
                ),
            )
        }
    }

    @Test
    fun defaultPathMindMapsAreUndoableAndLegacyMarkdownCanBeUpgraded() {
        val fixture = fixture()
        val created = fixture.tools.executeUndoable(
            call(
                "mind_map_create",
                JSONObject()
                    .put("title", "Default map")
                    .put("outline", "- Main idea"),
            ),
        )
        assertEquals("maps/default-map.html", created.getString("path"))
        assertTrue(created.getBoolean("_mutationReversible"))
        assertTrue(
            fixture.workspace.canonicalFile("maps/default-map.map.json").isFile,
        )
        fixture.mutationTools.undoMutation(
            created.getJSONObject("_mutationUndoData"),
        )
        assertFalse(
            fixture.workspace.canonicalFile("maps/default-map.map.json").exists(),
        )
        assertFalse(
            fixture.workspace.canonicalFile("maps/default-map.html").exists(),
        )

        fixture.workspace.writeText(
            "maps/legacy.md",
            "# Legacy plan\n\n# Route\n- River\n",
        )
        val legacy = fixture.tools.execute(
            call(
                "mind_map_read",
                JSONObject().put("path", "maps/legacy.md"),
            ),
        )
        val updated = fixture.tools.execute(
            call(
                "mind_map_update",
                JSONObject()
                    .put("path", "maps/legacy")
                    .put("expectedRevision", legacy.getString("revision"))
                    .put(
                        "operations",
                        JSONArray().put(
                            JSONObject()
                                .put("action", "rename")
                                .put("nodeId", "n2")
                                .put("text", "Riverbank"),
                        ),
                    ),
            ),
        )
        assertTrue(
            fixture.workspace.canonicalFile("maps/legacy.map.json").isFile,
        )
        assertTrue(updated.getString("revision") != legacy.getString("revision"))
        assertTrue(
            fixture.workspace.readText("maps/legacy.md")
                .contains("Riverbank"),
        )
        assertTrue(
            fixture.workspace.readText("maps/legacy.html")
                .contains("Riverbank"),
        )
    }

    private fun fixture(): Fixture {
        val root = Files.createTempDirectory("ying-structured-docs").toFile()
        val workspace = YingWorkspaceStore(root)
        val mutationTools = YingWorkspaceTools(workspace)
        return Fixture(
            workspace = workspace,
            tools = YingDocumentTools(
                workspace,
                mutationTools = mutationTools,
            ),
            mutationTools = mutationTools,
        )
    }

    private fun writeMultiSheetWorkbook(workspace: YingWorkspaceStore) {
        val main =
            "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        val rel =
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        val packageRel =
            "http://schemas.openxmlformats.org/package/2006/relationships"
        val parts = linkedMapOf(
            "[Content_Types].xml" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""".trimIndent(),
            "_rels/.rels" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="$packageRel">
                  <Relationship Id="rId1" Type="$rel/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent(),
            "xl/workbook.xml" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="$main" xmlns:r="$rel">
                  <sheets>
                    <sheet name="Summary" sheetId="1" r:id="rId1"/>
                    <sheet name="Expenses" sheetId="2" r:id="rId2"/>
                  </sheets>
                </workbook>""".trimIndent(),
            "xl/_rels/workbook.xml.rels" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="$packageRel">
                  <Relationship Id="rId1" Type="$rel/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="$rel/worksheet" Target="/xl/worksheets/sheet2.xml"/>
                </Relationships>""".trimIndent(),
            "xl/worksheets/sheet1.xml" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="$main"><sheetData>
                  <row r="1">
                    <c r="A1" t="inlineStr"><is><t>Total</t></is></c>
                    <c r="B1" t="inlineStr"><is><t>900</t></is></c>
                  </row>
                </sheetData></worksheet>""".trimIndent(),
            "xl/worksheets/sheet2.xml" to
                """<?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="$main"><sheetData>
                  <row r="1">
                    <c r="A1" t="inlineStr"><is><t>Item</t></is></c>
                    <c r="B1" t="inlineStr"><is><t>Cost</t></is></c>
                  </row>
                  <row r="2">
                    <c r="A2" t="inlineStr"><is><t>Oil</t></is></c>
                    <c r="B2" t="inlineStr"><is><t>120</t></is></c>
                  </row>
                </sheetData></worksheet>""".trimIndent(),
        )
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            parts.forEach { (name, xml) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        workspace.writeBytes("documents/budget.xlsx", output.toByteArray())
    }

    private fun call(
        tool: String,
        arguments: JSONObject,
    ): YingValidatedToolCall = YingValidatedToolCall(
        YingToolCall("structured-document", tool, arguments),
        YingToolEffect.ARTIFACT,
    )

    private data class Fixture(
        val workspace: YingWorkspaceStore,
        val tools: YingDocumentTools,
        val mutationTools: YingWorkspaceTools,
    )
}
