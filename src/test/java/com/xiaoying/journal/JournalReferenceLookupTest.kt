package com.xiaoying.journal

import java.nio.file.Files
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalReferenceLookupTest {
    @Test
    fun loadsAndCachesWikipediaSummaryInTheApp() {
        val root = Files.createTempDirectory("journal-reference").toFile()
        try {
            var calls = 0
            val lookup = JournalReferenceLookup(
                cacheFile = root.resolve("cache.json"),
                client = mockClient {
                    calls += 1
                    JSONObject()
                        .put(
                            "query",
                            JSONObject().put(
                                "pages",
                                JSONObject().put(
                                    "1",
                                    JSONObject()
                                        .put("title", "成语")
                                        .put(
                                            "extract",
                                            "成语是一种长期沿用的固定短语。",
                                        ),
                                ),
                            ),
                        )
                        .toString()
                },
            )

            val first = lookup.lookup("成语", "wikipedia")
            val second = lookup.lookup("成语", "wikipedia")

            assertEquals(1, calls)
            assertEquals(false, first.getBoolean("cached"))
            assertTrue(second.getBoolean("cached"))
            assertEquals("Wikipedia", second.getString("source"))
            assertTrue(second.getString("summary").contains("固定短语"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun loadsBaiduBaikeSummaryWithoutExternalBrowser() {
        val root = Files.createTempDirectory("journal-baidu").toFile()
        try {
            val lookup = JournalReferenceLookup(
                cacheFile = root.resolve("cache.json"),
                client = mockClient {
                    JSONObject()
                        .put("title", "青岚湖")
                        .put("desc", "中国海河水系五大河之一")
                        .put(
                            "abstract",
                            "青岚湖是海河水系的一条河流，流经河北、北京和天津。",
                        )
                        .toString()
                },
            )

            val result = lookup.lookup("青岚湖", "baidu")

            assertEquals("Baidu Baike", result.getString("source"))
            assertEquals("青岚湖", result.getString("title"))
            assertTrue(result.getString("summary").contains("海河水系"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun mockClient(
        bodyFactory: (okhttp3.Request) -> String,
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(
                    bodyFactory(request).toResponseBody(
                        "application/json".toMediaType(),
                    ),
                )
                .build()
        }
        .build()
}
