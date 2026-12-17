package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalRestoreJobTest {
    @Test
    fun cancelDuringVerificationStopsTheNextCheckpoint() {
        val job = JournalRestoreJob()

        assertTrue(job.start())
        job.checkpoint("verifying", 25)
        assertTrue(job.cancel())

        assertThrows(JournalRestoreCancelled::class.java) {
            job.checkpoint("staging", 45)
        }
        val snapshot = job.snapshot()
        assertTrue(snapshot.getBoolean("cancelled"))
        assertEquals("verifying", snapshot.getString("stage"))
    }

    @Test
    fun applyStageIsNoLongerCancellable() {
        val job = JournalRestoreJob()
        job.start()

        job.checkpoint("applying", 80, cancellable = false)

        assertFalse(job.cancel())
        job.checkpoint("applying", 90, cancellable = false)
        assertEquals(90, job.snapshot().getInt("progress"))
    }

    @Test
    fun secondRestoreCannotStartWhileOneIsActive() {
        val job = JournalRestoreJob()

        assertTrue(job.start())
        assertFalse(job.start())

        job.finish()
        assertTrue(job.start())
    }
}
