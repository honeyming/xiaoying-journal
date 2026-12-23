package com.xiaoying.journal

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.OfflineStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

object JournalSenseVoiceTranscriber {
    data class Transcription(
        val text: String,
        val segments: List<JournalVoiceTranscriptSegment>,
    )

    internal const val MODEL_DIR = "sense-voice"
    internal const val MODEL_FILE = "model.int8.onnx"
    internal const val TOKENS_FILE = "tokens.txt"
    private const val SAMPLE_RATE = 16_000

    internal fun candidates(context: Context): List<File> = buildList {
        context.getExternalFilesDir("speech-models")
            ?.let { add(File(it, MODEL_DIR)) }
        add(File(File(context.filesDir, "speech-models"), MODEL_DIR))
    }

    internal fun managedModelRoot(context: Context): File =
        candidates(context).first()

    private fun modelDirectory(context: Context): File? =
        candidates(context).firstOrNull { directory ->
            File(directory, MODEL_FILE).let {
                it.isFile && it.length() > 0L
            } &&
                File(directory, TOKENS_FILE).let {
                    it.isFile && it.length() > 0L
                }
        }

    fun isAvailable(context: Context): Boolean =
        modelDirectory(context) != null

    fun transcribe(context: Context, audioFile: File): String =
        transcribeDetailed(context, audioFile).text

    fun transcribeDetailed(
        context: Context,
        audioFile: File,
    ): Transcription {
        if (!audioFile.isFile || audioFile.length() <= 0L) {
            throw IOException("Voice note is unavailable")
        }
        val directory = modelDirectory(context)
            ?: throw IOException(
                "SenseVoice model is not installed on this phone.",
            )
        val pcm = JournalOfflineTranscriber.readPcm16Wave(audioFile)
        if (pcm.size < SAMPLE_RATE) {
            throw IOException("Voice note is too short")
        }
        val shorts = ByteBuffer.wrap(pcm)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
        val samples = FloatArray(shorts.remaining()) {
            shorts.get().toFloat() / 32768f
        }
        var recognizer: OfflineRecognizer? = null
        var stream: OfflineStream? = null
        return try {
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(
                    sampleRate = SAMPLE_RATE,
                    featureDim = 80,
                ),
                modelConfig = OfflineModelConfig(
                    senseVoice = OfflineSenseVoiceModelConfig(
                        model = File(directory, MODEL_FILE).absolutePath,
                        language = "auto",
                        useInverseTextNormalization = true,
                    ),
                    tokens = File(
                        directory,
                        TOKENS_FILE,
                    ).absolutePath,
                    numThreads = 2,
                    debug = false,
                    provider = "cpu",
                ),
                decodingMethod = "greedy_search",
            )
            val loaded = OfflineRecognizer(config = config)
            recognizer = loaded
            val input = loaded.createStream()
            stream = input
            input.acceptWaveform(samples, SAMPLE_RATE)
            loaded.decode(input)
            val result = loaded.getResult(input)
            val text = result.text.trim()
            if (text.isBlank()) {
                throw IOException("No speech was recognized")
            }
            val durationMs = pcm.size.toLong() * 1_000L /
                (SAMPLE_RATE.toLong() * 2L)
            Transcription(
                text = text,
                segments = JournalVoiceTranscript.segmentsFromSenseVoice(
                    tokens = result.tokens,
                    timestamps = result.timestamps,
                    durations = result.durations,
                    durationMs = durationMs,
                    fallbackText = text,
                ),
            )
        } catch (error: IOException) {
            throw error
        } catch (error: Throwable) {
            throw IOException(
                "On-device SenseVoice transcription failed",
                error,
            )
        } finally {
            runCatching { stream?.release() }
            runCatching { recognizer?.release() }
        }
    }
}
