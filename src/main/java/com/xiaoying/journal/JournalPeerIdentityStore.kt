package com.xiaoying.journal

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.UUID
import org.json.JSONObject

class JournalPeerIdentityStore(context: Context) {
    private val root = File(
        context.noBackupFilesDir,
        "journal-peer-sync",
    ).apply { mkdirs() }
    private val metadataFile = File(root, "identity.json")
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply {
        load(null)
    }

    val identity: JournalPeerPublicIdentity by lazy {
        ensureIdentity()
    }

    fun signer(): JournalPeerIdentitySigner =
        AndroidPeerIdentitySigner(
            identity = identity,
            privateKey = requirePrivateKey(),
        )

    private fun ensureIdentity(): JournalPeerPublicIdentity {
        val certificate = keyStore.getCertificate(KEY_ALIAS)
        if (certificate == null) {
            createKey()
        }
        val publicKey = keyStore.getCertificate(KEY_ALIAS)
            ?.publicKey
            ?: error("Could not create peer identity.")
        val identity = JournalPeerCrypto.identityFromPublicKey(
            deviceId = "xiaoying-" +
                JournalPeerCrypto.fingerprint(publicKey.encoded)
                    .take(16),
            publicKeyEncoded = publicKey.encoded,
        )
        writeMetadata(identity)
        return identity
    }

    private fun createKey() {
        val purposes = KeyProperties.PURPOSE_SIGN or
            KeyProperties.PURPOSE_VERIFY
        KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            "AndroidKeyStore",
        ).run {
            initialize(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    purposes,
                )
                    .setAlgorithmParameterSpec(
                        ECGenParameterSpec("secp256r1"),
                    )
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setUserAuthenticationRequired(false)
                    .build(),
            )
            generateKeyPair()
        }
    }

    private fun requirePrivateKey(): PrivateKey {
        createIfMissing()
        return keyStore.getKey(KEY_ALIAS, null) as? PrivateKey
            ?: error("Peer identity private key is unavailable.")
    }

    private fun createIfMissing() {
        if (!keyStore.containsAlias(KEY_ALIAS)) createKey()
    }

    private fun writeMetadata(identity: JournalPeerPublicIdentity) {
        val previous = runCatching {
            if (metadataFile.isFile) {
                JSONObject(metadataFile.readText(Charsets.UTF_8))
            } else {
                null
            }
        }.getOrNull()
        val createdAt = previous?.optString("created_at_utc")
            ?.takeIf(String::isNotBlank)
            ?: Instant.now().toString()
        val value = JSONObject(previous?.toString() ?: "{}")
            .put("version", 1)
            .put("device_id", identity.deviceId)
            .put("public_key", identity.publicKey)
            .put("fingerprint", identity.fingerprint)
            .put("alias", KEY_ALIAS)
            .put("created_at_utc", createdAt)
        val temporary = File(
            root,
            metadataFile.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(value.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        runCatching {
            Files.move(
                temporary.toPath(),
                metadataFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                metadataFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private companion object {
        const val KEY_ALIAS = "xiaoying-peer-identity-v1"
    }
}

private class AndroidPeerIdentitySigner(
    override val identity: JournalPeerPublicIdentity,
    private val privateKey: PrivateKey,
) : JournalPeerIdentitySigner {
    override fun sign(payload: ByteArray): ByteArray =
        Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(payload)
            sign()
        }
}
