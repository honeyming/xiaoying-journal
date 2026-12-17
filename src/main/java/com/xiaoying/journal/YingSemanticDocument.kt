package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

data class YingSemanticRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val link: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("text", text)
        .put("bold", bold)
        .put("italic", italic)
        .put("link", link)
}

data class YingSemanticBlock(
    val type: String,
    val text: String = "",
    val level: Int = 0,
    val ordered: Boolean = false,
    val items: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val source: String = "",
    val alt: String = "",
    val runs: List<YingSemanticRun> = emptyList(),
    val itemRuns: List<List<YingSemanticRun>> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("type", type)
        .put("text", text)
        .put("level", level)
        .put("ordered", ordered)
        .put("items", JSONArray(items))
        .put(
            "rows",
            JSONArray().apply {
                rows.forEach { put(JSONArray(it)) }
            },
        )
        .put("source", source)
        .put("alt", alt)
        .put(
            "runs",
            JSONArray().apply { runs.forEach { put(it.toJson()) } },
        )
        .put(
            "itemRuns",
            JSONArray().apply {
                itemRuns.forEach { item ->
                    put(
                        JSONArray().apply {
                            item.forEach { run -> put(run.toJson()) }
                        },
                    )
                }
            },
        )
}

data class YingSemanticDocument(
    val title: String,
    val template: String,
    val style: String,
    val blocks: List<YingSemanticBlock>,
) {
    val plainText: String
        get() = blocks.joinToString("\n\n") { block ->
            when (block.type) {
                "list" -> block.items.joinToString("\n")
                "table" -> block.rows.joinToString("\n") { it.joinToString(" | ") }
                "image" -> block.alt
                "divider" -> ""
                else -> block.text
            }
        }.replace(Regex("\\n{3,}"), "\n\n").trim()

    fun toJson(): JSONObject {
        val counts = linkedMapOf<String, Int>()
        blocks.forEach { block ->
            counts[block.type] = (counts[block.type] ?: 0) + 1
        }
        val typeCounts = JSONObject()
        counts.forEach(typeCounts::put)
        val outline = JSONArray()
        blocks.filter { it.type == "heading" }.forEach {
            outline.put(
                JSONObject()
                    .put("level", it.level)
                    .put("text", it.text),
            )
        }
        return JSONObject()
            .put("title", title)
            .put("template", template)
            .put("style", style)
            .put("blockCount", blocks.size)
            .put("characterCount", plainText.length)
            .put("wordCount", plainText.split(Regex("\\s+")).count { it.isNotBlank() })
            .put("typeCounts", typeCounts)
            .put("outline", outline)
            .put(
                "blocks",
                JSONArray().apply {
                    blocks.take(MAX_PREVIEW_BLOCKS).forEach { put(it.toJson()) }
                },
            )
            .put("truncated", blocks.size > MAX_PREVIEW_BLOCKS)
    }

    companion object {
        private const val MAX_PREVIEW_BLOCKS = 80
    }
}

object YingDocumentTemplateCatalog {
    data class Template(
        val id: String,
        val label: String,
        val description: String,
    )

    data class Style(
        val id: String,
        val label: String,
    )

    val templates = listOf(
        Template("diary", "Diary", "Warm narrative journal"),
        Template("note", "Note", "Compact facts, findings and actions"),
        Template("essay", "Essay", "Continuous argument and reflection"),
        Template("academic", "Academic", "Formal research and report sections"),
        Template("report", "Report", "Decision-oriented findings and recommendations"),
        Template("reading", "Reading note", "Source, evidence and critique"),
        Template("travel", "Travel log", "Route, timeline and field observations"),
    )

    val styles = listOf(
        Style("editorial", "Editorial"),
        Style("quiet", "Quiet"),
        Style("rose", "Rose"),
        Style("dusk", "Dusk"),
        Style("ink", "Ink"),
        Style("mint", "Mint"),
        Style("newsprint", "Newsprint"),
        Style("paper", "Paper"),
    )

    fun template(id: String): Template =
        templates.firstOrNull { it.id == id } ?: templates.first()

    fun style(id: String): Style =
        styles.firstOrNull { it.id == id } ?: styles.first()

