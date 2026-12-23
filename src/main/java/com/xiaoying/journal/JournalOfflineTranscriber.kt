package com.xiaoying.journal

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

object JournalOfflineTranscriber {
    private const val SAMPLE_RATE = 16_000f
    private const val MODEL_CN_ASSET = "vosk-model-cn.zip"
    private const val MODEL_EN_ASSET = "vosk-model-en.zip"
    private const val MODEL_CN_VERSION = "vosk-model-small-cn-0.22"
    private const val MODEL_EN_VERSION = "vosk-model-small-en-us-0.15"

    internal data class Recognition(
        val text: String,
        val confidence: Double,
        val segments: List<JournalVoiceTranscriptSegment> =
            emptyList(),
    )

    data class Transcription(
        val text: String,
        val segments: List<JournalVoiceTranscriptSegment>,
    )

    class LiveCaption internal constructor(
        private val model: Model,
        private val recognizer: Recognizer,
        private val chinese: Boolean,
    ) : AutoCloseable {
        private val committed = mutableListOf<String>()
        private var closed = false

        @Synchronized
        fun accept(pcm: ByteArray, length: Int = pcm.size): String {
            if (closed || length <= 0) return ""
            val count = minOf(length, pcm.size)
            if (recognizer.acceptWaveForm(pcm, count)) {
                appendSegment(resultText(recognizer.result))
            }
            val partial = resultText(recognizer.partialResult, "partial")
            return composeLiveCaption(committed, partial, chinese)
        }

        @Synchronized
        fun finish(): String {
            if (closed) return composeLiveCaption(committed, "", chinese)
            appendSegment(resultText(recognizer.finalResult))
            return composeLiveCaption(committed, "", chinese)
        }

        private fun appendSegment(raw: String) {
            val segment = normalizeCaption(raw, chinese)
            if (segment.isNotBlank() && committed.lastOrNull() != segment) {
                committed.add(segment)
            }
        }

        @Synchronized
        override fun close() {
            if (closed) return
            closed = true
            runCatching { recognizer.close() }
            runCatching { model.close() }
        }
    }

    fun openLiveCaption(
        context: Context,
        preferChinese: Boolean = prefersChineseSpeech(),
    ): LiveCaption {
        val modelsRoot = File(context.filesDir, "offline-speech-models")
        val directory = if (preferChinese) {
            modelDirectory(
                context,
                modelsRoot,
                "cn",
                MODEL_CN_ASSET,
                MODEL_CN_VERSION,
            )
        } else {
            modelDirectory(
                context,
                modelsRoot,
                "en",
                MODEL_EN_ASSET,
                MODEL_EN_VERSION,
            )
        }
        var model: Model? = null
        var recognizer: Recognizer? = null
        return try {
            model = Model(directory.absolutePath)
            recognizer = Recognizer(model, SAMPLE_RATE)
            LiveCaption(model, recognizer, preferChinese)
        } catch (error: Throwable) {
            runCatching { recognizer?.close() }
            runCatching { model?.close() }
            throw IOException(
                "Live voice captions are unavailable",
                error,
            )
        }
    }

    internal fun composeLiveCaption(
        committed: List<String>,
        partial: String,
        chinese: Boolean,
    ): String {
        val parts = committed.map { it.trim() }.filter { it.isNotBlank() }
        val tail = partial.trim()
        val combined = buildList {
            addAll(parts)
            if (tail.isNotBlank() && lastOrNull() != tail) add(tail)
        }.joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return normalizeCaption(combined, chinese)
    }

    internal fun normalizeCaption(
        raw: String,
        chinese: Boolean,
    ): String {
        val text = raw
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (chinese && text.any(::isCjk)) {
            text.replace(Regex("\\s+"), "")
        } else {
            text
        }
    }

    private fun resultText(
        raw: String,
        preferredKey: String = "text",
    ): String {
        val payload = runCatching { JSONObject(raw) }.getOrNull()
            ?: return ""
        val direct = payload.optString(preferredKey).trim()
        if (direct.isNotBlank()) return direct
        if (payload.has("text")) return payload.optString("text").trim()
        val result = payload.optJSONArray("result") ?: return ""
        return buildList {
            for (index in 0 until result.length()) {
                val word = result.optJSONObject(index)
                    ?.optString("word")
                    ?.trim()
                    .orEmpty()
                if (word.isNotBlank()) add(word)
            }
        }.joinToString(" ")
    }

    fun transcribe(
        context: Context,
        audioFile: File,
        shouldCancel: () -> Boolean = { false },
    ): String = transcribeDetailed(
        context,
        audioFile,
        shouldCancel,
    ).text

