package com.xiaoying.journal

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.time.Instant
import org.json.JSONObject

object JournalExternalBackup {
    private const val PREFERENCES = "journal-safety-backup"
    private const val LAST_CREATED = "last_created"
    private const val FOLDER = "XiaoyingJournal"
    private const val INTERVAL_MS = 15 * 60 * 1000L
    private const val KEEP_BACKUPS = 5

    data class BackupFile(
        val uri: Uri,
        val name: String,
        val dateAdded: Long,
    )

    fun maybeCreate(context: Context, outbox: JournalOutbox): Uri? =
        create(context, outbox, force = false)

    fun createNow(context: Context, outbox: JournalOutbox): Uri? =
        create(context, outbox, force = true)

    private fun create(
        context: Context,
        outbox: JournalOutbox,
        force: Boolean,
    ): Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val preferences = context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE,
        )
        val now = System.currentTimeMillis()
        if (
            !force &&
            now - preferences.getLong(LAST_CREATED, 0L) < INTERVAL_MS
        ) {
            return null
        }
        val cached = outbox.cachedTimelineSnapshot()
        val items = cached.optJSONArray("items") ?: return null
        if (items.length() == 0) return null
        val password = JournalSettings.load(context).token
        if (password.isBlank()) return null

        return JournalBackupAssets.buildSafety(context, outbox).use { assets ->
            if (assets.entries.isEmpty()) return null
            val stamp = Instant.now().toString()
                .replace(":", "-")
                .replace(".", "-")
            val plain = File(
                context.cacheDir,
                "xiaoying-auto-backup-$stamp.zip",
            )
            val temporary = File(
                context.cacheDir,
                "xiaoying-auto-backup-$stamp.xyjb",
            )
            try {
                val manifest = JSONObject()
                    .put("format", "xiaoying-journal-backup-v1")
                    .put("created_at", Instant.now().toString())
                    .put("source", "phone-safety-backup")
                    .put("files", assets.entries.size)
                JournalBackupArchive.write(
                    output = plain,
                    entries = assets.entries,
                    manifest = manifest,
                )
                JournalBackupArchive.verify(plain)
                JournalBackupCipher.encrypt(
                    plain,
                    temporary,
                    password,
                )
                val uri = publish(context, temporary, stamp) ?: return null
                prune(context)
                preferences.edit()
                    .putLong(LAST_CREATED, now)
                    .apply()
                uri
            } finally {
                plain.delete()
                temporary.delete()
            }
        }
    }

    fun latest(context: Context): BackupFile? {
        if (Build.VERSION.SDK_INT < 29) return null
        val resolver = context.contentResolver
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_ADDED,
            ),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf(
                "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/",
                "xiaoying-auto-%.xyjb",
            ),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return BackupFile(
                    uri = ContentUris.withAppendedId(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        cursor.getLong(0),
                    ),
                    name = cursor.getString(1),
                    dateAdded = cursor.getLong(2),
                )
            }
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun publish(
        context: Context,
        source: File,
        stamp: String,
    ): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(
                MediaStore.MediaColumns.DISPLAY_NAME,
                "xiaoying-auto-$stamp.xyjb",
            )
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                "application/octet-stream",
            )
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values,
        ) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: error("Could not open safety backup")
            resolver.update(
                uri,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                },
                null,
                null,
            )
            uri
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun prune(context: Context) {
        val resolver = context.contentResolver
        val rows = mutableListOf<Long>()
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf(
                "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/",
                "xiaoying-auto-%.xyjb",
            ),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            while (cursor.moveToNext()) rows.add(cursor.getLong(0))
        }
        rows.drop(KEEP_BACKUPS).forEach { id ->
            resolver.delete(
                ContentUris.withAppendedId(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    id,
                ),
                null,
                null,
            )
        }
    }
}
