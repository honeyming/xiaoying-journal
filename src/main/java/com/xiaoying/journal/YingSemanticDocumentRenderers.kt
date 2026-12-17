package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class YingDocumentImage(
    val bytes: ByteArray,
    val extension: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
)

object YingDocumentImageFactory {
    fun fromFile(file: File?): YingDocumentImage? {
        if (file == null || !file.isFile) return null
        if (file.length() <= 0L || file.length() > MAX_IMAGE_BYTES) {
            return null
        }
        return runCatching {
            fromBytes(file.readBytes())
        }.getOrNull()
    }

    fun fromBytes(bytes: ByteArray): YingDocumentImage? {
        if (bytes.size < 24 || bytes.size > MAX_IMAGE_BYTES) return null
        if (
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            val width = intAt(bytes, 16)
            val height = intAt(bytes, 20)
            if (width > 0 && height > 0) {
                return YingDocumentImage(
                    bytes = bytes,
                    extension = "png",
                    mimeType = "image/png",
                    width = width,
                    height = height,
                )
            }
        }
        if (
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte()
        ) {
            jpegSize(bytes)?.let { (width, height) ->
                return YingDocumentImage(
                    bytes = bytes,
                    extension = "jpg",
                    mimeType = "image/jpeg",
                    width = width,
                    height = height,
                )
            }
        }
        return null
    }

    private fun jpegSize(bytes: ByteArray): Pair<Int, Int>? {
        var index = 2
        while (index + 9 < bytes.size) {
            if ((bytes[index].toInt() and 0xFF) != 0xFF) {
                index += 1
                continue
            }
            val marker = bytes[index + 1].toInt() and 0xFF
            index += 2
            if (marker == 0xD8 || marker == 0xD9) continue
            if (marker == 0xDA || marker == 0x00 || marker == 0xFF) break
            if (index + 1 >= bytes.size) break
            val length = (
                ((bytes[index].toInt() and 0xFF) shl 8) or
                    (bytes[index + 1].toInt() and 0xFF)
            )
            if (length < 2 || index + length > bytes.size) break
            if (
                marker in setOf(
                    0xC0,
                    0xC1,
                    0xC2,
                    0xC3,
                    0xC5,
                    0xC6,
                    0xC7,
                    0xC9,
                    0xCA,
                    0xCB,
                    0xCD,
                    0xCE,
                    0xCF,
                ) &&
                index + 7 < bytes.size
            ) {
                val height = (
                    ((bytes[index + 3].toInt() and 0xFF) shl 8) or
                        (bytes[index + 4].toInt() and 0xFF)
                )
                val width = (
                    ((bytes[index + 5].toInt() and 0xFF) shl 8) or
                        (bytes[index + 6].toInt() and 0xFF)
                )
                return width to height
            }
            index += length
        }
        return null
    }

    private fun intAt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private const val MAX_IMAGE_BYTES = 25 * 1024 * 1024
}

