package com.xiaoying.journal

import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

data class JournalAgentDraft(
    val id: String,
    val kind: String,
    val status: String,
    val clientId: String,
    val clientName: String,
    val targetEntryId: String,
    val baseRevision: String,
    val baseContentHash: String,
    val title: String,
    val contentMarkdown: String,
    val tags: List<String>,
    val summary: String,
    val localDate: String,
    val createdAt: String,
    val appliedEntryId: String = "",
    val appliedClientEntryId: String = "",
    val appliedAt: String? = null,
    val idempotencyKey: String = "",
    val idempotentReplay: Boolean = false,
)

object JournalAgentDraftProtocol {
    fun entryRevision(entry: JSONObject): String =
        entry.optString("markdown_revision").trim()
            .ifBlank { entry.optString("revision").trim() }
            .ifBlank {
                entry.optString("id").trim()
                    .ifBlank { entry.optString("client_entry_id").trim() }
                    .takeIf(String::isNotBlank)
                    ?.let { "local:$it" }
                    .orEmpty()
            }

    fun entryContentHash(entry: JSONObject): String {
        val value = listOf(
            entryRevision(entry),
            entry.optString("body").ifBlank {
                entry.optString("transcript")
            },
            entry.optString("body_html"),
            entry.optJSONArray("tags")?.toString().orEmpty(),
        ).joinToString("\n")
        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                MessageDigest.getInstance("SHA-256")
                    .digest(value.toByteArray(Charsets.UTF_8)),
            )
    }
}

