package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingWorkspaceStoreTest {
    @Test
    fun writesListsCopiesMovesAndDeletesInsideWorkspace() {
        val root = Files.createTempDirectory("ying-workspace").toFile()
        val store = YingWorkspaceStore(root)

        store.createDirectory("notes")
        store.writeText("notes/today.md", "hello")
        store.copy("notes/today.md", "notes/copy.md")
        store.move("notes/copy.md", "archive.md")

        assertEquals("hello", store.readText("notes/today.md"))
        assertEquals("hello", store.readText("archive.md"))
        assertEquals(2, store.list().length())
        assertEquals("archive.md", store.list().getJSONObject(0).getString("name"))

        store.delete("notes", recursive = true)
        store.delete("archive.md")
        assertFalse(root.resolve("notes").exists())
        assertFalse(root.resolve("archive.md").exists())
    }

    @Test
    fun importsAStreamWithoutExceedingLimits() {
        val root = Files.createTempDirectory("ying-import").toFile()
        val store = YingWorkspaceStore(root)

        val item = store.writeStream(
            "inbox/message.txt",
            ByteArrayInputStream("from another app".toByteArray()),
            "test",
        )

        assertEquals("inbox/message.txt", item.getString("path"))
        assertEquals("from another app", store.readText("inbox/message.txt"))
    }

    @Test
    fun rejectsTraversalAbsoluteAndOversizedFiles() {
        val root = Files.createTempDirectory("ying-sandbox").toFile()
        val store = YingWorkspaceStore(
            root,
            maxFileBytes = 4,
            maxTotalBytes = 8,
        )

        assertThrows(IllegalArgumentException::class.java) {
            store.writeText("../escape.txt", "no")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.writeText("/data/escape.txt", "no")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.writeText("large.txt", "12345")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.writeText("a.txt", "1234")
            store.writeText("b.txt", "1234")
            store.writeText("c.txt", "1")
        }
    }

    @Test
    fun rejectsSymbolicLinkEscapes() {
        val root = Files.createTempDirectory("ying-links").toFile()
        val outside = Files.createTempDirectory("ying-outside").toFile()
        Files.write(
            outside.resolve("secret.txt").toPath(),
            "secret".toByteArray(),
        )
        val link = root.resolve("linked")
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (_error: UnsupportedOperationException) {
            return
        } catch (_error: java.nio.file.FileSystemException) {
            return
        }
        val store = YingWorkspaceStore(root)

        assertThrows(IllegalArgumentException::class.java) {
            store.readText("linked/secret.txt")
        }
        assertTrue(outside.resolve("secret.txt").exists())
    }
}
