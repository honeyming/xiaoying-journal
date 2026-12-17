package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAiDirectorClientTest {
    private val snapshot = JSONObject()
        .put("documentHash", "doc-1")
        .put(
            "blocks",
            org.json.JSONArray().put(
                JSONObject()
                    .put("id", "blk-body")
                    .put("type", "paragraph")
                    .put("text", "Body"),
            ),
        )

    @Test
    fun buildsAStrictJsonOnlyEditorPlanRequest() {
        val request = JournalAiDirectorClient.buildPlanRequest(
            snapshot,
            "把这一段改成引言",
        )

        assertEquals("deepseek-chat", request.getString("model"))
        assertEquals(false, request.getBoolean("stream"))
        val messages = request.getJSONArray("messages")
        val system = messages.getJSONObject(0).getString("content")
        val user = messages.getJSONObject(1).getString("content")
        assertTrue(system.contains("Return JSON only"))
        assertTrue(system.contains("set_component_role"))
        assertTrue(system.contains("suggest_draft"))
        assertTrue(system.contains("allowFactChanges"))
        assertTrue(system.contains("全文改写"))
        assertTrue(user.contains("把这一段改成引言"))
        assertTrue(user.contains("blk-body"))
    }

    @Test
    fun parsesAFencedEditorPlan() {
        val plan = JournalAiDirectorClient.parsePlan(
            """
                ```json
                {"version":1,"scope":"block","summary":"Make a lead",
                "operations":[{"op":"set_component_role",
                "blockId":"blk-body","role":"lead"}]}
                ```
            """.trimIndent(),
        )

        assertEquals(1, plan.getInt("version"))
        assertEquals(
            "set_component_role",
            plan.getJSONArray("operations")
                .getJSONObject(0)
                .getString("op"),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAPlanWithoutOperations() {
        JournalAiDirectorClient.parsePlan(
            """{"version":1,"scope":"document","operations":[]}""",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedPlanJson() {
        JournalAiDirectorClient.parsePlan("""{"version":1,"operations":[""")
    }

    @Test
    fun reportsProviderFailureInsteadOfGenericUnavailableText() {
        val failure = runCatching {
            JournalAiDirectorClient(
                deepSeekRequest = { throw java.io.IOException("HTTP 401") },
            ).plan(snapshot, "整理这篇随记")
        }.exceptionOrNull()

        assertTrue(failure?.message.orEmpty().contains("HTTP 401"))
    }

    @Test
    fun buildsAStructureOnlyLayoutRequest() {
        val structure = JSONObject()
            .put("headingCount", 4)
            .put("imageCount", 6)
        val request = JournalAiDirectorClient.buildLayoutRequest(structure)
        val messages = request.getJSONArray("messages")
        val system = messages.getJSONObject(0).getString("content")
        val user = messages.getJSONObject(1).getString("content")

        assertTrue(system.contains("Never return HTML, CSS"))
        assertTrue(system.contains("imageEmphasis"))
        assertTrue(user.contains("headingCount"))
        assertTrue(!user.contains("Body"))
    }

    @Test
    fun parsesAConstrainedLayoutPlan() {
        val plan = JournalAiDirectorClient.parseLayoutPlan(
            """{"packId":"rose-paper","density":"balanced",""" +
                """"emphasis":"heading-led","imageEmphasis":"contained"}""",
        )

        assertEquals("rose-paper", plan.getString("packId"))
        assertEquals("contained", plan.getString("imageEmphasis"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnUnknownLayoutPack() {
        JournalAiDirectorClient.parseLayoutPlan(
            """{"packId":"unknown","density":"balanced",""" +
                """"emphasis":"heading-led","imageEmphasis":"contained"}""",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExtraLayoutFields() {
        JournalAiDirectorClient.parseLayoutPlan(
            """{"packId":"rose-paper","density":"balanced",""" +
                """"emphasis":"heading-led","imageEmphasis":"contained",""" +
                """"css":"color:red"}""",
        )
    }
}
