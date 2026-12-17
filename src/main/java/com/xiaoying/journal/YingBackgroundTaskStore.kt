package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class YingBackgroundTaskStore(root: File) {
    private val directory = File(root, "tasks").apply { mkdirs() }
    private val file = File(directory, "index.json")
    private val lock = Any()

    fun enqueue(requestId: String, requestJson: String): String {
        require(requestId.isNotBlank()) { "Task request id is required." }
        return synchronized(lock) {
            val tasks = read()
            val request = runCatching {
                JSONObject(requestJson)
            }.getOrElse {
                throw IllegalArgumentException("Task request is invalid.", it)
            }
            val idempotencyKey = request.optString("idempotencyKey")
                .trim()
                .takeIf(String::isNotBlank)
                ?: requestId
            require(
                idempotencyKey.matches(
                    Regex("[A-Za-z0-9_.:-]{1,120}"),
                ),
            ) { "Task idempotency key is invalid." }
            val canonicalRequest = canonicalJson(request)
            val previousKey = tasks.firstOrNull {
                it.optString("idempotencyKey")
                    .ifBlank { it.optString("requestId") } ==
                    idempotencyKey
            }
            if (previousKey != null) {
                val previousDigest =
                    previousKey.optString("requestDigest")
                if (previousDigest.isNotBlank()) {
                    require(
                        previousDigest ==
                            YingMutationContract.digest(canonicalRequest),
                    ) {
                        "Task idempotency key is already used by " +
                            "different work."
                    }
                }
                return@synchronized previousKey.optString("requestId")
            }
            val existing = tasks.firstOrNull {
                it.optString("requestId") == requestId
            }
            val requestedProvider = request.optString("provider")
            val dependencies = request.optJSONArray("dependsOn")
                ?.let { values ->
                    buildList {
                        for (index in 0 until values.length()) {
                            val dependency = values.optString(index).trim()
                            require(
                                dependency.matches(
                                    Regex("[A-Za-z0-9_.:-]{1,120}"),
                                ),
                            ) { "Task dependency id is invalid." }
                            require(dependency != requestId) {
                                "A task cannot depend on itself."
                            }
                            if (dependency !in this) add(dependency)
                        }
                    }
                }
                .orEmpty()
            require(dependencies.size <= 8) {
                "A task can depend on at most 8 tasks."
            }
            val dependencyGraph = tasks
                .filterNot {
                    it.optString("requestId") == requestId
                }
                .associate { task ->
                    task.optString("requestId") to
                        task.optJSONArray("dependencies")
                            ?.let { values ->
                                (0 until values.length())
                                    .map(values::optString)
                                    .toSet()
                            }
                            .orEmpty()
                } + (requestId to dependencies.toSet())
            require(!hasDependencyCycle(dependencyGraph)) {
                "Task dependencies contain a cycle."
            }
            val dependencyStatuses = dependencies.associateWith { id ->
                tasks.firstOrNull {
                    it.optString("requestId") == id
                }?.optString("status").orEmpty()
            }
            val dependenciesComplete = dependencies.isNotEmpty() &&
                dependencyStatuses.values.all { it == "completed" }
            val task = JSONObject()
                .put("requestId", requestId)
                .put("idempotencyKey", idempotencyKey)
                .put(
                    "requestDigest",
                    YingMutationContract.digest(canonicalRequest),
                )
                .put(
                    "expert",
                    YingInternalExpertCatalog.route(
                        request.optString("prompt"),
                    ).id,
                )
                .put("request", requestJson)
                .put(
                    "status",
                    existing?.optString("status")
                        ?.takeIf(String::isNotBlank)
                        ?: if (
                            dependencies.isEmpty() ||
                            dependenciesComplete
                        ) {
                            "queued"
                        } else {
                            "blocked"
                        },
                )
                .put("attempt", existing?.optInt("attempt", 1) ?: 1)
                .put(
                    "progress",
                    existing?.optString("progress")
                        ?.takeIf(String::isNotBlank)
                        ?: if (
                            dependencies.isEmpty() ||
                            dependenciesComplete
                        ) {
                            "Queued"
                        } else {
                            "Waiting for " + dependencies.joinToString()
                        },
                )
                .put("dependencies", JSONArray(dependencies))
                .put("result", "")
                .put(
                    "checkpoint",
                    existing?.optJSONObject("checkpoint")
                        ?: JSONObject.NULL,
                )
                .put(
                    "checkpointRound",
                    existing?.optInt("checkpointRound", 0) ?: 0,
                )
                .put(
                    "provider",
                    existing?.optString("provider")
                        ?.takeIf(String::isNotBlank)
                        ?: requestedProvider,
                )
                .put(
                    "rounds",
                    existing?.optInt("rounds", 0) ?: 0,
                )
                .put(
                    "resumed",
                    existing?.optBoolean("resumed", false) ?: false,
                )
                .put(
                    "createdAt",
                    existing?.optLong("createdAt")
                        ?: System.currentTimeMillis(),
                )
                .put("updatedAt", System.currentTimeMillis())
            val next = tasks.filterNot {
                it.optString("requestId") == requestId
            } + task
            write(next.takeLast(50))
            requestId
        }
    }

    fun markRunning(requestId: String, progress: String = "Running") =
        update(requestId) {
            it.put("status", "running").put("progress", progress)
        }

    fun updateProgress(requestId: String, progress: String) =
        update(requestId) {
            it.put("progress", progress.take(500))
        }

    fun checkpoint(
        requestId: String,
        checkpointJson: String,
        round: Int,
    ) = update(requestId) {
        it.put(
            "checkpoint",
            runCatching { JSONObject(checkpointJson) }
                .getOrElse { JSONObject() },
        )
            .put("checkpointRound", round.coerceAtLeast(0))
            .put(
                "provider",
                runCatching {
                    JSONObject(checkpointJson).optString("provider")
                }.getOrDefault(""),
            )
            .put("rounds", round.coerceAtLeast(0))
            .put("progress", "Round $round")
    }

    fun complete(
        requestId: String,
        resultJson: String,
        provider: String = "",
        rounds: Int = 0,
    ) {
        update(requestId) {
            it.put("status", "completed")
                .put("progress", "Completed")
                .put("checkpoint", JSONObject.NULL)
                .put(
                    "provider",
                    provider.ifBlank { it.optString("provider") },
                )
                .put(
                    "rounds",
                    if (rounds > 0) rounds else it.optInt("rounds", 0),
                )
                .put("result", resultJson.take(2_000_000))
        }
        releaseReadyTasks()
    }

    fun fail(requestId: String, message: String) {
        update(requestId) {
            it.put("status", "failed")
                .put("progress", message.take(500))
        }
        releaseReadyTasks()
    }

    fun cancel(requestId: String) {
        update(requestId) {
            it.put("status", "cancelled").put("progress", "Cancelled")
        }
        releaseReadyTasks()
    }

    fun releaseReadyTasks(): Int = synchronized(lock) {
        val tasks = read()
        val statuses = tasks.associate {
            it.optString("requestId") to it.optString("status")
        }
        var released = 0
        var changed = false
        tasks.filter {
            it.optString("status") == "blocked"
        }.forEach { task ->
            val dependencies = task.optJSONArray("dependencies")
                ?.let { values ->
                    (0 until values.length())
                        .map(values::optString)
                }
                .orEmpty()
            if (dependencies.all { statuses[it] == "completed" }) {
                task.put("status", "queued")
                    .put("progress", "Dependencies completed")
                    .put("updatedAt", System.currentTimeMillis())
                released += 1
                changed = true
            } else {
                val terminalBlock = dependencies.firstOrNull {
                    statuses[it] in setOf("failed", "cancelled")
                }
                if (terminalBlock != null) {
                    val progress =
                        "Blocked by $terminalBlock (${statuses[terminalBlock]})"
                    if (task.optString("progress") != progress) {
                        task.put("progress", progress)
                            .put("updatedAt", System.currentTimeMillis())
                        changed = true
                    }
                }
            }
        }
        if (changed) write(tasks)
        released
    }

    fun requeueInterrupted(requestId: String): Boolean {
        var requeued = false
        update(requestId) { task ->
            val next = task.optInt("attempt", 1) + 1
            if (next <= MAX_ATTEMPTS) {
                task.put("status", "queued")
                    .put("attempt", next)
                    .put("resumed", true)
                    .put(
                        "progress",
                        "Recovered after Android restarting Ying",
                    )
                requeued = true
            } else {
                task.put("status", "failed")
                    .put(
                        "progress",
                        "Interrupted too many times; run it again.",
                    )
            }
        }
        return requeued
    }

    fun get(requestId: String): JSONObject? = synchronized(lock) {
        read().firstOrNull { it.optString("requestId") == requestId }
            ?.let { JSONObject(it.toString()) }
    }

    fun list(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            read().sortedByDescending { it.optLong("updatedAt") }.forEach {
                put(JSONObject(it.toString()))
            }
        }
    }

    fun recoverable(): List<JSONObject> = synchronized(lock) {
        read().filter {
            val status = it.optString("status")
            status == "queued" || status == "running"
        }.map { JSONObject(it.toString()) }
    }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = read()
            val ids = current.map { it.optString("requestId") }.toSet()
            val additions = read(source).filter {
                val id = it.optString("requestId")
                id.isNotBlank() && id !in ids
            }
            if (additions.isEmpty()) return
            write(
                (current + additions)
                    .sortedBy { it.optLong("createdAt") }
                    .takeLast(50),
            )
        }
    }

    private fun update(
        requestId: String,
        transform: (JSONObject) -> Unit,
    ) {
        synchronized(lock) {
            val tasks = read()
            val task = tasks.firstOrNull {
                it.optString("requestId") == requestId
            } ?: return
            transform(task)
            task.put("updatedAt", System.currentTimeMillis())
            write(tasks)
        }
    }

    private fun read(): List<JSONObject> = read(file)

    private fun read(source: File): List<JSONObject> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(tasks: List<JSONObject>) {
        val array = JSONArray()
        tasks.forEach(array::put)
        val temporary = File(directory, "index.json.tmp")
        temporary.writeText(array.toString())
        if (!temporary.renameTo(file)) {
            file.writeText(array.toString())
            temporary.delete()
        }
    }

    private fun canonicalJson(value: Any?): String = when (value) {
        null,
        JSONObject.NULL -> "null"
        is JSONObject -> value.keys()
            .asSequence()
            .sorted()
            .joinToString(prefix = "{", postfix = "}") { key ->
                JSONObject.quote(key) + ":" +
                    canonicalJson(value.opt(key))
            }
        is JSONArray -> (0 until value.length())
            .joinToString(prefix = "[", postfix = "]") {
                canonicalJson(value.opt(it))
            }
        is Number,
        is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    private fun hasDependencyCycle(
        graph: Map<String, Set<String>>,
    ): Boolean {
        val visiting = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        fun visit(node: String): Boolean {
            if (node in visiting) return true
            if (!visited.add(node)) return false
            visiting += node
            val cycle = graph[node]
                .orEmpty()
                .any { dependency ->
                    dependency in graph && visit(dependency)
                }
            visiting -= node
            return cycle
        }
        return graph.keys.any(::visit)
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
    }
}
