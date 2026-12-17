package com.xiaoying.journal

import org.json.JSONObject

class YingTaskCalendarMutations(
    private val runStore: YingRunStore,
    private val calendarStore: JournalCalendarEventStore,
    private val taskStore: JournalManualTaskStore,
    private val onScheduleReminder: (String, String) -> Unit = { _, _ -> },
    private val onCancelReminder: (String, String) -> Unit = { _, _ -> },
) {
    fun applyCalendarEvent(
        runId: String,
        callId: String,
        date: String,
        text: String,
    ): JSONObject {
        val pending = pendingEvent(
            runId,
            callId,
            "create_calendar_event",
        )
        val event = calendarStore.add(date, text)
        val result = appliedResult(
            pending.result,
            undoKind = "calendar_event",
            undoData = JSONObject()
                .put("kind", "calendar_event")
                .put("eventId", event.id),
        )
        runStore.markToolEventApplied(pending.eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("event", event.toJson())
            .put("mutation", result.getJSONObject("mutation"))
    }

    fun applyCalendarDeletion(
        runId: String,
        callId: String,
        eventId: String,
    ): JSONObject {
        val pending = pendingEvent(
            runId,
            callId,
            "delete_calendar_event",
        )
        val event = calendarStore.list()
            .firstOrNull { it.id == eventId }
            ?: throw IllegalArgumentException(
                "The calendar event is unavailable.",
            )
        check(calendarStore.remove(eventId)) {
            "The calendar event could not be deleted."
        }
        val result = appliedResult(
            pending.result,
            undoKind = "calendar_deleted",
            undoData = JSONObject()
                .put("kind", "calendar_deleted")
                .put("event", event.toJson()),
        )
        runStore.markToolEventApplied(pending.eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("eventId", eventId)
            .put("mutation", result.getJSONObject("mutation"))
    }

    fun applyTask(
        runId: String,
        callId: String,
        title: String,
        dueAt: String,
    ): JSONObject {
        val pending = pendingEvent(runId, callId, "create_task")
        val task = taskStore.addStandaloneTask(title, dueAt, runId)
        val taskKey = task.getString("key")
        if (dueAt.isNotBlank()) {
            onScheduleReminder(title, dueAt)
        }
        val result = appliedResult(
            pending.result,
            undoKind = "task_created",
            undoData = JSONObject()
                .put("kind", "task_created")
                .put("taskKey", taskKey)
                .put("title", title)
                .put("dueAt", dueAt),
        )
        runStore.markToolEventApplied(pending.eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("task", task)
            .put("mutation", result.getJSONObject("mutation"))
    }

    fun applyTaskCompletion(
        runId: String,
        callId: String,
        taskKey: String,
        done: Boolean,
    ): JSONObject {
        val pending = pendingEvent(runId, callId, "complete_task")
        val before = taskStore.taskState(taskKey)
            ?: throw IllegalArgumentException("The task is unavailable.")
        taskStore.setDoneByKey(taskKey, done)
        val after = taskStore.taskState(taskKey)
            ?: throw IllegalStateException("The task could not be updated.")
        val result = appliedResult(
            pending.result,
            undoKind = "task_state",
            undoData = JSONObject()
                .put("kind", "task_state")
                .put("taskKey", taskKey)
                .put("before", before)
                .put(
                    "afterDigest",
                    YingMutationContract.digest(after.toString()),
                ),
        )
        runStore.markToolEventApplied(pending.eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("taskKey", taskKey)
            .put("mutation", result.getJSONObject("mutation"))
    }

    fun applyTaskDeletion(
        runId: String,
        callId: String,
        taskKey: String,
    ): JSONObject {
        val pending = pendingEvent(runId, callId, "delete_task")
        val before = taskStore.taskState(taskKey)
            ?: throw IllegalArgumentException("The task is unavailable.")
        taskStore.removeByKey(taskKey)
        val result = appliedResult(
            pending.result,
            undoKind = "task_deleted",
            undoData = JSONObject()
                .put("kind", "task_deleted")
                .put("taskKey", taskKey)
                .put("before", before),
        )
        runStore.markToolEventApplied(pending.eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("taskKey", taskKey)
            .put("mutation", result.getJSONObject("mutation"))
    }

    fun preflightUndo(undoData: JSONObject) {
        when (undoData.optString("kind")) {
            "calendar_event" -> check(
                calendarStore.list().any {
                    it.id == undoData.optString("eventId")
                },
            ) {
                "The calendar event is no longer present."
            }
            "calendar_deleted" -> {
                val event = undoData.getJSONObject("event")
                check(
                    calendarStore.list().none {
                        it.id == event.optString("id")
                    },
                ) {
                    "The deleted calendar event was recreated."
                }
            }
            "task_created" -> check(
                taskStore.taskState(
                    undoData.optString("taskKey"),
                ) != null,
            ) {
                "The task is no longer present."
            }
            "task_state" -> {
                val current = taskStore.taskState(
                    undoData.optString("taskKey"),
                ) ?: throw IllegalStateException(
                    "The task is no longer present.",
                )
                check(
                    YingMutationContract.digest(current.toString()) ==
                        undoData.optString("afterDigest"),
                ) {
                    "The task changed before Undo."
                }
            }
            "task_deleted" -> check(
                taskStore.taskState(
                    undoData.optString("taskKey"),
                ) == null,
            ) {
                "The deleted task path now contains a newer task."
            }
            else -> throw IllegalArgumentException(
                "This task/calendar mutation cannot be undone.",
            )
        }
    }

    fun undoMutation(undoData: JSONObject): JSONObject {
        preflightUndo(undoData)
        return when (undoData.optString("kind")) {
            "calendar_event" -> {
                val eventId = undoData.optString("eventId")
                check(calendarStore.remove(eventId)) {
                    "The calendar event could not be removed."
                }
                JSONObject()
                    .put("ok", true)
                    .put("eventId", eventId)
                    .put("removed", true)
            }
            "calendar_deleted" -> {
                val event = undoData.getJSONObject("event")
                calendarStore.restore(
                    JournalCalendarEvent(
                        id = event.getString("id"),
                        date = event.getString("date"),
                        text = event.getString("text"),
                        createdAt = event.optString("createdAt"),
                    ),
                )
                JSONObject()
                    .put("ok", true)
                    .put("eventId", event.getString("id"))
                    .put("restored", true)
            }
            "task_created" -> {
                val taskKey = undoData.optString("taskKey")
                taskStore.removeByKey(taskKey)
                val dueAt = undoData.optString("dueAt")
                if (dueAt.isNotBlank()) {
                    onCancelReminder(
                        undoData.optString("title"),
                        dueAt,
                    )
                }
                JSONObject()
                    .put("ok", true)
                    .put("taskKey", taskKey)
                    .put("removed", true)
            }
            "task_state" -> {
                val taskKey = undoData.optString("taskKey")
                taskStore.restoreTask(
                    taskKey,
                    undoData.getJSONObject("before"),
                )
                JSONObject()
                    .put("ok", true)
                    .put("taskKey", taskKey)
                    .put("restored", true)
            }
            "task_deleted" -> {
                val taskKey = undoData.optString("taskKey")
                taskStore.restoreTask(
                    taskKey,
                    undoData.getJSONObject("before"),
                )
                JSONObject()
                    .put("ok", true)
                    .put("taskKey", taskKey)
                    .put("restored", true)
            }
            else -> throw IllegalArgumentException(
                "This task/calendar mutation cannot be undone.",
            )
        }
    }

    private fun pendingEvent(
        runId: String,
        callId: String,
        tool: String,
    ): PendingEvent {
        val events = runStore.listEvents(runId)
        for (index in 0 until events.length()) {
            val event = events.optJSONObject(index) ?: continue
            val result = event.optJSONObject("result") ?: continue
            val mutation = result.optJSONObject("mutation") ?: continue
            if (
                mutation.optString("callId") == callId &&
                mutation.optString("tool") == tool &&
                !mutation.optBoolean("applied")
            ) {
                return PendingEvent(event.optLong("id"), result)
            }
        }
        throw IllegalArgumentException(
            "The pending Ying action is unavailable.",
        )
    }

    private fun appliedResult(
        source: JSONObject,
        undoKind: String,
        undoData: JSONObject,
    ): JSONObject {
        val result = JSONObject(source.toString())
        val mutation = result.getJSONObject("mutation")
            .put("applied", true)
            .put("reversible", true)
            .put("undoKind", undoKind)
            .put("undoData", undoData)
            .put("undone", false)
        return result.put("mutation", mutation)
    }

    private data class PendingEvent(
        val eventId: Long,
        val result: JSONObject,
    )
}
