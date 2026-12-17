package com.xiaoying.journal

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.jsoup.Jsoup

internal object JournalHtmlDraftNormalizer {
    fun normalize(
        bodyHtml: String,
        clientEntryId: String,
        firstAttachmentIndex: Int = 0,
        replacementPaths: Map<String, String> = emptyMap(),
    ): String {
        if (bodyHtml.isBlank() || clientEntryId.isBlank()) return bodyHtml
        val offset = firstAttachmentIndex.coerceAtLeast(0)
        val expanded = bodyHtml.replace(
            Regex("""(data-snippet-html=")([^"]*)(")"""),
        ) { match ->
            val decoded = runCatching {
                URLDecoder.decode(
                    match.groupValues[2],
                    StandardCharsets.UTF_8.name(),
                )
            }.getOrNull() ?: return@replace match.value
            val updated = replaceDraftReferences(
                decoded,
                clientEntryId,
                offset,
                replacementPaths,
            )
            val encoded = URLEncoder.encode(
                updated,
                StandardCharsets.UTF_8.name(),
            ).replace("+", "%20")
            match.groupValues[1] + encoded + match.groupValues[3]
        }
        return replaceDraftReferences(
            expanded,
            clientEntryId,
            offset,
            replacementPaths,
        )
    }

    fun withoutAttachment(
        bodyHtml: String,
        attachmentId: String,
    ): String {
        val id = attachmentId.trim()
        if (bodyHtml.isBlank() || id.isBlank()) return bodyHtml
        val expanded = bodyHtml.replace(
            Regex("""(data-snippet-html=")([^"]*)(")"""),
        ) { match ->
            val decoded = runCatching {
                URLDecoder.decode(
                    match.groupValues[2],
                    StandardCharsets.UTF_8.name(),
                )
            }.getOrNull() ?: return@replace match.value
            val updated = removeAttachmentReferences(decoded, id)
            val encoded = URLEncoder.encode(
                updated,
                StandardCharsets.UTF_8.name(),
            ).replace("+", "%20")
            match.groupValues[1] + encoded + match.groupValues[3]
        }
        return removeAttachmentReferences(expanded, id)
    }

    private fun removeAttachmentReferences(
        html: String,
        attachmentId: String,
    ): String {
        val doc = Jsoup.parseBodyFragment(html)
        val targets = doc.select(
            "[data-attachment-id],[data-media-item]",
        ).filter { element ->
            element.attr("data-attachment-id") == attachmentId ||
                element.attr("data-media-item") == attachmentId
        }
        if (targets.isEmpty()) return html
        val groups = doc.select(
            "figure[data-media-gallery],[data-media-gallery='true']," +
                "[data-media-preset],.polaroids,.filmstrip," +
                ".gallery-grid,.media-duo,.photo-big",
        )
        targets.toSet().forEach { target ->
            val removable = target.closest(
                "figure[data-media-item],[data-media-item]",
            ) ?: target
            removable.remove()
        }
        groups.forEach { group ->
            val encodedItems = group.attr("data-media-items")
            if (encodedItems.isNotBlank()) {
                runCatching {
                    val array = JSONArray(
                        URLDecoder.decode(
                            encodedItems,
                            StandardCharsets.UTF_8.name(),
                        ),
                    )
                    val remaining = JSONArray()
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        if (item.optString("attachmentId") != attachmentId) {
                            remaining.put(item)
                        }
                    }
                    if (remaining.length() == 0) {
                        group.remove()
                    } else {
                        group.attr(
                            "data-media-items",
                            URLEncoder.encode(
                                remaining.toString(),
                                StandardCharsets.UTF_8.name(),
                            ).replace("+", "%20"),
                        )
                    }
                }
            } else if (
                group.select("img,video,audio").isEmpty()
            ) {
                group.remove()
            }
        }
        doc.select("section.block").forEach { block ->
            if (
                block.select("img,video,audio,table,p,li,blockquote")
                    .isEmpty()
            ) {
                block.remove()
            }
        }
        return doc.body().html()
    }

    private fun replaceDraftReferences(
        html: String,
        clientEntryId: String,
        firstAttachmentIndex: Int,
        replacementPaths: Map<String, String>,
    ): String = normalizeGalleryDraftItems(
        replacementPaths.entries.fold(html) { value, entry ->
            value.replace(entry.key, entry.value)
        },
        clientEntryId,
        firstAttachmentIndex,
    )
        .replace(
            Regex("""(data-attachment-id=["'])draft-(\d+)"""),
        ) { match ->
            val index = match.groupValues[2].toIntOrNull()
                ?: return@replace match.value
            "${match.groupValues[1]}local-$clientEntryId-" +
                (firstAttachmentIndex + index)
        }
        .replace(
            Regex("""attachment:draft-(\d+)"""),
        ) { match ->
            val index = match.groupValues[1].toIntOrNull()
                ?: return@replace match.value
            "attachment:local-$clientEntryId-" +
                (firstAttachmentIndex + index)
        }

    private fun normalizeGalleryDraftItems(
        html: String,
        clientEntryId: String,
        firstAttachmentIndex: Int,
    ): String = html.replace(
        Regex("""(data-media-items=")([^"]*)(")"""),
    ) { match ->
        val decoded = runCatching {
            URLDecoder.decode(
                match.groupValues[2],
                StandardCharsets.UTF_8.name(),
            )
        }.getOrNull() ?: return@replace match.value
        val items = runCatching { JSONArray(decoded) }.getOrNull()
            ?: return@replace match.value
        var changed = false
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val attachmentId = item.optString("attachmentId")
            val draftIndex = Regex("""^draft-(\d+)$""")
                .matchEntire(attachmentId)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?: continue
            item.put(
                "attachmentId",
                "local-$clientEntryId-" + (firstAttachmentIndex + draftIndex),
            )
            changed = true
        }
        if (!changed) return@replace match.value
        val encoded = URLEncoder.encode(
            items.toString(),
            StandardCharsets.UTF_8.name(),
        ).replace("+", "%20")
        match.groupValues[1] + encoded + match.groupValues[3]
    }
}
