package com.xiaoying.journal

object JournalComposerPolicy {
    const val MAX_IMAGE_SELECTION = 10
    const val MAX_VIDEO_SELECTION = 10
    const val MAX_IMAGE_ATTACHMENT_BYTES = 25L * 1024L * 1024L
    const val MAX_FILE_ATTACHMENT_BYTES = 100L * 1024L * 1024L
    const val MAX_VIDEO_ATTACHMENT_BYTES = 500L * 1024L * 1024L

    fun attachmentLimitBytes(mimeType: String): Long = when {
        mimeType.startsWith("image/", ignoreCase = true) ->
            MAX_IMAGE_ATTACHMENT_BYTES
        mimeType.startsWith("video/", ignoreCase = true) ->
            MAX_VIDEO_ATTACHMENT_BYTES
        else -> MAX_FILE_ATTACHMENT_BYTES
    }

    fun attachmentRejection(
        mimeType: String,
        bytes: Long,
    ): String? {
        if (bytes <= attachmentLimitBytes(mimeType)) return null
        val actualMb = (bytes + MEBIBYTE - 1L) / MEBIBYTE
        val limitMb = attachmentLimitBytes(mimeType) / MEBIBYTE
        return when {
            mimeType.startsWith("image/", ignoreCase = true) ->
                "Image is $actualMb MB; the limit is $limitMb MB."
            mimeType.startsWith("video/", ignoreCase = true) ->
                "Video is $actualMb MB; the limit is $limitMb MB."
            else ->
                "File is $actualMb MB; the limit is $limitMb MB."
        }
    }

    fun stageFiles(
        existing: List<OutboxFile>,
        incoming: List<OutboxFile>,
    ): List<OutboxFile> {
        val paths = mutableSetOf<String>()
        val hashes = mutableSetOf<String>()
        return buildList {
            (existing + incoming).forEach { file ->
                val path = runCatching {
                    java.io.File(file.path).absoluteFile.normalize().path
                }.getOrDefault(file.path)
                val hash = file.sha256.trim().ifBlank {
                    JournalMediaFiles.contentAddressSha256(file.path).orEmpty()
                }
                if (
                    path in paths ||
                    (hash.isNotEmpty() && hash in hashes)
                ) {
                    return@forEach
                }
                paths += path
                if (hash.isNotEmpty()) hashes += hash
                add(file)
            }
        }
    }

    fun entryKind(
        body: String,
        files: List<OutboxFile>,
    ): String = when {
        files.any {
            it.mimeType.startsWith("audio/") && it.name == "voice.wav"
        } -> "voice"
        files.any { it.mimeType.startsWith("image/") } &&
            body.isNotBlank() -> "mixed"
        files.any { it.mimeType.startsWith("image/") } -> "image"
        files.isNotEmpty() -> "file"
        else -> "text"
    }

    private const val MEBIBYTE = 1024L * 1024L
}
