package com.xiaoying.journal

import org.json.JSONObject

object JournalDeletePolicy {
    fun deletesWholeEntry(
        entry: JSONObject,
        attachmentId: String,
    ): Boolean {
        val selectedId = attachmentId.trim()
        if (selectedId.isBlank()) return true
        val attachments = entry.optJSONArray("attachments") ?: return false
        if (attachments.length() != 1) return false
        val only = attachments.optJSONObject(0) ?: return false
        if (only.optString("id") != selectedId) return false
        val mime = only.optString("mime_type")
        if (
            entry.optString("body").isNotBlank() ||
            entry.optString("transcript").isNotBlank() ||
            hasMeaningfulHtmlText(entry.optString("body_html")) ||
            (entry.optJSONArray("tags")?.length() ?: 0) > 0
        ) {
            return false
        }
        return mime.startsWith("image/") ||
            mime.startsWith("audio/") ||
            mime.startsWith("video/")
    }

    private fun hasMeaningfulHtmlText(html: String): Boolean {
        if (html.isBlank()) return false
        return html
            .replace(Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?s)<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .isNotBlank()
    }
}
