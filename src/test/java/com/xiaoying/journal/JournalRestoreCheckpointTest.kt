package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalRestoreCheckpointTest {
    @Test
    fun rollbackRestoresModifiedDeletedAndNewFiles() {
        val root = Files.createTempDirectory("restore-checkpoint").toFile()
        val source = root.resolve("live").apply { mkdirs() }
        val snapshotRoot = root.resolve("snapshot").apply { mkdirs() }
        val database = root.resolve("journal.sqlite3")
        database.writeText("database-before")
        source.resolve("keep.txt").writeText("before")
        source.resolve("deleted/old.txt")
            .apply { parentFile?.mkdirs() }
            .writeText("deleted-before")
        val checkpoint = JournalRestoreCheckpoint.capture(
            sourceRoot = source,
            databaseFile = database,
            snapshotRoot = snapshotRoot,
        )

        source.resolve("keep.txt").writeText("after")
        source.resolve("deleted/old.txt").delete()
        source.resolve("new.txt").writeText("new")
        database.writeText("database-after")

        checkpoint.rollbackFiles()

        assertEquals("before", source.resolve("keep.txt").readText())
        assertEquals(
            "deleted-before",
            source.resolve("deleted/old.txt").readText(),
        )
        assertFalse(source.resolve("new.txt").exists())
        assertEquals(
            "database-before",
            checkpoint.databaseSnapshot().readText(),
        )
        checkpoint.close()
        assertFalse(snapshotRoot.exists())
    }

    @Test
    fun checkpointLeavesUnchangedFilesReadableAfterCleanup() {
        val root = Files.createTempDirectory("restore-checkpoint-clean").toFile()
        val source = root.resolve("live").apply { mkdirs() }
        val snapshotRoot = root.resolve("snapshot").apply { mkdirs() }
        val database = root.resolve("journal.sqlite3")
        database.writeText("database")
        source.resolve("large.bin").writeBytes(ByteArray(9 * 1024 * 1024))
        val checkpoint = JournalRestoreCheckpoint.capture(
            sourceRoot = source,
            databaseFile = database,
            snapshotRoot = snapshotRoot,
        )

        checkpoint.close()

        assertTrue(source.resolve("large.bin").isFile)
        assertEquals(9 * 1024 * 1024, source.resolve("large.bin").length())
    }
}
