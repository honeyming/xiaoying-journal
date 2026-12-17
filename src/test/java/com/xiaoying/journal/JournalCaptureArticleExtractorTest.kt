package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalCaptureArticleExtractorTest {
    @Test
    fun findsTheFirstHttpsUrlInSharedText() {
        assertEquals(
            "https://example.com/story?id=7",
            JournalCaptureArticleExtractor.firstUrl(
                "Worth reading: https://example.com/story?id=7",
            ),
        )
        assertNull(JournalCaptureArticleExtractor.firstUrl("No link here"))
        assertNull(
            JournalCaptureArticleExtractor.firstUrl(
                "content://com.example/private",
            ),
        )
    }

    @Test
    fun extractsArticleTitleAndReadableBody() {
        val article = JournalCaptureArticleExtractor.parse(
            "https://example.com/story",
            """
            <html>
              <head>
                <title>Fallback title</title>
                <meta property="og:title" content="A ride by the river">
              </head>
              <body>
                <nav>Navigation</nav>
                <article>
                  <h1>A ride by the river</h1>
                  <p>The morning air was cool.</p>
                  <p>We stopped beside the water.</p>
                </article>
                <footer>Footer</footer>
              </body>
            </html>
            """.trimIndent(),
        )

        assertEquals("A ride by the river", article.title)
        assertEquals(
            "A ride by the river\nThe morning air was cool.\n" +
                "We stopped beside the water.",
            article.text,
        )
    }

    @Test
    fun fallsBackToPageTitleAndBodyWhenArticleElementIsMissing() {
        val article = JournalCaptureArticleExtractor.parse(
            "https://example.com/note",
            """
            <html>
              <head><title>Shared note</title></head>
              <body><main><p>Keep this source when extraction is partial.</p></main></body>
            </html>
            """.trimIndent(),
        )

        assertEquals("Shared note", article.title)
        assertEquals(
            "Keep this source when extraction is partial.",
            article.text,
        )
    }

    @Test
    fun rejectsNonWebUrls() {
        assertNull(JournalCaptureArticleExtractor.normalizeWebUrl("http://"))
        assertNull(
            JournalCaptureArticleExtractor.normalizeWebUrl(
                "javascript:alert(1)",
            ),
        )
    }

    @Test
    fun parsedArticleCanCarryTheCanonicalIdentityOfTheFinalResponse() {
        val article = JournalCaptureArticleExtractor.parse(
            "https://example.com/story?utm_source=share",
            "<html><body><article><p>Body</p></article></body></html>",
        ).copy(
            finalUrl = "https://example.com/story",
            canonicalIdentity = "https://example.com/story",
        )

        assertEquals("https://example.com/story", article.finalUrl)
        assertEquals(
            "https://example.com/story",
            article.canonicalIdentity,
        )
    }

    @Test
    fun marksArticlesThatWouldExceedTheTextLimitAsTruncated() {
        val article = JournalCaptureArticleExtractor.parse(
            "https://example.com/long",
            "<article><p>${"字".repeat(60_001)}</p></article>",
        )

        assertTrue(article.truncated)
        assertEquals(60_000, article.text.length)
    }

    @Test
    fun parsedWechatArticleReportsItsReader() {
        val article = JournalCaptureArticleExtractor.parse(
            "https://mp.weixin.qq.com/s/example",
            "<h1 id=\"activity-name\">WeChat title</h1>" +
                "<div id=\"js_content\"><p>WeChat body.</p></div>",
        )

        assertEquals("wechat", article.reader)
        assertEquals("WeChat body.", article.text)
    }
}
