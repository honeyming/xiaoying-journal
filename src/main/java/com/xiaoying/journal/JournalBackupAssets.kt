package com.xiaoying.journal

import android.content.Context
import java.io.Closeable
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalBackupAssets private constructor(
    val entries: List<Pair<String, File>>,
    private val temporaryRoot: File,
) : Closeable {
    override fun close() {
        temporaryRoot.deleteRecursively()
    }

    companion object {
        private val ROOT_FILES = listOf(
            "journal-agent-drafts.json",
            "journal-ai-conversations.json",
            "journal-appearance.json",
            "journal-calendar-events.json",
            "journal-capture-inbox.json",
            "journal-custom-theme.css",
            "journal-reference-cache.json",
            "journal-editor-drafts.json",
            "journal-entry-versions.json",
            "journal-local-entry-metadata.json",
            "journal-manual-tasks.json",
            "journal-media-holds.json",
            "journal-mood-checkins.json",
            "journal-post-metadata.json",
            "journal-voice-transcripts.json",
            "journal-writing-prompts.json",
        )
        private val SAFE_RUNTIME_FILES = listOf(
            "ying-runtime/telegram/delegations.json",
            "ying-runtime/telegram/workflows.json",
        )
        val USER_DIRECTORIES = listOf(
            "journal-albums",
            "journal-audio",
            "journal-captures",
            "journal-local-routes",
            "journal-map-previews",
            "journal-media",
            "journal-memories",
            "journal-outbox",
            "ying-runtime/knowledge",
            "ying-runtime/personal",
            "ying-runtime/skills",
            "ying-runtime/tasks",
            "ying-runtime/workspace",
        )

        fun expectedUserArchivePaths(): Set<String> = buildSet {
            add("database/journal-outbox.sqlite3")
            ROOT_FILES.forEach { add("files/$it") }
            SAFE_RUNTIME_FILES.forEach { add("files/$it") }
            USER_DIRECTORIES.forEach { add("files/$it/") }
            add("files/ying-runtime/mcp/index.json")
        }

        fun expectedSafetyArchivePaths(): Set<String> = buildSet {
            add("database/journal-outbox.sqlite3")
            ROOT_FILES.forEach { add("files/$it") }
            SAFE_RUNTIME_FILES.forEach { add("files/$it") }
            add("files/ying-runtime/mcp/index.json")
        }

        fun build(
            context: Context,
            outbox: JournalOutbox,
        ): JournalBackupAssets {
            checkpoint(outbox)
            return collect(context, includeUserDirectories = true)
        }

        fun buildSafety(
            context: Context,
            outbox: JournalOutbox,
        ): JournalBackupAssets {
            checkpoint(outbox)
            return collect(context, includeUserDirectories = false)
        }

        private fun checkpoint(outbox: JournalOutbox) {
            outbox.readableDatabase
                .rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                .use { it.moveToFirst() }
        }

        fun buildBeforeMigrations(
            context: Context,
        ): JournalBackupAssets = collect(context, includeUserDirectories = true)

        private fun collect(
            context: Context,
            includeUserDirectories: Boolean,
        ): JournalBackupAssets {
            val temporaryRoot = File(
                context.cacheDir,
                "backup-assets-${UUID.randomUUID()}",
            ).apply { mkdirs() }
            val entries = mutableListOf<Pair<String, File>>()
            val database = context.getDatabasePath(
                "journal-outbox.sqlite3",
            )
            if (database.isFile && database.length() > 0L) {
                entries += "database/journal-outbox.sqlite3" to database
            }
            ROOT_FILES.forEach { name ->
                val file = File(context.filesDir, name)
                if (file.isFile && file.length() > 0L) {
                    entries += "files/$name" to file
                }
            }
            SAFE_RUNTIME_FILES.forEach { relative ->
                val file = File(context.filesDir, relative)
                if (file.isFile && file.length() > 0L) {
                    entries += "files/$relative" to file
                }
            }
            if (includeUserDirectories) {
                USER_DIRECTORIES.forEach { relative ->
                    addDirectory(
                        entries,
                        sourceRoot = context.filesDir,
                        relative = relative,
                        archiveRoot = "files/$relative",
                    )
                }
            } else {
                safetyLocalOnlyFiles(context.filesDir).forEach { entry ->
                    entries += entry
                }
            }
            val mcp = sanitizedMcpIndex(
                context.filesDir,
                temporaryRoot,
            )
            if (mcp != null) {
                entries += "files/ying-runtime/mcp/index.json" to mcp
            }
            return JournalBackupAssets(entries, temporaryRoot)
        }

        internal fun safetyLocalOnlyFiles(
            filesDir: File,
        ): List<Pair<String, File>> {
            val metadata = File(
                filesDir,
                "journal-local-entry-metadata.json",
            ).takeIf { it.isFile && it.length() > 0L }
                ?: return emptyList()
            val payload = runCatching {
                JSONObject(metadata.readText(Charsets.UTF_8))
            }.getOrNull() ?: return emptyList()
            val root = runCatching {
                filesDir.canonicalFile
            }.getOrNull() ?: return emptyList()
            val selected = linkedMapOf<String, File>()
            val keys = payload.keys()
            while (keys.hasNext()) {
                val value = payload.optJSONObject(keys.next()) ?: continue
                val attachments = value.optJSONArray("local_attachments")
                    ?: continue
                for (index in 0 until attachments.length()) {
                    val attachment = attachments.optJSONObject(index)
                        ?: continue
                    if (!attachment.optBoolean("local_only", false)) {
                        continue
                    }
                    val path = attachment.optString("local_path")
                        .ifBlank { attachment.optString("cached_path") }
                    val file = runCatching {
                        File(path).canonicalFile
                    }.getOrNull() ?: continue
                    if (
                        !file.isFile ||
                        file.length() <= 0L ||
                        !file.path.startsWith(
                            root.path + File.separator,
                        )
                    ) {
                        continue
                    }
                    val relative = file.relativeTo(root)
                        .invariantSeparatorsPath
                    if (
                        !relative.startsWith("journal-outbox/") &&
                        !relative.startsWith("journal-media/") &&
                        !relative.startsWith("journal-media-objects/")
                    ) {
                        continue
                    }
                    selected["files/$relative"] = file
                }
            }
            return selected.toSortedMap().map { (path, file) ->
                path to file
            }
        }

        private fun addDirectory(
            entries: MutableList<Pair<String, File>>,
            sourceRoot: File,
            relative: String,
            archiveRoot: String,
        ) {
            val root = File(sourceRoot, relative)
            if (!root.isDirectory) return
            root.walkTopDown()
                .filter { it.isFile && it.length() > 0L }
                .forEach { file ->
                    entries += archiveRoot + "/" +
                        file.relativeTo(root).invariantSeparatorsPath to
                        file
                }
        }

        private fun sanitizedMcpIndex(
            filesDir: File,
            temporaryRoot: File,
        ): File? {
            val source = File(
                filesDir,
                "ying-runtime/mcp/index.json",
            )
            if (!source.isFile) return null
            val servers = runCatching {
                JSONArray(source.readText(Charsets.UTF_8))
            }.getOrNull() ?: return null
            val safe = JSONArray()
            for (index in 0 until servers.length()) {
                val item = servers.optJSONObject(index) ?: continue
                safe.put(
                    JSONObject()
                        .put("id", item.optString("id"))
                        .put("name", item.optString("name"))
                        .put("url", item.optString("url"))
                        .put("enabled", item.optBoolean("enabled", true))
                        .put(
                            "tools",
                            item.optJSONArray("tools") ?: JSONArray(),
                        )
                        .put(
                            "resources",
                            item.optJSONArray("resources") ?: JSONArray(),
                        )
                        .put(
                            "prompts",
                            item.optJSONArray("prompts") ?: JSONArray(),
                        )
                        .put("headers", JSONObject())
                        .put("oauth", JSONObject.NULL)
                        .put("backupSanitized", true),
                )
            }
            val target = File(
                temporaryRoot,
                "ying-runtime/mcp/index.json",
            )
            target.parentFile?.mkdirs()
            target.writeText(safe.toString(), Charsets.UTF_8)
            return target
        }
    }
}
