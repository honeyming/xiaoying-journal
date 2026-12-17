package com.xiaoying.journal

import java.security.MessageDigest
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

class YingStyleReferenceExtractor(
    private val requesterFactory:
        ((OnlineAiEndpoint) -> ((JSONObject) -> String))? = null,
) {
    fun extract(
        settings: JournalSettings,
        preferredProvider: String,
        imageDataUrl: String,
        requestedName: String,
        scope: String,
        sourceName: String,
    ): JSONObject {
        require(imageDataUrl.startsWith("data:image/")) {
            "A phone image reference is required."
        }
        val endpoints = OnlineAiRouting.candidates(
            settings,
            preferredProvider,
            setOf(
                JournalModelCapability.VISION,
                JournalModelCapability.STRUCTURED_OUTPUT,
            ),
        )
        if (endpoints.isEmpty()) {
            throw IllegalStateException(
                "Configure a vision model profile before analyzing screenshots.",
            )
        }
        val failures = mutableListOf<String>()
        endpoints.forEach { endpoint ->
            try {
                val requester = requesterFactory?.invoke(endpoint)
                    ?: JournalAiDirectorClient.directRequester(
                        apiKey = endpoint.apiKey,
                        baseUrl = endpoint.baseUrl,
                        model = endpoint.model,
                        protocol = endpoint.protocol,
                        capabilities = endpoint.capabilities,
                        maxOutput = endpoint.maxOutput,
                    )
                val raw = requester(
                    buildRequest(
                        model = endpoint.model,
                        imageDataUrl = imageDataUrl,
                        requestedName = requestedName,
                        scope = scope,
                    ),
                )
                return parseResponse(
                    raw = raw,
                    requestedName = requestedName,
                    scope = scope,
                    sourceName = sourceName,
                ).put("provider", endpoint.provider)
            } catch (error: Throwable) {
                failures += "${endpoint.label}: " +
                    (error.message ?: error.javaClass.simpleName)
            }
        }
        throw IllegalStateException(
            "Screenshot analysis failed: ${failures.joinToString("; ")}",
        )
    }

    companion object {
        fun buildRequest(
            model: String,
            imageDataUrl: String,
            requestedName: String,
            scope: String,
        ): JSONObject {
            val component = scope.trim().equals(
                "component",
                ignoreCase = true,
            )
            val system = """
                You extract reusable journal layouts from a reference image.
                Return strict JSON only, with no Markdown or commentary.
                The target is a phone-first personal journal editor.

                JSON shape:
                {
                  "name":"concise template name",
                  "kind":"template|component",
                  "summary":"one sentence",
                  "css":"scoped reusable CSS",
                  "html":"self-contained reusable HTML when kind=component",
                  "tokens":{
                    "paper":"#RRGGBB","ink":"#RRGGBB",
                    "accent":"#RRGGBB","fontFamily":"...",
                    "baseSize":"18px","lineHeight":"1.72",
                    "radius":"12px"
                  },
                  "warnings":[]
                }

                Template rules:
                - CSS must target .journal-document and its descendants.
                - Include baseline rules for .journal-document h1, h2, h3,
                  p, blockquote, ul, ol, table, th, td and img. Optional
                  class-based decoration may be added, but the generic rules
                  must make an ordinary Markdown post look finished.
                - Never use @media, @supports, @font-face, @keyframes or any
                  other CSS at-rule.
                - Produce a coherent responsive reading layout, not a pixel copy.
                - Never include @import, external url(), JavaScript, position:fixed,
                  viewport-width hacks, or scripts.
                - Use only browser/WeChat-compatible declarations that work on
                  ordinary article elements. Do not use border-spacing; express
                  table spacing with padding and border instead.
                - Keep text legible on a 390px phone.
                - Use low-saturation, clean Xiaoying visual language when the
                  source is visually ambiguous.

                Component rules:
                - Return one reusable semantic block in html.
                - Put all visual styling inline on the HTML elements so it
                  survives phone copy/paste and WeChat-compatible export.
                - Use only div, figure, table, tbody, tr, td, th, h1-h4, p,
                  span, strong, em, blockquote, ul, ol, li, hr, br, a.
                - Use short neutral placeholder copy; preserve layout hierarchy,
                  colors, spacing and decoration rather than article paragraphs.
                - Never reference an external or local image URL. Use a
                  coloured placeholder block instead of inventing an image.

                The screenshot may contain status bars, navigation, ads, or
                unrelated chrome. Ignore those and extract only the dominant
                article/card layout requested by the user.
            """.trimIndent()
            val instruction = """
                Requested name: ${requestedName.trim().ifBlank { "untitled" }}
                Requested kind: ${if (component) "component" else "template"}
                Analyze the image and return the requested reusable JSON.
            """.trimIndent()
            return JSONObject()
                .put("model", model)
                .put("stream", false)
                .put("temperature", 0.1)
                .put("max_tokens", 2_800)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", system),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put(
                                    "content",
                                    JSONArray()
                                        .put(
                                            JSONObject()
                                                .put("type", "text")
                                                .put("text", instruction),
                                        )
                                        .put(
                                            JSONObject()
                                                .put("type", "image_url")
                                                .put(
                                                    "image_url",
                                                    JSONObject().put(
                                                        "url",
                                                        imageDataUrl,
                                                    ),
                                                ),
                                        ),
                                ),
                        ),
                )
        }

        fun parseResponse(
            raw: String,
            requestedName: String,
            scope: String,
            sourceName: String,
        ): JSONObject {
            val clean = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = clean.indexOf('{')
            val end = clean.lastIndexOf('}')
            require(start >= 0 && end > start) {
                "The vision model returned no template JSON."
            }
            val parsed = runCatching {
                JSONObject(clean.substring(start, end + 1))
            }.getOrElse {
                throw IllegalArgumentException(
                    "The vision model returned invalid template JSON.",
                )
            }
            val requestedComponent = scope.trim().equals(
                "component",
                ignoreCase = true,
            )
            val kind = if (requestedComponent) {
                "component"
            } else {
                "template"
            }
            val tokens = parsed.optJSONObject("tokens") ?: JSONObject()
            val sanitizedCss = sanitizeCss(parsed.optString("css"))
            val safeCss = sanitizedCss.css
            val css = if (kind == "template") {
                ensureTemplateBaseline(safeCss, tokens)
            } else {
                safeCss
            }
            val html = sanitizeElementHtml(parsed.optString("html"))
            require(kind != "template" || css.isNotBlank()) {
                "The reference did not produce reusable template CSS."
            }
            require(kind != "component" || html.isNotBlank()) {
                "The reference did not produce a reusable HTML element."
            }
            val name = requestedName.trim()
                .ifBlank { parsed.optString("name").trim() }
                .ifBlank { "Visual reference" }
                .take(80)
            val idSource = "$kind\n$name\n$sourceName\n$css\n$html"
            val id = "captured-" + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                    MessageDigest.getInstance("SHA-256")
                        .digest(idSource.toByteArray(Charsets.UTF_8)),
                )
                .take(20)
            val warnings = JSONArray()
            if (sanitizedCss.droppedProperties.isNotEmpty()) {
                warnings.put(
                    "Ignored unsupported CSS: " +
                        sanitizedCss.droppedProperties.joinToString(", "),
                )
            }
            parsed.optJSONArray("warnings")?.let { values ->
                for (index in 0 until minOf(values.length(), 8)) {
                    values.optString(index)
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?.let(warnings::put)
                }
            }
            return JSONObject()
                .put("id", id)
                .put("name", name)
                .put("kind", kind)
                .put("summary", parsed.optString("summary").trim().take(500))
                .put("css", css)
                .put("html", html)
                .put("tokens", tokens)
                .put("warnings", warnings)
                .put("source_type", "screenshot")
                .put("source_name", sourceName.take(240))
        }

        private data class CssSanitization(
            val css: String,
            val droppedProperties: List<String>,
        )

        private val supportedCssProperties = setOf(
            "align-items",
            "aspect-ratio",
            "background",
            "background-color",
            "background-image",
            "background-position",
            "background-repeat",
            "background-size",
            "border",
            "border-bottom",
            "border-collapse",
            "border-color",
            "border-left",
            "border-radius",
            "border-right",
            "border-style",
            "border-top",
            "border-width",
            "bottom",
            "box-shadow",
            "box-sizing",
            "clear",
            "color",
            "column-count",
            "column-gap",
            "column-rule",
            "columns",
            "content",
            "display",
            "filter",
            "float",
            "font-family",
            "font-size",
            "font-style",
            "font-variant",
            "font-weight",
            "gap",
            "grid-column",
            "grid-row",
            "grid-template-columns",
            "height",
            "inset",
            "justify-content",
            "left",
            "letter-spacing",
            "line-height",
            "list-style",
            "list-style-position",
            "list-style-type",
            "margin",
            "margin-bottom",
            "margin-left",
            "margin-right",
            "margin-top",
            "max-height",
            "max-width",
            "min-height",
            "min-width",
            "object-fit",
            "object-position",
            "opacity",
            "outline",
            "outline-offset",
            "overflow",
            "overflow-wrap",
            "padding",
            "padding-bottom",
            "padding-left",
            "padding-right",
            "padding-top",
            "place-items",
            "position",
            "right",
            "row-gap",
            "text-align",
            "text-decoration",
            "text-decoration-color",
            "text-indent",
            "text-shadow",
            "text-transform",
            "top",
            "transform",
            "transform-origin",
            "vertical-align",
            "white-space",
            "width",
            "word-break",
            "word-spacing",
            "z-index",
        )

        private fun sanitizeCss(value: String): CssSanitization {
            val base = removeAtRules(
                value.replace(
                    Regex("""(?s)/\*.*?\*/"""),
                    "",
                ),
            )
                .replace(
                    Regex("""(?is)@import\b[^;]*;"""),
                    "",
                )
                .replace(
                    Regex("""(?i)expression\s*\([^)]*\)"""),
                    "",
                )
                .replace(
                    Regex("""(?i)url\s*\([^)]*\)"""),
                    "none",
                )
                .replace(
                    Regex("""(?i)javascript\s*:"""),
                    "",
                )
                .replace("<", "")
                .replace(">", "")
                .take(40_000)
                .trim()
            val dropped = linkedSetOf<String>()
            val filtered = Regex("""(?s)([^{}]+)\{([^{}]*)\}""")
                .replace(base) { match ->
                    val declarations = sanitizeDeclarations(
                        match.groupValues[2],
                        dropped,
                    )
                    if (declarations.isBlank()) {
                        ""
                    } else {
                        match.groupValues[1].trim() +
                            "{" + declarations + "}"
                    }
                }
                .trim()
            return CssSanitization(
                css = filtered,
                droppedProperties = dropped.toList(),
            )
        }

        private fun sanitizeDeclarations(
            value: String,
            dropped: MutableSet<String>,
        ): String =
            value.split(";").mapNotNull { declaration ->
                val separator = declaration.indexOf(':')
                if (separator <= 0) return@mapNotNull null
                val property = declaration.substring(0, separator)
                    .trim()
                    .lowercase()
                val declarationValue = declaration
                    .substring(separator + 1)
                    .trim()
                val supported =
                    property.startsWith("--") ||
                        property in supportedCssProperties
                val unsafe = Regex(
                    """(?i)(?:url|expression)\s*\(|javascript\s*:|behavior\s*:""",
                ).containsMatchIn(declarationValue)
                if (!supported || declarationValue.isBlank() || unsafe) {
                    if (property.isNotBlank()) dropped += property
                    return@mapNotNull null
                }
                "$property: $declarationValue"
            }.joinToString("; ")

        private fun ensureTemplateBaseline(
            css: String,
            tokens: JSONObject,
        ): String {
            val paper = tokens.optString("paper").ifBlank { "#fffaf7" }
            val ink = tokens.optString("ink").ifBlank { "#332d2f" }
            val accent = tokens.optString("accent").ifBlank { "#a84f68" }
            val family = tokens.optString("fontFamily")
                .ifBlank { "\"Noto Sans SC\", sans-serif" }
            val size = tokens.optString("baseSize").ifBlank { "18px" }
            val lineHeight = tokens.optString("lineHeight").ifBlank { "1.72" }
            val radius = tokens.optString("radius").ifBlank { "12px" }
            val baseline = buildList {
                if (!Regex("""(?i)\.journal-document\s*\{""").containsMatchIn(css)) {
                    add(
                        ".journal-document{background:$paper;color:$ink;" +
                            "font-family:$family;font-size:$size;" +
                            "line-height:$lineHeight}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+h1\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document h1{color:$ink;font-size:30px;" +
                            "line-height:1.28;font-weight:700}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+h2\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document h2{color:$accent;font-size:23px;" +
                            "line-height:1.42;font-weight:700;margin:1.2em 0 .6em}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+h3\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document h3{color:$ink;font-size:19px;" +
                            "line-height:1.5;font-weight:680}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+p\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document p{color:$ink;line-height:$lineHeight;" +
                            "margin:0 0 .9em}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+blockquote\b""")
                        .containsMatchIn(css)
                ) {
                    add(
                        ".journal-document blockquote{margin:1.2em 0;" +
                            "padding:12px 14px;border-left:3px solid $accent;" +
                            "line-height:1.7}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+img\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document img{display:block;width:100%;" +
                            "height:auto;border-radius:$radius}",
                    )
                }
                if (!Regex("""(?i)\.journal-document\s+table\b""").containsMatchIn(css)) {
                    add(
                        ".journal-document table{width:100%;" +
                            "border-collapse:collapse;margin:1em 0}",
                    )
                    add(
                        ".journal-document th,.journal-document td{" +
                            "padding:8px;border:1px solid #e5deda}",
                    )
                }
            }.joinToString("\n")
            return if (baseline.isBlank()) css else "$css\n$baseline"
        }

        private fun removeAtRules(value: String): String {
            val output = StringBuilder(value.length)
            var index = 0
            var quote = '\u0000'
            while (index < value.length) {
                val character = value[index]
                if (quote != '\u0000') {
                    output.append(character)
                    if (character == quote && value.getOrNull(index - 1) != '\\') {
                        quote = '\u0000'
                    }
                    index += 1
                    continue
                }
                if (character == '"' || character == '\'') {
                    quote = character
                    output.append(character)
                    index += 1
                    continue
                }
                if (character != '@') {
                    output.append(character)
                    index += 1
                    continue
                }
                var cursor = index + 1
                while (
                    cursor < value.length &&
                    value[cursor] != ';' &&
                    value[cursor] != '{'
                ) {
                    cursor += 1
                }
                if (cursor >= value.length) break
                if (value[cursor] == ';') {
                    index = cursor + 1
                    continue
                }
                var depth = 1
                cursor += 1
                while (cursor < value.length && depth > 0) {
                    when (value[cursor]) {
                        '"', '\'' -> {
                            val localQuote = value[cursor]
                            cursor += 1
                            while (cursor < value.length) {
                                if (
                                    value[cursor] == localQuote &&
                                    value.getOrNull(cursor - 1) != '\\'
                                ) {
                                    break
                                }
                                cursor += 1
                            }
                        }
                        '{' -> depth += 1
                        '}' -> depth -= 1
                    }
                    cursor += 1
                }
                index = cursor
            }
            return output.toString()
        }

        private fun sanitizeElementHtml(value: String): String =
            value
                .replace(
                    Regex("""(?i)<\s*(/?)\s*(?:section|article)\b"""),
                    "<$1div",
                )
                .replace(
                    Regex("""(?i)<\s*(/?)\s*figcaption\b"""),
                    "<$1div",
                )
                .replace(
                    Regex(
                        """(?is)<(script|style|iframe|object|embed|link|meta)\b[^>]*>.*?</\1>""",
                    ),
                    "",
                )
                .replace(
                    Regex(
                        """(?is)<(script|style|iframe|object|embed|link|meta)\b[^>]*/?>""",
                    ),
                    "",
                )
                .replace(
                    Regex("""(?i)\s+on[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)"""),
                    "",
                )
                .replace(
                    Regex("""(?i)javascript\s*:"""),
                    "",
                )
                .take(40_000)
                .trim()
    }
}
