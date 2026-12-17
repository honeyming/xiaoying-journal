package com.xiaoying.journal

object YingSessionSearch {
    fun snippet(query: String, text: String, maxChars: Int = 280): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val bounded = maxChars.coerceIn(80, 600)
        val target = query.trim()
        val index = target.takeIf(String::isNotBlank)
            ?.let { clean.indexOf(it, ignoreCase = true) }
            ?: -1
        if (index < 0) return clean.take(bounded)
        val start = (index - bounded / 3).coerceAtLeast(0)
        val end = (start + bounded).coerceAtMost(clean.length)
        return clean.substring(start, end).trim()
    }
}
