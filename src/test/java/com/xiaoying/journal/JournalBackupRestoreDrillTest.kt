package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalBackupRestoreDrillTest {
    @Test
    fun exportsAndRestoresRichPostMediaMetadataAndIsIdempotent() {
        val root = Files.createTempDirectory("journal-restore-drill")
            .toFile()
        val photo = File(root, "river.jpg").apply {
            writeBytes("restore-drill-photo".toByteArray())
        }
        val entries = JSONArray()
            .put(
                JSONObject()
                    .put("id", "entry-rich")
                    .put("client_entry_id", "restore-rich")
                    .put("local_date", "2026-12-14")
                    .put("created_at_utc", "2026-12-14T08:30:00Z")
                    .put("kind", "mixed")
                    .put(
                        "body",
                        "河岸边的风很轻。\n\n![](attachment:photo-1)",
                    )
                    .put(
                        "body_html",
                        "<p><strong>河岸边的风很轻。</strong></p>",
                    )
                    .put("theme_id", "fused-journal")
                    .put("tags", JSONArray().put("旅行").put("骑行"))
                    .put("is_favorite", true)
                    .put("journal_mood", 4)
                    .put(
                        "journal_weather",
                        JSONObject()
                            .put("conditionText", "晴")
                            .put("temperatureMinC", -3)
                            .put("temperatureMaxC", 6),
                    )
                    .put("place_name", "青岚湖")
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "photo-1")
                                .put("file_name", "river.jpg")
                                .put("mime_type", "image/jpeg")
                                .put("local_path", photo.absolutePath)
                                .put("local_only", true),
                        ),
                    ),
            )
            .put(
                JSONObject()
                    .put("id", "entry-text")
                    .put("client_entry_id", "restore-text")
                    .put("local_date", "2026-12-13")
                    .put("created_at_utc", "2026-12-13T10:00:00Z")
                    .put("kind", "text")
                    .put("body", "第二条纯文字记录")
                    .put("tags", JSONArray().put("日常")),
            )
        val archive = File(root, "journal-backup.zip")
        archive.outputStream().use { output ->
            JournalPortableExporter.write(
                output = output,
                entries = entries,
                options = JournalPortableExportOptions(),
                attachmentResolver = { attachment ->
                    if (attachment.optString("id") == "photo-1") photo
                    else null
                },
            )
        }

        val scan = JournalPortableArchiveParser.scan(
            archive = archive,
            sourceName = archive.name,
        )

        assertEquals(2, scan.entries.size)
        assertEquals(1, scan.mediaCount)
        assertEquals(0, scan.duplicateCount)
        assertEquals(2, scan.manifestVersion)
        ZipFile(archive).use { zip ->
            assertNotNull(zip.getEntry("entries.csv"))
            assertNotNull(zip.getEntry("manifest.json"))
            assertNotNull(zip.getEntry("entries.json"))
        }

        val rich = scan.entries.first {
            it.sourceId == "restore-rich"
        }
        assertEquals("fused-journal", rich.themeId)
        assertEquals(4, rich.raw.getInt("journal_mood"))
        assertEquals(
            "晴",
            rich.raw.getJSONObject("journal_weather")
                .getString("conditionText"),
        )
        assertTrue(rich.bodyHtml.contains("<strong>"))
        assertEquals(1, rich.attachments.size)

        val restored = JournalPortableArchiveParser.materializeAttachments(
            archive = archive,
            entry = rich,
            destination = File(root, "restored-media"),
        )

        assertEquals(1, restored.size)
        assertArrayEquals(
            photo.readBytes(),
            File(restored.single().path).readBytes(),
        )
        assertEquals("river.jpg", restored.single().name)
        assertEquals("image/jpeg", restored.single().mimeType)

        val repeated = JournalPortableArchiveParser.scan(
            archive = archive,
            sourceName = archive.name,
            knownSourceKeys = scan.entries.mapTo(mutableSetOf()) {
                it.sourceKey
            },
        )
        assertEquals(2, repeated.duplicateCount)
    }
}
