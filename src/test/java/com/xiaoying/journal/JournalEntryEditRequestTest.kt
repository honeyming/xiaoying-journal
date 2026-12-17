package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalEntryEditRequestTest {
    @Test
    fun parsesBodyTagsFilesAndRemovalIds() {
        val root = Files.createTempDirectory("journal-edit-request").toFile()
        try {
            val photo = File(root, "photo one.jpg").apply {
                writeText("photo")
            }
            val empty = File(root, "empty.jpg").apply {
                writeBytes(byteArrayOf())
            }
            val missing = File(root, "missing.jpg")
            val request = JournalEntryEditRequest.parse(
                body = "\n  Evening ride  \n",
                tagsJson = JSONArray()
                    .put(" #travel ")
                    .put("family")
                    .put("#travel")
                    .put(" ")
                    .toString(),
                draftFilesJson = JSONArray()
                    .put(
                        JSONObject()
                            .put("path", photo.absolutePath)
                            .put("name", "显示名.jpg")
                            .put("mimeType", "image/jpeg"),
                    )
                    .put(
                        JSONObject()
                            .put("path", photo.absolutePath),
                    )
                    .put(JSONObject().put("path", empty.absolutePath))
                    .put(JSONObject().put("path", missing.absolutePath))
                    .put(JSONObject())
                    .toString(),
                removedAttachmentIdsJson = JSONArray()
                    .put(" local-client-0 ")
                    .put("draft-1")
                    .put("")
                    .put("remote-photo")
                    .put("local-client-0")
                    .toString(),
            )

            assertEquals("Evening ride", request.body)
            assertEquals(
                listOf("travel", "family", "travel"),
                request.tags,
            )
            assertEquals(2, request.additionalFiles.size)
            assertEquals(
                OutboxFile(
                    path = photo.absolutePath,
                    name = "显示名.jpg",
                    mimeType = "image/jpeg",
                ),
                request.additionalFiles[0],
            )
            assertEquals(
                OutboxFile(
                    path = photo.absolutePath,
                    name = photo.name,
                    mimeType = "application/octet-stream",
                ),
                request.additionalFiles[1],
            )
            assertEquals(
                listOf("local-client-0", "remote-photo"),
                request.removedAttachmentIds,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun invalidJsonArraysReturnEmptyFields() {
        val request = JournalEntryEditRequest.parse(
            body = "Body",
            tagsJson = "{broken",
            draftFilesJson = "{}",
            removedAttachmentIdsJson = "not-json",
        )

        assertEquals("Body", request.body)
        assertEquals(emptyList<String>(), request.tags)
        assertEquals(emptyList<OutboxFile>(), request.additionalFiles)
        assertEquals(emptyList<String>(), request.removedAttachmentIds)
    }

    @Test
    fun duplicateDraftPathsArePreserved() {
        val root = Files.createTempDirectory("journal-edit-duplicate").toFile()
        try {
            val photo = File(root, "photo.jpg").apply {
                writeText("photo")
            }
            val entry = JSONObject()
                .put("path", photo.absolutePath)
                .put("name", "photo.jpg")
                .put("mimeType", "image/jpeg")
            val request = JournalEntryEditRequest.parse(
                body = "Body",
                tagsJson = "[]",
                draftFilesJson = JSONArray()
                    .put(entry)
                    .put(JSONObject(entry.toString()))
                    .toString(),
                removedAttachmentIdsJson = "[]",
            )

            assertEquals(2, request.additionalFiles.size)
        } finally {
            root.deleteRecursively()
        }
    }
}
