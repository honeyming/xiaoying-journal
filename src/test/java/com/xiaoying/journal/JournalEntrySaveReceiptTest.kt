package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalEntrySaveReceiptTest {
    @Test
    fun verifiesPersistedBodyHtmlAndThemeExactly() {
        val receipt = JournalEntrySaveReceipt.build(
            expectedBody = "正文",
            expectedHtml = "<article><p>正文</p></article>",
            expectedThemeId = "plain",
            storedBody = "正文",
            storedHtml = "<article><p>正文</p></article>",
            storedThemeId = "plain",
            mode = "saved-on-phone",
            verifiedAt = 1234L,
        )

        assertTrue(receipt.getBoolean("verified"))
        assertTrue(receipt.getBoolean("bodyMatches"))
        assertTrue(receipt.getBoolean("htmlMatches"))
        assertTrue(receipt.getBoolean("themeMatches"))
        assertEquals("saved-on-phone", receipt.getString("mode"))
        assertEquals(1234L, receipt.getLong("verifiedAt"))
        assertTrue(receipt.getString("bodyDigest").isNotBlank())
        assertTrue(receipt.getString("htmlDigest").isNotBlank())

        val changed = JournalEntrySaveReceipt.build(
            expectedBody = "正文",
            expectedHtml = "<article><p>正文</p></article>",
            expectedThemeId = "plain",
            storedBody = "旧正文",
            storedHtml = "<article><p>正文</p></article>",
            storedThemeId = "sakura-paper",
            mode = "saved-on-phone",
        )
        assertFalse(changed.getBoolean("verified"))
        assertFalse(changed.getBoolean("bodyMatches"))
        assertTrue(changed.getBoolean("htmlMatches"))
        assertFalse(changed.getBoolean("themeMatches"))
    }
}
