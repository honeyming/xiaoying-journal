package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalQuickCaptureTest {
    @Test
    fun mapsEveryShortcutToItsComposerCommand() {
        assertEquals(
            "text",
            JournalQuickCapture.commandForAction(
                JournalQuickCapture.TEXT_ACTION,
            ),
        )
        assertEquals(
            "voice",
            JournalQuickCapture.commandForAction(
                JournalQuickCapture.VOICE_ACTION,
            ),
        )
        assertEquals(
            "photo",
            JournalQuickCapture.commandForAction(
                JournalQuickCapture.PHOTO_ACTION,
            ),
        )
    }

    @Test
    fun unrelatedIntentHasNoQuickCaptureCommand() {
        assertNull(JournalQuickCapture.commandForAction("android.intent.action.MAIN"))
        assertNull(JournalQuickCapture.commandForAction(null))
    }
}
