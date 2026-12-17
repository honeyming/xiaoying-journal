package com.xiaoying.journal

import android.content.Context
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

data class JournalPeerMediaSource(
    val attachmentId: String,
    val fileName: String,
    val mimeType: String,
    val sha256: String,
    val file: File,
)

class JournalPeerPairingCoordinator(
    context: Context,
    private val canUsePairing: () -> Boolean,
    private val onStateChanged: (JSONObject) -> Unit,
    private val onError: (String) -> Unit,
    private val localRecordsProvider: () -> List<JournalPeerRecord> = {
        emptyList()
    },
    private val localMediaProvider: (
        JournalPeerRecord,
    ) -> JournalPeerMediaSource? = { null },
    private val commitSyncResult: (
        JournalPeerPublicIdentity,
        JournalPeerSyncResult,
        List<JournalPeerStagedMedia>,
    ) -> Unit = { _, _, _ -> },
    private val nowUtc: () -> String = { Instant.now().toString() },
) {
    private val identityStore = JournalPeerIdentityStore(context)
    private val trustStore = JournalPeerTrustStore(
        File(
            context.noBackupFilesDir,
            "journal-peer-sync",
        ),
    )
    private val executor = Executors.newSingleThreadExecutor()
    private val syncStateStore = JournalPeerSyncStateStore(
        File(
            context.noBackupFilesDir,
            "journal-peer-sync",
        ),
    )
    private val mediaStaging = JournalPeerMediaStaging(
        File(
            context.noBackupFilesDir,
            "journal-peer-sync/media-staging",
        ),
    )
    private val lock = Any()
    private var activePairing: ActivePairing? = null
    private var pendingSync: PendingSync? = null
    @Volatile private var lastSyncResult: JSONObject? = null
    @Volatile private var syncStatus = ""

    fun state(): JSONObject = synchronized(lock) {
        val active = activePairing
        JSONObject()
            .put("deviceId", identityStore.identity.deviceId)
            .put(
                "identityFingerprint",
                identityStore.identity.fingerprint,
            )
            .put(
                "trustedDevices",
                trustedDevicesJson(),
            )
            .put("autoSyncEnabled", false)
            .put("backgroundListenersEnabled", false)
            .put("networkActive", active != null)
            .put("syncStatus", syncStatus)
            .put(
                "lastSyncResult",
                lastSyncResult?.let { JSONObject(it.toString()) }
                    ?: JSONObject.NULL,
            )
            .put(
                "pendingSyncResult",
                pendingSync?.let {
                    JSONObject(it.result.toJson().toString())
                        .put("peerFingerprint", it.peer.fingerprint)
                        .put("peerDeviceId", it.peer.deviceId)
                        .put("displayName", it.displayName)
                } ?: JSONObject.NULL,
            )
            .put(
                "offer",
                active?.let {
                    JSONObject()
                        .put("token", it.offer.token)
                        .put("code", it.offer.code)
                        .put("expiresAtUtc", it.offer.expiresAtUtc)
                } ?: JSONObject.NULL,
            )
    }

    fun createOffer(displayName: String): JSONObject {
        requirePairingAllowed()
        cancelOffer()
        val host = localAddress()
        val server = ServerSocket(
            0,
            1,
            InetAddress.getByName("0.0.0.0"),
        )
        server.soTimeout = OFFER_TIMEOUT_MILLIS
        val endpoint = "$host:${server.localPort}"
        val issued = Instant.parse(nowUtc())
        val expires = issued.plusSeconds(OFFER_TTL_SECONDS)
        val offer = runCatching {
            JournalPeerPairingProtocol.createOffer(
                identity = identityStore.signer(),
                endpoint = endpoint,
                displayName = displayName,
                nowUtc = issued.toString(),
                expiresAtUtc = expires.toString(),
            )
        }.getOrElse { error ->
            runCatching { server.close() }
            throw error
        }
        val active = ActivePairing(
            offer = offer,
            serverSocket = server,
        )
        synchronized(lock) {
            activePairing = active
        }
        executor.execute {
            acceptPairing(active)
        }
        val result = state()
        onStateChanged(result)
        return result
    }

    fun cancelOffer() {
        val active = synchronized(lock) {
            activePairing.also { activePairing = null }
        } ?: return
        runCatching { active.serverSocket.close() }
    }

    fun acceptOffer(
        offerToken: String,
        code: String,
        displayName: String,
    ): JSONObject {
        requirePairingAllowed()
        val receivedAt = nowUtc()
        val accepted = JournalPeerPairingProtocol.acceptOffer(
            offerToken = offerToken,
            enteredCode = code,
            identity = identityStore.signer(),
            displayName = displayName,
            nowUtc = receivedAt,
        )
        if (accepted.peer.fingerprint == identityStore.identity.fingerprint) {
            throw JournalPeerPairingException(
                "Pair with a different device.",
            )
        }
        val offer = JournalPeerPairingProtocol.parseToken(offerToken)
        val endpoint = offer.optString("endpoint")
        val socket = Socket()
        try {
            socket.connect(
                parseEndpoint(endpoint),
                CONNECT_TIMEOUT_MILLIS,
            )
            socket.soTimeout = READ_TIMEOUT_MILLIS
            val writer = socket.getOutputStream()
                .bufferedWriter(Charsets.UTF_8)
            val reader = socket.getInputStream()
                .bufferedReader(Charsets.UTF_8)
            writeMessage(
                writer,
                JSONObject().put("acceptance", accepted.token),
            )
            val response = readMessage(reader)
            val acknowledgement = response.optString("acknowledgement")
            if (
                acknowledgement.isBlank() ||
                !JournalPeerPairingProtocol.verifyAcknowledgement(
                    accepted = accepted,
                    acknowledgementToken = acknowledgement,
                    nowUtc = nowUtc(),
                )
            ) {
                throw JournalPeerPairingException(
                    "The other phone did not confirm pairing.",
                )
            }
            trustStore.trust(
                localIdentity = identityStore.identity,
                peer = accepted.peer,
                displayName = peerDisplayName(offer),
                nowUtc = nowUtc(),
            )
            runClientSync(
                socket = socket,
                sessionKey = accepted.sessionKey,
                peer = accepted.peer,
                displayName = peerDisplayName(offer),
            )
        } finally {
            runCatching { socket.close() }
        }
        val result = state().put("success", true)
        onStateChanged(result)
        return result
    }

    fun removeTrustedDevice(fingerprint: String): JSONObject {
        trustStore.remove(
            identityStore.identity.fingerprint,
            fingerprint.trim(),
        )
        val result = state()
        onStateChanged(result)
        return result
    }

    fun hasTrustedPeer(): Boolean =
        trustStore.hasTrustedPeer(identityStore.identity.fingerprint)

    fun shutdown() {
        cancelOffer()
        synchronized(lock) {
            pendingSync?.stagedMedia?.forEach {
                runCatching { it.file.delete() }
            }
            pendingSync = null
        }
        executor.shutdownNow()
    }

    private fun acceptPairing(active: ActivePairing) {
        var socket: Socket? = null
        try {
            socket = active.serverSocket.accept()
            socket.soTimeout = READ_TIMEOUT_MILLIS
            val reader = socket.getInputStream()
                .bufferedReader(Charsets.UTF_8)
            val writer = socket.getOutputStream()
                .bufferedWriter(Charsets.UTF_8)
            val request = readMessage(reader)
            val acceptanceToken = request.optString("acceptance")
            if (acceptanceToken.isBlank()) {
                throw JournalPeerPairingException(
                    "Pairing acceptance is missing.",
                )
            }
            val completed = JournalPeerPairingProtocol.completeOffer(
                offerState = active.offer.state,
                acceptanceToken = acceptanceToken,
                nowUtc = nowUtc(),
            )
            if (
                completed.peer.fingerprint ==
                identityStore.identity.fingerprint
            ) {
                throw JournalPeerPairingException(
                    "Pair with a different device.",
                )
            }
            writeMessage(
                writer,
                JSONObject().put(
                    "acknowledgement",
                    completed.acknowledgementToken,
                ),
            )
            trustStore.trust(
                localIdentity = identityStore.identity,
                peer = completed.peer,
                displayName = peerDisplayName(
                    JournalPeerPairingProtocol.parseToken(
                        acceptanceToken,
                    ),
                ),
                nowUtc = nowUtc(),
            )
            runHostSync(
                socket = socket,
                sessionKey = completed.sessionKey,
                peer = completed.peer,
                displayName = peerDisplayName(
                    JournalPeerPairingProtocol.parseToken(
                        acceptanceToken,
                    ),
                ),
            )
            synchronized(lock) {
                if (activePairing === active) activePairing = null
            }
            onStateChanged(state().put("success", true))
        } catch (error: Exception) {
            if (active.serverSocket.isClosed) return
            synchronized(lock) {
                if (activePairing === active) activePairing = null
            }
            onError(
                error.message ?: "Peer pairing failed.",
            )
            onStateChanged(state())
        } finally {
            runCatching { socket?.close() }
            runCatching { active.serverSocket.close() }
        }
    }

    fun confirmPendingSync(): JSONObject {
        val pending = synchronized(lock) {
            pendingSync
        } ?: throw JournalPeerPairingException(
            "There is no peer sync result to confirm.",
        )
        applySyncResult(
            pending.peer,
            pending.result,
            pending.stagedMedia,
        )
        synchronized(lock) {
            if (pendingSync === pending) pendingSync = null
        }
        pending.stagedMedia.forEach {
            runCatching { it.file.delete() }
        }
        lastSyncResult = pending.result.toJson().put("applied", true)
        syncStatus = "Sync applied"
        val result = state()
        onStateChanged(result)
        return result
    }

    fun discardPendingSync(): JSONObject {
        val pending = synchronized(lock) {
            pendingSync.also { pendingSync = null }
        }
        pending?.stagedMedia?.forEach {
            runCatching { it.file.delete() }
        }
        syncStatus = "Sync result discarded"
        val result = state()
        onStateChanged(result)
        return result
    }

    private fun runClientSync(
        socket: Socket,
        sessionKey: ByteArray,
        peer: JournalPeerPublicIdentity,
        displayName: String,
    ) {
        val writer = socket.getOutputStream()
            .bufferedWriter(Charsets.UTF_8)
        val reader = socket.getInputStream()
            .bufferedReader(Charsets.UTF_8)
        val localRecords = localRecordsProvider()
        val baseRecords = syncStateStore.loadBase(peer.fingerprint)
        val localBundle = JournalPeerSyncEngine.bundle(
            deviceId = identityStore.identity.deviceId,
            records = localRecords,
            baseRecords = baseRecords,
        )
        val requestEnvelope = JournalPeerSecureChannel.seal(
            sessionKey = sessionKey,
            plaintext = localBundle.toString()
                .toByteArray(Charsets.UTF_8),
            associatedData = "peer-sync-request:${peer.fingerprint}",
        )
        writeMessage(
            writer,
            JSONObject().put("syncRequest", requestEnvelope),
        )
        val response = readMessage(reader)
        val responseEnvelope = response.optString("syncResponse")
        if (responseEnvelope.isBlank()) {
            throw JournalPeerPairingException(
                "The other phone did not return sync data.",
            )
        }
        val hostBundle = JSONObject(
            String(
                JournalPeerSecureChannel.open(
                    sessionKey = sessionKey,
                    envelopeJson = responseEnvelope,
                    associatedData = "peer-sync-response:" +
                        identityStore.identity.fingerprint,
                ),
                Charsets.UTF_8,
            ),
        )
        val result = JournalPeerSyncEngine.merge(
            localRecords = localRecords,
            remoteBundle = hostBundle,
            baseRecords = baseRecords,
            nowUtc = nowUtc(),
        )
        sendMedia(
            writer = writer,
            sessionKey = sessionKey,
            records = localRecords,
            associatedData = "peer-media-to-host:${peer.fingerprint}",
        )
        val stagedMedia = receiveMedia(
            reader = reader,
            sessionKey = sessionKey,
            associatedData = "peer-media-to-guest:" +
                identityStore.identity.fingerprint,
        )
        completeSync(peer, displayName, result, stagedMedia)
        writeMessage(
            writer,
            JSONObject()
                .put("syncDone", true)
                .put("conflicts", result.conflicts.size),
        )
    }

    private fun runHostSync(
        socket: Socket,
        sessionKey: ByteArray,
        peer: JournalPeerPublicIdentity,
        displayName: String,
    ) {
        val reader = socket.getInputStream()
            .bufferedReader(Charsets.UTF_8)
        val writer = socket.getOutputStream()
            .bufferedWriter(Charsets.UTF_8)
        val request = readMessage(reader)
        val requestEnvelope = request.optString("syncRequest")
        if (requestEnvelope.isBlank()) {
            throw JournalPeerPairingException(
                "The other phone did not send sync data.",
            )
        }
        val remoteBundle = JSONObject(
            String(
                JournalPeerSecureChannel.open(
                    sessionKey = sessionKey,
                    envelopeJson = requestEnvelope,
                    associatedData = "peer-sync-request:" +
                        peer.fingerprint,
                ),
                Charsets.UTF_8,
            ),
        )
        val localRecords = localRecordsProvider()
        val baseRecords = syncStateStore.loadBase(peer.fingerprint)
        val result = JournalPeerSyncEngine.merge(
            localRecords = localRecords,
            remoteBundle = remoteBundle,
            baseRecords = baseRecords,
            nowUtc = nowUtc(),
        )
        val hostBundle = JournalPeerSyncEngine.bundle(
            deviceId = identityStore.identity.deviceId,
            records = localRecords,
            baseRecords = baseRecords,
        )
        writeMessage(
            writer,
            JSONObject().put(
                "syncResponse",
                JournalPeerSecureChannel.seal(
                    sessionKey = sessionKey,
                    plaintext = hostBundle.toString()
                        .toByteArray(Charsets.UTF_8),
                    associatedData = "peer-sync-response:" +
                        peer.fingerprint,
                ),
            ),
        )
        val stagedMedia = receiveMedia(
            reader = reader,
            sessionKey = sessionKey,
            associatedData = "peer-media-to-host:" +
                identityStore.identity.fingerprint,
        )
        sendMedia(
            writer = writer,
            sessionKey = sessionKey,
            records = localRecords,
            associatedData = "peer-media-to-guest:${peer.fingerprint}",
        )
        readMessage(reader)
        completeSync(peer, displayName, result, stagedMedia)
    }

    private fun sendMedia(
        writer: BufferedWriter,
        sessionKey: ByteArray,
        records: List<JournalPeerRecord>,
        associatedData: String,
    ) {
        val sources = records
            .mapNotNull(localMediaProvider)
            .filter { it.file.isFile && it.file.length() > 0L }
            .distinctBy { it.attachmentId }
        if (sources.isEmpty()) {
            writeMessage(writer, JSONObject().put("mediaDone", true))
            return
        }
        syncStatus = "Sending ${sources.size} media files"
        sources.forEachIndexed { index, source ->
            val transferId = UUID.randomUUID().toString()
            val sha256 = source.sha256
                .lowercase()
                .ifBlank { sha256OfFile(source.file) }
            writeMessage(
                writer,
                JSONObject().put(
                    "mediaBegin",
                    JournalPeerSecureChannel.seal(
                        sessionKey = sessionKey,
                        plaintext = JSONObject()
                            .put("transferId", transferId)
                            .put("attachmentId", source.attachmentId)
                            .put("fileName", source.fileName)
                            .put("mimeType", source.mimeType)
                            .put("byteSize", source.file.length())
                            .put("sha256", sha256)
                            .toString()
                            .toByteArray(Charsets.UTF_8),
                        associatedData = "$associatedData:begin",
                    ),
                ),
            )
            source.file.inputStream().use { input ->
                val buffer = ByteArray(MEDIA_CHUNK_BYTES)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    writeMessage(
                        writer,
                        JSONObject().put(
                            "mediaChunk",
                            JournalPeerSecureChannel.seal(
                                sessionKey = sessionKey,
                                plaintext = JSONObject()
                                    .put("transferId", transferId)
                                    .put(
                                        "data",
                                        JournalPeerCrypto.encodeBase64(
                                            buffer.copyOf(count),
                                        ),
                                    )
                                    .toString()
                                    .toByteArray(Charsets.UTF_8),
                                associatedData = "$associatedData:chunk",
                            ),
                        ),
                    )
                }
            }
            writeMessage(
                writer,
                JSONObject().put(
                    "mediaEnd",
                    JournalPeerSecureChannel.seal(
                        sessionKey = sessionKey,
                        plaintext = JSONObject()
                            .put("transferId", transferId)
                            .toString()
                            .toByteArray(Charsets.UTF_8),
                        associatedData = "$associatedData:end",
                    ),
                ),
            )
            syncStatus = "Sending media ${index + 1}/${sources.size}"
            onStateChanged(state())
        }
        writeMessage(writer, JSONObject().put("mediaDone", true))
        syncStatus = "Media sent; applying sync"
        onStateChanged(state())
    }

    private fun receiveMedia(
        reader: BufferedReader,
        sessionKey: ByteArray,
        associatedData: String,
    ): List<JournalPeerStagedMedia> {
        val staged = mutableListOf<JournalPeerStagedMedia>()
        var activeTransferId = ""
        try {
            while (true) {
                val message = readMessage(reader)
                if (message.optBoolean("mediaDone")) break
                val begin = message.optString("mediaBegin")
                if (begin.isNotBlank()) {
                    val metadata = JSONObject(
                        String(
                            JournalPeerSecureChannel.open(
                                sessionKey,
                                begin,
                                "$associatedData:begin",
                            ),
                            Charsets.UTF_8,
                        ),
                    )
                    activeTransferId = metadata.optString("transferId")
                    mediaStaging.begin(
                        transferId = activeTransferId,
                        attachmentId = metadata.optString("attachmentId"),
                        fileName = metadata.optString("fileName"),
                        mimeType = metadata.optString("mimeType"),
                        expectedBytes = metadata.optLong("byteSize", 0L),
                        expectedSha256 = metadata.optString("sha256"),
                    )
                    syncStatus = "Receiving media"
                    onStateChanged(state())
                    continue
                }
                val chunk = message.optString("mediaChunk")
                if (chunk.isNotBlank()) {
                    val value = JSONObject(
                        String(
                            JournalPeerSecureChannel.open(
                                sessionKey,
                                chunk,
                                "$associatedData:chunk",
                            ),
                            Charsets.UTF_8,
                        ),
                    )
                    if (value.optString("transferId") != activeTransferId) {
                        throw JournalPeerPairingException(
                            "Media chunk belongs to another transfer.",
                        )
                    }
                    mediaStaging.append(
                        activeTransferId,
                        JournalPeerCrypto.decodeBase64(
                            value.optString("data"),
                        ),
                    )
                    continue
                }
                val end = message.optString("mediaEnd")
                if (end.isNotBlank()) {
                    val value = JSONObject(
                        String(
                            JournalPeerSecureChannel.open(
                                sessionKey,
                                end,
                                "$associatedData:end",
                            ),
                            Charsets.UTF_8,
                        ),
                    )
                    if (value.optString("transferId") != activeTransferId) {
                        throw JournalPeerPairingException(
                            "Media transfer ended unexpectedly.",
                        )
                    }
                    staged += mediaStaging.finish(activeTransferId)
                    activeTransferId = ""
                    continue
                }
                throw JournalPeerPairingException(
                    "Unknown media transfer message.",
                )
            }
            syncStatus = "Media ready; applying sync"
            onStateChanged(state())
            return staged
        } catch (error: Exception) {
            if (activeTransferId.isNotBlank()) {
                mediaStaging.discard(activeTransferId)
            }
            staged.forEach {
                runCatching { it.file.delete() }
            }
            throw error
        }
    }

    private fun completeSync(
        peer: JournalPeerPublicIdentity,
        displayName: String,
        result: JournalPeerSyncResult,
        stagedMedia: List<JournalPeerStagedMedia>,
    ) {
        if (result.requiresConfirmation) {
            synchronized(lock) {
                pendingSync = PendingSync(
                    peer = peer,
                    displayName = displayName,
                    result = result,
                    stagedMedia = stagedMedia,
                )
            }
            lastSyncResult = result.toJson().put("applied", false)
            syncStatus = "Review sync conflicts before applying"
            return
        }
        applySyncResult(peer, result, stagedMedia)
        stagedMedia.forEach {
            runCatching { it.file.delete() }
        }
        lastSyncResult = result.toJson().put("applied", true)
        syncStatus = "Sync complete"
    }

    private fun applySyncResult(
        peer: JournalPeerPublicIdentity,
        result: JournalPeerSyncResult,
        stagedMedia: List<JournalPeerStagedMedia>,
    ) {
        commitSyncResult(peer, result, stagedMedia)
        syncStateStore.saveBase(
            peerFingerprint = peer.fingerprint,
            records = result.mergedRecords,
            nowUtc = nowUtc(),
        )
    }

    private fun requirePairingAllowed() {
        if (!canUsePairing()) {
            throw JournalPeerPairingException(
                "Open Settings in the foreground before pairing.",
            )
        }
    }

    private fun trustedDevicesJson(): JSONArray {
        val devices = JSONArray()
        trustStore.list(identityStore.identity.fingerprint)
            .forEach { peer ->
                devices.put(
                    JSONObject()
                        .put("fingerprint", peer.fingerprint)
                        .put("deviceId", peer.deviceId)
                        .put("displayName", peer.displayName)
                        .put("pairedAtUtc", peer.pairedAtUtc)
                        .put("lastSeenAtUtc", peer.lastSeenAtUtc),
                )
            }
        return devices
    }

    private fun peerDisplayName(value: JSONObject): String =
        value.optString("display_name")
            .trim()
            .ifBlank {
                value.optString("device_id")
                    .ifBlank { "Paired device" }
            }

    private fun sha256OfFile(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(MEDIA_CHUNK_BYTES)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun localAddress(): String =
        NetworkInterface.getNetworkInterfaces()
            .toList()
            .asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList().asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
            ?: throw JournalPeerPairingException(
                "Connect this phone to Wi-Fi before pairing.",
            )

    private fun parseEndpoint(endpoint: String): InetSocketAddress {
        val separator = endpoint.lastIndexOf(':')
        if (separator <= 0) {
            throw JournalPeerPairingException(
                "Pairing endpoint is invalid.",
            )
        }
        val host = endpoint.substring(0, separator)
        val port = endpoint.substring(separator + 1).toIntOrNull()
            ?: throw JournalPeerPairingException(
                "Pairing endpoint is invalid.",
            )
        if (port !in 1..65535) {
            throw JournalPeerPairingException(
                "Pairing endpoint is invalid.",
            )
        }
        return InetSocketAddress(host, port)
    }

    private fun writeMessage(
        writer: BufferedWriter,
        value: JSONObject,
    ) {
        val line = value.toString()
        if (line.length > MAX_MESSAGE_CHARS) {
            throw JournalPeerPairingException(
                "Pairing message is too large.",
            )
        }
        writer.write(line)
        writer.newLine()
        writer.flush()
    }

    private fun readMessage(reader: BufferedReader): JSONObject {
        val line = reader.readLine()
            ?: throw JournalPeerPairingException(
                "Pairing connection closed unexpectedly.",
            )
        if (line.length > MAX_MESSAGE_CHARS) {
            throw JournalPeerPairingException(
                "Pairing message is too large.",
            )
        }
        return runCatching { JSONObject(line) }.getOrElse {
            throw JournalPeerPairingException(
                "Pairing message is invalid.",
            )
        }
    }

    private data class ActivePairing(
        val offer: JournalPeerPairingOffer,
        val serverSocket: ServerSocket,
    )

    private data class PendingSync(
        val peer: JournalPeerPublicIdentity,
        val displayName: String,
        val result: JournalPeerSyncResult,
        val stagedMedia: List<JournalPeerStagedMedia>,
    )

    private companion object {
        const val OFFER_TTL_SECONDS = 120L
        const val OFFER_TIMEOUT_MILLIS = 120_000
        const val CONNECT_TIMEOUT_MILLIS = 8_000
        const val READ_TIMEOUT_MILLIS = 12_000
        const val MAX_MESSAGE_CHARS = 512 * 1024
        const val MEDIA_CHUNK_BYTES = 64 * 1024
    }
}
