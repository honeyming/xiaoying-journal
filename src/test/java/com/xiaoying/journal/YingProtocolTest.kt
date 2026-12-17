package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingProtocolTest {
    @Test
    fun rejectsBlankAnswerMessage() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision(
                """{"kind":"answer","message":"   "}""",
            )
        }
    }

    @Test
    fun rejectsBlankFinalMessage() {
        assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision(
                """{"kind":"final","message":"   ","result":null}""",
            )
        }
    }

    @Test
    fun parsesToolCallDecision() {
        val decision = YingProtocol.parseDecision(
            """
            {"kind":"tool_call","purpose":"Search notes",
             "calls":[{"id":"c1","tool":"search_notes",
             "arguments":{"query":"青岚湖","limit":5}}]}
            """.trimIndent(),
        )

        assertEquals(YingDecisionKind.TOOL_CALL, decision.kind)
        assertEquals("search_notes", decision.calls.single().tool)
        assertEquals("青岚湖", decision.calls.single().arguments.getString("query"))
    }

    @Test
    fun repairsMissingToolArrayCloserFromSmallLocalModels() {
        val decision = YingProtocol.parseDecision(
            """
            {"kind":"tool_call","message":"probe",
             "calls":[{"id":"health-1","tool":"list_tasks",
             "arguments":{}}}
            """.trimIndent(),
        )

        assertEquals(YingDecisionKind.TOOL_CALL, decision.kind)
        assertEquals("list_tasks", decision.calls.single().tool)
    }

    @Test
    fun parsesCitedAnswerDecision() {
        val decision = YingProtocol.parseDecision(
            """
            {"kind":"answer","message":"你周日去了青岚湖。",
             "citations":["J1"]}
            """.trimIndent(),
        )

        assertEquals(YingDecisionKind.ANSWER, decision.kind)
        assertEquals(listOf("J1"), decision.citations)
    }

    @Test
    fun parsesFencedDecisionWithBracesInsideMessage() {
        val decision = YingProtocol.parseDecision(
            """
            Here is the result:
            ```json
            {"kind":"answer","message":"Use {curly braces} safely."}
            ```
            """.trimIndent(),
        )

        assertEquals(YingDecisionKind.ANSWER, decision.kind)
        assertEquals("Use {curly braces} safely.", decision.message)
    }

    @Test
    fun rejectsUnknownDecisionKind() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision("""{"kind":"run_javascript"}""")
        }
        assertEquals(
            "Ying returned an unknown decision kind: run_javascript",
            error.message,
        )
    }

    @Test
    fun rejectsMalformedToolCall() {
        assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision(
                """{"kind":"tool_call","calls":[{"tool":"search_notes","arguments":{}}]}""",
            )
        }
    }

    @Test
    fun rejectsDuplicateToolCallIds() {
        assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision(
                """
                {"kind":"tool_call","calls":[
                  {"id":"same","tool":"list_tasks","arguments":{}},
                  {"id":"same","tool":"list_places","arguments":{}}
                ]}
                """.trimIndent(),
            )
        }
    }

    @Test
    fun rejectsNonArrayCalls() {
        assertThrows(IllegalArgumentException::class.java) {
            YingProtocol.parseDecision(
                """{"kind":"answer","calls":{},"message":"bad"}""",
            )
        }
    }

    @Test
    fun rejectsNonStringCitations() {
        listOf("""[1]""", """[{"id":"J1"}]""", """[null]""").forEach { citations ->
            assertThrows(IllegalArgumentException::class.java) {
                YingProtocol.parseDecision(
                    """{"kind":"answer","message":"bad","citations":$citations}""",
                )
            }
        }
    }

    @Test
    fun rejectsNonObjectResult() {
        listOf(
            """"result":"bad"""",
            """"result":[1,2]""",
            """"result":7""",
        ).forEach { result ->
            assertThrows(IllegalArgumentException::class.java) {
                YingProtocol.parseDecision(
                    """{"kind":"final","message":"bad",$result}""",
                )
            }
        }
    }

    @Test
    fun acceptsMissingOrNullResult() {
        assertEquals(
            null,
            YingProtocol.parseDecision(
                """{"kind":"final","message":"ok"}""",
            ).finalPayload,
        )
        assertEquals(
            null,
            YingProtocol.parseDecision(
                """{"kind":"final","message":"ok","result":null}""",
            ).finalPayload,
        )
    }

    @Test
    fun acceptsObjectResult() {
        val result = YingProtocol.parseDecision(
            """{"kind":"final","message":"ok","result":{"staged":true}}""",
        ).finalPayload

        assertEquals(true, result?.getBoolean("staged"))
    }

    @Test
    fun detectsInventedToolFailuresForProviderFallback() {
        assertTrue(
            YingProtocol.containsFalseToolFailure(
                "这轮工具通道没返回路线和地点记录。",
            ),
        )
        assertTrue(
            YingProtocol.containsFalseToolFailure(
                "工具还没有接入，不能使用工具。",
            ),
        )
        assertFalse(
            YingProtocol.containsFalseToolFailure(
                "The tool result is available.",
            ),
        )
    }
}
