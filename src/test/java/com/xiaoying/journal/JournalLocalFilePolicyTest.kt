package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalLocalFilePolicyTest {
    @Test
    fun resolvesOnlyCanonicalFilesInsideAllowedRoots() {
        val root = Files.createTempDirectory("journal-local-policy").toFile()
        try {
            val drafts = File(root, "journal-drafts").apply { mkdirs() }
            val opened = File(root, "journal-open").apply { mkdirs() }
            val allowed = File(drafts, "photo.jpg").apply {
                writeText("photo")
            }
            val nested = File(File(drafts, "nested").apply { mkdirs() }, "note.txt")
                .apply { writeText("note") }
            val outside = File(root, "outside.txt").apply {
                writeText("outside")
            }
            val sibling = File(
                File(root, "journal-drafts-evil").apply { mkdirs() },
                "photo.jpg",
            ).apply { writeText("sibling") }
            val traversal = File(drafts, "../outside.txt")
            val directory = File(drafts, "folder").apply { mkdirs() }
            val roots = listOf(drafts, opened)

            assertEquals(
                allowed.canonicalPath,
                JournalLocalFilePolicy.resolve(
                    allowed.path,
                    roots,
                    allowCachedFile = { false },
                )?.path,
            )
            assertEquals(
                nested.canonicalPath,
                JournalLocalFilePolicy.resolve(
                    nested.path,
                    roots,
                    allowCachedFile = { false },
                )?.path,
            )
            assertNull(
                JournalLocalFilePolicy.resolve(
                    outside.path,
                    roots,
                    allowCachedFile = { false },
                ),
            )
            assertNull(
                JournalLocalFilePolicy.resolve(
                    sibling.path,
                    roots,
                    allowCachedFile = { false },
                ),
            )
            assertNull(
                JournalLocalFilePolicy.resolve(
                    traversal.path,
                    roots,
                    allowCachedFile = { false },
                ),
            )
            assertNull(
                JournalLocalFilePolicy.resolve(
                    directory.path,
                    roots,
                    allowCachedFile = { false },
                ),
            )
            assertNull(
                JournalLocalFilePolicy.resolve(
                    File(drafts, "missing.jpg").path,
                    roots,
                    allowCachedFile = { false },
                ),
            )
            assertEquals(
                outside.canonicalPath,
                JournalLocalFilePolicy.resolve(
                    outside.path,
                    roots,
                    allowCachedFile = { file ->
                        file.canonicalPath == outside.canonicalPath
                    },
                )?.path,
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
