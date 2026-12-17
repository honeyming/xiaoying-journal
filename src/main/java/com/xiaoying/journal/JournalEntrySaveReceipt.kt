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
    ): JSONObject {
        val bodyMatches = storedBody == expectedBody
        val htmlMatches = (storedHtml ?: "") == expectedHtml
        val themeMatches = storedThemeId == expectedThemeId
        return JSONObject()
            .put("version", 1)
            .put(
                "verified",
                bodyMatches && htmlMatches && themeMatches,
            )
            .put("bodyMatches", bodyMatches)
            .put("htmlMatches", htmlMatches)
            .put("themeMatches", themeMatches)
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
    }
}
