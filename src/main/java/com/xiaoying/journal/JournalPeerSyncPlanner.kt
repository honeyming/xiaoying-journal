package com.xiaoying.journal

import java.time.Instant
import org.json.JSONObject

data class JournalPeerConflict(
    val businessKey: String,
    val entityType: String,
    val reason: String,
    val localContentHash: String,
    val remoteContentHash: String,
    val localUpdatedAtUtc: String,
    val remoteUpdatedAtUtc: String,
)

data class JournalPeerSyncPlan(
    val mergedRecords: List<JournalPeerRecord>,
    val conflictCopies: List<JournalPeerRecord>,
    val conflicts: List<JournalPeerConflict>,
    val tombstonesApplied: List<String>,
    val tombstonesIgnored: List<String>,
    val localOnlyKeys: List<String>,
    val remoteOnlyKeys: List<String>,
)

object JournalPeerSyncPlanner {
    fun plan(
        local: List<JournalPeerRecord>,
        remote: List<JournalPeerRecord>,
        base: List<JournalPeerRecord> = emptyList(),
        nowUtc: String = Instant.now().toString(),
    ): JournalPeerSyncPlan {
        val localByKey = index(local)
        val remoteByKey = index(remote)
        val baseByKey = index(base)
        val merged = mutableListOf<JournalPeerRecord>()
        val conflictCopies = mutableListOf<JournalPeerRecord>()
        val conflicts = mutableListOf<JournalPeerConflict>()
        val tombstonesApplied = mutableListOf<String>()
        val tombstonesIgnored = mutableListOf<String>()
        val localOnly = mutableListOf<String>()
        val remoteOnly = mutableListOf<String>()
        val allKeys = (localByKey.keys + remoteByKey.keys).sorted()
        val normalizedNow = JournalPeerSyncTime.normalizeUtc(nowUtc)

        allKeys.forEach { key ->
            val localRecord = localByKey[key]
            val remoteRecord = remoteByKey[key]
            when {
                localRecord == null && remoteRecord != null -> {
                    merged += normalize(remoteRecord)
                    remoteOnly += key
                    if (normalize(remoteRecord).isDeleted) {
                        tombstonesApplied += key
                    }
                }
                localRecord != null && remoteRecord == null -> {
                    merged += normalize(localRecord)
                    localOnly += key
                }
                localRecord != null && remoteRecord != null -> {
                    val result = mergePair(
                        key = key,
                        local = normalize(localRecord),
                        remote = normalize(remoteRecord),
                        base = baseByKey[key]?.let(::normalize),
                        nowUtc = normalizedNow,
                    )
                    merged += result.merged
                    result.conflictCopy?.let(conflictCopies::add)
                    result.conflict?.let(conflicts::add)
                    if (result.tombstoneApplied) tombstonesApplied += key
                    if (result.tombstoneIgnored) tombstonesIgnored += key
                }
            }
        }

        return JournalPeerSyncPlan(
            mergedRecords = merged,
            conflictCopies = conflictCopies,
            conflicts = conflicts,
            tombstonesApplied = tombstonesApplied,
            tombstonesIgnored = tombstonesIgnored,
            localOnlyKeys = localOnly,
            remoteOnlyKeys = remoteOnly,
        )
    }

    private fun mergePair(
        key: String,
        local: JournalPeerRecord,
        remote: JournalPeerRecord,
        base: JournalPeerRecord?,
        nowUtc: String,
    ): PairResult {
        if (local.isDeleted || remote.isDeleted) {
            return mergeTombstones(local, remote, nowUtc)
        }

        val selectedFacets = linkedMapOf<String, JournalPeerFacetValue>()
        val facetNames = (local.facets.keys + remote.facets.keys).sorted()
        var contentConflict = false
        facetNames.forEach { name ->
            val localFacet = local.facets[name]
            val remoteFacet = remote.facets[name]
            val baseFacet = base?.facets?.get(name)
            val selected = when {
                localFacet == null -> remoteFacet
                remoteFacet == null -> localFacet
                localFacet.hash == remoteFacet.hash -> localFacet
                else -> {
                    val localChanged = baseFacet == null ||
                        baseFacet.hash != localFacet.hash
                    val remoteChanged = baseFacet == null ||
                        baseFacet.hash != remoteFacet.hash
                    when {
                        localChanged && !remoteChanged -> localFacet
                        !localChanged && remoteChanged -> remoteFacet
                        localChanged && remoteChanged -> {
                            if (name == JournalPeerFacets.CONTENT) {
                                contentConflict = true
                                localFacet
                            } else {
                                latest(localFacet, remoteFacet)
                            }
                        }
                        else -> localFacet
                    }
                }
            }
            if (selected != null) selectedFacets[name] = selected
        }

        val merged = JournalPeerRecord(
            entityType = local.entityType,
            businessKey = key,
            updatedAtUtc = JournalPeerSyncTime.maxUtc(
                local.updatedAtUtc,
                remote.updatedAtUtc,
            ),
            facets = selectedFacets,
            payload = JSONObject(local.payload.toString()),
        )
        if (!contentConflict) return PairResult(merged)

        val localContent = local.facets[JournalPeerFacets.CONTENT]
        val remoteContent = remote.facets[JournalPeerFacets.CONTENT]
        if (localContent == null || remoteContent == null) {
            return PairResult(merged)
        }
        return PairResult(
            merged = merged,
            conflictCopy = conflictCopy(
                local = local,
                remote = remote,
                remoteContent = remoteContent,
                reason = REASON_CONTENT_CONFLICT,
                nowUtc = nowUtc,
            ),
            conflict = JournalPeerConflict(
                businessKey = key,
                entityType = local.entityType,
                reason = REASON_CONTENT_CONFLICT,
                localContentHash = localContent.hash,
                remoteContentHash = remoteContent.hash,
                localUpdatedAtUtc = local.updatedAtUtc,
                remoteUpdatedAtUtc = remote.updatedAtUtc,
            ),
        )
    }

