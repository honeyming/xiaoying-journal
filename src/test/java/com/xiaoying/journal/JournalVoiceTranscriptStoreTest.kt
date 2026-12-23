package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class JournalVoiceTranscriptStoreTest {
    @Test
    fun originalTranscriptSurvivesEditedBodyAndReopen() {
        val root = Files.createTempDirectory("voice-transcript").toFile()
        try {
            val file = File(root, "voice-transcripts.json")
            val key = "a".repeat(64)
            val store = JournalVoiceTranscriptStore(file)
            store.saveOriginal(
                audioSha256 = key,
                originalText = "原话，嗯，版本。",
                segments = listOf(
                    JournalVoiceTranscriptSegment(0, 1_000, "原话，嗯，版本。"),
                ),
                engine = "vosk",
                durationMs = 3_200,
            )

            store.saveOriginal(
                audioSha256 = key,
                originalText = "后来编辑的正文",
                segments = emptyList(),
                engine = "edited",
                durationMs = 3_200,
            )

            val restored = JournalVoiceTranscriptStore(file).get(key)
            assertEquals("原话，嗯，版本。", restored?.originalText)
            assertEquals("vosk", restored?.engine)
            assertEquals(1, restored?.segments?.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun corruptSidecarFallsBackToEmptyWithoutBreakingEditing() {
        val root = Files.createTempDirectory("voice-transcript").toFile()
        try {
            val file = File(root, "voice-transcripts.json")
            file.writeText("{broken")

            assertEquals(null, JournalVoiceTranscriptStore(file).get("abc"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun cleanupFindsOnlyAudioAttachmentsAndTheirTranscriptKeys() {
        val recorded = "b".repeat(64)
        val content = "c".repeat(64)
        val entry = JSONObject().put(
            "attachments",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "audio-1")
                        .put("file_name", "voice.wav")
                        .put("mime_type", "audio/wav")
                        .put("sha256", recorded.uppercase())
                        .put(
                            "local_path",
                            "/app/files/journal-media-objects/" +
                                "$content/voice.wav",
                        ),
                )
                .put(
                    JSONObject()
                        .put("id", "photo-1")
                        .put("mime_type", "image/jpeg")
                        .put("sha256", "d".repeat(64)),
                ),
        )

        val allAudio = JournalVoiceTranscriptCleanup.audioAttachments(
            entry,
            "",
        )
        assertEquals(1, allAudio.size)
        assertEquals("audio-1", allAudio.single().getString("id"))
        assertEquals(
            setOf(recorded, content),
            JournalVoiceTranscriptCleanup.shaKeys(allAudio.single()),
        )
        assertEquals(
            0,
            JournalVoiceTranscriptCleanup.audioAttachments(
                entry,
                "photo-1",
            ).size,
        )
    }

    @Test
    fun deletingAudioRemovesItsStoredOriginalTranscript() {
        val root = Files.createTempDirectory("voice-transcript-delete").toFile()
        try {
            val store = JournalVoiceTranscriptStore(
                File(root, "voice-transcripts.json"),
            )
            val key = "e".repeat(64)
            store.saveOriginal(
                audioSha256 = key,
                originalText = "保留原话",
                segments = listOf(
                    JournalVoiceTranscriptSegment(0, 800, "保留原话"),
                ),
                engine = "vosk",
                durationMs = 1_200,
            )

            store.delete(key)

            assertEquals(null, store.get(key))
        } finally {
            root.deleteRecursively()
        }
    }
}
