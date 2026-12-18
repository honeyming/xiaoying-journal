package com.xiaoying.journal

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

interface YingLocalModel {
    fun isAvailable(): Boolean
    fun describe(): JSONObject
    fun generate(
        messages: JSONArray,
        maxTokens: Int,
    ): YingModelReply
}

class GeminiNanoProvider : YingLocalModel {
    private val model by lazy { Generation.getClient() }

    override fun isAvailable(): Boolean =
        runBlocking {
            runCatching {
                model.checkStatus() == FeatureStatus.AVAILABLE
            }.getOrDefault(false)
        }

    override fun describe(): JSONObject {
        val status = runBlocking {
            runCatching { model.checkStatus() }
                .getOrDefault(FeatureStatus.UNAVAILABLE)
        }
        return JSONObject()
            .put("id", "gemini-nano")
            .put("presetId", "gemini-nano")
            .put("label", "Gemini Nano")
            .put("baseUrl", "on-device")
            .put("model", "Gemini Nano")
            .put("enabled", true)
            .put("apiKeyOptional", true)
            .put("credentialConfigured", true)
            .put(
                "status",
                when (status) {
                    FeatureStatus.AVAILABLE -> "available"
                    FeatureStatus.DOWNLOADABLE -> "downloadable"
                    FeatureStatus.DOWNLOADING -> "downloading"
                    else -> "unavailable"
                },
            )
            .put("available", status == FeatureStatus.AVAILABLE)
            .put("protocol", "gemini_nano")
            .put("contextLength", 4_000)
            .put("maxOutput", 2_048)
            .put(
                "capabilities",
                JSONArray()
                    .put("structured_output")
                    .put("tool_calling"),
            )
    }

    override fun generate(
        messages: JSONArray,
        maxTokens: Int,
    ): YingModelReply = runBlocking {
        ensureAvailable()
        val prompt = focusedWritingPrompt(messages) ?: compactPrompt(messages)
        val request = generateContentRequest(TextPart(prompt)) {
            temperature = 0.2f
            maxOutputTokens = maxTokens.coerceIn(128, 2_048)
        }
        val response = model.generateContent(request)
        val text = response.candidates
            .firstOrNull()
            ?.text
            .orEmpty()
            .trim()
        if (text.isBlank()) {
            throw IOException("Gemini Nano returned an empty response.")
        }
        YingModelReply(text)
    }

