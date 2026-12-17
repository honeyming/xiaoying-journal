package com.xiaoying.journal

import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSemanticDocumentTest {
    @Test
    fun parsesEditableHtmlWithoutLosingSemanticBlocks() {
        val document = YingSemanticDocumentParser.parse(
            title = "青岚湖半日游",
            body = """
                <h1>青岚湖半日游</h1>
                <p data-component-role="lead">沿着河道骑行。</p>
                <h2>路线</h2>
                <p>上午从北岸出发。</p>
                <blockquote><p>风从桥下穿过。</p></blockquote>
                <ul><li>北岸</li><li>石桥</li></ul>
                <table><tbody>
                  <tr><td>距离</td><td>24 km</td></tr>
                </tbody></table>
                <img src="photo.jpg" alt="河面">
                <p data-component-role="caption">傍晚的河面。</p>
                <p data-component-role="signature">小樱随记</p>
            """.trimIndent(),
            template = "travel",
            style = "rose",
        )

        assertEquals("travel", document.template)
        assertEquals("rose", document.style)
        assertEquals(
            listOf(
                "lead",
                "heading",
                "paragraph",
                "quote",
                "list",
                "table",
                "image",
                "caption",
                "footer",
            ),
            document.blocks.map { it.type },
        )
        assertEquals("24 km", document.blocks[5].rows[0][1])
        assertEquals("河面", document.blocks[6].alt)
    }

    @Test
    fun parsesMarkdownListsTablesQuotesAndImages() {
        val document = YingSemanticDocumentParser.parse(
            title = "研究报告",
            body = """
                ## 结果

                - 第一项
                - 第二项

                > 一条引文

                | 指标 | 数值 |
                | --- | --- |
                | 样本 | 12 |

                ![图表](chart.png)
            """.trimIndent(),
            template = "academic",
        )

        assertEquals(
            listOf("heading", "list", "quote", "table", "image"),
            document.blocks.map { it.type },
        )
        assertTrue(document.blocks[1].items.contains("第二项"))
        assertEquals("数值", document.blocks[3].rows[0][1])
    }

    @Test
    fun rendersOfficePackagesFromTheSameSemanticModel() {
        val root = Files.createTempDirectory("ying-semantic-office").toFile()
        val workspace = YingWorkspaceStore(root)
        val tools = YingDocumentTools(workspace)
        val body = """
            <p data-component-role="lead">摘要与导语。</p>
            <h2>第一节</h2>
            <p>复杂中文段落。</p>
            <table><tbody>
              <tr><td>指标</td><td>结果</td></tr>
            </tbody></table>
            <h2>第二节</h2>
            <ul><li>要点一</li><li>要点二</li></ul>
        """.trimIndent()

        listOf("docx", "pptx", "xlsx").forEach { format ->
            val created = tools.execute(
                call(
                    "document_create",
                    JSONObject()
                        .put("format", format)
                        .put("title", "中国研究报告")
                        .put("body", body)
                        .put("template", "report")
                        .put("style", "paper")
                        .put("path", "documents/report.$format"),
                ),
            )
            assertFalse(created.getBoolean("previewOnly"))
            assertEquals("report", created.getString("template"))
            val file = workspace.canonicalFile(created.getString("path"))
            assertTrue(file.isFile && file.length() > 1_000)
            ZipFile(file).use { zip ->
                assertTrue(zip.getEntry("[Content_Types].xml") != null)
                zip.entries().asSequence()
                    .filter {
                        it.name.endsWith(".xml") || it.name.endsWith(".rels")
                    }
                    .forEach { entry ->
                        zip.getInputStream(entry).use { input ->
                            DocumentBuilderFactory.newInstance()
                                .newDocumentBuilder()
                                .parse(input)
                        }
                    }
                when (format) {
                    "docx" -> {
                        val xml = zip.getInputStream(
                            zip.getEntry("word/document.xml"),
                        ).bufferedReader().use { it.readText() }
                        assertTrue(xml.contains("复杂中文段落"))
                    }
                    "pptx" -> assertTrue(
                        zip.getEntry("ppt/slides/slide3.xml") != null,
                    )
                    "xlsx" -> {
                        val xml = zip.getInputStream(
                            zip.getEntry("xl/worksheets/sheet1.xml"),
                        ).bufferedReader().use { it.readText() }
                        assertTrue(xml.contains("中国研究报告"))
                    }
                }
            }
        }
    }

    @Test
    fun previewDoesNotWriteAndReturnsTemplateCapabilities() {
        val root = Files.createTempDirectory("ying-semantic-preview").toFile()
        val workspace = YingWorkspaceStore(root)
        val tools = YingDocumentTools(workspace)

        val preview = tools.execute(
            call(
                "document_preview",
                JSONObject()
                    .put("title", "周报")
                    .put("body", "# 本周\n\n- 完成一项")
                    .put("template", "note")
                    .put("style", "quiet"),
            ),
        )

        assertTrue(preview.getBoolean("previewOnly"))
        assertEquals("note", preview.getString("template"))
        assertTrue(preview.getJSONArray("availableTemplates").length() >= 7)
        assertTrue(preview.getJSONArray("availableStyles").length() >= 8)
        assertFalse(root.resolve("documents").exists())
    }

    @Test
    fun embedsLocalImagesAndPreservesInlineFormatting() {
        val root = Files.createTempDirectory("ying-semantic-images").toFile()
        val workspace = YingWorkspaceStore(root)
        workspace.writeBytes(
            "images/river.png",
            Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwC" +
                    "AAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
            ),
        )
        val parser = YingSemanticDocumentParser.parse(
            title = "河岸记录",
            body = """
                <p>普通 <strong>粗体</strong> <em>斜体</em>
                  <a href="https://example.com/note">链接</a></p>
                <img src="images/river.png" alt="河面">
            """.trimIndent(),
            template = "travel",
            style = "rose",
        )
        val runs = parser.blocks.first().runs
        assertTrue(runs.any { it.bold && it.text == "粗体" })
        assertTrue(runs.any { it.italic && it.text == "斜体" })
        assertTrue(
            runs.any {
                it.link == "https://example.com/note" &&
                    it.text == "链接"
            },
        )

        val imageLoader = { source: String ->
            YingDocumentImageFactory.fromFile(
                workspace.canonicalFile(source),
            )
        }
        val tools = YingDocumentTools(
            workspace,
            imageLoader = imageLoader,
        )
        listOf("docx", "pptx").forEach { format ->
            val result = tools.execute(
                call(
                    "document_create",
                    JSONObject()
                        .put("format", format)
                        .put("title", parser.title)
                        .put("body", """
                            <p>普通 <strong>粗体</strong>
                              <a href="https://example.com/note">链接</a></p>
                            <img src="images/river.png" alt="河面">
                        """.trimIndent())
                        .put("template", "travel")
                        .put("style", "rose")
                        .put("path", "documents/river.$format"),
                ),
            )
            val file = workspace.canonicalFile(result.getString("path"))
            ZipFile(file).use { zip ->
                assertTrue(
                    zip.getEntry("word/media/image1.png") != null ||
                        zip.getEntry("ppt/media/image1.png") != null,
                )
                val relationships = zip.entries().asSequence()
                    .filter { it.name.endsWith(".xml.rels") }
                    .joinToString("") { entry ->
                        zip.getInputStream(entry)
                            .bufferedReader()
                            .use { it.readText() }
                    }
                assertTrue(
                    relationships.contains("https://example.com/note"),
                )
            }
        }
    }

    @Test
    fun readsLongDocumentBodyFromPhoneWorkspace() {
        val root = Files.createTempDirectory("ying-source-path").toFile()
        val workspace = YingWorkspaceStore(root)
        workspace.writeText(
            "validation/source.html",
            """
                <p data-component-role="lead">本地长文导语。</p>
                <h2>第一节</h2>
                <p><strong>重点</strong>内容。</p>
                <table><tbody><tr><td>指标</td><td>结果</td></tr></tbody></table>
            """.trimIndent(),
        )
        val tools = YingDocumentTools(workspace)

        val preview = tools.execute(
            call(
                "document_preview",
                JSONObject()
                    .put("title", "本地长文")
                    .put("sourcePath", "validation/source.html")
                    .put("template", "report")
                    .put("style", "quiet"),
            ),
        )

        assertTrue(preview.getBoolean("previewOnly"))
        assertEquals("validation/source.html", preview.getString("sourcePath"))
        assertTrue(preview.getInt("blockCount") >= 4)
        assertEquals("本地长文", preview.getString("title"))
    }

    private fun call(
        tool: String,
        arguments: JSONObject,
    ): YingValidatedToolCall = YingValidatedToolCall(
        YingToolCall("semantic-document", tool, arguments),
        YingToolEffect.ARTIFACT,
    )
}
