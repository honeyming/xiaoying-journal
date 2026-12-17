package com.xiaoying.journal

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingGenerationSlotTest {
    @Test
    fun serializesConcurrentLocalGenerations() {
        val slot = YingGenerationSlot()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val events = Collections.synchronizedList(mutableListOf<String>())
        val pool = Executors.newFixedThreadPool(2)

        val first = pool.submit {
            slot.run("first") {
                events += "first-start"
                entered.countDown()
                release.await(2, TimeUnit.SECONDS)
                events += "first-end"
            }
        }
        entered.await(2, TimeUnit.SECONDS)
        val second = pool.submit {
            slot.run("second") { events += "second" }
        }

        Thread.sleep(80)
        assertEquals(listOf("first-start"), events.toList())
        release.countDown()
        first.get(2, TimeUnit.SECONDS)
        second.get(2, TimeUnit.SECONDS)
        pool.shutdownNow()

        assertEquals(
            listOf("first-start", "first-end", "second"),
            events.toList(),
        )
    }

    @Test(timeout = 2_000)
    fun cancelActiveMarksTheRunningToken() {
        val slot = YingGenerationSlot()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)

        val run = pool.submit<Boolean> {
            slot.run("first") { token ->
                entered.countDown()
                release.await(1, TimeUnit.SECONDS)
                runCatching {
                    token.throwIfCancelled()
                }.isFailure
            }
        }
        assertTrue(entered.await(1, TimeUnit.SECONDS))
        slot.cancelActive("first")
        release.countDown()

        assertTrue(run.get(1, TimeUnit.SECONDS))
        pool.shutdownNow()
    }
}
