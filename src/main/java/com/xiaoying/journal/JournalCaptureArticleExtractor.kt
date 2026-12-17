package com.xiaoying.journal

import java.net.URI
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

data class JournalCaptureArticle(
    val title: String,
    val text: String,
    val finalUrl: String = "",
    val canonicalIdentity: String = "",
    val truncated: Boolean = false,
    val reader: String = "generic",
    val images: List<JournalCaptureImageRef> = emptyList(),
)

class JournalCaptureArticleExtractor(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    fun fetch(url: String): JournalCaptureArticle {
        val cleanUrl = requireNotNull(normalizeWebUrl(url)) {
            "A public HTTP(S) URL is required."
        }
        val request = Request.Builder()
            .url(cleanUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15) " +
                    "XiaoyingJournal/0.16 Capture",
            )
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "The article returned HTTP ${response.code}."
            }
            val type = response.header("Content-Type").orEmpty()
            require(
                type.isBlank() ||
                    type.contains("html", ignoreCase = true) ||
                    type.contains("text/", ignoreCase = true),
            ) {
                "The shared URL is not a readable article."
            }
            val declared = response.body?.contentLength() ?: -1L
            require(declared < 0 || declared <= MAX_HTML_BYTES) {
                "The shared article is too large."
            }
            val bytes = response.body?.bytes() ?: ByteArray(0)
            require(bytes.size <= MAX_HTML_BYTES) {
                "The shared article is too large."
            }
            val finalUrl = response.request.url.toString()
            val canonical = JournalCaptureSource.canonicalIdentity(finalUrl)
                ?: throw IllegalArgumentException(
                    "The article redirected to an unsupported source.",
                )
            val html = bytes.toString(Charsets.UTF_8)
            JournalCaptureSafety.inspect(finalUrl, html)?.let { rejection ->
                throw IllegalArgumentException(rejection.message)
            }
            val parsed = parse(cleanUrl, html)
            if (parsed.truncated) {
                throw IllegalArgumentException(
                    JournalCaptureSafety.truncated().message,
                )
            }
            val article = parsed.copy(
                finalUrl = finalUrl,
                canonicalIdentity = canonical,
            )
            require(article.text.isNotBlank()) {
                "No readable article text was found."
            }
            return article
        }
    }

    companion object {
        private const val MAX_HTML_BYTES = 2 * 1024 * 1024
        private const val MAX_TEXT_CHARS = 60_000

        fun firstUrl(value: String): String? =
            Regex(
                """https?://[^\s<>"'`]+""",
                RegexOption.IGNORE_CASE,
            ).find(value)
                ?.value
                ?.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')
                ?.let(::normalizeWebUrl)

        fun normalizeWebUrl(value: String): String? {
            val clean = value.trim()
            if (clean.isEmpty()) return null
            val uri = runCatching { URI(clean) }.getOrNull() ?: return null
            if (
                !uri.scheme.equals("http", true) &&
                !uri.scheme.equals("https", true)
            ) {
                return null
            }
            if (uri.host.isNullOrBlank()) return null
            return uri.toString()
        }

        fun parse(url: String, html: String): JournalCaptureArticle {
            val content = JournalCaptureReader.extract(url, html)
            val truncated = content.text.length > MAX_TEXT_CHARS
            return JournalCaptureArticle(
                title = content.title.take(240),
                text = content.text.take(MAX_TEXT_CHARS),
                truncated = truncated,
                reader = content.reader,
                images = content.images,
            )
        }
    }
}
