package com.xiaoying.journal

import kotlin.math.roundToLong
import org.json.JSONObject

data class JournalVoiceTranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class JournalTimedWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

object JournalVoiceTranscript {
    private const val SPLIT_GAP_MS = 1_200L
    private const val MAX_SEGMENT_MS = 20_000L

    fun segmentsFromVosk(raw: String): List<JournalVoiceTranscriptSegment> {
        val payload = runCatching { JSONObject(raw) }.getOrNull()
            ?: return emptyList()
        val result = payload.optJSONArray("result")
            ?: return emptyList()
        val words = buildList {
            for (index in 0 until result.length()) {
                val item = result.optJSONObject(index) ?: continue
                val text = item.optString("word").trim()
                if (text.isEmpty()) continue
                val start = (
                    item.optDouble("start", 0.0) * 1_000.0
                    ).toLong().coerceAtLeast(0L)
                val end = (
                    item.optDouble("end", start / 1_000.0) * 1_000.0
                    ).toLong().coerceAtLeast(start)
                add(JournalTimedWord(text, start, end))
            }
        }
        return segmentsFromWords(words)
    }

    fun segmentsFromWords(
        words: List<JournalTimedWord>,
        splitGapMs: Long = SPLIT_GAP_MS,
        maxSegmentMs: Long = MAX_SEGMENT_MS,
    ): List<JournalVoiceTranscriptSegment> {
        val ordered = words
            .filter { it.text.isNotBlank() }
            .sortedBy { it.startMs }
        if (ordered.isEmpty()) return emptyList()
        val segments = mutableListOf<JournalVoiceTranscriptSegment>()
        val current = mutableListOf<JournalTimedWord>()

        fun flush() {
            if (current.isEmpty()) return
            val chinese = current.any { word ->
                word.text.any(::isCjk)
            }
            segments += JournalVoiceTranscriptSegment(
                startMs = current.first().startMs,
                endMs = current.last().endMs,
                text = current.joinToString(
                    if (chinese) "" else " ",
                ) { it.text.trim() },
            )
            current.clear()
        }

        ordered.forEach { word ->
            val previous = current.lastOrNull()
            val gap = if (previous == null) {
                0L
            } else {
                (word.startMs - previous.endMs).coerceAtLeast(0L)
            }
            val wouldBeTooLong = current.isNotEmpty() &&
                word.endMs - current.first().startMs > maxSegmentMs
            if (
                current.isNotEmpty() &&
                (gap > splitGapMs || wouldBeTooLong)
            ) {
                flush()
            }
            current += word
        }
        flush()
        return segments
    }

    fun segmentsFromSenseVoice(
        tokens: Array<String>,
        timestamps: FloatArray,
        durations: FloatArray = FloatArray(0),
        durationMs: Long = 0L,
        fallbackText: String = "",
        splitGapMs: Long = SPLIT_GAP_MS,
        maxSegmentMs: Long = MAX_SEGMENT_MS,
    ): List<JournalVoiceTranscriptSegment> {
        val pieces = buildList {
            for (index in tokens.indices) {
                val raw = tokens.getOrNull(index) ?: continue
                val trimmed = raw.trim()
                if (trimmed.isEmpty() || SENSE_VOICE_SPECIAL.matches(trimmed)) {
                    continue
                }
                val timestamp = timestamps.getOrNull(index)
                    ?.takeIf { it.isFinite() }
                    ?: continue
                val startMs = (timestamp * 1_000f)
                    .roundToLong()
                    .coerceAtLeast(0L)
                val duration = durations.getOrNull(index)
                    ?.takeIf { it.isFinite() && it > 0f }
                    ?: 0f
                val nextStart = (
                    index + 1 until tokens.size
                    ).asSequence()
                    .mapNotNull { nextIndex ->
                        val next = timestamps.getOrNull(nextIndex)
                            ?.takeIf { it.isFinite() }
                            ?: return@mapNotNull null
                        if (
                            tokens.getOrNull(nextIndex)
                                ?.trim()
                                ?.let(SENSE_VOICE_SPECIAL::matches) == true
                        ) {
                            return@mapNotNull null
                        }
                        (next * 1_000f)
                            .roundToLong()
                            .coerceAtLeast(startMs)
                    }
                    .firstOrNull()
                val byDuration = if (duration > 0f) {
                    startMs + (duration * 1_000f).roundToLong()
                } else {
                    startMs
                }
                val byNext = nextStart ?: startMs
                val endMs = when {
                    byDuration > startMs -> byDuration
                    byNext > startMs -> byNext
                    else -> startMs + 80L
                }
                add(
                    JournalTimedWord(
                        text = raw.replace('▁', ' '),
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs),
                    ),
                )
            }
        }
        if (pieces.isEmpty()) return fallbackSegment(
            fallbackText,
            durationMs,
        )

        val hasWordMarker = pieces.any { it.text != it.text.trim() }
        val containsCjk = pieces.any { piece ->
            piece.text.any(::isCjk)
        }
        val segments = mutableListOf<JournalVoiceTranscriptSegment>()
        val current = mutableListOf<JournalTimedWord>()

        fun flush() {
            if (current.isEmpty()) return
            val raw = if (!hasWordMarker && !containsCjk) {
                current.joinToString(" ") { it.text.trim() }
            } else {
                current.joinToString("") { it.text }
            }
            val text = raw
                .replace(Regex("\\s+"), " ")
                .replace(
                    Regex(
                        "(?<=[\\u3400-\\u9fff])\\s+" +
                            "(?=[\\u3400-\\u9fff])",
                    ),
                    "",
                )
                .trim()
            val startMs = current.first().startMs
            val rawEnd = current.maxOf { it.endMs }
            val endMs = if (durationMs > 0L) {
                rawEnd.coerceAtMost(
                    durationMs.coerceAtLeast(startMs),
                )
            } else {
                rawEnd
            }
            if (text.isNotEmpty()) {
                segments += JournalVoiceTranscriptSegment(
                    startMs = startMs,
                    endMs = endMs.coerceAtLeast(startMs),
                    text = text,
                )
            }
            current.clear()
        }

        pieces.forEach { piece ->
            val previous = current.lastOrNull()
            val gap = if (previous == null) {
                0L
            } else {
                (piece.startMs - previous.endMs).coerceAtLeast(0L)
            }
            val wouldBeTooLong = current.isNotEmpty() &&
                piece.endMs - current.first().startMs > maxSegmentMs
            if (
                current.isNotEmpty() &&
                (gap > splitGapMs || wouldBeTooLong)
            ) {
                flush()
            }
            current += piece
        }
        flush()
        return segments.ifEmpty {
            fallbackSegment(fallbackText, durationMs)
        }
    }

    private fun fallbackSegment(
        fallbackText: String,
        durationMs: Long,
    ): List<JournalVoiceTranscriptSegment> {
        val text = fallbackText.trim()
        if (text.isEmpty()) return emptyList()
        return listOf(
            JournalVoiceTranscriptSegment(
                startMs = 0L,
                endMs = durationMs.coerceAtLeast(0L),
                text = text,
            ),
        )
    }

    private fun isCjk(character: Char): Boolean =
        character.code in 0x3400..0x9FFF ||
            character.code in 0xF900..0xFAFF

    private val SENSE_VOICE_SPECIAL = Regex("^<\\|[^|>]+\\|>$")
}
