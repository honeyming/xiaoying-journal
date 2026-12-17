package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class YingModelPackStateStoreTest {
    @Test
    fun remembersDownloadStateAndRejectsUnknownStatus() {
        val root = Files.createTempDirectory("ying-pack-state").toFile()
        try {
            val file = File(root, "model-pack-state.json")
            val store = YingModelPackStateStore(file)
            store.update(
                YingModelPackState(
                    packId = "ying-small",
                    status = YingModelPackStatus.PAUSED,
                    downloadedBytes = 512,
                    totalBytes = 1024,
                    etag = "\"v1\"",
                    error = "",
                    updatedAt = "2026-12-09T00:00:00Z",
                ),
            )

            val restored = YingModelPackStateStore(file)
                .get("ying-small")

            assertEquals(YingModelPackStatus.PAUSED, restored?.status)
            assertEquals(512L, restored?.downloadedBytes)
            assertEquals("\"v1\"", restored?.etag)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun writesAtomicallyAndIgnoresUnknownStatuses() {
        val root = Files.createTempDirectory("ying-pack-state").toFile()
        try {
            val file = File(root, "model-pack-state.json")
            file.writeText(
                """
                {"packs":[
                  {"packId":"known","status":"READY"},
                  {"packId":"unknown","status":"REMOVED"}
                ]}
                """.trimIndent(),
            )

            val store = YingModelPackStateStore(file)

            assertEquals(
                listOf("known"),
                store.list().map(YingModelPackState::packId),
            )
            assertEquals(
                YingModelPackStatus.READY,
                store.get("known")?.status,
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
