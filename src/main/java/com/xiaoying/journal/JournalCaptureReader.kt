package com.xiaoying.journal

import java.net.URI
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.select.Elements

data class JournalCaptureImageRef(
    val url: String,
    val alt: String,
)

data class JournalCaptureContent(
    val title: String,
    val text: String,
    val reader: String,
    val images: List<JournalCaptureImageRef> = emptyList(),
)

object JournalCaptureReader {
    fun extract(url: String, html: String): JournalCaptureContent {
        val document = Jsoup.parse(html, url)
        val host = runCatching { URI(url).host }.getOrNull()
            .orEmpty()
            .lowercase()
            .removePrefix("www.")
        val dedicated = when {
            host == "mp.weixin.qq.com" -> wechat(document, url)
            host.endsWith("xiaohongshu.com") ->
                xiaohongshu(document, url)
            host == "x.com" || host.endsWith("twitter.com") ->
                x(document, url)
            host.endsWith("zhihu.com") -> zhihu(document, url)
            else -> null
        }
        if (dedicated?.text?.isNotBlank() == true) return dedicated
        return generic(document, url)
    }

    private fun wechat(document: Document, url: String) =
        selectContent(
            document,
            url,
            "wechat",
            "h1#activity-name,meta[property=og:title]",
            "#js_content,.rich_media_content,#js_article",
        )

    private fun xiaohongshu(document: Document, url: String) =
        selectContent(
            document,
            url,
            "xiaohongshu",
            "meta[property=og:title],.title",
            "#detail-desc,.note-content,.note-text,.desc",
        )

    private fun x(document: Document, url: String) =
        selectContent(
            document,
            url,
            "x",
            "meta[property=og:title],h1",
            "[data-testid=tweetText]",
            "article[data-testid=tweet]",
        )

    private fun zhihu(document: Document, url: String) =
        selectContent(
            document,
            url,
            "zhihu",
            "meta[property=og:title],.Post-Title,.QuestionHeader-title,h1",
            ".RichText,.Post-RichText,[itemprop=articleBody]," +
                ".QuestionAnswer-content",
        )

    private fun selectContent(
        document: Document,
        url: String,
        reader: String,
        titleSelector: String,
        contentSelector: String,
        imageSelector: String = contentSelector,
    ): JournalCaptureContent? {
        val selectedTitle = document.selectFirst(titleSelector)
            ?.let {
                if (it.tagName() == "meta") it.attr("content") else it.text()
            }
            ?.trim()
            ?.takeIf(String::isNotBlank)
        val text = document.select(contentSelector)
            .mapNotNull { node ->
                if (
                    node.select("p,li,blockquote,pre,h1,h2,h3").isEmpty()
                ) {
                    cleanText(node)
                } else {
                    node.select("p,li,blockquote,pre,h1,h2,h3")
                        .mapNotNull(::cleanText)
                        .joinToString("\n")
                        .takeIf(String::isNotBlank)
                }
            }
            .distinct()
            .joinToString("\n")
        if (text.isBlank()) return null
        return JournalCaptureContent(
            title = selectedTitle ?: title(document, url),
            text = text,
            reader = reader,
            images = resolveImages(document.select(imageSelector)),
        )
    }

    internal fun generic(
        document: Document,
        url: String,
    ): JournalCaptureContent {
        document.select(
            "script,style,noscript,svg,nav,footer,aside,form,button",
        ).remove()
        val root = document
            .select("article,main,[role=main]")
            .maxByOrNull(::contentScore)
            ?.takeIf { contentScore(it) > 0 }
            ?: document.body()
        val blocks = root
            .select("h1,h2,h3,h4,h5,h6,p,li,blockquote,pre")
            .filter { element ->
                element
                    .children()
                    .select("h1,h2,h3,h4,h5,h6,p,li,blockquote,pre")
                    .isEmpty()
            }
        val text = if (blocks.isNotEmpty()) {
            blocks.mapNotNull(::cleanText)
                .filter(String::isNotBlank)
                .joinToString("\n")
        } else {
            cleanText(root).orEmpty()
        }
        return JournalCaptureContent(
            title = title(document, url),
            text = text,
            reader = "generic",
            images = resolveImages(root.select("img")),
        )
    }

    internal fun title(document: Document, url: String): String =
        document.selectFirst("meta[property=og:title]")
            ?.attr("content")
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: document.selectFirst("h1")
                ?.text()
                ?.trim()
                ?.takeIf(String::isNotBlank)
            ?: document.title().trim().takeIf(String::isNotBlank)
            ?: runCatching { URI(url).host }.getOrNull().orEmpty()

    internal fun cleanText(element: Element): String? =
        element.text()
            .replace('\u00a0', ' ')
            .replace(Regex("[ \\t]+"), " ")
            .trim()
            .takeIf(String::isNotBlank)

    private fun contentScore(element: Element): Int =
        element.select("p,li,blockquote,pre,h1,h2,h3")
            .sumOf { it.text().trim().length }

    private fun resolveImages(nodes: Elements): List<JournalCaptureImageRef> =
        nodes
            .flatMap { it.select("img") }
            .mapNotNull(::resolveImage)
            .distinctBy { it.url }
            .take(MAX_IMAGES)

    private fun resolveImage(image: Element): JournalCaptureImageRef? {
        val attribute = listOf(
            "data-src",
            "data-original",
            "src",
        ).firstOrNull {
            image.attr(it).trim().isNotBlank() &&
                !image.attr(it).trim().startsWith("data:", true)
        }
        val resolved = attribute
            ?.let(image::absUrl)
            ?.takeIf(String::isNotBlank)
            ?: resolveSrcset(image)
            ?: return null
        val uri = runCatching { URI(resolved) }.getOrNull() ?: return null
        if (
            !uri.scheme.equals("http", true) &&
            !uri.scheme.equals("https", true)
        ) {
            return null
        }
        return JournalCaptureImageRef(
            url = resolved,
            alt = image.attr("alt")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(240),
        )
    }

    private fun resolveSrcset(image: Element): String? {
        val candidate = image.attr("srcset")
            .split(',')
            .firstOrNull()
            ?.trim()
            ?.substringBefore(' ')
            ?.takeIf(String::isNotBlank)
            ?: return null
        return runCatching {
            URI(image.baseUri()).resolve(candidate).toString()
        }.getOrNull()
    }

    private const val MAX_IMAGES = 20
}
