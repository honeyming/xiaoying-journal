package com.xiaoying.journal

import android.util.Log
import java.util.Base64
import java.util.UUID
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

object YingQwenRealtimeProtocol {
    const val DEFAULT_URL =
        "wss://dashscope.aliyuncs.com/api-ws/v1/realtime"
    const val DEFAULT_MODEL = "qwen-audio-3.1-realtime-flash"
    const val DEFAULT_VOICE = "longanqian_v3.1"

    private val BASE_INSTRUCTIONS = """
你是小樱随记里的 Ying。自然、简洁、像熟悉的朋友说话，不端着，不堆形容词。
只依据用户本轮明确说出的事实和提供的上下文，不编造经历、地点、数字或人物。
保留用户的说法、事实和口语习惯，不要说公文套话，也不要为了显得文雅而堆砌辞藻。
遇到修改、排版、润色、删除、发布等日记操作，不要声称已经完成；
这些操作交给手机端 Ying 生成可审阅方案，只有用户确认后才执行。
用户要求修改、排版、美化、润色、摘要、目录或模板时，必须调用
ying_journal_action，operation 使用 plan，并在 transcript 保留用户原话。
方案准备好后，简短说明将改什么并询问是否应用；用户明确同意时调用
ying_journal_action，operation 使用 apply；要求撤销时使用 undo；
放弃当前方案或结束操作时使用 dismiss。不要编造方案或执行结果。
quality_issues 由手机本地规则引擎产生；如有警告，先用一句话提醒最重要的
问题再询问是否应用，不要编造分数、问题或原文里没有的事实。
只有用户明确询问天气时调用 get_device_weather，并依据工具结果回答。
上下文里的较早对话摘要、最近对话和长期记忆只用于保持连续性与自然召回；
只有与当前问题相关时才使用，不要逐条宣读，也不要把旧记忆当成本轮新事实。
""".trim()

    fun realtimeUrl(
        baseUrl: String = DEFAULT_URL,
        model: String = DEFAULT_MODEL,
    ): String {
        val clean = baseUrl.trim().ifBlank { DEFAULT_URL }
        if (clean.contains("model=")) return clean
        val http = when {
            clean.startsWith("wss://") ->
                clean.replaceFirst("wss://", "https://")
            clean.startsWith("ws://") ->
                clean.replaceFirst("ws://", "http://")
            else -> clean
        }
        val built = http.toHttpUrl().newBuilder()
            .addQueryParameter("model", model.trim().ifBlank {
                DEFAULT_MODEL
            })
            .build()
            .toString()
        return when {
            built.startsWith("https://") ->
                built.replaceFirst("https://", "wss://")
            built.startsWith("http://") ->
                built.replaceFirst("http://", "ws://")
            else -> built
        }
    }

    fun instructions(
        surface: String,
        context: String,
        maxContextChars: Int = 4_000,
        now: ZonedDateTime = ZonedDateTime.now(
            ZoneId.systemDefault(),
        ),
    ): String {
        var result = BASE_INSTRUCTIONS
        val weekday = when (now.dayOfWeek) {
            DayOfWeek.MONDAY -> "星期一"
            DayOfWeek.TUESDAY -> "星期二"
            DayOfWeek.WEDNESDAY -> "星期三"
            DayOfWeek.THURSDAY -> "星期四"
            DayOfWeek.FRIDAY -> "星期五"
            DayOfWeek.SATURDAY -> "星期六"
            DayOfWeek.SUNDAY -> "星期日"
        }
        val hour = now.hour.toString().padStart(2, '0')
        val minute = now.minute.toString().padStart(2, '0')
        result += (
            "\n当前手机时间：${now.year}年${now.monthValue}月" +
                "${now.dayOfMonth}日 $weekday $hour:$minute" +
                "（${now.zone.id}）。涉及今天、星期几、日期或时间的问题，" +
                "必须以这个手机时钟为准，不要自行猜测。"
            )
        result += (
            "\n遇到“那明天呢”“继续”“刚才那个”等追问时，先承接最近对话的" +
                "主题，不要因为上下文里有天气就改成天气。天气数据只在用户" +
                "明确询问天气、温度、降水、风，或上一轮主题本来就是天气时使用。"
            )
        if (surface.trim() == "post") {
            result += (
                "\n当前正在和一篇帖子对话；只有用户明确询问时才提及" +
                    "下面这段已获准发送的上下文。"
                )
        }
        val clean = context.trim()
        if (clean.isNotEmpty()) {
            result += "\n用户已允许的当前上下文：\n" +
                clean.take(maxContextChars.coerceAtLeast(0))
        }
        return result
    }

