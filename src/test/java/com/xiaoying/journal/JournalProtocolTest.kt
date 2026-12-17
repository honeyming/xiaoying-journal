package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalProtocolTest {
    @Test
    fun voiceTranscriptAlsoBecomesSearchableBody() {
        val item = OutboxItem(
            id = "entry-1",
            kind = "voice",
            body = "今晚早睡",
            tags = listOf("生活"),
            createdAt = "2026-11-22T00:00:00Z",
            files = emptyList(),
            status = "pending",
            error = "",
        )

        val json = JournalProtocol.entryJson(item, "Test Phone")

        assertEquals("entry-1", json.getString("client_entry_id"))
        assertEquals("phone", json.getString("source_device"))
        assertEquals("今晚早睡", json.getString("body"))
        assertEquals("今晚早睡", json.getString("transcript"))
        assertEquals("生活", json.getJSONArray("tags").getString(0))
    }

    @Test
    fun privateFlagSurvivesLocalTimelineJson() {
        val item = OutboxItem(
            id = "private-local",
            kind = "text",
            body = "private",
            tags = emptyList(),
            createdAt = "2026-11-27T01:00:00Z",
            files = emptyList(),
            status = "pending",
            error = "",
            isPrivate = true,
        )

        val json = JournalProtocol.timelineItemJson(item, "Phone")

        assertTrue(json.getBoolean("is_private"))
    }

    @Test
    fun pendingItemBecomesLocalTimelineEntry() {
        val item = OutboxItem(
            id = "entry-local",
            kind = "mixed",
            body = "离线时也能看到",
            tags = listOf("离线"),
            createdAt = "2026-11-22T23:30:00Z",
            files = listOf(
                OutboxFile(
                    path = "C:\\cache\\photo.jpg",
                    name = "photo.jpg",
                    mimeType = "image/jpeg",
                ),
            ),
            status = "pending",
            error = "",
        )

        val json = JournalProtocol.timelineItemJson(item, "Test Phone")

        assertEquals("2026-11-23", json.getString("local_date"))
        assertTrue(json.getBoolean("local_pending"))
        assertEquals("离线时也能看到", json.getString("body"))
        val attachment = json.getJSONArray("attachments").getJSONObject(0)
        assertTrue(attachment.getBoolean("pending"))
        assertEquals("C:\\cache\\photo.jpg", attachment.getString("local_path"))
    }

    @Test
    fun localOnlyItemIsSavedWithoutPendingStatus() {
        val item = OutboxItem(
            id = "local-only",
            kind = "text",
            body = "手机本地保存",
            tags = emptyList(),
            createdAt = "2026-11-28T01:00:00Z",
            files = emptyList(),
            status = "pending",
            error = "failed to connect",
        )

        val json = JournalProtocol.timelineItemJson(
            item,
            "Phone",
            syncPending = false,
        )

        assertTrue(json.getBoolean("local_pending"))
        assertEquals(false, json.getBoolean("sync_pending"))
    }

    @Test
    fun permanentlyFailedUploadIsLocalInsteadOfPending() {
        val item = OutboxItem(
            id = "oversize-video",
            kind = "file",
            body = "视频只保存在手机",
            tags = emptyList(),
            createdAt = "2026-12-07T21:30:16Z",
            files = listOf(
                OutboxFile(
                    path = "/phone/video.mp4",
                    name = "video.mp4",
                    mimeType = "video/mp4",
                ),
            ),
            status = "failed",
            error = "HTTP 409: attachment_too_large",
        )

        val json = JournalProtocol.timelineItemJson(
            item,
            "Phone",
            syncPending = true,
        )

        assertTrue(json.getBoolean("local_pending"))
        assertEquals(false, json.getBoolean("sync_pending"))
        val attachment = json.getJSONArray("attachments").getJSONObject(0)
        assertEquals(false, attachment.getBoolean("pending"))
    }

    @Test
    fun pendingDeleteIsRemovedFromTimelinePayload() {
        val payload = JSONObject()
            .put(
                "items",
                JSONArray()
                    .put(JSONObject().put("id", "keep").put("body", "保留"))
                    .put(JSONObject().put("id", "delete").put("body", "删除")),
            )

        val filtered = JournalProtocol.withoutDeletedEntries(
            payload,
            setOf("delete"),
        )

        assertEquals(1, filtered.getJSONArray("items").length())
        assertEquals(
            "keep",
            filtered.getJSONArray("items").getJSONObject(0).getString("id"),
        )
    }

    @Test
    fun attachmentDeleteKeepsTheEntryAndItsOtherImages() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "entry-1")
                    .put("body", "正文保留")
                    .put(
                        "attachments",
                        JSONArray()
                            .put(JSONObject().put("id", "image-1"))
                            .put(JSONObject().put("id", "image-2")),
                    ),
            ),
        )

        val filtered = JournalProtocol.applyPendingDeletes(
            payload,
            listOf(
                JournalPendingDelete(
                    entryId = "entry-1",
                    attachmentId = "image-1",
                    deletedAt = 1L,
                ),
            ),
        )
        val entry = filtered.getJSONArray("items").getJSONObject(0)

        assertEquals("正文保留", entry.getString("body"))
        assertEquals(1, entry.getJSONArray("attachments").length())
        assertEquals(
            "image-2",
            entry.getJSONArray("attachments")
                .getJSONObject(0)
                .getString("id"),
        )
    }

    @Test
    fun pendingDeleteMatchesTheCachedClientIdAlias() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "local-client-1")
                    .put("client_entry_id", "client-1")
                    .put("body", "Delete everywhere"),
            ),
        )
        val deletion = JournalPendingDelete(
            entryId = "client-1",
            attachmentId = "",
            deletedAt = 1L,
        )

        val filtered = JournalProtocol.applyPendingDeletes(
            payload,
            listOf(deletion),
        )

        assertEquals(0, filtered.getJSONArray("items").length())
    }

    @Test
    fun pendingItemsRemainVisibleAndAreNotDuplicated() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "server-1")
                    .put("client_entry_id", "client-1"),
            ),
        )
        val pending = JSONArray()
            .put(
                JSONObject()
                    .put("id", "local-1")
                    .put("client_entry_id", "client-1"),
            )
            .put(
                JSONObject()
                    .put("id", "local-2")
                    .put("client_entry_id", "client-2"),
            )

        val merged = JournalProtocol.mergePendingItems(payload, pending)

        assertEquals(2, merged.getJSONArray("items").length())
        assertEquals(2, merged.getInt("pending"))
        assertEquals(
            "client-2",
            merged.getJSONArray("items").getJSONObject(1)
                .getString("client_entry_id"),
        )
    }

    @Test
    fun staleLocalPendingEntriesDisappearAfterRemovalFromOutbox() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "local-removed")
                        .put("client_entry_id", "removed")
                        .put("local_pending", true),
                )
                .put(
                    JSONObject()
                        .put("id", "local-active")
                        .put("client_entry_id", "active")
                        .put("local_pending", true),
                )
                .put(
                    JSONObject()
                        .put("id", "server-only")
                        .put("body", "保留远端帖子"),
                ),
        )

        val filtered = JournalProtocol.withoutInactiveLocalPending(
            payload,
            setOf("active"),
        )
        val items = filtered.getJSONArray("items")

        assertEquals(2, items.length())
        assertEquals(
            "local-active",
            items.getJSONObject(0).getString("id"),
        )
        assertEquals(
            "server-only",
            items.getJSONObject(1).getString("id"),
        )
    }

    @Test
    fun permanentServerFailuresAreNotRetriedForever() {
        assertTrue(
            JournalProtocol.isRetryableStoredError(
                "HTTP 503: backend unavailable",
            ),
        )
        assertTrue(
            JournalProtocol.isRetryableStoredError(
                "Connection timed out",
            ),
        )
        assertEquals(
            false,
            JournalProtocol.isRetryableStoredError(
                "HTTP 409: attachment_too_large",
            ),
        )
    }

    @Test
    fun failedConnectMessagesRemainRetryableAfterAppRestart() {
        assertTrue(
            JournalProtocol.isRetryableStoredError(
                "failed to connect to /192.168.1.21 (port 8788) " +
                    "from /10.0.0.12 (port 42886) after 15000ms",
            ),
        )
    }

    @Test
    fun emptyTodaySnapshotDoesNotHideEarlierCachedDates() {
        val history = JournalProtocol.mergeTimelineSnapshots(
            listOf(
                JSONObject().put("items", JSONArray()),
                JSONObject().put(
                    "items",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "nov-22")
                            .put("local_date", "2026-11-22")
                            .put("body", "今天准备继续去医院陪家人。"),
                    ),
                ),
            ),
        )

        assertEquals(1, history.getJSONArray("items").length())
        assertEquals(
            "nov-22",
            history.getJSONArray("items").getJSONObject(0).getString("id"),
        )
    }

    @Test
    fun phoneTimelineRetainsLocalOnlyEntriesWhenServerResponds() {
        val local = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "phone-only")
                        .put("body", "只在手机上"),
                )
                .put(
                    JSONObject()
                        .put("id", "shared")
                        .put("body", "旧正文"),
                ),
        )
        val incoming = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "shared")
                    .put("body", "Windows 更新后的正文"),
            ),
        )

        val merged = JournalProtocol.mergeTimelinePreservingLocal(
            local,
            incoming,
        )
        val items = merged.getJSONArray("items")

        assertEquals(2, items.length())
        assertEquals("phone-only", items.getJSONObject(0).getString("id"))
        assertEquals(
            "Windows 更新后的正文",
            items.getJSONObject(1).getString("body"),
        )
    }

    @Test
    fun confirmedDeleteCannotBeReplayedFromCachedTimeline() {
        val cached = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "deleted")
                    .put("body", "已经删除"),
            ),
        )
        val incoming = JSONObject().put("items", JSONArray())
        val tombstone = JournalPendingDelete(
            entryId = "deleted",
            attachmentId = "",
            deletedAt = 1L,
        )

        val merged = JournalProtocol.mergeTimelinePreservingLocal(
            cached,
            incoming,
        )
        val filtered = JournalProtocol.applyPendingDeletes(
            merged,
            listOf(tombstone),
        )

        assertEquals(0, filtered.getJSONArray("items").length())
    }

    @Test
    fun committedOfflineEditUpdatesCachedTimelineBody() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "shared")
                    .put("body", "旧正文")
                    .put("local_edit_pending", true),
            ),
        )

        val changed = JournalProtocol.applyEditToTimeline(
            payload,
            "shared",
            "新正文",
            listOf("离线"),
        )
        val item = payload.getJSONArray("items").getJSONObject(0)

        assertTrue(changed)
        assertEquals("新正文", item.getString("body"))
        assertEquals("离线", item.getJSONArray("tags").getString(0))
        assertEquals(false, item.has("local_edit_pending"))
    }

    @Test
    fun peerSyncTimelineUpdatesAndTombstonesWithoutErasingOtherLocalNotes() {
        val current = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("client_entry_id", "keep")
                        .put("body", "phone only"),
                )
                .put(
                    JSONObject()
                        .put("client_entry_id", "edit")
                        .put("body", "old"),
                )
                .put(
                    JSONObject()
                        .put("client_entry_id", "delete")
                        .put("body", "remove me"),
                ),
        )
        val incoming = JSONArray().put(
            JSONObject()
                .put("id", "remote-id")
                .put("client_entry_id", "edit")
                .put("body", "peer body"),
        )

        val merged = JournalProtocol.applyPeerSyncItems(
            current = current,
            incomingItems = incoming,
            deletedClientIds = setOf("delete"),
        )
        val items = merged.getJSONArray("items")

        assertEquals(2, items.length())
        assertEquals("keep", items.getJSONObject(0).getString("client_entry_id"))
        assertEquals("peer body", items.getJSONObject(1).getString("body"))
        assertEquals("remote-id", items.getJSONObject(1).getString("id"))
    }
}
