package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalCaptureImageArchiverTest {
    @Test
    fun savesAValidatedJpegWithHashMetadata() {
        val root = Files.createTempDirectory("capture-images").toFile()
        try {
            val bytes = byteArrayOf(
                0xFF.toByte(),
                0xD8.toByte(),
                0xFF.toByte(),
                1,
            )
            val archiver = JournalCaptureImageArchiver(
                root = root,
                transport = JournalCaptureImageTransport { _, _ ->
                    JournalCaptureImageDownload(bytes, "image/jpeg")
                },
            )

            val result = archiver.archive(
                "capture-1",
                listOf(
                    JournalCaptureImageRef(
                        "https://example.com/photo.jpg",
                        "Photo",
                    ),
                ),
            )

            assertEquals(1, result.succeeded)
            assertEquals(0, result.failed)
            assertEquals(1, result.files.size)
            assertEquals(4, result.files.single().byteSize.toInt())
            assertEquals("image/jpeg", result.files.single().mimeType)
            assertEquals(64, result.files.single().sha256.length)
            assertTrue(File(result.files.single().path).isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun deduplicatesEqualBytesButCountsBothSuccessfulDownloads() {
        val root = Files.createTempDirectory("capture-images").toFile()
        try {
            val bytes = byteArrayOf(
                0x89.toByte(),
                0x50,
                0x4E,
                0x47,
                0x0D,
                0x0A,
                0x1A,
                0x0A,
            )
            val archiver = JournalCaptureImageArchiver(
                root = root,
                transport = JournalCaptureImageTransport { _, _ ->
                    JournalCaptureImageDownload(bytes, "image/png")
                },
            )

            val result = archiver.archive(
                "capture-1",
                listOf(
                    JournalCaptureImageRef(
                        "https://example.com/a.png",
                        "A",
                    ),
                    JournalCaptureImageRef(
                        "https://example.com/b.png",
                        "B",
                    ),
                ),
            )

            assertEquals(2, result.succeeded)
            assertEquals(0, result.failed)
            assertEquals(1, result.files.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsContentWhoseBytesDoNotMatchTheDeclaredImageType() {
        val root = Files.createTempDirectory("capture-images").toFile()
        try {
            val archiver = JournalCaptureImageArchiver(
                root = root,
                transport = JournalCaptureImageTransport { _, _ ->
                    JournalCaptureImageDownload(
                        byteArrayOf(1, 2, 3),
                        "image/png",
                    )
                },
            )

            val result = archiver.archive(
                "capture-1",
                listOf(
                    JournalCaptureImageRef(
                        "https://example.com/fake.png",
                        "Fake",
                    ),
                ),
            )

            assertEquals(0, result.succeeded)
            assertEquals(1, result.failed)
            assertEquals(0, result.files.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun keepsGoingAfterOneImageFails() {
        val root = Files.createTempDirectory("capture-images").toFile()
        try {
            val jpeg = byteArrayOf(
                0xFF.toByte(),
                0xD8.toByte(),
                0xFF.toByte(),
            )
            val archiver = JournalCaptureImageArchiver(
                root = root,
                transport = JournalCaptureImageTransport { url, _ ->
                    if (url.endsWith("bad.jpg")) {
                        error("HTTP 404")
                    }
                    JournalCaptureImageDownload(jpeg, "image/jpeg")
                },
            )

            val result = archiver.archive(
                "capture-1",
                listOf(
                    JournalCaptureImageRef(
                        "https://example.com/bad.jpg",
                        "Bad",
                    ),
                    JournalCaptureImageRef(
                        "https://example.com/good.jpg",
                        "Good",
                    ),
                ),
            )

            assertEquals(1, result.succeeded)
            assertEquals(1, result.failed)
            assertEquals(1, result.files.size)
        } finally {
            root.deleteRecursively()
        }
    }
}
