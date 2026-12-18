package com.xiaoying.journal

import java.net.URLEncoder
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

data class YingPreparedRequest(
    val provider: String,
    val url: String,
    val headers: Map<String, String>,
    val body: JSONObject,
)

data class YingHttpResult(
    val status: Int,
    val raw: String,
)

fun interface YingHttpTransport {
    fun execute(
        request: YingPreparedRequest,
        isCancelled: () -> Boolean,
    ): YingHttpResult
}

data class YingModelReply(
    val content: String,
    val usage: JSONObject = JSONObject(),
    val degradations: List<String> = emptyList(),
)

class YingModelProtocolException(
    val provider: String,
    val kind: String,
    val status: Int = 0,
    detail: String = "",
) : IllegalStateException(
    buildString {
        append(provider)
        append(": ")
        append(kind.replace('_', ' '))
        if (status > 0) append(" (HTTP $status)")
        if (detail.isNotBlank()) {
            append(" · ")
            append(detail.take(240))
        }
    },
)

object YingModelProtocolAdapter {
    private data class MessageView(
        val role: String,
        val text: String,
        val images: List<String>,
    )

    fun prepare(
        endpoint: OnlineAiEndpoint,
        messages: JSONArray,
        maxTokens: Int,
        temperature: Double = 0.15,
        structuredOutput: Boolean = false,
    ): YingPreparedRequest {
        val views = messageViews(messages)
        val vision = JournalModelCapability.VISION in
            endpoint.capabilities
        val jsonOutput = structuredOutput &&
            JournalModelCapability.STRUCTURED_OUTPUT in endpoint.capabilities
        val usable = views.map { message ->
            if (vision) message else message.copy(images = emptyList())
        }
        val body = when (endpoint.protocol) {
            JournalModelProtocol.OPENAI_CHAT ->
                openAiChatBody(
                    endpoint,
                    usable,
                    maxTokens,
                    temperature,
                    jsonOutput,
                )
            JournalModelProtocol.OPENAI_RESPONSES ->
                openAiResponsesBody(
                    endpoint,
                    usable,
                    maxTokens,
                    temperature,
                    jsonOutput,
                )
            JournalModelProtocol.ANTHROPIC_MESSAGES ->
                anthropicBody(
                    endpoint,
                    usable,
                    maxTokens,
                    temperature,
                )
            JournalModelProtocol.GEMINI_GENERATE_CONTENT ->
                geminiBody(
                    endpoint,
                    usable,
                    maxTokens,
                    temperature,
                    jsonOutput,
                )
        }
        val headers = linkedMapOf(
            "Content-Type" to "application/json; charset=utf-8",
            "Accept" to "application/json",
        )
        val url = when (endpoint.protocol) {
            JournalModelProtocol.OPENAI_CHAT ->
                "${endpoint.baseUrl.trimEnd('/')}/chat/completions"
            JournalModelProtocol.OPENAI_RESPONSES ->
                "${endpoint.baseUrl.trimEnd('/')}/responses"
            JournalModelProtocol.ANTHROPIC_MESSAGES ->
                "${endpoint.baseUrl.trimEnd('/')}/messages"
            JournalModelProtocol.GEMINI_GENERATE_CONTENT -> {
                headers["x-goog-api-key"] = endpoint.apiKey
                val model = URLEncoder.encode(
                    endpoint.model.trim(),
                    Charsets.UTF_8.name(),
                ).replace("+", "%20")
                "${endpoint.baseUrl.trimEnd('/')}/models/$model" +
                    ":generateContent"
            }
        }
        if (endpoint.apiKey.isNotBlank()) {
            when (endpoint.protocol) {
                JournalModelProtocol.ANTHROPIC_MESSAGES -> {
                    headers["x-api-key"] = endpoint.apiKey
                    headers["anthropic-version"] = "2023-06-01"
                }
                JournalModelProtocol.GEMINI_GENERATE_CONTENT -> Unit
                else -> {
                    headers["Authorization"] = "Bearer ${endpoint.apiKey}"
                }
            }
        }
        return YingPreparedRequest(endpoint.label, url, headers, body)
    }

