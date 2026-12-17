package com.xiaoying.journal

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

object JournalCurrentPlace {
    fun parseAmapReverseGeocode(
        payload: JSONObject,
        latitude: Double,
        longitude: Double,
    ): JSONObject {
        require(payload.optString("status") == "1") {
            payload.optString("info").ifBlank {
                "Current place lookup failed."
            }
        }
        val regeocode = payload.optJSONObject("regeocode")
            ?: throw IllegalStateException("Current place is unavailable.")
        val component = regeocode.optJSONObject("addressComponent")
            ?: JSONObject()
        val firstPoi = regeocode.optJSONArray("pois")
            ?.optJSONObject(0)
        val province = text(component.opt("province"))
        val city = text(component.opt("city")).ifBlank { province }
        val district = text(component.opt("district"))
        val township = text(component.opt("township"))
        val formattedAddress = text(regeocode.opt("formatted_address"))
        val label = sequenceOf(
            text(firstPoi?.opt("name")),
            township,
            district,
            city,
            province,
            formattedAddress,
        ).firstOrNull { it.isNotBlank() } ?: "Current location"
        return JSONObject()
            .put("label", label)
            .put("lat", latitude)
            .put("lon", longitude)
            .put(
                "country",
                text(component.opt("country")).ifBlank { "中国" },
            )
            .put("region", province)
            .put("city", city)
            .put("address", formattedAddress)
            .put("source", "gps-amap")
    }

    fun fallback(latitude: Double, longitude: Double): JSONObject =
        JSONObject()
            .put("label", "Current location")
            .put("lat", latitude)
            .put("lon", longitude)
            .put("country", "")
            .put("region", "")
            .put("city", "")
            .put(
                "address",
                String.format(
                    Locale.US,
                    "%.5f, %.5f",
                    latitude,
                    longitude,
                ),
            )
            .put("source", "gps")

    fun normalizeEntryPlace(source: JSONObject): JSONObject {
        val latitude = source.optDouble(
            "latitude",
            source.optDouble("lat", Double.NaN),
        )
        val longitude = source.optDouble(
            "longitude",
            source.optDouble("lon", Double.NaN),
        )
        val normalized = JSONObject()
            .put(
                "place_name",
                source.optString("place_name")
                    .ifBlank { source.optString("label") }
                    .trim()
                    .ifBlank { "Current location" },
            )
            .put("country", source.optString("country"))
            .put("region", source.optString("region"))
            .put("city", source.optString("city"))
            .put("address", source.optString("address"))
            .put(
                "latitude",
                latitude.takeIf { it.isFinite() } ?: JSONObject.NULL,
            )
            .put(
                "longitude",
                longitude.takeIf { it.isFinite() } ?: JSONObject.NULL,
            )
            .put(
                "source",
                source.optString("source").ifBlank { "phone" },
            )
        val selectionText = source.optString("selection_text").trim()
        if (
            selectionText.isNotBlank() &&
            source.has("selection_start") &&
            source.has("selection_end")
        ) {
            normalized
                .put("selection_text", selectionText.take(500))
                .put("selection_start", source.optInt("selection_start"))
                .put("selection_end", source.optInt("selection_end"))
        }
        return normalized
    }

    private fun text(value: Any?): String = when (value) {
        null, JSONObject.NULL -> ""
        is JSONArray -> (0 until value.length())
            .map { index -> value.optString(index) }
            .filter(String::isNotBlank)
            .joinToString(" ")
        else -> value.toString().trim()
    }
}
