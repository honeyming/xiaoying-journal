package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPeerSyncPlannerTest {
    @Test
    fun businessKeysUseStableClientIdentifiers() {
        assertEquals(
            "entry:client-a",
            JournalPeerSyncKeys.entry("client-a"),
        )
        assertEquals(
            "attachment:client-a:image-1",
            JournalPeerSyncKeys.attachment("client-a", "image-1"),
        )
        assertEquals(
            "entry-metadata:client-a",
            JournalPeerSyncKeys.entryMetadata("client-a"),
        )
        assertEquals(
            "entry-version:client-a:version-1",
            JournalPeerSyncKeys.entryVersion("client-a", "version-1"),
        )
        assertEquals(
            "calendar:event-1",
            JournalPeerSyncKeys.calendarEvent("event-1"),
        )
        assertEquals(
            "template:template-1",
            JournalPeerSyncKeys.template("template-1"),
        )
        assertEquals(
            "ying-memory:memory-1",
            JournalPeerSyncKeys.yingMemory("memory-1"),
        )
        assertEquals(
            "ying-settings:personal",
            JournalPeerSyncKeys.yingSettings("personal"),
        )
    }

    @Test
    fun independentFacetsHashOnlyTheirOwnFields() {
        val base = entryRecord(
            content = content("same body"),
            flags = flags(favorite = false),
        )
        val contentChanged = entryRecord(
            content = content("new body"),
            flags = flags(favorite = false),
        )
        val flagsChanged = entryRecord(
            content = content("same body"),
            flags = flags(favorite = true),
        )

        assertEquals(
            base.facet(JournalPeerFacets.CONTENT).hash,
            flagsChanged.facet(JournalPeerFacets.CONTENT).hash,
        )
        assertNotEquals(
            base.facet(JournalPeerFacets.CONTENT).hash,
            contentChanged.facet(JournalPeerFacets.CONTENT).hash,
        )
        assertEquals(
            base.facet(JournalPeerFacets.FLAGS).hash,
            contentChanged.facet(JournalPeerFacets.FLAGS).hash,
        )
        assertNotEquals(
            base.facet(JournalPeerFacets.FLAGS).hash,
            flagsChanged.facet(JournalPeerFacets.FLAGS).hash,
        )
    }

    @Test
    fun remoteDisjointFacetChangeMergesIntoLocalRecord() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val base = entryRecord(key = key, favorite = false)
        val local = entryRecord(
            key = key,
            content = content("local body"),
            updatedAt = "2026-12-05T10:00:00Z",
        )
        val remote = entryRecord(
            key = key,
            favorite = true,
            updatedAt = "2026-12-05T10:01:00Z",
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            base = listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        val merged = plan.mergedRecords.single()
        assertEquals(
            "local body",
            merged.facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
        assertTrue(
            merged.facet(JournalPeerFacets.FLAGS).data
                .getBoolean("is_favorite"),
        )
        assertTrue(plan.conflicts.isEmpty())
    }

    @Test
    fun simultaneousContentEditsKeepBothVersions() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val base = entryRecord(key = key, content = content("base"))
        val local = entryRecord(
            key = key,
            content = content("edited on A"),
            updatedAt = "2026-12-05T10:00:00Z",
        )
        val remote = entryRecord(
            key = key,
            content = content("edited on B"),
            updatedAt = "2026-12-05T10:01:00Z",
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            base = listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertEquals(1, plan.mergedRecords.size)
        assertEquals(
            "edited on A",
            plan.mergedRecords.single()
                .facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
        assertEquals(1, plan.conflictCopies.size)
        assertEquals(
            "edited on B",
            plan.conflictCopies.single()
                .facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
        assertEquals(1, plan.conflicts.size)
        assertEquals(
            "content_conflict",
            plan.conflicts.single().reason,
        )
    }

    @Test
    fun bothInstancesExposeTheSameTwoEditableVersions() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val base = entryRecord(key = key, content = content("base"))
        val phoneA = entryRecord(
            key = key,
            content = content("A"),
            updatedAt = "2026-12-05T10:00:00Z",
        )
        val phoneB = entryRecord(
            key = key,
            content = content("B"),
            updatedAt = "2026-12-05T10:01:00Z",
        )

        fun bodies(plan: JournalPeerSyncPlan): Set<String> =
            (plan.mergedRecords + plan.conflictCopies)
                .map {
                    it.facet(JournalPeerFacets.CONTENT).data
                        .getString("body")
                }
                .toSet()

        val onA = JournalPeerSyncPlanner.plan(
            listOf(phoneA),
            listOf(phoneB),
            listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )
        val onB = JournalPeerSyncPlanner.plan(
            listOf(phoneB),
            listOf(phoneA),
            listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertEquals(setOf("A", "B"), bodies(onA))
        assertEquals(setOf("A", "B"), bodies(onB))
    }

    @Test
    fun olderRemoteTombstoneDoesNotDeleteNewerLocalEdit() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val local = entryRecord(
            key = key,
            content = content("newer local"),
            updatedAt = "2026-12-05T10:05:00Z",
        )
        val remote = entryRecord(
            key = key,
            content = content("old"),
            updatedAt = "2026-12-05T10:00:00Z",
            deletedAt = "2026-12-05T10:01:00Z",
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            nowUtc = "2026-12-05T10:06:00Z",
        )

        assertFalse(plan.mergedRecords.single().isDeleted)
        assertEquals(
            "newer local",
            plan.mergedRecords.single()
                .facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
        assertEquals(listOf(key), plan.tombstonesIgnored)
    }

    @Test
    fun remoteTombstoneDeletesOlderLocalContent() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val local = entryRecord(
            key = key,
            content = content("old local"),
            updatedAt = "2026-12-05T09:55:00Z",
        )
        val remote = entryRecord(
            key = key,
            content = content("deleted elsewhere"),
            updatedAt = "2026-12-05T10:00:00Z",
            deletedAt = "2026-12-05T10:01:00Z",
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertTrue(plan.mergedRecords.single().isDeleted)
        assertEquals(
            "2026-12-05T10:01:00Z",
            plan.mergedRecords.single().deletedAtUtc,
        )
        assertEquals(listOf(key), plan.tombstonesApplied)
    }

    @Test
    fun nonUtcTimestampsAreNormalized() {
        val key = JournalPeerSyncKeys.calendarEvent("event-1")
        val local = record(
            key = key,
            entityType = JournalPeerSyncKeys.CALENDAR,
            updatedAt = "2026-12-05T18:00:00+08:00",
            content = JSONObject().put("note", "local"),
        )
        val remote = record(
            key = key,
            entityType = JournalPeerSyncKeys.CALENDAR,
            updatedAt = "2026-12-05T10:01:00Z",
            content = JSONObject().put("note", "remote"),
        )

        val merged = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            nowUtc = "2026-12-05T10:02:00Z",
        ).mergedRecords.single()

        assertEquals("2026-12-05T10:01:00Z", merged.updatedAtUtc)
        assertEquals(
            "2026-12-05T10:00:00Z",
            merged.facet(JournalPeerFacets.CONTENT).updatedAtUtc,
        )
    }

    @Test
    fun unknownRecordAndFacetFieldsSurviveMerge() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val localPayload = JSONObject()
            .put("server_id", "server-local")
            .put("future_envelope", JSONObject().put("keep", true))
        val localContent = content("base").put(
            "future_content",
            JSONArray().put("keep-me"),
        )
        val remoteContent = content("remote edit").put(
            "future_content",
            JSONArray().put("remote-value"),
        )
        val local = entryRecord(
            key = key,
            content = localContent,
            updatedAt = "2026-12-05T10:00:00Z",
            payload = localPayload,
        )
        val remote = entryRecord(
            key = key,
            content = remoteContent,
            updatedAt = "2026-12-05T10:01:00Z",
            payload = JSONObject().put("remote_future", 7),
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = listOf(remote),
            nowUtc = "2026-12-05T10:02:00Z",
        )
        val mergedJson = plan.mergedRecords.single().toJson()
        val conflictJson = plan.conflictCopies.single().toJson()

        assertEquals("server-local", mergedJson.getString("server_id"))
        assertTrue(
            mergedJson.getJSONObject("future_envelope")
                .getBoolean("keep"),
        )
        assertEquals(
            "remote-value",
            conflictJson.getJSONObject("facets")
                .getJSONObject(JournalPeerFacets.CONTENT)
                .getJSONObject("data")
                .getJSONArray("future_content")
                .getString(0),
        )
        assertEquals(7, conflictJson.getInt("remote_future"))
    }

    @Test
    fun timelineAdapterUsesClientEntryAndAttachmentKeys() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "server-id")
                    .put("client_entry_id", "stable-client")
                    .put("created_at_utc", "2026-12-05T09:00:00Z")
                    .put("body", "morning")
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "attachment-1")
                                .put("file_name", "river.jpg")
                                .put("mime_type", "image/jpeg")
                                .put("content_sha256", "abc"),
                        ),
                    )
                    .put("future_entry_field", 9),
            ),
        )

        val records = JournalPeerRecordBuilder.fromTimeline(payload)

        assertEquals(2, records.size)
        assertTrue(
            records.any {
                it.businessKey == JournalPeerSyncKeys.entry("stable-client")
            },
        )
        assertTrue(
            records.any {
                it.businessKey == JournalPeerSyncKeys.attachment(
                    "stable-client",
                    "attachment-1",
                )
            },
        )
        assertEquals(
            9,
            records.first {
                it.entityType == JournalPeerSyncKeys.ENTRY
            }.toJson().getInt("future_entry_field"),
        )
    }

    @Test
    fun planningIsDeterministicForTheSameInputs() {
        val key = JournalPeerSyncKeys.entry("client-a")
        val local = entryRecord(
            key = key,
            content = content("A"),
            updatedAt = "2026-12-05T10:00:00Z",
        )
        val remote = entryRecord(
            key = key,
            content = content("B"),
            updatedAt = "2026-12-05T10:01:00Z",
        )
        val base = entryRecord(key = key, content = content("base"))

        val first = JournalPeerSyncPlanner.plan(
            listOf(local),
            listOf(remote),
            listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )
        val second = JournalPeerSyncPlanner.plan(
            listOf(local),
            listOf(remote),
            listOf(base),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertEquals(
            first.conflictCopies.single().toJson().toString(),
            second.conflictCopies.single().toJson().toString(),
        )
    }

    @Test
    fun emptyRemoteSnapshotNeverErasesLocalRecords() {
        val local = entryRecord(
            content = content("phone-owned"),
        )

        val plan = JournalPeerSyncPlanner.plan(
            local = listOf(local),
            remote = emptyList(),
            nowUtc = "2026-12-05T10:02:00Z",
        )

        assertEquals(1, plan.mergedRecords.size)
        assertTrue(
            plan.localOnlyKeys.contains(
                JournalPeerSyncKeys.entry("client-a"),
            ),
        )
        assertEquals(
            "phone-owned",
            plan.mergedRecords.single()
                .facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
    }

    @Test
    fun recordJsonRoundTripPreservesUnknownFieldsAndFacets() {
        val record = entryRecord(
            content = content("round trip"),
            payload = JSONObject().put("future_envelope", "keep"),
        )

        val restored = JournalPeerRecord.fromJson(record.toJson())

        assertEquals(record.businessKey, restored.businessKey)
        assertEquals(
            "keep",
            restored.payload.getString("future_envelope"),
        )
        assertEquals(
            record.facet(JournalPeerFacets.CONTENT).hash,
            restored.facet(JournalPeerFacets.CONTENT).hash,
        )
        assertEquals(
            "round trip",
            restored.facet(JournalPeerFacets.CONTENT).data
                .getString("body"),
        )
    }

    private fun entryRecord(
        key: String = JournalPeerSyncKeys.entry("client-a"),
        content: JSONObject = content("body"),
        flags: JSONObject = flags(),
        favorite: Boolean = false,
        updatedAt: String = "2026-12-05T09:00:00Z",
        deletedAt: String? = null,
        payload: JSONObject = JSONObject(),
    ): JournalPeerRecord = record(
        key = key,
        entityType = JournalPeerSyncKeys.ENTRY,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        content = content,
        flags = if (favorite) flags(favorite = true) else flags,
        payload = payload,
    )

    private fun record(
        key: String,
        entityType: String,
        updatedAt: String,
        deletedAt: String? = null,
        content: JSONObject,
        flags: JSONObject = JSONObject(),
        payload: JSONObject = JSONObject(),
    ): JournalPeerRecord = JournalPeerRecord(
        entityType = entityType,
        businessKey = key,
        updatedAtUtc = updatedAt,
        deletedAtUtc = deletedAt,
        facets = buildMap {
            put(
                JournalPeerFacets.CONTENT,
                JournalPeerFacets.of(content, updatedAt),
            )
            if (flags.length() > 0) {
                put(
                    JournalPeerFacets.FLAGS,
                    JournalPeerFacets.of(flags, updatedAt),
                )
            }
        },
        payload = payload,
    )

    private fun content(body: String): JSONObject =
        JSONObject().put("body", body)

    private fun flags(favorite: Boolean = false): JSONObject =
        JSONObject().put("is_favorite", favorite)
}
