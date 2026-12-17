package com.xiaoying.journal

import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

data class JournalMediaCapabilities(
    val maxAttachments: Int = 10,
    val maxImageBytes: Long,
    val maxFileBytes: Long,
    val maxVideoBytes: Long,
    val maxAggregateBytes: Long,
    val chunkUpload: Boolean,
    val chunkSizeBytes: Long,
    val attachmentBind: Boolean = false,
) {
    fun rejection(files: List<OutboxFile>): String? {
        if (files.size > maxAttachments) {
            return "Server allows at most $maxAttachments attachments."
        }
        files.forEach { file ->
            val limit = when {
                file.mimeType.startsWith("image/", ignoreCase = true) ->
                    maxImageBytes
                file.mimeType.startsWith("video/", ignoreCase = true) ->
                    maxVideoBytes
                else -> maxFileBytes
            }
            if (file.byteSize > limit) {
                val kind = when {
                    file.mimeType.startsWith("image/", ignoreCase = true) ->
                        "image"
                    file.mimeType.startsWith("video/", ignoreCase = true) ->
                        "video"
                    else -> "file"
                }
                return "Server $kind limit is ${limit / MEBIBYTE} MB."
            }
        }
        val total = files.sumOf(OutboxFile::byteSize)
        if (total > maxAggregateBytes) {
            return "Server attachment total limit is " +
                "${maxAggregateBytes / MEBIBYTE} MB."
        }
        return null
    }

    companion object {
        fun conservative(): JournalMediaCapabilities =
            JournalMediaCapabilities(
                maxAttachments = 10,
                maxImageBytes = 25L * MEBIBYTE,
                maxFileBytes = 100L * MEBIBYTE,
                maxVideoBytes = 100L * MEBIBYTE,
                maxAggregateBytes = 200L * MEBIBYTE,
                chunkUpload = false,
                chunkSizeBytes = 8L * MEBIBYTE,
                attachmentBind = false,
            )

        fun fromJson(payload: JSONObject): JournalMediaCapabilities {
            val fallback = conservative()
            return JournalMediaCapabilities(
                maxAttachments = payload.optInt(
                    "max_attachments",
                    fallback.maxAttachments,
                ),
                maxImageBytes = payload.optLong(
                    "max_image_bytes",
                    fallback.maxImageBytes,
                ),
                maxFileBytes = payload.optLong(
                    "max_file_bytes",
                    fallback.maxFileBytes,
                ),
                maxVideoBytes = payload.optLong(
                    "max_video_bytes",
                    fallback.maxVideoBytes,
                ),
                maxAggregateBytes = payload.optLong(
                    "max_aggregate_bytes",
                    fallback.maxAggregateBytes,
                ),
                chunkUpload = payload.optBoolean(
                    "chunk_upload",
                    fallback.chunkUpload,
                ),
                chunkSizeBytes = payload.optLong(
                    "chunk_size_bytes",
                    fallback.chunkSizeBytes,
                ).coerceAtLeast(256L * 1024L),
                attachmentBind = payload.optBoolean(
                    "attachment_bind",
                    fallback.attachmentBind,
                ),
            )
        }
    }
}

enum class JournalMediaTransferState {
    LOCAL,
    QUEUED,
    UPLOADING,
    PENDING,
    SYNCED,
    FAILED,
    NEEDS_ATTENTION;

    companion object {
        fun from(
            status: String,
            error: String,
            writeOffset: Long = 0L,
        ): JournalMediaTransferState {
            val detail = error.lowercase()
            if (
                status == "local" ||
                detail.contains("attachment_too_large") ||
                detail.contains("attachments are too large") ||
                detail.contains("server video limit") ||
                detail.contains("server attachment total")
            ) {
                return LOCAL
            }
            if (status == "failed") {
                return if (
                    JournalProtocol.isRetryableStoredError(error)
                ) {
                    FAILED
                } else {
                    NEEDS_ATTENTION
                }
            }
            if (status == "pending" && writeOffset > 0L) {
                return UPLOADING
            }
            return QUEUED
        }
    }
}

object JournalMediaFiles {
    fun prepare(file: OutboxFile): OutboxFile {
        val source = File(file.path)
        if (!source.isFile) return file
        val byteSize = source.length()
        val hash = if (
            file.sha256.isNotBlank() &&
            file.byteSize == byteSize
        ) {
            file.sha256
        } else {
            contentAddressSha256(file.path) ?: sha256(source)
        }
        return file.copy(byteSize = byteSize, sha256 = hash)
    }

    fun contentAddressSha256(path: String): String? {
        val marker = "/journal-media-objects/"
        val normalized = path.replace('\\', '/')
        val start = normalized.indexOf(marker)
        if (start < 0) return null
        val rest = normalized.substring(start + marker.length)
        val candidate = rest
            .split('/')
            .firstOrNull { part ->
                part.length == 64 &&
                    part.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            }
            ?.lowercase()
        return candidate
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }
    }
}

private const val MEBIBYTE = 1024L * 1024L
