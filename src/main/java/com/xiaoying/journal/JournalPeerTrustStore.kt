package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONObject

data class JournalPeerTrustedDevice(
    val fingerprint: String,
    val deviceId: String,
    val publicKey: String,
    val displayName: String,
    val pairedAtUtc: String,
    val lastSeenAtUtc: String,
    val payload: JSONObject = JSONObject(),
) {
    fun toJson(): JSONObject = JSONObject(payload.toString())
        .put("fingerprint", fingerprint)
        .put("device_id", deviceId)
        .put("public_key", publicKey)
        .put("display_name", displayName)
        .put("paired_at_utc", pairedAtUtc)
        .put("last_seen_at_utc", lastSeenAtUtc)

    companion object {
        fun fromJson(value: JSONObject): JournalPeerTrustedDevice =
            JournalPeerTrustedDevice(
                fingerprint = value.optString("fingerprint"),
                deviceId = value.optString("device_id"),
                publicKey = value.optString("public_key"),
                displayName = value.optString("display_name"),
                pairedAtUtc = JournalPeerSyncTime.normalizeUtc(
                    value.optString("paired_at_utc"),
                ),
                lastSeenAtUtc = JournalPeerSyncTime.normalizeUtc(
                    value.optString("last_seen_at_utc"),
                ),
                payload = JSONObject(value.toString()),
            )
    }
}

class JournalPeerTrustStore(
    private val root: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val file = File(root, "trusted-peers.json")

    fun list(localIdentityFingerprint: String): List<JournalPeerTrustedDevice> =
        synchronized(lock) {
            val rootJson = read()
            if (
                rootJson.optString("local_identity_fingerprint") !=
                localIdentityFingerprint
            ) {
                return@synchronized emptyList()
            }
            val peers = rootJson.optJSONObject("peers") ?: JSONObject()
            peers.keys().asSequence()
                .mapNotNull { key ->
                    peers.optJSONObject(key)?.let(::fromPeerJson)
                }
                .sortedByDescending { it.pairedAtUtc }
                .toList()
        }

    fun hasTrustedPeer(localIdentityFingerprint: String): Boolean =
        list(localIdentityFingerprint).isNotEmpty()

    fun trust(
        localIdentity: JournalPeerPublicIdentity,
        peer: JournalPeerPublicIdentity,
        displayName: String,
        nowUtc: String,
    ): JournalPeerTrustedDevice = synchronized(lock) {
        val verifiedPeer = JournalPeerCrypto.identityFromPublicKey(
            peer.deviceId,
            JournalPeerCrypto.decodeBase64(peer.publicKey),
        )
        if (verifiedPeer.fingerprint != peer.fingerprint) {
            throw JournalPeerPairingException(
                "Peer public key fingerprint does not match.",
            )
        }
        val now = JournalPeerSyncTime.normalizeUtc(nowUtc)
        val rootJson = read()
        val sameLocalIdentity =
            rootJson.optString("local_identity_fingerprint") ==
                localIdentity.fingerprint
        val peers = if (sameLocalIdentity) {
            rootJson.optJSONObject("peers") ?: JSONObject()
        } else {
            JSONObject()
        }
        val existingWithDevice = peers.keys().asSequence()
            .mapNotNull { peers.optJSONObject(it) }
            .firstOrNull {
                it.optString("device_id") == verifiedPeer.deviceId
            }
        if (
            existingWithDevice != null &&
            existingWithDevice.optString("fingerprint") !=
            verifiedPeer.fingerprint
        ) {
            throw JournalPeerPairingException(
                "Remove the old pairing before trusting a changed device key.",
            )
        }
        val previous = peers.optJSONObject(verifiedPeer.fingerprint)
        val record = JournalPeerTrustedDevice(
            fingerprint = verifiedPeer.fingerprint,
            deviceId = verifiedPeer.deviceId,
            publicKey = verifiedPeer.publicKey,
            displayName = displayName.trim().take(120),
            pairedAtUtc = previous?.optString("paired_at_utc")
                ?.takeIf(String::isNotBlank)
                ?: now,
            lastSeenAtUtc = now,
            payload = previous?.let {
                JSONObject(it.toString())
            } ?: JSONObject(),
        )
        peers.put(record.fingerprint, record.toJson())
        write(
            JSONObject()
                .put("version", 1)
                .put(
                    "local_identity_fingerprint",
                    localIdentity.fingerprint,
                )
                .put("peers", peers)
                .put("updated_at", clock()),
        )
        record
    }

    fun remove(localIdentityFingerprint: String, fingerprint: String): Boolean =
        synchronized(lock) {
            val rootJson = read()
            if (
                rootJson.optString("local_identity_fingerprint") !=
                localIdentityFingerprint
            ) {
                return@synchronized false
            }
            val peers = rootJson.optJSONObject("peers") ?: JSONObject()
            if (!peers.has(fingerprint)) return@synchronized false
            peers.remove(fingerprint)
            write(
                rootJson.put("peers", peers)
                    .put("updated_at", clock()),
            )
            true
        }

    fun markSeen(
        localIdentityFingerprint: String,
        fingerprint: String,
        nowUtc: String,
    ) {
        synchronized(lock) {
            val rootJson = read()
            if (
                rootJson.optString("local_identity_fingerprint") !=
                localIdentityFingerprint
            ) return
            val peers = rootJson.optJSONObject("peers") ?: return
            val peer = peers.optJSONObject(fingerprint) ?: return
            peers.put(
                fingerprint,
                peer.put(
                    "last_seen_at_utc",
                    JournalPeerSyncTime.normalizeUtc(nowUtc),
                ),
            )
            write(rootJson.put("peers", peers).put("updated_at", clock()))
        }
    }

    private fun read(): JSONObject {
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
        .put("local_identity_fingerprint", "")
        .put("peers", JSONObject())

    private fun write(value: JSONObject) {
        root.mkdirs()
        val temporary = File(
            root,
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

    private fun fromPeerJson(value: JSONObject): JournalPeerTrustedDevice? =
        runCatching {
            val decoded = JournalPeerTrustedDevice.fromJson(value)
            val verified = JournalPeerCrypto.identityFromPublicKey(
                decoded.deviceId,
                JournalPeerCrypto.decodeBase64(decoded.publicKey),
            )
            decoded.copy(fingerprint = verified.fingerprint)
        }.getOrNull()
}
