package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalEntryExporterTest {
    @Test
    fun markdownIncludesMetadataBodyTagsPlaceAndAttachments() {
        val value = JournalEntryExporter.renderMarkdown(entry())

        assertTrue(value.contains("# 小樱随记 · 2026-11-28 08:30"))
        assertTrue(value.contains("今天沿青岚湖骑行。"))
        assertTrue(value.contains("#骑行"))
        assertTrue(value.contains("**地点：** 青岚湖 · 湖滨路"))
        assertTrue(value.contains("[route.gpx](route.gpx)"))
    }

    @Test
    fun htmlEscapesUserContentAndListsAttachments() {
        val value = JournalEntryExporter.renderHtml(
            entry(body = "<script>alert(1)</script>"),
        )

        assertFalse(value.contains("<script>alert(1)</script>"))
        assertTrue(value.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(value.contains("route.gpx"))
        assertFalse(value.contains("</li>, <li>"))
    }

    @Test
    fun fileStemUsesShanghaiLocalTimeAndIsPathSafe() {
        assertEquals("xiaoying-2026-11-28-0830", JournalEntryExporter.fileStem(entry()))
    }

    @Test
    fun transcriptIsUsedWhenBodyIsBlank() {
        val value = JournalEntryExporter.renderMarkdown(
            entry(body = "").put("transcript", "语音转写内容"),
        )

        assertTrue(value.contains("语音转写内容"))
    }

    @Test
    fun editorialHtmlEmbedsImagesAndRendersSafeMarkdown() {
        val value = JournalEntryExporter.renderHtml(
            entry(
                body = """
                    # 青岚湖骑行

                    ## 路线
                    - 湖滨路
                    > 风很大
                    **安全完成**
                    [资料](https://example.com)
                    <script>alert(1)</script>
                """.trimIndent(),
            ),
            template = "editorial",
            attachments = listOf(
                JournalExportAttachment(
                    fileName = "ride.jpg",
                    mimeType = "image/jpeg",
                    bytes = byteArrayOf(1, 2, 3, 4),
                ),
            ),
        )

        assertTrue(value.contains("data-template=\"editorial\""))
        assertEquals(1, Regex("<h1>青岚湖骑行</h1>").findAll(value).count())
        assertTrue(value.contains("<h2>路线</h2>"))
        assertTrue(value.contains("<strong>安全完成</strong>"))
        assertTrue(value.contains("data:image/jpeg;base64,"))
        assertTrue(value.contains("href=\"https://example.com\""))
        assertFalse(value.contains("<script>alert(1)</script>"))
        assertTrue(value.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
    }

    @Test
    fun htmlUsesStoredRichContentAndEmbedsMappedMedia() {
        val value = JournalEntryExporter.renderHtml(
            entry(
                body = "fallback markdown",
                bodyHtml = """
                    <h1>青岚湖骑行</h1>
                    <p><a href="xiaoying://journal/other">同一天的另一篇</a></p>
                    <img data-attachment-id="ride-image"
                         src="content://private/river.jpg">
                    <style data-journal-theme-css="true">
                      .journal-document h1 { color: #9b4e67; }
                    </style>
                    <script>alert(1)</script>
                """.trimIndent(),
                themeId = "sakura-paper",
            ),
            attachments = listOf(
                JournalExportAttachment(
                    fileName = "river.jpg",
                    mimeType = "image/jpeg",
                    bytes = byteArrayOf(1, 2, 3),
                    attachmentId = "ride-image",
                ),
            ),
        )

        assertTrue(value.contains("<h1>青岚湖骑行</h1>"))
        assertTrue(value.contains("data-journal-theme-css=\"true\""))
        assertTrue(value.contains("data-journal-theme=\"sakura-paper\""))
        assertTrue(value.contains("--paper:#fffaf8"))
        assertTrue(value.contains("src=\"data:image/jpeg;base64,"))
        assertTrue(value.contains("同一天的另一篇"))
        assertFalse(value.contains("content://private"))
        assertFalse(value.contains("xiaoying://"))
        assertFalse(value.contains("<script>alert(1)</script>"))
    }

    @Test
    fun wechatTemplateInlinesArticleStylesAndDropsContentStyleBlocks() {
        val value = JournalEntryExporter.renderHtml(
            entry(
                body = "fallback",
                bodyHtml = """
                    <h1>青岚湖骑行</h1>
                    <p>今天沿河骑行。</p>
                    <blockquote>风很大。</blockquote>
                    <style data-journal-theme-css="true">
                      p { color: pink; }
                    </style>
                    <img data-attachment-id="ride-image"
                         src="content://private/river.jpg">
                """.trimIndent(),
                themeId = "sakura-paper",
            ),
            template = "wechat",
            attachments = listOf(
                JournalExportAttachment(
                    fileName = "river.jpg",
                    mimeType = "image/jpeg",
                    bytes = byteArrayOf(1, 2, 3),
                    attachmentId = "ride-image",
                ),
            ),
        )

        assertTrue(value.contains("data-template=\"wechat\""))
        assertTrue(value.contains("<article class=\"post\" style=\""))
        assertTrue(
            Regex("<p style=\"[^\"]+\">今天沿河骑行。</p>")
                .containsMatchIn(value),
        )
        assertTrue(
            Regex(
                "<blockquote[^>]+style=\"[^\"]+\"[^>]*>\\s*" +
                    "风很大。\\s*</blockquote>",
            )
                .containsMatchIn(value),
        )
        assertTrue(
            Regex("<img[^>]+style=\"[^\"]+\"[^>]*>")
                .containsMatchIn(value),
        )
        assertTrue(
            Regex("<img[^>]+src=\"data:image/jpeg[^\"]*\"[^>]*>")
                .containsMatchIn(value),
        )
        assertFalse(value.contains("data-journal-theme-css"))
        assertFalse(value.contains("content://private"))
    }

    @Test
    fun wechatClipboardReturnsValidatedSafePasteFragment() {
        val clipboard = JournalEntryExporter.renderWechatClipboard(
            entry(
                body = "fallback",
                bodyHtml = """
                    <h1>青岚湖骑行</h1>
                    <p>今天沿河骑行。</p>
                    <blockquote>风很大。</blockquote>
                    <p>第二段也保留。</p>
                    <img data-attachment-id="ride-image"
                         src="content://private/river.jpg">
                """.trimIndent(),
                themeId = "sakura-paper",
            ),
            listOf(
                JournalExportAttachment(
                    fileName = "river.jpg",
                    mimeType = "image/jpeg",
                    bytes = byteArrayOf(1, 2, 3),
                    attachmentId = "ride-image",
                ),
            ),
        )
        val html = clipboard.html
        val warningCodes = clipboard.audit.warnings.map { it.code }.toSet()

        assertTrue(clipboard.audit.ready)
        assertFalse(html.contains("<html"))
        assertFalse(html.contains("<style"))
        assertFalse(html.contains("class="))
        assertTrue(html.trimStart().startsWith("<section"))
        assertTrue(html.contains("<span leaf=\"\">今天沿河骑行。</span>"))
        assertTrue(html.contains("风很大。"))
        assertTrue(html.contains("第二段也保留。"))
        assertTrue(html.contains("data:image/jpeg;base64,"))
        assertTrue(html.contains("#FAFAFA"))
        assertTrue(html.contains("#F4ECD7"))
        assertTrue(html.contains("#383838"))
        assertTrue(html.contains("#525252"))
        assertTrue(html.contains("#6E6248"))
        assertTrue("wechat-image-reupload" in warningCodes)
    }

    @Test
    fun markdownRemovesPrivateAndInternalLinkTargets() {
        val value = JournalEntryExporter.renderMarkdown(
            entry(
                body = """
                    [青岚湖](xiaoying://journal/ride)
                    [本地图](content://media/image/1)
                    [[另一篇]]
                """.trimIndent(),
            ),
        )

        assertTrue(value.contains("青岚湖"))
        assertTrue(value.contains("本地图"))
        assertTrue(value.contains("另一篇"))
        assertFalse(value.contains("xiaoying://"))
        assertFalse(value.contains("content://"))
        assertFalse(value.contains("[["))
    }

    @Test
    fun markdownMapsAttachmentUrisToExportFiles() {
        val value = JournalEntryExporter.renderMarkdown(
            entry(
                body = """
                    ![路线文件](attachment:attachment-1)
                """.trimIndent(),
            ),
            attachments = listOf(
                JournalExportAttachment(
                    fileName = "route.gpx",
                    mimeType = "application/gpx+xml",
                    attachmentId = "attachment-1",
                    href = "../media/route.gpx",
                ),
            ),
        )

        assertTrue(value.contains("![路线文件](../media/route.gpx)"))
        assertFalse(value.contains("attachment:"))
    }

    private fun entry(
        body: String = "今天沿青岚湖骑行。",
        bodyHtml: String = "",
        themeId: String = "plain",
    ): JSONObject =
        JSONObject()
            .put("local_date", "2026-11-28")
            .put("created_at_utc", "2026-11-28T00:30:00Z")
            .put("source_name", "Phone")
            .put("body", body)
            .put("body_html", bodyHtml)
            .put("theme_id", themeId)
            .put("transcript", "")
            .put("tags", JSONArray().put("骑行"))
            .put("place_name", "青岚湖")
            .put("place_address", "湖滨路")
            .put(
                "attachments",
                JSONArray().put(
                    JSONObject()
                        .put("id", "attachment-1")
                        .put("file_name", "route.gpx")
                        .put("mime_type", "application/gpx+xml"),
                ),
            )
}
