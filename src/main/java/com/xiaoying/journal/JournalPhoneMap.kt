package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object JournalPhoneMap {
    fun parseSearchResponse(payload: JSONObject): JSONArray {
        val pois = payload.optJSONArray("pois") ?: JSONArray()
        val results = JSONArray()
        val seen = mutableSetOf<String>()
        for (index in 0 until pois.length()) {
            val poi = pois.optJSONObject(index) ?: continue
            val label = poi.optString("name").trim()
            val coordinate = poi.optString("location")
                .split(',')
                .takeIf { it.size == 2 }
                ?: continue
            val gcjLon = coordinate[0].toDoubleOrNull() ?: continue
            val gcjLat = coordinate[1].toDoubleOrNull() ?: continue
            val wgs = gcj02ToWgs84(gcjLat, gcjLon)
            val key = "$label|${"%.5f".format(wgs.first)}|" +
                "%.5f".format(wgs.second)
            if (!seen.add(key)) continue
            val province = poi.optString("pname").trim()
            val city = poi.optString("cityname").trim()
                .ifBlank { province }
            val district = poi.optString("adname").trim()
            val address = poi.optString("address").trim()
            results.put(
                JSONObject()
                    .put("label", label)
                    .put("lat", wgs.first)
                    .put("lon", wgs.second)
                    .put("country", "中国")
                    .put("region", province)
                    .put("city", city)
                    .put("district", district)
                    .put("address", address)
                    .put("source", "amap"),
            )
        }
        return results
    }

    fun gcj02ToWgs84(lat: Double, lon: Double): Pair<Double, Double> {
        val converted = wgs84ToGcj02(lat, lon)
        return (
            lat - (converted.first - lat)
            ) to (
            lon - (converted.second - lon)
            )
    }

    fun wgs84ToGcj02(
        lat: Double,
        lon: Double,
    ): Pair<Double, Double> {
        if (
            lon < 72.004 || lon > 137.8347 ||
            lat < 0.8293 || lat > 55.8271
        ) {
            return lat to lon
        }
        val dLatValue = transformLat(lon - 105.0, lat - 35.0)
        val dLonValue = transformLon(lon - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * Math.PI
        var magic = Math.sin(radLat)
        magic = 1 - 0.00669342162296594323 * magic * magic
        val sqrtMagic = Math.sqrt(magic)
        val dLat = dLatValue * 180.0 /
            ((6335552.717000426 / (magic * sqrtMagic)) * Math.PI)
        val dLon = dLonValue * 180.0 /
            ((6378245.0 / sqrtMagic * Math.cos(radLat)) * Math.PI)
        return (lat + dLat) to (lon + dLon)
    }

    private fun transformLat(lon: Double, lat: Double): Double {
        var value = -100.0 + 2.0 * lon + 3.0 * lat +
            0.2 * lat * lat + 0.1 * lon * lat +
            0.2 * Math.sqrt(Math.abs(lon))
        value += (
            20.0 * Math.sin(6.0 * lon * Math.PI) +
                20.0 * Math.sin(2.0 * lon * Math.PI)
            ) * 2.0 / 3.0
        value += (
            20.0 * Math.sin(lat * Math.PI) +
                40.0 * Math.sin(lat / 3.0 * Math.PI)
            ) * 2.0 / 3.0
        value += (
            160.0 * Math.sin(lat / 12.0 * Math.PI) +
                320.0 * Math.sin(lat * Math.PI / 30.0)
            ) * 2.0 / 3.0
        return value
    }

    private fun transformLon(lon: Double, lat: Double): Double {
        var value = 300.0 + lon + 2.0 * lat +
            0.1 * lon * lon + 0.1 * lon * lat +
            0.1 * Math.sqrt(Math.abs(lon))
        value += (
            20.0 * Math.sin(6.0 * lon * Math.PI) +
                20.0 * Math.sin(2.0 * lon * Math.PI)
            ) * 2.0 / 3.0
        value += (
            20.0 * Math.sin(lon * Math.PI) +
                40.0 * Math.sin(lon / 3.0 * Math.PI)
            ) * 2.0 / 3.0
        value += (
            150.0 * Math.sin(lon / 12.0 * Math.PI) +
                300.0 * Math.sin(lon / 30.0 * Math.PI)
            ) * 2.0 / 3.0
        return value
    }
}
