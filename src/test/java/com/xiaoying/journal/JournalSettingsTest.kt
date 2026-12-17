package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalSettingsTest {
    @Test
    fun normalizesLanguagePreferences() {
        assertEquals("system", JournalSettings.normalizeLanguage(""))
        assertEquals("system", JournalSettings.normalizeLanguage("unknown"))
        assertEquals("zh-CN", JournalSettings.normalizeLanguage("zh"))
        assertEquals("zh-CN", JournalSettings.normalizeLanguage("zh_CN"))
        assertEquals("en", JournalSettings.normalizeLanguage("en-US"))
    }
}
