package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalBackupPreflightTest {
    @Test
    fun validPhonePayloadIsCountedBeforeRestore() {
        val root = Files.createTempDirectory("backup-preflight").toFile()
        val database = root.resolve("database/journal-outbox.sqlite3")
        database.parentFile?.mkdirs()
        database.writeBytes(sqliteHeader())
        val media = root.resolve("files/journal-media/a/image.jpg")
        media.parentFile?.mkdirs()
        media.writeText("image")
        root.resolve("files/journal-editor-drafts.json").writeText(
            JSONObject()
                .put("version", 2)
                .put("drafts", JSONObject())
                .put("deletedDrafts", JSONObject())
                .toString(),
        )
        root.resolve("files/ying-runtime/mcp/index.json")
            .apply { parentFile?.mkdirs() }
            .writeText(JSONArray().toString())
        root.resolve("files/journal-agent-drafts.json").writeText(
            JSONObject()
                .put("version", 1)
                .put("drafts", JSONArray())
                .toString(),
        )
        root.resolve("files/ying-runtime/telegram/delegations.json")
            .apply { parentFile?.mkdirs() }
            .writeText(
                JSONObject()
                    .put("tasks", JSONArray())
                    .toString(),
            )
        root.resolve("files/ying-runtime/telegram/workflows.json")
            .writeText(
                JSONObject()
                    .put("workflows", JSONArray())
                    .toString(),
            )

        val summary = JournalBackupPreflight.inspect(root, database)

        assertTrue(summary.getBoolean("ok"))
        assertEquals("phone", summary.getString("kind"))
        assertEquals(1, summary.getInt("mediaFiles"))
        assertEquals(5L, summary.getLong("mediaBytes"))
        assertEquals(5, summary.getInt("jsonStores"))
    }

    @Test
    fun malformedJsonFailsBeforeLiveDataIsTouched() {
        val root = Files.createTempDirectory("backup-preflight-json").toFile()
        val database = root.resolve("database/journal-outbox.sqlite3")
        database.parentFile?.mkdirs()
        database.writeBytes(sqliteHeader())
        root.resolve("files/journal-editor-drafts.json")
            .apply { parentFile?.mkdirs() }
            .writeText("{")

        val error = assertThrows(IllegalStateException::class.java) {
            JournalBackupPreflight.inspect(root, database)
        }
        assertTrue(error.message.orEmpty().contains("editor drafts"))
    }

    @Test
    fun malformedAgentTaskHistoryFailsBeforeRestore() {
        val root = Files.createTempDirectory(
            "backup-preflight-agent-tasks",
        ).toFile()
        val database = root.resolve("database/journal-outbox.sqlite3")
        database.parentFile?.mkdirs()
        database.writeBytes(sqliteHeader())
        root.resolve("files/ying-runtime/telegram/delegations.json")
            .apply { parentFile?.mkdirs() }
            .writeText("{")

        val error = assertThrows(IllegalStateException::class.java) {
            JournalBackupPreflight.inspect(root, database)
        }
        assertTrue(error.message.orEmpty().contains("Agent task history"))
    }

    @Test
    fun nonSqliteDatabaseFailsBeforeRestore() {
        val root = Files.createTempDirectory("backup-preflight-db").toFile()
        val database = root.resolve("database/journal-outbox.sqlite3")
        database.parentFile?.mkdirs()
        database.writeText("not a database")

        val error = assertThrows(IllegalStateException::class.java) {
            JournalBackupPreflight.inspect(root, database)
        }
        assertTrue(error.message.orEmpty().contains("SQLite"))
    }

    private fun sqliteHeader(): ByteArray =
        "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) +
            ByteArray(64)
}
