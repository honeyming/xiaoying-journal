package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalPeerMediaStagingTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun stagedChunksBecomeUsableOnlyAfterHashAndSizeVerify() {
        val stager = JournalPeerMediaStaging(
            File(temporary.root, "staging"),
        )
        val payload = "phone media".toByteArray()
        val sha = JournalPeerCrypto.sha256(payload)
            .joinToString("") { "%02x".format(it) }
        stager.begin(
            transferId = "transfer-1",
            attachmentId = "image-1",
            fileName = "river.jpg",
            mimeType = "image/jpeg",
            expectedBytes = payload.size.toLong(),
            expectedSha256 = sha,
        )
        stager.append("transfer-1", payload.copyOfRange(0, 5))
        stager.append("transfer-1", payload.copyOfRange(5, payload.size))
        assertEquals(
            0,
            File(temporary.root, "staging").listFiles()
                .orEmpty()
                .count { it.name.endsWith(".staged") },
        )

        val staged = stager.finish("transfer-1")

        assertTrue(staged.file.isFile)
        assertEquals("image-1", staged.attachmentId)
        assertEquals(sha, staged.sha256)
        assertEquals("phone media", staged.file.readText())
    }

    @Test
    fun hashMismatchDiscardsEntireStagedFile() {
        val root = File(temporary.root, "staging")
        val stager = JournalPeerMediaStaging(root)
        stager.begin(
            transferId = "transfer-1",
            attachmentId = "image-1",
            fileName = "river.jpg",
            mimeType = "image/jpeg",
            expectedBytes = 4,
            expectedSha256 = "00".repeat(32),
        )
        stager.append("transfer-1", "data".toByteArray())

        val result = runCatching { stager.finish("transfer-1") }

        assertTrue(result.isFailure)
        assertEquals(
            0,
            root.listFiles().orEmpty().count { it.isFile },
        )
    }

    @Test
    fun discardRemovesPartialTransfer() {
        val root = File(temporary.root, "staging")
        val stager = JournalPeerMediaStaging(root)
        stager.begin(
            transferId = "transfer-1",
            attachmentId = "video-1",
            fileName = "ride.mp4",
            mimeType = "video/mp4",
            expectedBytes = 100,
            expectedSha256 = "",
        )
        stager.append("transfer-1", ByteArray(10))

        stager.discard("transfer-1")

        assertEquals(
            0,
            root.listFiles().orEmpty().count { it.isFile },
        )
    }
}
