package com.xiaoying.journal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class YingForegroundTaskService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra(EXTRA_TITLE)
            ?.take(120)
            ?.ifBlank { null }
            ?: "Ying is working"
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText("Running locally on this phone")
            .setOngoing(true)
            .setSilent(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        return START_NOT_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Ying background tasks",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Phone-local long-running Ying work"
                setShowBadge(false)
            },
        )
    }

    companion object {
        private const val CHANNEL_ID = "ying-runtime-tasks"
        private const val NOTIFICATION_ID = 7319
        private const val EXTRA_TITLE = "title"
        private const val ACTION_STOP = "stop"

        fun start(context: Context, title: String) {
            val intent = Intent(context, YingForegroundTaskService::class.java)
                .putExtra(EXTRA_TITLE, title)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(
                Intent(context, YingForegroundTaskService::class.java),
            )
        }
    }
}
