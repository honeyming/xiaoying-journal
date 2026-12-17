package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDocumentExtractionTest {
    @Test
    fun parsesFencedStructuredReceipt() {
        val result = JournalDocumentExtraction.parse(
            """
            ```json
            {
              "kind": "receipt",
              "title": "Dinner",
              "provider": "Small Pond",
              "fields": [{"label": "Total", "value": "¥86"}],
              "actions": [{
                "kind": "reminder",
                "title": "Submit receipt",
                "due_at": "2026-11-27"
              }]
            }
            ```
            """.trimIndent(),
            "receipt",
        )

        assertEquals("receipt", result.getString("kind"))
        assertEquals("Dinner", result.getString("title"))
        assertEquals(
            "¥86",
            result.getJSONArray("fields").getJSONObject(0).getString("value"),
        )
        assertEquals(
            "2026-11-27",
            result.getJSONArray("actions").getJSONObject(0).getString("due_at"),
        )
    }

    @Test
    fun localOcrFallbackStillProducesSavableFields() {
        val result = JournalDocumentExtraction.fromOcr(
            kind = "medical_report",
            title = "report.jpg",
            recognizedText = "医院：示例医院\n复查日期：2026-12-01",
        )
        val note = JournalDocumentExtraction.noteText(result)

        assertEquals("medical_report", result.getString("kind"))
        assertEquals(2, result.getJSONArray("fields").length())
        assertTrue(note.contains("医院：示例医院"))
        assertTrue(note.contains("医疗报告"))
    }
}
