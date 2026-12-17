package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalDictionaryLookupTest {
    @Test
    fun cleansSelectedDictionaryTerm() {
        assertEquals(
            "画蛇添足",
            JournalDictionaryLookup.cleanTerm(" “画蛇添足”。 "),
        )
        assertEquals(
            "画蛇添足",
            JournalDictionaryLookup.cleanTerm(" 画 蛇，添足 "),
        )
        assertEquals(
            "心神不安",
            JournalDictionaryLookup.cleanTerm("心神不安"),
        )
        assertEquals(
            "ABC",
            JournalDictionaryLookup.cleanTerm(" ＡＢＣ "),
        )
    }

    @Test
    fun splitsClassicDictionaryDefinitionsWithoutLosingContent() {
        val definitions = JournalDictionaryLookup.splitDefinitions(
            """
                1. 第一种解释。

                2. 第二种解释。
                第二种解释。
            """.trimIndent(),
        )

        assertEquals(
            listOf("第一种解释。", "第二种解释。"),
            definitions,
        )
    }
}
