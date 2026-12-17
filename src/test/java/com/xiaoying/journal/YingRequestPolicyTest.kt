package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class YingRequestPolicyTest {
    @Test
    fun givesAttachmentOnlyRequestsAWorkingPrompt() {
        val request = JSONObject()
            .put("prompt", "")
            .put(
                "attachments",
                JSONArray().put(JSONObject().put("name", "photo.jpg")),
            )

        YingRequestPolicy.ensurePrompt(request)

        assertEquals(
            "Review the attached content and explain what I should know.",
            request.getString("prompt"),
        )
    }
}
