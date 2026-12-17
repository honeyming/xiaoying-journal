package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalCaptureDraftTest {
    @Test
    fun draftAppendsArchivedImagesWithStableAttachmentIndices() {
        val capture = JournalCapture(
            id = "capture-1",
            title = "",
            sourceUrl = "",
            sharedText = "",
            body = "Morning air.",
            capturedAt = "2026-12-09T04:00:00Z",
            extractionStatus = "ready",
            extractionError = "",
            files = listOf(
                OutboxFile(
                    "/tmp/original.txt",
                    "original.txt",
                    "text/plain",
                ),
                OutboxFile(
                    "/tmp/a.jpg",
                    "a.jpg",
                    "image/jpeg",
                    4,
                    "a".repeat(64),
                ),
                OutboxFile(
                    "/tmp/b.jpg",
                    "b.jpg",
                    "image/jpeg",
                    4,
                    "b".repeat(64),
                ),
            ),
        )

        assertEquals(
            "Morning air.\n\n![a.jpg](attachment:draft-1)\n\n" +
                "![b.jpg](attachment:draft-2)",
            JournalCaptureDraft.compose(capture, capture.files),
        )
    }

    @Test
    fun draftKeepsTitleBodyImagesAndSourceInReadingOrder() {
        val capture = JournalCapture(
            id = "capture-1",
            title = "River",
            sourceUrl = "https://example.com/river",
            sharedText = "",
            body = "Morning air.",
            capturedAt = "2026-12-09T04:00:00Z",
            extractionStatus = "ready",
            extractionError = "",
            files = listOf(
                OutboxFile(
                    "/tmp/a.jpg",
                    "a.jpg",
                    "image/jpeg",
                    4,
                    "a".repeat(64),
                ),
            ),
        )

        assertEquals(
            "# River\n\nMorning air.\n\n" +
                "![a.jpg](attachment:draft-0)\n\n" +
                "Source: https://example.com/river",
            JournalCaptureDraft.compose(capture, capture.files),
        )
    }
}
