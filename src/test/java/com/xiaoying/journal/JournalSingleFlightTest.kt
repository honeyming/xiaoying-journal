package com.xiaoying.journal

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSingleFlightTest {
    @Test
    fun sharesOneResultBetweenConcurrentCallers() {
        val singleFlight = JournalSingleFlight<String, String>()
        val calls = AtomicInteger(0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val first = executor.submit<String> {
                singleFlight.run("photo-1") {
                    calls.incrementAndGet()
                    started.countDown()
                    assertTrue(release.await(3, TimeUnit.SECONDS))
                    "cached"
                }
            }
            assertTrue(started.await(3, TimeUnit.SECONDS))
            val second = executor.submit<String> {
                singleFlight.run("photo-1") { "unexpected" }
            }
            Thread.sleep(80)
            release.countDown()

            assertEquals("cached", first.get(3, TimeUnit.SECONDS))
            assertEquals("cached", second.get(3, TimeUnit.SECONDS))
            assertEquals(1, calls.get())
            assertEquals(
                "fresh",
                singleFlight.run("photo-1") { "fresh" },
            )
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }
}
