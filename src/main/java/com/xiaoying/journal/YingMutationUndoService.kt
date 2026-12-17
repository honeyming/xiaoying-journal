package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

class YingMutationUndoService(
    private val runStore: YingRunStore,
    private val workspaceTools: YingWorkspaceTools,
    private val extensionTools: YingExtensionTools? = null,
    private val taskCalendarMutations: YingTaskCalendarMutations? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Synchronized
    fun applyDangerous(runId: String, callId: String): JSONObject {
        require(runId.isNotBlank()) { "Ying run id is required." }
        require(callId.isNotBlank()) { "Ying call id is required." }
        val candidate = pendingDangerousCandidates(runId)
            .firstOrNull {
                it.mutation.optString("callId") == callId
            }
            ?: return failure("This Ying change is no longer available.")
        if (
            candidate.mutation.optString("effect") !=
            YingToolEffect.DANGEROUS.name
        ) {
            return failure("This Ying change does not require danger confirmation.")
        }
        if (
            YingMutationContract.isConfirmationExpired(
                candidate.mutation,
                clock(),
            )
        ) {
            val expired = JSONObject(candidate.result.toString())
            val mutation = expired.getJSONObject("mutation")
                .put("status", "expired")
                .put("rejectedAt", clock())
            expired.put("mutation", mutation)
            runStore.markToolEventRejected(
                candidate.eventId,
                expired.toString(),
            )
            return failure(
                "This Ying confirmation expired. Ask Ying to prepare it again.",
            )
        }
        return runCatching {
            val tool = candidate.mutation.optString("tool")
            val arguments = candidate.result.optJSONObject("arguments")
                ?: JSONObject()
            val validated = YingToolRegistry.validate(
                YingToolCall(callId, tool, arguments),
            )
            val executed = when {
                tool.startsWith("workspace_") ->
                    workspaceTools.executeUndoable(validated)
                tool.startsWith("knowledge_") ||
                    tool.startsWith("experience_") ||
                    tool.startsWith("memory_") ||
                    tool.startsWith("skill_") ||
                    tool.startsWith("mcp_") ->
                    requireExtensionTools().executeUndoable(
                        validated,
                        runId,
                    )
                else -> throw IllegalStateException(
                    "This Ying action has a dedicated confirmation path.",
                )
            }
            val updated = YingMutationContract.decorate(
                validated,
                executed,
            )
            val mutation = updated.getJSONObject("mutation")
                .put("applied", true)
                .put("undone", false)
            updated.put("mutation", mutation)
            runStore.markToolEventApplied(
                candidate.eventId,
                updated.toString(),
            )
            persistChangeSet(runId)
            JSONObject()
                .put("ok", true)
                .put("result", updated)
        }.getOrElse {
            failure(
                it.message ?: "Could not apply this Ying change.",
            )
        }
    }

    @Synchronized
    fun skipOne(runId: String, callId: String): JSONObject {
        require(runId.isNotBlank()) { "Ying run id is required." }
        require(callId.isNotBlank()) { "Ying call id is required." }
        val candidate = pendingDecisionCandidates(runId)
            .firstOrNull {
                it.mutation.optString("callId") == callId
            }
            ?: return JSONObject()
                .put("ok", false)
                .put("skipped", 0)
                .put(
                    "error",
                    "This Ying change is no longer pending.",
                )
        markSkipped(runId, candidate)
        return JSONObject()
            .put("ok", true)
            .put("skipped", 1)
            .put("callId", callId)
    }

    @Synchronized
    fun skipRun(runId: String): JSONObject {
        require(runId.isNotBlank()) { "Ying run id is required." }
        val candidates = pendingDecisionCandidates(runId)
        var skipped = 0
        for (candidate in candidates) {
            markSkipped(runId, candidate)
            skipped += 1
        }
        return JSONObject()
            .put("ok", true)
            .put("skipped", skipped)
    }

    @Synchronized
    fun undoOne(runId: String, callId: String): JSONObject {
        require(runId.isNotBlank()) { "Ying run id is required." }
        require(callId.isNotBlank()) { "Ying call id is required." }
        val candidate = pendingCandidates(runId)
            .firstOrNull {
                it.mutation.optString("callId") == callId
            }
            ?: return failure("This Ying change is no longer undoable.")
        return runCatching {
            preflight(candidate)
            apply(runId, candidate)
            JSONObject()
                .put("ok", true)
                .put("undone", 1)
                .put("callId", callId)
        }.getOrElse {
            failure(it.message ?: "Could not undo this Ying change.")
        }
    }

    @Synchronized
    fun undoRun(runId: String): JSONObject {
        require(runId.isNotBlank()) { "Ying run id is required." }
        val pending = pendingCandidates(runId)
        if (pending.isEmpty()) {
            return JSONObject()
                .put("ok", true)
                .put("undone", 0)
                .put("alreadyUndone", true)
        }
        val ordered = pending.asReversed()
        val preflight = ordered.firstNotNullOfOrNull { candidate ->
            runCatching { preflight(candidate) }
                .exceptionOrNull()
                ?.let { candidate to it }
        }
        if (preflight != null) {
            return failure(
                preflight.second.message
                    ?: "A Ying change was edited and cannot be undone.",
            ).put(
                "blockedCallId",
                preflight.first.mutation.optString("callId"),
            )
        }
        var undone = 0
        for (candidate in ordered) {
            val result = runCatching { apply(runId, candidate) }
                .getOrElse {
                    return JSONObject()
                        .put("ok", false)
                        .put("undone", undone)
                        .put(
                            "error",
                            it.message ?: "Could not undo the Ying run.",
                        )
                }
            if (!result.optBoolean("ok")) {
                return JSONObject()
                    .put("ok", false)
                    .put("undone", undone)
                    .put(
                        "error",
                        result.optString(
                            "error",
                            "Could not undo the Ying run.",
                        ),
                    )
            }
            undone += 1
        }
        return JSONObject()
            .put("ok", true)
            .put("undone", undone)
    }

    private fun pendingCandidates(runId: String): List<Candidate> {
        val events = runStore.listEvents(runId)
        return buildList {
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                val result = event.optJSONObject("result") ?: continue
                val mutation = result.optJSONObject("mutation")
                    ?: continue
                if (!mutation.optBoolean("applied")) continue
                if (!mutation.optBoolean("reversible")) continue
                if (mutation.optBoolean("undone")) continue
                add(
                    Candidate(
                        eventId = event.optLong("id"),
                        result = result,
                        mutation = mutation,
                    ),
                )
            }
        }
    }

    private fun pendingDangerousCandidates(runId: String): List<Candidate> {
        val events = runStore.listEvents(runId)
        return buildList {
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                val result = event.optJSONObject("result") ?: continue
                val mutation = result.optJSONObject("mutation")
                    ?: continue
                if (
                    mutation.optString("effect") !=
                    YingToolEffect.DANGEROUS.name
                ) {
                    continue
                }
                if (!mutation.optBoolean("requiresConfirmation")) continue
                if (mutation.optBoolean("applied")) continue
                if (mutation.optBoolean("undone")) continue
                if (
                    mutation.optString("status") in
                    setOf("skipped", "expired", "failed")
                ) {
                    continue
                }
                add(
                    Candidate(
                        eventId = event.optLong("id"),
                        result = result,
                        mutation = mutation,
                    ),
                )
            }
        }
    }

    private fun pendingDecisionCandidates(runId: String): List<Candidate> {
        val events = runStore.listEvents(runId)
        return buildList {
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                val result = event.optJSONObject("result") ?: continue
                val mutation = result.optJSONObject("mutation")
                    ?: continue
                if (!mutation.optBoolean("requiresConfirmation")) continue
                if (mutation.optBoolean("applied")) continue
                if (mutation.optBoolean("undone")) continue
                if (
                    mutation.optString("status") in
                    setOf("skipped", "expired", "failed")
                ) {
                    continue
                }
                add(
                    Candidate(
                        eventId = event.optLong("id"),
                        result = result,
                        mutation = mutation,
                    ),
                )
            }
        }
    }

    private fun markSkipped(
        runId: String,
        candidate: Candidate,
    ) {
        val updated = JSONObject(candidate.result.toString())
        val mutation = updated.getJSONObject("mutation")
            .put("status", "skipped")
            .put("skippedAt", clock())
        updated.put("mutation", mutation)
        runStore.markToolEventRejected(
            candidate.eventId,
            updated.toString(),
        )
        persistChangeSet(runId)
    }

    private fun persistChangeSet(runId: String) {
        val staged = JSONArray()
        val events = runStore.listEvents(runId)
        for (index in 0 until events.length()) {
            val result = events.optJSONObject(index)
                ?.optJSONObject("result")
            if (result != null) staged.put(result)
        }
        runStore.updateRunChangeSet(
            runId,
            YingMutationContract.changeSet(staged, runId),
        )
    }

    private fun preflight(candidate: Candidate) {
        when (candidate.mutation.optString("undoKind")) {
            "workspace_text",
            "workspace_created_path",
            "workspace_move",
            "workspace_deleted_file",
            "workspace_files",
            -> workspaceTools.preflightUndo(
                candidate.mutation.getJSONObject("undoData"),
            )
            "personal_context",
            "experience_rules",
            "memory",
            "extension_state",
            -> requireExtensionTools()
                .preflightUndo(
                    candidate.mutation.getJSONObject("undoData"),
                )
            "calendar_event",
            "calendar_deleted",
            -> requireTaskCalendarMutations()
                .preflightUndo(
                    candidate.mutation.getJSONObject("undoData"),
                )
            "task_created",
            "task_state",
            "task_deleted",
            -> requireTaskCalendarMutations()
                .preflightUndo(
                    candidate.mutation.getJSONObject("undoData"),
                )
            else -> throw IllegalStateException(
                "This Ying change cannot be undone automatically.",
            )
        }
    }

    private fun apply(
        runId: String,
        candidate: Candidate,
    ): JSONObject {
        val result = when (candidate.mutation.optString("undoKind")) {
            "workspace_text",
            "workspace_created_path",
            "workspace_move",
            "workspace_deleted_file",
            "workspace_files",
            -> workspaceTools.undoMutation(
                candidate.mutation.getJSONObject("undoData"),
            )
            "personal_context",
            "experience_rules",
            "memory",
            "extension_state",
            -> requireExtensionTools()
                .undoMutation(
                    candidate.mutation.getJSONObject("undoData"),
                )
            "calendar_event",
            "calendar_deleted",
            -> requireTaskCalendarMutations()
                .undoMutation(
                    candidate.mutation.getJSONObject("undoData"),
                )
            "task_created",
            "task_state",
            "task_deleted",
            -> requireTaskCalendarMutations()
                .undoMutation(
                    candidate.mutation.getJSONObject("undoData"),
                )
            else -> throw IllegalStateException(
                "This Ying change cannot be undone automatically.",
            )
        }
        val updated = JSONObject(candidate.result.toString())
        val mutation = updated.getJSONObject("mutation")
            .put("undone", true)
            .put("undoneAt", System.currentTimeMillis())
            .put("undoResult", result)
        updated.put("mutation", mutation)
        runStore.markToolEventUndone(
            candidate.eventId,
            updated.toString(),
        )
        persistChangeSet(runId)
        return result
    }

    private fun failure(message: String): JSONObject =
        JSONObject()
            .put("ok", false)
            .put("undone", 0)
            .put("error", message)

    private fun requireExtensionTools(): YingExtensionTools =
        extensionTools ?: throw IllegalStateException(
            "Ying extension Undo is unavailable.",
        )

    private fun requireTaskCalendarMutations(): YingTaskCalendarMutations =
        taskCalendarMutations ?: throw IllegalStateException(
            "Ying task/calendar Undo is unavailable.",
        )

    private data class Candidate(
        val eventId: Long,
        val result: JSONObject,
        val mutation: JSONObject,
    )
}
