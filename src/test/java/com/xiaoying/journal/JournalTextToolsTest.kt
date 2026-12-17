package com.xiaoying.journal

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalTextToolsTest {
    @Test
    fun chineseTextTranslatesToEnglish() {
        assertEquals(
            "en",
            JournalTextTools.translationTarget("今天准备去医院"),
        )
    }

    @Test
    fun englishTextTranslatesToChinese() {
        assertEquals(
            "zh",
            JournalTextTools.translationTarget("I am going to the hospital"),
        )
    }

    @Test
    fun reminderKeepsSelectedFutureTime() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(
            2026,
            11,
            23,
            10,
            0,
            0,
            0,
            zone,
        ).toInstant().toEpochMilli()

        assertEquals(
            ZonedDateTime.of(
                2026,
                11,
                23,
                11,
                30,
                0,
                0,
                zone,
            ).toInstant().toEpochMilli(),
            JournalTextTools.futureReminderMillis(
                year = 2026,
                month = 11,
                day = 23,
                hour = 11,
                minute = 30,
                nowMillis = now,
                zone = zone,
            ),
        )
    }

    @Test
    fun reminderRejectsTimeThatAlreadyPassed() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(
            2026,
            11,
            23,
            10,
            0,
            0,
            0,
            zone,
        ).toInstant().toEpochMilli()

        assertNull(
            JournalTextTools.futureReminderMillis(
                year = 2026,
                month = 11,
                day = 23,
                hour = 9,
                minute = 30,
                nowMillis = now,
                zone = zone,
            ),
        )
    }
}
