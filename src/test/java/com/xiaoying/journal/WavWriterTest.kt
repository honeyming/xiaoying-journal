package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class WavWriterTest {
    @Test
    fun writesValidPcm16MonoHeader() {
        val output = ByteArrayOutputStream()
        WavWriter.writeHeader(output, pcmByteCount = 32)
        val bytes = output.toByteArray()

        assertEquals("RIFF", bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals(68, ByteBuffer.wrap(bytes, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int)
        assertEquals("WAVE", bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII))
        assertEquals(16_000, ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int)
        assertEquals(32, ByteBuffer.wrap(bytes, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int)
    }

    @Test
    fun reportsDurationFromPcmBytes() {
        assertEquals(2_000, WavWriter.durationMillis(64_000))
    }
}
