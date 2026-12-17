package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalCalendarEventStoreTest {
    @Test
    fun storesDateEventsSeparatelyAndDeletesThem() {
        val root = Files.createTempDirectory("calendar-events").toFile()
        try {
            val store = JournalCalendarEventStore(
                java.io.File(root, "events.json"),
            )
            val first = store.add("2026-12-08", "Dentist at 10:00")
            store.add("2026-12-09", "Ride after lunch")

            assertEquals(1, store.list("2026-12-08").size)
            assertEquals("Dentist at 10:00", store.list().first().text)
            assertTrue(store.remove(first.id))
            assertEquals(1, store.list().size)
            assertEquals("2026-12-09", store.list().first().date)
            store.restore(first)
            assertEquals(2, store.list().size)
            assertEquals(
                first.createdAt,
                store.list("2026-12-08").single().createdAt,
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
