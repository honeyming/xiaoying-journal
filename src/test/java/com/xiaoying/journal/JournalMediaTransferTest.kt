package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalMediaTransferTest {
    @Test
    fun parsesPublishedAttachmentBindingCapability() {
        val capabilities = JournalMediaCapabilities.fromJson(
            org.json.JSONObject()
                .put("chunk_upload", true)
                .put("attachment_bind", true),
        )

        assertTrue(capabilities.attachmentBind)
    }

    @Test
    fun chunkCapableServerAcceptsAPhoneVideoLargerThanOneHundredMegabytes() {
        val capabilities = JournalMediaCapabilities(
            maxImageBytes = 25L * MEBIBYTE,
            maxFileBytes = 100L * MEBIBYTE,
            maxVideoBytes = 500L * MEBIBYTE,
            maxAggregateBytes = 1024L * MEBIBYTE,
            chunkUpload = true,
            chunkSizeBytes = 8L * MEBIBYTE,
        )

        assertNull(
            capabilities.rejection(
                listOf(
                    OutboxFile(
                        path = "/phone/ride.mp4",
                        name = "ride.mp4",
                        mimeType = "video/mp4",
                        byteSize = 111_563_895L,
                    ),
                ),
            ),
        )
    }

    @Test
    fun legacyServerRejectsLargeVideoBeforeUploading() {
        val capabilities = JournalMediaCapabilities.conservative()
        val reason = capabilities.rejection(
            listOf(
                OutboxFile(
                    path = "/phone/ride.mp4",
                    name = "ride.mp4",
                    mimeType = "video/mp4",
                    byteSize = 111_563_895L,
                ),
            ),
        )

        assertEquals(
            "Server video limit is 100 MB.",
            reason,
        )
    }

    @Test
    fun chunkCapableServerAcceptsTheFourHundredMegabyteVideoPost() {
        val capabilities = JournalMediaCapabilities(
            maxImageBytes = 25L * MEBIBYTE,
            maxFileBytes = 100L * MEBIBYTE,
            maxVideoBytes = 500L * MEBIBYTE,
            maxAggregateBytes = 1024L * MEBIBYTE,
            chunkUpload = true,
            chunkSizeBytes = 8L * MEBIBYTE,
        )

        assertNull(
            capabilities.rejection(
                listOf(
                    OutboxFile("/phone/a.mp4", "a.mp4", "video/mp4", 151_874_657L),
                    OutboxFile("/phone/b.mp4", "b.mp4", "video/mp4", 104_251_036L),
                    OutboxFile("/phone/c.mp4", "c.mp4", "video/mp4", 151_874_657L),
                ),
            ),
        )
    }

    @Test
    fun aggregateLimitIsCheckedAcrossTheWholePost() {
        val capabilities = JournalMediaCapabilities(
            maxImageBytes = 25L * MEBIBYTE,
            maxFileBytes = 100L * MEBIBYTE,
            maxVideoBytes = 500L * MEBIBYTE,
            maxAggregateBytes = 200L * MEBIBYTE,
            chunkUpload = true,
            chunkSizeBytes = 8L * MEBIBYTE,
        )
        val files = listOf(
            OutboxFile("/phone/a.mp4", "a.mp4", "video/mp4", 111L * MEBIBYTE),
            OutboxFile("/phone/b.mp4", "b.mp4", "video/mp4", 100L * MEBIBYTE),
        )

        assertEquals(
            "Server attachment total limit is 200 MB.",
            capabilities.rejection(files),
        )
    }

    @Test
    fun duplicateSelectionUsesSizeAndHashWhenAvailable() {
        val existing = OutboxFile(
            path = "/phone/one.mp4",
            name = "one.mp4",
            mimeType = "video/mp4",
            byteSize = 42L,
            sha256 = "same-hash",
        )
        val duplicateCopy = existing.copy(path = "/phone/two.mp4")

        val staged = JournalComposerPolicy.stageFiles(
            existing = listOf(existing),
            incoming = listOf(duplicateCopy),
        )

        assertEquals(1, staged.size)
        assertTrue(staged.single().path == existing.path)
    }

    @Test
    fun duplicateSelectionUsesContentAddressedMediaPathWithoutReadingVideo() {
        val hash = "bf7bfa02a47cc4fd5464446078d9d6eb0f0e13f1d2e57f663cf183a52a66ff18"
        val first = OutboxFile(
            path = "/data/files/journal-media-objects/bf/$hash/original.mp4",
            name = "first.mp4",
            mimeType = "video/mp4",
        )
        val second = first.copy(
            path = "/data/files/journal-media-objects/bf/$hash/copy.mp4",
            name = "second.mp4",
        )
        assertEquals(hash, JournalMediaFiles.contentAddressSha256(first.path))
        assertEquals(
            hash,
            JournalMediaFiles.contentAddressSha256(
                "/journal-media-objects/bf/$hash/original.mp4",
            ),
        )

        val staged = JournalComposerPolicy.stageFiles(
            existing = listOf(first),
            incoming = listOf(second),
        )

        assertEquals(1, staged.size)
        assertEquals("first.mp4", staged.single().name)
    }

    @Test
    fun canonicalTransferStateNeverTreatsPermanentFailureAsPending() {
        assertEquals(
            JournalMediaTransferState.LOCAL,
            JournalMediaTransferState.from(
                status = "failed",
                error = "HTTP 413: Attachments are too large",
            ),
        )
        assertEquals(
            JournalMediaTransferState.QUEUED,
            JournalMediaTransferState.from(
                status = "pending",
                error = "",
            ),
        )
        assertEquals(
            JournalMediaTransferState.UPLOADING,
            JournalMediaTransferState.from(
                status = "pending",
                error = "",
                writeOffset = 8L * MEBIBYTE,
            ),
        )
    }

    private companion object {
        const val MEBIBYTE = 1024L * 1024L
    }
}
