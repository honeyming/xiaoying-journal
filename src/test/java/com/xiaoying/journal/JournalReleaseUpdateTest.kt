package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalReleaseUpdateTest {
    private val apkUrl =
        "https://github.com/honeyming/xiaoying-journal/releases/download/" +
            "v0.1.0/XiaoyingJournal-release.apk"
    private val checksumUrl =
        "https://github.com/honeyming/xiaoying-journal/releases/download/" +
            "v0.1.0/SHA256SUMS.txt"

    @Test
    fun policyAllowsOnlyOfficialHttpsReleaseAssets() {
        assertTrue(JournalReleaseUpdatePolicy.isAllowedAssetUrl(apkUrl))
        assertTrue(
            JournalReleaseUpdatePolicy.isAllowedAssetUrl(checksumUrl),
        )
        assertFalse(
            JournalReleaseUpdatePolicy.isAllowedAssetUrl(
                apkUrl.replace("https://", "http://"),
            ),
        )
        assertFalse(
            JournalReleaseUpdatePolicy.isAllowedAssetUrl(
                apkUrl.replace("github.com", "github.com.evil.example"),
            ),
        )
        assertFalse(
            JournalReleaseUpdatePolicy.isAllowedAssetUrl(
                "https://github.com/other/repo/releases/download/v1/a.apk",
            ),
        )
        assertFalse(
            JournalReleaseUpdatePolicy.isAllowedAssetUrl(
                "$apkUrl?download=1",
            ),
        )
    }

    @Test
    fun policyParsesExactlyOneApkChecksum() {
        val hash = "a".repeat(64)
        assertEquals(
            hash,
            JournalReleaseUpdatePolicy.expectedSha256(
                "ignored.txt\n$hash  XiaoyingJournal-release.apk\r\n",
            ),
        )
        val missing = runCatching {
            JournalReleaseUpdatePolicy.expectedSha256("$hash  other.apk\n")
        }.exceptionOrNull()
        assertEquals(
            "checksum_invalid",
            (missing as JournalReleaseUpdateException).code,
        )
    }

    @Test
    fun downloadsStreamsAndVerifiesApk() {
        val bytes = "verified update apk".toByteArray()
        val client = fakeClient(bytes, sha256(bytes))
        val directory = Files.createTempDirectory("release-update")
            .toFile()
        val progress = mutableListOf<Long>()

        val file = JournalReleaseUpdateClient(client).download(
            apkUrl = apkUrl,
            checksumUrl = checksumUrl,
            destinationDirectory = directory,
        ) { downloaded, _ ->
            progress += downloaded
        }

        assertArrayEquals(bytes, file.readBytes())
        assertEquals(
            JournalReleaseUpdatePolicy.APK_FILE_NAME,
            file.name,
        )
        assertTrue(progress.isNotEmpty())
        assertFalse(File(directory, "${file.name}.part").exists())
    }

    @Test
    fun checksumMismatchRemovesDownloadedFiles() {
        val bytes = "tampered update apk".toByteArray()
        val client = fakeClient(bytes, "0".repeat(64))
        val directory = Files.createTempDirectory("release-mismatch")
            .toFile()

        val error = runCatching {
            JournalReleaseUpdateClient(client).download(
                apkUrl = apkUrl,
                checksumUrl = checksumUrl,
                destinationDirectory = directory,
            )
        }.exceptionOrNull()

        assertEquals(
            "checksum_mismatch",
            (error as JournalReleaseUpdateException).code,
        )
        assertFalse(
            File(
                directory,
                JournalReleaseUpdatePolicy.APK_FILE_NAME,
            ).exists(),
        )
        assertFalse(
            File(
                directory,
                "${JournalReleaseUpdatePolicy.APK_FILE_NAME}.part",
            ).exists(),
        )
    }

    @Test
    fun rejectsUnofficialUrlBeforeNetworkAccess() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                calls += 1
                throw AssertionError("Network must not be reached")
            })
            .build()
        val error = runCatching {
            JournalReleaseUpdateClient(client).download(
                apkUrl = "https://example.com/XiaoyingJournal-release.apk",
                checksumUrl = checksumUrl,
                destinationDirectory = Files.createTempDirectory(
                    "release-url",
                ).toFile(),
            )
        }.exceptionOrNull()

        assertEquals(
            "asset_url_not_allowed",
            (error as JournalReleaseUpdateException).code,
        )
        assertEquals(0, calls)
    }

    private fun fakeClient(
        bytes: ByteArray,
        checksum: String,
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            val request = chain.request()
            val body = if (
                request.url.encodedPath.endsWith(
                    JournalReleaseUpdatePolicy.CHECKSUMS_FILE_NAME,
                )
            ) {
                (
                    "$checksum  " +
                        "${JournalReleaseUpdatePolicy.APK_FILE_NAME}\n"
                    ).toResponseBody("text/plain".toMediaType())
            } else {
                bytes.toResponseBody("application/octet-stream".toMediaType())
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body)
                .build()
        })
        .build()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") {
                (it.toInt() and 0xff).toString(16).padStart(2, '0')
            }
}