    fun sessionUpdate(
        instructions: String,
        voice: String = DEFAULT_VOICE,
        eventId: String = newEventId("session"),
    ): String = JSONObject()
        .put("event_id", eventId)
        .put("type", "session.update")
        .put(
            "session",
            JSONObject()
                .put("instructions", instructions)
                .put("modalities", org.json.JSONArray().put("text").put("audio"))
                .put("voice", voice)
                .put("input_audio_format", "pcm")
                .put("output_audio_format", "pcm")
                .put(
                    "turn_detection",
                    JSONObject().put("type", "smart_turn_v2"),
                )
                .put(
                    "tools",
                    org.json.JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "function")
                                .put("name", "get_device_weather")
                                .put(
                                    "description",
                                    "获取小樱随记手机配置位置的实时天气。" +
                                        "用户明确问天气、温度、降水或风时调用。",
                                )
                                .put(
                                    "parameters",
                                    JSONObject()
                                        .put("type", "object")
                                        .put(
                                            "properties",
                                            JSONObject().put(
                                                "day_offset",
                                                JSONObject()
                                                    .put(
                                                        "type",
                                                        "integer",
                                                    )
                                                    .put(
                                                        "enum",
                                                        listOf(0, 1),
                                                    )
                                                    .put(
                                                        "description",
                                                        "0 表示今天，1 表示明天",
                                                    ),
                                            ),
                                        )
                                        .put(
                                            "required",
                                            org.json.JSONArray()
                                                .put("day_offset"),
                                        ),
                                ),
                        )
                        .put(
                            JSONObject()
                                .put("type", "function")
                                .put("name", "ying_journal_action")
                                .put(
                                    "description",
                                    "当用户明确要求润色、排版、美化、" +
                                        "套用或更换模板、摘要、目录、" +
                                        "小标题、校对、整理媒体、搜索或" +
                                        "删除日记内容时调用。手机 Ying " +
                                        "会生成可审阅方案，语音模型不能" +
                                        "直接修改帖子。",
                                )
                                .put(
                                    "parameters",
                                    JSONObject()
                                        .put("type", "object")
                                        .put(
                                            "properties",
                                            JSONObject()
                                                .put(
                                                    "transcript",
                                                    JSONObject()
                                                        .put("type", "string")
                                                        .put(
                                                            "description",
                                                            "用户原始请求",
                                                        ),
                                                )
                                                .put(
                                                    "operation",
                                                    JSONObject()
                                                        .put("type", "string")
                                                        .put(
                                                            "enum",
                                                            listOf(
                                                                "plan",
                                                                "apply",
                                                                "undo",
                                                                "dismiss",
                                                            ),
                                                        )
                                                        .put(
                                                            "description",
                                                            "plan 生成或换一版方案；apply 应用当前预览；undo 撤销刚应用的修改；dismiss 放弃当前方案",
                                                        ),
                                                ),
                                        )
                                        .put(
                                            "required",
                                            org.json.JSONArray()
                                                .put("transcript")
                                                .put("operation"),
                                        ),
                                ),
                        ),
                )
                .put("tool_choice", "auto"),
        )
        .toString()

    fun toolResult(
        callId: String,
        output: String,
        eventId: String = newEventId("tool_result"),
    ): String = JSONObject()
        .put("event_id", eventId)
        .put("type", "conversation.item.create")
        .put(
            "item",
            JSONObject()
                .put("type", "function_call_output")
                .put("call_id", callId)
                .put("output", output),
        )
        .toString()

    fun responseCreate(
        eventId: String = newEventId("response"),
    ): String = JSONObject()
        .put("event_id", eventId)
        .put("type", "response.create")
        .toString()

    fun inputAudio(
        pcm16k: ByteArray,
        eventId: String = newEventId("audio"),
    ): String = JSONObject()
        .put("event_id", eventId)
        .put("type", "input_audio_buffer.append")
        .put(
            "audio",
            Base64.getEncoder().encodeToString(pcm16k),
        )
        .toString()

    fun cancel(
        eventId: String = newEventId("cancel"),
    ): String = JSONObject()
        .put("event_id", eventId)
        .put("type", "response.cancel")
        .toString()

    private fun newEventId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "")}"
}

