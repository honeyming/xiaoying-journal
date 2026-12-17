package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingUnifiedCenterTest {
    @Test
    fun mergesAppPostTelegramSessionsAndAgentTasks() {
        val sessions = JSONArray()
            .put(
                JSONObject()
                    .put("id", "app-session")
                    .put("title", "Plan the week")
                    .put("entryId", "")
                    .put("updatedAt", 100L),
            )
            .put(
                JSONObject()
                    .put("id", "post-session")
                    .put("title", "Lake note")
                    .put("entryId", "entry-1")
                    .put("updatedAt", 300L),
            )
            .put(
                JSONObject()
                    .put("id", "telegram--1001")
                    .put("title", "Telegram request")
                    .put("entryId", "")
                    .put("updatedAt", 200L),
            )
        val tasks = JSONArray()
            .put(
                JSONObject()
                    .put("taskId", "YX-AAAA1111")
                    .put("agent", "CodeAgent_bot")
                    .put("task", "Check the export")
                    .put("status", "claimed")
                    .put("attempt", 2)
                    .put("maxAttempts", 3)
                    .put("capability", "files")
                    .put("routingReason", "online · 100% success · 0 active")
                    .put("routingScore", 73.0)
                    .put(
                        "fallbackAgents",
                        JSONArray().put("AutomationAgent_bot"),
                    )
                    .put("updatedAt", 400L),
            )
            .put(
                JSONObject()
                    .put("taskId", "YX-BBBB2222")
                    .put("agent", "AutomationAgent_bot")
                    .put("task", "Run the report")
                    .put("status", "answered")
                    .put("result", "Report ready")
                    .put("updatedAt", 50L),
            )
            .put(
                JSONObject()
                    .put("taskId", "YX-CCCC3333")
                    .put("agent", "ServerAgent_bot")
                    .put("task", "Restart service")
                    .put("status", "timed_out")
                    .put("updatedAt", 25L),
            )

        val workers = JSONArray()
            .put(
                JSONObject()
                    .put("agent", "CodeAgent_bot")
                    .put("status", "online")
                    .put("online", true)
                    .put("taskPolling", true),
            )
            .put(
                JSONObject()
                    .put("agent", "AutomationAgent_bot")
                    .put("status", "offline")
                    .put("online", false),
            )
        val snapshot = YingUnifiedCenter.snapshot(
            sessions,
            tasks,
            workers,
            JSONObject().put(
                "CodeAgent_bot",
                JSONObject()
                    .put("samples", 2)
                    .put("successRate", 1.0),
            ),
            JSONArray().put(
                JSONObject()
                    .put("id", "YW-TEST")
                    .put("name", "Review"),
            ),
        )
        val items = snapshot.getJSONArray("items")
        val counts = snapshot.getJSONObject("counts")

        assertEquals(6, items.length())
        assertEquals("task", items.getJSONObject(0).getString("type"))
        assertEquals("YX-AAAA1111", items.getJSONObject(0).getString("taskId"))
        assertEquals(3, counts.getInt("chats") + counts.getInt("telegram"))
        assertEquals(2, counts.getInt("chats"))
        assertEquals(1, counts.getInt("telegram"))
        assertEquals(3, counts.getInt("tasks"))
        assertEquals(1, counts.getInt("pendingTasks"))
        assertEquals(2, counts.getInt("attentionTasks"))
        assertEquals(4, counts.getInt("workers"))
        assertEquals(2, counts.getInt("workerInstances"))
        assertEquals(1, counts.getInt("workersOnline"))
        assertEquals(1, counts.getInt("workersPolling"))
        assertEquals(1, counts.getInt("workflows"))
        assertEquals(4, snapshot.getJSONArray("agents").length())
        assertEquals(2, snapshot.getJSONArray("workers").length())
        assertEquals(1, snapshot.getJSONArray("workflows").length())
        assertEquals(
            2,
            snapshot.getJSONObject("agentMetrics")
                .getJSONObject("CodeAgent_bot")
                .getInt("samples"),
        )
        assertEquals(
            "post:entry-1",
            YingUnifiedCenter.sessionItem(
                sessions.getJSONObject(1),
            ).getString("sessionScope"),
        )
        assertEquals(
            "telegram",
            YingUnifiedCenter.sessionItem(
                sessions.getJSONObject(2),
            ).getString("sessionScope"),
        )
        assertTrue(
            YingUnifiedCenter.taskItem(
                tasks.getJSONObject(1),
            ).getString("resultPreview").contains("Report ready"),
        )
        val activeTask = YingUnifiedCenter.taskItem(tasks.getJSONObject(0))
        assertEquals("working", activeTask.getString("ledgerStatus"))
        assertEquals(2, activeTask.getInt("attempt"))
        assertEquals(3, activeTask.getInt("maxAttempts"))
        assertEquals("files", activeTask.getString("capability"))
        assertTrue(
            activeTask.getString("routingReason")
                .contains("100% success"),
        )
        assertEquals(
            "AutomationAgent_bot",
            activeTask.getJSONArray("fallbackAgents").getString(0),
        )
        assertEquals(
            "needs_review",
            YingUnifiedCenter.taskItem(
                tasks.getJSONObject(1),
            ).getString("ledgerStatus"),
        )
    }

    @Test
    fun raisesOverdueAndStalledClaimsIntoNeedsMe() {
        val now = System.currentTimeMillis()
        val tasks = JSONArray()
            .put(
                JSONObject()
                    .put("taskId", "YX-CLAIM001")
                    .put("agent", "CodeAgent_bot")
                    .put("task", "Overdue claim")
                    .put("status", "waiting")
                    .put("claimable", true)
                    .put("claimOverdue", true)
                    .put("claimState", "claim_overdue")
                    .put("waitingSeconds", 45L)
                    .put("needsMe", true)
                    .put("createdAt", now - 45_000L)
                    .put("updatedAt", now - 45_000L),
            )
            .put(
                JSONObject()
                    .put("taskId", "YX-CLAIM002")
                    .put("agent", "AutomationAgent_bot")
                    .put("task", "Polling stalled")
                    .put("status", "waiting")
                    .put("claimable", true)
                    .put("waitingSeconds", 45L)
                    .put("createdAt", now - 45_000L)
                    .put("updatedAt", now - 45_000L),
            )
        val workers = JSONArray()
            .put(
                JSONObject()
                    .put("agent", "CodeAgent_bot")
                    .put("online", true)
                    .put("taskPolling", true)
                    .put("lastSeenAt", now),
            )
            .put(
                JSONObject()
                    .put("agent", "AutomationAgent_bot")
                    .put("online", true)
                    .put("taskPolling", false)
                    .put("lastSeenAt", now),
            )

        val snapshot = YingUnifiedCenter.snapshot(
            JSONArray(),
            tasks,
            workers,
        )
        val items = snapshot.getJSONArray("items")
        val counts = snapshot.getJSONObject("counts")
        val overdue = (0 until items.length())
            .map(items::getJSONObject)
            .first { it.getString("taskId") == "YX-CLAIM001" }
        val stalled = (0 until items.length())
            .map(items::getJSONObject)
            .first { it.getString("taskId") == "YX-CLAIM002" }

        assertEquals("claim_overdue", overdue.getString("claimState"))
        assertEquals("polling_stalled", stalled.getString("claimState"))
        assertTrue(overdue.getBoolean("needsMe"))
        assertTrue(stalled.getBoolean("needsMe"))
        assertEquals(2, counts.getInt("attentionTasks"))
        assertEquals(1, counts.getInt("unclaimedTasks"))
    }

    @Test
    fun exposesClaimedTaskProgressStalls() {
        val now = System.currentTimeMillis()
        val task = JSONObject()
            .put("taskId", "YX-PROGRESS1")
            .put("agent", "CodeAgent_bot")
            .put("task", "Long task")
            .put("status", "claimed")
            .put("claimState", "progress_stalled")
            .put("progressOverdue", true)
            .put("progressAgeSeconds", 75L)
            .put("needsMe", true)
            .put("createdAt", now - 5L * 60L * 1_000L)
            .put("updatedAt", now)

        val snapshot = YingUnifiedCenter.snapshot(
            JSONArray(),
            JSONArray().put(task),
        )
        val item = snapshot.getJSONArray("items").getJSONObject(0)
        val counts = snapshot.getJSONObject("counts")

        assertEquals("progress_stalled", item.getString("claimState"))
        assertTrue(item.getBoolean("progressOverdue"))
        assertEquals(75L, item.getLong("progressAgeSeconds"))
        assertEquals(1, counts.getInt("progressStalledTasks"))
    }
}
