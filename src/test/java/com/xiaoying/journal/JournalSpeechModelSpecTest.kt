package com.xiaoying.journal

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSpeechModelSpecTest {
    @Test
    fun senseVoiceUsesPinnedOfficialFilesAndSize() {
        val spec = JournalSpeechModelSpecs.senseVoice

        assertEquals(239_549_735L, spec.totalBytes)
        assertEquals(2, spec.files.size)
        assertEquals(
            "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51",
            spec.files.first().sha256,
        )
        assertTrue(spec.files.all { it.url.startsWith("https://") })
    }

    @Test
    fun rejectsInsecureOrUnofficialDownloads() {
        val file = JournalSpeechModelFile(
            fileName = "model.onnx",
            url = "http://huggingface.co/model.onnx",
            sizeBytes = 10,
            sha256 = "a".repeat(64),
        )
        assertThrows(IllegalArgumentException::class.java) {
            JournalSpeechModelSpec.validate(
                JournalSpeechModelSpec(
                    id = "bad",
                    displayName = "Bad",
                    version = "1",
                    files = listOf(file),
                ),
            )
        }
    }

    @Test
    fun partialFilesNeverReportInstalledAndDeleteRemovesEverything() {
        val root = Files.createTempDirectory("speech-model").toFile()
        try {
            val spec = JournalSpeechModelSpecs.senseVoice
            RandomAccessFile(
                File(root, "model.int8.onnx"),
                "rw",
            ).use {
                it.setLength(spec.files.first().sizeBytes)
            }

            assertFalse(
                JournalSpeechModelStorage.isVerified(root, spec),
            )
            assertFalse(
                JournalSpeechModelStorage.hasCompleteFiles(root, spec),
            )

            File(root, "tokens.txt").writeText("tokens")
            File(root, ".installed.json").writeText("{}")
            JournalSpeechModelStorage.delete(root, spec)

            assertFalse(File(root, "model.int8.onnx").exists())
            assertFalse(File(root, "tokens.txt").exists())
            assertFalse(File(root, ".installed.json").exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
