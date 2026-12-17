package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDeletePolicyTest {
    @Test
    fun deletingTheOnlyPhotoDeletesTheWholeEntry() {
        val entry = entry(
            attachments = JSONArray().put(
                JSONObject()
                    .put("id", "photo-1")
                    .put("mime_type", "image/jpeg"),
            ),
        )

        assertTrue(JournalDeletePolicy.deletesWholeEntry(entry, "photo-1"))
    }

    @Test
    fun multiplePhotosKeepTheEntry() {
        val entry = entry(
            attachments = JSONArray()
                .put(JSONObject().put("id", "photo-1").put("mime_type", "image/jpeg"))
                .put(JSONObject().put("id", "photo-2").put("mime_type", "image/jpeg")),
        )

        assertFalse(JournalDeletePolicy.deletesWholeEntry(entry, "photo-1"))
    }

    @Test
    fun singlePhotoKeepsAnEntryWithText() {
        val entry = entry(
            body = "傍晚的河边",
            attachments = JSONArray().put(
                JSONObject()
                    .put("id", "photo-1")
                    .put("mime_type", "image/jpeg"),
            ),
        )

        assertFalse(JournalDeletePolicy.deletesWholeEntry(entry, "photo-1"))
    }

    @Test
    fun singlePhotoKeepsAnEntryWithHtmlText() {
        val entry = entry(
            bodyHtml = "<section><h1>青岚湖</h1><p>骑摩托出门。</p></section>",
            attachments = JSONArray().put(
                JSONObject()
                    .put("id", "photo-1")
                    .put("mime_type", "image/jpeg"),
            ),
        )

        assertFalse(JournalDeletePolicy.deletesWholeEntry(entry, "photo-1"))
    }

    @Test
    fun imageOnlyHtmlStillDeletesTheWholeEntry() {
        val entry = entry(
            bodyHtml = "<figure><img src=\"photo.jpg\"></figure>",
            attachments = JSONArray().put(
                JSONObject()
                    .put("id", "photo-1")
                    .put("mime_type", "image/jpeg"),
            ),
        )

        assertTrue(JournalDeletePolicy.deletesWholeEntry(entry, "photo-1"))
    }

    @Test
    fun deletingTheOnlyAudioOrVideoAlsoDeletesTheEntry() {
        val audio = entry(
            attachments = JSONArray().put(
                JSONObject().put("id", "audio-1").put("mime_type", "audio/mp4"),
            ),
        )
        val video = entry(
            attachments = JSONArray().put(
                JSONObject().put("id", "video-1").put("mime_type", "video/mp4"),
            ),
        )

        assertTrue(JournalDeletePolicy.deletesWholeEntry(audio, "audio-1"))
        assertTrue(JournalDeletePolicy.deletesWholeEntry(video, "video-1"))
    }

    private fun entry(
        body: String = "",
        bodyHtml: String = "",
        attachments: JSONArray,
    ): JSONObject = JSONObject()
        .put("body", body)
        .put("body_html", bodyHtml)
        .put("transcript", "")
        .put("tags", JSONArray())
        .put("attachments", attachments)
}
