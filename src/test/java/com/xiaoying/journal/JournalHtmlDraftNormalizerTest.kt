package com.xiaoying.journal

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalHtmlDraftNormalizerTest {
    @Test
    fun resolvesDraftPhotoInsideEncodedPageTemplate() {
        val page =
            """<div class="xy-littleh-page"><div class="wrap"><img """ +
                """src="file:///photo.png" data-attachment-id="draft-0">""" +
                "</div></div>"
        val encoded = URLEncoder.encode(
            page,
            StandardCharsets.UTF_8,
        ).replace("+", "%20")
        val wrapped = """<div class="journal-html-snippet" """ +
            """data-html-snippet="true" data-snippet-html="$encoded">""" +
            "</div>"

        val normalized = JournalHtmlDraftNormalizer.normalize(
            wrapped,
            "entry",
        )
        val match = Regex("""data-snippet-html="([^"]*)"""")
            .find(normalized)
        val decoded = URLDecoder.decode(
            match!!.groupValues[1],
            StandardCharsets.UTF_8,
        )

        assertTrue(decoded.contains("data-attachment-id=\"local-entry-0\""))
        assertEquals(false, decoded.contains("draft-0"))
    }

    @Test
    fun keepsOrdinaryDraftReferencesWorking() {
        val normalized = JournalHtmlDraftNormalizer.normalize(
            "<p data-attachment-id=\"draft-2\"></p>",
            "entry",
        )

        assertEquals(
            "<p data-attachment-id=\"local-entry-2\"></p>",
            normalized,
        )
    }

    @Test
    fun appendsNewDraftPhotosAfterExistingAttachments() {
        val normalized = JournalHtmlDraftNormalizer.normalize(
            """<img data-attachment-id="draft-0"> """ +
                """[Photo](attachment:draft-1)""",
            "entry",
            firstAttachmentIndex = 6,
        )

        assertTrue(
            normalized.contains(
                "data-attachment-id=\"local-entry-6\"",
            ),
        )
        assertTrue(normalized.contains("attachment:local-entry-7"))
    }

    @Test
    fun resolvesDraftIdsInsideGalleryMetadata() {
        val items = URLEncoder.encode(
            """[{"attachmentId":"draft-0","kind":"image"}]""",
            StandardCharsets.UTF_8,
        ).replace("+", "%20")
        val normalized = JournalHtmlDraftNormalizer.normalize(
            """<figure data-media-gallery="true" """ +
                """data-media-items="$items">""" +
                """<img data-attachment-id="draft-0"></figure>""",
            "entry",
            firstAttachmentIndex = 2,
        )
        val match = Regex("""data-media-items="([^"]*)"""")
            .find(normalized)
        val decodedItems = URLDecoder.decode(
            match!!.groupValues[1],
            StandardCharsets.UTF_8,
        )

        assertTrue(decodedItems.contains("local-entry-2"))
        assertEquals(false, decodedItems.contains("draft-0"))
    }

    @Test
    fun replacesTemporaryPhotoPathsWithPersistentPhonePaths() {
        val normalized = JournalHtmlDraftNormalizer.normalize(
            """<img src="file:///cache/photo.png" """ +
                """data-attachment-id="draft-0">""",
            "entry",
            replacementPaths = mapOf(
                "/cache/photo.png" to "/files/photo.png",
            ),
        )

        assertTrue(normalized.contains("file:///files/photo.png"))
        assertTrue(normalized.contains("local-entry-0"))
    }

    @Test
    fun removesOnlyTheDeletedPhotoAndItsGalleryMetadata() {
        val items = URLEncoder.encode(
            """[{"attachmentId":"photo-1"},{"attachmentId":"photo-2"}]""",
            StandardCharsets.UTF_8,
        ).replace("+", "%20")
        val html =
            """<figure class="journal-gallery" data-media-gallery="true" """ +
                """data-media-items="$items">""" +
                """<img data-attachment-id="photo-1">""" +
                """<img data-attachment-id="photo-2">""" +
                "</figure>"

        val cleaned = JournalHtmlDraftNormalizer.withoutAttachment(
            html,
            "photo-1",
        )

        assertEquals(false, cleaned.contains("photo-1"))
        assertTrue(cleaned.contains("photo-2"))
        assertTrue(cleaned.contains("data-media-items"))
    }

    @Test
    fun removesDeletedPhotoInsideEncodedPageTemplate() {
        val page =
            """<div class="xy-littleh-page"><div class="wrap">""" +
                """<div data-media-preset="polaroids">""" +
                """<figure data-media-item="photo-1">""" +
                """<img data-attachment-id="photo-1"></figure>""" +
                """<figure data-media-item="photo-2">""" +
                """<img data-attachment-id="photo-2"></figure>""" +
                "</div></div></div>"
        val encoded = URLEncoder.encode(
            page,
            StandardCharsets.UTF_8,
        ).replace("+", "%20")
        val wrapped =
            """<div class="journal-html-snippet" """ +
                """data-html-snippet="true" data-snippet-html="$encoded">""" +
                "</div>"

        val cleaned = JournalHtmlDraftNormalizer.withoutAttachment(
            wrapped,
            "photo-1",
        )
        val match = Regex("""data-snippet-html="([^"]*)"""")
            .find(cleaned)
        val decoded = URLDecoder.decode(
            match!!.groupValues[1],
            StandardCharsets.UTF_8,
        )

        assertEquals(false, decoded.contains("photo-1"))
        assertTrue(decoded.contains("photo-2"))
    }
}
