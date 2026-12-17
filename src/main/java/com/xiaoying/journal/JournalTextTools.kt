package com.xiaoying.journal

import java.time.ZoneId
import java.time.ZonedDateTime

object JournalTextTools {
    fun translationTarget(text: String): String =
        if (text.any {
                Character.UnicodeScript.of(it.code) ==
                    Character.UnicodeScript.HAN
            }
        ) {
            "en"
        } else {
            "zh"
        }

    fun futureReminderMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        zone: ZoneId,
    ): Long? {
        val trigger = ZonedDateTime.of(
            year,
            month,
            day,
            hour,
            minute,
            0,
            0,
            zone,
        ).toInstant().toEpochMilli()
        return trigger.takeIf { it > nowMillis }
    }
}
