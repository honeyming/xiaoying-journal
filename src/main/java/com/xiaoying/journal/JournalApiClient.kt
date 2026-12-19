package com.xiaoying.journal

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Base64
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class JournalApiClient(
    private val settings: JournalSettings,
) {
    fun timeline(date: String? = null, afterSequence: Long = 0): JSONObject {
        val dateQuery = date?.takeIf { it.isNotBlank() }
            ?.let { "&date=$it" }
            .orEmpty()
        return request(
            method = "GET",
            path = "/v1/journal/entries?after_sequence=$afterSequence$dateQuery",
            connectTimeoutMs = 4_000,
            readTimeoutMs = 12_000,
        ).also(::ensureSuccess)
    }

    fun submit(item: OutboxItem): JSONObject {
        val response = if (item.files.isEmpty()) {
            request(
                method = "POST",
                path = "/v1/journal/entries",
                contentType = "application/json; charset=utf-8",
                bodyWriter = { output ->
                    output.write(
                        JournalProtocol.entryJson(item, settings.deviceName)
                            .toString()
                            .toByteArray(Charsets.UTF_8),
                    )
                },
            )
        } else {
            submitMultipart(item)
        }
        ensureSuccess(response)
        return response
    }

    fun mediaCapabilities(): JournalMediaCapabilities {
        val response = request(
            method = "GET",
            path = "/v1/journal/capabilities",
        )
        ensureSuccess(response)
        return JournalMediaCapabilities.fromJson(response)
    }

    fun beginUpload(
        clientEntryId: String,
        file: OutboxFile,
    ): JSONObject {
        val payload = JSONObject()
            .put(
                "upload_key",
                "$clientEntryId:${file.sha256}:${file.byteSize}:" +
                    "${file.mimeType}:${file.name}",
            )
            .put("file_name", file.name)
            .put("mime_type", file.mimeType)
            .put("byte_size", file.byteSize)
            .put("sha256", file.sha256)
        val response = request(
            method = "POST",
            path = "/v1/journal/uploads",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun uploadChunk(
        uploadId: String,
        offset: Long,
        file: File,
        chunkSize: Long,
    ): JSONObject {
        val response = request(
            method = "PUT",
            path = "/v1/journal/uploads/$uploadId/chunks?offset=$offset",
            contentType = "application/octet-stream",
            bodyWriter = { output ->
                file.inputStream().buffered().use { input ->
                    input.skipFully(offset)
                    var remaining = chunkSize
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (remaining > 0L) {
                        val read = input.read(
                            buffer,
                            0,
                            minOf(remaining, buffer.size.toLong()).toInt(),
                        )
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        remaining -= read
                    }
                    if (remaining > 0L) {
                        throw IOException("Media changed during upload")
                    }
                }
            },
        )
        ensureSuccess(response)
        return response
    }

    fun finishUpload(uploadId: String): JSONObject {
        val response = request(
            method = "POST",
            path = "/v1/journal/uploads/$uploadId/finish",
        )
        ensureSuccess(response)
        return response
    }

    fun submitChunked(
        item: OutboxItem,
        uploadIds: List<String>,
    ): JSONObject {
        val payload = JSONObject()
            .put(
                "metadata",
                JournalProtocol.entryJson(item, settings.deviceName),
            )
            .put("upload_ids", JSONArray(uploadIds))
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/chunked",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun bindAttachments(
        entryId: String,
        uploads: List<Pair<String, String>>,
    ): JSONObject {
        val encodedId = URLEncoder.encode(entryId, Charsets.UTF_8.name())
        val payload = JSONObject()
            .put(
                "upload_ids",
                JSONArray().apply {
                    uploads.forEach { upload -> put(upload.first) }
                },
            )
            .put(
                "client_attachment_ids",
                JSONArray().apply {
                    uploads.forEach { upload -> put(upload.second) }
                },
            )
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/$encodedId/attachments/bind",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun editEntry(
        entryId: String,
        body: String,
        tags: List<String>,
        expectedRevision: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("body", body)
            .put("tags", JSONArray(tags))
            .put("expected_revision", expectedRevision)
        val response = request(
            method = "PATCH",
            path = "/v1/journal/entries/$entryId",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun setEntryFlags(
        entryId: String,
        favorite: Boolean,
        pinned: Boolean,
        archived: Boolean,
        expectedRevision: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("favorite", favorite)
            .put("pinned", pinned)
            .put("archived", archived)
            .put("expected_revision", expectedRevision)
        val encodedId = URLEncoder.encode(entryId, Charsets.UTF_8.name())
        val response = request(
            method = "PATCH",
            path = "/v1/journal/entries/$encodedId/flags",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun setAttachmentText(
        entryId: String,
        attachmentId: String,
        text: String,
        source: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("text", text)
            .put("source", source)
        val encodedEntry = URLEncoder.encode(
            entryId,
            Charsets.UTF_8.name(),
        )
        val encodedAttachment = URLEncoder.encode(
            attachmentId,
            Charsets.UTF_8.name(),
        )
        val response = request(
            method = "PUT",
            path = (
                "/v1/journal/entries/$encodedEntry/attachments/" +
                    "$encodedAttachment/text"
                ),
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun setEntryPrivate(
        entryId: String,
        isPrivate: Boolean,
        expectedRevision: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("is_private", isPrivate)
            .put("expected_revision", expectedRevision)
        val encodedId = URLEncoder.encode(entryId, Charsets.UTF_8.name())
        val response = request(
            method = "PATCH",
            path = "/v1/journal/entries/$encodedId/privacy",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun setEntryAiExcluded(
        entryId: String,
        aiExcluded: Boolean,
        expectedRevision: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("ai_excluded", aiExcluded)
            .put("expected_revision", expectedRevision)
        val encodedId = URLEncoder.encode(entryId, Charsets.UTF_8.name())
        val response = request(
            method = "PATCH",
            path = "/v1/journal/entries/$encodedId/ai-access",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun transcribe(audio: File): String {
        val boundary = "Xiaoying${UUID.randomUUID().toString().replace("-", "")}"
        val response = request(
            method = "POST",
            path = "/v1/journal/transcribe",
            contentType = "multipart/form-data; boundary=$boundary",
            bodyWriter = { output ->
                writeFilePart(
                    output = output,
                    boundary = boundary,
                    fieldName = "audio",
                    file = audio,
                    mimeType = "audio/wav",
                )
                output.write("--$boundary--\r\n".toByteArray())
            },
        )
        ensureSuccess(response)
        return response.optString("text", "")
    }

    fun analyzeImage(
        imageDataUrl: String,
        task: String,
        prompt: String,
        fileName: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("image_data_url", imageDataUrl)
            .put("task", task)
            .put("prompt", prompt)
            .put("file_name", fileName)
        val response = request(
            method = "POST",
            path = "/v1/journal/image-ai",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun captureStyle(url: String): JSONObject {
        val payload = JSONObject().put("url", url)
        val response = request(
            method = "POST",
            path = "/v1/journal/style-capture",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun planEditorChange(
        snapshot: JSONObject,
        command: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("snapshot", snapshot)
            .put("command", command)
        val response = request(
            method = "POST",
            path = "/v1/journal/editor/plan",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun yingStep(messagesJson: String, maxTokens: Int): JSONObject {
        val messages = JSONArray(messagesJson)
        val payload = JSONObject()
            .put("messages", messages)
            .put("max_tokens", maxTokens)
        val response = request(
            method = "POST",
            path = "/v1/journal/agent/step",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun downloadAttachment(id: String, target: File): String {
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                val connection = (
                    URL("$serverUrl/v1/journal/attachments/$id")
                        .openConnection() as HttpURLConnection
                    ).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 60_000
                    setRequestProperty("Authorization", "Bearer ${settings.token}")
                }
                try {
                    ensureSuccess(connection)
                    val mime = connection.contentType ?: "application/octet-stream"
                    target.parentFile?.mkdirs()
                    connection.inputStream.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    return mime
                } finally {
                    connection.disconnect()
                }
            } catch (exc: Exception) {
                target.delete()
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("No journal server configured")
    }

    fun deleteEntry(entryId: String): JSONObject {
        val response = try {
            request(
                method = "DELETE",
                path = "/v1/journal/entries/$entryId",
            )
        } catch (exc: JournalApiException) {
            if (exc.status == 404) {
                return JSONObject().put("success", true)
            }
            throw exc
        }
        ensureSuccess(response)
        return response
    }

    fun deleteAttachment(
        entryId: String,
        attachmentId: String,
    ): JSONObject {
        val response = try {
            request(
                method = "DELETE",
                path = "/v1/journal/entries/$entryId/attachments/$attachmentId",
            )
        } catch (exc: JournalApiException) {
            if (exc.status == 404) {
                return JSONObject().put("success", true)
            }
            throw exc
        }
        ensureSuccess(response)
        return response
    }

    fun recycleBin(): JSONObject {
        val response = request(
            method = "GET",
            path = "/v1/journal/recycle",
        )
        ensureSuccess(response)
        return response
    }

    fun restoreEntry(entryId: String): JSONObject {
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/$entryId/restore",
        )
        ensureSuccess(response)
        return response
    }

    fun memoryAsk(question: String, cloud: Boolean): JSONObject {
        val payload = JSONObject()
            .put("question", question)
            .put("limit", 8)
            .put("cloud", cloud)
        val response = request(
            method = "POST",
            path = "/v1/journal/memory/ask",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun memorySummary(
        startDate: String,
        endDate: String,
        cloud: Boolean,
    ): JSONObject {
        val payload = JSONObject()
            .put("start_date", startDate)
            .put("end_date", endDate)
            .put("cloud", cloud)
        val response = request(
            method = "POST",
            path = "/v1/journal/memory/summary",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun memoryReview(
        startDate: String,
        endDate: String,
        cloud: Boolean,
    ): JSONObject {
        val payload = JSONObject()
            .put("start_date", startDate)
            .put("end_date", endDate)
            .put("cloud", cloud)
        val response = request(
            method = "POST",
            path = "/v1/journal/memory/review",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun reviewSpeechToFile(text: String, directory: File): File {
        val payload = JSONObject().put("text", text)
        val response = request(
            method = "POST",
            path = "/v1/journal/review/tts",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        val audioPath = response.optString("audio_url").trim()
        if (audioPath.isBlank()) {
            throw IOException("Review speech URL is missing")
        }
        return downloadMediaPath(audioPath, directory)
    }

    fun createAlbumToFile(
        startDate: String,
        endDate: String,
        title: String,
        entryIds: List<String> = emptyList(),
        directory: File,
    ): File {
        val payload = JSONObject()
            .put("start_date", startDate)
            .put("end_date", endDate)
            .put("title", title)
            .put("entry_ids", JSONArray(entryIds))
        val response = request(
            method = "POST",
            path = "/v1/journal/albums",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        val downloadPath = response.optString("download_url").trim()
        if (downloadPath.isBlank()) {
            throw IOException("Album download URL is missing")
        }
        return downloadMediaPath(downloadPath, directory)
    }

    fun memoryEntities(cloud: Boolean): JSONObject {
        val response = request(
            method = "GET",
            path = "/v1/journal/memory/entities?cloud=$cloud",
        )
        ensureSuccess(response)
        return response
    }

    fun entryInsight(entryId: String, cloud: Boolean): JSONObject {
        val payload = JSONObject()
            .put("entry_id", entryId)
            .put("cloud", cloud)
        val response = request(
            method = "POST",
            path = "/v1/journal/insights/entry",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun updateEntryLocation(
        entryId: String,
        place: JSONObject,
    ): JSONObject {
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/$entryId/location",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(place.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun clearEntryLocation(entryId: String): JSONObject {
        val response = request(
            method = "DELETE",
            path = "/v1/journal/entries/$entryId/location",
        )
        ensureSuccess(response)
        return response
    }

    fun entryRoute(entryId: String): JSONObject {
        val response = request(
            method = "GET",
            path = "/v1/journal/entries/$entryId/route",
        )
        ensureSuccess(response)
        return response
    }

    fun amapConfig(): JSONObject {
        val response = request(
            method = "GET",
            path = "/v1/journal/amap-config",
        )
        ensureSuccess(response)
        return response
    }

    fun deleteRoute(entryId: String): JSONObject {
        val response = request(
            method = "DELETE",
            path = "/v1/journal/entries/$entryId/route",
        )
        ensureSuccess(response)
        return response
    }

    fun importRoute(
        entryId: String,
        gpxText: String,
        sourceRef: String,
    ): JSONObject = importRouteBytes(
        entryId,
        gpxText.toByteArray(Charsets.UTF_8),
        sourceRef,
    )

    fun importRouteBytes(
        entryId: String,
        bytes: ByteArray,
        fileName: String,
    ): JSONObject {
        val payload = JSONObject()
            .put(
                "route_base64",
                Base64.getEncoder().encodeToString(bytes),
            )
            .put("file_name", fileName)
            .put("source_ref", fileName)
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/$entryId/route",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun importZontesRoute(
        entryId: String,
        usercode: String,
        credential: String,
        rideDate: String,
    ): JSONObject {
        val payload = JSONObject()
            .put("usercode", usercode)
            .put("credential", credential)
            .put("ride_date", rideDate)
        val response = request(
            method = "POST",
            path = "/v1/journal/entries/$entryId/route/zontes",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    fun searchPlaces(query: String): JSONArray {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                val connection = (
                    URL("$serverUrl/v1/journal/place-search?q=$encoded")
                        .openConnection() as HttpURLConnection
                    ).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty(
                        "Authorization",
                        "Bearer ${settings.token}",
                    )
                }
                try {
                    ensureSuccess(connection)
                    val text = connection.inputStream
                        .bufferedReader()
                        .use { it.readText() }
                    return JSONArray(text)
                } finally {
                    connection.disconnect()
                }
            } catch (exc: Exception) {
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("Map search is unavailable")
    }

    fun staticMap(lat: Double, lon: Double): ByteArray {
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                val connection = (
                    URL(
                        "$serverUrl/v1/journal/static-map" +
                            "?lat=$lat&lon=$lon&width=720&height=420&zoom=14",
                    ).openConnection() as HttpURLConnection
                    ).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty(
                        "Authorization",
                        "Bearer ${settings.token}",
                    )
                }
                try {
                    ensureSuccess(connection)
                    return connection.inputStream
                        .use { it.readBytes() }
                } finally {
                    connection.disconnect()
                }
            } catch (exc: Exception) {
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("Map preview is unavailable")
    }

    fun attachmentThumbnail(id: String): ByteArray {
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                val connection = (
                    URL("$serverUrl/v1/journal/attachments/$id/thumbnail")
                        .openConnection() as HttpURLConnection
                    ).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty(
                        "Authorization",
                        "Bearer ${settings.token}",
                    )
                }
                try {
                    ensureSuccess(connection)
                    return connection.inputStream
                        .use { it.readBytes() }
                } finally {
                    connection.disconnect()
                }
            } catch (exc: Exception) {
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("Attachment thumbnail is unavailable")
    }

    fun journalCounsel(messages: JSONArray, cloud: Boolean): JSONObject {
        val payload = JSONObject()
            .put("messages", messages)
            .put("cloud", cloud)
        val response = request(
            method = "POST",
            path = "/v1/journal/assistant/counsel",
            contentType = "application/json; charset=utf-8",
            bodyWriter = { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            },
        )
        ensureSuccess(response)
        return response
    }

    private fun submitMultipart(item: OutboxItem): JSONObject {
        val boundary = "Xiaoying${UUID.randomUUID().toString().replace("-", "")}"
        return request(
            method = "POST",
            path = "/v1/journal/entries/multipart",
            contentType = "multipart/form-data; boundary=$boundary",
            bodyWriter = { output ->
                output.write(
                    (
                        "--$boundary\r\n" +
                            "Content-Disposition: form-data; name=\"metadata\"\r\n" +
                            "Content-Type: application/json; charset=utf-8\r\n\r\n" +
                            JournalProtocol.entryJson(item, settings.deviceName).toString() +
                            "\r\n"
                        ).toByteArray(Charsets.UTF_8),
                )
                item.files.forEach { attachment ->
                    writeFilePart(
                        output = output,
                        boundary = boundary,
                        fieldName = "files",
                        file = File(attachment.path),
                        fileName = attachment.name,
                        mimeType = attachment.mimeType,
                    )
                }
                output.write("--$boundary--\r\n".toByteArray())
            },
        )
    }

    private fun writeFilePart(
        output: BufferedOutputStream,
        boundary: String,
        fieldName: String,
        file: File,
        fileName: String = file.name,
        mimeType: String,
    ) {
        val safeName = fileName.replace("\"", "")
        output.write(
            (
                "--$boundary\r\n" +
                    "Content-Disposition: form-data; name=\"$fieldName\"; " +
                    "filename=\"$safeName\"\r\n" +
                    "Content-Type: $mimeType\r\n\r\n"
                ).toByteArray(Charsets.UTF_8),
        )
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
            }
        }
        output.write("\r\n".toByteArray())
    }

    private fun request(
        method: String,
        path: String,
        contentType: String? = null,
        bodyWriter: ((BufferedOutputStream) -> Unit)? = null,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 120_000,
    ): JSONObject {
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                return requestAt(
                    serverUrl = serverUrl,
                    method = method,
                    path = path,
                    contentType = contentType,
                    bodyWriter = bodyWriter,
                    connectTimeoutMs = connectTimeoutMs,
                    readTimeoutMs = readTimeoutMs,
                )
            } catch (exc: Exception) {
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("No journal server configured")
    }

    private fun downloadMediaPath(
        path: String,
        directory: File,
    ): File {
        val fileName = path
            .substringBefore('?')
            .substringAfterLast('/')
            .ifBlank { "review.wav" }
        val target = File(directory, fileName)
        directory.mkdirs()
        var lastFailure: Exception? = null
        for (serverUrl in settings.serverUrls) {
            try {
                val url = if (path.startsWith("http")) {
                    path
                } else {
                    "$serverUrl${if (path.startsWith('/')) path else "/$path"}"
                }
                val connection = (URL(url).openConnection() as HttpURLConnection)
                    .apply {
                        requestMethod = "GET"
                        connectTimeout = 15_000
                        readTimeout = 60_000
                        setRequestProperty(
                            "Authorization",
                            "Bearer ${settings.token}",
                        )
                    }
                try {
                    ensureSuccess(connection)
                    connection.inputStream.use { input ->
                        target.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                if (target.length() <= 44) {
                    throw IOException("Review speech audio is empty")
                }
                return target
            } catch (exc: Exception) {
                lastFailure = exc
                if (!isEndpointFailure(exc)) throw exc
            }
        }
        throw lastFailure ?: IOException("Review speech is unavailable")
    }

    private fun requestAt(
        serverUrl: String,
        method: String,
        path: String,
        contentType: String? = null,
        bodyWriter: ((BufferedOutputStream) -> Unit)? = null,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 120_000,
    ): JSONObject {
        val connection = (
            URL("$serverUrl$path").openConnection() as HttpURLConnection
            ).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Authorization", "Bearer ${settings.token}")
            if (contentType != null) {
                setRequestProperty("Content-Type", contentType)
            }
            doInput = true
            if (bodyWriter != null) {
                doOutput = true
            }
        }
        try {
            if (bodyWriter != null) {
                BufferedOutputStream(connection.outputStream).use(bodyWriter)
            }
            ensureSuccess(connection)
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun isEndpointFailure(exc: Exception): Boolean =
        exc is IOException ||
            (exc is JournalApiException && exc.status >= 500)

    private fun ensureSuccess(connection: HttpURLConnection) {
        val status = connection.responseCode
        if (status in 200..299) return
        val detail = (connection.errorStream ?: connection.inputStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        throw JournalApiException(status, detail.take(1_000))
    }

    private fun ensureSuccess(payload: JSONObject) {
        if (payload.optBoolean("success", true)) return
        throw JournalApiException(
            409,
            payload.optString("error", "journal_request_failed"),
        )
    }
}

class JournalApiException(
    val status: Int,
    val detail: String,
) : RuntimeException("HTTP $status: $detail")

private fun InputStream.skipFully(offset: Long) {
    var remaining = offset
    while (remaining > 0L) {
        val skipped = skip(remaining)
        if (skipped > 0L) {
            remaining -= skipped
            continue
        }
        if (read() < 0) {
            throw IOException("Media changed during upload")
        }
        remaining -= 1
    }
}