    fun degradations(
        endpoint: OnlineAiEndpoint,
        messages: JSONArray,
    ): List<String> {
        if (JournalModelCapability.VISION in endpoint.capabilities) {
            return emptyList()
        }
        val omitted = messageViews(messages).sumOf { it.images.size }
        return if (omitted == 0) {
            emptyList()
        } else {
            listOf(
                "${endpoint.label}: omitted $omitted image" +
                    (if (omitted == 1) "" else "s") +
                    " because vision is not declared.",
            )
        }
    }

    fun parse(
        protocol: JournalModelProtocol,
        raw: String,
    ): Pair<String, JSONObject> {
        val clean = raw.trim()
        if (clean.startsWith("data:")) {
            return parseSse(protocol, clean)
        }
        val root = runCatching { JSONObject(clean) }.getOrElse {
            throw YingModelProtocolException(
                "model",
                "invalid response",
                detail = "The provider returned invalid JSON.",
            )
        }
        return textAndUsage(protocol, root)
    }

    private fun openAiChatBody(
        endpoint: OnlineAiEndpoint,
        messages: List<MessageView>,
        maxTokens: Int,
        temperature: Double,
        jsonOutput: Boolean,
    ): JSONObject = JSONObject()
        .put("model", endpoint.model)
        .put("stream", false)
        .put("temperature", temperature)
        .put(
            "max_tokens",
            maxTokens.coerceIn(128, endpoint.maxOutput),
        )
        .put(
            "messages",
            JSONArray().apply {
                messages.forEach { message ->
                    put(
                        JSONObject()
                            .put("role", message.role)
                            .put(
                                "content",
                                if (message.images.isEmpty()) {
                                    message.text
                                } else {
                                    JSONArray()
                                        .put(
                                            JSONObject()
                                                .put("type", "text")
                                                .put("text", message.text),
                                        )
                                        .apply {
                                            message.images.forEach { image ->
                                                put(
                                                    JSONObject()
                                                        .put(
                                                            "type",
                                                            "image_url",
                                                        )
                                                        .put(
                                                            "image_url",
                                                            JSONObject()
                                                                .put(
                                                                    "url",
                                                                    image,
                                                                ),
                                                        ),
                                                )
                                            }
                                        }
                                },
                            ),
                    )
                }
            },
        )
        .apply {
            if (
                endpoint.baseUrl.contains(
                    "minimaxi",
                    ignoreCase = true,
                )
            ) {
                put(
                    "thinking",
                    JSONObject().put("type", "disabled"),
                )
            }
            if (jsonOutput) {
                put(
                    "response_format",
                    JSONObject().put("type", "json_object"),
                )
            }
        }

    private fun openAiResponsesBody(
        endpoint: OnlineAiEndpoint,
        messages: List<MessageView>,
        maxTokens: Int,
        temperature: Double,
        jsonOutput: Boolean,
    ): JSONObject {
        val instructions = messages
            .filter { it.role == "system" }
            .joinToString("\n\n") { it.text }
        val input = JSONArray().apply {
            messages.filter { it.role != "system" }.forEach { message ->
                put(
                    JSONObject()
                        .put("role", message.role)
                        .put(
                            "content",
                            if (message.images.isEmpty()) {
                                message.text
                            } else {
                                JSONArray()
                                    .put(
                                        JSONObject()
                                            .put("type", "input_text")
                                            .put("text", message.text),
                                    )
                                    .apply {
                                        message.images.forEach { image ->
                                            put(
                                                JSONObject()
                                                    .put(
                                                        "type",
                                                        "input_image",
                                                    )
                                                    .put(
                                                        "image_url",
                                                        image,
                                                    ),
                                            )
                                        }
                                    }
                            },
                        ),
                )
            }
        }
        return JSONObject()
            .put("model", endpoint.model)
            .put("stream", false)
            .put("temperature", temperature)
            .put(
                "max_output_tokens",
                maxTokens.coerceIn(128, endpoint.maxOutput),
            )
            .put("instructions", instructions)
            .put("input", input)
            .apply {
                if (jsonOutput) {
                    put(
                        "text",
                        JSONObject().put(
                            "format",
                            JSONObject().put("type", "json_object"),
                        ),
                    )
                }
            }
    }

