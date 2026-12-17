package com.xiaoying.journal

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalLegacyDraftRecoveryTest {
    @Test
    fun recoversDraftImagePathsAndNames() {
        val references = JournalLegacyDraftRecovery.references(
            "正文\n\n![23493.jpg](attachment:draft-0)",
            """<img src="file:///cache/journal-drafts/a.jpg" """ +
                """alt="23493.jpg" data-attachment-id="draft-0">""",
        )

        val reference = references.getValue(0)
        assertEquals("/cache/journal-drafts/a.jpg", reference.sourcePath)
        assertEquals("23493.jpg", reference.fileName)
        assertEquals("image/*", reference.mimeHint)
    }

    @Test
    fun rewritesGalleryItemsAndPersistentPaths() {
        val gallery = URLEncoder.encode(
            """[{"kind":"image","src":"file:///cache/journal-drafts/a.jpg",""" +
                """"attachmentId":"draft-0","alt":"23493.jpg"}]""",
            StandardCharsets.UTF_8,
        ).replace("+", "%20")
        val html = """<figure data-media-items="$gallery">""" +
            """<img src="file:///cache/journal-drafts/a.jpg" """ +
            """data-attachment-id="draft-0"></figure>"""

        val rewritten = JournalLegacyDraftRecovery.rewriteHtml(
            html,
            draftIds = mapOf(0 to "local-client-0"),
            replacementPaths = mapOf(
                "/cache/journal-drafts/a.jpg" to
                    "/files/journal-outbox/durable.jpg",
            ),
        )
        val encodedItems = Regex(
            """data-media-items="([^"]*)"""",
        ).find(rewritten)!!.groupValues[1]
        val items = JSONArray(
            URLDecoder.decode(
                encodedItems,
                StandardCharsets.UTF_8,
            ),
        )
        val item = items.getJSONObject(0)

        assertEquals("local-client-0", item.getString("attachmentId"))
        assertEquals(
            "file:///files/journal-outbox/durable.jpg",
            item.getString("src"),
        )
        assertTrue(
            rewritten.contains(
                "data-attachment-id=\"local-client-0\"",
            ),
        )
        assertTrue(
            rewritten.contains("src=\"file:///files/journal-outbox/"),
        )
        assertFalse(rewritten.contains("/cache/journal-drafts/a.jpg"))
        assertFalse(rewritten.contains("draft-0"))
    }

    @Test
    fun rewritesMarkdownAndExistingAttachmentIds() {
        val rewritten = JournalLegacyDraftRecovery.rewriteMarkdown(
            "![23599.jpg](attachment:draft-0)",
            mapOf(0 to "server-attachment"),
        )

        assertEquals(
            "![23599.jpg](attachment:server-attachment)",
            rewritten,
        )
    }

    @Test
    fun repairsPersistentPathsAfterIdsWereAlreadyStabilized() {
        val html = """<img src="file:///cache/journal-drafts/a.jpg" """ +
            """data-attachment-id="local-client-0">"""
        val paths = JournalLegacyDraftRecovery.pathsByAttachmentId(
            html,
        )

        assertEquals(
            "/cache/journal-drafts/a.jpg",
            paths["local-client-0"],
        )
        val rewritten = JournalLegacyDraftRecovery.rewriteHtml(
            html,
            emptyMap(),
            mapOf(
                "/cache/journal-drafts/a.jpg" to
                    "/files/journal-outbox/durable.jpg",
            ),
        )
        assertTrue(
            rewritten.contains(
                "src=\"file:///files/journal-outbox/durable.jpg\"",
            ),
        )
        assertFalse(rewritten.contains("/cache/journal-drafts/"))
    }
}
