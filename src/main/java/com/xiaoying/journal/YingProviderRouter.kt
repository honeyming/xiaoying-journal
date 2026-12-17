package com.xiaoying.journal

import java.io.IOException
import java.util.concurrent.CancellationException
import org.json.JSONArray
import org.json.JSONObject

data class YingModelTurn(
    val provider: String,
    val content: String,
    val usage: JSONObject = JSONObject(),
    val degradations: List<String> = emptyList(),
)

data class YingProviderAttempt(
    val name: String,
    val request: (JSONArray, Int) -> YingModelReply,
    val capabilities: Set<JournalModelCapability> = emptySet(),
    val contextLength: Int = 0,
    val validate: (YingModelReply) -> Unit = {},
) {
    constructor(
        name: String,
        request: (JSONArray) -> String,
    ) : this(
        name,
        { messages, _ ->
            YingModelReply(request(messages))
        },
        capabilities = emptySet(),
        contextLength = 0,
        validate = {},
    )

    init {
        require(name.isNotBlank()) { "Provider name is required" }
    }
}

class YingProviderRouter(
    private val attempts: List<YingProviderAttempt>,
) {
    constructor(
        deepSeek: ((JSONArray) -> String)?,
        providerName: String = "online-ai",
    ) : this(
        deepSeek?.let {
            listOf(YingProviderAttempt(providerName, it))
        }.orEmpty(),
    )

    fun step(
        messages: JSONArray,
        maxTokens: Int = 1_600,
    ): YingModelTurn {
        require(messages.length() > 0) { "Ying messages are required" }
        require(maxTokens in 128..4_000) {
            "Ying maxTokens must be between 128 and 4000"
        }
        if (attempts.isEmpty()) throw IOException(
            "Online AI is not available. Add a model profile with " +
                "structured output and tool support in Settings.",
        )
        val messageText = messages.toString()
        val requiresVision = messageText.contains("\"images\":[") ||
            messageText.contains("data:image/")
        val requiredCapabilities = if (requiresVision) {
            setOf(JournalModelCapability.VISION)
        } else {
            emptySet()
        }
        val estimatedTokens = messageText.length / 4 + maxTokens
        val eligible = attempts.filter { attempt ->
            val supportsCapabilities =
                requiredCapabilities.isEmpty() ||
                    attempt.capabilities.containsAll(requiredCapabilities)
            val supportsContext =
                attempt.contextLength <= 0 ||
                    estimatedTokens <= attempt.contextLength
            supportsCapabilities && supportsContext
        }
        if (eligible.isEmpty()) {
            throw IOException(
                if (requiresVision) {
                    "No configured model supports image input within " +
                        "the available context."
                } else {
                    "No configured model supports the current context " +
                        "size."
                },
            )
        }
        val failures = mutableListOf<String>()
        eligible.forEach { attempt ->
            try {
                val reply = attempt.request(messages, maxTokens)
                if (reply.content.isNotBlank()) {
                    attempt.validate(reply)
                    return YingModelTurn(
                        attempt.name,
                        reply.content.trim(),
                        reply.usage,
                        failures + reply.degradations,
                    )
                }
                failures += "${attempt.name}: empty response"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                failures += "${attempt.name}: ${safeMessage(error)}"
            }
        }
        throw IOException(
            "Online AI is unavailable: ${failures.joinToString("; ")}",
        )
    }

    private fun safeMessage(error: Throwable): String =
        error.message
            ?.replace(
                Regex(
                    """(?i)(bearer\s+|api[_ -]?key[=: ]+|token[=: ]+)[^\s,;]+""",
                ),
                "$1[redacted]",
            )
            ?.replace(
                Regex(
                    """(?i)(secret[-_ ]?token[-_ ]?)[A-Za-z0-9._-]+""",
                ),
                "$1[redacted]",
            )
            ?.take(180)
            ?.ifBlank { error.javaClass.simpleName }
            ?: error.javaClass.simpleName
}