    private fun anthropicBody(
        endpoint: OnlineAiEndpoint,
        messages: List<MessageView>,
        maxTokens: Int,
        temperature: Double,
    ): JSONObject {
        val system = messages
            .filter { it.role == "system" }
            .joinToString("\n\n") { it.text }
        val content = JSONArray().apply {
            messages.filter { it.role != "system" }.forEach { message ->
                put(
                    JSONObject()
                        .put(
                            "role",
                            if (message.role == "assistant") {
                                "assistant"
                            } else {
                                "user"
                            },
                        )
                        .put(
                            "content",
                            anthropicContent(message),
                        ),
                )
            }
        }
        return JSONObject()
            .put("model", endpoint.model)
            .put("stream", false)
            .put("temperature", temperature)
            .put(
                "max_tokens",
                maxTokens.coerceIn(128, endpoint.maxOutput),
            )
            .put("system", system)
            .put("messages", content)
    }

    private fun anthropicContent(message: MessageView): Any {
        if (message.images.isEmpty()) return message.text
        return JSONArray()
            .put(
                JSONObject()
                    .put("type", "text")
                    .put("text", message.text),
            )
            .apply {
                message.images.forEach { image ->
                    put(anthropicImage(image))
                }
            }
    }

    private fun anthropicImage(value: String): JSONObject {
        val data = dataImage(value)
        return if (data != null) {
            JSONObject()
                .put("type", "image")
                .put(
                    "source",
                    JSONObject()
                        .put("type", "base64")
                        .put("media_type", data.first)
                        .put("data", data.second),
                )
        } else {
            JSONObject()
                .put("type", "image")
                .put(
                    "source",
                    JSONObject()
                        .put("type", "url")
                        .put("url", value),
                )
        }
    }

