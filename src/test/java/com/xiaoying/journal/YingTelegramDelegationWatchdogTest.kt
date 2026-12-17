package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTelegramDelegationWatchdogTest {
    @Test
    fun marksWaitingTaskAsOverdueAfterThirtySeconds() {
        withStore { store, file, now ->
            file.writeTasks(
                JSONArray().put(
                    waitingTask(
                        taskId = "YX-OVERDUE1",
                        createdAt = now - 31_000L,
                    ),
                ),
            )

            val task = store.list().getJSONObject(0)

            assertTrue(task.getBoolean("claimOverdue"))
            assertTrue(task.getBoolean("needsMe"))
            assertEquals("claim_overdue", task.getString("claimState"))
            assertTrue(task.getLong("waitingSeconds") >= 30L)
            val notices = store.pendingWatchdogNotices()
            assertEquals(1, notices.length())
            assertEquals(
                "claim_overdue",
                notices.getJSONObject(0).getString("watchdogState"),
            )
            assertTrue(
                store.markWatchdogNotified(
                    "YX-OVERDUE1",
                    "claim_overdue",
                ),
            )
            assertEquals(0, store.pendingWatchdogNotices().length())
        }
    }

    @Test
    fun reassignsUnclaimedTaskAfterThreeMinutes() {
        withStore { store, file, now ->
            val createdAt = now - 4L * 60L * 1_000L
            file.writeTasks(
                JSONArray().put(
                    waitingTask(
                        taskId = "YX-FALLBACK",
                        createdAt = createdAt,
                    )
                        .put("maxAttempts", 2)
                        .put(
                            "fallbackAgents",
                            JSONArray().put("AutomationAgent_bot"),
                        ),
                ),
            )

            val task = store.list().getJSONObject(0)

            assertEquals("waiting", task.getString("status"))
            assertEquals("AutomationAgent_bot", task.getString("agent"))
            assertEquals(2, task.getInt("attempt"))
            assertEquals("timed_out", task.getString("lastFailureStatus"))
            assertEquals(
                "unclaimed_timeout",
                task.getString("lastFailureReason"),
            )
            assertEquals(
                "fallback",
                task.getJSONArray("attemptHistory")
                    .getJSONObject(0)
                    .getString("action"),
            )
            assertFalse(task.getBoolean("claimOverdue"))
        }
    }

    @Test
    fun dependencyWaitingTaskDoesNotExpireBeforeItsDependency() {
        withStore { store, file, now ->
            val createdAt = now - 4L * 60L * 1_000L
            file.writeTasks(
                JSONArray()
                    .put(
                        waitingTask(
                            taskId = "YX-DEPEND1",
                            createdAt = createdAt,
                        )
                            .put("batchId", "YXG-DEPEND")
                            .put("taskKey", "first")
                            .put("status", "claimed")
                            .put("claimedAt", createdAt),
                    )
                    .put(
                        waitingTask(
                            taskId = "YX-DEPEND2",
                            createdAt = createdAt,
                        )
                            .put("batchId", "YXG-DEPEND")
                            .put("taskKey", "second")
                            .put(
                                "dependencies",
                                JSONArray().put("first"),
                            ),
                    ),
            )

            val dependent = store.list().getJSONObject(1)

            assertEquals("waiting", dependent.getString("status"))
            assertFalse(dependent.getBoolean("claimable"))
            assertFalse(dependent.getBoolean("claimOverdue"))
            assertEquals(
                "dependency_waiting",
                dependent.getString("claimState"),
            )
        }
    }

    @Test
    fun manualRetryRestartsTheClaimWindow() {
        withStore { store, file, now ->
            file.writeTasks(
                JSONArray().put(
                    waitingTask(
                        taskId = "YX-RETRY001",
                        createdAt = now - 45_000L,
                    ),
                ),
            )

            assertTrue(
                store.list().getJSONObject(0)
                    .getBoolean("claimOverdue"),
            )
            store.retry("YX-RETRY001")
            val retried = store.list().getJSONObject(0)

            assertEquals("waiting", retried.getString("status"))
            assertEquals(2, retried.getInt("attempt"))
            assertFalse(retried.getBoolean("claimOverdue"))
            assertEquals(0L, retried.getLong("waitingSeconds"))
        }
    }

    @Test
    fun busyHeartbeatExtendsClaimedTaskProgressLease() {
        val root = Files.createTempDirectory(
            "ying-delegation-progress",
        ).toFile()
        try {
            var now = 5_000_000L
            val file = File(root, "tasks.json")
            file.writeTasks(
                JSONArray().put(
                    waitingTask(
                        taskId = "YX-PROGRESS",
                        createdAt = now - 3L * 60L * 1_000L,
                    )
                        .put("status", "claimed")
                        .put("claimedBy", "client-code")
                        .put("claimedByName", "CodeAgent Inbox")
                        .put("claimedAt", now - 2L * 60L * 1_000L)
                        .put("lastProgressAt", now - 61_000L)
                        .put("progressCount", 0L),
                ),
            )
            val store = YingTelegramDelegationStore(
                file,
                clock = { now },
            )

            val stalled = store.list().getJSONObject(0)
            assertTrue(stalled.getBoolean("progressOverdue"))
            assertTrue(stalled.getBoolean("needsMe"))
            assertEquals(
                "progress_stalled",
                stalled.getString("claimState"),
            )
            assertEquals(
                "progress_stalled",
                store.pendingWatchdogNotices()
                    .getJSONObject(0)
                    .getString("watchdogState"),
            )

            assertTrue(store.recordProgress("YX-PROGRESS", "client-code"))
            val resumed = store.list().getJSONObject(0)
            assertFalse(resumed.getBoolean("progressOverdue"))
            assertEquals(1L, resumed.getLong("progressCount"))
            assertEquals(0L, resumed.getLong("progressAgeSeconds"))
            assertEquals(0, store.pendingWatchdogNotices().length())

            now += 5L * 60L * 1_000L + 1L
            val timedOut = store.list().getJSONObject(0)
            assertEquals("timed_out", timedOut.getString("status"))
            assertEquals(
                "execution_timeout",
                timedOut.getString("lastFailureReason"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun waitingTask(
        taskId: String,
        createdAt: Long,
    ): JSONObject = JSONObject()
        .put("taskId", taskId)
        .put("agent", "CodeAgent_bot")
        .put("chatId", "-100123")
        .put("permission", "computer")
        .put("task", "Test task")
        .put("status", "waiting")
        .put("attempt", 1)
        .put("maxAttempts", 1)
        .put("fallbackAgents", JSONArray())
        .put("attemptHistory", JSONArray())
        .put("deliveryState", "queued")
        .put("createdAt", createdAt)
        .put("queuedAt", createdAt)
        .put("updatedAt", createdAt)

    private fun withStore(
        block: (YingTelegramDelegationStore, File, Long) -> Unit,
    ) {
        val root = Files.createTempDirectory(
            "ying-delegation-watchdog",
        ).toFile()
        try {
            val file = File(root, "tasks.json")
            val now = System.currentTimeMillis()
            block(
                YingTelegramDelegationStore(file, clock = { now }),
                file,
                now,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun File.writeTasks(
        tasks: JSONArray,
    ) {
        parentFile?.mkdirs()
        writeText(
            JSONObject()
                .put("tasks", tasks)
                .put("updatedAt", System.currentTimeMillis())
                .toString(),
        )
    }
}
