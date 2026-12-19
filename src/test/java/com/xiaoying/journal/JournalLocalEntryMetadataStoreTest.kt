package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class JournalLocalEntryMetadataStoreTest {
    @Test
    fun bodyHtmlIsAppliedToTimelineAndCanBeCleared() {
        val root = Files.createTempDirectory("journal-html-test").toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )
            store.setBodyHtml(
                "entry-1",
                "client-1",
                "<p>Hello <strong>world</strong></p>",
            )

            store.apply(timeline)

            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(
                "<p>Hello <strong>world</strong></p>",
                entry.getString("body_html"),
            )

            store.clearBodyHtml("entry-1", "client-1")
            store.apply(timeline)

            assertFalse(entry.has("body_html"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bodyHtmlIsMergedFromBackup() {
        val root = Files.createTempDirectory("journal-html-merge-test").toFile()
        try {
            val source = root.resolve("source.json")
            JournalLocalEntryMetadataStore(source).setBodyHtml(
                "entry-1",
                "client-1",
                "<p>Restored</p>",
            )
            val target = JournalLocalEntryMetadataStore(
                root.resolve("target.json"),
            )

            target.mergeFrom(source)

            val timeline = target.apply(
                JSONObject().put(
                    "items",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "entry-1")
                            .put("client_entry_id", "client-1"),
                    ),
                ),
            )
            assertEquals(
                "<p>Restored</p>",
                timeline.getJSONArray("items")
                    .getJSONObject(0)
                    .getString("body_html"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun stableClientMetadataWinsOverAStaleEntryIdCopy() {
        val root = Files.createTempDirectory("journal-client-metadata-test").toFile()
        try {
            val file = root.resolve("entry-metadata.json")
            file.writeText(
                JSONObject()
                    .put(
                        "client-1",
                        JSONObject()
                            .put("body_html", "<div>Template</div>")
                            .put("theme_id", "fused-journal"),
                    )
                    .put(
                        "entry-1",
                        JSONObject()
                            .put("body_html", "<p>Flattened</p>")
                            .put("theme_id", "plain"),
                    )
                    .toString(),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )
            val entry = JournalLocalEntryMetadataStore(file)
                .apply(timeline)
                .getJSONArray("items")
                .getJSONObject(0)

            assertEquals("<div>Template</div>", entry.getString("body_html"))
            assertEquals("fused-journal", entry.getString("theme_id"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun standaloneHighlightIsAppliedAndMergedFromBackup() {
        val root = Files.createTempDirectory("journal-highlight-test").toFile()
        try {
            val source = root.resolve("source.json")
            val sourceStore = JournalLocalEntryMetadataStore(source)
            sourceStore.setHighlight(
                "entry-1",
                "client-1",
                JSONObject()
                    .put("text", "青岚湖")
                    .put("start", 0)
                    .put("end", 3),
            )
            val target = JournalLocalEntryMetadataStore(
                root.resolve("target.json"),
            )
            target.mergeFrom(source)
            val timeline = target.apply(
                JSONObject().put(
                    "items",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "entry-1")
                            .put("client_entry_id", "client-1"),
                    ),
                ),
            )

            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(
                "青岚湖",
                entry.getString("highlight_selection_text"),
            )
            assertEquals(0, entry.getInt("highlight_selection_start"))
            assertEquals(3, entry.getInt("highlight_selection_end"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun themeIdIsAppliedToTimeline() {
        val root = Files.createTempDirectory("journal-theme-test").toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )
            store.setThemeId("entry-1", "client-1", "quiet-rose")

            store.apply(timeline)

            assertEquals(
                "quiet-rose",
                timeline.getJSONArray("items")
                    .getJSONObject(0)
                    .getString("theme_id"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun localAttachmentsAreMergedIntoAnExistingPost() {
        val root = Files.createTempDirectory(
            "journal-local-attachments-test",
        ).toFile()
        try {
            val source = root.resolve("source.json")
            val sourceStore = JournalLocalEntryMetadataStore(source)
            sourceStore.setLocalAttachments(
                "entry-1",
                "client-1",
                JSONArray().put(
                    JSONObject()
                        .put("id", "local-client-1-1")
                        .put("file_name", "added.jpg")
                        .put("mime_type", "image/jpeg")
                        .put(
                            "local_path",
                            "/data/user/0/app/files/added.jpg",
                        )
                        .put("local_only", true),
                ),
            )
            val target = JournalLocalEntryMetadataStore(
                root.resolve("target.json"),
            )
            target.mergeFrom(source)
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1")
                        .put(
                            "attachments",
                            JSONArray().put(
                                JSONObject()
                                    .put("id", "server-photo")
                                    .put("file_name", "original.jpg"),
                            ),
                        ),
                ),
            )

            target.apply(timeline)
            target.apply(timeline)

            val attachments = timeline.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
            assertEquals(2, attachments.length())
            assertEquals("server-photo", attachments.getJSONObject(0)
                .getString("id"))
            assertEquals(
                "local-client-1-1",
                attachments.getJSONObject(1).getString("id"),
            )
            assertEquals(
                "added.jpg",
                attachments.getJSONObject(1).getString("file_name"),
            )

            target.removeLocalAttachments(
                "entry-1",
                "client-1",
                setOf("local-client-1-1"),
            )
            target.apply(timeline)

            assertEquals(
                1,
                timeline.getJSONArray("items")
                    .getJSONObject(0)
                    .getJSONArray("attachments")
                    .length(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun localOnlyAttachmentsBecomePublishedBindingCandidates() {
        val root = Files.createTempDirectory(
            "journal-local-attachment-bind-test",
        ).toFile()
        try {
            val media = root.resolve("added.jpg")
            media.writeBytes(byteArrayOf(1, 2, 3, 4))
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            store.setLocalAttachments(
                "entry-1",
                "client-1",
                JSONArray().put(
                    JSONObject()
                        .put("id", "local-client-1-2")
                        .put("file_name", "added.jpg")
                        .put("mime_type", "image/jpeg")
                        .put("local_path", media.absolutePath)
                        .put("byte_size", 4)
                        .put("local_only", true),
                ),
            )

            val candidates = store.localAttachmentBindingCandidates()

            assertEquals(1, candidates.size)
            val candidate = candidates.single()
            assertEquals("client-1", candidate.key)
            assertEquals("entry-1", candidate.entryId)
            assertEquals("client-1", candidate.clientEntryId)
            assertEquals(
                "local-client-1-2",
                candidate.files.single().attachmentId,
            )
            assertEquals(
                media.absolutePath,
                candidate.files.single().file.path,
            )

            store.removeLocalAttachments(
                "entry-1",
                "client-1",
                setOf("local-client-1-2"),
            )
            assertEquals(
                0,
                store.localAttachmentBindingCandidates().size,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removedServerAttachmentIsHiddenFromTimelineUntilRefresh() {
        val root = Files.createTempDirectory(
            "journal-removed-attachment-test",
        ).toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1")
                        .put(
                            "attachments",
                            JSONArray()
                                .put(
                                    JSONObject()
                                        .put("id", "photo-1")
                                        .put("file_name", "one.jpg"),
                                )
                                .put(
                                    JSONObject()
                                        .put("id", "photo-2")
                                        .put("file_name", "two.jpg"),
                                ),
                        ),
                ),
            )

            store.removeAttachments(
                "entry-1",
                "client-1",
                setOf("photo-1"),
            )
            store.apply(timeline)

            val attachments = timeline.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
            assertEquals(1, attachments.length())
            assertEquals(
                "photo-2",
                attachments.getJSONObject(0).getString("id"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removedLocalAttachmentRemainsHiddenAfterServerBinding() {
        val root = Files.createTempDirectory(
            "journal-removed-local-binding-test",
        ).toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            store.setLocalAttachments(
                "entry-1",
                "client-1",
                JSONArray().put(
                    JSONObject()
                        .put("id", "local-client-1-0")
                        .put("file_name", "one.jpg")
                        .put("sha256", "same-content-hash"),
                ),
            )
            store.removeAttachments(
                "entry-1",
                "client-1",
                setOf("local-client-1-0"),
            )
            store.recordAttachmentAliases(
                "entry-1",
                "client-1",
                mapOf("local-client-1-0" to "server-photo"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1")
                        .put(
                            "attachments",
                            JSONArray()
                                .put(
                                    JSONObject()
                                        .put("id", "server-photo")
                                        .put("sha256", "same-content-hash"),
                                )
                                .put(
                                    JSONObject()
                                        .put("id", "another-photo")
                                        .put("sha256", "same-content-hash"),
                                ),
                        ),
                ),
            )

            store.apply(timeline)

            val attachments = timeline.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
            assertEquals(1, attachments.length())
            assertEquals(
                "another-photo",
                attachments.getJSONObject(0).getString("id"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun recordedAliasExpandsLaterLocalAttachmentDeletion() {
        val root = Files.createTempDirectory(
            "journal-removed-aliased-attachment-test",
        ).toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            store.setLocalAttachments(
                "entry-1",
                "client-1",
                JSONArray().put(
                    JSONObject().put("id", "local-client-1-0"),
                ),
            )
            store.recordAttachmentAliases(
                "entry-1",
                "client-1",
                mapOf("local-client-1-0" to "server-photo"),
            )
            store.removeAttachments(
                "entry-1",
                "client-1",
                setOf("local-client-1-0"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1")
                        .put(
                            "attachments",
                            JSONArray().put(
                                JSONObject().put("id", "server-photo"),
                            ),
                        ),
                ),
            )

            store.apply(timeline)

            assertEquals(
                0,
                timeline.getJSONArray("items")
                    .getJSONObject(0)
                    .getJSONArray("attachments")
                    .length(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun coverIsAppliedMergedAndCanBeCleared() {
        val root = Files.createTempDirectory("journal-cover-test").toFile()
        try {
            val source = root.resolve("source.json")
            val sourceStore = JournalLocalEntryMetadataStore(source)
            sourceStore.setCover(
                "entry-1",
                "client-1",
                "attachment-cover",
            )
            val target = JournalLocalEntryMetadataStore(
                root.resolve("target.json"),
            )
            target.mergeFrom(source)
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )

            target.apply(timeline)

            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(
                "attachment-cover",
                entry.getString("journal_cover_attachment_id"),
            )

            target.setCover("entry-1", "client-1", "")
            target.apply(timeline)

            assertFalse(entry.has("journal_cover_attachment_id"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun localPlaceOverridesTimelineAndCanBeCleared() {
        val root = Files.createTempDirectory("journal-place-test").toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("entry-metadata.json"),
            )
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "local-client-1")
                        .put("client_entry_id", "client-1")
                        .put("body", "青岚湖边"),
                ),
            )
            store.setPlace(
                entryId = "local-client-1",
                clientEntryId = "client-1",
                place = JSONObject()
                    .put("place_name", "青岚湖")
                    .put("country", "中国")
                    .put("region", "北京市")
                    .put("city", "北京市")
                    .put("address", "通州区")
                    .put("latitude", 39.952409)
                    .put("longitude", 116.767406)
                    .put("source", "amap")
                    .put("selection_text", "青岚湖")
                    .put("selection_start", 0)
                    .put("selection_end", 3),
            )

            store.apply(timeline)

            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals("青岚湖", entry.getString("place_name"))
            assertEquals(39.952409, entry.getDouble("place_latitude"), 0.000001)
            assertEquals("青岚湖", entry.getString("place_selection_text"))
            assertEquals(0, entry.getInt("place_selection_start"))
            assertEquals(3, entry.getInt("place_selection_end"))
            val upload = store.placeFor("local-client-1", "client-1")
            assertEquals("青岚湖", upload?.getString("place_name"))
            assertEquals(39.952409, upload?.getDouble("latitude") ?: 0.0, 0.000001)
            assertEquals("青岚湖", upload?.getString("selection_text"))
            assertEquals(0, upload?.getInt("selection_start"))
            assertEquals(3, upload?.getInt("selection_end"))

            store.clearPlace("local-client-1", "client-1")
            store.apply(timeline)

            assertFalse(entry.has("place_name"))
            assertFalse(entry.has("place_selection_text"))
            assertFalse(entry.has("place_selection_start"))
            assertFalse(entry.has("place_selection_end"))
            assertEquals(null, store.placeFor("local-client-1", "client-1"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aiOffIsAppliedRestoredAndMergedByNewestToggle() {
        val root = Files.createTempDirectory("journal-ai-off-test").toFile()
        try {
            val sourceFile = root.resolve("source.json")
            val targetFile = root.resolve("target.json")
            val timeline = JSONObject().put(
                "items",
                JSONArray().put(
                    JSONObject()
                        .put("id", "entry-1")
                        .put("client_entry_id", "client-1"),
                ),
            )
            val source = JournalLocalEntryMetadataStore(sourceFile)
            source.setAiExcluded("entry-1", "client-1", false)
            source.apply(timeline)
            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(false, entry.getBoolean("ai_excluded"))
            assertEquals(false, source.aiExcludedFor("entry-1", "client-1"))

            val target = JournalLocalEntryMetadataStore(targetFile)
            target.setAiExcluded("entry-1", "client-1", false)
            Thread.sleep(2)
            source.setAiExcluded("entry-1", "client-1", true)
            target.mergeFrom(sourceFile)
            val merged = target.apply(timeline)
                .getJSONArray("items").getJSONObject(0)
            assertEquals(true, merged.getBoolean("ai_excluded"))

            source.setAiExcluded("entry-1", "client-1", false)
            Thread.sleep(2)
            target.mergeFrom(sourceFile)
            val restored = target.apply(timeline)
                .getJSONArray("items").getJSONObject(0)
            assertEquals(false, restored.getBoolean("ai_excluded"))
        } finally {
            root.deleteRecursively()
        }
    }
}