    private fun geminiBody(
        endpoint: OnlineAiEndpoint,
        messages: List<MessageView>,
        maxTokens: Int,
        temperature: Double,
        jsonOutput: Boolean,
    ): JSONObject {
        val system = messages
            .filter { it.role == "system" }
            .joinToString("\n\n") { it.text }
        val contents = JSONArray().apply {
            messages.filter { it.role != "system" }.forEach { message ->
                put(
                    JSONObject()
                        .put(
                            "role",
                            if (message.role == "assistant") "model" else "user",
                        )
                        .put(
                            "parts",
                            JSONArray()
                                .put(JSONObject().put("text", message.text))
                                .apply {
                                    message.images.forEach { image ->
                                        put(geminiImage(image))
                                    }
                                },
                        ),
                )
            }
        }
        val generationConfig = JSONObject()
            .put("temperature", temperature)
            .put(
                "maxOutputTokens",
                maxTokens.coerceIn(128, endpoint.maxOutput),
            )
            .apply {
                if (jsonOutput) {
                    put("responseMimeType", "application/json")
                }
            }
        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", system)),
                ),
            )
            .put("contents", contents)
            .put("generationConfig", generationConfig)
    }

    private fun geminiImage(value: String): JSONObject {
        val data = dataImage(value)
        return if (data != null) {
            JSONObject().put(
                "inlineData",
                JSONObject()
                    .put("mimeType", data.first)
                    .put("data", data.second),
            )
        } else {
            JSONObject().put(
                "fileData",
                JSONObject().put("fileUri", value),
            )
        }
    }

    private fun dataImage(value: String): Pair<String, String>? {
        val match = Regex(
            """^data:([^;,]+);base64,(.+)$""",
            RegexOption.IGNORE_CASE,
        ).matchEntire(value)
        return match?.let { it.groupValues[1] to it.groupValues[2] }
    }

    private fun messageViews(messages: JSONArray): List<MessageView> =
        buildList {
            for (index in 0 until messages.length()) {
                val message = messages.optJSONObject(index) ?: continue
                val role = message.optString("role", "user")
                    .trim()
                    .ifBlank { "user" }
                val text = StringBuilder()
                val images = mutableListOf<String>()
                when (val content = message.opt("content")) {
                    is JSONArray -> {
                        for (
                            partIndex in 0 until content.length()
                        ) {
                            val part = content.optJSONObject(partIndex)
                                ?: continue
                            when (part.optString("type")) {
                                "text", "input_text", "output_text" ->
                                    text.append(part.optString("text"))
                                "image_url" -> {
                                    val image =
                                        part.opt("image_url")
                                    val url = when (image) {
                                        is JSONObject ->
                                            image.optString("url")
                                        else -> image?.toString().orEmpty()
                                    }
                                    if (url.isNotBlank()) images += url
                                }
                                "input_image" -> {
                                    val url =
                                        part.optString("image_url")
                                    if (url.isNotBlank()) images += url
                                }
                                "image" -> {
                                    val url =
                                        part.optString("url")
                                    if (url.isNotBlank()) images += url
                                }
                            }
                        }
                    }
                    is JSONObject -> {
                        text.append(content.optString("text"))
                        val image = content.optString("image_url")
                        if (image.isNotBlank()) images += image
                    }
                    else -> text.append(content?.toString().orEmpty())
                }
                add(MessageView(role, text.toString(), images))
            }
        }

    private fun textAndUsage(
        protocol: JournalModelProtocol,
        root: JSONObject,
    ): Pair<String, JSONObject> {
        return when (protocol) {
            JournalModelProtocol.OPENAI_CHAT -> {
                val choice = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?: error("No chat choice.")
                val content = choice.optJSONObject("message")
                    ?.opt("content")
                textValue(content) to root.optJSONObject("usage")
                    .orEmptyJson()
            }
            JournalModelProtocol.OPENAI_RESPONSES -> {
                val text = root.optString("output_text").ifBlank {
                    val output = root.optJSONArray("output")
                    buildString {
                        if (output != null) {
                            for (index in 0 until output.length()) {
                                val content = output.optJSONObject(index)
                                    ?.optJSONArray("content")
                                    ?: continue
                                for (
                                    contentIndex in
                                    0 until content.length()
                                ) {
                                    val part =
                                        content.optJSONObject(contentIndex)
                                            ?: continue
                                    append(part.optString("text"))
                                }
                            }
                        }
                    }
                }
                text to root.optJSONObject("usage").orEmptyJson()
            }
            JournalModelProtocol.ANTHROPIC_MESSAGES -> {
                val text = contentText(root.optJSONArray("content"))
                text to root.optJSONObject("usage").orEmptyJson()
            }
            JournalModelProtocol.GEMINI_GENERATE_CONTENT -> {
                val candidate = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                val text = contentText(
                    candidate?.optJSONObject("content")
                        ?.optJSONArray("parts"),
                )
                text to root.optJSONObject("usageMetadata").orEmptyJson()
            }
        }
    }

    private fun parseSse(
        protocol: JournalModelProtocol,
        raw: String,
    ): Pair<String, JSONObject> {
        val text = StringBuilder()
        var usage = JSONObject()
        raw.lineSequence().forEach { line ->
            val value = line.trim()
            if (!value.startsWith("data:")) return@forEach
            val data = value.removePrefix("data:").trim()
            if (data.isBlank() || data == "[DONE]") return@forEach
            val event = runCatching { JSONObject(data) }.getOrNull()
                ?: return@forEach
            when (protocol) {
                JournalModelProtocol.OPENAI_CHAT -> {
                    val choice = event.optJSONArray("choices")
                        ?.optJSONObject(0)
                    text.append(
                        textValue(
                            choice?.optJSONObject("delta")
                                ?.opt("content")
                                ?: choice?.optJSONObject("message")
                                    ?.opt("content"),
                        ),
                    )
                    event.optJSONObject("usage")?.let { usage = it }
                }
                JournalModelProtocol.OPENAI_RESPONSES -> {
                    if (
                        event.optString("type") ==
                        "response.output_text.delta"
                    ) {
                        text.append(event.optString("delta"))
                    } else if (event.has("output_text") || event.has("output")) {
                        val parsed = textAndUsage(protocol, event)
                        text.append(parsed.first)
                        if (parsed.second.length() > 0) {
                            usage = parsed.second
                        }
                    }
                    event.optJSONObject("response")
                        ?.optJSONObject("usage")
                        ?.let { usage = it }
                }
                JournalModelProtocol.ANTHROPIC_MESSAGES -> {
                    if (event.optString("type") == "content_block_delta") {
                        text.append(
                            event.optJSONObject("delta")
                                ?.optString("text")
                                .orEmpty(),
                        )
                    }
                    event.optJSONObject("usage")?.let { usage = it }
                    event.optJSONObject("message")
                        ?.optJSONObject("usage")
                        ?.let { usage = it }
                }
                JournalModelProtocol.GEMINI_GENERATE_CONTENT -> {
                    val candidate = event.optJSONArray("candidates")
                        ?.optJSONObject(0)
                    text.append(
                        contentText(
                            candidate?.optJSONObject("content")
                                ?.optJSONArray("parts"),
                        ),
                    )
                    event.optJSONObject("usageMetadata")?.let {
                        usage = it
                    }
                }
            }
        }
        if (text.isBlank()) {
            throw YingModelProtocolException(
                "model",
                "invalid stream",
                detail = "The provider returned no text.",
            )
        }
        return text.toString() to usage
    }

    fun truncated(
        protocol: JournalModelProtocol,
        raw: String,
    ): Boolean {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return false
        return when (protocol) {
            JournalModelProtocol.OPENAI_CHAT ->
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optString("finish_reason")
                    ?.equals("length", ignoreCase = true) == true
            JournalModelProtocol.OPENAI_RESPONSES ->
                root.optString("status") == "incomplete" ||
                    root.optJSONObject("incomplete_details")
                        ?.optString("reason") == "max_output_tokens"
            JournalModelProtocol.ANTHROPIC_MESSAGES ->
                root.optString("stop_reason") == "max_tokens"
            JournalModelProtocol.GEMINI_GENERATE_CONTENT ->
                root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optString("finishReason")
                    ?.contains("MAX_TOKENS", ignoreCase = true) == true
        }
    }

    private fun contentText(content: JSONArray?): String =
        buildString {
            if (content == null) return@buildString
            for (index in 0 until content.length()) {
                val part = content.optJSONObject(index) ?: continue
                val value = part.optString("text")
                if (value.isNotBlank()) append(value)
            }
        }.trim()

    private fun textValue(value: Any?): String = when (value) {
        null -> ""
        is JSONArray -> buildString {
            for (index in 0 until value.length()) {
                append(
                    value.optJSONObject(index)?.optString("text")
                        .orEmpty(),
                )
            }
        }
        else -> value.toString()
    }.trim()

    private fun JSONObject?.orEmptyJson(): JSONObject =
        this?.let { JSONObject(it.toString()) } ?: JSONObject()
}

