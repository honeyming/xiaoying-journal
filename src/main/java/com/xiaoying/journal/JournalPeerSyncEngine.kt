package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class JournalPeerSyncBundle(
    val deviceId: String,
    val records: List<JournalPeerRecord>,
    val baseRecords: List<JournalPeerRecord>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("device_id", deviceId)
        .put("records", recordsJson(records))
        .put("base_records", recordsJson(baseRecords))

    companion object {
        fun fromJson(value: JSONObject): JournalPeerSyncBundle =
            JournalPeerSyncBundle(
                deviceId = value.optString("device_id"),
                records = parseRecords(value.optJSONArray("records")),
                baseRecords = parseRecords(
                    value.optJSONArray("base_records"),
                ),
            )

        private fun parseRecords(source: JSONArray?): List<JournalPeerRecord> =
            buildList {
                if (source == null) return@buildList
                for (index in 0 until source.length()) {
                    source.optJSONObject(index)?.let {
                        add(JournalPeerRecord.fromJson(it))
                    }
                }
            }

        private fun recordsJson(
            records: List<JournalPeerRecord>,
        ): JSONArray = JSONArray().apply {
            records.forEach {
                put(transportJson(it.toJson()))
            }
        }

        private fun transportJson(value: JSONObject): JSONObject {
            val output = JSONObject(value.toString())
            stripLocalPaths(output)
            return output
        }

        private fun stripLocalPaths(value: Any?) {
            when (value) {
                is JSONObject -> {
                    LOCAL_PATH_FIELDS.forEach(value::remove)
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        stripLocalPaths(value.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (index in 0 until value.length()) {
                        stripLocalPaths(value.opt(index))
                    }
                }
            }
        }

        private val LOCAL_PATH_FIELDS = setOf(
            "cached_path",
            "local_path",
            "display_path",
            "thumbnail_path",
            "original_path",
        )
    }
}

data class JournalPeerSyncConflictVersion(
    val businessKey: String,
    val title: String,
    val body: String,
    val source: String,
    val updatedAtUtc: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("businessKey", businessKey)
        .put("title", title)
        .put("body", body)
        .put("source", source)
        .put("updatedAtUtc", updatedAtUtc)
}

data class JournalPeerSyncResult(
    val mergedRecords: List<JournalPeerRecord>,
    val conflictCopies: List<JournalPeerRecord>,
    val conflicts: List<JournalPeerConflict>,
    val conflictVersions: List<JournalPeerSyncConflictVersion>,
    val receivedCount: Int,
    val sentCount: Int,
    val requiresConfirmation: Boolean,
    val confirmationReason: String,
    val peerDeviceId: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("receivedCount", receivedCount)
        .put("sentCount", sentCount)
        .put("conflictCount", conflicts.size)
        .put("requiresConfirmation", requiresConfirmation)
        .put("confirmationReason", confirmationReason)
        .put("peerDeviceId", peerDeviceId)
        .put(
            "conflictVersions",
            JSONArray().apply {
                conflictVersions.forEach { put(it.toJson()) }
            },
        )
        .put(
            "conflicts",
            JSONArray().apply {
                conflicts.forEach { conflict ->
                    put(
                        JSONObject()
                            .put("businessKey", conflict.businessKey)
                            .put("entityType", conflict.entityType)
                            .put("reason", conflict.reason)
                            .put(
                                "localUpdatedAtUtc",
                                conflict.localUpdatedAtUtc,
                            )
                            .put(
                                "remoteUpdatedAtUtc",
                                conflict.remoteUpdatedAtUtc,
                            ),
                    )
                }
            },
        )
}

object JournalPeerSyncEngine {
    fun bundle(
        deviceId: String,
        records: List<JournalPeerRecord>,
        baseRecords: List<JournalPeerRecord>,
    ): JSONObject = JournalPeerSyncBundle(
        deviceId = deviceId,
        records = records,
        baseRecords = baseRecords,
    ).toJson()

    fun parseBundle(value: String): JournalPeerSyncBundle =
        runCatching {
            JournalPeerSyncBundle.fromJson(JSONObject(value))
        }.getOrElse {
            throw JournalPeerPairingException(
                "Peer sync bundle is invalid.",
            )
        }

    fun merge(
        localRecords: List<JournalPeerRecord>,
        remoteBundle: JSONObject,
        baseRecords: List<JournalPeerRecord>,
        nowUtc: String,
    ): JournalPeerSyncResult {
        val remote = JournalPeerSyncBundle.fromJson(remoteBundle)
        val remoteDeletes = remote.records.count {
            it.entityType == JournalPeerSyncKeys.ENTRY && it.isDeleted
        }
        val localEntries = localRecords.count {
            it.entityType == JournalPeerSyncKeys.ENTRY
        }
        var confirmationReason = ""
        if (remote.records.isEmpty() && localRecords.isNotEmpty()) {
            confirmationReason = "empty_remote_snapshot"
        } else if (
            remoteDeletes >= 3 &&
            remoteDeletes * 2 >= localEntries.coerceAtLeast(1)
        ) {
            confirmationReason = "mass_deletion"
        }

        val plan = JournalPeerSyncPlanner.plan(
            local = localRecords,
            remote = remote.records,
            base = baseRecords.ifEmpty { remote.baseRecords },
            nowUtc = nowUtc,
        )
        val localByKey = localRecords.associateBy { it.businessKey }
        val remoteByKey = remote.records.associateBy { it.businessKey }
        val receivedCount = remote.records.count { record ->
            localByKey[record.businessKey]
                ?.toJson()
                ?.toString() != record.toJson().toString()
        }
        val sentCount = localRecords.count { record ->
            remoteByKey[record.businessKey]
                ?.toJson()
                ?.toString() != record.toJson().toString()
        }
        val conflictVersions = plan.conflicts.mapNotNull { conflict ->
            val local = localByKey[conflict.businessKey] ?: return@mapNotNull null
            val remoteRecord =
                remoteByKey[conflict.businessKey] ?: return@mapNotNull null
            listOf(
                conflictVersion(local, "local"),
                conflictVersion(remoteRecord, "remote"),
            )
        }.flatten()
        return JournalPeerSyncResult(
            mergedRecords = plan.mergedRecords,
            conflictCopies = plan.conflictCopies,
            conflicts = plan.conflicts,
            conflictVersions = conflictVersions,
            receivedCount = receivedCount,
            sentCount = sentCount,
            requiresConfirmation =
                confirmationReason.isNotBlank() ||
                    plan.conflicts.isNotEmpty(),
            confirmationReason = confirmationReason,
            peerDeviceId = remote.deviceId,
        )
    }

    private fun conflictVersion(
        record: JournalPeerRecord,
        source: String,
    ): JournalPeerSyncConflictVersion {
        val content = record.facets[JournalPeerFacets.CONTENT]?.data
            ?: JSONObject()
        val body = content.optString("body")
        val title = content.optString("title")
            .trim()
            .ifBlank {
                body.replace(Regex("\\s+"), " ")
                    .trim()
                    .take(60)
                    .ifBlank { "Untitled note" }
            }
        return JournalPeerSyncConflictVersion(
            businessKey = record.businessKey,
            title = title,
            body = body,
            source = source,
            updatedAtUtc = record.updatedAtUtc,
        )
    }
}

data class JournalPeerLocalMedia(
    val attachmentId: String,
    val cachedPath: String,
    val displayPath: String,
    val thumbnailPath: String,
    val sha256: String,
    val byteSize: Long,
)

object JournalPeerSyncProjection {
    fun timelinePayload(
        records: List<JournalPeerRecord>,
        mediaById: Map<String, JournalPeerLocalMedia> = emptyMap(),
    ): JSONObject {
        val entries = records.filter {
            it.entityType == JournalPeerSyncKeys.ENTRY && !it.isDeleted
        }
        return JSONObject().put(
            "items",
            JSONArray().apply {
                entries.forEach {
                    put(materialize(it, mediaById))
                }
            },
        )
    }

    private fun materialize(
        record: JournalPeerRecord,
        mediaById: Map<String, JournalPeerLocalMedia>,
    ): JSONObject {
        val output = JSONObject(record.payload.toString())
        record.facets[JournalPeerFacets.CONTENT]?.data?.let { content ->
            copyFields(
                content,
                output,
                listOf(
                    "title",
                    "body",
                    "body_html",
                    "body_document",
                    "transcript",
                    "tags",
                ),
            )
        }
        record.facets[JournalPeerFacets.FLAGS]?.data?.let { flags ->
            copyFields(
                flags,
                output,
                listOf(
                    "is_private",
                    "ai_excluded",
                    "is_favorite",
                    "is_pinned",
                    "is_archived",
                    "is_task",
                    "task_done",
                ),
            )
        }
        record.facets[JournalPeerFacets.METADATA]?.data?.let { metadata ->
            copyFields(
                metadata,
                output,
                listOf(
                    "local_date",
                    "journal_mood",
                    "journal_weather",
                    "place_name",
                    "place_city",
                    "place_latitude",
                    "place_longitude",
                ),
            )
        }
        record.facets[JournalPeerFacets.ROUTE]?.data?.let { route ->
            output.put("route", JSONObject(route.toString()))
        }
        val mediaAttachments = record.facets[JournalPeerFacets.MEDIA]
            ?.data
            ?.optJSONArray("attachments")
        if (mediaAttachments != null || mediaById.isNotEmpty()) {
            output.put(
                "attachments",
                mergeAttachments(
                    existing = output.optJSONArray("attachments"),
                    mediaAttachments = mediaAttachments,
                    mediaById = mediaById,
                ),
            )
        }
        output.put("updated_at_utc", record.updatedAtUtc)
        return output
    }

    private fun mergeAttachments(
        existing: JSONArray?,
        mediaAttachments: JSONArray?,
        mediaById: Map<String, JournalPeerLocalMedia>,
    ): JSONArray {
        val byId = linkedMapOf<String, JSONObject>()
        existing?.let { values ->
            for (index in 0 until values.length()) {
                val attachment = values.optJSONObject(index) ?: continue
                val id = attachment.optString("id")
                if (id.isNotBlank()) {
                    byId[id] = JSONObject(attachment.toString())
                }
            }
        }
        mediaAttachments?.let { values ->
            for (index in 0 until values.length()) {
                val attachment = values.optJSONObject(index) ?: continue
                val id = attachment.optString("id")
                if (id.isBlank()) continue
                val output = byId[id] ?: JSONObject()
                val keys = attachment.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (!output.has(key)) output.put(key, attachment.opt(key))
                }
                byId[id] = output
            }
        }
        mediaById.forEach { (id, media) ->
            val output = byId[id] ?: JSONObject().put("id", id)
            output
                .put("cached_path", media.cachedPath)
                .put("local_path", media.cachedPath)
                .put("display_path", media.displayPath)
                .put("thumbnail_path", media.thumbnailPath)
                .put("content_sha256", media.sha256)
                .put("byte_size", media.byteSize)
                .put("pending", false)
            byId[id] = output
        }
        return JSONArray().apply {
            byId.values.forEach(::put)
        }
    }

    private fun copyFields(
        source: JSONObject,
        target: JSONObject,
        names: List<String>,
    ) {
        names.forEach { name ->
            if (source.has(name)) target.put(name, source.opt(name))
        }
    }
}

