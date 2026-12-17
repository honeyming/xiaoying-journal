package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingDocumentIngestorTest {
    @Test
    fun ingestsTextAndHtmlSources() {
        val root = Files.createTempDirectory("ying-ingest").toFile()
        val workspace = YingWorkspaceStore(root)
        val knowledge = YingKnowledgeStore(root)
        val ingestor = YingDocumentIngestor(
            workspace,
            knowledge,
            ocrExtractor = { _, _ -> JournalExtractedAttachmentText("", "") },
        )
        workspace.writeText(
            "docs/ride.md",
            "# Ride\n\nThe river route crosses the old bridge.",
        )
        workspace.writeText(
            "docs/page.html",
            "<h1>Bridge</h1><p>Important bridge notes.</p>",
        )

        val markdown = ingestor.ingest("docs/ride.md", "text/markdown")
        val html = ingestor.ingest("docs/page.html", "text/html")

        assertEquals(2, knowledge.list().length())
        assertEquals(
            "docs/ride.md",
            markdown.getJSONObject("source").getString("path"),
        )
        assertEquals(
            "markdown",
            markdown.getJSONObject("extraction").getString("format"),
        )
        assertTrue(
            markdown.getJSONObject("extraction")
                .getJSONArray("blocks")
                .length() >= 1,
        )
        assertTrue(
            knowledge.search("bridge")
                .getJSONArray("citations")
                .length() >= 1,
        )
        val htmlText = knowledge.read(
            html.getJSONObject("source").getString("id"),
        ).getString("text")
        assertTrue(htmlText.contains("Bridge"))
        assertTrue(htmlText.contains("Important bridge notes"))
    }
}