class YingModelApiClient(
    private val transport: YingHttpTransport = OkHttpYingTransport(),
) {
    fun request(
        endpoint: OnlineAiEndpoint,
        messages: JSONArray,
        maxTokens: Int,
        temperature: Double = 0.15,
        structuredOutput: Boolean = false,
        isCancelled: () -> Boolean = { false },
    ): YingModelReply {
        val prepared = YingModelProtocolAdapter.prepare(
            endpoint,
            messages,
            maxTokens,
            temperature,
            structuredOutput,
        )
        val result = transport.execute(prepared, isCancelled)
        if (result.status !in 200..299) {
            throw httpError(endpoint, result.status, result.raw)
        }
        if (
            YingModelProtocolAdapter.truncated(
                endpoint.protocol,
                result.raw,
            )
        ) {
            throw YingModelProtocolException(
                endpoint.label,
                "truncated response",
            )
        }
        val parsed = YingModelProtocolAdapter.parse(
            endpoint.protocol,
            result.raw,
        )
        if (parsed.first.isBlank()) {
            throw YingModelProtocolException(
                endpoint.label,
                "empty response",
            )
        }
        return YingModelReply(
            content = parsed.first,
            usage = parsed.second,
            degradations = YingModelProtocolAdapter.degradations(
                endpoint,
                messages,
            ),
        )
    }

    private fun httpError(
        endpoint: OnlineAiEndpoint,
        status: Int,
        raw: String,
    ): YingModelProtocolException {
        val kind = errorKind(status)
        val detail = runCatching {
            JSONObject(raw).optJSONObject("error")
                ?.optString("message")
                .orEmpty()
        }.getOrDefault("").ifBlank { raw }
        return YingModelProtocolException(
            endpoint.label,
            kind,
            status,
            safeDetail(detail),
        )
    }

    private fun safeDetail(value: String): String =
        value
            .replace(
                Regex(
                    """(?i)(bearer\s+|api[_ -]?key[=: ]+|token[=: ]+|key=)[^\s,;]+""",
                ),
                "$1[redacted]",
            )
            .take(240)

    companion object {
        internal fun errorKind(status: Int): String = when (status) {
            401, 403 -> "authentication failed"
            404 -> "model or endpoint not found"
            408 -> "request timeout"
            429 -> "rate limited"
            in 500..599 -> "server error"
            else -> "request rejected"
        }
    }
}

