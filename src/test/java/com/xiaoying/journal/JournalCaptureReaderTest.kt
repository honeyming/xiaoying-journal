package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalCaptureReaderTest {
    @Test
    fun genericReaderChoosesArticleContentWithoutNavigation() {
        val content = JournalCaptureReader.extract(
            "https://example.com/story",
            """
            <html><body>
              <nav>Navigation only</nav>
              <article>
                <h1>River ride</h1>
                <p>The morning air was cool.</p>
                <p>We stopped beside the water.</p>
              </article>
              <footer>Footer only</footer>
            </body></html>
            """.trimIndent(),
        )

        assertEquals("generic", content.reader)
        assertEquals("River ride", content.title)
        assertEquals(
            "River ride\nThe morning air was cool.\n" +
                "We stopped beside the water.",
            content.text,
        )
    }

    @Test
    fun genericReaderScoresMainContentAboveAShortBodyPrefix() {
        val content = JournalCaptureReader.extract(
            "https://example.com/story",
            """
            <body>
              <div>Share this story</div>
              <main>
                <h1>Long read</h1>
                <p>${"Readable paragraph. ".repeat(30)}</p>
              </main>
            </body>
            """.trimIndent(),
        )

        assertEquals(true, content.text.contains("Long read"))
        assertEquals(false, content.text.contains("Share this story"))
    }

    @Test
    fun readerCollectsAbsoluteAndLazyImagesFromTheArticleBody() {
        val content = JournalCaptureReader.extract(
            "https://example.com/notes/story",
            """
            <article>
              <p>Story body.</p>
              <img src="../images/hero.jpg" alt="Hero">
              <img data-src="/images/lazy.webp" src="data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==" alt="Lazy">
              <img src="data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==">
            </article>
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                "https://example.com/images/hero.jpg",
                "https://example.com/images/lazy.webp",
            ),
            content.images.map { it.url },
        )
        assertEquals(listOf("Hero", "Lazy"), content.images.map { it.alt })
    }

    @Test
    fun wechatReaderPrefersArticleContent() {
        val content = JournalCaptureReader.extract(
            "https://mp.weixin.qq.com/s/example",
            """
            <h1 id="activity-name">WeChat title</h1>
            <div id="js_content"><p>WeChat body.</p></div>
            <div class="sidebar">Sidebar</div>
            """.trimIndent(),
        )

        assertEquals("wechat", content.reader)
        assertEquals("WeChat title", content.title)
        assertEquals("WeChat body.", content.text)
    }

    @Test
    fun xiaohongshuReaderUsesNoteContent() {
        val content = JournalCaptureReader.extract(
            "https://www.xiaohongshu.com/explore/123",
            """
            <meta property="og:title" content="XHS title">
            <div class="note-content"><p>XHS body.</p></div>
            <div class="comments">Comment</div>
            """.trimIndent(),
        )

        assertEquals("xiaohongshu", content.reader)
        assertEquals("XHS title", content.title)
        assertEquals("XHS body.", content.text)
    }

    @Test
    fun xReaderJoinsThreadTweetText() {
        val content = JournalCaptureReader.extract(
            "https://x.com/example/status/123",
            """
            <meta property="og:title" content="Thread title">
            <article data-testid="tweet"><div data-testid="tweetText">First tweet.</div></article>
            <article data-testid="tweet"><div data-testid="tweetText">Second tweet.</div></article>
            """.trimIndent(),
        )

        assertEquals("x", content.reader)
        assertEquals("Thread title", content.title)
        assertEquals("First tweet.\nSecond tweet.", content.text)
    }

    @Test
    fun zhihuReaderUsesRichTextBody() {
        val content = JournalCaptureReader.extract(
            "https://zhuanlan.zhihu.com/p/123",
            """
            <h1 class="Post-Title">Zhihu title</h1>
            <div class="RichText"><p>Zhihu body.</p></div>
            <div class="Recommendations">Recommendation</div>
            """.trimIndent(),
        )

        assertEquals("zhihu", content.reader)
        assertEquals("Zhihu title", content.title)
        assertEquals("Zhihu body.", content.text)
    }
}
