package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalLongImageExportTest {
    @Test
    fun splitsLongPagesAndNamesThemDeterministically() {
        assertEquals(3, JournalLongImageExport.pageCount(5_000, 2_000))
        assertEquals("xiaoying-note.png", JournalLongImageExport.pageName("xiaoying-note", 0, 1))
        assertEquals("xiaoying-note-01.png", JournalLongImageExport.pageName("xiaoying-note", 0, 3))
        assertEquals("xiaoying-note-03.png", JournalLongImageExport.pageName("xiaoying-note", 2, 3))
    }
}
