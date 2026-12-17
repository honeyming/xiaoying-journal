package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTaskCalendarMutationTest {
    @Test
    fun calendarEventApplyBecomesUndoableInTheRunJournal() {
        val root = createTempDir("ying-calendar-apply")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "calendar-1",
                    "create_calendar_event",
                    JSONObject()
                        .put("date", "2026-12-05")
                        .put("text", "晚上请客"),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "create_calendar_event")
                        .put("effect", "NOTE_MUTATION")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
            )

            val applied = mutations.applyCalendarEvent(
                runId = "run-calendar",
                callId = "calendar-1",
                date = "2026-12-05",
                text = "晚上请客",
            )

            assertTrue(applied.getBoolean("ok"))
            assertEquals(1, calendar.list().size)
            val stored = runStore.listEvents("run-calendar")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            assertTrue(stored.getBoolean("applied"))
            assertEquals("calendar_event", stored.getString("undoKind"))

            val undone = mutations.undoMutation(
                stored.getJSONObject("undoData"),
            )

            assertTrue(undone.getBoolean("ok"))
            assertEquals(0, calendar.list().size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun taskCreationApplyCanBeUndone() {
        val root = createTempDir("ying-task-create")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "task-1",
                    "create_task",
                    JSONObject().put("title", "取快递"),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "create_task")
                        .put("effect", "EXTERNAL_ACTION")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
            )

            val applied = mutations.applyTask(
                runId = "run-task",
                callId = "task-1",
                title = "取快递",
                dueAt = "",
            )
            assertTrue(applied.getBoolean("ok"))
            assertEquals(1, tasks.tasks(emptyTimeline()).length())

            val mutation = runStore.listEvents("run-task")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            assertEquals("task_created", mutation.getString("undoKind"))
            mutations.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(0, tasks.tasks(emptyTimeline()).length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun taskCompletionCanBeUndone() {
        val root = createTempDir("ying-task-complete")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val task = tasks.addStandaloneTask("取快递", "", "run-old")
            val taskKey = task.getString("key")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "complete-1",
                    "complete_task",
                    JSONObject().put("taskKey", taskKey),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "complete_task")
                        .put("effect", "NOTE_MUTATION")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
            )

            mutations.applyTaskCompletion(
                runId = "run-complete",
                callId = "complete-1",
                taskKey = taskKey,
                done = true,
            )
            assertTrue(
                tasks.tasks(emptyTimeline())
                    .getJSONObject(0)
                    .getBoolean("done"),
            )
            val mutation = runStore.listEvents("run-complete")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            mutations.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(
                false,
                tasks.tasks(emptyTimeline())
                    .getJSONObject(0)
                    .getBoolean("done"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun taskDeletionCanBeUndone() {
        val root = createTempDir("ying-task-delete")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val task = tasks.addStandaloneTask("取快递", "", "run-old")
            val taskKey = task.getString("key")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "delete-1",
                    "delete_task",
                    JSONObject().put("taskKey", taskKey),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "delete_task")
                        .put("effect", "DANGEROUS")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
            )

            mutations.applyTaskDeletion(
                runId = "run-delete-task",
                callId = "delete-1",
                taskKey = taskKey,
            )
            assertEquals(0, tasks.tasks(emptyTimeline()).length())
            val mutation = runStore.listEvents("run-delete-task")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            mutations.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(1, tasks.tasks(emptyTimeline()).length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun calendarEventDeletionCanBeUndone() {
        val root = createTempDir("ying-calendar-delete")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val event = calendar.add("2026-12-05", "晚上请客")
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "calendar-delete-1",
                    "delete_calendar_event",
                    JSONObject().put("eventId", event.id),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "delete_calendar_event")
                        .put("effect", "DANGEROUS")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
            )

            mutations.applyCalendarDeletion(
                runId = "run-calendar-delete",
                callId = "calendar-delete-1",
                eventId = event.id,
            )
            assertEquals(0, calendar.list().size)
            val mutation = runStore.listEvents("run-calendar-delete")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            mutations.undoMutation(mutation.getJSONObject("undoData"))
            assertEquals(1, calendar.list().size)
            assertEquals(event.id, calendar.list().single().id)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun undoingATaskCreationCancelsItsScheduledReminder() {
        val root = createTempDir("ying-task-reminder-undo")
        try {
            val calendar = JournalCalendarEventStore(
                root.resolve("calendar.json"),
            )
            val tasks = JournalManualTaskStore(
                root.resolve("tasks.json"),
            )
            val scheduled = mutableListOf<String>()
            val cancelled = mutableListOf<String>()
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "task-reminder-1",
                    "create_task",
                    JSONObject()
                        .put("title", "取快递")
                        .put("dueAt", "2026-12-06T18:00:00+08:00"),
                ),
            )
            val pending = YingMutationContract.decorate(
                validated,
                JSONObject().put("staged", true),
            )
            val runStore = FakeMutationRunStore(
                JSONArray().put(
                    JSONObject()
                        .put("id", 1L)
                        .put("tool", "create_task")
                        .put("effect", "EXTERNAL_ACTION")
                        .put("arguments", validated.call.arguments)
                        .put("result", pending),
                ),
            )
            val mutations = YingTaskCalendarMutations(
                runStore,
                calendar,
                tasks,
                onScheduleReminder = { title, dueAt ->
                    scheduled += "$title|$dueAt"
                },
                onCancelReminder = { title, dueAt ->
                    cancelled += "$title|$dueAt"
                },
            )

            mutations.applyTask(
                runId = "run-task-reminder",
                callId = "task-reminder-1",
                title = "取快递",
                dueAt = "2026-12-06T18:00:00+08:00",
            )
            val mutation = runStore.listEvents("run-task-reminder")
                .getJSONObject(0)
                .getJSONObject("result")
                .getJSONObject("mutation")
            mutations.undoMutation(mutation.getJSONObject("undoData"))

            assertEquals(
                listOf("取快递|2026-12-06T18:00:00+08:00"),
                scheduled,
            )
            assertEquals(scheduled, cancelled)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun emptyTimeline(): JSONObject =
        JSONObject().put("items", JSONArray())

    private fun createTempDir(prefix: String): File =
        kotlin.io.path.createTempDirectory(prefix).toFile()

    private class FakeMutationRunStore(
        private var events: JSONArray,
    ) : YingRunStore {
        override fun createSession(title: String, entryId: String): String =
            "session-1"

        override fun startRun(
            sessionId: String,
            request: String,
            contextJson: String,
        ): String = "run-calendar"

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

        override fun listEvents(runId: String): JSONArray =
            JSONArray(events.toString())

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
            replaceEvent(eventId, resultJson)
        }

        override fun markToolEventUndone(
            eventId: Long,
            resultJson: String,
        ) {
            replaceEvent(eventId, resultJson)
        }

        private fun replaceEvent(eventId: Long, resultJson: String) {
            val next = JSONArray()
            for (index in 0 until events.length()) {
                val event = events.getJSONObject(index)
                if (event.optLong("id") == eventId) {
                    event.put("result", JSONObject(resultJson))
                }
                next.put(event)
            }
            events = next
        }
    }
}
