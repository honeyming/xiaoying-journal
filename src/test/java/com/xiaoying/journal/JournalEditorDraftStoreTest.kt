package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalEditorDraftStoreTest {
    @Test
    fun savesLoadsAndRemovesDraft() {
        val file = File.createTempFile("editor-drafts", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "entry-a",
            entryId = "entry-a",
            body = "Line\n\n![Photo](attachment:image-a)",
            tags = listOf("life"),
            expectedRevision = "rev-1",
            mode = "markdown",
            draftFilesJson = "[]",
            themeId = "quiet-rose",
            html = "<p data-polish-id=\"xy-a\">Line</p>",
            editor = "v2",
            clientEntryId = "local-draft-a",
            localPending = true,
            title = "Draft title",
            themeCss = ".journal-document{color:#332d2f}",
        )

        val reopened = JournalEditorDraftStore(file).load("entry-a")
        assertEquals("entry-a", reopened!!.optString("entryId"))
        assertEquals("rev-1", reopened.optString("expectedRevision"))
        assertEquals("quiet-rose", reopened.optString("themeId"))
        assertEquals(
            "<p data-polish-id=\"xy-a\">Line</p>",
            reopened.optString("html"),
        )
        assertEquals("v2", reopened.optString("editor"))
        assertEquals(
            "local-draft-a",
            reopened.optString("clientEntryId"),
        )
        assertEquals(true, reopened.optBoolean("localPending"))
        assertEquals("Draft title", reopened.optString("title"))
        assertEquals(
            ".journal-document{color:#332d2f}",
            reopened.optString("themeCss"),
        )
        assertEquals("markdown", reopened.optString("mode"))
        assertEquals(1, reopened.optJSONArray("tags")!!.length())

        JournalEditorDraftStore(file).remove("entry-a")
        assertNull(JournalEditorDraftStore(file).load("entry-a"))
    }

    @Test
    fun listsOnlyMeaningfulDraftsNewestFirst() {
        val file = File.createTempFile("editor-drafts-list", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "older",
            entryId = "older",
            body = "Older draft",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
        )
        Thread.sleep(5)
        store.save(
            draftId = "newer",
            entryId = "",
            body = "Newer draft",
            tags = listOf("travel"),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
        )
        Thread.sleep(5)
        store.save(
            draftId = "empty",
            entryId = "",
            body = " ",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            html = "<p><br></p>",
        )

        val drafts = JournalEditorDraftStore(file).list(10)

        assertEquals(
            listOf("newer", "older"),
            drafts.map { it.getString("draftId") },
        )
        assertEquals("Newer draft", drafts[0].getString("preview"))
        assertEquals("travel", drafts[0].getJSONArray("tags").getString(0))
    }

    @Test
    fun trashedDraftCanBeRestored() {
        val file = File.createTempFile("editor-drafts-trash", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "draft-a",
            entryId = "",
            body = "Keep this draft",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
        )

        assertTrue(store.trash("draft-a"))
        assertNull(JournalEditorDraftStore(file).load("draft-a"))
        assertEquals(0, JournalEditorDraftStore(file).list().size)

        assertTrue(JournalEditorDraftStore(file).restore("draft-a"))
        val restored = JournalEditorDraftStore(file).load("draft-a")
        assertEquals("Keep this draft", restored!!.getString("body"))
    }

    @Test
    fun staleQueuedSaveCannotResurrectRemovedDraft() {
        val file = File.createTempFile("editor-drafts-race", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "draft-race",
            entryId = "entry-race",
            body = "before delete",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_000L,
        )
        store.remove("draft-race", deletedAtMillis = 2_000L)
        assertTrue(store.isDiscarded("draft-race"))

        store.save(
            draftId = "draft-race",
            entryId = "entry-race",
            body = "queued stale save",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_500L,
        )

        assertNull(JournalEditorDraftStore(file).load("draft-race"))

        store.save(
            draftId = "draft-race",
            entryId = "entry-race",
            body = "new edit after delete",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 3_000L,
        )
        assertEquals(
            "new edit after delete",
            JournalEditorDraftStore(file).load("draft-race")
                ?.getString("body"),
        )
        assertFalse(store.isDiscarded("draft-race"))
    }

    @Test
    fun removingAnAbsentDraftStillBlocksAnOlderSave() {
        val file = File.createTempFile("editor-drafts-tombstone", ".json")
            .also {
                it.delete()
                it.deleteOnExit()
            }
        val store = JournalEditorDraftStore(file)

        store.remove("never-visible", deletedAtMillis = 2_000L)
        store.save(
            draftId = "never-visible",
            entryId = "",
            body = "late stale write",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_000L,
        )

        assertNull(JournalEditorDraftStore(file).load("never-visible"))
    }

    @Test
    fun trashBlocksOldSavesAndRestoreAllowsNewOnes() {
        val file = File.createTempFile("editor-drafts-restore-race", ".json")
            .also {
                it.delete()
                it.deleteOnExit()
            }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "draft-restore",
            entryId = "",
            body = "keep me",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_000L,
        )
        assertTrue(store.trash("draft-restore"))

        store.save(
            draftId = "draft-restore",
            entryId = "",
            body = "stale before restore",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_500L,
        )
        assertNull(JournalEditorDraftStore(file).load("draft-restore"))

        assertTrue(store.restore("draft-restore"))
        store.save(
            draftId = "draft-restore",
            entryId = "",
            body = "new edit after restore",
            tags = emptyList(),
            expectedRevision = "",
            mode = "edit",
            draftFilesJson = "[]",
            savedAtMillis = 1_600L,
        )
        assertEquals(
            "new edit after restore",
            JournalEditorDraftStore(file).load("draft-restore")
                ?.getString("body"),
        )
    }

    @Test
    fun trashAllRemovesEveryUnfinishedDraft() {
        val file = File.createTempFile("editor-drafts-clear", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        listOf("draft-a", "draft-b").forEach { draftId ->
            store.save(
                draftId = draftId,
                entryId = "",
                body = "Draft $draftId",
                tags = emptyList(),
                expectedRevision = "",
                mode = "edit",
                draftFilesJson = "[]",
            )
        }

        assertEquals(setOf("draft-a", "draft-b"), store.trashAll().toSet())
        assertEquals(0, JournalEditorDraftStore(file).list().size)
        assertTrue(JournalEditorDraftStore(file).restore("draft-a"))
        assertTrue(JournalEditorDraftStore(file).restore("draft-b"))
        assertEquals(
            setOf("draft-a", "draft-b"),
            JournalEditorDraftStore(file).list().map {
                it.getString("draftId")
            }.toSet(),
        )
    }
}
