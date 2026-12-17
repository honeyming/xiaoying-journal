package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OkHttpYingModelDownloadTransportTest {
    @Test
    fun parsesContentRangeStartAndTotal() {
        assertEquals(
            YingContentRange(start = 512, total = 4096),
            OkHttpYingModelDownloadTransport.parseContentRange(
                "bytes 512-4095/4096",
            ),
        )
    }

    @Test
    fun parsesUnsatisfiedRangeAndRejectsMalformedValues() {
        assertEquals(
            YingContentRange(start = null, total = 4096),
            OkHttpYingModelDownloadTransport.parseContentRange(
                "bytes */4096",
            ),
        )
        assertNull(
            OkHttpYingModelDownloadTransport.parseContentRange(
                "garbage",
            ),
        )
    }
}
