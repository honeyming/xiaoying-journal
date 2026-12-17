package com.xiaoying.journal

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWritingPromptStoreTest {
    @Test
    fun savesNormalizedPromptPackAndResetsIt() {
        val file = File.createTempFile("journal-prompts", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalWritingPromptStore(file)

        val saved = JSONObject(
            store.save(
                """
                {
                  "version": 1,
                  "prompts": [
                    {"id": "focus", "text": "  What stayed with me?  "},
                    {"id": "", "text": "What can wait until tomorrow?"},
                    {"id": "blank", "text": "   "}
                  ]
                }
                """.trimIndent(),
            ),
        )

        assertEquals(1, saved.getInt("version"))
        assertEquals(2, saved.getJSONArray("prompts").length())
        assertEquals(
            "What stayed with me?",
            saved.getJSONArray("prompts").getJSONObject(0).getString("text"),
        )
        assertTrue(
            saved.getJSONArray("prompts").getJSONObject(1)
                .getString("id").startsWith("prompt-"),
        )
        assertEquals(saved.toString(), JSONObject(store.load()).toString())

        store.reset()
        assertEquals("", store.load())
        assertFalse(file.exists())
    }

    @Test
    fun rejectsMalformedOrOversizedPromptPack() {
        val file = File.createTempFile("journal-prompts", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalWritingPromptStore(file)

        assertThrows(IllegalArgumentException::class.java) {
            store.save("""{"prompts":"not-an-array"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.save(
                JSONObject()
                    .put("version", 1)
                    .put(
                        "prompts",
                        org.json.JSONArray().put(
                            JSONObject()
                                .put("id", "too-long")
                                .put(
                                    "text",
                                    "x".repeat(
                                        JournalWritingPromptStore.MAX_PROMPT_CHARS + 1,
                                    ),
                                ),
                        ),
                    )
                    .toString(),
            )
        }
    }
}
