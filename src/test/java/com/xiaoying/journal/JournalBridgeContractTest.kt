package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalBridgeContractTest {
    @Test
    fun javascriptBridgeMethodsRemainUniqueAndCoreContractsStayPresent() {
        val source = File(
            "src/main/java/com/xiaoying/journal/" +
                "JournalMainActivity.kt",
        ).readText()
        val methods = Regex(
            """@JavascriptInterface\s+fun\s+([A-Za-z0-9_]+)""",
        ).findAll(source)
            .map { it.groupValues[1] }
            .toList()
        val duplicates = methods.groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys

        assertTrue("Bridge should expose the existing app surface.", methods.size >= 250)
        assertEquals(emptySet<String>(), duplicates)
        assertTrue(
            "Exactly one bridge object should be attached to the WebView.",
            Regex("""addJavascriptInterface\s*\(""").findAll(source).count() == 1,
        )
        listOf(
            "getState",
            "searchJournalEntries",
            "submitEditorEntryHtml",
            "editJournalEntryHtml",
            "openExternalUrl",
            "downloadReleaseUpdate",
            "installVerifiedReleaseUpdate",
            "isEditorDraftDiscarded",
            "copyWechatRichHtml",
            "getTimelineLatencyMetrics",
            "pickMindMapFile",
            "shareXMindDocument",
            "createMindMapNodeImage",
        ).forEach { name ->
            assertTrue("Missing bridge method: $name", name in methods)
        }
    }

    @Test
    fun aiAccessToggleSchedulesOutboxSyncImmediately() {
        val source = File(
            "src/main/java/com/xiaoying/journal/" +
                "JournalMainActivity.kt",
        ).readText()
        val start = source.indexOf("private fun setJournalEntryAiExcluded(")
        val end = source.indexOf("private fun setJournalEntryCover(", start)
        assertTrue("AI access handler should exist.", start >= 0 && end > start)
        val handler = source.substring(start, end)
        val queue = handler.indexOf("outbox.queueAiExcluded(")
        val schedule = handler.indexOf("JournalSyncJobService.schedule(this)")
        assertTrue("AI access changes should queue an outbox update.", queue >= 0)
        assertTrue(
            "AI access changes should schedule sync after queueing.",
            schedule > queue,
        )
    }
}
