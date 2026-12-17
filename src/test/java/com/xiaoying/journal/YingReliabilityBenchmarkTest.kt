package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingReliabilityBenchmarkTest {
    @Test
    fun fixedBilingualCasesSelectOnlyRegisteredTools() {
        val cases = listOf(
            Triple(
                "中文随记检索",
                YingToolCall(
                    "zh",
                    "search_notes",
                    JSONObject().put("query", "青岚湖骑行"),
                ),
                YingToolEffect.READ,
            ),
            Triple(
                "English export",
                YingToolCall(
                    "en",
                    "export_markdown",
                    JSONObject().put("entryId", "entry-1"),
                ),
                YingToolEffect.ARTIFACT,
            ),
            Triple(
                "English editor",
                YingToolCall(
                    "editor",
                    "stage_editor_plan",
                    JSONObject().put(
                        "plan",
                        JSONObject()
                            .put("version", 1)
                            .put("scope", "document")
                            .put("operations", JSONArray()),
                    ),
                ),
                YingToolEffect.NOTE_MUTATION,
            ),
        )

        cases.forEach { (_, call, effect) ->
            assertEquals(effect, YingToolRegistry.validate(call).effect)
        }
    }

    @Test
    fun groundedCitationCaseRejectsInventedIds() {
        val loop = YingAgentLoop(
            model = { _, _ ->
                YingModelTurn(
                    "deepseek",
                    """
                        {
                          "kind":"answer",
                          "message":"有记录",
                          "citations":["J1","J9","M1","W9"]
                        }
                    """.trimIndent(),
                )
            },
            readTool = { _, _ -> JSONObject() },
        )
        val result = loop.run(
            JSONObject().put("prompt", "我什么时候去过青岚湖？"),
            JSONObject()
                .put(
                    "citations",
                    JSONArray().put(JSONObject().put("id", "J1")),
                )
                .put(
                    "personalContext",
                    JSONObject().put(
                        "memories",
                        JSONObject().put(
                            "citations",
                            JSONArray().put(
                                JSONObject().put("id", "M1"),
                            ),
                        ),
                    ),
                ),
        )

        assertEquals(listOf("J1", "M1"), result.citations)
        assertEquals(1, result.rounds)
    }

    @Test
    fun fallbackCaseUsesSecondProviderAfterFailure() {
        val router = YingProviderRouter(
            listOf(
                YingProviderAttempt("primary") {
                    throw IllegalStateException("offline")
                },
                YingProviderAttempt("fallback") { "fallback answer" },
            ),
        )
        val turn = router.step(
            JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "test"),
            ),
        )

        assertEquals("fallback", turn.provider)
        assertEquals("fallback answer", turn.content)
    }

    @Test
    fun resumedCaseSkipsCompletedToolRound() {
        var readCalls = 0
        val checkpoint = JSONObject()
            .put("round", 1)
            .put("provider", "deepseek")
            .put("planSeen", true)
            .put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "prior prompt"),
                    )
                    .put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "prior tool call"),
                    ),
            )
            .put("staged", JSONArray())
            .put("toolCitations", JSONArray())
        val loop = YingAgentLoop(
            model = { messages, _ ->
                assertTrue(messages.toString().contains("prior tool call"))
                YingModelTurn(
                    "deepseek",
                    """{"kind":"answer","message":"resumed"}""",
                )
            },
            readTool = { _, _ ->
                readCalls += 1
                JSONObject()
            },
        )

        val result = loop.run(
            JSONObject().put("prompt", "continue"),
            JSONObject(),
            checkpoint,
        )

        assertEquals("resumed", result.message)
        assertEquals(2, result.rounds)
        assertEquals(0, readCalls)
        assertFalse(result.citations.contains("J1"))
    }
}
