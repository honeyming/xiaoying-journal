package com.xiaoying.journal

import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject

class YingCoordinator(
    private val sessionStore: YingRunStore,
    private val contextAssembler: YingContextAssembler,
    private val localSkillRunner: YingLocalSkillRunner? = null,
    private val readTools: YingLocalReadTools,
    private val agentDraftStore: JournalAgentDraftStore? = null,
    private val webTools: YingWebTools? = null,
    private val workspaceTools: YingWorkspaceTools? = null,
    private val documentTools: YingDocumentTools? = null,
    private val skillStore: YingSkillStore? = null,
    private val knowledgeStore: YingKnowledgeStore? = null,
    private val extensionTools: YingExtensionTools? = null,
    private val personalContextStore: YingPersonalContextStore? = null,
    private val ima: YingImaClient? = null,
    private val telegramTools: YingTelegramTools? = null,
    private val styleReferenceCapture:
        ((JSONObject) -> JSONObject)? = null,
    private val settingsProvider: () -> JournalSettings,
    private val executor: ExecutorService,
    private val toolScheduler: YingToolScheduler? = null,
    private val backgroundStore: YingBackgroundTaskStore? = null,
    private val localModel: YingLocalModel? = null,
    private val generationSlot: YingGenerationSlot = YingGenerationSlot(),
    private val onRunStarted: () -> Unit = {},
    private val onRunFinished: () -> Unit = {},
    private val eventSink: (String, JSONObject) -> Unit,
    private val localAsk: ((String) -> JSONObject)? = null,
    private val routerFactory:
        ((JournalSettings) -> YingProviderRouter)? = null,
) {
    private data class ActiveRun(
        val sessionId: String,
        val runId: String,
    )

    private val activeRuns = ConcurrentHashMap<String, ActiveRun>()
    private val activeRequestIds = ConcurrentHashMap.newKeySet<String>()
    private val activeRunCount = AtomicInteger()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val phoneZone = ZoneId.of("Asia/Shanghai")

    private companion object {
        const val MAX_DEPENDENT_TASKS_PER_RELEASE = 4
        val DIRECT_LOCAL_INSTALL_ACTIONS = setOf(
            "skill_install_catalog",
            "skill_install_github",
        )
        val STYLE_CAPTURE_ACTIONS = setOf(
            "capture_web_style",
            "capture_style_reference",
        )
    }

    fun start(requestJson: String, requestId: String) {
        if (requestId.isBlank()) return
        val canonicalRequestId = runCatching {
            backgroundStore?.enqueue(requestId, requestJson)
                ?: requestId
        }.getOrElse { error ->
            emitError(
                requestId,
                error.message ?: "Could not queue Ying task.",
            )
            return
        }
        if (canonicalRequestId != requestId) {
            emitError(
                requestId,
                "This task is already queued as $canonicalRequestId.",
            )
            return
        }
        val queuedTask = backgroundStore?.get(requestId)
        if (queuedTask?.optString("status") == "blocked") {
            emit(
                requestId,
                JSONObject()
                    .put("type", "checkpoint")
                    .put(
                        "message",
                        queuedTask.optString("progress")
                            .ifBlank { "Waiting for dependent tasks." },
                    )
                    .put("requestId", requestId),
            )
            return
        }
        if (!activeRequestIds.add(requestId)) return
        beginRun()
        try {
            executor.execute {
            var sessionId = ""
            var runId = ""
            try {
                if (cancelled.remove(requestId)) {
                    backgroundStore?.cancel(requestId)
                    emitCancelled(requestId)
                    return@execute
                }
                val request = runCatching { JSONObject(requestJson) }
                    .getOrElse {
                        emitError(requestId, "Invalid Ying request.")
                        return@execute
                    }
                val remoteReadOnly = request.optBoolean(
                    "remoteReadOnly",
                    false,
                )
                val insightMode =
                    request.optString("taskMode") ==
                        YingInsightContext.TASK_MODE
                val readOnlyRun = remoteReadOnly || insightMode
                val prompt = request.optString("prompt").trim()
                val displayPrompt = YingRequestDisplay.sanitize(
                    request.optString("displayPrompt").trim()
                        .ifBlank { prompt },
                )
                if (prompt.isBlank()) {
                    backgroundStore?.fail(requestId, "Prompt is required.")
                    emitError(requestId, "Describe what Ying should do.")
                    return@execute
                }
                val requestedSkillIds = buildSet {
                    val requested = request.optJSONArray("skillIds")
                        ?: JSONArray()
                    for (index in 0 until requested.length()) {
                        requested.optString(index)
                            .trim()
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
                val experienceTaskTypes =
                    YingExperienceTaskClassifier.classify(
                        prompt,
                        request.optString("page"),
                        requestedSkillIds,
                    )
                backgroundStore?.markRunning(
                    requestId,
                    displayPrompt.take(120),
                )
                val requestedSessionId =
                    request.optString("sessionId").trim()
                sessionId = sessionStore.openSession(
                    requestedSessionId,
                    displayPrompt.take(80),
                    request.optString("entryId"),
                )
                request.put("sessionId", sessionId)
                val context = runCatching {
                    contextAssembler.assemble(
                        JSONObject(request.toString())
                            .put("request", prompt),
                    )
                }
                    .getOrElse {
                        emitError(
                            requestId,
                            safeMessage(
                                it,
                                "Could not read journal context.",
                            ),
                        )
                        return@execute
                    }
                val retrievalQuery = if (insightMode) {
                    ""
                } else {
                    context.optString("retrievalQuery")
                        .trim()
                        .ifBlank { prompt }
                }
                runCatching {
                    sessionStore.recoveryState(sessionId)
                }.getOrNull()
                    ?.takeIf { it.length() > 0 }
                    ?.let { context.put("recoveryState", it) }
                val postScoped =
                    request.optString("postScope") == "current-post"
                val personalContext =
                    personalContextStore?.contextFor(
                        if (postScoped || insightMode) "" else retrievalQuery,
                        experienceTaskTypes,
                    )
                if (personalContext != null) {
                    context.put("personalContext", personalContext)
                }
                if (readOnlyRun) {
                    context.put(
                        "remotePolicy",
                        JSONObject()
                            .put("channel", request.optString("source"))
                            .put("readOnly", true)
                            .put(
                                "message",
                                if (insightMode) {
                                    "Journal Insight runs are read-only. " +
                                        "Do not modify notes, templates, " +
                                        "settings, tasks, calendar, skills, " +
                                        "MCP, or external services."
                                } else {
                                    "Remote channel sessions cannot change " +
                                        "notes, files, settings, tasks, " +
                                        "calendar, skills, MCP, or external " +
                                        "services."
                                },
                            ),
                    )
                }
                val telegramChatId =
                    request.optString("telegramChatId").trim()
                if (telegramChatId.isNotBlank()) {
                    context.put(
                        "telegram",
                        JSONObject()
                            .put("chatId", telegramChatId)
                            .put(
                                "chatType",
                                request.optString("telegramChatType"),
                            )
                            .put(
                                "isGroup",
                                request.optBoolean(
                                    "telegramIsGroup",
                                    false,
                                ),
                            )
                            .put(
                                "botUsername",
                                request.optString(
                                    "telegramBotUsername",
                                ),
                            )
                            .put(
                                "fromBot",
                                request.optBoolean(
                                    "telegramFromBot",
                                    false,
                                ),
                            )
                            .put(
                                "allowDelegation",
                                request.optBoolean(
                                    "telegramAllowDelegation",
                                    !request.optBoolean(
                                        "telegramFromBot",
                                        false,
                                    ),
                                ),
                            )
                            .put(
                                "agents",
                                YingTelegramAgentCatalog.asJson(),
                            ),
                    )
                }
                val projectId = request.optString(
                    "projectId",
                    YingKnowledgeStore.DEFAULT_COLLECTION_ID,
                ).ifBlank { YingKnowledgeStore.DEFAULT_COLLECTION_ID }
                knowledgeStore?.let { store ->
                    runCatching {
                        context.put(
                            "projectContext",
                            store.projectContext(projectId)
                                .put("id", projectId),
                        )
                        if (!postScoped && !insightMode) {
                            val result = store.search(
                                retrievalQuery,
                                limit = 5,
                                collectionId = projectId,
                            )
                            if (
                                (result.optJSONArray("citations")
                                    ?.length() ?: 0) > 0
                            ) {
                                context.put(
                                    "knowledgeContext",
                                    result.put("scope", "auto"),
                                )
                            }
                        }
                    }
                }
                val activeIma = ima
                if (!postScoped && !insightMode && activeIma != null) {
                    val recalled = runCatching {
                        activeIma.autoRecall(
                            retrievalQuery,
                            maxResults = 6,
                        )
                    }.getOrNull()
                    if (
                        recalled != null &&
                        (
                            recalled.optJSONArray("citations")
                                ?.length() ?: 0
                            ) > 0
                    ) {
                        context.put(
                            "imaContext",
                            recalled,
                        )
                    }
                }
                runId = sessionStore.startRun(
                    sessionId,
                    displayPrompt,
                    context.toString(),
                )
                activeRuns[requestId] = ActiveRun(sessionId, runId)
                if (cancelled.remove(requestId)) {
                    finishCancelled(sessionId, runId)
                    emitCancelled(requestId, sessionId, runId)
                    return@execute
                }
                emit(
                    requestId,
                    JSONObject()
                        .put("type", "started")
                        .put("sessionId", sessionId)
                        .put("runId", runId),
                )

                val localAction = YingLocalActionPlanner.plan(
                    request,
                    context,
                )
                if (
                    localAction != null &&
                    localAction.tool in DIRECT_LOCAL_INSTALL_ACTIONS &&
                    extensionTools != null
                ) {
                    val installed = extensionTools.execute(
                        YingValidatedToolCall(
                            YingToolCall(
                                "local-${localAction.tool}",
                                localAction.tool,
                                localAction.arguments,
                            ),
                            localAction.effect,
                        ),
                        runId,
                    )
                    runCatching {
                        sessionStore.appendToolEvent(
                            runId,
                            localAction.tool,
                            localAction.effect.name,
                            localAction.arguments.toString(),
                            installed.toString(),
                        )
                    }
                    val title = installed.optString("title")
                    val message = title
                        .takeIf(String::isNotBlank)
                        ?.let { "Installed $it." }
                        ?: localAction.message
                    val result = JSONObject()
                        .put("type", "result")
                        .put("sessionId", sessionId)
                        .put("runId", runId)
                        .put("kind", "final")
                        .put("message", message)
                        .put("citations", JSONArray())
                        .put("contextCitations", JSONArray())
                        .put(
                            "result",
                            JSONObject().put("installed", installed),
                        )
                        .put("rounds", 0)
                        .put("provider", "local-command")
                    sessionStore.finishRun(
                        runId,
                        "final",
                        JSONObject()
                            .put("message", message)
                            .put("result", result.getJSONObject("result"))
                            .toString(),
                    )
                    emit(
                        requestId,
                        JSONObject()
                            .put("type", "plan")
                            .put("message", localAction.message)
                            .put("purpose", "Install a Skill"),
                    )
                    emit(requestId, result)
                    backgroundStore?.complete(
                        requestId,
                        result.toString(),
                        provider = "local-command",
                        rounds = 0,
                    )
                    return@execute
                }
                if (
                    localAction != null &&
                    localAction.effect == YingToolEffect.READ
                ) {
                    val validated = YingValidatedToolCall(
                        YingToolCall(
                            "local-${localAction.tool}",
                            localAction.tool,
                            localAction.arguments,
                        ),
                        YingToolEffect.READ,
                    )
                    val readResult = readTools.execute(validated, context)
                    sessionStore.appendToolEvent(
                        runId,
                        localAction.tool,
                        YingToolEffect.READ.name,
                        localAction.arguments.toString(),
                        readResult.toString(),
                    )
                    val message = YingLocalReadFormatter.format(
                        localAction.tool,
                        readResult,
                    )
                    val result = JSONObject()
                        .put("type", "result")
                        .put("sessionId", sessionId)
                        .put("runId", runId)
                        .put("kind", "answer")
                        .put("message", message)
                        .put("citations", JSONArray())
                        .put(
                            "contextCitations",
                            readResult.optJSONArray("citations")
                                ?: JSONArray(),
                        )
                        .put("result", readResult)
                        .put("rounds", 0)
                        .put("provider", "local-tool")
                    sessionStore.finishRun(
                        runId,
                        "answer",
                        JSONObject()
                            .put("message", message)
                            .put("result", readResult)
                            .toString(),
                    )
                    emit(
                        requestId,
                        JSONObject()
                            .put("type", "plan")
                            .put("message", localAction.message)
                            .put("purpose", "Read saved phone data"),
                    )
                    emit(
                        requestId,
                        JSONObject()
                            .put("type", "tool")
                            .put("sessionId", sessionId)
                            .put("runId", runId)
                            .put("callId", validated.call.id)
                            .put("tool", localAction.tool)
                            .put("effect", YingToolEffect.READ.name)
                            .put("result", readResult),
                    )
                    emit(requestId, result)
                    backgroundStore?.complete(
                        requestId,
                        result.toString(),
                        provider = "local-tool",
                        rounds = 0,
                    )
                    return@execute
                }
                if (localAction != null) {
                    val localValidated = YingValidatedToolCall(
                        YingToolCall(
                            "local-${localAction.tool}",
                            localAction.tool,
                            localAction.arguments,
                        ),
                        localAction.effect,
                    )
                    val stagedAction = when {
                        localAction.tool in STYLE_CAPTURE_ACTIONS ->
                            executeStyleReference(
                                localValidated,
                                runId,
                            )
                        localAction.tool == "stage_new_note" ->
                            createLocalDraft(localValidated, runId)
                        else -> JSONObject()
                            .put("staged", true)
                            .put("tool", localAction.tool)
                            .put("effect", localAction.effect.name)
                            .put(
                                "arguments",
                                JSONObject(
                                    localAction.arguments.toString(),
                                ),
                            )
                    }
                    runCatching {
                        sessionStore.appendToolEvent(
                            runId,
                            localAction.tool,
                            localAction.effect.name,
                            localAction.arguments.toString(),
                            stagedAction.toString(),
                        )
                    }
                    val decoratedAction =
                        YingMutationContract.decorate(
                            localValidated,
                            stagedAction,
                        )
                    val staged = JSONArray().put(decoratedAction)
                    val localResult = JSONObject().put("staged", staged)
                    localAction.arguments.optJSONObject("plan")?.let {
                        localResult.put("plan", it)
                    }
                    val result = JSONObject()
                        .put("type", "result")
                        .put("sessionId", sessionId)
                        .put("runId", runId)
                        .put("kind", "final")
                        .put("message", localAction.message)
                        .put("citations", JSONArray())
                        .put("contextCitations", JSONArray())
                        .put(
                            "result",
                            localResult,
                        )
                        .put("rounds", 0)
                        .put("provider", "local-command")
                    sessionStore.finishRun(
                        runId,
                        "final",
                        JSONObject()
                            .put("message", localAction.message)
                            .put("citations", JSONArray())
                            .put(
                                "result",
                                result.optJSONObject("result"),
                            )
                            .toString(),
                    )
                    emit(
                        requestId,
                        JSONObject()
                            .put("type", "plan")
                            .put(
                                "message",
                                "Local action: ${localAction.tool}",
                            )
                            .put("purpose", "Deterministic phone action"),
                    )
                    emit(requestId, result)
                    backgroundStore?.complete(
                        requestId,
                        result.toString(),
                        provider = "local-command",
                        rounds = 0,
                    )
                    return@execute
                }

                val settings = settingsProvider()
                if (!settings.aiEnabled) {
                    val message = "AI features are off."
                    sessionStore.finishRun(
                        runId,
                        "blocked",
                        JSONObject().put("message", message).toString(),
                    )
                    emitError(
                        requestId,
                        message,
                        sessionId,
                        runId,
                    )
                    return@execute
                }

                val editorModelWork =
                    request.optBoolean("oneClickLayout", false) ||
                        request.optBoolean("fullPolish", false) ||
                        request.optBoolean("autoRelayout", false)
                val localSkillAnswer = if (editorModelWork) {
                    null
                } else {
                    localSkillRunner?.run(
                        requestedSkillIds,
                        prompt,
                        context,
                    )
                }
                if (localSkillAnswer != null) {
                    val staged = JSONArray()
                    localSkillAnswer.draft?.let { draft ->
                        agentDraftStore?.let { store ->
                            val localDraft = store.createNew(
                                clientId = "ying",
                                clientName = "Ying",
                                title = draft.title,
                                contentMarkdown = draft.body,
                                tags = draft.tags,
                                localDate = LocalDate.now(phoneZone)
                                    .toString(),
                                idempotencyKey =
                                    "ying:$runId:${localSkillAnswer.skillId}",
                            )
                            staged.put(
                                JSONObject()
                                    .put("tool", "stage_new_note")
                                    .put("effect", "NOTE_MUTATION")
                                    .put("staged", true)
                                    .put("created", true)
                                    .put("draftId", localDraft.id)
                                    .put("kind", localDraft.kind)
                                    .put("status", localDraft.status)
                                    .put("title", localDraft.title)
                                    .put(
                                        "localDate",
                                        localDraft.localDate,
                                    )
                                    .put("storage", "phone")
                                    .put(
                                        "message",
                                        "Saved in Local drafts on this phone.",
                                    )
                                    .put(
                                        "arguments",
                                        JSONObject()
                                            .put("title", draft.title)
                                            .put("body", draft.body)
                                            .put(
                                                "tags",
                                                JSONArray(draft.tags),
                                            ),
                                    ),
                            )
                        }
                    }
                    val citationIds = JSONArray()
                    for (
                        index in
                        0 until localSkillAnswer.citations.length()
                    ) {
                        localSkillAnswer.citations.optJSONObject(index)
                            ?.optString("id")
                            ?.takeIf(String::isNotBlank)
                            ?.let(citationIds::put)
                    }
                    val result = JSONObject()
                        .put("type", "result")
                        .put("sessionId", sessionId)
                        .put("runId", runId)
                        .put("kind", "answer")
                        .put("message", localSkillAnswer.message)
                        .put("citations", citationIds)
                        .put(
                            "contextCitations",
                            localSkillAnswer.citations,
                        )
                        .put(
                            "result",
                            JSONObject().put(
                                "mode",
                                "local-skill",
                            ).put("staged", staged),
                        )
                        .put("rounds", 0)
                        .put("provider", "local-skill")
                    sessionStore.finishRun(
                        runId,
                        "answer",
                        JSONObject()
                            .put("message", localSkillAnswer.message)
                            .put("citations", citationIds)
                            .put("mode", "local-skill")
                            .toString(),
                    )
                    emit(
                        requestId,
                        JSONObject()
                            .put("type", "plan")
                            .put(
                                "message",
                                "Using ${localSkillAnswer.skillId} on this phone",
                            )
                            .put("purpose", "Read local evidence"),
                    )
                    emit(requestId, result)
                    backgroundStore?.complete(
                        requestId,
                        result.toString(),
                        provider = "local-skill",
                        rounds = 0,
                    )
                    return@execute
                }

                val enabledSkills = YingSkillPolicy.scope(
                    skillStore?.enabled().orEmpty(),
                    requestedSkillIds,
                )
                require(
                    requestedSkillIds.isEmpty() ||
                        enabledSkills.isNotEmpty(),
                ) {
                    "The selected Skill is unavailable or disabled."
                }
                val cloudRequested = request.optBoolean("cloud", false)
                if (!cloudRequested) {
                    if (localAsk != null) {
                        val local = localAsk.invoke(prompt)
                        runCatching {
                            sessionStore.appendToolEvent(
                                runId,
                                "local_memory_ask",
                                "READ",
                                JSONObject()
                                    .put("prompt", prompt)
                                    .toString(),
                                local.toString(),
                            )
                        }
                        val answer = local.optString("answer")
                            .ifBlank {
                                local.optString("summary")
                                    .ifBlank {
                                        "随记里没有找到可引用的相关内容。"
                                    }
                            }
                        val normalized = normalizeLocalCitations(
                            local.optJSONArray("citations") ?: JSONArray(),
                        )
                        val citationIds = JSONArray()
                        for (index in 0 until normalized.length()) {
                            normalized.optJSONObject(index)
                                ?.optString("id")
                                ?.takeIf(String::isNotBlank)
                                ?.let(citationIds::put)
                        }
                        val result = JSONObject()
                            .put("type", "result")
                            .put("sessionId", sessionId)
                            .put("runId", runId)
                            .put("kind", "answer")
                            .put("message", answer)
                            .put("citations", citationIds)
                            .put("contextCitations", normalized)
                            .put("result", JSONObject.NULL)
                            .put("rounds", 0)
                            .put("provider", "local")
                        sessionStore.finishRun(
                            runId,
                            "answer",
                            JSONObject()
                                .put("message", answer)
                                .put("citations", citationIds)
                                .put("mode", "local")
                                .toString(),
                        )
                        emit(requestId, result)
                        backgroundStore?.complete(
                            requestId,
                            result.toString(),
                            provider = "local",
                            rounds = 0,
                        )
                        return@execute
                    }
                    val message =
                        "Online AI is off. This request needs the online " +
                            "model; local journal reading remains available."
                    sessionStore.finishRun(
                        runId,
                        "blocked",
                        JSONObject().put("message", message).toString(),
                    )
                    emitError(
                        requestId,
                        message,
                        sessionId,
                        runId,
                    )
                    return@execute
                }
                if (!settings.yingCloudConsent) {
                    val message =
                        "Online AI is off. Enable Online AI in Ying " +
                            "before sending journal context."
                    sessionStore.finishRun(
                        runId,
                        "blocked",
                        JSONObject().put("message", message).toString(),
                    )
                    emitError(
                        requestId,
                        message,
                        sessionId,
                        runId,
                    )
                    return@execute
                }

                val webAllowlist =
                    YingRunUrlAllowlist.fromUserText(prompt)
                var rounds = 0
                val router = routerFactory?.invoke(settings)
                    ?: buildRouter(
                        settings,
                        request.optString("provider"),
                        requestId,
                        request,
                    )
                val checkpoint = backgroundStore
                    ?.get(requestId)
                    ?.optJSONObject("checkpoint")
                val toolEventIds = ConcurrentHashMap<String, Long>()
                val loop = YingAgentLoop(
                    model = { messages, maxTokens ->
                        if (cancelled.contains(requestId)) {
                            throw CancellationException("Ying run cancelled")
                        }
                        val turn = router.step(messages, maxTokens)
                        rounds += 1
                        sessionStore.updateRunProgress(
                            runId,
                            turn.provider,
                            rounds.coerceAtMost(YingProtocol.MAX_ROUNDS),
                        )
                        emit(
                            requestId,
                            JSONObject()
                                .put("type", "provider")
                                .put("provider", turn.provider)
                                .put("round", rounds)
                                .put("usage", turn.usage)
                                .put(
                                    "degradations",
                                    JSONArray(turn.degradations),
                                ),
                        )
                        turn
                    },
                    readTool = { validated, currentContext ->
                        val result =
                            if (
                                validated.call.tool == "tool_output_search"
                            ) {
                                val args = validated.call.arguments
                                val scope = args.optString("scope")
                                    .trim()
                                    .lowercase()
                                    .ifBlank { "session" }
                                require(scope in setOf("session", "run")) {
                                    "Tool output search scope must be session or run."
                                }
                                val events = if (scope == "run") {
                                    val source = sessionStore.listEvents(runId)
                                    JSONArray().apply {
                                        for (
                                            index in 0 until source.length()
                                        ) {
                                            val item = source.optJSONObject(index)
                                                ?: continue
                                            put(
                                                JSONObject(item.toString())
                                                    .put("runId", runId),
                                            )
                                        }
                                    }
                                } else {
                                    sessionStore.sessionToolEvents(sessionId)
                                }
                                YingToolOutputArchive.search(
                                    events = events,
                                    query = args.optString("query"),
                                    runId = if (scope == "run") runId else "",
                                    eventId = args.optLong("eventId", 0L),
                                    offset = args.optInt("offset", 0),
                                    limit = args.optInt("limit", 5),
                                )
                            } else if (
                                telegramTools != null &&
                                validated.call.tool in setOf(
                                    "telegram_agent_list",
                                    "workflow_list",
                                )
                            ) {
                                telegramTools.execute(
                                    validated,
                                    currentContext,
                                )
                            } else if (
                                webTools != null &&
                                validated.call.tool.startsWith("web_")
                            ) {
                                webTools.execute(validated, webAllowlist)
                            } else if (
                                documentTools != null &&
                                validated.call.tool in setOf(
                                    "spreadsheet_read",
                                    "mind_map_read",
                                )
                            ) {
                                documentTools.execute(validated)
                            } else if (
                                extensionTools != null &&
                                (
                                    validated.call.tool.startsWith("skill_") ||
                                        validated.call.tool.startsWith("knowledge_") ||
                                        validated.call.tool.startsWith("profile_") ||
                                        validated.call.tool.startsWith("identity_") ||
                                        validated.call.tool.startsWith("experience_") ||
                                        validated.call.tool.startsWith("memory_") ||
                                        validated.call.tool.startsWith("mcp_") ||
                                        validated.call.tool.startsWith("ima_") ||
                                        validated.call.tool.startsWith(
                                            "background_task_",
                                        )
                                    )
                            ) {
                                extensionTools.execute(validated, runId)
                            } else if (
                                workspaceTools != null &&
                                validated.call.tool.startsWith("workspace_")
                            ) {
                                workspaceTools.execute(validated)
                            } else {
                                readTools.execute(
                                    validated,
                                    currentContext,
                                )
                            }
                        toolEventIds[validated.call.id] =
                            logTool(runId, validated, result)
                        result
                    },
                    mutationTool = { validated, currentContext ->
                        check(!readOnlyRun) {
                            if (insightMode) {
                                "Journal Insight runs are read-only. " +
                                    "Start a normal Ying request to edit."
                            } else {
                                "Bot-originated Telegram sessions are " +
                                    "read-only. A human must confirm changes " +
                                    "in 小樱随记."
                            }
                        }
                        val telegramExecution =
                            telegramTools != null &&
                                validated.call.tool in setOf(
                                    "telegram_delegate",
                                    "telegram_orchestrate",
                                    "workflow_save",
                                    "workflow_run",
                                    "workflow_delete",
                                )
                        if (!telegramExecution) {
                            require(
                                YingSkillPolicy.allows(
                                    validated.call.tool,
                                    validated.effect,
                                    enabledSkills,
                                ),
                            ) {
                                "Enabled Skill permissions do not allow " +
                                    validated.call.tool
                            }
                        }
                        val result =
                            if (telegramExecution) {
                                telegramTools.execute(
                                    validated,
                                    currentContext,
                                )
                            } else if (
                                validated.effect ==
                                YingToolEffect.DANGEROUS
                            ) {
                                JSONObject()
                                    .put("staged", true)
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                                    .put(
                                        "arguments",
                                        JSONObject(
                                            validated.call.arguments.toString(),
                                        ),
                                    )
                            } else if (
                                webTools != null &&
                                validated.call.tool.startsWith("web_")
                            ) {
                                webTools.execute(validated, webAllowlist)
                            } else if (
                                documentTools != null &&
                                validated.call.tool in
                                YingDocumentTools.TOOL_NAMES &&
                                validated.call.tool !in setOf(
                                    "spreadsheet_read",
                                    "mind_map_read",
                                )
                            ) {
                                YingMutationContract.decorate(
                                    validated,
                                    documentTools.executeUndoable(validated),
                                )
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                            } else if (
                                extensionTools != null &&
                                (
                                    validated.call.tool.startsWith("skill_") ||
                                        validated.call.tool.startsWith("knowledge_") ||
                                        validated.call.tool.startsWith("profile_") ||
                                        validated.call.tool.startsWith("identity_") ||
                                        validated.call.tool.startsWith("experience_") ||
                                        validated.call.tool.startsWith("memory_") ||
                                        validated.call.tool.startsWith("mcp_") ||
                                        validated.call.tool.startsWith("mcp.") ||
                                        validated.call.tool.startsWith("ima_") ||
                                        validated.call.tool.startsWith(
                                            "background_task_",
                                        )
                                    )
                            ) {
                                extensionTools.executeUndoable(
                                    validated,
                                    runId,
                                )
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                            } else if (
                                workspaceTools != null &&
                                validated.call.tool.startsWith("workspace_")
                            ) {
                                val workspaceResult =
                                    workspaceTools.executeUndoable(validated)
                                YingMutationContract.decorate(
                                    validated,
                                    workspaceResult,
                                )
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                            } else if (
                                validated.call.tool in STYLE_CAPTURE_ACTIONS
                            ) {
                                executeStyleReference(validated, runId)
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                            } else if (
                                validated.call.tool == "stage_new_note"
                            ) {
                                createLocalDraft(validated, runId)
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                            } else {
                                JSONObject()
                                    .put("staged", true)
                                    .put("tool", validated.call.tool)
                                    .put("effect", validated.effect.name)
                                    .put(
                                        "arguments",
                                        JSONObject(
                                            validated.call.arguments.toString(),
                                        ),
                                    )
                            }
                        toolEventIds[validated.call.id] =
                            logTool(runId, validated, result)
                        result
                    },
                    isCancelled = { cancelled.contains(requestId) },
                    onEvent = { event ->
                        emit(
                            requestId,
                            JSONObject(event.toString())
                                .put("sessionId", sessionId)
                                .put("runId", runId),
                        )
                    },
                    toolScheduler = toolScheduler,
                    skillContext = {
                        enabledSkills
                            .joinToString("\n\n") { skill ->
                                "[${skill.title} ${skill.version}]\n" +
                                    skill.instructions.take(6_000)
                            }
                            .orEmpty()
                    },
                    dynamicToolPrompt = {
                        extensionTools?.dynamicPrompt().orEmpty()
                    },
                    dynamicToolValidator = {
                        extensionTools?.validateDynamic(it)
                    },
                    toolEventId = { callId ->
                        toolEventIds[callId] ?: 0L
                    },
                    onCheckpoint = { state ->
                        backgroundStore?.checkpoint(
                            requestId,
                            state.toString(),
                            state.optInt("round", 0),
                        )
                    },
                )
                val result = loop.run(
                    request,
                    context,
                    checkpoint,
                )
                if (cancelled.contains(requestId)) return@execute
                val runEvents = sessionStore.listEvents(runId)
                val completedResult = resultWithCompletedArtifacts(
                    result.result,
                    runEvents,
                )
                if (
                    !readOnlyRun &&
                    !postScoped &&
                    result.kind in setOf("answer", "final")
                ) {
                    val usedMemoryTool = runCatching {
                        (0 until runEvents.length()).any { index ->
                            runEvents.optJSONObject(index)
                                ?.optString("tool")
                                ?.let {
                                    it == "memory_remember" ||
                                        it == "memory_update"
                                } == true
                        }
                    }.getOrDefault(false)
                    if (!usedMemoryTool) {
                        val candidate =
                            YingAutomaticMemoryExtractor
                                .fromUserPrompt(prompt)
                        if (candidate != null) {
                            runCatching {
                                personalContextStore?.propose(
                                    category = candidate.category,
                                    text = candidate.text,
                                    source = "auto-conversation",
                                    importance = candidate.importance,
                                    sourceRunId = runId,
                                    scope = "personal",
                                )
                            }
                        }
                    }
                }
                runCatching {
                    sessionStore.finishRun(
                        runId,
                        result.kind,
                        JSONObject()
                            .put("message", result.message)
                            .put("citations", JSONArray(result.citations))
                            .put("result", completedResult)
                            .put("rounds", result.rounds)
                            .put("provider", result.provider)
                            .toString(),
                    )
                }
                runCatching {
                    personalContextStore?.bindRunEvidence(
                        runId = runId,
                        sessionId = sessionId,
                        request = prompt,
                        response = result.message,
                        events = runEvents,
                    )
                }
                val resultCitations = mergeCitations(
                    context.optJSONArray("citations") ?: JSONArray(),
                    result.contextCitations,
                    personalContext
                        ?.optJSONObject("memories")
                        ?.optJSONArray("citations")
                        ?: JSONArray(),
                )
                val terminal = JSONObject()
                        .put("type", "result")
                        .put("sessionId", sessionId)
                        .put("runId", runId)
                        .put("kind", result.kind)
                        .put("message", result.message)
                        .put("citations", JSONArray(result.citations))
                        .put(
                            "contextCitations",
                            resultCitations,
                        )
                        .put("result", completedResult)
                        .put("rounds", result.rounds)
                        .put("provider", result.provider)
                emit(requestId, terminal)
                backgroundStore?.complete(
                    requestId,
                    terminal.toString(),
                    provider = result.provider,
                    rounds = result.rounds,
                )
            } catch (error: Throwable) {
                if (!cancelled.contains(requestId)) {
                    val message = safeMessage(
                        error,
                        "Ying could not complete this task.",
                    )
                    if (runId.isNotBlank()) {
                        runCatching {
                            sessionStore.finishRun(
                                runId,
                                "error",
                                JSONObject()
                                    .put("message", message)
                                    .toString(),
                            )
                        }
                    }
                    emitError(
                        requestId,
                        message,
                        sessionId,
                        runId,
                    )
                    backgroundStore?.fail(requestId, message)
                }
            } finally {
                activeRuns.remove(requestId)
                cancelled.remove(requestId)
                releaseRun(requestId)
                dispatchReadyTasks()
            }
        }
        } catch (error: Throwable) {
            releaseRun(requestId)
            throw error
        }
    }

    private fun beginRun() {
        if (activeRunCount.incrementAndGet() == 1) onRunStarted()
    }

    private fun releaseRun(requestId: String) {
        if (
            activeRequestIds.remove(requestId) &&
            activeRunCount.decrementAndGet() == 0
        ) {
            onRunFinished()
        }
    }

    private fun dispatchReadyTasks() {
        val store = backgroundStore ?: return
        store.releaseReadyTasks()
        store.recoverable()
            .filter {
                it.optString("status") == "queued" &&
                    it.optString("requestId") !in activeRequestIds
            }
            .take(MAX_DEPENDENT_TASKS_PER_RELEASE)
            .forEach { task ->
                val id = task.optString("requestId")
                val request = task.optString("request")
                if (id.isNotBlank() && request.isNotBlank()) {
                    start(request, id)
                }
            }
    }

    private fun executeStyleReference(
        validated: YingValidatedToolCall,
        runId: String,
    ): JSONObject {
        val capture = styleReferenceCapture
            ?: throw IllegalStateException(
                "Style reference capture is unavailable.",
            )
        val captured = capture(
            JSONObject(validated.call.arguments.toString())
                .put("runId", runId),
        )
        return JSONObject()
            .put("tool", validated.call.tool)
            .put("effect", validated.effect.name)
            .put("staged", true)
            .put("createdStyle", true)
            .put("autoSave", captured.optBoolean("autoSave", false))
            .put("capturedStyle", captured)
            .put(
                "arguments",
                JSONObject(validated.call.arguments.toString()),
            )
    }

    private fun createLocalDraft(
        validated: YingValidatedToolCall,
        runId: String,
    ): JSONObject {
        val store = agentDraftStore
            ?: throw IllegalStateException(
                "Local draft storage is unavailable.",
            )
        val arguments = validated.call.arguments
        val body = arguments.optString("body").trimEnd()
        require(body.isNotBlank()) {
            "Draft content is required."
        }
        val tags = arguments.optJSONArray("tags")?.let { values ->
            buildList {
                for (index in 0 until values.length()) {
                    values.optString(index)
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
        }.orEmpty()
        val draft = store.createNew(
            clientId = "ying",
            clientName = "Ying",
            title = arguments.optString("title").trim()
                .ifBlank { "Local draft" },
            contentMarkdown = body,
            tags = tags,
            localDate = LocalDate.now(phoneZone).toString(),
            idempotencyKey =
                "ying:$runId:${validated.call.id}",
        )
        return JSONObject()
            .put("tool", validated.call.tool)
            .put("effect", validated.effect.name)
            .put("staged", true)
            .put("created", true)
            .put("draftId", draft.id)
            .put("kind", draft.kind)
            .put("status", draft.status)
            .put("title", draft.title)
            .put("localDate", draft.localDate)
            .put("storage", "phone")
            .put(
                "message",
                "Saved in Local drafts on this phone.",
            )
            .put(
                "arguments",
                JSONObject(arguments.toString()),
            )
    }

    fun cancel(requestId: String) {
        if (requestId.isBlank()) return
        cancelled += requestId
        generationSlot.cancelActive(requestId)
        val active = activeRuns.remove(requestId) ?: return
        backgroundStore?.cancel(requestId)
        finishCancelled(active.sessionId, active.runId)
        emitCancelled(requestId, active.sessionId, active.runId)
    }

    fun deleteSession(sessionId: String) {
        if (sessionId.isBlank()) return
        executor.execute { sessionStore.deleteSession(sessionId) }
    }

    private fun finishCancelled(sessionId: String, runId: String) {
        runCatching {
            sessionStore.finishRun(
                runId,
                "cancelled",
                JSONObject()
                    .put("message", "Ying run cancelled.")
                    .put("sessionId", sessionId)
                    .toString(),
            )
        }
    }

    private fun emitCancelled(
        requestId: String,
        sessionId: String = "",
        runId: String = "",
    ) {
        emit(
            requestId,
            JSONObject()
                .put("type", "cancelled")
                .put("sessionId", sessionId)
                .put("runId", runId)
                .put("message", "Ying run cancelled."),
        )
    }

    private fun buildRouter(
        settings: JournalSettings,
        preferredProvider: String,
        requestId: String,
        request: JSONObject,
    ): YingProviderRouter {
        val task = if (requestRequiresVision(request)) {
            JournalAiTask.YING_VISION
        } else {
            JournalAiTask.YING
        }
        val routedProvider = preferredProvider.trim()
            .ifBlank { settings.modelProfileIdFor(task) }
        val requiredCapabilities = task.requiredCapabilities
        val endpoints = OnlineAiRouting.candidates(
            settings,
            routedProvider,
            requiredCapabilities,
        )
        val readyLocalModel = localModel?.takeIf { it.isAvailable() }
        val localCapabilities = setOf(
            JournalModelCapability.STRUCTURED_OUTPUT,
            JournalModelCapability.TOOL_CALLING,
        )
        val localEligible = readyLocalModel != null &&
            localCapabilities.containsAll(requiredCapabilities)
        if (endpoints.isEmpty() && !localEligible) {
            throw IllegalStateException(
                if (
                    JournalModelCapability.VISION in
                    requiredCapabilities
                ) {
                    "No configured vision-capable model supports Ying " +
                        "structured decisions and tools."
                } else {
                    "No configured model profile supports Ying's " +
                        "structured decisions and tools."
                },
            )
        }
        val client = YingModelApiClient()
        val attempts = mutableListOf<YingProviderAttempt>()
        if (
            readyLocalModel != null &&
            localEligible &&
            routedProvider == "gemini-nano"
        ) {
            attempts += YingProviderAttempt(
                name = "Gemini Nano",
                request = { messages, maxTokens ->
                    generateLocal(
                        readyLocalModel,
                        messages,
                        maxTokens,
                        requestId,
                    )
                },
                capabilities = localCapabilities,
                contextLength = 0,
                validate = ::validateYingReply,
            )
        }
        endpoints.forEach { endpoint ->
            attempts += YingProviderAttempt(
                name = endpoint.provider,
                request = { messages, maxTokens ->
                    client.request(
                        endpoint = endpoint,
                        messages = messages,
                        maxTokens = maxTokens,
                        structuredOutput = true,
                    ) { cancelled.contains(requestId) }
                },
                capabilities = endpoint.capabilities,
                contextLength = endpoint.contextLength,
                validate = ::validateYingReply,
            )
        }
        if (
            readyLocalModel != null &&
            localEligible &&
            routedProvider != "gemini-nano"
        ) {
            attempts += YingProviderAttempt(
                name = "Gemini Nano",
                request = { messages, maxTokens ->
                    generateLocal(
                        readyLocalModel,
                        messages,
                        maxTokens,
                        requestId,
                    )
                },
                capabilities = localCapabilities,
                contextLength = 0,
                validate = ::validateYingReply,
            )
        }
        return YingProviderRouter(attempts)
    }

    private fun requestRequiresVision(request: JSONObject): Boolean {
        val attachments = request.optJSONArray("attachments")
            ?: return false
        for (index in 0 until attachments.length()) {
            val attachment = attachments.optJSONObject(index) ?: continue
            if (
                attachment.optString("mimeType")
                    .startsWith("image/", ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    private fun validateYingReply(reply: YingModelReply) {
        YingProtocol.parseDecision(reply.content)
    }

    private fun generateLocal(
        model: YingLocalModel,
        messages: JSONArray,
        maxTokens: Int,
        requestId: String,
    ): YingModelReply {
        val reply = generationSlot.run(requestId) { token ->
            token.throwIfCancelled()
            val generated = model.generate(messages, maxTokens)
            token.throwIfCancelled()
            generated
        }
        if (YingProtocol.containsFalseToolFailure(reply.content)) {
            throw IOException(
                "Gemini Nano could not run the tool task.",
            )
        }
        return reply
    }

    private fun logTool(
        runId: String,
        validated: YingValidatedToolCall,
        result: JSONObject,
    ): Long =
        sessionStore.appendToolEvent(
            runId,
            validated.call.tool,
            validated.effect.name,
            redactToolArguments(
                validated.call.tool,
                validated.call.arguments,
            ),
            result.toString(),
        )

    private fun resultWithCompletedArtifacts(
        rawResult: JSONObject?,
        events: JSONArray,
    ): JSONObject {
        val result = JSONObject(
            (rawResult ?: JSONObject()).toString(),
        )
        val staged = result.optJSONArray("staged") ?: JSONArray()
        val seen = mutableSetOf<String>()
        for (index in 0 until staged.length()) {
            val item = staged.optJSONObject(index) ?: continue
            val path = item.optString("path").ifBlank {
                item.optJSONObject("file")?.optString("path").orEmpty()
            }
            if (path.isNotBlank()) seen += path
        }
        for (index in 0 until events.length()) {
            val event = events.optJSONObject(index) ?: continue
            if (event.optString("effect") != YingToolEffect.ARTIFACT.name) {
                continue
            }
            val eventResult = event.optJSONObject("result") ?: continue
            val path = eventResult.optString("path").ifBlank {
                eventResult.optJSONObject("file")
                    ?.optString("path")
                    .orEmpty()
            }
            if (path.isBlank() || !seen.add(path)) continue
            staged.put(
                JSONObject(eventResult.toString())
                    .put("tool", event.optString("tool"))
                    .put("effect", YingToolEffect.ARTIFACT.name),
            )
        }
        return result.put("staged", staged)
    }

    private fun redactToolArguments(
        tool: String,
        arguments: JSONObject,
    ): String {
        if (tool != "mcp_install") return arguments.toString()
        val copy = JSONObject(arguments.toString())
        copy.optJSONObject("headers")?.let { headers ->
            val names = headers.keys()
            while (names.hasNext()) {
                headers.put(names.next(), "[redacted]")
            }
        }
        return copy.toString()
    }

    private fun normalizeLocalCitations(citations: JSONArray): JSONArray =
        JSONArray().apply {
            for (index in 0 until citations.length()) {
                val source = citations.optJSONObject(index) ?: continue
                put(
                    JSONObject()
                        .put(
                            "id",
                            source.optString("id").ifBlank {
                                source.optString("label")
                            },
                        )
                        .put(
                            "entryId",
                            source.optString("entryId").ifBlank {
                                source.optString("entry_id")
                            },
                        )
                        .put(
                            "date",
                            source.optString("date").ifBlank {
                                source.optString("local_date")
                            },
                        )
                        .put("excerpt", source.optString("excerpt")),
                )
            }
        }

    private fun mergeCitations(vararg arrays: Any): JSONArray {
        val result = JSONArray()
        val seen = mutableSetOf<String>()
        arrays.forEach { value ->
            val array = when (value) {
                is JSONArray -> value
                is List<*> -> JSONArray().apply {
                    value.filterIsInstance<JSONObject>().forEach(::put)
                }
                else -> JSONArray()
            }
            for (index in 0 until array.length()) {
                val citation = array.optJSONObject(index) ?: continue
                val id = citation.optString("id")
                if (id.isBlank() || seen.add(id)) result.put(citation)
            }
        }
        return result
    }

    private fun emitError(
        requestId: String,
        message: String,
        sessionId: String = "",
        runId: String = "",
    ) {
        emit(
            requestId,
            JSONObject()
                .put("type", "error")
                .put("message", message)
                .put("sessionId", sessionId)
                .put("runId", runId),
        )
    }

    private fun emit(requestId: String, payload: JSONObject) {
        runCatching { eventSink(requestId, payload) }
    }

    private fun safeMessage(error: Throwable, fallback: String): String {
        val value = error.message.orEmpty()
            .replace(
                Regex(
                    """(?i)(bearer\s+|api[_ -]?key[=: ]+|token[=: ]+)[^\s,;]+""",
                ),
                "$1[redacted]",
            )
            .replace(
                Regex(
                    """(?i)(secret[-_ ]?token[-_ ]?)[A-Za-z0-9._-]+""",
                ),
                "$1[redacted]",
            )
            .trim()
        return value.take(300).ifBlank { fallback }
    }
}

private class CancellationException(message: String) : RuntimeException(message)