class JournalPeerSyncStateStore(
    private val root: File,
) {
    private val lock = Any()

    fun loadBase(peerFingerprint: String): List<JournalPeerRecord> =
        synchronized(lock) {
            val file = stateFile(peerFingerprint)
            if (!file.isFile) return@synchronized emptyList()
            runCatching {
                val rootJson = JSONObject(file.readText(Charsets.UTF_8))
                JournalPeerSyncBundle.fromJson(rootJson).baseRecords
            }.getOrDefault(emptyList())
        }

    fun saveBase(
        peerFingerprint: String,
        records: List<JournalPeerRecord>,
        nowUtc: String,
    ) = synchronized(lock) {
        val value = JSONObject()
            .put("version", 1)
            .put("peer_fingerprint", peerFingerprint)
            .put("device_id", "")
            .put(
                "base_records",
                JSONArray().apply {
                    records.forEach { put(it.toJson()) }
                },
            )
            .put("synced_at_utc", JournalPeerSyncTime.normalizeUtc(nowUtc))
        val file = stateFile(peerFingerprint)
        file.parentFile?.mkdirs()
        val temporary = File(
            file.parentFile,
            file.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(value.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
        temporary.delete()
    }

    private fun stateFile(peerFingerprint: String): File {
        require(peerFingerprint.matches(Regex("[0-9a-f]{64}"))) {
            "Invalid peer fingerprint."
        }
        return File(root, "sync-$peerFingerprint.json")
    }
}
