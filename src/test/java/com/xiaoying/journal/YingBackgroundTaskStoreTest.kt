package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingBackgroundTaskStoreTest {
    @Test
    fun persistsTheInternalExpertSelectedForTheTask() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-task-expert").toFile(),
        )
        store.enqueue(
            "edit-post",
            """
                {
                  "prompt":"Rewrite and format this post as an article"
                }
            """.trimIndent(),
        )

        assertEquals(
            "editorial",
            store.get("edit-post")?.getString("expert"),
        )
    }

    @Test
    fun reusesOneCanonicalTaskForAnIdempotencyKey() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-task-idempotency").toFile(),
        )
        val request = """
            {"prompt":"prepare the weekly review","idempotencyKey":"weekly-1"}
        """.trimIndent()

        store.enqueue("run-1", request)
        store.enqueue("run-2", request)

        assertEquals(1, store.list().length())
        assertEquals(
            "run-1",
            store.list().getJSONObject(0).getString("requestId"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.enqueue(
                "run-3",
                """
                    {"prompt":"different work","idempotencyKey":"weekly-1"}
                """.trimIndent(),
            )
        }
    }

    @Test
    fun releasesDependentTaskOnlyAfterItsDependencyCompletes() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-task-dependencies").toFile(),
        )
        store.enqueue(
            "collect",
            """{"prompt":"collect the source"}""",
        )
        store.enqueue(
            "summarize",
            """
                {
                  "prompt":"summarize the source",
                  "dependsOn":["collect"]
                }
            """.trimIndent(),
        )

        assertEquals(
            "blocked",
            store.get("summarize")?.getString("status"),
        )
        assertEquals(
            listOf("collect"),
            store.recoverable().map {
                it.getString("requestId")
            },
        )

        store.markRunning("collect")
        store.complete("collect", """{"kind":"final"}""")

        assertEquals(
            "queued",
            store.get("summarize")?.getString("status"),
        )
        assertEquals(1, store.recoverable().size)
    }

    @Test
    fun rejectsDependencyCyclesAcrossQueuedTasks() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-task-cycle").toFile(),
        )
        store.enqueue(
            "first",
            """{"prompt":"first","dependsOn":["second"]}""",
        )

        assertThrows(IllegalArgumentException::class.java) {
            store.enqueue(
                "second",
                """{"prompt":"second","dependsOn":["first"]}""",
            )
        }
    }

    @Test
    fun persistsLifecycleAndRecoverableTasks() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-tasks").toFile(),
        )
        store.enqueue("run-1", """{"prompt":"long task"}""")
        store.markRunning("run-1")
        store.updateProgress("run-1", "Reading workspace")

        assertEquals("running", store.get("run-1")?.getString("status"))
        assertEquals(1, store.recoverable().size)

        store.complete(
            "run-1",
            """{"kind":"final"}""",
            provider = "deepseek",
            rounds = 2,
        )
        assertEquals("completed", store.get("run-1")?.getString("status"))
        assertEquals("deepseek", store.get("run-1")?.getString("provider"))
        assertEquals(2, store.get("run-1")?.getInt("rounds"))
        assertTrue(store.recoverable().isEmpty())
    }

    @Test
    fun keepsFailedAndCancelledTasksOutOfRecovery() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-tasks-terminal").toFile(),
        )
        store.enqueue("run-1", "{}")
        store.fail("run-1", "network")
        store.enqueue("run-2", "{}")
        store.cancel("run-2")

        assertEquals("failed", store.get("run-1")?.getString("status"))
        assertEquals("cancelled", store.get("run-2")?.getString("status"))
        assertTrue(store.recoverable().isEmpty())
    }

    @Test
    fun requeuesInterruptedWorkWithoutLosingItsAttemptCount() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-tasks-recovery").toFile(),
        )
        store.enqueue("run-1", """{"prompt":"test"}""")
        store.markRunning("run-1")

        assertTrue(store.requeueInterrupted("run-1"))
        store.enqueue("run-1", """{"prompt":"test"}""")

        val task = store.get("run-1")!!
        assertEquals("queued", task.getString("status"))
        assertEquals(2, task.getInt("attempt"))
        assertTrue(task.getBoolean("resumed"))
        assertTrue(task.getString("progress").contains("restart"))
    }

    @Test
    fun keepsLatestCheckpointAcrossRequeue() {
        val store = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-task-checkpoint").toFile(),
        )
        store.enqueue("run-1", """{"prompt":"long task"}""")
        store.markRunning("run-1")
        store.checkpoint(
            "run-1",
            """
                {
                  "round":3,
                  "provider":"minimax",
                  "messages":[{"role":"user"}]
                }
            """.trimIndent(),
            round = 3,
        )

        assertTrue(store.requeueInterrupted("run-1"))
        store.enqueue("run-1", """{"prompt":"long task"}""")

        val task = store.get("run-1")!!
        assertEquals(3, task.getInt("checkpointRound"))
        assertEquals(
            3,
            task.getJSONObject("checkpoint").getInt("round"),
        )
        assertEquals("minimax", task.getString("provider"))
        assertEquals(3, task.getInt("rounds"))
        assertEquals("queued", task.getString("status"))
    }
}
