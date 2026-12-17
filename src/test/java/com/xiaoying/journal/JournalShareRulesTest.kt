package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalShareRulesTest {
    @Test
    fun entryTextFallsBackToTranscriptAndTrimsBody() {
        assertEquals(
            "语音转写内容",
            JournalShareRules.entryText(
                JSONObject()
                    .put("body", " ")
                    .put("transcript", " 语音转写内容 "),
            ),
        )
        assertEquals(
            "河边骑行\n\n第二段",
            JournalShareRules.entryText(
                JSONObject()
                    .put("body", "  河边骑行\n\n第二段  ")
                    .put("title", ""),
            ),
        )
    }

    @Test
    fun entryTextAddsTitleOnceAndCapsLongPosts() {
        assertEquals(
            "标题\n\n正文",
            JournalShareRules.entryText(
                JSONObject()
                    .put("title", " 标题 ")
                    .put("body", " 正文 "),
            ),
        )
        assertEquals(
            "标题和正文",
            JournalShareRules.entryText(
                JSONObject()
                    .put("title", "标题")
                    .put("body", "标题和正文"),
            ),
        )
        assertEquals(
            "标题",
            JournalShareRules.entryText(
                JSONObject()
                    .put("title", "标题")
                    .put("body", ""),
            ),
        )
        assertEquals(
            50_000,
            JournalShareRules.entryText(
                JSONObject().put("body", "x".repeat(60_000)),
            ).length,
        )
    }

    @Test
    fun safeFileNameReplacesUnsafeCharactersAndHandlesEdges() {
        assertEquals(
            "a_b_c__.txt",
            JournalShareRules.safeFileName(" a/b:c*?.txt ", 0),
        )
        assertEquals(
            "line_break.txt",
            JournalShareRules.safeFileName("line\nbreak.txt", 0),
        )
        assertEquals(
            "attachment-3",
            JournalShareRules.safeFileName("  ", 2),
        )
        assertEquals(
            "_.env",
            JournalShareRules.safeFileName(".env", 0),
        )
        assertEquals(
            120,
            JournalShareRules.safeFileName("x".repeat(160), 0).length,
        )
    }
}
