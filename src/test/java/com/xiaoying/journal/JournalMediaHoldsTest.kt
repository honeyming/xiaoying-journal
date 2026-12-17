package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalMediaHoldsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun persistsHoldsAcrossRestartUntilTheOwnerReleasesThem() {
        val file = File(temporary.root, "holds.json")
        val first = JournalMediaHolds(file) { 1_000L }

        assertTrue(first.hold(HASH_A, "editor:draft-1", 10_000L))
        val restarted = JournalMediaHolds(file) { 2_000L }

        assertTrue(restarted.isHeld(HASH_A))
        assertEquals(1, restarted.releaseOwner("editor:draft-1"))
        assertFalse(restarted.isHeld(HASH_A))
    }

    @Test
    fun expiresStaleHoldsWithoutAffectingAnotherOwner() {
        val holds = JournalMediaHolds { 1_000L }
        holds.hold(HASH_A, "expired", 500L)
        holds.hold(HASH_A, "active", 5_000L)

        assertTrue(holds.isHeld(HASH_A))
        assertEquals(1, holds.pruneExpired(1_600L))
        assertTrue(holds.isHeld(HASH_A))
        assertEquals(1, holds.releaseOwner("active"))
        assertFalse(holds.isHeld(HASH_A))
    }

    @Test
    fun mergesRestoredHoldsWithoutShorteningExistingLeases() {
        val current = JournalMediaHolds { 1_000L }
        current.hold(HASH_A, "editor:draft-1", 10_000L)
        val restored = File(temporary.root, "restored-holds.json")
        JournalMediaHolds(restored) { 1_000L }
            .hold(HASH_A, "editor:draft-1", 5_000L)

        current.mergeFrom(restored)

        assertTrue(current.isHeld(HASH_A, 9_000L))
        assertEquals(1, current.releaseOwner("editor:draft-1"))
    }

    private companion object {
        const val HASH_A =
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    }
}
