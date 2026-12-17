package com.xiaoying.journal

import java.net.URI
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Base64
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class JournalStyleCapture(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    fun capture(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                if (isWechatUrl(url)) WECHAT_USER_AGENT else USER_AGENT,
            )
            .header(
                "Referer",
                if (isWechatUrl(url)) {
                    "https://mp.weixin.qq.com/"
                } else {
                    url
                },
            )
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "The article returned HTTP ${response.code}."
            }
            val finalUrl = response.request.url.toString()
            val html = response.body?.string()
                ?.take(MAX_HTML_CHARS)
                .orEmpty()
            require(html.isNotBlank()) { "The article was empty." }
            require(!isWechatUnavailablePage(html)) {
                "WeChat did not return the article. Open the link once in " +
                    "WeChat and try again, or use a screenshot instead."
            }
            return parse(
                finalUrl,
                if (isWechatUrl(finalUrl)) {
                    html
                } else {
                    enrichWithExternalCss(finalUrl, html)
                },
            )
        }
    }

    private fun enrichWithExternalCss(
        baseUrl: String,
        html: String,
    ): String {
        val pending = ArrayDeque<CssFetch>()
        linkedStylesheets(html)
            .mapNotNull { runCatching { URI(baseUrl).resolve(it).toString() }
                .getOrNull()
            }
            .filter(::isPublicHttpUrl)
            .distinct()
            .forEach { pending.addLast(CssFetch(it, 0)) }
        importedStylesheets(html, baseUrl)
            .forEach { pending.addLast(CssFetch(it, 0)) }
        if (pending.isEmpty()) return html

        val visited = mutableSetOf<String>()
        var remaining = MAX_CSS_CHARS
        val css = buildString {
            while (
                pending.isNotEmpty() &&
                visited.size < MAX_STYLESHEETS &&
                remaining > 0
            ) {
                val source = pending.removeFirst()
                if (!visited.add(source.url)) continue
                val text = runCatching {
                    val request = Request.Builder()
                        .url(source.url)
                        .header("User-Agent", USER_AGENT)
                        .header("Referer", baseUrl)
                        .get()
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use ""
                        response.body?.string()
                            ?.take(minOf(MAX_SINGLE_CSS_CHARS, remaining))
                            .orEmpty()
                    }
                }.getOrDefault("")
                if (text.isNotBlank()) {
                    append("\n/* captured from ")
                        .append(source.url.take(300))
                        .append(" */\n")
                        .append(text)
                    remaining -= text.length
                    if (source.depth < MAX_IMPORT_DEPTH) {
                        importedStylesheets(text, source.url)
                            .forEach {
                                pending.addLast(
                                    CssFetch(it, source.depth + 1),
                                )
                            }
                    }
                }
            }
        }
        if (css.isBlank()) return html
        val style = "<style data-xiaoying-external-css>$css</style>"
        return if (html.contains("</head>", ignoreCase = true)) {
            Regex("""(?i)</head>""").replaceFirst(html, "$style</head>")
        } else {
            html + style
        }
    }

    private fun linkedStylesheets(html: String): List<String> =
        Regex("""(?is)<link\b[^>]*>""")
            .findAll(html)
            .mapNotNull { match ->
                val tag = match.value
                val rel = attribute(tag, "rel")
                    .lowercase()
                    .split(Regex("\\s+"))
                if ("stylesheet" !in rel) return@mapNotNull null
                attribute(tag, "href").takeIf(String::isNotBlank)
            }
            .toList()

    private fun attribute(tag: String, name: String): String =
        Regex(
            """(?i)\b${Regex.escape(name)}\s*=\s*""" +
                """(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        ).find(tag)
            ?.groupValues
            ?.drop(1)
            ?.firstOrNull(String::isNotBlank)
            .orEmpty()
            .trim()

    private fun importedStylesheets(
        css: String,
        baseUrl: String,
    ): List<String> =
        Regex(
            """(?is)@import\s+(?:url\()?\s*["']?([^"')\s;]+)""",
        ).findAll(css).mapNotNull {
            runCatching {
                URI(baseUrl).resolve(it.groupValues[1]).toString()
            }.getOrNull()
        }
            .filter(::isPublicHttpUrl)
            .distinct()
            .toList()

    private fun isPublicHttpUrl(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        if (
            !uri.scheme.equals("https", true) &&
            !uri.scheme.equals("http", true)
        ) {
            return false
        }
        val host = uri.host?.lowercase()?.trim('[', ']') ?: return false
        if (
            host == "localhost" ||
            host.endsWith(".local") ||
            host == "::1" ||
            host.startsWith("127.") ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.matches(Regex("""172\.(?:1[6-9]|2\d|3[01])\..*"""))
        ) {
            return false
        }
        return true
    }

    private fun isWechatUrl(value: String): Boolean =
        runCatching {
            URI(value).host
                ?.equals("mp.weixin.qq.com", ignoreCase = true) == true
        }.getOrDefault(false)

    private fun isWechatUnavailablePage(html: String): Boolean {
        val lower = html.lowercase()
        if (
            lower.contains("id=\"js_content\"") ||
            lower.contains("id='js_content'") ||
            lower.contains("rich_media_content")
        ) {
            return false
        }
        return listOf(
            "环境异常",
            "访问过于频繁",
            "去验证",
            "该内容已被发布者删除",
            "链接已过期",
        ).any(lower::contains)
    }

    companion object {
        private data class CssFetch(
            val url: String,
            val depth: Int,
        )

        private const val MAX_HTML_CHARS = 2_000_000
        private const val MAX_CSS_CHARS = 2_500_000
        private const val MAX_SINGLE_CSS_CHARS = 800_000
        private const val MAX_STYLESHEETS = 8
        private const val MAX_IMPORT_DEPTH = 1
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 " +
                "Chrome/131 Mobile Safari/537.36"
        private const val WECHAT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0 Mobile Safari/537.36 " +
                "MicroMessenger/8.0.55 WeChat/arm64 Weixin " +
                "NetType/WIFI Language/zh_CN ABI/arm64"

        fun parse(url: String, html: String): JSONObject {
            val styles = Regex(
                """<style\b[^>]*>([\s\S]*?)</style>""",
                RegexOption.IGNORE_CASE,
            ).findAll(html).joinToString("\n") {
                it.groupValues[1]
            }
            val css = resolveCssVariables(styles)
            val inlineStyles = Regex(
                """(?is)\bstyle\s*=\s*(?:"([^"]*)"|'([^']*)')""",
            ).findAll(html)
                .mapNotNull { match ->
                    match.groupValues
                        .drop(1)
                        .firstOrNull(String::isNotBlank)
                }
                .joinToString(";")
            val colorSignals = "$css\n$inlineStyles"
            val rules = cssRuleList(css)
            val body = tagRule(rules, html, "body")
            val h1 = tagRule(rules, html, "h1")
            val h2 = tagRule(rules, html, "h2")
            val h3 = tagRule(rules, html, "h3")
            val paragraph = tagRule(rules, html, "p")
            val quote = tagRule(rules, html, "blockquote")
            val list = tagRule(rules, html, "li")
            val link = tagRule(rules, html, "a")
            val image = tagRule(rules, html, "img")
            val table = tagRule(rules, html, "table")
            val cell = tagRule(rules, html, "td")
            val divider = tagRule(rules, html, "hr")
            val section = tagRule(rules, html, "section")
            val innerDiv = tagRule(rules, html, "div")
            val strong = tagRule(rules, html, "strong")
            val span = tagRule(rules, html, "span")
            val title = articleTitle(html)
            val host = runCatching {
                URI(url).host?.removePrefix("www.")
            }.getOrNull().orEmpty()
            val ink = colorProperty(body, "color")
                ?: colorProperty(paragraph, "color")
                ?: "#332d2f"
            val paperCandidate = opaqueColorProperty(body, "background-color")
                ?: opaqueColorProperty(body, "background")
                ?: opaqueColorProperty(section, "background-color")
                ?: opaqueColorProperty(section, "background")
                ?: "#ffffff"
            val paper = readablePaper(paperCandidate, ink)
            val accent = colorProperty(h2, "color")
                ?: colorProperty(link, "color")
                ?: colorProperty(strong, "color")
                ?: colorProperty(span, "color")
                ?: firstReadableColor(colorSignals, ink, paper)
                ?: "#a84f68"
            val accentSoft = colorProperty(
                quote,
                "background-color",
            ) ?: colorProperty(quote, "background") ?: "#f8e7ec"
            val bodyFont = (
                cssProperty(body, "font-family")
                    ?: cssProperty(section, "font-family")
                    ?: cssProperty(paragraph, "font-family")
                )
                ?.takeIf { it.length <= 160 && "url(" !in it.lowercase() }
                ?: "\"Noto Sans SC\", sans-serif"
            val headingFont = (
                cssProperty(h1, "font-family")
                    ?: cssProperty(h2, "font-family")
                )
                ?.takeIf { it.length <= 160 && "url(" !in it.lowercase() }
                ?: bodyFont
            val rawBaseSize = (
                cssProperty(paragraph, "font-size")
                    ?: cssProperty(body, "font-size")
                    ?: cssProperty(section, "font-size")
                )
            val baseSize = readableFontSize(rawBaseSize, "16px")
            val rawBodyLineHeight = cssProperty(body, "line-height")
                ?.takeIf { it.matches(Regex("""[\d.]{1,6}(?:px|em|rem|%)?""")) }
            val bodyLineHeight = normalizeLineHeight(
                rawBodyLineHeight,
                baseSize,
                "1.72",
            )
            val paragraphLineHeight = normalizeLineHeight(
                cssProperty(paragraph, "line-height")
                    ?.takeIf { it.matches(Regex("""[\d.]{1,6}(?:px|em|rem|%)?""")) },
                baseSize,
                bodyLineHeight,
            )
            val documentLineHeight =
                paragraphLineHeight.takeIf {
                    it.matches(Regex("""[\d.]{1,6}(?:em|rem|%)?"""))
                } ?: bodyLineHeight
            val headingWeight = cssProperty(h1, "font-weight")
                ?.takeIf { it.matches(Regex("""(?:normal|bold|[1-9]00)""")) }
                ?: "700"
            val radius = cssProperty(body, "border-radius")
                ?.takeIf { it.matches(Regex("""[\d.]+(?:px|rem|em|%)""")) }
                ?: "12px"
            val rawLetterSpacing = cssProperty(paragraph, "letter-spacing")
                ?: cssProperty(body, "letter-spacing")
            val letterSpacing = normalizeLetterSpacing(rawLetterSpacing)
            val paragraphMargin = normalizeParagraphMargin(
                cssProperty(paragraph, "margin")
                    ?: cssProperty(paragraph, "margin-bottom"),
            )
            val paragraphAlign = cssProperty(paragraph, "text-align")
                ?: "left"
            val paragraphIndent = cssProperty(paragraph, "text-indent")
            val h1Size = cssProperty(h1, "font-size") ?: "30px"
            val h2Size = cssProperty(h2, "font-size") ?: "23px"
            val h3Size = cssProperty(h3, "font-size") ?: "19px"
            val h1Align = cssProperty(h1, "text-align") ?: "left"
            val h2Align = cssProperty(h2, "text-align") ?: "left"
            val h3Align = cssProperty(h3, "text-align") ?: "left"
            val h1LineHeight = normalizeLineHeight(
                cssProperty(h1, "line-height"),
                h1Size,
                "1.28",
            )
            val h2LineHeight = normalizeLineHeight(
                cssProperty(h2, "line-height"),
                h2Size,
                "1.34",
            )
            val h3LineHeight = normalizeLineHeight(
                cssProperty(h3, "line-height"),
                h3Size,
                "1.45",
            )
            val h1Spacing = normalizeLetterSpacing(
                cssProperty(h1, "letter-spacing"),
            )
            val h2Spacing = cssProperty(h2, "letter-spacing") ?: h1Spacing
            val h3Spacing = cssProperty(h3, "letter-spacing") ?: h1Spacing
            val h1Margin = cssProperty(h1, "margin")
            val h2Margin = cssProperty(h2, "margin")
            val h3Margin = cssProperty(h3, "margin")
            val imageRadius = cssProperty(image, "border-radius")
                ?: radius
            val imageMargin = cssProperty(image, "margin") ?: "16px 0"
            val quoteBorder = cssProperty(quote, "border-left")
                ?: "3px solid var(--accent)"
            val quotePadding = cssProperty(quote, "padding")
                ?: "13px 15px"
            val quoteRadius = cssProperty(quote, "border-radius") ?: "0"
            val quoteColor = colorProperty(quote, "color")
            val listIndent = cssProperty(list, "padding-left")
                ?: "1.35em"
            val listLineHeight = cssProperty(list, "line-height")
            val listMargin = cssProperty(list, "margin")
            val tableBorder = cssProperty(cell, "border")
                ?: "1px solid var(--line)"
            val cellPadding = cssProperty(cell, "padding")
                ?: "8px 9px"
            val dividerColor = colorProperty(divider, "border-color")
                ?: "#e8dddf"
            val documentPadding = cssProperty(body, "padding")
            val documentBorder = cssProperty(body, "border")
            val sectionPadding = cssProperty(section, "padding")
                ?: cssProperty(innerDiv, "padding")
            val sectionBorder = cssProperty(section, "border")
                ?: cssProperty(innerDiv, "border")
            val sectionRadius = normalizeContainerRadius(
                cssProperty(section, "border-radius")
                    ?: cssProperty(innerDiv, "border-radius"),
            )
            val sectionBackground =
                opaqueColorProperty(section, "background-color")
                    ?: opaqueColorProperty(section, "background")
                    ?: opaqueColorProperty(innerDiv, "background-color")
                    ?: opaqueColorProperty(innerDiv, "background")
            val emphasisColor = colorProperty(strong, "color")
                ?: colorProperty(span, "color")
            val emphasisBackground = colorProperty(strong, "background-color")
                ?: colorProperty(span, "background-color")
            val emphasisWeight = cssProperty(strong, "font-weight")
                ?.takeIf {
                    !it.matches(Regex("""[1-5]00"""))
                }
            val cssText = listOf(
                ".journal-document {",
                "  --paper: $paper;",
                "  --ink: $ink;",
                "  --ink-secondary: $ink;",
                "  --accent: $accent;",
                "  --accent-soft: $accentSoft;",
                "  --line: $dividerColor;",
                "  --media-radius: $radius;",
                "  font-family: $bodyFont;",
                "  font-size: $baseSize;",
                "  line-height: $documentLineHeight;",
                "  letter-spacing: $letterSpacing;",
                "  background: var(--paper);",
                "  color: var(--ink);",
                documentPadding?.let {
                    "  padding: $it;"
                }.orEmpty(),
                documentBorder?.let {
                    "  border: $it;"
                }.orEmpty(),
                "}",
                ".journal-document h1 {",
                "  font-family: $headingFont;",
                "  font-weight: $headingWeight;",
                "  font-size: $h1Size;",
                "  line-height: $h1LineHeight;",
                "  letter-spacing: $h1Spacing;",
                "  text-align: $h1Align;",
                "  color: var(--ink);",
                h1Margin?.let {
                    "  margin: $it;"
                }.orEmpty(),
                "}",
                ".journal-document h2 {",
                "  font-family: $headingFont;",
                "  font-weight: $headingWeight;",
                "  font-size: $h2Size;",
                "  line-height: $h2LineHeight;",
                "  letter-spacing: $h2Spacing;",
                "  color: var(--accent);",
                "  text-align: $h2Align;",
                h2Margin?.let {
                    "  margin: $it;"
                }.orEmpty(),
                "}",
                ".journal-document h3 {",
                "  font-family: $headingFont;",
                "  font-weight: $headingWeight;",
                "  font-size: $h3Size;",
                "  line-height: $h3LineHeight;",
                "  letter-spacing: $h3Spacing;",
                "  color: var(--ink);",
                "  text-align: $h3Align;",
                h3Margin?.let {
                    "  margin: $it;"
                }.orEmpty(),
                "}",
                ".journal-document p {",
                "  margin: $paragraphMargin;",
                "  line-height: $paragraphLineHeight;",
                "  text-align: $paragraphAlign;",
                "  letter-spacing: $letterSpacing;",
                paragraphIndent?.let {
                    "  text-indent: $it;"
                }.orEmpty(),
                "}",
                ".journal-document blockquote {",
                "  border-left: $quoteBorder;",
                "  padding: $quotePadding;",
                "  border-radius: $quoteRadius;",
                "  background: var(--accent-soft);",
                quoteColor?.let {
                    "  color: $it;"
                }.orEmpty(),
                "}",
                ".journal-document a { color: var(--accent); }",
                ".journal-document ul, .journal-document ol {",
                "  padding-left: $listIndent;",
                listMargin?.let {
                    "  margin: $it;"
                }.orEmpty(),
                listLineHeight?.let {
                    "  line-height: $it;"
                }.orEmpty(),
                "}",
                emphasisColor?.let {
                    ".journal-document strong, .journal-document span " +
                        "{ color: $it; }"
                }.orEmpty(),
                emphasisBackground?.let {
                    ".journal-document strong, .journal-document span " +
                        "{ background-color: $it; }"
                }.orEmpty(),
                emphasisWeight?.let {
                    ".journal-document strong { font-weight: $it; }"
                }.orEmpty(),
                ".journal-document img, .journal-document video {",
                "  display: block;",
                "  width: 100%;",
                "  height: auto;",
                "  margin: $imageMargin;",
                "  border-radius: $imageRadius;",
                "}",
                sectionBackground?.let {
                    ".journal-document .journal-template-section {" +
                        " background: $it; }"
                }.orEmpty(),
                sectionPadding?.let {
                    ".journal-document .journal-template-section {" +
                        " padding: $it; }"
                }.orEmpty(),
                sectionBorder?.let {
                    ".journal-document .journal-template-section {" +
                        " border: $it; }"
                }.orEmpty(),
                sectionRadius?.let {
                    ".journal-document .journal-template-section {" +
                        " border-radius: $it; }"
                }.orEmpty(),
                ".journal-document .journal-template-media {" +
                    " min-height: 132px; margin: $imageMargin;" +
                    " border-radius: $imageRadius;" +
                    " background: var(--accent-soft); }",
                ".journal-document .journal-template-caption {" +
                    " color: var(--ink-secondary); font-size: 13px;" +
                    " line-height: 1.55; text-align: center; }",
                ".journal-document .journal-template-lead {" +
                    " color: var(--ink-secondary); }",
                ".journal-document table {",
                "  width: 100%;",
                "  border-collapse: collapse;",
                (cssProperty(table, "margin")?.let {
                    "  margin: $it;"
                } ?: "  margin: 18px 0;"),
                "}",
                ".journal-document th, .journal-document td {",
                "  border: $tableBorder;",
                "  padding: $cellPadding;",
                "  vertical-align: top;",
                "}",
                ".journal-document hr {",
                "  border: 0;",
                "  border-top: 1px solid var(--line);",
                "}",
            ).filter(String::isNotBlank).joinToString("\n")
            val contentHtml = articleContentHtml(html)
            val paragraphCount = countTags(contentHtml, "p")
            val headingCount =
                countTags(contentHtml, "h1") +
                    countTags(contentHtml, "h2") +
                    countTags(contentHtml, "h3")
            val imageCount = countTags(contentHtml, "img")
            val listCount =
                countTags(contentHtml, "ul") +
                    countTags(contentHtml, "ol")
            val quoteCount =
                countTags(contentHtml, "blockquote") +
                    Regex(
                        """(?is)<(?:section|div)\b[^>]*\bstyle\s*=\s*["'][^"']*border-left[^"']*["']""",
                    ).findAll(contentHtml).count()
            val sectionCount = countTags(contentHtml, "section")
            val paragraphTexts = representativeParagraphs(contentHtml, title)
            val leadText = paragraphTexts.getOrNull(0)
                ?: "A representative lead paragraph for this template."
            val bodyText = paragraphTexts.getOrNull(1)
                ?: "Body paragraphs keep the source rhythm and spacing."
            val closingText = paragraphTexts.getOrNull(2)
                ?: "Use this template with your own journal writing."
            val layoutSignals = buildList {
                if (h1Align == "center") add("Centered title")
                if (h2Align != "left") add("Aligned sections")
                if (quoteCount > 0) add("Quoted highlights")
                if (listCount > 0) add("Structured lists")
                if (imageCount > 0 || imageRadius != "0px") {
                    add("Image rhythm")
                }
                if (sectionCount > 0 || sectionBackground != null) {
                    add("Card sections")
                }
                if (inlineStyles.isNotBlank()) add("Inline emphasis")
            }.distinct().take(6)
            val structure = JSONObject()
                .put("paragraphs", paragraphCount)
                .put("headings", headingCount)
                .put("sections", sectionCount)
                .put("images", imageCount)
                .put("lists", listCount)
                .put("quotes", quoteCount)
            val sampleHtml = """
                <h1>${escapeHtml(title.ifBlank { "Imported template" })}</h1>
                <p class="journal-template-lead">${escapeHtml(leadText)}</p>
                <div class="journal-template-section">
                  <h2>Section and reading rhythm</h2>
                  <p>${escapeHtml(bodyText)}</p>
                  <blockquote><p>A memorable line keeps the source emphasis.</p></blockquote>
                  <ul><li>First reusable point</li><li>Second reusable point</li></ul>
                </div>
                <div class="journal-template-section">
                  <h3>Image and caption</h3>
                  <div class="journal-template-media"></div>
                  <p class="journal-template-caption">Image captions keep the original spacing and hierarchy.</p>
                </div>
                <hr>
                <h3>Closing</h3>
                <p>${escapeHtml(closingText)}</p>
            """.trimIndent()
            val sourceId = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                    MessageDigest.getInstance("SHA-256")
                        .digest("$url\n$title\n$cssText".toByteArray()),
                )
                .take(20)
            return JSONObject()
                .put("id", "captured-$sourceId")
                .put(
                    "name",
                    title.ifBlank { "Article template" }
                        .take(80),
                )
                .put("kind", "template")
                .put(
                    "summary",
                    if (layoutSignals.isNotEmpty()) {
                        layoutSignals.joinToString(" · ")
                    } else {
                        "A reusable reading layout from " +
                            host.ifBlank { "the linked article" } + "."
                    },
                )
                .put("css", cssText)
                .put("html", sampleHtml)
                .put("layout_signals", JSONArray(layoutSignals))
                .put("structure", structure)
                .put(
                    "tokens",
                    JSONObject()
                        .put("paper", paper)
                        .put("ink", ink)
                        .put("accent", accent)
                        .put("fontFamily", bodyFont)
                        .put("baseSize", baseSize)
                        .put("lineHeight", documentLineHeight)
                        .put("radius", radius),
                )
                .put("source_url", url)
                .put("source_name", title.ifBlank { host })
                .put("source_type", "link")
                .put("capture_source", "phone-local")
        }

        private fun tagRule(
            rules: List<CssRule>,
            html: String,
            tag: String,
        ): String = listOf(
            inlineRulesForTag(html, tag),
            cssRulesForTag(rules, tag),
        ).filter(String::isNotBlank).joinToString(";")

        private data class CssRule(
            val selector: String,
            val declarations: String,
        )

        private fun resolveCssVariables(css: String): String {
            val variables = linkedMapOf<String, String>()
            cssRuleList(css).forEach { rule ->
                Regex("""(?m)(--[A-Za-z0-9_-]+)\s*:\s*([^;}]+)""")
                    .findAll(rule.declarations)
                    .forEach { match ->
                        variables.putIfAbsent(
                            match.groupValues[1],
                            match.groupValues[2].trim(),
                        )
                    }
            }
            if (variables.isEmpty()) return css
            var resolved = css
            repeat(5) {
                val before = resolved
                resolved = Regex(
                    """var\(\s*(--[A-Za-z0-9_-]+)\s*(?:,\s*([^)]*))?\)""",
                ).replace(resolved) { match ->
                    variables[match.groupValues[1]]
                        ?: match.groupValues.getOrNull(2)
                            ?.takeIf(String::isNotBlank)
                        ?: match.value
                }
                if (resolved == before) return resolved
            }
            return resolved
        }

        private fun readableFontSize(value: String?, fallback: String): String {
            val raw = value.orEmpty().trim().lowercase()
            val px = when {
                raw.matches(Regex("""[\d.]+px""")) ->
                    raw.removeSuffix("px").toDoubleOrNull()
                raw.matches(Regex("""[\d.]+(?:em|rem)""")) ->
                    Regex("""[\d.]+""").find(raw)?.value?.toDoubleOrNull()?.times(16)
                raw.matches(Regex("""[\d.]+pt""")) ->
                    raw.removeSuffix("pt").toDoubleOrNull()?.times(4.0 / 3.0)
                else -> null
            } ?: return fallback
            return px.coerceIn(14.0, 22.0)
                .let(::formatNumber) + "px"
        }

        private fun normalizeLineHeight(
            value: String?,
            baseSize: String,
            fallback: String,
        ): String {
            val raw = value.orEmpty().trim().lowercase()
            if (raw.isBlank()) return fallback
            val basePx = Regex("""[\d.]+""")
                .find(baseSize)
                ?.value
                ?.toDoubleOrNull()
                ?: 16.0
            val ratio = when {
                raw.matches(Regex("""[\d.]+px""")) ->
                    raw.removeSuffix("px").toDoubleOrNull()?.div(basePx)
                raw.matches(Regex("""[\d.]+(?:em|rem)""")) ->
                    Regex("""[\d.]+""").find(raw)?.value?.toDoubleOrNull()
                raw.matches(Regex("""[\d.]+%""")) ->
                    raw.removeSuffix("%").toDoubleOrNull()?.div(100)
                raw.matches(Regex("""[\d.]+""")) ->
                    raw.toDoubleOrNull()
                else -> null
            } ?: return fallback
            return formatNumber(ratio.coerceIn(1.3, 2.1))
        }

        private fun normalizeLetterSpacing(value: String?): String {
            val raw = value.orEmpty().trim().lowercase()
            if (raw.isBlank() || raw == "normal") return "0"
            val normalized = when {
                raw.matches(Regex("""-?[\d.]+px""")) ->
                    raw.removeSuffix("px").toDoubleOrNull()
                        ?.coerceIn(-0.2, 0.8)
                        ?.let { formatNumber(it) + "px" }
                raw.matches(Regex("""-?[\d.]+(?:em|rem)""")) ->
                    Regex("""-?[\d.]+""").find(raw)?.value?.toDoubleOrNull()
                        ?.coerceIn(-0.02, 0.08)
                        ?.let(::formatNumber)
                        ?.plus("em")
                else -> null
            }
            return normalized ?: "0"
        }

        private fun normalizeContainerRadius(value: String?): String? {
            val raw = value.orEmpty().trim().lowercase()
            if (raw.isBlank()) return null
            return when {
                raw.matches(Regex("""[\d.]+px""")) ->
                    raw.removeSuffix("px").toDoubleOrNull()
                        ?.coerceIn(0.0, 24.0)
                        ?.let { formatNumber(it) + "px" }
                raw.matches(Regex("""[\d.]+%""")) -> {
                    val percent = raw.removeSuffix("%").toDoubleOrNull()
                    if (percent != null && percent <= 16.0) {
                        formatNumber(percent.coerceAtLeast(0.0)) + "%"
                    } else {
                        "12px"
                    }
                }
                else -> null
            }
        }

        private fun formatNumber(value: Double): String =
            String.format(java.util.Locale.US, "%.2f", value)
                .trimEnd('0')
                .trimEnd('.')

        private fun articleContentHtml(html: String): String {
            val lower = html.lowercase()
            val markers = listOf(
                "id=\"js_content\"",
                "id='js_content'",
                "class=\"rich_media_content",
                "class='rich_media_content",
            )
            val index = markers
                .map(lower::indexOf)
                .filter { it >= 0 }
                .minOrNull()
            return if (index == null) html.take(220_000)
            else html.substring(index).take(220_000)
        }

        private fun representativeParagraphs(
            html: String,
            title: String,
        ): List<String> {
            val titleText = cleanText(title)
            return Regex(
                """(?is)<p\b[^>]*>([\s\S]*?)</p>""",
            ).findAll(html)
                .map { cleanText(it.groupValues[1]) }
                .filter {
                    it.length >= 12 &&
                        it.length <= 260 &&
                        it != titleText &&
                        !it.matches(Regex("""[\d\s.,，。:：-]+"""))
                }
                .distinct()
                .take(3)
                .map { if (it.length > 180) it.take(180) + "…" else it }
                .toList()
        }

        private fun countTags(html: String, tag: String): Int =
            Regex(
                """(?is)<${Regex.escape(tag)}\b""",
            ).findAll(html).count()

        private fun cssRuleList(css: String): List<CssRule> =
            Regex("""(?is)([^{}]+)\{([^{}]*)\}""")
                .findAll(css)
                .map {
                    CssRule(
                        it.groupValues[1],
                        it.groupValues[2],
                    )
                }
                .toList()

        private fun cssRulesForTag(
            rules: List<CssRule>,
            tag: String,
        ): String =
            rules
                .filter { rule ->
                    Regex(
                        """(?:^|[\s>+~,.#:\[])${Regex.escape(tag)}""" +
                            """(?:$|[\s>+~,.#:\]])""",
                        RegexOption.IGNORE_CASE,
                    ).containsMatchIn(rule.selector)
                }
                .sortedByDescending {
                    selectorPriority(it.selector)
                }
                .joinToString(";") { it.declarations }

        private fun selectorPriority(selector: String): Int {
            if (
                Regex(
                    """(?i)rich_media|article|content|prose|post|entry""",
                ).containsMatchIn(selector)
            ) {
                return 2
            }
            return 1
        }

        private fun inlineRulesForTag(html: String, tag: String): String =
            representativeDeclarations(
                decodeCssText(
                    Regex(
                """(?is)<$tag\b[^>]*\bstyle\s*=\s*["']([^"']+)["'][^>]*>""",
            ).findAll(html).joinToString(";") {
                it.groupValues[1]
                    },
                ),
            )

        private fun representativeDeclarations(styleText: String): String {
            if (styleText.isBlank()) return ""
            val values = linkedMapOf<
                String,
                LinkedHashMap<String, Pair<Int, String>>,
                >()
            Regex("""(?i)([a-z-]+)\s*:\s*([^;]+)""")
                .findAll(styleText)
                .forEach { match ->
                    val property = match.groupValues[1].lowercase()
                    val value = decodeCssText(
                        match.groupValues[2].trim(),
                    )
                    if (value.isBlank()) return@forEach
                    val propertyValues =
                        values.getOrPut(property) { linkedMapOf() }
                    val existing = propertyValues[value]
                    propertyValues[value] = Pair(
                        (existing?.first ?: 0) + 1,
                        value,
                    )
                }
            return values.mapNotNull { (property, choices) ->
                choices.values
                    .maxByOrNull { it.first }
                    ?.second
                    ?.takeIf(String::isNotBlank)
                    ?.let { "$property: $it" }
            }.joinToString(";")
        }

        private fun articleTitle(html: String): String {
            val metaTitle = Regex("""(?is)<meta\b[^>]*>""")
                .findAll(html)
                .mapNotNull { match ->
                    val tag = match.value
                    val name = (
                        htmlAttribute(tag, "property") +
                            " " + htmlAttribute(tag, "name")
                        ).lowercase()
                    if (
                        "og:title" !in name &&
                        "twitter:title" !in name
                    ) {
                        null
                    } else {
                        htmlAttribute(tag, "content")
                    }
                }
                .firstOrNull(String::isNotBlank)
            val candidates = buildList {
                metaTitle?.let(::add)
                Regex(
                    """(?is)<h1\b[^>]*>([\s\S]*?)</h1>""",
                ).find(html)?.groupValues?.getOrNull(1)?.let(::add)
                Regex(
                    """(?is)<title\b[^>]*>([\s\S]*?)</title>""",
                ).find(html)?.groupValues?.getOrNull(1)?.let(::add)
            }.map { candidate ->
                cleanText(candidate).take(240)
            }
            return candidates.firstOrNull {
                it.isNotBlank() &&
                    it !in setOf(
                        "微信公众平台",
                        "WeChat",
                        "Weixin Official Accounts Platform",
                    )
            }.orEmpty()
        }

        private fun htmlAttribute(tag: String, name: String): String =
            Regex(
                """(?i)\b${Regex.escape(name)}\s*=\s*""" +
                    """(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
            ).find(tag)
                ?.groupValues
                ?.drop(1)
                ?.firstOrNull(String::isNotBlank)
                .orEmpty()

        private fun cleanText(value: String): String =
            value
                .replace(Regex("""(?is)<[^>]+>"""), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(Regex("""\s+"""), " ")
                .trim()

        private fun escapeHtml(value: String): String =
            value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")

        private fun cssProperty(rule: String, name: String): String? =
            Regex(
                """(?is)(?:^|;)\s*${Regex.escape(name)}\s*:\s*([^;}]+)""",
            ).find(rule)?.groupValues?.getOrNull(1)
                ?.replace(Regex("""[{}<>]"""), "")
                ?.let(::decodeCssText)
                ?.trim()
                ?.takeIf {
                    it.isNotBlank() &&
                        it.length <= 240 &&
                        "url(" !in it.lowercase() &&
                        "expression(" !in it.lowercase() &&
                        "!important" !in it.lowercase() &&
                        it.lowercase() !in setOf(
                            "inherit",
                            "initial",
                            "unset",
                            "revert",
                            "revert-layer",
                        )
                }

        private fun colorProperty(rule: String, name: String): String? =
            cssProperty(rule, name)?.let(::firstColor)

        private fun opaqueColorProperty(rule: String, name: String): String? =
            colorProperty(rule, name)?.takeIf { value ->
                val normalized = value.lowercase().replace(" ", "")
                if (!normalized.startsWith("rgba(")) {
                    return@takeIf true
                }
                val alpha = normalized
                    .removePrefix("rgba(")
                    .removeSuffix(")")
                    .substringAfterLast(',')
                    .toDoubleOrNull()
                alpha == null || alpha >= 0.9
            }

        private fun readablePaper(paper: String, ink: String): String {
            val paperLuminance = relativeLuminance(paper) ?: return "#ffffff"
            val inkLuminance = relativeLuminance(ink)
                ?: return if (paperLuminance < 0.2) "#ffffff" else paper
            val lighter = maxOf(paperLuminance, inkLuminance)
            val darker = minOf(paperLuminance, inkLuminance)
            val contrast = (lighter + 0.05) / (darker + 0.05)
            if (contrast >= 4.5) return paper
            return if (inkLuminance < 0.5) "#ffffff" else "#161616"
        }

        private fun relativeLuminance(color: String): Double? {
            val trimmed = color.trim()
            val red: Int
            val green: Int
            val blue: Int
            if (trimmed.startsWith("#")) {
                val digits = trimmed.removePrefix("#")
                val expanded = when (digits.length) {
                    3 -> digits.map { "$it$it" }.joinToString("")
                    6 -> digits
                    else -> return null
                }
                red = expanded.substring(0, 2).toIntOrNull(16) ?: return null
                green = expanded.substring(2, 4).toIntOrNull(16) ?: return null
                blue = expanded.substring(4, 6).toIntOrNull(16) ?: return null
            } else {
                val match = Regex(
                    """rgba?\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})""",
                ).find(trimmed) ?: return null
                red = match.groupValues[1].toInt()
                green = match.groupValues[2].toInt()
                blue = match.groupValues[3].toInt()
            }
            fun channel(value: Int): Double {
                val normalized = value.coerceIn(0, 255) / 255.0
                return if (normalized <= 0.04045) {
                    normalized / 12.92
                } else {
                    Math.pow((normalized + 0.055) / 1.055, 2.4)
                }
            }
            return 0.2126 * channel(red) +
                0.7152 * channel(green) +
                0.0722 * channel(blue)
        }

        private fun normalizeParagraphMargin(value: String?): String {
            val normalized = value?.trim().orEmpty()
            if (normalized.isBlank()) return "0 0 .92em"
            return if (normalized.split(Regex("""\s+""")).size == 1) {
                "0 0 $normalized"
            } else {
                normalized
            }
        }

        private fun decodeCssText(value: String): String {
            var decoded = value
            repeat(2) {
                decoded = decoded
                    .replace("&quot;", "\"")
                    .replace("&#39;", "'")
                    .replace("&apos;", "'")
                    .replace("&amp;", "&")
            }
            return decoded
        }

        private fun firstColor(value: String): String? =
            Regex("""#[0-9a-fA-F]{3,8}\b|rgba?\([^)]{5,80}\)""")
                .find(value)
                ?.value

        private fun firstReadableColor(
            css: String,
            ink: String,
            paper: String,
        ): String? =
            Regex("""#[0-9a-fA-F]{6}\b""")
                .findAll(css)
                .map { it.value.lowercase() }
                .firstOrNull {
                    it != ink.lowercase() &&
                        it != paper.lowercase()
                }
    }
}
