package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalMoodCheckinStore(
    private val file: File,
) {
    private val lock = Any()

    fun list(limit: Int = 2000): JSONArray {
        val payload = synchronized(lock) { read() }
        val items = payload.optJSONArray("items") ?: JSONArray()
        val sorted = buildList {
            for (index in 0 until items.length()) {
                items.optJSONObject(index)?.let { add(JSONObject(it.toString())) }
            }
        }.sortedWith(
            compareByDescending<JSONObject> {
                it.optLong("recorded_at_ms", 0L)
            }.thenByDescending { it.optString("created_at_ms") },
        ).take(limit.coerceIn(1, 5000))
        return JSONArray().apply {
            sorted.forEach(::put)
        }
    }

    fun save(input: JSONObject): JSONObject {
        val now = System.currentTimeMillis()
        val value = input.optInt("value", Int.MIN_VALUE)
        require(value in -5..5) { "Mood value must be between -5 and 5." }
        val localDate = input.optString("local_date").trim()
        require(LOCAL_DATE.matches(localDate)) {
            "Mood check-in date is invalid."
        }
        val localTime = input.optString("local_time").trim()
        require(LOCAL_TIME.matches(localTime)) {
            "Mood check-in time is invalid."
        }
        val slot = input.optString("slot").trim()
        require(slot in SLOTS) { "Mood check-in slot is invalid." }
        val recordedAt = input.optLong("recorded_at_ms", now)
            .takeIf { it > 0L }
            ?: now
        val source = input.optString("source").trim()
            .takeIf { it in SOURCES }
            ?: "now"
        val id = input.optString("id").trim()
            .ifBlank { "mood-${UUID.randomUUID()}" }
            .take(120)
        val note = input.optString("note").trim().take(160)
        val entryId = input.optString("entry_id").trim().take(120)
        return synchronized(lock) {
            val payload = read()
            val items = payload.optJSONArray("items") ?: JSONArray()
            var existingIndex = -1
            var existing: JSONObject? = null
            for (index in 0 until items.length()) {
                val candidate = items.optJSONObject(index) ?: continue
                if (candidate.optString("id") == id) {
                    existingIndex = index
                    existing = candidate
                    break
                }
            }
            val stored = JSONObject()
                .put("id", id)
                .put("value", value)
                .put("local_date", localDate)
                .put("local_time", localTime)
                .put("slot", slot)
                .put("note", note)
                .put("source", source)
                .put("entry_id", entryId)
                .put("recorded_at_ms", recordedAt)
                .put(
                    "created_at_ms",
                    existing?.optLong("created_at_ms", now) ?: now,
                )
                .put("updated_at_ms", now)
            if (existingIndex >= 0) {
                items.put(existingIndex, stored)
            } else {
                items.put(stored)
            }
            payload.put("version", SCHEMA_VERSION)
            payload.put("items", items)
            write(payload)
            JSONObject(stored.toString())
        }
    }

    fun delete(id: String): Boolean {
        val clean = id.trim()
        if (clean.isBlank()) return false
        return synchronized(lock) {
            val payload = read()
            val items = payload.optJSONArray("items") ?: JSONArray()
            val kept = JSONArray()
            var removed = false
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                if (item.optString("id") == clean) {
                    removed = true
                } else {
                    kept.put(item)
                }
            }
            if (removed) {
                payload.put("version", SCHEMA_VERSION)
                payload.put("items", kept)
                write(payload)
            }
            removed
        }
    }

    fun mergeFrom(source: File): Int {
        if (!source.isFile || source.length() <= 0L) return 0
        val incoming = runCatching {
            JSONObject(source.readText(Charsets.UTF_8))
        }.getOrNull() ?: return 0
        val incomingItems = incoming.optJSONArray("items")
            ?: return 0
        var added = 0
        synchronized(lock) {
            val payload = read()
            val items = payload.optJSONArray("items") ?: JSONArray()
            val existingIds = buildSet {
                for (index in 0 until items.length()) {
                    val id = items.optJSONObject(index)
                        ?.optString("id")
                        .orEmpty()
                    if (id.isNotBlank()) add(id)
                }
            }
            for (index in 0 until incomingItems.length()) {
                val item = incomingItems.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                if (id.isBlank() || id in existingIds) continue
                items.put(JSONObject(item.toString()))
                added += 1
            }
            if (added > 0) {
                payload.put("version", SCHEMA_VERSION)
                payload.put("items", items)
                write(payload)
            }
        }
        return added
    }

    private fun read(): JSONObject {
        if (!file.isFile) {
            return JSONObject()
                .put("version", SCHEMA_VERSION)
                .put("items", JSONArray())
        }
        return runCatching {
            val parsed = JSONObject(file.readText(Charsets.UTF_8))
            if (!parsed.has("items") || parsed.optJSONArray("items") == null) {
                parsed.put("items", JSONArray())
            }
            parsed
        }.getOrElse {
            JSONObject()
                .put("version", SCHEMA_VERSION)
                .put("items", JSONArray())
        }
    }

    private fun write(payload: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".part")
        FileOutputStream(temporary).use {
            it.write(payload.toString().toByteArray(Charsets.UTF_8))
        }
        if (file.exists()) file.delete()
        check(temporary.renameTo(file)) {
            "Could not save mood check-ins."
        }
    }

    companion object {
        private const val SCHEMA_VERSION = 1
        private val LOCAL_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
        private val LOCAL_TIME = Regex("""\d{2}:\d{2}""")
        private val SLOTS = setOf(
            "morning",
            "noon",
            "afternoon",
            "evening",
            "bedtime",
        )
        private val SOURCES = setOf("now", "backfill", "shortcut")
    }
}
