package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalReviewPolicyTest {
    @Test
    fun localReviewIsAlwaysAvailableBeforeNetwork() {
        assertTrue(JournalReviewPolicy.useLocalFirst())
        assertTrue(JournalReviewPolicy.useDedicatedLocalExecutor())
    }

    @Test
    fun remoteRefreshOnlyRunsWhenBackendMayBeReachable() {
        assertFalse(JournalReviewPolicy.refreshRemote(false, null))
        assertFalse(JournalReviewPolicy.refreshRemote(true, false))
        assertTrue(JournalReviewPolicy.refreshRemote(true, null))
        assertTrue(JournalReviewPolicy.refreshRemote(true, true))
    }
}
