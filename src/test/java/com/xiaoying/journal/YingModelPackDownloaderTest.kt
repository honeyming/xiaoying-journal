package com.xiaoying.journal

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingModelPackDownloaderTest {
    @Test
    fun downloadsVerifiesAndPublishesAtomically() {
        withDirectory { root ->
            val pack = pack(CONTENT)
            val destination = File(root, pack.fileName)
            val stateStore = YingModelPackStateStore(
                File(root, "state.json"),
            )
            val downloader = YingModelPackDownloader(
                transport = fakeTransport(CONTENT, etag = "\"v1\""),
                stateStore = stateStore,
            )

            downloader.download(pack, destination)

            assertTrue(destination.isFile)
            assertFalse(File(destination.path + ".part").exists())
            assertEquals(
                YingModelPackStatus.READY,
                stateStore.get(pack.id)?.status,
            )
        }
    }

    @Test
    fun resumesAnExistingPartWithRange() {
        withDirectory { root ->
            val pack = pack(CONTENT)
            val destination = File(root, pack.fileName)
            val part = File(destination.path + ".part")
            part.writeBytes(CONTENT.copyOfRange(0, 6))
            File(part.path + ".etag").writeText("\"v1\"")
            var request: YingModelDownloadRequest? = null
            val transport = YingModelDownloadTransport {
                request = it
                response(
                    status = 206,
                    bytes = CONTENT.copyOfRange(6, CONTENT.size),
                    etag = "\"v1\"",
                    rangeStart = 6,
                    total = CONTENT.size.toLong(),
                )
            }

            YingModelPackDownloader(transport).download(pack, destination)

            assertEquals(6L, request?.offset)
            assertEquals("\"v1\"", request?.etag)
            assertTrue(destination.readBytes().contentEquals(CONTENT))
        }
    }

    @Test
    fun changedEtagRestartsFromZero() {
        withDirectory { root ->
            val pack = pack(CONTENT)
            val destination = File(root, pack.fileName)
            val part = File(destination.path + ".part")
            part.writeBytes(CONTENT.copyOfRange(0, 6))
            File(part.path + ".etag").writeText("\"v1\"")
            val offsets = mutableListOf<Long>()
            val transport = YingModelDownloadTransport { request ->
                offsets += request.offset
                if (request.offset > 0) {
                    response(
                        status = 206,
                        bytes = CONTENT.copyOfRange(6, CONTENT.size),
                        etag = "\"v2\"",
                        rangeStart = 6,
                        total = CONTENT.size.toLong(),
                    )
                } else {
                    response(
                        status = 200,
                        bytes = CONTENT,
                        etag = "\"v2\"",
                    )
                }
            }

            YingModelPackDownloader(transport).download(pack, destination)

            assertEquals(listOf(6L, 0L), offsets)
            assertTrue(destination.readBytes().contentEquals(CONTENT))
        }
    }

    @Test
    fun cancellationKeepsThePartForLaterResume() {
        withDirectory { root ->
            val pack = pack(CONTENT)
            val destination = File(root, pack.fileName)
            val cancelled = AtomicBoolean(false)
            val transport = YingModelDownloadTransport {
                response(200, CONTENT, etag = "\"v1\"")
            }

            assertThrows(YingModelDownloadCancelled::class.java) {
                YingModelPackDownloader(transport).download(
                    pack,
                    destination,
                    isCancelled = { cancelled.get() },
                    onProgress = { _, _ -> cancelled.set(true) },
                )
            }

            assertTrue(File(destination.path + ".part").isFile)
            assertFalse(destination.exists())
        }
    }

    @Test
    fun wrongHashNeverPublishesTheModel() {
        withDirectory { root ->
            val pack = pack(CONTENT).copy(sha256 = "a".repeat(64))
            val destination = File(root, pack.fileName)

            assertThrows(IllegalArgumentException::class.java) {
                YingModelPackDownloader(
                    fakeTransport(CONTENT, etag = "\"v1\""),
                ).download(pack, destination)
            }

            assertFalse(destination.exists())
            assertFalse(File(destination.path + ".part").exists())
        }
    }

    private fun fakeTransport(
        content: ByteArray,
        etag: String,
    ) = YingModelDownloadTransport { request ->
        response(
            status = 200,
            bytes = content,
            etag = etag,
        )
    }

    private fun response(
        status: Int,
        bytes: ByteArray,
        etag: String,
        rangeStart: Long? = null,
        total: Long = bytes.size.toLong(),
    ) = YingModelDownloadResponse(
        statusCode = status,
        contentLength = bytes.size.toLong(),
        totalBytes = total,
        etag = etag,
        contentRangeStart = rangeStart,
        body = ByteArrayInputStream(bytes),
        closeAction = {},
    )

    private fun pack(content: ByteArray) = YingModelPack(
        id = "test-pack",
        name = "Test Pack",
        version = "1",
        downloadUrl = "https://models.example/test.gguf",
        fileName = "test.gguf",
        sizeBytes = content.size.toLong(),
        sha256 = MessageDigest.getInstance("SHA-256")
            .digest(content)
            .joinToString("") { "%02x".format(it) },
        minRamBytes = 1,
        contextLength = 4096,
        quantization = "Q4_K_M",
        capabilities = setOf("structured_output"),
    )

    private fun withDirectory(block: (File) -> Unit) {
        val root = Files.createTempDirectory("ying-download").toFile()
        try {
            block(root)
        } finally {
            root.deleteRecursively()
        }
    }

    private companion object {
        val CONTENT = "GGUF-test-model-content".toByteArray()
    }
}
