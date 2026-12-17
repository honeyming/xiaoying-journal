package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalExternalImportParserTest {
    @Test
    fun parsesMarkdownFrontMatterWithoutLeakingItIntoThePost() {
        val root = Files.createTempDirectory("markdown-import").toFile()
        try {
            val source = File(root, "river.md")
            source.writeText(
                """
                ---
                id: river-note
                date: 2026-12-02
                tags: morning, ride
                ---
                # River morning

                Quiet road and cold air.
                """.trimIndent(),
            )

            val scan = JournalExternalImportParser.scanFile(
                source,
                source.name,
            )
            val entry = scan.entries.single()

            assertEquals("river-note", entry.sourceId)
            assertTrue(entry.tags.contains("morning"))
            assertTrue(entry.tags.contains("ride"))
            assertTrue(entry.body.startsWith("# River morning"))
            assertFalse(entry.body.contains("id: river-note"))
            assertEquals("2026-12-02", entry.localDateForTest())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun parsesDayOneJsonAndCountsPackageOnlyMedia() {
        val root = Files.createTempDirectory("day-one-import").toFile()
        try {
            val source = File(root, "Journal.json")
            source.writeText(
                JSONObject()
                    .put(
                        "entries",
                        JSONArray().put(
                            JSONObject()
                                .put("uuid", "day-one-1")
                                .put("creationDate", "2026-12-03T04:05:06Z")
                                .put("text", "A Day One entry")
                                .put("tags", JSONArray().put("journal"))
                                .put(
                                    "photos",
                                    JSONArray().put(
                                        JSONObject().put("md5", "photo-1"),
                                    ),
                                ),
                        ),
                    )
                    .toString(),
            )

            val scan = JournalExternalImportParser.scanFile(
                source,
                source.name,
            )
            val entry = scan.entries.single()

            assertEquals("day-one-1", entry.sourceId)
            assertEquals("A Day One entry", entry.body)
            assertEquals(1, scan.unknownFileCount)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun scansMarkdownFilesInsideAnExternalZip() {
        val root = Files.createTempDirectory("markdown-zip-import").toFile()
        try {
            val source = File(root, "storypad.zip")
            ZipOutputStream(source.outputStream()).use { zip ->
                write(zip, "notes/one.md", "# One\n\nFirst note")
                write(zip, "notes/two.html", "<p>Second note</p>")
                write(zip, "preview.png", "not-an-image")
            }

            val scan = JournalExternalImportParser.scanZip(
                source,
                source.name,
            )

            assertEquals(2, scan.entries.size)
            assertTrue(scan.entries.any { it.body == "# One\n\nFirst note" })
            assertTrue(scan.entries.any { it.body == "Second note" })
            assertEquals(1, scan.unknownFileCount)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mapsDayOnePhotosAndMarkdownImagesBackToTheirEntries() {
        val root = Files.createTempDirectory("media-zip-import").toFile()
        try {
            val dayOne = File(root, "day-one.zip")
            ZipOutputStream(dayOne.outputStream()).use { zip ->
                write(
                    zip,
                    "Journal.json",
                    JSONObject()
                        .put(
                            "entries",
                            JSONArray().put(
                                JSONObject()
                                    .put("uuid", "day-one-photo")
                                    .put(
                                        "creationDate",
                                        "2026-12-04T05:06:07Z",
                                    )
                                    .put(
                                        "text",
                                        "![photo](photos/photo-1.jpg)",
                                    )
                                    .put(
                                        "photos",
                                        JSONArray().put(
                                            JSONObject()
                                                .put("md5", "photo-1")
                                                .put("type", "jpg")
                                                .put(
                                                    "filename",
                                                    "photo-1.jpg",
                                                ),
                                        ),
                                    ),
                            ),
                        )
                        .toString(),
                )
                writeBytes(zip, "photos/photo-1.jpg", byteArrayOf(1, 2, 3))
            }

            val dayOneScan = JournalExternalImportParser.scanZip(
                dayOne,
                dayOne.name,
            )
            val dayOneEntry = dayOneScan.entries.single()

            assertEquals(1, dayOneScan.mediaCount)
            assertEquals(0, dayOneScan.unknownFileCount)
            assertEquals(
                "photos/photo-1.jpg",
                dayOneEntry.attachments.single().archivePath,
            )
            assertTrue(
                dayOneEntry.body.contains("attachment:"),
            )

            val markdown = File(root, "storypad.zip")
            ZipOutputStream(markdown.outputStream()).use { zip ->
                write(
                    zip,
                    "notes/one.md",
                    "# Morning\n\n![View](images/sunrise.jpg)",
                )
                writeBytes(
                    zip,
                    "notes/images/sunrise.jpg",
                    byteArrayOf(4, 5, 6),
                )
            }

            val markdownEntry = JournalExternalImportParser.scanZip(
                markdown,
                markdown.name,
            ).entries.single()

            assertEquals(1, markdownEntry.attachments.size)
            assertTrue(markdownEntry.body.contains("attachment:"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun parsesJournivMomentsEntriesAndMedia() {
        val root = Files.createTempDirectory("journiv-import").toFile()
        try {
            val source = File(root, "journiv.zip")
            val moments = JSONArray()
                .put(
                    JSONObject()
                        .put("external_id", "moment-1")
                        .put("logged_at", "2026-12-05T06:07:08Z")
                        .put("logged_timezone", "Asia/Shanghai")
                        .put(
                            "entry",
                            JSONObject()
                                .put("external_id", "entry-1")
                                .put("title", "Journiv morning")
                                .put(
                                    "content_plain_text",
                                    "A native Journiv entry.",
                                ),
                        )
                        .put(
                            "media",
                            JSONArray().put(
                                JSONObject()
                                    .put("filename", "photo.jpg")
                                    .put(
                                        "file_path",
                                        "moment-1/photo.jpg",
                                    )
                                    .put("media_type", "image")
                                    .put("mime_type", "image/jpeg"),
                            ),
                        ),
                )
                .put(
                    JSONObject()
                        .put("external_id", "moment-2")
                        .put("logged_at", "2026-12-06T06:07:08Z")
                        .put(
                            "entry",
                            JSONObject()
                                .put("external_id", "entry-2")
                                .put("title", "Rich only")
                                .put(
                                    "content_delta",
                                    JSONArray().put(
                                        JSONObject().put("insert", "Hi"),
                                    ),
                                ),
                        ),
                )
            ZipOutputStream(source.outputStream()).use { zip ->
                write(
                    zip,
                    "data.json",
                    JSONObject()
                        .put("export_version", "1.0")
                        .put("moments", moments)
                        .toString(),
                )
                writeBytes(
                    zip,
                    "media/moment-1/photo.jpg",
                    byteArrayOf(7, 8, 9),
                )
            }

            val scan = JournalExternalImportParser.scanZip(
                source,
                source.name,
            )

            assertEquals(2, scan.entries.size)
            assertEquals(1, scan.mediaCount)
            assertEquals(0, scan.unknownFileCount)
            val first = scan.entries.first {
                it.sourceId == "entry-1"
            }
            assertTrue(first.body.startsWith("# Journiv morning"))
            assertTrue(first.body.contains("A native Journiv entry."))
            assertEquals(
                "media/moment-1/photo.jpg",
                first.attachments.single().archivePath,
            )
            val richOnly = scan.entries.first {
                it.sourceId == "entry-2"
            }
            assertTrue(richOnly.body.contains("preserved in source record"))
        } finally {
            root.deleteRecursively()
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

    private fun writeBytes(
        zip: ZipOutputStream,
        name: String,
        value: ByteArray,
    ) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value)
        zip.closeEntry()
    }

    private fun JournalPortableEntry.localDateForTest(): String =
        Instant.parse(createdAt)
            .atZone(java.time.ZoneId.of("Asia/Shanghai"))
            .toLocalDate()
            .toString()
}
