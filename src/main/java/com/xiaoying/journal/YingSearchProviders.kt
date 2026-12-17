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

class YingSearchProviderKeyStore(
    root: File,
    private val cipher: YingSecretCipher = YingIdentitySecretCipher,
) {
    private val directory = File(root, "search-providers").apply { mkdirs() }
    private val file = File(directory, "keys.json")
    private val lock = Any()

    fun save(provider: String, apiKey: String): JSONObject {
        val id = providerId(provider)
        val clean = apiKey.trim()
        require(clean.isNotBlank()) { "$id API Key is required." }
        require(clean.length <= 4_096) { "$id API Key is too long." }
        synchronized(lock) {
            val values = readEnvelope()
                .put(id, ENCRYPTED_PREFIX + cipher.encrypt(clean))
            writeEnvelope(values)
        }
        return status()
    }

    fun load(provider: String): String? = synchronized(lock) {
        val stored = readEnvelope().optString(providerId(provider))
        if (!stored.startsWith(ENCRYPTED_PREFIX)) return null
        runCatching {
            cipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX))
                .trim()
                .takeIf(String::isNotBlank)
        }.getOrNull()
    }

    fun status(): JSONObject {
        val providers = JSONObject()
        PROVIDERS.forEach { provider ->
            providers.put(
                provider,
                JSONObject().put(
                    "configured",
                    load(provider) != null,
                ),
            )
        }
        return providers
            .put("preferred", preferred())
    }

    fun setPreferred(provider: String): JSONObject {
        val id = provider.trim().lowercase()
        require(id in ALL_PROVIDERS) { "Unknown search provider." }
        synchronized(lock) {
            writeEnvelope(readEnvelope().put("preferred", id))
        }
        return status()
    }

    fun preferred(): String {
        val value = readEnvelope().optString("preferred")
            .trim()
            .lowercase()
        return value.takeIf { it in ALL_PROVIDERS } ?: "tavily"
    }

    fun clear(provider: String) {
        synchronized(lock) {
            val values = readEnvelope()
            values.remove(providerId(provider))
            writeEnvelope(values)
        }
    }

    private fun readEnvelope(): JSONObject = runCatching {
        JSONObject(file.readText())
    }.getOrDefault(JSONObject())

    private fun writeEnvelope(values: JSONObject) {
        file.writeText(
            JSONObject(values.toString())
                .put("updatedAt", System.currentTimeMillis())
                .toString(),
        )
    }

    private fun providerId(value: String): String {
        val id = value.trim().lowercase()
        require(id in PROVIDERS) { "Unknown search provider." }
        return id
    }

    companion object {
        val PROVIDERS = setOf("exa", "parallel")
        val ALL_PROVIDERS = PROVIDERS + setOf(
            "tavily",
            "duckduckgo",
        )
        private const val ENCRYPTED_PREFIX = "enc:"
    }
}

fun interface YingExaTransport {
    fun search(query: String, limit: Int, apiKey: String): JSONObject
}

class OkHttpYingExaTransport(
    private val http: OkHttpClient = searchHttpClient(),
) : YingExaTransport {
    override fun search(
        query: String,
        limit: Int,
        apiKey: String,
    ): JSONObject {
        val body = JSONObject()
            .put("query", query)
            .put("numResults", limit)
            .put(
                "contents",
                JSONObject().put(
                    "text",
                    JSONObject().put("maxCharacters", 1_500),
                ),
            )
            .toString()
            .toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://api.exa.ai/search")
            .header("x-api-key", apiKey)
            .post(body)
            .build()
        return executeJson(http, request, "Exa")
    }
}

class YingExaSearchClient(
    private val keys: YingSearchProviderKeyStore,
    private val transport: YingExaTransport = OkHttpYingExaTransport(),
    private val clock: () -> Instant = Instant::now,
) : YingWebSearchProvider {
    override fun search(query: String, limit: Int): JSONObject {
        val apiKey = keys.load("exa")
            ?: throw IllegalStateException("Exa is not configured.")
        return normalizeSearchResult(
            query = query,
            provider = "exa",
            raw = transport.search(query, limit, apiKey),
            retrievedAt = clock(),
        )
    }
}

fun interface YingParallelTransport {
    fun search(query: String, limit: Int, apiKey: String): JSONObject
}

class OkHttpYingParallelTransport(
    private val http: OkHttpClient = searchHttpClient(),
) : YingParallelTransport {
    override fun search(
        query: String,
        limit: Int,
        apiKey: String,
    ): JSONObject {
        val body = JSONObject()
            .put("query", query)
            .put("objective", query)
            .put("max_results", limit)
            .toString()
            .toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://api.parallel.ai/v1beta/search")
            .header("x-api-key", apiKey)
            .post(body)
            .build()
        return executeJson(http, request, "Parallel")
    }
}

