package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalEditorDraftStore(private val file: File) {
    private val lock = Any()

    fun save(
        draftId: String,
        entryId: String,
        body: String,
        tags: List<String>,
        expectedRevision: String,
        mode: String,
        draftFilesJson: String,
        themeId: String = "sakura-paper",
        html: String = "",
        bodyDocument: JSONObject? = null,
        editor: String = "v2",
        clientEntryId: String = "",
        localPending: Boolean = false,
        title: String = "",
        themeCss: String = "",
        savedAtMillis: Long = System.currentTimeMillis(),
    ) {
        if (draftId.isBlank()) return
        synchronized(lock) {
            val root = readRoot()
            val discarded = root.optJSONObject("discardedDrafts")
                ?: JSONObject()
            if (
                savedAtMillis <= discarded.optLong(
                    draftId,
                    Long.MIN_VALUE,
                )
            ) {
                return
            }
            val drafts = root.optJSONObject("drafts") ?: JSONObject()
            val draft = JSONObject()
                .put("editor", editor.trim().ifBlank { "v2" })
                .put("draftId", draftId)
                .put("entryId", entryId)
                .put("clientEntryId", clientEntryId.take(120))
                .put("localPending", localPending)
                .put("title", title.take(500))
                .put("body", body.take(100_000))
                .put("html", html.take(1_000_000))
                .put("tags", JSONArray(tags))
                .put("expectedRevision", expectedRevision)
                .put(
                    "mode",
                    when (mode) {
                        "markdown", "preview" -> mode
                        else -> "edit"
                    },
                )
                .put(
                    "themeId",
                    themeId.trim().ifBlank { "sakura-paper" },
                )
                .put("themeCss", themeCss.take(200_000))
                .put(
                    "draftFiles",
                    runCatching { JSONArray(draftFilesJson) }
                        .getOrDefault(JSONArray()),
                )
                .put("updatedAt", Instant.now().toString())
            if (bodyDocument != null) {
                draft.put(
                    "document",
                    JSONObject(bodyDocument.toString()),
                )
            }
            drafts.put(draftId, draft)
            discarded.remove(draftId)
            writeRoot(
                root.put("version", 2)
                    .put("drafts", drafts)
                    .put("discardedDrafts", discarded),
            )
        }
    }

    fun load(draftId: String): JSONObject? = synchronized(lock) {
        readRoot().optJSONObject("drafts")
            ?.optJSONObject(draftId)
            ?.let { JSONObject(it.toString()) }
    }

    fun isDiscarded(draftId: String): Boolean = synchronized(lock) {
        if (draftId.isBlank()) return@synchronized false
        readRoot()
            .optJSONObject("discardedDrafts")
            ?.has(draftId) == true
    }

    fun list(limit: Int = 50): List<JSONObject> = synchronized(lock) {
        val drafts = readRoot().optJSONObject("drafts") ?: JSONObject()
        drafts.keys().asSequence()
            .mapNotNull { key ->
                drafts.optJSONObject(key)?.takeIf(::isMeaningful)
            }
            .sortedByDescending { it.optString("updatedAt") }
            .take(limit.coerceIn(1, MAX_LIST))
            .map(::summary)
            .toList()
    }

    fun trash(draftId: String): Boolean = synchronized(lock) {
        if (draftId.isBlank()) return@synchronized false
        val root = readRoot()
        val drafts = root.optJSONObject("drafts") ?: JSONObject()
        val draft = drafts.optJSONObject(draftId)
            ?: return@synchronized false
        val deleted = root.optJSONObject("deletedDrafts") ?: JSONObject()
        val discarded = root.optJSONObject("discardedDrafts")
            ?: JSONObject()
        val now = System.currentTimeMillis()
        discarded.put(draftId, now)
        pruneDiscarded(discarded, now)
        deleted.put(
            draftId,
            JSONObject(draft.toString())
                .put("deletedAt", Instant.now().toString()),
        )
        drafts.remove(draftId)
        val keys = deleted.keys().asSequence()
            .sortedByDescending { deleted.optJSONObject(it)?.optString("deletedAt") }
            .toList()
        keys.drop(MAX_DELETED_DRAFTS).forEach(deleted::remove)
        writeRoot(
            root.put("version", 2)
                .put("drafts", drafts)
                .put("deletedDrafts", deleted)
                .put("discardedDrafts", discarded),
        )
        true
    }

    fun trashAll(): List<String> = synchronized(lock) {
        val root = readRoot()
        val drafts = root.optJSONObject("drafts") ?: JSONObject()
        val ids = drafts.keys().asSequence().toList()
        if (ids.isEmpty()) return@synchronized emptyList()
        val deleted = root.optJSONObject("deletedDrafts") ?: JSONObject()
        val discarded = root.optJSONObject("discardedDrafts")
            ?: JSONObject()
        val deletedAt = Instant.now().toString()
        val discardedAt = System.currentTimeMillis()
        ids.forEach { draftId ->
            drafts.optJSONObject(draftId)?.let { draft ->
                discarded.put(draftId, discardedAt)
                deleted.put(
                    draftId,
                    JSONObject(draft.toString())
                        .put("deletedAt", deletedAt),
                )
                drafts.remove(draftId)
            }
        }
        val keys = deleted.keys().asSequence()
            .sortedByDescending {
                deleted.optJSONObject(it)?.optString("deletedAt")
            }
            .toList()
        keys.drop(MAX_DELETED_DRAFTS).forEach(deleted::remove)
        pruneDiscarded(discarded, discardedAt)
        writeRoot(
            root.put("version", 2)
                .put("drafts", drafts)
                .put("deletedDrafts", deleted)
                .put("discardedDrafts", discarded),
        )
        ids
    }

    fun restore(draftId: String): Boolean = synchronized(lock) {
        if (draftId.isBlank()) return@synchronized false
        val root = readRoot()
        val deleted = root.optJSONObject("deletedDrafts") ?: JSONObject()
        val discarded = root.optJSONObject("discardedDrafts")
            ?: JSONObject()
        val draft = deleted.optJSONObject(draftId)
            ?: return@synchronized false
        val drafts = root.optJSONObject("drafts") ?: JSONObject()
        drafts.put(
            draftId,
            JSONObject(draft.toString())
                .put("updatedAt", Instant.now().toString())
                .apply { remove("deletedAt") },
        )
        deleted.remove(draftId)
        discarded.remove(draftId)
        writeRoot(
            root.put("version", 2)
                .put("drafts", drafts)
                .put("deletedDrafts", deleted)
                .put("discardedDrafts", discarded),
        )
        true
    }

    fun remove(
        draftId: String,
        deletedAtMillis: Long = System.currentTimeMillis(),
    ) {
        if (draftId.isBlank()) return
        synchronized(lock) {
            val root = readRoot()
            val drafts = root.optJSONObject("drafts") ?: JSONObject()
            val discarded = root.optJSONObject("discardedDrafts")
                ?: JSONObject()
            drafts.remove(draftId)
            discarded.put(draftId, deletedAtMillis)
            pruneDiscarded(discarded, deletedAtMillis)
            writeRoot(
                root.put("version", 2)
                    .put("drafts", drafts)
                    .put("discardedDrafts", discarded),
            )
        }
    }

    fun mergeFrom(source: File) {
        if (!source.isFile || source.length() == 0L) return
        val incoming = runCatching {
            JSONObject(source.readText(Charsets.UTF_8))
                .optJSONObject("drafts")
        }.getOrNull() ?: return
        synchronized(lock) {
            val root = readRoot()
            val drafts = root.optJSONObject("drafts") ?: JSONObject()
            val keys = incoming.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!drafts.has(key)) {
                    drafts.put(
                        key,
                        JSONObject(incoming.getJSONObject(key).toString()),
                    )
                }
            }
            writeRoot(root.put("version", 2).put("drafts", drafts))
        }
    }

    private fun readRoot(): JSONObject {
        if (!file.isFile) {
            return JSONObject()
                .put("version", 2)
                .put("drafts", JSONObject())
                .put("deletedDrafts", JSONObject())
                .put("discardedDrafts", JSONObject())
        }
        return runCatching {
            JSONObject(file.readText(Charsets.UTF_8))
        }.getOrElse {
            JSONObject()
                .put("version", 2)
                .put("drafts", JSONObject())
                .put("deletedDrafts", JSONObject())
                .put("discardedDrafts", JSONObject())
        }
    }

    private fun pruneDiscarded(
        discarded: JSONObject,
        now: Long,
    ) {
        val cutoff = now - DISCARD_RETENTION_MS
        discarded.keys().asSequence().toList().forEach { key ->
            if (discarded.optLong(key, 0L) < cutoff) {
                discarded.remove(key)
            }
        }
        val remaining = discarded.keys().asSequence().toList()
        if (remaining.size <= MAX_DISCARDED_DRAFTS) return
        remaining.sortedBy { discarded.optLong(it, 0L) }
            .dropLast(MAX_DISCARDED_DRAFTS)
            .forEach(discarded::remove)
    }

    private fun isMeaningful(draft: JSONObject): Boolean {
        if (draft.optString("body").trim().isNotBlank()) return true
        if ((draft.optJSONArray("draftFiles")?.length() ?: 0) > 0) return true
        return draft.optString("html")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .trim()
            .isNotBlank()
    }

    private fun summary(draft: JSONObject): JSONObject {
        val body = draft.optString("body").trim()
        val preview = body
            .ifBlank {
                draft.optString("html")
                    .replace(Regex("<[^>]*>"), " ")
                    .replace("&nbsp;", " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            .ifBlank { draft.optString("title") }
            .take(180)
        return JSONObject()
            .put("draftId", draft.optString("draftId"))
            .put("entryId", draft.optString("entryId"))
            .put("title", draft.optString("title"))
            .put("preview", preview)
            .put("updatedAt", draft.optString("updatedAt"))
            .put("tags", draft.optJSONArray("tags") ?: JSONArray())
            .put(
                "fileCount",
                draft.optJSONArray("draftFiles")?.length() ?: 0,
            )
    }

    private fun writeRoot(root: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(
            file.parentFile,
            file.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(root.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    companion object {
        private const val MAX_LIST = 100
        private const val MAX_DELETED_DRAFTS = 20
        private const val MAX_DISCARDED_DRAFTS = 500
        private const val DISCARD_RETENTION_MS =
            7L * 24L * 60L * 60L * 1000L
    }
}
