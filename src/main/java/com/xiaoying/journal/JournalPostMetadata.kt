package com.xiaoying.journal

import java.time.Instant
import org.json.JSONObject

const val JOURNAL_MOOD_COUNT = 36

data class JournalWeatherSnapshot(
    val conditionText: String,
    val temperatureMinC: Int,
    val temperatureMaxC: Int,
    val locationName: String,
    val observedAt: String,
    val provider: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("condition_text", conditionText)
        .put("temperature_min_c", temperatureMinC)
        .put("temperature_max_c", temperatureMaxC)
        .put("location_name", locationName)
        .put("observed_at", observedAt)
        .put("provider", provider)

    companion object {
        fun fromJson(value: JSONObject?): JournalWeatherSnapshot? {
            if (value == null || value.optString("condition_text").isBlank()) {
                return null
            }
            return JournalWeatherSnapshot(
                conditionText = value.optString("condition_text"),
                temperatureMinC = value.optInt("temperature_min_c"),
                temperatureMaxC = value.optInt("temperature_max_c"),
                locationName = value.optString("location_name"),
                observedAt = value.optString("observed_at"),
                provider = value.optString("provider"),
            )
        }
    }
}

data class JournalMoodRecord(
    val value: Int,
    val updatedAt: String = Instant.now().toString(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("value", value)
        .put("updated_at", updatedAt)

    companion object {
        fun fromJson(value: JSONObject?): JournalMoodRecord? {
            val mood = value?.optInt("value", 0) ?: 0
            if (mood !in 1..JOURNAL_MOOD_COUNT) return null
            return JournalMoodRecord(
                value = mood,
                updatedAt = value!!.optString("updated_at"),
            )
        }
    }
}

data class JournalPostMetadataFile(
    val moods: Map<String, JournalMoodRecord> = emptyMap(),
    val weather: Map<String, JournalWeatherSnapshot> = emptyMap(),
)
