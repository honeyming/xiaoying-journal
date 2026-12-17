package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

data class YingMindMapNode(
    val id: String,
    var text: String,
    val children: MutableList<YingMindMapNode> = mutableListOf(),
)

class YingMindMapDocument(
    val root: YingMindMapNode,
    var nextId: Int,
) {
    fun revision(): String =
        YingMutationContract.digest(toStorageJson().toString())

    fun toStorageJson(): JSONObject = JSONObject()
        .put("version", VERSION)
        .put("nextId", nextId)
        .put("root", nodeJson(root))

    fun toPublicJson(): JSONObject = JSONObject()
        .put("revision", revision())
        .put("root", nodeJson(root))

    fun renderMarkdown(): String = buildString {
        append("# ").append(root.text).append("\n\n")
        append(renderBranches(root))
    }

    fun renderHtml(): String = """
        <!doctype html>
        <html lang="zh-CN">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <title>${html(root.text)}</title>
          <style>
            :root{color-scheme:light}
            body{margin:0;background:#f7f2ef;color:#332d2f;font:15px/1.55 system-ui,-apple-system,"Noto Sans SC",sans-serif}
            main{max-width:900px;margin:auto;padding:30px 18px 60px}
            h1{font-size:28px;margin:0 0 24px;color:#7b3149}
            ul{list-style:none;margin:0;padding-left:22px;position:relative}
            ul ul{margin-top:8px}
            li{position:relative;margin:8px 0;padding:9px 12px;border:1px solid #e5d7d1;border-radius:10px;background:#fffaf7}
            li:before{content:"";position:absolute;left:-13px;top:19px;width:8px;height:1px;background:#c794a4}
            .root{font-weight:650;border-color:#c794a4}
          </style>
        </head>
        <body><main><h1>${html(root.text)}</h1>${childrenHtml(root)}</main></body></html>
    """.trimIndent()

    fun applyOperations(operations: JSONArray): JSONArray {
        require(operations.length() in 1..MAX_OPERATIONS) {
            "Mind-map update needs 1 to $MAX_OPERATIONS operations."
        }
        val changes = JSONArray()
        for (index in 0 until operations.length()) {
            val operation = operations.optJSONObject(index)
                ?: throw IllegalArgumentException(
                    "Mind-map operations must be objects.",
                )
            val action = operation.optString("action").trim().lowercase()
            changes.put(
                when (action) {
                    "rename" -> renameNode(operation)
                    "insert" -> insertNode(operation)
                    "move" -> moveNode(operation)
                    "delete" -> deleteNode(operation)
                    else -> throw IllegalArgumentException(
                        "Unsupported mind-map action: $action",
                    )
                },
            )
        }
        return changes
    }

    private fun renameNode(operation: JSONObject): JSONObject {
        val id = requiredText(operation, "nodeId")
        val node = find(id)
            ?: throw IllegalArgumentException("Mind-map node not found: $id")
        node.text = requiredText(operation, "text")
        return JSONObject()
            .put("action", "rename")
            .put("nodeId", id)
            .put("text", node.text)
    }

    private fun insertNode(operation: JSONObject): JSONObject {
        val parentId = requiredText(operation, "parentId")
        val parent = find(parentId)
            ?: throw IllegalArgumentException(
                "Mind-map parent not found: $parentId",
            )
        require(depth(parentId) + 1 <= MAX_DEPTH) {
            "Mind-map depth cannot exceed $MAX_DEPTH."
        }
        val at = operation.optInt("index", parent.children.size)
        require(at in 0..parent.children.size) {
            "Insert index is outside the parent's children."
        }
        val node = YingMindMapNode(
            id = "n" + nextId++,
            text = requiredText(operation, "text"),
        )
        parent.children.add(at, node)
        return JSONObject()
            .put("action", "insert")
            .put("nodeId", node.id)
            .put("parentId", parentId)
            .put("index", at)
            .put("text", node.text)
    }

    private fun moveNode(operation: JSONObject): JSONObject {
        val id = requiredText(operation, "nodeId")
        require(id != ROOT_ID) { "The mind-map root cannot be moved." }
        val node = find(id)
            ?: throw IllegalArgumentException("Mind-map node not found: $id")
        val oldParent = parentOf(id)
            ?: throw IllegalArgumentException("Mind-map parent not found: $id")
        val parentId = requiredText(operation, "parentId")
        val newParent = find(parentId)
            ?: throw IllegalArgumentException(
                "Mind-map parent not found: $parentId",
            )
        require(newParent !== node && !contains(node, newParent)) {
            "A mind-map node cannot move below itself."
        }
        val newDepth = depth(parentId) + 1
        require(newDepth + height(node) <= MAX_DEPTH) {
            "Mind-map depth cannot exceed $MAX_DEPTH."
        }
        oldParent.children.remove(node)
        val requested = operation.optInt(
            "index",
            newParent.children.size,
        )
        require(requested in 0..newParent.children.size) {
            "Move index is outside the parent's children."
        }
        newParent.children.add(requested, node)
        return JSONObject()
            .put("action", "move")
            .put("nodeId", id)
            .put("fromParentId", oldParent.id)
            .put("parentId", parentId)
            .put("index", requested)
    }

    private fun deleteNode(operation: JSONObject): JSONObject {
        val id = requiredText(operation, "nodeId")
        require(id != ROOT_ID) { "The mind-map root cannot be deleted." }
        val node = find(id)
            ?: throw IllegalArgumentException("Mind-map node not found: $id")
        val parent = parentOf(id)
            ?: throw IllegalArgumentException("Mind-map parent not found: $id")
        parent.children.remove(node)
        return JSONObject()
            .put("action", "delete")
            .put("nodeId", id)
            .put("parentId", parent.id)
    }

    private fun find(id: String): YingMindMapNode? {
        if (id == ROOT_ID) return root
        return find(root, id)
    }

    private fun find(
        parent: YingMindMapNode,
        id: String,
    ): YingMindMapNode? {
        parent.children.forEach { child ->
            if (child.id == id) return child
            find(child, id)?.let { return it }
        }
        return null
    }

    private fun parentOf(id: String): YingMindMapNode? =
        parentOf(root, id)

    private fun parentOf(
        parent: YingMindMapNode,
        id: String,
    ): YingMindMapNode? {
        if (parent.children.any { it.id == id }) return parent
        parent.children.forEach { child ->
            parentOf(child, id)?.let { return it }
        }
        return null
    }

    private fun depth(id: String): Int {
        if (id == ROOT_ID) return 0
        return depthOf(root, id, 0)
            ?: throw IllegalArgumentException("Mind-map node not found: $id")
    }

    private fun depthOf(
        node: YingMindMapNode,
        id: String,
        depth: Int,
    ): Int? {
        if (node.id == id) return depth
        node.children.forEach { child ->
            depthOf(child, id, depth + 1)?.let { return it }
        }
        return null
    }

    private fun height(node: YingMindMapNode): Int =
        node.children.maxOfOrNull { 1 + height(it) } ?: 0

    private fun contains(
        parent: YingMindMapNode,
        candidate: YingMindMapNode,
    ): Boolean = parent.children.any {
        it === candidate || contains(it, candidate)
    }

    private fun renderBranches(node: YingMindMapNode, level: Int = 0): String =
        buildString {
            node.children.forEach { child ->
                append("  ".repeat(level))
                    .append("- ")
                    .append(child.text)
                    .append('\n')
                append(renderBranches(child, level + 1))
            }
        }

    private fun childrenHtml(node: YingMindMapNode): String {
        if (node.children.isEmpty()) return ""
        return "<ul>" + node.children.joinToString("") { child ->
            "<li${if (child === node.children.first()) " class=\"root\"" else ""}>" +
                html(child.text) +
                childrenHtml(child) +
                "</li>"
        } + "</ul>"
    }

    private fun requiredText(
        source: JSONObject,
        key: String,
    ): String {
        val value = source.optString(key).trim()
            .replace(Regex("\\s+"), " ")
        require(value.isNotBlank()) { "$key is required." }
        require(value.length <= MAX_TEXT_CHARS) {
            "$key is longer than $MAX_TEXT_CHARS characters."
        }
        return value
    }

    private fun nodeJson(node: YingMindMapNode): JSONObject =
        JSONObject()
            .put("id", node.id)
            .put("text", node.text)
            .put(
                "children",
                JSONArray().apply {
                    node.children.forEach { put(nodeJson(it)) }
                },
            )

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

    companion object {
        const val VERSION = 1
        const val MAX_DEPTH = 11
        private const val MAX_OPERATIONS = 100
        private const val MAX_TEXT_CHARS = 500
        private const val MAX_OUTLINE_CHARS = 30_000
        private const val ROOT_ID = "root"

        fun basePath(requested: String, title: String = ""): String {
            val base = requested.trim()
                .removeSuffix(".map.json")
                .removeSuffix(".md")
                .removeSuffix(".html")
            if (base.isNotBlank()) return base
            val cleanTitle = title.trim()
            require(cleanTitle.isNotBlank()) { "Mind-map title is required." }
            val slug = cleanTitle.lowercase()
                .replace(Regex("\\s+"), "-")
                .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .trim('-')
                .take(80)
                .ifBlank { "mind-map" }
            return "maps/$slug"
        }

        fun fromOutline(title: String, outline: String): YingMindMapDocument {
            val cleanTitle = title.trim()
            require(cleanTitle.isNotBlank()) {
                "Mind-map title is required."
            }
            require(cleanTitle.length <= MAX_TEXT_CHARS) {
                "Mind-map title is longer than $MAX_TEXT_CHARS characters."
            }
            require(outline.isNotBlank()) { "Mind-map outline is required." }
            require(outline.length <= MAX_OUTLINE_CHARS) {
                "Mind-map outline is too long."
            }
            val root = parseOutline(cleanTitle, outline)
            assignIds(root)
            return YingMindMapDocument(
                root = root,
                nextId = maxNodeId(root) + 1,
            )
        }

        fun fromMarkdown(text: String): YingMindMapDocument {
            val lines = text.lines()
            val first = lines.indexOfFirst { it.isNotBlank() }
            require(first >= 0) { "Mind-map Markdown is empty." }
            val heading = lines[first].trim()
            val title = if (heading.startsWith("# ")) {
                heading.removePrefix("# ").trim()
            } else {
                "Mind map"
            }
            val outline = if (heading.startsWith("# ")) {
                lines.drop(first + 1).joinToString("\n").trim()
            } else {
                lines.drop(first).joinToString("\n").trim()
            }
            return fromOutline(
                title,
                outline.ifBlank { "- Main idea" },
            )
        }

        fun fromStorageText(text: String): YingMindMapDocument? =
            runCatching {
                val source = JSONObject(text)
                require(source.optInt("version") == VERSION)
                val rootValue = source.optJSONObject("root")
                    ?: error("Mind-map root is missing.")
                val seen = mutableSetOf<String>()
                val root = parseNode(rootValue, 0, seen)
                require(root.id == ROOT_ID)
                YingMindMapDocument(
                    root = root,
                    nextId = source.optInt("nextId", maxNodeId(root) + 1)
                        .coerceAtLeast(maxNodeId(root) + 1),
                )
            }.getOrNull()

        private fun parseOutline(
            title: String,
            outline: String,
        ): YingMindMapNode {
            val root = YingMindMapNode(ROOT_ID, title)
            val stack = mutableListOf(root)
            outline.lineSequence().forEach { raw ->
                val line = raw.trimEnd()
                if (line.isBlank()) return@forEach
                val heading = Regex("^(#{1,6})\\s+(.+)$").find(line)
                val bullet = Regex("^(\\s*)[-*+]\\s+(.+)$").find(line)
                val level = when {
                    heading != null -> heading.groupValues[1].length
                    bullet != null -> {
                        val spaces = bullet.groupValues[1]
                            .replace("\t", "  ").length
                        2 + spaces / 2
                    }
                    else -> 1
                }
                val value = heading?.groupValues?.get(2)
                    ?: bullet?.groupValues?.get(2)
                    ?: line.trim()
                if (value.isBlank()) return@forEach
                val safeLevel = level.coerceIn(1, MAX_DEPTH)
                while (stack.size > safeLevel) stack.removeAt(stack.lastIndex)
                while (stack.size < safeLevel) {
                    val filler = YingMindMapNode("", "")
                    stack.last().children += filler
                    stack += filler
                }
                val node = YingMindMapNode(
                    "",
                    value.trim().take(MAX_TEXT_CHARS),
                )
                stack.last().children += node
                if (stack.size == safeLevel) {
                    stack += node
                } else {
                    stack[safeLevel] = node
                }
            }
            return root
        }

        private fun parseNode(
            value: JSONObject,
            depth: Int,
            seen: MutableSet<String>,
        ): YingMindMapNode {
            require(depth <= MAX_DEPTH)
            val id = value.optString("id").trim()
            require(id.isNotBlank() && seen.add(id))
            val text = value.optString("text").trim()
            require(text.isNotBlank() && text.length <= MAX_TEXT_CHARS)
            val node = YingMindMapNode(id, text)
            val children = value.optJSONArray("children") ?: JSONArray()
            for (index in 0 until children.length()) {
                node.children += parseNode(
                    children.getJSONObject(index),
                    depth + 1,
                    seen,
                )
            }
            return node
        }

        private fun assignIds(node: YingMindMapNode) {
            var next = 1
            fun visit(parent: YingMindMapNode) {
                parent.children.forEach { child ->
                    val assigned = YingMindMapNode(
                        id = "n" + next++,
                        text = child.text,
                        children = child.children,
                    )
                    val index = parent.children.indexOf(child)
                    parent.children[index] = assigned
                    visit(assigned)
                }
            }
            visit(node)
        }

        private fun maxNodeId(root: YingMindMapNode): Int {
            var maximum = 0
            fun visit(node: YingMindMapNode) {
                val number = node.id.removePrefix("n").toIntOrNull() ?: 0
                if (number > maximum) maximum = number
                node.children.forEach(::visit)
            }
            visit(root)
            return maximum
        }
    }
}