    fun transcribeDetailed(
        context: Context,
        audioFile: File,
        shouldCancel: () -> Boolean = { false },
    ): Transcription {
        if (!audioFile.isFile || audioFile.length() <= 0L) {
            throw IOException("Voice note is unavailable")
        }
        if (shouldCancel()) throw IOException("Voice transcription cancelled")
        val pcm = readPcm16Wave(audioFile)
        if (pcm.size < SAMPLE_RATE.toInt()) {
            throw IOException("Voice note is too short")
        }
        val modelsRoot = File(context.filesDir, "offline-speech-models")
        val chinese = runCatching {
            recognize(
                modelDirectory(
                    context,
                    modelsRoot,
                    "cn",
                    MODEL_CN_ASSET,
                    MODEL_CN_VERSION,
                ),
                pcm,
                chinese = true,
                shouldCancel = shouldCancel,
            )
        }.getOrNull()
        if (shouldCancel()) throw IOException("Voice transcription cancelled")
        val english = runCatching {
            recognize(
                modelDirectory(
                    context,
                    modelsRoot,
                    "en",
                    MODEL_EN_ASSET,
                    MODEL_EN_VERSION,
                ),
                pcm,
                chinese = false,
                shouldCancel = shouldCancel,
            )
        }.getOrNull()
        if (shouldCancel()) throw IOException("Voice transcription cancelled")
        if (chinese == null && english == null) {
            throw IOException("Offline speech models are unavailable")
        }
        val selected = selectResult(
            chinese ?: Recognition("", 0.0),
            english ?: Recognition("", 0.0),
            preferChinese = prefersChineseSpeech(),
        )
        if (selected.text.isBlank()) {
            throw IOException("No speech was recognized")
        }
        return Transcription(
            text = selected.text,
            segments = selected.segments,
        )
    }

    internal fun selectResult(
        chinese: Recognition,
        english: Recognition,
        preferChinese: Boolean = false,
    ): Recognition {
        val cnText = chinese.text.trim()
        val enText = english.text.trim()
        if (cnText.isBlank()) return english.copy(text = enText)
        if (enText.isBlank()) return chinese.copy(text = cnText)
        val chineseCharacters = cnText.count { isCjk(it) }
        val englishWords = enText
            .split(Regex("\\s+"))
            .count { word -> word.any { it in 'a'..'z' || it in 'A'..'Z' } }
        val chinesePenalty = if ("[unk]" in cnText) 0.15 else 0.0
        val chineseScore = chinese.confidence - chinesePenalty +
            if (chineseCharacters > 0) {
                0.30 + minOf(0.30, chineseCharacters * 0.03)
            } else {
                0.0
            }
        val englishScore = english.confidence +
            if (englishWords > 0) {
                0.26 + minOf(0.24, englishWords * 0.03)
            } else {
                0.0
            }
        val chinesePrior = if (
            preferChinese && chineseCharacters > 0
        ) {
            0.18
        } else {
            0.0
        }
        return if (chineseScore + chinesePrior >= englishScore) {
            chinese.copy(text = cnText)
        } else {
            english.copy(text = enText)
        }
    }

    internal fun prefersChineseSpeech(): Boolean {
        val locales = android.os.LocaleList.getDefault()
        return prefersChineseSpeech(
            (0 until locales.size()).map {
                locales.get(it).toLanguageTag()
            },
        )
    }

    internal fun prefersChineseSpeech(localeTags: List<String>): Boolean =
        localeTags.any {
            Locale.forLanguageTag(it).language.equals("zh", ignoreCase = true)
        }

    internal fun readPcm16Wave(file: File): ByteArray {
        val bytes = file.readBytes()
        if (
            bytes.size < 44 ||
            String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
            String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE"
        ) {
            throw IOException("Voice note is not a WAV file")
        }
        var cursor = 12
        var format = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataStart = -1
        var dataLength = 0
        while (cursor + 8 <= bytes.size) {
            val id = String(bytes, cursor, 4, Charsets.US_ASCII)
            val size = littleInt(bytes, cursor + 4)
            if (size < 0 || cursor + 8 + size > bytes.size) break
            if (id == "fmt " && size >= 16) {
                format = littleShort(bytes, cursor + 8)
                channels = littleShort(bytes, cursor + 10)
                sampleRate = littleInt(bytes, cursor + 12)
                bitsPerSample = littleShort(bytes, cursor + 22)
            } else if (id == "data") {
                dataStart = cursor + 8
                dataLength = size
                break
            }
            cursor += 8 + size + (size % 2)
        }
        if (
            format != 1 ||
            channels != 1 ||
            sampleRate != 16_000 ||
            bitsPerSample != 16 ||
            dataStart < 0 ||
            dataLength <= 0
        ) {
            throw IOException("Voice note is not 16 kHz mono PCM")
        }
        return bytes.copyOfRange(dataStart, dataStart + dataLength)
    }

