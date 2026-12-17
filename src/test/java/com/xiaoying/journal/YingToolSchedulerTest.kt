package com.xiaoying.journal

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingToolSchedulerTest {
    @Test
    fun runsConsecutiveReadsConcurrentlyAndKeepsResultOrder() {
        val executor = Executors.newFixedThreadPool(4)
        try {
            val scheduler = YingToolScheduler(executor, maxReadConcurrency = 3)
            val barrier = CountDownLatch(3)
            val calls = (1..3).map {
                YingValidatedToolCall(
                    YingToolCall(
                        "read-$it",
                        "search_notes",
                        JSONObject(),
                    ),
                    YingToolEffect.READ,
                )
            }

            val results = scheduler.executeOrdered(
                calls,
                execute = { call ->
                    barrier.countDown()
                    assertTrue(barrier.await(2, TimeUnit.SECONDS))
                    JSONObject().put("value", call.call.id)
                },
            )

            assertEquals(
                listOf("read-1", "read-2", "read-3"),
                results.map { it.getString("value") },
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun keepsMutatingCallsSerialAndInOrder() {
        val executor = Executors.newFixedThreadPool(4)
        try {
            val scheduler = YingToolScheduler(executor, maxReadConcurrency = 4)
            val active = AtomicInteger()
            val maximum = AtomicInteger()
            val order = Collections.synchronizedList(mutableListOf<String>())
            val calls = (1..3).map {
                YingValidatedToolCall(
                    YingToolCall(
                        "write-$it",
                        "stage_editor_plan",
                        JSONObject(),
                    ),
                    YingToolEffect.NOTE_MUTATION,
                )
            }

            scheduler.executeOrdered(
                calls,
                execute = { call ->
                    val now = active.incrementAndGet()
                    maximum.updateAndGet { current -> maxOf(current, now) }
                    Thread.sleep(30)
                    order += call.call.id
                    active.decrementAndGet()
                    JSONObject().put("value", call.call.id)
                },
            )

            assertEquals(1, maximum.get())
            assertEquals(
                listOf("write-1", "write-2", "write-3"),
                order.toList(),
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun stopsBeforeLaterToolsWhenCancelled() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val scheduler = YingToolScheduler(executor)
            val calls = listOf(
                YingValidatedToolCall(
                    YingToolCall("read-1", "search_notes", JSONObject()),
                    YingToolEffect.READ,
                ),
                YingValidatedToolCall(
                    YingToolCall("write-1", "stage_editor_plan", JSONObject()),
                    YingToolEffect.NOTE_MUTATION,
                ),
            )
            val executed = mutableListOf<String>()

            var cancelled = false
            try {
                scheduler.executeOrdered(
                    calls,
                    execute = {
                        executed += it.call.id
                        cancelled = true
                        JSONObject()
                    },
                    isCancelled = { cancelled },
                )
            } catch (_error: YingToolSchedulingCancelled) {
                // Expected.
            }

            assertEquals(listOf("read-1"), executed)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun executesARepeatedCallIdOnlyOnce() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val scheduler = YingToolScheduler(executor)
            val calls = listOf(
                YingValidatedToolCall(
                    YingToolCall(
                        "write-1",
                        "stage_editor_plan",
                        JSONObject().put("plan", JSONObject()),
                    ),
                    YingToolEffect.NOTE_MUTATION,
                ),
                YingValidatedToolCall(
                    YingToolCall(
                        "write-1",
                        "stage_editor_plan",
                        JSONObject().put("plan", JSONObject()),
                    ),
                    YingToolEffect.NOTE_MUTATION,
                ),
            )
            var executions = 0

            val results = scheduler.executeOrdered(
                calls,
                execute = {
                    executions += 1
                    JSONObject().put("applied", true)
                },
            )

            assertEquals(1, executions)
            assertEquals(2, results.size)
            assertTrue(results.all { it.getBoolean("applied") })
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun rejectsOneCallIdReusedForDifferentArguments() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val scheduler = YingToolScheduler(executor)
            val calls = listOf(
                YingValidatedToolCall(
                    YingToolCall(
                        "write-1",
                        "stage_editor_plan",
                        JSONObject().put("plan", JSONObject().put("scope", "a")),
                    ),
                    YingToolEffect.NOTE_MUTATION,
                ),
                YingValidatedToolCall(
                    YingToolCall(
                        "write-1",
                        "stage_editor_plan",
                        JSONObject().put("plan", JSONObject().put("scope", "b")),
                    ),
                    YingToolEffect.NOTE_MUTATION,
                ),
            )

            assertThrows(IllegalArgumentException::class.java) {
                scheduler.executeOrdered(
                    calls,
                    execute = { JSONObject() },
                )
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
