package com.xiaoying.journal

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.roundToInt

object JournalAudioTranscoder {
    fun toPcm16Wave(source: File, cacheDirectory: File): File {
        if (isPcm16Wave(source)) return source
        val decoded = decode(source)
        val mono = toMono16k(
            decoded.bytes,
            decoded.sampleRate,
            decoded.channels,
            decoded.encoding,
        )
        val target = File(
            cacheDirectory,
            "telegram-voice-${UUID.randomUUID()}.wav",
        )
        cacheDirectory.mkdirs()
        writeWave(target, mono)
        return target
    }

    private fun decode(source: File): DecodedAudio {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount)
                .firstOrNull { index ->
                    extractor.getTrackFormat(index)
                        .getString(MediaFormat.KEY_MIME)
                        ?.startsWith("audio/") == true
                }
                ?: throw IllegalStateException(
                    "Telegram file has no audio track.",
                )
            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException(
                    "Audio format is unavailable.",
                )
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            var sampleRate = inputFormat.optInt(
                MediaFormat.KEY_SAMPLE_RATE,
                0,
            )
            var channels = inputFormat.optInt(
                MediaFormat.KEY_CHANNEL_COUNT,
                1,
            )
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            val pcm = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex)
                            ?: throw IllegalStateException(
                                "Audio decoder input is unavailable.",
                            )
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                size,
                                extractor.sampleTime,
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }
                when (val outputIndex = codec.dequeueOutputBuffer(
                    info,
                    10_000,
                )) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val output = codec.outputFormat
                        sampleRate = output.optInt(
                            MediaFormat.KEY_SAMPLE_RATE,
                            sampleRate,
                        )
                        channels = output.optInt(
                            MediaFormat.KEY_CHANNEL_COUNT,
                            channels,
                        )
                        encoding = output.optInt(
                            MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT,
                        )
                    }
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    else -> if (outputIndex >= 0) {
                        val output = codec.getOutputBuffer(outputIndex)
                        if (output != null && info.size > 0) {
                            output.position(info.offset)
                            output.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            output.get(chunk)
                            pcm.write(chunk)
                            require(pcm.size() <= MAX_DECODED_BYTES) {
                                "Decoded audio is too large."
                            }
                        }
                        outputDone = (
                            info.flags and
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            ) != 0
                        codec.releaseOutputBuffer(outputIndex, false)
                    }
                }
            }
            require(sampleRate > 0 && channels in 1..8) {
                "Decoded audio format is invalid."
            }
            return DecodedAudio(
                bytes = pcm.toByteArray(),
                sampleRate = sampleRate,
                channels = channels,
                encoding = encoding,
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun toMono16k(
        bytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        encoding: Int,
    ): ShortArray {
        val samples = when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val buffer = ByteBuffer.wrap(bytes)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
                FloatArray(buffer.remaining()).also(buffer::get)
            }
            else -> {
                val buffer = ByteBuffer.wrap(bytes)
                    .order(ByteOrder.nativeOrder())
                    .asShortBuffer()
                FloatArray(buffer.remaining()).also { target ->
                    var index = 0
                    while (buffer.hasRemaining()) {
                        target[index++] = buffer.get() / 32768f
                    }
                }
            }
        }
        val frames = samples.size / channels
        val mono = FloatArray(frames)
        for (frame in 0 until frames) {
            var sum = 0f
            for (channel in 0 until channels) {
                sum += samples[frame * channels + channel]
            }
            mono[frame] = sum / channels
        }
        if (sampleRate == OUTPUT_SAMPLE_RATE) {
            return ShortArray(mono.size) { index ->
                (mono[index].coerceIn(-1f, 1f) * 32767f)
                    .roundToInt()
                    .toShort()
            }
        }
        val outputSize = (
            mono.size.toDouble() *
                OUTPUT_SAMPLE_RATE /
                sampleRate
            ).roundToInt().coerceAtLeast(0)
        return ShortArray(outputSize) { index ->
            val position = index.toDouble() *
                sampleRate /
                OUTPUT_SAMPLE_RATE
            val first = position.toInt().coerceIn(
                0,
                (mono.size - 1).coerceAtLeast(0),
            )
            val second = (first + 1).coerceAtMost(
                (mono.size - 1).coerceAtLeast(0),
            )
            val fraction = (
                position - first
                ).toFloat().coerceIn(0f, 1f)
            val sample = if (mono.isEmpty()) {
                0f
            } else {
                mono[first] * (1f - fraction) +
                    mono[second] * fraction
            }
            (sample.coerceIn(-1f, 1f) * 32767f)
                .roundToInt()
                .toShort()
        }
    }

    private fun writeWave(target: File, samples: ShortArray) {
        val dataBytes = samples.size * 2
        val buffer = ByteBuffer.allocate(44 + dataBytes)
            .order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(OUTPUT_SAMPLE_RATE)
        buffer.putInt(OUTPUT_SAMPLE_RATE * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataBytes)
        samples.forEach(buffer::putShort)
        FileOutputStream(target).use { it.write(buffer.array()) }
    }

    private fun isPcm16Wave(file: File): Boolean {
        if (!file.isFile || file.length() < 44L) return false
        val header = ByteArray(12)
        file.inputStream().use { it.read(header) }
        return String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(header, 8, 4, Charsets.US_ASCII) == "WAVE"
    }

    private fun MediaFormat.optInt(name: String, fallback: Int): Int =
        if (containsKey(name)) getInteger(name) else fallback

    private data class DecodedAudio(
        val bytes: ByteArray,
        val sampleRate: Int,
        val channels: Int,
        val encoding: Int,
    )

    private const val OUTPUT_SAMPLE_RATE = 16_000
    private const val MAX_DECODED_BYTES = 100 * 1024 * 1024
}
