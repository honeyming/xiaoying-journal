package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalSearchIndexStoreTest {
    @Test
    fun appliesOnlyIndexTextForTheCurrentFileIdentity() {
        val file = File.createTempFile("journal-search-index", ".json")
        file.deleteOnExit()
        val store = JournalSearchIndexStore(file)
        store.put(
            attachmentId = "attachment-1",
            fileName = "report.pdf",
            byteSize = 123L,
            text = "影像报告显示恢复良好",
            source = "pdf-ocr",
        )
        val current = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "entry-1")
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "attachment-1")
                                .put("file_name", "report.pdf")
                                .put("byte_size", 123),
                        ),
                    ),
            ),
        )

        val indexed = store.apply(JSONObject(current.toString()))
        val attachment = indexed
            .getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)

        assertEquals("影像报告显示恢复良好", attachment.getString("extracted_text"))
        assertEquals("pdf-ocr", attachment.getString("extracted_source"))

        val changed = JSONObject(current.toString())
        changed.getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)
            .put("byte_size", 999)
        val changedAttachment = store.apply(changed)
            .getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)

        assertNull(changedAttachment.optString("extracted_text").takeIf(String::isNotBlank))
    }

    @Test
    fun appliesTextWhenPendingAttachmentSizeIsUnknown() {
        val file = File.createTempFile("journal-search-index", ".json")
        file.deleteOnExit()
        val store = JournalSearchIndexStore(file)
        store.put(
            attachmentId = "attachment-local",
            fileName = "local-image.png",
            byteSize = 456L,
            text = "本机 OCR 文本",
            source = "image-ocr",
        )
        val pending = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "local-entry")
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "attachment-local")
                                .put("file_name", "local-image.png"),
                        ),
                    ),
            ),
        )

        val attachment = store.apply(pending)
            .getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)

        assertEquals("本机 OCR 文本", attachment.getString("extracted_text"))
        assertEquals("image-ocr", attachment.getString("extracted_source"))
    }
}
