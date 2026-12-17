package com.xiaoying.journal

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

object JournalBackupCipher {
    private val MAGIC = byteArrayOf(
        'X'.code.toByte(),
        'Y'.code.toByte(),
        'J'.code.toByte(),
        'B'.code.toByte(),
        '2'.code.toByte(),
        0,
    )
    private const val FORMAT = "xyjb-aes-256-gcm-v1"
    private const val ITERATIONS = 210_000
    private const val TAG_LENGTH = 16
    private const val HEADER_LIMIT = 64 * 1024

    fun isEncrypted(source: File): Boolean {
        if (!source.isFile || source.length() < MAGIC.size) return false
        val prefix = ByteArray(MAGIC.size)
        source.inputStream().use {
            if (it.read(prefix) != prefix.size) return false
        }
        return prefix.contentEquals(MAGIC)
    }

    fun encrypt(
        source: File,
        destination: File,
        password: String,
    ) {
        if (!source.isFile) throw IOException("Backup source is missing")
        if (password.length < 8) {
            throw IOException("Backup password must be at least 8 characters")
        }
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val header = JSONObject()
            .put("cipher", "AES-256-GCM")
            .put("format", FORMAT)
            .put("iterations", ITERATIONS)
            .put("kdf", "PBKDF2-HMAC-SHA256")
            .put("nonce", Base64.getEncoder().encodeToString(nonce))
            .put("salt", Base64.getEncoder().encodeToString(salt))
            .put("tag_length", TAG_LENGTH)
        val headerBytes = header.toString().toByteArray(Charsets.UTF_8)
        if (headerBytes.size > HEADER_LIMIT) {
            throw IOException("Encrypted backup header is too large")
        }
        val prefix = MAGIC + intBytes(headerBytes.size) + headerBytes
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(password, salt),
            GCMParameterSpec(TAG_LENGTH * 8, nonce),
        )
        cipher.updateAAD(prefix)
        destination.parentFile?.mkdirs()
        val temporary = File(
            destination.parentFile,
            ".${destination.name}.tmp",
        )
        try {
            source.inputStream().buffered().use { input ->
                temporary.outputStream().buffered().use { output ->
                    output.write(prefix)
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(cipher.update(buffer, 0, count))
                    }
                    output.write(cipher.doFinal())
                }
            }
            moveAtomically(temporary, destination)
        } finally {
            temporary.delete()
        }
    }

    fun decrypt(
        source: File,
        destination: File,
        password: String,
    ) {
        if (!source.isFile) throw IOException("Encrypted backup is missing")
        destination.parentFile?.mkdirs()
        val temporary = File(
            destination.parentFile,
            ".${destination.name}.tmp",
        )
        try {
            DataInputStream(source.inputStream().buffered()).use { input ->
                val magic = ByteArray(MAGIC.size)
                input.readFully(magic)
                if (!magic.contentEquals(MAGIC)) {
                    throw IOException("Unsupported encrypted backup")
                }
                val headerLength = input.readInt()
                if (headerLength <= 0 || headerLength > HEADER_LIMIT) {
                    throw IOException("Encrypted backup header is invalid")
                }
                val headerBytes = ByteArray(headerLength)
                input.readFully(headerBytes)
                val header = parseHeader(headerBytes)
                val prefix = magic + intBytes(headerLength) + headerBytes
                val salt = decodeField(header, "salt", 16)
                val nonce = decodeField(header, "nonce", 12)
                val ciphertextLength = source.length() -
                    prefix.size -
                    TAG_LENGTH
                if (ciphertextLength < 0) {
                    throw IOException(
                        "Encrypted backup content is incomplete",
                    )
                }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    deriveKey(password, salt),
                    GCMParameterSpec(TAG_LENGTH * 8, nonce),
                )
                cipher.updateAAD(prefix)
                temporary.outputStream().buffered().use { output ->
                    var remaining = ciphertextLength
                    val buffer = ByteArray(1024 * 1024)
                    while (remaining > 0) {
                        val count = input.read(
                            buffer,
                            0,
                            minOf(buffer.size.toLong(), remaining).toInt(),
                        )
                        if (count < 0) {
                            throw IOException(
                                "Encrypted backup content is incomplete",
                            )
                        }
                        remaining -= count
                        output.write(cipher.update(buffer, 0, count))
                    }
                    val tag = ByteArray(TAG_LENGTH)
                    input.readFully(tag)
                    output.write(cipher.doFinal(tag))
                }
            }
            moveAtomically(temporary, destination)
        } catch (error: javax.crypto.AEADBadTagException) {
            throw IOException(
                "Backup password is incorrect or the file is damaged",
                error,
            )
        } catch (error: java.security.GeneralSecurityException) {
            throw IOException("Encrypted backup could not be decrypted", error)
        } finally {
            temporary.delete()
        }
    }

    private fun parseHeader(headerBytes: ByteArray): JSONObject {
        val header = runCatching {
            JSONObject(String(headerBytes, Charsets.UTF_8))
        }.getOrElse {
            throw IOException("Encrypted backup header is invalid", it)
        }
        if (
            header.optString("format") != FORMAT ||
            header.optString("cipher") != "AES-256-GCM" ||
            header.optString("kdf") != "PBKDF2-HMAC-SHA256" ||
            header.optInt("iterations") != ITERATIONS ||
            header.optInt("tag_length") != TAG_LENGTH
        ) {
            throw IOException("Encrypted backup parameters are unsupported")
        }
        return header
    }

    private fun decodeField(
        header: JSONObject,
        name: String,
        expectedLength: Int,
    ): ByteArray {
        val encoded = header.optString(name)
        val value = runCatching {
            Base64.getDecoder().decode(encoded)
        }.getOrElse {
            throw IOException("Encrypted backup field is invalid: $name", it)
        }
        if (value.size != expectedLength) {
            throw IOException("Encrypted backup field is invalid: $name")
        }
        return value
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val encoded = SecretKeyFactory
            .getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(
                PBEKeySpec(
                    password.toCharArray(),
                    salt,
                    ITERATIONS,
                    256,
                ),
            )
            .encoded
        return SecretKeySpec(encoded, "AES")
    }

    private fun intBytes(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte(),
    )

    private fun moveAtomically(source: File, destination: File) {
        if (!source.renameTo(destination)) {
            source.copyTo(destination, overwrite = true)
            source.delete()
        }
    }
}