    fun previewJson(): JSONObject = JSONObject()
        .put(
            "templates",
            JSONArray().apply {
                templates.forEach {
                    put(
                        JSONObject()
                            .put("id", it.id)
                            .put("label", it.label)
                            .put("description", it.description),
                    )
                }
            },
        )
        .put(
            "styles",
            JSONArray().apply {
                styles.forEach {
                    put(JSONObject().put("id", it.id).put("label", it.label))
                }
            },
        )
}

object YingSemanticDocumentParser {
    private val htmlPattern = Regex(
        "<\\s*(?:h[1-6]|p|div|blockquote|ul|ol|table|img|figure|hr|pre)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val imagePattern = Regex(
        "^!\\[([^]]*)]\\(([^)]+)\\)\\s*$",
    )
    private val tableSeparator = Regex(
        "^\\s*\\|?\\s*:?-{3,}:?\\s*(?:\\|\\s*:?-{3,}:?\\s*)+\\|?\\s*$",
    )

    fun parse(
        title: String,
        body: String,
        template: String = "note",
        style: String = "editorial",
    ): YingSemanticDocument {
        val cleanTitle = title.trim().take(MAX_TITLE_CHARS)
        require(cleanTitle.isNotBlank()) { "Document title is required." }
        val cleanBody = body.trim()
        require(cleanBody.isNotBlank()) { "Document body is required." }
        require(cleanBody.length <= MAX_BODY_CHARS) {
            "Document body is too long."
        }
        val blocks = if (htmlPattern.containsMatchIn(cleanBody)) {
            parseHtml(cleanBody, cleanTitle)
        } else {
            parseMarkdown(cleanBody, cleanTitle)
        }
        require(blocks.isNotEmpty()) { "The document has no readable content." }
        return YingSemanticDocument(
            title = cleanTitle,
            template = YingDocumentTemplateCatalog.template(template).id,
            style = YingDocumentTemplateCatalog.style(style).id,
            blocks = blocks,
        )
    }

    private fun parseHtml(
        source: String,
        title: String,
    ): List<YingSemanticBlock> {
        val document = Jsoup.parseBodyFragment(source)
        val result = mutableListOf<YingSemanticBlock>()
        appendHtmlChildren(document.body(), result, title)
        return result
    }

    private fun appendHtmlChildren(
        parent: Element,
        result: MutableList<YingSemanticBlock>,
        title: String,
    ) {
        parent.children().forEach { element ->
            appendHtmlElement(element, result, title)
        }
    }

    private fun appendHtmlElement(
        element: Element,
        result: MutableList<YingSemanticBlock>,
        title: String,
    ) {
        val tag = element.normalName()
        val role = element.attr("data-component-role").trim()
        when {
            tag.matches(Regex("h[1-6]")) -> {
                val text = element.text().trim()
                val level = tag.substring(1).toIntOrNull() ?: 2
                if (
                    text.isNotBlank() &&
                    !(level == 1 && text == title)
                ) {
                    result += YingSemanticBlock(
                        type = "heading",
                        text = text,
                        level = level.coerceIn(1, 6),
                        runs = inlineRuns(element),
                    )
                }
            }
            tag == "p" -> {
                val text = element.text().trim()
                if (text.isNotBlank()) {
                    result += YingSemanticBlock(
                        type = when (role) {
                            "note-meta" -> "meta"
                            "lead" -> "lead"
                            "caption" -> "caption"
                            "signature" -> "footer"
                            else -> "paragraph"
                        },
                        text = text,
                        runs = inlineRuns(element),
                    )
                }
            }
            tag == "blockquote" -> {
                val text = element.select("p").joinToString("\n") {
                    it.text().trim()
                }.ifBlank { element.text().trim() }
                if (text.isNotBlank()) {
                    result += YingSemanticBlock(
                        type = "quote",
                        text = text,
                        runs = inlineRuns(element),
                    )
                }
            }
            tag == "ul" || tag == "ol" -> {
                val itemElements = element.children()
                    .filter { it.normalName() == "li" }
                val items = itemElements.map { it.text().trim() }
                    .filter(String::isNotBlank)
                if (items.isNotEmpty()) {
                    result += YingSemanticBlock(
                        type = "list",
                        ordered = tag == "ol",
                        items = items,
                        itemRuns = itemElements
                            .map(::inlineRuns)
                            .filter { it.any { run -> run.text.isNotBlank() } },
                    )
                }
            }
            tag == "table" -> {
                val rows = element.select("tr").map { row ->
                    row.select("th,td").map { it.text().trim() }
                }.filter { it.isNotEmpty() }
                if (rows.isNotEmpty()) {
                    result += YingSemanticBlock(type = "table", rows = rows)
                }
            }
            tag == "img" -> {
                result += YingSemanticBlock(
                    type = "image",
                    source = element.attr("src"),
                    alt = element.attr("alt").trim(),
                )
            }
            tag == "figure" -> {
                appendHtmlChildren(element, result, title)
            }
            tag == "figcaption" -> {
                val text = element.text().trim()
                if (text.isNotBlank()) {
                    result += YingSemanticBlock(
                        type = "caption",
                        text = text,
                        runs = inlineRuns(element),
                    )
                }
            }
            tag == "hr" -> result += YingSemanticBlock("divider")
            tag == "pre" -> {
                val text = element.text()
                if (text.isNotBlank()) {
                    result += YingSemanticBlock("code", text)
                }
            }
            tag == "div" -> {
                appendHtmlChildren(element, result, title)
            }
            else -> {
                if (element.children().isNotEmpty()) {
                    appendHtmlChildren(element, result, title)
                } else {
                    val text = element.text().trim()
                    if (text.isNotBlank()) {
                        result += YingSemanticBlock(
                            type = "paragraph",
                            text = text,
                            runs = inlineRuns(element),
                        )
                    }
                }
            }
        }
    }

