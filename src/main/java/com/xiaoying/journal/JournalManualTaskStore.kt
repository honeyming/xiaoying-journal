package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalManualTaskStore(
    private val file: File,
) {
    private val lock = Any()

    fun setMarked(entryId: String, marked: Boolean) {
        if (entryId.isBlank()) return
        synchronized(lock) {
            val payload = read()
            val key = taskKey(entryId)
            if (!marked) {
                payload.remove(key)
            } else {
                val state = payload.optJSONObject(key) ?: JSONObject()
                    .put("created_at", Instant.now().toString())
                    .put("done", false)
                    .put("completed_at", "")
                payload.put(
                    key,
                    state
                        .put("entry_id", entryId)
                        .put("marked", true),
                )
            }
            write(payload)
        }
    }

    fun isMarked(entryId: String): Boolean =
        synchronized(lock) {
            read().optJSONObject(taskKey(entryId))
                ?.optBoolean("marked", false) == true
        }

    fun setDone(entryId: String, done: Boolean) {
        if (entryId.isBlank()) return
        synchronized(lock) {
            val payload = read()
            val key = taskKey(entryId)
            val state = payload.optJSONObject(key) ?: return
            state
                .put("done", done)
                .put(
                    "completed_at",
                    if (done) Instant.now().toString() else "",
                )
            payload.put(key, state)
            write(payload)
        }
    }

    fun setDoneByKey(key: String, done: Boolean) {
        if (key.isBlank()) return
        synchronized(lock) {
            val payload = read()
            val state = payload.optJSONObject(key) ?: return
            state
                .put("done", done)
                .put(
                    "completed_at",
                    if (done) Instant.now().toString() else "",
                )
            payload.put(key, state)
            write(payload)
        }
    }

    fun removeByKey(key: String) {
        if (key.isBlank()) return
        synchronized(lock) {
            val payload = read()
            payload.remove(key)
            write(payload)
        }
    }

    fun taskState(key: String): JSONObject? = synchronized(lock) {
        read().optJSONObject(key)?.let {
            JSONObject(it.toString())
        }
    }

    fun restoreTask(key: String, state: JSONObject) {
        if (key.isBlank()) return
        synchronized(lock) {
            val payload = read()
            payload.put(key, JSONObject(state.toString()))
            write(payload)
        }
    }

    fun addStandaloneTask(
        title: String,
        dueAt: String,
        sourceRunId: String,
    ): JSONObject {
        val cleanTitle = title.trim().take(300)
        require(cleanTitle.isNotBlank()) { "Task title is required." }
        val key = "standalone:${UUID.randomUUID()}"
        val state = JSONObject()
            .put("kind", "standalone")
            .put("title", cleanTitle)
            .put("due_at", dueAt.trim().take(80))
            .put("source_run_id", sourceRunId.trim().take(120))
            .put("created_at", Instant.now().toString())
            .put("done", false)
            .put("completed_at", "")
        synchronized(lock) {
            val payload = read()
            payload.put(key, state)
            write(payload)
        }
        return standaloneTask(key, state)
    }

    fun decorate(timeline: JSONObject): JSONObject {
        val payload = synchronized(lock) { read() }
        val items = timeline.optJSONArray("items") ?: return timeline
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            val state = payload.optJSONObject(
                taskKey(entry.optString("id")),
            )
            if (state?.optBoolean("marked", false) == true) {
                entry
                    .put("is_task", true)
                    .put("task_done", state.optBoolean("done", false))
            }
        }
        return timeline
    }

    fun tasks(timeline: JSONObject): JSONArray {
        val payload = synchronized(lock) { read() }
        val entries = timeline.optJSONArray("items") ?: JSONArray()
        return JSONArray().apply {
            for (index in 0 until entries.length()) {
                val entry = entries.optJSONObject(index) ?: continue
                val entryId = entry.optString("id")
                val state = payload.optJSONObject(taskKey(entryId)) ?: continue
                if (!state.optBoolean("marked", false)) continue
                val text = entry.optString("body")
                    .ifBlank { entry.optString("transcript") }
                    .trim()
                val title = text.lineSequence()
                    .map(String::trim)
                    .firstOrNull(String::isNotBlank)
                    .orEmpty()
                    .take(300)
                    .ifBlank { "Journal task" }
                put(
                    JSONObject()
                        .put("key", taskKey(entryId))
                        .put("entry_id", entryId)
                        .put("kind", "manual")
                        .put("title", title)
                        .put("due_at", "")
                        .put("evidence", text.take(500))
                        .put("created_at", state.optString("created_at"))
                        .put("done", state.optBoolean("done", false))
                        .put(
                            "completed_at",
                            state.optString("completed_at"),
                        )
                        .put(
                            "citations",
                            JSONArray().put(
                                JSONObject()
                                    .put("entry_id", entryId)
                                    .put(
                                        "local_date",
                                        entry.optString("local_date"),
                                    )
                                    .put("excerpt", text.take(360)),
                            ),
                        ),
                )
            }
            val keys = payload.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!key.startsWith("standalone:")) continue
                val state = payload.optJSONObject(key) ?: continue
                put(standaloneTask(key, state))
            }
        }
    }

    fun mergeFrom(source: File) {
        if (!source.isFile || source.length() <= 0L) return
        val incoming = runCatching {
            JSONObject(source.readText(Charsets.UTF_8))
        }.getOrElse { return }
        synchronized(lock) {
            val payload = read()
            val keys = incoming.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!payload.has(key)) {
                    payload.put(
                        key,
                        JSONObject(incoming.getJSONObject(key).toString()),
                    )
                }
            }
            write(payload)
        }
    }

    private fun taskKey(entryId: String): String = "manual:$entryId"

    private fun standaloneTask(
        key: String,
        state: JSONObject,
    ): JSONObject = JSONObject()
        .put("key", key)
        .put("entry_id", "")
        .put("kind", "standalone")
        .put("title", state.optString("title").ifBlank { "Task" })
        .put("due_at", state.optString("due_at"))
        .put("evidence", "")
        .put("created_at", state.optString("created_at"))
        .put("done", state.optBoolean("done", false))
        .put("completed_at", state.optString("completed_at"))
        .put("source_run_id", state.optString("source_run_id"))
        .put("citations", JSONArray())

    private fun read(): JSONObject {
        if (!file.isFile) return JSONObject()
        return runCatching {
            JSONObject(file.readText(Charsets.UTF_8))
        }.getOrElse { JSONObject() }
    }

    private fun write(payload: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".part")
        FileOutputStream(temporary).use {
            it.write(payload.toString().toByteArray(Charsets.UTF_8))
        }
        if (file.exists()) file.delete()
        check(temporary.renameTo(file)) {
            "Could not save manual journal tasks."
        }
    }
}
