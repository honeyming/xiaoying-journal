package com.xiaoying.journal

import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class JournalRoutePlaceCandidate(
    val name: String,
    val category: String,
    val categoryLabel: String,
    val priority: Int,
    val lon: Double,
    val lat: Double,
    val progressM: Double,
    val pointIndex: Int,
)

object JournalRoutePlaceRules {
    private val rejected = Regex(
        "加油|充电|停车|餐饮|餐厅|便利|超市|卫生|公厕|厕所|医院|药店|" +
            "酒店|宾馆|公司|银行|学校|幼儿园|小区|住宅|service|fuel|" +
            "restaurant|shop|toilet|school|hospital|hotel|委员会|党支部|" +
            "村委会|政府|办事处|公交站|停车场|游客中心|服务中心",
        RegexOption.IGNORE_CASE,
    )
    private val important = Regex(
        "河|湖|水库|湿地|公园|桥|闸|坝|码头|风景|景区|寺|庙|祠|遗址|" +
            "古城|博物|文化|广场|镇|乡|街道|村|river|lake|wetland|park|" +
            "bridge|museum|temple|historic|town|village",
        RegexOption.IGNORE_CASE,
    )

    fun collect(
        regeocode: JSONObject,
        pointIndex: Int,
        fallbackLon: Double,
        fallbackLat: Double,
        progressM: Double,
    ): List<JournalRoutePlaceCandidate> {
        val candidates = mutableListOf<JournalRoutePlaceCandidate>()
        val township = regeocode
            .optJSONObject("addressComponent")
            ?.optString("township")
            .orEmpty()
            .trim()
        if (township.isNotEmpty() && township != "[]") {
            candidates += candidate(
                name = township,
                type = "Township",
                lon = fallbackLon,
                lat = fallbackLat,
                progressM = progressM,
                pointIndex = pointIndex,
                bonus = 2,
            )
        }
        listOf(
            regeocode.optJSONArray("aois") to 6,
            regeocode.optJSONArray("pois") to 0,
        ).forEach { (items, bonus) ->
            if (items == null) return@forEach
            for (index in 0 until minOf(items.length(), 6)) {
                val item = items.optJSONObject(index) ?: continue
                val name = item.optString("name").trim()
                val type = item.optString("type")
                if (name.isEmpty() || !looksImportant(name, type)) continue
                val location = coordinate(item.optString("location"))
                    ?: fallbackLon to fallbackLat
                candidates += candidate(
                    name = name,
                    type = type,
                    lon = location.first,
                    lat = location.second,
                    progressM = progressM,
                    pointIndex = pointIndex,
                    bonus = bonus,
                )
            }
        }
        return candidates
    }

    fun select(
        candidates: List<JournalRoutePlaceCandidate>,
    ): List<JournalRoutePlaceCandidate> {
        val unique = mutableListOf<JournalRoutePlaceCandidate>()
        val names = mutableSetOf<String>()
        candidates.forEach { candidate ->
            val key = candidate.name.lowercase().replace(
                Regex("[·（）()\\s]"),
                "",
            )
            if (key.isNotEmpty() && names.add(key)) unique += candidate
        }
        val selected = mutableListOf<JournalRoutePlaceCandidate>()
        val maxProgress = unique.maxOfOrNull { it.progressM }
            ?.coerceAtLeast(1.0)
            ?: 1.0
        val buckets = List(6) {
            mutableListOf<JournalRoutePlaceCandidate>()
        }
        unique.forEach { candidate ->
            val bucket = (
                candidate.progressM / maxProgress * buckets.size
                ).toInt().coerceIn(0, buckets.lastIndex)
            buckets[bucket] += candidate
        }
        buckets.forEach { bucket ->
            val best = bucket.maxWithOrNull(
                compareBy<JournalRoutePlaceCandidate> { it.priority }
                    .thenByDescending { -it.progressM },
            )
            if (
                best != null &&
                best !in selected &&
                !hasNearbySameCategory(selected, best)
            ) {
                selected += best
            }
        }
        unique.sortedWith(
            compareByDescending<JournalRoutePlaceCandidate> { it.priority }
                .thenBy { it.progressM },
        ).forEach { candidate ->
            if (
                selected.size < 6 &&
                candidate !in selected &&
                !hasNearbySameCategory(selected, candidate)
            ) {
                selected += candidate
            }
        }
        return selected.sortedBy { it.progressM }.take(6)
    }

