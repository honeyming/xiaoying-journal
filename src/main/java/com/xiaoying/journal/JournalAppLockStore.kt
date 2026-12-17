package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.json.JSONObject

data class JournalAppLockStatus(
    val enabled: Boolean,
    val length: Int,
    val lockRemainingMillis: Long,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("length", length)
        .put("lockRemainingMillis", lockRemainingMillis)
}

data class JournalAppLockResult(
    val ok: Boolean,
    val status: JournalAppLockStatus,
    val remainingAttempts: Int,
) {
    fun toJson(): JSONObject = status.toJson()
        .put("ok", ok)
        .put("remainingAttempts", remainingAttempts)
}

class JournalAppLockStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private var root = read()

    fun status(): JournalAppLockStatus = synchronized(lock) {
        status(root)
    }

    fun setPasscode(pin: String): JournalAppLockResult =
        synchronized(lock) {
            require(pin.matches(Regex("\\d{4,8}"))) {
                "Passcode must contain 4 to 8 digits."
            }
            val salt = ByteArray(SALT_BYTES).also {
                SecureRandom().nextBytes(it)
            }
            root = JSONObject()
                .put("version", VERSION)
                .put("salt", encode(salt))
                .put("hash", encode(hash(pin, salt)))
                .put("length", pin.length)
                .put("failedAttempts", 0)
                .put("lockUntil", 0L)
            persist()
            JournalAppLockResult(
                ok = true,
                status = status(root),
                remainingAttempts = MAX_ATTEMPTS,
            )
        }

    fun clear(): JournalAppLockStatus = synchronized(lock) {
        root = JSONObject().put("version", VERSION)
        persist()
        status(root)
    }

    fun verify(pin: String): JournalAppLockResult = synchronized(lock) {
        val current = status(root)
        if (!current.enabled) {
            return@synchronized JournalAppLockResult(
                ok = false,
                status = current,
                remainingAttempts = 0,
            )
        }
        if (current.lockRemainingMillis > 0L) {
            return@synchronized JournalAppLockResult(
                ok = false,
                status = current,
                remainingAttempts = 0,
            )
        }
        val salt = decode(root.optString("salt"))
        val expected = decode(root.optString("hash"))
        val actual = hash(pin, salt)
        if (MessageDigest.isEqual(expected, actual)) {
            root.put("failedAttempts", 0).put("lockUntil", 0L)
            persist()
            return@synchronized JournalAppLockResult(
                ok = true,
                status = status(root),
                remainingAttempts = MAX_ATTEMPTS,
            )
        }
        val attempts = root.optInt("failedAttempts", 0) + 1
        if (attempts >= MAX_ATTEMPTS) {
            root.put("failedAttempts", 0)
                .put("lockUntil", clock() + LOCKOUT_MILLIS)
        } else {
            root.put("failedAttempts", attempts)
                .put("lockUntil", 0L)
        }
        persist()
        JournalAppLockResult(
            ok = false,
            status = status(root),
            remainingAttempts = (
                MAX_ATTEMPTS - root.optInt("failedAttempts", 0)
                ).coerceAtLeast(0),
        )
    }

    private fun status(value: JSONObject): JournalAppLockStatus {
        val enabled = value.optString("hash").isNotBlank() &&
            value.optString("salt").isNotBlank()
        val until = value.optLong("lockUntil", 0L)
        return JournalAppLockStatus(
            enabled = enabled,
            length = value.optInt("length", 0).coerceIn(0, 8),
            lockRemainingMillis =
                (until - clock()).coerceAtLeast(0L),
        )
    }

    private fun read(): JSONObject = runCatching {
        if (file.isFile) JSONObject(file.readText()) else JSONObject()
    }.getOrElse { JSONObject() }

    private fun persist() {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(root.toString())
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(
            pin.toCharArray(),
            salt,
            ITERATIONS,
            HASH_BITS,
        )
        return try {
            SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encode(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)

    private fun decode(value: String): ByteArray =
        runCatching { Base64.getDecoder().decode(value) }
            .getOrDefault(ByteArray(0))

    companion object {
        private const val VERSION = 1
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val HASH_BITS = 256
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_MILLIS = 30_000L
    }
}
