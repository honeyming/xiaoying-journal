package com.xiaoying.journal

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

object JournalPeerSecureChannel {
    fun seal(
        sessionKey: ByteArray,
        plaintext: ByteArray,
        associatedData: String,
    ): String {
        require(sessionKey.size == 32) {
            "Peer session key must be 256 bits."
        }
        val nonce = ByteArray(12)
        SecureRandom().nextBytes(nonce)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(sessionKey, "AES"),
                GCMParameterSpec(128, nonce),
            )
            updateAAD(associatedData.toByteArray(StandardCharsets.UTF_8))
        }
        val ciphertext = cipher.doFinal(plaintext)
        return JSONObject()
            .put("version", 1)
            .put(
                "nonce",
                JournalPeerCrypto.encodeBase64(nonce),
            )
            .put(
                "ciphertext",
                JournalPeerCrypto.encodeBase64(ciphertext),
            )
            .toString()
    }

    fun open(
        sessionKey: ByteArray,
        envelopeJson: String,
        associatedData: String,
    ): ByteArray {
        require(sessionKey.size == 32) {
            "Peer session key must be 256 bits."
        }
        val envelope = parseEnvelope(envelopeJson)
        if (envelope.optInt("version") != 1) {
            throw JournalPeerPairingException(
                "Unsupported encrypted peer message.",
            )
        }
        return runCatching {
            val nonce = JournalPeerCrypto.decodeBase64(
                envelope.optString("nonce"),
            )
            require(nonce.size == 12) {
                "Invalid peer message nonce."
            }
            val ciphertext = JournalPeerCrypto.decodeBase64(
                envelope.optString("ciphertext"),
            )
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(sessionKey, "AES"),
                    GCMParameterSpec(128, nonce),
                )
                updateAAD(
                    associatedData.toByteArray(StandardCharsets.UTF_8),
                )
                doFinal(ciphertext)
            }
        }.getOrElse {
            throw JournalPeerPairingException(
                "Encrypted peer message failed authentication.",
            )
        }
    }

    fun parseEnvelope(value: String): JSONObject =
        runCatching { JSONObject(value) }.getOrElse {
            throw JournalPeerPairingException(
                "Encrypted peer message is invalid.",
            )
        }
}
