package com.xiaoying.journal

import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

class JournalPeerPairingException(message: String) : Exception(message)

interface JournalPeerIdentitySigner {
    val identity: JournalPeerPublicIdentity

    fun sign(payload: ByteArray): ByteArray
}

data class JournalPeerPublicIdentity(
    val deviceId: String,
    val publicKey: String,
) {
    val fingerprint: String
        get() = JournalPeerCrypto.fingerprint(
            JournalPeerCrypto.decodeBase64(publicKey),
        )
}

data class JournalPeerOfferState(
    val token: String,
    val offerHash: String,
    val code: String,
    val expiresAtUtc: String,
    val identity: JournalPeerIdentitySigner,
    internal val ephemeralPrivateKey: PrivateKey,
)

data class JournalPeerPairingOffer(
    val token: String,
    val code: String,
    val expiresAtUtc: String,
    val state: JournalPeerOfferState,
)

data class JournalPeerAcceptedPairing(
    val token: String,
    val sessionKey: ByteArray,
    val peer: JournalPeerPublicIdentity,
    val offerHash: String,
    val acceptanceHash: String,
)

data class JournalPeerCompletedPairing(
    val peer: JournalPeerPublicIdentity,
    val sessionKey: ByteArray,
    val acknowledgementToken: String,
)

object JournalPeerCrypto {
    fun identityFromPublicKey(
        deviceId: String,
        publicKeyEncoded: ByteArray,
    ): JournalPeerPublicIdentity {
        val cleanDeviceId = deviceId.trim()
        require(cleanDeviceId.isNotBlank()) {
            "A peer device id is required."
        }
        require(cleanDeviceId.length <= 120) {
            "Peer device id is too long."
        }
        decodePublicKey(publicKeyEncoded)
        return JournalPeerPublicIdentity(
            deviceId = cleanDeviceId,
            publicKey = encodeBase64(publicKeyEncoded),
        )
    }

