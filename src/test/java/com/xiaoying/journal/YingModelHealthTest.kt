package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingModelHealthTest {
    @Test
    fun verifiesGeminiNanoStructuredAndToolContracts() {
        val replies = ArrayDeque(
            listOf(
                """{"kind":"answer","message":"ok"}""",
                """
                {"kind":"tool_call","message":"probe",
                 "calls":[{"id":"health-1","tool":"list_tasks",
                 "arguments":{}}
                """.trimIndent(),
                """
                {"kind":"tool_call","message":"probe",
                 "calls":[{"id":"health-1","tool":"list_tasks",
                 "arguments":{}}]}
                """.trimIndent(),
            ),
        )
        val result = YingModelHealthChecker().checkLocal(
            object : YingLocalModel {
                override fun isAvailable(): Boolean = true

                override fun describe(): JSONObject = JSONObject()
                    .put("id", "gemini-nano")
                    .put("label", "Gemini Nano")
                    .put("available", true)
                    .put("status", "available")

                override fun generate(
                    messages: org.json.JSONArray,
                    maxTokens: Int,
                ): YingModelReply = YingModelReply(replies.removeFirst())
            },
        )

        assertEquals("healthy", result.getString("overall"))
        assertTrue(result.getBoolean("yingReady"))
        assertEquals(
            "passed",
            result.getJSONArray("checks").status("structured"),
        )
        assertEquals(
            "passed",
            result.getJSONArray("checks").status("tools"),
        )
    }

    @Test
    fun verifiesStructuredToolsAndVisionThroughTheRealAdapter() {
        val responses = ArrayDeque(
            listOf(
                reply("""{"ok":true}"""),
                reply(
                    """
                    {"kind":"tool_call","message":"probe",
                     "calls":[{"id":"health-1","tool":"list_tasks",
                     "arguments":{}}]}
                    """.trimIndent(),
                ),
                reply("RED"),
            ),
        )
        val health = checker(responses)

        val result = health.check(fullConnection())

        assertEquals("healthy", result.getString("overall"))
        assertTrue(result.getBoolean("yingReady"))
        assertTrue(responses.isEmpty())
        val checks = result.getJSONArray("checks")
        assertEquals("passed", checks.status("connection"))
        assertEquals("passed", checks.status("structured"))
        assertEquals("passed", checks.status("tools"))
        assertEquals("passed", checks.status("vision"))
    }

    @Test
    fun reportsProfilesThatCannotRunYingTools() {
        val responses = ArrayDeque(
            listOf(reply("""{"ok":true}""")),
        )
        val result = checker(responses).check(
            connection(
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                ),
            ),
        )

        assertEquals("unsupported", result.getString("overall"))
        assertFalse(result.getBoolean("yingReady"))
        assertEquals(
            "skipped",
            result.getJSONArray("checks").status("tools"),
        )
    }

    @Test
    fun reportsAuthenticationFailureWithoutClaimingReadiness() {
        val checker = YingModelHealthChecker(
            YingModelApiClient(
                YingHttpTransport { _, _ ->
                    YingHttpResult(
                        status = 401,
                        raw = """{"error":{"message":"bad key"}}""",
                    )
                },
            ),
        )

        val result = checker.check(fullConnection())

        assertEquals("failed", result.getString("overall"))
        assertFalse(result.getBoolean("yingReady"))
        assertEquals(
            "failed",
            result.getJSONArray("checks").status("connection"),
        )
        assertTrue(result.getString("message").contains("authentication"))
        assertEquals(
            "connection_failed",
            result.getString("failureCode"),
        )
    }

    @Test
    fun reportsMissingCredentialsWithoutNetworkAccess() {
        val result = YingModelHealthChecker(
            YingModelApiClient(
                YingHttpTransport { _, _ ->
                    error("Network must not be used without credentials")
                },
            ),
        ).check(
            JournalModelConnection(
                profile = fullConnection().profile,
                apiKey = "",
            ),
        )

        assertEquals("failed", result.getString("overall"))
        assertFalse(result.getBoolean("yingReady"))
        assertEquals(
            "failed",
            result.getJSONArray("checks").status("configured"),
        )
    }

    private fun checker(
        responses: ArrayDeque<YingHttpResult>,
    ): YingModelHealthChecker = YingModelHealthChecker(
        YingModelApiClient(
            YingHttpTransport { _, _ -> responses.removeFirst() },
        ),
    )

    private fun reply(content: String): YingHttpResult =
        YingHttpResult(
            status = 200,
            raw = JSONObject()
                .put(
                    "choices",
                    org.json.JSONArray().put(
                        JSONObject().put(
                            "message",
                            JSONObject().put("content", content),
                        ),
                    ),
                )
                .toString(),
        )

    private fun fullConnection(): JournalModelConnection =
        connection(JournalModelCapability.entries.toSet())

    private fun connection(
        capabilities: Set<JournalModelCapability>,
    ): JournalModelConnection = JournalModelConnection(
        profile = JournalModelProfile(
            id = "test-model",
            presetId = "openai",
            label = "Test model",
            baseUrl = "https://example.test/v1",
            model = "test-model",
            enabled = true,
            apiKeyOptional = false,
            priority = 10,
            capabilities = capabilities,
            protocol = JournalModelProtocol.OPENAI_CHAT,
        ),
        apiKey = "test-key",
    )

    private fun org.json.JSONArray.status(id: String): String {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            if (item.optString("id") == id) {
                return item.optString("status")
            }
        }
        return ""
    }
}
