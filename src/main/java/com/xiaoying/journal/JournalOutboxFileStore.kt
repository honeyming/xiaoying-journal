package com.xiaoying.journal

import java.io.File
import java.io.IOException

class JournalOutboxFileStore(
    private val root: File,
) {
    init {
        root.mkdirs()
    }

    fun persist(
        itemId: String,
        files: List<OutboxFile>,
    ): List<OutboxFile> {
        if (files.isEmpty()) return files
        val folder = File(root, safeName(itemId)).apply { mkdirs() }
        val uniqueFiles = files.distinctBy { source ->
            runCatching {
                File(source.path).canonicalPath
            }.getOrElse {
                File(source.path).absolutePath
            }
        }
        return uniqueFiles.mapIndexed { index, source ->
            val sourceFile = File(source.path)
            if (isPersistent(sourceFile)) {
                return@mapIndexed source
            }
            if (!sourceFile.isFile || sourceFile.length() <= 0L) {
                throw IOException("Local attachment is unavailable")
            }
            val target = File(
                folder,
                "${index + 1}-${safeName(source.name)}",
            )
            val temporary = File(folder, target.name + ".part")
            sourceFile.inputStream().use { input ->
                temporary.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) {
                "Could not persist attachment"
            }
            source.copy(path = target.absolutePath)
        }
    }

    private fun isPersistent(file: File): Boolean =
        file.canonicalPath.startsWith(root.canonicalPath + File.separator)

    private fun safeName(value: String): String =
        value
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(96)
            .ifBlank { "attachment" }
}
