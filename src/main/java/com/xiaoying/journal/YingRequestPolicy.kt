package com.xiaoying.journal

import org.json.JSONObject

object YingRequestPolicy {
    private const val ATTACHMENT_PROMPT =
        "Review the attached content and explain what I should know."

    fun ensurePrompt(request: JSONObject) {
        val attachments = request.optJSONArray("attachments") ?: return
        if (
            attachments.length() > 0 &&
            request.optString("prompt").isBlank()
        ) {
            request.put("prompt", ATTACHMENT_PROMPT)
        }
    }
}
