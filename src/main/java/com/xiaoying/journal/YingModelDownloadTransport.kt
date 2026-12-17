package com.xiaoying.journal

import java.io.Closeable
import java.io.InputStream

data class YingModelDownloadRequest(
    val url: String,
    val offset: Long,
    val etag: String,
)

class YingModelDownloadResponse(
    val statusCode: Int,
    val contentLength: Long,
    val totalBytes: Long,
    val etag: String,
    val contentRangeStart: Long?,
    val body: InputStream,
    private val closeAction: () -> Unit,
) : Closeable {
    override fun close() {
        runCatching { body.close() }
        closeAction()
    }
}

fun interface YingModelDownloadTransport {
    fun open(request: YingModelDownloadRequest): YingModelDownloadResponse
}
