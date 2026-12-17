package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingWorkflowStoreTest {
    @Test
    fun savesUpdatesAndDeletesReusableWorkflows() {
        val root = Files.createTempDirectory("ying-workflows").toFile()
        try {
            var now = 10_000L
            val store = YingWorkflowStore(
                File(root, "workflows.json"),
                clock = { now },
            )
            val saved = store.save(
                JSONObject()
                    .put("name", "Morning brief")
                    .put("goal", "Prepare a morning brief")
                    .put(
                        "steps",
                        JSONArray()
                            .put(
                                step(
                                    "find",
                                    "Find the relevant notes.",
                                    capability = "research",
                                ),
                            )
                            .put(
                                step(
                                    "write",
                                    "Write the brief.",
                                    capability = "writing",
                                ).put(
                                    "dependsOn",
                                    JSONArray().put("find"),
                                ),
                            ),
                    ),
            )

            assertFalse(saved.getBoolean("builtIn"))
            assertEquals(2, saved.getInt("stepCount"))
            assertTrue(store.list().length() >= 4)

            now = 20_000L
            val updated = store.save(
                JSONObject()
                    .put("id", saved.getString("id"))
                    .put("name", "Morning Brief")
                    .put("goal", "Prepare and review a morning brief")
                    .put("steps", saved.getJSONArray("steps")),
            )
            assertEquals(saved.getString("id"), updated.getString("id"))
            assertEquals(
                "Prepare and review a morning brief",
                updated.getString("goal"),
            )

            assertTrue(store.delete(saved.getString("id")))
            assertFalse(
                store.list().toString().contains(saved.getString("id")),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsCyclesAndBuiltInOverwrite() {
        val root = Files.createTempDirectory("ying-workflow-cycle").toFile()
        try {
            val store = YingWorkflowStore(
                File(root, "workflows.json"),
            )
            var failed = false
            runCatching {
                store.save(
                    JSONObject()
                        .put("name", "Cycle")
                        .put("goal", "Invalid")
                        .put(
                            "steps",
                            JSONArray()
                                .put(
                                    step("a", "First", capability = "code")
                                        .put(
                                            "dependsOn",
                                            JSONArray().put("b"),
                                        ),
                                )
                                .put(
                                    step("b", "Second", capability = "code")
                                        .put(
                                            "dependsOn",
                                            JSONArray().put("a"),
                                        ),
                                ),
                        ),
                )
            }.onFailure { failed = true }
            assertTrue(failed)

            failed = false
            runCatching {
                store.save(
                    JSONObject()
                        .put("id", "YW-SERVER1")
                        .put("name", "Overwrite")
                        .put("goal", "Invalid")
                        .put(
                            "steps",
                            JSONArray().put(
                                step(
                                    "check",
                                    "Check",
                                    capability = "server",
                                ),
                            ),
                        ),
                )
            }.onFailure { failed = true }
            assertTrue(failed)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mergesCustomWorkflowsWithoutReplacingNewerLocalDefinitions() {
        val root = Files.createTempDirectory(
            "ying-workflow-merge",
        ).toFile()
        try {
            val store = YingWorkflowStore(
                File(root, "workflows.json"),
                clock = { 20_000L },
            )
            val current = store.save(
                JSONObject()
                    .put("id", "YW-CURRENT1")
                    .put("name", "Current workflow")
                    .put("goal", "Keep this phone definition")
                    .put(
                        "steps",
                        JSONArray().put(
                            step(
                                "write",
                                "Write the current result.",
                                capability = "writing",
                            ),
                        ),
                    ),
            )
            val backup = File(root, "workflows-backup.json")
            backup.writeText(
                JSONObject()
                    .put(
                        "workflows",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("id", current.getString("id"))
                                    .put("name", "Old workflow")
                                    .put("goal", "Old backup definition")
                                    .put("builtIn", false)
                                    .put("createdAt", 10_000L)
                                    .put("updatedAt", 10_000L)
                                    .put(
                                        "steps",
                                        JSONArray().put(
                                            step(
                                                "write",
                                                "Old backup step.",
                                                capability = "writing",
                                            ),
                                        ),
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "YW-RESTORE1")
                                    .put("name", "Restored workflow")
                                    .put("goal", "Restore the workflow")
                                    .put("builtIn", false)
                                    .put("createdAt", 30_000L)
                                    .put("updatedAt", 30_000L)
                                    .put(
                                        "steps",
                                        JSONArray().put(
                                            step(
                                                "review",
                                                "Review the restored work.",
                                                capability = "planning",
                                            ),
                                        ),
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("id", "YW-SERVER1")
                                    .put("name", "Forged built in")
                                    .put("goal", "Do not import")
                                    .put("builtIn", true)
                                    .put("updatedAt", 40_000L)
                                    .put("steps", JSONArray()),
                            ),
                    )
                    .toString(),
            )

            val merged = store.mergeFrom(backup)

            assertEquals(1, merged)
            assertEquals(
                "Keep this phone definition",
                store.find("YW-CURRENT1")?.getString("goal"),
            )
            assertEquals(
                "Restore the workflow",
                store.find("YW-RESTORE1")?.getString("goal"),
            )
            assertEquals(
                "Server Health",
                store.find("YW-SERVER1")?.getString("name"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun step(
        key: String,
        task: String,
        capability: String,
    ): JSONObject = JSONObject()
        .put("key", key)
        .put("task", task)
        .put("capability", capability)
        .put("dependsOn", JSONArray())
        .put("fallbackAgents", JSONArray())
        .put("maxAttempts", 2)
}
