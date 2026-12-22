package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class YingRequestDisplayTest {
    @Test
    fun stripsInternalFinishPostGuidanceFromStoredUserText() {
        val raw = "帮我把这篇帖子排版美化一下\n\n" +
            "Finish post。作为 Ying Editorial Director 与 Layout Director，" +
            "为当前帖子返回一个可审阅的完整计划。"

        assertEquals(
            "帮我把这篇帖子排版美化一下",
            YingRequestDisplay.sanitize(raw),
        )
    }

    @Test
    fun labelsInternalAutoLayoutActionWithoutExposingPrompt() {
        assertEquals(
            "Auto layout",
            YingRequestDisplay.sanitize(
                "Finish post。作为 Ying Editorial Director 返回计划。",
            ),
        )
    }

    @Test
    fun keepsOrdinaryMultilineUserPrompt() {
        val raw = "第一段\n\n第二段，继续保留。"
        assertEquals(raw, YingRequestDisplay.sanitize(raw))
    }
}
