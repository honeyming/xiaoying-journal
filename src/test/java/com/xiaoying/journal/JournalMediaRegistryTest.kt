package com.xiaoying.journal

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalMediaRegistryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun duplicateImportsShareOneContentObject() {
        val registry = registry()
        repeat(10) { index ->
            registry.recordContent(
                content(
                    hash = HASH_A,
                    originalPath = "/phone/media/$HASH_A.jpg",
                ),
            )
            registry.addReference(
                HASH_A,
                reference(sourceId = "image-$index"),
            )
        }

        assertEquals(1, registry.contentCount)
        assertEquals(10, registry.references(HASH_A).size)
        assertEquals(1, registry.contentStatistics().optInt("total"))
    }

    @Test
    fun duplicateContentKeepsTheFirstOriginalObject() {
        val registry = registry()
        registry.recordContent(content(originalPath = "/phone/one.jpg"))
        registry.recordContent(
            content(originalPath = "/phone/two.jpg")
                .copy(
                    displayPath = "/phone/display-two.jpg",
                    updatedAt = 2_000L,
                ),
        )

        assertEquals(1, registry.contentCount)
        assertEquals(
            "/phone/one.jpg",
            registry.content(HASH_A)?.originalPath,
        )
        assertEquals(
            "/phone/display-two.jpg",
            registry.content(HASH_A)?.displayPath,
        )
    }

    @Test
    fun allContentsExposesEveryActiveMediaObject() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.recordContent(
            content(
                hash = HASH_B,
                originalPath = "/phone/media/$HASH_B.jpg",
            ),
        )

        assertEquals(
            setOf(HASH_A, HASH_B),
            registry.allContents().map { it.hash }.toSet(),
        )
    }

    @Test
    fun multipleReferencesPreventReclamation() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.addReference(HASH_A, reference(sourceId = "post-1"))
        registry.addReference(
            HASH_A,
            reference(sourceType = "draft", sourceId = "draft-1"),
        )

        assertFalse(registry.requestDelete(HASH_A, now = 10_000L))
        assertTrue(registry.references(HASH_A).isNotEmpty())
        assertEquals("draft-1", registry.references(HASH_A).last().sourceId)
    }

    @Test
    fun unknownReferencesRemainProtected() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.addReference(
            HASH_A,
            reference(
                sourceType = "unknown",
                sourceId = "unindexed-file",
                location = "/phone/imports/unknown.jpg",
            ),
        )

        assertFalse(registry.requestDelete(HASH_A, now = 10_000L))
        assertFalse(
            registry.canReclaim(
                HASH_A,
                now = Long.MAX_VALUE / 2,
                graceMillis = 1L,
            ),
        )
    }

    @Test
    fun tombstoneSurvivesRestartAndExpiresAfterGracePeriod() {
        val file = File(temporary.root, "journal-media-registry.json")
        val first = JournalMediaRegistry(file) { 1_000L }
        first.recordContent(content(HASH_A))
        first.addReference(HASH_A, reference())
        first.removeReference(
            HASH_A,
            sourceType = "post",
            sourceId = "post-1",
            attachmentId = "attachment-1",
        )
        assertTrue(first.requestDelete(HASH_A, now = 1_000L))

        val restarted = JournalMediaRegistry(file) { 1_000L }
        assertNotNull(restarted.deletedAt(HASH_A))
        assertFalse(
            restarted.canReclaim(
                HASH_A,
                now = 1_500L,
                graceMillis = 1_000L,
            ),
        )
        assertTrue(
            restarted.canReclaim(
                HASH_A,
                now = 2_001L,
                graceMillis = 1_000L,
            ),
        )
    }

    @Test
    fun activeMediaHoldPreventsDeleteAndReclaim() {
        var now = 1_000L
        val holds = JournalMediaHolds(
            File(temporary.root, "media-holds.json"),
        ) { now }
        val registry = JournalMediaRegistry(
            File(temporary.root, "registry-held.json"),
            holds,
        ) { now }
        registry.recordContent(content(HASH_A))

        assertTrue(registry.hold(HASH_A, "editor:draft-1", 100_000L))
        assertFalse(registry.requestDelete(HASH_A, now))
        now = 20_000L
        assertFalse(
            registry.canReclaim(
                HASH_A,
                now = now,
                graceMillis = 1L,
            ),
        )

        assertEquals(1, registry.releaseHolds("editor:draft-1"))
        assertTrue(registry.requestDelete(HASH_A, now))
        assertTrue(
            registry.canReclaim(
                HASH_A,
                now = now + 2L,
                graceMillis = 1L,
            ),
        )
    }

    @Test
    fun mergingAnotherRegistryPreservesExistingReferences() {
        val first = registry()
        first.recordContent(content(HASH_A))
        first.addReference(HASH_A, reference(sourceId = "post-a"))

        val incoming = registry("incoming.json")
        incoming.recordContent(
            content(
                hash = HASH_B,
                originalPath = "/phone/media/$HASH_B.png",
            ),
        )
        incoming.addReference(
            HASH_B,
            reference(sourceId = "post-b"),
        )

        first.mergeFrom(incoming.exportJson())

        assertEquals(2, first.contentCount)
        assertEquals(1, first.references(HASH_A).size)
        assertEquals(1, first.references(HASH_B).size)
        assertFalse(File(first.path + ".part").exists())
    }

    @Test
    fun removingOneSourceKeepsSharedContentReferenced() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.addReference(HASH_A, reference(sourceId = "post-1"))
        registry.addReference(
            HASH_A,
            reference(sourceType = "draft", sourceId = "draft-1"),
        )

        assertEquals(
            listOf(HASH_A),
            registry.removeSourceReferences("draft", "draft-1"),
        )
        assertEquals(1, registry.references(HASH_A).size)
        assertFalse(registry.requestDelete(HASH_A))
    }

    @Test
    fun staleAttachmentReferenceIsPrunedOnlyForItsSource() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.addReference(
            HASH_A,
            reference(sourceId = "post-1", attachmentId = "old"),
        )
        registry.addReference(
            HASH_A,
            reference(sourceId = "post-2", attachmentId = "keep"),
        )

        registry.pruneSourceAttachmentReferences(
            sourceType = "post",
            activeBySource = mapOf(
                "post-1" to setOf("new"),
                "post-2" to setOf("keep"),
            ),
        )

        assertTrue(
            registry.references(HASH_A).none {
                it.sourceId == "post-1"
            },
        )
        assertTrue(
            registry.references(HASH_A).any {
                it.sourceId == "post-2" &&
                    it.attachmentId == "keep"
            },
        )
    }

    @Test
    fun replacementAttachmentWinsOverStalePostReference() {
        val registry = registry()
        registry.recordContent(content(HASH_A))
        registry.addReference(
            HASH_A,
            reference(
                sourceType = "attachment",
                sourceId = "image-1",
                attachmentId = "image-1",
            ),
        )
        registry.addReference(
            HASH_A,
            reference(
                sourceType = "post",
                sourceId = "post-1",
                attachmentId = "image-1",
            ),
        )
        registry.recordContent(
            content(
                hash = HASH_B,
                originalPath = "/phone/media/$HASH_B.jpg",
            ),
        )
        registry.addReference(
            HASH_B,
            reference(
                sourceType = "attachment",
                sourceId = "image-1",
                attachmentId = "image-1",
            ),
        )
        registry.removeReference(
            HASH_A,
            sourceType = "attachment",
            sourceId = "image-1",
            attachmentId = "image-1",
        )

        assertEquals(
            HASH_B,
            registry.findByAttachmentId("image-1")?.hash,
        )
    }

    private fun registry(name: String = "registry.json"): JournalMediaRegistry =
        JournalMediaRegistry(File(temporary.root, name))

    private fun content(
        hash: String = HASH_A,
        originalPath: String = "/phone/media/$HASH_A.jpg",
    ): JournalMediaContent = JournalMediaContent(
        hash = hash,
        byteSize = 42L,
        mimeType = "image/jpeg",
        width = 1200,
        height = 3000,
        orientation = 0,
        originalPath = originalPath,
        displayPath = originalPath,
        thumbnailPath = "",
        createdAt = 1_000L,
    )

    private fun reference(
        sourceType: String = "post",
        sourceId: String = "post-1",
        attachmentId: String = "attachment-1",
        location: String = "timeline",
    ): JournalMediaReference = JournalMediaReference(
        sourceType = sourceType,
        sourceId = sourceId,
        attachmentId = attachmentId,
        location = location,
        updatedAt = 1_000L,
    )

    private companion object {
        const val HASH_A =
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        const val HASH_B =
            "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
    }
}
