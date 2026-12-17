package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalMediaCacheTest {
    @Test
    fun emptyAttachmentIdsNeverMapToTheMediaRoot() {
        assertNull(JournalMediaCache.safeFolderName(""))
        assertNull(JournalMediaCache.safeFolderName("   "))
    }

    @Test
    fun attachmentIdsMapToStableChildFolderNames() {
        assertEquals(
            "b551ed4daeec4ae1bdbdfcaf42fcafc2",
            JournalMediaCache.safeFolderName(
                "b551ed4daeec4ae1bdbdfcaf42fcafc2",
            ),
        )
        assertEquals(
            ".._.._outside",
            JournalMediaCache.safeFolderName("../../outside"),
        )
    }
}
