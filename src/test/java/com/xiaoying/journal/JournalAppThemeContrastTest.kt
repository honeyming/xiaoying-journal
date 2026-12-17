package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAppThemeContrastTest {
    @Test
    fun wcagRelativeLuminanceHandlesKnownExtremes() {
        assertEquals(
            21.0,
            JournalThemeContrast.ratio("#000000", "#ffffff"),
            0.001,
        )
        assertEquals(
            1.0,
            JournalThemeContrast.ratio("#abc", "#aabbcc"),
            0.001,
        )
    }

    @Test
    fun everyAppThemeAndAccentMeetsAaNormalTextContrast() {
        val source = File("src/main/assets/journal.html").readText()
        val root = tokenBlock(source, ":root")
        val light = root + tokenBlock(source, "html[data-theme=light]")
        val failures = buildList {
            listOf("dark" to root, "light" to light).forEach {
                    (mode, base) ->
                ACCENTS.forEach { accent ->
                    val overrideSelector = if (mode == "light") {
                        "html[data-theme=light][data-accent=$accent]"
                    } else {
                        "html[data-accent=$accent]"
                    }
                    val tokens = base + tokenBlock(source, overrideSelector)
                    JournalThemeContrast.failures(tokens).forEach { failure ->
                        add("$mode/$accent ${failure.label}: ${failure.ratio}")
                    }
                }
            }
        }

        assertTrue(
            failures.joinToString("\n"),
            failures.isEmpty(),
        )
    }

    private fun tokenBlock(source: String, selector: String): Map<String, String> {
        val match = Regex(
            Regex.escape(selector) + "\\s*\\{([\\s\\S]*?)\\}",
        ).find(source) ?: return emptyMap()
        return Regex(
            "--([a-z0-9-]+)\\s*:\\s*([^;]+);",
            RegexOption.IGNORE_CASE,
        ).findAll(match.groupValues[1])
            .associate {
                it.groupValues[1] to it.groupValues[2].trim()
            }
    }

    private companion object {
        val ACCENTS = listOf(
            "sakura",
            "sage",
            "sky",
            "amber",
            "graphite",
        )
    }
}
