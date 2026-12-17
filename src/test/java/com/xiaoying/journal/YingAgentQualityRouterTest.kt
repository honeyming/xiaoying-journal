package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingAgentQualityRouterTest {
    @Test
    fun prefersTheAgentWithBetterRecentOutcomes() {
        val tasks = JSONArray()
        repeat(3) {
            tasks.put(task("LocalAgent_bot", "answered"))
            tasks.put(task("AutomationAgent_bot", "failed"))
        }
        val workers = JSONArray()
            .put(worker("LocalAgent_bot", "online"))
            .put(worker("AutomationAgent_bot", "online"))

        val routes = YingAgentQualityRouter.rank(
            "automation",
            tasks,
            workers,
        )

        assertEquals("LocalAgent_bot", routes[0].profile.username)
        assertTrue(routes[0].score > routes[1].score)
        assertTrue(routes[0].reason.contains("100% success"))
    }

    @Test
    fun penalizesAnAgentThatIsAlreadyCarryingWork() {
        val tasks = JSONArray()
        repeat(3) {
            tasks.put(task("LocalAgent_bot", "answered"))
        }
        tasks.put(task("LocalAgent_bot", "waiting"))
            .put(task("LocalAgent_bot", "claimed"))
            .put(task("LocalAgent_bot", "waiting"))
        repeat(2) {
            tasks.put(task("AutomationAgent_bot", "answered"))
        }
        tasks.put(task("AutomationAgent_bot", "failed"))
        val workers = JSONArray()
            .put(worker("LocalAgent_bot", "online"))
            .put(worker("AutomationAgent_bot", "online"))

        val routes = YingAgentQualityRouter.rank(
            "files",
            tasks,
            workers,
        )

        assertEquals("AutomationAgent_bot", routes[0].profile.username)
        assertEquals(
            3,
            YingAgentQualityRouter.metrics(tasks)
                .getJSONObject("LocalAgent_bot")
                .getInt("active"),
        )
    }

    private fun task(
        agent: String,
        status: String,
    ): JSONObject {
        val now = System.currentTimeMillis()
        return JSONObject()
            .put("agent", agent)
            .put("status", status)
            .put("createdAt", now - 12_000L)
            .put("updatedAt", now)
    }

    private fun worker(agent: String, status: String): JSONObject =
        JSONObject()
            .put("agent", agent)
            .put("status", status)
            .put("online", status != "offline")
            .put("lastSeenAt", System.currentTimeMillis())
}
