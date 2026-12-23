package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalVoiceDraftPolicyTest {
    @Test
    fun editorRecordingAppendsVoiceWhileComposerRecordingReplacesIt() {
        val first = voiceDraft("/draft/one.wav")
        val second = voiceDraft("/draft/two.wav")

        assertEquals(
            listOf(first, second),
            JournalVoiceDraftPolicy.updated(
                existing = listOf(first),
                incoming = second,
                replaceExistingVoice = false,
            ),
        )
        assertEquals(
            listOf(second),
            JournalVoiceDraftPolicy.updated(
                existing = listOf(first),
                incoming = second,
                replaceExistingVoice = true,
            ),
        )
    }

    private fun voiceDraft(path: String) = OutboxFile(
        path = path,
        name = "voice.wav",
        mimeType = "audio/wav",
    )
}
