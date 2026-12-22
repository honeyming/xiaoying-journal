package com.xiaoying.journal

interface YingVoiceClient {
    interface Listener {
        fun onOpen()
        fun onEvent(event: YingVoiceEvent)
        fun onClosed()
        fun onFailure(message: String)
    }

    val isConnected: Boolean

    fun connect(): Boolean

    fun sendStart(
        conversationId: String,
        surface: String,
        context: String,
        allowCloud: Boolean,
    ): Boolean

    fun sendAudio(pcm16k: ByteArray): Boolean

    fun sendCancel(playedMs: Int): Boolean

    fun sendToolResult(callId: String, output: String): Boolean = false

    fun disconnect(graceful: Boolean = true): Boolean
}
