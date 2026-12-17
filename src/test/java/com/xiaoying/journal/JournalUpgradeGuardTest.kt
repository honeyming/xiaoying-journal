package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalUpgradeGuardTest {
    @Test
    fun checkpointsOnlyWhenVersionChangesWithLocalContent() {
        assertTrue(
            JournalUpgradeGuard.shouldCheckpoint(
                lastVersion = "0.16.4",
                currentVersion = "0.16.5",
                hasContent = true,
            ),
        )
        assertFalse(
            JournalUpgradeGuard.shouldCheckpoint(
                lastVersion = "0.16.5",
                currentVersion = "0.16.5",
                hasContent = true,
            ),
        )
        assertFalse(
            JournalUpgradeGuard.shouldCheckpoint(
                lastVersion = "",
                currentVersion = "0.16.5",
                hasContent = true,
            ),
        )
        assertFalse(
            JournalUpgradeGuard.shouldCheckpoint(
                lastVersion = "0.16.4",
                currentVersion = "0.16.5",
                hasContent = false,
            ),
        )
    }
}
