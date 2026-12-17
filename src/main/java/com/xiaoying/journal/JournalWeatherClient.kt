package com.xiaoying.journal

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class JournalWeatherClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun fetchToday(
        latitude: Double,
        longitude: Double,
        locationName: String,
        callback: (Result<JournalWeatherSnapshot>) -> Unit,
    ) {
        runCatching {
            if (!JournalSettings.isValidWeatherCoordinates(latitude, longitude)) {
                throw IOException("Weather location is not valid.")
            }
            val cleanLocation = locationName.trim().take(80)
                .ifBlank { "Local weather" }
            val request = Request.Builder()
                .url(
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$latitude" +
                        "&longitude=$longitude" +
                        "&current=temperature_2m,weather_code" +
                        "&daily=temperature_2m_min,temperature_2m_max" +
                        "&timezone=auto&forecast_days=1",
                )
                .header("Accept", "application/json")
                .header("User-Agent", "Xiaoying-Journal/1.0")
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        "Weather request failed (${response.code})",
                    )
                }
                val body = response.body?.string()
                    ?: throw IOException("Weather response was empty")
                parseOpenMeteo(JSONObject(body), cleanLocation)
            }
        }.let(callback)
    }

    companion object {
        fun parseOpenMeteo(
            payload: JSONObject,
            locationName: String,
        ): JournalWeatherSnapshot {
            val current = payload.optJSONObject("current")
                ?: throw IOException("Weather current data is missing")
            val daily = payload.optJSONObject("daily")
                ?: throw IOException("Weather daily data is missing")
            val minimum = daily.optJSONArray("temperature_2m_min")
                ?.takeIf { it.length() > 0 }
                ?.optDouble(0)
                ?: throw IOException("Weather minimum is missing")
            val maximum = daily.optJSONArray("temperature_2m_max")
                ?.takeIf { it.length() > 0 }
                ?.optDouble(0)
                ?: throw IOException("Weather maximum is missing")
            return JournalWeatherSnapshot(
                conditionText = conditionText(
                    current.optInt("weather_code", -1),
                ),
                temperatureMinC = Math.round(minimum).toInt(),
                temperatureMaxC = Math.round(maximum).toInt(),
                locationName = locationName,
                observedAt = current.optString("time"),
                provider = "Open-Meteo",
            )
        }

        private fun conditionText(code: Int): String = when (code) {
            0 -> "晴"
            1 -> "晴间多云"
            2 -> "多云"
            3 -> "阴"
            45, 48 -> "有雾"
            51, 53, 55, 56, 57 -> "毛毛雨"
            61, 63, 65, 66, 67 -> "下雨"
            71, 73, 75, 77 -> "下雪"
            80, 81, 82 -> "阵雨"
            85, 86 -> "阵雪"
            95, 96, 99 -> "雷雨"
            else -> "天气未知"
        }
    }
}
