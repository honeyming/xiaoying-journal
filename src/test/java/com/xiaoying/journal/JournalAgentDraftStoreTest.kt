package com.xiaoying.journal

import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class JournalAgentDraftStoreTest {
    @Test
    fun createsNewDraftAndPersistsIt() {
        val file = tempFile("new")
        val store = JournalAgentDraftStore(file)

        val created = store.createNew(
            clientId = "client-a",
            clientName = "Codex",
            title = "Agent draft",
            contentMarkdown = "今天在青岚湖骑行。",
            tags = listOf("骑行"),
            localDate = "2026-12-04",
        )
        val reloaded = JournalAgentDraftStore(file)

        assertEquals("new", created.kind)
        assertEquals("draft", created.status)
        assertEquals(1, reloaded.listForClient("client-a").size)
        assertEquals(
            created.contentMarkdown,
            reloaded.getForClient(created.id, "client-a")
                ?.contentMarkdown,
        )
    }

    @Test
    fun editDraftKeepsTheRemoteBaseline() {
        val store = JournalAgentDraftStore(tempFile("edit"))

        val created = store.createEdit(
            clientId = "client-a",
            clientName = "Codex",
            targetEntryId = "entry-1",
            baseRevision = "revision-4",
            baseContentHash = "hash-4",
            title = "Updated draft",
            contentMarkdown = "Updated body",
            tags = listOf("编辑"),
            summary = "Tighten the paragraph.",
        )

        assertEquals("edit", created.kind)
        assertEquals("entry-1", created.targetEntryId)
        assertEquals("revision-4", created.baseRevision)
        assertEquals("hash-4", created.baseContentHash)
        assertEquals("Tighten the paragraph.", created.summary)
    }

    @Test
    fun oneClientCannotReadAnotherClientsDraft() {
        val store = JournalAgentDraftStore(tempFile("scope"))
        val created = store.createNew(
            clientId = "client-a",
            clientName = "Codex",
            title = "Private draft",
            contentMarkdown = "Only the owner should read this.",
            tags = emptyList(),
            localDate = "2026-12-04",
        )

        assertNotNull(store.getForClient(created.id, "client-a"))
        assertNull(store.getForClient(created.id, "client-b"))
        assertEquals(0, store.listForClient("client-b").size)
    }

    @Test
    fun idempotencyKeyDoesNotCreateDuplicateDrafts() {
        val store = JournalAgentDraftStore(tempFile("idempotent"))
        val first = store.createNew(
            clientId = "ying",
            clientName = "Ying",
            title = "Local draft",
            contentMarkdown = "Keep one copy.",
            tags = emptyList(),
            localDate = "2026-12-05",
            idempotencyKey = "run-1:call-1",
        )
        val second = store.createNew(
            clientId = "ying",
            clientName = "Ying",
            title = "Local draft",
            contentMarkdown = "Keep one copy.",
            tags = emptyList(),
            localDate = "2026-12-05",
            idempotencyKey = "run-1:call-1",
        )

        assertEquals(first.id, second.id)
        assertFalse(first.idempotentReplay)
        assertTrue(second.idempotentReplay)
        assertEquals(1, store.listForClient("ying").size)
        assertThrows(IllegalArgumentException::class.java) {
            store.createNew(
                clientId = "ying",
                clientName = "Ying",
                title = "Local draft",
                contentMarkdown = "Different content under the same key.",
                tags = emptyList(),
                localDate = "2026-12-05",
                idempotencyKey = "run-1:call-1",
            )
        }
        val otherClient = store.createNew(
            clientId = "other",
            clientName = "Other",
            title = "Local draft",
            contentMarkdown = "Keep one copy.",
            tags = emptyList(),
            localDate = "2026-12-05",
            idempotencyKey = "run-1:call-1",
        )
        assertTrue(otherClient.id != first.id)
    }

    @Test
    fun appliedDraftCanBeUndoneOnlyOnce() {
        val store = JournalAgentDraftStore(tempFile("undo"))
        val created = store.createNew(
            clientId = "client-a",
            clientName = "Codex",
            title = "Undo draft",
            contentMarkdown = "New body",
            tags = listOf("AI"),
            localDate = "2026-12-04",
        )
        val undo = org.json.JSONObject()
            .put("kind", "new")
            .put("clientEntryId", "agent-entry")

        val applied = store.markApplied(
            id = created.id,
            appliedEntryId = "local-agent-entry",
            appliedClientEntryId = "agent-entry",
            undo = undo,
        )
        assertEquals("applied", applied?.status)
        assertNull(
            store.markApplied(
                id = created.id,
                appliedEntryId = "second",
                appliedClientEntryId = "second",
                undo = undo,
            ),
        )
        assertEquals(0, store.listForClient("client-a").size)

        val action = store.peekUndo(created.id)
        assertNotNull(action)
        assertEquals("applied", store.get(created.id)?.status)
        store.markUndone(created.id)
        assertEquals("undone", store.get(created.id)?.status)
        assertNull(store.peekUndo(created.id))
    }

    @Test
    fun mergeKeepsNewerLocalDraftAndImportsMissingDraft() {
        val file = tempFile("merge")
        val now = Instant.parse("2026-12-07T10:00:00Z")
        val store = JournalAgentDraftStore(file, clock = { now })
        val current = store.createNew(
            clientId = "ying",
            clientName = "Ying",
            title = "Current draft",
            contentMarkdown = "Keep the current phone copy.",
            tags = emptyList(),
            localDate = "2026-12-07",
        )
        val backup = File(file.parentFile, "agent-drafts-backup.json")
        backup.writeText(
            JSONObject()
                .put(
                    "drafts",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("id", current.id)
                                .put("status", "discarded")
                                .put(
                                    "createdAt",
                                    "2026-12-07T09:00:00Z",
                                )
                                .put(
                                    "discardedAt",
                                    "2026-12-07T09:30:00Z",
                                ),
                        )
                        .put(
                            JSONObject()
                                .put("id", "restored-draft")
                                .put("kind", "new")
                                .put("status", "draft")
                                .put("clientId", "codex")
                                .put("clientName", "Codex")
                                .put(
                                    "contentMarkdown",
                                    "Restored content.",
                                )
                                .put(
                                    "createdAt",
                                    "2026-12-07T10:05:00Z",
                                ),
                        ),
                )
                .toString(),
        )

        val merged = store.mergeFrom(backup)

        assertEquals(1, merged)
        assertEquals("draft", store.get(current.id)?.status)
        assertNotNull(store.get("restored-draft"))
    }

    private fun tempFile(name: String): File =
        File.createTempFile("journal-agent-drafts-$name-", ".json").apply {
            delete()
        }
}
