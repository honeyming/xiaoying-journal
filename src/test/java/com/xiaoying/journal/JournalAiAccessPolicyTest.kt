package com.xiaoying.journal

import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAiAccessPolicyTest {
    @Test
    fun excludesAiOffAndLegacyPrivateNotesUnlessExplicitlyRestored() {
        assertTrue(
            JournalAiAccessPolicy.isExcluded(
                JSONObject().put("ai_excluded", true),
            ),
        )
        assertTrue(
            JournalAiAccessPolicy.isExcluded(
                JSONObject().put("is_private", true),
            ),
        )
        assertFalse(
            JournalAiAccessPolicy.isExcluded(
                JSONObject()
                    .put("is_private", true)
                    .put("ai_excluded", false),
            ),
        )

        val safe = JournalAiAccessPolicy.safePayload(
            JSONObject().put(
                "items",
                JSONArray()
                    .put(entry("allowed", "visible"))
                    .put(entry("restricted", "private").put("ai_excluded", true))
                    .put(entry("legacy", "legacy").put("is_private", true)),
            ),
        )
        val ids = JournalAiAccessPolicy.items(safe).map { it.getString("id") }
        assertEquals(listOf("allowed"), ids)
    }

    @Test
    fun semanticIndexAndInsightNeverReceiveRestrictedEntryText() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(entry("allowed", "普通记录"))
                .put(
                    entry("restricted", "只给自己看的秘密")
                        .put("ai_excluded", true),
                ),
        )

        val semanticIds = semanticDocuments(payload).map { it.id }
        assertEquals(listOf("allowed"), semanticIds)

        val insight = YingInsightContext.build(
            payload,
            ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, ZoneId.of("Asia/Shanghai")),
        )
        assertEquals(1, insight.getInt("totalEntries"))
        assertFalse(insight.toString().contains("只给自己看的秘密"))
    }

    @Test
    fun contextAssemblerClearsRestrictedTargetAndRawRequestContext() {
        val secret = "TOP-SECRET-RESTRICTED-BODY"
        val timeline = JSONObject().put(
            "items",
            JSONArray().put(
                entry("restricted", secret).put("ai_excluded", true),
            ),
        )
        val assembler = YingContextAssembler(
            conversation = {
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", secret),
                )
            },
            timeline = { timeline },
        )
        val context = assembler.assemble(
            JSONObject()
                .put("entryId", "restricted")
                .put("sessionId", "s1")
                .put("selection", secret)
                .put("request", "Please improve this")
                .put(
                    "editorSnapshot",
                    JSONObject().put("html", "<p>$secret</p>"),
                )
                .put(
                    "attachmentContext",
                    JSONArray().put(
                        JSONObject()
                            .put("name", "voice.wav")
                            .put("text", secret),
                    ),
                ),
        )

        assertEquals("excluded", context.getString("aiAccess"))
        assertEquals(JSONObject.NULL, context.opt("currentPost"))
        assertEquals("", context.getJSONObject("selection").getString("text"))
        assertEquals(JSONObject.NULL, context.opt("editorSnapshot"))
        assertEquals(0, context.getJSONArray("attachmentContext").length())
        assertEquals(0, context.getJSONArray("conversation").length())
        assertEquals(0, context.getJSONArray("retrieved").length())
        assertFalse(context.toString().contains(secret))
    }

    @Test
    fun suppressedMemoriesAreReversibleWithoutDeletingThem() {
        val root = Files.createTempDirectory("ying-ai-off-memory").toFile()
        try {
            val store = YingPersonalContextStore(root)
            val remembered = store.remember(
                category = "preference",
                text = "喜欢安静的住处",
                source = "journal:entry-1",
            )
            assertEquals(1, store.suppressMemoriesForEntry("entry-1"))
            assertEquals(0, store.list().length())
            val hidden = store.snapshotMemories().getJSONObject(0)
            assertEquals("retracted", hidden.getString("status"))
            assertEquals("ai-off:entry-1", hidden.getString("supersededById"))

            assertEquals(1, store.restoreMemoriesForEntry("entry-1"))
            val restored = store.list().getJSONObject(0)
            assertEquals("confirmed", restored.getString("status"))
            assertEquals(remembered.getString("id"), restored.getString("id"))
        } finally {
            root.deleteRecursively()
        }
    }

    private fun entry(id: String, body: String): JSONObject = JSONObject()
        .put("id", id)
        .put("local_date", "2026-12-19")
        .put("created_at_utc", "2026-12-19T04:00:00Z")
        .put("body", body)
        .put("transcript", "")
        .put("attachments", JSONArray())
        .put("tags", JSONArray())
}