    private fun candidate(
        name: String,
        type: String,
        lon: Double,
        lat: Double,
        progressM: Double,
        pointIndex: Int,
        bonus: Int,
    ): JournalRoutePlaceCandidate {
        val category = category(name, type)
        return JournalRoutePlaceCandidate(
            name = name,
            category = category.first,
            categoryLabel = category.second,
            priority = category.third + bonus,
            lon = lon,
            lat = lat,
            progressM = progressM,
            pointIndex = pointIndex,
        )
    }

    private fun looksImportant(name: String, type: String): Boolean {
        val value = "$name $type"
        return !rejected.containsMatchIn(value) && important.containsMatchIn(value)
    }

    private fun category(name: String, type: String): Triple<String, String, Int> {
        val value = "$name $type"
        return when {
            Regex("湿地|wetland", RegexOption.IGNORE_CASE).containsMatchIn(value) ->
                Triple("wetland", "Wetland", 96)
            Regex("河|湖|水库|river|lake", RegexOption.IGNORE_CASE)
                .containsMatchIn(value) ->
                Triple("river", "River", 92)
            Regex(
                "公园|风景区|景区|森林公园|郊野|park|scenic",
                RegexOption.IGNORE_CASE,
            ).containsMatchIn(value) ->
                Triple("park", "Park", 88)
            Regex("桥|闸|坝|码头|bridge|lock", RegexOption.IGNORE_CASE)
                .containsMatchIn(value) ->
                Triple("bridge", "Bridge", 82)
            Regex("镇|乡|街道|村|town|village", RegexOption.IGNORE_CASE)
                .containsMatchIn(value) ->
                Triple("town", "Town", 76)
            else -> Triple("landmark", "Landmark", 70)
        }
    }

    private fun coordinate(value: String): Pair<Double, Double>? {
        val values = value.trim().split(",")
        if (values.size != 2) return null
        val lon = values[0].toDoubleOrNull() ?: return null
        val lat = values[1].toDoubleOrNull() ?: return null
        return lon to lat
    }

    private fun hasNearbySameCategory(
        selected: List<JournalRoutePlaceCandidate>,
        candidate: JournalRoutePlaceCandidate,
    ): Boolean = selected.any {
        it.category == candidate.category &&
            kotlin.math.abs(it.progressM - candidate.progressM) < 2_000.0
    }
}