    private fun mergeTombstones(
        local: JournalPeerRecord,
        remote: JournalPeerRecord,
        nowUtc: String,
    ): PairResult {
        if (local.isDeleted && remote.isDeleted) {
            val selected = if (
                Instant.parse(remote.deletedAtUtc) >=
                Instant.parse(local.deletedAtUtc)
            ) {
                remote
            } else {
                local
            }
            return PairResult(
                merged = selected.copy(
                    businessKey = local.businessKey,
                    payload = JSONObject(local.payload.toString()),
                ),
                tombstoneApplied = false,
            )
        }
        if (remote.isDeleted) {
            if (
                Instant.parse(remote.deletedAtUtc) >=
                Instant.parse(local.updatedAtUtc)
            ) {
                return PairResult(
                    merged = local.copy(
                        updatedAtUtc = JournalPeerSyncTime.maxUtc(
                            local.updatedAtUtc,
                            remote.updatedAtUtc,
                        ),
                        deletedAtUtc = remote.deletedAtUtc,
                    ),
                    tombstoneApplied = true,
                )
            }
            return PairResult(
                merged = local,
                tombstoneIgnored = true,
            )
        }

        requireNotNull(local.deletedAtUtc)
        if (
            Instant.parse(local.deletedAtUtc) >=
            Instant.parse(remote.updatedAtUtc)
        ) {
            return PairResult(merged = local)
        }
        val remoteContent = remote.facets[JournalPeerFacets.CONTENT]
        return PairResult(
            merged = local,
            conflictCopy = remoteContent?.let {
                conflictCopy(
                    local = local,
                    remote = remote,
                    remoteContent = it,
                    reason = REASON_DELETE_EDIT_CONFLICT,
                    nowUtc = nowUtc,
                )
            },
            conflict = remoteContent?.let {
                JournalPeerConflict(
                    businessKey = local.businessKey,
                    entityType = local.entityType,
                    reason = REASON_DELETE_EDIT_CONFLICT,
                    localContentHash = local
                        .facets[JournalPeerFacets.CONTENT]
                        ?.hash
                        .orEmpty(),
                    remoteContentHash = it.hash,
                    localUpdatedAtUtc = local.updatedAtUtc,
                    remoteUpdatedAtUtc = remote.updatedAtUtc,
                )
            },
            tombstoneIgnored = true,
        )
    }

    private fun conflictCopy(
        local: JournalPeerRecord,
        remote: JournalPeerRecord,
        remoteContent: JournalPeerFacetValue,
        reason: String,
        nowUtc: String,
    ): JournalPeerRecord {
        val payload = JSONObject(remote.payload.toString())
            .put("conflict_of_key", local.businessKey)
            .put("conflict_reason", reason)
            .put("preserved_at_utc", nowUtc)
        return JournalPeerRecord(
            entityType = remote.entityType,
            businessKey = JournalPeerSyncKeys.conflict(
                local.businessKey,
                remoteContent.hash,
            ),
            updatedAtUtc = JournalPeerSyncTime.maxUtc(
                remote.updatedAtUtc,
                nowUtc,
            ),
            facets = remote.facets.mapValues { (_, value) ->
                JournalPeerFacetValue(
                    hash = value.hash,
                    updatedAtUtc = value.updatedAtUtc,
                    data = JSONObject(value.data.toString()),
                )
            },
            payload = payload,
        )
    }

    private fun latest(
        local: JournalPeerFacetValue,
        remote: JournalPeerFacetValue,
    ): JournalPeerFacetValue =
        if (
            Instant.parse(remote.updatedAtUtc) >
            Instant.parse(local.updatedAtUtc)
        ) {
            remote
        } else {
            local
        }

    private fun index(
        records: List<JournalPeerRecord>,
    ): Map<String, JournalPeerRecord> {
        val result = linkedMapOf<String, JournalPeerRecord>()
        records.forEach { record ->
            require(record.businessKey.isNotBlank()) {
                "Peer sync records require a business key."
            }
            require(result.put(record.businessKey, record) == null) {
                "Duplicate peer sync key: ${record.businessKey}"
            }
        }
        return result
    }

    private fun normalize(record: JournalPeerRecord): JournalPeerRecord =
        JournalPeerRecord(
            entityType = record.entityType.trim(),
            businessKey = record.businessKey.trim(),
            updatedAtUtc = JournalPeerSyncTime.normalizeUtc(
                record.updatedAtUtc,
            ),
            facets = record.facets.mapValues { (_, value) ->
                value.copy(
                    updatedAtUtc = JournalPeerSyncTime.normalizeUtc(
                        value.updatedAtUtc,
                    ),
                    data = JSONObject(value.data.toString()),
                )
            },
            deletedAtUtc = record.deletedAtUtc
                ?.let(JournalPeerSyncTime::normalizeUtc),
            payload = JSONObject(record.payload.toString()),
        )

    private data class PairResult(
        val merged: JournalPeerRecord,
        val conflictCopy: JournalPeerRecord? = null,
        val conflict: JournalPeerConflict? = null,
        val tombstoneApplied: Boolean = false,
        val tombstoneIgnored: Boolean = false,
    )

    private const val REASON_CONTENT_CONFLICT = "content_conflict"
    private const val REASON_DELETE_EDIT_CONFLICT = "delete_edit_conflict"
}
