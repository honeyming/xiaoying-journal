package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalCaptureInboxTest {
    @Test
    fun persistsCapturesAndTheirSourceMetadata() {
        val root = Files.createTempDirectory("capture-inbox").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val created = store.add(
                title = "River walk",
                sourceUrl = "https://example.com/river",
                sharedText = "Read this later",
                body = "The river was calm.",
                extractionStatus = "ready",
                extractionError = "",
                files = listOf(
                    OutboxFile(
                        File(root, "photo.jpg").absolutePath,
                        "photo.jpg",
                        "image/jpeg",
                    ),
                ),
                capturedAt = Instant.parse("2026-12-04T01:00:00Z"),
            )

            val reloaded = JournalCaptureInbox(
                File(root, "captures.json"),
            ).list().single()

            assertEquals(created.id, reloaded.id)
            assertEquals("River walk", reloaded.title)
            assertEquals(
                "https://example.com/river",
                reloaded.sourceUrl,
            )
            assertEquals("The river was calm.", reloaded.body)
            assertEquals("2026-12-04T01:00:00Z", reloaded.capturedAt)
            assertEquals("photo.jpg", reloaded.files.single().name)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun updatesExtractionWithoutChangingTheSource() {
        val root = Files.createTempDirectory("capture-update").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val capture = store.add(
                title = "",
                sourceUrl = "https://example.com/story",
                sharedText = "https://example.com/story",
                body = "",
                extractionStatus = "extracting",
                extractionError = "",
                files = emptyList(),
                capturedAt = Instant.parse("2026-12-04T01:00:00Z"),
            )

            store.updateExtraction(
                capture.id,
                title = "Story title",
                body = "Readable article body",
                status = "ready",
                error = "",
            )

            val updated = store.get(capture.id)!!
            assertEquals("Story title", updated.title)
            assertEquals("Readable article body", updated.body)
            assertEquals(
                "https://example.com/story",
                updated.sourceUrl,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun updateExtractionMergesArchivedFilesAndPersistsHashes() {
        val root = Files.createTempDirectory("capture-files").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val capture = store.add(
                title = "Story",
                sourceUrl = "https://example.com/story",
                sharedText = "https://example.com/story",
                body = "",
                extractionStatus = "extracting",
                extractionError = "",
                files = emptyList(),
            )
            val archived = OutboxFile(
                File(root, "photo.jpg").absolutePath,
                "photo.jpg",
                "image/jpeg",
                byteSize = 4,
                sha256 = "a".repeat(64),
            )

            store.updateExtraction(
                capture.id,
                title = "Story",
                body = "Body",
                status = "ready",
                error = "",
                archivedFiles = listOf(archived),
            )

            val saved = JournalCaptureInbox(
                File(root, "captures.json"),
            ).get(capture.id)!!
            assertEquals("a".repeat(64), saved.files.single().sha256)
            assertEquals(4, saved.files.single().byteSize)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun partialImageArchiveKeepsBodyAndReportsExactCount() {
        val root = Files.createTempDirectory("capture-partial").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val capture = store.add(
                title = "Story",
                sourceUrl = "https://example.com/story",
                sharedText = "https://example.com/story",
                body = "",
                extractionStatus = "extracting",
                extractionError = "",
                files = emptyList(),
            )

            store.updateExtraction(
                capture.id,
                title = "Story",
                body = "Readable body",
                status = "partial",
                error = "正文已保存，图片 7/9",
            )

            val saved = store.get(capture.id)!!
            assertEquals("Readable body", saved.body)
            assertEquals("partial", saved.extractionStatus)
            assertEquals("正文已保存，图片 7/9", saved.extractionError)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun persistsAndMergesKnowledgeSourceIds() {
        val root = Files.createTempDirectory("capture-knowledge").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val capture = store.add(
                title = "Source",
                sourceUrl = "https://example.com/source",
                sharedText = "https://example.com/source",
                body = "Readable body",
                extractionStatus = "ready",
                extractionError = "",
                files = emptyList(),
                knowledgeSourceIds = listOf("src-1"),
            )

            store.updateExtraction(
                capture.id,
                title = "Source",
                body = "Readable body",
                status = "ready",
                error = "",
                knowledgeSourceIds = listOf("src-2", "src-1"),
            )

            val saved = JournalCaptureInbox(
                File(root, "captures.json"),
            ).get(capture.id)!!
            assertEquals(
                listOf("src-1", "src-2"),
                saved.knowledgeSourceIds,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun keepsAttachmentOnlyCaptures() {
        val root = Files.createTempDirectory("capture-attachment").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val image = File(root, "image.png").apply {
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val capture = store.add(
                title = "Shared image",
                sourceUrl = "",
                sharedText = "",
                body = "",
                extractionStatus = "ready",
                extractionError = "",
                files = listOf(
                    OutboxFile(image.absolutePath, image.name, "image/png"),
                ),
                capturedAt = Instant.parse("2026-12-04T01:00:00Z"),
            )

            val reloaded = JournalCaptureInbox(
                File(root, "captures.json"),
            ).list().single()

            assertEquals(capture.id, reloaded.id)
            assertEquals("image.png", reloaded.files.single().name)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun deleteRemovesOnlyTheRequestedCapture() {
        val root = Files.createTempDirectory("capture-delete").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val first = capture(store, "https://example.com/one")
            val second = capture(store, "https://example.com/two")

            assertTrue(store.remove(first.id))
            assertNull(store.get(first.id))
            assertEquals(second.id, store.list().single().id)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun deleteOnlyRemovesAttachmentsInsideTheOwnedCaptureRoot() {
        val root = Files.createTempDirectory("capture-owned-root").toFile()
        try {
            val ownedRoot = File(root, "captures").apply { mkdirs() }
            val captureFolder = File(ownedRoot, "capture-1").apply { mkdirs() }
            val owned = File(captureFolder, "owned.png").apply {
                writeBytes(byteArrayOf(1))
            }
            val outside = File(root, "outside.png").apply {
                writeBytes(byteArrayOf(2))
            }
            val store = JournalCaptureInbox(
                File(root, "captures.json"),
                ownedRoot,
            )
            val capture = store.add(
                id = "capture-1",
                title = "Owned attachment",
                sourceUrl = "",
                sharedText = "",
                body = "",
                extractionStatus = "ready",
                extractionError = "",
                files = listOf(
                    OutboxFile(owned.absolutePath, owned.name, "image/png"),
                    OutboxFile(outside.absolutePath, outside.name, "image/png"),
                ),
                capturedAt = Instant.parse("2026-12-04T01:00:00Z"),
            )

            assertTrue(store.remove(capture.id))
            assertFalse(owned.exists())
            assertTrue(outside.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mergeKeepsPhoneOnlyCapturesAndAvoidsDuplicates() {
        val root = Files.createTempDirectory("capture-merge").toFile()
        try {
            val target = JournalCaptureInbox(
                File(root, "target.json"),
            )
            val source = JournalCaptureInbox(
                File(root, "source.json"),
            )
            val local = capture(target, "https://example.com/local")
            val restored = capture(source, "https://example.com/restored")

            target.mergeFrom(File(root, "source.json"))
            target.mergeFrom(File(root, "source.json"))

            assertEquals(2, target.list().size)
            assertEquals(
                setOf(local.id, restored.id),
                target.list().map { it.id }.toSet(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun persistsLockedSourceAndSelection() {
        val root = Files.createTempDirectory("capture-lock").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val capture = store.add(
                title = "River",
                sourceUrl = "https://example.com/story?utm_source=share",
                canonicalIdentity = "https://example.com/story",
                selectedText = "The morning air was cool.",
                captureKind = "selection",
                sharedText = "The morning air was cool.\n" +
                    "https://example.com/story?utm_source=share",
                body = "The morning air was cool.",
                extractionStatus = "ready",
                extractionError = "",
                files = emptyList(),
                capturedAt = Instant.parse("2026-12-09T04:00:00Z"),
            )

            val restored = JournalCaptureInbox(
                File(root, "captures.json"),
            ).get(capture.id)!!

            assertEquals(
                "https://example.com/story",
                restored.canonicalIdentity,
            )
            assertEquals(
                "The morning air was cool.",
                restored.selectedText,
            )
            assertEquals("selection", restored.captureKind)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun oldCaptureJsonDefaultsToPageWithoutSelection() {
        val root = Files.createTempDirectory("capture-legacy").toFile()
        try {
            File(root, "captures.json").writeText(
                """{"version":1,"items":[{"id":"old","title":"Old","sourceUrl":"https://example.com/old","sharedText":"https://example.com/old","body":"old body","capturedAt":"2026-12-09T04:00:00Z","extractionStatus":"ready","extractionError":"","files":[]}]}""",
            )
            val capture = JournalCaptureInbox(
                File(root, "captures.json"),
            ).get("old")!!

            assertEquals("", capture.canonicalIdentity)
            assertEquals("", capture.selectedText)
            assertEquals("page", capture.captureKind)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun findsAnExistingCaptureByCanonicalIdentity() {
        val root = Files.createTempDirectory("capture-duplicate").toFile()
        try {
            val store = JournalCaptureInbox(File(root, "captures.json"))
            val existing = store.add(
                title = "Story",
                sourceUrl = "https://example.com/story?utm_source=x",
                canonicalIdentity = "https://example.com/story",
                sharedText = "https://example.com/story?utm_source=x",
                body = "Body",
                extractionStatus = "ready",
                extractionError = "",
                files = emptyList(),
                capturedAt = Instant.parse("2026-12-09T04:00:00Z"),
            )

            assertEquals(
                existing.id,
                store.findByCanonicalIdentity(
                    "https://example.com/story",
                )?.id,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun capture(
        store: JournalCaptureInbox,
        url: String,
    ): JournalCapture = store.add(
        title = url.substringAfterLast('/'),
        sourceUrl = url,
        sharedText = url,
        body = "",
        extractionStatus = "source",
        extractionError = "Extraction unavailable",
        files = emptyList(),
        capturedAt = Instant.parse("2026-12-04T01:00:00Z"),
    )
}
