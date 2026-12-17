package com.xiaoying.journal

object JournalPrivacyPolicy {
    fun shouldShowCover(enabled: Boolean, appResumed: Boolean): Boolean =
        enabled && !appResumed

    fun shouldSecureWindow(enabled: Boolean): Boolean = enabled
}
