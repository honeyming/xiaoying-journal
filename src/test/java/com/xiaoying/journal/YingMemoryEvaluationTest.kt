package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMemoryEvaluationTest {
    @Test
    fun fixedRecallCasesUseConversationContextAndRespectSources() {
        val root = Files.createTempDirectory("ying-memory-eval").toFile()
        val personal = YingPersonalContextStore(root)
        personal.remember(
            category = "fact",
            text = "青溪河住宿在青溪镇。",
        )
        personal.remember(
            category = "preference",
            text = "喜欢日落时拍照。",
        )
        val knowledge = YingKnowledgeStore(root)
        knowledge.ingest(
            title = "青溪河计划",
            path = "plan.md",
            mimeType = "text/markdown",
            text = "青溪河路线住宿选择青溪镇。",
        )
        val timeline = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "e-river")
                    .put("local_date", "2026-12-14")
                    .put("body", "青溪河路线，住宿在青溪镇。"),
            ),
        )
        val assembler = YingContextAssembler(
            timeline = { timeline },
            conversation = { sessionId ->
                if (sessionId == "eval-session") {
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "我在规划青溪河路线"),
                    ).put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "可以继续看住宿"),
                    )
                } else {
                    JSONArray()
                }
            },
            summary = { "较早讨论了出发时间" },
        )

        // Case 1: a follow-up pronoun resolves through recent user turns.
        val context = assembler.assemble(
            JSONObject()
                .put("sessionId", "eval-session")
                .put("request", "那住宿呢"),
        )
        val query = context.getString("retrievalQuery")
        assertTrue(query.contains("我在规划青溪河路线"))
        assertTrue(query.contains("那住宿呢"))
        assertTrue(
            context.getJSONArray("citations").length() >= 1,
        )
        assertEquals(
            "较早讨论了出发时间",
            context.getString("conversationSummary"),
        )
        assertTrue(
            personal.search(query)
                .getJSONArray("citations")
                .toString()
                .contains("青溪河住宿"),
        )
        assertTrue(
            knowledge.search(query, collectionId = "inbox")
                .getJSONArray("citations")
                .toString()
                .contains("青溪镇"),
        )

        // Case 2: unrelated memories stay out of a different topic.
        assertEquals(
            0,
            personal.search("摩托车链条保养")
                .getJSONArray("citations")
                .length(),
        )

        // Case 3: current-post Ying does not pull other journal posts.
        val postScoped = assembler.assemble(
            JSONObject()
                .put("sessionId", "eval-session")
                .put("request", "修改这段文字")
                .put("postScope", "current-post"),
        )
        assertEquals(0, postScoped.getJSONArray("citations").length())
    }

    @Test
    fun fixedContinuityAndProposalCasesStayConservative() {
        // Case 4: stable preference becomes a pending proposal only.
        val stable = YingAutomaticMemoryExtractor.fromUserPrompt(
            "以后都用浅色模板",
        )
        assertEquals("preference", stable?.category)
        assertEquals("以后都用浅色模板", stable?.text)

        // Cases 5-7: transient, sensitive and question-like text never auto-save.
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "今天喜欢这个颜色",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "请记住我的银行卡密码",
            ),
        )
        assertNull(
            YingAutomaticMemoryExtractor.fromUserPrompt(
                "默认模板怎么用",
            ),
        )

        // Case 8: pending replacement does not retract the active memory early.
        val personal = YingPersonalContextStore(
            Files.createTempDirectory("ying-memory-eval-replace").toFile(),
        )
        val old = personal.remember(
            "preference",
            "Prefers concise project summaries.",
        )
        val replacement = personal.propose(
            "preference",
            "Prefers detailed project summaries.",
            replacesId = old.getString("id"),
        )
        assertEquals("proposed", replacement.getString("status"))
        assertEquals(1, personal.list().length())
        assertFalse(
            personal.list().getJSONObject(0)
                .getString("text")
                .contains("detailed"),
        )
    }
}
