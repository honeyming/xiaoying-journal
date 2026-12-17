package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

data class JournalInboundPart(
    val fieldName: String,
    val fileName: String,
    val mimeType: String,
    val file: File,
)

object JournalInboundMultipart {
    private const val MAX_HEADER_BYTES = 64 * 1024
    private const val MAX_PARTS = 12
    private val crlf = byteArrayOf(13, 10)
    private val headerEnd = byteArrayOf(13, 10, 13, 10)

    fun boundary(contentType: String): String? {
        if (!contentType.lowercase().startsWith("multipart/form-data")) {
            return null
        }
        return Regex(
            """(?:^|;)\s*boundary=(?:"([^"]+)"|([^;]+))""",
            RegexOption.IGNORE_CASE,
        ).find(contentType)?.let { match ->
            match.groupValues[1].ifBlank { match.groupValues[2] }
                .trim()
                .takeIf { it.isNotEmpty() && it.length <= 200 }
        }
    }

    fun parse(
        body: File,
        boundary: String,
        destination: File,
    ): List<JournalInboundPart> {
        require(body.isFile && body.length() > 0L) { "Empty request body" }
        destination.mkdirs()
        val delimiter = "--$boundary".toByteArray(Charsets.UTF_8)
        val parts = mutableListOf<JournalInboundPart>()
        RandomAccessFile(body, "r").use { source ->
            var cursor = find(source, delimiter, 0L)
            require(cursor >= 0L) { "Multipart boundary is missing" }
            while (true) {
                require(parts.size < MAX_PARTS) { "Too many form parts" }
                cursor += delimiter.size
                if (startsWith(source, cursor, byteArrayOf(45, 45))) {
                    return parts
                }
                require(startsWith(source, cursor, crlf)) {
                    "Malformed multipart boundary"
                }
                cursor += crlf.size
                val rawHeadersEnd = find(source, headerEnd, cursor)
                require(
                    rawHeadersEnd >= cursor &&
                        rawHeadersEnd - cursor <= MAX_HEADER_BYTES,
                ) {
                    "Multipart headers are missing or too large"
                }
                val headers = readBytes(
                    source,
                    cursor,
                    (rawHeadersEnd - cursor).toInt(),
                ).toString(Charsets.UTF_8)
                val dataStart = rawHeadersEnd + headerEnd.size
                val nextBoundary = find(source, delimiter, dataStart)
                require(
                    nextBoundary >= dataStart + crlf.size &&
                        startsWith(
                            source,
                            nextBoundary - crlf.size,
                            crlf,
                        ),
                ) {
                    "Multipart part is incomplete"
                }
                val dataEnd = nextBoundary - crlf.size
                val disposition = headerValue(
                    headers,
                    "content-disposition",
                ).orEmpty()
                val fieldName = parameter(disposition, "name")
                    ?: error("Multipart field name is missing")
                val fileName = parameter(disposition, "filename")
                    .orEmpty()
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .filterNot(Char::isISOControl)
                    .trim()
                    .take(240)
                val mimeType = headerValue(headers, "content-type")
                    .orEmpty()
                    .ifBlank {
                        fileName.takeIf(String::isNotBlank)
                            ?.let {
                                java.net.URLConnection
                                    .guessContentTypeFromName(it)
                            }
                            .orEmpty()
                    }
                    .ifBlank { "application/octet-stream" }
                val partFile = File(
                    destination,
                    "part-${parts.size.toString().padStart(3, '0')}.bin",
                )
                copyRange(
                    source,
                    partFile,
                    dataStart,
                    dataEnd - dataStart,
                )
                parts += JournalInboundPart(
                    fieldName = fieldName,
                    fileName = fileName,
                    mimeType = mimeType,
                    file = partFile,
                )
                cursor = nextBoundary
            }
        }
    }

    private fun parameter(disposition: String, name: String): String? =
        Regex(
            """(?:^|;)\s*$name=(?:"((?:\\.|[^"])*)"|([^;]+))""",
            RegexOption.IGNORE_CASE,
        ).find(disposition)?.let { match ->
            match.groupValues[1]
                .ifBlank { match.groupValues[2] }
                .trim()
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }

    private fun headerValue(headers: String, name: String): String? =
        headers.lineSequence()
            .firstOrNull {
                it.substringBefore(':', "").trim()
                    .equals(name, ignoreCase = true)
            }
            ?.substringAfter(':', "")
            ?.trim()

    private fun startsWith(
        source: RandomAccessFile,
        offset: Long,
        expected: ByteArray,
    ): Boolean {
        if (offset < 0L || offset + expected.size > source.length()) {
            return false
        }
        source.seek(offset)
        val actual = ByteArray(expected.size)
        if (source.read(actual) != expected.size) return false
        return actual.contentEquals(expected)
    }

    private fun readBytes(
        source: RandomAccessFile,
        offset: Long,
        length: Int,
    ): ByteArray {
        source.seek(offset)
        return ByteArray(length).also {
            source.readFully(it)
        }
    }

    private fun copyRange(
        source: RandomAccessFile,
        destination: File,
        offset: Long,
        length: Long,
    ) {
        source.seek(offset)
        val buffer = ByteArray(64 * 1024)
        var remaining = length
        FileOutputStream(destination).use { output ->
            while (remaining > 0L) {
                val read = source.read(
                    buffer,
                    0,
                    minOf(buffer.size.toLong(), remaining).toInt(),
                )
                if (read <= 0) error("Unexpected end of multipart data")
                output.write(buffer, 0, read)
                remaining -= read
            }
        }
    }

    private fun find(
        source: RandomAccessFile,
        needle: ByteArray,
        start: Long,
    ): Long {
        if (start < 0L || start >= source.length()) return -1L
        source.seek(start)
        val chunk = ByteArray(64 * 1024)
        var carry = ByteArray(0)
        var base = start
        while (true) {
            val read = source.read(chunk)
            if (read <= 0) return -1L
            val window = carry + chunk.copyOf(read)
            val index = indexOf(window, needle)
            if (index >= 0) return base - carry.size + index
            val retained = minOf(carry.size + read, needle.size - 1)
            carry = window.copyOfRange(window.size - retained, window.size)
            base += read
        }
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        for (index in 0..haystack.size - needle.size) {
            var matched = true
            for (needleIndex in needle.indices) {
                if (haystack[index + needleIndex] != needle[needleIndex]) {
                    matched = false
                    break
                }
            }
            if (matched) return index
        }
        return -1
    }
}
