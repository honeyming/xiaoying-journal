package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class JournalMediaContent(
    val hash: String,
    val byteSize: Long,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val originalPath: String,
    val displayPath: String,
    val thumbnailPath: String,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val durationMillis: Long = 0L,
)

data class JournalMediaReference(
    val sourceType: String,
    val sourceId: String,
    val attachmentId: String,
    val location: String,
    val updatedAt: Long,
)

class JournalMediaRegistry(
    private val file: File,
    private val holds: JournalMediaHolds = JournalMediaHolds(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private var root = readRoot()

    val path: String
        get() = file.absolutePath

    val contentCount: Int
        get() = synchronized(lock) {
            contents().length()
        }

    fun allContents(): List<JournalMediaContent> = synchronized(lock) {
        val values = contents()
        buildList {
            val keys = values.keys()
            while (keys.hasNext()) {
                values.optJSONObject(keys.next())
                    ?.let(::toContent)
                    ?.let(::add)
            }
        }
    }

    fun content(hash: String): JournalMediaContent? =
        synchronized(lock) {
            contents().optJSONObject(cleanHash(hash))?.let(::toContent)
        }

    fun findByAttachmentId(attachmentId: String): JournalMediaContent? =
        synchronized(lock) {
            if (attachmentId.isBlank()) return@synchronized null
            val referenceRoot = references()
            val hashes = referenceRoot.keys()
            val allHashes = buildList {
                while (hashes.hasNext()) add(hashes.next())
            }
            for (requireAttachmentSource in listOf(true, false)) {
                for (hash in allHashes) {
                    val refs = referenceRoot.optJSONArray(hash)
                        ?: continue
                    for (index in 0 until refs.length()) {
                        val ref = refs.optJSONObject(index) ?: continue
                        if (
                            ref.optString("attachmentId") == attachmentId &&
                            (
                                !requireAttachmentSource ||
                                    ref.optString("sourceType") ==
                                    "attachment"
                                )
                        ) {
                            return@synchronized contents()
                                .optJSONObject(hash)
                                ?.let(::toContent)
                        }
                    }
                }
            }
            null
        }

    fun references(hash: String): List<JournalMediaReference> =
        synchronized(lock) {
            val values = references().optJSONArray(cleanHash(hash))
                ?: return@synchronized emptyList()
            buildList {
                for (index in 0 until values.length()) {
                    values.optJSONObject(index)?.let { add(toReference(it)) }
                }
            }
        }

    fun hold(
        hash: String,
        owner: String,
        ttlMillis: Long = JournalMediaHolds.DEFAULT_TTL_MILLIS,
    ): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        if (!contents().has(clean)) return@synchronized false
        holds.hold(clean, owner, ttlMillis)
    }

    fun releaseHold(hash: String, owner: String): Boolean =
        holds.release(hash, owner)

    fun releaseHolds(owner: String): Int =
        holds.releaseOwner(owner)

    fun isHeld(
        hash: String,
        now: Long = clock(),
    ): Boolean = holds.isHeld(hash, now)

    fun recordContent(value: JournalMediaContent): Boolean =
        synchronized(lock) {
            val hash = cleanHash(value.hash)
            if (hash.length != 64 || value.originalPath.isBlank()) return false
            val contents = contents()
            val existing = contents.optJSONObject(hash)
            val merged = if (existing == null) {
                value.copy(
                    hash = hash,
                    byteSize = value.byteSize.coerceAtLeast(0L),
                    updatedAt = value.updatedAt.coerceAtLeast(value.createdAt),
                )
            } else {
                val previous = toContent(existing)
                val newer = if (value.updatedAt >= previous.updatedAt) {
                    value
                } else {
                    previous
                }
                newer.copy(
                    hash = hash,
                    byteSize = newer.byteSize.takeIf { it > 0L }
                        ?: previous.byteSize,
                    mimeType = newer.mimeType.ifBlank {
                        previous.mimeType
                    },
                    width = newer.width.takeIf { it > 0 }
                        ?: previous.width,
                    height = newer.height.takeIf { it > 0 }
                        ?: previous.height,
                    orientation = newer.orientation.takeIf { it != 0 }
                        ?: previous.orientation,
                    originalPath = previous.originalPath.ifBlank {
                        newer.originalPath
                    },
                    displayPath = if (
                        newer.displayPath.isNotBlank() &&
                        newer.displayPath != newer.originalPath
                    ) {
                        newer.displayPath
                    } else {
                        previous.displayPath.ifBlank {
                            newer.displayPath
                        }
                    },
                    thumbnailPath = newer.thumbnailPath.ifBlank {
                        previous.thumbnailPath
                    },
                    createdAt = minOf(
                        previous.createdAt,
                        value.createdAt,
                    ),
                    updatedAt = maxOf(
                        previous.updatedAt,
                        value.updatedAt,
                    ),
                    durationMillis = newer.durationMillis.takeIf { it > 0L }
                        ?: previous.durationMillis,
                )
            }
            contents.put(hash, toJson(merged))
            tombstones().remove(hash)
            persist()
            true
        }

    fun addReference(
        hash: String,
        value: JournalMediaReference,
    ): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        val content = contents().optJSONObject(clean) ?: return false
        val sourceType = value.sourceType.trim().take(80)
        val sourceId = value.sourceId.trim().take(240)
        if (sourceType.isBlank() || sourceId.isBlank()) return false
        val normalized = value.copy(
            sourceType = sourceType,
            sourceId = sourceId,
            attachmentId = value.attachmentId.trim().take(240),
            location = value.location.trim().take(240),
            updatedAt = value.updatedAt.coerceAtLeast(0L),
        )
        val referenceRoot = references()
        val values = referenceRoot.optJSONArray(clean) ?: JSONArray()
        val next = JSONArray()
        var replaced = false
        var changed = false
        for (index in 0 until values.length()) {
            val existing = values.optJSONObject(index) ?: continue
            if (referenceKey(existing) == referenceKey(normalized)) {
                next.put(existing)
                replaced = true
            } else {
                next.put(existing)
            }
        }
        if (!replaced) {
            next.put(toJson(normalized))
            changed = true
        }
        if (!changed) return true
        referenceRoot.put(clean, next)
        content.put(
            "updatedAt",
            maxOf(
                content.optLong("updatedAt", 0L),
                normalized.updatedAt,
            ),
        )
        persist()
        true
    }

    fun removeReference(
        hash: String,
        sourceType: String,
        sourceId: String,
        attachmentId: String = "",
    ): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        val referenceRoot = references()
        val values = referenceRoot.optJSONArray(clean)
            ?: return@synchronized false
        val next = JSONArray()
        var removed = false
        for (index in 0 until values.length()) {
            val value = values.optJSONObject(index) ?: continue
            val matches = value.optString("sourceType") == sourceType &&
                value.optString("sourceId") == sourceId &&
                (
                    attachmentId.isBlank() ||
                        value.optString("attachmentId") == attachmentId
                    )
            if (matches) {
                removed = true
            } else {
                next.put(value)
            }
        }
        if (next.length() == 0) {
            referenceRoot.remove(clean)
        } else {
            referenceRoot.put(clean, next)
        }
        if (removed) persist()
        removed
    }

    fun removeSourceReferences(
        sourceType: String,
        sourceId: String,
    ): List<String> = synchronized(lock) {
        val referenceRoot = references()
        val hashes = referenceRoot.keys().asSequence().toList()
        val changed = mutableListOf<String>()
        hashes.forEach { hash ->
            val values = referenceRoot.optJSONArray(hash) ?: return@forEach
            val next = JSONArray()
            var removed = false
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                if (
                    value.optString("sourceType") == sourceType &&
                    value.optString("sourceId") == sourceId
                ) {
                    removed = true
                } else {
                    next.put(value)
                }
            }
            if (!removed) return@forEach
            changed += hash
            if (next.length() == 0) {
                referenceRoot.remove(hash)
            } else {
                referenceRoot.put(hash, next)
            }
        }
        if (changed.isNotEmpty()) persist()
        changed
    }

    fun pruneSourceReferences(
        sourceType: String,
        activeSourceIds: Set<String>,
    ): List<String> = synchronized(lock) {
        val referenceRoot = references()
        val hashes = referenceRoot.keys().asSequence().toList()
        val changed = mutableListOf<String>()
        hashes.forEach { hash ->
            val values = referenceRoot.optJSONArray(hash) ?: return@forEach
            val next = JSONArray()
            var removed = false
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                val stale = value.optString("sourceType") == sourceType &&
                    value.optString("sourceId") !in activeSourceIds
                if (stale) {
                    removed = true
                } else {
                    next.put(value)
                }
            }
            if (!removed) return@forEach
            changed += hash
            if (next.length() == 0) {
                referenceRoot.remove(hash)
            } else {
                referenceRoot.put(hash, next)
            }
        }
        if (changed.isNotEmpty()) persist()
        changed
    }

    fun pruneSourceAttachmentReferences(
        sourceType: String,
        activeBySource: Map<String, Set<String>>,
    ): List<String> = synchronized(lock) {
        val referenceRoot = references()
        val hashes = referenceRoot.keys().asSequence().toList()
        val changed = mutableListOf<String>()
        hashes.forEach { hash ->
            val values = referenceRoot.optJSONArray(hash) ?: return@forEach
            val next = JSONArray()
            var removed = false
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                val sameType =
                    value.optString("sourceType") == sourceType
                val stale = sameType && (
                    value.optString("sourceId") !in activeBySource ||
                        value.optString("attachmentId") !in
                        activeBySource[
                            value.optString("sourceId")
                        ].orEmpty()
                    )
                if (stale) {
                    removed = true
                } else {
                    next.put(value)
                }
            }
            if (!removed) return@forEach
            changed += hash
            if (next.length() == 0) {
                referenceRoot.remove(hash)
            } else {
                referenceRoot.put(hash, next)
            }
        }
        if (changed.isNotEmpty()) persist()
        changed
    }

    fun requestDelete(
        hash: String,
        now: Long = clock(),
    ): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        if (!contents().has(clean)) return false
        if (references(clean).isNotEmpty()) return false
        if (holds.isHeld(clean, now)) return false
        tombstones().put(
            clean,
            JSONObject().put("deletedAt", now.coerceAtLeast(0L)),
        )
        persist()
        true
    }

    fun cancelDelete(hash: String): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        if (tombstones().remove(clean) == null) return false
        persist()
        true
    }

    fun deletedAt(hash: String): Long? = synchronized(lock) {
        val value = tombstones().optJSONObject(cleanHash(hash))
            ?: return@synchronized null
        value.optLong("deletedAt", 0L)
    }

    fun canReclaim(
        hash: String,
        now: Long = clock(),
        graceMillis: Long = DEFAULT_GRACE_MILLIS,
    ): Boolean = synchronized(lock) {
        val clean = cleanHash(hash)
        if (!contents().has(clean)) return false
        if (references(clean).isNotEmpty()) return false
        if (holds.isHeld(clean, now)) return false
        val deleted = deletedAt(clean) ?: return false
        now.coerceAtLeast(deleted) - deleted >=
            graceMillis.coerceAtLeast(0L)
    }

    fun takeReclaimable(
        now: Long = clock(),
        graceMillis: Long = DEFAULT_GRACE_MILLIS,
    ): List<JournalMediaContent> = synchronized(lock) {
        val hashes = tombstones().keys().asSequence().toList()
        val reclaimable = hashes.mapNotNull { hash ->
            content(hash)?.takeIf {
                canReclaim(hash, now, graceMillis)
            }
        }
        if (reclaimable.isNotEmpty()) {
            reclaimable.forEach {
                contents().remove(it.hash)
                tombstones().remove(it.hash)
                references().remove(it.hash)
            }
            persist()
        }
        reclaimable
    }

    fun contentStatistics(): JSONObject = synchronized(lock) {
        var bytes = 0L
        var referenced = 0
        var unreferenced = 0
        var held = 0
        val contents = contents()
        val hashes = contents.keys()
        while (hashes.hasNext()) {
            val hash = hashes.next()
            val content = contents.optJSONObject(hash) ?: continue
            bytes += content.optLong("byteSize", 0L).coerceAtLeast(0L)
            if (references(hash).isEmpty()) {
                unreferenced += 1
            } else {
                referenced += 1
            }
            if (holds.isHeld(hash, clock())) held += 1
        }
        JSONObject()
            .put("total", contents.length())
            .put("referenced", referenced)
            .put("unreferenced", unreferenced)
            .put("held", held)
            .put("tombstoned", tombstones().length())
            .put("bytes", bytes)
    }

    fun exportJson(): JSONObject = synchronized(lock) {
        JSONObject(root.toString())
    }

    fun mergeFrom(source: JSONObject) {
        synchronized(lock) {
            val incomingContents = source.optJSONObject("contents")
                ?: JSONObject()
            val contents = contents()
            val contentKeys = incomingContents.keys()
            while (contentKeys.hasNext()) {
                val hash = contentKeys.next()
                val incoming = incomingContents.optJSONObject(hash)
                    ?: continue
                val current = contents.optJSONObject(hash)
                if (
                    current == null ||
                    incoming.optLong("updatedAt", 0L) >=
                    current.optLong("updatedAt", 0L)
                ) {
                    contents.put(hash, JSONObject(incoming.toString()))
                }
            }
            val incomingReferences = source.optJSONObject("references")
                ?: JSONObject()
            val referenceRoot = references()
            val refKeys = incomingReferences.keys()
            while (refKeys.hasNext()) {
                val hash = refKeys.next()
                val additions = incomingReferences.optJSONArray(hash)
                    ?: continue
                for (index in 0 until additions.length()) {
                    val value = additions.optJSONObject(index) ?: continue
                    addReference(hash, toReference(value))
                }
            }
            val incomingTombstones = source.optJSONObject("tombstones")
                ?: JSONObject()
            val tombstoneRoot = tombstones()
            val deletedKeys = incomingTombstones.keys()
            while (deletedKeys.hasNext()) {
                val hash = deletedKeys.next()
                val incoming = incomingTombstones.optJSONObject(hash)
                    ?: continue
                val current = tombstoneRoot.optJSONObject(hash)
                if (
                    current == null ||
                    incoming.optLong("deletedAt", 0L) >=
                    current.optLong("deletedAt", 0L)
                ) {
                    tombstoneRoot.put(
                        hash,
                        JSONObject(incoming.toString()),
                    )
                }
            }
            persist()
        }
    }

    private fun readRoot(): JSONObject {
        if (!file.isFile) return emptyRoot()
        return runCatching {
            val parsed = JSONObject(file.readText(Charsets.UTF_8))
            if (parsed.optInt("version", 0) < 1) emptyRoot() else parsed
        }.getOrElse {
            runCatching {
                file.copyTo(
                    File(file.parentFile, file.name + ".corrupt"),
                    overwrite = true,
                )
            }
            emptyRoot()
        }
    }

    private fun emptyRoot(): JSONObject = JSONObject()
        .put("version", 1)
        .put("contents", JSONObject())
        .put("references", JSONObject())
        .put("tombstones", JSONObject())

    private fun contents(): JSONObject =
        root.optJSONObject("contents")
            ?: JSONObject().also { root.put("contents", it) }

    private fun references(): JSONObject =
        root.optJSONObject("references")
            ?: JSONObject().also { root.put("references", it) }

    private fun tombstones(): JSONObject =
        root.optJSONObject("tombstones")
            ?: JSONObject().also { root.put("tombstones", it) }

    private fun persist() {
        file.parentFile?.mkdirs()
        root.put("version", 1)
        root.put("updatedAt", clock())
        val temporary = File(
            file.parentFile,
            file.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(root.toString().toByteArray(Charsets.UTF_8))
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

    private fun toContent(value: JSONObject): JournalMediaContent =
        JournalMediaContent(
            hash = value.optString("hash"),
            byteSize = value.optLong("byteSize", 0L),
            mimeType = value.optString("mimeType"),
            width = value.optInt("width", 0),
            height = value.optInt("height", 0),
            orientation = value.optInt("orientation", 0),
            originalPath = value.optString("originalPath"),
            displayPath = value.optString("displayPath"),
            thumbnailPath = value.optString("thumbnailPath"),
            createdAt = value.optLong("createdAt", 0L),
            updatedAt = value.optLong("updatedAt", 0L),
            durationMillis = value.optLong("durationMillis", 0L),
        )

    private fun toJson(value: JournalMediaContent): JSONObject =
        JSONObject()
            .put("hash", value.hash)
            .put("byteSize", value.byteSize)
            .put("mimeType", value.mimeType)
            .put("width", value.width)
            .put("height", value.height)
            .put("orientation", value.orientation)
            .put("originalPath", value.originalPath)
            .put("displayPath", value.displayPath)
            .put("thumbnailPath", value.thumbnailPath)
            .put("createdAt", value.createdAt)
            .put("updatedAt", value.updatedAt)
            .put("durationMillis", value.durationMillis)

    private fun toReference(value: JSONObject): JournalMediaReference =
        JournalMediaReference(
            sourceType = value.optString("sourceType"),
            sourceId = value.optString("sourceId"),
            attachmentId = value.optString("attachmentId"),
            location = value.optString("location"),
            updatedAt = value.optLong("updatedAt", 0L),
        )

    private fun toJson(value: JournalMediaReference): JSONObject =
        JSONObject()
            .put("sourceType", value.sourceType)
            .put("sourceId", value.sourceId)
            .put("attachmentId", value.attachmentId)
            .put("location", value.location)
            .put("updatedAt", value.updatedAt)

    private fun referenceKey(value: JSONObject): String =
        referenceKey(toReference(value))

    private fun referenceKey(value: JournalMediaReference): String =
        listOf(
            value.sourceType,
            value.sourceId,
            value.attachmentId,
            value.location,
        ).joinToString("\u0000")

    private fun cleanHash(hash: String): String =
        hash.trim().lowercase()

    companion object {
        const val DEFAULT_GRACE_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L
    }
}
