package com.xiaoying.journal

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class JournalWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = JournalWidgetSnapshotStore(
            java.io.File(
                context.filesDir,
                SNAPSHOT_FILE,
            ),
        ).load()
        val views = RemoteViews(context.packageName, R.layout.journal_widget)
        views.setTextViewText(
            R.id.journalWidgetSubtitle,
            snapshot.subtitle,
        )
        views.setOnClickPendingIntent(
            R.id.journalWidgetCard,
            activityIntent(context, null, 100),
        )
        views.setOnClickPendingIntent(
            R.id.journalWidgetWrite,
            activityIntent(context, JournalQuickCapture.TEXT_ACTION, 101),
        )
        views.setOnClickPendingIntent(
            R.id.journalWidgetVoice,
            activityIntent(context, JournalQuickCapture.VOICE_ACTION, 102),
        )
        views.setOnClickPendingIntent(
            R.id.journalWidgetPhoto,
            activityIntent(context, JournalQuickCapture.PHOTO_ACTION, 103),
        )
        views.setOnClickPendingIntent(
            R.id.journalWidgetMood,
            activityIntent(context, JournalQuickCapture.MOOD_ACTION, 104),
        )
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val SNAPSHOT_FILE = "journal-widget-snapshot.json"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                android.content.ComponentName(
                    context,
                    JournalWidgetProvider::class.java,
                ),
            )
            if (ids.isEmpty()) return
            val intent = Intent(
                context,
                JournalWidgetProvider::class.java,
            ).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }

    private fun activityIntent(
        context: Context,
        action: String?,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, JournalMainActivity::class.java).apply {
            this.action = action ?: Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
