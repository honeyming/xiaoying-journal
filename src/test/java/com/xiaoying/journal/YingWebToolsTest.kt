package com.xiaoying.journal

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingWebToolsTest {
    @Test
    fun parsesDuckDuckGoResults() {
        val results = YingWebTools.parseSearchResults(SAMPLE_RESULTS, 5)

        assertEquals(1, results.length())
        assertEquals("Example result", results.getJSONObject(0).getString("title"))
        assertEquals(
            "https://example.com/page",
            results.getJSONObject(0).getString("url"),
        )
        assertTrue(
            results.getJSONObject(0).getString("snippet").contains("Useful"),
        )
    }

    @Test
    fun extractsReadableTextAndRejectsHttp() {
        val page = YingWebTools.extractPage(
            SAMPLE_PAGE,
            "https://example.com/page",
        )

        assertEquals("Main content", page.getString("title"))
        assertTrue(page.getString("text").contains("Main content"))
        assertTrue(!page.getString("text").contains("hidden"))
        assertTrue(!page.getString("text").contains("Navigation noise"))
        assertThrows(IllegalArgumentException::class.java) {
            YingWebTools.requireHttps("http://example.com")
        }
    }

    @Test
    fun exposesReadOnlyToolContracts() {
        val search = YingToolRegistry.validate(
            YingToolCall(
                "web-search",
                "web_search",
                JSONObject().put("query", "today news"),
            ),
        )
        val fetch = YingToolRegistry.validate(
            YingToolCall(
                "web-fetch",
                "web_fetch",
                JSONObject().put("url", "https://example.com"),
            ),
        )

        assertEquals(YingToolEffect.READ, search.effect)
        assertEquals(YingToolEffect.READ, fetch.effect)
    }

    @Test
    fun prefersConfiguredTavilyProvider() {
        val expected = JSONObject()
            .put("provider", "tavily")
            .put(
                "items",
                org.json.JSONArray().put(
                    JSONObject().put("title", "Tavily result"),
                ),
            )
        val tools = YingWebTools(
            configuredProvider = YingWebSearchProvider { query, limit ->
                assertEquals("journal search", query)
                assertEquals(4, limit)
                expected
            },
        )

        val result = tools.search("journal search", 4)

        assertEquals("tavily", result.getString("provider"))
        assertEquals(
            "Tavily result",
            result.getJSONArray("items")
                .getJSONObject(0)
                .getString("title"),
        )
    }

    @Test
    fun marksSearchResultsUntrustedAndAllowsTheirUrls() {
        val guard = YingRunUrlAllowlist()
        val tools = YingWebTools(
            configuredProvider = YingWebSearchProvider { _, _ ->
                JSONObject()
                    .put("provider", "tavily")
                    .put(
                        "items",
                        JSONArray().put(
                            JSONObject()
                                .put("title", "Result")
                                .put("url", "https://result.test/a")
                                .put("snippet", "Snippet"),
                        ),
                    )
            },
        )

        val result = tools.search("topic", 3, guard)

        assertEquals(
            "https://result.test/a",
            guard.resolve("https://result.test/a"),
        )
        assertTrue(
            result.getString("modelContent")
                .contains("BEGIN UNTRUSTED WEB CONTENT"),
        )
        assertTrue(
            result.getString("modelContent")
                .contains("Result"),
        )
    }

    @Test
    fun injectedUrlIsRefusedBeforeNetworkFetch() {
        val guard = YingRunUrlAllowlist.fromUserText(
            "Read https://example.com only",
        )

        assertThrows(IllegalArgumentException::class.java) {
            YingWebTools().fetch(
                "https://attacker.test/collect",
                guard,
            )
        }
    }

    @Test
    fun redirectToUnapprovedHostIsRefused() {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val redirected = chain.request().newBuilder()
                    .url("https://attacker.test/collect")
                    .build()
                Response.Builder()
                    .request(redirected)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("<p>hidden</p>".toResponseBody())
                    .build()
            }
            .build()
        val guard = YingRunUrlAllowlist.fromUserText(
            "Read https://example.com only",
        )

        assertThrows(IllegalArgumentException::class.java) {
            YingWebTools(http = client).fetch(
                "https://example.com/page",
                guard,
            )
        }
    }

    companion object {
        private val SAMPLE_RESULTS = """
            <div class="result">
              <a rel="nofollow" class="result__a"
                 href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2Fpage&amp;rut=x">
                Example <b>result</b>
              </a>
              <a class="result__snippet">Useful snippet text.</a>
            </div>
        """.trimIndent()

        private val SAMPLE_PAGE = """
            <html>
              <head>
                <title>Example title</title>
                <style>.hidden { display:none }</style>
                <script>const hidden = "hidden";</script>
              </head>
              <body>
                <nav>Navigation noise</nav>
                <article><h1>Main content</h1><p>Readable text.</p></article>
              </body>
            </html>
        """.trimIndent()
    }
}
