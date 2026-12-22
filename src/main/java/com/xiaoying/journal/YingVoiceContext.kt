package com.xiaoying.journal

import org.json.JSONObject

object YingVoiceContext {
    const val MAX_TRANSPORT_CHARS = 4_000
    private const val RECENT_BUDGET = 1_250
    private const val CURRENT_BUDGET = 1_300
    private const val MEMORY_BUDGET = 900
    private const val WEATHER_BUDGET = 400

    fun assembleTransport(
        recent: String,
        current: String,
        longTerm: String,
        weather: String,
    ): String = listOf(
        recent.trim().take(RECENT_BUDGET),
        current.trim().take(CURRENT_BUDGET),
        longTerm.trim().take(MEMORY_BUDGET),
        weather.trim().take(WEATHER_BUDGET),
    ).filter(String::isNotBlank)
        .joinToString("\n\n")
        .take(MAX_TRANSPORT_CHARS)

    fun formatLongTerm(context: JSONObject?): String {
        if (context == null) return ""
        val sections = mutableListOf<String>()
        val identity = context.optString("identity").trim()
        if (identity.isNotBlank()) {
            sections += "长期身份与边界：\n" + identity.take(260)
        }
        val profile = context.optString("profile").trim()
        if (profile.isNotBlank()) {
            sections += "用户画像：\n" + profile.take(300)
        }
        val rules = context.optJSONArray("experienceRules")
        val ruleLines = buildList {
            if (rules != null) {
                for (index in 0 until rules.length()) {
                    val text = rules.optJSONObject(index)
                        ?.optString("text")
                        .orEmpty()
                        .trim()
                    if (text.isNotBlank()) add("- " + text)
                }
            }
        }.joinToString("\n").take(220)
        if (ruleLines.isNotBlank()) {
            sections += "已确认的协作规则：\n" + ruleLines
        }
        val citations = context.optJSONObject("memories")
            ?.optJSONArray("citations")
        val memoryLines = buildList {
            if (citations != null) {
                for (index in 0 until citations.length()) {
                    val excerpt = citations.optJSONObject(index)
                        ?.optString("excerpt")
                        .orEmpty()
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (excerpt.isNotBlank()) add("- " + excerpt)
                }
            }
        }.joinToString("\n").take(420)
        if (memoryLines.isNotBlank()) {
            sections += "与当前话题相关的长期记忆：\n" + memoryLines
        }
        return sections.joinToString("\n\n").take(MEMORY_BUDGET)
    }
}
