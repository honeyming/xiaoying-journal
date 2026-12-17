package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class JournalRestoreCheckpoint private constructor(
    private val sourceRoot: File,
    private val snapshotRoot: File,
    private val databaseSnapshot: File,
    private val files: Set<String>,
    private val directories: Set<String>,
) : AutoCloseable {
    fun rollbackFiles() {
        sourceRoot.walkTopDown()
            .filter(File::isFile)
            .map { relative(it) }
            .filterNot(files::contains)
            .toList()
            .forEach { relative ->
                File(sourceRoot, relative).delete()
            }
        files.forEach { relative ->
            val source = File(snapshotRoot, "files/$relative")
            val target = File(sourceRoot, relative)
            target.parentFile?.mkdirs()
            if (target.exists()) target.delete()
            linkOrCopy(source, target)
        }
        sourceRoot.walkBottomUp()
            .filter(File::isDirectory)
            .filter { it != sourceRoot }
            .filter { relative(it) !in directories }
            .filter { it.listFiles().isNullOrEmpty() }
            .forEach(File::delete)
    }

    fun databaseSnapshot(): File = databaseSnapshot

    override fun close() {
        snapshotRoot.deleteRecursively()
    }

    companion object {
        fun capture(
            sourceRoot: File,
            databaseFile: File,
            snapshotRoot: File,
        ): JournalRestoreCheckpoint {
            require(sourceRoot.isDirectory) { "Live files directory is missing." }
            require(databaseFile.isFile) { "Live database is missing." }
            val source = sourceRoot.canonicalFile
            val snapshot = snapshotRoot.canonicalFile
            require(
                snapshot != source &&
                    !snapshot.path.startsWith(source.path + File.separator),
            ) { "Restore checkpoint must be outside the live files tree." }
            snapshotRoot.deleteRecursively()
            snapshotRoot.mkdirs()
            val files = linkedSetOf<String>()
            val directories = linkedSetOf<String>()
            sourceRoot.walkTopDown().forEach { item ->
                val relative = relativeTo(sourceRoot, item)
                if (item.isDirectory) {
                    directories += relative
                    File(snapshotRoot, "files/$relative").mkdirs()
                } else if (item.isFile) {
                    files += relative
                    val target = File(snapshotRoot, "files/$relative")
                    target.parentFile?.mkdirs()
                    linkOrCopy(item, target)
                }
            }
            val database = File(snapshotRoot, "database.snapshot")
            databaseFile.inputStream().use { input ->
                database.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            return JournalRestoreCheckpoint(
                sourceRoot = sourceRoot,
                snapshotRoot = snapshotRoot,
                databaseSnapshot = database,
                files = files,
                directories = directories,
            )
        }
    }

    private fun relative(file: File): String =
        file.relativeTo(sourceRoot).invariantSeparatorsPath
}

private fun linkOrCopy(source: File, target: File) {
    target.parentFile?.mkdirs()
    if (source.length() <= SMALL_FILE_COPY_BYTES) {
        Files.copy(
            source.toPath(),
            target.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
        )
        return
    }
    runCatching {
        Files.createLink(target.toPath(), source.toPath())
    }.onFailure {
        Files.copy(
            source.toPath(),
            target.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
        )
    }
}

private const val SMALL_FILE_COPY_BYTES = 4L * 1024L * 1024L

private fun relativeTo(root: File, file: File): String =
    file.relativeTo(root).invariantSeparatorsPath
