package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalTimelineVisibilityTest {
    @Test
    fun removesEmptyEntriesAndKeepsRealContent() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(JSONObject().put("id", "empty"))
                .put(JSONObject().put("id", "text").put("body", "记录"))
                .put(
                    JSONObject()
                        .put("id", "attachment")
                        .put(
                            "attachments",
                            JSONArray().put(JSONObject().put("id", "file")),
                        ),
                ),
        )

        val filtered = JournalTimelineVisibility.filter(payload)
            .getJSONArray("items")

        assertEquals(2, filtered.length())
        assertEquals("text", filtered.getJSONObject(0).getString("id"))
        assertEquals("attachment", filtered.getJSONObject(1).getString("id"))
    }
}
