package com.xiaoying.journal

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Tag

data class JournalWechatIssue(
    val code: String,
    val message: String,
    val count: Int = 1,
)

data class JournalWechatAudit(
    val errors: List<JournalWechatIssue>,
    val warnings: List<JournalWechatIssue>,
    val leafCount: Int,
    val inlineStyledCount: Int,
    val textRetention: Double,
) {
    val ready: Boolean
        get() = errors.isEmpty()
}

data class JournalWechatPrepared(
    val html: String,
    val audit: JournalWechatAudit,
)

data class JournalWechatClipboard(
    val html: String,
    val audit: JournalWechatAudit,
)

object JournalWechatExportValidator {
    private val forbiddenTags = listOf(
        "div",
        "style",
        "script",
        "iframe",
        "form",
        "input",
        "button",
        "canvas",
    )
    private val allowedAttributes = setOf(
        "style",
        "src",
        "alt",
        "title",
        "href",
        "colspan",
        "rowspan",
        "leaf",
    )
    private val unsafeCss = listOf(
        Regex(
            "position\\s*:\\s*(?:fixed|absolute|sticky)",
            RegexOption.IGNORE_CASE,
        ),
        Regex("float\\s*:", RegexOption.IGNORE_CASE),
        Regex("display\\s*:\\s*grid", RegexOption.IGNORE_CASE),
        Regex("(?:@media|@keyframes)", RegexOption.IGNORE_CASE),
        Regex("var\\s*\\(", RegexOption.IGNORE_CASE),
        Regex(
            "white-space\\s*:\\s*pre(?:\\s*;|$)",
            RegexOption.IGNORE_CASE,
        ),
    )

    fun validate(
        fragment: String,
        sourceFragment: String = fragment,
    ): JournalWechatAudit {
        val body = Jsoup.parseBodyFragment(fragment).body()
        val sourceText = normalizedText(
            Jsoup.parseBodyFragment(sourceFragment).body().text(),
        )
        val outputText = normalizedText(body.text())
        val retention = if (sourceText.isEmpty()) {
            1.0
        } else {
            (outputText.length.toDouble() / sourceText.length)
                .coerceAtMost(1.0)
        }
        val errors = mutableListOf<JournalWechatIssue>()
        val warnings = mutableListOf<JournalWechatIssue>()

        forbiddenTags.forEach { tag ->
            val count = body.select(tag).size
            if (count > 0) {
                errors += JournalWechatIssue(
                    "wechat-$tag",
                    "Replace <$tag> with WeChat-compatible inline markup.",
                    count,
                )
            }
        }
        val classCount = body.allElements.count { it.hasAttr("class") }
        if (classCount > 0) {
            errors += JournalWechatIssue(
                "wechat-class",
                "WeChat strips class attributes; use inline styles.",
                classCount,
            )
        }
        val idCount = body.allElements.count { it.hasAttr("id") }
        if (idCount > 0) {
            errors += JournalWechatIssue(
                "wechat-id",
                "WeChat strips id attributes.",
                idCount,
            )
        }
        var unsafeCount = 0
        var gradientCount = 0
        body.allElements.forEach { element ->
            val style = element.attr("style")
            if (style.isNotBlank()) {
                if (unsafeCss.any { it.containsMatchIn(style) }) {
                    unsafeCount += 1
                }
                gradientCount += Regex(
                    "(?:linear|radial)-gradient\\s*\\(",
                    RegexOption.IGNORE_CASE,
                ).findAll(style).count()
            }
        }
        if (unsafeCount > 0) {
            errors += JournalWechatIssue(
                "wechat-unsafe-css",
                "Remove positioning, grid, variables or unsupported whitespace CSS.",
                unsafeCount,
            )
        }
        val unwrapped = countUnwrappedText(body)
        if (unwrapped > 0) {
            errors += JournalWechatIssue(
                "wechat-unwrapped-text",
                "Wrap visible text in <span leaf=\"\"> for paste fidelity.",
                unwrapped,
            )
        }
        if (sourceText.length >= 4 && retention < 0.98) {
            errors += JournalWechatIssue(
                "wechat-text-loss",
                "Export dropped visible text from the rendered article.",
            )
        }
        if (gradientCount > 0) {
            warnings += JournalWechatIssue(
                "wechat-gradient",
                "Gradient backgrounds may trigger WeChat dark-mode warnings.",
                gradientCount,
            )
        }
        val localImages = body.select("img").count {
            val source = it.attr("src").trim()
            !source.startsWith("http://", ignoreCase = true) &&
                !source.startsWith("https://", ignoreCase = true)
        }
        if (localImages > 0) {
            warnings += JournalWechatIssue(
                "wechat-image-reupload",
                "WeChat may require local photos to be re-uploaded after paste.",
                localImages,
            )
        }
        val unsupportedMedia = body.select("video,audio,svg").size
        if (unsupportedMedia > 0) {
            warnings += JournalWechatIssue(
                "wechat-embedded-media",
                "WeChat may not preserve video, audio or SVG nodes on paste.",
                unsupportedMedia,
            )
        }
        return JournalWechatAudit(
            errors = errors,
            warnings = warnings,
            leafCount = body.select("span[leaf]").size,
            inlineStyledCount = body.allElements.count { it.hasAttr("style") },
            textRetention = retention,
        )
    }

