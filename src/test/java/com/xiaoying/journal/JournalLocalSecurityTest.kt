package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalLocalSecurityTest {
    @Test
    fun allowsOnlyLocalOriginsForBrowserRequests() {
        assertEquals(
            "https://appassets.androidplatform.net",
            JournalLocalSecurity.normalizedCorsOrigin(
                "https://appassets.androidplatform.net",
            ),
        )
        assertEquals(
            "http://localhost:3000",
            JournalLocalSecurity.normalizedCorsOrigin(
                "http://localhost:3000",
            ),
        )
        assertTrue(JournalLocalSecurity.isAllowedCorsOrigin(null))
        assertFalse(
            JournalLocalSecurity.isAllowedCorsOrigin("https://evil.example"),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedCorsOrigin(
                "http://localhost.evil.example",
            ),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedCorsOrigin(
                "http://localhost:3000/path",
            ),
        )
    }

    @Test
    fun rejectsCarrierInterfacesButKeepsLanAndTailscale() {
        assertTrue(
            JournalLocalSecurity.isAllowedLocalInterface(
                "wlan0",
                loopback = false,
            ),
        )
        assertTrue(
            JournalLocalSecurity.isAllowedLocalInterface(
                "tun0",
                loopback = false,
            ),
        )
        assertTrue(
            JournalLocalSecurity.isAllowedLocalInterface(
                "rmnet_data0",
                loopback = true,
            ),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedLocalInterface(
                "rmnet_data0",
                loopback = false,
            ),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedLocalInterface(
                null,
                loopback = false,
            ),
        )
    }

    @Test
    fun permitsCleartextOnlyForLocalPrivateNetworkEndpoints() {
        assertTrue(
            JournalLocalSecurity.isAllowedTransportUrl(
                "http://192.168.1.20:8789",
            ),
        )
        assertTrue(
            JournalLocalSecurity.isAllowedTransportUrl(
                "http://100.64.0.10:8789/mcp",
            ),
        )
        assertTrue(
            JournalLocalSecurity.isAllowedTransportUrl(
                "http://localhost:11434/v1",
            ),
        )
        assertTrue(
            JournalLocalSecurity.isAllowedTransportUrl(
                "https://api.deepseek.com/v1",
            ),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedTransportUrl(
                "http://example.com/v1",
            ),
        )
        assertFalse(
            JournalLocalSecurity.isAllowedTransportUrl(
                "https://user:pass@example.com/v1",
            ),
        )
    }

    @Test
    fun throttlesRepeatedAuthenticationFailures() {
        var now = 1_000L
        val throttle = JournalAuthThrottle(
            clockMs = { now },
        )
        repeat(4) {
            assertEquals(0L, throttle.recordFailure("192.168.1.8"))
        }
        assertEquals(30L, throttle.recordFailure("192.168.1.8"))
        assertEquals(30L, throttle.retryAfterSeconds("192.168.1.8"))
        now += 30_000L
        assertEquals(0L, throttle.retryAfterSeconds("192.168.1.8"))
        throttle.recordFailure("192.168.1.8")
        throttle.recordSuccess("192.168.1.8")
        assertEquals(0L, throttle.retryAfterSeconds("192.168.1.8"))
    }
}
