package com.xiaoying.journal

import java.io.File
import java.net.URLConnection
import java.util.zip.ZipInputStream
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import org.json.JSONArray
import org.json.JSONObject

data class YingDocumentBlock(
    val type: String,
    val page: Int,
    val text: String,
    val left: Int? = null,
    val top: Int? = null,
    val right: Int? = null,
    val bottom: Int? = null,
)

data class YingPdfPage(
    val page: Int,
    val text: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val blocks: List<YingDocumentBlock> = emptyList(),
)

data class YingExtractedDocument(
    val sourceName: String,
    val mimeType: String,
    val byteSize: Long,
    val format: String,
    val text: String,
    val blocks: List<YingDocumentBlock>,
    val truncated: Boolean,
    val textLayerPages: Int,
    val ocrPages: Int,
    val warnings: List<String> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("sourceName", sourceName)
        .put("mimeType", mimeType)
        .put("byteSize", byteSize)
        .put("format", format)
        .put("text", text)
        .put("truncated", truncated)
        .put("textLayerPages", textLayerPages)
        .put("ocrPages", ocrPages)
        .put("warnings", JSONArray(warnings))
        .put(
            "blocks",
            JSONArray().apply {
                blocks.forEach { put(it.toJson()) }
            },
        )
}

class YingDocumentExtractor(
    private val ocrExtractor:
        (File, String) -> JournalExtractedAttachmentText =
        JournalSearchTextExtractor()::extract,
    private val pdfTextExtractor: (File) -> List<YingPdfPage> = {
        emptyList()
    },
) {
    fun extract(
        file: File,
        mimeType: String = "",
        maxChars: Int = MAX_TEXT_CHARS,
    ): YingExtractedDocument {
        require(file.isFile && file.length() > 0L) {
            "Workspace source is unavailable."
        }
        val extension = file.extension.lowercase()
        val mime = mimeType.trim().ifBlank {
            URLConnection.guessContentTypeFromName(file.name)
                ?: mimeFor(extension)
        }
        val limit = maxChars.coerceIn(1, MAX_TEXT_CHARS)
        val draft = when {
            extension == "pdf" || mime == "application/pdf" ->
                extractPdf(file, mime)
            mime.startsWith("image/") || extension in IMAGE_EXTENSIONS ->
                extractImage(file, mime)
            extension == "docx" ->
                extractDocx(file)
            extension == "pptx" ->
                extractPptx(file)
            extension == "xlsx" ->
                extractXlsx(file)
            extension == "epub" ->
                extractEpub(file)
            extension in setOf("html", "htm") ||
                mime.startsWith("text/html") ->
                extractHtml(file.readText(Charsets.UTF_8))
            extension in TEXT_EXTENSIONS ||
                mime.startsWith("text/") ||
                mime == "application/json" ->
                extractPlainText(file.readText(Charsets.UTF_8))
            else -> throw IllegalArgumentException(
                "This source type is not searchable yet.",
            )
        }
        return finalize(
            file = file,
            format = formatName(extension, mime),
            mimeType = mime,
            draft = draft,
            maxChars = limit,
        )
    }

    private fun extractImage(
        file: File,
        mimeType: String,
    ): Draft = runOcr(file, mimeType, "image-ocr")

    private fun extractPdf(file: File, mimeType: String): Draft {
        val textPages = runCatching {
            pdfTextExtractor(file)
        }.getOrElse {
            return runOcr(
                file,
                mimeType,
                "pdf-ocr",
                warnings = listOf(
                    "PDF text layer extraction failed: ${it.message.orEmpty()}",
                ),
            )
        }
        if (textPages.isEmpty()) {
            return runOcr(file, mimeType, "pdf-ocr")
        }
        val ordered = textPages.sortedBy { it.page }
        var ocr: Draft? = null
        val blocks = mutableListOf<YingDocumentBlock>()
        val warnings = mutableListOf<String>()
        var textLayerPages = 0
        var ocrPages = 0
        ordered.forEach { page ->
            val pageText = page.text.trim()
            if (pageText.isNotBlank()) {
                textLayerPages += 1
                blocks += if (page.blocks.isNotEmpty()) {
                    page.blocks
                } else {
                    listOf(
                        YingDocumentBlock(
                            type = "text",
                            page = page.page,
                            text = pageText,
                            left = 0,
                            top = 0,
                            right = page.width.takeIf { it > 0 },
                            bottom = page.height.takeIf { it > 0 },
                        ),
                    )
                }
            } else {
                val recognized = ocr ?: runOcr(
                    file,
                    mimeType,
                    "pdf-ocr",
                ).also { ocr = it }
                val pageBlocks = recognized.blocks.filter {
                    it.page == page.page
                }
                if (pageBlocks.isNotEmpty()) {
                    ocrPages += 1
                    blocks += pageBlocks
                } else if (ordered.size == 1 && recognized.blocks.isNotEmpty()) {
                    ocrPages += 1
                    blocks += recognized.blocks.map {
                        it.copy(page = page.page)
                    }
                }
            }
        }
        val ocrDraft = ocr
        if (ocrPages == 0 && ocrDraft?.warnings?.isNotEmpty() == true) {
            warnings += ocrDraft.warnings
        }
        return Draft(
            blocks = blocks,
            textLayerPages = textLayerPages,
            ocrPages = ocrPages,
            warnings = warnings,
        )
    }

    private fun runOcr(
        file: File,
        mimeType: String,
        source: String,
        warnings: List<String> = emptyList(),
    ): Draft {
        val result = ocrExtractor(file, mimeType)
        val blocks = if (result.blocks.isNotEmpty()) {
            result.blocks.map {
                YingDocumentBlock(
                    type = "ocr",
                    page = it.page.coerceAtLeast(1),
                    text = it.text,
                    left = it.left,
                    top = it.top,
                    right = it.right,
                    bottom = it.bottom,
                )
            }
        } else {
            result.text.lineSequence()
                .map(String::trim)
                .filter(String::isNotBlank)
                .map {
                    YingDocumentBlock(
                        type = "ocr",
                        page = 1,
                        text = it,
                    )
                }
                .toList()
        }
        return Draft(
            blocks = blocks,
            textLayerPages = 0,
            ocrPages = if (result.text.isBlank()) 0 else 1,
            warnings = warnings + listOfNotNull(
                source.takeIf { result.text.isBlank() }
                    ?.let { "No readable text was found by $it." },
            ),
        )
    }

    private fun extractDocx(file: File): Draft {
        val xml = zipEntry(file, "word/document.xml")
        val paragraphs = Regex(
            "(?is)<w:p\\b[^>]*>(.*?)</w:p>",
        ).findAll(xml).mapNotNull { match ->
            val text = xmlText(
                match.groupValues[1],
                Regex("(?is)<w:t\\b[^>]*>(.*?)</w:t>"),
            )
            text.takeIf(String::isNotBlank)?.let {
                YingDocumentBlock("text", 1, it)
            }
        }.toList()
        return Draft(paragraphs)
    }

    private fun extractPptx(file: File): Draft {
        val slides = zipEntries(file)
            .toList()
            .filter {
                it.first.matches(
                    Regex("ppt/slides/slide\\d+\\.xml"),
                )
            }
            .sortedBy {
                Regex("slide(\\d+)").find(it.first)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
                    ?: Int.MAX_VALUE
            }
        val blocks = slides.mapIndexed { index, (_, bytes) ->
            val text = xmlText(
                bytes.toString(Charsets.UTF_8),
                Regex("(?is)<a:t\\b[^>]*>(.*?)</a:t>"),
            )
            YingDocumentBlock(
                type = "slide",
                page = index + 1,
                text = text.ifBlank { "Slide ${index + 1}" },
            )
        }
        return Draft(blocks)
    }

    private fun extractXlsx(file: File): Draft {
        val entries = zipEntries(file)
        val shared = entries["xl/sharedStrings.xml"]
            ?.toString(Charsets.UTF_8)
            .orEmpty()
        val blocks = mutableListOf<YingDocumentBlock>()
        Regex("(?is)<si\\b[^>]*>(.*?)</si>").findAll(shared)
            .forEach { match ->
                val text = xmlText(
                    match.groupValues[1],
                    Regex("(?is)<t\\b[^>]*>(.*?)</t>"),
                )
                if (text.isNotBlank()) {
                    blocks += YingDocumentBlock("table", 1, text)
                }
            }
        entries
            .filterKeys {
                it.matches(Regex("xl/worksheets/sheet\\d+\\.xml"))
            }
            .toSortedMap()
            .forEach { (path, bytes) ->
                val page = Regex("sheet(\\d+)").find(path)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
                    ?: 1
                val inline = Regex(
                    "(?is)<is\\b[^>]*>(.*?)</is>",
                ).findAll(bytes.toString(Charsets.UTF_8))
                    .mapNotNull { match ->
                        xmlText(
                            match.groupValues[1],
                            Regex("(?is)<t\\b[^>]*>(.*?)</t>"),
                        ).takeIf(String::isNotBlank)
                    }
                    .toList()
                inline.forEach {
                    blocks += YingDocumentBlock("table", page, it)
                }
            }
        return Draft(blocks)
    }

    private fun extractEpub(file: File): Draft {
        val blocks = mutableListOf<YingDocumentBlock>()
        zipEntries(file)
            .filterKeys {
                it.endsWith(".xhtml", true) ||
                    it.endsWith(".html", true)
            }
            .toSortedMap()
            .values
            .forEach { bytes ->
                blocks += extractHtml(
                    bytes.toString(Charsets.UTF_8),
                ).blocks
            }
        return Draft(blocks)
    }

    private fun extractHtml(html: String): Draft {
        val document = Jsoup.parse(html)
        document.select(
            "script,style,noscript,nav,footer,aside,form,button",
        ).remove()
        val blocks = document
            .select("h1,h2,h3,h4,h5,h6,p,li,blockquote,pre")
            .filter {
                it.children()
                    .select("h1,h2,h3,h4,h5,h6,p,li,blockquote,pre")
                    .isEmpty()
            }
            .mapNotNull { element ->
                val text = element.text()
                    .replace('\u00a0', ' ')
                    .replace(Regex("[ \\t]+"), " ")
                    .trim()
                text.takeIf(String::isNotBlank)?.let {
                    YingDocumentBlock(
                        type = if (element.tagName().startsWith("h")) {
                            "heading"
                        } else {
                            "text"
                        },
                        page = 1,
                        text = it,
                    )
                }
            }
        return Draft(blocks)
    }

    private fun extractPlainText(text: String): Draft {
        val blocks = text.replace("\u0000", "")
            .replace("\r\n", "\n")
            .lineSequence()
            .map { it.trimEnd() }
            .filter(String::isNotBlank)
            .map {
                YingDocumentBlock(
                    type = if (it.trimStart().startsWith("#")) {
                        "heading"
                    } else {
                        "text"
                    },
                    page = 1,
                    text = it.trim(),
                )
            }
            .toList()
        return Draft(blocks)
    }

    private fun finalize(
        file: File,
        format: String,
        mimeType: String,
        draft: Draft,
        maxChars: Int,
    ): YingExtractedDocument {
        val expanded = draft.blocks
            .filter { it.text.isNotBlank() }
            .ifEmpty {
                listOf(
                    YingDocumentBlock(
                        type = "text",
                        page = 1,
                        text = "",
                    ),
                )
            }
        var remaining = maxChars
        var truncated = false
        val blocks = buildList {
            expanded.forEach { block ->
                if (remaining <= 0) {
                    truncated = true
                    return@forEach
                }
                val text = block.text.trim()
                val fragment = text.take(remaining)
                if (fragment.length < text.length) {
                    truncated = true
                }
                if (fragment.isNotBlank()) {
                    add(block.copy(text = fragment))
                    remaining -= fragment.length + 1
                }
            }
        }
        val text = blocks.joinToString("\n") { it.text }
        require(text.isNotBlank()) {
            "Source contains no readable text."
        }
        return YingExtractedDocument(
            sourceName = file.name,
            mimeType = mimeType,
            byteSize = file.length(),
            format = format,
            text = text,
            blocks = blocks,
            truncated = truncated,
            textLayerPages = draft.textLayerPages,
            ocrPages = draft.ocrPages,
            warnings = draft.warnings,
        )
    }

    private fun zipEntry(file: File, name: String): String =
        zipEntries(file)[name]
            ?.toString(Charsets.UTF_8)
            ?: throw IllegalArgumentException(
                "Document is missing $name.",
            )

    private fun zipEntries(file: File): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    require(result.size < MAX_ZIP_ENTRIES) {
                        "Document archive has too many parts."
                    }
                    result[entry.name.replace('\\', '/')] = zip.readBytes()
                }
                zip.closeEntry()
            }
        }
        return result
    }

    private fun xmlText(
        source: String,
        pattern: Regex,
    ): String = pattern.findAll(source)
        .joinToString("\n") { match ->
            Jsoup.parse(
                "<root>${match.groupValues[1]}</root>",
                "",
                Parser.xmlParser(),
            ).text()
        }
        .replace(Regex("[ \\t]+"), " ")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()

    private fun mimeFor(extension: String): String = when (extension) {
        "pdf" -> "application/pdf"
        "docx" ->
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pptx" ->
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "xlsx" ->
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "html", "htm" -> "text/html"
        "md", "markdown" -> "text/markdown"
        "csv" -> "text/csv"
        else -> "application/octet-stream"
    }

    private fun formatName(extension: String, mimeType: String): String =
        when {
            extension in setOf("md", "markdown") -> "markdown"
            extension.isNotBlank() -> extension
            mimeType.startsWith("text/") -> "text"
            else -> "binary"
        }

    private data class Draft(
        val blocks: List<YingDocumentBlock>,
        val textLayerPages: Int = 0,
        val ocrPages: Int = 0,
        val warnings: List<String> = emptyList(),
    )

    companion object {
        const val MAX_TEXT_CHARS = 240_000
        private const val MAX_ZIP_ENTRIES = 4_096
        private val IMAGE_EXTENSIONS = setOf(
            "png",
            "jpg",
            "jpeg",
            "webp",
        )
        private val TEXT_EXTENSIONS = setOf(
            "txt",
            "md",
            "markdown",
            "csv",
            "tsv",
            "json",
            "xml",
            "log",
            "css",
            "js",
            "ts",
        )
    }
}

private fun YingDocumentBlock.toJson(): JSONObject =
    JSONObject()
        .put("type", type)
        .put("page", page)
        .put("text", text)
        .put("left", left ?: JSONObject.NULL)
        .put("top", top ?: JSONObject.NULL)
        .put("right", right ?: JSONObject.NULL)
        .put("bottom", bottom ?: JSONObject.NULL)
