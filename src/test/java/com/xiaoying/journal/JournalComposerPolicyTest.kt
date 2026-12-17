package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalComposerPolicyTest {
    @Test
    fun stagedPhotoAndTypedTextBecomeOneMixedEntry() {
        val staged = JournalComposerPolicy.stageFiles(
            existing = emptyList(),
            incoming = listOf(
                OutboxFile("/tmp/photo.jpg", "photo.jpg", "image/jpeg"),
            ),
        )

        assertEquals(1, staged.size)
        assertEquals(
            "mixed",
            JournalComposerPolicy.entryKind(
                body = "今天的青岚湖",
                files = staged,
            ),
        )
    }

    @Test
    fun imagePickerAllowsMoreThanOnePhoto() {
        assertEquals(
            true,
            JournalComposerPolicy.MAX_IMAGE_SELECTION > 1,
        )
    }

    @Test
    fun phoneCameraVideosCanExceedOneHundredMegabytes() {
        val bytes = 111_563_895L

        assertEquals(
            null,
            JournalComposerPolicy.attachmentRejection(
                "video/mp4",
                bytes,
            ),
        )
        assertEquals(
            true,
            JournalComposerPolicy.attachmentLimitBytes(
                "video/mp4",
            ) >= bytes,
        )
    }

    @Test
    fun oversizedVideoReportsTheActualLimit() {
        val bytes = 501L * 1024L * 1024L

        assertEquals(
            "Video is 501 MB; the limit is 500 MB.",
            JournalComposerPolicy.attachmentRejection(
                "video/mp4",
                bytes,
            ),
        )
    }

    @Test
    fun genericFilesKeepTheirSmallerLimit() {
        val bytes = 101L * 1024L * 1024L

        assertEquals(
            "File is 101 MB; the limit is 100 MB.",
            JournalComposerPolicy.attachmentRejection(
                "application/pdf",
                bytes,
            ),
        )
    }
}
