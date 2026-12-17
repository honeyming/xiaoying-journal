package com.xiaoying.journal

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.jsoup.Jsoup

internal data class JournalLegacyDraftReference(
    val draftId: String,
    val index: Int,
    val sourcePath: String = "",
    val fileName: String = "",
    val mimeHint: String = "",
)

internal object JournalLegacyDraftRecovery {
    private val draftIdPattern = Regex("""^draft-(\d+)$""")
    private val draftAttachmentPattern =
        Regex("""attachment:draft-(\d+)""")

    fun references(
        markdown: String,
        bodyHtml: String,
    ): Map<Int, JournalLegacyDraftReference> {
        val references = sortedMapOf<Int, JournalLegacyDraftReference>()
        collectHtmlReferences(bodyHtml, references, 0)
        Regex("""!\[([^\]]*)\]\(attachment:draft-(\d+)\)""")
            .findAll(markdown)
            .forEach { match ->
                val index = match.groupValues[2].toIntOrNull()
                    ?: return@forEach
                merge(
                    references,
                    JournalLegacyDraftReference(
                        draftId = "draft-$index",
                        index = index,
                        fileName = match.groupValues[1].trim(),
                        mimeHint = "image/*",
                    ),
                )
            }
        return references
    }

    fun rewriteMarkdown(
        markdown: String,
        draftIds: Map<Int, String>,
    ): String {
        if (markdown.isBlank() || draftIds.isEmpty()) return markdown
        return draftAttachmentPattern.replace(markdown) { match ->
            val index = match.groupValues[1].toIntOrNull()
            val replacement = index?.let(draftIds::get)
            if (replacement.isNullOrBlank()) {
                match.value
            } else {
                "attachment:$replacement"
            }
        }
    }

    fun pathsByAttachmentId(
        bodyHtml: String,
    ): Map<String, String> {
        if (bodyHtml.isBlank()) return emptyMap()
        val paths = linkedMapOf<String, String>()
        collectSourcePaths(bodyHtml, paths, 0)
        return paths
    }

    fun rewriteHtml(
        bodyHtml: String,
        draftIds: Map<Int, String>,
        replacementPaths: Map<String, String> = emptyMap(),
    ): String {
        if (bodyHtml.isBlank()) return bodyHtml
        val expanded = bodyHtml.replace(
            Regex("""(data-snippet-html=")([^"]*)(")"""),
        ) { match ->
            val decoded = decode(match.groupValues[2])
                ?: return@replace match.value
            val updated = rewriteHtmlCore(
                decoded,
                draftIds,
                replacementPaths,
            )
            match.groupValues[1] + encode(updated) +
                match.groupValues[3]
        }
        return rewriteHtmlCore(expanded, draftIds, replacementPaths)
    }

    private fun collectHtmlReferences(
        bodyHtml: String,
        references: MutableMap<Int, JournalLegacyDraftReference>,
        depth: Int,
    ) {
        if (bodyHtml.isBlank() || depth > 4) return
        val document = Jsoup.parseBodyFragment(bodyHtml)
        document.select("[data-snippet-html]").forEach { wrapper ->
            val decoded = decode(
                wrapper.attr("data-snippet-html"),
            ) ?: return@forEach
            collectHtmlReferences(decoded, references, depth + 1)
        }
        document.select("img[data-attachment-id],video[data-attachment-id]")
            .forEach { node ->
                val draft = draftIndex(
                    node.attr("data-attachment-id"),
                ) ?: return@forEach
                val tag = node.tagName().lowercase()
                val hint = node.attr("data-mime").ifBlank {
                    if (tag == "video") "video/*" else "image/*"
                }
                merge(
                    references,
                    JournalLegacyDraftReference(
                        draftId = "draft-$draft",
                        index = draft,
                        sourcePath = filePath(node.attr("src")),
                        fileName = node.attr("alt")
                            .ifBlank { node.attr("data-caption") }
                            .ifBlank { node.attr("data-file-name") },
                        mimeHint = hint,
                    ),
                )
            }
        document.select("[data-media-items]").forEach { node ->
            val encoded = node.attr("data-media-items")
            val decoded = decode(encoded) ?: return@forEach
            val items = runCatching { JSONArray(decoded) }.getOrNull()
                ?: return@forEach
            for (itemIndex in 0 until items.length()) {
                val item = items.optJSONObject(itemIndex)
                    ?: continue
                val draft = draftIndex(
                    item.optString("attachmentId"),
                ) ?: continue
                val kind = item.optString("kind", "image")
                merge(
                    references,
                    JournalLegacyDraftReference(
                        draftId = "draft-$draft",
                        index = draft,
                        sourcePath = filePath(item.optString("src")),
                        fileName = item.optString("alt"),
                        mimeHint = if (kind == "video") {
                            "video/*"
                        } else {
                            "image/*"
                        },
                    ),
                )
            }
        }
    }

