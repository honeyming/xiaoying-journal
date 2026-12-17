package com.xiaoying.journal

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

data class YingContentRange(
    val start: Long?,
    val total: Long?,
)

class OkHttpYingModelDownloadTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) : YingModelDownloadTransport {
    override fun open(
        request: YingModelDownloadRequest,
    ): YingModelDownloadResponse {
        require(
            request.url.startsWith("https://", ignoreCase = true),
        ) { "Model downloads require HTTPS." }
        val builder = Request.Builder()
            .url(request.url)
            .header("User-Agent", USER_AGENT)
        if (request.offset > 0) {
            builder.header("Range", "bytes=${request.offset}-")
            if (request.etag.isNotBlank()) {
                builder.header("If-Range", request.etag)
            }
        }
        val response = client.newCall(builder.build()).execute()
        val range = parseContentRange(
            response.header("Content-Range").orEmpty(),
        )
        val contentLength = response.body?.contentLength() ?: -1L
        return YingModelDownloadResponse(
            statusCode = response.code,
            contentLength = contentLength,
            totalBytes = range?.total
                ?: contentLength.takeIf { it > 0 }
                ?: 0,
            etag = response.header("ETag")
                .orEmpty()
                .takeUnless { it.startsWith("W/") }
                .orEmpty(),
            contentRangeStart = range?.start,
            body = response.body?.byteStream()
                ?: ByteArray(0).inputStream(),
            closeAction = response::close,
        )
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) XiaoyingJournal"
        private val PARTIAL = Regex(
            """bytes\s+(\d+)-(\d+)/(\d+|\*)""",
            RegexOption.IGNORE_CASE,
        )
        private val UNSATISFIED = Regex(
            """bytes\s+\*/(\d+|\*)""",
            RegexOption.IGNORE_CASE,
        )

        fun parseContentRange(value: String): YingContentRange? {
            val partial = PARTIAL.matchEntire(value.trim())
            if (partial != null) {
                return YingContentRange(
                    start = partial.groupValues[1].toLongOrNull(),
                    total = partial.groupValues[3]
                        .takeUnless { it == "*" }
                        ?.toLongOrNull(),
                )
            }
            val unsatisfied = UNSATISFIED.matchEntire(value.trim())
                ?: return null
            return YingContentRange(
                start = null,
                total = unsatisfied.groupValues[1]
                    .takeUnless { it == "*" }
                    ?.toLongOrNull(),
            )
        }
    }
}
