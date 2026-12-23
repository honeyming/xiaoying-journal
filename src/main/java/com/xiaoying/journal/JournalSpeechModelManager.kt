package com.xiaoying.journal

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class JournalSpeechModelManager(
    context: Context,
    private val onState: (JSONObject) -> Unit,
) {
    private val appContext = context.applicationContext
    private val root = JournalSenseVoiceTranscriber.managedModelRoot(
        appContext,
    )
    private val spec = JournalSpeechModelSpecs.senseVoice
    private val preferences = appContext.getSharedPreferences(
        "journal-speech-models",
        Context.MODE_PRIVATE,
    )
    private val running = AtomicBoolean(false)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.MINUTES)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var activeCall: Call? = null

    var wifiOnly: Boolean
        get() = preferences.getBoolean("wifiOnly", true)
        set(value) {
            preferences.edit().putBoolean("wifiOnly", value).apply()
            emit(snapshot())
        }

    fun snapshot(): JSONObject {
        val installed = JournalSpeechModelStorage.isVerified(root, spec)
        val downloaded = JournalSpeechModelStorage.installedBytes(
            root,
            spec,
        )
        return JSONObject()
            .put("model", spec.displayName)
            .put("version", spec.version)
            .put("state", if (installed) "installed" else "not_installed")
            .put("installed", installed)
            .put("installedBytes", downloaded)
            .put("totalBytes", spec.totalBytes)
            .put("progress", if (installed) 100 else 0)
            .put("wifiOnly", wifiOnly)
            .put("running", running.get())
    }

    fun reconcileInstalled(): JSONObject {
        if (!JournalSpeechModelStorage.hasCompleteFiles(root, spec)) {
            val snapshot = snapshot()
            emit(snapshot)
            return snapshot
        }
        if (JournalSpeechModelStorage.isVerified(root, spec)) {
            val snapshot = snapshot()
            emit(snapshot)
            return snapshot
        }
        emit(
            snapshot()
                .put("state", "verifying")
                .put("progress", 98),
        )
        val valid = spec.files.all { expected ->
            val file = File(root, expected.fileName)
            file.isFile &&
                file.length() == expected.sizeBytes &&
                sha256(file) == expected.sha256
        }
        if (valid) {
            JournalSpeechModelStorage.markVerified(root, spec)
            val snapshot = snapshot()
            emit(snapshot)
            return snapshot
        }
        val snapshot = snapshot()
            .put("state", "needs_repair")
            .put(
                "error",
                "Existing SenseVoice files did not match the verified version.",
            )
        emit(snapshot)
        return snapshot
    }

    fun startDownload(): Boolean {
        if (!running.compareAndSet(false, true)) return false
        cancelRequested = false
        emit(
            snapshot()
                .put("state", "downloading")
                .put("running", true)
                .put("progress", 0),
        )
        Thread({
            var result = false
            try {
                result = downloadBlocking()
            } catch (_: CancelDownload) {
                emit(
                    snapshot()
                        .put("state", "cancelled")
                        .put("running", false),
                )
            } catch (error: Throwable) {
                if (cancelRequested) {
                    emit(
                        snapshot()
                            .put("state", "cancelled")
                            .put("running", false),
                    )
                } else {
                    emit(
                        snapshot()
                            .put("state", "error")
                            .put("running", false)
                            .put(
                                "error",
                                error.message
                                    ?: "SenseVoice download failed.",
                            ),
                    )
                }
            } finally {
                activeCall = null
                running.set(false)
                if (!result && !cancelRequested) {
                    // The specific failure state was emitted above.
                }
            }
        }, "journal-speech-model-download").start()
        return true
    }

    fun cancelDownload() {
        cancelRequested = true
        runCatching { activeCall?.cancel() }
        emit(snapshot().put("state", "cancelling"))
    }

    fun delete() {
        if (running.get()) {
            throw IllegalStateException(
                "Cancel the current download before deleting the model.",
            )
        }
        JournalSpeechModelStorage.delete(root, spec)
        val snapshot = snapshot()
        emit(snapshot)
    }

    private fun downloadBlocking(): Boolean {
        if (wifiOnly && !isOnWifi()) {
            throw IllegalStateException(
                "Connect to Wi-Fi or turn off Wi-Fi only to download SenseVoice.",
            )
        }
        root.mkdirs()
        val headroom = maxOf(
            64L * 1024L * 1024L,
            spec.totalBytes / 20L,
        )
        if (root.usableSpace < spec.totalBytes + headroom) {
            throw IllegalStateException(
                "Not enough free storage for SenseVoice.",
            )
        }
        File(root, ".installed.json").delete()
        var completedBytes = 0L
        var lastProgressAt = 0L
        spec.files.forEach { expected ->
            throwIfCancelled()
            val target = File(root, expected.fileName)
            if (
                target.isFile &&
                target.length() == expected.sizeBytes &&
                sha256(target) == expected.sha256
            ) {
                completedBytes += expected.sizeBytes
                return@forEach
            }
            emit(
                snapshot()
                    .put("state", "verifying")
                    .put("file", expected.fileName)
                    .put(
                        "progress",
                        percent(completedBytes, spec.totalBytes),
                    ),
            )
            val part = File(root, expected.fileName + ".part")
            var existing = part
                .takeIf { it.isFile }
                ?.length()
                ?.coerceAtMost(expected.sizeBytes)
                ?: 0L
            if (existing == expected.sizeBytes) {
                part.delete()
                existing = 0L
            }
            val requestBuilder = Request.Builder()
                .url(expected.url)
                .header("Accept-Encoding", "identity")
                .header(
                    "User-Agent",
                    "XiaoyingJournal",
                )
            if (existing > 0L) {
                requestBuilder.header(
                    "Range",
                    "bytes=$existing-",
                )
            }
            val call = client.newCall(requestBuilder.build())
            activeCall = call
            try {
                call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "SenseVoice download returned HTTP " +
                            response.code + ".",
                    )
                }
                val code = response.code
                if (code == 206) {
                    val contentRange = response.header("Content-Range")
                        .orEmpty()
                    val start = contentRange
                        .substringAfter("bytes ", "")
                        .substringBefore("-", "")
                        .toLongOrNull()
                    if (start != existing) {
                        throw IllegalStateException(
                            "SenseVoice resume range did not match.",
                        )
                    }
                } else if (code != 200) {
                    throw IllegalStateException(
                        "SenseVoice download could not resume.",
                    )
                }
                val append = code == 206 && existing > 0L
                if (!append) existing = 0L
                val body = response.body
                    ?: throw IllegalStateException(
                        "SenseVoice download response was empty.",
                    )
                body.byteStream().use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var writtenForFile = existing
                        while (true) {
                            throwIfCancelled()
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            output.write(buffer, 0, count)
                            writtenForFile += count
                            if (writtenForFile > expected.sizeBytes) {
                                throw IllegalStateException(
                                    "SenseVoice file was larger than expected.",
                                )
                            }
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastProgressAt >= 180L) {
                                lastProgressAt = now
                                val downloaded = completedBytes +
                                    writtenForFile
                                emit(
                                    snapshot()
                                        .put("state", "downloading")
                                        .put("file", expected.fileName)
                                        .put("running", true)
                                        .put(
                                            "progress",
                                            percent(
                                                downloaded,
                                                spec.totalBytes,
                                            ),
                                        ),
                                )
                            }
                        }
                        output.flush()
                    }
                }
                }
            } finally {
                activeCall = null
            }
            throwIfCancelled()
            if (
                !part.isFile ||
                part.length() != expected.sizeBytes
            ) {
                throw IllegalStateException(
                    "SenseVoice file size did not match.",
                )
            }
            emit(
                snapshot()
                    .put("state", "verifying")
                    .put("file", expected.fileName)
                    .put(
                        "progress",
                        percent(
                            completedBytes + expected.sizeBytes,
                            spec.totalBytes,
                        ),
                    ),
            )
            if (sha256(part) != expected.sha256) {
                part.delete()
                throw IllegalStateException(
                    "SenseVoice SHA-256 validation failed.",
                )
            }
            runCatching {
                Files.move(
                    part.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            }.onFailure {
                Files.move(
                    part.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            completedBytes += expected.sizeBytes
        }
        throwIfCancelled()
        JournalSpeechModelStorage.markVerified(root, spec)
        running.set(false)
        emit(snapshot().put("running", false))
        return true
    }

    private fun isOnWifi(): Boolean {
        val manager = appContext.getSystemService(
            ConnectivityManager::class.java,
        )
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network)
            ?: return false
        return capabilities.hasTransport(
            NetworkCapabilities.TRANSPORT_WIFI,
        ) && capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET,
        )
    }

    private fun throwIfCancelled() {
        if (cancelRequested) throw CancelDownload()
    }

    private fun emit(payload: JSONObject) {
        if (!payload.has("running")) {
            payload.put("running", running.get())
        }
        onState(payload)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") {
            "%02x".format(it)
        }
    }

    private fun percent(downloaded: Long, total: Long): Int =
        if (total <= 0L) {
            0
        } else {
            (downloaded * 100L / total)
                .coerceIn(0L, 100L)
                .toInt()
        }

    private class CancelDownload : RuntimeException()

}