    private fun collectSourcePaths(
        bodyHtml: String,
        paths: MutableMap<String, String>,
        depth: Int,
    ) {
        if (bodyHtml.isBlank() || depth > 4) return
        val document = Jsoup.parseBodyFragment(bodyHtml)
        document.select("[data-snippet-html]").forEach { wrapper ->
            val decoded = decode(
                wrapper.attr("data-snippet-html"),
            ) ?: return@forEach
            collectSourcePaths(decoded, paths, depth + 1)
        }
        document.select("img[data-attachment-id],video[data-attachment-id]")
            .forEach { node ->
                val id = node.attr("data-attachment-id").trim()
                val path = filePath(node.attr("src"))
                if (id.isNotBlank() && path.isNotBlank()) {
                    paths.putIfAbsent(id, path)
                }
            }
        document.select("[data-media-items]").forEach { node ->
            val decoded = decode(node.attr("data-media-items"))
                ?: return@forEach
            val items = runCatching { JSONArray(decoded) }.getOrNull()
                ?: return@forEach
            for (itemIndex in 0 until items.length()) {
                val item = items.optJSONObject(itemIndex)
                    ?: continue
                val id = item.optString("attachmentId").trim()
                val path = filePath(item.optString("src"))
                if (id.isNotBlank() && path.isNotBlank()) {
                    paths.putIfAbsent(id, path)
                }
            }
        }
    }

    private fun rewriteHtmlCore(
        bodyHtml: String,
        draftIds: Map<Int, String>,
        replacementPaths: Map<String, String>,
    ): String {
        var value = rewriteGalleryItems(
            bodyHtml,
            draftIds,
            replacementPaths,
        )
        replacementPaths.forEach { (source, target) ->
            if (source.isNotBlank() && target.isNotBlank()) {
                value = value.replace(
                    "file://$source",
                    "file://$target",
                )
            }
        }
        if (draftIds.isNotEmpty()) {
            value = Regex(
                """(\bdata-attachment-id=["'])draft-(\d+)""",
            ).replace(value) { match ->
                val index = match.groupValues[2].toIntOrNull()
                val replacement = index?.let(draftIds::get)
                if (replacement.isNullOrBlank()) {
                    match.value
                } else {
                    match.groupValues[1] + replacement
                }
            }
            value = rewriteMarkdown(value, draftIds)
        }
        return value
    }

    private fun rewriteGalleryItems(
        bodyHtml: String,
        draftIds: Map<Int, String>,
        replacementPaths: Map<String, String>,
    ): String = Regex("""(data-media-items=")([^"]*)(")""")
        .replace(bodyHtml) { match ->
            val decoded = decode(match.groupValues[2])
                ?: return@replace match.value
            val items = runCatching { JSONArray(decoded) }.getOrNull()
                ?: return@replace match.value
            var changed = false
            for (itemIndex in 0 until items.length()) {
                val item = items.optJSONObject(itemIndex)
                    ?: continue
                val draft = draftIndex(
                    item.optString("attachmentId"),
                )
                if (draft != null) {
                    val replacement = draftIds[draft]
                    if (!replacement.isNullOrBlank()) {
                        item.put("attachmentId", replacement)
                        changed = true
                    }
                }
                val sourcePath = filePath(item.optString("src"))
                val targetPath = replacementPaths[sourcePath]
                if (targetPath != null) {
                    item.put("src", "file://$targetPath")
                    changed = true
                }
            }
            if (!changed) return@replace match.value
            match.groupValues[1] + encode(items.toString()) +
                match.groupValues[3]
        }

    private fun merge(
        references: MutableMap<Int, JournalLegacyDraftReference>,
        next: JournalLegacyDraftReference,
    ) {
        val existing = references[next.index]
        references[next.index] = if (existing == null) {
            next
        } else {
            existing.copy(
                sourcePath = existing.sourcePath.ifBlank {
                    next.sourcePath
                },
                fileName = existing.fileName.ifBlank {
                    next.fileName
                },
                mimeHint = existing.mimeHint.ifBlank {
                    next.mimeHint
                },
            )
        }
    }

    private fun draftIndex(value: String): Int? =
        draftIdPattern.matchEntire(value.trim())
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()

    private fun filePath(value: String): String {
        val source = value.trim()
        if (source.isBlank()) return ""
        if (source.startsWith("file://")) {
            return runCatching { URI(source).path }
                .getOrNull()
                ?.takeIf(String::isNotBlank)
                .orEmpty()
        }
        return if (source.startsWith("/")) source else ""
    }

    private fun decode(value: String): String? = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrNull()

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
}
