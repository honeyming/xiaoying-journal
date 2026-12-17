package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingDocumentExtractorTest {
    @Test
    fun extractsMarkdownAndHtmlIntoReadableBlocks() {
        val root = Files.createTempDirectory("ying-extract-text").toFile()
        try {
            val markdown = File(root, "note.md").apply {
                writeText("# Ride\n\nThe bridge was quiet.")
            }
            val html = File(root, "page.html").apply {
                writeText("<h1>Bridge</h1><p>Important notes.</p>")
            }
            val extractor = YingDocumentExtractor()

            val md = extractor.extract(markdown, "text/markdown")
            val web = extractor.extract(html, "text/html")

            assertEquals("markdown", md.format)
            assertTrue(md.text.contains("The bridge was quiet"))
            assertEquals(1, md.blocks.first().page)
            assertTrue(web.text.contains("Bridge"))
            assertTrue(web.text.contains("Important notes"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun extractsOfficeArchiveFormatsWithPageMetadata() {
        val root = Files.createTempDirectory("ying-extract-office").toFile()
        try {
            val docx = zip(
                File(root, "note.docx"),
                "word/document.xml" to
                    "<w:document><w:body>" +
                    "<w:p><w:r><w:t>First paragraph</w:t></w:r></w:p>" +
                    "<w:p><w:r><w:t>Second paragraph</w:t></w:r></w:p>" +
                    "</w:body></w:document>",
            )
            val pptx = zip(
                File(root, "slides.pptx"),
                "ppt/slides/slide2.xml" to
                    "<p:sld><a:t>Second slide</a:t></p:sld>",
                "ppt/slides/slide1.xml" to
                    "<p:sld><a:t>First slide</a:t></p:sld>",
            )
            val xlsx = zip(
                File(root, "sheet.xlsx"),
                "xl/sharedStrings.xml" to
                    "<sst><si><t>Cell one</t></si><si><t>Cell two</t></si></sst>",
            )
            val extractor = YingDocumentExtractor()

            val word = extractor.extract(docx)
            val slides = extractor.extract(pptx)
            val sheet = extractor.extract(xlsx)

            assertTrue(word.text.contains("First paragraph"))
            assertTrue(slides.text.contains("First slide"))
            assertTrue(sheet.text.contains("Cell one"))
            assertEquals(
                listOf(1, 2),
                slides.blocks.map { it.page },
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun prefersPdfTextLayerAndUsesOcrOnlyForBlankPages() {
        val root = Files.createTempDirectory("ying-extract-pdf").toFile()
        try {
            val pdf = File(root, "scan.pdf").apply {
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val extractor = YingDocumentExtractor(
                ocrExtractor = { _, _ ->
                    JournalExtractedAttachmentText(
                        text = "Scanned page two",
                        source = "pdf-ocr",
                        blocks = listOf(
                            JournalExtractedTextBlock(
                                text = "Scanned page two",
                                page = 2,
                                left = 10,
                                top = 20,
                                right = 300,
                                bottom = 80,
                            ),
                        ),
                    )
                },
                pdfTextExtractor = { file ->
                    assertEquals(pdf.absolutePath, file.absolutePath)
                    listOf(
                        YingPdfPage(
                            page = 1,
                            text = "Embedded page one",
                            width = 600,
                            height = 800,
                        ),
                        YingPdfPage(page = 2),
                    )
                },
            )

            val result = extractor.extract(pdf)

            assertTrue(result.text.contains("Embedded page one"))
            assertTrue(result.text.contains("Scanned page two"))
            assertEquals(1, result.textLayerPages)
            assertEquals(1, result.ocrPages)
            assertTrue(result.blocks.any { it.page == 2 && it.left == 10 })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun reportsTruncationAndSourceInformation() {
        val root = Files.createTempDirectory("ying-extract-limit").toFile()
        try {
            val file = File(root, "long.md").apply {
                writeText("字".repeat(200))
            }
            val result = YingDocumentExtractor().extract(
                file,
                "text/markdown",
                maxChars = 50,
            )

            assertTrue(result.truncated)
            assertEquals(50, result.text.length)
            assertEquals(file.name, result.sourceName)
            assertEquals(file.length(), result.byteSize)
            assertFalse(result.blocks.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun zip(file: File, vararg entries: Pair<String, String>): File {
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(value.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return file
    }

}