    fun prepare(fullHtml: String): JournalWechatPrepared {
        val document = Jsoup.parse(fullHtml)
        document.outputSettings().prettyPrint(false)
        val article = document.selectFirst("article.post")
        if (article != null) {
            return prepareRoot(article, article.outerHtml())
        }
        val sourceFragment = document.body().html()
        return prepareRoot(wrapRoot(document.body()), sourceFragment)
    }

    fun prepareFragment(fragment: String): JournalWechatPrepared {
        val document = Jsoup.parseBodyFragment(fragment)
        document.outputSettings().prettyPrint(false)
        val root = wrapRoot(document.body())
        return prepareRoot(root, root.outerHtml())
    }

    private fun prepareRoot(
        root: Element,
        sourceFragment: String,
    ): JournalWechatPrepared {
        root.select(
            "script,style,link,iframe,object,embed,form,input,button,canvas",
        ).remove()
        root.tagName("section")
        root.select("div").forEach { it.tagName("section") }
        root.allElements.forEach { element ->
            val attributeKeys = element.attributes()
                .asList()
                .map { it.key }
            attributeKeys.forEach { name ->
                if (name.lowercase() !in allowedAttributes) {
                    element.removeAttr(name)
                }
            }
            val style = element.attr("style")
            if (style.isNotBlank()) {
                element.attr("style", sanitizeCss(style))
            }
        }
        wrapLeafText(root)
        if (root.attr("style").isBlank()) {
            val theme = JournalWechatSafePalette.warm
            root.attr(
                "style",
                "max-width:100%;margin:0 auto;padding:0 4px;" +
                    "background:${theme.surface};color:${theme.body};" +
                    "font-family:-apple-system,BlinkMacSystemFont," +
                    "\"Noto Sans SC\",\"PingFang SC\",sans-serif;" +
                    "line-height:1.8;",
            )
        }
        val fragment = root.outerHtml()
        return JournalWechatPrepared(
            html = fragment,
            audit = validate(fragment, sourceFragment),
        )
    }

    private fun wrapRoot(body: Element): Element {
        val children = body.children().toList()
        if (children.size == 1) return children.single()
        return Element(Tag.valueOf("section"), "").also { wrapper ->
            children.forEach { child ->
                child.remove()
                wrapper.appendChild(child)
            }
        }
    }

    private fun countUnwrappedText(node: Node): Int {
        if (node is TextNode) {
            return if (
                !node.wholeText.isBlank() &&
                !insideLeaf(node)
            ) {
                1
            } else {
                0
            }
        }
        return node.childNodes().sumOf(::countUnwrappedText)
    }

    private fun insideLeaf(node: Node): Boolean {
        var current: Node? = node.parent()
        while (current != null) {
            if (
                current is Element &&
                current.normalName() == "span" &&
                current.hasAttr("leaf")
            ) {
                return true
            }
            current = current.parent()
        }
        return false
    }

    private fun wrapLeafText(root: Element) {
        val parents = root.allElements.toList()
        for (parent in parents) {
            if (parent.normalName() == "span" && parent.hasAttr("leaf")) {
                continue
            }
            val children = parent.childNodes().toList()
            for (child in children) {
                if (child !is TextNode || child.wholeText.isBlank()) continue
                if (insideLeaf(child)) continue
                val span = Element(Tag.valueOf("span"), "")
                span.attr("leaf", "")
                span.appendChild(TextNode(child.wholeText))
                child.before(span)
                child.remove()
            }
        }
    }

    private fun sanitizeCss(value: String): String {
        var css = value
        css = css.replace(
            Regex(
                "(?i)(?:^|;)\\s*position\\s*:\\s*" +
                    "(?:fixed|absolute|sticky)[^;]*;?",
            ),
            "",
        )
        css = css.replace(
            Regex("(?i)(?:^|;)\\s*float\\s*:[^;]*;?"),
            "",
        )
        css = css.replace(
            Regex("(?i)display\\s*:\\s*grid"),
            "display:block",
        )
        css = css.replace(
            Regex("(?i)white-space\\s*:\\s*pre(?=\\s*(?:;|$))"),
            "white-space:pre-wrap",
        )
        return css.trim().trim(';').replace(Regex(";{2,}"), ";")
    }

    private fun normalizedText(value: String): String =
        value.replace(Regex("\\s+"), " ").trim()
}
