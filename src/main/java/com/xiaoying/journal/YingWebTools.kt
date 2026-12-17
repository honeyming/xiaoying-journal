package com.xiaoying.journal

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class YingWebTools(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val configuredProvider: YingWebSearchProvider? = null,
) {
    fun execute(
        validated: YingValidatedToolCall,
        guard: YingRunUrlAllowlist? = null,
    ): JSONObject {
        require(validated.effect == YingToolEffect.READ) {
            "${validated.call.tool} is not a web read tool"
        }
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "web_search" -> search(
                args.optString("query"),
                args.optInt("limit", 6),
                guard,
            )
            "web_fetch" -> fetch(args.optString("url"), guard)
            else -> JSONObject()
                .put("available", false)
                .put("tool", validated.call.tool)
        }
    }

    fun search(
        query: String,
        limit: Int = 6,
        guard: YingRunUrlAllowlist? = null,
    ): JSONObject {
        val clean = query.trim()
        require(clean.isNotBlank()) { "Web search query is required." }
        val boundedLimit = limit.coerceIn(1, 12)
        val providerResult = configuredProvider?.let {
            runCatching { it.search(clean, boundedLimit) }.getOrNull()
        }
        if (
            providerResult != null &&
            (providerResult.optJSONArray("items")?.length() ?: 0) > 0
        ) {
            return guardedSearchResult(
                clean,
                providerResult.optString("provider", "configured"),
                providerResult,
                guard,
            )
        }
        val body = FormBody.Builder()
            .add("q", clean)
            .build()
        val request = Request.Builder()
            .url("https://html.duckduckgo.com/html/")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        val html = executeText(request)
        val results = parseSearchResults(html, boundedLimit)
        val citations = JSONArray()
        for (index in 0 until results.length()) {
            val item = results.getJSONObject(index)
            citations.put(
                JSONObject()
                    .put("id", "W${index + 1}")
                    .put("title", item.optString("title"))
                    .put("url", item.optString("url"))
                    .put("excerpt", item.optString("snippet")),
            )
        }
        return guardedSearchResult(
            clean,
            "duckduckgo",
            JSONObject()
                .put("items", results)
                .put("citations", citations),
            guard,
        )
    }

    fun fetch(
        url: String,
        guard: YingRunUrlAllowlist? = null,
    ): JSONObject {
        val clean = if (guard == null) {
            requireHttps(url)
        } else {
            guard.resolve(url) ?: throw IllegalArgumentException(
                "This web URL was not provided by the user or a current " +
                    "search result.",
            )
        }
        val request = Request.Builder()
            .url(clean)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val html = executeText(request, guard)
        return extractPage(html, clean).apply {
            put("retrievedAt", Instant.now().toString())
            put(
                "modelContent",
                YingUntrustedContent.wrap(getString("text")),
            )
            remove("text")
            put(
                "citations",
                JSONArray().put(
                    JSONObject()
                        .put("id", "W1")
                        .put("url", clean),
                ),
            )
        }
    }

    private fun guardedSearchResult(
        query: String,
        providerName: String,
        raw: JSONObject,
        guard: YingRunUrlAllowlist?,
    ): JSONObject {
        val items = raw.optJSONArray("items") ?: JSONArray()
        guard?.allowSearchResults(
            (0 until items.length()).mapNotNull {
                items.optJSONObject(it)
                    ?.optString("url")
                    ?.takeIf(String::isNotBlank)
            },
        )
        return JSONObject(raw.toString())
            .put("query", query)
            .put("provider", providerName)
            .put("items", items)
            .put(
                "modelContent",
                YingUntrustedContent.wrap(items.toString()),
            )
    }

    private fun executeText(
        request: Request,
        guard: YingRunUrlAllowlist? = null,
    ): String {
        http.newCall(request).execute().use { response ->
            if (guard != null) {
                guard.resolve(response.request.url.toString())
                    ?: throw IllegalArgumentException(
                        "The web request redirected to an unapproved URL.",
                    )
            }
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "Web request failed with HTTP ${response.code}.",
                )
            }
            val declared = response.body?.contentLength() ?: -1L
            require(declared < 0 || declared <= MAX_BYTES) {
                "Web response is too large."
            }
            val bytes = response.body?.bytes() ?: ByteArray(0)
            require(bytes.size <= MAX_BYTES) {
                "Web response is too large."
            }
            return bytes.toString(Charsets.UTF_8)
        }
    }

    companion object {
        private const val MAX_BYTES = 2 * 1024 * 1024
        private const val MAX_TEXT = 120_000
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) XiaoyingJournal/0.14"

        fun requireHttps(value: String): String {
            val uri = runCatching { URI(value.trim()) }.getOrElse {
                throw IllegalArgumentException("Web URL is invalid.")
            }
            require(
                uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank(),
            ) {
                "Web access requires a public HTTPS URL."
            }
            return uri.toString()
        }

        internal fun parseSearchResults(
            html: String,
            limit: Int,
        ): JSONArray {
            val pattern = Regex(
                """(?is)<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
            )
            val snippets = Regex(
                """(?is)<a[^>]*class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</a>""",
            ).findAll(html).map {
                cleanHtml(it.groupValues[1])
            }.toList()
            return JSONArray().apply {
                pattern.findAll(html).take(limit.coerceIn(1, 12))
                    .forEachIndexed { index, match ->
                        val url = decodeResultUrl(match.groupValues[1])
                        if (url.isBlank()) return@forEachIndexed
                        put(
                            JSONObject()
                                .put("title", cleanHtml(match.groupValues[2]))
                                .put("url", url)
                                .put(
                                    "snippet",
                                    snippets.getOrNull(index).orEmpty(),
                                ),
                        )
                    }
            }
        }

        internal fun extractPage(
            html: String,
            url: String,
        ): JSONObject {
            val article = JournalCaptureArticleExtractor.parse(url, html)
            val title = article.title.ifBlank { url }
            val text = article.text.take(MAX_TEXT)
            return JSONObject()
                .put("url", url)
                .put("title", title)
                .put("text", text)
                .put("reader", article.reader)
                .put("truncated", article.truncated)
        }

        private fun decodeResultUrl(value: String): String {
            var target = value.trim()
            if (target.startsWith("//")) target = "https:$target"
            val wrapped = runCatching { URI(target) }.getOrNull()
            val encoded = runCatching {
                wrapped?.rawQuery
                    ?.split('&')
                    ?.firstOrNull { it.startsWith("uddg=") }
                    ?.removePrefix("uddg=")
                    ?.let {
                        URLDecoder.decode(it, Charsets.UTF_8.name())
                    }
            }.getOrNull()
            val candidate = encoded?.takeIf(String::isNotBlank) ?: target
            return runCatching { requireHttps(candidate) }.getOrDefault("")
        }

        private fun cleanHtml(value: String): String =
            value
                .replace(
                    Regex(
                        "(?is)<(script|style|noscript|svg)\\b[^>]*>.*?</\\1>",
                    ),
                    " ",
                )
                .replace(
                    Regex(
                        "(?is)<(br|/p|/div|/li|/h[1-6]|/section|/article)\\b[^>]*>",
                    ),
                    "\n",
                )
                .replace(Regex("(?s)<[^>]+>"), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("[ \\t]+"), " ")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()
    }
}
