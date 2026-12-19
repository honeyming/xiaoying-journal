package com.xiaoying.journal

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class OutboxFile(
    val path: String,
    val name: String,
    val mimeType: String,
    val byteSize: Long = 0L,
    val sha256: String = "",
    val uploadId: String = "",
    val uploadedBytes: Long = 0L,
)

data class OutboxItem(
    val id: String,
    val kind: String,
    val body: String,
    val tags: List<String>,
    val createdAt: String,
    val files: List<OutboxFile>,
    val status: String,
    val error: String,
    val isPrivate: Boolean = false,
    val aiExcluded: Boolean = false,
)

data class JournalPendingDelete(
    val entryId: String,
    val attachmentId: String,
    val deletedAt: Long,
)

data class JournalPendingEdit(
    val entryId: String,
    val body: String,
    val tags: List<String>,
    val expectedRevision: String,
    val updatedAt: Long,
)

data class JournalPendingPrivacy(
    val entryId: String,
    val isPrivate: Boolean,
    val expectedRevision: String,
    val updatedAt: Long,
)

data class JournalPendingAiExcluded(
    val entryId: String,
    val aiExcluded: Boolean,
    val expectedRevision: String,
    val updatedAt: Long,
)

data class JournalPendingFlags(
    val entryId: String,
    val isFavorite: Boolean,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val expectedRevision: String,
    val updatedAt: Long,
)

data class JournalPendingAttachment(
    val attachmentId: String,
    val file: OutboxFile,
)

data class JournalPendingAttachmentBind(
    val key: String,
    val entryId: String,
    val clientEntryId: String,
    val files: List<JournalPendingAttachment>,
    val status: String,
    val error: String,
)