class YingQwenRealtimeEventDecoder(
    private val model: String = YingQwenRealtimeProtocol.DEFAULT_MODEL,
) {
    var responseActive: Boolean = false
        private set

    private var pendingTranscript = ""
    private var transcriptFinalized = true
    private var syntheticFinalEmitted = false
    private val chatParts = StringBuilder()
    private var finalText = ""
    private var sawAudioTranscript = false
    private var speakingStarted = false
    private var sawToolCall = false
    private val emittedToolCalls = mutableSetOf<String>()

    fun decode(raw: String): List<YingVoiceEvent> {
        val event = JSONObject(raw)
        val type = event.optString("type")
        return when (type) {
            "session.updated" -> listOf(
                YingVoiceEvent.Ready(
                    provider = "qwen-direct",
                    model = model,
                ),
                YingVoiceEvent.Listening,
            )
            "input_audio_buffer.speech_started" -> {
                pendingTranscript = ""
                transcriptFinalized = true
                syntheticFinalEmitted = false
                listOf(YingVoiceEvent.Unknown("speech_started"))
            }
            "conversation.item.input_audio_transcription.delta" -> {
                val text = event.optString("text")
                val stash = event.optString("stash")
                val snapshot = (text + stash).trim()
                if (snapshot.isEmpty()) {
                    emptyList()
                } else {
                    pendingTranscript = snapshot
                    transcriptFinalized = false
                    listOf(YingVoiceEvent.AsrPartial(snapshot))
                }
            }
            "conversation.item.input_audio_transcription.completed" -> {
                val text = event.optString("transcript")
                    .ifBlank { event.optString("text") }
                    .trim()
                if (text.isEmpty()) {
                    emptyList()
                } else if (syntheticFinalEmitted) {
                    pendingTranscript = text
                    emptyList()
                } else {
                    val duplicate =
                        transcriptFinalized && text == pendingTranscript
                    pendingTranscript = text
                    transcriptFinalized = true
                    if (duplicate) {
                        emptyList()
                    } else {
                        listOf(YingVoiceEvent.AsrFinal(text))
                    }
                }
            }
            "response.created" -> {
                responseActive = true
                chatParts.setLength(0)
                finalText = ""
                sawAudioTranscript = false
                speakingStarted = false
                sawToolCall = false
                val events = mutableListOf<YingVoiceEvent>()
                if (
                    pendingTranscript.isNotEmpty() &&
                    !transcriptFinalized
                ) {
                    transcriptFinalized = true
                    syntheticFinalEmitted = true
                    events += YingVoiceEvent.AsrFinal(pendingTranscript)
                }
                events += YingVoiceEvent.Thinking
                events
            }
            "response.audio_transcript.delta",
            "response.output_audio_transcript.delta",
            -> {
                sawAudioTranscript = true
                val delta = event.optString("delta")
                    .ifBlank { event.optString("text") }
                if (delta.isEmpty()) {
                    emptyList()
                } else {
                    chatParts.append(delta)
                    listOf(YingVoiceEvent.ReplyDelta(delta))
                }
            }
            "response.output_text.delta" -> {
                val delta = event.optString("delta")
                    .ifBlank { event.optString("text") }
                if (sawAudioTranscript || delta.isEmpty()) {
                    emptyList()
                } else {
                    chatParts.append(delta)
                    listOf(YingVoiceEvent.ReplyDelta(delta))
                }
            }
            "response.audio.delta",
            "response.output_audio.delta",
            -> {
                val encoded = event.optString("delta")
                    .ifBlank { event.optString("audio") }
                val pcm = runCatching {
                    Base64.getDecoder().decode(encoded)
                }.getOrDefault(ByteArray(0))
                if (pcm.isEmpty()) {
                    emptyList()
                } else {
                    val events = mutableListOf<YingVoiceEvent>()
                    if (!speakingStarted) {
                        speakingStarted = true
                        events += YingVoiceEvent.Speaking
                    }
                    events += YingVoiceEvent.AudioChunk(pcm24k = pcm)
                    events
                }
            }
            "response.audio_transcript.done",
            "response.output_audio_transcript.done",
            -> {
                val candidate = event.optString("transcript")
                    .ifBlank { event.optString("text") }
                    .trim()
                if (candidate.isNotEmpty()) finalText = candidate
                emptyList()
            }
            "response.output_text.done",
            "response.text.done",
            -> {
                val candidate = event.optString("text").trim()
                if (candidate.isNotEmpty() && !sawAudioTranscript) {
                    finalText = candidate
                }
                emptyList()
            }
            "response.function_call_arguments.done" ->
                listOfNotNull(toolRequest(event))
            "response.output_item.done" -> {
                val item = event.optJSONObject("item")
                if (item?.optString("type") == "function_call") {
                    listOfNotNull(toolRequest(event, item))
                } else {
                    emptyList()
                }
            }
            "response.done" -> if (responseActive) {
                finishResponse(event)
            } else {
                emptyList()
            }
            "error" -> {
                val error = event.optJSONObject("error") ?: event
                listOf(
                    normalizeError(
                        code = error.optString("code"),
                        message = error.optString("message")
                            .ifBlank { error.optString("code") },
                        retryable = error.optBoolean("retryable", true),
                    ),
                )
            }
            else -> emptyList()
        }
    }

    fun resetForReconnect() {
        responseActive = false
        pendingTranscript = ""
        transcriptFinalized = true
        syntheticFinalEmitted = false
        chatParts.setLength(0)
        finalText = ""
        sawAudioTranscript = false
        speakingStarted = false
        sawToolCall = false
        emittedToolCalls.clear()
    }

    private fun finishResponse(event: JSONObject): List<YingVoiceEvent> {
        responseActive = false
        val response = event.optJSONObject("response") ?: JSONObject()
        val status = response.optString("status")
            .ifBlank { "completed" }
        val events = when (status) {
            "cancelled" -> listOf(YingVoiceEvent.Canceled(0))
            "completed" -> {
                if (sawToolCall) {
                    emptyList()
                } else {
                    val text = finalText.ifBlank {
                        chatParts.toString().trim()
                    }
                    listOf(YingVoiceEvent.ReplyDone(text))
                }
            }
            else -> {
                val details = response.optJSONObject("status_details")
                val error = details?.optJSONObject("error")
                listOf(
                    YingVoiceEvent.Error(
                        code = "response_failed",
                        message = error?.optString("message").orEmpty()
                            .ifBlank { "Qwen response failed" },
                        retryable = true,
                    ),
                )
            }
        }
        chatParts.setLength(0)
        finalText = ""
        speakingStarted = false
        sawAudioTranscript = false
        return events
    }

    private fun toolRequest(
        event: JSONObject,
        item: JSONObject = event,
    ): YingVoiceEvent.ToolRequest? {
        val callId = event.optString("call_id")
            .ifBlank { item.optString("call_id") }
            .ifBlank { item.optString("id") }
        val name = event.optString("name")
            .ifBlank { item.optString("name") }
        if (name.isBlank()) return null
        if (callId.isNotBlank() && !emittedToolCalls.add(callId)) {
            return null
        }
        val arguments = item.optJSONObject("arguments") ?: runCatching {
            JSONObject(event.optString("arguments"))
        }.getOrElse {
            runCatching {
                JSONObject(item.optString("arguments"))
            }.getOrDefault(JSONObject())
        }
        sawToolCall = true
        return YingVoiceEvent.ToolRequest(
            callId = callId,
            name = name,
            arguments = arguments,
        )
    }

    private fun normalizeError(
        code: String,
        message: String,
        retryable: Boolean,
    ): YingVoiceEvent.Error {
        val lower = "$code $message".lowercase()
        return when {
            "allocationquota" in lower || "quota" in lower ->
                YingVoiceEvent.Error(
                    code = "quota_exhausted",
                    message = message.ifBlank { "Qwen voice quota is used up." },
                    retryable = false,
                )
            "401" in message ||
                "403" in message ||
                "invalid_api_key" in lower ||
                "unauthorized" in lower ||
                "authentication" in lower ->
                YingVoiceEvent.Error(
                    code = "provider_auth_failed",
                    message = message.ifBlank {
                        "Qwen API key was rejected."
                    },
                    retryable = false,
                )
            else -> YingVoiceEvent.Error(
                code = code.ifBlank { "provider_error" },
                message = message.ifBlank { "Qwen voice failed." },
                retryable = retryable,
            )
        }
    }
}

