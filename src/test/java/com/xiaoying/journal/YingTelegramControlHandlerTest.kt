package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTelegramControlHandlerTest {
    @Test
    fun approvesAStagedTaskAndRejectsAnotherAction() {
        val root = Files.createTempDirectory("ying-control-handler")
            .toFile()
        try {
            val runs = MemoryRunStore()
            runs.events[1L] = event(
                    id = 1L,
                    runId = "run-approve",
                    callId = "call-approve",
                    tool = "create_task",
                    arguments = JSONObject()
                        .put("title", "Buy milk")
                        .put("dueAt", ""),
                )
            runs.events[2L] = event(
                    id = 2L,
                    runId = "run-reject",
                    callId = "call-reject",
                    tool = "create_calendar_event",
                    arguments = JSONObject()
                        .put("date", "2026-12-08")
                        .put("text", "Dinner"),
                )
            val workspace = YingWorkspaceTools(
                YingWorkspaceStore(File(root, "workspace")),
            )
            val calendar = JournalCalendarEventStore(
                File(root, "calendar.json"),
            )
            val tasks = JournalManualTaskStore(File(root, "tasks.json"))
            val taskCalendar = YingTaskCalendarMutations(
                runs,
                calendar,
                tasks,
            )
            val handler = YingTelegramControlHandler(
                runs,
                YingMutationUndoService(runs, workspace),
                taskCalendar,
            )

            val approved = handler.handle(
                JSONObject()
                    .put("action", "approve")
                    .put("runId", "run-approve")
                    .put("callId", "call-approve"),
            )
            val rejected = handler.handle(
                JSONObject()
                    .put("action", "reject")
                    .put("runId", "run-reject")
                    .put("callId", "call-reject"),
            )

            assertTrue(approved.getBoolean("ok"))
            assertTrue(rejected.getBoolean("ok"))
            assertTrue(runs.applied.contains(1L))
            assertTrue(runs.rejected.contains(2L))
            assertEquals(
                1,
                tasks.tasks(JSONObject()).length(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun event(
        id: Long,
        runId: String,
        callId: String,
        tool: String,
        arguments: JSONObject,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("runId", runId)
        .put(
            "result",
            JSONObject()
                .put("arguments", arguments)
                .put(
                    "mutation",
                    JSONObject()
                        .put("callId", callId)
                        .put("tool", tool)
                        .put("effect", "NOTE_MUTATION")
                        .put("preview", tool.replace('_', ' '))
                        .put("applied", false)
                        .put("reversible", true)
                        .put("requiresConfirmation", true)
                        .put("undoKind", "staged"),
                ),
        )

    private class MemoryRunStore : YingRunStore {
        val events = linkedMapOf<Long, JSONObject>()
        val applied = mutableSetOf<Long>()
        val rejected = mutableSetOf<Long>()

        override fun createSession(title: String, entryId: String): String =
            "session"

        override fun startRun(
            sessionId: String,
            request: String,
            contextJson: String,
        ): String = "run"

        override fun updateRunProgress(
            runId: String,
            provider: String,
            rounds: Int,
        ) = Unit

        override fun finishRun(
            runId: String,
            status: String,
            resultJson: String,
        ) = Unit

        override fun appendToolEvent(
            runId: String,
            toolName: String,
            effect: String,
            argsJson: String,
            resultJson: String,
        ): Long = 0L

        override fun listSessions(): JSONArray = JSONArray()

        override fun listRuns(sessionId: String): JSONArray = JSONArray()

        override fun listSessionDetails(sessionId: String): JSONObject =
            JSONObject()

        override fun searchSessions(query: String, limit: Int): JSONArray =
            JSONArray()

        override fun listEvents(runId: String): JSONArray = JSONArray().apply {
            events.values.forEach(::put)
        }

        override fun hasRun(runId: String): Boolean = true

        override fun hasSession(sessionId: String): Boolean = true

        override fun recentConversation(
            sessionId: String,
            limit: Int,
        ): JSONArray = JSONArray()

        override fun deleteSession(sessionId: String) = Unit

        override fun deleteAllSessions() = Unit

        override fun markToolEventApplied(
            eventId: Long,
            resultJson: String,
        ) {
            applied += eventId
        }

        override fun markToolEventRejected(
            eventId: Long,
            resultJson: String,
        ) {
            rejected += eventId
        }
    }
}
