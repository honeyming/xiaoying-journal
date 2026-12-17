package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalPeerSyncEngineTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun bundleRoundTripPreservesRecordsAndBase() {
        val record = entryRecord(
            content = JSONObject().put("title", "Morning"),
            payload = JSONObject().put("future_envelope", true),
        )
        val bundle = JournalPeerSyncEngine.bundle(
            deviceId = "phone-a",
            records = listOf(record),
            baseRecords = listOf(record),
        )
        val restored = JournalPeerSyncEngine.parseBundle(bundle.toString())

        assertEquals("phone-a", restored.deviceId)
        assertEquals(1, restored.records.size)
        assertEquals(1, restored.baseRecords.size)
        assertTrue(
            restored.records.single().toJson()
                .getBoolean("future_envelope"),
        )
    }

    @Test
    fun bundleNeverSendsAnotherPhonesPrivateMediaPaths() {
        val record = entryRecord(
            payload = JSONObject()
                .put("id", "server-id")
                .put("client_entry_id", "client-a")
                .put("local_date", "2026-12-05")
                .put(
                    "attachments",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "image-1")
                            .put("cached_path", "/data/phone-a/image.jpg")
                            .put("display_path", "/data/phone-a/display.jpg")
                            .put("content_sha256", "abc"),
                    ),
                ),
        )

        val bundle = JournalPeerSyncEngine.parseBundle(
            JournalPeerSyncEngine.bundle(
                "phone-a",
                listOf(record),
                emptyList(),
            ).toString(),
        )
        val attachment = bundle.records.single().payload
            .getJSONArray("attachments")
            .getJSONObject(0)

        assertFalse(attachment.has("cached_path"))
        assertFalse(attachment.has("display_path"))
        assertEquals("abc", attachment.getString("content_sha256"))
    }

    @Test
    fun remoteOnlyEntryIsCountedAndKept() {
        val remote = entryRecord(
            key = JournalPeerSyncKeys.entry("remote-entry"),
            content = JSONObject()
                .put("title", "Remote note")
                .put("body", "from phone B"),
        )
        val result = JournalPeerSyncEngine.merge(
            localRecords = emptyList(),
            remoteBundle = JournalPeerSyncEngine.bundle(
                "phone-b",
                listOf(remote),
                emptyList(),
            ),
            baseRecords = emptyList(),
            nowUtc = NOW,
        )

        assertEquals(1, result.receivedCount)
        assertEquals(0, result.sentCount)
        assertEquals(1, result.mergedRecords.size)
        assertFalse(result.requiresConfirmation)
    }

    @Test
    fun simultaneousEditProducesTwoOpenableVersions() {
        val key = JournalPeerSyncKeys.entry("shared")
        val base = entryRecord(
            key = key,
            content = JSONObject()
                .put("title", "Base title")
                .put("body", "base"),
        )
        val local = entryRecord(
            key = key,
            content = JSONObject()
                .put("title", "Local title")
                .put("body", "edited on phone A"),
            updatedAt = "2026-12-05T10:00:00Z",
        )
        val remote = entryRecord(
            key = key,
            content = JSONObject()
                .put("title", "Remote title")
                .put("body", "edited on phone B"),
            updatedAt = "2026-12-05T10:01:00Z",
        )
        val result = JournalPeerSyncEngine.merge(
            localRecords = listOf(local),
            remoteBundle = JournalPeerSyncEngine.bundle(
                "phone-b",
                listOf(remote),
                listOf(base),
            ),
            baseRecords = listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertEquals(1, result.conflicts.size)
        assertTrue(result.requiresConfirmation)
        assertEquals(2, result.conflictVersions.size)
        assertEquals(
            setOf("Local title", "Remote title"),
            result.conflictVersions.map { it.title }.toSet(),
        )
        assertEquals(
            setOf("edited on phone A", "edited on phone B"),
            result.conflictVersions.map { it.body }.toSet(),
        )
    }

    @Test
    fun emptyRemoteSnapshotRequiresConfirmation() {
        val local = entryRecord()
        val result = JournalPeerSyncEngine.merge(
            localRecords = listOf(local),
            remoteBundle = JournalPeerSyncEngine.bundle(
                "phone-b",
                emptyList(),
                emptyList(),
            ),
            baseRecords = emptyList(),
            nowUtc = NOW,
        )

        assertTrue(result.requiresConfirmation)
        assertEquals("empty_remote_snapshot", result.confirmationReason)
        assertEquals(1, result.mergedRecords.size)
    }

    @Test
    fun syncBaseSurvivesRestartPerPeer() {
        val root = File(temporary.root, "journal-peer-sync")
        val store = JournalPeerSyncStateStore(root)
        val peer = "ab".repeat(32)
        val record = entryRecord()

        store.saveBase(peer, listOf(record), NOW)

        val reopened = JournalPeerSyncStateStore(root)
        val base = reopened.loadBase(peer)
        assertEquals(1, base.size)
        assertEquals(record.businessKey, base.single().businessKey)
    }

    @Test
    fun timelineProjectionAppliesSelectedFacetsAndDropsDeletedEntries() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val record = JournalPeerRecord(
            entityType = JournalPeerSyncKeys.ENTRY,
            businessKey = key,
            updatedAtUtc = NOW,
            facets = mapOf(
                JournalPeerFacets.CONTENT to JournalPeerFacets.of(
                    JSONObject()
                        .put("title", "Selected")
                        .put("body", "Remote body"),
                    NOW,
                ),
                JournalPeerFacets.FLAGS to JournalPeerFacets.of(
                    JSONObject().put("is_favorite", true),
                    NOW,
                ),
            ),
            payload = JSONObject()
                .put("id", "server-id")
                .put("client_entry_id", "client-a")
                .put("local_date", "2026-12-05"),
        )
        val deleted = entryRecord(
            key = JournalPeerSyncKeys.entry("client-b"),
            payload = JSONObject().put("client_entry_id", "client-b"),
            deletedAt = "2026-12-05T10:00:00Z",
        )

        val payload = JournalPeerSyncProjection.timelinePayload(
            listOf(record, deleted),
        )
        val items = payload.getJSONArray("items")

        assertEquals(1, items.length())
        assertEquals("Selected", items.getJSONObject(0).getString("title"))
        assertEquals(
            "Remote body",
            items.getJSONObject(0).getString("body"),
        )
        assertTrue(items.getJSONObject(0).getBoolean("is_favorite"))
    }

    @Test
    fun timelineProjectionAttachesStagedMediaToTheLocalObject() {
        val record = JournalPeerRecord(
            entityType = JournalPeerSyncKeys.ENTRY,
            businessKey = JournalPeerSyncKeys.entry("client-a"),
            updatedAtUtc = NOW,
            facets = mapOf(
                JournalPeerFacets.CONTENT to JournalPeerFacets.of(
                    JSONObject().put("body", "with photo"),
                    NOW,
                ),
                JournalPeerFacets.MEDIA to JournalPeerFacets.of(
                    JSONObject().put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "image-1")
                                .put("file_name", "river.jpg")
                                .put("mime_type", "image/jpeg"),
                        ),
                    ),
                    NOW,
                ),
            ),
            payload = JSONObject()
                .put("id", "server-id")
                .put("client_entry_id", "client-a")
                .put("local_date", "2026-12-05"),
        )
        val media = JournalPeerLocalMedia(
            attachmentId = "image-1",
            cachedPath = "/phone/objects/image-1.jpg",
            displayPath = "/phone/objects/display.jpg",
            thumbnailPath = "/phone/objects/thumb.jpg",
            sha256 = "abc",
            byteSize = 42,
        )

        val attachment = JournalPeerSyncProjection.timelinePayload(
            listOf(record),
            mapOf("image-1" to media),
        ).getJSONArray("items")
            .getJSONObject(0)
            .getJSONArray("attachments")
            .getJSONObject(0)

        assertEquals("/phone/objects/image-1.jpg", attachment.getString("cached_path"))
        assertEquals("river.jpg", attachment.getString("file_name"))
        assertEquals("abc", attachment.getString("content_sha256"))
    }

    private fun entryRecord(
        key: String = JournalPeerSyncKeys.entry("client-a"),
        content: JSONObject = JSONObject()
            .put("title", "Title")
            .put("body", "body"),
        updatedAt: String = NOW,
        deletedAt: String? = null,
        payload: JSONObject = JSONObject()
            .put("id", "server-id")
            .put("client_entry_id", "client-a")
            .put("local_date", "2026-12-05"),
    ): JournalPeerRecord = JournalPeerRecord(
        entityType = JournalPeerSyncKeys.ENTRY,
        businessKey = key,
        updatedAtUtc = updatedAt,
        deletedAtUtc = deletedAt,
        facets = mapOf(
            JournalPeerFacets.CONTENT to JournalPeerFacets.of(
                content,
                updatedAt,
            ),
        ),
        payload = payload,
    )

    private companion object {
        const val NOW = "2026-12-05T10:00:00Z"
    }
}
