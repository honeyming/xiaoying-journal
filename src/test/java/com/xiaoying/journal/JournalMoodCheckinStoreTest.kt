package com.xiaoying.journal

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalMoodCheckinStoreTest {
    @Test
    fun savesUpdatesListsAndDeletesCheckins() {
        val root = createTempDir("mood-store")
        try {
            val store = JournalMoodCheckinStore(
                File(root, "journal-mood-checkins.json"),
            )
            val first = store.save(
                checkin(
                    value = -1,
                    recordedAt = 1_700_000_000_000L,
                    note = "  tired  ",
                ),
            )
            val second = store.save(
                checkin(
                    id = "mood-fixed",
                    value = 2,
                    recordedAt = 1_700_000_100_000L,
                    slot = "bedtime",
                    time = "23:10",
                ),
            )

            assertEquals("tired", first.getString("note"))
            assertEquals("mood-fixed", second.getString("id"))
            val listed = store.list()
            assertEquals(2, listed.length())
            assertEquals("mood-fixed", listed.getJSONObject(0).getString("id"))

            val updated = store.save(
                checkin(
                    id = "mood-fixed",
                    value = 1,
                    recordedAt = 1_700_000_100_000L,
                    slot = "bedtime",
                    time = "23:10",
                    note = "calmer",
                ),
            )
            assertEquals(1, updated.getInt("value"))
            assertEquals("calmer", updated.getString("note"))
            assertEquals(2, store.list().length())

            assertTrue(store.delete("mood-fixed"))
            assertFalse(store.delete("mood-fixed"))
            assertEquals(1, store.list().length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidScaleDateOrSlot() {
        val root = createTempDir("mood-store-invalid")
        try {
            val store = JournalMoodCheckinStore(
                File(root, "journal-mood-checkins.json"),
            )
            assertTrue(
                runCatching {
                    store.save(checkin(value = 6))
                }.isFailure,
            )
            assertTrue(
                runCatching {
                    store.save(checkin(value = 0, slot = "midnight"))
                }.isFailure,
            )
            assertTrue(
                runCatching {
                    store.save(
                        checkin(value = 0).put("local_date", "12/17"),
                    )
                }.isFailure,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mergeKeepsPhoneDataAndIsIdempotent() {
        val root = createTempDir("mood-store-merge")
        try {
            val localFile = File(root, "journal-mood-checkins.json")
            val incomingFile = File(root, "incoming.json")
            val store = JournalMoodCheckinStore(localFile)
            store.save(checkin(id = "local", value = 0))
            val incoming = JournalMoodCheckinStore(incomingFile)
            incoming.save(checkin(id = "local", value = 2))
            incoming.save(checkin(id = "remote", value = -2))

            assertEquals(1, store.mergeFrom(incomingFile))
            assertEquals(0, store.mergeFrom(incomingFile))
            val byId = mutableMapOf<String, JSONObject>()
            val listed = store.list()
            for (index in 0 until listed.length()) {
                val item = listed.getJSONObject(index)
                byId[item.getString("id")] = item
            }
            assertEquals(0, byId.getValue("local").getInt("value"))
            assertEquals(-2, byId.getValue("remote").getInt("value"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun checkin(
        id: String = "",
        value: Int,
        recordedAt: Long = 1_700_000_000_000L,
        slot: String = "morning",
        time: String = "08:15",
        note: String = "",
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("value", value)
        .put("local_date", "2026-12-17")
        .put("local_time", time)
        .put("slot", slot)
        .put("note", note)
        .put("source", "now")
        .put("entry_id", "")
        .put("recorded_at_ms", recordedAt)

    private fun createTempDir(prefix: String): File =
        java.nio.file.Files.createTempDirectory(prefix).toFile()
}
