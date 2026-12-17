package com.xiaoying.journal

import org.json.JSONObject

data class JournalTimelineMediaCandidate(
    val attachmentId: String,
    val fileName: String,
    val mimeType: String,
    val kind: String,
    val itemIndex: Int,
)

data class JournalTimelineMediaPlan(
    val batch: List<JournalTimelineMediaCandidate>,
    val remaining: Int,
)

object JournalTimelineMediaPrefetchPolicy {
    const val DEFAULT_BATCH_LIMIT = 6
    const val MAX_VIDEO_COVERS_PER_BATCH = 2

    private data class Ranked(
        val candidate: JournalTimelineMediaCandidate,
        val effectiveIndex: Int,
        val priority: Int,
    )

    fun plan(
        payload: JSONObject,
        needsCache: (attachmentId: String, kind: String) -> Boolean,
        limit: Int = DEFAULT_BATCH_LIMIT,
    ): JournalTimelineMediaPlan {
        val items = payload.optJSONArray("items")
            ?: return JournalTimelineMediaPlan(emptyList(), 0)
        val ranked = mutableListOf<Ranked>()
        for (itemIndex in 0 until items.length()) {
            val item = items.optJSONObject(itemIndex) ?: continue
            val flagged = item.optBoolean("is_pinned", false) ||
                item.optBoolean("is_favorite", false) ||
                item.optBoolean("local_pending", false)
            val effectiveIndex =
                if (flagged) minOf(itemIndex, 2) else itemIndex
            val priority = when {
                item.optBoolean("local_pending", false) -> 0
                item.optBoolean("is_pinned", false) ||
                    item.optBoolean("is_favorite", false) -> 1
                else -> 2
            }
            val attachments = item.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment =
                    attachments.optJSONObject(attachmentIndex) ?: continue
                val id = attachment.optString("id").trim()
                val mime = attachment.optString("mime_type").trim()
                if (id.isBlank()) continue
                val kind = when {
                    mime.startsWith("image/") -> "image"
                    mime.startsWith("audio/") -> "audio"
                    mime.startsWith("video/") -> "video-cover"
                    else -> continue
                }
                if (!needsCache(id, kind)) continue
                ranked += Ranked(
                    candidate = JournalTimelineMediaCandidate(
                        attachmentId = id,
                        fileName = attachment.optString("file_name"),
                        mimeType = mime,
                        kind = kind,
                        itemIndex = itemIndex,
                    ),
                    effectiveIndex = effectiveIndex,
                    priority = priority,
                )
            }
        }
        val sorted = ranked.sortedWith(
            compareBy<Ranked> { it.effectiveIndex }
                .thenBy { it.priority }
                .thenBy { it.candidate.itemIndex }
                .thenBy {
                    it.candidate.attachmentId
                },
        )
        val batch = mutableListOf<JournalTimelineMediaCandidate>()
        var videoCovers = 0
        for (entry in sorted) {
            if (batch.size >= limit.coerceAtLeast(1)) break
            if (entry.candidate.kind == "video-cover") {
                if (videoCovers >= MAX_VIDEO_COVERS_PER_BATCH) continue
                videoCovers += 1
            }
            batch += entry.candidate
        }
        return JournalTimelineMediaPlan(
            batch = batch,
            remaining = (sorted.size - batch.size).coerceAtLeast(0),
        )
    }
}
