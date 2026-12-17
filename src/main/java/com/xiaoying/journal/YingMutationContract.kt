package com.xiaoying.journal

import java.security.MessageDigest
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object YingMutationContract {
    private data class Policy(
        val undoKind: String,
        val reversible: Boolean,
        val requiresConfirmation: Boolean,
    )

    private val policies = mapOf(
        "workspace_write_text" to Policy(
            undoKind = "workspace_text",
            reversible = true,
            requiresConfirmation = false,
        ),
        "stage_editor_plan" to Policy(
            undoKind = "editor_staged",
            reversible = true,
            requiresConfirmation = true,
        ),
        "stage_new_note" to Policy(
            undoKind = "draft_staged",
            reversible = true,
            requiresConfirmation = true,
        ),
        "create_calendar_event" to Policy(
            undoKind = "staged",
            reversible = true,
            requiresConfirmation = true,
        ),
        "create_reminder" to Policy(
            undoKind = "none",
            reversible = false,
            requiresConfirmation = true,
        ),
        "create_task" to Policy(
            undoKind = "staged",
            reversible = true,
            requiresConfirmation = true,
        ),
        "complete_task" to Policy(
            undoKind = "staged",
            reversible = true,
            requiresConfirmation = true,
        ),
    )

    fun decorate(
        validated: YingValidatedToolCall,
        rawResult: JSONObject,
        now: Long = System.currentTimeMillis(),
    ): JSONObject {
        if (validated.effect == YingToolEffect.READ) {
            return JSONObject(rawResult.toString())
        }
        if (rawResult.optJSONObject("mutation") != null) {
            return JSONObject(rawResult.toString())
        }
        val result = JSONObject(rawResult.toString())
        val policy = policies[validated.call.tool] ?: Policy(
            undoKind = "none",
            reversible = false,
            requiresConfirmation =
                validated.effect in setOf(
                    YingToolEffect.EXTERNAL_ACTION,
                    YingToolEffect.DANGEROUS,
                ),
        )
        val argumentsDigest = digest(validated.call.arguments.toString())
        val beforeDigest = result.optString(
            "_mutationBeforeDigest",
            "arguments:$argumentsDigest",
        )
        val afterDigest = result.optString(
            "_mutationAfterDigest",
            "result:${digest(result.toString())}",
        )
        val applied = !result.optBoolean("staged", false)
        val status = when {
            applied -> "applied"
            policy.requiresConfirmation -> "pending_confirmation"
            else -> "pending"
        }
        val mutation = JSONObject()
            .put("version", 1)
            .put("callId", validated.call.id)
            .put("tool", validated.call.tool)
            .put("effect", validated.effect.name)
            .put(
                "idempotencyKey",
                digest(
                    validated.call.id + "\n" +
                        validated.call.tool + "\n" +
                        validated.call.arguments,
                ),
            )
            .put("createdAt", now)
            .put(
                "writableScope",
                writableScope(validated.call.tool),
            )
            .put("targets", targets(validated.call.arguments, result))
            .put(
                "preview",
                result.optString(
                    "_mutationPreview",
                    defaultPreview(validated.call.tool, result),
                ),
            )
            .put("beforeDigest", beforeDigest)
            .put("afterDigest", afterDigest)
            .put(
                "undoKind",
                result.optString("_mutationUndoKind", policy.undoKind),
            )
            .put(
                "undoData",
                result.optJSONObject("_mutationUndoData")
                    ?: JSONObject.NULL,
            )
            .put(
                "reversible",
                if (result.has("_mutationReversible")) {
                    result.optBoolean("_mutationReversible")
                } else {
                    policy.reversible
                },
            )
            .put(
                "requiresConfirmation",
                policy.requiresConfirmation,
            )
            .put("status", status)
            .apply {
                if (policy.requiresConfirmation && !applied) {
                    put(
                        "confirmationExpiresAt",
                        now + CONFIRMATION_TTL_MS,
                    )
                }
            }
            .put("applied", applied)
            .put("undone", false)

        result.keys().asSequence().toList()
            .filter { it.startsWith("_mutation") }
            .forEach(result::remove)
        return result.put("mutation", mutation)
    }

    fun changeSet(
        staged: JSONArray,
        runId: String = "",
    ): JSONObject {
        val items = JSONArray()
        var pending = 0
        var applied = 0
        var undone = 0
        var skipped = 0
        var failed = 0
        var needsConfirmation = 0
        for (index in 0 until staged.length()) {
            val result = staged.optJSONObject(index) ?: continue
            val mutation = result.optJSONObject("mutation") ?: continue
            val storedStatus = mutation.optString("status")
            val status = when {
                mutation.optBoolean("undone") -> "undone"
                storedStatus in setOf("skipped", "expired", "failed") ->
                    storedStatus
                mutation.optBoolean("applied") -> "applied"
                mutation.optBoolean("requiresConfirmation") ->
                    "pending_confirmation"
                else -> "pending"
            }
            when (status) {
                "pending_confirmation" -> needsConfirmation += 1
                "pending" -> pending += 1
                "applied" -> applied += 1
                "undone" -> undone += 1
                "skipped" -> skipped += 1
                "failed", "expired" -> failed += 1
            }
            items.put(
                JSONObject()
                    .put("callId", mutation.optString("callId"))
                    .put("tool", mutation.optString("tool"))
                    .put("effect", mutation.optString("effect"))
                    .put("targets", mutation.optJSONArray("targets") ?: JSONArray())
                    .put(
                        "idempotencyKey",
                        mutation.optString("idempotencyKey"),
                    )
                    .put("status", status),
            )
        }
        val overall = when {
            items.length() == 0 -> "empty"
            failed > 0 -> "needs_attention"
            needsConfirmation > 0 -> "needs_confirmation"
            pending > 0 -> "ready"
            applied == items.length() -> "applied"
            undone == items.length() -> "undone"
            skipped == items.length() -> "skipped"
            else -> "partial"
        }
        return JSONObject()
            .put("version", 1)
            .put("runId", runId)
            .put("status", overall)
            .put("items", items)
            .put("pendingCount", pending)
            .put("pendingConfirmationCount", needsConfirmation)
            .put("appliedCount", applied)
            .put("undoneCount", undone)
            .put("skippedCount", skipped)
            .put("needsAttentionCount", failed)
    }

    fun isConfirmationExpired(
        mutation: JSONObject,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!mutation.optBoolean("requiresConfirmation")) return false
        if (mutation.optBoolean("applied")) return false
        val expiresAt = mutation.optLong("confirmationExpiresAt", 0L)
        return expiresAt > 0L && now >= expiresAt
    }

    fun digest(value: String): String =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                MessageDigest.getInstance("SHA-256")
                    .digest(value.toByteArray(Charsets.UTF_8)),
            )

    private fun targets(
        arguments: JSONObject,
        result: JSONObject,
    ): JSONArray {
        val values = linkedSetOf<String>()
        TARGET_KEYS.forEach { key ->
            val value = arguments.optString(key).ifBlank {
                result.optString(key)
            }
            if (value.isNotBlank()) values += "$key:$value"
        }
        if (values.isEmpty()) {
            val path = result.optString("path")
            if (path.isNotBlank()) values += "path:$path"
        }
        if (values.isEmpty()) values += "tool:${result.optString("tool")}"
        return JSONArray(values)
    }

    private fun defaultPreview(
        tool: String,
        result: JSONObject,
    ): String {
        val label = tool.replace('_', ' ')
        val path = result.optString("path")
        return if (path.isNotBlank()) {
            "Update $path with $label."
        } else {
            "Review $label before applying it."
        }
    }

    private fun writableScope(tool: String): String = when {
        tool.startsWith("workspace_") -> "workspace"
        tool in setOf(
            "create_calendar_event",
            "delete_calendar_event",
        ) -> "calendar"
        tool in setOf(
            "create_task",
            "create_reminder",
            "complete_task",
            "delete_task",
        ) -> "tasks"
        tool in setOf(
            "stage_editor_plan",
            "stage_new_note",
            "stage_delete_note",
        ) -> "journal"
        tool.startsWith("skill_") ||
            tool.startsWith("knowledge_") ||
            tool.startsWith("profile_") ||
            tool.startsWith("identity_") ||
            tool.startsWith("experience_") ||
            tool.startsWith("memory_") ||
            tool.startsWith("mcp_") -> "extensions"
        else -> "artifacts"
    }

    private val TARGET_KEYS = listOf(
        "entryId",
        "eventId",
        "taskKey",
        "path",
        "serverId",
        "collectionId",
        "sourceId",
        "attachmentId",
        "id",
        "date",
    )

    private const val CONFIRMATION_TTL_MS = 5 * 60 * 1000L
}
