package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPhoneMapTest {
    @Test
    fun parsesAmapPoisIntoJournalPlaceCards() {
        val payload = JSONObject()
            .put("status", "1")
            .put(
                "pois",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("name", "青岚湖")
                            .put("location", "116.767406,39.952409")
                            .put("pname", "北京市")
                            .put("cityname", "北京市")
                            .put("adname", "通州区")
                            .put("address", "青岚湖"),
                    )
                    .put(
                        JSONObject()
                            .put("name", "青岚湖")
                            .put("location", "116.767406,39.952409")
                            .put("pname", "北京市")
                            .put("cityname", "北京市")
                            .put("adname", "通州区")
                            .put("address", "青岚湖"),
                    )
                    .put(
                        JSONObject()
                            .put("name", "青岚湖（香河段）")
                            .put("location", "117.006000,39.760000")
                            .put("pname", "河北省")
                            .put("cityname", "廊坊市")
                            .put("adname", "香河县")
                            .put("address", "青岚湖"),
                    ),
            )

        val results = JournalPhoneMap.parseSearchResponse(payload)

        assertEquals(2, results.length())
        val place = results.getJSONObject(0)
        assertEquals("青岚湖", place.getString("label"))
        assertEquals("中国", place.getString("country"))
        assertEquals("北京市", place.getString("city"))
        assertEquals("通州区", place.getString("district"))
        assertEquals("amap", place.getString("source"))
        assertTrue(place.getDouble("lat") in 39.94..39.97)
        assertTrue(place.getDouble("lon") in 116.75..116.78)
        assertEquals("香河县", results.getJSONObject(1).getString("district"))
    }
}
