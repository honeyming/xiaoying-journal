package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalBackupArchiveTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun archiveContainsDatabaseMediaAndManifest() {
        val source = temporaryFolder.newFile("journal.sqlite3")
        source.writeText("database")
        val image = temporaryFolder.newFile("image.jpg")
        image.writeText("image")
        val output = File(temporaryFolder.root, "backup.zip")

        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "database/journal-outbox.sqlite3" to source,
                "files/journal-media/id/image.jpg" to image,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )

        assertTrue(output.length() > 0)
        ZipFile(output).use { archive ->
            val names = archive.entries().asSequence()
                .map { it.name }
                .toSet()
            assertTrue("manifest.json" in names)
            assertTrue("integrity.json" in names)
            assertTrue("database/journal-outbox.sqlite3" in names)
            assertTrue("files/journal-media/id/image.jpg" in names)
            assertEquals(
                "database",
                archive.getInputStream(
                    archive.getEntry("database/journal-outbox.sqlite3"),
                ).bufferedReader().readText(),
            )
        }
    }

    @Test
    fun archiveContainsFileHashesAndLastCommitMarker() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("database")
        val image = temporaryFolder.newFile("image.jpg")
        image.writeText("image")
        val output = File(temporaryFolder.root, "integrity.zip")

        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "database/journal-outbox.sqlite3" to database,
                "files/journal-media/id/image.jpg" to image,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )

        ZipFile(output).use { archive ->
            val names = archive.entries().asSequence()
                .map { it.name }
                .toList()
            assertEquals("integrity.json", names.last())
            val integrity = JSONObject(
                archive.getInputStream(
                    archive.getEntry("integrity.json"),
                ).bufferedReader().readText(),
            )
            assertEquals(2, integrity.getInt("payload_version"))
            assertEquals(2, integrity.getInt("entry_count"))
            val entries = integrity.getJSONArray("entries")
            assertEquals(2, entries.length())
            val imageEntry = (0 until entries.length())
                .map { entries.getJSONObject(it) }
                .first {
                    it.getString("path") ==
                        "files/journal-media/id/image.jpg"
                }
            assertEquals(5L, imageEntry.getLong("size"))
            assertEquals(sha256("image".toByteArray()), imageEntry.getString("sha256"))
        }
    }

    @Test
    fun tamperedArchiveEntryIsRejected() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("database")
        val image = temporaryFolder.newFile("image.jpg")
        image.writeText("image")
        val output = File(temporaryFolder.root, "tampered.zip")
        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "database/journal-outbox.sqlite3" to database,
                "files/journal-media/id/image.jpg" to image,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )

        rewriteEntry(
            source = output,
            path = "files/journal-media/id/image.jpg",
            replacement = "tampered".toByteArray(),
        )

        val error = assertThrows(java.io.IOException::class.java) {
            JournalBackupArchive.extract(
                output,
                File(temporaryFolder.root, "restore-tampered"),
            )
        }
        assertTrue(error.message.orEmpty().contains("integrity"))
    }

    @Test
    fun versionTwoArchiveWithoutCommitMarkerIsRejected() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("database")
        val output = File(temporaryFolder.root, "missing-commit.zip")
        ZipOutputStream(FileOutputStream(output)).use { archive ->
            archive.putNextEntry(ZipEntry("manifest.json"))
            archive.write(
                JSONObject()
                    .put("format", "xiaoying-journal-backup-v1")
                    .put("payload_version", 2)
                    .toString()
                    .toByteArray(),
            )
            archive.closeEntry()
            archive.putNextEntry(
                ZipEntry("database/journal-outbox.sqlite3"),
            )
            archive.write(database.readBytes())
            archive.closeEntry()
        }

        val error = assertThrows(java.io.IOException::class.java) {
            JournalBackupArchive.extract(
                output,
                File(temporaryFolder.root, "restore-missing-commit"),
            )
        }
        assertTrue(error.message.orEmpty().contains("integrity"))
    }

    @Test
    fun archiveCanBeVerifiedWithoutExtractingMedia() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("database")
        val output = File(temporaryFolder.root, "verify-only.zip")
        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "database/journal-outbox.sqlite3" to database,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )

        val result = JournalBackupArchive.verify(output)

        assertTrue(result.getBoolean("ok"))
        assertEquals(1, result.getInt("entryCount"))
    }

    @Test
    fun phoneArchiveCanBeExtractedForRestore() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("database")
        val image = temporaryFolder.newFile("image.jpg")
        image.writeText("image")
        val output = File(temporaryFolder.root, "backup.zip")
        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "database/journal-outbox.sqlite3" to database,
                "files/journal-media/id/image.jpg" to image,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )
        val destination = File(temporaryFolder.root, "restore")

        val restoredDatabase = JournalBackupArchive.extract(
            output,
            destination,
        )

        assertEquals("database", restoredDatabase.readText())
        assertEquals(
            "image",
            File(
                destination,
                "files/journal-media/id/image.jpg",
            ).readText(),
        )
    }

    @Test
    fun windowsArchiveIsDetectedAndExtracted() {
        val database = temporaryFolder.newFile("sync.sqlite3")
        database.writeText("windows-database")
        val image = temporaryFolder.newFile("photo.jpg")
        image.writeText("image")
        val output = File(temporaryFolder.root, "windows-backup.zip")
        JournalBackupArchive.write(
            output = output,
            entries = listOf(
                "索引/sync.sqlite3" to database,
                "附件/2026-11/photo.jpg" to image,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )
        val destination = File(temporaryFolder.root, "restore")

        val restored = JournalBackupArchive.extractBackup(
            output,
            destination,
        )

        assertEquals("windows", restored.kind)
        assertEquals("windows-database", restored.database.readText())
        assertEquals(
            "image",
            File(destination, "附件/2026-11/photo.jpg").readText(),
        )
    }

    @Test
    fun unsafeArchivePathIsRejected() {
        val output = File(temporaryFolder.root, "unsafe.zip")
        ZipOutputStream(FileOutputStream(output)).use { archive ->
            archive.putNextEntry(ZipEntry("manifest.json"))
            archive.write(
                JSONObject()
                    .put("format", "xiaoying-journal-backup-v1")
                    .toString()
                    .toByteArray(),
            )
            archive.closeEntry()
            archive.putNextEntry(ZipEntry("../outside.txt"))
            archive.write("unsafe".toByteArray())
            archive.closeEntry()
        }

        assertThrows(java.io.IOException::class.java) {
            JournalBackupArchive.extract(
                output,
                File(temporaryFolder.root, "restore"),
            )
        }
    }

    @Test
    fun encryptedArchiveCanBeExtractedForRestore() {
        val database = temporaryFolder.newFile("journal.sqlite3")
        database.writeText("encrypted-database")
        val plain = File(temporaryFolder.root, "backup.zip")
        JournalBackupArchive.write(
            output = plain,
            entries = listOf(
                "database/journal-outbox.sqlite3" to database,
            ),
            manifest = JSONObject()
                .put("format", "xiaoying-journal-backup-v1"),
        )
        val encrypted = File(temporaryFolder.root, "backup.xyjb")
        JournalBackupCipher.encrypt(
            plain,
            encrypted,
            "phase40-backup-password",
        )

        val restored = JournalBackupArchive.extractBackup(
            encrypted,
            File(temporaryFolder.root, "restore"),
            "phase40-backup-password",
        )

        assertEquals("phone", restored.kind)
        assertEquals("encrypted-database", restored.database.readText())
    }

    private fun rewriteEntry(
        source: File,
        path: String,
        replacement: ByteArray,
    ) {
        val rewritten = File(source.parentFile, "rewritten-${source.name}")
        ZipFile(source).use { archive ->
            ZipOutputStream(FileOutputStream(rewritten)).use { output ->
                archive.entries().asSequence().forEach { entry ->
                    output.putNextEntry(ZipEntry(entry.name))
                    if (entry.name == path) {
                        output.write(replacement)
                    } else {
                        archive.getInputStream(entry).use { input ->
                            input.copyTo(output)
                        }
                    }
                    output.closeEntry()
                }
            }
        }
        rewritten.copyTo(source, overwrite = true)
        rewritten.delete()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
