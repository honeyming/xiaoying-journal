package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalOutboxFileStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun copiesDraftImageIntoPermanentOutboxStorage() {
        val root = temporaryFolder.newFolder("journal-outbox")
        val draft = temporaryFolder.newFile("draft.jpg")
        draft.writeText("image-bytes")
        val store = JournalOutboxFileStore(root)

        val persisted = store.persist(
            "entry-1",
            listOf(
                OutboxFile(
                    path = draft.absolutePath,
                    name = "photo.jpg",
                    mimeType = "image/jpeg",
                ),
            ),
        ).single()

        assertEquals("photo.jpg", persisted.name)
        assertEquals("image/jpeg", persisted.mimeType)
        assertTrue(persisted.path.startsWith(root.absolutePath))
        assertEquals("image-bytes", java.io.File(persisted.path).readText())
    }

    @Test
    fun alreadyPersistentFileIsNotCopiedAgain() {
        val root = temporaryFolder.newFolder("journal-outbox")
        val file = root.resolve("entry-2/photo.jpg")
        file.parentFile?.mkdirs()
        file.writeText("already-persistent")
        val store = JournalOutboxFileStore(root)
        val source = OutboxFile(
            path = file.absolutePath,
            name = "photo.jpg",
            mimeType = "image/jpeg",
        )

        val persisted = store.persist("entry-2", listOf(source)).single()

        assertEquals(file.absolutePath, persisted.path)
    }

    @Test
    fun duplicateSelectionOfTheSameMediaIsStoredOnce() {
        val root = temporaryFolder.newFolder("journal-outbox")
        val draft = temporaryFolder.newFile("video.mp4")
        draft.writeText("video-bytes")
        val store = JournalOutboxFileStore(root)
        val selected = OutboxFile(
            path = draft.absolutePath,
            name = "video.mp4",
            mimeType = "video/mp4",
        )

        val persisted = store.persist(
            "entry-3",
            listOf(selected, selected),
        )

        assertEquals(1, persisted.size)
    }

    @Test
    fun separateEditorAdditionsDoNotOverwriteEarlierPhotos() {
        val root = temporaryFolder.newFolder("journal-editor-additions")
        val first = temporaryFolder.newFile("first.jpg")
        val second = temporaryFolder.newFile("second.jpg")
        first.writeText("first")
        second.writeText("second")
        val store = JournalOutboxFileStore(root)

        val firstSaved = store.persist(
            "entry-1-edit-first",
            listOf(
                OutboxFile(first.absolutePath, "first.jpg", "image/jpeg"),
            ),
        ).single()
        val secondSaved = store.persist(
            "entry-1-edit-second",
            listOf(
                OutboxFile(second.absolutePath, "second.jpg", "image/jpeg"),
            ),
        ).single()

        assertEquals("first", java.io.File(firstSaved.path).readText())
        assertEquals("second", java.io.File(secondSaved.path).readText())
    }
}