class YingSemanticDocumentRenderers(
    private val workspace: YingWorkspaceStore,
    private val imageLoader: ((String) -> YingDocumentImage?)? = null,
) {
    private data class PptSlide(
        val title: String,
        val lines: List<List<YingSemanticRun>>,
        val image: YingDocumentImage? = null,
        val imageAlt: String = "",
        val titleSlide: Boolean = false,
    )

    fun docx(document: YingSemanticDocument): ByteArray {
        val body = StringBuilder()
        val media = linkedMapOf<String, ByteArray>()
        val imageRelationships = mutableListOf<String>()
        val linkRelationships = linkedMapOf<String, String>()
        body.append(paragraph(document.title, "Title"))
        body.append(
            paragraph(
                "${document.template} · ${document.style}",
                "Meta",
            ),
        )
        var imageIndex = 0
        document.blocks.forEach { block ->
            val image = if (block.type == "image") {
                resolveImage(block.source)
            } else {
                null
            }
            if (image != null) {
                imageIndex += 1
                val target = "media/image$imageIndex.${image.extension}"
                val relationshipId = "rIdImage$imageIndex"
                media[target] = image.bytes
                imageRelationships +=
                    "<Relationship Id=\"$relationshipId\" " +
                    "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" " +
                    "Target=\"$target\"/>"
                body.append(
                    docxImage(
                        image = image,
                        relationshipId = relationshipId,
                        alt = block.alt,
                        index = imageIndex,
                    ),
                )
            } else {
                body.append(
                    docxBlock(
                        block = block,
                        linkRelationship = { link ->
                            if (link.isBlank()) {
                                null
                            } else {
                                linkRelationships.getOrPut(link) {
                                    "rIdLink${linkRelationships.size + 1}"
                                }
                            }
                        },
                    ),
                )
            }
        }
        body.append(
            """
            <w:sectPr>
              <w:footerReference w:type="default" r:id="rIdFooter"/>
              <w:pgSz w:w="11906" w:h="16838"/>
              <w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/>
            </w:sectPr>
            """.trimIndent(),
        )
        val documentXml = XML_DECLARATION +
            """
            <w:document
              xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <w:body>$body</w:body>
            </w:document>
            """.trimIndent()
        val entries = linkedMapOf(
                "[Content_Types].xml" to
                    docxContentTypes().toByteArray(),
                "_rels/.rels" to DOCX_ROOT_RELS.toByteArray(),
                "docProps/core.xml" to
                    coreProperties(document).toByteArray(),
                "word/document.xml" to documentXml.toByteArray(),
                "word/styles.xml" to DOCX_STYLES.toByteArray(),
                "word/footer1.xml" to DOCX_FOOTER.toByteArray(),
                "word/_rels/document.xml.rels" to
                    docxDocumentRelationships(
                        imageRelationships,
                        linkRelationships,
                    ).toByteArray(),
        )
        media.forEach { (path, bytes) ->
            entries["word/$path"] = bytes
        }
        return zip(entries)
    }

    fun pptx(document: YingSemanticDocument): ByteArray {
        val slides = mutableListOf<PptSlide>()
        var currentTitle = "Overview"
        var current = mutableListOf<List<YingSemanticRun>>()
        document.blocks.forEach { block ->
            if (block.type == "heading" && current.isNotEmpty()) {
                slides += PptSlide(currentTitle, current)
                current = mutableListOf()
            }
            if (block.type == "heading") {
                currentTitle = block.text
                return@forEach
            }
            if (block.type == "image") {
                if (current.isNotEmpty()) {
                    slides += PptSlide(currentTitle, current)
                    current = mutableListOf()
                }
                slides += PptSlide(
                    title = block.alt.ifBlank { "图片" },
                    lines = emptyList(),
                    image = resolveImage(block.source),
                    imageAlt = block.alt,
                )
                return@forEach
            }
            val lines = when (block.type) {
                "list" -> block.itemRuns.ifEmpty {
                    block.items.map { listOf(YingSemanticRun(it)) }
                }
                "table" -> block.rows.map { row ->
                    listOf(
                        YingSemanticRun(row.joinToString("  |  ")),
                    )
                }
                "divider" -> listOf(listOf(YingSemanticRun("—")))
                else -> listOf(block.runs.ifEmpty {
                    listOf(YingSemanticRun(block.text))
                })
            }
            lines.filter { line -> line.any { it.text.isNotBlank() } }
                .forEach(current::add)
            if (current.size >= MAX_SLIDE_LINES) {
                slides += PptSlide(currentTitle, current)
                current = mutableListOf()
            }
        }
        if (current.isNotEmpty()) slides += PptSlide(currentTitle, current)
        if (slides.isEmpty()) slides += PptSlide("Overview", emptyList())

        val entries = linkedMapOf<String, ByteArray>()
        val leadSlide = PptSlide(
            title = document.title,
            lines = listOf(
                listOf(
                    YingSemanticRun(
                        "${document.template} · ${document.style}",
                    ),
                ),
            ),
            titleSlide = true,
        )
        val allSlides = listOf(leadSlide) + slides
        entries["[Content_Types].xml"] = pptxContentTypes(
            slideCount = allSlides.size,
            imageExtensions = allSlides.mapNotNull {
                it.image?.extension
            }.toSet(),
        )
            .toByteArray()
        entries["_rels/.rels"] =
            PptxParts.ROOT_RELS.toByteArray()
        entries["docProps/core.xml"] =
            coreProperties(document).toByteArray()
        entries["ppt/presentation.xml"] =
            pptxPresentation(allSlides.size).toByteArray()
        entries["ppt/_rels/presentation.xml.rels"] =
            pptxPresentationRels(allSlides.size).toByteArray()
        entries["ppt/slideMasters/slideMaster1.xml"] =
            PptxParts.MASTER.toByteArray()
        entries["ppt/slideMasters/_rels/slideMaster1.xml.rels"] =
            PptxParts.MASTER_RELS.toByteArray()
        entries["ppt/slideLayouts/slideLayout1.xml"] =
            PptxParts.LAYOUT.toByteArray()
        entries["ppt/slideLayouts/_rels/slideLayout1.xml.rels"] =
            PptxParts.LAYOUT_RELS.toByteArray()
        entries["ppt/theme/theme1.xml"] =
            PptxParts.THEME.toByteArray()
        var imageIndex = 0
        allSlides.forEachIndexed { index, slide ->
            val number = index + 1
            val linkRelationships = linkedMapOf<String, String>()
            val slideXml = slideXml(
                title = slide.title,
                lines = slide.lines,
                titleSlide = slide.titleSlide,
                image = slide.image,
                imageAlt = slide.imageAlt,
                linkRelationship = { link ->
                    if (link.isBlank()) {
                        null
                    } else {
                        linkRelationships.getOrPut(link) {
                            "rIdLink${linkRelationships.size + 1}"
                        }
                    }
                },
            )
            val imageTarget = slide.image?.let { image ->
                imageIndex += 1
                val target = "media/image$imageIndex.${image.extension}"
                entries["ppt/$target"] = image.bytes
                target
            }
            entries["ppt/slides/slide$number.xml"] =
                slideXml.toByteArray()
            entries["ppt/slides/_rels/slide$number.xml.rels"] =
                pptxSlideRels(
                    imageTarget = imageTarget?.let { target ->
                        "../$target"
                    },
                    linkRelationships = linkRelationships,
                ).toByteArray()
        }
        return zip(entries)
    }

    fun xlsx(document: YingSemanticDocument): ByteArray {
        val rows = mutableListOf<List<Pair<String, Int>>>()
        rows += listOf(document.title to 1)
        rows += listOf(
            "${document.template} · ${document.style}" to 2,
        )
        rows += listOf("" to 0)
        rows += listOf("Type" to 3, "Content" to 3)
        document.blocks.forEach { block ->
            val content = when (block.type) {
                "list" -> block.items.mapIndexed { index, value ->
                    if (block.ordered) "${index + 1}. $value" else "• $value"
                }.joinToString("\n")
                "table" -> block.rows.joinToString("\n") {
                    it.joinToString("  |  ")
                }
                "image" -> block.alt.ifBlank { block.source }
                "divider" -> "—"
                else -> block.text
            }
            val style = if (block.type == "quote") 5 else 4
            rows += listOf(block.type to style, content to style)
        }
        val sheetRows = rows.mapIndexed { rowIndex, cells ->
            val rowNumber = rowIndex + 1
            "<row r=\"$rowNumber\">" + cells.mapIndexed {
                    columnIndex,
                    cell,
                ->
                val ref = "${columnName(columnIndex + 1)}$rowNumber"
                "<c r=\"$ref\" s=\"${cell.second}\" t=\"inlineStr\">" +
                    "<is><t xml:space=\"preserve\">${xml(cell.first)}</t></is></c>"
            }.joinToString("") + "</row>"
        }.joinToString("")
        val lastRow = rows.size.coerceAtLeast(1)
        val sheet =
            """
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetViews><sheetView workbookViewId="0">
                <pane ySplit="4" topLeftCell="A5" activePane="bottomLeft" state="frozen"/>
              </sheetView></sheetViews>
              <cols>
                <col min="1" max="1" width="18" customWidth="1"/>
                <col min="2" max="2" width="100" customWidth="1"/>
              </cols>
              <sheetData>$sheetRows</sheetData>
              <mergeCells count="2">
                <mergeCell ref="A1:B1"/><mergeCell ref="A2:B2"/>
              </mergeCells>
              <autoFilter ref="A4:B$lastRow"/>
            </worksheet>
            """.trimIndent()
        return zip(
            mapOf(
                "[Content_Types].xml" to XLSX_CONTENT_TYPES.toByteArray(),
                "_rels/.rels" to XLSX_ROOT_RELS.toByteArray(),
                "docProps/core.xml" to
                    coreProperties(document).toByteArray(),
                "xl/workbook.xml" to XLSX_WORKBOOK.toByteArray(),
                "xl/_rels/workbook.xml.rels" to
                    XLSX_WORKBOOK_RELS.toByteArray(),
                "xl/styles.xml" to XLSX_STYLES.toByteArray(),
                "xl/worksheets/sheet1.xml" to sheet.toByteArray(),
            ),
        )
    }

    private fun docxBlock(
        block: YingSemanticBlock,
        linkRelationship: (String) -> String?,
    ): String =
        when (block.type) {
            "heading" -> richParagraph(
                value = block.text,
                style = "Heading${block.level.coerceIn(1, 3)}",
                runs = semanticRuns(block),
                linkRelationship = linkRelationship,
            )
            "lead" -> richParagraph(
                block.text,
                "Lead",
                semanticRuns(block),
                linkRelationship,
            )
            "quote" -> richParagraph(
                block.text,
                "Quote",
                semanticRuns(block),
                linkRelationship,
            )
            "caption" -> richParagraph(
                block.text,
                "Caption",
                semanticRuns(block),
                linkRelationship,
            )
            "footer" -> richParagraph(
                block.text,
                "Footer",
                semanticRuns(block),
                linkRelationship,
            )
            "meta" -> richParagraph(
                block.text,
                "Meta",
                semanticRuns(block),
                linkRelationship,
            )
            "code" -> paragraph(block.text, "Code")
            "divider" -> paragraph("—", "Divider")
            "list" -> block.items.mapIndexed { index, item ->
                richParagraph(
                    value = if (block.ordered) {
                        "${index + 1}. $item"
                    } else {
                        "• $item"
                    },
                    style = "ListParagraph",
                    runs = listOf(
                        YingSemanticRun(
                            if (block.ordered) {
                                "${index + 1}. "
                            } else {
                                "• "
                            },
                        ),
                    ) + block.itemRuns.getOrElse(index) {
                        listOf(YingSemanticRun(item))
                    },
                    linkRelationship = linkRelationship,
                )
            }.joinToString("")
            "table" -> docxTable(block.rows)
            "image" -> paragraph(
                "[图片] " + block.alt.ifBlank { block.source },
                "Caption",
            )
            else -> richParagraph(
                block.text,
                "Normal",
                semanticRuns(block),
                linkRelationship,
            )
        }

    private fun semanticRuns(block: YingSemanticBlock): List<YingSemanticRun> =
        block.runs.ifEmpty {
            listOf(YingSemanticRun(block.text))
        }

    private fun resolveImage(source: String): YingDocumentImage? {
        val clean = source.trim()
        if (clean.isBlank()) return null
        imageLoader?.invoke(clean)?.let { return it }
        val file = runCatching {
            workspace.canonicalFile(clean)
        }.getOrNull()
        return YingDocumentImageFactory.fromFile(file)
    }

    private fun docxTable(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val grid = (1..columns).joinToString("") {
            "<w:gridCol w:w=\"${WORD_CONTENT_WIDTH / columns}\"/>"
        }
        val body = rows.joinToString("") { row ->
            val cells = (0 until columns).joinToString("") { index ->
                val text = row.getOrElse(index) { "" }
                "<w:tc><w:tcPr><w:tcW w:w=\"${WORD_CONTENT_WIDTH / columns}\" " +
                    "w:type=\"dxa\"/></w:tcPr>" +
                    paragraph(text, "TableText") +
                    "</w:tc>"
            }
            "<w:tr>$cells</w:tr>"
        }
        return """
            <w:tbl>
              <w:tblPr>
                <w:tblW w:w="$WORD_CONTENT_WIDTH" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="4" w:color="D9CBCF"/>
                  <w:left w:val="single" w:sz="4" w:color="D9CBCF"/>
                  <w:bottom w:val="single" w:sz="4" w:color="D9CBCF"/>
                  <w:right w:val="single" w:sz="4" w:color="D9CBCF"/>
                  <w:insideH w:val="single" w:sz="4" w:color="D9CBCF"/>
                  <w:insideV w:val="single" w:sz="4" w:color="D9CBCF"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid>$grid</w:tblGrid>
              <w:tbody>$body</w:tbody>
            </w:tbl>
        """.trimIndent()
    }

    private fun docxImage(
        image: YingDocumentImage,
        relationshipId: String,
        alt: String,
        index: Int,
    ): String {
        val width = DOCX_IMAGE_WIDTH_EMU
        val height = (
            width.toDouble() * image.height / image.width.coerceAtLeast(1)
        ).toLong().coerceAtMost(DOCX_IMAGE_MAX_HEIGHT_EMU)
        return """
            <w:p>
              <w:pPr><w:jc w:val="center"/><w:spacing w:after="140"/></w:pPr>
              <w:r><w:drawing>
                <wp:inline distT="0" distB="0" distL="0" distR="0"
                  xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                  xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                  xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                  <wp:extent cx="$width" cy="$height"/>
                  <wp:docPr id="$index" name="Image $index" descr="${xml(alt)}"/>
                  <a:graphic>
                    <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                      <pic:pic>
                        <pic:nvPicPr>
                          <pic:cNvPr id="0" name="image$index.${image.extension}"/>
                          <pic:cNvPicPr/>
                        </pic:nvPicPr>
                        <pic:blipFill>
                          <a:blip r:embed="$relationshipId"/>
                          <a:stretch><a:fillRect/></a:stretch>
                        </pic:blipFill>
                        <pic:spPr>
                          <a:xfrm><a:off x="0" y="0"/><a:ext cx="$width" cy="$height"/></a:xfrm>
                          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                        </pic:spPr>
                      </pic:pic>
                    </a:graphicData>
                  </a:graphic>
                </wp:inline>
              </w:drawing></w:r>
            </w:p>
        """.trimIndent()
    }

    private fun paragraph(
        value: String,
        style: String = "Normal",
    ): String =
        """
        <w:p>
          <w:pPr><w:pStyle w:val="$style"/></w:pPr>
          <w:r><w:t xml:space="preserve">${xml(value)}</w:t></w:r>
        </w:p>
        """.trimIndent()

    private fun richParagraph(
        value: String,
        style: String,
        runs: List<YingSemanticRun>,
        linkRelationship: (String) -> String?,
    ): String {
        val content = if (runs.isEmpty()) {
            docxRun(value)
        } else {
            runs.joinToString("") { run ->
                val relationshipId = linkRelationship(run.link)
                if (relationshipId == null) {
                    docxRun(run.text, run.bold, run.italic)
                } else {
                    "<w:hyperlink r:id=\"$relationshipId\" w:history=\"1\">" +
                        docxRun(
                            run.text,
                            run.bold,
                            run.italic,
                            link = true,
                        ) +
                        "</w:hyperlink>"
                }
            }
        }
        return """
            <w:p>
              <w:pPr><w:pStyle w:val="$style"/></w:pPr>
              $content
            </w:p>
        """.trimIndent()
    }

    private fun docxRun(
        value: String,
        bold: Boolean = false,
        italic: Boolean = false,
        link: Boolean = false,
    ): String {
        val properties = buildString {
            if (bold || italic || link) {
                append("<w:rPr>")
                if (bold) append("<w:b/>")
                if (italic) append("<w:i/>")
                if (link) {
                    append("<w:color w:val=\"1E64A7\"/>")
                    append("<w:u w:val=\"single\"/>")
                }
                append("</w:rPr>")
            }
        }
        return "<w:r>$properties" +
            "<w:t xml:space=\"preserve\">${xml(value)}</w:t></w:r>"
    }

    private fun slideXml(
        title: String,
        lines: List<List<YingSemanticRun>>,
        titleSlide: Boolean,
        image: YingDocumentImage?,
        imageAlt: String,
        linkRelationship: (String) -> String?,
    ): String {
        val titleSize = if (titleSlide) 3200 else 2400
        val titleY = if (titleSlide) 1900000L else 500000L
        val bodyY = if (titleSlide) 2950000L else 1350000L
        val bodyHeight = if (titleSlide) 900000L else 5000000L
        val paragraphs = lines.take(MAX_SLIDE_LINES).joinToString("") { line ->
            bulletParagraph(
                runs = line,
                size = if (titleSlide) 1800 else 1700,
                linkRelationship = linkRelationship,
            )
        }
        val picture = image?.let {
            val (width, height) = fitWithin(
                sourceWidth = it.width,
                sourceHeight = it.height,
                maxWidth = 10500000L,
                maxHeight = 4550000L,
            )
            val x = (12192000L - width) / 2
            val y = 1550000L
            """
                <p:pic>
                  <p:nvPicPr>
                    <p:cNvPr id="4" name="Image" descr="${xml(imageAlt)}"/>
                    <p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr>
                    <p:nvPr/>
                  </p:nvPicPr>
                  <p:blipFill><a:blip r:embed="rIdPicture"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
                  <p:spPr>
                    <a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$width" cy="$height"/></a:xfrm>
                    <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                  </p:spPr>
                </p:pic>
            """.trimIndent()
        }.orEmpty()
        val contentShape = if (image == null) {
            """
                <p:sp>
                  <p:nvSpPr><p:cNvPr id="3" name="Content"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                  <p:spPr><a:xfrm><a:off x="700000" y="$bodyY"/>
                    <a:ext cx="10800000" cy="$bodyHeight"/></a:xfrm></p:spPr>
                  <p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>$paragraphs</p:txBody>
                </p:sp>
            """.trimIndent()
        } else {
            picture
        }
        return XML_DECLARATION + """
            <p:sld
              xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
              xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree>
                <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                <p:grpSpPr/>
                <p:sp>
                  <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                  <p:spPr><a:xfrm><a:off x="700000" y="$titleY"/>
                    <a:ext cx="10800000" cy="850000"/></a:xfrm></p:spPr>
                  <p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>
                    <a:p><a:r><a:rPr lang="zh-CN" sz="$titleSize" b="1"/>
                      <a:solidFill><a:srgbClr val="302A2C"/></a:solidFill>
                      <a:t>${xml(title)}</a:t></a:r></a:p>
                  </p:txBody>
                </p:sp>
                $contentShape
              </p:spTree></p:cSld>
              <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
            </p:sld>
        """.trimIndent()
    }

    private fun bulletParagraph(
        runs: List<YingSemanticRun>,
        size: Int,
        linkRelationship: (String) -> String?,
    ): String {
        val content = pptxRuns(runs, size, linkRelationship)
        return """
        <a:p>
          <a:pPr marL="228600" indent="-228600">
            <a:buChar char="•"/>
          </a:pPr>
          $content
        </a:p>
        """.trimIndent()
    }

    private fun pptxRuns(
        runs: List<YingSemanticRun>,
        size: Int,
        linkRelationship: (String) -> String?,
    ): String = runs.ifEmpty {
        listOf(YingSemanticRun(""))
    }.joinToString("") { run ->
        val relationshipId = linkRelationship(run.link)
        val style = buildString {
            append("<a:rPr lang=\"zh-CN\" sz=\"$size\"")
            if (run.bold) append(" b=\"1\"")
            if (run.italic) append(" i=\"1\"")
            if (relationshipId != null) append(" u=\"sng\"")
            append(">")
            append(
                if (relationshipId != null) {
                    "<a:solidFill><a:srgbClr val=\"1E64A7\"/></a:solidFill>"
                } else {
                    "<a:solidFill><a:srgbClr val=\"4C4548\"/></a:solidFill>"
                },
            )
            if (relationshipId != null) {
                append("<a:hlinkClick r:id=\"$relationshipId\"/>")
            }
            append("</a:rPr>")
        }
        "<a:r>$style<a:t>${xml(run.text)}</a:t></a:r>"
    }

    private fun pptxPresentation(slideCount: Int): String {
        val ids = (1..slideCount).joinToString("") {
            "<p:sldId id=\"${255 + it}\" r:id=\"rId${it + 1}\"/>"
        }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:presentation
              xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
              xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
              <p:sldIdLst>$ids</p:sldIdLst>
              <p:sldSz cx="12192000" cy="6858000" type="screen16x9"/>
              <p:notesSz cx="6858000" cy="9144000"/>
            </p:presentation>
        """.trimIndent()
    }

    private fun pptxPresentationRels(slideCount: Int): String {
        val slides = (1..slideCount).joinToString("") {
            "<Relationship Id=\"rId${it + 1}\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" " +
                "Target=\"slides/slide$it.xml\"/>"
        }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
              $slides
            </Relationships>
        """.trimIndent()
    }

    private fun pptxContentTypes(
        slideCount: Int,
        imageExtensions: Set<String>,
    ): String {
        val slides = (1..slideCount).joinToString("") {
            "<Override PartName=\"/ppt/slides/slide$it.xml\" " +
                "ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>"
        }
        val images = imageExtensions.sorted().joinToString("") {
            val mimeType = if (it == "png") "image/png" else "image/jpeg"
            "<Default Extension=\"$it\" ContentType=\"$mimeType\"/>"
        }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              $images
              <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
              <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
              <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
              <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
              $slides
            </Types>
        """.trimIndent()
    }

    private fun pptxSlideRels(
        imageTarget: String?,
        linkRelationships: Map<String, String>,
    ): String {
        val image = imageTarget?.let {
            "<Relationship Id=\"rIdPicture\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" " +
                "Target=\"$it\"/>"
        }.orEmpty()
        val links = linkRelationships.entries.joinToString("") {
                (link, id) ->
            "<Relationship Id=\"$id\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\" " +
                "Target=\"${xml(link)}\" TargetMode=\"External\"/>"
        }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
              $image
              $links
            </Relationships>
        """.trimIndent()
    }

    private fun docxContentTypes(): String = DOCX_CONTENT_TYPES

    private fun docxDocumentRelationships(
        imageRelationships: List<String>,
        linkRelationships: Map<String, String>,
    ): String {
        val links = linkRelationships.entries.joinToString("") {
                (link, id) ->
            "<Relationship Id=\"$id\" " +
                "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\" " +
                "Target=\"${xml(link)}\" TargetMode=\"External\"/>"
        }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
              <Relationship Id="rIdFooter" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>
              ${imageRelationships.joinToString("")}
              $links
            </Relationships>
        """.trimIndent()
    }

    private fun coreProperties(document: YingSemanticDocument): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <cp:coreProperties
          xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
          xmlns:dc="http://purl.org/dc/elements/1.1/"
          xmlns:dcterms="http://purl.org/dc/terms/"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
          <dc:title>${xml(document.title)}</dc:title>
          <dc:creator>Ying</dc:creator>
          <cp:keywords>${xml(document.template)}, ${xml(document.style)}</cp:keywords>
        </cp:coreProperties>
        """.trimIndent()

    private fun zip(entries: Map<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun columnName(index: Int): String {
        var value = index
        val result = StringBuilder()
        while (value > 0) {
            value -= 1
            result.append(('A'.code + value % 26).toChar())
            value /= 26
        }
        return result.reverse().toString()
    }

    private fun fitWithin(
        sourceWidth: Int,
        sourceHeight: Int,
        maxWidth: Long,
        maxHeight: Long,
    ): Pair<Long, Long> {
        val width = sourceWidth.coerceAtLeast(1).toDouble()
        val height = sourceHeight.coerceAtLeast(1).toDouble()
        val scale = minOf(
            maxWidth.toDouble() / width,
            maxHeight.toDouble() / height,
            1.0,
        )
        return (width * scale).toLong() to (height * scale).toLong()
    }

    private fun xml(value: String): String = buildString {
        value.forEach { character ->
            append(
                when (character) {
                    '&' -> "&amp;"
                    '<' -> "&lt;"
                    '>' -> "&gt;"
                    '"' -> "&quot;"
                    '\'' -> "&apos;"
                    else -> character
                },
            )
        }
    }

    companion object {
        private const val WORD_CONTENT_WIDTH = 9638
        private const val MAX_SLIDE_LINES = 7
        private const val DOCX_IMAGE_WIDTH_EMU = 5_486_400L
        private const val DOCX_IMAGE_MAX_HEIGHT_EMU = 4_572_000L
        private const val XML_DECLARATION =
            "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

        private val DOCX_CONTENT_TYPES = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Default Extension="jpg" ContentType="image/jpeg"/>
              <Default Extension="png" ContentType="image/png"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
              <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
              <Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>
              <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
            </Types>
        """.trimIndent()

        private val DOCX_ROOT_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
            </Relationships>
        """.trimIndent()

        private val DOCX_DOCUMENT_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
              <Relationship Id="rIdFooter" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>
            </Relationships>
        """.trimIndent()

        private val DOCX_FOOTER = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:p><w:pPr><w:jc w:val="right"/></w:pPr>
                <w:r><w:t>Ying · 小樱随记</w:t></w:r>
              </w:p>
            </w:ftr>
        """.trimIndent()

        private val DOCX_STYLES = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:docDefaults>
                <w:rPrDefault><w:rPr>
                  <w:rFonts w:ascii="Aptos" w:hAnsi="Aptos" w:eastAsia="Microsoft YaHei"/>
                  <w:sz w:val="22"/>
                </w:rPr></w:rPrDefault>
                <w:pPrDefault><w:pPr>
                  <w:spacing w:after="160" w:line="320" w:lineRule="auto"/>
                </w:pPr></w:pPrDefault>
              </w:docDefaults>
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
                <w:name w:val="Normal"/>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Title">
                <w:name w:val="Title"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:jc w:val="center"/><w:spacing w:after="220"/></w:pPr>
                <w:rPr><w:b/><w:sz w:val="38"/><w:color w:val="302A2C"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Meta">
                <w:name w:val="Meta"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:jc w:val="center"/><w:spacing w:after="340"/></w:pPr>
                <w:rPr><w:sz w:val="18"/><w:color w:val="7A6C70"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Lead">
                <w:name w:val="Lead"/><w:basedOn w:val="Normal"/>
                <w:rPr><w:sz w:val="23"/><w:color w:val="665A5E"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Heading1">
                <w:name w:val="Heading 1"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:spacing w:before="360" w:after="140"/></w:pPr>
                <w:rPr><w:b/><w:sz w:val="30"/><w:color w:val="9F5065"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Heading2">
                <w:name w:val="Heading 2"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:spacing w:before="300" w:after="120"/></w:pPr>
                <w:rPr><w:b/><w:sz w:val="26"/><w:color w:val="493A3F"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Heading3">
                <w:name w:val="Heading 3"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:spacing w:before="240" w:after="100"/></w:pPr>
                <w:rPr><w:b/><w:sz w:val="23"/><w:color w:val="493A3F"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Quote">
                <w:name w:val="Quote"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:ind w:left="360" w:right="200"/><w:pBdr>
                  <w:left w:val="single" w:sz="16" w:color="D4AFBB"/>
                </w:pBdr></w:pPr>
                <w:rPr><w:i/><w:color w:val="675A5E"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Caption">
                <w:name w:val="Caption"/><w:basedOn w:val="Normal"/>
                <w:rPr><w:sz w:val="18"/><w:i/><w:color w:val="74676B"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Footer">
                <w:name w:val="Footer"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:jc w:val="right"/></w:pPr>
                <w:rPr><w:sz w:val="18"/><w:color w:val="74676B"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="ListParagraph">
                <w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:ind w:left="720" w:hanging="240"/>
                  <w:spacing w:after="80"/></w:pPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Code">
                <w:name w:val="Code"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:shd w:fill="F1ECEA"/><w:ind w:left="240" w:right="240"/></w:pPr>
                <w:rPr><w:rFonts w:ascii="Consolas" w:hAnsi="Consolas"/><w:sz w:val="19"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="Divider">
                <w:name w:val="Divider"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:jc w:val="center"/></w:pPr>
                <w:rPr><w:color w:val="B69DA4"/></w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="TableText">
                <w:name w:val="Table Text"/><w:basedOn w:val="Normal"/>
                <w:pPr><w:spacing w:after="0" w:line="260" w:lineRule="auto"/></w:pPr>
                <w:rPr><w:sz w:val="18"/></w:rPr>
              </w:style>
            </w:styles>
        """.trimIndent()

        private val XLSX_CONTENT_TYPES = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
              <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
            </Types>
        """.trimIndent()

        private val XLSX_ROOT_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
            </Relationships>
        """.trimIndent()

        private val XLSX_WORKBOOK = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets><sheet name="Overview" sheetId="1" r:id="rId1"/></sheets>
            </workbook>
        """.trimIndent()

        private val XLSX_WORKBOOK_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        private val XLSX_STYLES = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="5">
                <font><sz val="11"/><name val="Microsoft YaHei"/></font>
                <font><b/><sz val="20"/><color rgb="FF302A2C"/><name val="Microsoft YaHei"/></font>
                <font><sz val="10"/><color rgb="FF74676B"/><name val="Microsoft YaHei"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Microsoft YaHei"/></font>
                <font><i/><sz val="11"/><color rgb="FF675A5E"/><name val="Microsoft YaHei"/></font>
              </fonts>
              <fills count="4">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF9F5065"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFF5E7EB"/><bgColor indexed="64"/></patternFill></fill>
              </fills>
              <borders count="2">
                <border><left/><right/><top/><bottom/><diagonal/></border>
                <border><left style="thin"><color rgb="FFE5DADC"/></left><right style="thin"><color rgb="FFE5DADC"/></right><top style="thin"><color rgb="FFE5DADC"/></top><bottom style="thin"><color rgb="FFE5DADC"/></bottom><diagonal/></border>
              </borders>
              <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
              <cellXfs count="6">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center"/></xf>
                <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
                <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyAlignment="1" applyBorder="1"><alignment wrapText="1" vertical="top"/></xf>
                <xf numFmtId="0" fontId="4" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment wrapText="1" vertical="top"/></xf>
              </cellXfs>
              <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
            </styleSheet>
        """.trimIndent()
    }

    private object PptxParts {
        val ROOT_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
            </Relationships>
        """.trimIndent()

        val MASTER = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
              xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
              <p:clrMap accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" bg1="lt1" bg2="lt2" folHlink="folHlink" hlink="hlink" tx1="dk1" tx2="dk2"/>
              <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
            </p:sldMaster>
        """.trimIndent()

        val MASTER_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
            </Relationships>
        """.trimIndent()

        val LAYOUT = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
              xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
              <p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
              <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
            </p:sldLayout>
        """.trimIndent()

        val LAYOUT_RELS = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
            </Relationships>
        """.trimIndent()

        val THEME = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Ying">
              <a:themeElements>
                <a:clrScheme name="Ying">
                  <a:dk1><a:srgbClr val="302A2C"/></a:dk1><a:lt1><a:srgbClr val="FBFAF8"/></a:lt1>
                  <a:dk2><a:srgbClr val="493A3F"/></a:dk2><a:lt2><a:srgbClr val="F5E7EB"/></a:lt2>
                  <a:accent1><a:srgbClr val="9F5065"/></a:accent1><a:accent2><a:srgbClr val="6F6460"/></a:accent2>
                  <a:accent3><a:srgbClr val="C794A4"/></a:accent3><a:accent4><a:srgbClr val="E5D7D1"/></a:accent4>
                  <a:accent5><a:srgbClr val="7B3149"/></a:accent5><a:accent6><a:srgbClr val="AAA5A0"/></a:accent6>
                  <a:hlink><a:srgbClr val="1E88E5"/></a:hlink><a:folHlink><a:srgbClr val="6F4050"/></a:folHlink>
                </a:clrScheme>
                <a:fontScheme name="Ying">
                  <a:majorFont><a:latin typeface="Aptos Display"/><a:ea typeface="Microsoft YaHei"/><a:cs typeface=""/></a:majorFont>
                  <a:minorFont><a:latin typeface="Aptos"/><a:ea typeface="Microsoft YaHei"/><a:cs typeface=""/></a:minorFont>
                </a:fontScheme>
                <a:fmtScheme name="Ying">
                  <a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst>
                  <a:lnStyleLst><a:ln><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst>
                  <a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>
                  <a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst>
                </a:fmtScheme>
              </a:themeElements>
              <a:objectDefaults/><a:extraClrSchemeLst/>
            </a:theme>
        """.trimIndent()

    }
}