class OkHttpYingTransport(
    private val client: OkHttpClient = OkHttpClient(),
) : YingHttpTransport {
    override fun execute(
        request: YingPreparedRequest,
        isCancelled: () -> Boolean,
    ): YingHttpResult {
        val builder = Request.Builder()
            .url(request.url)
            .post(
                request.body.toString().toRequestBody(
                    "application/json; charset=utf-8".toMediaType(),
                ),
            )
        request.headers.forEach { (name, value) ->
            builder.header(name, value)
        }
        val call = client.newCall(builder.build())
        val latch = CountDownLatch(1)
        var response: Response? = null
        var failure: Throwable? = null
        call.enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    error: java.io.IOException,
                ) {
                    failure = error
                    latch.countDown()
                }

                override fun onResponse(
                    call: Call,
                    result: Response,
                ) {
                    response = result
                    latch.countDown()
                }
            },
        )
        while (!latch.await(150, TimeUnit.MILLISECONDS)) {
            if (isCancelled()) {
                call.cancel()
                throw CancellationException("Ying model request cancelled")
            }
        }
        if (isCancelled()) {
            response?.close()
            call.cancel()
            throw CancellationException("Ying model request cancelled")
        }
        failure?.let {
            throw YingModelProtocolException(
                request.provider,
                "network failure",
                detail = it.message.orEmpty().take(240),
            )
        }
        val completed = response
            ?: throw YingModelProtocolException(
                request.provider,
                "network failure",
            )
        completed.use {
            return YingHttpResult(
                status = it.code,
                raw = it.body?.string().orEmpty(),
            )
        }
    }
}
