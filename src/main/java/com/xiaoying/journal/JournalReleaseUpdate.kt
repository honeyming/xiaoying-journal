package com.xiaoying.journal

import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

class JournalReleaseUpdateException(
    val code: String,
    message: String,
) : Exception(message)

object JournalReleaseUpdatePolicy {
    const val APK_FILE_NAME = "XiaoyingJournal-release.apk"
    const val CHECKSUMS_FILE_NAME = "SHA256SUMS.txt"
    private const val RELEASE_PATH_PREFIX =
        "/honeyming/xiaoying-journal/releases/download/"
    private val checksumLine = Regex(
        """(?m)^([0-9a-fA-F]{64})[ \t]+\*?XiaoyingJournal-release\.apk[ \t]*\r?$""",
    )

    fun isAllowedAssetUrl(value: String): Boolean {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
        return uri.scheme?.lowercase() == "https" &&
            uri.host?.lowercase() == "github.com" &&
            (uri.port == -1 || uri.port == 443) &&
            uri.userInfo == null &&
            uri.rawQuery == null &&
            uri.fragment == null &&
            uri.path.orEmpty().startsWith(RELEASE_PATH_PREFIX) &&
            !uri.path.orEmpty().contains("..")
    }

    fun expectedSha256(checksums: String): String {
        val hashes = checksumLine.findAll(checksums)
            .map { it.groupValues[1].lowercase() }
            .toSet()
        if (hashes.size != 1) {
            throw JournalReleaseUpdateException(
                "checksum_invalid",
                "The release checksum file does not identify one APK hash.",
            )
        }
        return hashes.single()
    }
}

class JournalReleaseUpdateClient(
    private val client: OkHttpClient = defaultClient(),
) {
    fun download(
        apkUrl: String,
        checksumUrl: String,
        destinationDirectory: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File {
        if (
            !JournalReleaseUpdatePolicy.isAllowedAssetUrl(apkUrl) ||
            !JournalReleaseUpdatePolicy.isAllowedAssetUrl(checksumUrl)
        ) {
            throw JournalReleaseUpdateException(
                "asset_url_not_allowed",
                "Updates must come from the official GitHub release assets.",
            )
        }
        val checksums = downloadChecksums(checksumUrl)
        val expected = JournalReleaseUpdatePolicy.expectedSha256(checksums)
        destinationDirectory.mkdirs()
        val target = File(
            destinationDirectory,
            JournalReleaseUpdatePolicy.APK_FILE_NAME,
        )
        val partial = File(
            destinationDirectory,
            "${JournalReleaseUpdatePolicy.APK_FILE_NAME}.part",
        )
        partial.delete()
        var committed = false
        try {
            val request = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "XiaoyingJournal")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw JournalReleaseUpdateException(
                        "apk_download_failed",
                        "Release APK download failed.",
                    )
                }
                val body = response.body
                    ?: throw JournalReleaseUpdateException(
                        "apk_download_failed",
                        "Release APK response was empty.",
                    )
                val total = body.contentLength()
                if (total > MAX_APK_BYTES) {
                    throw JournalReleaseUpdateException(
                        "apk_too_large",
                        "Release APK exceeds the supported update size.",
                    )
                }
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                body.byteStream().use { input ->
                    partial.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            downloaded += count
                            if (downloaded > MAX_APK_BYTES) {
                                throw JournalReleaseUpdateException(
                                    "apk_too_large",
                                    "Release APK exceeds the supported update size.",
                                )
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            onProgress(downloaded, total)
                        }
                    }
                }
                val actual = digest.digest().toHex()
                if (actual != expected) {
                    throw JournalReleaseUpdateException(
                        "checksum_mismatch",
                        "Downloaded update did not match its SHA-256.",
                    )
                }
            }
            target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            committed = true
            return target
        } catch (error: JournalReleaseUpdateException) {
            partial.delete()
            if (!committed) target.delete()
            throw error
        } catch (_: Exception) {
            partial.delete()
            if (!committed) target.delete()
            throw JournalReleaseUpdateException(
                "update_download_failed",
                "The update could not be downloaded.",
            )
        }
    }

    private fun downloadChecksums(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/plain")
            .header("User-Agent", "XiaoyingJournal")
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw JournalReleaseUpdateException(
                        "checksum_download_failed",
                        "Release checksum download failed.",
                    )
                }
                val body = response.body
                    ?: throw JournalReleaseUpdateException(
                        "checksum_download_failed",
                        "Release checksum response was empty.",
                    )
                val source = body.source()
                source.request(MAX_CHECKSUM_BYTES + 1L)
                if (source.buffer.size > MAX_CHECKSUM_BYTES) {
                    throw JournalReleaseUpdateException(
                        "checksum_invalid",
                        "Release checksum file is too large.",
                    )
                }
                source.readUtf8()
            }
        } catch (error: JournalReleaseUpdateException) {
            throw error
        } catch (_: Exception) {
            throw JournalReleaseUpdateException(
                "checksum_download_failed",
                "The release checksum could not be downloaded.",
            )
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") {
        (it.toInt() and 0xff).toString(16).padStart(2, '0')
    }

    companion object {
        const val MAX_APK_BYTES = 400L * 1024 * 1024
        private const val MAX_CHECKSUM_BYTES = 64L * 1024

        private fun defaultClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.MINUTES)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
    }
}
