package com.xiaoying.journal

import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class YingTavilyCredentialStore(
    root: File,
    private val cipher: YingSecretCipher = YingIdentitySecretCipher,
) {
    private val directory = File(root, "tavily").apply { mkdirs() }
    private val file = File(directory, "credentials.json")
    private val lock = Any()

    fun save(apiKey: String): JSONObject {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotBlank()) { "Tavily API Key is required." }
        require(cleanKey.length <= 4_096) { "Tavily API Key is too long." }
        synchronized(lock) {
            file.writeText(
                JSONObject()
                    .put("payload", ENCRYPTED_PREFIX + cipher.encrypt(cleanKey))
                    .put("updatedAt", System.currentTimeMillis())
                    .toString(),
            )
        }
        return status()
    }

    fun load(): String? = synchronized(lock) {
        if (!file.isFile) return null
        runCatching {
            val stored = JSONObject(file.readText()).optString("payload")
            if (!stored.startsWith(ENCRYPTED_PREFIX)) return null
            cipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX))
                .trim()
                .takeIf(String::isNotBlank)
        }.getOrNull()
    }

    fun status(): JSONObject = JSONObject()
        .put("configured", load() != null)

    fun clear() {
        synchronized(lock) {
            file.delete()
        }
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "enc:"
    }
}

fun interface YingTavilyTransport {
    fun search(
        query: String,
        maxResults: Int,
        apiKey: String,
    ): JSONObject
}

class OkHttpYingTavilyTransport(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build(),
) : YingTavilyTransport {
    override fun search(
        query: String,
        maxResults: Int,
        apiKey: String,
    ): JSONObject {
        val body = JSONObject()
            .put("query", query)
            .put("max_results", maxResults)
            .put("search_depth", "basic")
            .put("include_answer", false)
            .toString()
            .toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://api.tavily.com/search")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            require(text.length <= MAX_RESPONSE_CHARS) {
                "Tavily response is too large."
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful) {
                val message = json?.optString("detail").orEmpty()
                    .ifBlank { text.take(300) }
                throw IllegalStateException(
                    "Tavily request failed with HTTP ${response.code}" +
                        (if (message.isBlank()) "" else ": $message"),
                )
            }
            return json ?: throw IllegalStateException(
                "Tavily returned invalid JSON.",
            )
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val MAX_RESPONSE_CHARS = 2_000_000
    }
}

fun interface YingWebSearchProvider {
    fun search(query: String, limit: Int): JSONObject
}

class YingTavilyClient(
    private val credentials: YingTavilyCredentialStore,
    private val clock: () -> Instant = Instant::now,
    private val transport: YingTavilyTransport = OkHttpYingTavilyTransport(),
) : YingWebSearchProvider {
    fun status(): JSONObject = credentials.status()

    fun testConnection(): JSONObject = search(
        "Tavily API connection test",
        1,
    ).put("connected", true)

    override fun search(query: String, limit: Int): JSONObject {
        val clean = query.trim()
        require(clean.isNotBlank()) { "Web search query is required." }
        val apiKey = credentials.load()
            ?: throw IllegalStateException(
                "Tavily is not configured on this phone.",
            )
        val response = transport.search(
            clean.take(MAX_QUERY_CHARS),
            limit.coerceIn(1, 20),
            apiKey,
        )
        val source = response.optJSONArray("results") ?: JSONArray()
        val items = JSONArray()
        val citations = JSONArray()
        val retrievedAt = clock().toString()
        for (index in 0 until source.length()) {
            val result = source.optJSONObject(index) ?: continue
            val url = runCatching {
                YingWebTools.requireHttps(result.optString("url"))
            }.getOrNull() ?: continue
            val item = JSONObject()
                .put("title", result.optString("title").ifBlank { url })
                .put("url", url)
                .put("snippet", result.optString("content"))
                .put("retrievedAt", retrievedAt)
            val published = result.optString("published_date")
            if (published.isNotBlank()) {
                item.put("publishedDate", published)
            }
            val citationIndex = items.length()
            items.put(item)
            citations.put(
                JSONObject()
                    .put("id", "W${citationIndex + 1}")
                    .put("title", item.optString("title"))
                    .put("url", url)
                    .put("excerpt", item.optString("snippet"))
                    .put("retrievedAt", item.optString("retrievedAt"))
                    .put(
                        "publishedDate",
                        item.optString("publishedDate"),
                    ),
            )
        }
        return JSONObject()
            .put("query", clean)
            .put("provider", "tavily")
            .put("items", items)
            .put("citations", citations)
    }

    companion object {
        private const val MAX_QUERY_CHARS = 400
    }
}
