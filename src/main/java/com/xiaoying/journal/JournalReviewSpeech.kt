package com.xiaoying.journal

object JournalReviewSpeech {
    fun script(
        period: String,
        entryCount: Int,
        activeDays: Int,
        summary: String,
        prompt: String,
    ): String {
        val useChinese = Regex("[\\u3400-\\u9fff]")
            .containsMatchIn(summary + prompt)
        val label = if (useChinese) {
            when (period) {
                "month" -> "本月"
                "quarter" -> "这一季"
                "year" -> "今年"
                else -> "这段时间"
            }
        } else {
            when (period) {
                "month" -> "monthly"
                "quarter" -> "quarterly"
                "year" -> "yearly"
                else -> "recent"
            }
        }
        val facts = summary
            .replace(Regex("\\[J\\d+]"), "")
            .lineSequence()
            .map { it.replace(Regex("^[\\-•\\s]+"), "").trim() }
            .filter { it.isNotBlank() }
            .filterNot {
                it.contains("随记要点") ||
                    it.contains("journal highlights", ignoreCase = true)
            }
            .take(6)
            .joinToString(if (useChinese) "。" else ". ")
        return buildString {
            if (useChinese) {
                append("这是${label}的随记回顾。")
                append("你记录了 $entryCount 条随记，有 $activeDays 天留下了记录。")
            } else {
                append("This is your $label journal review. ")
                append("You recorded $entryCount notes across $activeDays days. ")
            }
            if (facts.isNotBlank()) append(facts)
            if (prompt.isNotBlank()) {
                append(if (useChinese) "" else " ")
                append(prompt.trim())
            }
        }
            .replace(Regex("。{2,}"), "。")
            .take(1_000)
    }
}