    fun verifySignature(
        publicKey: String,
        payload: ByteArray,
        signature: String,
    ): Boolean = runCatching {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(decodePublicKey(decodeBase64(publicKey)))
            update(payload)
            verify(decodeBase64(signature))
        }
    }.getOrDefault(false)

    fun generateEphemeralKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }

    fun deriveSessionKey(
        privateKey: PrivateKey,
        peerPublicKey: PublicKey,
        offerHash: String,
        responderFingerprint: String,
    ): ByteArray {
        val shared = KeyAgreement.getInstance("ECDH").run {
            init(privateKey)
            doPhase(peerPublicKey, true)
            generateSecret()
        }
        return hmac(
            shared,
            (
                "xiaoying-peer-session-v1\u0000" +
                    offerHash +
                    "\u0000" +
                    responderFingerprint
                ).toByteArray(StandardCharsets.UTF_8),
        )
    }

    fun hmac(key: ByteArray, payload: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(payload)
        }

    fun sha256(payload: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(payload)

    fun fingerprint(publicKeyEncoded: ByteArray): String =
        sha256(publicKeyEncoded).joinToString("") { "%02x".format(it) }

    fun encodeBase64(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun decodeBase64(value: String): ByteArray =
        Base64.getUrlDecoder().decode(value)

    fun decodePublicKey(encoded: ByteArray): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(
            X509EncodedKeySpec(encoded),
        )
}

object JournalPeerPairingProtocol {
    private const val VERSION = 1
    private const val PURPOSE_OFFER = "xiaoying-peer-offer"
    private const val PURPOSE_ACCEPT = "xiaoying-peer-accept"
    private const val PURPOSE_ACK = "xiaoying-peer-ack"

    fun createOffer(
        identity: JournalPeerIdentitySigner,
        endpoint: String,
        displayName: String,
        nowUtc: String,
        expiresAtUtc: String,
    ): JournalPeerPairingOffer {
        val now = Instant.parse(JournalPeerSyncTime.normalizeUtc(nowUtc))
        val expires = Instant.parse(
            JournalPeerSyncTime.normalizeUtc(expiresAtUtc),
        )
        require(expires.isAfter(now)) {
            "Pairing offer must expire in the future."
        }
        require(endpoint.trim().isNotBlank()) {
            "A pairing endpoint is required."
        }
        val ephemeral = JournalPeerCrypto.generateEphemeralKeyPair()
        val unsigned = JSONObject()
            .put("version", VERSION)
            .put("purpose", PURPOSE_OFFER)
            .put("device_id", identity.identity.deviceId)
            .put("identity_public_key", identity.identity.publicKey)
            .put(
                "ephemeral_public_key",
                JournalPeerCrypto.encodeBase64(
                    ephemeral.public.encoded,
                ),
            )
            .put("endpoint", endpoint.trim().take(240))
            .put("display_name", displayName.trim().take(120))
            .put("issued_at_utc", now.toString())
            .put("expires_at_utc", expires.toString())
            .put("nonce", randomNonce())
        val signature = identity.sign(signedBytes(unsigned))
        val token = encodeToken(
            JSONObject(unsigned.toString())
                .put(
                    "signature",
                    JournalPeerCrypto.encodeBase64(signature),
                ),
        )
        val hash = offerHash(token)
        return JournalPeerPairingOffer(
            token = token,
            code = codeForOffer(token),
            expiresAtUtc = expires.toString(),
            state = JournalPeerOfferState(
                token = token,
                offerHash = hash,
                code = codeForOffer(token),
                expiresAtUtc = expires.toString(),
                identity = identity,
                ephemeralPrivateKey = ephemeral.private,
            ),
        )
    }

    fun acceptOffer(
        offerToken: String,
        enteredCode: String,
        identity: JournalPeerIdentitySigner,
        displayName: String,
        nowUtc: String,
    ): JournalPeerAcceptedPairing {
        val now = Instant.parse(JournalPeerSyncTime.normalizeUtc(nowUtc))
        val offer = requireVerifiedOffer(offerToken, now)
        val expectedCode = codeForOffer(offerToken)
        if (!constantTimeEquals(
                expectedCode,
                enteredCode.filter(Char::isDigit),
            )
        ) {
            throw JournalPeerPairingException(
                "The pairing code does not match.",
            )
        }
        val peer = peerFromOffer(offer)
        val responderEphemeral = JournalPeerCrypto.generateEphemeralKeyPair()
        val offerHash = offerHash(offerToken)
        val responderFingerprint = identity.identity.fingerprint
        val sessionKey = JournalPeerCrypto.deriveSessionKey(
            responderEphemeral.private,
            JournalPeerCrypto.decodePublicKey(
                JournalPeerCrypto.decodeBase64(
                    offer.getString("ephemeral_public_key"),
                ),
            ),
            offerHash,
            responderFingerprint,
        )
        val unsigned = JSONObject()
            .put("version", VERSION)
            .put("purpose", PURPOSE_ACCEPT)
            .put("offer_hash", offerHash)
            .put("offer_token", offerToken)
            .put("device_id", identity.identity.deviceId)
            .put("identity_public_key", identity.identity.publicKey)
            .put(
                "ephemeral_public_key",
                JournalPeerCrypto.encodeBase64(
                    responderEphemeral.public.encoded,
                ),
            )
            .put("display_name", displayName.trim().take(120))
            .put("accepted_at_utc", now.toString())
            .put(
                "code_proof",
                JournalPeerCrypto.encodeBase64(
                    JournalPeerCrypto.hmac(
                        sessionKey,
                        "pair-code\u0000$expectedCode"
                            .toByteArray(StandardCharsets.UTF_8),
                    ),
                ),
            )
            .put(
                "session_proof",
                JournalPeerCrypto.encodeBase64(
                    sessionProof(sessionKey, offerHash, responderFingerprint),
                ),
            )
        val signature = identity.sign(signedBytes(unsigned))
        val token = encodeToken(
            JSONObject(unsigned.toString())
                .put(
                    "signature",
                    JournalPeerCrypto.encodeBase64(signature),
                ),
        )
        return JournalPeerAcceptedPairing(
            token = token,
            sessionKey = sessionKey,
            peer = peer,
            offerHash = offerHash,
            acceptanceHash = tokenHash(token),
        )
    }

    fun completeOffer(
        offerState: JournalPeerOfferState,
        acceptanceToken: String,
        nowUtc: String,
    ): JournalPeerCompletedPairing {
        val now = Instant.parse(JournalPeerSyncTime.normalizeUtc(nowUtc))
        if (now.isAfter(Instant.parse(offerState.expiresAtUtc))) {
            throw JournalPeerPairingException("Pairing offer has expired.")
        }
        val acceptance = parseToken(acceptanceToken)
        requireProtocol(acceptance, PURPOSE_ACCEPT)
        if (
            acceptance.optString("offer_hash") != offerState.offerHash ||
            acceptance.optString("offer_token") != offerState.token
        ) {
            throw JournalPeerPairingException(
                "Pairing acceptance belongs to another offer.",
            )
        }
        val peer = peerFromAcceptance(acceptance)
        if (!verifySignedToken(acceptance, peer.publicKey)) {
            throw JournalPeerPairingException(
                "Pairing acceptance signature is invalid.",
            )
        }
        val sessionKey = JournalPeerCrypto.deriveSessionKey(
            offerState.ephemeralPrivateKey,
            JournalPeerCrypto.decodePublicKey(
                JournalPeerCrypto.decodeBase64(
                    acceptance.getString("ephemeral_public_key"),
                ),
            ),
            offerState.offerHash,
            peer.fingerprint,
        )
        val expectedSessionProof = JournalPeerCrypto.encodeBase64(
            sessionProof(
                sessionKey,
                offerState.offerHash,
                peer.fingerprint,
            ),
        )
        val expectedCodeProof = JournalPeerCrypto.encodeBase64(
            JournalPeerCrypto.hmac(
                sessionKey,
                "pair-code\u0000${offerState.code}"
                    .toByteArray(StandardCharsets.UTF_8),
            ),
        )
        if (
            !constantTimeEquals(
                expectedSessionProof,
                acceptance.optString("session_proof"),
            ) ||
            !constantTimeEquals(
                expectedCodeProof,
                acceptance.optString("code_proof"),
            )
        ) {
            throw JournalPeerPairingException(
                "Pairing proof is invalid.",
            )
        }
        val acceptanceHash = tokenHash(acceptanceToken)
        val acknowledgement = JSONObject()
            .put("version", VERSION)
            .put("purpose", PURPOSE_ACK)
            .put("acceptance_hash", acceptanceHash)
            .put("status", "paired")
            .put("completed_at_utc", now.toString())
        val ackSignature = offerState.identity.sign(
            signedBytes(acknowledgement),
        )
        val ackToken = encodeToken(
            JSONObject(acknowledgement.toString())
                .put(
                    "signature",
                    JournalPeerCrypto.encodeBase64(ackSignature),
                ),
        )
        return JournalPeerCompletedPairing(
            peer = peer,
            sessionKey = sessionKey,
            acknowledgementToken = ackToken,
        )
    }

    fun verifyAcknowledgement(
        accepted: JournalPeerAcceptedPairing,
        acknowledgementToken: String,
        nowUtc: String,
    ): Boolean = runCatching {
        JournalPeerSyncTime.normalizeUtc(nowUtc)
        val acknowledgement = parseToken(acknowledgementToken)
        requireProtocol(acknowledgement, PURPOSE_ACK)
        acknowledgement.optString("status") == "paired" &&
            acknowledgement.optString("acceptance_hash") ==
            accepted.acceptanceHash &&
            verifySignedToken(
                acknowledgement,
                accepted.peer.publicKey,
            )
    }.getOrDefault(false)

    fun verifyOffer(offerToken: String, nowUtc: String): Boolean =
        runCatching {
            requireVerifiedOffer(
                offerToken,
                Instant.parse(
                    JournalPeerSyncTime.normalizeUtc(nowUtc),
                ),
            )
        }.isSuccess

    fun codeForOffer(offerToken: String): String {
        val digest = JournalPeerCrypto.sha256(
            (
                "xiaoying-peer-offer-code-v1\u0000" +
                    offerToken
                ).toByteArray(StandardCharsets.UTF_8),
        )
        val value = BigInteger(1, digest.copyOfRange(0, 8))
            .mod(BigInteger.valueOf(1_000_000))
            .toInt()
        return value.toString().padStart(6, '0')
    }

    fun parseToken(token: String): JSONObject {
        val bytes = runCatching {
            JournalPeerCrypto.decodeBase64(token.trim())
        }.getOrElse {
            throw JournalPeerPairingException("Invalid pairing token.")
        }
        return runCatching {
            JSONObject(String(bytes, StandardCharsets.UTF_8))
        }.getOrElse {
            throw JournalPeerPairingException("Invalid pairing token.")
        }
    }

    fun encodeToken(value: JSONObject): String =
        JournalPeerCrypto.encodeBase64(
            value.toString().toByteArray(StandardCharsets.UTF_8),
        )

    private fun requireVerifiedOffer(
        token: String,
        now: Instant,
    ): JSONObject {
        val offer = parseToken(token)
        requireProtocol(offer, PURPOSE_OFFER)
        val expires = runCatching {
            Instant.parse(
                JournalPeerSyncTime.normalizeUtc(
                    offer.optString("expires_at_utc"),
                ),
            )
        }.getOrElse {
            throw JournalPeerPairingException(
                "Pairing offer expiry is invalid.",
            )
        }
        if (now.isAfter(expires)) {
            throw JournalPeerPairingException("Pairing offer has expired.")
        }
        val peer = peerFromOffer(offer)
        if (!verifySignedToken(offer, peer.publicKey)) {
            throw JournalPeerPairingException(
                "Pairing offer signature is invalid.",
            )
        }
        return offer
    }

    private fun verifySignedToken(
        value: JSONObject,
        publicKey: String,
    ): Boolean = JournalPeerCrypto.verifySignature(
        publicKey = publicKey,
        payload = signedBytes(value),
        signature = value.optString("signature"),
    )

    private fun signedBytes(value: JSONObject): ByteArray {
        val unsigned = JSONObject(value.toString())
        unsigned.remove("signature")
        return JournalPeerFacets.canonicalJson(unsigned)
            .toByteArray(StandardCharsets.UTF_8)
    }

    private fun peerFromOffer(
        offer: JSONObject,
    ): JournalPeerPublicIdentity =
        identityFromToken(offer, "Pairing offer identity is invalid.")

    private fun peerFromAcceptance(
        acceptance: JSONObject,
    ): JournalPeerPublicIdentity =
        identityFromToken(
            acceptance,
            "Pairing acceptance identity is invalid.",
        )

    private fun identityFromToken(
        value: JSONObject,
        message: String,
    ): JournalPeerPublicIdentity = runCatching {
        JournalPeerCrypto.identityFromPublicKey(
            deviceId = value.optString("device_id"),
            publicKeyEncoded = JournalPeerCrypto.decodeBase64(
                value.optString("identity_public_key"),
            ),
        )
    }.getOrElse {
        throw JournalPeerPairingException(message)
    }

    private fun requireProtocol(value: JSONObject, purpose: String) {
        if (
            value.optInt("version") != VERSION ||
            value.optString("purpose") != purpose
        ) {
            throw JournalPeerPairingException(
                "Unsupported pairing message.",
            )
        }
    }

    private fun offerHash(token: String): String =
        tokenHash(token)

    private fun tokenHash(token: String): String =
        JournalPeerCrypto.sha256(token.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun sessionProof(
        sessionKey: ByteArray,
        offerHash: String,
        responderFingerprint: String,
    ): ByteArray = JournalPeerCrypto.hmac(
        sessionKey,
        (
            "accept\u0000" +
                offerHash +
                "\u0000" +
                responderFingerprint
            ).toByteArray(StandardCharsets.UTF_8),
    )

    private fun randomNonce(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return JournalPeerCrypto.encodeBase64(bytes)
    }

    private fun constantTimeEquals(left: String, right: String): Boolean =
        MessageDigest.isEqual(
            left.toByteArray(StandardCharsets.UTF_8),
            right.toByteArray(StandardCharsets.UTF_8),
        )
}

object JournalPeerNetworkPolicy {
    fun canStartPairingListener(
        appForeground: Boolean,
        privacyCoverVisible: Boolean,
    ): Boolean = appForeground && !privacyCoverVisible

    fun canRunBackgroundSync(
        hasTrustedPeer: Boolean,
        appForeground: Boolean,
        autoSyncEnabled: Boolean,
    ): Boolean = hasTrustedPeer && appForeground && autoSyncEnabled
}
