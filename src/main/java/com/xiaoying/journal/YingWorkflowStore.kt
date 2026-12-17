package com.xiaoying.journal

import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

class YingWorkflowStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun list(): JSONArray = synchronized(lock()) {
        val result = JSONArray()
        builtIns().forEach { result.put(view(it)) }
        read().forEach { result.put(view(it)) }
        result
    }

    fun find(id: String): JSONObject? = synchronized(lock()) {
        val clean = id.trim()
        if (clean.isBlank()) return null
        val source = builtIns().firstOrNull {
            it.optString("id") == clean
        } ?: read().firstOrNull {
            it.optString("id") == clean
        }
        source?.let { JSONObject(it.toString()) }
    }

    fun save(source: JSONObject): JSONObject = synchronized(lock()) {
        val now = clock()
        val workflows = read()
        val requestedId = source.optString("id").trim()
        val existingIndex = if (requestedId.isBlank()) {
            -1
        } else {
            workflows.indexOfFirst {
                it.optString("id") == requestedId
            }
        }
        require(
            requestedId.isBlank() ||
                existingIndex >= 0 ||
                builtIns().none { it.optString("id") == requestedId },
        ) {
            "Built-in workflows cannot be overwritten."
        }
        val existing = workflows.getOrNull(existingIndex)
        val id = requestedId.ifBlank {
            "YW-" + UUID.randomUUID().toString()
                .take(8)
                .uppercase()
        }
        val normalized = normalize(
            source,
            id,
            existing?.optLong("createdAt", now) ?: now,
            now,
            existing?.optInt("runCount", 0) ?: 0,
        )
        val duplicate = (builtIns() + workflows)
            .firstOrNull {
                it.optString("id") != id &&
                    it.optString("name").equals(
                        normalized.optString("name"),
                        ignoreCase = true,
                    )
            }
        require(duplicate == null) {
            "A workflow with that name already exists."
        }
        if (existingIndex >= 0) {
            workflows[existingIndex] = normalized
        } else {
            workflows.add(0, normalized)
        }
        write(workflows)
        view(normalized)
    }

    fun delete(id: String): Boolean = synchronized(lock()) {
        val workflows = read()
        val removed = workflows.removeAll {
            it.optString("id") == id.trim()
        }
        if (removed) write(workflows)
        removed
    }

    fun mergeFrom(sourceFile: File): Int = synchronized(lock()) {
        if (!sourceFile.isFile) return 0
        val source = runCatching {
            val root = JSONObject(sourceFile.readText(Charsets.UTF_8))
            root.optJSONArray("workflows")
                ?: throw IllegalArgumentException(
                    "Workflow backup has no workflows.",
                )
        }.getOrElse {
            throw IllegalArgumentException(
                "Workflow backup is invalid.",
                it,
            )
        }
        val workflows = read()
        val builtInIds = builtIns().mapTo(mutableSetOf()) {
            it.optString("id")
        }
        var merged = 0
        for (index in 0 until source.length()) {
            val incoming = source.optJSONObject(index) ?: continue
            val id = incoming.optString("id").trim()
            if (
                id.isBlank() ||
                incoming.optBoolean("builtIn") ||
                id in builtInIds
            ) {
                continue
            }
            val existingIndex = workflows.indexOfFirst {
                it.optString("id") == id
            }
            val createdAt = incoming.optLong(
                "createdAt",
                incoming.optLong("updatedAt", 0L),
            )
            val updatedAt = incoming.optLong(
                "updatedAt",
                createdAt,
            )
            if (
                existingIndex >= 0 &&
                workflows[existingIndex].optLong(
                    "updatedAt",
                    workflows[existingIndex].optLong("createdAt", 0L),
                ) >= updatedAt
            ) {
                continue
            }
            val normalized = normalize(
                incoming,
                id,
                createdAt,
                updatedAt,
                incoming.optInt("runCount", 0),
            )
            val duplicateName = (builtIns() + workflows)
                .any {
                    it.optString("id") != id &&
                        it.optString("name").equals(
                            normalized.optString("name"),
                            ignoreCase = true,
                        )
                }
            if (duplicateName) continue
            if (existingIndex >= 0) {
                workflows[existingIndex] = normalized
            } else {
                workflows.add(0, normalized)
            }
            merged += 1
        }
        if (merged > 0) write(workflows)
        merged
    }

    fun markRun(id: String) = synchronized(lock()) {
        val workflows = read()
        val workflow = workflows.firstOrNull {
            it.optString("id") == id.trim()
        }
        if (workflow != null) {
            workflow.put(
                "runCount",
                workflow.optInt("runCount", 0) + 1,
            )
                .put("lastRunAt", clock())
                .put("updatedAt", clock())
            write(workflows)
        }
    }

    fun orchestrationArguments(id: String): JSONObject {
        val workflow = find(id)
            ?: throw IllegalArgumentException("Workflow not found.")
        return JSONObject()
            .put("goal", workflow.optString("goal"))
            .put("tasks", workflow.optJSONArray("steps") ?: JSONArray())
            .put(
                "priority",
                workflow.optInt("priority", 0),
            )
            .put(
                "deadlineMinutes",
                workflow.optLong("deadlineMinutes", 0L),
            )
    }

    private fun normalize(
        source: JSONObject,
        id: String,
        createdAt: Long,
        updatedAt: Long,
        runCount: Int,
    ): JSONObject {
        val name = source.optString("name").trim()
        require(name.isNotBlank()) { "Workflow name is required." }
        require(name.length <= 60) { "Workflow name is too long." }
        val goal = source.optString("goal").trim()
        require(goal.isNotBlank()) { "Workflow goal is required." }
        require(goal.length <= 1_000) { "Workflow goal is too long." }
        val sourceSteps = source.optJSONArray("steps") ?: JSONArray()
        require(sourceSteps.length() in 1..6) {
            "A workflow needs 1 to 6 steps."
        }
        val steps = (0 until sourceSteps.length())
            .mapNotNull(sourceSteps::optJSONObject)
        require(steps.size == sourceSteps.length()) {
            "Every workflow step must be an object."
        }
        val keys = steps.map { it.optString("key").trim() }
        require(keys.all { it.matches(Regex("[A-Za-z0-9_-]{1,24}")) }) {
            "Workflow step keys must be short letters, numbers, _ or -."
        }
        require(keys.toSet().size == keys.size) {
            "Workflow step keys must be unique."
        }
        val known = keys.toSet()
        val normalizedSteps = steps.mapIndexed { index, step ->
            val key = keys[index]
            val task = step.optString("task").trim()
            require(task.isNotBlank()) {
                "Workflow step $key needs instructions."
            }
            require(task.length <= 3_500) {
                "Workflow step $key is too long."
            }
            val explicitAgent = step.optString("agent").trim()
                .removePrefix("@")
            val capability = step.optString("capability")
                .trim()
                .lowercase()
            require(explicitAgent.isNotBlank() || capability.isNotBlank()) {
                "Workflow step $key needs an agent or capability."
            }
            if (explicitAgent.isNotBlank()) {
                require(
                    YingTelegramAgentCatalog.find(explicitAgent) != null,
                ) {
                    "Unknown Agent in workflow step $key."
                }
            }
            if (capability.isNotBlank()) {
                require(
                    YingTelegramAgentCatalog.list().any {
                        capability in it.capabilities
                    },
                ) {
                    "Unknown capability in workflow step $key."
                }
            }
            val dependencies = step.optJSONArray("dependsOn")
                ?.let { values ->
                    buildList {
                        for (item in 0 until values.length()) {
                            add(values.optString(item))
                        }
                    }
                }
                .orEmpty()
            require(dependencies.all { it in known && it != key }) {
                "Workflow step $key has an invalid dependency."
            }
            val fallbackAgents = step.optJSONArray("fallbackAgents")
                ?.let { values ->
                    buildList {
                        for (item in 0 until values.length()) {
                            YingTelegramAgentCatalog.find(
                                values.optString(item),
                            )?.username?.let(::add)
                        }
                    }
                }
                .orEmpty()
                .filterNot { it == explicitAgent }
                .distinct()
            JSONObject()
                .put("key", key)
                .put("task", task)
                .put("agent", explicitAgent)
                .put("capability", capability)
                .put(
                    "dependsOn",
                    JSONArray(dependencies.distinct()),
                )
                .put(
                    "fallbackAgents",
                    JSONArray(fallbackAgents),
                )
                .put(
                    "maxAttempts",
                    step.optInt(
                        "maxAttempts",
                        1 + fallbackAgents.size,
                    ).coerceIn(1, 4),
                )
        }
        require(!hasCycle(normalizedSteps)) {
            "Workflow dependencies contain a cycle."
        }
        return JSONObject()
            .put("id", id)
            .put("name", name)
            .put("description", source.optString("description").trim().take(240))
            .put("goal", goal)
            .put("steps", JSONArray(normalizedSteps))
            .put("priority", source.optInt("priority", 0).coerceIn(0, 100))
            .put(
                "deadlineMinutes",
                source.optLong("deadlineMinutes", 0L)
                    .coerceIn(0L, 24L * 60L),
            )
            .put("builtIn", false)
            .put("runCount", runCount)
            .put("lastRunAt", source.optLong("lastRunAt", 0L))
            .put("createdAt", createdAt)
            .put("updatedAt", updatedAt)
    }

    private fun hasCycle(steps: List<JSONObject>): Boolean {
        val dependencies = steps.associate { step ->
            step.optString("key") to step.optJSONArray("dependsOn")
                ?.let { values ->
                    (0 until values.length())
                        .map(values::optString)
                        .toSet()
                }
                .orEmpty()
        }.toMutableMap()
        val resolved = mutableSetOf<String>()
        while (dependencies.isNotEmpty()) {
            val ready = dependencies.filterValues {
                it.all(resolved::contains)
            }.keys
            if (ready.isEmpty()) return true
            ready.forEach {
                resolved += it
                dependencies.remove(it)
            }
        }
        return false
    }

    private fun view(workflow: JSONObject): JSONObject =
        JSONObject(workflow.toString())
            .put(
                "stepCount",
                workflow.optJSONArray("steps")?.length() ?: 0,
            )

    private fun read(): MutableList<JSONObject> {
        if (!file.isFile) return mutableListOf()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val source = root.optJSONArray("workflows") ?: JSONArray()
            buildList {
                for (index in 0 until source.length()) {
                    source.optJSONObject(index)?.let(::add)
                }
            }.toMutableList()
        }.getOrDefault(mutableListOf())
    }

    private fun write(workflows: List<JSONObject>) {
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("version", 1)
            .put("workflows", JSONArray(workflows))
            .put("updatedAt", clock())
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(root.toString(), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }

    private fun builtIns(): List<JSONObject> = listOf(
        builtIn(
            id = "YW-RESEARCH1",
            name = "Research → Write → Review",
            description = "Research a topic, draft it, then review the result.",
            goal = "Produce a researched and reviewed draft.",
            steps = listOf(
                step(
                    "research",
                    "Research the source material and return concise findings.",
                    capability = "research",
                ),
                step(
                    "write",
                    "Write a clear draft from the research findings.",
                    capability = "writing",
                    dependsOn = listOf("research"),
                ),
                step(
                    "review",
                    "Review the draft for accuracy, clarity and structure.",
                    capability = "planning",
                    dependsOn = listOf("write"),
                ),
            ),
        ),
        builtIn(
            id = "YW-WORKSPACE1",
            name = "Workspace Check",
            description = "Inspect the workspace, then summarize what needs attention.",
            goal = "Report workspace health and required actions.",
            steps = listOf(
                step(
                    "inspect",
                    "Inspect accessible workspace files and report issues.",
                    capability = "files",
                ),
                step(
                    "report",
                    "Turn the workspace findings into a concise action report.",
                    capability = "writing",
                    dependsOn = listOf("inspect"),
                ),
            ),
        ),
        builtIn(
            id = "YW-SERVER1",
            name = "Server Health",
            description = "Run a focused health check on the remote server.",
            goal = "Verify the server and report any failures.",
            steps = listOf(
                step(
                    "health",
                    "Check server health, services and recent errors. " +
                        "Do not change anything without explicit approval.",
                    capability = "server",
                ),
            ),
        ),
    )

    private fun builtIn(
        id: String,
        name: String,
        description: String,
        goal: String,
        steps: List<JSONObject>,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("description", description)
        .put("goal", goal)
        .put("steps", JSONArray(steps))
        .put("priority", 0)
        .put("deadlineMinutes", 0L)
        .put("builtIn", true)
        .put("runCount", 0)
        .put("lastRunAt", 0L)
        .put("createdAt", 0L)
        .put("updatedAt", 0L)

    private fun step(
        key: String,
        task: String,
        agent: String = "",
        capability: String = "",
        dependsOn: List<String> = emptyList(),
    ): JSONObject = JSONObject()
        .put("key", key)
        .put("task", task)
        .put("agent", agent)
        .put("capability", capability)
        .put("dependsOn", JSONArray(dependsOn))
        .put("fallbackAgents", JSONArray())
        .put("maxAttempts", 2)

    private fun lock(): Any = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    companion object {
        private val locks = ConcurrentHashMap<String, Any>()
    }
}
