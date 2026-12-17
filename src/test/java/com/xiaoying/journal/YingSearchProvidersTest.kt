package com.xiaoying.journal

import java.nio.file.Files
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSearchProvidersTest {
    @Test
    fun exaResultsUseUniformSourcesAndCitations() {
        val root = Files.createTempDirectory("ying-exa").toFile()
        try {
            val keys = YingSearchProviderKeyStore(root)
            keys.save("exa", "exa-key")
            val client = YingExaSearchClient(
                keys = keys,
                transport = YingExaTransport { query, limit, apiKey ->
                    assertEquals("river policy", query)
                    assertEquals(2, limit)
                    assertEquals("exa-key", apiKey)
                    JSONObject().put(
                        "results",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("title", "River policy")
                                    .put("url", "https://example.com/policy")
                                    .put("text", "Official river policy.")
                                    .put("publishedDate", "2026-12-08"),
                            )
                            .put(
                                JSONObject()
                                    .put("title", "Unsafe")
                                    .put(
                                        "url",
                                        "http://example.com/insecure",
                                    )
                                    .put("text", "Ignored"),
                            ),
                    )
                },
                clock = {
                    Instant.parse("2026-12-09T10:00:00Z")
                },
            )

            val result = client.search("river policy", 2)

            assertEquals("exa", result.getString("provider"))
            assertEquals(1, result.getJSONArray("items").length())
            val item = result.getJSONArray("items").getJSONObject(0)
            assertEquals("2026-12-08", item.getString("publishedDate"))
            assertEquals(
                "2026-12-09T10:00:00Z",
                item.getString("retrievedAt"),
            )
            assertEquals(
                "2026-12-09T10:00:00Z",
                result.getJSONArray("citations")
                    .getJSONObject(0)
                    .getString("retrievedAt"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun routedProviderFallsBackAfterFailure() {
        val failed = YingWebSearchProvider { _, _ ->
            error("Provider unavailable")
        }
        val successful = YingWebSearchProvider { _, _ ->
            JSONObject()
                .put("provider", "parallel")
                .put(
                    "items",
                    JSONArray().put(
                        JSONObject()
                            .put("title", "Fresh source")
                            .put("url", "https://example.com/fresh"),
                    ),
                )
        }
        val router = YingRoutedSearchProvider(
            mapOf(
                "tavily" to failed,
                "parallel" to successful,
            ),
        )

        val result = router.search("fresh information", 3)

        assertEquals("parallel", result.getString("provider"))
        assertEquals(1, result.getJSONArray("attempts").length())
        assertEquals(
            "failed",
            result.getJSONArray("attempts")
                .getJSONObject(0)
                .getString("status"),
        )
    }

    @Test
    fun keyStoreRejectsUnknownProviderAndDoesNotExposeKey() {
        val root = Files.createTempDirectory("ying-search-keys").toFile()
        try {
            val keys = YingSearchProviderKeyStore(root)
            val status = keys.save("parallel", "parallel-secret")
            keys.setPreferred("parallel")

            assertTrue(
                status.getJSONObject("parallel")
                    .getBoolean("configured"),
            )
            assertEquals("parallel", keys.status().getString("preferred"))
            assertTrue(!status.toString().contains("parallel-secret"))
            assertThrows(IllegalArgumentException::class.java) {
                keys.save("unknown", "secret")
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun preferredProviderIsTriedFirst() {
        val calls = mutableListOf<String>()
        val router = YingRoutedSearchProvider(
            providers = mapOf(
                "tavily" to YingWebSearchProvider { _, _ ->
                    calls += "tavily"
                    JSONObject()
                        .put("provider", "tavily")
                        .put("items", JSONArray())
                },
                "exa" to YingWebSearchProvider { _, _ ->
                    calls += "exa"
                    JSONObject()
                        .put("provider", "exa")
                        .put(
                            "items",
                            JSONArray().put(
                                JSONObject()
                                    .put("title", "Preferred")
                                    .put(
                                        "url",
                                        "https://example.com/preferred",
                                    ),
                            ),
                        )
                },
            ),
            preferredProvider = { "exa" },
        )

        val result = router.search("preferred", 2)

        assertEquals("exa", result.getString("provider"))
        assertEquals(listOf("exa"), calls)
    }
}
