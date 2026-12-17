package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

data class JournalCaptureImageDownload(
    val bytes: ByteArray,
    val mimeType: String,
)

fun interface JournalCaptureImageTransport {
    fun fetch(url: String, maxBytes: Long): JournalCaptureImageDownload
}

data class JournalCaptureImageArchive(
    val files: List<OutboxFile>,
    val total: Int,
    val succeeded: Int,
    val failed: Int,
)

class JournalCaptureImageArchiver(
    private val root: File,
    private val transport: JournalCaptureImageTransport,
) {
    fun archive(
        captureId: String,
        images: List<JournalCaptureImageRef>,
        maxImages: Int = MAX_IMAGES,
    ): JournalCaptureImageArchive {
        val selected = images
            .distinctBy { it.url }
            .take(maxImages.coerceIn(0, MAX_IMAGES))
        val files = linkedMapOf<String, OutboxFile>()
        var succeeded = 0
        var failed = 0
        selected.forEach { image ->
            runCatching {
                require(isHttpUrl(image.url)) { "Unsupported image URL." }
                val download = transport.fetch(image.url, MAX_IMAGE_BYTES)
                require(download.bytes.isNotEmpty()) { "Empty image." }
                require(download.bytes.size <= MAX_IMAGE_BYTES) {
                    "Image is too large."
                }
                val signature = imageSignature(download.bytes)
                    ?: error("Unsupported image format.")
                val declared = declaredImageMime(download.mimeType)
                require(
                    declared == null || declared == signature.mimeType,
                ) {
                    "Image type does not match its bytes."
                }
                val sha256 = sha256(download.bytes)
                val directory = File(root, safeName(captureId)).apply {
                    mkdirs()
                }
                val target = File(
                    directory,
                    "$sha256.${signature.extension}",
                )
                if (
                    !target.isFile ||
                    target.length() != download.bytes.size.toLong()
                ) {
                    target.writeBytes(download.bytes)
                }
                files.putIfAbsent(
                    sha256,
                    OutboxFile(
                        path = target.absolutePath,
                        name = "image-${files.size + 1}." +
                            signature.extension,
                        mimeType = signature.mimeType,
                        byteSize = download.bytes.size.toLong(),
                        sha256 = sha256,
                    ),
                )
            }.onSuccess {
                succeeded += 1
            }.onFailure {
                failed += 1
            }
        }
        return JournalCaptureImageArchive(
            files = files.values.toList(),
            total = selected.size,
            succeeded = succeeded,
            failed = failed,
        )
    }

    private fun isHttpUrl(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return (
            uri.scheme.equals("http", true) ||
                uri.scheme.equals("https", true)
            ) && !uri.host.isNullOrBlank()
    }

    private fun safeName(value: String): String =
        value.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(96)
            .ifBlank { "capture" }

    private fun declaredImageMime(value: String): String? {
        val clean = value.substringBefore(';').trim().lowercase()
        if (clean.isBlank()) return null
        return when (clean) {
            "image/jpeg", "image/jpg" -> "image/jpeg"
            "image/png" -> "image/png"
            "image/gif" -> "image/gif"
            "image/webp" -> "image/webp"
            else -> error("Unsupported declared image type.")
        }
    }

    private fun imageSignature(bytes: ByteArray): ImageSignature? = when {
        bytes.startsWith(0xFF, 0xD8, 0xFF) ->
            ImageSignature("image/jpeg", "jpg")
        bytes.startsWith(
            0x89,
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        ) -> ImageSignature("image/png", "png")
        bytes.startsWith(0x47, 0x49, 0x46, 0x38) &&
            bytes.size >= 6 &&
            bytes[4] == 0x37.toByte() &&
            bytes[5] == 0x61.toByte() ->
            ImageSignature("image/gif", "gif")
        bytes.startsWith(0x47, 0x49, 0x46, 0x38) &&
            bytes.size >= 6 &&
            bytes[4] == 0x39.toByte() &&
            bytes[5] == 0x61.toByte() ->
            ImageSignature("image/gif", "gif")
        bytes.size >= 12 &&
            bytes.startsWith(0x52, 0x49, 0x46, 0x46) &&
            bytes[8] == 0x57.toByte() &&
            bytes[9] == 0x45.toByte() &&
            bytes[10] == 0x42.toByte() &&
            bytes[11] == 0x50.toByte() ->
            ImageSignature("image/webp", "webp")
        else -> null
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun ByteArray.startsWith(vararg prefix: Int): Boolean =
        size >= prefix.size &&
            prefix.indices.all { index ->
                this[index] == prefix[index].toByte()
            }

    private data class ImageSignature(
        val mimeType: String,
        val extension: String,
    )

    companion object {
        const val MAX_IMAGES = 20
        const val MAX_IMAGE_BYTES = 8L * 1024 * 1024

        fun okHttpTransport(
            client: OkHttpClient = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .build(),
        ): JournalCaptureImageTransport =
            JournalCaptureImageTransport { url, maxBytes ->
                val request = Request.Builder()
                    .url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 15) " +
                            "XiaoyingJournal/0.25 Capture",
                    )
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    require(response.isSuccessful) {
                        "Image returned HTTP ${response.code}."
                    }
                    val body = response.body
                        ?: error("Image response was empty.")
                    val declared = body.contentLength()
                    require(declared < 0 || declared <= maxBytes) {
                        "Image is too large."
                    }
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    body.byteStream().use { input ->
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            require(
                                output.size().toLong() + count <= maxBytes,
                            ) {
                                "Image is too large."
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                    JournalCaptureImageDownload(
                        bytes = output.toByteArray(),
                        mimeType = response.header("Content-Type").orEmpty(),
                    )
                }
            }
    }
}
