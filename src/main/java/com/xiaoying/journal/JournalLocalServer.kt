package com.xiaoying.journal

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLConnection
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

data class JournalNetworkEndpoint(
    val address: String,
    val interfaceName: String,
    val kind: String,
    val label: String,
    val url: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("address", address)
        .put("interface", interfaceName)
        .put("kind", kind)
        .put("label", label)
        .put("url", url)
}


class JournalLocalServer(
    context: Context,
    val port: Int = JournalLocalServerService.PORT,
) {
    private val appContext = context.applicationContext
    private val outbox = JournalOutbox(appContext)
    private val mediaCache = JournalMediaCache(appContext)
    private val metadata = JournalLocalEntryMetadataStore(
        File(appContext.filesDir, "journal-local-entry-metadata.json"),
    )
    private val manualTaskStore = JournalManualTaskStore(
        File(appContext.filesDir, "journal-manual-tasks.json"),
    )
    private val calendarEventStore = JournalCalendarEventStore(
        File(appContext.filesDir, "journal-calendar-events.json"),
    )
    private val mcpAccessStore = JournalMcpAccessStore(
        File(appContext.filesDir, "journal-mcp-access.json"),
    )
    private val agentDraftStore = JournalAgentDraftStore(
        File(appContext.filesDir, "journal-agent-drafts.json"),
    )
    private val aiConversationStore = JournalAiConversationStore(
        File(appContext.filesDir, "journal-ai-conversations.json"),
    )
    private val agentTasks = YingTelegramDelegationStore(
        File(
            appContext.filesDir,
            "ying-runtime/telegram/delegations.json",
        ),
    )
    private val agentWorkerStatuses = YingAgentWorkerStatusStore(
        File(
            appContext.filesDir,
            "ying-runtime/telegram/workers.json",
        ),
    )

    init {
        PhoneSemanticRag.start(appContext) {
            JournalAiAccessPolicy.safePayload(localTimeline())
        }
    }

    private val mcpServer by lazy {
        JournalMcpServer(
            timelineProvider = ::localTimeline,
            calendarProvider = calendarEventStore::asJson,
            tasksProvider = {
                manualTaskStore.tasks(
                    JournalAiAccessPolicy.safePayload(localTimeline()),
                )
            },
            version = appVersion(),
            draftStore = agentDraftStore,
            conversationStore = aiConversationStore,
            semantic = PhoneSemanticRag,
            agentTasks = agentTasks,
            agentArtifactWriter = ::writeAgentArtifact,
            agentWorkerHeartbeat = {
                    agent,
                    clientId,
                    clientName,
                    arguments,
                ->
                val heartbeat = agentWorkerStatuses.heartbeat(
                    agent = agent,
                    clientId = clientId,
                    clientName = clientName,
                    state = arguments.optString("state", "online"),
                    version = arguments.optString("version"),
                    adapter = arguments.optString("adapter"),
                    endpoint = arguments.optString("endpoint"),
                    pollSeconds = arguments.optLong("pollSeconds", 0L),
                    taskId = arguments.optString("taskId"),
                    lastError = arguments.optString("lastError"),
                )
                arguments.optString("taskId")
                    .takeIf(String::isNotBlank)
                    ?.let { taskId ->
                        agentTasks.recordProgress(taskId, clientId)
                    }
                heartbeat
            },
            agentWorkerTaskPoll = { agent, clientId ->
                agentWorkerStatuses.markTaskPoll(agent, clientId)
            },
        )
    }
    private val workers = Executors.newFixedThreadPool(4)
    private val writeLocks = JournalWriteLocks()
    private val authThrottle = JournalAuthThrottle()
    private val responseOrigin = ThreadLocal<String?>()

    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null

    fun start() {
        if (running) return
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress("0.0.0.0", port))
        serverSocket = socket
        running = true
        Thread({
            while (running) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                val localAddress = client.localAddress
                val localInterface = localAddress?.let { address ->
                    runCatching {
                        NetworkInterface.getByInetAddress(address)
                    }.getOrNull()
                }
                if (
                    !JournalLocalSecurity.isAllowedLocalInterface(
                        localInterface?.name,
                        localAddress?.isLoopbackAddress == true,
                    )
                ) {
                    runCatching { client.close() }
                    continue
                }
                workers.execute { handle(client) }
            }
        }, "xiaoying-local-http").start()
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        workers.shutdownNow()
        outbox.close()
    }

    private fun handle(client: Socket) {
        responseOrigin.remove()
        client.use { socket ->
            socket.soTimeout = 180_000
            val input = BufferedInputStream(socket.getInputStream())
            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val target = parts[1]
            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isBlank()) break
                val separator = line.indexOf(':')
                if (separator > 0) {
                    headers[
                        line.substring(0, separator).trim().lowercase()
                    ] = line.substring(separator + 1).trim()
                }
            }
            val output = socket.getOutputStream()
            val remoteKey = client.inetAddress?.hostAddress ?: "unknown"
            val retryAfter = authThrottle.retryAfterSeconds(remoteKey)
            if (retryAfter > 0L) {
                writeJson(
                    output,
                    429,
                    JSONObject().put(
                        "detail",
                        "Too many failed authentication attempts",
                    ),
                    method == "HEAD",
                    retryAfterSeconds = retryAfter,
                )
                return
            }
            val origin = headers["origin"]
            if (!JournalLocalSecurity.isAllowedCorsOrigin(origin)) {
                writeJson(
                    output,
                    403,
                    JSONObject().put("detail", "Origin is not allowed"),
                    method == "HEAD",
                )
                return
            }
            responseOrigin.set(
                JournalLocalSecurity.normalizedCorsOrigin(origin),
            )
            try {
                if (method == "OPTIONS") {
                    writeEmpty(output, 204)
                    return
                }
                val uri = runCatching { java.net.URI(target) }.getOrNull()
                    ?: run {
                        writeJson(
                            output,
                            400,
                            JSONObject().put(
                                "detail",
                                "Invalid request",
                            ),
                            method == "HEAD",
                        )
                        return
                    }
                val path = uri.path.orEmpty().trimEnd('/').ifBlank { "/" }
                if (path == "/mcp") {
                    handleMcp(
                        output,
                        input,
                        headers,
                        method,
                        remoteKey,
                    )
                    return
                }
                val expected = JournalSettings.load(appContext).token
                if (
                    expected.isBlank() ||
                    headers["authorization"] != "Bearer $expected"
                ) {
                    authThrottle.recordFailure(remoteKey)
                    writeJson(
                        output,
                        401,
                        JSONObject().put("detail", "Unauthorized"),
                        method == "HEAD",
                    )
                    return
                }
                authThrottle.recordSuccess(remoteKey)
                val query = parseQuery(uri.rawQuery)
                when {
                    method == "POST" &&
                        path == "/v1/journal/entries" -> {
                        acceptJsonEntry(output, input, headers)
                    }
                    method == "POST" &&
                        path == "/v1/journal/entries/multipart" -> {
                        acceptMultipartEntry(
                            output,
                            input,
                            headers,
                        )
                    }
                    method == "PATCH" &&
                        path.startsWith("/v1/journal/entries/") -> {
                        val entryId = path
                            .removePrefix("/v1/journal/entries/")
                            .trim('/')
                        acceptEntryEdit(
                            output,
                            input,
                            headers,
                            entryId,
                        )
                    }
                    method == "DELETE" &&
                        path.startsWith("/v1/journal/entries/") -> {
                        val target = attachmentDeleteTarget(path)
                            ?: throw HttpFailure(
                                404,
                                "Journal endpoint not found",
                            )
                        deleteEntryAttachment(
                            output,
                            target.first,
                            target.second,
                        )
                    }
                    method == "GET" || method == "HEAD" -> {
                        handleRead(output, method, path, query)
                    }
                    else -> throw HttpFailure(
                        405,
                        "Method not allowed",
                    )
                }
            } catch (failure: HttpFailure) {
                writeJson(
                    output,
                    failure.status,
                    JSONObject().put("detail", failure.message),
                    false,
                )
            } catch (failure: Exception) {
                writeJson(
                    output,
                    400,
                    JSONObject().put(
                        "detail",
                        failure.message ?: "Invalid request",
                    ),
                    false,
                )
            } finally {
                responseOrigin.remove()
            }
        }
    }

    private fun handleRead(
        output: OutputStream,
        method: String,
        path: String,
        query: Map<String, String>,
    ) {
        val headOnly = method == "HEAD"
        when {
            path == "/" -> writeJson(
                output,
                200,
                JSONObject()
                    .put("name", "小樱随记手机服务")
                    .put("port", port)
                    .put("write_enabled", true)
                    .put(
                        "endpoints",
                        JSONArray()
                            .put("/v1/journal/health")
                            .put("/v1/journal/entries")
                            .put("POST /v1/journal/entries")
                            .put("POST /v1/journal/entries/multipart")
                            .put("/v1/journal/calendar")
                            .put("/v1/journal/attachments/{id}")
                            .put("/v1/journal/entries/{id}/route")
                            .put("POST /mcp"),
                    ),
                headOnly,
            )
            path == "/v1/journal/health" -> writeJson(
                output,
                200,
                healthPayload(),
                headOnly,
            )
            path == "/v1/journal/entries" -> writeJson(
                output,
                200,
                entriesPayload(query),
                headOnly,
            )
            path == "/v1/journal/calendar" -> writeJson(
                output,
                200,
                calendarPayload(),
                headOnly,
            )
            path == "/v1/journal/amap-config" -> {
                val config = runCatching {
                    JournalSettings.loadCachedAmapConfig(appContext)
                }.getOrNull()
                writeJson(
                    output,
                    200,
                    JSONObject()
                        .put("enabled", config != null)
                        .put("key", config?.second.orEmpty()),
                    headOnly,
                )
            }
            path.startsWith("/v1/journal/entries/") &&
                path.endsWith("/route") -> {
                val entryId = path
                    .removePrefix("/v1/journal/entries/")
                    .removeSuffix("/route")
                    .trim('/')
                val route = findEntry(entryId)?.optJSONObject("route")
                if (route == null) {
                    writeJson(
                        output,
                        404,
                        JSONObject().put("detail", "Route not found"),
                        headOnly,
                    )
                } else {
                    writeJson(output, 200, route, headOnly)
                }
            }
            path.startsWith("/v1/journal/attachments/") &&
                path.endsWith("/thumbnail") -> {
                val id = attachmentId(path, "/thumbnail")
                val file = mediaCache.findThumbnail(id)
                    ?: findAttachment(id)?.takeIf {
                        URLConnection.guessContentTypeFromName(it.name)
                            ?.startsWith("image/") == true
                    }
                if (file == null || !file.isFile) {
                    writeJson(
                        output,
                        404,
                        JSONObject().put("detail", "Thumbnail not found"),
                        headOnly,
                    )
                } else {
                    writeFile(output, file, "image/jpeg", headOnly)
                }
            }
            path.startsWith("/v1/journal/attachments/") -> {
                val id = attachmentId(path, "")
                val file = mediaCache.find(id)
                    ?: findAudio(id)
                    ?: findAttachment(id)
                if (file == null || !file.isFile) {
                    writeJson(
                        output,
                        404,
                        JSONObject().put("detail", "Attachment not found"),
                        headOnly,
                    )
                } else {
                    writeFile(
                        output,
                        file,
                        URLConnection.guessContentTypeFromName(
                            file.name,
                        ) ?: "application/octet-stream",
                        headOnly,
                    )
                }
            }
            else -> writeJson(
                output,
                404,
                JSONObject().put("detail", "Not found"),
                headOnly,
            )
        }
    }

    private fun handleMcp(
        output: OutputStream,
        input: InputStream,
        headers: Map<String, String>,
        method: String,
        remoteKey: String,
    ) {
        val startedAt = System.nanoTime()
        val settings = JournalSettings.load(appContext)
        val authorization = headers["authorization"].orEmpty()
        val token = authorization
            .takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substringAfter(' ')
            ?.trim()
            .orEmpty()
        val client = if (settings.mcpReadEnabled) {
            mcpAccessStore.authenticate(
                token = token,
                legacyToken = settings.mcpReadToken,
            )
        } else {
            null
        }
        if (client == null) {
            authThrottle.recordFailure(remoteKey)
            mcpAccessStore.recordAudit(
                clientId = null,
                clientName = "Unknown client",
                tool = "authentication",
                status = "unauthorized",
                detail = "Rejected MCP authorization",
                durationMs = elapsedMillis(startedAt),
            )
            writeJson(
                output,
                401,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", JSONObject.NULL)
                    .put(
                        "error",
                        JSONObject()
                            .put("code", -32001)
                            .put("message", "Unauthorized"),
                    ),
                false,
            )
            return
        }
        authThrottle.recordSuccess(remoteKey)
        if (method != "POST") {
            mcpAccessStore.recordAudit(
                clientId = client.id,
                clientName = client.name,
                tool = "transport",
                status = "error",
                detail = "MCP endpoint accepts POST",
                durationMs = elapsedMillis(startedAt),
            )
            writeJson(
                output,
                405,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", JSONObject.NULL)
                    .put(
                        "error",
                        JSONObject()
                            .put("code", -32000)
                            .put("message", "MCP endpoint accepts POST"),
                    ),
                false,
            )
            return
        }
        if (
            !headers["content-type"].orEmpty()
                .contains("application/json", ignoreCase = true)
        ) {
            mcpAccessStore.recordAudit(
                clientId = client.id,
                clientName = client.name,
                tool = "transport",
                status = "error",
                detail = "application/json is required",
                durationMs = elapsedMillis(startedAt),
            )
            writeJson(
                output,
                415,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", JSONObject.NULL)
                    .put(
                        "error",
                        JSONObject()
                            .put("code", -32600)
                            .put("message", "application/json is required"),
                    ),
                false,
            )
            return
        }
        val requestFile = readRequestBody(
            input,
            output,
            headers,
            MAX_MCP_BYTES,
        )
        val tempRoot = requestFile.parentFile
        try {
            val request = JSONObject(requestFile.readText(Charsets.UTF_8))
            val rpcMethod = request.optString("method").trim()
            val params = request.optJSONObject("params")
            val tool = if (rpcMethod == "tools/call") {
                params?.optString("name").orEmpty()
            } else {
                ""
            }
            val entryId = params
                ?.optJSONObject("arguments")
                ?.optString("entryId")
                .orEmpty()
                .ifBlank {
                    params?.optJSONObject("arguments")
                        ?.optString("draftId")
                        .orEmpty()
                }
            val denied = tool.isNotBlank() &&
                tool !in client.allowedTools
            val response = mcpServer.handle(
                request,
                client.allowedTools,
                client.id,
                client.name,
            )
            if (
                tool.isNotBlank() &&
                tool != "xiaoying_agent_heartbeat"
            ) {
                val responseError = response?.has("error") == true ||
                    response?.optJSONObject("result")
                        ?.optBoolean("isError") == true
                mcpAccessStore.recordAudit(
                    clientId = client.id,
                    clientName = client.name,
                    tool = tool,
                    entryId = entryId,
                    status = when {
                        denied -> "denied"
                        responseError -> "error"
                        else -> "ok"
                    },
                    detail = when {
                        denied -> "Tool disabled for this client"
                        responseError -> "Tool returned an error"
                        else -> "Completed"
                    },
                    durationMs = elapsedMillis(startedAt),
                )
            }
            if (response == null) {
                writeEmpty(output, 202)
            } else {
                writeJson(output, 200, response, false)
            }
        } catch (error: Exception) {
            mcpAccessStore.recordAudit(
                clientId = client.id,
                clientName = client.name,
                tool = "request",
                status = "error",
                detail = error.message ?: "Parse error",
                durationMs = elapsedMillis(startedAt),
            )
            writeJson(
                output,
                400,
                JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", JSONObject.NULL)
                    .put(
                        "error",
                        JSONObject()
                            .put("code", -32700)
                            .put("message", "Parse error"),
                    ),
                false,
            )
        } finally {
            tempRoot?.deleteRecursively()
        }
    }

    private fun elapsedMillis(startedAt: Long): Long =
        ((System.nanoTime() - startedAt) / 1_000_000L)
            .coerceAtLeast(0)

    private fun appVersion(): String = runCatching {
        appContext.packageManager.getPackageInfo(
            appContext.packageName,
            0,
        ).versionName.orEmpty().ifBlank { "unknown" }
    }.getOrDefault("unknown")

    private fun acceptJsonEntry(
        output: OutputStream,
        input: InputStream,
        headers: Map<String, String>,
    ) {
        val requestFile = readRequestBody(
            input,
            output,
            headers,
            MAX_JSON_BYTES,
        )
        val tempRoot = requestFile.parentFile
            ?: throw HttpFailure(500, "Temporary storage is unavailable")
        try {
            val metadata = JSONObject(requestFile.readText(Charsets.UTF_8))
            acceptEntry(output, metadata, emptyList())
        } finally {
            tempRoot?.deleteRecursively()
        }
    }

    private fun acceptEntryEdit(
        output: OutputStream,
        input: InputStream,
        headers: Map<String, String>,
        entryId: String,
    ) {
        val requestFile = readRequestBody(
            input,
            output,
            headers,
            MAX_JSON_BYTES,
        )
        val tempRoot = requestFile.parentFile
            ?: throw HttpFailure(500, "Temporary storage is unavailable")
        try {
            val request = JSONObject(requestFile.readText(Charsets.UTF_8))
            val body = request.optString("body").trim()
            if (body.isEmpty()) {
                throw HttpFailure(422, "Journal text is required")
            }
            val tags = normalizeTags(request.optJSONArray("tags"))
            val expectedRevision =
                request.optString("expected_revision").trim()
            writeLocks.withLock(entryId) {
                val existing = findEntry(entryId)
                    ?: throw HttpFailure(404, "Journal entry not found")
                if (
                    !entryId.startsWith("local-") &&
                    expectedRevision.isNotEmpty() &&
                    existing.optString("markdown_revision") != expectedRevision
                ) {
                    throw HttpFailure(409, "Journal revision conflict")
                }
                if (entryId.startsWith("local-")) {
                    val clientId = entryId.removePrefix("local-")
                    if (!outbox.updatePendingText(clientId, body, tags)) {
                        throw HttpFailure(409, "Journal entry is not editable")
                    }
                } else {
                    outbox.commitEditLocally(entryId, body, tags)
                    outbox.queueEdit(
                        entryId,
                        body,
                        tags,
                        expectedRevision,
                    )
                }
                val updated = findEntry(entryId)
                    ?: throw HttpFailure(404, "Journal entry not found")
                writeJson(output, 200, updated, false)
            }
        } finally {
            tempRoot?.deleteRecursively()
        }
    }

    private fun deleteEntryAttachment(
        output: OutputStream,
        entryId: String,
        attachmentId: String,
    ) {
        writeLocks.withLock(entryId) {
            val existing = findEntry(entryId)
                ?: throw HttpFailure(404, "Journal entry not found")
            val attachments = existing.optJSONArray("attachments")
                ?: JSONArray()
            val exists = (0 until attachments.length())
                .mapNotNull(attachments::optJSONObject)
                .any { it.optString("id") == attachmentId }
            if (!exists) {
                throw HttpFailure(404, "Journal attachment not found")
            }
            if (entryId.startsWith("local-")) {
                outbox.removeLocalAttachment(
                    entryId.removePrefix("local-"),
                    attachmentId,
                ) ?: throw HttpFailure(
                    409,
                    "Journal attachment could not be deleted",
                )
            } else {
                outbox.queueDelete(entryId, attachmentId)
                metadata.removeAttachments(
                    entryId,
                    existing.optString("client_entry_id"),
                    setOf(attachmentId),
                )
                mediaCache.delete(attachmentId)
                JournalSyncJobService.schedule(appContext)
            }
            val updated = findEntry(entryId)
                ?: throw HttpFailure(404, "Journal entry not found")
            appContext.sendBroadcast(
                android.content.Intent(ACTION_ENTRY_ACCEPTED)
                    .setPackage(appContext.packageName),
            )
            writeJson(output, 200, updated, false)
        }
    }

    private fun acceptMultipartEntry(
        output: OutputStream,
        input: InputStream,
        headers: Map<String, String>,
    ) {
        val boundary = JournalInboundMultipart.boundary(
            headers["content-type"].orEmpty(),
        ) ?: throw HttpFailure(
            415,
            "Expected multipart/form-data",
        )
        val requestFile = readRequestBody(
            input,
            output,
            headers,
            MAX_MULTIPART_BYTES,
        )
        val tempRoot = requestFile.parentFile
            ?: throw HttpFailure(500, "Temporary storage is unavailable")
        try {
            val parts = JournalInboundMultipart.parse(
                requestFile,
                boundary,
                tempRoot,
            )
            val metadataParts = parts.filter {
                it.fieldName == "metadata"
            }
            if (metadataParts.size != 1) {
                throw HttpFailure(422, "Exactly one metadata part is required")
            }
            val metadataFile = metadataParts.single().file
            if (metadataFile.length() > MAX_JSON_BYTES) {
                throw HttpFailure(413, "Metadata is too large")
            }
            val metadata = JSONObject(metadataFile.readText(Charsets.UTF_8))
            val files = parts.filter { it.fieldName != "metadata" }
            acceptEntry(output, metadata, files)
        } finally {
            tempRoot?.deleteRecursively()
        }
    }

    private fun acceptEntry(
        output: OutputStream,
        metadata: JSONObject,
        inboundFiles: List<JournalInboundPart>,
    ) {
        val body = metadata.optString("body")
            .ifBlank { metadata.optString("transcript") }
        if (body.length > MAX_BODY_CHARS) {
            throw HttpFailure(413, "Journal text is too large")
        }
        val requestKind = metadata.optString("kind")
            .trim()
            .lowercase()
            .takeIf { it in ENTRY_KINDS }
        val tags = normalizeTags(metadata.optJSONArray("tags"))
        val createdAt = normalizeCreatedAt(metadata.optString("created_at"))
        val requestedId = metadata.optString("client_entry_id").trim()
        if (requestedId.length > 200) {
            throw HttpFailure(422, "client_entry_id is too long")
        }
        if (
            requestedId.isNotBlank() &&
            !requestedId.matches(Regex("[A-Za-z0-9._:-]+"))
        ) {
            throw HttpFailure(422, "client_entry_id is invalid")
        }
        val clientEntryId = requestedId
            .ifBlank { UUID.randomUUID().toString() }
        val attachments = validateAttachments(inboundFiles)
        val kind = inferKind(requestKind, body, attachments)
        val accepted = writeLocks.withLock("client:$clientEntryId") {
            val existing = findEntryByClientId(clientEntryId)
            if (existing != null) {
                existing
            } else {
                val item = outbox.enqueue(
                    kind = kind,
                    body = body,
                    tags = tags,
                    files = attachments,
                    createdAt = createdAt,
                    clientEntryId = clientEntryId,
                )
                JournalProtocol.timelineItemJson(
                    item,
                    "Phone",
                    syncPending = false,
                )
                    .put("phone_local", true)
                    .put("accepted", true)
                    .put("pending_count", 0)
            }
        }
        JournalSyncJobService.schedule(appContext)
        appContext.sendBroadcast(
            android.content.Intent(ACTION_ENTRY_ACCEPTED)
                .setPackage(appContext.packageName),
        )
        writeJson(output, 201, accepted, false)
    }

    private fun readRequestBody(
        input: InputStream,
        output: OutputStream,
        headers: Map<String, String>,
        maxBytes: Long,
    ): File {
        if (
            headers["transfer-encoding"]
                ?.contains("chunked", ignoreCase = true) == true
        ) {
            throw HttpFailure(411, "Content-Length is required")
        }
        val length = headers["content-length"]?.toLongOrNull()
            ?: throw HttpFailure(411, "Content-Length is required")
        if (length <= 0L) {
            throw HttpFailure(422, "Request body is empty")
        }
        if (length > maxBytes) {
            throw HttpFailure(413, "Request body is too large")
        }
        if (
            headers["expect"]
                ?.contains("100-continue", ignoreCase = true) == true
        ) {
            output.write(
                "HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.US_ASCII),
            )
            output.flush()
        }
        val folder = File(
            appContext.cacheDir,
            "journal-ingress/${UUID.randomUUID()}",
        ).apply { mkdirs() }
        val target = File(folder, "request.bin")
        var remaining = length
        val buffer = ByteArray(64 * 1024)
        FileOutputStream(target).use { fileOutput ->
            while (remaining > 0L) {
                val read = input.read(
                    buffer,
                    0,
                    minOf(buffer.size.toLong(), remaining).toInt(),
                )
                if (read <= 0) {
                    throw HttpFailure(400, "Request body is incomplete")
                }
                fileOutput.write(buffer, 0, read)
                remaining -= read
            }
        }
        return target
    }

    private fun validateAttachments(
        inboundFiles: List<JournalInboundPart>,
    ): List<OutboxFile> {
        if (inboundFiles.size > MAX_ATTACHMENTS) {
            throw HttpFailure(413, "Too many attachments")
        }
        var aggregate = 0L
        return inboundFiles.map { part ->
            if (part.file.length() <= 0L) {
                throw HttpFailure(422, "Attachment is empty")
            }
            val limit = JournalComposerPolicy.attachmentLimitBytes(
                part.mimeType,
            )
            if (part.file.length() > limit) {
                throw HttpFailure(413, "Attachment is too large")
            }
            aggregate += part.file.length()
            if (aggregate > MAX_AGGREGATE_BYTES) {
                throw HttpFailure(413, "Attachments are too large")
            }
            OutboxFile(
                path = part.file.absolutePath,
                name = part.fileName.ifBlank { "attachment" },
                mimeType = part.mimeType.ifBlank {
                    "application/octet-stream"
                },
            )
        }
    }

    private fun inferKind(
        requested: String?,
        body: String,
        files: List<OutboxFile>,
    ): String {
        if (files.isEmpty()) return "text"
        val images = files.any { it.mimeType.startsWith("image/") }
        val audio = files.any { it.mimeType.startsWith("audio/") }
        return when {
            requested == "voice" && audio -> "voice"
            images && (
                body.isNotBlank() ||
                    files.any { !it.mimeType.startsWith("image/") }
                ) -> "mixed"
            images -> "image"
            else -> "file"
        }
    }

    private fun normalizeTags(raw: JSONArray?): List<String> {
        if (raw == null) return emptyList()
        val tags = mutableListOf<String>()
        for (index in 0 until raw.length()) {
            val tag = raw.optString(index)
                .trim()
                .removePrefix("#")
                .replace(Regex("\\s+"), " ")
                .take(40)
            if (tag.isNotBlank() && tag !in tags) tags += tag
            if (tags.size >= MAX_TAGS) break
        }
        return tags
    }

    private fun normalizeCreatedAt(raw: String): String {
        if (raw.isBlank()) return JournalProtocol.nowIso()
        return runCatching {
            Instant.parse(raw).toString()
        }.recoverCatching {
            OffsetDateTime.parse(raw).toInstant().toString()
        }.getOrElse {
            throw HttpFailure(422, "created_at is invalid")
        }
    }

    private fun findEntryByClientId(clientEntryId: String): JSONObject? {
        val items = localTimeline().optJSONArray("items") ?: return null
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("client_entry_id") == clientEntryId) {
                return JSONObject(item.toString())
                    .put("phone_local", true)
                    .put("accepted", true)
                    .put("already_exists", true)
            }
        }
        return null
    }

    private fun readAsciiLine(input: InputStream): String? {
        val bytes = java.io.ByteArrayOutputStream()
        while (bytes.size() < 16 * 1024) {
            val value = input.read()
            if (value < 0) {
                return bytes.toString(Charsets.US_ASCII.name())
                    .takeIf { it.isNotEmpty() }
            }
            if (value == 10) {
                return bytes.toString(Charsets.US_ASCII.name())
                    .trimEnd('\r')
            }
            bytes.write(value)
        }
        throw HttpFailure(400, "HTTP header line is too long")
    }

    private fun localTimeline(): JSONObject {
        val cached = outbox.cachedTimelineSnapshot()
        val pending = outbox.pendingTimelineItems(syncPending = false)
        val filtered = outbox.withoutPendingDeletes(cached)
        val edited = outbox.applyPendingEdits(filtered)
        val merged = JournalProtocol.mergePendingItems(edited, pending)
        return metadata.apply(
            JournalAttachmentIndex.withExistingCachePaths(merged) { id ->
                mediaCache.find(id)?.absolutePath
                    ?: findAudio(id)?.absolutePath
            },
        )
    }

    private fun entriesPayload(query: Map<String, String>): JSONObject {
        val all = localTimeline()
        val source = all.optJSONArray("items") ?: JSONArray()
        val date = query["date"].orEmpty()
        val search = query["q"].orEmpty().trim().lowercase()
        val afterSequence = query["after_sequence"]?.toIntOrNull() ?: 0
        val items = JSONArray()
        var nextSequence = afterSequence
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            if (date.isNotBlank() && item.optString("local_date") != date) {
                continue
            }
            val sequence = item.optInt("sequence")
            if (sequence > 0 && sequence <= afterSequence) continue
            if (search.isNotBlank()) {
                val attachments = item.optJSONArray("attachments")
                val attachmentText = buildString {
                    if (attachments != null) {
                        for (i in 0 until attachments.length()) {
                            val attachment = attachments.optJSONObject(i)
                            append(attachment?.optString("file_name").orEmpty())
                            append(' ')
                            append(attachment?.optString("mime_type").orEmpty())
                            append(' ')
                        }
                    }
                }
                val haystack = listOf(
                    item.optString("body"),
                    item.optString("transcript"),
                    item.optString("tags"),
                    item.optString("place_name"),
                    item.optString("place_address"),
                    attachmentText,
                ).joinToString(" ").lowercase()
                if (!haystack.contains(search)) continue
            }
            items.put(item)
            nextSequence = maxOf(nextSequence, sequence)
        }
        return all.put("items", items).put("next_sequence", nextSequence)
    }

    private fun calendarPayload(): JSONObject {
        val counts = linkedMapOf<String, Int>()
        val items = localTimeline().optJSONArray("items") ?: JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val date = item.optString("local_date")
            if (date.isNotBlank()) {
                counts[date] = (counts[date] ?: 0) + 1
            }
        }
        return JSONObject()
            .put(
                "dates",
                JSONArray().apply {
                    counts.forEach { (date, count) ->
                        put(
                            JSONObject()
                                .put("local_date", date)
                                .put("count", count),
                        )
                    }
                },
            )
            .put("entry_count", counts.values.sum())
    }

    private fun healthPayload(): JSONObject {
        val items = localTimeline().optJSONArray("items") ?: JSONArray()
        val attachmentIds = mutableSetOf<String>()
        for (index in 0 until items.length()) {
            val attachments = items.optJSONObject(index)
                ?.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                attachments.optJSONObject(attachmentIndex)
                    ?.optString("id")
                    ?.takeIf(String::isNotBlank)
                    ?.let(attachmentIds::add)
            }
        }
        val cached = attachmentIds.count { id ->
            mediaCache.find(id) != null || findAudio(id) != null
        }
        return JSONObject()
            .put("ok", true)
            .put("phone_server", true)
            .put("write_enabled", true)
            .put("port", port)
            .put("entry_count", items.length())
            .put("attachment_count", attachmentIds.size)
            .put("cached_attachment_count", cached)
            .put("pending_count", 0)
            .put("semantic_mode", PhoneSemanticRag.status().optString("mode"))
    }

    private fun findEntry(entryId: String): JSONObject? {
        val items = localTimeline().optJSONArray("items") ?: return null
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("id") == entryId) return item
        }
        return null
    }

    private fun findAudio(attachmentId: String): File? {
        val folder = File(appContext.filesDir, "journal-audio")
        return folder.listFiles()
            ?.filter { it.isFile }
            ?.firstOrNull {
                it.name == attachmentId ||
                    it.name.substringBeforeLast('.') == attachmentId
            }
    }

    private fun findAttachment(attachmentId: String): File? {
        val items = localTimeline().optJSONArray("items") ?: return null
        for (index in 0 until items.length()) {
            val attachments = items.optJSONObject(index)
                ?.optJSONArray("attachments")
                ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(attachmentIndex)
                    ?: continue
                if (attachment.optString("id") != attachmentId) continue
                val path = attachment.optString("local_path")
                    .ifBlank { attachment.optString("cached_path") }
                return path.takeIf(String::isNotBlank)
                    ?.let(::File)
                    ?.takeIf(File::isFile)
            }
        }
        return null
    }

    private fun attachmentId(path: String, suffix: String): String {
        var id = path.removePrefix("/v1/journal/attachments/").trim('/')
        if (suffix.isNotBlank() && id.endsWith(suffix)) {
            id = id.removeSuffix(suffix).trim('/')
        }
        return URLDecoder.decode(id, Charsets.UTF_8.name())
    }

    private fun parseQuery(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split('&').mapNotNull { part ->
            val separator = part.indexOf('=')
            if (separator < 0) return@mapNotNull null
            val key = URLDecoder.decode(
                part.substring(0, separator),
                Charsets.UTF_8.name(),
            )
            val value = URLDecoder.decode(
                part.substring(separator + 1),
                Charsets.UTF_8.name(),
            )
            key to value
        }.toMap()
    }

    private fun writeJson(
        output: OutputStream,
        status: Int,
        payload: JSONObject,
        headOnly: Boolean,
        retryAfterSeconds: Long? = null,
    ) {
        val body = payload.toString().toByteArray(Charsets.UTF_8)
        writeHeaders(
            output,
            status,
            "application/json; charset=utf-8",
            body.size.toLong(),
            retryAfterSeconds = retryAfterSeconds,
        )
        if (!headOnly) output.write(body)
        output.flush()
    }

    private fun writeAgentArtifact(
        taskId: String,
        fileName: String,
        bytes: ByteArray,
    ): String {
        val safeTask = taskId.trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(80)
            .ifBlank { "task" }
        val safeName = fileName.trim()
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
            .take(160)
            .ifBlank { "agent-result.bin" }
        val root = File(
            appContext.filesDir,
            "ying-runtime/workspace/agent-results/$safeTask",
        )
        root.mkdirs()
        val target = File(root, safeName)
        val temporary = File(root, "$safeName.upload")
        FileOutputStream(temporary).use { it.write(bytes) }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        return target.absolutePath
    }

    private fun writeFile(
        output: OutputStream,
        file: File,
        mimeType: String,
        headOnly: Boolean,
    ) {
        writeHeaders(output, 200, mimeType, file.length())
        if (!headOnly) {
            FileInputStream(file).use { input ->
                input.copyTo(output, 64 * 1024)
            }
        }
        output.flush()
    }

    private fun writeEmpty(output: OutputStream, status: Int) {
        writeHeaders(output, status, "text/plain", 0)
        output.flush()
    }

    private fun writeHeaders(
        output: OutputStream,
        status: Int,
        contentType: String,
        contentLength: Long,
        retryAfterSeconds: Long? = null,
    ) {
        val reason = when (status) {
            200 -> "OK"
            201 -> "Created"
            202 -> "Accepted"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            409 -> "Conflict"
            411 -> "Length Required"
            413 -> "Payload Too Large"
            415 -> "Unsupported Media Type"
            422 -> "Unprocessable Entity"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val headers = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: $contentLength\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n")
            if (retryAfterSeconds != null) {
                append("Retry-After: $retryAfterSeconds\r\n")
            }
            responseOrigin.get()?.let { origin ->
                append("Access-Control-Allow-Origin: $origin\r\n")
                append("Vary: Origin\r\n")
                append(
                    "Access-Control-Allow-Headers: " +
                        "Authorization, Content-Type\r\n",
                )
                append(
                    "Access-Control-Allow-Methods: " +
                        "GET, HEAD, POST, PATCH, DELETE, OPTIONS\r\n",
                )
            }
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
    }

    companion object {
        const val ACTION_ENTRY_ACCEPTED =
            "com.xiaoying.journal.PHONE_ENTRY_ACCEPTED"
        private const val MAX_JSON_BYTES = 128L * 1024
        private const val MAX_MCP_BYTES = 24L * 1024 * 1024
        private const val MAX_AGGREGATE_BYTES =
            1L * 1024 * 1024 * 1024
        private const val MAX_MULTIPART_BYTES =
            MAX_AGGREGATE_BYTES + 2L * 1024 * 1024
        private const val MAX_ATTACHMENTS = 10
        private const val MAX_BODY_CHARS = 100_000
        private const val MAX_TAGS = 20
        private val ENTRY_KINDS =
            setOf("text", "voice", "image", "file", "mixed")

        fun networkEndpoints(port: Int): List<JournalNetworkEndpoint> {
            val endpoints = mutableListOf<JournalNetworkEndpoint>()
            runCatching {
                NetworkInterface.getNetworkInterfaces().toList().forEach { ni ->
                    if (!ni.isUp || ni.isLoopback) return@forEach
                    if (isCarrierInterface(ni.name.orEmpty())) {
                        return@forEach
                    }
                    ni.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress }
                        .filter { !it.isLinkLocalAddress }
                        .forEach addressLoop@ { address ->
                            val host = address.hostAddress
                                ?: return@addressLoop
                            val kind = classifyEndpoint(
                                host,
                                ni.name,
                            )
                            val label = when (kind) {
                                "remote" -> "Remote VPN"
                                "lan" -> "LAN"
                                else -> "Network"
                            }
                            endpoints += JournalNetworkEndpoint(
                                address = host,
                                interfaceName = ni.name.orEmpty(),
                                kind = kind,
                                label = label,
                                url = "http://$host:$port/mcp",
                            )
                        }
                }
            }
            return endpoints
                .distinctBy { it.address }
                .sortedBy {
                    when {
                        it.kind == "remote" -> 0
                        it.kind == "lan" -> 1
                        else -> 2
                    }
                }
        }

        fun localAddresses(): List<String> =
            networkEndpoints(0).map { it.address }

        fun classifyEndpoint(
            host: String,
            interfaceName: String,
        ): String {
            val name = interfaceName.lowercase()
            val parts = host.split('.')
                .mapNotNull(String::toIntOrNull)
            val tailscaleRange = parts.size == 4 &&
                parts[0] == 100 &&
                parts[1] in 64..127
            if (
                tailscaleRange ||
                "tailscale" in name ||
                name.startsWith("tun") ||
                name.startsWith("wg")
            ) {
                return "remote"
            }
            val address = runCatching {
                InetAddress.getByName(host)
            }.getOrNull()
            return if (address?.isSiteLocalAddress == true) {
                "lan"
            } else {
                "network"
            }
        }

        fun isCarrierInterface(interfaceName: String): Boolean {
            val name = interfaceName.lowercase()
            return name.startsWith("rmnet") ||
                name.startsWith("ccmni") ||
                name.startsWith("wwan") ||
                name.startsWith("radio") ||
                "cellular" in name
        }

        fun attachmentDeleteTarget(path: String): Pair<String, String>? {
            val prefix = "/v1/journal/entries/"
            if (!path.startsWith(prefix)) return null
            val remainder = path.removePrefix(prefix)
            val marker = "/attachments/"
            val split = remainder.indexOf(marker)
            if (split <= 0) return null
            val entryId = remainder.substring(0, split)
            val attachmentId = remainder.substring(split + marker.length)
            if (
                entryId.isBlank() ||
                attachmentId.isBlank() ||
                entryId.contains('/') ||
                attachmentId.contains('/')
            ) {
                return null
            }
            return entryId to attachmentId
        }
    }

    private class HttpFailure(
        val status: Int,
        override val message: String,
    ) : Exception(message)
}
