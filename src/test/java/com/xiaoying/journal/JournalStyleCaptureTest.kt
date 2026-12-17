package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class JournalStyleCaptureTest {
    @Test
    fun extractsTypographyBlocksAndInlineSignals() {
        val result = JournalStyleCapture.parse(
            "https://mp.weixin.qq.com/s/example",
            """
                <html>
                  <head>
                    <title>秋日散步</title>
                    <style>
                      body { color:#332d2f; background:#fffaf7;
                        font-family:"Songti SC","Noto Serif SC",serif;
                        line-height:1.8; }
                      .rich_media_content h2 { font-size:22px;
                        color:#9b4e67; margin-top:28px; }
                      .rich_media_content p { font-size:17px;
                        margin-bottom:18px; letter-spacing:.04em; }
                      blockquote { padding:14px 16px;
                        background:#f7e9ed; border-left:3px solid #b25b73; }
                      td { border:1px solid #eadde1; padding:9px; }
                    </style>
                  </head>
                  <body>
                    <article class="rich_media_content">
                      <h1 style="text-align:center">秋日散步</h1>
                      <h2>第一段</h2>
                      <p>正文。</p>
                      <blockquote><p>引用。</p></blockquote>
                    </article>
                  </body>
                </html>
            """.trimIndent(),
        )

        assertEquals("template", result.getString("kind"))
        assertEquals("秋日散步", result.getString("name"))
        assertTrue(result.getString("css").contains(
            ".journal-document h2",
        ))
        assertTrue(result.getString("css").contains("font-size: 22px"))
        assertTrue(result.getString("css").contains(
            "text-align: center",
        ))
        assertTrue(result.getString("html").contains("<blockquote>"))
        assertEquals(
            "#9b4e67",
            result.getJSONObject("tokens").getString("accent"),
        )
    }

    @Test
    fun neverCarriesExternalResourcesIntoTheTemplate() {
        val result = JournalStyleCapture.parse(
            "https://example.com/article",
            """
                <html>
                  <head>
                    <style>
                      body {
                        color:#222;
                        background:url(https://example.com/bg.png);
                        font-family:Georgia,serif;
                      }
                    </style>
                  </head>
                  <body><p>Text</p></body>
                </html>
            """.trimIndent(),
        )

        assertTrue(!result.getString("css").contains("https://example.com/bg.png"))
        assertTrue(!result.getString("css").contains("url("))
    }

    @Test
    fun resolvesReusableCssVariablesAndRejectsInheritedBaseSize() {
        val result = JournalStyleCapture.parse(
            "https://example.com/article",
            """
                <html>
                  <head>
                    <style>
                      :root {
                        --article-heading: 34px;
                        --article-body: 18px;
                        --article-accent: #8f4f63;
                      }
                      body { font-size: inherit; color: #2d3033; }
                      article h1 { font-size: var(--article-heading); }
                      article p { font-size: var(--article-body); }
                      article a { color: var(--article-accent); }
                    </style>
                  </head>
                  <body><article><h1>Title</h1><p>Text</p></article></body>
                </html>
            """.trimIndent(),
        )
        val css = result.getString("css")

        assertTrue(css.contains("font-size: 34px"))
        assertTrue(css.contains("font-size: 18px"))
        assertTrue(!css.contains("font-size: inherit"))
        assertEquals(
            "#8f4f63",
            result.getJSONObject("tokens").getString("accent"),
        )
    }

    @Test
    fun prefersArticleContentRulesAndInlineAccentSignals() {
        val result = JournalStyleCapture.parse(
            "https://example.com/article",
            """
                <html>
                  <head>
                    <style>
                      p { font-size: 12px; }
                      .rich_media_content p { font-size: 17px; }
                    </style>
                  </head>
                  <body>
                    <article class="rich_media_content">
                      <p>正文
                        <span style="color:#8f4f63">重点</span>
                      </p>
                    </article>
                  </body>
                </html>
            """.trimIndent(),
        )

        assertTrue(result.getString("css").contains("font-size: 17px"))
        assertEquals(
            "#8f4f63",
            result.getJSONObject("tokens").getString("accent"),
        )
    }

    @Test
    fun keepsRepresentativeStructureAndNormalizesUnreadableSignals() {
        val result = JournalStyleCapture.parse(
            "https://mp.weixin.qq.com/s/structure",
            """
                <html>
                  <head>
                    <meta property="og:title" content="结构完整的文章">
                    <style>
                      #js_content p {
                        font-size: 11px;
                        line-height: 40px;
                        letter-spacing: 2px;
                      }
                      #js_content section {
                        background:#fff7f8;
                        padding:14px;
                        border:1px solid #eadde1;
                        border-radius:50%;
                      }
                      #js_content blockquote {
                        padding:12px;
                        background:#f8e7ec;
                      }
                    </style>
                  </head>
                  <body>
                    <main id="js_content">
                      <h1>结构完整的文章</h1>
                      <p>这是文章真正的导语段落，用来展示首屏阅读节奏。</p>
                      <section>
                        <h2>第一节</h2>
                        <p>这是第二节正文，应该进入提取后的结构化样张。</p>
                        <blockquote><p>值得保留的引用。</p></blockquote>
                        <ul><li>第一条</li><li>第二条</li></ul>
                        <img src="https://example.com/image.jpg">
                      </section>
                    </main>
                  </body>
                </html>
            """.trimIndent(),
        )

        val css = result.getString("css")
        val sample = result.getString("html")
        val signals = result.getJSONArray("layout_signals")
        val structure = result.getJSONObject("structure")

        assertTrue(css.contains("font-size: 14px"))
        assertTrue(!css.contains("line-height: 40px"))
        assertTrue(css.contains("letter-spacing: 0.8px"))
        assertTrue(!css.contains("border-radius: 50%"))
        assertTrue(css.contains("border-radius: 12px"))
        assertTrue(css.contains(".journal-template-section"))
        assertTrue(sample.contains("journal-template-section"))
        assertTrue(sample.contains("这是文章真正的导语段落"))
        assertTrue(signals.length() >= 3)
        assertEquals(1, structure.getInt("sections"))
        assertEquals(1, structure.getInt("lists"))
        assertEquals(1, structure.getInt("quotes"))
        assertEquals(1, structure.getInt("images"))
    }

    @Test
    fun fetchesLinkedStylesheetsAndTheirFirstLevelImports() {
        val requestedUrls = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val url = request.url.toString()
                requestedUrls += url
                val (body, contentType) = when {
                    url.endsWith("/article.css") ->
                        """
                            @import "/tokens.css";
                            .rich_media_content p {
                              font-size: 17px;
                              color: var(--article-ink);
                            }
                        """.trimIndent() to "text/css"
                    url.endsWith("/tokens.css") ->
                        ":root { --article-ink: #7a4052; }" to
                            "text/css"
                    else ->
                        """
                            <html>
                              <head>
                                <link rel="stylesheet" href="/article.css">
                                <title>Imported style</title>
                              </head>
                              <body>
                                <article class="rich_media_content">
                                  <p>Text</p>
                                </article>
                              </body>
                            </html>
                        """.trimIndent() to "text/html"
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        body.toResponseBody(
                            contentType.toMediaType(),
                        ),
                    )
                    .build()
            }
            .build()

        val result = JournalStyleCapture(client).capture(
            "https://example.com/article",
        )

        assertTrue(
            requestedUrls.contains("https://example.com/tokens.css"),
        )
        assertTrue(result.getString("css").contains("font-size: 17px"))
        assertEquals(
            "#7a4052",
            result.getJSONObject("tokens").getString("ink"),
        )
    }

    @Test
    fun wechatCaptureUsesWechatHeadersAndSkipsExternalStylesheets() {
        val requests = mutableListOf<okhttp3.Request>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requests += request
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """
                            <html>
                              <head>
                                <title>快速公众号模板</title>
                                <link rel="stylesheet"
                                  href="https://res.wx.qq.com/blocked.css">
                              </head>
                              <body>
                                <article id="js_content">
                                  <h1 style="font-size:30px">标题</h1>
                                  <p style="font-size:18px;line-height:1.8">
                                    正文
                                  </p>
                                </article>
                              </body>
                            </html>
                        """.trimIndent().toResponseBody("text/html".toMediaType()),
                    )
                    .build()
            }
            .build()

        val result = JournalStyleCapture(client).capture(
            "https://mp.weixin.qq.com/s/example",
        )

        assertEquals(1, requests.size)
        assertTrue(
            requests.single().header("User-Agent")
                ?.contains("MicroMessenger") == true,
        )
        assertEquals(
            "https://mp.weixin.qq.com/",
            requests.single().header("Referer"),
        )
        assertTrue(result.getString("css").contains("font-size: 18px"))
    }

    @Test
    fun wechatVerificationPageReturnsActionableError() {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """
                            <html><body>
                              <div>环境异常，请完成验证后继续访问</div>
                            </body></html>
                        """.trimIndent().toResponseBody("text/html".toMediaType()),
                    )
                    .build()
            }
            .build()

        val error = assertThrows(IllegalArgumentException::class.java) {
            JournalStyleCapture(client).capture(
                "https://mp.weixin.qq.com/s/verification",
            )
        }
        assertTrue(
            error.message?.contains("Open the link once in WeChat") == true,
        )
    }

    @Test
    fun prefersArticleMetadataAndRepresentativeInlineStyles() {
        val result = JournalStyleCapture.parse(
            "https://mp.weixin.qq.com/s/example",
            """
                <html>
                  <head>
                    <meta property="og:title" content="雨后的山径">
                    <title>微信公众平台</title>
                    <style>
                      p { font-size: 12px; }
                      .rich_media_content p { font-size: 16px; }
                    </style>
                  </head>
                  <body>
                    <section style="padding:18px;background:#fffaf7">
                      <article class="rich_media_content">
                        <h1 style="font-size:31px;line-height:1.24;margin:0 0 18px;text-align:center">雨后的山径</h1>
                        <p style="font-size:18px;line-height:1.82;color:#332d2f;letter-spacing:.03em">第一段</p>
                        <p style="font-size:18px;line-height:1.82;color:#332d2f;letter-spacing:.03em">第二段</p>
                        <blockquote style="padding:15px;border-left:3px solid #a84f68;border-radius:10px;color:#6b4350"><p>引用</p></blockquote>
                        <strong style="color:#9b4e67;background-color:#f8e7ec">重点</strong>
                      </article>
                    </section>
                  </body>
                </html>
            """.trimIndent(),
        )

        assertEquals("雨后的山径", result.getString("name"))
        assertEquals(
            "#fffaf7",
            result.getJSONObject("tokens").getString("paper"),
        )
        assertEquals(
            "18px",
            result.getJSONObject("tokens").getString("baseSize"),
        )
        assertTrue(result.getString("css").contains("padding: 18px"))
        assertTrue(result.getString("css").contains("font-size: 31px"))
        assertTrue(result.getString("css").contains("border-radius: 10px"))
        assertTrue(result.getString("css").contains("letter-spacing: 0.03em"))
        assertTrue(result.getString("css").contains("background-color: #f8e7ec"))
    }

    @Test
    fun rejectsAGenericWechatTitleInsteadOfUsingTheHostname() {
        val result = JournalStyleCapture.parse(
            "https://mp.weixin.qq.com/s/example",
            """
                <html>
                  <head><title>微信公众平台</title></head>
                  <body><p style="font-size:18px">正文</p></body>
                </html>
            """.trimIndent(),
        )

        assertEquals("Article template", result.getString("name"))
        assertEquals(
            "mp.weixin.qq.com",
            result.getString("source_name"),
        )
    }

    @Test
    fun normalizesTransparentPaperHtmlEntitiesAndBrokenContainerSpacing() {
        val result = JournalStyleCapture.parse(
            "https://mp.weixin.qq.com/s/example",
            """
                <html>
                  <head><meta property="og:title" content="真实排版"></head>
                  <body style="background:rgba(255,255,255,.1);line-height:40px">
                    <article class="rich_media_content">
                      <p style="font-family:-apple-system,BlinkMacSystemFont,&quot;PingFang SC&quot;,sans-serif;line-height:1.8;margin:22px">正文</p>
                    </article>
                  </body>
                </html>
            """.trimIndent(),
        )
        val css = result.getString("css")

        assertEquals(
            "#ffffff",
            result.getJSONObject("tokens").getString("paper"),
        )
        assertTrue(css.contains("line-height: 1.8"))
        assertTrue(!css.contains("line-height: 40px"))
        assertTrue(css.contains("margin: 0 0 22px"))
        assertTrue(css.contains("\"PingFang SC\""))
        assertTrue(!css.contains("&quot;"))
    }
}
