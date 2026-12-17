package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class YingTelegramControlStore(file: File) {
    private val file = file

    fun recordTerminal(payload: JSONObject): JSONArray {
        val runId = payload.optString("runId").trim()
        val sessionId = payload.optString("sessionId").trim()
        val result = payload.optJSONObject("result") ?: JSONObject()
        val staged = result.optJSONArray("staged") ?: JSONArray()
        if (runId.isBlank()) return JSONArray()
        val recorded = JSONArray()
        for (index in 0 until staged.length()) {
            val item = staged.optJSONObject(index) ?: continue
            val mutation = item.optJSONObject("mutation") ?: continue
            val callId = mutation.optString("callId").trim()
            if (callId.isBlank()) continue
            val tool = mutation.optString("tool").trim()
            val applied = mutation.optBoolean("applied", false)
            val kind = when {
                applied &&
                    mutation.optBoolean("reversible", false) &&
                    mutation.optString("undoKind") in UNDO_KINDS -> "undo"
                !applied &&
                    mutation.optBoolean("requiresConfirmation", false) &&
                    remoteApprovalSupported(mutation) -> "approve"
                else -> continue
            }
            val id = controlId(runId, callId)
            val action = JSONObject()
                .put("id", id)
                .put("runId", runId)
                .put("sessionId", sessionId)
                .put("callId", callId)
                .put("kind", kind)
                .put("tool", tool)
                .put("effect", mutation.optString("effect"))
                .put(
                    "preview",
                    mutation.optString("preview").trim()
                        .ifBlank { tool.replace('_', ' ') }
                        .take(220),
                )
                .put(
                    "actions",
                    when (kind) {
                        "approve" -> JSONArray()
                            .put("approve")
                            .put("reject")
                        else -> JSONArray().put("undo")
                    },
                )
                .put("status", "pending")
                .put("createdAt", System.currentTimeMillis())
                .put("updatedAt", System.currentTimeMillis())
            update { items ->
                removeByControlId(items, id)
                items.put(action)
            }
            recorded.put(action)
        }
        return recorded
    }

    fun resolve(reference: String): JSONObject? {
        val clean = reference.trim()
            .removePrefix("#")
            .uppercase()
        if (clean.isBlank()) return null
        val items = read()
        for (index in items.length() - 1 downTo 0) {
            val item = items.optJSONObject(index) ?: continue
            if (
                item.optString("id").equals(clean, ignoreCase = true) &&
                item.optString("status") == "pending"
            ) {
                return JSONObject(item.toString())
            }
        }
        return null
    }

    fun latest(kind: String): JSONObject? {
        val items = read()
        for (index in items.length() - 1 downTo 0) {
            val item = items.optJSONObject(index) ?: continue
            if (
                item.optString("kind") == kind &&
                item.optString("status") == "pending"
            ) {
                return JSONObject(item.toString())
            }
        }
        return null
    }

    fun markStatus(
        reference: String,
        status: String,
    ): JSONObject? {
        val clean = reference.trim().removePrefix("#").uppercase()
        var updated: JSONObject? = null
        update { items ->
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                if (item.optString("id").equals(clean, ignoreCase = true)) {
                    item.put("status", status)
                        .put("updatedAt", System.currentTimeMillis())
                    updated = JSONObject(item.toString())
                }
            }
        }
        return updated
    }

    fun list(limit: Int = 20): JSONArray =
        JSONArray().apply {
            val items = read()
            val start = (items.length() - limit.coerceIn(1, 100))
                .coerceAtLeast(0)
            for (index in items.length() - 1 downTo start) {
                items.optJSONObject(index)?.let { put(it) }
            }
        }

    private fun remoteApprovalSupported(mutation: JSONObject): Boolean {
        if (mutation.optString("effect") == "DANGEROUS") {
            return mutation.optString("tool") != "stage_delete_note"
        }
        return mutation.optString("tool") in APPROVAL_TOOLS
    }

    private fun update(block: (JSONArray) -> Unit) {
        synchronized(LOCK) {
            file.parentFile?.mkdirs()
            val items = read()
            block(items)
            val pruned = JSONArray()
            val cutoff = System.currentTimeMillis() - MAX_AGE_MS
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                if (item.optLong("createdAt") >= cutoff) {
                    pruned.put(item)
                }
            }
            val bounded = JSONArray()
            val start = (pruned.length() - MAX_ITEMS).coerceAtLeast(0)
            for (index in start until pruned.length()) {
                pruned.optJSONObject(index)?.let(bounded::put)
            }
            val temporary = File(file.parentFile, file.name + ".tmp")
            temporary.writeText(
                JSONObject()
                    .put("version", 1)
                    .put("items", bounded)
                    .put("updatedAt", System.currentTimeMillis())
                    .toString(),
            )
            if (!temporary.renameTo(file)) {
                file.writeText(temporary.readText())
                temporary.delete()
            }
        }
    }

    private fun read(): JSONArray = synchronized(LOCK) {
        if (!file.isFile) return JSONArray()
        runCatching {
            JSONObject(file.readText())
                .optJSONArray("items")
                ?: JSONArray()
        }.getOrDefault(JSONArray())
    }

    private fun removeByControlId(items: JSONArray, id: String) {
        for (index in items.length() - 1 downTo 0) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("id") == id) items.remove(index)
        }
    }

    private fun controlId(runId: String, callId: String): String =
        YingMutationContract.digest("$runId:$callId")
            .take(6)
            .uppercase()

    companion object {
        private val LOCK = Any()
        private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1_000L
        private const val MAX_ITEMS = 120
        private val APPROVAL_TOOLS = setOf(
            "create_calendar_event",
            "delete_calendar_event",
            "create_task",
            "complete_task",
            "delete_task",
        )
        private val UNDO_KINDS = setOf(
            "workspace_text",
            "workspace_created_path",
            "workspace_move",
            "workspace_deleted_file",
            "workspace_files",
            "personal_context",
            "experience_rules",
            "memory",
            "extension_state",
            "calendar_event",
            "calendar_deleted",
            "task_created",
            "task_state",
            "task_deleted",
        )
    }
}

object YingTelegramControlFormatter {
    fun format(
        actions: JSONArray,
        maximum: Int = 3,
    ): String {
        if (actions.length() == 0) return ""
        val lines = mutableListOf<String>()
        for (
            index in actions.length() - 1 downTo
            (actions.length() - maximum).coerceAtLeast(0)
        ) {
            val action = actions.optJSONObject(index) ?: continue
            val id = action.optString("id")
            val preview = action.optString("preview")
            when (action.optString("kind")) {
                "approve" -> {
                    lines += "/approve $id · $preview"
                    lines += "/reject $id"
                }
                "undo" -> lines += "/undo $id · $preview"
            }
        }
        return lines.joinToString("\n")
    }
}

data class YingTelegramControlCommand(
    val action: String,
    val reference: String,
)

object YingTelegramControlCommandParser {
    fun parse(text: String): YingTelegramControlCommand? {
        val tokens = text.trim().split(Regex("\\s+"))
        val command = tokens.firstOrNull()
            ?.substringBefore('@')
            ?.lowercase()
            ?: return null
        val action = when (command) {
            "/approve" -> "approve"
            "/reject" -> "reject"
            "/undo" -> "undo"
            else -> return null
        }
        return YingTelegramControlCommand(
            action = action,
            reference = tokens.getOrNull(1).orEmpty()
                .removePrefix("#")
                .uppercase(),
        )
    }
}
