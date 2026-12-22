package com.xiaoying.journal

enum class YingVoiceState {
    Idle,
    Connecting,
    Listening,
    Thinking,
    Speaking,
    Interrupted,
    Reconnecting,
    Error,
}

class YingVoiceSessionController {
    var state: YingVoiceState = YingVoiceState.Idle
        private set

    var queuedAudioBytes: Int = 0
        private set

    private var generation: Long = 0L

    fun beginSession(): Long {
        generation += 1
        queuedAudioBytes = 0
        state = YingVoiceState.Connecting
        return generation
    }

    fun reconnect(): Long {
        generation += 1
        queuedAudioBytes = 0
        state = YingVoiceState.Reconnecting
        return generation
    }

    fun apply(
        event: YingVoiceEvent,
        generation: Long = this.generation,
    ): Boolean {
        if (generation != this.generation) return false
        when (event) {
            is YingVoiceEvent.Ready -> {
                if (state == YingVoiceState.Idle) {
                    state = YingVoiceState.Connecting
                }
            }
            YingVoiceEvent.Listening -> {
                state = YingVoiceState.Listening
                queuedAudioBytes = 0
            }
            is YingVoiceEvent.Reconnecting -> {
                state = YingVoiceState.Reconnecting
                queuedAudioBytes = 0
            }
            is YingVoiceEvent.AsrPartial -> {
                if (
                    state == YingVoiceState.Connecting ||
                    state == YingVoiceState.Thinking
                ) {
                    state = YingVoiceState.Listening
                }
            }
            is YingVoiceEvent.AsrFinal -> {
                state = YingVoiceState.Thinking
            }
            YingVoiceEvent.Thinking -> {
                state = YingVoiceState.Thinking
            }
            is YingVoiceEvent.ReplyDelta -> {
                if (state == YingVoiceState.Listening) {
                    state = YingVoiceState.Thinking
                }
            }
            is YingVoiceEvent.AudioChunk -> {
                state = YingVoiceState.Speaking
                queuedAudioBytes += event.pcm24k.size
            }
            YingVoiceEvent.Speaking -> {
                state = YingVoiceState.Speaking
            }
            is YingVoiceEvent.Canceled -> {
                state = YingVoiceState.Listening
                queuedAudioBytes = 0
            }
            is YingVoiceEvent.ReplyDone -> {
                state = YingVoiceState.Listening
                queuedAudioBytes = 0
            }
            is YingVoiceEvent.ToolRequest -> {
                state = YingVoiceState.Thinking
            }
            is YingVoiceEvent.Error -> {
                state = YingVoiceState.Error
                queuedAudioBytes = 0
            }
            is YingVoiceEvent.Unknown -> Unit
        }
        return true
    }

    fun onLocalBargeIn(
        generation: Long = this.generation,
    ): Boolean {
        if (generation != this.generation) return false
        if (
            state == YingVoiceState.Speaking ||
            state == YingVoiceState.Thinking
        ) {
            state = YingVoiceState.Listening
            queuedAudioBytes = 0
        }
        return true
    }

    fun stop() {
        generation += 1
        state = YingVoiceState.Idle
        queuedAudioBytes = 0
    }
}
