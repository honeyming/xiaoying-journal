package com.xiaoying.journal

import org.json.JSONObject
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWeatherClientTest {
    @Test
    fun normalizesConditionAndTemperature() {
        val weather = JournalWeatherClient.parseOpenMeteo(
            JSONObject(
                """
                {
                  "current": {
                    "time": "2026-11-28T07:20",
                    "weather_code": 2
                  },
                  "daily": {
                    "temperature_2m_min": [3.2],
                    "temperature_2m_max": [12.8]
                  }
                }
                """.trimIndent(),
            ),
            "示例城市",
        )

        assertEquals("多云", weather.conditionText)
        assertEquals(3, weather.temperatureMinC)
        assertEquals(13, weather.temperatureMaxC)
        assertEquals("2026-11-28T07:20", weather.observedAt)
    }

    @Test
    fun unknownWeatherCodeStaysExplicit() {
        val weather = JournalWeatherClient.parseOpenMeteo(
            JSONObject(
                """
                {
                  "current": {
                    "time": "2026-11-28T07:20",
                    "weather_code": 999
                  },
                  "daily": {
                    "temperature_2m_min": [0],
                    "temperature_2m_max": [1]
                  }
                }
                """.trimIndent(),
            ),
            "示例城市",
        )

        assertEquals("天气未知", weather.conditionText)
    }

    @Test
    fun weatherLocationRequiresUserSuppliedCoordinates() {
        assertFalse(
            JournalSettings.isValidWeatherCoordinates(null, null),
        )
        assertFalse(
            JournalSettings.isValidWeatherCoordinates(91.0, 0.0),
        )
        assertFalse(
            JournalSettings.isValidWeatherCoordinates(0.0, 181.0),
        )
        assertTrue(
            JournalSettings.isValidWeatherCoordinates(31.2304, 121.4737),
        )

        var failure: Throwable? = null
        JournalWeatherClient().fetchToday(91.0, 0.0, "Invalid") {
            failure = it.exceptionOrNull()
        }
        assertTrue(failure is IOException)
    }
}
