package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Document
import org.w3c.dom.Element

class JournalLocalRouteStore(
    private val root: File,
) {
    companion object {
        private const val PREVIEW_LIMIT = 80
        private const val MAX_FULL_ROUTE_FOR_SUMMARY = 8L * 1024L * 1024L
    }

    init {
        root.mkdirs()
    }

    fun parseGpx(
        payload: String,
        sourceRef: String,
    ): JSONObject = parseRoute(
        payload.toByteArray(Charsets.UTF_8),
        sourceRef.ifBlank { "ride.gpx" },
    )

    fun parseRoute(
        payload: ByteArray,
        sourceRef: String,
    ): JSONObject {
        return when (sourceRef.substringAfterLast('.', "").lowercase()) {
            "kml" -> parseKmlPayload(payload, "kml", sourceRef)
            "kmz" -> parseKmzPayload(payload, sourceRef)
            else -> parseGpxPayload(payload, sourceRef)
        }
    }

    private fun parseGpxPayload(
        payload: ByteArray,
        sourceRef: String,
    ): JSONObject {
        val document = parseXml(payload, "Invalid GPX document")
        val nodes = document.getElementsByTagNameNS("*", "trkpt")
        val points = JSONArray()
        var previous: Pair<Double, Double>? = null
        for (index in 0 until nodes.length) {
            val node = nodes.item(index) as? Element ?: continue
            val lat = node.getAttribute("lat").toDoubleOrNull() ?: continue
            val lon = node.getAttribute("lon").toDoubleOrNull() ?: continue
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            if (previous == lat to lon) continue
            previous = lat to lon
            val times = node.getElementsByTagNameNS("*", "time")
            val time = times.item(0)?.textContent?.trim()
                ?.let { runCatching { Instant.parse(it).toString() }.getOrNull() }
                .orEmpty()
            points.put(
                JSONObject()
                    .put("lat", lat)
                    .put("lon", lon)
                    .put("time", time),
            )
        }
        require(points.length() >= 2) {
            "GPX must contain at least two track points"
        }
        return buildRoute(points, "gpx", sourceRef)
    }

    private fun parseKmlPayload(
        payload: ByteArray,
        source: String,
        sourceRef: String,
    ): JSONObject {
        val document = parseXml(payload, "Invalid KML document")
        val candidates = mutableListOf<JSONArray>()
        val lines = document.getElementsByTagNameNS("*", "LineString")
        for (index in 0 until lines.length) {
            val line = lines.item(index) as? Element ?: continue
            val coordinates = line
                .getElementsByTagNameNS("*", "coordinates")
                .item(0)
                ?.textContent
                ?: continue
            val points = parseKmlCoordinates(coordinates)
            if (points.length() >= 2) candidates.add(points)
        }
        val tracks = document.getElementsByTagNameNS("*", "Track")
        for (index in 0 until tracks.length) {
            val track = tracks.item(index) as? Element ?: continue
            val coordinates = track.getElementsByTagNameNS("*", "coord")
            val timestamps = track.getElementsByTagNameNS("*", "when")
            val points = JSONArray()
            var previous: Pair<Double, Double>? = null
            for (pointIndex in 0 until coordinates.length) {
                val parts = coordinates.item(pointIndex)
                    ?.textContent
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    .orEmpty()
                if (parts.size < 2) continue
                val lon = parts[0].toDoubleOrNull() ?: continue
                val lat = parts[1].toDoubleOrNull() ?: continue
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
                if (previous == lat to lon) continue
                previous = lat to lon
                val time = timestamps.item(pointIndex)
                    ?.textContent
                    ?.trim()
                    ?.let {
                        runCatching { Instant.parse(it).toString() }
                            .getOrNull()
                    }
                    .orEmpty()
                points.put(
                    JSONObject()
                        .put("lat", lat)
                        .put("lon", lon)
                        .put("time", time),
                )
            }
            if (points.length() >= 2) candidates.add(points)
        }
        require(candidates.isNotEmpty()) {
            "KML must contain a LineString or Track"
        }
        val points = candidates.maxBy { it.length() }
        return buildRoute(points, source, sourceRef)
    }

    private fun parseKmzPayload(
        payload: ByteArray,
        sourceRef: String,
    ): JSONObject {
        var firstKml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(payload)).use { archive ->
            while (true) {
                val entry = archive.nextEntry ?: break
                if (
                    entry.isDirectory ||
                    !entry.name.lowercase().endsWith(".kml")
                ) {
                    continue
                }
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = archive.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 40 * 1024 * 1024) {
                        "KML document inside KMZ is too large"
                    }
                    output.write(buffer, 0, count)
                }
                val bytes = output.toByteArray()
                if (entry.name.substringAfterLast('/').equals(
                        "doc.kml",
                        ignoreCase = true,
                    )
                ) {
                    return parseKmlPayload(bytes, "kmz", sourceRef)
                }
                if (firstKml == null) firstKml = bytes
            }
        }
        val kml = firstKml
            ?: throw IllegalArgumentException("KMZ must contain a KML document")
        return parseKmlPayload(kml, "kmz", sourceRef)
    }

    private fun parseKmlCoordinates(text: String): JSONArray {
        val points = JSONArray()
        var previous: Pair<Double, Double>? = null
        for (token in text.trim().split(Regex("\\s+"))) {
            val values = token.split(',')
            if (values.size < 2) continue
            val lon = values[0].toDoubleOrNull() ?: continue
            val lat = values[1].toDoubleOrNull() ?: continue
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            if (previous == lat to lon) continue
            previous = lat to lon
            points.put(
                JSONObject()
                    .put("lat", lat)
                    .put("lon", lon)
                    .put("time", ""),
            )
        }
        return points
    }

    private fun parseXml(payload: ByteArray, errorMessage: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching {
                setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true,
                )
            }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return runCatching {
            factory.newDocumentBuilder().parse(
                ByteArrayInputStream(payload),
            )
        }.getOrElse {
            throw IllegalArgumentException(errorMessage)
        }
    }

    private fun buildRoute(
        points: JSONArray,
        source: String,
        sourceRef: String,
    ): JSONObject {
        var distance = 0.0
        var latMin = Double.POSITIVE_INFINITY
        var latMax = Double.NEGATIVE_INFINITY
        var lonMin = Double.POSITIVE_INFINITY
        var lonMax = Double.NEGATIVE_INFINITY
        val times = mutableListOf<Instant>()
        for (index in 0 until points.length()) {
            val point = points.getJSONObject(index)
            val lat = point.getDouble("lat")
            val lon = point.getDouble("lon")
            latMin = minOf(latMin, lat)
            latMax = maxOf(latMax, lat)
            lonMin = minOf(lonMin, lon)
            lonMax = maxOf(lonMax, lon)
            point.optString("time").takeIf(String::isNotBlank)
                ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                ?.let(times::add)
            if (index > 0) {
                val prior = points.getJSONObject(index - 1)
                distance += haversine(
                    prior.getDouble("lat"),
                    prior.getDouble("lon"),
                    lat,
                    lon,
                )
            }
        }
        val duration = if (times.size >= 2) {
            times.maxOf { it.epochSecond } - times.minOf { it.epochSecond }
        } else {
            0L
        }
        return JSONObject()
            .put("source", source)
            .put("source_ref", sourceRef)
            .put("points", points)
            .put("point_count", points.length())
            .put("distance_m", distance)
            .put("duration_s", duration)
            .put("bbox_lat_min", latMin)
            .put("bbox_lat_max", latMax)
            .put("bbox_lon_min", lonMin)
            .put("bbox_lon_max", lonMax)
    }

    fun save(
        entryId: String,
        clientEntryId: String,
        route: JSONObject,
    ) {
        val routeText = route.toString()
        val summaryText = routeSummary(route).toString()
        keys(entryId, clientEntryId).forEach { key ->
            writeFile(
                file(key),
                routeText.toByteArray(Charsets.UTF_8),
            )
            writeFile(
                summaryFile(key),
                summaryText.toByteArray(Charsets.UTF_8),
            )
            marker(key).delete()
        }
    }

    fun load(
        entryId: String,
        clientEntryId: String,
    ): JSONObject? {
        val key = keys(entryId, clientEntryId)
            .firstOrNull { file(it).isFile && !marker(it).isFile }
            ?: return null
        return runCatching {
            JSONObject(file(key).readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun isDeleted(
        entryId: String,
        clientEntryId: String,
    ): Boolean =
        keys(entryId, clientEntryId).any { marker(it).isFile }

    fun delete(
        entryId: String,
        clientEntryId: String,
    ) {
        keys(entryId, clientEntryId).forEach { key ->
            file(key).delete()
            summaryFile(key).delete()
            marker(key).writeText("1")
        }
    }

    fun apply(timeline: JSONObject): JSONObject {
        val items = timeline.optJSONArray("items") ?: return timeline
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            val aliases = keys(
                entry.optString("id"),
                entry.optString("client_entry_id"),
            )
            if (aliases.any { marker(it).isFile }) {
                entry.remove("route")
                entry.put("route_id", "")
                continue
            }
            val key = aliases.firstOrNull {
                file(it).isFile || summaryFile(it).isFile
            } ?: continue
            val route = routeSummaryFor(key)
            if (route != null) entry.put("route", route)
        }
        return timeline
    }

    private fun preview(points: JSONArray): JSONArray {
        val limit = PREVIEW_LIMIT
        if (points.length() <= limit) return JSONArray(points.toString())
        val step = (points.length() - 1).toDouble() / (limit - 1)
        return JSONArray().apply {
            for (index in 0 until limit) {
                put(points.getJSONObject((index * step).toInt()))
            }
        }
    }

    private fun keys(
        entryId: String,
        clientEntryId: String,
    ): List<String> = buildList {
        entryId.trim().takeIf(String::isNotBlank)?.let(::add)
        clientEntryId.trim().takeIf(String::isNotBlank)?.let(::add)
        if (entryId.startsWith("local-")) {
            entryId.removePrefix("local-")
                .takeIf(String::isNotBlank)
                ?.let(::add)
        }
    }.distinct()

    private fun file(key: String): File =
        File(root, "${digest(key)}.json")

    private fun summaryFile(key: String): File =
        File(root, "${digest(key)}.summary.json")

    private fun marker(key: String): File =
        File(root, "${digest(key)}.deleted")

    private fun digest(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        val digits = "0123456789abcdef"
        val output = CharArray(bytes.size * 2)
        bytes.forEachIndexed { index, byte ->
            val valueByte = byte.toInt() and 0xff
            output[index * 2] = digits[valueByte ushr 4]
            output[index * 2 + 1] = digits[valueByte and 0x0f]
        }
        return String(output)
    }

    private fun routeSummary(route: JSONObject): JSONObject {
        val summary = JSONObject(route.toString())
        val points = route.optJSONArray("points") ?: JSONArray()
        summary.put("preview_points", preview(points))
        summary.remove("points")
        return summary
    }

    private fun routeSummaryFor(key: String): JSONObject? {
        val summary = summaryFile(key)
        if (summary.isFile) {
            return runCatching {
                JSONObject(summary.readText(Charsets.UTF_8))
            }.getOrNull()
        }
        val full = file(key)
        if (!full.isFile) return null
        if (full.length() > MAX_FULL_ROUTE_FOR_SUMMARY) {
            return JSONObject()
                .put("source", "local")
                .put("source_ref", "")
                .put("preview_points", JSONArray())
                .put("point_count", 0)
        }
        val route = runCatching {
            JSONObject(full.readText(Charsets.UTF_8))
        }.getOrNull() ?: return null
        val compact = routeSummary(route)
        runCatching {
            writeFile(
                summary,
                compact.toString().toByteArray(Charsets.UTF_8),
            )
        }
        return compact
    }

    private fun writeFile(target: File, bytes: ByteArray) {
        val temporary = File(target.parentFile, target.name + ".part")
        FileOutputStream(temporary).use { it.write(bytes) }
        if (target.exists()) target.delete()
        check(temporary.renameTo(target)) {
            "Could not save local route."
        }
    }

    private fun haversine(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val radius = 6_371_000.0
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val deltaLat = Math.toRadians(lat2 - lat1)
        val deltaLon = Math.toRadians(lon2 - lon1)
        val value = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(p1) * cos(p2) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * radius * asin(sqrt(value))
    }
}
