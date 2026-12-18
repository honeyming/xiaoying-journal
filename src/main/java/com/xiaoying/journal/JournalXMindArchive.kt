package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object JournalXMindArchive {
    private const val MAX_ARCHIVE_BYTES = 20 * 1024 * 1024
    private const val MAX_CONTENT_BYTES = 5 * 1024 * 1024
    private const val MAX_ENTRIES = 200
    private const val MANIFEST =
        """{"file-entries":{"content.json":{},"metadata.json":{}}}"""

    data class ExtractedContent(
        val format: String,
        val content: String,
    )

    fun create(contentJson: String): ByteArray {
        val content = contentJson.toByteArray(Charsets.UTF_8)
        require(content.isNotEmpty()) {
            "XMind export content is empty."
        }
        require(content.size <= MAX_CONTENT_BYTES) {
            "XMind export content is larger than 5 MB."
        }
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            put(zip, "content.json", content)
            put(zip, "metadata.json", "{}".toByteArray(Charsets.UTF_8))
            put(zip, "manifest.json", MANIFEST.toByteArray(Charsets.UTF_8))
        }
        return output.toByteArray()
    }

    fun extract(archive: ByteArray): ExtractedContent {
        require(archive.size in 4..MAX_ARCHIVE_BYTES) {
            "This XMind file is empty or too large."
        }
        try {
            ZipInputStream(
                ByteArrayInputStream(archive),
            ).use { zip ->
                var entries = 0
                var legacyContent: String? = null
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries += 1
                    require(entries <= MAX_ENTRIES) {
                        "This XMind file contains too many entries."
                    }
                    if (entry.name == "content.json") {
                        val content = readLimited(zip, MAX_CONTENT_BYTES)
                            .toString(Charsets.UTF_8)
                        require(content.isNotBlank()) {
                            "This XMind file has no readable topics."
                        }
                        return ExtractedContent("xmind", content)
                    }
                    if (entry.name == "content.xml") {
                        legacyContent = readLimited(
                            zip,
                            MAX_CONTENT_BYTES,
                        ).toString(Charsets.UTF_8)
                    }
                }
                require(entries > 0) {
                    "This XMind file could not be read."
                }
                if (legacyContent != null) {
                    require(legacyContent.isNotBlank()) {
                        "This XMind file has no readable topics."
                    }
                    return ExtractedContent("xmind8", legacyContent)
                }
                throw IllegalArgumentException(
                    "This XMind file has no content.json or content.xml.",
                )
            }
        } catch (error: IllegalArgumentException) {
            throw error
        } catch (_error: Exception) {
            throw IllegalArgumentException(
                "This XMind file could not be read.",
            )
        }
    }

    private fun put(
        zip: ZipOutputStream,
        name: String,
        bytes: ByteArray,
    ) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun readLimited(
        zip: ZipInputStream,
        limit: Int,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) {
                "XMind content is larger than 5 MB."
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
