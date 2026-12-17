package com.xiaoying.journal

import java.net.ConnectException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSyncPolicyTest {
    @Test
    fun connectionRefusedIsRetryable() {
        assertTrue(
            JournalSyncPolicy.isRetryable(
                ConnectException("Connection refused"),
            ),
        )
    }

    @Test
    fun permanentClientErrorIsNotRetryable() {
        assertFalse(
            JournalSyncPolicy.isRetryable(
                JournalApiException(409, "attachment_too_large"),
            ),
        )
    }

    @Test
    fun serverFailureIsRetryable() {
        assertTrue(
            JournalSyncPolicy.isRetryable(
                JournalApiException(503, "temporarily unavailable"),
            ),
        )
    }
}
