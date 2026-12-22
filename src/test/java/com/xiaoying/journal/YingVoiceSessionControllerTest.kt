package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingVoiceSessionControllerTest {
    @Test
    fun listeningToThinkingToSpeakingFollowsServerEvents() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()

        controller.apply(YingVoiceEvent.Listening, generation)
        assertEquals(YingVoiceState.Listening, controller.state)
        controller.apply(YingVoiceEvent.AsrFinal("你好"), generation)
        assertEquals(YingVoiceState.Thinking, controller.state)
        controller.apply(YingVoiceEvent.AudioChunk(byteArrayOf(1, 2)), generation)
        assertEquals(YingVoiceState.Speaking, controller.state)
        assertEquals(2, controller.queuedAudioBytes)
    }

    @Test
    fun speakingToListeningOnBargeInClearsStaleAudio() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()
        controller.apply(YingVoiceEvent.Speaking, generation)
        controller.apply(
            YingVoiceEvent.AudioChunk(byteArrayOf(1, 2)),
            generation,
        )

        controller.onLocalBargeIn(generation)

        assertEquals(YingVoiceState.Listening, controller.state)
        assertEquals(0, controller.queuedAudioBytes)
    }

    @Test
    fun canceledAndReplyDoneReturnToListeningWithoutQueuedAudio() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()
        controller.apply(YingVoiceEvent.Speaking, generation)
        controller.apply(YingVoiceEvent.AudioChunk(ByteArray(8)), generation)

        controller.apply(YingVoiceEvent.Canceled(125), generation)
        assertEquals(YingVoiceState.Listening, controller.state)
        assertEquals(0, controller.queuedAudioBytes)

        controller.apply(YingVoiceEvent.AudioChunk(ByteArray(6)), generation)
        controller.apply(YingVoiceEvent.ReplyDone("ok"), generation)
        assertEquals(YingVoiceState.Listening, controller.state)
        assertEquals(0, controller.queuedAudioBytes)
    }

    @Test
    fun staleGenerationNeverMutatesNewSession() {
        val controller = YingVoiceSessionController()
        val oldGeneration = controller.beginSession()
        controller.apply(
            YingVoiceEvent.Error("provider_error", "stale"),
            oldGeneration,
        )
        assertTrue(controller.state == YingVoiceState.Error)

        val newGeneration = controller.beginSession()
        controller.apply(YingVoiceEvent.Listening, oldGeneration)
        controller.apply(
            YingVoiceEvent.Error("provider_error", "stale"),
            oldGeneration,
        )

        assertEquals(YingVoiceState.Connecting, controller.state)
        assertTrue(controller.apply(YingVoiceEvent.Listening, oldGeneration).not())
        controller.apply(YingVoiceEvent.Listening, newGeneration)
        assertEquals(YingVoiceState.Listening, controller.state)
    }

    @Test
    fun stopReturnsIdleAndRejectsQueuedPcmFromOldSession() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()
        controller.apply(YingVoiceEvent.AudioChunk(ByteArray(8)), generation)
        assertFalse(controller.state == YingVoiceState.Idle)

        controller.stop()

        assertEquals(YingVoiceState.Idle, controller.state)
        assertEquals(0, controller.queuedAudioBytes)
        assertFalse(
            controller.apply(
                YingVoiceEvent.AudioChunk(ByteArray(8)),
                generation,
            ),
        )
    }

    @Test
    fun toolRequestKeepsThinkingState() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()
        controller.apply(YingVoiceEvent.Listening, generation)
        controller.apply(
            YingVoiceEvent.ToolRequest(
                callId = "c1",
                name = "summarize_post",
                arguments = org.json.JSONObject(),
            ),
            generation,
        )
        assertEquals(YingVoiceState.Thinking, controller.state)
    }

    @Test
    fun reconnectClearsStaleAudioAndKeepsSessionGeneration() {
        val controller = YingVoiceSessionController()
        val generation = controller.beginSession()
        controller.apply(YingVoiceEvent.Speaking, generation)
        controller.apply(
            YingVoiceEvent.AudioChunk(ByteArray(12)),
            generation,
        )

        assertTrue(
            controller.apply(
                YingVoiceEvent.Reconnecting(
                    attempt = 1,
                    maxAttempts = 2,
                ),
                generation,
            ),
        )
        assertEquals(YingVoiceState.Reconnecting, controller.state)
        assertEquals(0, controller.queuedAudioBytes)
        controller.apply(YingVoiceEvent.Listening, generation)
        assertEquals(YingVoiceState.Listening, controller.state)
    }
}
