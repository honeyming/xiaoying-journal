package com.xiaoying.journal

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject

data class JournalWeatherDay(
    val date: String,
    val conditionText: String,
    val temperatureMinC: Int,
    val temperatureMaxC: Int,
)

data class JournalWeatherForecast(
    val currentConditionText: String,
    val currentTemperatureC: Int,
    val today: JournalWeatherDay,
    val tomorrow: JournalWeatherDay,
    val locationName: String,
    val observedAt: String,
    val provider: String,
) {
    fun voiceContext(): String =
        "手机实时天气（$locationName，$provider）：" +
            "现在 $currentConditionText ${currentTemperatureC}°C；" +
            "今天 ${today.conditionText} " +
            "${today.temperatureMinC}–${today.temperatureMaxC}°C；" +
            "明天 ${tomorrow.conditionText} " +
            "${tomorrow.temperatureMinC}–${tomorrow.temperatureMaxC}°C。" +
            "只有用户明确问天气、温度、降水或风时，才以这些数据为准；" +
            "“那明天呢”等追问先承接最近对话主题，不要自动解释成天气；" +
            "没有提供的城市、时段或更远日期不要编造。"
}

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

    fun fetchForecast(
        latitude: Double,
        longitude: Double,
        locationName: String,
        callback: (Result<JournalWeatherForecast>) -> Unit,
    ): Call {
        val cleanLocation = locationName.trim().take(80)
            .ifBlank { "Local weather" }
        val request = Result.runCatching {
            if (!JournalSettings.isValidWeatherCoordinates(latitude, longitude)) {
                throw IOException("Weather location is not valid.")
            }
            Request.Builder()
                .url(
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$latitude" +
                        "&longitude=$longitude" +
                        "&current=temperature_2m,weather_code" +
                        "&daily=weather_code,temperature_2m_min," +
                        "temperature_2m_max" +
                        "&timezone=auto&forecast_days=2",
                )
                .header("Accept", "application/json")
                .header("User-Agent", "Xiaoying-Journal/1.0")
                .build()
        }.getOrElse {
            callback(Result.failure(it))
            return http.newCall(
                Request.Builder()
                    .url("https://api.open-meteo.com")
                    .build(),
            )
        }
        val call = http.newCall(request)
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    callback(Result.failure(error))
                }

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) {
                                throw IOException(
                                    "Weather request failed (${it.code})",
                                )
                            }
                            val body = it.body?.string()
                                ?: throw IOException(
                                    "Weather response was empty",
                                )
                            parseForecast(
                                JSONObject(body),
                                cleanLocation,
                            )
                        }
                    }
                    callback(result)
                }
            },
        )
        return call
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

        fun parseForecast(
            payload: JSONObject,
            locationName: String,
        ): JournalWeatherForecast {
            val current = payload.optJSONObject("current")
                ?: throw IOException("Weather current data is missing")
            val daily = payload.optJSONObject("daily")
                ?: throw IOException("Weather daily data is missing")
            val dates = daily.optJSONArray("time")
            val codes = daily.optJSONArray("weather_code")
            val minimums = daily.optJSONArray("temperature_2m_min")
            val maximums = daily.optJSONArray("temperature_2m_max")
            if (
                dates == null ||
                codes == null ||
                minimums == null ||
                maximums == null ||
                dates.length() < 2 ||
                codes.length() < 2 ||
                minimums.length() < 2 ||
                maximums.length() < 2
            ) {
                throw IOException("Weather forecast is incomplete")
            }
            fun day(index: Int): JournalWeatherDay =
                JournalWeatherDay(
                    date = dates.optString(index),
                    conditionText = conditionText(
                        codes.optInt(index, -1),
                    ),
                    temperatureMinC = Math.round(
                        minimums.optDouble(index),
                    ).toInt(),
                    temperatureMaxC = Math.round(
                        maximums.optDouble(index),
                    ).toInt(),
                )
            return JournalWeatherForecast(
                currentConditionText = conditionText(
                    current.optInt("weather_code", -1),
                ),
                currentTemperatureC = Math.round(
                    current.optDouble("temperature_2m"),
                ).toInt(),
                today = day(0),
                tomorrow = day(1),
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
