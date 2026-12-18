package com.xiaoying.journal

import org.json.JSONObject

object JournalEntrySaveReceipt {
    fun build(
        expectedBody: String,
        expectedHtml: String,
        expectedThemeId: String,
        storedBody: String?,
        storedHtml: String?,
        storedThemeId: String?,
        mode: String,
        verifiedAt: Long = System.currentTimeMillis(),
        expectedDocumentJson: String? = null,
        storedDocumentJson: String? = null,
    ): JSONObject {
        val bodyMatches = storedBody == expectedBody
        val htmlMatches = (storedHtml ?: "") == expectedHtml
        val themeMatches = storedThemeId == expectedThemeId
        val expectedDocument = expectedDocumentJson
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        val storedDocument = storedDocumentJson
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        val documentMatches = expectedDocument == null ||
            runCatching {
                JournalPeerFacets.canonicalJson(
                    JSONObject(expectedDocument),
                ) == JournalPeerFacets.canonicalJson(
                    JSONObject(storedDocument.orEmpty()),
                )
            }.getOrDefault(false)
        return JSONObject()
            .put("version", 1)
            .put(
                "verified",
                bodyMatches &&
                    htmlMatches &&
                    themeMatches &&
                    documentMatches,
            )
            .put("bodyMatches", bodyMatches)
            .put("htmlMatches", htmlMatches)
            .put("themeMatches", themeMatches)
            .put("documentMatches", documentMatches)
            .put("mode", mode.trim().ifBlank { "saved-on-phone" })
            .put(
                "bodyDigest",
                YingMutationContract.digest(expectedBody),
            )
            .put(
                "htmlDigest",
                YingMutationContract.digest(expectedHtml),
            )
            .put("bodyChars", expectedBody.length)
            .put("htmlChars", expectedHtml.length)
            .put("verifiedAt", verifiedAt.coerceAtLeast(0))
            .apply {
                if (expectedDocument != null) {
                    put(
                        "documentDigest",
                        YingMutationContract.digest(
                            JSONObject(expectedDocument).toString(),
                        ),
                    )
                }
            }
    }
}
