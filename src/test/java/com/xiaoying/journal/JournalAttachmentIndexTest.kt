package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalAttachmentIndexTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun removesCachedPathWhenTheFileNoLongerExists() {
        val payload = payloadWithAttachment(
            JSONObject()
                .put("id", "image-1")
                .put("mime_type", "image/jpeg")
                .put("cached_path", "/missing/image.jpg")
                .put("local_path", "/draft/image.jpg"),
        )

        val verified = JournalAttachmentIndex.withExistingCachePaths(payload) {
            null
        }

        val attachment = verified.getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)
        assertFalse(attachment.has("cached_path"))
        assertEquals("/draft/image.jpg", attachment.getString("local_path"))
    }

    @Test
    fun keepsCachedPathOnlyWhenTheFileStillExists() {
        val payload = payloadWithAttachment(
            JSONObject()
                .put("id", "image-2")
                .put("mime_type", "image/jpeg"),
        )

        val verified = JournalAttachmentIndex.withExistingCachePaths(payload) {
            "/verified/image-2.jpg"
        }

        assertEquals(
            "/verified/image-2.jpg",
            verified.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
                .getJSONObject(0)
                .getString("cached_path"),
        )
    }

    @Test
    fun keepsAnExistingServerPathWhenNoLocalPathFallbackWasProvided() {
        val image = temporary.newFile("phone-image.jpg")
        val payload = payloadWithAttachment(
            JSONObject()
                .put("id", "image-local")
                .put("mime_type", "image/jpeg")
                .put("cached_path", image.absolutePath),
        )

        val verified = JournalAttachmentIndex.withExistingCachePaths(payload) {
            null
        }

        assertEquals(
            image.absolutePath,
            verified.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
                .getJSONObject(0)
                .getString("cached_path"),
        )
    }

    @Test
    fun addsContentMetadataWithoutDroppingServerFields() {
        val payload = payloadWithAttachment(
            JSONObject()
                .put("id", "image-3")
                .put("mime_type", "image/jpeg")
                .put("byte_size", 900L),
        )

        JournalAttachmentIndex.withMediaMetadata(payload) { id ->
            if (id != "image-3") return@withMediaMetadata null
            JSONObject()
                .put("content_sha256", "abc123")
                .put("width", 1600)
                .put("height", 4200)
                .put("display_path", "/phone/display.jpg")
        }

        val attachment = payload.getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)
        assertEquals(900L, attachment.getLong("byte_size"))
        assertEquals("abc123", attachment.getString("content_sha256"))
        assertEquals(1600, attachment.getInt("width"))
        assertEquals(4200, attachment.getInt("height"))
    }

    @Test
    fun blankLocalMetadataDoesNotEraseServerThumbnail() {
        val payload = payloadWithAttachment(
            JSONObject()
                .put("id", "video-1")
                .put("mime_type", "video/mp4")
                .put("thumbnail_path", "/server/video-thumb.jpg"),
        )

        JournalAttachmentIndex.withMediaMetadata(payload) {
            JSONObject().put("thumbnail_path", "")
        }

        assertEquals(
            "/server/video-thumb.jpg",
            payload.getJSONArray("items")
                .getJSONObject(0)
                .getJSONArray("attachments")
                .getJSONObject(0)
                .getString("thumbnail_path"),
        )
    }

    private fun payloadWithAttachment(attachment: JSONObject): JSONObject =
        JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject().put(
                    "attachments",
                    JSONArray().put(attachment),
                ),
            ),
        )
}
