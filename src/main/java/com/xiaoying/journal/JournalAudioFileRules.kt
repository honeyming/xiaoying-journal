package com.xiaoying.journal

import java.io.File
import java.io.FileInputStream

internal object JournalAudioFileRules {
    fun extensionFor(mime: String, file: File): String = when {
        mime.contains("wav", ignoreCase = true) -> ".wav"
        mime.contains("mpeg", ignoreCase = true) ||
            mime.contains("mp3", ignoreCase = true) -> ".mp3"
        mime.contains("mp4", ignoreCase = true) ||
            mime.contains("m4a", ignoreCase = true) -> ".m4a"
        mime.contains("ogg", ignoreCase = true) -> ".ogg"
        mime.contains("webm", ignoreCase = true) -> ".webm"
        hasRiffWaveHeader(file) -> ".wav"
        else -> ".audio"
    }

    private fun hasRiffWaveHeader(file: File): Boolean {
        val header = ByteArray(12)
        val count = FileInputStream(file).use { it.read(header) }
        return count == header.size &&
            header.copyOfRange(0, 4).contentEquals(
                byteArrayOf(
                    'R'.code.toByte(),
                    'I'.code.toByte(),
                    'F'.code.toByte(),
                    'F'.code.toByte(),
                ),
            ) &&
            header.copyOfRange(8, 12).contentEquals(
                byteArrayOf(
                    'W'.code.toByte(),
                    'A'.code.toByte(),
                    'V'.code.toByte(),
                    'E'.code.toByte(),
                ),
            )
    }
}
