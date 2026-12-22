package com.xiaoying.journal

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class YingVoiceAudioPolicyTest {
    @Test
    fun flushDropsBufferedAssistantAudio() {
        val buffer = YingPcmPlayoutBuffer(sampleRate = 24_000)
        buffer.enqueue(ByteArray(960) { 1 })

        buffer.flush()

        assertEquals(0, buffer.bufferedBytes)
    }

    @Test
    fun oddByteCarryIsPreservedUntilNextEnqueue() {
        val buffer = YingPcmPlayoutBuffer(sampleRate = 24_000)
        buffer.enqueue(byteArrayOf(1, 2, 3))
        assertArrayEquals(
            byteArrayOf(1, 2),
            buffer.take(2),
        )
        assertEquals(1, buffer.bufferedBytes)

        buffer.enqueue(byteArrayOf(4))
        assertArrayEquals(
            byteArrayOf(3, 4),
            buffer.take(2),
        )
        assertEquals(0, buffer.bufferedBytes)
    }

    @Test
    fun playbackStartsOnlyAfterMinimumBuffer() {
        val buffer = YingPcmPlayoutBuffer(sampleRate = 24_000)
        buffer.enqueue(ByteArray(480))
        assertFalse(buffer.canStartPlayback())
        buffer.enqueue(ByteArray(960))
        assertTrue(buffer.canStartPlayback())
    }

    @Test
    fun briefBackchannelDoesNotBarge() {
        val detector = YingVoiceBargeInDetector()
        detector.beginAssistantSpeech(nowMs = 0)
        val triggers = (0 until 9).map { frame ->
            detector.feed(level = 0.2f, nowMs = 500L + frame * 20L)
        }
        assertTrue(triggers.none { it })
    }

    @Test
    fun drawnOutBackchannelStillDoesNotBarge() {
        val detector = YingVoiceBargeInDetector()
        detector.beginAssistantSpeech(nowMs = 0)
        val triggers = (0 until 16).map { frame ->
            detector.feed(level = 0.24f, nowMs = 600L + frame * 20L)
        }
        assertTrue(triggers.none { it })
    }

    @Test
    fun sustainedOwnerSpeechTriggersBargeIn() {
        val detector = YingVoiceBargeInDetector()
        detector.beginAssistantSpeech(nowMs = 0)
        val triggers = (0 until 24).map { frame ->
            detector.feed(level = 0.2f, nowMs = 1_000L + frame * 20L)
        }
        assertTrue(triggers.last())
    }

    @Test
    fun assistantEchoFramesNeverTriggerBargeIn() {
        val detector = YingVoiceBargeInDetector()
        detector.beginAssistantSpeech(nowMs = 0)
        val triggers = (0 until 30).map { frame ->
            detector.feed(
                level = 0.35f,
                nowMs = 1_000L + frame * 20L,
                assistantEcho = true,
            )
        }
        assertTrue(triggers.none { it })
    }

    @Test
    fun playbackEchoCalibratesTheBargeThreshold() {
        val detector = YingVoiceBargeInDetector()
        detector.beginAssistantSpeech(nowMs = 0)
        val calibration = (0 until 25).map { frame ->
            detector.feed(
                level = 0.10f,
                nowMs = frame * 20L,
            )
        }
        val echo = (0 until 15).map { frame ->
            detector.feed(
                level = 0.15f,
                nowMs = 600L + frame * 20L,
            )
        }
        val ownerSpeech = (0 until 24).map { frame ->
            detector.feed(
                level = 0.24f,
                nowMs = 1_000L + frame * 20L,
            )
        }

        assertTrue(calibration.none { it })
        assertTrue(echo.none { it })
        assertTrue(ownerSpeech.last())
        assertTrue(detector.activeThreshold > 0.15f)
    }

    @Test
    fun aecUnavailableDisablesAutomaticSpeechBargeIn() {
        assertTrue(
            YingVoiceAudioPolicy.allowsAutomaticBargeIn(
                aecAvailable = true,
            ),
        )
        assertFalse(
            YingVoiceAudioPolicy.allowsAutomaticBargeIn(
                aecAvailable = false,
            ),
        )
        assertTrue(
            YingVoiceAudioPolicy.allowsTapInterrupt(
                aecAvailable = false,
            ),
        )
    }

    @Test
    fun playbackPrerollStaysBoundedAndDrainsInOrder() {
        val buffer = YingPcmPrerollBuffer(maxChunks = 3)

        buffer.append(byteArrayOf(1))
        buffer.append(byteArrayOf(2))
        buffer.append(byteArrayOf(3))
        buffer.append(byteArrayOf(4))

        assertEquals(3, buffer.size)
        val drained = buffer.drain()
        assertEquals(3, drained.size)
        assertArrayEquals(byteArrayOf(2), drained[0])
        assertArrayEquals(byteArrayOf(3), drained[1])
        assertArrayEquals(byteArrayOf(4), drained[2])
        assertEquals(0, buffer.size)
    }

    @Test
    fun playbackPrerollCanBeDiscardedWhenNoUserBargeOccurs() {
        val buffer = YingPcmPrerollBuffer(maxChunks = 4)
        buffer.append(byteArrayOf(1, 2))
        buffer.append(byteArrayOf(3, 4))

        buffer.clear()

        assertEquals(0, buffer.size)
        assertTrue(buffer.drain().isEmpty())
    }

    @Test
    fun quietAssistantPcmIsAmplifiedWithoutOverflow() {
        val input = ByteBuffer.allocate(6)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putShort(1_000)
            .putShort((-1_000).toShort())
            .putShort(30_000)
            .array()

        val output = ByteBuffer.wrap(
            YingVoicePlaybackLevel.amplifyPcm16(input, gain = 2f),
        ).order(ByteOrder.LITTLE_ENDIAN)

        assertEquals(2_000, output.short.toInt())
        assertEquals(-2_000, output.short.toInt())
        assertEquals(32_767, output.short.toInt())
    }
}