    private fun inlineRuns(element: Element): List<YingSemanticRun> {
        val result = mutableListOf<YingSemanticRun>()
        appendInlineNodes(element.childNodes(), result)
        return result
            .filter { it.text.isNotEmpty() }
            .fold(mutableListOf()) { runs, run ->
                val previous = runs.lastOrNull()
                if (
                    previous != null &&
                    previous.bold == run.bold &&
                    previous.italic == run.italic &&
                    previous.link == run.link
                ) {
                    runs[runs.lastIndex] = previous.copy(
                        text = previous.text + run.text,
                    )
                } else {
                    runs += run
                }
                runs
            }
    }

    private fun appendInlineNodes(
        nodes: List<Node>,
        result: MutableList<YingSemanticRun>,
        bold: Boolean = false,
        italic: Boolean = false,
        link: String = "",
    ) {
        nodes.forEach { node ->
            when (node) {
                is TextNode -> result += YingSemanticRun(
                    text = node.wholeText,
                    bold = bold,
                    italic = italic,
                    link = link,
                )
                is Element -> {
                    val tag = node.normalName()
                    if (tag == "br") {
                        result += YingSemanticRun(
                            text = "\n",
                            bold = bold,
                            italic = italic,
                            link = link,
                        )
                    } else if (tag != "img") {
                        appendInlineNodes(
                            node.childNodes(),
                            result,
                            bold = bold || tag == "strong" || tag == "b",
                            italic = italic || tag == "em" || tag == "i",
                            link = if (tag == "a") {
                                node.attr("href").trim()
                            } else {
                                link
                            },
                        )
                    }
                }
            }
        }
    }

