package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAiConversationStoreTest {
    @Test
    fun persistsConversationDetailAndSummarySeparately() {
        val root = Files.createTempDirectory("ai-conversations").toFile()
        try {
            val store = JournalAiConversationStore(
                File(root, "conversations.json"),
            )
            val saved = store.save(
                source = "Codex",
                externalConversationId = "thread-1",
                title = "Plan the ride archive",
                participants = listOf("Codex", "示例用户"),
                occurredAt = "2026-12-04T07:00:00Z",
                summary = "Discussed a phone-first route archive.",
                messages = listOf(
                    message("user", "Keep the archive separate."),
                    message("assistant", "It will stay outside the timeline."),
                ),
                citations = listOf(
                    citation("entry-1", "2026-12-03", "青岚湖骑行"),
                ),
                clientId = "client-a",
                clientName = "Codex",
            )

            val summary = store.list().single()
            val detail = JournalAiConversationStore(
                File(root, "conversations.json"),
            ).get(saved.id)

            assertEquals("Codex", summary.source)
            assertEquals(2, summary.messageCount)
            assertEquals(1, summary.citationCount)
            assertNotNull(detail)
            assertEquals(2, detail!!.messages.size)
            assertEquals(
                "entry-1",
                detail.citations.single().entryId,
            )
            assertEquals(
                "Keep the archive separate.",
                detail.messages.first().content,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun sameSourceAndConversationIdUpdatesInsteadOfDuplicating() {
        val file = Files.createTempDirectory("ai-conversation-update")
            .toFile()
            .resolve("conversations.json")
        val store = JournalAiConversationStore(file)
        val first = store.save(
            source = "Cursor",
            externalConversationId = "conversation-7",
            title = "First title",
            participants = listOf("Cursor"),
            occurredAt = "2026-12-04T07:00:00Z",
            summary = "First summary",
            messages = listOf(message("user", "First")),
            citations = emptyList(),
            clientId = "client-a",
            clientName = "Cursor",
        )
        val second = store.save(
            source = "Cursor",
            externalConversationId = "conversation-7",
            title = "Updated title",
            participants = listOf("Cursor", "示例用户"),
            occurredAt = "2026-12-04T08:00:00Z",
            summary = "Updated summary",
            messages = listOf(message("user", "Updated")),
            citations = emptyList(),
            clientId = "client-a",
            clientName = "Cursor",
        )

        assertEquals(first.id, second.id)
        assertEquals(1, store.list().size)
        assertEquals("Updated title", store.get(first.id)?.title)
        assertTrue(second.updatedAt >= first.updatedAt)
    }

    @Test
    fun boundsMessagesAndTextBeforeWriting() {
        val file = Files.createTempDirectory("ai-conversation-bounds")
            .toFile()
            .resolve("conversations.json")
        val store = JournalAiConversationStore(file)
        val messages = (0..250).map {
            message("user", "message-$it ".repeat(2_000))
        }

        val saved = store.save(
            source = "Test",
            externalConversationId = "large",
            title = "Large",
            participants = emptyList(),
            occurredAt = "2026-12-04T07:00:00Z",
            summary = "summary ".repeat(10_000),
            messages = messages,
            citations = emptyList(),
            clientId = "client-a",
            clientName = "Test",
        )

        assertTrue(saved.messages.size <= 200)
        assertTrue(saved.summary.length <= 20_000)
        assertTrue(
            saved.messages.sumOf { it.content.length } <= 160_000,
        )
    }

    @Test
    fun differentMcpClientsCannotOverwriteEachOther() {
        val file = Files.createTempDirectory("ai-conversation-client")
            .toFile()
            .resolve("conversations.json")
        val store = JournalAiConversationStore(file)

        val codex = store.save(
            source = "Codex",
            externalConversationId = "same-id",
            title = "Codex conversation",
            participants = listOf("Codex"),
            occurredAt = "2026-12-04T07:00:00Z",
            summary = "",
            messages = listOf(message("user", "Codex")),
            citations = emptyList(),
            clientId = "client-codex",
            clientName = "Codex",
        )
        val cursor = store.save(
            source = "Codex",
            externalConversationId = "same-id",
            title = "Cursor conversation",
            participants = listOf("Cursor"),
            occurredAt = "2026-12-04T07:00:00Z",
            summary = "",
            messages = listOf(message("user", "Cursor")),
            citations = emptyList(),
            clientId = "client-cursor",
            clientName = "Cursor",
        )

        assertTrue(codex.id != cursor.id)
        assertEquals(2, store.list().size)
    }

    @Test
    fun deleteAndMergePreservePhoneOnlyAndRestoredConversations() {
        val root = Files.createTempDirectory("ai-conversation-merge").toFile()
        try {
            val target = JournalAiConversationStore(
                File(root, "target.json"),
            )
            val source = JournalAiConversationStore(
                File(root, "source.json"),
            )
            val local = saveConversation(target, "Local", "local")
            val restored = saveConversation(source, "Restored", "remote")

            target.mergeFrom(File(root, "source.json"))
            target.mergeFrom(File(root, "source.json"))

            assertEquals(2, target.list().size)
            assertNotNull(target.get(local.id))
            assertNotNull(target.get(restored.id))
            assertTrue(target.remove(restored.id))
            assertFalse(target.list().any { it.id == restored.id })
        } finally {
            root.deleteRecursively()
        }
    }

    private fun saveConversation(
        store: JournalAiConversationStore,
        source: String,
        externalId: String,
    ): JournalAiConversation = store.save(
        source = source,
        externalConversationId = externalId,
        title = source,
        participants = listOf(source),
        occurredAt = "2026-12-04T07:00:00Z",
        summary = "",
        messages = listOf(message("user", source)),
        citations = emptyList(),
        clientId = "client",
        clientName = source,
    )

    private fun message(
        role: String,
        content: String,
    ): JournalAiConversationMessage = JournalAiConversationMessage(
        role = role,
        content = content,
        timestamp = "2026-12-04T07:00:00Z",
    )

    private fun citation(
        entryId: String,
        date: String,
        excerpt: String,
    ): JournalAiConversationCitation = JournalAiConversationCitation(
        entryId = entryId,
        date = date,
        excerpt = excerpt,
    )
}
