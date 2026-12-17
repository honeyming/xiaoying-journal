package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalMediaHolds(
    private val file: File? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private var root = read()

    fun hold(
        hash: String,
        owner: String,
        ttlMillis: Long = DEFAULT_TTL_MILLIS,
    ): Boolean = synchronized(lock) {
        val cleanHash = cleanHash(hash)
        val cleanOwner = owner.trim().take(240)
        if (cleanHash.length != 64 || cleanOwner.isBlank()) return false
        val now = clock()
        prune(now)
        val values = holds().optJSONArray(cleanHash) ?: JSONArray()
        val next = JSONArray()
        var updated = false
        val expiresAt = now + ttlMillis.coerceAtLeast(1L)
        for (index in 0 until values.length()) {
            val value = values.optJSONObject(index) ?: continue
            if (value.optString("owner") == cleanOwner) {
                value.put(
                    "expiresAt",
                    maxOf(value.optLong("expiresAt", 0L), expiresAt),
                )
                updated = true
            }
            next.put(value)
        }
        if (!updated) {
            next.put(
                JSONObject()
                    .put("owner", cleanOwner)
                    .put("expiresAt", expiresAt),
            )
        }
        holds().put(cleanHash, next)
        persist()
        true
    }

    fun release(hash: String, owner: String): Boolean =
        synchronized(lock) {
            val cleanHash = cleanHash(hash)
            val cleanOwner = owner.trim()
            val values = holds().optJSONArray(cleanHash)
                ?: return@synchronized false
            val next = JSONArray()
            var removed = false
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                if (value.optString("owner") == cleanOwner) {
                    removed = true
                } else {
                    next.put(value)
                }
            }
            if (!removed) return@synchronized false
            if (next.length() == 0) holds().remove(cleanHash)
            else holds().put(cleanHash, next)
            persist()
            true
        }

    fun releaseOwner(owner: String): Int = synchronized(lock) {
        val cleanOwner = owner.trim()
        if (cleanOwner.isBlank()) return@synchronized 0
        var removed = 0
        val hashes = holds().keys().asSequence().toList()
        hashes.forEach { hash ->
            val values = holds().optJSONArray(hash) ?: return@forEach
            val next = JSONArray()
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                if (value.optString("owner") == cleanOwner) {
                    removed += 1
                } else {
                    next.put(value)
                }
            }
            if (next.length() == 0) holds().remove(hash)
            else holds().put(hash, next)
        }
        if (removed > 0) persist()
        removed
    }

    fun isHeld(
        hash: String,
        now: Long = clock(),
    ): Boolean = synchronized(lock) {
        if (prune(now) > 0) persist()
        val values = holds().optJSONArray(cleanHash(hash))
            ?: return@synchronized false
        values.length() > 0
    }

    fun pruneExpired(now: Long = clock()): Int = synchronized(lock) {
        val removed = prune(now)
        if (removed > 0) persist()
        removed
    }

    fun heldHashes(now: Long = clock()): Set<String> =
        synchronized(lock) {
            if (prune(now) > 0) persist()
            holds().keys().asSequence().toSet()
        }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        val incoming = runCatching {
            JSONObject(source.readText(Charsets.UTF_8))
                .optJSONObject("holds")
                ?: JSONObject()
        }.getOrDefault(JSONObject())
        synchronized(lock) {
            val now = clock()
            prune(now)
            val hashes = incoming.keys().asSequence().toList()
            hashes.forEach { hash ->
                val additions = incoming.optJSONArray(hash) ?: return@forEach
                val current = holds().optJSONArray(hash) ?: JSONArray()
                val byOwner = linkedMapOf<String, Long>()
                for (index in 0 until current.length()) {
                    val value = current.optJSONObject(index) ?: continue
                    val owner = value.optString("owner")
                    if (owner.isNotBlank()) {
                        byOwner[owner] = value.optLong("expiresAt", 0L)
                    }
                }
                for (index in 0 until additions.length()) {
                    val value = additions.optJSONObject(index) ?: continue
                    val owner = value.optString("owner")
                    if (owner.isBlank()) continue
                    byOwner[owner] = maxOf(
                        byOwner[owner] ?: 0L,
                        value.optLong("expiresAt", 0L),
                    )
                }
                val merged = JSONArray()
                byOwner.forEach { (owner, expiresAt) ->
                    if (expiresAt > now) {
                        merged.put(
                            JSONObject()
                                .put("owner", owner)
                                .put("expiresAt", expiresAt),
                        )
                    }
                }
                if (merged.length() == 0) holds().remove(hash)
                else holds().put(hash, merged)
            }
            persist()
        }
    }

    private fun prune(now: Long): Int {
        var removed = 0
        val hashes = holds().keys().asSequence().toList()
        hashes.forEach { hash ->
            val values = holds().optJSONArray(hash) ?: return@forEach
            val next = JSONArray()
            for (index in 0 until values.length()) {
                val value = values.optJSONObject(index) ?: continue
                if (value.optLong("expiresAt", 0L) <= now) {
                    removed += 1
                } else {
                    next.put(value)
                }
            }
            if (next.length() == 0) holds().remove(hash)
            else holds().put(hash, next)
        }
        return removed
    }

    private fun read(): JSONObject {
        val source = file
        if (source == null || !source.isFile) return emptyRoot()
        return runCatching {
            val parsed = JSONObject(source.readText(Charsets.UTF_8))
            if (parsed.optInt("version", 0) < 1) emptyRoot() else parsed
        }.getOrElse {
            emptyRoot()
        }
    }

    private fun emptyRoot(): JSONObject = JSONObject()
        .put("version", 1)
        .put("holds", JSONObject())

    private fun holds(): JSONObject =
        root.optJSONObject("holds")
            ?: JSONObject().also { root.put("holds", it) }

    private fun persist() {
        val destination = file ?: return
        destination.parentFile?.mkdirs()
        val temporary = File(
            destination.parentFile,
            destination.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(root.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        runCatching {
            Files.move(
                temporary.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
        temporary.delete()
    }

    private fun cleanHash(hash: String): String =
        hash.trim().lowercase()

    companion object {
        const val DEFAULT_TTL_MILLIS: Long =
            24L * 60L * 60L * 1000L
    }
}
