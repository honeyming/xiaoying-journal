package com.xiaoying.journal

import org.json.JSONObject

class JournalRestoreCancelled : IllegalStateException(
    "Backup restore was cancelled.",
)

class JournalRestoreJob {
    private val lock = Any()
    private var active = false
    private var cancelled = false
    private var stage = "idle"
    private var progress = 0
    private var cancellable = false
    private var startedAt = 0L

    fun start(): Boolean = synchronized(lock) {
        if (active) return@synchronized false
        active = true
        cancelled = false
        stage = "starting"
        progress = 0
        cancellable = true
        startedAt = System.currentTimeMillis()
        true
    }

    fun checkpoint(
        nextStage: String,
        nextProgress: Int,
        cancellable: Boolean = true,
    ) {
        synchronized(lock) {
            if (cancelled) throw JournalRestoreCancelled()
            stage = nextStage
            progress = nextProgress.coerceIn(0, 100)
            this.cancellable = cancellable
        }
    }

    fun cancel(): Boolean = synchronized(lock) {
        if (!active || !cancellable) return@synchronized false
        cancelled = true
        true
    }

    fun finish() {
        synchronized(lock) {
            active = false
            cancellable = false
        }
    }

    fun snapshot(): JSONObject = synchronized(lock) {
        JSONObject()
            .put("active", active)
            .put("cancelled", cancelled)
            .put("stage", stage)
            .put("progress", progress)
            .put("cancellable", cancellable)
            .put("startedAt", startedAt)
    }
}
