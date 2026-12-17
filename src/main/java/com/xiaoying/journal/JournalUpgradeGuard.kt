package com.xiaoying.journal

import android.content.Context

object JournalUpgradeGuard {
    private const val PREFERENCES = "journal-upgrade-guard"
    private const val LAST_VERSION = "last_checkpoint_version"
    private const val PENDING_LOCAL_CHECKPOINT =
        "pending_local_checkpoint"
    private const val LAST_LOCAL_CHECKPOINT = "last_local_checkpoint"

    fun prepareBeforeMigrations(
        context: Context,
    ): JournalUpgradeSnapshot.Checkpoint? {
        val preferences = context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE,
        )
        val currentVersion = currentVersion(context)
        val lastVersion = preferences.getString(
            LAST_VERSION,
            "",
        ).orEmpty()
        if (lastVersion.isBlank() && currentVersion.isNotBlank()) {
            preferences.edit()
                .putString(LAST_VERSION, currentVersion)
                .apply()
            return null
        }
        if (
            !JournalUpgradeSnapshot.shouldCapture(
                lastVersion,
                currentVersion,
            )
        ) {
            return null
        }
        val database = context.getDatabasePath(
            "journal-outbox.sqlite3",
        )
        if (!database.isFile || database.length() <= 0L) {
            preferences.edit()
                .putString(LAST_VERSION, currentVersion)
                .apply()
            return null
        }
        val checkpoint = JournalUpgradeSnapshot.capture(
            context,
            lastVersion,
            currentVersion,
        ) ?: return null
        preferences.edit()
            .putString(
                PENDING_LOCAL_CHECKPOINT,
                checkpoint.file.absolutePath,
            )
            .putString(
                LAST_LOCAL_CHECKPOINT,
                checkpoint.file.absolutePath,
            )
            .apply()
        return checkpoint
    }

    fun checkpointIfNeeded(
        context: Context,
        outbox: JournalOutbox,
    ): Boolean {
        val preferences = context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE,
        )
        val currentVersion = currentVersion(context)
        val lastVersion = preferences.getString(
            LAST_VERSION,
            "",
        ).orEmpty()
        if (lastVersion.isBlank() && currentVersion.isNotBlank()) {
            preferences.edit()
                .putString(LAST_VERSION, currentVersion)
                .apply()
            return false
        }
        val snapshot = outbox.cachedTimelineSnapshot()
        val items = snapshot.optJSONArray("items") ?: return false
        if (
            !shouldCheckpoint(
                lastVersion,
                currentVersion,
                items.length() > 0,
            )
        ) {
            return false
        }
        val backup = runCatching {
            JournalExternalBackup.createNow(context, outbox)
        }.getOrNull()
        val pendingLocal = preferences.getString(
            PENDING_LOCAL_CHECKPOINT,
            "",
        ).orEmpty().takeIf {
            it.isNotBlank() &&
                java.io.File(it).isFile &&
                runCatching {
                    JournalBackupArchive.verify(java.io.File(it))
                }.isSuccess
        }
        if (backup == null && pendingLocal == null) return false
        preferences.edit()
            .putString(LAST_VERSION, currentVersion)
            .apply {
                if (backup != null) {
                    putString("last_checkpoint_uri", backup.toString())
                }
                if (pendingLocal != null) {
                    putString(LAST_LOCAL_CHECKPOINT, pendingLocal)
                    remove(PENDING_LOCAL_CHECKPOINT)
                }
            }
            .apply()
        return true
    }

    fun latestLocalCheckpoint(context: Context): java.io.File? =
        JournalUpgradeSnapshot.latest(context)

    fun shouldCheckpoint(
        lastVersion: String,
        currentVersion: String,
        hasContent: Boolean,
    ): Boolean =
        lastVersion.isNotBlank() &&
            currentVersion.isNotBlank() &&
            lastVersion != currentVersion &&
            hasContent

    private fun currentVersion(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(
                context.packageName,
                0,
            ).versionName.orEmpty()
        }.getOrDefault("")
}
