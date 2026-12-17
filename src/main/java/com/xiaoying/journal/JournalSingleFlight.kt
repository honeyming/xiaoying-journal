package com.xiaoying.journal

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch

internal class JournalSingleFlight<K : Any, V : Any> {
    private class Flight<V> {
        val done = CountDownLatch(1)

        @Volatile
        var value: V? = null

        @Volatile
        var error: Throwable? = null
    }

    private val flights = ConcurrentHashMap<K, Flight<V>>()

    fun run(key: K, block: () -> V): V {
        val flight = Flight<V>()
        val existing = flights.putIfAbsent(key, flight)
        if (existing != null) {
            try {
                existing.done.await()
            } catch (error: InterruptedException) {
                Thread.currentThread().interrupt()
                throw IOException("Interrupted while waiting for flight", error)
            }
            existing.error?.let { throw it }
            @Suppress("UNCHECKED_CAST")
            return existing.value as V
        }
        return try {
            val result = block()
            flight.value = result
            result
        } catch (error: Throwable) {
            flight.error = error
            throw error
        } finally {
            flights.remove(key, flight)
            flight.done.countDown()
        }
    }
}
