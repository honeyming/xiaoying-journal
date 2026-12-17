package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalInboundMultipartTest {
    @Test
    fun readsMetadataAndBinaryAttachment() {
        val root = Files.createTempDirectory("journal-ingress-test").toFile()
        try {
            val boundary = "XiaoyingBoundary"
            val image = byteArrayOf(1, 2, 3, 4, 5, 0, 7)
            val body = root.resolve("request.bin")
            body.writeBytes(
                buildMultipart(
                    boundary,
                    metadata = """{"kind":"image","tags":["生活"]}""",
                    fileName = "photo.jpg",
                    mimeType = "image/jpeg",
                    payload = image,
                ),
            )

            val parts = JournalInboundMultipart.parse(
                body,
                boundary,
                root.resolve("parts").apply { mkdirs() },
            )

            assertEquals(2, parts.size)
            assertEquals("metadata", parts[0].fieldName)
            assertEquals(
                """{"kind":"image","tags":["生活"]}""",
                parts[0].file.readText(),
            )
            assertEquals("files", parts[1].fieldName)
            assertEquals("photo.jpg", parts[1].fileName)
            assertEquals("image/jpeg", parts[1].mimeType)
            assertArrayEquals(image, parts[1].file.readBytes())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun extractsQuotedBoundary() {
        assertEquals(
            "abc123",
            JournalInboundMultipart.boundary(
                """multipart/form-data; charset=utf-8; boundary="abc123"""",
            ),
        )
    }

    @Test
    fun readsAttachmentAcrossSearchChunks() {
        val root = Files.createTempDirectory("journal-large-ingress-test").toFile()
        try {
            val boundary = "LargeBoundary"
            val payload = ByteArray(150_000) { index ->
                (index % 251).toByte()
            }
            val body = root.resolve("request.bin")
            body.writeBytes(
                buildMultipart(
                    boundary,
                    metadata = """{"kind":"file"}""",
                    fileName = "sample.bin",
                    mimeType = "application/octet-stream",
                    payload = payload,
                ),
            )

            val parts = JournalInboundMultipart.parse(
                body,
                boundary,
                root.resolve("parts").apply { mkdirs() },
            )

            assertEquals(2, parts.size)
            assertArrayEquals(payload, parts[1].file.readBytes())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun buildMultipart(
        boundary: String,
        metadata: String,
        fileName: String,
        mimeType: String,
        payload: ByteArray,
    ): ByteArray {
        val prefix = (
            "--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"metadata\"\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n\r\n" +
                metadata +
                "\r\n" +
                "--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"files\"; " +
                "filename=\"$fileName\"\r\n" +
                "Content-Type: $mimeType\r\n\r\n"
            ).toByteArray()
        val suffix = "\r\n--$boundary--\r\n".toByteArray()
        return prefix + payload + suffix
    }
}
