package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YingRunUrlAllowlistTest {
    @Test
    fun allowsUserSitesAndSearchResultUrlsOnly() {
        val guard = YingRunUrlAllowlist.fromUserText(
            "Read https://example.com/article and https://news.site/a",
        )
        guard.allowSearchResults(
            listOf("https://result.test/page?q=1#section"),
        )

        assertEquals(
            "https://example.com/other",
            guard.resolve("https://example.com/other"),
        )
        assertEquals(
            "https://result.test/page?q=1",
            guard.resolve("https://result.test/page?q=1#other"),
        )
        assertNull(guard.resolve("https://attacker.test/collect"))
        assertNull(guard.resolve("https://user:pass@example.com/private"))
    }
}
