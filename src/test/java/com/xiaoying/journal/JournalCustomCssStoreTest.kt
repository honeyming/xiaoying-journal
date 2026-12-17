package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class JournalCustomCssStoreTest {
    @Test
    fun savesLoadsAndResetsCustomCss() {
        val file = File.createTempFile("journal-custom", ".css").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalCustomCssStore(file)
        val css = """
            .journal-document[data-theme="sakura-paper"] {
              --accent: #9b455d;
            }
        """.trimIndent()

        store.save(css)
        assertEquals(css, JournalCustomCssStore(file).load())

        store.reset()
        assertEquals("", store.load())
        assertFalse(file.exists())
    }

    @Test
    fun rejectsImportsAndOversizedCss() {
        val file = File.createTempFile("journal-custom", ".css").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalCustomCssStore(file)

        assertThrows(IllegalArgumentException::class.java) {
            store.save("@import url('https://example.com/theme.css');")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.save("a".repeat(JournalCustomCssStore.MAX_BYTES + 1))
        }
    }
}
