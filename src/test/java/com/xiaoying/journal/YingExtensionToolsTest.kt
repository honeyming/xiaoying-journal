package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingExtensionToolsTest {
    @Test
    fun installsSkillsAndPublishesEnabledMcpTools() {
        val root = Files.createTempDirectory("ying-extensions").toFile()
        val skills = YingSkillStore(root)
        val mcp = YingMcpStore(root)
        val tools = YingExtensionTools(
            skills = skills,
            mcpStore = mcp,
        )
        val bundle = JSONObject()
            .put("id", "editor")
            .put("version", "1")
            .put("title", "Editor")
            .put("instructions", "Keep paragraphs concise.")
            .put(
                "allowedTools",
                JSONArray().put("workspace_terminal"),
            )

        tools.execute(
            validated(
                "skill_install",
                JSONObject().put("bundle", bundle),
                YingToolEffect.ARTIFACT,
            ),
        )
        mcp.install("Remote", "https://mcp.example.com/mcp")
        mcp.updateTools(
            "remote",
            JSONArray().put(
                JSONObject()
                    .put("name", "search")
                    .put("description", "Search remote data")
                    .put(
                        "inputSchema",
                        JSONObject()
                            .put("type", "object")
                            .put("required", JSONArray().put("query"))
                            .put(
                                "properties",
                                JSONObject().put(
                                    "query",
                                    JSONObject().put("type", "string"),
                                ),
                            ),
                    ),
            ),
        )

        assertEquals(1, skills.enabled().size)
        assertTrue(tools.dynamicPrompt().contains("mcp.remote.search"))
        val dynamic = tools.validateDynamic(
            YingToolCall(
                "c1",
                "mcp.remote.search",
                JSONObject().put("query", "river"),
            ),
        )
        assertNotNull(dynamic)
        assertEquals(YingToolEffect.EXTERNAL_ACTION, dynamic?.effect)
        assertThrows(IllegalArgumentException::class.java) {
            tools.validateDynamic(
                YingToolCall("c2", "mcp.remote.search", JSONObject()),
            )
        }
    }

    @Test
    fun memoryWritesRequireConflictReview() {
        val root = Files.createTempDirectory("ying-memory-review").toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "preference")
                    .put(
                        "text",
                        "Prefers concise project summaries.",
                    ),
                YingToolEffect.ARTIFACT,
            ),
        )
        val conflict = tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "preference")
                    .put(
                        "text",
                        "Prefers detailed project summaries.",
                    ),
                YingToolEffect.ARTIFACT,
            ),
        )

        assertEquals("review_required", conflict.getString("status"))
        assertEquals(0, personal.list().length())
        assertEquals(1, personal.proposals().length())
    }

    @Test
    fun explicitMemoryRequestConfirmsWhileInferredPreferenceWaits() {
        val root = Files.createTempDirectory("ying-memory-explicit")
            .toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        val explicit = tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "preference")
                    .put("text", "Prefers compact journal headers.")
                    .put("explicit", true),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-explicit",
        )
        val inferred = tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "preference")
                    .put("text", "Probably likes warm paper tones."),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-inferred",
        )

        assertEquals("confirmed", explicit.getString("status"))
        assertEquals("proposed", inferred.getString("status"))
        assertEquals(1, personal.list().length())
        assertEquals(1, personal.proposals().length())
        assertEquals(
            "run-explicit",
            personal.list().getJSONObject(0).getString("sourceRunId"),
        )
    }

    @Test
    fun memoryRememberAcceptsTypeScopeValidityAndReviewWindow() {
        val root = Files.createTempDirectory("ying-memory-v2-tool")
            .toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        val result = tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "project")
                    .put("memoryType", "decision")
                    .put("text", "Winter journal uses muted rose covers.")
                    .put("scope", "project-winter")
                    .put("validFrom", "2000-01-01")
                    .put("validUntil", "2099-12-31")
                    .put("reviewAfterDays", 14),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-v2",
        )
        val memory = result.getJSONObject("memory")
        val id = memory.getString("id")

        assertEquals("proposed", result.getString("status"))
        assertEquals("decision", memory.getString("memoryType"))
        assertEquals("project-winter", memory.getString("scope"))
        assertTrue(memory.getLong("validFrom") > 0L)
        assertTrue(memory.getLong("validUntil") > 0L)
        assertEquals(14, memory.getInt("reviewAfterDays"))
        assertTrue(personal.confirm(id))
        assertEquals(
            "decision",
            personal.list().getJSONObject(0).getString("memoryType"),
        )
    }

    @Test
    fun memorySearchCanIncludeOrHideExpiredHistory() {
        val root = Files.createTempDirectory("ying-memory-history-tool")
            .toFile()
        val personal = YingPersonalContextStore(root)
        val now = System.currentTimeMillis()
        personal.restoreMemories(
            JSONArray().put(
                JSONObject()
                    .put("id", "mem-expired")
                    .put("category", "fact")
                    .put("memoryType", "decision")
                    .put("text", "The winter rose cover was used last year.")
                    .put("source", "conversation")
                    .put("importance", 4)
                    .put("createdAt", now - 20_000L)
                    .put("updatedAt", now - 10_000L)
                    .put("status", "confirmed")
                    .put("scope", "project-winter")
                    .put("validUntil", now - 1_000L)
                    .put("verifiedAt", now - 10_000L),
            ),
        )
        val tools = YingExtensionTools(personal = personal)

        fun search(includeHistory: Boolean): JSONObject = tools.execute(
            validated(
                "memory_search",
                JSONObject()
                    .put("query", "winter rose cover")
                    .put("includeHistory", includeHistory),
                YingToolEffect.READ,
            ),
        )

        assertEquals(
            0,
            search(false).getJSONArray("citations").length(),
        )
        val history = search(true).getJSONArray("citations")
        assertEquals(1, history.length())
        assertEquals(
            "expired",
            history.getJSONObject(0).getString("lifecycle"),
        )
        assertFalse(history.getJSONObject(0).getBoolean("current"))
    }

    @Test
    fun agentCaseMemoryRequiresVerifiedOutcomeAndRecordsLaterResults() {
        val root = Files.createTempDirectory("ying-memory-case-tool")
            .toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        assertThrows(IllegalArgumentException::class.java) {
            tools.execute(
                validated(
                    "memory_remember",
                    JSONObject()
                        .put("category", "workflow")
                        .put("memoryType", "agent_case")
                        .put("text", "Retry save once before asking the user.")
                        .put("explicit", true),
                    YingToolEffect.ARTIFACT,
                ),
            )
        }
        val created = tools.execute(
            validated(
                "memory_remember",
                JSONObject()
                    .put("category", "workflow")
                    .put("memoryType", "agent_case")
                    .put("text", "Retry save once before asking the user.")
                    .put("outcome", "verified_fix")
                    .put("explicit", true),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-case-created",
        )
        assertEquals("confirmed", created.getString("status"))
        val id = created.getJSONObject("memory").getString("id")

        val recorded = tools.execute(
            validated(
                "memory_record_outcome",
                JSONObject()
                    .put("id", id)
                    .put("success", true)
                    .put("note", "Template round trip stayed intact."),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-case-applied",
        )

        assertEquals(1, recorded.getInt("successCount"))
        assertEquals(0, recorded.getInt("failureCount"))
        assertEquals("run-case-applied", recorded.getString("lastOutcomeRunId"))
    }

    @Test
    fun memoryReviewToolUsesLocalReviewerWithoutChangingFacts() {
        val root = Files.createTempDirectory("ying-memory-review-tool")
            .toFile()
        val personal = YingPersonalContextStore(root)
        personal.remember("fact", "Uses a compact journal header.")
        val tools = YingExtensionTools(
            personal = personal,
            memoryReview = { limit ->
                JSONObject()
                    .put("requestedLimit", limit)
                    .put(
                        "summary",
                        JSONObject()
                            .put("checked", 1)
                            .put("supported", 1),
                    )
                    .put("items", JSONArray())
            },
        )

        val result = tools.execute(
            validated(
                "memory_review",
                JSONObject().put("limit", 4),
                YingToolEffect.READ,
            ),
        )

        assertEquals(4, result.getInt("requestedLimit"))
        assertEquals(1, result.getJSONObject("summary").getInt("checked"))
        assertEquals(
            "Uses a compact journal header.",
            personal.list().getJSONObject(0).getString("text"),
        )
    }

    @Test
    fun memoryConsolidationPreviewApplyAndUndoUseOneTransaction() {
        val personal = YingPersonalContextStore(
            Files.createTempDirectory("ying-memory-consolidation-tool")
                .toFile(),
        )
        val first = personal.remember(
            "preference",
            "Prefers concise project summaries.",
            importance = 5,
        )
        val second = personal.remember(
            "preference",
            "Prefers detailed project summaries.",
            importance = 3,
        )
        val tools = YingExtensionTools(personal = personal)
        val preview = tools.execute(
            validated(
                "memory_consolidation_preview",
                JSONObject(),
                YingToolEffect.READ,
            ),
        )
        val merge = preview.getJSONArray("merges").getJSONObject(0)
        assertEquals(first.getString("id"), merge.getString("keepId"))
        assertEquals(second.getString("id"), merge.getString("removeId"))

        val applied = tools.execute(
            validated(
                "memory_consolidation_apply",
                JSONObject()
                    .put("watermark", preview.getString("watermark"))
                    .put(
                        "merges",
                        JSONArray().put(
                            JSONObject()
                                .put("keepId", first.getString("id"))
                                .put("removeId", second.getString("id")),
                        ),
                    ),
                YingToolEffect.DANGEROUS,
            ),
        )
        assertTrue(applied.getBoolean("ok"))
        assertEquals(1, personal.list().length())
        assertTrue(
            tools.execute(
                validated(
                    "memory_consolidation_status",
                    JSONObject(),
                    YingToolEffect.READ,
                ),
            ).getBoolean("canUndo"),
        )

        val undone = tools.execute(
            validated(
                "memory_consolidation_undo",
                JSONObject(),
                YingToolEffect.ARTIFACT,
            ),
        )
        assertTrue(undone.getBoolean("ok"))
        assertEquals(2, personal.list().length())
    }

    @Test
    fun readsAndUpdatesExplicitWorkingExperience() {
        val root = Files.createTempDirectory("ying-experience").toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        tools.execute(
            validated(
                "experience_update",
                JSONObject().put(
                    "text",
                    "- Keep layout reviews compact.",
                ),
                YingToolEffect.ARTIFACT,
            ),
        )
        val result = tools.execute(
            validated(
                "experience_read",
                JSONObject(),
                YingToolEffect.READ,
            ),
        )

        assertEquals(
            "- Keep layout reviews compact.",
            result.getString("experience").trim(),
        )
    }

    @Test
    fun managesIndividualWorkingRulesWithRunProvenance() {
        val root = Files.createTempDirectory("ying-experience-rules").toFile()
        val personal = YingPersonalContextStore(root)
        val tools = YingExtensionTools(personal = personal)

        val created = tools.execute(
            validated(
                "experience_remember",
                JSONObject()
                    .put("text", "Use real route geometry.")
                    .put(
                        "taskTypes",
                        JSONArray().put("travel"),
                    ),
                YingToolEffect.ARTIFACT,
            ),
            sourceRunId = "run-42",
        )
        assertEquals("run-42", created.getString("sourceRunId"))
        val id = created.getString("id")
        val listed = tools.execute(
            validated(
                "experience_list",
                JSONObject(),
                YingToolEffect.READ,
            ),
        )
        assertEquals(
            id,
            listed.getJSONArray("items")
                .getJSONObject(0)
                .getString("id"),
        )
        tools.execute(
            validated(
                "experience_rule_update",
                JSONObject()
                    .put("id", id)
                    .put("text", "Use real route evidence.")
                    .put(
                        "taskTypes",
                        JSONArray().put("travel"),
                    )
                    .put("enabled", false),
                YingToolEffect.ARTIFACT,
            ),
        )
        assertFalse(
            tools.execute(
                validated(
                    "experience_list",
                    JSONObject(),
                    YingToolEffect.READ,
                ),
            ).getJSONArray("items")
                .getJSONObject(0)
                .getBoolean("enabled"),
        )
        tools.execute(
            validated(
                "experience_forget",
                JSONObject().put("id", id),
                YingToolEffect.DANGEROUS,
            ),
        )
        assertEquals(0, personal.experienceRules().length())
    }

    private fun validated(
        tool: String,
        arguments: JSONObject,
        effect: YingToolEffect,
    ): YingValidatedToolCall = YingValidatedToolCall(
        YingToolCall(tool, tool, arguments),
        effect,
    )
}
