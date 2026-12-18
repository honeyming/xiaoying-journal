package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalXMindArchiveTest {
    @Test
    fun createsAndReadsModernXMindArchive() {
        val content =
            """[{"id":"sheet-1","title":"Ride","rootTopic":{"id":"root","title":"Ride"}}]"""
        val archive = JournalXMindArchive.create(content)
        val extracted = JournalXMindArchive.extract(archive)
        assertEquals("xmind", extracted.format)
        assertEquals(content, extracted.content)

        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip
                    .readBytes()
                    .toString(Charsets.UTF_8)
            }
        }
        assertEquals(
            listOf("content.json", "metadata.json", "manifest.json"),
            entries.keys.toList(),
        )
        assertEquals("{}", entries["metadata.json"])
        assertTrue(
            entries.getValue("manifest.json").contains(
                "\"content.json\":{}",
            ),
        )
    }

    @Test
    fun readsLegacyModernFirstAndRejectsMissingOrDamagedArchives() {
        val legacyBody = "<xmap-content version=\"2.0\"/>"
        val legacy = zipOf(
            mapOf("content.xml" to legacyBody),
        )
        val legacyResult = JournalXMindArchive.extract(legacy)
        assertEquals("xmind8", legacyResult.format)
        assertEquals(legacyBody, legacyResult.content)

        val modernWins = JournalXMindArchive.extract(
            zipOf(
                linkedMapOf(
                    "content.xml" to legacyBody,
                    "content.json" to "[]",
                ),
            ),
        )
        assertEquals("xmind", modernWins.format)
        assertEquals("[]", modernWins.content)

        val missing = assertThrows(
            IllegalArgumentException::class.java,
        ) {
            JournalXMindArchive.extract(
                zipOf(mapOf("metadata.json" to "{}")),
            )
        }
        assertTrue(missing.message!!.contains("content.json"))

        val damaged = assertThrows(
            IllegalArgumentException::class.java,
        ) {
            JournalXMindArchive.extract(
                byteArrayOf(1, 2, 3, 4, 5),
            )
        }
        assertTrue(damaged.message!!.contains("could not be read"))
    }

    private fun zipOf(entries: Map<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
