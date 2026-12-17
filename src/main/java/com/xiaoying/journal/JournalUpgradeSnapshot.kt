package com.xiaoying.journal

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.time.Instant
import org.json.JSONObject

object JournalUpgradeSnapshot {
    private const val DIRECTORY = "upgrade-checkpoints"
    private const val KEEP_CHECKPOINTS = 3

    data class Checkpoint(
        val file: File,
        val fromVersion: String,
        val toVersion: String,
    )

    fun capture(
        context: Context,
        fromVersion: String,
        toVersion: String,
    ): Checkpoint? {
        if (fromVersion.isBlank() || toVersion.isBlank()) return null
        checkpointDatabase(context)
        JournalBackupAssets.buildBeforeMigrations(context).use { assets ->
            if (assets.entries.isEmpty()) return null
            val directory = File(context.filesDir, DIRECTORY).apply {
                mkdirs()
            }
            val target = File(
                directory,
                checkpointFileName(fromVersion, toVersion),
            )
            if (
                target.isFile &&
                runCatching {
                    JournalBackupArchive.verify(target)
                }.isSuccess
            ) {
                return Checkpoint(target, fromVersion, toVersion)
            }
            val temporary = File(
                context.cacheDir,
                "xiaoying-upgrade-${System.nanoTime()}.zip",
            )
            try {
                val manifest = JSONObject()
                    .put("format", "xiaoying-journal-backup-v1")
                    .put("created_at", Instant.now().toString())
                    .put("source", "pre-migration-upgrade-checkpoint")
                    .put("from_version", fromVersion)
                    .put("to_version", toVersion)
                    .put("files", assets.entries.size)
                JournalBackupArchive.write(
                    output = temporary,
                    entries = assets.entries,
                    manifest = manifest,
                )
                JournalBackupArchive.verify(temporary)
                if (target.exists() && !target.delete()) return null
                if (!temporary.renameTo(target)) {
                    temporary.copyTo(target, overwrite = true)
                    temporary.delete()
                }
                prune(directory)
                return Checkpoint(target, fromVersion, toVersion)
            } finally {
                temporary.delete()
            }
        }
    }

    fun latest(context: Context): File? {
        return latestIn(File(context.filesDir, DIRECTORY))
    }

    internal fun latestIn(directory: File): File? {
        if (!directory.isDirectory) return null
        return directory.listFiles()
            .orEmpty()
            .filter {
                it.isFile &&
                    it.extension == "zip" &&
                    runCatching {
                        JournalBackupArchive.verify(it)
                    }.isSuccess
            }
            .maxByOrNull(File::lastModified)
    }

    fun shouldCapture(
        lastVersion: String,
        currentVersion: String,
    ): Boolean =
        lastVersion.isNotBlank() &&
            currentVersion.isNotBlank() &&
            lastVersion != currentVersion

    internal fun checkpointFileName(
        fromVersion: String,
        toVersion: String,
    ): String =
        "pre-upgrade-${versionToken(fromVersion)}-" +
            "to-${versionToken(toVersion)}.zip"

    private fun checkpointDatabase(context: Context) {
        val database = context.getDatabasePath(
            "journal-outbox.sqlite3",
        )
        if (!database.isFile || database.length() <= 0L) return
        runCatching {
            SQLiteDatabase.openDatabase(
                database.path,
                null,
                SQLiteDatabase.OPEN_READWRITE,
            ).use { opened ->
                opened.rawQuery(
                    "PRAGMA wal_checkpoint(FULL)",
                    null,
                ).use { cursor ->
                    cursor.moveToFirst()
                }
            }
        }
    }

    private fun prune(directory: File) {
        directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension == "zip" }
            .sortedByDescending(File::lastModified)
            .drop(KEEP_CHECKPOINTS)
            .forEach(File::delete)
    }

    private fun versionToken(value: String): String =
        value.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "unknown" }
            .take(64)
}
