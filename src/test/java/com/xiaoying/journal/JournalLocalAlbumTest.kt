package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalLocalAlbumTest {
    @Test
    fun bodyHtmlImageWithoutAttachmentStillBecomesAnAlbumPhoto() {
        val root = Files.createTempDirectory("journal-html-image-album").toFile()
        try {
            val image = root.resolve("html-photo.jpg").apply {
                writeBytes(ByteArray(1024) { (it % 239).toByte() })
            }
            val entry = entry(
                id = "html-image",
                date = "2026-11-30",
                body = "图文随记\n\n![html-photo.jpg](attachment:draft-0)",
                imagePath = "",
                bodyHtml = "<p>图文随记</p>" +
                    "<img src=\"${image.toURI()}\" alt=\"html-photo.jpg\">",
            )
            val album = JournalLocalAlbum.create(
                timeline = JSONObject().put("items", JSONArray().put(entry)),
                startDate = "2026-11-30",
                endDate = "2026-11-30",
                title = "小樱纪念册",
                entryIds = setOf("html-image"),
                targetDirectory = root.resolve("albums"),
            )
            val html = album.readText()

            assertTrue(html.contains("class=\"gallery\""))
            assertTrue(html.contains("data-memory-gallery"))
            assertTrue(html.contains("class=\"gallery-track\""))
            assertTrue(html.contains("data-preview=\"true\""))
            assertTrue(html.contains("scroll-snap-type:x mandatory"))
            assertTrue(html.contains("scroll-snap-stop:always"))
            assertTrue(html.contains("aspect-ratio:4/3"))
            assertTrue(html.contains("object-fit:cover"))
            assertTrue(html.contains("class=\"gallery-page\">1/1</span>"))
            assertTrue(html.contains("track.scrollLeft=0"))
            assertFalse(html.contains("grid-template-columns:repeat(2"))
            assertFalse(html.contains("![html-photo.jpg]"))
            assertTrue(html.contains("图文随记"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun imageOnlySelectedEntryBecomesAPhoneAlbum() {
        val root = Files.createTempDirectory("journal-image-album-test").toFile()
        try {
            val image = root.resolve("only-photo.jpg").apply {
                writeBytes(ByteArray(1024) { (it % 251).toByte() })
            }
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    entry(
                        id = "image-only",
                        date = "2026-11-28",
                        body = "",
                        imagePath = image.absolutePath,
                    ),
                ),
            )

            val album = JournalLocalAlbum.create(
                timeline = timeline,
                startDate = "2026-11-28",
                endDate = "2026-11-28",
                title = "小樱纪念册",
                entryIds = setOf("image-only"),
                targetDirectory = root.resolve("albums"),
            )
            val html = album.readText()

            assertTrue(album.isFile)
            assertTrue(html.contains("class=\"gallery"))
            assertTrue(html.contains("data-preview=\"true\""))
            assertFalse(html.contains(">null<"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun selectedEntriesBecomeAStandalonePhoneAlbum() {
        val root = Files.createTempDirectory("journal-album-test").toFile()
        try {
            val image = root.resolve("photo.jpg").apply {
                writeBytes(ByteArray(2 * 1024 * 1024) { (it % 251).toByte() })
            }
            val timeline = JSONObject().put(
                "items",
                JSONArray()
                    .put(
                        entry(
                            id = "selected",
                            date = "2026-11-25",
                            body = "青岚湖边散步",
                            imagePath = image.absolutePath,
                        ),
                    )
                    .put(
                        entry(
                            id = "other",
                            date = "2026-11-26",
                            body = "未选择的帖子",
                            imagePath = "",
                        ),
                    ),
            )

            val album = JournalLocalAlbum.create(
                timeline = timeline,
                startDate = "2026-11-25",
                endDate = "2026-11-26",
                title = "小樱纪念册",
                entryIds = setOf("selected"),
                targetDirectory = root.resolve("albums"),
            )
            val html = album.readText()

            assertTrue(album.isFile)
            assertTrue(html.contains("青岚湖边散步"))
            assertFalse(html.contains("data:image/jpeg;base64,"))
            assertFalse(html.contains("未选择的帖子"))
            assertTrue(html.contains("viewport-fit=cover"))
            assertTrue(html.length < 100_000)
            val mediaFile = root.resolve("albums")
                .resolve("media")
                .listFiles()
                ?.singleOrNull()
            assertTrue(mediaFile?.isFile == true)
            assertEquals(image.length(), mediaFile?.length())
            assertTrue(html.contains("media/${mediaFile?.name}"))
            assertNotEquals(image.absolutePath, mediaFile?.absolutePath)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun multipleImagesUseOneCenteredSwipePerImage() {
        val root = Files.createTempDirectory("journal-album-carousel").toFile()
        try {
            val first = root.resolve("first.jpg").apply {
                writeBytes(ByteArray(1024) { (it % 229).toByte() })
            }
            val second = root.resolve("second.jpg").apply {
                writeBytes(ByteArray(1024) { (it % 233).toByte() })
            }
            val entry = entry(
                id = "carousel",
                date = "2026-12-06",
                body = "两张照片",
                imagePath = first.absolutePath,
            )
            entry.getJSONArray("attachments").put(
                JSONObject()
                    .put("file_name", "second.jpg")
                    .put("mime_type", "image/jpeg")
                    .put("local_path", second.absolutePath),
            )

            val album = JournalLocalAlbum.create(
                timeline = JSONObject().put(
                    "items",
                    JSONArray().put(entry),
                ),
                startDate = "2026-12-06",
                endDate = "2026-12-06",
                title = "小樱纪念册",
                entryIds = setOf("carousel"),
                targetDirectory = root.resolve("albums"),
            )
            val html = album.readText()

            assertTrue(html.contains("class=\"gallery-page\">1/2</span>"))
            assertTrue(html.contains("class=\"gallery-page\">2/2</span>"))
            assertEquals(2, Regex("class=\"image\"").findAll(html).count())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun entry(
        id: String,
        date: String,
        body: String,
        imagePath: String,
        bodyHtml: String = "",
    ): JSONObject {
        val attachments = JSONArray()
        if (imagePath.isNotBlank()) {
            attachments.put(
                JSONObject()
                    .put("file_name", "photo.jpg")
                    .put("mime_type", "image/jpeg")
                    .put("local_path", imagePath),
            )
        }
        return JSONObject()
            .put("id", id)
            .put("local_date", date)
            .put("created_at_utc", "${date}T05:30:00Z")
            .put("source_device", "phone")
            .put("source_name", "手机")
            .put("body", body)
            .put("body_html", bodyHtml)
            .put("tags", JSONArray().put("生活"))
            .put("attachments", attachments)
    }
}
