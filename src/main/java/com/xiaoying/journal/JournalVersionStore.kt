package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalVersionStore(
    private val file: File,
) {
    private val lock = Any()

    fun snapshot(
        entry: JSONObject,
        now: Long = System.currentTimeMillis(),
    ): Boolean = synchronized(lock) {
        val key = entryKey(entry) ?: return false
        val body = entry.optString("body").trim()
        val transcript = entry.optString("transcript").trim()
        if (body.isBlank() && transcript.isBlank()) return false
        val payload = read()
        val versions = payload.optJSONArray(key) ?: JSONArray()
        val head = versions.optJSONObject(0)
        if (
            head != null &&
            head.optString("body") == body &&
            head.optString("transcript") == transcript &&
            head.optJSONArray("tags")?.toString() ==
                entry.optJSONArray("tags")?.toString()
        ) return false
        val next = JSONArray()
        next.put(
            JSONObject()
                .put("id", UUID.randomUUID().toString())
                .put("captured_at", Instant.ofEpochMilli(now).toString())
                .put("body", body)
                .put("transcript", transcript)
                .put("tags", copyTags(entry))
                .put("edited_at", entry.optString("edited_at"))
                .put("source_revision", entry.optString("markdown_revision")),
        )
        val limit = minOf(versions.length(), MAX_VERSIONS - 1)
        for (index in 0 until limit) {
            versions.optJSONObject(index)?.let { next.put(it) }
        }
        payload.put(key, next)
        write(payload)
        true
    }

    fun list(entry: JSONObject): JSONArray = synchronized(lock) {
        val key = entryKey(entry) ?: return JSONArray()
        JSONArray(read().optJSONArray(key)?.toString() ?: "[]")
    }

    fun find(entry: JSONObject, versionId: String): JSONObject? =
        synchronized(lock) {
            val values = list(entry)
            for (index in 0 until values.length()) {
                val version = values.optJSONObject(index) ?: continue
                if (version.optString("id") == versionId) return version
            }
            null
        }

    fun remove(entry: JSONObject) {
        synchronized(lock) {
            val key = entryKey(entry) ?: return
            val payload = read()
            if (payload.has(key)) {
                payload.remove(key)
                write(payload)
            }
        }
    }

    fun listForMediaReference(): List<Pair<String, String>> =
        synchronized(lock) {
            val payload = read()
            buildList {
                val entryKeys = payload.keys()
                while (entryKeys.hasNext()) {
                    val entryKey = entryKeys.next()
                    val versions = payload.optJSONArray(entryKey)
                        ?: continue
                    for (index in 0 until versions.length()) {
                        val version = versions.optJSONObject(index)
                            ?: continue
                        val versionId = version.optString("id")
                            .takeIf(String::isNotBlank)
                            ?: continue
                        val body = version.optString("body") +
                            "\n" +
                            version.optString("transcript")
                        if (body.isBlank()) continue
                        add("$entryKey#$versionId" to body)
                    }
                }
            }
        }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = read()
            val incoming = read(source)
            val keys = incoming.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val existing = current.optJSONArray(key) ?: JSONArray()
                val seen = buildSet {
                    for (index in 0 until existing.length()) {
                        existing.optJSONObject(index)
                            ?.optString("id")
                            ?.takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
                val merged = JSONArray(existing.toString())
                val additions = incoming.optJSONArray(key) ?: JSONArray()
                for (index in 0 until additions.length()) {
                    val version = additions.optJSONObject(index) ?: continue
                    val id = version.optString("id")
                    if (id.isBlank() || id in seen) continue
                    if (merged.length() >= MAX_VERSIONS) break
                    merged.put(JSONObject(version.toString()))
                }
                current.put(key, merged)
            }
            write(current)
        }
    }

    private fun copyTags(entry: JSONObject): JSONArray {
        val source = entry.optJSONArray("tags") ?: return JSONArray()
        return JSONArray().apply {
            for (index in 0 until source.length()) {
                put(source.optString(index))
            }
        }
    }

    private fun entryKey(entry: JSONObject): String? =
        entry.optString("client_entry_id")
            .ifBlank { entry.optString("id") }
            .takeIf(String::isNotBlank)

    private fun read(): JSONObject = read(file)

    private fun read(source: File): JSONObject {
        if (!source.isFile) return JSONObject()
        return runCatching {
            JSONObject(source.readText(Charsets.UTF_8))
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
            "Could not save journal version history."
        }
    }

    companion object {
        private const val MAX_VERSIONS = 20
    }
}
