package com.xiaoying.journal

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import org.json.JSONObject
import org.jsoup.Jsoup

data class JournalExportAttachment(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray = ByteArray(0),
    val attachmentId: String = "",
    val href: String = "",
)

object JournalEntryExporter {
    fun renderMarkdown(
        entry: JSONObject,
        attachments: List<JournalExportAttachment> = emptyList(),
    ): String = buildString {
        val files = exportAttachments(entry, attachments)
        appendLine("# 小樱随记 · ${heading(entry)}")
        appendLine()
        appendLine(markdownBody(body(entry), files))

        val values = tags(entry)
        if (values.isNotEmpty()) {
            appendLine()
            appendLine(values.joinToString(" ") { "#$it" })
        }

        place(entry).takeIf(String::isNotBlank)?.let {
            appendLine()
            appendLine("**地点：** $it")
        }

        if (files.isNotEmpty()) {
            appendLine()
            appendLine("## 附件")
            files.forEach { file ->
                appendLine(
                    "- [${markdownLabel(file.fileName)}](" +
                        "${file.href.ifBlank { markdownTarget(file.fileName) }})",
                )
            }
        }
    }.trimEnd() + "\n"

    fun renderHtml(
        entry: JSONObject,
        template: String = "minimal",
        attachments: List<JournalExportAttachment> = emptyList(),
    ): String {
        val storedHtml = sanitizedStoredHtml(entry.optString("body_html"))
        val richHtml = storedHtml.isNotBlank()
        val article = if (richHtml) {
            RenderedArticle(
                title = storedTitle(entry, storedHtml),
                html = storedHtml.replaceFirst(
                    Regex("(?is)<h1\\b[^>]*>.*?</h1>"),
                    "",
                ).trim(),
            )
        } else {
            renderArticle(entry)
        }
        val referencedIds = if (richHtml) {
            referencedAttachmentIds(storedHtml)
        } else {
            emptySet()
        }
        val materializedHtml = if (richHtml) {
            materializeMedia(article.html, attachments)
        } else {
            article.html
        }
        val tagMarkup = tags(entry)
            .joinToString("") { "<span>${escape(it)}</span>" }
        val placeMarkup = place(entry)
            .takeIf(String::isNotBlank)
            ?.let {
                "<p class=\"place\"><span>地点</span>${escape(it)}</p>"
            }
            .orEmpty()
        val images = attachments.filter {
            it.mimeType.startsWith("image/") &&
                it.attachmentId !in referencedIds
        }
        val imageMarkup = images.joinToString("") { file ->
            val source = attachmentSource(file)
            if (source.isBlank()) return@joinToString ""
            """
                <figure>
                  <img src="${escape(source)}"
                       alt="${escape(file.fileName)}">
                  <figcaption>${escape(file.fileName)}</figcaption>
                </figure>
            """.trimIndent()
        }.takeIf(String::isNotBlank)
            ?.let { "<section class=\"gallery\">$it</section>" }
            .orEmpty()
        val files = attachments
            .filterNot {
                it.mimeType.startsWith("image/") ||
                    it.attachmentId in referencedIds
            }
        val attachmentFiles = if (attachments.isEmpty()) {
            attachmentNames(entry).map {
                JournalExportAttachment(
                    fileName = it,
                    mimeType = "",
                )
            }
        } else {
            files
        }
        val attachmentMarkup = attachmentFiles
            .takeIf(List<JournalExportAttachment>::isNotEmpty)
            ?.joinToString(
                separator = "",
                prefix = "<section class=\"files\"><h2>附件</h2><ul>",
                postfix = "</ul></section>",
            ) { file ->
                val name = escape(file.fileName)
                if (file.href.isBlank()) {
                    "<li>$name</li>"
                } else {
                    "<li><a href=\"${escape(file.href)}\">$name</a></li>"
                }
            }
            .orEmpty()
        val normalizedTemplate = when (template.lowercase()) {
            "editorial" -> "editorial"
            "journal" -> "journal"
            "wechat" -> "wechat"
            else -> "minimal"
        }
        val themeId = normalizedTheme(entry.optString("theme_id"))
        val articleMarkup = """
            <article class="post">
              <header class="hero">
                <p class="kicker">小樱随记 · ${escape(heading(entry))}</p>
                <h1>${escape(article.title)}</h1>
                <p class="meta">${escape(source(entry))}</p>
                ${tagMarkup.takeIf(String::isNotBlank)?.let { "<div class=\"tags\">$it</div>" }.orEmpty()}
              </header>
              <main class="content journal-document"
                    data-theme="$themeId">
                $materializedHtml
              </main>
              $imageMarkup
              $placeMarkup
              $attachmentMarkup
              <footer>记录于 小樱随记</footer>
            </article>
        """.trimIndent()
        val renderedArticle = if (normalizedTemplate == "wechat") {
            inlineWechatStyles(articleMarkup)
        } else {
            articleMarkup
        }
        return """
            <!doctype html>
            <html lang="zh-CN" data-template="$normalizedTemplate"
                  data-journal-theme="$themeId">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1">
              <title>${escape(article.title)}</title>
              ${templateStyle(normalizedTemplate)}
              ${journalThemeStyle(themeId)}
            </head>
            <body>
              $renderedArticle
            </body>
            </html>
        """.trimIndent().trimStart() + "\n"
    }

