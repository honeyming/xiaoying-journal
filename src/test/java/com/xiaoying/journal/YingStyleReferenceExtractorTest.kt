package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingStyleReferenceExtractorTest {
    @Test
    fun requestUsesTheVisionContentBlock() {
        val request = YingStyleReferenceExtractor.buildRequest(
            model = "MiniMax-M3",
            imageDataUrl = "data:image/jpeg;base64,AAAA",
            requestedName = "Quiet card",
            scope = "component",
        )
        val content = request.getJSONArray("messages")
            .getJSONObject(1)
            .getJSONArray("content")

        assertEquals("image_url", content.getJSONObject(1).getString("type"))
        assertEquals(
            "data:image/jpeg;base64,AAAA",
            content.getJSONObject(1)
                .getJSONObject("image_url")
                .getString("url"),
        )
    }

    @Test
    fun parsesAndSanitizesAReusableComponent() {
        val result = YingStyleReferenceExtractor.parseResponse(
            raw = """
                ```json
                {
                  "name":"Model name",
                  "kind":"component",
                  "summary":"A quiet quote card",
                  "css":".card{color:#333}",
                  "html":"<section onclick=\"bad()\" style=\"padding:20px\"><p>Placeholder</p><script>alert(1)</script></section>",
                  "tokens":{"paper":"#fffaf7"},
                  "warnings":["Colors inferred"]
                }
                ```
            """.trimIndent(),
            requestedName = "Quiet card",
            scope = "component",
            sourceName = "reference.jpg",
        )

        assertEquals("component", result.getString("kind"))
        assertEquals("Quiet card", result.getString("name"))
        assertTrue(result.getString("html").contains("<div"))
        assertTrue(result.getString("html").contains("padding:20px"))
        assertTrue(!result.getString("html").contains("onclick"))
        assertTrue(!result.getString("html").contains("<script"))
        assertTrue(result.getString("id").startsWith("captured-"))
    }

    @Test
    fun removesExternalCssResources() {
        val result = YingStyleReferenceExtractor.parseResponse(
            raw = JSONObject()
                .put("kind", "template")
                .put(
                    "css",
                    "@import url(https://bad.test/a.css);" +
                        "@media (max-width:520px){" +
                        ".journal-document{font-size:16px}}" +
                        ".journal-document{background:url(https://bad.test/a.png)}" +
                        ".journal-document p{color:#333}",
                )
                .toString(),
            requestedName = "Safe",
            scope = "template",
            sourceName = "reference.jpg",
        )

        assertTrue(!result.getString("css").contains("@import"))
        assertTrue(!result.getString("css").contains("@media"))
        assertTrue(!result.getString("css").contains("https://bad.test"))
        assertTrue(result.getString("css").contains(".journal-document p"))
    }

    @Test
    fun dropsUnsupportedDeclarationsWithoutLosingTheTemplate() {
        val result = YingStyleReferenceExtractor.parseResponse(
            raw = JSONObject()
                .put("kind", "template")
                .put(
                    "css",
                    ".journal-document table{" +
                        "border-spacing:0;padding:8px}",
                )
                .toString(),
            requestedName = "Compatible",
            scope = "template",
            sourceName = "reference.jpg",
        )

        assertTrue(!result.getString("css").contains("border-spacing"))
        assertTrue(result.getString("css").contains("padding: 8px"))
        assertTrue(
            result.getJSONArray("warnings").toString()
                .contains("border-spacing"),
        )
    }

    @Test
    fun fillsMissingBaselineRulesForOrdinaryMarkdownContent() {
        val result = YingStyleReferenceExtractor.parseResponse(
            raw = JSONObject()
                .put("kind", "template")
                .put("css", ".journal-document .hero-title{color:#345}")
                .put(
                    "tokens",
                    JSONObject()
                        .put("paper", "#fbfcf9")
                        .put("ink", "#263b3b")
                        .put("accent", "#376f69")
                        .put("fontFamily", "Georgia, serif")
                        .put("baseSize", "18px")
                        .put("lineHeight", "1.8"),
                )
                .toString(),
            requestedName = "Baseline",
            scope = "template",
            sourceName = "reference.jpg",
        )
        val css = result.getString("css")

        assertTrue(css.contains(".journal-document h1"))
        assertTrue(css.contains(".journal-document h2"))
        assertTrue(css.contains(".journal-document p"))
        assertTrue(css.contains(".journal-document table"))
    }

    @Test
    fun createsABaselineEvenWhenTheModelOmitsCss() {
        val result = YingStyleReferenceExtractor.parseResponse(
            raw = JSONObject()
                .put("kind", "template")
                .put("css", "")
                .put(
                    "tokens",
                    JSONObject()
                        .put("paper", "#fffaf7")
                        .put("ink", "#332d2f")
                        .put("accent", "#a84f68"),
                )
                .toString(),
            requestedName = "Fallback",
            scope = "template",
            sourceName = "reference.jpg",
        )

        assertTrue(result.getString("css").contains(".journal-document h1"))
        assertTrue(result.getString("css").contains(".journal-document p"))
    }
}
