package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalVersionStoreTest {
    @Test
    fun snapshotsNewestFirstAndFindsById() {
        val store = JournalVersionStore(
            File.createTempFile("journal-versions", ".json").also {
                it.delete()
                it.deleteOnExit()
            },
        )
        val entry = entry("first")

        assertTrue(store.snapshot(entry, 1_000L))
        entry.put("body", "second")
        assertTrue(store.snapshot(entry, 2_000L))

        val versions = store.list(entry)
        assertEquals(2, versions.length())
        assertEquals("second", versions.getJSONObject(0).getString("body"))
        assertEquals("first", versions.getJSONObject(1).getString("body"))
        assertNotNull(
            store.find(entry, versions.getJSONObject(1).getString("id")),
        )
    }

    @Test
    fun skipsEmptyAndAdjacentDuplicateSnapshots() {
        val store = JournalVersionStore(
            File.createTempFile("journal-versions", ".json").also {
                it.delete()
                it.deleteOnExit()
            },
        )
        assertFalse(store.snapshot(entry(""), 1_000L))

        val entry = entry("same")
        assertTrue(store.snapshot(entry, 2_000L))
        assertFalse(store.snapshot(entry, 3_000L))
        assertEquals(1, store.list(entry).length())
    }

    @Test
    fun keepsOnlyTwentyVersions() {
        val store = JournalVersionStore(
            File.createTempFile("journal-versions", ".json").also {
                it.delete()
                it.deleteOnExit()
            },
        )
        val entry = entry("body-0")
        repeat(25) { index ->
            entry.put("body", "body-$index")
            store.snapshot(entry, 1_000L + index)
        }

        val versions = store.list(entry)
        assertEquals(20, versions.length())
        assertEquals("body-24", versions.getJSONObject(0).getString("body"))
        assertEquals("body-5", versions.getJSONObject(19).getString("body"))
    }

    @Test
    fun removesHistoryWithTheNote() {
        val store = JournalVersionStore(
            File.createTempFile("journal-versions", ".json").also {
                it.delete()
                it.deleteOnExit()
            },
        )
        val entry = entry("body")
        store.snapshot(entry, 1_000L)

        store.remove(entry)

        assertEquals(0, store.list(entry).length())
    }

    @Test
    fun exposesVersionBodiesForMediaReferenceReconciliation() {
        val store = JournalVersionStore(
            File.createTempFile("journal-versions", ".json").also {
                it.delete()
                it.deleteOnExit()
            },
        )
        val entry = entry(
            "![river](file:///phone/media/river.jpg)",
        )
        store.snapshot(entry, 1_000L)

        val values = store.listForMediaReference()

        assertEquals(1, values.size)
        assertTrue(values.single().first.startsWith("stable-client-id#"))
        assertTrue(values.single().second.contains("river.jpg"))
    }

    private fun entry(body: String): JSONObject =
        JSONObject()
            .put("id", "local-id")
            .put("client_entry_id", "stable-client-id")
            .put("body", body)
            .put("transcript", "")
            .put("tags", JSONArray().put("life"))
            .put("edited_at", "")
            .put("markdown_revision", "revision")
}