    fun renderWechatClipboard(
        entry: JSONObject,
        attachments: List<JournalExportAttachment> = emptyList(),
    ): JournalWechatClipboard {
        val prepared = JournalWechatExportValidator.prepare(
            renderHtml(entry, "wechat", attachments),
        )
        require(prepared.audit.ready) {
            "WeChat export validation failed: " +
                prepared.audit.errors.joinToString { it.code }
        }
        return JournalWechatClipboard(
            html = prepared.html,
            audit = prepared.audit,
        )
    }

    private data class RenderedArticle(
        val title: String,
        val html: String,
    )

    private fun renderArticle(entry: JSONObject): RenderedArticle {
        val lines = body(entry).replace("\r\n", "\n").split('\n')
        val html = mutableListOf<String>()
        var title = "随记 · ${entry.optString("local_date").ifBlank { heading(entry) }}"
        var listType = ""
        val listItems = mutableListOf<String>()

        fun flushList() {
            if (listType.isBlank()) return
            html += "<$listType>${listItems.joinToString("")}</$listType>"
            listType = ""
            listItems.clear()
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            val heading = Regex("^(#{1,3})\\s+(.+)$")
                .find(line)
            if (heading != null) {
                flushList()
                val level = heading.groupValues[1].length
                val text = heading.groupValues[2].trim()
                if (level == 1 && title.startsWith("随记 · ")) {
                    title = text
                } else {
                    val tag = "h${level.coerceAtLeast(2)}"
                    html += "<$tag>${inlineMarkup(text)}</$tag>"
                }
                continue
            }
            val task = Regex("^\\s*[-*]\\s+\\[([ xX])]\\s*(.*)$")
                .find(line)
            if (task != null) {
                flushList()
                val checked = task.groupValues[1].equals(
                    "x",
                    ignoreCase = true,
                )
                html += "<div class=\"task\"><span>${if (checked) "✓" else ""}" +
                    "</span><p>${inlineMarkup(task.groupValues[2])}</p></div>"
                continue
            }
            val bullet = Regex("^\\s*[-*]\\s+(.+)$").find(line)
            val ordered = Regex("^\\s*\\d+\\.\\s+(.+)$").find(line)
            if (bullet != null || ordered != null) {
                val nextType = if (bullet != null) "ul" else "ol"
                if (listType.isNotBlank() && listType != nextType) {
                    flushList()
                }
                listType = nextType
                listItems += "<li>${inlineMarkup(
                    (bullet ?: ordered)!!.groupValues[1],
                )}</li>"
                continue
            }
            flushList()
            val quote = Regex("^\\s*>\\s*(.*)$").find(line)
            if (quote != null) {
                html += "<blockquote>${inlineMarkup(
                    quote.groupValues[1],
                )}</blockquote>"
                continue
            }
            if (line.isBlank()) continue
            html += "<p>${inlineMarkup(line)}</p>"
        }
        flushList()
        return RenderedArticle(
            title = title,
            html = html.joinToString(""),
        )
    }

    private fun inlineMarkup(value: String): String {
        var text = escape(value)
        text = Regex("`([^`]+)`").replace(text) {
            "<code>${it.groupValues[1]}</code>"
        }
        text = Regex("\\*\\*([^*]+)\\*\\*").replace(text) {
            "<strong>${it.groupValues[1]}</strong>"
        }
        text = Regex("(^|[^*])\\*([^*\\n]+)\\*").replace(text) {
            "${it.groupValues[1]}<em>${it.groupValues[2]}</em>"
        }
        text = Regex(
            "\\[([^]]+)]\\((https?://[^)\\s]+)\\)",
        ).replace(text) {
            "<a href=\"${it.groupValues[2]}\" rel=\"noopener\">" +
                "${it.groupValues[1]}</a>"
        }
        return text
    }

    private fun markdownBody(
        value: String,
        attachments: List<JournalExportAttachment>,
    ): String {
        val byId = attachments
            .filter { it.attachmentId.isNotBlank() }
            .associateBy(JournalExportAttachment::attachmentId)
        return value
            .replace(
                Regex(
                    "(!?\\[[^]]*])\\(attachment:([^)]+)\\)",
                    RegexOption.IGNORE_CASE,
                )
            ) { match ->
                val label = match.groupValues[1]
                val target = byId[match.groupValues[2]]
                    ?.let { it.href.ifBlank { markdownTarget(it.fileName) } }
                    .orEmpty()
                if (target.isBlank()) label else "$label($target)"
            }
            .replace(
                Regex(
                    "\\[([^]]+)]\\((?:xiaoying://|content://|file://)[^)]+\\)",
                    RegexOption.IGNORE_CASE,
                )
            ) { match ->
                match.groupValues[1]
            }
            .replace(
                Regex(
                    "\\[\\[([^]]+)]]",
                )
            ) { match ->
                match.groupValues[1]
            }
    }

    private fun exportAttachments(
        entry: JSONObject,
        attachments: List<JournalExportAttachment>,
    ): List<JournalExportAttachment> {
        if (attachments.isNotEmpty()) return attachments
        val source = entry.optJSONArray("attachments") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                val attachment = source.optJSONObject(index) ?: continue
                val fileName = attachment.optString("file_name")
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?: continue
                add(
                    JournalExportAttachment(
                        fileName = fileName,
                        mimeType = attachment.optString("mime_type"),
                        attachmentId = attachment.optString("id"),
                        href = markdownTarget(fileName),
                    ),
                )
            }
        }
    }

    private fun sanitizedStoredHtml(value: String): String {
        if (value.isBlank()) return ""
        var html = value.trim()
        html = html.replace(
            Regex("(?is)<script\\b[^>]*>.*?</script>"),
            "",
        )
        html = html.replace(
            Regex("(?is)<(?:iframe|object|embed|form)\\b[^>]*>.*?</(?:iframe|object|embed|form)>"),
            "",
        )
        html = html.replace(
            Regex("(?i)\\s+on[a-z0-9_-]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"),
            "",
        )
        html = html.replace(
            Regex("(?i)\\s+href\\s*=\\s*(?:\"\\s*xiaoying://[^\"]*\"|'\\s*xiaoying://[^']*')"),
            "",
        )
        html = html.replace(
            Regex("(?i)javascript:"),
            "",
        )
        html = html.replace(
            Regex("(?i)\\s+(?:contenteditable|spellcheck|draggable)\\s*=\\s*(?:\"[^\"]*\"|'[^']*')"),
            "",
        )
        return html.trim()
    }

    private fun storedTitle(entry: JSONObject, html: String): String {
        val match = Regex("(?is)<h1\\b[^>]*>(.*?)</h1>").find(html)
        val richTitle = match?.groupValues?.get(1)
            ?.replace(Regex("(?is)<[^>]+>"), " ")
            ?.replace("&nbsp;", " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            .orEmpty()
        return richTitle.takeIf(String::isNotBlank)
            ?: "随记 · ${entry.optString("local_date").ifBlank { heading(entry) }}"
    }

    private fun referencedAttachmentIds(html: String): Set<String> =
        Regex("(?i)data-attachment-id\\s*=\\s*(?:\"([^\"]+)\"|'([^']+)')")
            .findAll(html)
            .mapNotNull { match ->
                match.groupValues[1].ifBlank { match.groupValues[2] }
                    .trim()
                    .takeIf(String::isNotBlank)
            }
            .toSet()

    private fun materializeMedia(
        html: String,
        attachments: List<JournalExportAttachment>,
    ): String {
        val byId = attachments
            .filter { it.attachmentId.isNotBlank() }
            .associateBy(JournalExportAttachment::attachmentId)
        return Regex("(?is)<(?:img|video)\\b[^>]*>").replace(html) { match ->
            var tag = match.value
            val attachmentId = attribute(tag, "data-attachment-id")
            val attachment = byId[attachmentId]
            val source = attachment?.let(::attachmentSource).orEmpty()
            tag = if (source.isNotBlank()) {
                replaceAttribute(tag, "src", source)
            } else if (
                attribute(tag, "src").startsWith("content://") ||
                attribute(tag, "src").startsWith("file://")
            ) {
                removeAttribute(tag, "src")
            } else {
                tag
            }
            removeAttribute(tag, "srcset")
        }
    }

    private fun attachmentSource(file: JournalExportAttachment): String {
        if (file.href.isNotBlank()) return file.href
        if (file.bytes.isEmpty()) return ""
        val encoded = Base64.getEncoder().encodeToString(file.bytes)
        return "data:${file.mimeType.ifBlank { "application/octet-stream" }};base64,$encoded"
    }

    private fun attribute(tag: String, name: String): String {
        val match = Regex(
            "(?i)\\b${Regex.escape(name)}\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')",
        ).find(tag) ?: return ""
        return match.groupValues[1].ifBlank { match.groupValues[2] }
    }

    private fun replaceAttribute(tag: String, name: String, value: String): String {
        val pattern = Regex(
            "(?i)(\\b${Regex.escape(name)}\\s*=\\s*)(?:\"[^\"]*\"|'[^']*')",
        )
        return if (pattern.containsMatchIn(tag)) {
            pattern.replace(tag) { match ->
                match.groupValues[1] + "\"${escape(value)}\""
            }
        } else {
            val ending = Regex("(?i)\\s*/?>$").find(tag)
            if (ending == null) {
                "$tag $name=\"${escape(value)}\">"
            } else {
                tag.substring(0, ending.range.first) +
                    " $name=\"${escape(value)}\"" +
                    ending.value
            }
        }
    }

    private fun removeAttribute(tag: String, name: String): String =
        tag.replace(
            Regex(
                "(?i)\\s+${Regex.escape(name)}\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)",
            ),
            "",
        )

    private fun templateStyle(template: String): String {
        val theme = when (template) {
            "editorial" -> """
                --paper:#f4efe6;--ink:#211f1b;--muted:#726b60;
                --accent:#8f4358;--rule:#cfc4b4;--soft:#e9dfd1;
                --heading:"Noto Serif SC","Songti SC",serif;
                --body:"Noto Sans SC","PingFang SC",sans-serif;
                --article-width:820px;--image-radius:0;
            """.trimIndent()
            "journal" -> """
                --paper:#fff8f4;--ink:#342c2b;--muted:#8e7778;
                --accent:#a65f72;--rule:#ead7da;--soft:#f8e9ed;
                --heading:"Noto Serif SC","Songti SC",serif;
                --body:"Noto Sans SC","PingFang SC",sans-serif;
                --article-width:720px;--image-radius:10px;
            """.trimIndent()
            "wechat" -> """
                --paper:#fafafa;--ink:#383838;--muted:#666666;
                --accent:#6e6248;--rule:#d9ceb0;--soft:#f4ecd7;
                --heading:-apple-system,"SF Pro Display","Noto Sans SC",sans-serif;
                --body:-apple-system,"SF Pro Text","Noto Sans SC",sans-serif;
                --article-width:700px;--image-radius:12px;
            """.trimIndent()
            else -> """
                --paper:#ffffff;--ink:#171717;--muted:#696969;
                --accent:#1f1f1f;--rule:#dedede;--soft:#f3f3f3;
                --heading:-apple-system,"SF Pro Display","Noto Sans SC",sans-serif;
                --body:-apple-system,"SF Pro Text","Noto Sans SC",sans-serif;
                --article-width:700px;--image-radius:4px;
            """.trimIndent()
        }
        return """
            <style>
              :root{$theme}
              *{box-sizing:border-box}
              html{color-scheme:light;background:var(--paper)}
              body{margin:0;background:var(--paper);color:var(--ink);
                font-family:var(--body);font-size:17px;line-height:1.78}
              .post{width:min(100%,var(--article-width));margin:0 auto;
                padding:clamp(28px,6vw,72px) clamp(20px,5vw,42px) 54px}
              .hero{padding-bottom:26px;border-bottom:1px solid var(--rule)}
              .kicker{margin:0 0 14px;color:var(--accent);font-size:11px;
                font-weight:750;letter-spacing:.12em;text-transform:uppercase}
              h1,h2,h3{font-family:var(--heading);text-wrap:balance}
              h1{margin:0;font-size:clamp(34px,7vw,58px);line-height:1.18;
                letter-spacing:-.04em}
              .meta{margin:16px 0 0;color:var(--muted);font-size:12px}
              .tags{display:flex;flex-wrap:wrap;gap:7px;margin-top:14px}
              .tags span{padding:3px 8px;border:1px solid var(--rule);
                border-radius:999px;color:var(--accent);font-size:11px}
              .content{padding-top:28px;overflow-wrap:anywhere}
              .content>p{margin:0 0 1em}
              .content h2{margin:1.7em 0 .55em;font-size:28px;line-height:1.35}
              .content h3{margin:1.4em 0 .45em;font-size:22px}
              .content ul,.content ol{margin:.7em 0 1.1em;padding-left:1.35em}
              .content li{margin:.35em 0}
              blockquote{margin:1.4em 0;padding:14px 18px;
                border-left:3px solid var(--accent);background:var(--soft);
                font-family:var(--heading);font-size:20px;line-height:1.65}
              code{padding:2px 5px;border-radius:4px;background:var(--soft);
                font-family:ui-monospace,monospace;font-size:.9em}
              a{color:var(--accent);text-underline-offset:3px}
              .task{display:flex;gap:9px;margin:.55em 0;align-items:flex-start}
              .task>span{width:17px;height:17px;flex:none;margin-top:5px;
                border:1px solid var(--rule);border-radius:3px;
                display:grid;place-items:center;color:var(--accent);font-size:11px}
              .task p{margin:0}
              .gallery{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));
                gap:12px;margin:30px 0 12px}
              .gallery figure:only-child{grid-column:1/-1}
              figure{margin:0;min-width:0}
              figure img{display:block;width:100%;height:auto;max-height:78vh;
                object-fit:contain;border-radius:var(--image-radius);
                background:var(--soft)}
              figcaption{margin-top:6px;color:var(--muted);font-size:11px}
              .place{display:flex;gap:8px;margin:24px 0 0;padding-top:16px;
                border-top:1px solid var(--rule);color:var(--muted);font-size:13px}
              .place span{color:var(--accent);font-weight:750}
              .files{margin-top:24px;color:var(--muted);font-size:13px}
              .files h2{color:var(--ink);font-size:18px}
              .files ul{padding-left:20px}
              footer{margin-top:38px;padding-top:16px;border-top:1px solid var(--rule);
                color:var(--muted);font-size:11px;letter-spacing:.08em}
              [data-template="editorial"] .post{padding-top:clamp(42px,8vw,90px)}
              [data-template="editorial"] .hero{
                border-top:8px solid var(--ink);padding-top:28px}
              [data-template="editorial"] .content>p:first-of-type::first-letter{
                float:left;margin:.08em .12em 0 0;color:var(--accent);
                font-family:var(--heading);font-size:3.2em;line-height:.82}
              [data-template="journal"] body{font-size:18px;line-height:1.88}
              [data-template="journal"] .hero{
                padding:24px 24px 28px;background:var(--soft);
                border:1px solid var(--rule);border-bottom:0}
              [data-template="journal"] .content{padding-top:30px}
              [data-template="minimal"] h1{font-weight:760}
              [data-template="minimal"] .kicker{color:var(--muted)}
              @media(max-width:560px){
                .gallery{grid-template-columns:1fr}
                blockquote{font-size:18px}
              }
              @media print{
                body{font-size:12pt}
                .post{max-width:none;padding:0}
                a{color:inherit;text-decoration:none}
                figure,blockquote{break-inside:avoid}
              }
            </style>
        """.trimIndent()
    }

    private fun inlineWechatStyles(articleMarkup: String): String {
        val body = Jsoup.parseBodyFragment(articleMarkup).body()
        val theme = JournalWechatSafePalette.warm
        val sageSoft = JournalWechatSafePalette.SAGE_SOFT
        val sageBorder = JournalWechatSafePalette.SAGE_BORDER
        body.select("style,link").remove()
        body.select("article").attr(
            "style",
            "max-width:100%;margin:0 auto;padding:0 4px;" +
                "background:${theme.surface};color:${theme.body};" +
                "font-family:-apple-system,BlinkMacSystemFont," +
                "\"Noto Sans SC\",\"PingFang SC\",sans-serif;" +
                "font-size:16px;line-height:1.8;",
        )
        body.select(".hero").attr(
            "style",
            "padding:0 0 20px;margin:0 0 24px;" +
                "border-bottom:1px solid ${theme.border};",
        )
        body.select(".kicker").attr(
            "style",
            "margin:0 0 10px;color:${theme.accent};font-size:12px;" +
                "line-height:1.5;font-weight:600;letter-spacing:.08em;",
        )
        body.select("h1").attr(
            "style",
            "margin:0 0 20px;color:${theme.heading};font-size:28px;" +
                "line-height:1.35;font-weight:700;text-align:left;",
        )
        body.select("h2").attr(
            "style",
            "margin:28px 0 12px;color:${theme.heading};font-size:22px;" +
                "line-height:1.4;font-weight:700;",
        )
        body.select("h3").attr(
            "style",
            "margin:24px 0 10px;color:${theme.heading};font-size:18px;" +
                "line-height:1.5;font-weight:700;",
        )
        body.select(".meta").attr(
            "style",
            "margin:10px 0 0;color:${theme.muted};font-size:12px;" +
                "line-height:1.6;",
        )
        body.select(".tags").attr(
            "style",
            "margin:12px 0 0;display:block;",
        )
        body.select(".tags span").attr(
            "style",
            "display:inline-block;margin:0 6px 6px 0;padding:2px 8px;" +
                "border:1px solid $sageBorder;border-radius:999px;" +
                "color:${theme.heading};background:$sageSoft;font-size:12px;",
        )
        body.select("p").attr(
            "style",
            "margin:0 0 18px;color:${theme.body};font-size:16px;" +
                "line-height:1.85;letter-spacing:.2px;",
        )
        body.select("blockquote").attr(
            "style",
            "margin:20px 0;padding:16px;border-radius:12px;" +
                "border-left:3px solid ${theme.accent};" +
                "background:${theme.soft};color:${theme.heading};" +
                "font-size:16px;line-height:1.75;",
        )
        body.select("ul,ol").attr(
            "style",
            "margin:12px 0 18px;padding-left:24px;color:${theme.body};",
        )
        body.select("li").attr(
            "style",
            "margin:5px 0;font-size:16px;line-height:1.75;",
        )
        body.select("a").attr(
            "style",
            "color:${theme.accent};text-decoration:underline;",
        )
        body.select("code").attr(
            "style",
            "padding:2px 5px;border-radius:6px;" +
                "background:${theme.soft};color:${theme.heading};" +
                "font-family:monospace;font-size:14px;",
        )
        body.select("pre").attr(
            "style",
            "margin:18px 0;padding:14px;overflow:auto;" +
                "border-radius:12px;" +
                "background:${JournalWechatSafePalette.CODE_BACKGROUND};" +
                "color:${JournalWechatSafePalette.CODE_TEXT};" +
                "font-family:monospace;font-size:14px;line-height:1.65;",
        )
        body.select(".gallery").attr(
            "style",
            "display:block;margin:24px 0 10px;",
        )
        body.select("figure").attr(
            "style",
            "display:block;margin:0 0 18px;",
        )
        body.select("img").attr(
            "style",
            "display:block;width:100%;height:auto;margin:0 auto;" +
                "border-radius:12px;",
        )
        body.select("figcaption").attr(
            "style",
            "margin-top:6px;color:${theme.muted};font-size:12px;" +
                "line-height:1.5;text-align:center;",
        )
        body.select(".task").attr(
            "style",
            "margin:10px 0;color:${theme.body};",
        )
        body.select(".task p").attr(
            "style",
            "margin:0;color:${theme.body};font-size:16px;line-height:1.75;",
        )
        body.select(".place").attr(
            "style",
            "margin:24px 0 0;padding-top:14px;" +
                "border-top:1px solid ${theme.border};" +
                "color:${theme.muted};font-size:13px;",
        )
        body.select(".place span").attr(
            "style",
            "color:${theme.accent};font-weight:700;",
        )
        body.select(".files").attr(
            "style",
            "margin-top:24px;color:${theme.muted};font-size:13px;",
        )
        body.select(".files h2").attr(
            "style",
            "margin:0 0 10px;color:${theme.heading};font-size:18px;",
        )
        body.select("footer").attr(
            "style",
            "margin-top:32px;padding-top:14px;" +
                "border-top:1px solid ${theme.border};" +
                "color:${theme.muted};" +
                "font-size:11px;line-height:1.5;",
        )
        return body.html()
    }

    private fun journalThemeStyle(themeId: String): String = when (themeId) {
        "sakura-paper" -> themeRule(
            themeId,
            paper = "#fffaf8",
            raised = "#faf2f1",
            ink = "#342f30",
            secondary = "#685e61",
            accent = "#a34a63",
            accentSoft = "#f4e7e9",
            line = "#eadfe1",
        )
        "journal-cream" -> themeRule(
            themeId,
            paper = "#fbf7ef",
            raised = "#f4ede2",
            ink = "#342f2b",
            secondary = "#6b6159",
            accent = "#8f5948",
            accentSoft = "#f2e8df",
            line = "#e5dccf",
        )
        "quiet-rose" -> themeRule(
            themeId,
            paper = "#fbf2f3",
            raised = "#f5e8ea",
            ink = "#352f31",
            secondary = "#6d5f63",
            accent = "#9f4861",
            accentSoft = "#f0dfe3",
            line = "#e6d7da",
        )
        "graphite-night" -> themeRule(
            themeId,
            paper = "#161415",
            raised = "#211d1f",
            ink = "#f3ecee",
            secondary = "#c8bdc0",
            accent = "#e394aa",
            accentSoft = "#30252a",
            line = "#392f32",
            dark = true,
        )
        else -> ""
    }

    private fun themeRule(
        themeId: String,
        paper: String,
        raised: String,
        ink: String,
        secondary: String,
        accent: String,
        accentSoft: String,
        line: String,
        dark: Boolean = false,
    ): String = """
        <style>
          html[data-journal-theme="$themeId"]{
            color-scheme:${if (dark) "dark" else "light"};
            --paper:$paper;--ink:$ink;--muted:$secondary;
            --accent:$accent;--rule:$line;--soft:$accentSoft
          }
          .journal-document[data-theme="$themeId"]{
            --paper:$paper;--paper-raised:$raised;--ink:$ink;
            --ink-secondary:$secondary;--accent:$accent;
            --accent-soft:$accentSoft;--line:$line
          }
        </style>
    """.trimIndent()

    private fun normalizedTheme(value: String): String = when (
        value.trim().lowercase()
    ) {
        "sakura-paper",
        "journal-cream",
        "quiet-rose",
        "graphite-night",
        -> value.trim().lowercase()
        else -> "plain"
    }

    fun fileStem(entry: JSONObject): String {
        val date = entry.optString("local_date").ifBlank { "note" }
        val time = createdTime(entry).replace(":", "")
        return ("xiaoying-$date" + time.takeIf(String::isNotBlank)?.let { "-$it" }.orEmpty())
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "xiaoying-note" }
    }

    fun attachmentNames(entry: JSONObject): List<String> {
        val values = entry.optJSONArray("attachments") ?: return emptyList()
        return buildList {
            for (index in 0 until values.length()) {
                values.optJSONObject(index)
                    ?.optString("file_name")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun body(entry: JSONObject): String =
        entry.optString("body")
            .ifBlank { entry.optString("transcript") }
            .trim()

    private fun heading(entry: JSONObject): String {
        val date = entry.optString("local_date").ifBlank { "随记" }
        val time = createdTime(entry)
        return if (time.isBlank()) date else "$date $time"
    }

    private fun createdTime(entry: JSONObject): String {
        val raw = entry.optString("created_at_utc").trim()
        if (raw.isBlank()) return ""
        return runCatching {
            Instant.parse(raw)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .format(DateTimeFormatter.ofPattern("HH:mm"))
        }.getOrDefault("")
    }

    private fun source(entry: JSONObject): String =
        entry.optString("source_name")
            .ifBlank { entry.optString("source_device") }
            .trim()

    private fun tags(entry: JSONObject): List<String> {
        val values = entry.optJSONArray("tags") ?: return emptyList()
        return buildList {
            for (index in 0 until values.length()) {
                values.optString(index)
                    .trim()
                    .removePrefix("#")
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun place(entry: JSONObject): String = listOf(
        entry.optString("place_name").trim(),
        entry.optString("place_address").trim(),
    ).filter(String::isNotBlank)
        .distinct()
        .joinToString(" · ")

    private fun markdownLabel(value: String): String =
        value.replace("\\", "\\\\")
            .replace("[", "\\[")
            .replace("]", "\\]")

    private fun markdownTarget(value: String): String =
        value.replace(" ", "%20")
            .replace("(", "%28")
            .replace(")", "%29")

    private fun escape(value: String): String = buildString {
        value.forEach { character ->
            append(
                when (character) {
                    '&' -> "&amp;"
                    '<' -> "&lt;"
                    '>' -> "&gt;"
                    '"' -> "&quot;"
                    '\'' -> "&#39;"
                    else -> character
                },
            )
        }
    }
}
