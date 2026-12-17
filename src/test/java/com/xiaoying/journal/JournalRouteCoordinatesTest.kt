package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalRouteCoordinatesTest {
    @Test
    fun recognizesExplicitGcj02Routes() {
        val route = JSONObject()
            .put("source", "gpx")
            .put("coordinate_system", "gcj02")

        assertTrue(JournalRouteCoordinates.isGcj02(route))
    }

    @Test
    fun treatsLegacyZontesRoutesAsGcj02() {
        val route = JSONObject()
            .put("source", "zontes")

        assertTrue(JournalRouteCoordinates.isGcj02(route))
    }

    @Test
    fun keepsGpxRoutesInWgs84() {
        val route = JSONObject()
            .put("source", "gpx")
            .put("coordinate_system", "wgs84")

        assertFalse(JournalRouteCoordinates.isGcj02(route))
    }
}
