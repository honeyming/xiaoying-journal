package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalVoiceTranscriptTest {
    @Test
    fun buildsSegmentsFromVoskWordTimes() {
        val raw = """
            {"result":[
              {"word":"hello","start":0.0,"end":0.4,"conf":1.0},
              {"word":"world","start":0.5,"end":0.9,"conf":1.0},
              {"word":"again","start":16.0,"end":16.4,"conf":1.0}
            ]}
        """.trimIndent()

        val segments = JournalVoiceTranscript.segmentsFromVosk(raw)

        assertEquals("hello world", segments[0].text)
        assertEquals(0, segments[0].startMs)
        assertEquals(900, segments[0].endMs)
        assertEquals("again", segments[1].text)
        assertEquals(16_000, segments[1].startMs)
    }

    @Test
    fun splitsContinuousSpeechAtTwentySeconds() {
        val raw = buildString {
            append("""{"result":[""")
            for (index in 0 until 24) {
                if (index > 0) append(',')
                append(
                    """{"word":"w$index","start":${index}.0,"end":${index}.8}""",
                )
            }
            append("]}")
        }

        val segments = JournalVoiceTranscript.segmentsFromVosk(raw)

        assertEquals(2, segments.size)
        assertEquals("w0", segments[0].text.substringBefore(' '))
        assertEquals(20_000, segments[1].startMs)
    }

    @Test
    fun groupsSenseVoiceTokenTimesAndSkipsControlTokens() {
        val segments = JournalVoiceTranscript.segmentsFromSenseVoice(
            tokens = arrayOf(
                "<|zh|>",
                "你",
                "好",
                "▁世界",
                "再见",
            ),
            timestamps = floatArrayOf(0f, 0.1f, 0.3f, 0.6f, 4.8f),
            durations = floatArrayOf(0f, 0.2f, 0.2f, 0.3f, 0.4f),
            durationMs = 6_000L,
            fallbackText = "你好世界再见",
        )

        assertEquals(2, segments.size)
        assertEquals("你好世界", segments[0].text)
        assertEquals(100L, segments[0].startMs)
        assertEquals(900L, segments[0].endMs)
        assertEquals("再见", segments[1].text)
        assertEquals(4_800L, segments[1].startMs)
        assertEquals(5_200L, segments[1].endMs)
    }

    @Test
    fun preservesEnglishWordBoundariesFromSenseVoiceMarkers() {
        val segments = JournalVoiceTranscript.segmentsFromSenseVoice(
            tokens = arrayOf("<|en|>", "▁hello", "▁world"),
            timestamps = floatArrayOf(0f, 0.2f, 0.7f),
            durationMs = 1_500L,
            fallbackText = "hello world",
        )

        assertEquals(1, segments.size)
        assertEquals("hello world", segments[0].text)
        assertEquals(200L, segments[0].startMs)
        assertEquals(780L, segments[0].endMs)
    }

    @Test
    fun fallsBackToDurationWhenSenseVoiceHasNoUsableTokens() {
        val segments = JournalVoiceTranscript.segmentsFromSenseVoice(
            tokens = arrayOf("<|en|>"),
            timestamps = floatArrayOf(0f),
            durationMs = 2_500L,
            fallbackText = "recognized text",
        )

        assertEquals(1, segments.size)
        assertEquals(0L, segments.single().startMs)
        assertEquals(2_500L, segments.single().endMs)
        assertEquals("recognized text", segments.single().text)
    }
}
