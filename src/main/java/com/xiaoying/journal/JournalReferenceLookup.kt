package com.xiaoying.journal

import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class JournalReferenceLookup(
    private val cacheFile: File,
    private val clock: () -> Instant = Instant::now,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    fun lookup(rawTerm: String, rawSource: String): JSONObject {
        val term = JournalDictionaryLookup.cleanTerm(rawTerm)
        require(term.isNotBlank()) {
            "Enter a Chinese character, word, or idiom."
        }
        val source = rawSource.trim().lowercase()
        require(source == "wikipedia" || source == "baidu") {
            "Choose Wikipedia or Baidu Baike."
        }
        cached(term, source, freshOnly = true)?.let { return it }
        val stale = cached(term, source, freshOnly = false)
        val result = try {
            when (source) {
                "wikipedia" -> fetchWikipedia(term)
                else -> fetchBaidu(term)
            }
        } catch (error: IOException) {
            stale?.let {
                return it.put("offline", true)
            }
            throw IllegalStateException(
                "Not cached yet. Connect once to save this " +
                    "article for offline reading.",
                error,
            )
        }
        saveCache(term, source, result)
        return JSONObject(result.toString())
            .put("cached", false)
    }

    private fun fetchWikipedia(term: String): JSONObject {
        val url = WIKIPEDIA_API.toHttpUrl().newBuilder()
            .addQueryParameter("action", "query")
            .addQueryParameter("prop", "extracts")
            .addQueryParameter("exintro", "1")
            .addQueryParameter("explaintext", "1")
            .addQueryParameter("redirects", "1")
            .addQueryParameter("titles", term)
            .addQueryParameter("format", "json")
            .addQueryParameter("origin", "*")
            .build()
        val root = fetchJson(url.toString())
        val pages = root.optJSONObject("query")
            ?.optJSONObject("pages")
            ?: throw IllegalArgumentException(
                "Wikipedia returned no page.",
            )
        val iterator = pages.keys()
        while (iterator.hasNext()) {
            val page = pages.optJSONObject(iterator.next()) ?: continue
            val summary = page.optString("extract")
                .trim()
                .take(MAX_SUMMARY_CHARS)
            if (summary.isBlank() || page.has("missing")) continue
            return referenceResult(
                term = term,
                title = page.optString("title").ifBlank { term },
                source = "Wikipedia",
                summary = summary,
                sourceUrl = WIKIPEDIA_ARTICLE +
                    encodePath(page.optString("title").ifBlank { term }),
            )
        }
        throw IllegalArgumentException(
            "No Wikipedia entry was found.",
        )
    }

    private fun fetchBaidu(term: String): JSONObject {
        val url = BAIDU_API.toHttpUrl().newBuilder()
            .addQueryParameter("scope", "103")
            .addQueryParameter("format", "json")
            .addQueryParameter("appid", "379020")
            .addQueryParameter("bk_key", term)
            .addQueryParameter("bk_length", "1600")
            .build()
        val root = fetchJson(url.toString())
        val abstract = cleanHtml(root.optString("abstract"))
            .trim()
            .take(MAX_SUMMARY_CHARS)
        val summary = abstract.ifBlank {
            cleanHtml(root.optString("desc"))
                .trim()
                .take(MAX_SUMMARY_CHARS)
        }
        require(summary.isNotBlank()) {
            "No Baidu Baike entry was found."
        }
        return referenceResult(
            term = term,
            title = root.optString("title").ifBlank { term },
            source = "Baidu Baike",
            summary = summary,
            sourceUrl = BAIDU_ARTICLE + encodePath(term),
        )
    }

    private fun fetchJson(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "Reference request returned HTTP ${response.code}."
            }
            val body = response.body?.string().orEmpty()
            require(body.isNotBlank()) {
                "The reference service returned an empty response."
            }
            return JSONObject(body)
        }
    }

    private fun referenceResult(
        term: String,
        title: String,
        source: String,
        summary: String,
        sourceUrl: String,
    ): JSONObject = JSONObject()
        .put("term", term)
        .put("title", title)
        .put("source", source)
        .put("summary", summary)
        .put("sourceUrl", sourceUrl)
        .put("fetchedAt", clock().toString())

    private fun cached(
        term: String,
        source: String,
        freshOnly: Boolean,
    ): JSONObject? =
        synchronized(this) {
            val key = cacheKey(term, source)
            val item = readCache().optJSONObject(key) ?: return null
            val fetchedAt = runCatching {
                Instant.parse(item.optString("fetchedAt"))
            }.getOrNull() ?: return null
            if (
                freshOnly &&
                Duration.between(fetchedAt, clock()).toDays() > CACHE_DAYS
            ) {
                return null
            }
            JSONObject(item.toString())
                .put("cached", true)
                .put("offline", !freshOnly)
        }

    private fun readCache(): JSONObject {
        if (!cacheFile.isFile) return JSONObject()
        return runCatching {
            JSONObject(cacheFile.readText(Charsets.UTF_8))
                .optJSONObject("items")
                ?: JSONObject()
        }.getOrDefault(JSONObject())
    }

    private fun saveCache(
        term: String,
        source: String,
        result: JSONObject,
    ) = synchronized(this) {
        val items = readCache()
        items.put(cacheKey(term, source), JSONObject(result.toString()))
        while (items.length() > MAX_CACHE_ITEMS) {
            val oldest = items.keys().asSequence()
                .minByOrNull { key ->
                    items.optJSONObject(key)
                        ?.optString("fetchedAt")
                        .orEmpty()
                }
                ?: break
            items.remove(oldest)
        }
        cacheFile.parentFile?.mkdirs()
        val temporary = File(cacheFile.parentFile, cacheFile.name + ".tmp")
        temporary.writeText(
            JSONObject()
                .put("version", 1)
                .put("items", items)
                .toString(),
            Charsets.UTF_8,
        )
        if (!temporary.renameTo(cacheFile)) {
            cacheFile.writeText(temporary.readText(Charsets.UTF_8))
            temporary.delete()
        }
    }

    private fun cacheKey(term: String, source: String): String =
        "$source:$term"

    private fun encodePath(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "_")

    private fun cleanHtml(value: String): String =
        value
            .replace(Regex("""(?is)<script[^>]*>.*?</script>"""), "")
            .replace(Regex("""(?is)<style[^>]*>.*?</style>"""), "")
            .replace(Regex("""(?is)<[^>]+>"""), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("""\s+"""), " ")
            .trim()

    companion object {
        private const val CACHE_DAYS = 90L
        private const val MAX_CACHE_ITEMS = 120
        private const val MAX_SUMMARY_CHARS = 8_000
        private const val WIKIPEDIA_API =
            "https://zh.wikipedia.org/w/api.php"
        private const val WIKIPEDIA_ARTICLE =
            "https://zh.wikipedia.org/wiki/"
        private const val BAIDU_API =
            "https://baike.baidu.com/api/openapi/BaikeLemmaCardApi"
        private const val BAIDU_ARTICLE =
            "https://baike.baidu.com/item/"
        private const val USER_AGENT =
            "XiaoyingJournal/0.25.45 (Android reference lookup)"
    }
}
