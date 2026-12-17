package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingToolOutputArchiveTest {
    @Test
    fun largeToolOutputBecomesAnErrorSummaryAndSearchPointer() {
        val raw = buildString {
            repeat(1_200) { index ->
                appendLine("Task :module:test$index PASSED")
            }
            appendLine("FAILURE: Build failed with an exception.")
            appendLine("Caused by: java.lang.IllegalStateException: photo was not saved")
            repeat(1_200) { index ->
                appendLine("at com.example.Worker.run(Worker.kt:$index)")
            }
        }

        assertTrue(
            YingToolOutputArchive.shouldArchive(raw, eventId = 42L),
        )
        assertFalse(
            YingToolOutputArchive.shouldArchive("short output", eventId = 42L),
        )
        assertFalse(
            YingToolOutputArchive.shouldArchive(raw, eventId = 0L),
        )
        val compact = YingToolOutputArchive.compactObservation(
            tool = "workspace_terminal",
            text = raw,
            eventId = 42L,
        )

        assertTrue(compact.contains("tool output archived locally"))
        assertTrue(compact.contains("eventId: 42"))
        assertTrue(compact.contains("FAILURE: Build failed"))
        assertTrue(compact.contains("photo was not saved"))
        assertTrue(compact.contains("tool_output_search"))
        assertTrue(
            YingToolOutputArchive.utf8Bytes(compact) <= 3_500,
        )
        assertFalse(compact.contains("test1199 PASSED"))
    }

    @Test
    fun searchesArchivedOutputAndReadsExactOffsetsWithinTheSession() {
        val log = buildString {
            repeat(180) { index ->
                appendLine("line $index ordinary progress output")
            }
            append("needle: attachment hash mismatch near the end")
            repeat(180) { index ->
                appendLine("line $index trailing output")
            }
        }
        val events = JSONArray()
            .put(
                archivedEvent(
                    id = 41L,
                    runId = "run-1",
                    tool = "workspace_read_text",
                    text = "unrelated source file text",
                ),
            )
            .put(
                archivedEvent(
                    id = 42L,
                    runId = "run-1",
                    tool = "workspace_terminal",
                    text = log,
                ),
            )

        val search = YingToolOutputArchive.search(
            events = events,
            query = "attachment hash mismatch",
        )
        val match = search.getJSONArray("matches").getJSONObject(0)
        assertEquals(42L, match.getLong("eventId"))
        assertEquals("workspace_terminal", match.getString("tool"))
        assertTrue(match.getString("excerpt").contains("needle"))
        assertTrue(match.getInt("offset") > 0)
        assertTrue(search.getInt("totalEvents") >= 2)

        val filtered = YingToolOutputArchive.search(
            events = events,
            query = "needle",
            eventId = 41L,
        )
        assertEquals(0, filtered.getJSONArray("matches").length())

        val firstPage = YingToolOutputArchive.search(
            events = events,
            eventId = 42L,
            offset = 0,
        )
        assertEquals(1, firstPage.getJSONArray("matches").length())
        val first = firstPage.getJSONArray("matches").getJSONObject(0)
        assertEquals(0, first.getInt("offset"))
        assertEquals(
            YingToolOutputArchive.ORDERED_PAGE_CHARS,
            first.getString("excerpt").length,
        )
        assertTrue(firstPage.getBoolean("hasMore"))
        val nextOffset = firstPage.getInt("nextOffset")
        assertTrue(nextOffset > 0)

        val secondPage = YingToolOutputArchive.search(
            events = events,
            eventId = 42L,
            offset = nextOffset,
        )
        val second = secondPage.getJSONArray("matches").getJSONObject(0)
        assertTrue(second.getInt("offset") > first.getInt("offset"))
        assertTrue(
            first.getString("excerpt") != second.getString("excerpt"),
        )
    }

    @Test
    fun recoveryStateStaysWithinTheCompactUtf8Budget() {
        val events = JSONArray()
        repeat(12) { index ->
            events.put(
                JSONObject()
                    .put("id", 100L + index)
                    .put("tool", if (index == 11) "workspace_terminal" else "workspace_read_text")
                    .put(
                        "arguments",
                        JSONObject().put(
                            "path",
                            "src/main/java/VeryLongDirectoryName$index.kt",
                        ),
                    )
                    .put(
                        "result",
                        JSONObject()
                            .put(
                                "error",
                                if (index == 11) {
                                    "FAILED: ".repeat(80)
                                } else {
                                    ""
                                },
                            )
                            .put(
                                "modelContent",
                                "successful result ".repeat(80),
                            ),
                    ),
            )
        }

        val state = YingRecoveryState.build(
            goal = "修复照片保存失败并验证草稿恢复。 ".repeat(80),
            lastAnswer = "已经定位到失败步骤，正在重新构建。 ".repeat(80),
            events = events,
            updatedAt = 123_456L,
        )

        assertTrue(YingToolOutputArchive.utf8Bytes(state.toString()) <= 2_048)
        assertTrue(state.getString("goal").contains("修复照片保存失败"))
        assertTrue(state.getString("lastAnswer").contains("已经定位"))
        val steps = state.getJSONArray("steps")
        assertTrue(steps.length() in 1..4)
        assertEquals(
            "workspace_terminal",
            steps.getJSONObject(steps.length() - 1).getString("tool"),
        )
        assertEquals(
            "error",
            steps.getJSONObject(steps.length() - 1).getString("status"),
        )
    }

    private fun archivedEvent(
        id: Long,
        runId: String,
        tool: String,
        text: String,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("runId", runId)
        .put("tool", tool)
        .put("effect", "READ")
        .put("arguments", JSONObject())
        .put("result", JSONObject().put("modelContent", text))
        .put("createdAt", id)
}
