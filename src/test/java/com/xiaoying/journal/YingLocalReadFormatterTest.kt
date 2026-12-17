package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test

class YingLocalReadFormatterTest {
    @Test
    fun formatsTasksWithStateAndDueTime() {
        val text = YingLocalReadFormatter.format(
            "list_tasks",
            JSONObject().put(
                "items",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("title", "买牛奶")
                            .put(
                                "due_at",
                                "2026-12-01T10:00:00+08:00",
                            )
                            .put("done", false),
                    )
                    .put(
                        JSONObject()
                            .put("title", "整理照片")
                            .put("done", true),
                    ),
            ),
        )

        assertTrue(text.contains("买牛奶"))
        assertTrue(text.contains("待完成"))
        assertTrue(text.contains("已完成"))
        assertTrue(text.contains("12-01 10:00"))
    }

    @Test
    fun formatsPlacesAndCalendarWithoutRawJson() {
        val places = YingLocalReadFormatter.format(
            "list_places",
            JSONObject().put(
                "items",
                JSONArray().put("青岚湖").put("奥林匹克公园"),
            ),
        )
        val calendar = YingLocalReadFormatter.format(
            "list_calendar_events",
            JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("date", "2026-12-03")
                        .put("text", "晚上请客"),
                ),
            ),
        )

        assertTrue(places.contains("青岚湖"))
        assertTrue(places.contains("奥林匹克公园"))
        assertTrue(calendar.contains("2026-12-03"))
        assertTrue(calendar.contains("晚上请客"))
    }
}
