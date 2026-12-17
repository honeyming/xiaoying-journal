package com.xiaoying.journal

import java.net.URI

enum class JournalCaptureRejectionKind {
    LOGIN,
    CHALLENGE,
    NAVIGATION,
    TRUNCATED,
}

data class JournalCaptureRejection(
    val kind: JournalCaptureRejectionKind,
    val message: String,
)

object JournalCaptureSafety {
    private val LOGIN_PATH = Regex(
        """(?i)(?:^|/)(?:auth|captcha|login|passport|sign-in|signin|verify)(?:/|$)""",
    )
    private val CHALLENGE_MARKERS = listOf(
        "环境异常",
        "访问过于频繁",
        "请完成验证",
        "checking your browser",
        "cf-chl-",
        "verify you are human",
    )
    private val META_REFRESH = Regex(
        """(?is)<meta\b[^>]*http-equiv\s*=\s*["']?refresh["']?[^>]*content\s*=\s*["'][^"']*url\s*=\s*([^"']+)["']""",
    )
    private val CANONICAL_LINK = Regex(
        """(?is)<link\b(?=[^>]*rel\s*=\s*["']?canonical["']?)[^>]*href\s*=\s*["']([^"']+)["']""",
    )

    fun inspect(
        finalUrl: String,
        html: String,
    ): JournalCaptureRejection? {
        val expected = JournalCaptureSource.canonicalIdentity(finalUrl)
            ?: return rejection(
                JournalCaptureRejectionKind.NAVIGATION,
                "The page has an unsupported source identity.",
            )
        val path = runCatching { URI(finalUrl).path }.getOrNull().orEmpty()
        if (
            LOGIN_PATH.containsMatchIn(path) ||
            html.contains("type=\"password\"", ignoreCase = true) ||
            (
                html.contains("id=\"login\"", ignoreCase = true) &&
                    html.contains("<form", ignoreCase = true)
                )
        ) {
            return rejection(
                JournalCaptureRejectionKind.LOGIN,
                "The source opened a login page instead of the article.",
            )
        }
        if (CHALLENGE_MARKERS.any { html.contains(it, ignoreCase = true) }) {
            return rejection(
                JournalCaptureRejectionKind.CHALLENGE,
                "The source requires browser verification.",
            )
        }
        val redirected = (
            META_REFRESH.find(html)?.groupValues?.getOrNull(1)
                ?: CANONICAL_LINK.find(html)
                    ?.groupValues
                    ?.getOrNull(1)
            )
            ?.trim()
            ?.let { resolve(finalUrl, it) }
            ?.let(JournalCaptureSource::canonicalIdentity)
        if (redirected != null && redirected != expected) {
            return rejection(
                JournalCaptureRejectionKind.NAVIGATION,
                "The page navigated to another source before capture.",
            )
        }
        return null
    }

    fun truncated(): JournalCaptureRejection = rejection(
        JournalCaptureRejectionKind.TRUNCATED,
        "The article is too long and would be truncated.",
    )

    private fun resolve(base: String, target: String): String? =
        runCatching { URI(base).resolve(target).toString() }.getOrNull()

    private fun rejection(
        kind: JournalCaptureRejectionKind,
        message: String,
    ) = JournalCaptureRejection(kind, message)
}
