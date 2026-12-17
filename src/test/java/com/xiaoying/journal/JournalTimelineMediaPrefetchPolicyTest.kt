package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalTimelineMediaPrefetchPolicyTest {
    @Test
    fun prioritizesNewestAndPinnedAttachmentsWithinABoundedBatch() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(item("new", listOf(image("img-new"), video("video-new"))))
                .put(item("second", listOf(image("img-cached"), audio("audio-1"))))
                .put(item("third", listOf(image("img-2"))))
                .put(item("fourth", listOf(image("img-3"))))
                .put(item("fifth", listOf(image("img-4"))))
                .put(item("sixth", listOf(image("img-5"))))
                .put(
                    item(
                        "old-favorite",
                        listOf(image("fav-img")),
                        favorite = true,
                    ),
                )
                .put(
                    item(
                        "old-pinned",
                        listOf(video("vid-pinned")),
                        pinned = true,
                    ),
                ),
        )
        val cached = setOf("img-cached")
        val askedKinds = mutableListOf<Pair<String, String>>()

        val plan = JournalTimelineMediaPrefetchPolicy.plan(
            payload = payload,
            needsCache = { id, kind ->
                askedKinds += id to kind
                id !in cached
            },
            limit = 4,
        )

        assertEquals(
            listOf("img-new", "video-new", "audio-1", "fav-img"),
            plan.batch.map { it.attachmentId },
        )
        assertEquals("image", plan.batch[0].kind)
        assertEquals("video-cover", plan.batch[1].kind)
        assertEquals("audio", plan.batch[2].kind)
        assertTrue(plan.remaining > 0)
        assertTrue(askedKinds.any { it.first == "video-new" && it.second == "video-cover" })
        assertTrue(askedKinds.none { it.second.startsWith("video-original") })
        assertTrue(plan.batch.none { it.attachmentId == "img-cached" })
    }

    @Test
    fun capsVideoCoversAndKeepsRemainingCount() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(item("a", listOf(video("v1"))))
                .put(item("b", listOf(video("v2"))))
                .put(item("c", listOf(video("v3"))))
                .put(item("d", listOf(video("v4")))),
        )

        val plan = JournalTimelineMediaPrefetchPolicy.plan(
            payload = payload,
            needsCache = { _, kind -> kind == "video-cover" },
            limit = 6,
        )

        assertEquals(2, plan.batch.size)
        assertEquals(2, plan.remaining)
        assertTrue(plan.batch.all { it.kind == "video-cover" })
        assertEquals(listOf("v1", "v2"), plan.batch.map { it.attachmentId })
    }

    @Test
    fun skipsVideoCoverWhenItsThumbnailAlreadyExists() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(item("a", listOf(video("v-cached"))))
                .put(item("b", listOf(image("photo")))),
        )

        val plan = JournalTimelineMediaPrefetchPolicy.plan(
            payload = payload,
            needsCache = { id, kind ->
                !(id == "v-cached" && kind == "video-cover")
            },
            limit = 6,
        )

        assertEquals(listOf("photo"), plan.batch.map { it.attachmentId })
        assertEquals(0, plan.remaining)
    }

    private fun item(
        title: String,
        attachments: List<JSONObject>,
        favorite: Boolean = false,
        pinned: Boolean = false,
    ): JSONObject = JSONObject()
        .put("title", title)
        .put("is_favorite", favorite)
        .put("is_pinned", pinned)
        .put("attachments", JSONArray(attachments))

    private fun image(id: String): JSONObject = JSONObject()
        .put("id", id)
        .put("file_name", "$id.jpg")
        .put("mime_type", "image/jpeg")

    private fun video(id: String): JSONObject = JSONObject()
        .put("id", id)
        .put("file_name", "$id.mp4")
        .put("mime_type", "video/mp4")

    private fun audio(id: String): JSONObject = JSONObject()
        .put("id", id)
        .put("file_name", "$id.m4a")
        .put("mime_type", "audio/mp4")
}
