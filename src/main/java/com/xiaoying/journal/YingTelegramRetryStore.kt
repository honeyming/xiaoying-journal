package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class YingTelegramRetryStore(file: File) {
    private val file = file

    fun save(request: JSONObject): JSONObject {
        synchronized(LOCK) {
            file.parentFile?.mkdirs()
            val payload = JSONObject()
                .put("version", 1)
                .put("createdAt", System.currentTimeMillis())
                .put("request", JSONObject(request.toString()))
            val temporary = File(file.parentFile, file.name + ".tmp")
            temporary.writeText(payload.toString())
            if (!temporary.renameTo(file)) {
                file.writeText(temporary.readText())
                temporary.delete()
            }
            return payload
        }
    }

    fun load(): JSONObject? = synchronized(LOCK) {
        if (!file.isFile) return null
        val payload = runCatching {
            JSONObject(file.readText())
        }.getOrNull() ?: return null
        val createdAt = payload.optLong("createdAt", 0L)
        if (System.currentTimeMillis() - createdAt > MAX_AGE_MS) {
            file.delete()
            return null
        }
        payload.optJSONObject("request")
    }

    fun attachmentPaths(): List<String> {
        val request = load() ?: return emptyList()
        val attachments = request.optJSONArray("attachments") ?: JSONArray()
        return buildList {
            for (index in 0 until attachments.length()) {
                attachments.optJSONObject(index)
                    ?.optString("path")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    fun clear() {
        synchronized(LOCK) {
            file.delete()
        }
    }

    companion object {
        private val LOCK = Any()
        private const val MAX_AGE_MS = 60L * 60L * 1_000L
    }
}
