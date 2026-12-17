package com.xiaoying.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YingSessionStoreTest {
    @Test
    fun upgradeToleratesPartiallyAppliedPrivateColumns() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "ying-upgrade-test.sqlite3"
        context.deleteDatabase(databaseName)
        val legacy = context.openOrCreateDatabase(
            databaseName,
            android.content.Context.MODE_PRIVATE,
            null,
        )
        legacy.execSQL(
            """
            CREATE TABLE outbox (
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                body TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                created_at TEXT NOT NULL,
                files_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL,
                is_private INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        legacy.execSQL(
            """
            CREATE TABLE trashed_outbox (
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                body TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                created_at TEXT NOT NULL,
                files_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL,
                is_private INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        legacy.version = 6
        legacy.close()

        val outbox = JournalOutbox(context, databaseName)
        try {
            outbox.readableDatabase.rawQuery(
                "SELECT name FROM sqlite_master " +
                    "WHERE type='table' AND name='ying_sessions'",
                null,
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            outbox.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun persistsAndDeletesSessionCascade() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "ying-session-store-test.sqlite3"
        context.deleteDatabase(databaseName)
        val outbox = JournalOutbox(context, databaseName)
        try {
            val store = YingSessionStore(outbox)
            val sessionId = store.createSession("Testing Ying", "entry-1")
            val runId = store.startRun(
                sessionId,
                "把标题改短",
                """{"page":"editor"}""",
            )
            store.updateRunProgress(runId, "deepseek", 3)
            store.finishRun(
                runId,
                "completed",
                """{"message":"done"}""",
            )
            store.appendToolEvent(
                runId,
                "search_notes",
                "READ",
                """{"query":"青岚湖"}""",
                """{"hits":1}""",
            )

            assertEquals(1, store.listSessions().length())
            assertEquals(1, store.listEvents(runId).length())
            assertEquals(
                "search_notes",
                store.listEvents(runId)
                    .getJSONObject(0)
                    .getString("tool"),
            )
            assertTrue(store.hasRun(runId))
            assertTrue(store.hasSession(sessionId))
            val conversation = store.recentConversation(sessionId, 8)
            assertEquals(2, conversation.length())
            assertEquals("user", conversation.getJSONObject(0).getString("role"))
            assertEquals(
                "assistant",
                conversation.getJSONObject(1).getString("role"),
            )

            store.deleteSession(sessionId)

            assertTrue(store.listSessions().length() == 0)
            assertFalse(store.hasRun(runId))
            assertTrue(store.listEvents(runId).length() == 0)
        } finally {
            outbox.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun listsRunsAndDetailsAndDeletesAllSessions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "ying-session-history-test.sqlite3"
        context.deleteDatabase(databaseName)
        val outbox = JournalOutbox(context, databaseName)
        try {
            val store = YingSessionStore(outbox)
            val first = store.createSession("First", "entry-1")
            val second = store.createSession("Second", "entry-2")
            val runId = store.startRun(
                first,
                "Summarize today",
                """{"page":"timeline"}""",
            )
            store.finishRun(
                runId,
                "completed",
                """{"message":"done"}""",
            )
            store.appendToolEvent(
                runId,
                "search_notes",
                "READ",
                """{"query":"today"}""",
                """{"items":[]}""",
            )

            assertEquals(1, store.listRuns(first).length())
            val details = store.listSessionDetails(first)
            assertTrue(details.getBoolean("available"))
            assertEquals("First", details.getJSONObject("session").getString("title"))
            assertEquals(
                1,
                details.getJSONArray("runs")
                    .getJSONObject(0)
                    .getJSONArray("events")
                    .length(),
            )
            assertFalse(store.listSessionDetails("missing").getBoolean("available"))

            store.deleteAllSessions()

            assertEquals(0, store.listSessions().length())
            assertFalse(store.hasRun(runId))
            assertFalse(store.listSessionDetails(second).getBoolean("available"))
        } finally {
            outbox.close()
            context.deleteDatabase(databaseName)
        }
    }
}
