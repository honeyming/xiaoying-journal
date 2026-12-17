package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalLocalDiscoveryBeaconTest {
    @Test
    fun beaconContainsOnlyPublicConnectionMetadata() {
        val payload = JSONObject(
            JournalLocalDiscoveryBeacon.payload(
                endpoints = listOf(
                    "http://192.168.1.20:8789/mcp",
                    "http://192.168.1.20:8789/mcp",
                ),
                now = 123L,
            ),
        )

        assertEquals("xiaoying-journal", payload.getString("service"))
        assertEquals(1, payload.getInt("version"))
        assertEquals(123L, payload.getLong("sentAt"))
        assertEquals(1, payload.getJSONArray("endpoints").length())
        assertEquals(
            "http://192.168.1.20:8789/mcp",
            payload.getJSONArray("endpoints").getString(0),
        )
    }
}
