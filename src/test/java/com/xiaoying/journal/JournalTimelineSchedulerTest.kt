package com.xiaoying.journal

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalTimelineSchedulerTest {
    @Test
    fun blockedRemoteAndMediaWorkCannotDelayLocalTimeline() {
        val local = Executors.newSingleThreadExecutor()
        val remote = Executors.newSingleThreadExecutor()
        val media = Executors.newSingleThreadExecutor()
        val remoteStarted = CountDownLatch(1)
        val mediaStarted = CountDownLatch(1)
        val release = CountDownLatch(1)
        val remoteFinished = CountDownLatch(1)
        val mediaFinished = CountDownLatch(1)
        val localFinished = CountDownLatch(1)
        val scheduler = JournalTimelineScheduler(
            localExecutor = local,
            remoteExecutor = remote,
            mediaExecutor = media,
        )
        try {
            assertTrue(
                scheduler.scheduleRemote {
                    remoteStarted.countDown()
                    release.await(3, TimeUnit.SECONDS)
                    remoteFinished.countDown()
                },
            )
            assertTrue(
                scheduler.scheduleMedia {
                    mediaStarted.countDown()
                    release.await(3, TimeUnit.SECONDS)
                    mediaFinished.countDown()
                },
            )
            assertTrue(remoteStarted.await(1, TimeUnit.SECONDS))
            assertTrue(mediaStarted.await(1, TimeUnit.SECONDS))

            assertFalse(scheduler.scheduleRemote {})
            assertFalse(scheduler.scheduleMedia {})
            val startedAt = System.nanoTime()
            assertTrue(
                scheduler.scheduleLocal {
                    localFinished.countDown()
                },
            )
            assertTrue(localFinished.await(500, TimeUnit.MILLISECONDS))
            val elapsedMs =
                (System.nanoTime() - startedAt) / 1_000_000L
            assertTrue("Local task waited $elapsedMs ms", elapsedMs < 500)

            release.countDown()
            assertTrue(remoteFinished.await(1, TimeUnit.SECONDS))
            assertTrue(mediaFinished.await(1, TimeUnit.SECONDS))
            waitUntil {
                scheduler.metrics().remoteRefreshes == 1L &&
                    scheduler.metrics().mediaBatches == 1L
            }
            val nextRemote = CountDownLatch(1)
            assertTrue(
                scheduler.scheduleRemote {
                    nextRemote.countDown()
                },
            )
            assertTrue(nextRemote.await(1, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            local.shutdownNow()
            remote.shutdownNow()
            media.shutdownNow()
        }
    }

    @Test
    fun recordsPostSubmissionToLocalVisibilityLatency() {
        val now = AtomicLong(1_000L)
        val local = Executors.newSingleThreadExecutor()
        val remote = Executors.newSingleThreadExecutor()
        val media = Executors.newSingleThreadExecutor()
        val scheduler = JournalTimelineScheduler(
            localExecutor = local,
            remoteExecutor = remote,
            mediaExecutor = media,
            clock = { now.get() },
        )
        try {
            scheduler.markPostSubmitted("entry-1")
            now.set(1_375L)
            scheduler.markPostVisible("entry-1")

            val metrics = scheduler.metrics()
            assertEquals(375L, metrics.postVisibleMs)
            assertEquals(
                375L,
                metrics.toJson().getLong("post_visible_ms"),
            )
            assertEquals(
                "entry-1" in metrics.toJson().toString(),
                false,
            )
        } finally {
            local.shutdownNow()
            remote.shutdownNow()
            media.shutdownNow()
        }
    }

    @Test
    fun returnsMetricsWithoutBlockingOnExecutors() {
        val local = Executors.newSingleThreadExecutor()
        val remote = Executors.newSingleThreadExecutor()
        val media = Executors.newSingleThreadExecutor()
        val scheduler = JournalTimelineScheduler(local, remote, media)
        val done = CountDownLatch(1)
        try {
            assertTrue(
                scheduler.scheduleLocal {
                    done.countDown()
                },
            )
            assertTrue(done.await(1, TimeUnit.SECONDS))
            waitUntil { scheduler.metrics().localLoads == 1L }
            val json = scheduler.metrics().toJson()
            assertTrue(json.has("local_queue_ms"))
            assertTrue(json.has("local_run_ms"))
            assertEquals(1L, json.getLong("local_loads"))
        } finally {
            local.shutdownNow()
            remote.shutdownNow()
            media.shutdownNow()
        }
    }

    @Test
    fun publishesMetricUpdatesForLocalPersistence() {
        val local = Executors.newSingleThreadExecutor()
        val remote = Executors.newSingleThreadExecutor()
        val media = Executors.newSingleThreadExecutor()
        val now = AtomicLong(10_000L)
        val updates =
            CopyOnWriteArrayList<JournalTimelineLatencyMetrics>()
        val scheduler = JournalTimelineScheduler(
            localExecutor = local,
            remoteExecutor = remote,
            mediaExecutor = media,
            clock = { now.get() },
            onMetrics = { updates += it },
        )
        try {
            scheduler.markPostSubmitted("persisted-post")
            now.set(10_240L)
            scheduler.markPostVisible("persisted-post")
            assertTrue(updates.isNotEmpty())
            assertEquals(240L, updates.last().postVisibleMs)
            assertEquals(
                240L,
                updates.last().toJson().getLong("post_visible_ms"),
            )
        } finally {
            local.shutdownNow()
            remote.shutdownNow()
            media.shutdownNow()
        }
    }

    private fun waitUntil(
        timeoutMs: Long = 1_500L,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("Condition did not become true", condition())
    }
}
