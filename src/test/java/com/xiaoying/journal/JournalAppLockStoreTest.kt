package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAppLockStoreTest {
    @Test
    fun storesAHashAndVerifiesThePasscode() {
        val root = createTempDir("app-lock")
        try {
            val file = File(root, "app-lock.json")
            val store = JournalAppLockStore(file)

            val saved = store.setPasscode("4729")

            assertTrue(saved.ok)
            assertTrue(store.status().enabled)
            assertFalse(file.readText().contains("4729"))
            assertTrue(store.verify("4729").ok)
            assertFalse(store.verify("0000").ok)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun locksAfterFiveFailuresThenAllowsTheCorrectPasscode() {
        var now = 1_000L
        val root = createTempDir("app-lock-rate")
        try {
            val store = JournalAppLockStore(
                File(root, "app-lock.json"),
                clock = { now },
            )
            store.setPasscode("2468")

            repeat(5) {
                assertFalse(store.verify("0000").ok)
            }

            val locked = store.verify("2468")
            assertFalse(locked.ok)
            assertTrue(locked.status.lockRemainingMillis > 0L)

            now += 30_001L
            assertTrue(store.verify("2468").ok)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun clearDisablesTheLock() {
        val root = createTempDir("app-lock-clear")
        try {
            val store = JournalAppLockStore(
                File(root, "app-lock.json"),
            )
            store.setPasscode("1357")

            val cleared = store.clear()

            assertFalse(cleared.enabled)
            assertFalse(store.verify("1357").ok)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun createTempDir(prefix: String): File =
        kotlin.io.path.createTempDirectory(prefix).toFile()
}
