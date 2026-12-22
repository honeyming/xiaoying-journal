package com.xiaoying.journal

import org.json.JSONObject

sealed interface YingVoiceEvent {
    data class Ready(
        val provider: String = "",
        val model: String = "",
    ) : YingVoiceEvent

    data object Listening : YingVoiceEvent
    data class Reconnecting(
        val attempt: Int,
        val maxAttempts: Int,
    ) : YingVoiceEvent
    data class AsrPartial(val text: String) : YingVoiceEvent
    data class AsrFinal(val text: String) : YingVoiceEvent
    data object Thinking : YingVoiceEvent
    data class ReplyDelta(val text: String) : YingVoiceEvent
    data class AudioChunk(
        val pcm24k: ByteArray,
        val sampleRate: Int = 24_000,
    ) : YingVoiceEvent

    data object Speaking : YingVoiceEvent
    data class Canceled(val playedMs: Int) : YingVoiceEvent
    data class ReplyDone(val text: String) : YingVoiceEvent
    data class ToolRequest(
        val callId: String,
        val name: String,
        val arguments: JSONObject,
    ) : YingVoiceEvent

    data class Error(
        val code: String,
        val message: String,
        val retryable: Boolean = true,
    ) : YingVoiceEvent

    data class Unknown(val type: String) : YingVoiceEvent
}