class JournalRoutePlaceFinder(
    private val apiKey: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .build(),
    private val lookup: ((Double, Double) -> JSONObject?)? = null,
) {
    fun discover(route: JSONObject): JSONArray {
        val points = route.optJSONArray("points")
            ?: route.optJSONArray("preview_points")
            ?: return JSONArray()
        if (points.length() < 2) return JSONArray()
        val sampleCount = minOf(16, points.length())
        val distanceM = route.optDouble("distance_m", 0.0)
        val gcj = JournalRouteCoordinates.isGcj02(route)
        val candidates = mutableListOf<JournalRoutePlaceCandidate>()
        for (sample in 0 until sampleCount) {
            val pointIndex = (
                sample.toDouble() * (points.length() - 1) /
                    (sampleCount - 1).coerceAtLeast(1)
                ).toInt()
            val point = points.optJSONObject(pointIndex) ?: continue
            val rawLat = point.optDouble("lat", Double.NaN)
            val rawLon = point.optDouble("lon", Double.NaN)
            if (rawLat.isNaN() || rawLon.isNaN()) continue
            val position = if (gcj) {
                rawLon to rawLat
            } else {
                wgs84ToGcj02(rawLat, rawLon)
            }
            val regeocode = runCatching {
                lookup?.invoke(position.first, position.second)
                    ?: reverseGeocode(position.first, position.second)
            }.getOrNull() ?: continue
            candidates += JournalRoutePlaceRules.collect(
                regeocode = regeocode,
                pointIndex = pointIndex,
                fallbackLon = position.first,
                fallbackLat = position.second,
                progressM = distanceM * pointIndex /
                    (points.length() - 1).coerceAtLeast(1),
            )
        }
        return JSONArray().apply {
            JournalRoutePlaceRules.select(candidates)
                .forEachIndexed { index, place ->
                    put(
                        JSONObject()
                            .put("id", "place-${index + 1}")
                            .put("name", place.name)
                            .put("category", place.category)
                            .put("categoryLabel", place.categoryLabel)
                            .put("lon", place.lon)
                            .put("lat", place.lat)
                            .put("progress_m", place.progressM)
                            .put("point_index", place.pointIndex),
                    )
                }
        }
    }

    private fun reverseGeocode(lon: Double, lat: Double): JSONObject? {
        if (apiKey.isBlank()) return null
        val url = "https://restapi.amap.com/v3/geocode/regeo"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", apiKey)
            .addQueryParameter(
                "location",
                String.format(Locale.US, "%.6f,%.6f", lon, lat),
            )
            .addQueryParameter("radius", "300")
            .addQueryParameter("extensions", "all")
            .addQueryParameter("roadlevel", "0")
            .build()
        val request = Request.Builder().url(url).get().build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val payload = JSONObject(response.body?.string().orEmpty())
            if (payload.optString("status") != "1") return null
            payload.optJSONObject("regeocode")
        }
    }

    companion object {
        fun wgs84ToGcj02(lat: Double, lon: Double): Pair<Double, Double> {
            if (lon !in 72.004..137.8347 || lat !in 0.8293..55.8271) {
                return lon to lat
            }
            val dLatValue = transformLat(lon - 105.0, lat - 35.0)
            val dLonValue = transformLon(lon - 105.0, lat - 35.0)
            val radLat = lat / 180.0 * Math.PI
            var magic = sin(radLat)
            magic = 1 - 0.00669342162296594323 * magic * magic
            val sqrtMagic = sqrt(magic)
            val dLat = dLatValue * 180.0 /
                ((6335552.717000426 / (magic * sqrtMagic)) * Math.PI)
            val dLon = dLonValue * 180.0 /
                ((6378245.0 / sqrtMagic * cos(radLat)) * Math.PI)
            return (lon + dLon) to (lat + dLat)
        }

        private fun transformLat(lon: Double, lat: Double): Double {
            var value = -100 + 2 * lon + 3 * lat +
                0.2 * lat * lat + 0.1 * lon * lat +
                0.2 * sqrt(kotlin.math.abs(lon))
            value += (20 * sin(6 * lon * Math.PI) +
                20 * sin(2 * lon * Math.PI)) * 2 / 3
            value += (20 * sin(lat * Math.PI) +
                40 * sin(lat / 3 * Math.PI)) * 2 / 3
            value += (160 * sin(lat / 12 * Math.PI) +
                320 * sin(lat * Math.PI / 30)) * 2 / 3
            return value
        }

        private fun transformLon(lon: Double, lat: Double): Double {
            var value = 300 + lon + 2 * lat +
                0.1 * lon * lon + 0.1 * lon * lat +
                0.1 * sqrt(kotlin.math.abs(lon))
            value += (20 * sin(6 * lon * Math.PI) +
                20 * sin(2 * lon * Math.PI)) * 2 / 3
            value += (20 * sin(lon * Math.PI) +
                40 * sin(lon / 3 * Math.PI)) * 2 / 3
            value += (150 * sin(lon / 12 * Math.PI) +
                300 * sin(lon / 30 * Math.PI)) * 2 / 3
            return value
        }
    }
}