class YingParallelSearchClient(
    private val keys: YingSearchProviderKeyStore,
    private val transport: YingParallelTransport = OkHttpYingParallelTransport(),
    private val clock: () -> Instant = Instant::now,
) : YingWebSearchProvider {
    override fun search(query: String, limit: Int): JSONObject {
        val apiKey = keys.load("parallel")
            ?: throw IllegalStateException("Parallel is not configured.")
        return normalizeSearchResult(
            query = query,
            provider = "parallel",
            raw = transport.search(query, limit, apiKey),
            retrievedAt = clock(),
        )
    }
}

class YingRoutedSearchProvider(
    private val providers: Map<String, YingWebSearchProvider>,
    private val preferredProvider: () -> String = { "tavily" },
) : YingWebSearchProvider {
    override fun search(query: String, limit: Int): JSONObject {
        val attempts = JSONArray()
        var lastError: Throwable? = null
        val preferred = preferredProvider().trim().lowercase()
        if (preferred == "duckduckgo") {
            throw IllegalStateException(
                "DuckDuckGo fallback selected.",
            )
        }
        val ordered = providers.entries.sortedBy {
            if (it.key == preferred) 0 else 1
        }
        for ((providerId, provider) in ordered) {
            try {
                val result = provider.search(query, limit)
                val items = result.optJSONArray("items") ?: JSONArray()
                if (items.length() > 0) {
                    return JSONObject(result.toString())
                        .put("attempts", attempts)
                }
                attempts.put(
                    JSONObject()
                        .put("provider", result.optString("provider"))
                        .put("status", "empty"),
                )
            } catch (error: Throwable) {
                lastError = error
                attempts.put(
                    JSONObject()
                        .put("provider", providerId)
                        .put("status", "failed")
                        .put(
                            "error",
                            error.message.orEmpty().take(240),
                        ),
                )
            }
        }
        throw lastError ?: IllegalStateException(
            "No configured search provider returned results.",
        )
    }
}

internal fun normalizeSearchResult(
    query: String,
    provider: String,
    raw: JSONObject,
    retrievedAt: Instant,
): JSONObject {
    val source = raw.optJSONArray("results")
        ?: raw.optJSONArray("data")
        ?: raw.optJSONArray("items")
        ?: JSONArray()
    val items = JSONArray()
    val citations = JSONArray()
    for (index in 0 until source.length()) {
        val result = source.optJSONObject(index) ?: continue
        val url = runCatching {
            YingWebTools.requireHttps(result.optString("url"))
        }.getOrNull() ?: continue
        val publishedDate = firstString(
            result,
            "publishedDate",
            "published_date",
            "published",
            "date",
        )
        val snippet = firstString(
            result,
            "snippet",
            "text",
            "content",
            "excerpt",
            "description",
        ).take(2_000)
        val item = JSONObject()
            .put("title", firstString(result, "title", "name").ifBlank { url })
            .put("url", url)
            .put("snippet", snippet)
            .put("retrievedAt", retrievedAt.toString())
        if (publishedDate.isNotBlank()) {
            item.put("publishedDate", publishedDate)
        }
        val citationIndex = items.length()
        items.put(item)
        citations.put(
            JSONObject()
                .put("id", "W${citationIndex + 1}")
                .put("title", item.optString("title"))
                .put("url", url)
                .put("excerpt", snippet)
                .put("retrievedAt", retrievedAt.toString())
                .put(
                    "publishedDate",
                    item.optString("publishedDate"),
                ),
        )
    }
    return JSONObject()
        .put("query", query)
        .put("provider", provider)
        .put("items", items)
        .put("citations", citations)
}

private fun firstString(
    value: JSONObject,
    vararg keys: String,
): String = keys.firstNotNullOfOrNull { key ->
    value.optString(key).trim().takeIf(String::isNotBlank)
}.orEmpty()

private fun searchHttpClient(): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build()

private fun executeJson(
    http: OkHttpClient,
    request: Request,
    provider: String,
): JSONObject {
    http.newCall(request).execute().use { response ->
        val text = response.body?.string().orEmpty()
        require(text.length <= 2_000_000) {
            "$provider response is too large."
        }
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (!response.isSuccessful) {
            val message = json?.optString("error").orEmpty()
                .ifBlank { text.take(300) }
            throw IllegalStateException(
                "$provider request failed with HTTP ${response.code}" +
                    (if (message.isBlank()) "" else ": $message"),
            )
        }
        return json ?: throw IllegalStateException(
            "$provider returned invalid JSON.",
        )
    }
}

private val JSON = "application/json; charset=utf-8".toMediaType()
