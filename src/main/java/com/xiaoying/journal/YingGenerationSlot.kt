package com.xiaoying.journal

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock

class YingGenerationCancelled : RuntimeException("Ying generation cancelled")

class YingGenerationToken internal constructor() {
    private val cancelled = AtomicBoolean(false)

    fun cancel() {
        cancelled.set(true)
    }

    fun throwIfCancelled() {
        if (cancelled.get()) throw YingGenerationCancelled()
    }
}

class YingGenerationSlot {
    private val lock = ReentrantLock(true)
    private val changed = lock.newCondition()
    private var busy = false
    private var active: YingGenerationToken? = null
    private var activeOwnerId = ""

    fun <T> run(
        ownerId: String,
        block: (YingGenerationToken) -> T,
    ): T {
        require(ownerId.isNotBlank()) { "Generation owner is required" }
        val token: YingGenerationToken
        lock.lockInterruptibly()
        try {
            while (busy) changed.await()
            token = YingGenerationToken()
            busy = true
            active = token
            activeOwnerId = ownerId
        } finally {
            lock.unlock()
        }
        try {
            return block(token)
        } finally {
            lock.lock()
            try {
                activeOwnerId = ""
                active = null
                busy = false
                changed.signalAll()
            } finally {
                lock.unlock()
            }
        }
    }

    fun cancelActive(ownerId: String) {
        lock.lock()
        try {
            if (activeOwnerId == ownerId) active?.cancel()
        } finally {
            lock.unlock()
        }
    }
}
