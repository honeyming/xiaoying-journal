package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDeviceCompatibilityTest {
    @Test
    fun classifiesMajorChineseOemFamilies() {
        assertEquals(
            "xiaomi",
            JournalDeviceCompatibility.manufacturerKey("Xiaomi"),
        )
        assertEquals(
            "oppo",
            JournalDeviceCompatibility.manufacturerKey("realme"),
        )
        assertEquals(
            "huawei",
            JournalDeviceCompatibility.manufacturerKey("HUAWEI"),
        )
        assertEquals(
            "honor",
            JournalDeviceCompatibility.manufacturerKey("HONOR"),
        )
        assertEquals(
            "vivo",
            JournalDeviceCompatibility.manufacturerKey("iQOO"),
        )
        assertEquals(
            "android",
            JournalDeviceCompatibility.manufacturerKey("Other"),
        )
    }

    @Test
    fun describesWebViewAndBackgroundPolicyWithoutDevicePaths() {
        val outdated = JournalDeviceCompatibility.describe(
            manufacturer = "Xiaomi",
            model = "Test Phone",
            sdkInt = 34,
            androidRelease = "14",
            webViewPackage = "com.google.android.webview",
            webViewVersion = "108.0.5359.128",
            backgroundUnrestricted = false,
        )
        assertEquals("xiaomi", outdated.getString("manufacturerKey"))
        assertEquals(
            "Android System WebView",
            outdated.getString("webViewLabel"),
        )
        assertEquals(108, outdated.getInt("webViewMajor"))
        assertTrue(outdated.getBoolean("webViewNeedsUpdate"))
        assertFalse(outdated.getBoolean("backgroundUnrestricted"))

        val current = JournalDeviceCompatibility.describe(
            manufacturer = "OPPO",
            model = "Test Phone",
            sdkInt = 35,
            androidRelease = "15",
            webViewPackage = "com.heytap.webview",
            webViewVersion = "128.0.6613.99",
            backgroundUnrestricted = true,
        )
        assertEquals("oppo", current.getString("manufacturerKey"))
        assertEquals("ColorOS WebView", current.getString("webViewLabel"))
        assertEquals(128, current.getInt("webViewMajor"))
        assertFalse(current.getBoolean("webViewNeedsUpdate"))
        assertTrue(current.getBoolean("backgroundUnrestricted"))
    }
}
