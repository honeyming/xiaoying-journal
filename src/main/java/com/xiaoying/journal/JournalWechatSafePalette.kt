package com.xiaoying.journal

data class JournalWechatTheme(
    val id: String,
    val surface: String,
    val soft: String,
    val heading: String,
    val body: String,
    val muted: String,
    val border: String,
    val accent: String,
    val highlight: String,
)

/**
 * Phone-native subset of the MIT WXLayoutSkill safe palette.
 * Attribution lives in assets/WXLAYOUT-LICENSE.txt.
 */
object JournalWechatSafePalette {
    val warm = JournalWechatTheme(
        id = "warm",
        surface = "#FAFAFA",
        soft = "#F4ECD7",
        heading = "#383838",
        body = "#525252",
        muted = "#666666",
        border = "#D9CEB0",
        accent = "#6E6248",
        highlight = "#B8A078",
    )

    val coolNeutral = JournalWechatTheme(
        id = "cool-neutral",
        surface = "#FAFAFA",
        soft = "#EEF1F4",
        heading = "#2F3840",
        body = "#4A5258",
        muted = "#5C6570",
        border = "#B8C4CC",
        accent = "#4A635C",
        highlight = "#8AADA4",
    )

    const val SAGE_SOFT = "#E8EDD8"
    const val SAGE_BORDER = "#9FA882"
    const val CODE_BACKGROUND = "#383838"
    const val CODE_TEXT = "#F4ECD7"

    fun theme(id: String): JournalWechatTheme = when (id.trim().lowercase()) {
        "cool-neutral" -> coolNeutral
        else -> warm
    }
}
