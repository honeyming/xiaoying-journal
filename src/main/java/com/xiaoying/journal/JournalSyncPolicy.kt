package com.xiaoying.journal

import java.io.IOException

object JournalSyncPolicy {
    fun isRetryable(exc: Exception): Boolean =
        exc is IOException ||
            (exc is JournalApiException && exc.status >= 500)
}
