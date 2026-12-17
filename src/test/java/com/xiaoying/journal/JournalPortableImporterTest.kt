package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPortableImporterTest {
    @Test
    fun importPlannerSeparatesSkipReplaceAndCopy() {
        val known = setOf("entry-key")

        assertEquals(
            JournalPortableImportAction.SKIP,
            JournalPortableImportPlanner.decide(
                "entry-key",
                known,
                JournalPortableImportMode.SKIP,
            ).action,
        )
        assertEquals(
            JournalPortableImportAction.REPLACE,
            JournalPortableImportPlanner.decide(
                "entry-key",
                known,
                JournalPortableImportMode.REPLACE,
            ).action,
        )
        val copy = JournalPortableImportPlanner.decide(
            "entry-key",
            known,
            JournalPortableImportMode.COPY,
            archiveId = "archive-1",
        )
        assertEquals(JournalPortableImportAction.COPY, copy.action)
        assertEquals(
            JournalPortableImportAction.SKIP,
            JournalPortableImportPlanner.decide(
                "entry-key",
                known + copy.ledgerKey,
                JournalPortableImportMode.SKIP,
                archiveId = "archive-1",
            ).action,
        )
    }

    @Test
    fun scansEntriesMediaAndDuplicatesWithoutMutatingTheArchive() {
        val root = Files.createTempDirectory("portable-import").toFile()
        try {
            val archive = File(root, "journal.zip")
            writeArchive(archive)
            val ledger = JournalPortableImportLedger(
                File(root, "import-ledger.json"),
            )

            val first = JournalPortableArchiveParser.scan(
                archive,
                "journal.zip",
                ledger.sourceKeys(),
            )

            assertEquals(1, first.entries.size)
            assertEquals(1, first.mediaCount)
            assertEquals(0, first.duplicateCount)
            assertEquals(2, first.manifestVersion)
            assertTrue(first.entries.single().sourceKey.isNotBlank())
            assertEquals("2026-12-01 – 2026-12-01", first.previewJson("r1")
                .optString("dateRange"))
            assertTrue(first.entries.single().raw.has("future_field"))

            ledger.markImportedBatch(
                listOf(
                    JournalPortableImportedItem(
                        sourceKey = first.entries.single().sourceKey,
                        sourceName = "journal.zip",
                        localClientId = "local-entry",
                        raw = first.entries.single().raw,
                    ),
                ),
            )
            assertTrue(
                File(root, "import-ledger.json").readText()
                    .contains("future_field"),
            )
            assertEquals(
                "local-entry",
                ledger.localClientIds()[
                    first.entries.single().sourceKey
                ],
            )
            val second = JournalPortableArchiveParser.scan(
                archive,
                "journal.zip",
                ledger.sourceKeys(),
            )

            assertEquals(1, second.duplicateCount)
            assertEquals(0, second.previewJson("r2").optInt("newCount"))

            ledger.recordRun(
                JSONObject()
                    .put("runId", "run-1")
                    .put("status", "completed")
                    .put("failedCount", 0),
            )
            val ledgerText = File(root, "import-ledger.json").readText()
            assertTrue(ledgerText.contains("\"runs\""))
            assertTrue(ledgerText.contains("run-1"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsUnsafeMediaPathsDuringStaging() {
        val root = Files.createTempDirectory("portable-unsafe").toFile()
        try {
            val archive = File(root, "unsafe.zip")
            writeArchive(archive, mediaPath = "../outside.jpg")
            val entry = JournalPortableArchiveParser.scan(
                archive,
                "unsafe.zip",
            ).entries.single()

            val failure = runCatching {
                JournalPortableArchiveParser.materializeAttachments(
                    archive,
                    entry,
                    File(root, "staging"),
                )
            }

            assertTrue(failure.isFailure)
            assertFalse(File(root, "outside.jpg").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun acceptsLegacyV1AndIgnoresUnknownFutureManifestFields() {
        val root = Files.createTempDirectory("portable-legacy").toFile()
        try {
            val archive = File(root, "legacy.zip")
            writeArchive(
                archive,
                format = JournalPortableArchiveParser.LEGACY_FORMAT,
                futureField = true,
            )

            val scan = JournalPortableArchiveParser.scan(
                archive,
                "legacy.zip",
            )

            assertEquals(1, scan.manifestVersion)
            assertEquals(1, scan.entries.size)
            assertTrue(scan.entries.single().raw.has("future_field"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun writeArchive(
        target: File,
        mediaPath: String = "media/entry/photo.jpg",
        format: String = JournalPortableArchiveParser.FORMAT,
        futureField: Boolean = false,
    ) {
        val entry = JSONObject()
            .put("client_entry_id", "source-entry-1")
            .put("kind", "photo")
            .put("body", "Imported note")
            .put("created_at_utc", "2026-12-01T04:00:00Z")
            .put("tags", JSONArray().put("travel"))
            .put("is_private", false)
            .put(
                "attachments",
                JSONArray().put(
                    JSONObject()
                        .put("id", "source-photo-1")
                        .put("file_name", "photo.jpg")
                        .put("mime_type", "image/jpeg"),
                ),
            )
            .put("future_field", "kept")
        val manifest = JSONObject()
            .put("format", format)
            .put("createdAt", "2026-12-06T00:00:00Z")
            .put("entryCount", 1)
            .put("mediaCount", 1)
            .put(
                "media",
                JSONArray().put(
                    JSONObject()
                        .put("entryId", "source-entry-1")
                        .put("attachmentId", "source-photo-1")
                        .put("name", "photo.jpg")
                        .put("mimeType", "image/jpeg")
                        .put("archivePath", mediaPath),
                ),
            )
        if (futureField) {
            manifest.put("futureManifestField", "kept")
            manifest.put(
                "entriesManifest",
                JSONArray().put(
                    JSONObject()
                        .put("sourceEntryId", "future-source")
                        .put("futureRecordField", true),
                ),
            )
        }
        ZipOutputStream(target.outputStream()).use { zip ->
            write(zip, "manifest.json", manifest.toString())
            write(
                zip,
                "entries.json",
                JSONArray().put(entry).toString(),
            )
            write(zip, "entries/0001-note.md", "# Imported note")
            if (!mediaPath.contains("..")) {
                zip.putNextEntry(ZipEntry(mediaPath))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
        }
    }

    private fun write(
        zip: ZipOutputStream,
        name: String,
        value: String,
    ) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}
