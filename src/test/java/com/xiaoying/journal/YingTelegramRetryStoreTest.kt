package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YingTelegramRetryStoreTest {
    @Test
    fun persistsTheLastRequestAndItsAttachmentPaths() {
        val root = Files.createTempDirectory("ying-retry-store").toFile()
        try {
            val store = YingTelegramRetryStore(
                File(root, "retry.json"),
            )
            val request = JSONObject()
                .put("prompt", "Summarize this")
                .put(
                    "attachments",
                    JSONArray().put(
                        JSONObject()
                            .put("path", "/tmp/photo.jpg")
                            .put("mimeType", "image/jpeg"),
                    ),
                )

            store.save(request)

            assertEquals(
                "Summarize this",
                store.load()?.getString("prompt"),
            )
            assertEquals(
                listOf("/tmp/photo.jpg"),
                store.attachmentPaths(),
            )
            store.clear()
            assertNull(store.load())
        } finally {
            root.deleteRecursively()
        }
    }
}
