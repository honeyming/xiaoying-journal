package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalLocalRouteStoreTest {
    @Test
    fun parsesSavesLoadsAndRemovesGpxRouteOnPhone() {
        val root = Files.createTempDirectory("journal-route-test").toFile()
        try {
            val store = JournalLocalRouteStore(root.resolve("routes"))
            val route = store.parseGpx(
                """
                <gpx version="1.1">
                  <trk><name>Morning ride</name><trkseg>
                    <trkpt lat="39.9500" lon="116.7600">
                      <time>2026-11-26T01:00:00Z</time>
                    </trkpt>
                    <trkpt lat="39.9510" lon="116.7610">
                      <time>2026-11-26T01:02:00Z</time>
                    </trkpt>
                  </trkseg></trk>
                </gpx>
                """.trimIndent(),
                "morning.gpx",
            )
            store.save("entry-1", "client-1", route)

            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )
            store.apply(timeline)

            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(2, entry.getJSONObject("route").getInt("point_count"))
            assertTrue(entry.getJSONObject("route").getDouble("distance_m") > 0)
            assertEquals(
                2,
                store.load("entry-1", "client-1")
                    ?.getJSONArray("points")
                    ?.length(),
            )

            store.delete("entry-1", "client-1")
            val cleared = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1")
                        .put("route", JSONObject().put("point_count", 2)),
                ),
            )
            store.apply(cleared)

            assertFalse(
                cleared.getJSONArray("items").getJSONObject(0)
                    .has("route"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun parsesKmlAndKmzRoutesOnPhone() {
        val root = Files.createTempDirectory("journal-route-kml-test").toFile()
        try {
            val store = JournalLocalRouteStore(root.resolve("routes"))
            val kml = """
                <kml><Document><Placemark><LineString><coordinates>
                  117.2,39.1,0 117.21,39.11,0
                </coordinates></LineString></Placemark></Document></kml>
            """.trimIndent()
            val kmlRoute = store.parseRoute(
                kml.toByteArray(),
                "ride.kml",
            )
            assertEquals("kml", kmlRoute.getString("source"))
            assertEquals(2, kmlRoute.getInt("point_count"))

            val output = ByteArrayOutputStream()
            ZipOutputStream(output).use { archive ->
                archive.putNextEntry(ZipEntry("doc.kml"))
                archive.write(kml.toByteArray())
                archive.closeEntry()
            }
            val kmzRoute = store.parseRoute(
                output.toByteArray(),
                "ride.kmz",
            )
            assertEquals("kmz", kmzRoute.getString("source"))
            assertEquals(2, kmzRoute.getInt("point_count"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun timelineUsesRouteSummaryWithoutReadingLargeOriginal() {
        val root = Files.createTempDirectory("journal-route-summary-test").toFile()
        try {
            val routeRoot = root.resolve("routes")
            val store = JournalLocalRouteStore(routeRoot)
            val route = JSONObject()
                .put("source", "gpx")
                .put("source_ref", "ride.gpx")
                .put("points", JSONArray().apply {
                    put(JSONObject().put("lat", 39.1).put("lon", 117.2))
                    put(JSONObject().put("lat", 39.2).put("lon", 117.3))
                })
                .put("point_count", 2)
                .put("distance_m", 15_000.0)
            store.save("entry-summary", "client-summary", route)

            val files = routeRoot.listFiles().orEmpty()
            assertTrue(files.any { it.name.endsWith(".summary.json") })
            val full = files.first {
                it.name.endsWith(".json") &&
                    !it.name.endsWith(".summary.json")
            }
            full.writeText("{" + "x".repeat(8 * 1024 * 1024))

            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-summary")
                        .put("client_entry_id", "client-summary"),
                ),
            )
            store.apply(timeline)

            val summary = timeline.getJSONArray("items")
                .getJSONObject(0)
                .getJSONObject("route")
            assertEquals(2, summary.getInt("point_count"))
            assertEquals(2, summary.getJSONArray("preview_points").length())
            assertFalse(summary.has("points"))
        } finally {
            root.deleteRecursively()
        }
    }
}
