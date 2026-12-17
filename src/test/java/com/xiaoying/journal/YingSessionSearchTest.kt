package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSessionSearchTest {
    @Test
    fun extractsACompactSnippetAroundTheQuery() {
        val text = "开头".repeat(100) +
            "青岚湖骑行记录" +
            "结尾".repeat(100)

        val snippet = YingSessionSearch.snippet("青岚湖", text)

        assertTrue(snippet.contains("青岚湖骑行记录"))
        assertTrue(snippet.length <= 300)
    }

    @Test
    fun fallsBackToTheBeginningWhenTheQueryIsOnlyInMetadata() {
        assertEquals(
            "A short transcript",
            YingSessionSearch.snippet("Codex", "A short transcript"),
        )
    }
}
