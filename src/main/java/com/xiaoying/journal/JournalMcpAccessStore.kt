package com.xiaoying.journal

import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

data class JournalMcpClient(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val allowedTools: Set<String>,
    val createdAt: String,
    val lastUsedAt: String?,
)

data class JournalMcpCreatedClient(
    val client: JournalMcpClient,
    val token: String,
)

data class JournalMcpAuthorizedClient(
    val id: String,
    val name: String,
    val allowedTools: Set<String>,
)

data class JournalMcpAuditEntry(
    val clientId: String?,
    val clientName: String,
    val tool: String,
    val entryId: String,
    val status: String,
    val detail: String,
    val durationMs: Long,
    val createdAt: String,
)

class JournalMcpAccessStore(
    private val file: File,
    private val clock: () -> Instant = Instant::now,
    private val tokenFactory: () -> String = ::newToken,
) {
    private data class State(
        val clients: MutableList<JSONObject>,
        val audit: MutableList<JSONObject>,
    )

    private val lock = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    fun clients(): List<JournalMcpClient> = synchronized(lock) {
        read().clients.map(::toClient)
    }

    fun audit(limit: Int = 40): List<JournalMcpAuditEntry> =
        synchronized(lock) {
            val bounded = limit.coerceIn(1, MAX_AUDIT)
            read().audit.take(bounded).map(::toAudit)
        }

    fun createClient(
        name: String,
        allowedTools: Set<String> = READ_TOOL_NAMES,
    ): JournalMcpCreatedClient = synchronized(lock) {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Client name is required." }
        val state = read()
        val token = tokenFactory()
        val now = clock().toString()
        val client = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("name", cleanName.take(80))
            .put("tokenHash", hashToken(token))
            .put("enabled", true)
            .put(
                "allowedTools",
                JSONArray(sanitizeTools(allowedTools)),
            )
            .put("createdAt", now)
            .put("lastUsedAt", JSONObject.NULL)
        state.clients.add(0, client)
        write(state)
        JournalMcpCreatedClient(toClient(client), token)
    }

    fun authenticate(
        token: String,
        legacyToken: String = "",
    ): JournalMcpAuthorizedClient? = synchronized(lock) {
        val clean = token.trim()
        if (clean.isBlank()) return null
        val state = read()
        val hash = hashToken(clean).toByteArray(Charsets.UTF_8)
        val matched = state.clients.firstOrNull { item ->
            item.optBoolean("enabled", false) &&
                MessageDigest.isEqual(
                    hash,
                    item.optString("tokenHash")
                        .toByteArray(Charsets.UTF_8),
                )
        } ?: if (
            legacyToken.isNotBlank() &&
            MessageDigest.isEqual(
                clean.toByteArray(Charsets.UTF_8),
                legacyToken.toByteArray(Charsets.UTF_8),
            )
        ) {
            JSONObject()
                .put("id", UUID.randomUUID().toString())
                .put("name", "Existing client")
                .put("tokenHash", hashToken(clean))
                .put("enabled", true)
                .put(
                    "allowedTools",
                    JSONArray(sanitizeTools(READ_TOOL_NAMES)),
                )
                .put("createdAt", clock().toString())
                .put("lastUsedAt", JSONObject.NULL)
                .also(state.clients::add)
        } else {
            null
        }
        if (matched == null) return null
        matched.put("lastUsedAt", clock().toString())
        write(state)
        JournalMcpAuthorizedClient(
            id = matched.optString("id"),
            name = matched.optString("name"),
            allowedTools = readTools(
                matched.optJSONArray("allowedTools"),
            ),
        )
    }

    fun setEnabled(id: String, enabled: Boolean): Boolean =
        updateClient(id) { client ->
            client.put("enabled", enabled)
        }

    fun setAllowedTools(
        id: String,
        allowedTools: Set<String>,
    ): Boolean = updateClient(id) { client ->
        client.put(
            "allowedTools",
            JSONArray(sanitizeTools(allowedTools)),
        )
    }

    fun rotateToken(id: String): JournalMcpCreatedClient? =
        synchronized(lock) {
            val state = read()
            val client = state.clients.firstOrNull {
                it.optString("id") == id
            } ?: return null
            val token = tokenFactory()
            client.put("tokenHash", hashToken(token))
            write(state)
            JournalMcpCreatedClient(toClient(client), token)
        }

    fun deleteClient(id: String): Boolean = synchronized(lock) {
        val state = read()
        val removed = state.clients.removeAll {
            it.optString("id") == id
        }
        if (removed) write(state)
        removed
    }

    fun recordAudit(
        clientId: String?,
        clientName: String,
        tool: String,
        entryId: String = "",
        status: String,
        detail: String = "",
        durationMs: Long = 0,
    ) = synchronized(lock) {
        val state = read()
        state.audit.add(
            0,
            JSONObject()
                .put("clientId", clientId ?: JSONObject.NULL)
                .put("clientName", clientName.take(80))
                .put("tool", tool.take(120))
                .put("entryId", entryId.take(160))
                .put("status", status.take(24))
                .put("detail", detail.take(500))
                .put("durationMs", durationMs.coerceAtLeast(0))
                .put("createdAt", clock().toString()),
        )
        if (state.audit.size > MAX_AUDIT) {
            state.audit.subList(MAX_AUDIT, state.audit.size).clear()
        }
        write(state)
    }

    private fun updateClient(
        id: String,
        update: (JSONObject) -> Unit,
    ): Boolean = synchronized(lock) {
        val state = read()
        val client = state.clients.firstOrNull {
            it.optString("id") == id
        } ?: return false
        update(client)
        write(state)
        true
    }

    private fun read(): State {
        if (!file.isFile) {
            return State(mutableListOf(), mutableListOf())
        }
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            State(
                clients = jsonObjects(root.optJSONArray("clients")),
                audit = jsonObjects(root.optJSONArray("audit")),
            )
        }.getOrElse {
            State(mutableListOf(), mutableListOf())
        }
    }

    private fun write(state: State) {
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("version", 1)
            .put("clients", JSONArray(state.clients))
            .put("audit", JSONArray(state.audit))
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(root.toString(), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }

    private fun toClient(value: JSONObject): JournalMcpClient =
        JournalMcpClient(
            id = value.optString("id"),
            name = value.optString("name"),
            enabled = value.optBoolean("enabled"),
            allowedTools = readTools(
                value.optJSONArray("allowedTools"),
            ),
            createdAt = value.optString("createdAt"),
            lastUsedAt = (value.opt("lastUsedAt") as? String)
                ?.takeIf(String::isNotBlank),
        )

    private fun toAudit(value: JSONObject): JournalMcpAuditEntry =
        JournalMcpAuditEntry(
            clientId = (value.opt("clientId") as? String)
                ?.takeIf(String::isNotBlank),
            clientName = value.optString("clientName"),
            tool = value.optString("tool"),
            entryId = value.optString("entryId"),
            status = value.optString("status"),
            detail = value.optString("detail"),
            durationMs = value.optLong("durationMs"),
            createdAt = value.optString("createdAt"),
        )

    private fun jsonObjects(source: JSONArray?): MutableList<JSONObject> =
        buildList {
            if (source == null) return@buildList
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }.toMutableList()

    companion object {
        val READ_TOOL_NAMES: Set<String> = linkedSetOf(
            "xiaoying_list_notes",
            "xiaoying_search_notes",
            "xiaoying_read_note",
            "xiaoying_get_day_context",
            "xiaoying_list_calendar",
            "xiaoying_list_tasks",
            "xiaoying_search_media",
            "xiaoying_get_entry_place_route",
        )
        val DRAFT_TOOL_NAMES: Set<String> = linkedSetOf(
            "xiaoying_create_note_draft",
            "xiaoying_create_edit_draft",
            "xiaoying_list_agent_drafts",
            "xiaoying_read_agent_draft",
        )
        val ARCHIVE_TOOL_NAMES: Set<String> = linkedSetOf(
            "xiaoying_save_conversation",
        )
        private val LEGACY_AGENT_TASK_TOOL_NAMES: Set<String> =
            linkedSetOf(
                "xiaoying_list_agent_tasks",
                "xiaoying_claim_agent_task",
                "xiaoying_complete_agent_task",
            )
        val AGENT_TASK_TOOL_NAMES: Set<String> = linkedSetOf(
            "xiaoying_list_agent_tasks",
            "xiaoying_claim_agent_task",
            "xiaoying_complete_agent_task",
            "xiaoying_update_agent_task_progress",
            "xiaoying_agent_heartbeat",
        )
        val ALL_TOOL_NAMES: Set<String> =
            READ_TOOL_NAMES + DRAFT_TOOL_NAMES + ARCHIVE_TOOL_NAMES +
                AGENT_TASK_TOOL_NAMES

        private const val MAX_AUDIT = 300
        private val locks = ConcurrentHashMap<String, Any>()

        private fun readTools(source: JSONArray?): Set<String> {
            val parsed = buildSet {
                if (source == null) return@buildSet
                for (index in 0 until source.length()) {
                    source.optString(index)
                        .takeIf(ALL_TOOL_NAMES::contains)
                        ?.let(::add)
                }
            }
            return parsed.toMutableSet().apply {
                if (any(LEGACY_AGENT_TASK_TOOL_NAMES::contains)) {
                    add("xiaoying_agent_heartbeat")
                    add("xiaoying_update_agent_task_progress")
                }
            }
        }

        private fun sanitizeTools(values: Set<String>): List<String> =
            ALL_TOOL_NAMES.filter(values::contains)

        private fun hashToken(token: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest(token.toByteArray(Charsets.UTF_8))
            return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes)
        }

        private fun newToken(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return "xymcp_" + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes)
        }
    }
}
