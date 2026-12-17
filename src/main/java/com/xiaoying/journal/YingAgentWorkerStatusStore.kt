package com.xiaoying.journal

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

class YingAgentWorkerStatusStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun heartbeat(
        agent: String,
        clientId: String,
        clientName: String,
        state: String = "online",
        version: String = "",
        adapter: String = "",
        endpoint: String = "",
        pollSeconds: Long = 0L,
        taskId: String = "",
        lastError: String = "",
    ): JSONObject = synchronized(lock()) {
        val profile = YingTelegramAgentCatalog.find(agent)
            ?: throw IllegalArgumentException(
                "That Telegram agent is not registered.",
            )
        val cleanClientId = clientId.trim()
            .ifBlank { "agent:${profile.username.lowercase()}" }
        val cleanState = state.trim().lowercase()
            .takeIf { it in STATES }
            ?: "online"
        val now = clock()
        val workers = read()
        val existing = (0 until workers.length())
            .mapNotNull(workers::optJSONObject)
            .firstOrNull {
                it.optString("agent").equals(
                    profile.username,
                    ignoreCase = true,
                ) && it.optString("clientId") == cleanClientId
            }
        val worker = existing ?: JSONObject()
            .put("clientId", cleanClientId.take(160))
            .put("createdAt", now)
            .also(workers::put)
        worker.put("agent", profile.username)
            .put("label", profile.label)
            .put("clientName", clientName.trim().take(80))
            .put("state", cleanState)
            .put("version", version.trim().take(40))
            .put("adapter", adapter.trim().take(40))
            .put("endpoint", endpoint.trim().take(300))
            .put("pollSeconds", pollSeconds.coerceIn(0L, 300L))
            .put("taskId", taskId.trim().take(80))
            .put("lastError", lastError.trim().take(240))
            .put("lastSeenAt", now)
        write(workers)
        view(worker, now)
    }

    fun markTaskPoll(
        agent: String,
        clientId: String,
    ): JSONObject = synchronized(lock()) {
        val profile = YingTelegramAgentCatalog.find(agent)
            ?: throw IllegalArgumentException(
                "That Telegram agent is not registered.",
            )
        val cleanClientId = clientId.trim()
            .ifBlank { "agent:${profile.username.lowercase()}" }
        val now = clock()
        val workers = read()
        val existing = (0 until workers.length())
            .mapNotNull(workers::optJSONObject)
            .firstOrNull {
                it.optString("agent").equals(
                    profile.username,
                    ignoreCase = true,
                ) && it.optString("clientId") == cleanClientId
            }
        val worker = existing ?: JSONObject()
            .put("clientId", cleanClientId.take(160))
            .put("createdAt", now)
            .put("agent", profile.username)
            .put("label", profile.label)
            .put("clientName", profile.label)
            .put("state", "online")
            .put("lastSeenAt", 0L)
            .also(workers::put)
        worker.put("lastTaskPollAt", now)
            .put(
                "taskPollCount",
                worker.optLong("taskPollCount", 0L) + 1L,
            )
        write(workers)
        view(worker, now)
    }

    fun list(): JSONArray = synchronized(lock()) {
        val now = clock()
        val workers = read()
        write(workers)
        val items = (0 until workers.length())
            .mapNotNull(workers::optJSONObject)
            .map { view(it, now) }
            .sortedWith(
                compareByDescending<JSONObject> {
                    it.optBoolean("online")
                }.thenBy { it.optString("label") },
            )
        JSONArray().apply { items.forEach(::put) }
    }

    private fun view(worker: JSONObject, now: Long): JSONObject {
        val lastSeenAt = worker.optLong("lastSeenAt", 0L)
        val pollSeconds = worker.optLong("pollSeconds", 0L)
        val ttl = maxOf(
            ONLINE_TTL_MS,
            pollSeconds.coerceAtLeast(1L) * 4_000L,
        ).coerceAtMost(MAX_ONLINE_TTL_MS)
        val online = lastSeenAt > 0L && now - lastSeenAt <= ttl
        val storedState = worker.optString("state")
        val lastTaskPollAt = worker.optLong("lastTaskPollAt", 0L)
        val taskPollTtl = maxOf(
            MIN_TASK_POLL_TTL_MS,
            pollSeconds.coerceAtLeast(1L) * 3_000L,
        ).coerceAtMost(MAX_TASK_POLL_TTL_MS)
        val taskPolling = online && (
            storedState == "busy" ||
                (lastTaskPollAt > 0L &&
                    now - lastTaskPollAt <= taskPollTtl)
        )
        return JSONObject(worker.toString())
            .put("online", online)
            .put("taskPolling", taskPolling)
            .put(
                "status",
                if (online) storedState else "offline",
            )
            .put("ageSeconds", if (lastSeenAt > 0L) {
                ((now - lastSeenAt).coerceAtLeast(0L) / 1_000L)
            } else {
                -1L
            })
            .put(
                "taskPollAgeSeconds",
                if (lastTaskPollAt > 0L) {
                    (now - lastTaskPollAt).coerceAtLeast(0L) / 1_000L
                } else {
                    -1L
                },
            )
    }

    private fun read(): JSONArray {
        if (!file.isFile) return JSONArray()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val source = root.optJSONArray("workers") ?: JSONArray()
            val cutoff = clock() - MAX_AGE_MS
            JSONArray().apply {
                for (index in 0 until source.length()) {
                    val worker = source.optJSONObject(index) ?: continue
                    if (worker.optLong("lastSeenAt", 0L) >= cutoff) {
                        put(worker)
                    }
                }
            }
        }.getOrDefault(JSONArray())
    }

    private fun write(workers: JSONArray) {
        val bounded = JSONArray()
        for (
            index in 0 until minOf(
                workers.length(),
                MAX_WORKERS,
            )
        ) {
            workers.optJSONObject(index)?.let(bounded::put)
        }
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("version", 1)
            .put("workers", bounded)
            .put("updatedAt", clock())
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(root.toString(), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }

    private fun lock(): Any = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    companion object {
        private const val ONLINE_TTL_MS = 45_000L
        private const val MAX_ONLINE_TTL_MS = 120_000L
        private const val MIN_TASK_POLL_TTL_MS = 15_000L
        private const val MAX_TASK_POLL_TTL_MS = 90_000L
        private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1_000L
        private const val MAX_WORKERS = 24
        private val STATES = setOf("online", "busy", "error")
        private val locks = ConcurrentHashMap<String, Any>()
    }
}
