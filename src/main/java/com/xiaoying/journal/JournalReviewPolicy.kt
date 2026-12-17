package com.xiaoying.journal

object JournalReviewPolicy {
    fun useLocalFirst(): Boolean = true

    fun useDedicatedLocalExecutor(): Boolean = true

    fun refreshRemote(
        configured: Boolean,
        backendOnline: Boolean?,
    ): Boolean = configured && backendOnline != false
}
