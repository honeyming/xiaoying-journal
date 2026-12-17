package com.xiaoying.journal

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

class JournalLiveClient(
    private val settings: JournalSettings,
    private val onEvent: (JSONObject) -> Unit,
    private val onDisconnected: () -> Unit,
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    @Volatile private var socket: WebSocket? = null

    fun start() {
        if (!settings.isConfigured || socket != null) return
        val wsUrl = settings.serverUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") +
            "/v1/journal/stream"
        val request = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer ${settings.token}")
            .build()
        val connected = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val event = runCatching { JSONObject(text) }.getOrNull() ?: return
                    if (event.optString("type") != "ping") onEvent(event)
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    throwable: Throwable,
                    response: Response?,
                ) {
                    if (socket === webSocket) {
                        socket = null
                        onDisconnected()
                    }
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) {
                    if (socket === webSocket) {
                        socket = null
                        onDisconnected()
                    }
                }
            },
        )
        socket = connected
    }

    fun stop() {
        val current = socket
        socket = null
        if (current == null) return
        client.dispatcher.executorService.execute {
            runCatching { current.cancel() }
        }
    }
}
