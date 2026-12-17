package com.xiaoying.journal

import kotlin.math.min
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

data class YingAgentRoute(
    val profile: YingTelegramAgentProfile,
    val score: Double,
    val reason: String,
    val metrics: JSONObject,
)

object YingAgentQualityRouter {
    fun rank(
        capability: String,
        tasks: JSONArray,
        workers: JSONArray,
    ): List<YingAgentRoute> {
        val cleanCapability = capability.trim().lowercase()
        if (cleanCapability.isBlank()) return emptyList()
        val metrics = metrics(tasks)
        val workerStates = latestWorkerStates(workers)
        val profiles = YingTelegramAgentCatalog.list()
            .filter { cleanCapability in it.capabilities }
        return profiles.map { profile ->
            val metric = metrics.optJSONObject(profile.username)
                ?: emptyMetric(profile)
            val workerState = workerStates[profile.username]
                ?.optString("status")
                .orEmpty()
            val samples = metric.optInt("samples")
            val active = metric.optInt("active")
            val successRate = metric.optDouble("successRate", 0.0)
            val averageSeconds = metric.optDouble("averageSeconds", 0.0)
            val availability = when (workerState) {
                "online" -> 20.0
                "busy" -> 12.0
                "error" -> 0.0
                else -> -30.0
            }
            val reliability = if (samples > 0) {
                successRate * 50.0
            } else {
                25.0
            }
            val confidence = min(samples, 5)
            val score = availability + reliability + confidence -
                active * 8.0 - min(averageSeconds / 20.0, 10.0)
            YingAgentRoute(
                profile = profile,
                score = (score * 10).roundToInt() / 10.0,
                reason = routeReason(
                    workerState,
                    samples,
                    successRate,
                    active,
                ),
                metrics = metric,
            )
        }.sortedWith(
            compareByDescending<YingAgentRoute> { it.score }
                .thenByDescending { it.metrics.optInt("samples") }
                .thenBy { it.metrics.optDouble("averageSeconds", 0.0) }
                .thenBy { profiles.indexOf(it.profile) },
        )
    }

    fun metrics(tasks: JSONArray): JSONObject {
        val values = linkedMapOf<String, JSONObject>()
        YingTelegramAgentCatalog.list().forEach { profile ->
            values[profile.username] = emptyMetric(profile)
        }
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            val occurredAt = task.optLong(
                "updatedAt",
                task.optLong("createdAt", 0L),
            )
            val history = task.optJSONArray("attemptHistory")
            if (history != null) {
                for (itemIndex in 0 until history.length()) {
                    val entry = history.optJSONObject(itemIndex)
                        ?: continue
                    if (
                        entry.optString("status") in
                        setOf("failed", "timed_out")
                    ) {
                        recordFailure(
                            values[clean(entry.optString("agent"))],
                            entry.optLong("at", occurredAt),
                        )
                    }
                }
            }
            val agent = clean(task.optString("agent"))
            val metric = values[agent] ?: continue
            when (task.optString("status")) {
                "waiting", "claimed" -> {
                    metric.put("active", metric.optInt("active") + 1)
                }
                "answered" -> {
                    val startedAt = task.optLong("createdAt", occurredAt)
                    val durationMs = (occurredAt - startedAt)
                        .coerceAtLeast(0L)
                    val completed = metric.optInt("completed") + 1
                    metric.put("completed", completed)
                        .put(
                            "totalAnswerMs",
                            metric.optLong("totalAnswerMs") + durationMs,
                        )
                        .put(
                            "lastResultAt",
                            maxOf(metric.optLong("lastResultAt"), occurredAt),
                        )
                }
                "failed", "timed_out" -> recordFailure(metric, occurredAt)
            }
        }
        values.values.forEach { metric ->
            val completed = metric.optInt("completed")
            val failed = metric.optInt("failed")
            val samples = completed + failed
            val averageSeconds = if (completed > 0) {
                metric.optLong("totalAnswerMs").toDouble() /
                    completed / 1_000.0
            } else {
                0.0
            }
            metric.remove("totalAnswerMs")
            metric.put("samples", samples)
                .put(
                    "successRate",
                    if (samples > 0) {
                        completed.toDouble() / samples
                    } else {
                        0.0
                    },
                )
                .put(
                    "averageSeconds",
                    (averageSeconds * 10).roundToInt() / 10.0,
                )
        }
        return JSONObject().apply {
            values.forEach { (agent, metric) -> put(agent, metric) }
        }
    }

    private fun routeReason(
        workerState: String,
        samples: Int,
        successRate: Double,
        active: Int,
    ): String {
        val availability = when (workerState) {
            "online" -> "online"
            "busy" -> "working"
            "error" -> "error"
            else -> "offline"
        }
        val quality = if (samples > 0) {
            "${(successRate * 100).roundToInt()}% success"
        } else {
            "no history"
        }
        return "$availability · $quality · $active active"
    }

    private fun latestWorkerStates(
        workers: JSONArray,
    ): Map<String, JSONObject> {
        val result = linkedMapOf<String, JSONObject>()
        for (index in 0 until workers.length()) {
            val worker = workers.optJSONObject(index) ?: continue
            val agent = clean(worker.optString("agent"))
            val previous = result[agent]
            if (
                previous == null ||
                worker.optLong("lastSeenAt") >
                previous.optLong("lastSeenAt")
            ) {
                result[agent] = worker
            }
        }
        return result
    }

    private fun recordFailure(metric: JSONObject?, at: Long) {
        if (metric == null) return
        metric.put("failed", metric.optInt("failed") + 1)
            .put(
                "lastResultAt",
                maxOf(metric.optLong("lastResultAt"), at),
            )
    }

    private fun emptyMetric(
        profile: YingTelegramAgentProfile,
    ): JSONObject = JSONObject()
        .put("agent", profile.username)
        .put("label", profile.label)
        .put("completed", 0)
        .put("failed", 0)
        .put("active", 0)
        .put("samples", 0)
        .put("successRate", 0.0)
        .put("averageSeconds", 0.0)
        .put("totalAnswerMs", 0L)
        .put("lastResultAt", 0L)

    private fun clean(value: String): String =
        YingTelegramAgentCatalog.cleanUsername(value)
}
