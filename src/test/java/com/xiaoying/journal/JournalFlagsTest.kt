package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalFlagsTest {
    @Test
    fun overlaysPendingFlagsByServerOrClientId() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "server-1")
                        .put("client_entry_id", "client-1"),
                )
                .put(
                    JSONObject()
                        .put("id", "local-client-2")
                        .put("client_entry_id", "client-2"),
                ),
        )
        val pending = listOf(
            JournalPendingFlags(
                entryId = "server-1",
                isFavorite = true,
                isPinned = true,
                isArchived = false,
                expectedRevision = "",
                updatedAt = 1,
            ),
            JournalPendingFlags(
                entryId = "client-2",
                isFavorite = false,
                isPinned = false,
                isArchived = true,
                expectedRevision = "",
                updatedAt = 2,
            ),
        )

        val result = JournalProtocol.applyFlagsToTimeline(payload, pending)
        val items = result.getJSONArray("items")

        assertTrue(items.getJSONObject(0).getBoolean("is_favorite"))
        assertTrue(items.getJSONObject(0).getBoolean("is_pinned"))
        assertFalse(items.getJSONObject(0).getBoolean("is_archived"))
        assertTrue(items.getJSONObject(1).getBoolean("is_archived"))
        assertTrue(items.getJSONObject(1).getBoolean("local_flags_pending"))
    }
}