class YingDirectQwenVoiceClient(
    private val apiKey: String,
    private val listener: YingVoiceClient.Listener,
    private val model: String = YingQwenRealtimeProtocol.DEFAULT_MODEL,
    private val voice: String = YingQwenRealtimeProtocol.DEFAULT_VOICE,
    private val endpoint: String = YingQwenRealtimeProtocol.DEFAULT_URL,
    private val http: OkHttpClient = sharedClient(),
    private val socketFactory: (Request, WebSocketListener) -> WebSocket =
        { request, socketListener ->
            http.newWebSocket(request, socketListener)
        },
    private val reconnectDelaysMs: List<Long> = listOf(1_200L, 3_000L),
    private val logger: (String) -> Unit = { message ->
        Log.d("YingQwenDirect", message)
    },
) : YingVoiceClient {
    private val lock = Any()
    private val closedByUser = AtomicBoolean(false)
    private val decoder = YingQwenRealtimeEventDecoder(model)
    private val reconnectExecutor: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "YingQwenReconnect").apply { isDaemon = true }
        }

    @Volatile
    private var socket: WebSocket? = null
    @Volatile
    private var ready = false
    private var sessionCreated = false
    private var updateSent = false
    private var pendingInstructions: String? = null
    private var cancelSent = false
    private var pendingToolResult: Pair<String, String>? = null
    private var reconnectAttempts = 0
    private var reconnecting = false

    override val isConnected: Boolean
        get() = socket != null

    override fun connect(): Boolean = connectInternal(resetRetries = true)

    private fun connectInternal(resetRetries: Boolean): Boolean {
        if (apiKey.isBlank() || socket != null) return false
        val url = YingQwenRealtimeProtocol.realtimeUrl(endpoint, model)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .build()
        if (resetRetries) {
            closedByUser.set(false)
            reconnectAttempts = 0
            reconnecting = false
        } else if (closedByUser.get()) {
            return false
        }
        ready = false
        synchronized(lock) {
            sessionCreated = false
            updateSent = false
            cancelSent = false
            if (resetRetries) {
                pendingInstructions = null
                pendingToolResult = null
            }
        }
        socket = socketFactory(
            request,
            object : WebSocketListener() {
                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response,
                ) {
                    listener.onOpen()
                }

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String,
                ) {
                    val decoded = synchronized(lock) {
                        if (socket !== webSocket) return
                        val type = runCatching {
                            JSONObject(text).optString("type")
                        }.getOrDefault("")
                        logger("event=$type")
                        if (type == "session.created") {
                            sessionCreated = true
                            maybeSendUpdateLocked()
                            return
                        }
                        if (type == "session.updated") {
                            reconnectAttempts = 0
                            reconnecting = false
                        }
                        if (type == "response.created") {
                            cancelSent = false
                        }
                        val rawEvents = runCatching {
                            decoder.decode(text)
                        }.getOrElse {
                            listOf(
                                YingVoiceEvent.Error(
                                    code = "invalid_event",
                                    message = "Qwen voice returned invalid data.",
                                    retryable = true,
                                ),
                            )
                        }
                        val locallyCanceled = cancelSent
                        val events = if (locallyCanceled) {
                            rawEvents.filterNot {
                                it is YingVoiceEvent.Canceled
                            }
                        } else {
                            rawEvents
                        }
                        if (events.any { it is YingVoiceEvent.Ready }) {
                            ready = true
                        }
                        if (
                            rawEvents.any {
                                it is YingVoiceEvent.Canceled ||
                                    it is YingVoiceEvent.ReplyDone ||
                                    it is YingVoiceEvent.Error
                            }
                        ) {
                            cancelSent = false
                        }
                        if (
                            !decoder.responseActive &&
                            pendingToolResult != null
                        ) {
                            val pending = pendingToolResult
                            pendingToolResult = null
                            if (pending != null) {
                                sendToolMessagesLocked(
                                    pending.first,
                                    pending.second,
                                )
                            }
                        }
                        events
                    }
                    decoded.forEach(listener::onEvent)
                }

                override fun onClosing(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) {
                    if (socket !== webSocket) return
                    socket = null
                    ready = false
                    if (closedByUser.get()) {
                        listener.onClosed()
                        return
                    }
                    if (code != 1000 && code != 1001) {
                        if (scheduleReconnect("WebSocket closed $code")) {
                            return
                        }
                    }
                    listener.onEvent(
                        YingVoiceEvent.Error(
                            code = "provider_unavailable",
                            message = "Qwen voice closed the connection.",
                            retryable = true,
                        ),
                    )
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?,
                ) {
                    if (socket !== webSocket) return
                    socket = null
                    ready = false
                    if (closedByUser.get()) {
                        listener.onClosed()
                        return
                    }
                    val status = response?.code
                    val authFailure = status == 401 || status == 403
                    if (!authFailure) {
                        val message = when {
                            status != null -> "Qwen voice HTTP $status."
                            else -> t.message?.take(200)
                                ?: "Qwen voice connection failed."
                        }
                        if (scheduleReconnect(message)) return
                    }
                    listener.onEvent(
                        YingVoiceEvent.Error(
                            code = if (authFailure) {
                                "provider_auth_failed"
                            } else {
                                "connection_failed"
                            },
                            message = if (authFailure) {
                                "Qwen API key was rejected."
                            } else {
                                when {
                                    status != null ->
                                        "Qwen voice HTTP $status."
                                    else -> t.message?.take(200)
                                        ?: "Qwen voice connection failed."
                                }
                            },
                            retryable = !authFailure,
                        ),
                    )
                }
            },
        )
        return true
    }

    override fun sendStart(
        conversationId: String,
        surface: String,
        context: String,
        allowCloud: Boolean,
    ): Boolean {
        if (!allowCloud) {
            listener.onEvent(
                YingVoiceEvent.Error(
                    code = "cloud_disabled",
                    message = "Cloud voice is off for this note.",
                    retryable = false,
                ),
            )
            return false
        }
        val instructions = YingQwenRealtimeProtocol.instructions(
            surface = surface,
            context = context,
        )
        return synchronized(lock) {
            if (socket == null) return false
            pendingInstructions = instructions
            if (ready && updateSent) {
                return@synchronized socket?.send(
                    YingQwenRealtimeProtocol.sessionUpdate(
                        instructions = instructions,
                        voice = voice,
                    ),
                ) == true
            }
            maybeSendUpdateLocked()
            true
        }
    }

    override fun sendAudio(pcm16k: ByteArray): Boolean {
        if (!ready || pcm16k.isEmpty()) return false
        return socket?.send(
            YingQwenRealtimeProtocol.inputAudio(pcm16k),
        ) == true
    }

    override fun sendCancel(playedMs: Int): Boolean =
        synchronized(lock) {
            if (!ready || !decoder.responseActive || cancelSent) {
                return false
            }
            cancelSent = true
            val sent = socket?.send(
                YingQwenRealtimeProtocol.cancel(),
            ) == true
            val events = listOf(YingVoiceEvent.Canceled(playedMs))
            events.forEach(listener::onEvent)
            sent
        }

    override fun sendToolResult(
        callId: String,
        output: String,
    ): Boolean = synchronized(lock) {
        if (callId.isBlank() || closedByUser.get()) return false
        if (!ready) {
            pendingToolResult = callId to output
            return true
        }
        if (decoder.responseActive) {
            pendingToolResult = callId to output
            return true
        }
        sendToolMessagesLocked(callId, output)
    }

    override fun disconnect(graceful: Boolean): Boolean {
        closedByUser.set(true)
        reconnectExecutor.shutdownNow()
        val current = socket
        socket = null
        ready = false
        synchronized(lock) {
            sessionCreated = false
            updateSent = false
            pendingInstructions = null
            cancelSent = false
            pendingToolResult = null
        }
        if (current == null) return false
        if (graceful) {
            current.close(1000, "Ying voice stopped")
        } else {
            current.cancel()
        }
        return true
    }

    private fun scheduleReconnect(reason: String): Boolean {
        val attempt = synchronized(lock) {
            if (closedByUser.get()) return false
            if (reconnecting) return true
            if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
                return false
            }
            reconnectAttempts += 1
            reconnecting = true
            ready = false
            pendingToolResult = null
            decoder.resetForReconnect()
            reconnectAttempts
        }
        logger(
            "reconnecting attempt=$attempt reason=${reason.take(120)}",
        )
        listener.onEvent(
            YingVoiceEvent.Reconnecting(
                attempt = attempt,
                maxAttempts = MAX_RECONNECT_ATTEMPTS,
            ),
        )
        reconnectExecutor.schedule(
            {
                val shouldOpen = synchronized(lock) {
                    if (closedByUser.get() || socket != null) {
                        false
                    } else {
                        reconnecting = false
                        true
                    }
                }
                if (
                    shouldOpen &&
                    !connectInternal(resetRetries = false) &&
                    !closedByUser.get()
                ) {
                    scheduleReconnect("retry could not start")
                }
            },
            reconnectDelaysMs.getOrElse(attempt - 1) {
                reconnectDelaysMs.lastOrNull() ?: 1_200L
            },
            TimeUnit.MILLISECONDS,
        )
        return true
    }

    private fun maybeSendUpdateLocked() {
        if (
            updateSent ||
            !sessionCreated ||
            pendingInstructions == null
        ) {
            return
        }
        val sent = socket?.send(
            YingQwenRealtimeProtocol.sessionUpdate(
                instructions = pendingInstructions.orEmpty(),
                voice = voice,
            ),
        ) == true
        if (sent) updateSent = true
    }

    private fun sendToolMessagesLocked(
        callId: String,
        output: String,
    ): Boolean {
        val current = socket ?: return false
        val sentResult = current.send(
            YingQwenRealtimeProtocol.toolResult(callId, output),
        )
        val sentCreate = sentResult && current.send(
            YingQwenRealtimeProtocol.responseCreate(),
        )
        return sentResult && sentCreate
    }

    companion object {
        private const val MAX_RECONNECT_ATTEMPTS = 2

        private fun sharedClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .pingInterval(10, TimeUnit.SECONDS)
                .build()
    }
}
