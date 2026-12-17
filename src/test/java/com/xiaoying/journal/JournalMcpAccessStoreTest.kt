package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalMcpAccessStoreTest {
    @Test
    fun createsIndependentClientsAndPersistsThem() {
        val file = tempFile("clients")
        val tokens = ArrayDeque(listOf("token-a", "token-b"))
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { tokens.removeFirst() },
        )

        val first = store.createClient("Codex")
        val second = store.createClient("Cursor")
        val reloaded = JournalMcpAccessStore(file)

        assertEquals("token-a", first.token)
        assertEquals("token-b", second.token)
        assertEquals(2, reloaded.clients().size)
        assertNotNull(reloaded.authenticate("token-a"))
        assertNotNull(reloaded.authenticate("token-b"))
        assertNull(reloaded.authenticate("unknown"))
    }

    @Test
    fun rotatingOneClientInvalidatesOnlyItsPreviousToken() {
        val file = tempFile("rotate")
        val tokens = ArrayDeque(listOf("old-a", "token-b", "new-a"))
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { tokens.removeFirst() },
        )
        val first = store.createClient("Codex")
        store.createClient("Cursor")

        val rotated = store.rotateToken(first.client.id)

        assertEquals("new-a", rotated?.token)
        assertNull(store.authenticate("old-a"))
        assertNotNull(store.authenticate("new-a"))
        assertNotNull(store.authenticate("token-b"))
    }

    @Test
    fun disablingAClientAndRestrictingToolsAreEnforced() {
        val file = tempFile("tools")
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { "token-a" },
        )
        val created = store.createClient(
            "Codex",
            setOf("xiaoying_search_notes", "xiaoying_read_note"),
        )

        assertTrue(store.setAllowedTools(
            created.client.id,
            setOf("xiaoying_search_notes"),
        ))
        val allowed = store.authenticate("token-a")
        assertEquals(setOf("xiaoying_search_notes"), allowed?.allowedTools)

        assertTrue(store.setEnabled(created.client.id, false))
        assertNull(store.authenticate("token-a"))
        assertTrue(store.setEnabled(created.client.id, true))
        assertNotNull(store.authenticate("token-a"))
    }

    @Test
    fun existingReadTokenIsImportedAsALegacyClient() {
        val file = tempFile("legacy")
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { "new-token" },
        )

        val client = store.authenticate(
            token = "legacy-token",
            legacyToken = "legacy-token",
        )

        assertNotNull(client)
        assertEquals(1, store.clients().size)
        assertTrue(store.clients().first().name.contains("Existing"))
        assertNotNull(store.authenticate("legacy-token"))
    }

    @Test
    fun archiveToolIsOptInForNewClients() {
        val file = tempFile("archive")
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { "token-a" },
        )
        val client = store.createClient("Codex")

        assertFalse(
            "xiaoying_save_conversation" in client.client.allowedTools,
        )
        assertTrue(
            store.setAllowedTools(
                client.client.id,
                client.client.allowedTools +
                    "xiaoying_save_conversation",
            ),
        )
        assertTrue(
            "xiaoying_save_conversation" in
                store.authenticate("token-a")!!.allowedTools,
        )
    }

    @Test
    fun existingAgentInboxClientsGainHeartbeatAccess() {
        val file = tempFile("heartbeat")
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { "token-a" },
        )
        store.createClient(
            "Legacy worker",
            setOf(
                "xiaoying_list_agent_tasks",
                "xiaoying_claim_agent_task",
                "xiaoying_complete_agent_task",
            ),
        )

        val allowed = store.authenticate("token-a")!!.allowedTools

        assertTrue("xiaoying_agent_heartbeat" in allowed)
        assertTrue(
            "xiaoying_update_agent_task_progress" in allowed,
        )
        assertTrue("xiaoying_list_agent_tasks" in allowed)
    }

    @Test
    fun auditRecordsClientToolStatusAndResult() {
        val file = tempFile("audit")
        val store = JournalMcpAccessStore(
            file = file,
            tokenFactory = { "token-a" },
        )
        val created = store.createClient("Codex")

        store.recordAudit(
            clientId = created.client.id,
            clientName = created.client.name,
            tool = "xiaoying_read_note",
            entryId = "entry-1",
            status = "ok",
            detail = "1 note",
            durationMs = 18,
        )

        val event = store.audit().single()
        assertEquals(created.client.id, event.clientId)
        assertEquals("xiaoying_read_note", event.tool)
        assertEquals("entry-1", event.entryId)
        assertEquals("ok", event.status)
        assertEquals(18, event.durationMs)
    }

    private fun tempFile(name: String): File =
        File.createTempFile("journal-mcp-access-$name-", ".json").apply {
            delete()
        }
}
