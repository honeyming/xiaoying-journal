package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalWritingPromptStore(private val file: File) {
    private val lock = Any()

    fun load(): String = synchronized(lock) {
        if (!file.isFile) return ""
        runCatching { file.readText(Charsets.UTF_8) }
            .getOrDefault("")
            .take(MAX_BYTES)
    }

    fun save(raw: String): String {
        val normalized = runCatching {
            normalize(raw)
        }.getOrElse {
            throw IllegalArgumentException(
                it.message ?: "Invalid writing prompt pack.",
                it,
            )
        }
        require(normalized.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) {
            "Writing prompt pack is too large."
        }
        synchronized(lock) {
            file.parentFile?.mkdirs()
            val temporary = File(
                file.parentFile,
                file.name + "." + UUID.randomUUID() + ".part",
            )
            FileOutputStream(temporary).use {
                it.write(normalized.toByteArray(Charsets.UTF_8))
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
        return normalized
    }

    fun reset() {
        synchronized(lock) {
            if (file.exists()) file.delete()
        }
    }

    private fun normalize(raw: String): String {
        val source = JSONObject(raw)
        val input = source.optJSONArray("prompts")
            ?: throw IllegalArgumentException("Prompt pack needs a prompts array.")
        require(input.length() <= MAX_PROMPTS) {
            "Prompt pack supports at most $MAX_PROMPTS prompts."
        }
        val prompts = JSONArray()
        for (index in 0 until input.length()) {
            val item = input.optJSONObject(index) ?: continue
            val text = item.optString("text").trim()
            if (text.isEmpty()) continue
            require(text.length <= MAX_PROMPT_CHARS) {
                "Each prompt must be $MAX_PROMPT_CHARS characters or fewer."
            }
            val requestedId = item.optString("id").trim()
            val id = requestedId.takeIf(SAFE_ID::matches)
                ?: "prompt-${UUID.randomUUID()}"
            prompts.put(
                JSONObject()
                    .put("id", id)
                    .put("text", text),
            )
        }
        return JSONObject()
            .put("version", 1)
            .put("prompts", prompts)
            .toString()
    }

    companion object {
        const val MAX_BYTES = 64 * 1024
        const val MAX_PROMPTS = 24
        const val MAX_PROMPT_CHARS = 240
        private val SAFE_ID = Regex("""[A-Za-z0-9_-]{1,80}""")
    }
}
