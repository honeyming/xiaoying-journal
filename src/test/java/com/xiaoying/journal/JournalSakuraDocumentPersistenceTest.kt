package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSakuraDocumentPersistenceTest {
    @Test
    fun metadataStoreAppliesMergesAndClearsTheCanonicalDocument() {
        val root = Files.createTempDirectory("sakura-document-meta")
            .toFile()
        try {
            val targetFile = root.resolve("target.json")
            val target = JournalLocalEntryMetadataStore(targetFile)
            target.setBodyDocument(
                "entry-1",
                "client-1",
                document("block-a"),
            )
            val timeline = timeline()
            target.apply(timeline)
            assertEquals(
                "block-a",
                timeline.getJSONArray("items")
                    .getJSONObject(0)
                    .getJSONObject("body_document")
                    .getJSONObject("content")
                    .getJSONArray("content")
                    .getJSONObject(0)
                    .getJSONObject("attrs")
                    .getString("blockId"),
            )

            Thread.sleep(3)
            val sourceFile = root.resolve("source.json")
            val source = JournalLocalEntryMetadataStore(sourceFile)
            source.setBodyDocument(
                "entry-1",
                "client-1",
                document("block-newer"),
            )
            target.mergeFrom(sourceFile)
            assertEquals(
                "block-newer",
                target.bodyDocumentFor("entry-1", "client-1")!!
                    .getJSONObject("content")
                    .getJSONArray("content")
                    .getJSONObject(0)
                    .getJSONObject("attrs")
                    .getString("blockId"),
            )

            Thread.sleep(3)
            source.clearBodyDocument("entry-1", "client-1")
            target.mergeFrom(sourceFile)
            assertNull(target.bodyDocumentFor("entry-1", "client-1"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bodyHtmlOnlyUpdateInvalidatesAStaleDocument() {
        val root = Files.createTempDirectory("sakura-document-invalidate")
            .toFile()
        try {
            val store = JournalLocalEntryMetadataStore(
                root.resolve("metadata.json"),
            )
            store.setBodyDocument(
                "entry-1",
                "client-1",
                document("stale-document"),
            )
            store.setBodyHtml(
                "entry-1",
                "client-1",
                "<p>Changed outside the document editor</p>",
            )
            assertNull(store.bodyDocumentFor("entry-1", "client-1"))

            val timeline = store.apply(timeline())
            val entry = timeline.getJSONArray("items").getJSONObject(0)
            assertEquals(
                "<p>Changed outside the document editor</p>",
                entry.getString("body_html"),
            )
            assertFalse(entry.has("body_document"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun editorDraftRoundTripKeepsCanonicalDocument() {
        val file = File.createTempFile("sakura-doc-draft", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalEditorDraftStore(file)
        store.save(
            draftId = "draft-1",
            entryId = "entry-1",
            body = "Body",
            tags = emptyList(),
            expectedRevision = "rev",
            mode = "edit",
            draftFilesJson = "[]",
            html = "<p>Body</p>",
            bodyDocument = document("draft-block"),
        )
        val loaded = JournalEditorDraftStore(file).load("draft-1")
        assertNotNull(loaded?.optJSONObject("document"))
        assertEquals(
            "draft-block",
            loaded!!.getJSONObject("document")
                .getJSONObject("content")
                .getJSONArray("content")
                .getJSONObject(0)
                .getJSONObject("attrs")
                .getString("blockId"),
        )
    }

    @Test
    fun peerSyncPreservesCanonicalDocumentWithoutChangingLegacyRecords() {
        val entry = JSONObject()
            .put("id", "entry-1")
            .put("client_entry_id", "client-1")
            .put("body", "Body")
            .put("body_html", "<p>Body</p>")
            .put("body_document", document("peer-block"))
            .put("updated_at_utc", "2026-12-18T00:00:00Z")
        val payload = JSONObject().put(
            "items",
            JSONArray().put(entry),
        )
        val records = JournalPeerRecordBuilder.fromTimeline(payload)
        val record = records.first {
            it.entityType == JournalPeerSyncKeys.ENTRY
        }
        assertEquals(
            "peer-block",
            record.facets[JournalPeerFacets.CONTENT]!!
                .data.getJSONObject("body_document")
                .getJSONObject("content")
                .getJSONArray("content")
                .getJSONObject(0)
                .getJSONObject("attrs")
                .getString("blockId"),
        )
        val projected = JournalPeerSyncProjection.timelinePayload(records)
        assertEquals(
            "xiaoying.sakura-document",
            projected.getJSONArray("items")
                .getJSONObject(0)
                .getJSONObject("body_document")
                .getString("schema"),
        )

        val legacyRecord = journalPeerFacets(
            record,
            JSONObject().put("body", "legacy"),
        )
        assertFalse(
            legacyRecord.facets[JournalPeerFacets.CONTENT]!!
                .data.has("body_document"),
        )
    }

    @Test
    fun saveReceiptRejectsDocumentMismatch() {
        val expected = document("receipt-block")
        val matched = JournalEntrySaveReceipt.build(
            expectedBody = "Body",
            expectedHtml = "<p>Body</p>",
            expectedThemeId = "plain",
            storedBody = "Body",
            storedHtml = "<p>Body</p>",
            storedThemeId = "plain",
            mode = "saved-on-phone",
            expectedDocumentJson = expected.toString(),
            storedDocumentJson = expected.toString(),
        )
        assertTrue(matched.getBoolean("documentMatches"))
        assertTrue(matched.getBoolean("verified"))
        assertTrue(matched.getString("documentDigest").isNotBlank())

        val changed = JournalEntrySaveReceipt.build(
            expectedBody = "Body",
            expectedHtml = "<p>Body</p>",
            expectedThemeId = "plain",
            storedBody = "Body",
            storedHtml = "<p>Body</p>",
            storedThemeId = "plain",
            mode = "saved-on-phone",
            expectedDocumentJson = expected.toString(),
            storedDocumentJson = document("other-block").toString(),
        )
        assertFalse(changed.getBoolean("documentMatches"))
        assertFalse(changed.getBoolean("verified"))
    }

    private fun journalPeerFacets(
        source: JournalPeerRecord,
        content: JSONObject,
    ): JournalPeerRecord = source.copy(
        facets = mapOf(
            JournalPeerFacets.CONTENT to JournalPeerFacets.of(
                content,
                source.updatedAtUtc,
            ),
        ),
    )

    private fun timeline(): JSONObject = JSONObject().put(
        "items",
        JSONArray().put(
            JSONObject()
                .put("id", "entry-1")
                .put("client_entry_id", "client-1"),
        ),
    )

    private fun document(blockId: String): JSONObject =
        JSONObject()
            .put("schema", "xiaoying.sakura-document")
            .put("version", 1)
            .put(
                "content",
                JSONObject()
                    .put("type", "doc")
                    .put(
                        "content",
                        JSONArray().put(
                            JSONObject()
                                .put("type", "paragraph")
                                .put(
                                    "attrs",
                                    JSONObject()
                                        .put("blockId", blockId),
                                ),
                        ),
                    ),
            )
}
