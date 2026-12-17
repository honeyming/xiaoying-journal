package com.xiaoying.journal

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject

data class JournalTimelineLatencyMetrics(
    val localQueueMs: Long,
    val localRunMs: Long,
    val remoteMs: Long,
    val mediaMs: Long,
    val postVisibleMs: Long,
    val localLoads: Long,
    val remoteRefreshes: Long,
    val mediaBatches: Long,
    val updatedAtMillis: Long,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("local_queue_ms", localQueueMs)
        .put("local_run_ms", localRunMs)
        .put("remote_ms", remoteMs)
        .put("media_ms", mediaMs)
        .put("post_visible_ms", postVisibleMs)
        .put("local_loads", localLoads)
        .put("remote_refreshes", remoteRefreshes)
        .put("media_batches", mediaBatches)
        .put("updated_at_ms", updatedAtMillis)
}

class JournalTimelineScheduler(
    private val localExecutor: ExecutorService,
    private val remoteExecutor: ExecutorService,
    private val mediaExecutor: ExecutorService,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onMetrics: (JournalTimelineLatencyMetrics) -> Unit = {},
) {
    private val remoteInFlight = AtomicBoolean(false)
    private val mediaInFlight = AtomicBoolean(false)
    private val localQueueMs = AtomicLong(0L)
    private val localRunMs = AtomicLong(0L)
    private val remoteMs = AtomicLong(0L)
    private val mediaMs = AtomicLong(0L)
    private val postVisibleMs = AtomicLong(-1L)
    private val localLoads = AtomicLong(0L)
    private val remoteRefreshes = AtomicLong(0L)
    private val mediaBatches = AtomicLong(0L)
    private val updatedAtMillis = AtomicLong(0L)
    private val postStarts = ConcurrentHashMap<String, Long>()

    fun scheduleLocal(work: () -> Unit): Boolean {
        if (localExecutor.isShutdown) return false
        val queuedAt = clock()
        return try {
            localExecutor.execute {
                val startedAt = clock()
                localQueueMs.set(
                    (startedAt - queuedAt).coerceAtLeast(0L),
                )
                try {
                    work()
                } finally {
                    val finishedAt = clock()
                    localRunMs.set(
                        (finishedAt - startedAt).coerceAtLeast(0L),
                    )
                    localLoads.incrementAndGet()
                    updatedAtMillis.set(finishedAt)
                    publishMetrics()
                }
            }
            true
        } catch (_error: RejectedExecutionException) {
            false
        }
    }

    fun scheduleRemote(work: () -> Unit): Boolean = scheduleGuarded(
        executor = remoteExecutor,
        inFlight = remoteInFlight,
        onDuration = { duration ->
            remoteMs.set(duration)
            remoteRefreshes.incrementAndGet()
            updatedAtMillis.set(clock())
            publishMetrics()
        },
        work = work,
    )

    fun scheduleMedia(work: () -> Unit): Boolean = scheduleGuarded(
        executor = mediaExecutor,
        inFlight = mediaInFlight,
        onDuration = { duration ->
            mediaMs.set(duration)
            mediaBatches.incrementAndGet()
            updatedAtMillis.set(clock())
            publishMetrics()
        },
        work = work,
    )

    fun markPostSubmitted(
        clientEntryId: String,
        atMillis: Long = clock(),
    ) {
        val id = clientEntryId.trim()
        if (id.isNotBlank()) {
            postStarts[id] = atMillis
        }
    }

    fun markPostVisible(clientEntryId: String) {
        val id = clientEntryId.trim()
        if (id.isBlank()) return
        val startedAt = postStarts.remove(id) ?: return
        val finishedAt = clock()
        postVisibleMs.set(
            (finishedAt - startedAt).coerceAtLeast(0L),
        )
        updatedAtMillis.set(finishedAt)
        publishMetrics()
    }

    fun metrics(): JournalTimelineLatencyMetrics =
        JournalTimelineLatencyMetrics(
            localQueueMs = localQueueMs.get(),
            localRunMs = localRunMs.get(),
            remoteMs = remoteMs.get(),
            mediaMs = mediaMs.get(),
            postVisibleMs = postVisibleMs.get(),
            localLoads = localLoads.get(),
            remoteRefreshes = remoteRefreshes.get(),
            mediaBatches = mediaBatches.get(),
            updatedAtMillis = updatedAtMillis.get(),
        )

    private fun scheduleGuarded(
        executor: ExecutorService,
        inFlight: AtomicBoolean,
        onDuration: (Long) -> Unit,
        work: () -> Unit,
    ): Boolean {
        if (
            executor.isShutdown ||
            !inFlight.compareAndSet(false, true)
        ) {
            return false
        }
        return try {
            executor.execute {
                val startedAt = clock()
                try {
                    work()
                } finally {
                    val finishedAt = clock()
                    onDuration(
                        (finishedAt - startedAt).coerceAtLeast(0L),
                    )
                    inFlight.set(false)
                }
            }
            true
        } catch (_error: RejectedExecutionException) {
            inFlight.set(false)
            false
        }
    }

    private fun publishMetrics() {
        runCatching {
            onMetrics(metrics())
        }
    }
}
