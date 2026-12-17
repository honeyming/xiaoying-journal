package com.xiaoying.journal

object YingConversationRollup {
    const val RECENT_TURNS = 12
    private const val MAX_SUMMARY_CHARS = 6_000
    private const val MAX_REQUEST_CHARS = 240
    private const val MAX_RESPONSE_CHARS = 360

    data class Turn(
        val request: String,
        val response: String,
    )

    fun summarize(olderTurns: List<Turn>): String {
        val usable = olderTurns.filter { turn ->
            turn.response.isNotBlank()
        }
        if (usable.isEmpty()) return ""
        val entries = mutableListOf<String>()
        var used = 0
        for (turn in usable.asReversed()) {
            val entry = buildEntry(turn)
            if (used + entry.length > MAX_SUMMARY_CHARS) break
            entries += entry
            used += entry.length + 1
        }
        if (entries.isEmpty()) return ""
        val header = "较早对话摘要（本地压缩，共 ${usable.size} 轮）："
        return buildString {
            appendLine(header)
            entries.asReversed().forEach(::appendLine)
        }.trim()
    }

    private fun buildEntry(turn: Turn): String {
        val request = clip(normalize(turn.request), MAX_REQUEST_CHARS)
        val response = clip(normalize(turn.response), MAX_RESPONSE_CHARS)
        return "- 用户：$request\n  Ying：$response"
    }

    private fun normalize(text: String): String =
        text.trim().replace(Regex("\\s+"), " ")

    private fun clip(text: String, limit: Int): String {
        if (text.length <= limit) return text
        return text.take(limit - 1).trimEnd() + "…"
    }
}
