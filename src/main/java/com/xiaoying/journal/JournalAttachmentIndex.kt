package com.xiaoying.journal

import java.io.File
import org.json.JSONObject

object JournalAttachmentIndex {
    fun withExistingCachePaths(
        payload: JSONObject,
        cachedPathFor: (attachmentId: String) -> String?,
    ): JSONObject {
        val items = payload.optJSONArray("items") ?: return payload
        for (itemIndex in 0 until items.length()) {
            val attachments = items
                .optJSONObject(itemIndex)
                ?.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                val id = attachment.optString("id")
                val path = cachedPathFor(id)
                if (path.isNullOrBlank()) {
                    val existing = attachment.optString("cached_path")
                    if (existing.isBlank() || !File(existing).isFile) {
                        attachment.remove("cached_path")
                    }
                } else {
                    attachment.put("cached_path", path)
                }
            }
        }
        return payload
    }

    fun withMediaMetadata(
        payload: JSONObject,
        metadataFor: (attachmentId: String) -> JSONObject?,
    ): JSONObject {
        val items = payload.optJSONArray("items") ?: return payload
        for (itemIndex in 0 until items.length()) {
            val attachments = items
                .optJSONObject(itemIndex)
                ?.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                val id = attachment.optString("id")
                val metadata = metadataFor(id) ?: continue
                val keys = metadata.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = metadata.get(key)
                    if (
                        value is String &&
                        value.isBlank() &&
                        attachment.optString(key).isNotBlank()
                    ) {
                        continue
                    }
                    attachment.put(key, value)
                }
            }
        }
        return payload
    }
}