    suspend fun prepare(
        onProgress: (JSONObject) -> Unit = {},
    ) {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> {
                onProgress(
                    localStatus("available", "Gemini Nano is ready."),
                )
            }
            FeatureStatus.DOWNLOADABLE -> {
                onProgress(
                    localStatus(
                        "downloading",
                        "Preparing Gemini Nano…",
                    ),
                )
                var completed = false
                model.download().collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadProgress -> {
                            onProgress(
                                localStatus(
                                    "downloading",
                                    "Downloading Gemini Nano · " +
                                        status.totalBytesDownloaded +
                                        " bytes",
                                ),
                            )
                        }
                        DownloadStatus.DownloadCompleted -> {
                            completed = true
                            onProgress(
                                localStatus(
                                    "available",
                                    "Gemini Nano is ready.",
                                ),
                            )
                        }
                        is DownloadStatus.DownloadFailed -> {
                            throw status.e
                        }
                        else -> Unit
                    }
                }
                if (!completed && !isAvailable()) {
                    throw IOException(
                        "Gemini Nano download did not complete.",
                    )
                }
            }
            FeatureStatus.DOWNLOADING -> {
                onProgress(
                    localStatus(
                        "downloading",
                        "Gemini Nano is downloading.",
                    ),
                )
            }
            else -> throw IOException(
                "Gemini Nano is unavailable on this device or " +
                    "AICore is not ready.",
            )
        }
    }

    private suspend fun ensureAvailable() {
        if (!isAvailable()) {
            throw IOException(
                "Gemini Nano is not available on this phone yet.",
            )
        }
    }

    private fun compactPrompt(messages: JSONArray): String {
        val system = mutableListOf<String>()
        val conversation = mutableListOf<String>()
        for (index in 0 until messages.length()) {
            val message = messages.optJSONObject(index) ?: continue
            val role = message.optString("role", "user").uppercase()
            val text = messageText(message.opt("content")).trim()
            if (text.isBlank()) continue
            val section = "$role:\n$text"
            if (role == "SYSTEM") system += text else conversation += section
        }

        val contract = """
            RESPONSE CONTRACT:
            Return exactly one JSON object. kind must be exactly one of:
            plan, tool_call, answer, clarify, final, error.
            Use answer for ordinary prose, final for a completed task, and
            tool_call only when calls contains at least one valid tool.
            Every decision must include a non-empty message. For a writing
            request, put the complete requested text in answer.message or
            final.message when no tool is needed.
            Minimal valid example:
            {"kind":"answer","message":"Your answer here"}
            Never return markdown fences or prose outside the JSON object.
        """.trimIndent()
        val combinedBudget = (
            MAX_PROMPT_CHARS - contract.length - 4
            ).coerceAtLeast(0)
        val fixedBudget = minOf(
            combinedBudget,
            SYSTEM_BUDGET_CHARS,
        ).coerceAtLeast(SYSTEM_HEAD_CHARS)
        val systemText = boundedHeadTail(
            system.joinToString("\n\n"),
            fixedBudget,
            SYSTEM_HEAD_CHARS,
        )
        val contextBudget = (
            combinedBudget -
                if (systemText.isBlank()) 0 else systemText.length + 2
            ).coerceAtLeast(0)
        val contextText = boundedTail(
            conversation.joinToString("\n\n"),
            contextBudget,
        )
        return listOf(systemText, contextText, contract)
            .filter(String::isNotBlank)
            .joinToString("\n\n")
            .take(MAX_PROMPT_CHARS)
    }

    private fun focusedWritingPrompt(messages: JSONArray): String? {
        val user = messages.lastUserObject() ?: return null
        val request = user.optString("prompt").trim()
        if (!WRITING_REQUEST.containsMatchIn(request)) return null
        val context = user.optJSONObject("context") ?: return null
        val currentPost = context.optJSONObject("currentPost") ?: return null
        val body = currentPost.optString("body")
            .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(MAX_FOCUSED_POST_CHARS)
        if (body.isBlank()) return null
        return """
            You are Ying, writing on the user's phone.
            Complete the writing request using only CURRENT_POST.
            Preserve names, dates, places and facts. Do not invent details.
            Return exactly one JSON object and no markdown fences.
            Required shape:
            {"kind":"answer","message":"the complete requested writing"}
            message must contain the actual finished text and must not be empty.

            CURRENT_POST_DATE: ${currentPost.optString("date")}
            CURRENT_POST:
            $body

            USER_REQUEST:
            $request
        """.trimIndent()
    }

    private fun JSONArray.lastUserObject(): JSONObject? {
        for (index in length() - 1 downTo 0) {
            val message = optJSONObject(index) ?: continue
            if (message.optString("role") == "user") {
                return runCatching {
                    JSONObject(message.optString("content"))
                }.getOrNull()
            }
        }
        return null
    }

    private fun messageText(content: Any?): String = when (content) {
        is JSONArray -> buildString {
            for (partIndex in 0 until content.length()) {
                val part = content.optJSONObject(partIndex) ?: continue
                append(part.optString("text"))
            }
        }
        null -> ""
        else -> content.toString()
    }

    private fun boundedHeadTail(
        value: String,
        limit: Int,
        headChars: Int,
    ): String {
        if (value.length <= limit) return value
        val head = headChars.coerceAtMost(limit)
        val tail = (limit - head - ELLIPSIS.length).coerceAtLeast(0)
        return if (tail > 0) {
            value.take(head) + ELLIPSIS + value.takeLast(tail)
        } else {
            value.take(limit)
        }
    }

    private fun boundedTail(value: String, limit: Int): String {
        if (limit <= 0 || value.isBlank()) return ""
        if (value.length <= limit) return value
        val marker = "[Earlier conversation omitted]\n"
        val bodyLimit = (limit - marker.length).coerceAtLeast(0)
        return marker + value.takeLast(bodyLimit)
    }

    private fun localStatus(
        status: String,
        message: String,
    ): JSONObject = JSONObject()
        .put("status", status)
        .put("available", status == "available")
        .put("message", message)

    companion object {
        private const val MAX_PROMPT_CHARS = 12_000
        private const val MAX_FOCUSED_POST_CHARS = 3_000
        private const val SYSTEM_BUDGET_CHARS = 7_000
        private const val SYSTEM_HEAD_CHARS = 2_000
        private const val ELLIPSIS = "\n[Earlier system context omitted]\n"
        private val WRITING_REQUEST = Regex(
            """(?i)写|改写|重写|扩写|续写|总结|摘要|润色|短文|文章|""" +
                """write|rewrite|summarize|summary|draft""",
        )
    }
}
