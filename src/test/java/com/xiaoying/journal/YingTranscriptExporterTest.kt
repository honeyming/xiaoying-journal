package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTranscriptExporterTest {
    @Test
    fun exportsSessionRunsToolsAndCitationsAsMarkdown() {
        val details = JSONObject()
            .put(
                "available",
                true,
            )
            .put(
                "session",
                JSONObject()
                    .put("id", "session-1")
                    .put("title", "青岚湖计划")
                    .put("createdAt", 1_800_000_000_000L),
            )
            .put(
                "runs",
                JSONArray().put(
                    JSONObject()
                        .put("id", "run-1")
                        .put("request", "搜索青岚湖")
                        .put("status", "answer")
                        .put("provider", "deepseek")
                        .put("createdAt", 1_800_000_001_000L)
                        .put(
                            "result",
                            JSONObject()
                                .put("message", "找到两篇青岚湖随记。")
                                .put(
                                    "contextCitations",
                                    JSONArray().put(
                                        JSONObject()
                                            .put("id", "J1")
                                            .put("date", "2026-11-26")
                                            .put(
                                                "excerpt",
                                                "青岚湖湖滨路小摩旅",
                                            ),
                                    ),
                                ),
                        )
                        .put(
                            "events",
                            JSONArray().put(
                                JSONObject()
                                    .put("tool", "search_notes")
                                    .put("effect", "READ"),
                            ),
                        ),
                ),
            )

        val markdown = YingTranscriptExporter.markdown(details)

        assertTrue(markdown.contains("# 青岚湖计划"))
        assertTrue(markdown.contains("搜索青岚湖"))
        assertTrue(markdown.contains("找到两篇青岚湖随记"))
        assertTrue(markdown.contains("search_notes"))
        assertTrue(markdown.contains("2026-11-26"))
        assertTrue(markdown.contains("青岚湖湖滨路小摩旅"))
    }
}
