package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTavilyClientTest {
    @Test
    fun storesKeyAndBuildsReadOnlySearchResult() {
        val root = Files.createTempDirectory("ying-tavily-test").toFile()
        try {
            val store = YingTavilyCredentialStore(root)
            store.save("tvly-test-key")
            var capturedQuery = ""
            var capturedLimit = 0
            var capturedKey = ""
            val client = YingTavilyClient(store) {
                query, limit, apiKey ->
                capturedQuery = query
                capturedLimit = limit
                capturedKey = apiKey
                JSONObject().put(
                    "results",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("title", "Example result")
                                .put("url", "https://example.com/page")
                                .put("content", "Useful summary."),
                        )
                        .put(
                            JSONObject()
                                .put("title", "Unsafe result")
                                .put("url", "http://example.com/insecure")
                                .put("content", "Ignored."),
                        ),
                )
            }

            val result = client.search("journal search", 5)

            assertEquals("journal search", capturedQuery)
            assertEquals(5, capturedLimit)
            assertEquals("tvly-test-key", capturedKey)
            assertEquals("tavily", result.getString("provider"))
            assertEquals(1, result.getJSONArray("items").length())
            assertEquals(
                "https://example.com/page",
                result.getJSONArray("items")
                    .getJSONObject(0)
                    .getString("url"),
            )
            assertEquals(
                "Example result",
                result.getJSONArray("citations")
                    .getJSONObject(0)
                    .getString("title"),
            )
            assertFalse(result.toString().contains("tvly-test-key"))
            assertTrue(store.status().getBoolean("configured"))
            assertNotNull(store.load())
        } finally {
            root.deleteRecursively()
        }
    }
}
