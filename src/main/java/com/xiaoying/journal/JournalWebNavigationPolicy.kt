package com.xiaoying.journal

import java.net.URI

internal enum class JournalWebNavigationAction {
    ALLOW_IN_APP,
    OPEN_EXTERNAL,
    BLOCK,
}

internal object JournalWebNavigationPolicy {
    const val MAIN_PAGE_PATH = "/android_asset/journal.html"

    fun decide(rawUrl: String?): JournalWebNavigationAction {
        val value = rawUrl?.trim().orEmpty()
        if (value.isEmpty()) return JournalWebNavigationAction.BLOCK
        val uri = runCatching { URI(value) }.getOrNull()
            ?: return JournalWebNavigationAction.BLOCK
        return when (uri.scheme?.lowercase()) {
            "file" -> {
                if (
                    uri.userInfo == null &&
                    uri.host.isNullOrBlank() &&
                    uri.path == MAIN_PAGE_PATH
                ) {
                    JournalWebNavigationAction.ALLOW_IN_APP
                } else {
                    JournalWebNavigationAction.BLOCK
                }
            }
            "http", "https" -> {
                if (uri.host.isNullOrBlank() || uri.userInfo != null) {
                    JournalWebNavigationAction.BLOCK
                } else {
                    JournalWebNavigationAction.OPEN_EXTERNAL
                }
            }
            "mailto", "tel" -> {
                if (uri.schemeSpecificPart.isNullOrBlank()) {
                    JournalWebNavigationAction.BLOCK
                } else {
                    JournalWebNavigationAction.OPEN_EXTERNAL
                }
            }
            "about" -> {
                if (value.equals("about:blank", ignoreCase = true)) {
                    JournalWebNavigationAction.ALLOW_IN_APP
                } else {
                    JournalWebNavigationAction.BLOCK
                }
            }
            else -> JournalWebNavigationAction.BLOCK
        }
    }
}
