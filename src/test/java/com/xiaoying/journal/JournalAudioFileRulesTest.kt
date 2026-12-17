package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalAudioFileRulesTest {
    @Test
    fun usesMimeExtensionBeforeInspectingFileContents() {
        val root = Files.createTempDirectory("journal-audio-mime").toFile()
        try {
            val file = File(root, "audio.bin").apply {
                writeBytes("not-a-wave-file".toByteArray())
            }
            assertEquals(
                ".wav",
                JournalAudioFileRules.extensionFor("audio/x-wav", file),
            )
            assertEquals(
                ".mp3",
                JournalAudioFileRules.extensionFor("audio/mpeg", file),
            )
            assertEquals(
                ".mp3",
                JournalAudioFileRules.extensionFor("audio/mp3", file),
            )
            assertEquals(
                ".m4a",
                JournalAudioFileRules.extensionFor("audio/mp4", file),
            )
            assertEquals(
                ".m4a",
                JournalAudioFileRules.extensionFor("audio/x-m4a", file),
            )
            assertEquals(
                ".ogg",
                JournalAudioFileRules.extensionFor("audio/ogg", file),
            )
            assertEquals(
                ".webm",
                JournalAudioFileRules.extensionFor("audio/webm", file),
            )
            assertEquals(
                ".audio",
                JournalAudioFileRules.extensionFor("application/octet-stream", file),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun detectsRiffWaveHeaderWhenMimeIsUnknown() {
        val root = Files.createTempDirectory("journal-audio-riff").toFile()
        try {
            val wave = File(root, "voice.bin").apply {
                writeBytes(
                    byteArrayOf(
                        'R'.code.toByte(), 'I'.code.toByte(),
                        'F'.code.toByte(), 'F'.code.toByte(),
                        0x24.toByte(), 0x00.toByte(),
                        0x00.toByte(), 0x00.toByte(),
                        'W'.code.toByte(), 'A'.code.toByte(),
                        'V'.code.toByte(), 'E'.code.toByte(),
                    ),
                )
            }
            val short = File(root, "short.bin").apply {
                writeBytes("RIFFWAVE".toByteArray(Charsets.ISO_8859_1))
            }
            val wrong = File(root, "wrong.bin").apply {
                writeBytes(
                    byteArrayOf(
                        'R'.code.toByte(), 'I'.code.toByte(),
                        'F'.code.toByte(), 'F'.code.toByte(),
                        0x24.toByte(), 0x00.toByte(),
                        0x00.toByte(), 0x00.toByte(),
                        'A'.code.toByte(), 'V'.code.toByte(),
                        'I'.code.toByte(), 0x20.toByte(),
                    ),
                )
            }

            assertEquals(
                ".wav",
                JournalAudioFileRules.extensionFor("", wave),
            )
            assertEquals(
                ".audio",
                JournalAudioFileRules.extensionFor("", short),
            )
            assertEquals(
                ".audio",
                JournalAudioFileRules.extensionFor("", wrong),
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
