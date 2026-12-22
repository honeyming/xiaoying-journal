package com.xiaoying.journal

import kotlin.math.min
import kotlin.math.roundToInt

class YingPcmPlayoutBuffer(
    val sampleRate: Int = 24_000,
    val startupMs: Int = 30,
) {
    private var data = ByteArray(0)
    private var readOffset = 0
    private var writeOffset = 0

    val bufferedBytes: Int
        get() = writeOffset - readOffset

    fun enqueue(pcm: ByteArray) {
        if (pcm.isEmpty()) return
        ensureCapacity(bufferedBytes + pcm.size)
        System.arraycopy(
            pcm,
            0,
            data,
            writeOffset,
            pcm.size,
        )
        writeOffset += pcm.size
    }

    fun take(maxBytes: Int): ByteArray {
        val requested = maxBytes.coerceAtLeast(0)
        val count = min(bufferedBytes, requested - requested % 2)
        if (count <= 0) return ByteArray(0)
        val result = data.copyOfRange(
            readOffset,
            readOffset + count,
        )
        readOffset += count
        compact()
        return result
    }

    fun canStartPlayback(): Boolean {
        val minimumFrames = sampleRate * startupMs / 1000
        return bufferedBytes >= minimumFrames * 2
    }

    fun flush() {
        readOffset = 0
        writeOffset = 0
    }

    private fun ensureCapacity(required: Int) {
        val current = bufferedBytes
        if (data.size >= required && readOffset + required <= data.size) {
            return
        }
        val next = ByteArray(
            maxOf(required, maxOf(1024, current * 2)),
        )
        if (current > 0) {
            System.arraycopy(
                data,
                readOffset,
                next,
                0,
                current,
            )
        }
        data = next
        readOffset = 0
        writeOffset = current
    }

    private fun compact() {
        if (readOffset == writeOffset) {
            readOffset = 0
            writeOffset = 0
        }
    }
}

class YingVoiceBargeInDetector(
    private val speechThreshold: Float = 0.14f,
    private val windowFrames: Int = 21,
    private val minVoicedFrames: Int = 17,
    private val graceMs: Long = 500L,
    private val echoFloorMultiplier: Float = 1.8f,
) {
    private var graceUntilMs: Long = 0L
    private val window = ArrayDeque<Boolean>()
    private val calibration = ArrayDeque<Float>()
    private var calibrated = false

    var activeThreshold: Float = speechThreshold
        private set

    var calibratedEchoFloor: Float = 0f
        private set

    fun beginAssistantSpeech(nowMs: Long) {
        window.clear()
        calibration.clear()
        calibrated = false
        activeThreshold = speechThreshold
        calibratedEchoFloor = 0f
        graceUntilMs = nowMs + graceMs
    }

    fun feed(
        level: Float,
        nowMs: Long,
        assistantEcho: Boolean = false,
    ): Boolean {
        val sample = level.coerceAtLeast(0f)
        if (nowMs < graceUntilMs) {
            if (!assistantEcho) {
                calibration.addLast(sample)
                if (calibration.size > 30) calibration.removeFirst()
            }
            return false
        }
        if (!calibrated) {
            calibrated = true
            if (calibration.isNotEmpty()) {
                val sorted = calibration.sorted()
                val index = ((sorted.size - 1) * 3) / 4
                val echoFloor = sorted[index]
                calibratedEchoFloor = echoFloor
                activeThreshold = maxOf(
                    speechThreshold,
                    echoFloor * echoFloorMultiplier,
                )
            }
        }
        if (assistantEcho) return false
        if (window.size == windowFrames) window.removeFirst()
        window.addLast(sample >= activeThreshold)
        return window.size == windowFrames &&
            window.count { it } >= minVoicedFrames
    }

    fun reset() {
        window.clear()
        calibration.clear()
        calibrated = false
        activeThreshold = speechThreshold
        calibratedEchoFloor = 0f
        graceUntilMs = 0L
    }
}

class YingPcmPrerollBuffer(
    private val maxChunks: Int = 250,
) {
    private val chunks = ArrayDeque<ByteArray>()

    val size: Int
        get() = chunks.size

    fun append(pcm: ByteArray) {
        if (pcm.isEmpty() || maxChunks <= 0) return
        if (chunks.size == maxChunks) chunks.removeFirst()
        chunks.addLast(pcm.copyOf())
    }

    fun drain(): List<ByteArray> {
        val result = chunks.toList()
        chunks.clear()
        return result
    }

    fun clear() {
        chunks.clear()
    }
}

object YingVoicePlaybackLevel {
    fun amplifyPcm16(
        pcm: ByteArray,
        gain: Float = 1.8f,
    ): ByteArray {
        if (pcm.isEmpty() || gain <= 0f) return pcm.copyOf()
        val output = pcm.copyOf()
        var index = 0
        while (index + 1 < output.size) {
            val raw = (pcm[index].toInt() and 0xff) or
                (pcm[index + 1].toInt() shl 8)
            val sample = raw.toShort().toInt()
            val scaled = (sample * gain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[index] = (scaled and 0xff).toByte()
            output[index + 1] = ((scaled shr 8) and 0xff).toByte()
            index += 2
        }
        return output
    }
}

object YingVoiceAudioPolicy {
    fun allowsAutomaticBargeIn(aecAvailable: Boolean): Boolean =
        aecAvailable

    fun allowsTapInterrupt(
        @Suppress("UNUSED_PARAMETER") aecAvailable: Boolean,
    ): Boolean = true
}