class JournalOutbox(
    context: Context,
    databaseName: String = "journal-outbox.sqlite3",
) : SQLiteOpenHelper(
    context.applicationContext,
    databaseName,
    null,
    16,
) {
    private val appFilesRoot = context.applicationContext.filesDir
    private val fileStore = JournalOutboxFileStore(
        File(context.filesDir, "journal-outbox"),
    )

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE outbox (
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                body TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                created_at TEXT NOT NULL,
                files_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL,
                is_private INTEGER NOT NULL DEFAULT 0,
                ai_excluded INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        createTimelineCache(database)
        createPendingDeletes(database)
        createPendingEdits(database)
        createPendingPrivacy(database)
        createPendingAiExcluded(database)
        createPendingFlags(database)
        createPendingAttachmentBinds(database)
        createTrashedOutbox(database)
        createYingTables(database)
    }

    override fun onUpgrade(
        database: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) {
        if (oldVersion < 2) {
            createTimelineCache(database)
        }
        if (oldVersion < 3) {
            createPendingDeletes(database)
        }
        if (oldVersion < 4) {
            createTrashedOutbox(database)
        }
        if (oldVersion < 5) {
            createPendingEdits(database)
        }
        if (oldVersion < 6) {
            database.execSQL(
                "ALTER TABLE pending_deletes RENAME TO pending_deletes_v5",
            )
            createPendingDeletes(database)
            database.execSQL(
                """
                INSERT OR REPLACE INTO pending_deletes(
                    entry_id, attachment_id, created_at
                )
                SELECT entry_id, attachment_id, created_at
                FROM pending_deletes_v5
                """.trimIndent(),
            )
            database.execSQL("DROP TABLE pending_deletes_v5")
        }
        if (oldVersion < 7) {
            addColumnIfMissing(
                database,
                "outbox",
                "is_private",
                "INTEGER NOT NULL DEFAULT 0",
            )
            addColumnIfMissing(
                database,
                "trashed_outbox",
                "is_private",
                "INTEGER NOT NULL DEFAULT 0",
            )
        }
        if (oldVersion < 8) {
            createPendingPrivacy(database)
        }
        if (oldVersion < 16) {
            addColumnIfMissing(
                database,
                "outbox",
                "ai_excluded",
                "INTEGER NOT NULL DEFAULT 0",
            )
            addColumnIfMissing(
                database,
                "trashed_outbox",
                "ai_excluded",
                "INTEGER NOT NULL DEFAULT 0",
            )
            createPendingAiExcluded(database)
        }
        if (oldVersion < 9) {
            createPendingFlags(database)
        }
        if (oldVersion < 10) {
            createYingTables(database)
        }
        if (oldVersion < 11) {
            addColumnIfMissing(
                database,
                "pending_deletes",
                "confirmed_at",
                "INTEGER NOT NULL DEFAULT 0",
            )
        }
        if (oldVersion < 12) {
            addColumnIfMissing(
                database,
                "ying_sessions",
                "summary",
                "TEXT NOT NULL DEFAULT ''",
            )
            addColumnIfMissing(
                database,
                "ying_sessions",
                "summary_turn_count",
                "INTEGER NOT NULL DEFAULT 0",
            )
            addColumnIfMissing(
                database,
                "ying_sessions",
                "summary_updated_at",
                "INTEGER NOT NULL DEFAULT 0",
            )
        }
        if (oldVersion < 13) {
            createPendingAttachmentBinds(database)
        }
        if (oldVersion < 14) {
            createPendingAttachmentBinds(database)
            database.execSQL(
                """
                UPDATE pending_attachment_binds
                SET status='pending', error='', updated_at=?
                WHERE error LIKE '%Journal entry not found%'
                   OR error LIKE '%Bound attachment mapping was incomplete%'
                """.trimIndent(),
                arrayOf(System.currentTimeMillis()),
            )
        }
        if (oldVersion < 15) {
            createPendingAttachmentBinds(database)
            database.execSQL(
                """
                UPDATE pending_attachment_binds
                SET status='pending', error='', updated_at=?
                WHERE error LIKE '%entry_revision_conflict%'
                """.trimIndent(),
                arrayOf(System.currentTimeMillis()),
            )
        }
    }

    private fun addColumnIfMissing(
        database: SQLiteDatabase,
        table: String,
        column: String,
        definition: String,
    ) {
        val existing = mutableSetOf<String>()
        database.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                existing += cursor.getString(nameIndex)
            }
        }
        if (column !in existing) {
            database.execSQL(
                "ALTER TABLE $table ADD COLUMN $column $definition",
            )
        }
    }

    private fun createTimelineCache(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS timeline_cache (
                date_key TEXT PRIMARY KEY,
                payload_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createYingTables(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ying_sessions (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                entry_id TEXT NOT NULL,
                summary TEXT NOT NULL DEFAULT '',
                summary_turn_count INTEGER NOT NULL DEFAULT 0,
                summary_updated_at INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ying_runs (
                id TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                request TEXT NOT NULL,
                context_json TEXT NOT NULL,
                status TEXT NOT NULL,
                result_json TEXT NOT NULL,
                provider TEXT NOT NULL DEFAULT '',
                rounds INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ying_tool_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                run_id TEXT NOT NULL,
                tool_name TEXT NOT NULL,
                effect TEXT NOT NULL,
                args_json TEXT NOT NULL,
                result_json TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPendingDeletes(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_deletes (
                entry_id TEXT NOT NULL,
                attachment_id TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                confirmed_at INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(entry_id, attachment_id)
            )
            """.trimIndent(),
        )
    }

    private fun createPendingAttachmentBinds(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_attachment_binds (
                entry_key TEXT PRIMARY KEY,
                entry_id TEXT NOT NULL,
                client_entry_id TEXT NOT NULL,
                files_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPendingEdits(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_edits (
                entry_id TEXT PRIMARY KEY,
                body TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                expected_revision TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPendingPrivacy(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_privacy (
                entry_id TEXT PRIMARY KEY,
                is_private INTEGER NOT NULL,
                expected_revision TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPendingAiExcluded(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_ai_excluded (
                entry_id TEXT PRIMARY KEY,
                ai_excluded INTEGER NOT NULL,
                expected_revision TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createPendingFlags(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_flags (
                entry_id TEXT PRIMARY KEY,
                is_favorite INTEGER NOT NULL,
                is_pinned INTEGER NOT NULL,
                is_archived INTEGER NOT NULL,
                expected_revision TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun createTrashedOutbox(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS trashed_outbox (
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                body TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                created_at TEXT NOT NULL,
                files_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL,
                is_private INTEGER NOT NULL DEFAULT 0,
                ai_excluded INTEGER NOT NULL DEFAULT 0,
                deleted_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    fun enqueue(
        kind: String,
        body: String,
        tags: List<String>,
        files: List<OutboxFile>,
        createdAt: String = JournalProtocol.nowIso(),
        clientEntryId: String = UUID.randomUUID().toString(),
        isPrivate: Boolean = false,
        aiExcluded: Boolean = false,
    ): OutboxItem {
        val id = clientEntryId
        val item = OutboxItem(
            id = id,
            kind = kind,
            body = body,
            tags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotBlank() },
            createdAt = createdAt,
            files = fileStore.persist(id, files),
            status = "pending",
            error = "",
            isPrivate = isPrivate,
            aiExcluded = aiExcluded,
        )
        writableDatabase.insertOrThrow(
            "outbox",
            null,
            ContentValues().apply {
                put("id", item.id)
                put("kind", item.kind)
                put("body", item.body)
                put("tags_json", JSONArray(item.tags).toString())
                put("created_at", item.createdAt)
                put(
                    "files_json",
                    JSONArray().apply {
                        item.files.forEach { file ->
                            put(file.toJson())
                        }
                    }.toString(),
                )
                put("status", item.status)
                put("error", item.error)
                put("is_private", if (item.isPrivate) 1 else 0)
                put("ai_excluded", if (item.aiExcluded) 1 else 0)
            },
        )
        return item
    }

    fun updatePendingText(
        clientEntryId: String,
        body: String,
        tags: List<String>,
        additionalFiles: List<OutboxFile> = emptyList(),
    ): Boolean {
        val normalized = tags.map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
        val current = pending().firstOrNull { it.id == clientEntryId }
            ?: return false
        val existingPaths = current.files
            .map { File(it.path).canonicalPath }
            .toSet()
        val mergedFiles = (
            current.files + additionalFiles.filter {
                File(it.path).canonicalPath !in existingPaths
            }
            ).distinctBy {
                File(it.path).canonicalPath
            }
        val persisted = fileStore.persist(clientEntryId, mergedFiles)
        return writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("body", body)
                put("tags_json", JSONArray(normalized).toString())
                if (additionalFiles.isNotEmpty()) {
                    put(
                        "files_json",
                        JSONArray().apply {
                            persisted.forEach { file ->
                                put(file.toJson())
                            }
                        }.toString(),
                    )
                }
                put("status", "pending")
                put("error", "")
            },
            "id=? AND status IN ('pending','failed')",
            arrayOf(clientEntryId),
        ) > 0
    }

    fun persistEditorAttachments(
        entryId: String,
        files: List<OutboxFile>,
    ): List<OutboxFile> {
        if (files.isEmpty()) return emptyList()
        return fileStore.persist(
            "${entryId.ifBlank { "entry" }}-edit-${UUID.randomUUID()}",
            files,
        )
    }

    fun migratePersistentMedia(): Int {
        var updated = 0
        pending().forEach { item ->
            val persisted = runCatching {
                fileStore.persist(item.id, item.files)
            }.getOrElse { return@forEach }
            if (persisted != item.files) {
                writableDatabase.update(
                    "outbox",
                    ContentValues().apply {
                        put(
                            "files_json",
                            JSONArray().apply {
                                persisted.forEach { file ->
                                    put(file.toJson())
                                }
                            }.toString(),
                        )
                    },
                    "id=?",
                    arrayOf(item.id),
                )
                updated += 1
            }
        }
        return updated
    }

    fun purgeEmptyLocalEntries(): Int {
        var deleted = writableDatabase.delete(
            "outbox",
            "trim(body)='' AND tags_json='[]' AND files_json='[]'",
            null,
        )
        deleted += writableDatabase.delete(
            "trashed_outbox",
            "trim(body)='' AND tags_json='[]' AND files_json='[]'",
            null,
        )
        return deleted
    }

    fun pending(): List<OutboxItem> =
        readableDatabase.query(
            "outbox",
            null,
            "status IN ('pending','failed')",
            null,
            null,
            null,
            "created_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val tagsJson = JSONArray(cursor.getString(cursor.getColumnIndexOrThrow("tags_json")))
                    val filesJson = JSONArray(cursor.getString(cursor.getColumnIndexOrThrow("files_json")))
                    add(
                        OutboxItem(
                            id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                            kind = cursor.getString(cursor.getColumnIndexOrThrow("kind")),
                            body = cursor.getString(cursor.getColumnIndexOrThrow("body")),
                            tags = buildList {
                                for (index in 0 until tagsJson.length()) {
                                    add(tagsJson.getString(index))
                                }
                            },
                            createdAt = cursor.getString(cursor.getColumnIndexOrThrow("created_at")),
                            files = buildList {
                                for (index in 0 until filesJson.length()) {
                                    val file = filesJson.getJSONObject(index)
                                    add(
                                        OutboxFile(
                                            path = file.getString("path"),
                                            name = file.getString("name"),
                                            mimeType = file.optString(
                                                "mime_type",
                                                "application/octet-stream",
                                            ),
                                            byteSize = file.optLong(
                                                "byte_size",
                                                0L,
                                            ),
                                            sha256 = file.optString(
                                                "sha256",
                                                "",
                                            ),
                                            uploadId = file.optString(
                                                "upload_id",
                                                "",
                                            ),
                                            uploadedBytes = file.optLong(
                                                "uploaded_bytes",
                                                0L,
                                            ),
                                        ),
                                    )
                                }
                            },
                            status = cursor.getString(cursor.getColumnIndexOrThrow("status")),
                            error = cursor.getString(cursor.getColumnIndexOrThrow("error")),
                            isPrivate = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_private"),
                            ) != 0,
                            aiExcluded = cursor.getInt(
                                cursor.getColumnIndexOrThrow("ai_excluded"),
                            ) != 0,
                        ),
                    )
                }
            }
        }

    fun enqueueAttachmentBinding(
        candidate: JournalLocalAttachmentBindingCandidate,
    ): Boolean {
        val existing = attachmentBindingByKey(candidate.key)
        if (
            existing != null &&
            existing.clientEntryId == candidate.clientEntryId &&
            existing.files == candidate.files
        ) {
            if (
                candidate.entryId.isNotBlank() &&
                existing.entryId != candidate.entryId
            ) {
                updateAttachmentBindingEntryId(
                    candidate.key,
                    candidate.entryId,
                )
            }
            return false
        }
        writableDatabase.insertWithOnConflict(
            "pending_attachment_binds",
            null,
            ContentValues().apply {
                put("entry_key", candidate.key)
                put("entry_id", candidate.entryId)
                put("client_entry_id", candidate.clientEntryId)
                put(
                    "files_json",
                    attachmentBindingFilesJson(candidate.files),
                )
                put("status", "pending")
                put("error", "")
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        return true
    }

    fun pruneAttachmentBindings(activeKeys: Set<String>): Int {
        val existingKeys = readableDatabase.query(
            "pending_attachment_binds",
            arrayOf("entry_key"),
            null,
            null,
            null,
            null,
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getString(0))
                }
            }
        }
        var removed = 0
        existingKeys.filterNot(activeKeys::contains).forEach { key ->
            removed += writableDatabase.delete(
                "pending_attachment_binds",
                "entry_key=?",
                arrayOf(key),
            )
        }
        return removed
    }

    fun pendingAttachmentBindings(): List<JournalPendingAttachmentBind> =
        readableDatabase.query(
            "pending_attachment_binds",
            null,
            "status IN ('pending','failed')",
            null,
            null,
            null,
            "updated_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingAttachmentBind(
                            key = cursor.getString(
                                cursor.getColumnIndexOrThrow("entry_key"),
                            ),
                            entryId = cursor.getString(
                                cursor.getColumnIndexOrThrow("entry_id"),
                            ),
                            clientEntryId = cursor.getString(
                                cursor.getColumnIndexOrThrow(
                                    "client_entry_id",
                                ),
                            ),
                            files = parseAttachmentBindingFiles(
                                cursor.getString(
                                    cursor.getColumnIndexOrThrow(
                                        "files_json",
                                    ),
                                ),
                            ),
                            status = cursor.getString(
                                cursor.getColumnIndexOrThrow("status"),
                            ),
                            error = cursor.getString(
                                cursor.getColumnIndexOrThrow("error"),
                            ),
                        ),
                    )
                }
            }
        }

    private fun attachmentBindingByKey(
        key: String,
    ): JournalPendingAttachmentBind? = readableDatabase.query(
        "pending_attachment_binds",
        null,
        "entry_key=?",
        arrayOf(key),
        null,
        null,
        null,
    ).use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        JournalPendingAttachmentBind(
            key = cursor.getString(
                cursor.getColumnIndexOrThrow("entry_key"),
            ),
            entryId = cursor.getString(
                cursor.getColumnIndexOrThrow("entry_id"),
            ),
            clientEntryId = cursor.getString(
                cursor.getColumnIndexOrThrow("client_entry_id"),
            ),
            files = parseAttachmentBindingFiles(
                cursor.getString(
                    cursor.getColumnIndexOrThrow("files_json"),
                ),
            ),
            status = cursor.getString(
                cursor.getColumnIndexOrThrow("status"),
            ),
            error = cursor.getString(
                cursor.getColumnIndexOrThrow("error"),
            ),
        )
    }

    fun updateAttachmentBindingEntryId(key: String, entryId: String) {
        if (entryId.isBlank()) return
        writableDatabase.update(
            "pending_attachment_binds",
            ContentValues().apply {
                put("entry_id", entryId)
                put("updated_at", System.currentTimeMillis())
            },
            "entry_key=?",
            arrayOf(key),
        )
    }

    fun markAttachmentBindingFailed(key: String, error: String) {
        writableDatabase.update(
            "pending_attachment_binds",
            ContentValues().apply {
                put("status", "failed")
                put("error", error.take(500))
                put("updated_at", System.currentTimeMillis())
            },
            "entry_key=?",
            arrayOf(key),
        )
    }

    fun removeAttachmentBinding(key: String) {
        writableDatabase.delete(
            "pending_attachment_binds",
            "entry_key=?",
            arrayOf(key),
        )
    }

    fun pendingCount(): Int =
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM outbox WHERE status IN ('pending','failed')",
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    fun updateMediaTransfer(
        itemId: String,
        path: String,
        sha256: String,
        byteSize: Long,
        uploadId: String,
        uploadedBytes: Long,
    ): Boolean {
        val item = pendingByClientId(itemId) ?: return false
        val files = item.files.map { file ->
            if (file.path == path) {
                file.copy(
                    sha256 = sha256,
                    byteSize = byteSize,
                    uploadId = uploadId,
                    uploadedBytes = uploadedBytes,
                )
            } else {
                file
            }
        }
        return writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put(
                    "files_json",
                    JSONArray().apply {
                        files.forEach { put(it.toJson()) }
                    }.toString(),
                )
                put("status", "pending")
                put("error", "")
            },
            "id=?",
            arrayOf(itemId),
        ) > 0
    }

    fun persistMediaMetadata(
        itemId: String,
        files: List<OutboxFile>,
    ): Boolean {
        val current = pendingByClientId(itemId) ?: return false
        if (current.files == files) return true
        return writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put(
                    "files_json",
                    JSONArray().apply {
                        files.forEach { put(it.toJson()) }
                    }.toString(),
                )
            },
            "id=?",
            arrayOf(itemId),
        ) > 0
    }

    fun setLocalPrivate(itemId: String, isPrivate: Boolean): OutboxItem? {
        val item = pendingByClientId(itemId) ?: return null
        writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("is_private", if (isPrivate) 1 else 0)
                put("status", "pending")
                put("error", "")
            },
            "id=?",
            arrayOf(item.id),
        )
        return item.copy(
            status = "pending",
            error = "",
            isPrivate = isPrivate,
        )
    }

    fun setLocalAiExcluded(
        itemId: String,
        aiExcluded: Boolean,
    ): OutboxItem? {
        val item = pendingByClientId(itemId) ?: return null
        writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("ai_excluded", if (aiExcluded) 1 else 0)
                put("status", "pending")
                put("error", "")
            },
            "id=?",
            arrayOf(item.id),
        )
        return item.copy(
            status = "pending",
            error = "",
            aiExcluded = aiExcluded,
        )
    }

    fun resetFailedToPending(): Int {
        val outboxCount = writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("status", "pending")
                put("error", "")
            },
            "status=?",
            arrayOf("failed"),
        )
        val bindCount = writableDatabase.update(
            "pending_attachment_binds",
            ContentValues().apply {
                put("status", "pending")
                put("error", "")
                put("updated_at", System.currentTimeMillis())
            },
            "status=?",
            arrayOf("failed"),
        )
        return outboxCount + bindCount
    }

    fun activePendingCount(): Int =
        pending().count { item ->
            item.status == "pending" ||
                JournalProtocol.isRetryableStoredError(item.error)
        } +
            pendingEdits().size +
            pendingPrivacy().size +
            pendingAiExcluded().size +
            pendingFlags().size +
            pendingAttachmentBindings().count { item ->
                item.status == "pending" ||
                    JournalProtocol.isRetryableStoredError(item.error)
            }

    fun isRetryableStoredError(error: String): Boolean =
        JournalProtocol.isRetryableStoredError(error)

    fun pendingTimelineItems(
        syncPending: Boolean = true,
    ): JSONArray {
        val result = JSONArray().apply {
            pending().forEach { item ->
                put(
                    JournalProtocol.timelineItemJson(
                        item,
                        "Phone",
                        syncPending,
                    ),
                )
            }
        }
        for (itemIndex in 0 until result.length()) {
            val attachments = result.optJSONObject(itemIndex)
                ?.optJSONArray("attachments")
                ?: continue
            val firstByHash = mutableMapOf<String, String>()
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                val hash = attachment.optString("sha256").trim().ifBlank {
                    JournalMediaFiles.contentAddressSha256(
                        attachment.optString("local_path"),
                    ).orEmpty()
                }
                if (hash.isBlank()) continue
                val first = firstByHash[hash]
                if (first == null) {
                    firstByHash[hash] = attachment.optString("id")
                } else {
                    attachment.put("duplicate_content", true)
                    attachment.put("duplicate_of_attachment_id", first)
                }
            }
        }
        return result
    }

    fun pendingEdits(): List<JournalPendingEdit> =
        readableDatabase.query(
            "pending_edits",
            null,
            null,
            null,
            null,
            null,
            "updated_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val tags = JSONArray(cursor.string("tags_json"))
                    add(
                        JournalPendingEdit(
                            entryId = cursor.string("entry_id"),
                            body = cursor.string("body"),
                            tags = buildList {
                                for (index in 0 until tags.length()) {
                                    add(tags.optString(index))
                                }
                            },
                            expectedRevision = cursor.string(
                                "expected_revision",
                            ),
                            updatedAt = cursor.getLong(
                                cursor.getColumnIndexOrThrow("updated_at"),
                            ),
                        ),
                    )
                }
            }
        }

    fun queueEdit(
        entryId: String,
        body: String,
        tags: List<String>,
        expectedRevision: String,
    ) {
        writableDatabase.insertWithOnConflict(
            "pending_edits",
            null,
            ContentValues().apply {
                put("entry_id", entryId)
                put("body", body)
                put("tags_json", JSONArray(tags).toString())
                put("expected_revision", expectedRevision)
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun removePendingEdit(entryId: String) {
        writableDatabase.delete(
            "pending_edits",
            "entry_id=?",
            arrayOf(entryId),
        )
    }

    fun pendingPrivacy(): List<JournalPendingPrivacy> =
        readableDatabase.query(
            "pending_privacy",
            null,
            null,
            null,
            null,
            null,
            "updated_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingPrivacy(
                            entryId = cursor.string("entry_id"),
                            isPrivate = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_private"),
                            ) != 0,
                            expectedRevision = cursor.string(
                                "expected_revision",
                            ),
                            updatedAt = cursor.getLong(
                                cursor.getColumnIndexOrThrow("updated_at"),
                            ),
                        ),
                    )
                }
            }
        }

    fun queuePrivacy(
        entryId: String,
        isPrivate: Boolean,
        expectedRevision: String,
    ) {
        writableDatabase.insertWithOnConflict(
            "pending_privacy",
            null,
            ContentValues().apply {
                put("entry_id", entryId)
                put("is_private", if (isPrivate) 1 else 0)
                put("expected_revision", expectedRevision)
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun removePendingPrivacy(entryId: String) {
        writableDatabase.delete(
            "pending_privacy",
            "entry_id=?",
            arrayOf(entryId),
        )
    }

    fun pendingAiExcluded(): List<JournalPendingAiExcluded> =
        readableDatabase.query(
            "pending_ai_excluded",
            null,
            null,
            null,
            null,
            null,
            "updated_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingAiExcluded(
                            entryId = cursor.string("entry_id"),
                            aiExcluded = cursor.getInt(
                                cursor.getColumnIndexOrThrow("ai_excluded"),
                            ) != 0,
                            expectedRevision = cursor.string(
                                "expected_revision",
                            ),
                            updatedAt = cursor.getLong(
                                cursor.getColumnIndexOrThrow("updated_at"),
                            ),
                        ),
                    )
                }
            }
        }

    fun queueAiExcluded(
        entryId: String,
        aiExcluded: Boolean,
        expectedRevision: String,
    ) {
        writableDatabase.insertWithOnConflict(
            "pending_ai_excluded",
            null,
            ContentValues().apply {
                put("entry_id", entryId)
                put("ai_excluded", if (aiExcluded) 1 else 0)
                put("expected_revision", expectedRevision)
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun removePendingAiExcluded(entryId: String) {
        writableDatabase.delete(
            "pending_ai_excluded",
            "entry_id=?",
            arrayOf(entryId),
        )
    }

    fun applyPendingPrivacy(payload: JSONObject): JSONObject {
        val states = pendingPrivacy().associateBy { it.entryId }
        if (states.isEmpty()) return payload
        val items = payload.optJSONArray("items") ?: return payload
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val state = states[item.optString("id")] ?: continue
            item.put("is_private", state.isPrivate)
            item.put("local_privacy_pending", true)
        }
        return payload
    }

    fun applyPendingAiExcluded(payload: JSONObject): JSONObject {
        val states = pendingAiExcluded().associateBy { it.entryId }
        if (states.isEmpty()) return payload
        val items = payload.optJSONArray("items") ?: return payload
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val state = states[item.optString("id")] ?: continue
            item.put("ai_excluded", state.aiExcluded)
            item.put("ai_excluded_pending", true)
        }
        return payload
    }

    fun pendingFlags(): List<JournalPendingFlags> =
        readableDatabase.query(
            "pending_flags",
            null,
            null,
            null,
            null,
            null,
            "updated_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingFlags(
                            entryId = cursor.string("entry_id"),
                            isFavorite = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_favorite"),
                            ) != 0,
                            isPinned = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_pinned"),
                            ) != 0,
                            isArchived = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_archived"),
                            ) != 0,
                            expectedRevision = cursor.string(
                                "expected_revision",
                            ),
                            updatedAt = cursor.getLong(
                                cursor.getColumnIndexOrThrow("updated_at"),
                            ),
                        ),
                    )
                }
            }
        }

    fun queueFlags(
        entryId: String,
        isFavorite: Boolean,
        isPinned: Boolean,
        isArchived: Boolean,
        expectedRevision: String,
    ) {
        writableDatabase.insertWithOnConflict(
            "pending_flags",
            null,
            ContentValues().apply {
                put("entry_id", entryId)
                put("is_favorite", if (isFavorite) 1 else 0)
                put("is_pinned", if (isPinned) 1 else 0)
                put("is_archived", if (isArchived) 1 else 0)
                put("expected_revision", expectedRevision)
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun removePendingFlags(entryId: String) {
        writableDatabase.delete(
            "pending_flags",
            "entry_id=?",
            arrayOf(entryId),
        )
    }

    fun applyPendingFlags(payload: JSONObject): JSONObject =
        JournalProtocol.applyFlagsToTimeline(payload, pendingFlags())

    fun commitFlagsLocally(
        entryId: String,
        isFavorite: Boolean,
        isPinned: Boolean,
        isArchived: Boolean,
    ) {
        writableDatabase.beginTransaction()
        try {
            readableDatabase.query(
                "timeline_cache",
                arrayOf("date_key", "payload_json"),
                null,
                null,
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val payload = runCatching {
                        JSONObject(cursor.getString(1))
                    }.getOrNull() ?: continue
                    val items = payload.optJSONArray("items") ?: continue
                    var changed = false
                    for (index in 0 until items.length()) {
                        val item = items.optJSONObject(index) ?: continue
                        val matches = item.optString("id") == entryId ||
                            item.optString("client_entry_id") == entryId
                        if (!matches) continue
                        item.put("is_favorite", isFavorite)
                        item.put("is_pinned", isPinned)
                        item.put("is_archived", isArchived)
                        item.remove("local_flags_pending")
                        changed = true
                    }
                    if (!changed) continue
                    writableDatabase.update(
                        "timeline_cache",
                        ContentValues().apply {
                            put("payload_json", payload.toString())
                            put(
                                "updated_at",
                                System.currentTimeMillis(),
                            )
                        },
                        "date_key=?",
                        arrayOf(cursor.getString(0)),
                    )
                }
            }
            writableDatabase.delete(
                "pending_flags",
                "entry_id=?",
                arrayOf(entryId),
            )
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun commitEditLocally(
        entryId: String,
        body: String,
        tags: List<String>,
    ) {
        val snapshots = readableDatabase.query(
            "timeline_cache",
            arrayOf("date_key", "payload_json"),
            null,
            null,
            null,
            null,
            "date_key ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        cursor.string("date_key") to
                            cursor.string("payload_json"),
                    )
                }
            }
        }
        writableDatabase.beginTransaction()
        try {
            snapshots.forEach { (dateKey, raw) ->
                val payload = runCatching {
                    JSONObject(raw)
                }.getOrNull() ?: return@forEach
                if (
                    !JournalProtocol.applyEditToTimeline(
                        payload,
                        entryId,
                        body,
                        tags,
                    )
                ) {
                    return@forEach
                }
                writableDatabase.update(
                    "timeline_cache",
                    ContentValues().apply {
                        put("payload_json", payload.toString())
                        put("updated_at", System.currentTimeMillis())
                    },
                    "date_key=?",
                    arrayOf(dateKey),
                )
            }
            writableDatabase.delete(
                "pending_edits",
                "entry_id=?",
                arrayOf(entryId),
            )
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun applyPendingEdits(payload: JSONObject): JSONObject {
        val edits = pendingEdits().associateBy { it.entryId }
        if (edits.isEmpty()) return payload
        val items = payload.optJSONArray("items") ?: return payload
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val edit = edits[item.optString("id")] ?: continue
            item.put("body", edit.body)
            item.put("tags", JSONArray(edit.tags))
            item.put("local_edit_pending", true)
        }
        return payload
    }

    fun replaceTimelineSnapshot(payload: JSONObject) {
        val preserved = JournalProtocol.mergeTimelinePreservingLocal(
            cachedTimelineSnapshot(),
            payload,
        )
        val active = withoutPendingDeletes(preserved)
        writeTimelineCache(active)
    }

    fun applyPeerSyncTimeline(
        incomingItems: JSONArray,
        deletedClientIds: Set<String>,
    ) {
        val merged = JournalProtocol.applyPeerSyncItems(
            current = rawCachedTimelineSnapshot(),
            incomingItems = incomingItems,
            deletedClientIds = deletedClientIds,
        )
        writeTimelineCache(withoutPendingDeletes(merged))
    }

    private fun writeTimelineCache(active: JSONObject) {
        val grouped = linkedMapOf<String, JSONArray>()
        val items = active.optJSONArray("items") ?: JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val dateKey = item.optString("local_date")
            if (dateKey.isBlank()) continue
            grouped.getOrPut(dateKey) { JSONArray() }.put(item)
        }
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("timeline_cache", null, null)
            grouped.forEach { (dateKey, dateItems) ->
                writableDatabase.insertOrThrow(
                    "timeline_cache",
                    null,
                    ContentValues().apply {
                        put("date_key", dateKey)
                        put(
                            "payload_json",
                            JSONObject()
                                .put("items", dateItems)
                                .put("offline", false)
                                .toString(),
                        )
                        put("updated_at", System.currentTimeMillis())
                    },
                )
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun queueDelete(entryId: String, attachmentId: String) {
        writableDatabase.insertWithOnConflict(
            "pending_deletes",
            null,
            ContentValues().apply {
                put("entry_id", entryId)
                put("attachment_id", attachmentId)
                put("created_at", System.currentTimeMillis())
                put("confirmed_at", 0L)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun removeLocalAttachment(
        clientEntryId: String,
        attachmentId: String,
    ): OutboxItem? {
        val item = pendingByClientId(clientEntryId) ?: return null
        val index = attachmentId
            .removePrefix("local-${item.id}-")
            .toIntOrNull()
            ?: return null
        val removed = item.files.getOrNull(index) ?: return null
        val remaining = item.files.filterIndexed { position, _ ->
            position != index
        }
        val kind = JournalComposerPolicy.entryKind(item.body, remaining)
        writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("kind", kind)
                put("status", "pending")
                put("error", "")
                put(
                    "files_json",
                    JSONArray().apply {
                        remaining.forEach { file ->
                            put(file.toJson())
                        }
                    }.toString(),
                )
            },
            "id=?",
            arrayOf(item.id),
        )
        runCatching { File(removed.path).delete() }
        return item.copy(kind = kind, files = remaining)
    }

    fun removePendingFile(
        itemId: String,
        path: String,
    ): OutboxItem? {
        val item = pendingByClientId(itemId) ?: return null
        val index = item.files.indexOfFirst { it.path == path }
        if (index < 0) return null
        val remaining = item.files.filterIndexed { position, _ ->
            position != index
        }
        if (item.body.isBlank() && item.tags.isEmpty() && remaining.isEmpty()) {
            writableDatabase.delete("outbox", "id=?", arrayOf(item.id))
            runCatching { File(path).delete() }
            return item.copy(files = emptyList(), status = "removed", error = "")
        }
        return removeLocalAttachment(
            itemId,
            "local-${item.id}-$index",
        )
    }

    fun replacePendingFile(
        itemId: String,
        path: String,
        replacement: OutboxFile,
    ): OutboxItem? {
        val item = pendingByClientId(itemId) ?: return null
        val index = item.files.indexOfFirst { it.path == path }
        if (index < 0) return null
        val files = item.files.toMutableList().apply {
            this[index] = replacement
        }
        val kind = JournalComposerPolicy.entryKind(item.body, files)
        writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("kind", kind)
                put("status", "pending")
                put("error", "")
                put(
                    "files_json",
                    JSONArray().apply {
                        files.forEach { file ->
                            put(file.toJson())
                        }
                    }.toString(),
                )
            },
            "id=?",
            arrayOf(item.id),
        )
        return item.copy(kind = kind, files = files, status = "pending", error = "")
    }

    fun trashLocal(entryId: String): OutboxItem? {
        val item = pendingByClientId(entryId) ?: return null
        val values = ContentValues().apply {
            put("id", item.id)
            put("kind", item.kind)
            put("body", item.body)
            put("tags_json", JSONArray(item.tags).toString())
            put("created_at", item.createdAt)
            put(
                "files_json",
                JSONArray().apply {
                    item.files.forEach { file ->
                        put(file.toJson())
                    }
                }.toString(),
            )
            put("status", item.status)
            put("error", item.error)
            put("is_private", if (item.isPrivate) 1 else 0)
            put("ai_excluded", if (item.aiExcluded) 1 else 0)
            put("deleted_at", JournalProtocol.nowIso())
        }
        writableDatabase.beginTransaction()
        try {
            writableDatabase.insertWithOnConflict(
                "trashed_outbox",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            writableDatabase.delete("outbox", "id=?", arrayOf(item.id))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        return item
    }

    fun restoreTrashed(entryId: String): Boolean {
        val values = readableDatabase.query(
            "trashed_outbox",
            arrayOf(
                "id",
                "kind",
                "body",
                "tags_json",
                "created_at",
                "files_json",
                "status",
                "error",
                "is_private",
                "ai_excluded",
            ),
            "id=?",
            arrayOf(entryId),
            null,
            null,
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                ContentValues().apply {
                    put("id", cursor.string("id"))
                    put("kind", cursor.string("kind"))
                    put("body", cursor.string("body"))
                    put("tags_json", cursor.string("tags_json"))
                    put("created_at", cursor.string("created_at"))
                    put("files_json", cursor.string("files_json"))
                    put("status", "pending")
                    put("error", "")
                    put(
                        "is_private",
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow("is_private"),
                        ),
                    )
                    put(
                        "ai_excluded",
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow("ai_excluded"),
                        ),
                    )
                }
            }
        } ?: return false
        writableDatabase.beginTransaction()
        try {
            writableDatabase.insertWithOnConflict(
                "outbox",
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE,
            )
            writableDatabase.delete(
                "trashed_outbox",
                "id=?",
                arrayOf(entryId),
            )
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        return true
    }

    fun pendingDeletes(): List<JournalPendingDelete> =
        readableDatabase.query(
            "pending_deletes",
            arrayOf("entry_id", "attachment_id", "created_at"),
            "confirmed_at=0",
            null,
            null,
            null,
            "created_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingDelete(
                            entryId = cursor.getString(0),
                            attachmentId = cursor.getString(1),
                            deletedAt = cursor.getLong(2),
                        ),
                    )
                }
            }
        }

    private fun deletionTombstones(): List<JournalPendingDelete> =
        readableDatabase.query(
            "pending_deletes",
            arrayOf("entry_id", "attachment_id", "created_at"),
            null,
            null,
            null,
            null,
            "created_at ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        JournalPendingDelete(
                            entryId = cursor.getString(0),
                            attachmentId = cursor.getString(1),
                            deletedAt = cursor.getLong(2),
                        ),
                    )
                }
            }
        }

    fun hasPendingDelete(entryId: String): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM pending_deletes WHERE entry_id=? LIMIT 1",
            arrayOf(entryId),
        ).use { it.moveToFirst() }

    fun recycleItems(): JSONArray {
        val seen = mutableSetOf<String>()
        val items = JSONArray()
        readableDatabase.query(
            "trashed_outbox",
            null,
            null,
            null,
            null,
            null,
            "deleted_at DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val source = OutboxItem(
                    id = cursor.string("id"),
                    kind = cursor.string("kind"),
                    body = cursor.string("body"),
                    tags = JSONArray(cursor.string("tags_json")).let { tags ->
                        buildList {
                            for (index in 0 until tags.length()) {
                                add(tags.getString(index))
                            }
                        }
                    },
                    createdAt = cursor.string("created_at"),
                    files = JSONArray(cursor.string("files_json")).let { files ->
                        buildList {
                            for (index in 0 until files.length()) {
                                val file = files.getJSONObject(index)
                                add(
                                    OutboxFile(
                                        path = file.getString("path"),
                                        name = file.getString("name"),
                                        mimeType = file.optString(
                                            "mime_type",
                                            "application/octet-stream",
                                        ),
                                    ),
                                )
                            }
                        }
                    },
                    status = cursor.string("status"),
                    error = cursor.string("error"),
                    isPrivate = cursor.getInt(
                        cursor.getColumnIndexOrThrow("is_private"),
                    ) != 0,
                    aiExcluded = cursor.getInt(
                        cursor.getColumnIndexOrThrow("ai_excluded"),
                    ) != 0,
                )
                val payload = JournalProtocol.timelineItemJson(
                    source,
                    "Phone",
                ).put("deleted_at", cursor.string("deleted_at"))
                items.put(payload)
                seen.add(payload.optString("id"))
            }
        }
        val cached = rawCachedTimelineSnapshot()
        deletionTombstones().forEach { deletion ->
            if (!seen.add(deletion.entryId)) return@forEach
            val payload = cachedItem(cached, deletion.entryId)
                ?: return@forEach
            payload.put(
                "deleted_at",
                Instant.ofEpochMilli(deletion.deletedAt).toString(),
            )
            items.put(payload)
        }
        return items
    }

    private fun cachedItem(
        payload: JSONObject,
        entryId: String,
    ): JSONObject? {
        val items = payload.optJSONArray("items") ?: return null
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("id") == entryId) {
                return JSONObject(item.toString())
            }
        }
        return null
    }

    fun removeDelete(entryId: String) {
        writableDatabase.delete(
            "pending_deletes",
            "entry_id=?",
            arrayOf(entryId),
        )
    }

    fun removeDelete(entryId: String, attachmentId: String) {
        writableDatabase.delete(
            "pending_deletes",
            "entry_id=? AND attachment_id=?",
            arrayOf(entryId, attachmentId),
        )
    }

    fun markDeleteConfirmed(entryId: String, attachmentId: String) {
        writableDatabase.update(
            "pending_deletes",
            ContentValues().apply {
                put("confirmed_at", System.currentTimeMillis())
            },
            "entry_id=? AND attachment_id=?",
            arrayOf(entryId, attachmentId),
        )
    }

    fun withoutPendingDeletes(payload: JSONObject): JSONObject =
        JournalProtocol.applyPendingDeletes(
            payload,
            deletionTombstones(),
        )

    fun cachedTimelineSnapshot(): JSONObject =
        withoutPendingDeletes(rawCachedTimelineSnapshot())

    private fun rawCachedTimelineSnapshot(): JSONObject {
        val snapshots = buildList {
            readableDatabase.query(
                "timeline_cache",
                arrayOf("payload_json"),
                null,
                null,
                null,
                null,
                "date_key DESC, updated_at DESC",
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    runCatching {
                        JSONObject(cursor.getString(0))
                    }.getOrNull()?.let(::add)
                }
            }
        }
        return JournalProtocol.mergeTimelineSnapshots(snapshots)
    }

    fun restoreWindowsBackup(
        backupDatabase: File,
        extractedRoot: File,
        mediaCache: JournalMediaCache,
    ): JSONObject {
        val grouped = linkedMapOf<String, JSONArray>()
        var entryCount = 0
        var attachmentCount = 0
        SQLiteDatabase.openDatabase(
            backupDatabase.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        ).use { backup ->
            backup.rawQuery("PRAGMA quick_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    error("Backup database integrity check failed")
                }
            }
            val columns = mutableSetOf<String>()
            backup.rawQuery(
                "PRAGMA table_info(journal_entries)",
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    columns.add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
                }
            }
            val where = if ("deleted_at" in columns) {
                "WHERE deleted_at=''"
            } else {
                ""
            }
            backup.rawQuery(
                """
                SELECT * FROM journal_entries
                $where
                ORDER BY local_date, created_at_utc, sequence
                """.trimIndent(),
                null,
            ).use { entries ->
                while (entries.moveToNext()) {
                    val entryId = entries.string("id")
                    val localDate = entries.string("local_date")
                    val attachments = JSONArray()
                    backup.query(
                        "journal_attachments",
                        null,
                        "entry_id=?",
                        arrayOf(entryId),
                        null,
                        null,
                        "rowid ASC",
                    ).use { rows ->
                        while (rows.moveToNext()) {
                            val id = rows.string("id")
                            val fileName = rows.string("file_name")
                            val mimeType = rows.string("mime_type")
                            val relative = rows.string("storage_path")
                            val source = localBackupFile(
                                extractedRoot,
                                relative,
                            ) ?: continue
                            val cached = mediaCache.store(
                                id,
                                source,
                                fileName,
                                mimeType,
                            ) ?: continue
                            attachmentCount += 1
                            attachments.put(
                                JSONObject()
                                    .put("id", id)
                                    .put("file_name", fileName)
                                    .put("mime_type", mimeType)
                                    .put(
                                        "byte_size",
                                        rows.optLong("byte_size", 0),
                                    )
                                    .put("sha256", rows.string("sha256"))
                                    .put("storage_path", relative)
                                    .put(
                                        "thumbnail_path",
                                        rows.optString("thumbnail_path", ""),
                                    )
                                    .put(
                                        "width",
                                        rows.optLongOrNull("width"),
                                    )
                                    .put(
                                        "height",
                                        rows.optLongOrNull("height"),
                                    )
                                    .put(
                                        "duration_ms",
                                        rows.optLongOrNull("duration_ms"),
                                    )
                                    .put(
                                        "status",
                                        rows.optString("status", "ready"),
                                    )
                                    .put(
                                        "error",
                                        rows.optString("error", ""),
                                    )
                                    .put("pending", false)
                                    .put(
                                        "cached_path",
                                        cached.absolutePath,
                                    ),
                            )
                        }
                    }
                    val item = JSONObject()
                        .put("id", entryId)
                        .put(
                            "client_entry_id",
                            entries.string("client_entry_id"),
                        )
                        .put(
                            "created_at_utc",
                            entries.string("created_at_utc"),
                        )
                        .put("local_date", localDate)
                        .put(
                            "source_device",
                            entries.string("source_device"),
                        )
                        .put(
                            "source_name",
                            entries.string("source_name"),
                        )
                        .put("kind", entries.string("kind"))
                        .put("body", entries.string("body"))
                        .put(
                            "transcript",
                            entries.string("transcript"),
                        )
                        .put(
                            "tags",
                            JSONArray(
                                entries.string("tags_json").ifBlank { "[]" },
                            ),
                        )
                        .put(
                            "status",
                            entries.optString("status", "written"),
                        )
                        .put(
                            "is_private",
                            if ("is_private" in columns) {
                                entries.getInt(
                                    entries.getColumnIndexOrThrow("is_private"),
                                ) != 0
                            } else {
                                false
                            },
                        )
                        .put("attachments", attachments)
                    grouped.getOrPut(localDate) { JSONArray() }.put(item)
                    entryCount += 1
                }
            }
        }
        var importedDates = 0
        writableDatabase.beginTransaction()
        try {
            grouped.forEach { (dateKey, items) ->
                if (mergeTimelineDate(dateKey, JSONObject().put("items", items))) {
                    importedDates += 1
                }
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        return JSONObject()
            .put("status", "restored")
            .put("pendingCount", 0)
            .put("trashCount", 0)
            .put("dateCount", importedDates)
            .put("entryCount", entryCount)
            .put("fileCount", attachmentCount)
    }

    private fun localBackupFile(
        root: File,
        relative: String,
    ): File? {
        val normalized = relative.replace('\\', '/')
        if (
            normalized.isBlank() ||
            normalized.startsWith("/") ||
            normalized.split('/').any { it == ".." || it == "." }
        ) {
            return null
        }
        val canonicalRoot = root.canonicalFile
        val target = File(root, normalized).canonicalFile
        if (!target.path.startsWith(canonicalRoot.path + File.separator)) {
            return null
        }
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    private fun mergeTimelineDate(
        dateKey: String,
        incoming: JSONObject,
    ): Boolean {
        val existing = readableDatabase.query(
            "timeline_cache",
            arrayOf("payload_json"),
            "date_key=?",
            arrayOf(dateKey),
            null,
            null,
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                runCatching {
                    JSONObject(cursor.getString(0))
                }.getOrNull()
            } else {
                null
            }
        }
        val merged = if (existing == null) {
            incoming
        } else {
            JournalProtocol.mergeTimelineSnapshots(
                listOf(existing, incoming),
            )
        }
        val values = ContentValues().apply {
            put("payload_json", merged.toString())
            put("updated_at", System.currentTimeMillis())
        }
        return if (existing == null) {
            writableDatabase.insertOrThrow(
                "timeline_cache",
                null,
                values.apply { put("date_key", dateKey) },
            ) != -1L
        } else {
            writableDatabase.update(
                "timeline_cache",
                values,
                "date_key=?",
                arrayOf(dateKey),
            ) > 0
        }
    }

    fun restoreLocalBackup(
        backupDatabase: File,
        extractedRoot: File,
    ): JSONObject {
        if (!backupDatabase.isFile || backupDatabase.length() <= 0L) {
            error("Backup database is missing")
        }
        val pendingRows = mutableListOf<ContentValues>()
        val pendingEditRows = mutableListOf<ContentValues>()
        val trashedRows = mutableListOf<ContentValues>()
        val timelineRows = mutableListOf<Pair<String, JSONObject>>()
        SQLiteDatabase.openDatabase(
            backupDatabase.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        ).use { backup ->
            backup.rawQuery("PRAGMA quick_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    error("Backup database integrity check failed")
                }
            }
            backup.query(
                "outbox",
                null,
                null,
                null,
                null,
                null,
                "created_at ASC",
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    pendingRows.add(
                        ContentValues().apply {
                            put("id", cursor.string("id"))
                            put("kind", cursor.string("kind"))
                            put("body", cursor.string("body"))
                            put("tags_json", cursor.string("tags_json"))
                            put("created_at", cursor.string("created_at"))
                            put("files_json", cursor.string("files_json"))
                            put("status", cursor.string("status"))
                            put("error", cursor.string("error"))
                            put(
                                "is_private",
                                cursor.optLong("is_private", 0),
                            )
                            put(
                                "ai_excluded",
                                cursor.optLong("ai_excluded", 0),
                            )
                        },
                    )
                }
            }
            backup.query(
                "timeline_cache",
                arrayOf("date_key", "payload_json"),
                null,
                null,
                null,
                null,
                "date_key ASC",
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val payload = runCatching {
                        JSONObject(cursor.getString(1))
                    }.getOrNull() ?: continue
                    timelineRows.add(cursor.getString(0) to payload)
                }
            }
            backup.rawQuery(
                """
                SELECT 1 FROM sqlite_master
                WHERE type='table' AND name='pending_edits'
                """.trimIndent(),
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    backup.query(
                        "pending_edits",
                        null,
                        null,
                        null,
                        null,
                        null,
                        "updated_at ASC",
                    ).use { edits ->
                        while (edits.moveToNext()) {
                            pendingEditRows.add(
                                ContentValues().apply {
                                    put("entry_id", edits.string("entry_id"))
                                    put("body", edits.string("body"))
                                    put("tags_json", edits.string("tags_json"))
                                    put(
                                        "expected_revision",
                                        edits.string("expected_revision"),
                                    )
                                    put(
                                        "updated_at",
                                        edits.getLong(
                                            edits.getColumnIndexOrThrow(
                                                "updated_at",
                                            ),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            backup.rawQuery(
                """
                SELECT 1 FROM sqlite_master
                WHERE type='table' AND name='trashed_outbox'
                """.trimIndent(),
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    backup.query(
                        "trashed_outbox",
                        null,
                        null,
                        null,
                        null,
                        null,
                        "deleted_at ASC",
                    ).use { trashed ->
                        while (trashed.moveToNext()) {
                            trashedRows.add(
                                ContentValues().apply {
                                    put("id", trashed.string("id"))
                                    put("kind", trashed.string("kind"))
                                    put("body", trashed.string("body"))
                                    put("tags_json", trashed.string("tags_json"))
                                    put("created_at", trashed.string("created_at"))
                                    put("files_json", trashed.string("files_json"))
                                    put("status", trashed.string("status"))
                                    put("error", trashed.string("error"))
                                    put(
                                        "is_private",
                                        trashed.optLong("is_private", 0),
                                    )
                                    put(
                                        "ai_excluded",
                                        trashed.optLong("ai_excluded", 0),
                                    )
                                    put("deleted_at", trashed.string("deleted_at"))
                                },
                            )
                        }
                    }
                }
            }
        }

        val restoredFiles = copyRestoredFiles(extractedRoot)
        var importedPending = 0
        var importedEdits = 0
        var importedTrash = 0
        var importedDates = 0
        writableDatabase.beginTransaction()
        try {
            pendingRows.forEach { source ->
                val rewritten = rewriteOutboxFiles(
                    source.getAsString("files_json"),
                ) ?: return@forEach
                source.put("files_json", rewritten.toString())
                val inserted = writableDatabase.insertWithOnConflict(
                    "outbox",
                    null,
                    source,
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                if (inserted != -1L) importedPending += 1
            }
            pendingEditRows.forEach { source ->
                val inserted = writableDatabase.insertWithOnConflict(
                    "pending_edits",
                    null,
                    source,
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                if (inserted != -1L) importedEdits += 1
            }
            trashedRows.forEach { source ->
                val rewritten = rewriteOutboxFiles(
                    source.getAsString("files_json"),
                ) ?: return@forEach
                source.put("files_json", rewritten.toString())
                val inserted = writableDatabase.insertWithOnConflict(
                    "trashed_outbox",
                    null,
                    source,
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                if (inserted != -1L) importedTrash += 1
            }
            timelineRows.forEach { (dateKey, backupPayload) ->
                val rewritten = rewriteTimelineAttachmentPaths(backupPayload)
                val existing = readableDatabase.query(
                    "timeline_cache",
                    arrayOf("payload_json"),
                    "date_key=?",
                    arrayOf(dateKey),
                    null,
                    null,
                    null,
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        runCatching {
                            JSONObject(cursor.getString(0))
                        }.getOrNull()
                    } else {
                        null
                    }
                }
                val merged = if (existing == null) {
                    rewritten
                } else {
                    JournalProtocol.mergeTimelineSnapshots(
                        listOf(existing, rewritten),
                    )
                }
                val values = ContentValues().apply {
                    put("payload_json", merged.toString())
                    put("updated_at", System.currentTimeMillis())
                }
                val changed = if (existing == null) {
                    writableDatabase.insertOrThrow(
                        "timeline_cache",
                        null,
                        values.apply { put("date_key", dateKey) },
                    ) != -1L
                } else {
                    writableDatabase.update(
                        "timeline_cache",
                        values,
                        "date_key=?",
                        arrayOf(dateKey),
                    ) > 0
                }
                if (changed) importedDates += 1
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        return JSONObject()
            .put("status", "restored")
            .put("pendingCount", importedPending)
            .put("pendingEditCount", importedEdits)
            .put("trashCount", importedTrash)
            .put("dateCount", importedDates)
            .put("fileCount", restoredFiles)
    }

    fun restoreDatabaseSnapshot(snapshot: File) {
        require(snapshot.isFile && snapshot.length() > 0L) {
            "Restore database snapshot is missing."
        }
        writableDatabase.execSQL(
            "ATTACH DATABASE ? AS restore_snapshot",
            arrayOf(snapshot.absolutePath),
        )
        try {
            writableDatabase.beginTransaction()
            try {
                DATABASE_TABLES.forEach { table ->
                    if (!tableExists("restore_snapshot", table)) {
                        return@forEach
                    }
                    writableDatabase.execSQL(
                        "DELETE FROM main.$table",
                    )
                    writableDatabase.execSQL(
                        "INSERT INTO main.$table " +
                            "SELECT * FROM restore_snapshot.$table",
                    )
                }
                writableDatabase.setTransactionSuccessful()
            } finally {
                writableDatabase.endTransaction()
            }
        } finally {
            writableDatabase.execSQL(
                "DETACH DATABASE restore_snapshot",
            )
        }
    }

    private fun tableExists(database: String, table: String): Boolean =
        writableDatabase.rawQuery(
            "SELECT 1 FROM $database.sqlite_master " +
                "WHERE type='table' AND name=?",
            arrayOf(table),
        ).use { it.moveToFirst() }

    private fun copyRestoredFiles(extractedRoot: File): Int {
        var copied = 0
        val root = appFilesRoot.canonicalFile
        listOf(
            "files/journal-media",
            "files/journal-video-thumbnails",
            "files/journal-outbox",
            "files/journal-audio",
        ).forEach { relative ->
            val sourceRoot = File(extractedRoot, relative)
            if (!sourceRoot.isDirectory) return@forEach
            sourceRoot.walkTopDown()
                .filter { it.isFile && it.length() > 0L }
                .forEach { source ->
                    val child = source.relativeTo(sourceRoot)
                        .invariantSeparatorsPath
                    val target = File(
                        appFilesRoot,
                        relative.removePrefix("files/") + "/" + child,
                    ).canonicalFile
                    if (!target.path.startsWith(root.path + File.separator)) {
                        return@forEach
                    }
                    if (
                        target.isFile &&
                        target.length() == source.length()
                    ) {
                        return@forEach
                    }
                    target.parentFile?.mkdirs()
                    val temporary = File(target.path + ".restore.part")
                    source.inputStream().use { input ->
                        temporary.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (target.exists()) target.delete()
                    check(temporary.renameTo(target))
                    copied += 1
                }
        }
        return copied
    }

    private fun rewriteOutboxFiles(raw: String): JSONArray? {
        val source = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        val rewritten = JSONArray()
        for (index in 0 until source.length()) {
            val file = source.optJSONObject(index) ?: return null
            val path = rewriteFilePath(file.optString("path"))
                ?: return null
            rewritten.put(
                JSONObject(file.toString()).put("path", path),
            )
        }
        return rewritten
    }

    private fun rewriteTimelineAttachmentPaths(payload: JSONObject): JSONObject {
        val rewritten = JSONObject(payload.toString())
        val items = rewritten.optJSONArray("items") ?: return rewritten
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val attachments = item.optJSONArray("attachments") ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                listOf("cached_path", "local_path").forEach { key ->
                    val current = attachment.optString(key)
                    if (current.isBlank()) return@forEach
                    val path = rewriteFilePath(current)
                    if (path == null) {
                        attachment.remove(key)
                    } else {
                        attachment.put(key, path)
                    }
                }
            }
        }
        return rewritten
    }

    private fun rewriteFilePath(value: String): String? {
        if (value.isBlank()) return null
        val normalized = value.replace('\\', '/')
        val marker = "/files/"
        val markerIndex = normalized.indexOf(marker)
        if (markerIndex < 0) return null
        val relative = normalized.substring(markerIndex + marker.length)
        if (
            relative.isBlank() ||
            relative.startsWith("/") ||
            relative.split('/').any { it == ".." || it == "." }
        ) {
            return null
        }
        val root = appFilesRoot.canonicalFile
        val target = File(appFilesRoot, relative).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) {
            return null
        }
        return target
            .takeIf { it.isFile && it.length() > 0L }
            ?.absolutePath
    }

    fun markSent(id: String) {
        writableDatabase.delete("outbox", "id=?", arrayOf(id))
    }

    fun remoteEntryIdForClientId(clientEntryId: String): String {
        val wanted = clientEntryId.trim()
        if (wanted.isBlank()) return ""
        val items = cachedTimelineSnapshot().optJSONArray("items")
            ?: return ""
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            if (
                id.isNotBlank() &&
                !id.startsWith("local-") &&
                item.optString("client_entry_id") == wanted
            ) {
                return id
            }
        }
        return ""
    }

    fun markFailed(id: String, error: String) {
        writableDatabase.update(
            "outbox",
            ContentValues().apply {
                put("status", "failed")
                put("error", error.take(500))
            },
            "id=?",
            arrayOf(id),
        )
    }

    private fun attachmentBindingFilesJson(
        files: List<JournalPendingAttachment>,
    ): String = JSONArray().apply {
        files.forEach { item ->
            put(
                JSONObject()
                    .put("attachment_id", item.attachmentId)
                    .put("file", item.file.toJson()),
            )
        }
    }.toString()

    private fun parseAttachmentBindingFiles(
        raw: String,
    ): List<JournalPendingAttachment> {
        val array = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val attachmentId = item
                    .optString("attachment_id")
                    .trim()
                val file = item.optJSONObject("file") ?: continue
                if (attachmentId.isBlank()) continue
                add(
                    JournalPendingAttachment(
                        attachmentId = attachmentId,
                        file = OutboxFile(
                            path = file.optString("path"),
                            name = file.optString("name", "attachment"),
                            mimeType = file.optString(
                                "mime_type",
                                "application/octet-stream",
                            ),
                            byteSize = file.optLong("byte_size", 0L),
                            sha256 = file.optString("sha256", ""),
                            uploadId = file.optString("upload_id", ""),
                            uploadedBytes = file.optLong(
                                "uploaded_bytes",
                                0L,
                            ),
                        ),
                    ),
                )
            }
        }
    }

    private fun OutboxFile.toJson(): JSONObject =
        JSONObject()
            .put("path", path)
            .put("name", name)
            .put("mime_type", mimeType)
            .put("byte_size", byteSize)
            .put("sha256", sha256)
            .put("upload_id", uploadId)
            .put("uploaded_bytes", uploadedBytes)

    fun pendingByClientId(clientEntryId: String): OutboxItem? =
        pending().firstOrNull { it.id == clientEntryId }

    fun delete(id: String): OutboxItem? {
        val item = pendingByClientId(id) ?: return null
        writableDatabase.delete("outbox", "id=?", arrayOf(id))
        return item
    }

    fun deleteCachedFiles(item: OutboxItem) {
        item.files.forEach { attachment ->
            runCatching { File(attachment.path).delete() }
        }
    }

    companion object {
        private val DATABASE_TABLES = listOf(
            "outbox",
            "timeline_cache",
            "ying_sessions",
            "ying_runs",
            "ying_tool_events",
            "pending_deletes",
            "pending_edits",
            "pending_privacy",
            "pending_flags",
            "pending_attachment_binds",
            "trashed_outbox",
        )
    }
}

object JournalProtocol {
    fun nowIso(): String =
        java.time.Instant.now().toString()

    fun isRetryableStoredError(error: String): Boolean {
        val value = error.lowercase()
        return value.contains("http 5") ||
            value.contains("timeout") ||
            value.contains("timed out") ||
            value.contains("unknownhost") ||
            value.contains("unable to resolve host") ||
            value.contains("failed to connect") ||
            value.contains("connection")
    }

    fun entryJson(
        item: OutboxItem,
        sourceName: String,
    ): JSONObject = JSONObject()
        .put("client_entry_id", item.id)
        .put("source_device", "phone")
        .put("source_name", sourceName)
        .put("kind", item.kind)
        .put("body", item.body)
        .put("transcript", if (item.kind == "voice") item.body else "")
        .put("tags", JSONArray(item.tags))
        .put("is_private", item.isPrivate)
        .put("ai_excluded", item.aiExcluded)
        .put("created_at", item.createdAt)

    fun timelineItemJson(
        item: OutboxItem,
        sourceName: String,
        syncPending: Boolean = true,
    ): JSONObject {
        val effectiveSyncPending =
            syncPending &&
                (
                    item.status == "pending" ||
                        isRetryableStoredError(item.error)
                    )
        val localTime = Instant.parse(item.createdAt)
            .atZone(ZoneId.of("Asia/Shanghai"))
        return JSONObject()
            .put("id", "local-${item.id}")
            .put("client_entry_id", item.id)
            .put("created_at_utc", item.createdAt)
            .put("local_date", localTime.toLocalDate().toString())
            .put("source_device", "phone")
            .put("source_name", sourceName)
            .put("kind", item.kind)
            .put("body", item.body)
            .put("transcript", if (item.kind == "voice") item.body else "")
            .put("tags", JSONArray(item.tags))
            .put("is_private", item.isPrivate)
            .put("ai_excluded", item.aiExcluded)
            .put("is_favorite", false)
            .put("is_pinned", false)
            .put("is_archived", false)
            .put("status", item.status)
            .put("local_pending", true)
            .put("sync_pending", effectiveSyncPending)
            .put("sync_error", item.error)
            .put(
                "attachments",
                JSONArray().apply {
                    item.files.forEachIndexed { index, file ->
                        put(
                            JSONObject()
                                .put("id", "local-${item.id}-$index")
                                .put("file_name", file.name)
                                .put("mime_type", file.mimeType)
                                .put("local_path", file.path)
                                .put("byte_size", file.byteSize)
                                .put("sha256", file.sha256)
                                .put("upload_id", file.uploadId)
                                .put(
                                    "uploaded_bytes",
                                    file.uploadedBytes,
                                )
                                .put(
                                    "transfer_state",
                                    JournalMediaTransferState.from(
                                        item.status,
                                        item.error,
                                        file.uploadedBytes,
                                    ).name.lowercase(),
                                )
                                .put("pending", effectiveSyncPending),
                        )
                    }
                },
            )
    }

    fun withoutDeletedEntries(
        payload: JSONObject,
        deletedIds: Set<String>,
    ): JSONObject {
        if (deletedIds.isEmpty()) return payload
        val items = payload.optJSONArray("items") ?: return payload
        val filtered = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("id") !in deletedIds) {
                filtered.put(item)
            }
        }
        return JSONObject(payload.toString()).put("items", filtered)
    }

    fun applyPendingDeletes(
        payload: JSONObject,
        deletes: List<JournalPendingDelete>,
    ): JSONObject {
        if (deletes.isEmpty()) return payload
        val fullDeletes = deletes
            .filter { it.attachmentId.isBlank() }
            .mapTo(mutableSetOf()) { it.entryId }
        val attachmentDeletes = deletes
            .filter { it.attachmentId.isNotBlank() }
            .groupBy(
                keySelector = { it.entryId },
                valueTransform = { it.attachmentId },
            )
        val items = payload.optJSONArray("items") ?: return payload
        val filtered = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val entryId = item.optString("id")
            val clientEntryId = item.optString("client_entry_id")
            if (
                entryId in fullDeletes ||
                clientEntryId in fullDeletes
            ) {
                continue
            }
            val removedAttachments =
                (
                    attachmentDeletes[entryId].orEmpty() +
                        attachmentDeletes[clientEntryId].orEmpty()
                    ).toSet()
            if (removedAttachments.isNotEmpty()) {
                val attachments = item.optJSONArray("attachments")
                if (attachments != null) {
                    val remaining = JSONArray()
                    for (attachmentIndex in 0 until attachments.length()) {
                        val attachment = attachments.optJSONObject(
                            attachmentIndex,
                        ) ?: continue
                        if (attachment.optString("id") !in removedAttachments) {
                            remaining.put(attachment)
                        }
                    }
                    item.put("attachments", remaining)
                }
            }
            filtered.put(item)
        }
        return JSONObject(payload.toString()).put("items", filtered)
    }

    fun mergePendingItems(
        payload: JSONObject,
        pendingItems: JSONArray,
    ): JSONObject {
        val merged = JSONArray()
        val seenClientIds = mutableSetOf<String>()
        val existing = payload.optJSONArray("items") ?: JSONArray()
        for (index in 0 until existing.length()) {
            val item = existing.optJSONObject(index) ?: continue
            val clientId = item.optString("client_entry_id")
            if (clientId.isNotBlank()) seenClientIds.add(clientId)
            merged.put(item)
        }
        for (index in 0 until pendingItems.length()) {
            val item = pendingItems.optJSONObject(index) ?: continue
            val clientId = item.optString("client_entry_id")
            if (clientId.isNotBlank() && !seenClientIds.add(clientId)) continue
            merged.put(item)
        }
        return JSONObject(payload.toString())
            .put("items", merged)
            .put("pending", pendingItems.length())
    }

    fun withoutInactiveLocalPending(
        payload: JSONObject,
        activeClientIds: Set<String>,
    ): JSONObject {
        val items = payload.optJSONArray("items") ?: return payload
        val filtered = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (
                item.optBoolean("local_pending", false) &&
                item.optString("client_entry_id") !in activeClientIds
            ) {
                continue
            }
            filtered.put(item)
        }
        return JSONObject(payload.toString()).put("items", filtered)
    }

    fun mergeTimelineSnapshots(
        snapshots: List<JSONObject>,
    ): JSONObject {
        val merged = JSONArray()
        val seen = mutableSetOf<String>()
        snapshots.forEach { snapshot ->
            val items = snapshot.optJSONArray("items") ?: return@forEach
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val key = item.optString("id")
                    .ifBlank { item.optString("client_entry_id") }
                if (key.isNotBlank() && !seen.add(key)) continue
                merged.put(item)
            }
        }
        return JSONObject().put("items", merged)
    }

    fun mergeTimelinePreservingLocal(
        local: JSONObject,
        incoming: JSONObject,
    ): JSONObject {
        val merged = linkedMapOf<String, JSONObject>()
        val localItems = local.optJSONArray("items") ?: JSONArray()
        for (index in 0 until localItems.length()) {
            val item = localItems.optJSONObject(index) ?: continue
            val key = item.optString("id")
                .ifBlank { item.optString("client_entry_id") }
            if (key.isNotBlank()) merged[key] = JSONObject(item.toString())
        }
        val incomingItems = incoming.optJSONArray("items") ?: JSONArray()
        for (index in 0 until incomingItems.length()) {
            val item = incomingItems.optJSONObject(index) ?: continue
            val key = item.optString("id")
                .ifBlank { item.optString("client_entry_id") }
            if (key.isNotBlank()) merged[key] = JSONObject(item.toString())
        }
        return JSONObject().put(
            "items",
            JSONArray().apply { merged.values.forEach(::put) },
        )
    }

    fun applyPeerSyncItems(
        current: JSONObject,
        incomingItems: JSONArray,
        deletedClientIds: Set<String>,
    ): JSONObject {
        val merged = linkedMapOf<String, JSONObject>()
        val localItems = current.optJSONArray("items") ?: JSONArray()
        for (index in 0 until localItems.length()) {
            val item = localItems.optJSONObject(index) ?: continue
            val key = peerTimelineKey(item)
            if (key.isBlank() || key in deletedClientIds) continue
            merged[key] = JSONObject(item.toString())
        }
        for (index in 0 until incomingItems.length()) {
            val item = incomingItems.optJSONObject(index) ?: continue
            val key = peerTimelineKey(item)
            if (key.isBlank() || key in deletedClientIds) continue
            merged[key] = JSONObject(item.toString())
        }
        return JSONObject().put(
            "items",
            JSONArray().apply { merged.values.forEach(::put) },
        )
    }

    private fun peerTimelineKey(item: JSONObject): String =
        item.optString("client_entry_id")
            .ifBlank { item.optString("id") }
            .trim()

    fun applyEditToTimeline(
        payload: JSONObject,
        entryId: String,
        body: String,
        tags: List<String>,
    ): Boolean {
        val items = payload.optJSONArray("items") ?: return false
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("id") != entryId) continue
            item.put("body", body)
            item.put("tags", JSONArray(tags))
            item.remove("local_edit_pending")
            return true
        }
        return false
    }

    fun applyFlagsToTimeline(
        payload: JSONObject,
        pending: List<JournalPendingFlags>,
    ): JSONObject {
        if (pending.isEmpty()) return payload
        val byEntryId = pending.associateBy { it.entryId }
        val items = payload.optJSONArray("items") ?: return payload
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val state = byEntryId[item.optString("id")]
                ?: byEntryId[item.optString("client_entry_id")]
                ?: continue
            item.put("is_favorite", state.isFavorite)
            item.put("is_pinned", state.isPinned)
            item.put("is_archived", state.isArchived)
            item.put("local_flags_pending", true)
        }
        return payload
    }

}

private fun Cursor.string(column: String): String =
    getString(getColumnIndexOrThrow(column))

private fun Cursor.optString(column: String, fallback: String): String {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) fallback else getString(index)
}

private fun Cursor.optLong(column: String, fallback: Long): Long {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) fallback else getLong(index)
}

private fun Cursor.optLongOrNull(column: String): Long? {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) null else getLong(index)
}
