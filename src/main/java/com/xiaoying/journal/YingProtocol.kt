package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

class YingDecisionFormatException(
    message: String,
) : IllegalArgumentException(message)

enum class YingDecisionKind {
    CLARIFY,
    PLAN,
    TOOL_CALL,
    ANSWER,
    FINAL,
    ERROR,
}

data class YingToolCall(
    val id: String,
    val tool: String,
    val arguments: JSONObject,
)

data class YingDecision(
    val kind: YingDecisionKind,
    val message: String,
    val purpose: String,
    val calls: List<YingToolCall>,
    val citations: List<String>,
    val finalPayload: JSONObject?,
)

object YingProtocol {
    // Keep a hard runaway guard, but make it high enough that normal
    // research, tool use and draft writing are not cut off mid-task.
    const val MAX_ROUNDS = 96
    private val FALSE_TOOL_FAILURE = Regex(
        """(?:工具通道|工具调用|攻击通道).{0,12}""" +
            """(?:(?:没|未)(?:有)?(?:打开|开启|开|走通|跑通|成功|可用|返回)|""" +
            """不可用|不可访问)|""" +
            """工具.{0,10}(?:没|未)(?:有)?""" +
            """(?:接入|连接|挂载|启用|配置)|""" +
            """(?:无法|不能)(?:调用|使用)工具|""" +
            """工具(?:不可用|不能使用)|""" +
            """(?:tool channel|tool call).{0,40}""" +
            """(?:not available|unavailable|failed|did not work|""" +
            """did not return|not connected|not enabled|disabled|""" +
            """not configured|no access)""",
        RegexOption.IGNORE_CASE,
    )

    fun containsFalseToolFailure(message: String): Boolean =
        FALSE_TOOL_FAILURE.containsMatchIn(message)

    fun parseDecision(raw: String): YingDecision {
        val clean = raw.trim()
        val jsonText = extractJsonObject(clean)
        if (jsonText == null) invalidDecision(
            "Ying returned no JSON decision",
        )
        val json = runCatching {
            JSONObject(jsonText)
        }.getOrElse {
            val repaired = repairMissingArrayClosers(jsonText)
            runCatching {
                JSONObject(repaired)
            }.getOrElse {
                invalidDecision(
                    "Ying returned invalid decision JSON",
                )
            }
        }
        val rawKind = json.optString("kind").trim()
        val kind = runCatching {
            YingDecisionKind.valueOf(
                rawKind.uppercase(),
            )
        }.getOrElse {
            invalidDecision(
                if (rawKind.isBlank()) {
                    "Ying returned a decision without kind"
                } else {
                    "Ying returned an unknown decision kind: $rawKind"
                },
            )
        }
        val callsJson = optionalArray(json, "calls")
        val callIds = mutableSetOf<String>()
        val calls = buildList {
            for (index in 0 until callsJson.length()) {
                val call = callsJson.optJSONObject(index)
                    ?: invalidDecision(
                        "Ying returned an invalid tool call",
                    )
                val id = call.optString("id").trim()
                val tool = call.optString("tool").trim()
                if (id.isBlank() || tool.isBlank()) invalidDecision(
                    "Ying tool calls require id and tool",
                )
                if (!callIds.add(id)) invalidDecision(
                    "Ying tool call ids must be unique",
                )
                val arguments = call.optJSONObject("arguments")
                    ?: invalidDecision(
                        "Ying tool calls require an arguments object",
                    )
                add(YingToolCall(id, tool, arguments))
            }
        }
        val citationsJson = optionalArray(json, "citations")
        val citations = buildList {
            for (index in 0 until citationsJson.length()) {
                val value = citationsJson.get(index)
                if (value !is String) invalidDecision(
                    "Ying citations must be strings"
                )
                val citation = value.trim()
                if (citation.isBlank()) invalidDecision(
                    "Ying citations must not be blank"
                )
                add(citation)
            }
        }
        val message = json.optString("message").trim()
        if (
            kind == YingDecisionKind.ANSWER ||
            kind == YingDecisionKind.CLARIFY ||
            kind == YingDecisionKind.FINAL ||
            kind == YingDecisionKind.ERROR
        ) {
            if (message.isBlank()) invalidDecision(
                "Ying $kind decision requires a message"
            )
        }
        return YingDecision(
            kind = kind,
            message = message,
            purpose = json.optString("purpose"),
            calls = calls,
            citations = citations,
            finalPayload = optionalObject(json, "result"),
        )
    }

    private fun extractJsonObject(raw: String): String? {
        val fenced = Regex(
            """(?is)```(?:json)?\s*([\s\S]*?)\s*```""",
        ).find(raw)?.groupValues?.getOrNull(1)
        return extractBalancedObject(fenced ?: raw)
    }

    private fun extractBalancedObject(value: String): String? {
        val start = value.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until value.length) {
            val character = value[index]
            if (inString) {
                when {
                    escaped -> escaped = false
                    character == '\\' -> escaped = true
                    character == '"' -> inString = false
                }
                continue
            }
            when (character) {
                '"' -> inString = true
                '{' -> depth += 1
                '}' -> {
                    depth -= 1
                    if (depth == 0) {
                        return value.substring(start, index + 1)
                    }
                }
            }
        }
        return null
    }

    private fun repairMissingArrayClosers(value: String): String {
        var objectDepth = 0
        var arrayDepth = 0
        var inString = false
        var escaped = false
        value.forEach { character ->
            if (inString) {
                when {
                    escaped -> escaped = false
                    character == '\\' -> escaped = true
                    character == '"' -> inString = false
                }
                return@forEach
            }
            when (character) {
                '"' -> inString = true
                '{' -> objectDepth += 1
                '}' -> objectDepth -= 1
                '[' -> arrayDepth += 1
                ']' -> arrayDepth -= 1
            }
        }
        if (
            objectDepth != 0 ||
            arrayDepth <= 0 ||
            arrayDepth > 8 ||
            inString ||
            escaped
        ) {
            return value
        }
        val lastClose = value.lastIndexOf('}')
        if (lastClose < 0) return value
        return value.substring(0, lastClose) +
            "]".repeat(arrayDepth) +
            value.substring(lastClose)
    }

    private fun optionalArray(
        json: JSONObject,
        name: String,
    ): JSONArray {
        if (!json.has(name) || json.isNull(name)) return JSONArray()
        return json.optJSONArray(name)
            ?: invalidDecision(
                "Ying decision field $name must be an array",
            )
    }

    private fun optionalObject(
        json: JSONObject,
        name: String,
    ): JSONObject? {
        if (!json.has(name) || json.isNull(name)) return null
        return json.opt(name) as? JSONObject
            ?: invalidDecision(
                "Ying decision field $name must be an object",
            )
    }

    private fun invalidDecision(message: String): Nothing =
        throw YingDecisionFormatException(message)
}
