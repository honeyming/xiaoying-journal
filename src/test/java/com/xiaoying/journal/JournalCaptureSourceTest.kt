package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalCaptureSourceTest {
    @Test
    fun locksSelectedTextAndCanonicalIdentityBeforeCapture() {
        val input = JournalCaptureSource.lock(
            "The morning air was cool.\n" +
                "https://Example.com/story?id=7&utm_source=share#part",
        )!!

        assertEquals(JournalCaptureInputKind.SELECTION, input.kind)
        assertEquals("The morning air was cool.", input.selectedText)
        assertEquals(
            "https://example.com/story?id=7",
            input.canonicalIdentity,
        )
    }

    @Test
    fun urlOnlyCaptureIsPageCaptureWithoutInventingSelection() {
        val input = JournalCaptureSource.lock(
            "https://example.com/story?id=7",
        )!!

        assertEquals(JournalCaptureInputKind.PAGE, input.kind)
        assertEquals("", input.selectedText)
    }

    @Test
    fun identityIgnoresTrackingFragmentsAndQueryOrder() {
        assertEquals(
            "https://example.com/story?id=7&lang=zh",
            JournalCaptureSource.canonicalIdentity(
                "https://example.com/story?lang=zh" +
                    "&utm_medium=social&id=7#top",
            ),
        )
    }

    @Test
    fun rejectsNonWebSource() {
        assertNull(
            JournalCaptureSource.canonicalIdentity(
                "content://com.example/private",
            ),
        )
    }
}
