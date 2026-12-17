package com.xiaoying.journal

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

enum class JournalCaptureInputKind {
    PAGE,
    SELECTION,
}

data class JournalCaptureInput(
    val sourceUrl: String,
    val canonicalIdentity: String,
    val selectedText: String,
    val kind: JournalCaptureInputKind,
)

object JournalCaptureSource {
    private val TRACKING_PARAMETERS = setOf(
        "from",
        "isappinstalled",
        "scene",
        "share_source",
        "share_token",
        "sharer_shareid",
        "sharer_sharetime",
        "spm",
        "srcid",
    )

    fun lock(sharedText: String): JournalCaptureInput? {
        val sourceUrl = JournalCaptureArticleExtractor.firstUrl(sharedText)
            ?: return null
        val canonical = canonicalIdentity(sourceUrl) ?: return null
        val selected = selectedText(sharedText, sourceUrl)
        return JournalCaptureInput(
            sourceUrl = sourceUrl,
            canonicalIdentity = canonical,
            selectedText = selected,
            kind = if (selected.isBlank()) {
                JournalCaptureInputKind.PAGE
            } else {
                JournalCaptureInputKind.SELECTION
            },
        )
    }

    fun canonicalIdentity(value: String): String? {
        val uri = runCatching { URI(value.trim()) }.getOrNull()
            ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host
            ?.lowercase()
            ?.removePrefix("www.")
            ?.takeIf(String::isNotBlank)
            ?: return null
        val port = uri.port.takeIf {
            it > 0 &&
                !(scheme == "http" && it == 80) &&
                !(scheme == "https" && it == 443)
        }
        val path = uri.rawPath?.takeIf(String::isNotBlank) ?: "/"
        val query = uri.rawQuery.orEmpty()
            .split('&')
            .filter(String::isNotBlank)
            .filterNot { pair ->
                val name = pair.substringBefore('=')
                val decoded = runCatching {
                    URLDecoder.decode(
                        name,
                        StandardCharsets.UTF_8.name(),
                    )
                }.getOrDefault(name)
                decoded.lowercase().let {
                    it in TRACKING_PARAMETERS || it.startsWith("utm_")
                }
            }
            .sorted()
            .joinToString("&")
        return buildString {
            append(scheme)
            append("://")
            append(host)
            port?.let {
                append(':')
                append(it)
            }
            append(path)
            if (query.isNotBlank()) {
                append('?')
                append(query)
            }
        }
    }

    private fun selectedText(
        sharedText: String,
        sourceUrl: String,
    ): String = sharedText
        .replace(sourceUrl, " ")
        .trim(' ', '\t', '\n', '\r', ',', '，', ';', '；', ':', '：')
        .trim()
}