    private fun parseMarkdown(
        source: String,
        title: String,
    ): List<YingSemanticBlock> {
        val lines = source.lines()
        val result = mutableListOf<YingSemanticBlock>()
        var index = 0
        while (index < lines.size) {
            val raw = lines[index]
            val line = raw.trimEnd()
            val trimmed = line.trim()
            if (trimmed.isBlank()) {
                index += 1
                continue
            }
            if (trimmed.startsWith("```")) {
                val code = mutableListOf<String>()
                index += 1
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    code += lines[index]
                    index += 1
                }
                if (index < lines.size) index += 1
                result += YingSemanticBlock("code", code.joinToString("\n"))
                continue
            }
            val heading = Regex("^(#{1,6})\\s+(.+)$").find(trimmed)
            if (heading != null) {
                val level = heading.groupValues[1].length
                val text = heading.groupValues[2].trim()
                if (!(level == 1 && text == title)) {
                    result += YingSemanticBlock(
                        type = "heading",
                        text = text,
                        level = level,
                        runs = markdownRuns(text),
                    )
                }
                index += 1
                continue
            }
            if (trimmed.matches(Regex("^(?:---+|___+|\\*\\*\\*+)$"))) {
                result += YingSemanticBlock("divider")
                index += 1
                continue
            }
            val image = imagePattern.find(trimmed)
            if (image != null) {
                result += YingSemanticBlock(
                    type = "image",
                    source = image.groupValues[2].trim(),
                    alt = image.groupValues[1].trim(),
                )
                index += 1
                continue
            }
            if (
                trimmed.startsWith("|") &&
                index + 1 < lines.size &&
                tableSeparator.matches(lines[index + 1])
            ) {
                val rows = mutableListOf<List<String>>()
                rows += markdownCells(trimmed)
                index += 2
                while (index < lines.size && lines[index].trim().startsWith("|")) {
                    rows += markdownCells(lines[index].trim())
                    index += 1
                }
                result += YingSemanticBlock(type = "table", rows = rows)
                continue
            }
            if (trimmed.startsWith(">")) {
                val quote = mutableListOf<String>()
                while (index < lines.size && lines[index].trim().startsWith(">")) {
                    quote += lines[index].trim().removePrefix(">").trim()
                    index += 1
                }
                result += YingSemanticBlock(
                    type = "quote",
                    text = quote.filter(String::isNotBlank).joinToString("\n"),
                    runs = markdownRuns(
                        quote.filter(String::isNotBlank).joinToString("\n"),
                    ),
                )
                continue
            }
            val bullet = Regex("^[-*+]\\s+(.+)$").find(trimmed)
            val ordered = Regex("^\\d+[.)]\\s+(.+)$").find(trimmed)
            if (bullet != null || ordered != null) {
                val isOrdered = ordered != null
                val items = mutableListOf<String>()
                while (index < lines.size) {
                    val candidate = lines[index].trim()
                    val item = if (isOrdered) {
                        Regex("^\\d+[.)]\\s+(.+)$").find(candidate)
                    } else {
                        Regex("^[-*+]\\s+(.+)$").find(candidate)
                    } ?: break
                    items += item.groupValues[1].trim()
                    index += 1
                }
                result += YingSemanticBlock(
                    type = "list",
                    ordered = isOrdered,
                    items = items,
                    itemRuns = items.map(::markdownRuns),
                )
                continue
            }
            val paragraph = mutableListOf(line)
            index += 1
            while (index < lines.size) {
                val next = lines[index].trim()
                if (
                    next.isBlank() ||
                    next.startsWith("#") ||
                    next.startsWith(">") ||
                    next.startsWith("```") ||
                    next.startsWith("|") ||
                    Regex("^[-*+]\\s+").containsMatchIn(next) ||
                    Regex("^\\d+[.)]\\s+").containsMatchIn(next) ||
                    imagePattern.matches(next)
                ) {
                    break
                }
                paragraph += lines[index]
                index += 1
            }
            val text = paragraph.joinToString("\n").trim()
            result += YingSemanticBlock(
                type = "paragraph",
                text = text,
                runs = markdownRuns(text),
            )
        }
        return result
    }

    private fun markdownRuns(value: String): List<YingSemanticRun> {
        val token = Regex(
            """\*\*([^*\n]+)\*\*|__([^_\n]+)__|\*([^*\n]+)\*|_([^_\n]+)_|\[([^\]]+)]\(([^)]+)\)""",
        )
        val runs = mutableListOf<YingSemanticRun>()
        var cursor = 0
        token.findAll(value).forEach { match ->
            if (match.range.first > cursor) {
                runs += YingSemanticRun(
                    value.substring(cursor, match.range.first),
                )
            }
            when {
                match.groupValues[1].isNotEmpty() -> runs += YingSemanticRun(
                    text = match.groupValues[1],
                    bold = true,
                )
                match.groupValues[2].isNotEmpty() -> runs += YingSemanticRun(
                    text = match.groupValues[2],
                    bold = true,
                )
                match.groupValues[3].isNotEmpty() -> runs += YingSemanticRun(
                    text = match.groupValues[3],
                    italic = true,
                )
                match.groupValues[4].isNotEmpty() -> runs += YingSemanticRun(
                    text = match.groupValues[4],
                    italic = true,
                )
                else -> runs += YingSemanticRun(
                    text = match.groupValues[5],
                    link = match.groupValues[6],
                )
            }
            cursor = match.range.last + 1
        }
        if (cursor < value.length) {
            runs += YingSemanticRun(value.substring(cursor))
        }
        return runs.ifEmpty { listOf(YingSemanticRun(value)) }
    }

    private fun markdownCells(line: String): List<String> =
        line.trim().trim('|').split('|').map { it.trim() }

    private const val MAX_TITLE_CHARS = 300
    private const val MAX_BODY_CHARS = 100_000
}
