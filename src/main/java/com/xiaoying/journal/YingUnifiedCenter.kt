package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object YingUnifiedCenter {
    fun snapshot(
        sessions: JSONArray,
        tasks: JSONArray,
        workers: JSONArray = JSONArray(),
        agentMetrics: JSONObject = JSONObject(),
        workflows: JSONArray = JSONArray(),
    ): JSONObject {
        val items = mutableListOf<JSONObject>()
        var telegramSessions = 0
        var postSessions = 0
        var appSessions = 0
        for (
            index in 0 until minOf(
                sessions.length(),
                MAX_SESSIONS,
            )
        ) {
            val session = sessions.optJSONObject(index) ?: continue
            val item = sessionItem(session)
            when (item.optString("source")) {
                "telegram" -> telegramSessions += 1
                "post" -> postSessions += 1
                else -> appSessions += 1
            }
            items += item
        }
        var pendingTasks = 0
        var attentionTasks = 0
        var unclaimedTasks = 0
        var unreachableTasks = 0
        var progressStalledTasks = 0
        val workerStates = latestWorkerStates(workers)
        for (
            index in 0 until minOf(
                tasks.length(),
                MAX_TASKS,
            )
        ) {
            val task = tasks.optJSONObject(index) ?: continue
            val item = enrichTaskClaim(
                taskItem(task),
                workerStates[
                    task.optString("agent")
                        .trim()
                        .removePrefix("@")
                        .lowercase()
                ],
            )
            if (
                YingCollaborationProtocol.isActive(
                    task.optString("status"),
                )
            ) {
                pendingTasks += 1
            }
            if (
                item.optBoolean("needsMe")
            ) {
                attentionTasks += 1
            }
            if (item.optBoolean("claimOverdue")) {
                unclaimedTasks += 1
            }
            if (item.optString("claimState") == "agent_unreachable") {
                unreachableTasks += 1
            }
            if (item.optBoolean("progressOverdue")) {
                progressStalledTasks += 1
            }
            items += item
        }
        items.sortWith(
            compareByDescending<JSONObject> {
                it.optLong("updatedAt", 0L)
            }.thenByDescending {
                it.optString("type") == "task"
            },
        )
        val result = JSONArray()
        items.forEach(result::put)
        val workerItems = JSONArray()
        var workersOnline = 0
        var workersPolling = 0
        for (index in 0 until workers.length()) {
            val worker = workers.optJSONObject(index) ?: continue
            workerItems.put(JSONObject(worker.toString()))
            if (worker.optBoolean("online")) workersOnline += 1
            if (
                worker.optBoolean("online") &&
                worker.optBoolean("taskPolling")
            ) {
                workersPolling += 1
            }
        }
        return JSONObject()
            .put("items", result)
            .put(
                "counts",
                JSONObject()
                    .put("all", sessions.length() + tasks.length())
                    .put("chats", appSessions + postSessions)
                    .put("telegram", telegramSessions)
                    .put("posts", postSessions)
                    .put("app", appSessions)
                    .put("tasks", tasks.length())
                    .put("pendingTasks", pendingTasks)
                    .put("attentionTasks", attentionTasks)
                    .put("unclaimedTasks", unclaimedTasks)
                    .put(
                        "unreachableClaimTasks",
                        unreachableTasks,
                    )
                    .put(
                        "progressStalledTasks",
                        progressStalledTasks,
                    )
                    .put(
                        "workers",
                        maxOf(
                            workerItems.length(),
                            YingTelegramAgentCatalog.list().size,
                        ),
                    )
                    .put("workerInstances", workerItems.length())
                    .put("workersOnline", workersOnline)
                    .put("workersPolling", workersPolling)
                    .put("workflows", workflows.length()),
            )
            .put("agents", YingTelegramAgentCatalog.asJson())
            .put("workers", workerItems)
            .put(
                "agentMetrics",
                JSONObject(agentMetrics.toString()),
            )
            .put(
                "workflows",
                JSONArray(workflows.toString()),
            )
            .put("truncated", sessions.length() > MAX_SESSIONS)
            .put("updatedAt", System.currentTimeMillis())
    }

    fun sessionItem(session: JSONObject): JSONObject {
        val id = session.optString("id").trim()
        val entryId = session.optString("entryId").trim()
        val source = when {
            id.startsWith(TELEGRAM_PREFIX) -> "telegram"
            entryId.isNotBlank() -> "post"
            else -> "app"
        }
        return JSONObject()
            .put("type", "session")
            .put("id", id)
            .put("sessionId", id)
            .put("source", source)
            .put("sourceLabel", sourceLabel(source))
            .put(
                "sessionScope",
                when (source) {
                    "telegram" -> "telegram"
                    "post" -> "post:$entryId"
                    else -> "global"
                },
            )
            .put(
                "title",
                session.optString("title").trim()
                    .ifBlank { "Ying conversation" },
            )
            .put("entryId", entryId)
            .put("createdAt", session.optLong("createdAt", 0L))
            .put("updatedAt", session.optLong("updatedAt", 0L))
    }

    fun taskItem(task: JSONObject): JSONObject {
        val taskId = task.optString("taskId").trim()
        val agent = task.optString("agent").trim()
            .removePrefix("@")
        val body = task.optString("task").trim()
        val result = task.optString("result").trim()
        val status = task.optString("status").trim()
        val deliveryState = task.optString("deliveryState").trim()
            .ifBlank {
                if (task.optLong("messageId", 0L) > 0L) {
                    "delivered"
                } else {
                    "uncertain"
                }
            }
        return JSONObject()
            .put("type", "task")
            .put("id", taskId)
            .put("taskId", taskId)
            .put("source", "agent")
            .put(
                "sourceLabel",
                YingTelegramAgentCatalog.find(agent)?.label
                    ?: agent.ifBlank { "Agent" },
            )
            .put("agent", agent)
            .put(
                "title",
                body.take(MAX_TASK_TITLE_CHARS)
                    .ifBlank { "Delegated agent task" },
            )
            .put("status", status)
            .put(
                "ledgerStatus",
                YingCollaborationProtocol.ledgerStatus(status),
            )
            .put("needsMe", YingCollaborationProtocol.needsMe(status))
            .put("transport", task.optString("transport").trim())
            .put("deliveryState", deliveryState)
            .put(
                "deliveryLabel",
                YingCollaborationProtocol.deliveryLabel(deliveryState),
            )
            .put(
                "waitingSeconds",
                task.optLong("waitingSeconds", 0L),
            )
            .put(
                "claimOverdue",
                task.optBoolean("claimOverdue", false),
            )
            .put(
                "claimState",
                task.optString("claimState"),
            )
            .put(
                "progressAgeSeconds",
                task.optLong("progressAgeSeconds", 0L),
            )
            .put(
                "progressOverdue",
                task.optBoolean("progressOverdue", false),
            )
            .put(
                "progressCount",
                task.optLong("progressCount", 0L),
            )
            .put(
                "progressPercent",
                task.optInt("progressPercent", 0),
            )
            .put(
                "progressMessage",
                task.optString("progressMessage").trim(),
            )
            .put(
                "progressHistory",
                arrayCopy(task.optJSONArray("progressHistory")),
            )
            .put("capability", task.optString("capability").trim())
            .put(
                "routingReason",
                task.optString("routingReason").trim(),
            )
            .put(
                "routingScore",
                task.optDouble("routingScore", 0.0),
            )
            .put("attempt", task.optInt("attempt", 1))
            .put(
                "maxAttempts",
                task.optInt("maxAttempts", 1),
            )
            .put(
                "preferredAgent",
                task.optString("preferredAgent").trim()
                    .removePrefix("@"),
            )
            .put(
                "fallbackAgents",
                arrayCopy(task.optJSONArray("fallbackAgents")),
            )
            .put(
                "attemptHistory",
                arrayCopy(task.optJSONArray("attemptHistory")),
            )
            .put(
                "lastFailureStatus",
                task.optString("lastFailureStatus").trim(),
            )
            .put(
                "lastFailureReason",
                task.optString("lastFailureReason").trim(),
            )
            .put("priority", task.optInt("priority", 0))
            .put("deadlineAt", task.optLong("deadlineAt", 0L))
            .put("taskKey", task.optString("taskKey").trim())
            .put("batchId", task.optString("batchId").trim())
            .put("groupGoal", task.optString("groupGoal").trim())
            .put(
                "dependencies",
                arrayCopy(task.optJSONArray("dependencies")),
            )
            .put("claimedBy", task.optString("claimedBy").trim())
            .put(
                "claimedByName",
                task.optString("claimedByName").trim(),
            )
            .put("claimable", task.optBoolean("claimable", true))
            .put("permission", task.optString("permission").trim())
            .put("chatId", task.optString("chatId").trim())
            .put(
                "resultPreview",
                result.take(MAX_TASK_RESULT_PREVIEW_CHARS),
            )
            .put("resultLength", result.length)
            .put(
                "artifactPath",
                task.optString("artifactPath").trim(),
            )
            .put("createdAt", task.optLong("createdAt", 0L))
            .put("updatedAt", task.optLong("updatedAt", 0L))
    }

    private fun enrichTaskClaim(
        item: JSONObject,
        worker: JSONObject?,
    ): JSONObject {
        if (item.optString("status") != "waiting") return item
        val claimable = item.optBoolean("claimable", true)
        val online = worker?.optBoolean("online") == true
        val polling = worker?.optBoolean("taskPolling") == true
        val waitingLongEnough =
            item.optLong("waitingSeconds", 0L) >= CLAIM_WARNING_SECONDS
        val claimState = when {
            !claimable -> "dependency_waiting"
            !online -> "agent_unreachable"
            !polling -> "polling_stalled"
            item.optBoolean("claimOverdue") -> "claim_overdue"
            else -> "awaiting_claim"
        }
        item.put("claimState", claimState)
            .put("agentConnected", online)
            .put("agentPolling", polling)
        if (
            waitingLongEnough &&
            claimState in setOf(
                "agent_unreachable",
                "polling_stalled",
                "claim_overdue",
            )
        ) {
            item.put("needsMe", true)
        }
        return item
    }

    private fun latestWorkerStates(
        workers: JSONArray,
    ): Map<String, JSONObject> {
        val states = linkedMapOf<String, JSONObject>()
        for (index in 0 until workers.length()) {
            val worker = workers.optJSONObject(index) ?: continue
            val agent = worker.optString("agent")
                .trim()
                .removePrefix("@")
                .lowercase()
            if (agent.isBlank()) continue
            val previous = states[agent]
            if (
                previous == null ||
                worker.optLong("lastSeenAt") >
                previous.optLong("lastSeenAt")
            ) {
                states[agent] = worker
            }
        }
        return states
    }

    private fun sourceLabel(source: String): String = when (source) {
        "telegram" -> "Telegram"
        "post" -> "Post"
        else -> "Ying"
    }

    private fun arrayCopy(value: JSONArray?): JSONArray =
        if (value == null) JSONArray() else JSONArray(value.toString())

    private const val TELEGRAM_PREFIX = "telegram-"
    private const val MAX_SESSIONS = 80
    private const val MAX_TASKS = 60
    private const val MAX_TASK_TITLE_CHARS = 180
    private const val MAX_TASK_RESULT_PREVIEW_CHARS = 1_200
    private const val CLAIM_WARNING_SECONDS = 30L
}
