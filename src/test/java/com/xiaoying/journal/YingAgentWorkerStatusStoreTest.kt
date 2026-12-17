package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingAgentWorkerStatusStoreTest {
    @Test
    fun tracksHeartbeatAndTurnsStaleWorkersOffline() {
        val root = Files.createTempDirectory("ying-worker-status").toFile()
        try {
            var now = 1_000_000L
            val store = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
                clock = { now },
            )
            val heartbeat = store.heartbeat(
                agent = "CodeAgent_bot",
                clientId = "client-code",
                clientName = "CodeAgent",
                state = "busy",
                version = "0.2.0",
                adapter = "openclaw",
                endpoint = "http://192.168.1.20:8789/mcp",
                pollSeconds = 5,
                taskId = "YX-AAAA1111",
            )

            assertEquals("CodeAgent_bot", heartbeat.getString("agent"))
            assertEquals("busy", heartbeat.getString("status"))
            assertTrue(heartbeat.getBoolean("online"))

            now += 46_000L
            val stale = store.list().getJSONObject(0)
            assertEquals("offline", stale.getString("status"))
            assertFalse(stale.getBoolean("online"))
            assertEquals(46, stale.getInt("ageSeconds"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun keepsOneLatestHeartbeatPerClientAndAgent() {
        val root = Files.createTempDirectory("ying-worker-refresh").toFile()
        try {
            var now = 2_000_000L
            val store = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
                clock = { now },
            )
            store.heartbeat(
                agent = "AutomationAgent_bot",
                clientId = "client-wsl",
                clientName = "AutomationAgent",
                state = "online",
                pollSeconds = 5,
            )
            now += 10_000L
            store.heartbeat(
                agent = "AutomationAgent_bot",
                clientId = "client-wsl",
                clientName = "AutomationAgent",
                state = "error",
                pollSeconds = 5,
                lastError = "connection reset",
            )

            val worker = store.list().getJSONObject(0)
            assertEquals(1, store.list().length())
            assertEquals("error", worker.getString("status"))
            assertEquals("connection reset", worker.getString("lastError"))
            assertEquals(now, worker.getLong("lastSeenAt"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun separatesHeartbeatConnectionFromTaskPolling() {
        val root = Files.createTempDirectory("ying-worker-poll").toFile()
        try {
            var now = 3_000_000L
            val store = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
                clock = { now },
            )
            store.heartbeat(
                agent = "AutomationAgent_bot",
                clientId = "client-wsl",
                clientName = "AutomationAgent",
                state = "online",
                pollSeconds = 5,
            )

            val initial = store.list().getJSONObject(0)
            assertTrue(initial.getBoolean("online"))
            assertFalse(initial.getBoolean("taskPolling"))

            store.markTaskPoll("AutomationAgent_bot", "client-wsl")
            val polling = store.list().getJSONObject(0)
            assertTrue(polling.getBoolean("taskPolling"))
            assertEquals(0L, polling.getLong("taskPollAgeSeconds"))

            now += 16_000L
            val stalled = store.list().getJSONObject(0)
            assertTrue(stalled.getBoolean("online"))
            assertFalse(stalled.getBoolean("taskPolling"))
            assertEquals(16L, stalled.getLong("taskPollAgeSeconds"))
        } finally {
            root.deleteRecursively()
        }
    }
}
