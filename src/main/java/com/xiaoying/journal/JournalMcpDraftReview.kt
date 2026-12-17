package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object JournalMcpDraftReview {
    private const val PROTOCOL_VERSION = 1
    private const val PREVIEW_CHARS = 900

    fun build(
        draft: JournalAgentDraft,
        baseEntry: JSONObject?,
        includePreview: Boolean = true,
    ): JSONObject {
        val isEdit = draft.kind == "edit"
        val targetAvailable = !isEdit || baseEntry != null
        val beforeTitle = baseEntry?.optString("title").orEmpty().trim()
        val beforeContent = listOf(
            baseEntry?.optString("body").orEmpty(),
            baseEntry?.optString("transcript").orEmpty(),
        ).firstOrNull(String::isNotBlank).orEmpty().trimEnd()
        val beforeTags = normalizedTags(
            baseEntry?.optJSONArray("tags") ?: JSONArray(),
        )
        val afterTitle = draft.title.trim()
        val afterContent = draft.contentMarkdown.trimEnd()
        val afterTags = normalizedTags(draft.tags)
        val titleChanged = if (isEdit) {
            afterTitle != beforeTitle
        } else {
            afterTitle.isNotBlank()
        }
        val contentChanged =
            !isEdit || afterContent != beforeContent
        val tagsChanged = if (isEdit) {
            afterTags != beforeTags
        } else {
            afterTags.isNotEmpty()
        }
        val changed = titleChanged || contentChanged || tagsChanged
        val state = when {
            !targetAvailable -> "target_missing"
            changed -> "ready_for_phone_review"
            else -> "no_changes"
        }
        return JSONObject()
            .put("protocolVersion", PROTOCOL_VERSION)
            .put("mode", if (isEdit) "edit" else "new")
            .put("state", state)
            .put("applied", false)
            .put("requiresPhoneApply", true)
            .put("targetEntryId", draft.targetEntryId)
            .put("baseRevision", draft.baseRevision)
            .put("baseContentHash", draft.baseContentHash)
            .put(
                "proposedDraftHash",
                proposalHash(afterTitle, afterContent, afterTags),
            )
            .put("changed", changed)
            .put(
                "changes",
                JSONObject()
                    .put("title", titleChanged)
                    .put("content", contentChanged)
                    .put("tags", tagsChanged),
            )
            .put(
                "confirmation",
                JSONObject()
                    .put("surface", "phone")
                    .put("tool", JSONObject.NULL)
                    .put(
                        "instruction",
                        "Open Xiaoying Journal drafts, review, then " +
                            "Apply or Discard on this phone.",
                    )
                    .put("requiresBaseMatch", true),
            )
            .apply {
                if (includePreview) {
                    put(
                        "preview",
                        JSONObject()
                            .put(
                                "before",
                                preview(
                                    beforeTitle,
                                    beforeContent,
                                    beforeTags,
                                ),
                            )
                            .put(
                                "after",
                                preview(
                                    afterTitle,
                                    afterContent,
                                    afterTags,
                                ),
                            ),
                    )
                }
            }
    }

    private fun preview(
        title: String,
        content: String,
        tags: List<String>,
    ): JSONObject {
        val truncated = content.length > PREVIEW_CHARS
        return JSONObject()
            .put("title", title)
            .put(
                "content",
                if (truncated) {
                    content.take(PREVIEW_CHARS) + "\n..."
                } else {
                    content
                },
            )
            .put("contentChars", content.length)
            .put("contentTruncated", truncated)
            .put("tags", JSONArray(tags))
    }

    private fun normalizedTags(source: JSONArray): List<String> {
        val tags = mutableListOf<String>()
        for (index in 0 until source.length()) {
            source.optString(index)
                .trim()
                .removePrefix("#")
                .takeIf(String::isNotBlank)
                ?.takeIf { it !in tags }
                ?.let(tags::add)
        }
        return tags.take(30)
    }

    private fun normalizedTags(source: List<String>): List<String> =
        source.map { it.trim().removePrefix("#") }
            .filter(String::isNotBlank)
            .distinct()
            .take(30)

    private fun proposalHash(
        title: String,
        content: String,
        tags: List<String>,
    ): String = sha256Url(
        listOf(
            title,
            content,
            JSONArray(tags).toString(),
        ).joinToString("\n"),
    )

    private fun sha256Url(value: String): String =
        java.util.Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.toByteArray(Charsets.UTF_8)),
            )
}
