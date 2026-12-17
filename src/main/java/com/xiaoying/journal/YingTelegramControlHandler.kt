package com.xiaoying.journal

import org.json.JSONObject

class YingTelegramControlHandler(
    private val runStore: YingRunStore,
    private val mutationUndoService: YingMutationUndoService,
    private val taskCalendarMutations: YingTaskCalendarMutations,
    private val onCalendarChanged: () -> Unit = {},
    private val onTaskChanged: () -> Unit = {},
) {
    @Synchronized
    fun handle(request: JSONObject): JSONObject {
        val action = request.optString("action").trim().lowercase()
        val runId = request.optString("runId").trim()
        val callId = request.optString("callId").trim()
        require(runId.isNotBlank() && callId.isNotBlank()) {
            "The Telegram control target is incomplete."
        }
        val pending = findMutation(runId, callId)
            ?: return failure(
                "This Telegram action is no longer available.",
            )
        val result = pending.second
        val mutation = result.getJSONObject("mutation")
        return when (action) {
            "reject" -> reject(pending.first, result)
            "undo" -> mutationUndoService.undoOne(runId, callId)
            "approve" -> approve(runId, callId, mutation, result)
            else -> failure("Unknown Telegram control action.")
        }
    }

    private fun approve(
        runId: String,
        callId: String,
        mutation: JSONObject,
        result: JSONObject,
    ): JSONObject {
        if (mutation.optBoolean("applied")) {
            return failure("This Telegram action was already applied.")
        }
        val tool = mutation.optString("tool")
        val effect = mutation.optString("effect")
        val args = result.optJSONObject("arguments") ?: JSONObject()
        return runCatching {
            when (tool) {
                "create_calendar_event" ->
                    taskCalendarMutations.applyCalendarEvent(
                        runId,
                        callId,
                        args.optString("date"),
                        args.optString("text"),
                    ).also { onCalendarChanged() }
                "delete_calendar_event" ->
                    taskCalendarMutations.applyCalendarDeletion(
                        runId,
                        callId,
                        args.optString("eventId"),
                    ).also { onCalendarChanged() }
                "create_task" ->
                    taskCalendarMutations.applyTask(
                        runId,
                        callId,
                        args.optString("title"),
                        args.optString("dueAt"),
                    ).also { onTaskChanged() }
                "complete_task" ->
                    taskCalendarMutations.applyTaskCompletion(
                        runId,
                        callId,
                        args.optString("taskKey"),
                        done = args.optBoolean("done", true),
                    ).also { onTaskChanged() }
                "delete_task" ->
                    taskCalendarMutations.applyTaskDeletion(
                        runId,
                        callId,
                        args.optString("taskKey"),
                    ).also { onTaskChanged() }
                else -> if (effect == "DANGEROUS") {
                    mutationUndoService.applyDangerous(runId, callId)
                } else {
                    failure(
                        "Open 小樱随记 to review this type of change.",
                    )
                }
            }
        }.getOrElse {
            failure(
                it.message ?: "Could not apply this Telegram action.",
            )
        }
    }

    private fun reject(
        eventId: Long,
        source: JSONObject,
    ): JSONObject {
        val result = JSONObject(source.toString())
        val mutation = result.getJSONObject("mutation")
            .put("rejected", true)
            .put("rejectedAt", System.currentTimeMillis())
            .put("applied", false)
        result.put("mutation", mutation)
        runStore.markToolEventRejected(eventId, result.toString())
        return JSONObject()
            .put("ok", true)
            .put("rejected", true)
            .put("callId", mutation.optString("callId"))
    }

    private fun findMutation(
        runId: String,
        callId: String,
    ): Pair<Long, JSONObject>? {
        val events = runStore.listEvents(runId)
        for (index in events.length() - 1 downTo 0) {
            val event = events.optJSONObject(index) ?: continue
            val result = event.optJSONObject("result") ?: continue
            val mutation = result.optJSONObject("mutation") ?: continue
            if (mutation.optString("callId") == callId) {
                return event.optLong("id") to result
            }
        }
        return null
    }

    private fun failure(message: String): JSONObject =
        JSONObject()
            .put("ok", false)
            .put("error", message)
}
