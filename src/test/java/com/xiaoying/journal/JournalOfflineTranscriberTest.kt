package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalOfflineTranscriberTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun readsSixteenKhzMonoPcmData() {
        val pcm = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val file = temporaryFolder.newFile("voice.wav")
        file.writeBytes(testWave(pcm))

        assertArrayEquals(
            pcm,
            JournalOfflineTranscriber.readPcm16Wave(file),
        )
    }

    @Test
    fun readsGeneratedEnglishVoiceData() {
        val file = File("src/androidTest/assets/offline-en.wav")
        val pcm = JournalOfflineTranscriber.readPcm16Wave(file)

        assertEquals(106_844, pcm.size)
        assertTrue(pcm.any { it.toInt() != 0 })
    }

    @Test
    fun selectsChineseWhenItsConfidenceAndScriptAreStronger() {
        val selected = JournalOfflineTranscriber.selectResult(
            JournalOfflineTranscriber.Recognition(
                text = "今天 天气 很好",
                confidence = 0.82,
            ),
            JournalOfflineTranscriber.Recognition(
                text = "jin tian",
                confidence = 0.40,
            ),
        )

        assertEquals("今天 天气 很好", selected.text)
    }

    @Test
    fun selectsEnglishWhenChineseRecognitionIsWeak() {
        val selected = JournalOfflineTranscriber.selectResult(
            JournalOfflineTranscriber.Recognition(
                text = "天",
                confidence = 0.21,
            ),
            JournalOfflineTranscriber.Recognition(
                text = "this is a good idea",
                confidence = 0.91,
            ),
        )

        assertEquals("this is a good idea", selected.text)
    }

    @Test
    fun selectsEnglishOverShortChineseMisrecognition() {
        val selected = JournalOfflineTranscriber.selectResult(
            JournalOfflineTranscriber.Recognition(
                text = "这是是那放",
                confidence = 0.5,
            ),
            JournalOfflineTranscriber.Recognition(
                text = "this is an offline speech recognition test",
                confidence = 0.5,
            ),
        )

        assertEquals(
            "this is an offline speech recognition test",
            selected.text,
        )
    }

    @Test
    fun selectsChineseOverEnglishMisrecognition() {
        val selected = JournalOfflineTranscriber.selectResult(
            JournalOfflineTranscriber.Recognition(
                text = "今天不想再吃包子",
                confidence = 0.5,
            ),
            JournalOfflineTranscriber.Recognition(
                text = "what you were to to you",
                confidence = 0.5,
            ),
        )

        assertEquals("今天不想再吃包子", selected.text)
    }

    @Test
    fun selectsChineseForChineseLocaleWhenConfidenceIsClose() {
        val selected = JournalOfflineTranscriber.selectResult(
            JournalOfflineTranscriber.Recognition(
                text = "今天天气很好",
                confidence = 0.58,
            ),
            JournalOfflineTranscriber.Recognition(
                text = "jin tian tian qi hen hao",
                confidence = 0.78,
            ),
            preferChinese = true,
        )

        assertEquals("今天天气很好", selected.text)
    }

    @Test
    fun detectsChineseAmongSecondarySystemLocales() {
        assertTrue(
            JournalOfflineTranscriber.prefersChineseSpeech(
                listOf("en-US", "zh-Hans-CN"),
            ),
        )
        assertTrue(
            !JournalOfflineTranscriber.prefersChineseSpeech(
                listOf("en-US", "fr-FR"),
            ),
        )
    }

    @Test
    fun liveCaptionJoinsCommittedSpeechAndCurrentPartial() {
        val caption = JournalOfflineTranscriber.composeLiveCaption(
            committed = listOf("今天 去了 河边"),
            partial = "风 很 大",
            chinese = true,
        )

        assertEquals("今天去了河边风很大", caption)
    }

    @Test
    fun liveCaptionDoesNotRepeatTailAlreadyPresentInPartial() {
        val caption = JournalOfflineTranscriber.composeLiveCaption(
            committed = listOf("today we walked"),
            partial = "today we walked",
            chinese = false,
        )

        assertEquals("today we walked", caption)
    }

    @Test
    fun liveCaptionNormalizesEnglishSpacing() {
        val caption = JournalOfflineTranscriber.composeLiveCaption(
            committed = listOf("the  wind"),
            partial = " was   strong",
            chinese = false,
        )

        assertEquals("the wind was strong", caption)
    }

    private fun testWave(pcm: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        output.write("RIFF".toByteArray())
        output.write(littleInt(36 + pcm.size))
        output.write("WAVE".toByteArray())
        output.write("fmt ".toByteArray())
        output.write(littleInt(16))
        output.write(littleShort(1))
        output.write(littleShort(1))
        output.write(littleInt(16_000))
        output.write(littleInt(32_000))
        output.write(littleShort(2))
        output.write(littleShort(16))
        output.write("data".toByteArray())
        output.write(littleInt(pcm.size))
        output.write(pcm)
        return output.toByteArray()
    }

    private fun littleShort(value: Int): ByteArray =
        ByteBuffer.allocate(2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putShort(value.toShort())
            .array()

    private fun littleInt(value: Int): ByteArray =
        ByteBuffer.allocate(4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(value)
            .array()
}
