package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject

class JournalSearchIndexStore(
    private val file: File,
) {
    private val lock = Any()

    fun put(
        attachmentId: String,
        fileName: String,
        byteSize: Long,
        text: String,
        source: String,
    ) {
        if (attachmentId.isBlank()) return
        synchronized(lock) {
            val payload = read()
            payload.put(
                attachmentId,
                JSONObject()
                    .put("file_name", fileName)
                    .put("byte_size", byteSize)
                    .put("text", text.take(MAX_TEXT_CHARS))
                    .put("source", source)
                    .put("updated_at", System.currentTimeMillis()),
            )
            write(payload)
        }
    }

    fun current(
        attachmentId: String,
        fileName: String,
        byteSize: Long,
    ): JSONObject? = synchronized(lock) {
        currentIn(read(), attachmentId, fileName, byteSize)
    }

    fun apply(timeline: JSONObject): JSONObject {
        val payload = synchronized(lock) { read() }
        val items = timeline.optJSONArray("items") ?: return timeline
        for (itemIndex in 0 until items.length()) {
            val attachments = items
                .optJSONObject(itemIndex)
                ?.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                val entry = currentIn(
                    payload,
                    attachment.optString("id"),
                    attachment.optString("file_name"),
                    attachment.optLong("byte_size", 0L),
                ) ?: continue
                attachment.put("extracted_text", entry.optString("text"))
                attachment.put("extracted_source", entry.optString("source"))
            }
        }
        return timeline
    }

    private fun currentIn(
        payload: JSONObject,
        attachmentId: String,
        fileName: String,
        byteSize: Long,
    ): JSONObject? {
        if (attachmentId.isBlank()) return null
        val value = payload.optJSONObject(attachmentId) ?: return null
        if (value.optString("file_name") != fileName) return null
        val indexedSize = value.optLong("byte_size", 0L)
        if (
            byteSize > 0L &&
            indexedSize > 0L &&
            indexedSize != byteSize
        ) return null
        return value
    }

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
            "Could not save the local search index."
        }
    }

    companion object {
        private const val MAX_TEXT_CHARS = 30_000
    }
}
