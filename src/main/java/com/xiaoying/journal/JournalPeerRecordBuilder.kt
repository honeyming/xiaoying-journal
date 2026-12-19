package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object JournalPeerRecordBuilder {
    fun fromTimeline(payload: JSONObject): List<JournalPeerRecord> {
        val items = payload.optJSONArray("items") ?: return emptyList()
        val records = mutableListOf<JournalPeerRecord>()
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            val clientEntryId = entry.optString("client_entry_id")
                .ifBlank { entry.optString("id") }
                .trim()
            if (clientEntryId.isBlank()) continue
            val updatedAt = updatedAt(entry)
            val deletedAt = entry.optString("deleted_at_utc")
                .ifBlank { entry.optString("deleted_at") }
                .takeIf(String::isNotBlank)
            val attachments = entry.optJSONArray("attachments")
                ?: JSONArray()
            val media = JSONArray()
            val attachmentRecords = mutableListOf<JournalPeerRecord>()
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(
                    attachmentIndex,
                ) ?: continue
                media.put(
                    attachmentIdentity(
                        attachment,
                        includeDisplayMetadata = false,
                    ),
                )
                val attachmentId = attachment.optString("id").trim()
                if (attachmentId.isBlank()) continue
                attachmentRecords += JournalPeerRecord(
                    entityType = JournalPeerSyncKeys.ATTACHMENT,
                    businessKey = JournalPeerSyncKeys.attachment(
                        clientEntryId,
                        attachmentId,
                    ),
                    updatedAtUtc = updatedAt,
                    deletedAtUtc = deletedAt,
                    facets = facets(
                        updatedAt = updatedAt,
                        content = attachmentIdentity(
                            attachment,
                            includeDisplayMetadata = true,
                        ),
                    ),
                    payload = JSONObject(attachment.toString()),
                )
            }
            val content = JSONObject()
                .put("body", entry.optString("body"))
                .put("body_html", entry.optString("body_html"))
                .put("transcript", entry.optString("transcript"))
                .put("title", entry.optString("title"))
                .put("tags", copyArray(entry.optJSONArray("tags")))
            entry.optJSONObject("body_document")?.let {
                content.put(
                    "body_document",
                    JSONObject(it.toString()),
                )
            }
            val flags = JSONObject()
                .put("is_private", entry.optBoolean("is_private", false))
                .put(
                    "ai_excluded",
                    JournalAiAccessPolicy.isExcluded(entry),
                )
                .put("is_favorite", entry.optBoolean("is_favorite", false))
                .put("is_pinned", entry.optBoolean("is_pinned", false))
                .put("is_archived", entry.optBoolean("is_archived", false))
                .put("is_task", entry.optBoolean("is_task", false))
                .put("task_done", entry.optBoolean("task_done", false))
            val metadata = JSONObject()
                .put("local_date", entry.optString("local_date"))
                .put("journal_mood", entry.optInt("journal_mood", 0))
                .put(
                    "journal_weather",
                    entry.optJSONObject("journal_weather")?.let {
                        JSONObject(it.toString())
                    } ?: JSONObject.NULL,
                )
                .put("place_name", entry.optString("place_name"))
                .put("place_city", entry.optString("place_city"))
                .put("place_latitude", entry.opt("place_latitude"))
                .put("place_longitude", entry.opt("place_longitude"))
            val facets = linkedMapOf<String, JournalPeerFacetValue>()
            facets[JournalPeerFacets.CONTENT] = JournalPeerFacets.of(
                content,
                updatedAt,
            )
            facets[JournalPeerFacets.FLAGS] = JournalPeerFacets.of(
                flags,
                updatedAt,
            )
            facets[JournalPeerFacets.METADATA] = JournalPeerFacets.of(
                metadata,
                updatedAt,
            )
            facets[JournalPeerFacets.MEDIA] = JournalPeerFacets.of(
                JSONObject().put("attachments", media),
                updatedAt,
            )
            entry.optJSONObject("route")?.let { route ->
                facets[JournalPeerFacets.ROUTE] = JournalPeerFacets.of(
                    JSONObject(route.toString()),
                    updatedAt,
                )
            }
            records +=
                JournalPeerRecord(
                    entityType = JournalPeerSyncKeys.ENTRY,
                    businessKey = JournalPeerSyncKeys.entry(clientEntryId),
                    updatedAtUtc = updatedAt,
                    deletedAtUtc = deletedAt,
                    facets = facets,
                    payload = JSONObject(entry.toString()),
                )
            records += attachmentRecords
        }
        return records
    }

    private fun facets(
        updatedAt: String,
        content: JSONObject,
    ): Map<String, JournalPeerFacetValue> = mapOf(
        JournalPeerFacets.CONTENT to JournalPeerFacets.of(
            content,
            updatedAt,
        ),
    )

    private fun updatedAt(entry: JSONObject): String {
        val candidates = listOf(
            entry.optString("edited_at"),
            entry.optString("updated_at_utc"),
            entry.optString("created_at_utc"),
        )
        val value = candidates.firstOrNull(String::isNotBlank)
            ?: "1970-01-01T00:00:00Z"
        return JournalPeerSyncTime.normalizeUtc(value)
    }

    private fun attachmentIdentity(
        attachment: JSONObject,
        includeDisplayMetadata: Boolean,
    ): JSONObject {
        val identity = JSONObject()
            .put("id", attachment.optString("id"))
            .put("file_name", attachment.optString("file_name"))
            .put("mime_type", attachment.optString("mime_type"))
            .put(
                "content_sha256",
                attachment.optString("content_sha256"),
            )
            .put("byte_size", attachment.optLong("byte_size", 0L))
            .put("width", attachment.optInt("width", 0))
            .put("height", attachment.optInt("height", 0))
            .put("orientation", attachment.optInt("orientation", 0))
        if (includeDisplayMetadata) {
            identity
                .put(
                    "original_path",
                    attachment.optString("original_path"),
                )
                .put(
                    "display_path",
                    attachment.optString("display_path"),
                )
                .put(
                    "thumbnail_path",
                    attachment.optString("thumbnail_path"),
                )
        }
        return identity
    }

    private fun copyArray(source: JSONArray?): JSONArray =
        source?.let { JSONArray(it.toString()) } ?: JSONArray()
}
