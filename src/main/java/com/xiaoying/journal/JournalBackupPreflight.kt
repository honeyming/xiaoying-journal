package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

object JournalBackupPreflight {
    private val JSON_STORES = mapOf(
        "files/journal-agent-drafts.json" to "Agent drafts",
        "files/journal-ai-conversations.json" to "AI conversations",
        "files/journal-appearance.json" to "appearance",
        "files/journal-calendar-events.json" to "calendar",
        "files/journal-capture-inbox.json" to "capture inbox",
        "files/journal-reference-cache.json" to "reference cache",
        "files/journal-editor-drafts.json" to "editor drafts",
        "files/journal-entry-versions.json" to "version history",
        "files/journal-local-entry-metadata.json" to "local metadata",
        "files/journal-manual-tasks.json" to "tasks",
        "files/journal-media-holds.json" to "media holds",
        "files/journal-post-metadata.json" to "post metadata",
        "files/journal-voice-transcripts.json" to
            "original voice transcripts",
        "files/journal-writing-prompts.json" to "writing prompts",
        "files/ying-runtime/mcp/index.json" to "MCP configuration",
        "files/ying-runtime/telegram/delegations.json" to
            "Agent task history",
        "files/ying-runtime/telegram/workflows.json" to
            "Agent workflows",
    )
    private val MEDIA_DIRECTORIES = setOf(
        "journal-albums",
        "journal-audio",
        "journal-captures",
        "journal-local-routes",
        "journal-map-previews",
        "journal-media",
        "journal-memories",
        "journal-outbox",
    )
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(
        Charsets.US_ASCII,
    )

    fun inspect(root: File, database: File): JSONObject {
        require(root.isDirectory) { "Backup staging directory is missing." }
        require(database.isFile && database.length() > 0L) {
            "Backup database is missing."
        }
        val header = ByteArray(SQLITE_HEADER.size)
        database.inputStream().use { input ->
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count < 0) break
                offset += count
            }
        }
        check(header.contentEquals(SQLITE_HEADER)) {
            "Backup database is not a valid SQLite file."
        }
        var jsonStores = 0
        JSON_STORES.forEach { (relative, label) ->
            val file = File(root, relative)
            if (!file.isFile) return@forEach
            val value = runCatching {
                JSONTokener(file.readText(Charsets.UTF_8)).nextValue()
            }.getOrElse {
                throw IllegalStateException("Backup $label JSON is invalid.")
            }
            check(value is JSONObject || value is JSONArray) {
                "Backup $label JSON is invalid."
            }
            jsonStores += 1
        }
        var mediaFiles = 0
        var mediaBytes = 0L
        val filesRoot = File(root, "files")
        MEDIA_DIRECTORIES.forEach { relative ->
            val mediaRoot = File(filesRoot, relative)
            if (!mediaRoot.isDirectory) return@forEach
            mediaRoot.walkTopDown()
                .filter(File::isFile)
                .forEach { file ->
                    mediaFiles += 1
                    mediaBytes += file.length()
                }
        }
        val kind = when {
            database.path.replace('\\', '/')
                .endsWith("/database/journal-outbox.sqlite3") -> "phone"
            database.path.replace('\\', '/')
                .endsWith("/索引/sync.sqlite3") -> "windows"
            else -> "phone"
        }
        return JSONObject()
            .put("ok", true)
            .put("kind", kind)
            .put("databaseBytes", database.length())
            .put("jsonStores", jsonStores)
            .put("mediaFiles", mediaFiles)
            .put("mediaBytes", mediaBytes)
    }
}
