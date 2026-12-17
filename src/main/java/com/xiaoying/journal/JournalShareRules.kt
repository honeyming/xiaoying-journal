package com.xiaoying.journal

import org.json.JSONObject

internal object JournalShareRules {
    fun entryText(entry: JSONObject): String {
        val body = entry.optString("body")
            .ifBlank { entry.optString("transcript") }
            .trim()
        val title = entry.optString("title").trim()
        return when {
            body.isBlank() -> title
            title.isBlank() || body.startsWith(title) -> body
            else -> "$title\n\n$body"
        }.take(50_000)
    }

    fun safeFileName(raw: String, index: Int): String {
        val clean = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .take(120)
            .ifBlank { "attachment-${index + 1}" }
        return if (clean.startsWith(".")) "_$clean" else clean
    }
}
