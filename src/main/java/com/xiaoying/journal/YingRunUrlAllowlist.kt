package com.xiaoying.journal

import java.net.URI
import java.util.Locale

class YingRunUrlAllowlist {
    private val exact = linkedSetOf<String>()
    private val hosts = linkedSetOf<String>()

    fun allowSearchResults(urls: Iterable<String>) {
        urls.forEach { value ->
            val uri = canonical(value) ?: return@forEach
            if (uri.userInfo == null) exact += normalized(uri)
        }
    }

    fun resolve(value: String): String? {
        val uri = canonical(value) ?: return null
        if (uri.userInfo != null) return null
        val normalized = normalized(uri)
        return normalized.takeIf {
            it in exact || hostKey(uri.host) in hosts
        }
    }

    companion object {
        private val URL = Regex("""https://[^\s<>"'`]+""")

        fun fromUserText(text: String): YingRunUrlAllowlist =
            YingRunUrlAllowlist().apply {
                URL.findAll(text).forEach { match ->
                    canonical(match.value)?.let {
                        hosts += hostKey(it.host)
                    }
                }
            }

        private fun canonical(value: String): URI? =
            runCatching { URI(value.trim()) }.getOrNull()?.takeIf {
                it.scheme.equals("https", ignoreCase = true) &&
                    !it.host.isNullOrBlank()
            }

        private fun hostKey(host: String): String =
            host.lowercase(Locale.ROOT).removePrefix("www.")

        private fun normalized(uri: URI): String =
            URI(
                "https",
                null,
                hostKey(uri.host),
                uri.port,
                uri.path,
                uri.query,
                null,
            ).toASCIIString()
    }
}
