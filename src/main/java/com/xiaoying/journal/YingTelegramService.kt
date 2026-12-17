package com.xiaoying.journal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

class YingTelegramService : Service() {
    private lateinit var credentials: YingTelegramCredentialStore
    private lateinit var state: YingTelegramStateStore
    private lateinit var delegations: YingTelegramDelegationStore
    private lateinit var controls: YingTelegramControlStore
    private lateinit var retries: YingTelegramRetryStore
    private lateinit var client: YingTelegramClient
    private val sendExecutor = Executors.newSingleThreadExecutor()
    private val stopped = AtomicBoolean(false)
    private val telegramInbox by lazy {
        File(filesDir, "ying-runtime/telegram/inbox")
    }
    private val watchdogQueued = ConcurrentHashMap.newKeySet<String>()
    private val yingWorkspaceRoot by lazy {
        File(filesDir, "ying-runtime/workspace")
    }

    @Volatile
    private var pollThread: Thread? = null

    @Volatile
    private var activeRequestId = ""

    @Volatile
    private var activeStartedAt = 0L

    @Volatile
    private var lastProgressAt = 0L

    @Volatile
    private var progressMessageId = 0L

    @Volatile
    private var activeReplyChatId = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val root = File(filesDir, "ying-runtime")
        credentials = YingTelegramCredentialStore(
            root,
            AndroidYingSecretCipher(),
        )
        state = YingTelegramStateStore(
            File(root, "telegram/state.json"),
        )
        delegations = YingTelegramDelegationStore(
            File(root, "telegram/delegations.json"),
        )
        controls = YingTelegramControlStore(
            File(root, "telegram/controls.json"),
        )
        retries = YingTelegramRetryStore(
            File(root, "telegram/retry.json"),
        )
        client = YingTelegramClient(credentials)
        cleanupStaleInbox()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            state.setEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        state.setEnabled(true)
        startForeground(NOTIFICATION_ID, notification(statusText()))
        ensurePolling()
        return START_STICKY
    }

    override fun onDestroy() {
        stopped.set(true)
        pollThread?.interrupt()
        pollThread = null
        sendExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun ensurePolling() {
        if (pollThread?.isAlive == true) return
        stopped.set(false)
        pollThread = Thread(::pollLoop, "ying-telegram-poll").apply {
            start()
        }
    }

    private fun pollLoop() {
        while (!stopped.get() && state.enabled()) {
            val active = credentials.load()
            if (active == null || active.chatId.isBlank()) {
                state.setError(
                    if (active == null) {
                        "Telegram Bot Token is not configured."
                    } else {
                        "Send /start to the bot, then link the chat."
                    },
                )
                updateNotification()
                sleepQuietly(5_000)
                continue
            }
            try {
                val poll = client.poll(
                    offset = state.offset(),
                )
                if (poll.nextOffset > state.offset()) {
                    state.setOffset(poll.nextOffset)
                }
                state.setError("")
                poll.joinedChats.forEach(::handleJoinedChat)
                val linked = credentials.load() ?: active
                poll.messages
                    .filter {
                        YingTelegramGroupPolicy.shouldProcessChat(
                            it,
                            linked.chatId,
                            linked.ownerUserId,
                        )
                    }
                    .forEach(::handleMessage)
                maybeDispatchCompletedGroup()
                maybeNotifyTaskWatchdog()
            } catch (error: Exception) {
                if (stopped.get()) break
                state.setError(
                    error.message ?: "Telegram polling failed.",
                )
                updateNotification()
                sleepQuietly(5_000)
            }
        }
    }

    private fun handleJoinedChat(chat: YingTelegramChat) {
        if (!YingTelegramGroupPolicy.isGroup(chat.chatType)) return
        if (chat.memberStatus !in setOf("member", "administrator", "creator")) {
            return
        }
        val wasLinked = credentials.load()?.chatId == chat.chatId
        state.setCandidateChat(
            chat.chatId,
            chat.chatType,
            chat.chatTitle,
        )
        credentials.updateChat(
            chat.chatId,
            chat.chatType,
            chat.chatTitle,
        )
        if (!wasLinked) {
            runCatching {
                client.sendMessage(
                    "Ying is connected to this group. Mention " +
                        "@${credentials.load()?.botUsername.orEmpty()} " +
                        "or reply to my message to send a task.",
                )
            }
        }
    }

    private fun handleMessage(message: YingTelegramMessage) {
        val replyChatId = message.chatId
        val text = message.text.trim()
        if (text.isBlank() && message.attachments.isEmpty()) return
        val active = credentials.load() ?: return
        if (
            message.senderUsername.equals(
                active.botUsername,
                ignoreCase = true,
            )
        ) {
            return
        }
        if (
            !message.senderIsBot &&
            active.ownerUserId == 0L &&
            message.senderUserId > 0L
        ) {
            credentials.bindOwner(
                message.senderUserId,
                message.senderUsername,
            )
        }
        val ownerAllowed = !message.senderIsBot &&
            credentials.isOwner(message.senderUserId)
        val isGroup = YingTelegramGroupPolicy.isGroup(message.chatType)
        if (isGroup) {
            state.setCandidateChat(
                message.chatId,
                message.chatType,
                message.chatTitle,
            )
        }
        val delegation = if (message.senderIsBot) {
            delegations.match(message)
        } else {
            null
        }
        val addressed = YingTelegramGroupPolicy.shouldHandle(
            message,
            active.botUsername,
        )
        if (!addressed && delegation == null) {
            return
        }
        if (delegations.fanInTaskMentioned(text) != null) {
            maybeDispatchCompletedGroup()
            return
        }
        if (isGroup && active.chatId != message.chatId) {
            credentials.updateChat(
                message.chatId,
                message.chatType,
                message.chatTitle,
            )
        }
        val command = text
            .substringBefore(' ')
            .substringBefore('@')
            .lowercase()
        if (command == "/start") {
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        "Ying is connected. Send a message and I will work " +
                            "on it from this phone.",
                        replyChatId,
                    )
                }
            }
            return
        }
        if (command == "/status" || command == "/help") {
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        if (command == "/status") {
                            "Ying is online on this phone. Your Telegram " +
                                "chat is owner-bound. Approval commands " +
                                "are available in Telegram. Pending " +
                                "delegated tasks: " +
                                delegations.status().optInt("pending", 0) +
                                "."
                        } else {
                            "Send text, photos, voice notes or files. " +
                                "/start checks the chat, /status checks " +
                                "Ying, /agents lists delegates, /tasks " +
                                "shows delegated tasks, /approve ID, " +
                                "/reject ID and /undo ID handle reviewed " +
                                "phone changes, /cancel stops the active " +
                                "run, /retry repeats the last request, " +
                                "and /new starts a fresh conversation. " +
                                "Say local agent or 本地助手 to queue a " +
                                "Local Agent " +
                                "desktop task directly. " +
                                "Generated files are " +
                                "returned here. Normal replies omit " +
                                "Sources unless you ask for them."
                        },
                        replyChatId,
                    )
                }
            }
            return
        }
        if (command == "/agents") {
            val message = buildString {
                appendLine("Telegram agents")
                YingTelegramAgentCatalog.list().forEach { agent ->
                    appendLine(
                        "@${agent.username} · ${agent.label} · " +
                            agent.availability,
                    )
                }
            }
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(message.trim(), replyChatId)
                }
            }
            return
        }
        if (command == "/task") {
            val taskId = text.substringAfter(' ', "").trim()
            val task = taskId
                .takeIf(String::isNotBlank)
                ?.let(delegations::find)
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        task?.let(::formatTaskDetail)
                            ?: if (taskId.isBlank()) {
                                "Usage: /task YX-XXXXXXXX"
                            } else {
                                "Task $taskId was not found."
                            },
                        replyChatId,
                    )
                }
            }
            return
        }
        if (command == "/tasks") {
            val tasks = delegations.status()
                .optJSONArray("items")
                ?: JSONArray()
            val message = if (tasks.length() == 0) {
                "No delegated tasks."
            } else {
                buildString {
                    appendLine("Delegated tasks")
                    for (index in 0 until tasks.length()) {
                        val task = tasks.optJSONObject(index) ?: continue
                        appendLine(
                            "${task.optString("taskId")} · " +
                                "@${task.optString("agent")} · " +
                                task.optString("status") +
                                if (task.optBoolean("claimOverdue")) {
                                    " · NOT CLAIMED"
                                } else if (
                                    task.optBoolean("progressOverdue")
                                ) {
                                    " · NO PROGRESS"
                                } else {
                                    ""
                                },
                        )
                    }
                }.trim()
            }
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(message, replyChatId)
                }
            }
            return
        }
        if (command == "/cancel") {
            if (!ownerAllowed) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "Only the Telegram owner can cancel a task.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            val requestId = activeRequestId
            val cancelled = requestId.isNotBlank() &&
                YingTelegramRuntime.cancel(requestId)
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        if (cancelled) {
                            "Cancelling the current Ying task."
                        } else {
                            "There is no active Ying task to cancel."
                        },
                        replyChatId,
                    )
                }
            }
            return
        }
        if (command == "/retry") {
            if (!ownerAllowed) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "Only the Telegram owner can retry a task.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            if (activeRequestId.isNotBlank()) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "Ying is still working. Use /cancel first.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            val request = retries.load()
            if (request == null) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "No recent Telegram request is available to retry.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            val missing = retryAttachmentPaths(request)
                .filterNot { File(it).isFile }
            if (missing.isNotEmpty()) {
                retries.clear()
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "The original attachment expired. Send it again " +
                                "to retry this request.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            client.sendTyping(replyChatId)
            val requestId =
                "telegram-retry-${System.currentTimeMillis()}-${UUID.randomUUID()}"
            sendExecutor.execute {
                submitRequest(
                    JSONObject(request.toString())
                        .put("telegramDelegation", JSONObject.NULL)
                        .put("telegramChatId", replyChatId)
                        .put("telegramChatType", message.chatType)
                        .put("telegramIsGroup", isGroup)
                        .put(
                            "telegramBotUsername",
                            credentials.load()?.botUsername.orEmpty(),
                        ),
                    requestId,
                    delegation = null,
                    onTerminal = {},
                )
            }
            return
        }
        YingTelegramControlCommandParser.parse(text)?.let { control ->
            if (!ownerAllowed) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "Only the Telegram owner can approve or undo " +
                                "phone changes.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            val requiredKind = if (control.action == "undo") {
                "undo"
            } else {
                "approve"
            }
            val action = control.reference
                .takeIf(String::isNotBlank)
                ?.let(controls::resolve)
                ?: controls.latest(requiredKind)
            if (action == null || action.optString("kind") != requiredKind) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            "No pending ${requiredKind} action was found.",
                            replyChatId,
                        )
                    }
                }
                return
            }
            val controlId = action.optString("id")
            val response = YingTelegramRuntime.control(
                JSONObject()
                    .put("action", control.action)
                    .put("runId", action.optString("runId"))
                    .put("callId", action.optString("callId")),
            )
            if (!response.optBoolean("ok")) {
                sendExecutor.execute {
                    runCatching {
                        client.sendMessage(
                            response.optString("error").ifBlank {
                                "The Telegram action could not be completed."
                            },
                            replyChatId,
                        )
                    }
                }
                return
            }
            controls.markStatus(
                controlId,
                when (control.action) {
                    "approve" -> "approved"
                    "reject" -> "rejected"
                    else -> "undone"
                },
            )
            val followUp = if (control.action == "approve") {
                controls.recordTerminal(
                    syntheticControlPayload(
                        action,
                        response,
                    ),
                )
            } else {
                JSONArray()
            }
            val followUpText = YingTelegramControlFormatter.format(
                followUp,
                1,
            )
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        when (control.action) {
                            "approve" -> "Applied $controlId."
                            "reject" -> "Rejected $controlId."
                            else -> "Undid $controlId."
                        } + if (followUpText.isBlank()) {
                            ""
                        } else {
                            "\n\n" + followUpText
                        },
                        replyChatId,
                    )
                }
            }
            return
        }
        val aliasRequest = YingTelegramAgentAliasRouter.route(
            message,
            ownerAllowed = ownerAllowed,
            botUsername = active.botUsername,
        )
        if (aliasRequest != null) {
            enqueueAliasTask(
                aliasRequest,
                message,
                replyChatId,
            )
            return
        }
        val sessionId = if (command == "/new") {
            "telegram-${message.chatId}-${System.currentTimeMillis()}"
        } else {
            "telegram-${message.chatId}"
        }
        var basePrompt = if (command == "/new") {
            text.substringAfter(' ', "").trim()
        } else {
            text
        }
        if (basePrompt.isBlank() && message.attachments.isNotEmpty()) {
            basePrompt = "Review the attached files and tell me what you find."
        }
        val prompt = YingTelegramGroupPolicy.promptFor(
            message.copy(text = basePrompt),
        )
        if (prompt.isBlank()) {
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        "Send a message after /new.",
                        replyChatId,
                    )
                }
            }
            return
        }
        client.sendTyping(replyChatId)
        val requestId =
            "telegram-${message.updateId}-${UUID.randomUUID()}"
        sendExecutor.execute {
            val downloaded = downloadAttachments(message)
            if (
                message.attachments.isNotEmpty() &&
                downloaded.files.length() == 0 &&
                text.isBlank()
            ) {
                client.sendMessage(
                    downloaded.errors.ifBlank {
                        "I could not download those attachments."
                    },
                    replyChatId,
                )
                return@execute
            }
            if (downloaded.errors.isNotBlank()) {
                client.sendMessage(downloaded.errors, replyChatId)
            }
            val request = JSONObject()
                .put("prompt", prompt)
                .put("page", "telegram")
                .put("source", "telegram")
                .put("sessionId", sessionId)
                .put("cloud", true)
                .put(
                    "remoteReadOnly",
                    !ownerAllowed,
                )
                .put("telegramChatId", message.chatId)
                .put("telegramChatType", message.chatType)
                .put("telegramIsGroup", isGroup)
                .put("telegramBotUsername", active.botUsername)
                .put("telegramFromBot", message.senderIsBot)
                .put(
                    "telegramAllowDelegation",
                    isGroup && ownerAllowed,
                )
                .put(
                    "telegramDelegation",
                    delegation ?: JSONObject.NULL,
                )
                .put("attachments", downloaded.files)
            saveRetry(request)
            submitRequest(
                request,
                requestId,
                delegation = delegation,
                delegatedArtifactPath = delegationArtifactPath(
                    delegation,
                ),
                onTerminal = {},
            )
        }
    }

    private fun replyToTelegram(payload: JSONObject) {
        val replyChatId = activeReplyChatId
        val rawMessage = when (payload.optString("type")) {
            "error" -> payload.optString("message")
                .ifBlank { "Ying could not complete the task." }
            "result" -> YingTelegramReplyFormatter.format(payload)
            else -> ""
        }
        val message = if (
            payload.optString("type") == "error" ||
            (
                payload.optString("type") == "result" &&
                    payload.optString("kind") == "error"
                )
        ) {
            listOf(
                rawMessage,
                if (retries.load() == null) {
                    ""
                } else {
                    "Use /retry to try the last request again."
                },
            ).filter(String::isNotBlank).joinToString("\n\n")
        } else {
            rawMessage
        }
        val createdControls = if (payload.optString("type") == "result") {
            runCatching {
                controls.recordTerminal(payload)
            }.getOrDefault(JSONArray())
        } else {
            JSONArray()
        }
        val controlText = YingTelegramControlFormatter.format(
            createdControls,
        )
        val reply = listOf(message, controlText)
            .filter(String::isNotBlank)
            .joinToString("\n\n")
        val artifacts = YingTelegramArtifactCollector.collect(
            payload,
            yingWorkspaceRoot,
        )
        if (reply.isBlank() && artifacts.isEmpty()) return
        sendExecutor.execute {
            if (reply.isNotBlank()) {
                runCatching {
                    client.sendMessage(reply, replyChatId)
                }.onFailure {
                    state.setError(
                        it.message ?: "Could not send Telegram reply.",
                    )
                    updateNotification()
                }
            }
            val failed = mutableListOf<String>()
            artifacts.forEach { file ->
                runCatching {
                    client.sendDocument(file, chatId = replyChatId)
                }.onFailure {
                    failed += file.name
                }
            }
            if (failed.isNotEmpty()) {
                runCatching {
                    client.sendMessage(
                        "Could not send: " + failed.joinToString(", "),
                        replyChatId,
                    )
                }
            }
        }
    }

    private fun enqueueAliasTask(
        request: YingTelegramAliasRequest,
        message: YingTelegramMessage,
        replyChatId: String,
    ) {
        val taskId = "YX-" + UUID.randomUUID()
            .toString()
            .take(8)
            .uppercase()
        delegations.record(
            taskId = taskId,
            agent = request.profile.username,
            chatId = message.chatId,
            permission = request.profile.permission,
            messageId = null,
            task = request.task,
            transport = "mcp",
            deliveryState = "queued",
            capability = "computer",
            routingReason = "explicit group alias",
        )
        sendExecutor.execute {
            runCatching {
                client.sendMessage(
                    "Queued for @${request.profile.username} · $taskId",
                    replyChatId,
                )
            }
        }
    }

    private fun maybeDispatchCompletedGroup() {
        if (activeRequestId.isNotBlank()) return
        val groups = delegations.completedFanInGroups()
        if (groups.length() == 0) return
        val group = groups.optJSONObject(0) ?: return
        sendExecutor.execute {
            if (activeRequestId.isNotBlank()) return@execute
            val activeCredentials = credentials.load() ?: return@execute
            val batchId = group.optString("batchId")
            val request = JSONObject()
                .put(
                    "prompt",
                    "All delegated Agent tasks in batch $batchId are " +
                        "complete. Synthesize their results into one concise " +
                        "actionable answer. Call out failures or missing " +
                        "work. Do not delegate these tasks again.\n\n" +
                        group.getJSONArray("items").toString(),
                )
                .put("page", "telegram")
                .put("source", "telegram")
                .put(
                    "sessionId",
                    "telegram-${activeCredentials.chatId}",
                )
                .put("cloud", true)
                .put("remoteReadOnly", true)
                .put("telegramChatId", activeCredentials.chatId)
                .put(
                    "telegramChatType",
                    activeCredentials.chatType,
                )
                .put(
                    "telegramIsGroup",
                    YingTelegramGroupPolicy.isGroup(
                        activeCredentials.chatType,
                    ),
                )
                .put("telegramFromBot", true)
                .put("telegramAllowDelegation", false)
                .put("telegramBotUsername", activeCredentials.botUsername)
                .put("telegramDelegation", JSONObject.NULL)
                .put("attachments", JSONArray())
            val submitted = submitRequest(
                request,
                "telegram-group-$batchId-${UUID.randomUUID()}",
                delegation = null,
                onTerminal = {},
            )
            if (submitted) {
                delegations.markGroupNotified(batchId)
            }
        }
    }

    private fun maybeNotifyTaskWatchdog() {
        val notices = delegations.pendingWatchdogNotices(4)
        for (index in 0 until notices.length()) {
            val task = notices.optJSONObject(index) ?: continue
            val taskId = task.optString("taskId")
            val watchdogState = task.optString("watchdogState")
            val key = "$taskId:$watchdogState"
            if (
                taskId.isBlank() ||
                watchdogState.isBlank() ||
                !watchdogQueued.add(key)
            ) {
                continue
            }
            val message = when (watchdogState) {
                "claim_overdue" ->
                    "Task $taskId has not been claimed by " +
                        "@${task.optString("agent")} for " +
                        "${task.optLong("waitingSeconds")}s."
                "progress_stalled" ->
                    "Task $taskId has no progress for " +
                        "${task.optLong("progressAgeSeconds")}s. " +
                        "Last checkpoint: " +
                        "${task.optInt("progressPercent")}% " +
                        task.optString("progressMessage").ifBlank {
                            "(no stage text)"
                        }
                "timed_out" ->
                    "Task $taskId timed out: " +
                        task.optString("lastFailureReason")
                            .ifBlank { "timeout" }
                "blocked" ->
                    "Task $taskId is blocked. Open Needs me to review."
                "failed" ->
                    "Task $taskId failed. Open Needs me to retry."
                else -> "Task $taskId needs attention."
            }
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(message)
                }.onSuccess {
                    delegations.markWatchdogNotified(
                        taskId,
                        watchdogState,
                    )
                    watchdogQueued.remove(key)
                }.onFailure {
                    watchdogQueued.remove(key)
                    state.setError(
                        it.message ?: "Could not send task alert.",
                    )
                }
            }
        }
    }

    private fun formatTaskDetail(task: JSONObject): String {
        val progressHistory = task.optJSONArray("progressHistory")
            ?: JSONArray()
        return buildString {
            appendLine("Task ${task.optString("taskId")}")
            appendLine(
                "@${task.optString("agent")} · " +
                    task.optString("status") +
                    " · attempt ${task.optInt("attempt", 1)}" +
                    "/${task.optInt("maxAttempts", 1)}",
            )
            val claimState = task.optString("claimState")
            if (claimState.isNotBlank()) {
                appendLine("Claim: $claimState")
            }
            if (
                task.optString("status") == "claimed" ||
                task.optInt("progressPercent") > 0
            ) {
                appendLine(
                    "Progress: ${task.optInt("progressPercent")}% " +
                        task.optString("progressMessage"),
                )
            }
            if (progressHistory.length() > 0) {
                appendLine("Checkpoints:")
                val start = maxOf(0, progressHistory.length() - 5)
                for (index in start until progressHistory.length()) {
                    val entry = progressHistory.optJSONObject(index)
                        ?: continue
                    appendLine(
                        "- ${entry.optInt("percent")}% " +
                            entry.optString("message"),
                    )
                }
            }
            val result = task.optString("result").trim()
            if (result.isNotBlank()) {
                appendLine("Result:")
                appendLine(result.take(1_500))
            }
            if (task.optBoolean("needsMe")) {
                append("Needs me: yes")
            }
        }.trim()
    }

    private fun submitRequest(
        request: JSONObject,
        requestId: String,
        delegation: JSONObject?,
        delegatedArtifactPath: String = "",
        onTerminal: () -> Unit,
    ): Boolean {
        activeReplyChatId = request.optString("telegramChatId")
            .trim()
            .ifBlank { credentials.load()?.chatId.orEmpty() }
        activeRequestId = requestId
        activeStartedAt = System.currentTimeMillis()
        lastProgressAt = 0L
        progressMessageId = 0L
        val replyChatId = activeReplyChatId
        val submitted = YingTelegramRuntime.submit(
            request.toString(),
            requestId,
        ) { payload ->
            maybeSendProgress(requestId, payload)
            replyToTelegram(payload)
            if (isTerminal(payload)) {
                clearActiveRun()
                sendDelegatedArtifact(
                    delegatedArtifactPath,
                    replyChatId,
                )
                onTerminal()
            }
        }
        if (submitted) {
            delegation?.optString("taskId")
                ?.takeIf(String::isNotBlank)
                ?.let(delegations::markAnswered)
        } else {
            clearActiveRun()
            sendExecutor.execute {
                runCatching {
                    client.sendMessage(
                        "Open 小樱随记 once so the phone-local Ying " +
                            "runtime can reconnect.",
                        replyChatId,
                    )
                }
            }
        }
        return submitted
    }

    private fun delegationArtifactPath(
        delegation: JSONObject?,
    ): String {
        val taskId = delegation?.optString("taskId").orEmpty()
        if (taskId.isBlank()) return ""
        return delegations.find(taskId)
            ?.optString("artifactPath")
            .orEmpty()
    }

    private fun sendDelegatedArtifact(
        path: String,
        chatId: String,
    ) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return
        sendExecutor.execute {
            runCatching {
                client.sendDocument(file, chatId = chatId)
            }.onFailure {
                state.setError(
                    it.message ?: "Could not send the Agent result file.",
                )
                updateNotification()
            }
        }
    }

    private fun maybeSendProgress(
        requestId: String,
        payload: JSONObject,
    ) {
        if (requestId != activeRequestId) return
        val type = payload.optString("type")
        if (type != "plan" && type != "tool") return
        val now = System.currentTimeMillis()
        if (
            now - activeStartedAt < PROGRESS_AFTER_MS ||
            now - lastProgressAt < PROGRESS_INTERVAL_MS
        ) {
            return
        }
        lastProgressAt = now
        val label = if (type == "plan") {
            "Planning the next step"
        } else {
            "Using " + payload.optString("tool")
                .replace('_', ' ')
                .ifBlank { "a phone tool" }
        }
        sendExecutor.execute {
            if (requestId != activeRequestId) return@execute
            val replyChatId = activeReplyChatId
            val messageId = progressMessageId
            if (messageId > 0L) {
                client.editMessageText(
                    messageId,
                    "Ying · $label…",
                    chatId = replyChatId,
                )
            } else {
                client.sendMessage("Ying · $label…", replyChatId)
                    ?.takeIf { it > 0L }
                    ?.let { progressMessageId = it }
            }
        }
    }

    private fun clearActiveRun() {
        val replyChatId = activeReplyChatId
        activeRequestId = ""
        lastProgressAt = 0L
        activeReplyChatId = ""
        val messageId = progressMessageId
        progressMessageId = 0L
        if (messageId > 0L) {
            sendExecutor.execute {
                client.deleteMessage(messageId, chatId = replyChatId)
            }
        }
    }

    private fun isTerminal(payload: JSONObject): Boolean =
        payload.optString("type") == "error" ||
            payload.optString("type") == "cancelled" ||
            (
                payload.optString("type") == "result" &&
                    payload.optString("kind") in setOf(
                        "final",
                        "answer",
                        "error",
                    )
                )

    private fun saveRetry(request: JSONObject) {
        val previous = retries.attachmentPaths().toSet()
        val next = retryAttachmentPaths(request).toSet()
        retries.save(request)
        (previous - next).forEach { path ->
            runCatching { File(path).delete() }
        }
    }

    private fun retryAttachmentPaths(request: JSONObject): List<String> {
        val attachments = request.optJSONArray("attachments") ?: JSONArray()
        return buildList {
            for (index in 0 until attachments.length()) {
                attachments.optJSONObject(index)
                    ?.optString("path")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun downloadAttachments(
        message: YingTelegramMessage,
    ): DownloadedTelegramAttachments {
        val files = JSONArray()
        val localFiles = mutableListOf<File>()
        val errors = mutableListOf<String>()
        var totalBytes = 0L
        message.attachments.take(MAX_INBOUND_ATTACHMENTS)
            .forEach { attachment ->
                if (
                    attachment.fileSize > 0L &&
                    totalBytes + attachment.fileSize > MAX_INBOUND_BYTES
                ) {
                    errors += "${attachment.fileName} exceeds the 50 MB " +
                        "total attachment limit."
                    return@forEach
                }
                runCatching {
                    client.downloadAttachment(
                        attachment,
                        telegramInbox,
                    )
                }.onSuccess { file ->
                    val size = file.optLong("size").coerceAtLeast(0L)
                    if (totalBytes + size > MAX_INBOUND_BYTES) {
                        File(file.optString("path")).delete()
                        errors += "${attachment.fileName} exceeds the 50 MB " +
                            "total attachment limit."
                    } else {
                        totalBytes += size
                        files.put(file)
                        file.optString("path")
                            .takeIf(String::isNotBlank)
                            ?.let(::File)
                            ?.let(localFiles::add)
                    }
                }.onFailure { error ->
                    errors += "${attachment.fileName}: " +
                        (
                            error.message
                                ?: "Telegram download failed."
                            ).replace(Regex("\\s+"), " ")
                            .take(180)
                }
            }
        return DownloadedTelegramAttachments(
            files = files,
            localFiles = localFiles,
            errors = errors.joinToString("\n").take(1_500),
        )
    }

    private fun syntheticControlPayload(
        action: JSONObject,
        response: JSONObject,
    ): JSONObject {
        val mutation = response.optJSONObject("mutation")
            ?: response.optJSONObject("result")
                ?.optJSONObject("mutation")
            ?: JSONObject()
        return JSONObject()
            .put("runId", action.optString("runId"))
            .put("sessionId", action.optString("sessionId"))
            .put(
                "result",
                JSONObject().put(
                    "staged",
                    JSONArray().put(
                        JSONObject().put("mutation", mutation),
                    ),
                ),
            )
    }

    private fun statusText(): String {
        val active = credentials.load()
        return when {
            active == null -> "Open 小樱随记 to configure Telegram"
            active.chatId.isBlank() ->
                "Send /start to the bot, then link the chat"
            else -> "@${active.botUsername.ifBlank { "Ying" }} · connected"
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification(statusText()))
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, JournalMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Ying Telegram")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Ying Telegram",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Phone-local Telegram channel for Ying"
                setShowBadge(false)
            },
        )
    }

    private fun sleepQuietly(milliseconds: Long) {
        try {
            Thread.sleep(milliseconds)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun cleanupStaleInbox() {
        val cutoff = System.currentTimeMillis() - STALE_INBOX_MS
        telegramInbox.listFiles()
            ?.filter { it.isFile && it.lastModified() < cutoff }
            ?.forEach { runCatching { it.delete() } }
    }

    companion object {
        private const val CHANNEL_ID = "ying-telegram"
        private const val NOTIFICATION_ID = 7320
        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"
        private const val MAX_INBOUND_ATTACHMENTS = 8
        private const val MAX_INBOUND_BYTES =
            50L * 1024L * 1024L
        private const val STALE_INBOX_MS =
            72L * 60L * 60L * 1_000L
        private const val PROGRESS_AFTER_MS = 5_000L
        private const val PROGRESS_INTERVAL_MS = 12_000L

        fun start(context: Context) {
            val intent = Intent(context, YingTelegramService::class.java)
                .setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, YingTelegramService::class.java))
            YingTelegramStateStore(
                File(
                    context.filesDir,
                    "ying-runtime/telegram/state.json",
                ),
            ).setEnabled(false)
        }
    }
}

private data class DownloadedTelegramAttachments(
    val files: JSONArray,
    val localFiles: List<File>,
    val errors: String,
)
