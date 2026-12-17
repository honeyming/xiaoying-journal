package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalCurrentPlaceTest {
    @Test
    fun parsesReadableAmapPlaceWithoutExposingRawCoordinatesAsTheLabel() {
        val payload = JSONObject()
            .put("status", "1")
            .put(
                "regeocode",
                JSONObject()
                    .put("formatted_address", "北京市通州区青岚湖湖滨路")
                    .put(
                        "addressComponent",
                        JSONObject()
                            .put("country", "中国")
                            .put("province", "北京市")
                            .put("city", JSONArray())
                            .put("district", "通州区")
                            .put("township", "宋庄镇"),
                    )
                    .put(
                        "pois",
                        JSONArray().put(
                            JSONObject().put("name", "青岚湖"),
                        ),
                    ),
            )

        val place = JournalCurrentPlace.parseAmapReverseGeocode(
            payload,
            39.952409,
            116.767406,
        )

        assertEquals("青岚湖", place.getString("label"))
        assertEquals("北京市", place.getString("city"))
        assertEquals("gps-amap", place.getString("source"))
        assertEquals(39.952409, place.getDouble("lat"), 0.000001)
    }

    @Test
    fun fallbackStillKeepsAPhoneLocalMapPoint() {
        val place = JournalCurrentPlace.fallback(39.952409, 116.767406)

        assertEquals("Current location", place.getString("label"))
        assertEquals("gps", place.getString("source"))
        assertTrue(place.getString("address").contains("39.95241"))
    }

    @Test
    fun normalizesEntryPlaceAliasesAndSelection() {
        val place = JournalCurrentPlace.normalizeEntryPlace(
            JSONObject()
                .put("label", " 青岚湖 ")
                .put("lat", 39.952409)
                .put("lon", 116.767406)
                .put("country", "中国")
                .put("region", "北京市")
                .put("city", "北京市")
                .put("selection_text", " 青岚湖河岸 ")
                .put("selection_start", 3)
                .put("selection_end", 8),
        )

        assertEquals("青岚湖", place.getString("place_name"))
        assertEquals("中国", place.getString("country"))
        assertEquals(39.952409, place.getDouble("latitude"), 0.000001)
        assertEquals(116.767406, place.getDouble("longitude"), 0.000001)
        assertEquals("phone", place.getString("source"))
        assertEquals("青岚湖河岸", place.getString("selection_text"))
        assertEquals(3, place.getInt("selection_start"))
        assertEquals(8, place.getInt("selection_end"))
    }

    @Test
    fun normalizesMissingCoordinatesAndIncompleteSelection() {
        val place = JournalCurrentPlace.normalizeEntryPlace(
            JSONObject()
                .put("place_name", "  ")
                .put("latitude", JSONObject.NULL)
                .put("source", "amap")
                .put("selection_text", " 已选文字 ")
                .put("selection_start", 0),
        )

        assertEquals("Current location", place.getString("place_name"))
        assertTrue(place.isNull("latitude"))
        assertTrue(place.isNull("longitude"))
        assertEquals("amap", place.getString("source"))
        assertTrue(!place.has("selection_text"))
        assertTrue(!place.has("selection_start"))
        assertTrue(!place.has("selection_end"))
    }

    @Test
    fun explicitPlaceNameAndSelectionTextAreBounded() {
        val place = JournalCurrentPlace.normalizeEntryPlace(
            JSONObject()
                .put("place_name", " 青岚湖湖滨路 ")
                .put("label", "忽略")
                .put("latitude", 39.9)
                .put("longitude", 116.7)
                .put("selection_text", "x".repeat(700))
                .put("selection_start", 2)
                .put("selection_end", 42),
        )

        assertEquals("青岚湖湖滨路", place.getString("place_name"))
        assertEquals(500, place.getString("selection_text").length)
        assertEquals(39.9, place.getDouble("latitude"), 0.000001)
        assertEquals(116.7, place.getDouble("longitude"), 0.000001)
    }
}
