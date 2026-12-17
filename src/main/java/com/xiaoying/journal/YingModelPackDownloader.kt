package com.xiaoying.journal

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.time.Instant

class YingModelDownloadCancelled :
    RuntimeException("Model pack download cancelled")

class YingModelPackDownloader(
    private val transport: YingModelDownloadTransport,
    private val stateStore: YingModelPackStateStore? = null,
) {
    fun download(
        pack: YingModelPack,
        destination: File,
        isCancelled: () -> Boolean = { false },
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File {
        require(destination.name == pack.fileName) {
            "The destination filename must match the model pack."
        }
        destination.parentFile?.mkdirs()
        val part = File(destination.path + PART_SUFFIX)
        val etagFile = File(part.path + ETAG_SUFFIX)
        var restartsRemaining = 1

        while (true) {
            if (isCancelled()) {
                updateState(pack, part, YingModelPackStatus.PAUSED)
                throw YingModelDownloadCancelled()
            }
            var offset = part.length().coerceAtLeast(0)
            if (offset > pack.sizeBytes) {
                deleteDownloadFiles(part, etagFile)
                offset = 0
            }
            val savedEtag = etagFile
                .takeIf(File::isFile)
                ?.readText()
                ?.trim()
                .orEmpty()
            updateState(
                pack,
                part,
                YingModelPackStatus.DOWNLOADING,
                savedEtag,
            )
            val response = transport.open(
                YingModelDownloadRequest(
                    url = pack.downloadUrl,
                    offset = offset,
                    etag = savedEtag,
                ),
            )
            var restart = false
            try {
                when (response.statusCode) {
                    200 -> {
                        part.delete()
                        copyBody(
                            response.body,
                            part,
                            append = false,
                            initialBytes = 0,
                            totalBytes = expectedTotal(response, pack),
                            isCancelled = isCancelled,
                            onProgress = onProgress,
                        )
                        if (response.etag.isNotBlank()) {
                            etagFile.writeText(response.etag)
                        } else {
                            etagFile.delete()
                        }
                    }
                    206 -> {
                        val responseEtag = response.etag.trim()
                        val etagChanged =
                            savedEtag.isNotBlank() &&
                                responseEtag.isNotBlank() &&
                                savedEtag != responseEtag
                        if (
                            response.contentRangeStart != offset ||
                            etagChanged
                        ) {
                            restart = true
                        } else {
                            copyBody(
                                response.body,
                                part,
                                append = true,
                                initialBytes = offset,
                                totalBytes = expectedTotal(response, pack),
                                isCancelled = isCancelled,
                                onProgress = onProgress,
                            )
                            if (responseEtag.isNotBlank()) {
                                etagFile.writeText(responseEtag)
                            }
                        }
                    }
                    416 -> {
                        if (offset == pack.sizeBytes) {
                            restart = false
                        } else {
                            restart = true
                        }
                    }
                    else -> throw IllegalStateException(
                        "Model download failed with HTTP ${response.statusCode}.",
                    )
                }
            } catch (cancelled: YingModelDownloadCancelled) {
                updateState(pack, part, YingModelPackStatus.PAUSED)
                throw cancelled
            } finally {
                response.close()
            }

            if (restart) {
                deleteDownloadFiles(part, etagFile)
                if (restartsRemaining-- <= 0) {
                    throw IllegalStateException(
                        "The model download changed and could not be resumed.",
                    )
                }
                continue
            }

            if (isCancelled()) {
                updateState(pack, part, YingModelPackStatus.PAUSED)
                throw YingModelDownloadCancelled()
            }
            try {
                updateState(pack, part, YingModelPackStatus.VERIFYING)
                verifyPack(pack, part)
                if (destination.exists()) destination.delete()
                check(part.renameTo(destination)) {
                    "Could not publish the verified model pack."
                }
                etagFile.delete()
                updateState(pack, destination, YingModelPackStatus.READY)
                return destination
            } catch (error: Throwable) {
                deleteDownloadFiles(part, etagFile)
                updateState(
                    pack,
                    destination,
                    YingModelPackStatus.FAILED,
                    error = error.message.orEmpty(),
                )
                throw error
            }
        }
    }

    private fun copyBody(
        body: java.io.InputStream,
        target: File,
        append: Boolean,
        initialBytes: Long,
        totalBytes: Long,
        isCancelled: () -> Boolean,
        onProgress: (Long, Long) -> Unit,
    ) {
        FileOutputStream(target, append).use { output ->
            val buffer = ByteArray(BUFFER_SIZE)
            var copied = initialBytes
            while (true) {
                if (isCancelled()) throw YingModelDownloadCancelled()
                val read = body.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                copied += read
                onProgress(copied, totalBytes)
            }
            output.fd.sync()
        }
    }

    private fun verifyPack(pack: YingModelPack, file: File) {
        require(file.length() == pack.sizeBytes) {
            "Downloaded model size does not match the manifest."
        }
        RandomAccessFile(file, "r").use {
            val header = ByteArray(4)
            it.readFully(header)
            require(String(header) == GGUF_MAGIC) {
                "Downloaded file is not a GGUF model."
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest()
            .joinToString("") { "%02x".format(it) }
        require(actual == pack.sha256) {
            "Downloaded model checksum does not match the manifest."
        }
    }

    private fun expectedTotal(
        response: YingModelDownloadResponse,
        pack: YingModelPack,
    ): Long = response.totalBytes
        .takeIf { it > 0 }
        ?: response.contentLength.takeIf { it > 0 }
        ?: pack.sizeBytes

    private fun updateState(
        pack: YingModelPack,
        file: File,
        status: YingModelPackStatus,
        etag: String? = null,
        error: String = "",
    ) {
        val store = stateStore ?: return
        val previous = store.get(pack.id)
        store.update(
            YingModelPackState(
                packId = pack.id,
                status = status,
                downloadedBytes = file.length().coerceAtLeast(0),
                totalBytes = pack.sizeBytes,
                etag = etag ?: previous?.etag.orEmpty(),
                error = error.take(500),
                updatedAt = Instant.now().toString(),
            ),
        )
    }

    private fun deleteDownloadFiles(part: File, etagFile: File) {
        part.delete()
        etagFile.delete()
    }

    private companion object {
        const val PART_SUFFIX = ".part"
        const val ETAG_SUFFIX = ".etag"
        const val GGUF_MAGIC = "GGUF"
        const val BUFFER_SIZE = 256 * 1024
    }
}
