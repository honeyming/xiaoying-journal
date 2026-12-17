package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWidgetSnapshotStoreTest {
    @Test
    fun writesOnlyThePrivacySafeDailyCountSnapshot() {
        val file = File.createTempFile("widget-snapshot", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalWidgetSnapshotStore(file)

        val saved = store.update(3)
        val loaded = JournalWidgetSnapshotStore(file).load()

        assertEquals(3, saved.todayCount)
        assertEquals("今天 3 条随记", saved.subtitle)
        assertEquals(saved, loaded)
        assertTrue(file.readText().contains("\"todayCount\":3"))
        assertTrue(!file.readText().contains("body"))
    }

    @Test
    fun corruptOrMissingSnapshotFallsBackToSafeCopy() {
        val file = File.createTempFile("widget-snapshot-bad", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalWidgetSnapshotStore(file)
        assertEquals(
            JournalWidgetSnapshotStore.DEFAULT_SUBTITLE,
            store.load().subtitle,
        )

        file.writeText("{bad")
        assertEquals(
            JournalWidgetSnapshotStore.DEFAULT_SUBTITLE,
            JournalWidgetSnapshotStore(file).load().subtitle,
        )
    }

    @Test
    fun countIsBoundedAndPluralized() {
        val file = File.createTempFile("widget-snapshot-count", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalWidgetSnapshotStore(file)

        assertEquals(0, store.update(-4).todayCount)
        assertEquals("今天 1 条随记", store.update(1).subtitle)
        assertEquals(9_999, store.update(100_000).todayCount)
    }
}
