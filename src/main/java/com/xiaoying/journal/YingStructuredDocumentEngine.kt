package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

class YingStructuredDocumentEngine(
    private val workspace: YingWorkspaceStore,
) {
    fun execute(validated: YingValidatedToolCall): JSONObject {
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "spreadsheet_read" -> read(args)
            "spreadsheet_update" -> update(args)
            "spreadsheet_report" -> report(args)
            "mind_map_create" -> mindMap(args)
            "mind_map_read" -> mindMapRead(args)
            "mind_map_update" -> mindMapUpdate(args)
            else -> throw IllegalArgumentException(
                "Unsupported structured document tool.",
            )
        }
    }

    private fun read(args: JSONObject): JSONObject {
        val path = requiredPath(args)
        val maxRows = args.optInt("maxRows", DEFAULT_ROWS)
            .coerceIn(1, MAX_ROWS)
        val sheets = selectSheets(
            sheets(path),
            args.optString("sheet").trim(),
        )
        val result = JSONArray()
        sheets.take(MAX_SHEETS).forEach { sheet ->
            val rows = JSONArray()
            sheet.rows.take(maxRows).forEach { row ->
                rows.put(
                    JSONArray(
                        row.take(MAX_COLUMNS).map { value ->
                            value ?: ""
                        },
                    ),
                )
            }
            result.put(
                JSONObject()
                    .put("name", sheet.name)
                    .put("rows", rows)
                    .put("truncated", sheet.rows.size > maxRows),
            )
        }
        return JSONObject()
            .put("path", path)
            .put("format", extension(path))
            .put("sheets", result)
    }

    private fun update(args: JSONObject): JSONObject {
        val path = requiredPath(args)
        require(extension(path) == "xlsx") {
            "Only XLSX workbooks can be updated."
        }
        val updates = args.optJSONArray("updates") ?: JSONArray()
        val appendRows = args.optJSONArray("appendRows") ?: JSONArray()
        require(updates.length() <= MAX_UPDATES) {
            "Too many spreadsheet cell updates."
        }
        require(appendRows.length() <= MAX_APPEND_ROWS) {
            "Too many appended spreadsheet rows."
        }
        require(updates.length() > 0 || appendRows.length() > 0) {
            "Spreadsheet updates are required."
        }
        val file = workspace.canonicalFile(path)
        val workbook = ZipInputStream(file.inputStream().buffered()).use {
            readZip(it)
        }
        val (sheetName, sheetPath) = sheetTarget(
            workbook,
            args.optString("sheet").trim(),
        )
        val sheetBytes = workbook[sheetPath]
            ?: throw IllegalArgumentException(
                "The worksheet data for $sheetName is missing.",
            )
        val document = parseXml(sheetBytes)
        val sheetData = firstChild(
            document.documentElement,
            "sheetData",
        ) ?: throw IllegalArgumentException(
            "The worksheet has no editable rows.",
        )
        var updatedCells = 0
        for (index in 0 until updates.length()) {
            val item = updates.optJSONObject(index)
                ?: throw IllegalArgumentException(
                    "Spreadsheet updates must be objects.",
                )
            val reference = item.optString("cell").trim().uppercase()
            val coordinate = cellCoordinate(reference)
            setCell(
                document,
                sheetData,
                coordinate,
                item.optString("value"),
            )
            updatedCells += 1
        }
        var appendedRows = 0
        if (appendRows.length() > 0) {
            var nextRow = directChildren(sheetData, "row")
                .mapNotNull {
                    it.getAttribute("r").toIntOrNull()
                }
                .maxOrNull()
                ?.plus(1)
                ?: 1
            for (index in 0 until appendRows.length()) {
                val values = appendRows.optJSONArray(index)
                    ?: throw IllegalArgumentException(
                        "Appended rows must be arrays.",
                    )
                require(values.length() <= MAX_COLUMNS) {
                    "Appended row has too many cells."
                }
                val row = ensureRow(
                    document,
                    sheetData,
                    nextRow,
                )
                for (column in 0 until values.length()) {
                    setCell(
                        document,
                        row,
                        CellCoordinate(
                            row = nextRow,
                            column = column + 1,
                        ),
                        values.optString(column),
                    )
                }
                appendedRows += 1
                nextRow += 1
            }
        }
        workbook[sheetPath] = serializeXml(document)
        workspace.writeBytes(path, writeZip(workbook))
        return JSONObject()
            .put("path", path)
            .put("sheet", sheetName)
            .put("updatedCells", updatedCells)
            .put("appendedRows", appendedRows)
    }

    private fun report(args: JSONObject): JSONObject {
        val sourcePath = requiredPath(args)
        val sheet = selectSheets(
            sheets(sourcePath),
            args.optString("sheet").trim(),
        ).firstOrNull()
            ?: throw IllegalArgumentException(
                "The spreadsheet has no readable sheet.",
            )
        val title = args.optString("title").trim().ifBlank {
            sourcePath.substringAfterLast('/').substringBeforeLast('.')
        }.take(200)
        val requested = args.optString("pathOut").trim()
        val outputPath = requested.ifBlank {
            "reports/" +
                sourcePath.substringAfterLast('/')
                    .substringBeforeLast('.') +
                "-report.html"
        }
        require(extension(outputPath) == "html") {
            "Spreadsheet reports must use an HTML path."
        }
        val rows = sheet.rows
            .take(MAX_REPORT_ROWS)
            .joinToString("") { row ->
                "<tr>" +
                    row.take(MAX_COLUMNS)
                        .joinToString("") {
                            "<td>${html(it.orEmpty())}</td>"
                        } +
                    "</tr>"
            }
        val html = reportHtml(title, sheet.name, rows)
        workspace.writeText(outputPath, html)
        return JSONObject()
            .put("path", outputPath)
            .put("sourcePath", sourcePath)
            .put("title", title)
            .put("sheet", sheet.name)
            .put("rows", minOf(sheet.rows.size, MAX_REPORT_ROWS))
    }

    private fun mindMap(args: JSONObject): JSONObject {
        val title = args.optString("title").trim().take(200)
        val outline = args.optString("outline").trim()
        val document = YingMindMapDocument.fromOutline(title, outline)
        val requested = args.optString("path").trim()
        val base = YingMindMapDocument.basePath(requested, title)
        writeMindMap(base, document)
        return mindMapPayload(base, document)
    }

    private fun mindMapRead(args: JSONObject): JSONObject {
        val base = YingMindMapDocument.basePath(requiredPath(args))
        val document = loadMindMap(base)
        return mindMapPayload(base, document)
    }

    private fun mindMapUpdate(args: JSONObject): JSONObject {
        val base = YingMindMapDocument.basePath(requiredPath(args))
        val document = loadMindMap(base)
        val expected = args.optString("expectedRevision").trim()
        require(expected.isNotBlank()) { "expectedRevision is required." }
        if (expected != document.revision()) {
            throw IllegalStateException(
                "STALE_MIND_MAP: The mind map changed after it was read. " +
                    "Read it again before updating.",
            )
        }
        val operations = args.optJSONArray("operations") ?: JSONArray()
        val changes = document.applyOperations(operations)
        writeMindMap(base, document)
        return mindMapPayload(base, document)
            .put("operationCount", changes.length())
            .put("changes", changes)
    }

    private fun loadMindMap(base: String): YingMindMapDocument {
        val mapPath = "$base.map.json"
        val markdownPath = "$base.md"
        val sidecar = runCatching {
            workspace.readText(mapPath)
        }.getOrNull()
        if (sidecar != null) {
            val document = YingMindMapDocument.fromStorageText(sidecar)
                ?: throw IllegalArgumentException(
                    "Mind-map metadata is invalid: $mapPath",
                )
            val markdown = runCatching {
                workspace.readText(markdownPath)
            }.getOrNull()
            if (
                markdown != null &&
                markdown.replace("\r\n", "\n").trimEnd() !=
                document.renderMarkdown().trimEnd()
            ) {
                throw IllegalStateException(
                    "STALE_MIND_MAP: Markdown was changed outside Ying. " +
                        "Read or rebuild the map before updating it.",
                )
            }
            return document
        }
        return YingMindMapDocument.fromMarkdown(
            workspace.readText(markdownPath),
        )
    }

    private fun writeMindMap(
        base: String,
        document: YingMindMapDocument,
    ) {
        workspace.writeText(
            "$base.map.json",
            document.toStorageJson().toString(),
        )
        workspace.writeText("$base.md", document.renderMarkdown())
        workspace.writeText("$base.html", document.renderHtml())
    }

    private fun mindMapPayload(
        base: String,
        document: YingMindMapDocument,
    ): JSONObject {
        val htmlPath = "$base.html"
        return JSONObject()
            .put("path", htmlPath)
            .put("title", document.root.text)
            .put("revision", document.revision())
            .put("root", document.toPublicJson().getJSONObject("root"))
            .put("markdownPath", "$base.md")
            .put("htmlPath", htmlPath)
            .put("mapPath", "$base.map.json")
    }

    private fun sheets(path: String): List<SpreadsheetSheet> {
        val file = workspace.canonicalFile(path)
        return when (extension(path)) {
            "csv" -> listOf(
                SpreadsheetSheet("CSV", parseCsv(file.readText())),
            )
            "xlsx" -> readXlsx(file)
            else -> throw IllegalArgumentException(
                "Spreadsheet path must be XLSX or CSV.",
            )
        }
    }

    private fun selectSheets(
        sheets: List<SpreadsheetSheet>,
        requested: String,
    ): List<SpreadsheetSheet> {
        if (requested.isBlank()) return sheets.take(MAX_SHEETS)
        val match = sheets.firstOrNull {
            it.name.equals(requested, ignoreCase = true)
        } ?: throw IllegalArgumentException(
            "Worksheet not found: $requested. Available: " +
                sheets.joinToString { it.name },
        )
        return listOf(match)
    }

    private fun readXlsx(file: File): List<SpreadsheetSheet> {
        val entries = ZipInputStream(file.inputStream().buffered()).use {
            readZip(it)
        }
        val shared = sharedStrings(entries["xl/sharedStrings.xml"])
        val workbook = entries["xl/workbook.xml"]
            ?: throw IllegalArgumentException(
                "The workbook metadata is missing.",
            )
        val relationships = relationTargets(
            entries["xl/_rels/workbook.xml.rels"],
        )
        val workbookDocument = parseXml(workbook)
        val sheets = directChildren(
            workbookDocument.documentElement,
            "sheets",
        ).flatMap { directChildren(it, "sheet") }
        return sheets.take(MAX_SHEETS).mapNotNull { sheet ->
            val relationshipId = sheet
                .getAttributeNS(REL_NS, "id")
                .ifBlank { sheet.getAttribute("r:id") }
            val target = relationships[relationshipId]
                ?: return@mapNotNull null
            val entryName = normalizeWorksheetPath(target)
            val bytes = entries[entryName] ?: return@mapNotNull null
            SpreadsheetSheet(
                name = sheet.getAttribute("name").ifBlank { "Sheet" },
                rows = worksheetRows(bytes, shared),
            )
        }
    }

    private fun worksheetRows(
        bytes: ByteArray,
        shared: List<String>,
    ): List<List<String?>> {
        val document = parseXml(bytes)
        val rows = directChildren(
            document.documentElement,
            "sheetData",
        ).flatMap { directChildren(it, "row") }
        val indexed = sortedMapOf<Int, List<String?>>()
        rows.forEachIndexed { order, row ->
            val rowIndex = row.getAttribute("r").toIntOrNull()
                ?: (order + 1)
            if (rowIndex > MAX_ROWS) return@forEachIndexed
            val values = sortedMapOf<Int, String>()
            directChildren(row, "c").forEach { cell ->
                val coordinate = runCatching {
                    cellCoordinate(cell.getAttribute("r"))
                }.getOrNull() ?: return@forEach
                if (coordinate.column > MAX_COLUMNS) {
                    return@forEach
                }
                values[coordinate.column] = cellText(cell, shared)
            }
            if (values.isNotEmpty()) {
                val rowValues = MutableList<String?>(
                    values.keys.maxOrNull() ?: 0,
                ) { null }
                values.forEach { (column, value) ->
                    rowValues[column - 1] = value
                }
                indexed[rowIndex] = rowValues
            }
        }
        if (indexed.isEmpty()) return emptyList()
        return (1..(indexed.keys.maxOrNull() ?: 0)).map {
            indexed[it] ?: emptyList()
        }
    }

    private fun cellText(
        cell: Element,
        shared: List<String>,
    ): String = when (cell.getAttribute("t")) {
        "inlineStr" -> directChildren(cell, "is")
            .flatMap { directChildren(it, "t") }
            .joinToString("") { it.textContent }
        "s" -> directChildren(cell, "v")
            .firstOrNull()
            ?.textContent
            ?.toIntOrNull()
            ?.let { shared.getOrNull(it) }
            .orEmpty()
        else -> directChildren(cell, "v")
            .firstOrNull()
            ?.textContent
            .orEmpty()
    }

    private fun sharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val document = parseXml(bytes)
        return directChildren(
            document.documentElement,
            "si",
        ).map { item ->
            directChildren(item, "t")
                .joinToString("") { it.textContent }
        }
    }

    private fun relationTargets(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val document = parseXml(bytes)
        return directChildren(document.documentElement, "Relationship")
            .associate {
                it.getAttribute("Id") to it.getAttribute("Target")
            }
    }

    private fun sheetTarget(
        entries: Map<String, ByteArray>,
        requested: String,
    ): Pair<String, String> {
        val workbook = entries["xl/workbook.xml"]
            ?: throw IllegalArgumentException(
                "The workbook metadata is missing.",
            )
        val relationships = relationTargets(
            entries["xl/_rels/workbook.xml.rels"],
        )
        val document = parseXml(workbook)
        val sheets = directChildren(
            document.documentElement,
            "sheets",
        ).flatMap { directChildren(it, "sheet") }
        require(sheets.isNotEmpty()) {
            "The workbook has no sheets."
        }
        val sheet = if (requested.isBlank()) {
            sheets.first()
        } else {
            sheets.firstOrNull {
                it.getAttribute("name")
                    .equals(requested, ignoreCase = true)
            } ?: throw IllegalArgumentException(
                "Worksheet not found: $requested. Available: " +
                    sheets.joinToString {
                        it.getAttribute("name").ifBlank { "Sheet" }
                    },
            )
        }
        val sheetName = sheet.getAttribute("name").ifBlank { "Sheet" }
        val relationshipId = sheet
            .getAttributeNS(REL_NS, "id")
            .ifBlank { sheet.getAttribute("r:id") }
        val target = relationships[relationshipId]
            ?: throw IllegalArgumentException(
                "The worksheet relationship for $sheetName is missing.",
            )
        return sheetName to normalizeWorksheetPath(target)
    }

    private fun setCell(
        document: Document,
        parent: Element,
        coordinate: CellCoordinate,
        value: String,
    ) {
        val row = if (parent.localName == "row") {
            parent
        } else {
            ensureRow(document, parent, coordinate.row)
        }
        val existing = directChildren(row, "c")
            .firstOrNull {
                it.getAttribute("r").equals(
                    coordinate.reference,
                    ignoreCase = true,
                )
            }
        existing?.let(row::removeChild)
        val cell = document.createElementNS(MAIN_NS, "c")
        cell.setAttribute("r", coordinate.reference)
        cell.setAttribute("t", "inlineStr")
        val inline = document.createElementNS(MAIN_NS, "is")
        val text = document.createElementNS(MAIN_NS, "t")
        text.setAttributeNS(XML_NS, "xml:space", "preserve")
        text.textContent = value
        inline.appendChild(text)
        cell.appendChild(inline)
        val nextCell = directChildren(row, "c").firstOrNull {
            runCatching {
                cellCoordinate(it.getAttribute("r")).column >
                    coordinate.column
            }.getOrDefault(false)
        }
        if (nextCell == null) {
            row.appendChild(cell)
        } else {
            row.insertBefore(cell, nextCell)
        }
    }

    private fun ensureRow(
        document: Document,
        sheetData: Element,
        rowIndex: Int,
    ): Element {
        require(rowIndex in 1..MAX_ROWS) {
            "Spreadsheet row is outside the supported range."
        }
        directChildren(sheetData, "row").firstOrNull {
            it.getAttribute("r").toIntOrNull() == rowIndex
        }?.let { return it }
        val row = document.createElementNS(MAIN_NS, "row")
        row.setAttribute("r", rowIndex.toString())
        val nextRow = directChildren(sheetData, "row").firstOrNull {
            (it.getAttribute("r").toIntOrNull() ?: Int.MAX_VALUE) >
                rowIndex
        }
        if (nextRow == null) {
            sheetData.appendChild(row)
        } else {
            sheetData.insertBefore(row, nextRow)
        }
        return row
    }

    private fun parseCsv(text: String): List<List<String>> {
        require(text.length <= MAX_REPORT_CHARS) {
            "CSV data is too large."
        }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val value = StringBuilder()
        var quoted = false
        var index = 0
        fun finishCell() {
            row += value.toString()
            value.clear()
        }
        fun finishRow() {
            finishCell()
            rows += row
            row = mutableListOf()
        }
        while (index < text.length) {
            val character = text[index]
            when {
                character == '"' && quoted &&
                    text.getOrNull(index + 1) == '"' -> {
                    value.append('"')
                    index += 1
                }
                character == '"' -> quoted = !quoted
                character == ',' && !quoted -> finishCell()
                (character == '\n' || character == '\r') && !quoted -> {
                    finishRow()
                    if (
                        character == '\r' &&
                        text.getOrNull(index + 1) == '\n'
                    ) {
                        index += 1
                    }
                }
                else -> value.append(character)
            }
            index += 1
        }
        if (value.isNotEmpty() || row.isNotEmpty()) finishRow()
        return rows.take(MAX_REPORT_ROWS)
    }

    private fun reportHtml(
        title: String,
        sheetName: String,
        rows: String,
    ): String = """
        <!doctype html>
        <html lang="zh-CN">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <title>${html(title)}</title>
          <style>
            :root{color-scheme:light}
            body{margin:0;background:#f7f2ef;color:#332d2f;font:15px/1.6 system-ui,-apple-system,"Noto Sans SC",sans-serif}
            main{max-width:1080px;margin:auto;padding:28px 18px 56px}
            h1{font-size:28px;line-height:1.2;margin:0 0 5px}
            p{color:#756965;margin:0 0 22px}
            .table{overflow:auto;border:1px solid #e5d7d1;border-radius:12px;background:#fffaf7}
            table{width:100%;border-collapse:collapse;min-width:560px}
            td{padding:9px 11px;border-bottom:1px solid #eadfda;border-right:1px solid #eadfda;white-space:pre-wrap;overflow-wrap:anywhere}
            tr:last-child td{border-bottom:0}
            td:last-child{border-right:0}
          </style>
        </head>
        <body><main><h1>${html(title)}</h1><p>${html(sheetName)}</p>
          <div class="table"><table><tbody>$rows</tbody></table></div>
        </main></body></html>
    """.trimIndent()

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            listOf(
                "http://apache.org/xml/features/disallow-doctype-decl" to
                    true,
                "http://xml.org/sax/features/external-general-entities" to
                    false,
                "http://xml.org/sax/features/external-parameter-entities" to
                    false,
            ).forEach { (feature, enabled) ->
                runCatching { setFeature(feature, enabled) }
            }
        }
        return factory.newDocumentBuilder().parse(
            ByteArrayInputStream(bytes),
        )
    }

    private fun serializeXml(document: Document): ByteArray {
        val output = ByteArrayOutputStream()
        TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no")
        }.transform(
            DOMSource(document),
            StreamResult(output),
        )
        return output.toByteArray()
    }

    private fun readZip(zip: ZipInputStream): LinkedHashMap<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory) {
                val bytes = zip.readBytes()
                total += bytes.size
                require(total <= MAX_WORKBOOK_BYTES) {
                    "Workbook archive is too large."
                }
                require(entries.size < MAX_ZIP_ENTRIES) {
                    "Workbook archive has too many parts."
                }
                entries[entry.name.replace('\\', '/')] = bytes
            }
            zip.closeEntry()
        }
        return entries
    }

    private fun writeZip(entries: Map<String, ByteArray>): ByteArray {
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

    private fun directChildren(
        parent: Element,
        localName: String,
    ): List<Element> = buildList {
        var child = parent.firstChild
        while (child != null) {
            val next = child.nextSibling
            if (
                child.nodeType == Node.ELEMENT_NODE &&
                (
                    child.localName == localName ||
                        child.nodeName.substringAfter(':') == localName
                    )
            ) {
                add(child as Element)
            }
            child = next
        }
    }

    private fun firstChild(
        parent: Element,
        localName: String,
    ): Element? = directChildren(parent, localName).firstOrNull()

    private fun normalizeWorksheetPath(target: String): String {
        val clean = target.trim().replace('\\', '/')
        return when {
            clean.startsWith("/") -> clean.removePrefix("/")
            clean.startsWith("xl/") -> clean
            else -> "xl/$clean"
        }
    }

    private fun cellCoordinate(reference: String): CellCoordinate {
        val match = CELL_PATTERN.matchEntire(reference.uppercase())
            ?: throw IllegalArgumentException("Invalid A1 cell reference.")
        var column = 0
        match.groupValues[1].forEach { character ->
            column = column * 26 + (character - 'A' + 1)
        }
        val row = match.groupValues[2].toInt()
        require(column in 1..MAX_COLUMNS) {
            "Spreadsheet column is outside the supported range."
        }
        require(row in 1..MAX_ROWS) {
            "Spreadsheet row is outside the supported range."
        }
        return CellCoordinate(row, column)
    }

    private fun requiredPath(args: JSONObject): String =
        args.optString("path").trim().also {
            require(it.isNotBlank()) { "Workspace path is required." }
        }

    private fun extension(path: String): String =
        path.substringAfterLast('.', "").lowercase()

    private fun html(value: String): String = buildString {
        value.forEach { character ->
            append(
                when (character) {
                    '&' -> "&amp;"
                    '<' -> "&lt;"
                    '>' -> "&gt;"
                    '"' -> "&quot;"
                    '\'' -> "&#39;"
                    else -> character
                },
            )
        }
    }

    private data class SpreadsheetSheet(
        val name: String,
        val rows: List<List<String?>>,
    )

    private data class CellCoordinate(
        val row: Int,
        val column: Int,
    ) {
        val reference: String
            get() {
                var value = column
                val letters = StringBuilder()
                while (value > 0) {
                    value -= 1
                    letters.append(('A'.code + value % 26).toChar())
                    value /= 26
                }
                return letters.reverse().toString() + row
            }
    }

    companion object {
        private const val MAIN_NS =
            "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        private const val REL_NS =
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val XML_NS =
            "http://www.w3.org/XML/1998/namespace"
        private const val DEFAULT_ROWS = 100
        private const val MAX_ROWS = 2_000
        private const val MAX_COLUMNS = 26
        private const val MAX_SHEETS = 8
        private const val MAX_UPDATES = 200
        private const val MAX_APPEND_ROWS = 200
        private const val MAX_REPORT_ROWS = 500
        private const val MAX_REPORT_CHARS = 500_000
        private const val MAX_WORKBOOK_BYTES = 25 * 1024 * 1024
        private const val MAX_ZIP_ENTRIES = 4_096
        private val CELL_PATTERN = Regex("^([A-Z]{1,3})([1-9][0-9]{0,6})$")
    }
}
