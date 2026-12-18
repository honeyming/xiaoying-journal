package com.xiaoying.journal

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDocumentDraftNormalizerTest {
    @Test
    fun normalizesDraftMediaAcrossNodesGalleriesAndHtmlSnippets() {
        val source = sampleDocument("draft-0", "draft-1", "draft-2")

        val normalized = JournalDocumentDraftNormalizer.normalize(
            source.toString(),
            clientEntryId = "client-1",
            firstAttachmentIndex = 3,
            replacementPaths = mapOf(
                "/cache/a.jpg" to "/files/a.jpg",
                "/cache/b.jpg" to "/files/b.jpg",
                "/cache/c.jpg" to "/files/c.jpg",
            ),
        )

        assertNotNull(normalized)
        val blocks = normalized!!
            .getJSONObject("content")
            .getJSONArray("content")
        assertEquals(
            "b-1",
            blocks.getJSONObject(0)
                .getJSONObject("attrs")
                .getString("blockId"),
        )
        val image = blocks.getJSONObject(1).getJSONObject("attrs")
        assertEquals("local-client-1-3", image.getString("attachmentId"))
        assertEquals("file:///files/a.jpg", image.getString("src"))

        val items = JSONArray(
            URLDecoder.decode(
                blocks.getJSONObject(2)
                    .getJSONObject("attrs")
                    .getString("items"),
                StandardCharsets.UTF_8.name(),
            ),
        )
        assertEquals(
            "local-client-1-4",
            items.getJSONObject(0).getString("attachmentId"),
        )
        assertEquals(
            "file:///files/b.jpg",
            items.getJSONObject(0).getString("src"),
        )

        val snippet = blocks.getJSONObject(3)
            .getJSONObject("attrs")
            .getString("html")
        assertTrue(snippet.contains("local-client-1-5"))
        assertTrue(snippet.contains("/files/c.jpg"))
        assertEquals(
            "keep-me",
            blocks.getJSONObject(3)
                .getJSONObject("attrs")
                .getString("snippetId"),
        )
    }

    @Test
    fun rejectsMissingOrFutureDocumentPayloadsWithoutThrowing() {
        assertNull(
            JournalDocumentDraftNormalizer.normalize(
                "",
                "client-1",
            ),
        )
        assertNull(
            JournalDocumentDraftNormalizer.normalize(
                """{"schema":"xiaoying.sakura-document","version":2,"content":{"type":"doc","content":[]}}""",
                "client-1",
            ),
        )
        assertNull(
            JournalDocumentDraftNormalizer.normalize(
                "{not-json",
                "client-1",
            ),
        )
    }

    private fun sampleDocument(
        imageId: String,
        galleryId: String,
        snippetId: String,
    ): JSONObject {
        val items = JSONArray()
            .put(
                JSONObject()
                    .put("kind", "image")
                    .put("src", "file:///cache/b.jpg")
                    .put("attachmentId", galleryId)
                    .put("alt", "B"),
            )
        return JSONObject()
            .put("schema", "xiaoying.sakura-document")
            .put("version", 1)
            .put(
                "content",
                JSONObject()
                    .put("type", "doc")
                    .put(
                        "content",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("type", "paragraph")
                                    .put(
                                        "attrs",
                                        JSONObject()
                                            .put("blockId", "b-1")
                                            .put("polishId", "polish-1"),
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("type", "image")
                                    .put(
                                        "attrs",
                                        JSONObject()
                                            .put("attachmentId", imageId)
                                            .put(
                                                "src",
                                                "file:///cache/a.jpg",
                                            ),
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("type", "mediaGallery")
                                    .put(
                                        "attrs",
                                        JSONObject().put(
                                            "items",
                                            URLEncoder.encode(
                                                items.toString(),
                                                StandardCharsets.UTF_8.name(),
                                            ).replace("+", "%20"),
                                        ),
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("type", "htmlSnippet")
                                    .put(
                                        "attrs",
                                        JSONObject()
                                            .put("snippetId", "keep-me")
                                            .put(
                                                "html",
                                                "<div><img " +
                                                    "data-attachment-id=" +
                                                    "\"$snippetId\" " +
                                                    "src=\"file:///cache/c.jpg\">" +
                                                    "</div>",
                                            ),
                                    ),
                            ),
                    ),
            )
    }
}
