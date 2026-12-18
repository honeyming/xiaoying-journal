package com.xiaoying.journal

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalEditingSessionRegistryTest {
    @After
    fun clearSession() {
        JournalEditingSessionRegistry.resetForTests()
    }

    @Test
    fun beginsAndEndsOneActiveEditingLease() {
        val started = JournalEditingSessionRegistry.begin(
            JSONObject()
                .put("surface", "editor-v2")
                .put("entryId", "entry-1")
                .put("clientEntryId", "client-1")
                .put("draftId", "v2-client-1")
                .put("revision", "rev-1"),
        )

        assertTrue(started.getBoolean("ok"))
        val token = started.getString("token")
        assertEquals(
            "editor-v2",
            JournalEditingSessionRegistry.current()?.getString("surface"),
        )
        assertTrue(
            JournalEditingSessionRegistry.blocksEntry(
                "entry-1",
                "",
            ),
        )
        assertTrue(
            JournalEditingSessionRegistry.blocksEntry(
                "",
                "client-1",
            ),
        )
        assertFalse(
            JournalEditingSessionRegistry.blocksEntry(
                "entry-2",
                "client-2",
            ),
        )
        assertFalse(JournalEditingSessionRegistry.end("wrong-token"))
        assertTrue(JournalEditingSessionRegistry.end(token))
        assertNull(JournalEditingSessionRegistry.current())
    }

    @Test
    fun aNewLeaseReplacesThePreviousSurfaceWithoutSharingItsTarget() {
        val first = JournalEditingSessionRegistry.begin(
            JSONObject()
                .put("entryId", "entry-1")
                .put("revision", "rev-1"),
        )
        val second = JournalEditingSessionRegistry.begin(
            JSONObject()
                .put("draftId", "new-draft")
                .put("revision", ""),
        )

        assertNotNull(first.getString("token"))
        assertNotNull(second.getString("token"))
        assertFalse(JournalEditingSessionRegistry.end(first.getString("token")))
        assertFalse(
            JournalEditingSessionRegistry.blocksEntry("entry-1", ""),
        )
        assertEquals(
            "new-draft",
            JournalEditingSessionRegistry.current()?.getString("draftId"),
        )
    }

    @Test
    fun rejectsMissingOrMalformedTargets() {
        val missing = JournalEditingSessionRegistry.begin(JSONObject())
        assertFalse(missing.getBoolean("ok"))

        val malformed = JournalEditingSessionRegistry.begin("{bad json")
        assertFalse(malformed.getBoolean("ok"))
        assertNull(JournalEditingSessionRegistry.current())
    }
}
