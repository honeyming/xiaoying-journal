package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max

object WavWriter {
    const val SAMPLE_RATE = 16_000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16

    fun writePcm16(
        target: File,
        pcm: ByteArray,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = CHANNELS,
    ): File {
        require(pcm.size % 2 == 0) { "PCM16 data must contain complete samples" }
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { output ->
            writeHeader(
                output = output,
                pcmByteCount = pcm.size,
                sampleRate = sampleRate,
                channels = channels,
            )
            output.write(pcm)
            output.fd.sync()
        }
        return target
    }

    fun writeHeader(
        output: OutputStream,
        pcmByteCount: Int,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = CHANNELS,
    ) {
        val byteRate = sampleRate * channels * BITS_PER_SAMPLE / 8
        val blockAlign = channels * BITS_PER_SAMPLE / 8
        output.write(ascii("RIFF"))
        output.writeIntLE(36 + pcmByteCount)
        output.write(ascii("WAVE"))
        output.write(ascii("fmt "))
        output.writeIntLE(16)
        output.writeShortLE(1)
        output.writeShortLE(channels)
        output.writeIntLE(sampleRate)
        output.writeIntLE(byteRate)
        output.writeShortLE(blockAlign)
        output.writeShortLE(BITS_PER_SAMPLE)
        output.write(ascii("data"))
        output.writeIntLE(pcmByteCount)
    }

    fun durationMillis(pcmByteCount: Int): Long {
        val bytesPerSecond = max(
            1,
            SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8,
        )
        return pcmByteCount.toLong() * 1_000L / bytesPerSecond
    }

    private fun ascii(value: String): ByteArray = value.toByteArray(Charsets.US_ASCII)

    private fun OutputStream.writeIntLE(value: Int) {
        write(value and 0xff)
        write(value ushr 8 and 0xff)
        write(value ushr 16 and 0xff)
        write(value ushr 24 and 0xff)
    }

    private fun OutputStream.writeShortLE(value: Int) {
        write(value and 0xff)
        write(value ushr 8 and 0xff)
    }
}
