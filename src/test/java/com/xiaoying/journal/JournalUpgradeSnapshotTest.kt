package com.xiaoying.journal

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalUpgradeSnapshotTest {
    @Test
    fun capturesOnlyARealVersionChange() {
        assertTrue(
            JournalUpgradeSnapshot.shouldCapture(
                "0.22.0",
                "0.23.0",
            ),
        )
        assertFalse(
            JournalUpgradeSnapshot.shouldCapture(
                "0.23.0",
                "0.23.0",
            ),
        )
        assertFalse(
            JournalUpgradeSnapshot.shouldCapture(
                "",
                "0.23.0",
            ),
        )
    }

    @Test
    fun checkpointNameIsStableAndFilesystemSafe() {
        assertEquals(
            "pre-upgrade-0.22.0-to-0.23.0.zip",
            JournalUpgradeSnapshot.checkpointFileName(
                "0.22.0",
                "0.23.0",
            ),
        )
        assertEquals(
            "pre-upgrade-test-build-to-next-build-7.zip",
            JournalUpgradeSnapshot.checkpointFileName(
                "test build",
                "next/build (7)",
            ),
        )
    }

    @Test
    fun latestCheckpointIgnoresBrokenArchives() {
        val root = kotlin.io.path.createTempDirectory(
            "ying-upgrade-latest",
        ).toFile()
        try {
            val older = archive(root, "older.zip", modified = 1_000L)
            val newer = archive(root, "newer.zip", modified = 2_000L)
            File(root, "broken.zip").writeText("not a zip")

            assertEquals(
                newer.canonicalFile,
                JournalUpgradeSnapshot.latestIn(root)?.canonicalFile,
            )
            assertTrue(older.isFile)

            older.delete()
            newer.delete()
            File(root, "broken.zip").delete()
            assertNull(JournalUpgradeSnapshot.latestIn(root))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun archive(
        root: File,
        name: String,
        modified: Long,
    ): File {
        val source = File(root, "source.json")
        source.writeText("""{"ok":true}""")
        val output = File(root, name)
        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "files/journal-appearance.json" to source,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1")
                .put("source", "test-upgrade-checkpoint"),
        )
        output.setLastModified(modified)
        return output
    }
}
