package com.xiaoying.journal

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalEntryWriteLocksTest {
    @Test
    fun serializesWritesToTheSameEntry() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val locks = JournalWriteLocks(stripeCount = 8)
            val firstEntered = CountDownLatch(1)
            val releaseFirst = CountDownLatch(1)
            val secondEntered = AtomicBoolean(false)
            val first = executor.submit {
                locks.withLock("entry-1") {
                    firstEntered.countDown()
                    releaseFirst.await(2, TimeUnit.SECONDS)
                }
            }
            assertTrue(firstEntered.await(2, TimeUnit.SECONDS))
            val second = executor.submit {
                locks.withLock("entry-1") {
                    secondEntered.set(true)
                }
            }

            assertFalse(secondEntered.get())
            releaseFirst.countDown()
            first.get(2, TimeUnit.SECONDS)
            second.get(2, TimeUnit.SECONDS)
            assertTrue(secondEntered.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun allowsDifferentEntriesToProceedConcurrently() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val locks = JournalWriteLocks(stripeCount = 8)
            val entered = CountDownLatch(2)
            val release = CountDownLatch(1)
            val first = executor.submit {
                locks.withLock("entry-1") {
                    entered.countDown()
                    release.await(2, TimeUnit.SECONDS)
                }
            }
            val second = executor.submit {
                locks.withLock("entry-2") {
                    entered.countDown()
                    release.await(2, TimeUnit.SECONDS)
                }
            }

            assertTrue(entered.await(2, TimeUnit.SECONDS))
            release.countDown()
            first.get(2, TimeUnit.SECONDS)
            second.get(2, TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
    }
}