    private fun recognize(
        modelDirectory: File,
        pcm: ByteArray,
        chinese: Boolean,
        shouldCancel: () -> Boolean,
    ): Recognition {
        var model: Model? = null
        var recognizer: Recognizer? = null
        try {
            model = Model(modelDirectory.absolutePath)
            recognizer = Recognizer(model, SAMPLE_RATE)
            recognizer.setWords(true)
            val words = mutableListOf<String>()
            val confidence = mutableListOf<Double>()
            val timedWords = mutableListOf<JournalTimedWord>()
            var offset = 0
            while (offset < pcm.size) {
                if (shouldCancel()) {
                    throw IOException("Voice transcription cancelled")
                }
                val count = minOf(8_192, pcm.size - offset)
                val chunk = pcm.copyOfRange(offset, offset + count)
                if (recognizer.acceptWaveForm(chunk, chunk.size)) {
                    collectResult(
                        recognizer.result,
                        words,
                        confidence,
                        timedWords,
                    )
                }
                offset += count
            }
            val silence = ByteArray(16_000)
            var remaining = silence.size
            while (remaining > 0) {
                if (shouldCancel()) {
                    throw IOException("Voice transcription cancelled")
                }
                val count = minOf(8_192, remaining)
                if (recognizer.acceptWaveForm(silence, count)) {
                    collectResult(
                        recognizer.result,
                        words,
                        confidence,
                        timedWords,
                    )
                }
                remaining -= count
            }
            val final = JSONObject(recognizer.finalResult)
                .optString("text")
                .trim()
            if (final.isNotBlank()) words.add(final)
            val text = words.joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val normalized = if (
                chinese &&
                text.count(::isCjk) >= 1
            ) {
                text.replace(Regex("\\s+"), "")
            } else {
                text
            }
            return Recognition(
                text = normalized,
                confidence = confidence.averageOrZero(),
                segments = JournalVoiceTranscript.segmentsFromWords(
                    timedWords,
                ).ifEmpty {
                    if (normalized.isBlank()) {
                        emptyList()
                    } else {
                        val durationMs = (
                            pcm.size.toLong() * 1_000L /
                                (16_000L * 2L)
                            )
                        listOf(
                            JournalVoiceTranscriptSegment(
                                startMs = 0L,
                                endMs = durationMs,
                                text = normalized,
                            ),
                        )
                    }
                },
            )
        } finally {
            runCatching { recognizer?.close() }
            runCatching { model?.close() }
        }
    }

    private fun collectResult(
        raw: String,
        words: MutableList<String>,
        confidence: MutableList<Double>,
        timedWords: MutableList<JournalTimedWord>,
    ) {
        val payload = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val result = payload.optJSONArray("result")
        if (result == null) {
            val text = payload.optString("text").trim()
            if (text.isNotBlank() && words.lastOrNull() != text) {
                words.add(text)
                confidence.add(0.5)
            }
            return
        }
        for (index in 0 until result.length()) {
            val item = result.optJSONObject(index) ?: continue
            val word = item.optString("word").trim()
            if (word.isNotBlank()) {
                words.add(word)
                val start = (
                    item.optDouble("start", 0.0) * 1_000.0
                    ).toLong().coerceAtLeast(0L)
                val end = (
                    item.optDouble(
                        "end",
                        start / 1_000.0,
                    ) * 1_000.0
                    ).toLong().coerceAtLeast(start)
                timedWords.add(
                    JournalTimedWord(
                        text = word,
                        startMs = start,
                        endMs = end,
                    ),
                )
            }
            if (item.has("conf")) confidence.add(item.optDouble("conf"))
        }
    }

    @Synchronized
    private fun modelDirectory(
        context: Context,
        modelsRoot: File,
        name: String,
        assetName: String,
        version: String,
    ): File {
        val target = File(modelsRoot, name)
        val marker = File(modelsRoot, "$name.version")
        val current = target.listFiles()
            ?.firstOrNull {
                it.isDirectory && File(it, "am").isDirectory
            }
        if (
            marker.isFile &&
            marker.readText().trim() == version &&
            current != null
        ) {
            return current
        }
        modelsRoot.mkdirs()
        target.deleteRecursively()
        target.mkdirs()
        ZipInputStream(
            BufferedInputStream(context.assets.open(assetName))
        ).use { archive ->
            while (true) {
                val entry = archive.nextEntry ?: break
                val path = entry.name.replace('\\', '/')
                if (
                    path.startsWith("/") ||
                    path.split('/').any { it == ".." || it == "." }
                ) {
                    throw IOException("Offline model contains an unsafe path")
                }
                val output = File(target, path)
                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()
                    FileOutputStream(output).use { destination ->
                        archive.copyTo(destination)
                    }
                }
                archive.closeEntry()
            }
        }
        val extracted = target.listFiles()
            ?.firstOrNull {
                it.isDirectory && File(it, "am").isDirectory
            }
            ?: throw IOException("Offline speech model is incomplete")
        marker.writeText(version)
        return extracted
    }

    private fun littleShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun littleInt(bytes: ByteArray, offset: Int): Int =
        littleShort(bytes, offset) or
            (littleShort(bytes, offset + 2) shl 16)

    private fun isCjk(character: Char): Boolean =
        character.code in 0x3400..0x9FFF ||
            character.code in 0xF900..0xFAFF

    private fun List<Double>.averageOrZero(): Double =
        if (isEmpty()) 0.0 else average()
}
