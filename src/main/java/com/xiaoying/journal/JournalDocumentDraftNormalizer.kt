package com.xiaoying.journal

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject

internal object JournalDocumentDraftNormalizer {
    private const val SCHEMA = "xiaoying.sakura-document"
    private const val VERSION = 1
    private val draftIdPattern = Regex("""^draft-(\d+)$""")
    private val pathFields = setOf(
        "src",
        "poster",
        "path",
        "local_path",
        "cached_path",
    )

    private data class Context(
        val clientEntryId: String,
        val firstAttachmentIndex: Int,
        val replacementPaths: Map<String, String>,
    )

    fun normalize(
        documentJson: String,
        clientEntryId: String,
        firstAttachmentIndex: Int = 0,
        replacementPaths: Map<String, String> = emptyMap(),
    ): JSONObject? {
        val source = documentJson.trim()
        if (source.isEmpty()) return null
        val root = runCatching { JSONObject(source) }.getOrNull()
            ?: return null
        if (
            root.optString("schema") != SCHEMA ||
            root.optInt("version") != VERSION
        ) {
            return null
        }
        val content = root.optJSONObject("content") ?: return null
        if (content.optString("type") != "doc") return null
        val output = JSONObject(root.toString())
        val context = Context(
            clientEntryId = clientEntryId.trim(),
            firstAttachmentIndex = firstAttachmentIndex.coerceAtLeast(0),
            replacementPaths = replacementPaths,
        )
        normalizeNode(output.optJSONObject("content")!!, context)
        return output
    }

    private fun normalizeNode(node: JSONObject, context: Context) {
        val attrs = node.optJSONObject("attrs")
        if (attrs != null) {
            normalizeAttachmentId(attrs, context)
            pathFields.forEach { key ->
                val value = attrs.optString(key)
                if (value.isNotEmpty()) {
                    attrs.put(key, replacePaths(value, context))
                }
            }
            val items = attrs.optString("items")
            if (items.isNotEmpty()) {
                normalizeEncodedGalleryItems(attrs, items, context)
            }
            val html = attrs.optString("html")
            if (html.isNotEmpty()) {
                attrs.put(
                    "html",
                    JournalHtmlDraftNormalizer.normalize(
                        html,
                        context.clientEntryId,
                        context.firstAttachmentIndex,
                        context.replacementPaths,
                    ),
                )
            }
        }
        val children = node.optJSONArray("content")
        if (children != null) {
            for (index in 0 until children.length()) {
                children.optJSONObject(index)?.let {
                    normalizeNode(it, context)
                }
            }
        }
    }

    private fun normalizeEncodedGalleryItems(
        attrs: JSONObject,
        encoded: String,
        context: Context,
    ) {
        val decoded = runCatching {
            URLDecoder.decode(
                encoded,
                StandardCharsets.UTF_8.name(),
            )
        }.getOrNull() ?: return
        val items = runCatching { JSONArray(decoded) }.getOrNull()
            ?: return
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            normalizeAttachmentId(item, context)
            pathFields.forEach { key ->
                val value = item.optString(key)
                if (value.isNotEmpty()) {
                    item.put(key, replacePaths(value, context))
                }
            }
        }
        attrs.put(
            "items",
            URLEncoder.encode(
                items.toString(),
                StandardCharsets.UTF_8.name(),
            ).replace("+", "%20"),
        )
    }

    private fun normalizeAttachmentId(
        target: JSONObject,
        context: Context,
    ) {
        if (context.clientEntryId.isEmpty()) return
        val current = target.optString("attachmentId").trim()
        val match = draftIdPattern.matchEntire(current) ?: return
        val index = match.groupValues.getOrNull(1)?.toIntOrNull()
            ?: return
        if (index < 0) return
        target.put(
            "attachmentId",
            "local-${context.clientEntryId}-" +
                (context.firstAttachmentIndex + index),
        )
    }

    private fun replacePaths(
        value: String,
        context: Context,
    ): String {
        var output = value
        for ((source, target) in context.replacementPaths) {
            output = output.replace(source, target)
        }
        return output
    }
}
