package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

class JournalCustomCssStore(private val file: File) {
    private val lock = Any()

    fun load(): String = synchronized(lock) {
        if (!file.isFile) return ""
        runCatching { file.readText(Charsets.UTF_8) }
            .getOrDefault("")
            .take(MAX_BYTES)
    }

    fun save(css: String): String {
        val normalized = css.trim()
        require(
            normalized.toByteArray(Charsets.UTF_8).size <= MAX_BYTES,
        ) {
            "Custom CSS is larger than ${MAX_BYTES / 1024} KB."
        }
        require(!IMPORT_PATTERN.containsMatchIn(normalized)) {
            "Custom CSS cannot import external stylesheets."
        }
        require(!FORBIDDEN_PATTERN.containsMatchIn(normalized)) {
            "Custom CSS contains an unsupported rule."
        }
        synchronized(lock) {
            if (normalized.isEmpty()) {
                reset()
                return ""
            }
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
            return normalized
        }
    }

    fun reset() {
        synchronized(lock) {
            if (file.exists()) file.delete()
        }
    }

    companion object {
        const val MAX_BYTES = 256 * 1024
        private val IMPORT_PATTERN =
            Regex("""@import\b""", RegexOption.IGNORE_CASE)
        private val FORBIDDEN_PATTERN =
            Regex("""expression\s*\(|</style""", RegexOption.IGNORE_CASE)
    }
}
