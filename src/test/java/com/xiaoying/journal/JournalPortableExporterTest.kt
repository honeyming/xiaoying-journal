package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPortableExporterTest {
    @Test
    fun filtersByEveryRequestedDimension() {
        val timeline = JSONObject().put(
            "items",
            JSONArray()
                .put(entry("a", "2026-12-01", "骑行", "青岚湖", true))
                .put(entry("b", "2026-12-02", "读书", "家里", false))
                .put(entry("c", "2026-12-03", "骑行", "青岚湖", true)),
        )

        val result = JournalPortableExporter.filterEntries(
            timeline,
            JournalPortableExportOptions(
                startDate = "2026-12-01",
                endDate = "2026-12-02",
                tag = "骑行",
                place = "青岚",
                favoriteOnly = true,
                mediaType = "image",
            ),
        )

        assertEquals(1, result.length())
        assertEquals("a", result.getJSONObject(0).getString("id"))
    }

    @Test
    fun writesPortableArchiveWithAllFormatsAndMedia() {
        val root = Files.createTempDirectory("portable-export").toFile()
        val media = File(root, "river.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val entries = JSONArray().put(
            entry("a", "2026-12-01", "骑行", "青岚湖", true),
        )
        val target = File(root, "export.zip")

        val summary = target.outputStream().use { output ->
            JournalPortableExporter.write(
                output,
                entries,
                JournalPortableExportOptions(includeMedia = true),
                attachmentResolver = { media },
            )
        }

        assertEquals(1, summary.getInt("entries"))
        assertEquals(1, summary.getInt("media"))
        assertEquals(2, summary.getInt("manifestVersion"))
        val stem = "0001-" +
            JournalEntryExporter.fileStem(entries.getJSONObject(0))
        ZipFile(target).use { archive ->
            listOf(
                "manifest.json",
                "entries.json",
                "entries.csv",
                "entries/$stem.md",
                "entries/$stem.html",
                "media/$stem/river.jpg",
            ).forEach { name ->
                assertTrue(name, archive.getEntry(name) != null)
            }
            val manifest = JSONObject(
                archive.getInputStream(
                    archive.getEntry("manifest.json"),
                ).bufferedReader().readText(),
            )
            assertEquals(
                JournalPortableExporter.FORMAT,
                manifest.getString("format"),
            )
            assertEquals(2, manifest.getInt("manifestVersion"))
            assertTrue(manifest.getString("archiveId").isNotBlank())
            val record = manifest.getJSONArray("entriesManifest")
                .getJSONObject(0)
            assertEquals("a", record.getString("uid"))
            assertEquals(64, record.getString("sha256").length)
            assertEquals("entries/$stem.md", record.getString("markdownPath"))
            assertEquals("entries/$stem.html", record.getString("htmlPath"))
            val mediaRecord = manifest.getJSONArray("media").getJSONObject(0)
            assertEquals(3L, mediaRecord.getLong("byteSize"))
            assertEquals(64, mediaRecord.getString("sha256").length)
            val markdown = archive.getInputStream(
                archive.getEntry(
                    "entries/$stem.md",
                ),
            ).bufferedReader().readText()
            assertTrue(
                markdown.contains("[river.jpg](../media/$stem/river.jpg)"),
            )
            assertTrue(
                markdown.contains("![river](../media/$stem/river.jpg)"),
            )
            val html = archive.getInputStream(
                archive.getEntry(
                    "entries/$stem.html",
                ),
            ).bufferedReader().readText()
            assertTrue(html.contains("<h1>标题</h1>"))
            assertTrue(html.contains("src=\"../media/$stem/river.jpg\""))
            assertTrue(html.contains("data-journal-theme-css=\"true\""))
            assertTrue(html.contains("data-journal-theme=\"sakura-paper\""))
        }
    }

    private fun entry(
        id: String,
        date: String,
        tag: String,
        place: String,
        favorite: Boolean,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("local_date", date)
        .put("created_at_utc", "${date}T02:00:00Z")
        .put(
            "body",
            if (id == "a") {
                "# 标题\n\n正文 a\n\n![river](attachment:m1)"
            } else {
                "# 标题\n\n正文 $id"
            },
        )
        .put(
            "body_html",
            if (id == "a") {
                """
                    <h1>标题</h1>
                    <p>正文 a</p>
                    <img data-attachment-id="m1"
                         src="content://private/river.jpg">
                    <style data-journal-theme-css="true">
                      .journal-document p { color: #342f30; }
                    </style>
                """.trimIndent()
            } else {
                ""
            },
        )
        .put("theme_id", "sakura-paper")
        .put("place_name", place)
        .put("tags", JSONArray().put(tag))
        .put("is_favorite", favorite)
        .put("is_pinned", false)
        .put(
            "attachments",
            if (id == "a") {
                JSONArray().put(
                    JSONObject()
                        .put("id", "m1")
                        .put("file_name", "river.jpg")
                        .put("mime_type", "image/jpeg"),
                )
            } else {
                JSONArray()
            },
        )
}
