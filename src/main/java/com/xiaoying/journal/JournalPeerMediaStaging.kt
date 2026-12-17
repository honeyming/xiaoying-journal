package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

data class JournalPeerStagedMedia(
    val transferId: String,
    val attachmentId: String,
    val fileName: String,
    val mimeType: String,
    val sha256: String,
    val byteSize: Long,
    val file: File,
)

class JournalPeerMediaStaging(
    private val root: File,
) {
    private val lock = Any()
    private val active = linkedMapOf<String, Transfer>()

    init {
        root.mkdirs()
    }

    fun begin(
        transferId: String,
        attachmentId: String,
        fileName: String,
        mimeType: String,
        expectedBytes: Long,
        expectedSha256: String,
    ) = synchronized(lock) {
        val safeTransferId = safeId(transferId)
        discardLocked(safeTransferId)
        require(attachmentId.isNotBlank()) {
            "Staged media requires an attachment id."
        }
        require(expectedBytes >= 0L) {
            "Staged media size is invalid."
        }
        val partial = File(root, "$safeTransferId.part")
        active[safeTransferId] = Transfer(
            transferId = safeTransferId,
            attachmentId = attachmentId.trim().take(240),
            fileName = fileName.trim().take(240)
                .ifBlank { "peer-media" },
            mimeType = mimeType.trim().take(160)
                .ifBlank { "application/octet-stream" },
            expectedBytes = expectedBytes,
            expectedSha256 = expectedSha256.trim().lowercase(),
            partial = partial,
            digest = MessageDigest.getInstance("SHA-256"),
            written = 0L,
        )
    }

    fun append(transferId: String, bytes: ByteArray) {
        require(bytes.isNotEmpty()) {
            "Media chunk is empty."
        }
        synchronized(lock) {
            val transfer = active[safeId(transferId)]
                ?: throw JournalPeerPairingException(
                    "Unknown media transfer.",
                )
            if (
                transfer.expectedBytes > 0L &&
                transfer.written + bytes.size > transfer.expectedBytes
            ) {
                discardLocked(transfer.transferId)
                throw JournalPeerPairingException(
                    "Media transfer exceeded its declared size.",
                )
            }
            FileOutputStream(transfer.partial, true).use {
                it.write(bytes)
            }
            transfer.digest.update(bytes)
            transfer.written += bytes.size
        }
    }

    fun finish(transferId: String): JournalPeerStagedMedia =
        synchronized(lock) {
            val clean = safeId(transferId)
            val transfer = active.remove(clean)
                ?: throw JournalPeerPairingException(
                    "Unknown media transfer.",
                )
            val digest = transfer.digest.digest()
                .joinToString("") { "%02x".format(it) }
            FileOutputStream(transfer.partial, true).use {
                it.fd.sync()
            }
            if (
                transfer.expectedBytes > 0L &&
                transfer.written != transfer.expectedBytes
            ) {
                transfer.partial.delete()
                throw JournalPeerPairingException(
                    "Media transfer size check failed.",
                )
            }
            if (
                transfer.expectedSha256.isNotBlank() &&
                digest != transfer.expectedSha256
            ) {
                transfer.partial.delete()
                throw JournalPeerPairingException(
                    "Media transfer hash check failed.",
                )
            }
            val target = File(
                root,
                clean + "-" + transfer.attachmentId
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .take(80) +
                    ".staged",
            )
            runCatching {
                Files.move(
                    transfer.partial.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }.getOrElse {
                Files.move(
                    transfer.partial.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            JournalPeerStagedMedia(
                transferId = clean,
                attachmentId = transfer.attachmentId,
                fileName = transfer.fileName,
                mimeType = transfer.mimeType,
                sha256 = digest,
                byteSize = transfer.written,
                file = target,
            )
        }

    fun discard(transferId: String) {
        synchronized(lock) {
            discardLocked(safeId(transferId))
        }
    }

    fun discardAll() {
        synchronized(lock) {
            active.keys.toList().forEach(::discardLocked)
            root.listFiles()
                ?.filter { it.name.endsWith(".staged") }
                ?.forEach(File::delete)
        }
    }

    private fun discardLocked(transferId: String) {
        active.remove(transferId)?.partial?.delete()
    }

    private fun safeId(value: String): String {
        val clean = value.trim()
        require(clean.matches(Regex("[A-Za-z0-9._-]{1,120}"))) {
            "Invalid media transfer id."
        }
        return clean
    }

    private data class Transfer(
        val transferId: String,
        val attachmentId: String,
        val fileName: String,
        val mimeType: String,
        val expectedBytes: Long,
        val expectedSha256: String,
        val partial: File,
        val digest: MessageDigest,
        var written: Long,
    )
}
