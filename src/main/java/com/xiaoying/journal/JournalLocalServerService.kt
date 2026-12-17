package com.xiaoying.journal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject


class JournalLocalServerService : Service() {
    private var server: JournalLocalServer? = null
    private var discoveryBeacon: JournalLocalDiscoveryBeacon? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var connectivityManager: ConnectivityManager? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            discoveryBeacon?.stop()
            discoveryBeacon = null
            stopServer()
            stopSelf()
            return START_NOT_STICKY
        }
        startServer()
        startDiscoveryBeacon()
        registerNetworkUpdates()
        startInForeground()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterNetworkUpdates()
        discoveryBeacon?.stop()
        discoveryBeacon = null
        stopServer()
        super.onDestroy()
    }

    private fun startServer() {
        if (server != null) return
        val settings = JournalSettings.load(this)
        if (settings.token.isBlank() && !settings.mcpReadEnabled) return
        server = runCatching {
            JournalLocalServer(this).also { it.start() }
        }.onFailure {
            updateNotification("手机服务启动失败：${it.message.orEmpty()}")
        }.getOrNull()
        running = server != null
    }

    private fun stopServer() {
        server?.stop()
        server = null
        running = false
    }

    private fun startDiscoveryBeacon() {
        if (server == null || discoveryBeacon != null) return
        discoveryBeacon = JournalLocalDiscoveryBeacon {
            JournalLocalServer.localAddresses().map { address ->
                "http://$address:$PORT/mcp"
            }
        }.also(JournalLocalDiscoveryBeacon::start)
    }

    private fun startInForeground() {
        val notification = notification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerNetworkUpdates() {
        if (networkCallback != null) return
        val manager = getSystemService(
            Context.CONNECTIVITY_SERVICE,
        ) as ConnectivityManager
        connectivityManager = manager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateNotification()
            }

            override fun onLost(network: Network) {
                updateNotification()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                updateNotification()
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onSuccess { networkCallback = callback }
    }

    private fun unregisterNetworkUpdates() {
        val manager = connectivityManager
        val callback = networkCallback
        if (manager != null && callback != null) {
            runCatching { manager.unregisterNetworkCallback(callback) }
        }
        connectivityManager = null
        networkCallback = null
    }

    private fun updateNotification() {
        val manager = getSystemService(
            Context.NOTIFICATION_SERVICE,
        ) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification())
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(
            Context.NOTIFICATION_SERVICE,
        ) as NotificationManager
        manager.notify(
            NOTIFICATION_ID,
            notificationBuilder()
                .setContentText(message)
                .build(),
        )
    }

    private fun notification(): Notification {
        return notificationBuilder().build()
    }

    private fun notificationBuilder(): Notification.Builder {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, JournalMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, JournalLocalServerService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_blank)
            .setColor(android.graphics.Color.TRANSPARENT)
            .setBadgeIconType(Notification.BADGE_ICON_NONE)
            .setNumber(0)
            .setContentTitle("小樱随记")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "停止",
                    stop,
                ).build(),
            )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(
            Context.NOTIFICATION_SERVICE,
        ) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "小樱随记",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "在本机提供小樱随记数据 API"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    companion object {
        const val PORT = 8789
        private const val CHANNEL_ID = "xiaoying-phone-server-silent"
        private const val NOTIFICATION_ID = 2190
        private const val ACTION_STOP =
            "com.xiaoying.journal.STOP_PHONE_SERVER"
        @Volatile private var running = false

        fun start(context: Context) {
            val settings = JournalSettings.load(context)
            if (settings.token.isBlank() && !settings.mcpReadEnabled) return
            ContextCompat.startForegroundService(
                context,
                Intent(context, JournalLocalServerService::class.java),
            )
        }

        fun stop(context: Context) {
            running = false
            context.stopService(
                Intent(context, JournalLocalServerService::class.java),
            )
        }

        fun status(context: Context): JSONObject {
            val endpointItems =
                JournalLocalServer.networkEndpoints(PORT)
            val addresses = endpointItems.map { it.address }
            val endpoints = JSONArray()
            val endpointDetails = JSONArray()
            endpointItems.forEach { endpoint ->
                endpoints.put(
                    endpoint.url.removeSuffix("/mcp"),
                )
                endpointDetails.put(endpoint.toJson())
            }
            return JSONObject()
                .put("running", running)
                .put("writeEnabled", running)
                .put("port", PORT)
                .put("tokenConfigured", JournalSettings.load(context).token.isNotBlank())
                .put(
                    "mcpReadEnabled",
                    JournalSettings.load(context).mcpReadEnabled,
                )
                .put("addresses", JSONArray(addresses))
                .put("endpoints", endpoints)
                .put("endpointDetails", endpointDetails)
        }
    }
}
