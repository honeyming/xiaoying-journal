package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalRoutePlaceRulesTest {
    @Test
    fun keepsRealGeographyAndRejectsRidingServices() {
        val response = JSONObject()
            .put(
                "addressComponent",
                JSONObject().put("township", "郝各庄镇"),
            )
            .put(
                "aois",
                JSONArray().put(
                    JSONObject()
                        .put("name", "青岚湖国家湿地公园")
                        .put("type", "风景名胜;公园广场;公园")
                        .put("location", "117.334,39.661"),
                ),
            )
            .put(
                "pois",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("name", "中石化加油站")
                            .put("type", "汽车服务;加油站")
                            .put("location", "117.335,39.662"),
                    )
                    .put(
                        JSONObject()
                            .put("name", "青岚湖大桥")
                            .put("type", "交通设施;桥梁")
                            .put("location", "117.336,39.663"),
                    )
                    .put(
                        JSONObject()
                            .put("name", "龙潭村村委会")
                            .put("type", "政府机构;村民委员会")
                            .put("location", "117.337,39.664"),
                    )
                    .put(
                        JSONObject()
                            .put("name", "青岚湖国际湿地公园公交站")
                            .put("type", "交通设施服务;公交车站")
                            .put("location", "117.338,39.665"),
                    ),
            )

        val places = JournalRoutePlaceRules.select(
            JournalRoutePlaceRules.collect(
                response,
                pointIndex = 300,
                fallbackLon = 117.33,
                fallbackLat = 39.66,
                progressM = 18_400.0,
            ),
        )
        val names = places.map { it.name }

        assertTrue("郝各庄镇" in names)
        assertTrue("青岚湖国家湿地公园" in names)
        assertTrue("青岚湖大桥" in names)
        assertTrue("中石化加油站" !in names)
        assertTrue("龙潭村村委会" !in names)
        assertTrue("青岚湖国际湿地公园公交站" !in names)
        assertEquals(names.sortedBy { places[names.indexOf(it)].progressM }, names)
    }

    @Test
    fun limitsResultsToSixPlaces() {
        val places = (1..9).map { index ->
            JournalRoutePlaceCandidate(
                name = "重要地点$index",
                category = if (index % 2 == 0) "town" else "landmark",
                categoryLabel = if (index % 2 == 0) "Town" else "Landmark",
                priority = 70,
                lon = 117.3 + index / 1000.0,
                lat = 39.6 + index / 1000.0,
                progressM = index * 1000.0,
                pointIndex = index,
            )
        }

        assertEquals(6, JournalRoutePlaceRules.select(places).size)
    }

    @Test
    fun selectsPlacesAcrossTheWholeRide() {
        val places = (0 until 12).map { index ->
            JournalRoutePlaceCandidate(
                name = "地点$index",
                category = "landmark",
                categoryLabel = "Landmark",
                priority = if (index < 3) 100 else 70,
                lon = 117.3 + index / 1000.0,
                lat = 39.6 + index / 1000.0,
                progressM = index * 5_000.0,
                pointIndex = index,
            )
        }

        val selected = JournalRoutePlaceRules.select(places)

        assertTrue(selected.any { it.progressM >= 50_000.0 })
    }

    @Test
    fun avoidsNearbyDuplicatesOfTheSameCategory() {
        val places = listOf(
            JournalRoutePlaceCandidate(
                name = "青岚湖国家湿地公园",
                category = "wetland",
                categoryLabel = "Wetland",
                priority = 96,
                lon = 117.31,
                lat = 39.68,
                progressM = 10_000.0,
                pointIndex = 10,
            ),
            JournalRoutePlaceCandidate(
                name = "青岚湖国家湿地公园空中廊道",
                category = "wetland",
                categoryLabel = "Wetland",
                priority = 95,
                lon = 117.311,
                lat = 39.681,
                progressM = 10_500.0,
                pointIndex = 11,
            ),
        )

        val selected = JournalRoutePlaceRules.select(places)

        assertEquals(1, selected.size)
    }

    @Test
    fun keepsPartialResultsWhenOneLookupFails() {
        val route = JSONObject()
            .put("source", "zontes")
            .put("coordinate_system", "gcj02")
            .put("distance_m", 1000)
            .put(
                "points",
                JSONArray()
                    .put(JSONObject().put("lat", 39.70).put("lon", 117.29))
                    .put(JSONObject().put("lat", 39.71).put("lon", 117.30)),
            )
        var calls = 0
        val finder = JournalRoutePlaceFinder(
            apiKey = "",
            lookup = { _, _ ->
                calls += 1
                if (calls == 2) error("network failed")
                JSONObject()
                    .put(
                        "addressComponent",
                        JSONObject().put("township", "宝平街道"),
                    )
            },
        )

        val places = finder.discover(route)

        assertEquals(1, places.length())
    }
}