class JournalAgentDraftStore(
    private val file: File,
    private val clock: () -> Instant = Instant::now,
) {
    private val lock = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    fun createNew(
        clientId: String,
        clientName: String,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        localDate: String,
        idempotencyKey: String = "",
    ): JournalAgentDraft = create(
        kind = "new",
        clientId = clientId,
        clientName = clientName,
        targetEntryId = "",
        baseRevision = "",
        baseContentHash = "",
        title = title,
        contentMarkdown = contentMarkdown,
        tags = tags,
        summary = "",
        localDate = localDate,
        idempotencyKey = idempotencyKey,
    )

    fun createEdit(
        clientId: String,
        clientName: String,
        targetEntryId: String,
        baseRevision: String,
        baseContentHash: String,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        summary: String,
        idempotencyKey: String = "",
    ): JournalAgentDraft {
        require(targetEntryId.isNotBlank()) { "Target entry is required." }
        require(baseRevision.isNotBlank()) { "Base revision is required." }
        require(baseContentHash.isNotBlank()) {
            "Base content hash is required."
        }
        return create(
            kind = "edit",
            clientId = clientId,
            clientName = clientName,
            targetEntryId = targetEntryId,
            baseRevision = baseRevision,
            baseContentHash = baseContentHash,
            title = title,
            contentMarkdown = contentMarkdown,
            tags = tags,
            summary = summary,
            localDate = "",
            idempotencyKey = idempotencyKey,
        )
    }

    fun list(limit: Int = 40): List<JournalAgentDraft> =
        synchronized(lock) {
            readDrafts()
                .filter {
                    it.optString("status", "draft") != "discarded"
                }
                .take(limit.coerceIn(1, MAX_DRAFTS))
                .map(::toDraft)
        }

    fun listForClient(
        clientId: String,
        limit: Int = 40,
    ): List<JournalAgentDraft> =
        list(limit).filter {
            it.clientId == clientId && it.status == "draft"
        }

    fun get(id: String): JournalAgentDraft? = synchronized(lock) {
        readDrafts().firstOrNull { it.optString("id") == id }
            ?.let(::toDraft)
    }

    fun getForClient(
        id: String,
        clientId: String,
    ): JournalAgentDraft? =
        get(id)?.takeIf {
            it.clientId == clientId && it.status == "draft"
        }

    fun markApplied(
        id: String,
        appliedEntryId: String,
        appliedClientEntryId: String,
        undo: JSONObject,
    ): JournalAgentDraft? = synchronized(lock) {
        val drafts = readDrafts().toMutableList()
        val draft = drafts.firstOrNull {
            it.optString("id") == id &&
                it.optString("status", "draft") == "draft"
        } ?: return null
        draft.put("status", "applied")
        draft.put("appliedEntryId", appliedEntryId)
        draft.put("appliedClientEntryId", appliedClientEntryId)
        draft.put("appliedAt", clock().toString())
        draft.put("undo", JSONObject(undo.toString()))
        write(drafts)
        toDraft(draft)
    }

    fun peekUndo(id: String): JSONObject? = synchronized(lock) {
        readDrafts().firstOrNull {
            it.optString("id") == id &&
                it.optString("status") == "applied"
        }?.optJSONObject("undo")?.let {
            JSONObject(it.toString())
        }
    }

    fun markUndone(id: String): JournalAgentDraft? = synchronized(lock) {
        val drafts = readDrafts().toMutableList()
        val draft = drafts.firstOrNull {
            it.optString("id") == id &&
                it.optString("status") == "applied"
        } ?: return null
        draft.put("status", "undone")
        draft.put("undoneAt", clock().toString())
        draft.remove("undo")
        write(drafts)
        toDraft(draft)
    }

    fun discard(id: String): JournalAgentDraft? = synchronized(lock) {
        val drafts = readDrafts().toMutableList()
        val draft = drafts.firstOrNull {
            it.optString("id") == id &&
                it.optString("status", "draft") == "draft"
        } ?: return null
        draft.put("status", "discarded")
        draft.put("discardedAt", clock().toString())
        write(drafts)
        toDraft(draft)
    }

    fun mergeFrom(sourceFile: File): Int = synchronized(lock) {
        if (!sourceFile.isFile) return 0
        val source = runCatching {
            val root = JSONObject(sourceFile.readText(Charsets.UTF_8))
            root.optJSONArray("drafts")
                ?: throw IllegalArgumentException(
                    "Agent draft backup has no drafts.",
                )
        }.getOrElse {
            throw IllegalArgumentException(
                "Agent draft backup is invalid.",
                it,
            )
        }
        val drafts = readDrafts().toMutableList()
        var merged = 0
        for (index in 0 until source.length()) {
            val incoming = source.optJSONObject(index) ?: continue
            val id = incoming.optString("id").trim()
            if (id.isBlank()) continue
            val existingIndex = drafts.indexOfFirst {
                it.optString("id") == id
            }
            if (
                existingIndex >= 0 &&
                draftTimestamp(drafts[existingIndex]) >=
                draftTimestamp(incoming)
            ) {
                continue
            }
            if (existingIndex >= 0) {
                drafts[existingIndex] = JSONObject(incoming.toString())
            } else {
                drafts += JSONObject(incoming.toString())
            }
            merged += 1
        }
        if (merged > 0) {
            drafts.sortByDescending(::draftTimestamp)
            if (drafts.size > MAX_DRAFTS) {
                drafts.subList(MAX_DRAFTS, drafts.size).clear()
            }
            write(drafts)
        }
        merged
    }

    private fun create(
        kind: String,
        clientId: String,
        clientName: String,
        targetEntryId: String,
        baseRevision: String,
        baseContentHash: String,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        summary: String,
        localDate: String,
        idempotencyKey: String = "",
    ): JournalAgentDraft = synchronized(lock) {
        require(clientId.isNotBlank()) { "Client ID is required." }
        val body = contentMarkdown.trimEnd()
        require(body.isNotBlank()) { "Draft content is required." }
        val drafts = readDrafts().toMutableList()
        if (idempotencyKey.isNotBlank()) {
            drafts.firstOrNull {
                it.optString("idempotencyKey") == idempotencyKey &&
                    it.optString("clientId") == clientId &&
                    it.optString("kind") == kind
            }?.let {
                val existing = toDraft(it)
                if (
                    !sameRequest(
                        existing,
                        targetEntryId,
                        baseRevision,
                        baseContentHash,
                        title.trim().take(240),
                        body.take(MAX_CONTENT_CHARS),
                        tags,
                        summary.trim().take(1_000),
                        localDate,
                    )
                ) {
                    throw IllegalArgumentException(
                        "IDEMPOTENCY_KEY_REUSED: this key already " +
                            "belongs to a different draft request.",
                    )
                }
                return@synchronized existing.copy(
                    idempotentReplay = true,
                )
            }
        }
        val draft = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("kind", kind)
            .put("status", "draft")
            .put("clientId", clientId)
            .put("clientName", clientName.take(80))
            .put("targetEntryId", targetEntryId)
            .put("baseRevision", baseRevision)
            .put("baseContentHash", baseContentHash)
            .put("title", title.trim().take(240))
            .put("contentMarkdown", body.take(MAX_CONTENT_CHARS))
            .put(
                "tags",
                JSONArray(
                    tags.map { it.trim().removePrefix("#") }
                        .filter(String::isNotBlank)
                        .distinct()
                        .take(30),
                ),
            )
            .put("summary", summary.trim().take(1_000))
            .put("localDate", localDate)
            .put("createdAt", clock().toString())
            .put("idempotencyKey", idempotencyKey)
        drafts.add(0, draft)
        if (drafts.size > MAX_DRAFTS) {
            drafts.subList(MAX_DRAFTS, drafts.size).clear()
        }
        write(drafts)
        toDraft(draft)
    }

    private fun readDrafts(): List<JSONObject> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val source = root.optJSONArray("drafts") ?: JSONArray()
            buildList {
                for (index in 0 until source.length()) {
                    source.optJSONObject(index)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(drafts: List<JSONObject>) {
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("version", 1)
            .put("drafts", JSONArray(drafts))
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(root.toString(), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }

    private fun toDraft(value: JSONObject): JournalAgentDraft {
        val tags = value.optJSONArray("tags") ?: JSONArray()
        return JournalAgentDraft(
            id = value.optString("id"),
            kind = value.optString("kind"),
            status = value.optString("status", "draft"),
            clientId = value.optString("clientId"),
            clientName = value.optString("clientName"),
            targetEntryId = value.optString("targetEntryId"),
            baseRevision = value.optString("baseRevision"),
            baseContentHash = value.optString("baseContentHash"),
            title = value.optString("title"),
            contentMarkdown = value.optString("contentMarkdown"),
            tags = buildList {
                for (index in 0 until tags.length()) {
                    tags.optString(index)
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            },
            summary = value.optString("summary"),
            localDate = value.optString("localDate"),
            createdAt = value.optString("createdAt"),
            appliedEntryId = value.optString("appliedEntryId"),
            appliedClientEntryId = value.optString(
                "appliedClientEntryId",
            ),
            appliedAt = (value.opt("appliedAt") as? String)
                ?.takeIf(String::isNotBlank),
            idempotencyKey = value.optString("idempotencyKey"),
        )
    }

    private fun sameRequest(
        existing: JournalAgentDraft,
        targetEntryId: String,
        baseRevision: String,
        baseContentHash: String,
        title: String,
        contentMarkdown: String,
        tags: List<String>,
        summary: String,
        localDate: String,
    ): Boolean {
        val normalizedTags = tags.map {
            it.trim().removePrefix("#")
        }.filter(String::isNotBlank).distinct().take(30)
        return existing.targetEntryId == targetEntryId &&
            existing.baseRevision == baseRevision &&
            existing.baseContentHash == baseContentHash &&
            existing.title == title &&
            existing.contentMarkdown == contentMarkdown &&
            existing.tags == normalizedTags &&
            existing.summary == summary &&
            existing.localDate == localDate
    }

    private fun draftTimestamp(value: JSONObject): Long {
        val timestamp = listOf(
            value.optString("updatedAt"),
            value.optString("undoneAt"),
            value.optString("discardedAt"),
            value.optString("appliedAt"),
            value.optString("createdAt"),
        ).firstOrNull(String::isNotBlank) ?: return 0L
        return runCatching {
            Instant.parse(timestamp).toEpochMilli()
        }.getOrDefault(0L)
    }

    companion object {
        private const val MAX_DRAFTS = 200
        private const val MAX_CONTENT_CHARS = 200_000
        private val locks = ConcurrentHashMap<String, Any>()
    }
}
