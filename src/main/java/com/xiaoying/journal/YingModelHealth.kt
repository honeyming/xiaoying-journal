package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

class YingModelHealthChecker(
    private val client: YingModelApiClient = YingModelApiClient(),
) {
    fun checkLocal(model: YingLocalModel): JSONObject {
        val startedAt = System.currentTimeMillis()
        val checks = JSONArray()
        val descriptor = model.describe()
        if (!model.isAvailable()) {
            checks.put(
                check(
                    id = "configured",
                    status = "failed",
                    message = descriptor.optString(
                        "status",
                        "unavailable",
                    ).replaceFirstChar(Char::uppercase),
                ),
            )
            return JSONObject(descriptor.toString())
                .put("overall", "failed")
                .put("yingReady", false)
                .put("message", "Gemini Nano is unavailable on this phone.")
                .put("checks", checks)
                .put("latencyMs", 0L)
                .put("checkedAt", System.currentTimeMillis())
        }
        val structuredProbe = runProbe {
            val reply = model.generate(structuredMessages(), 256).content
            try {
                val parsed = parseJson(reply)
                val decision = runCatching {
                    YingProtocol.parseDecision(reply)
                }.getOrNull()
                require(
                    parsed?.optBoolean("ok") == true ||
                        (
                            decision?.kind == YingDecisionKind.ANSWER &&
                                decision.message.equals(
                                    "ok",
                                    ignoreCase = true,
                                )
                            ),
                ) {
                    "Expected health JSON. Received: ${reply.take(160)}"
                }
            } catch (error: IllegalArgumentException) {
                throw error
            }
            reply
        }
        checks.put(
            check(
                id = "connection",
                status = if (structuredProbe.ok) "passed" else "failed",
                message = structuredProbe.message,
                latencyMs = structuredProbe.latencyMs,
            ),
        )
        checks.put(
            check(
                id = "structured",
                status = if (structuredProbe.ok) "passed" else "failed",
                message = if (structuredProbe.ok) {
                    "Returned the requested JSON."
                } else {
                    structuredProbe.message
                },
                latencyMs = structuredProbe.latencyMs,
            ),
        )
        val toolProbe = runProbe {
            var lastError: IllegalArgumentException? = null
            var lastReply = ""
            var decision: YingDecision? = null
            for (attempt in 0..1) {
                val reply = model.generate(
                    toolMessages(correction = attempt > 0),
                    256,
                ).content
                lastReply = reply
                decision = runCatching {
                    YingProtocol.parseDecision(reply)
                }.getOrElse {
                    lastError = it as? IllegalArgumentException
                        ?: IllegalArgumentException(it.message)
                    null
                }
                if (decision != null) break
            }
            val parsedDecision = decision ?: throw IllegalArgumentException(
                "${lastError?.message ?: "Ying returned invalid JSON"}." +
                    " Received: ${lastReply.take(160)}",
            )
            require(parsedDecision.kind == YingDecisionKind.TOOL_CALL) {
                "The model did not return a tool_call decision."
            }
            require(parsedDecision.calls.isNotEmpty()) {
                "The tool_call decision was empty."
            }
            parsedDecision.calls.forEach(YingToolRegistry::validate)
            lastReply
        }
        checks.put(
            check(
                id = "tools",
                status = if (toolProbe.ok) "passed" else "failed",
                message = if (toolProbe.ok) {
                    "Returned a valid Ying tool decision."
                } else {
                    toolProbe.message
                },
                latencyMs = toolProbe.latencyMs,
            ),
        )
        checks.put(
            check(
                id = "vision",
                status = "skipped",
                message = "Gemini Nano text provider has no image probe.",
            ),
        )
        val yingReady = structuredProbe.ok && toolProbe.ok
        val elapsed = System.currentTimeMillis() - startedAt
        return JSONObject(descriptor.toString())
            .put(
                "overall",
                if (yingReady) "healthy" else "failed",
            )
            .put("yingReady", yingReady)
            .put(
                "message",
                if (yingReady) {
                    "Ready for Ying structured decisions and tool calls."
                } else {
                    if (structuredProbe.ok) {
                        toolProbe.message
                    } else {
                        structuredProbe.message
                    }
                },
            )
            .put("checks", checks)
            .put("latencyMs", elapsed.coerceAtLeast(0L))
            .put("checkedAt", System.currentTimeMillis())
    }

    fun check(
        connection: JournalModelConnection,
        now: () -> Long = System::currentTimeMillis,
    ): JSONObject {
        val startedAt = now()
        val checks = JSONArray()
        if (!connection.available) {
            checks.put(
                check(
                    id = "configured",
                    status = "failed",
                    message = unavailableMessage(connection),
                ),
            )
            return result(connection, checks, startedAt, now())
        }

        val endpoint = OnlineAiRouting.endpoint(connection)
        val structured = JournalModelCapability.STRUCTURED_OUTPUT in
            connection.profile.capabilities
        val tools = JournalModelCapability.TOOL_CALLING in
            connection.profile.capabilities
        val vision = JournalModelCapability.VISION in
            connection.profile.capabilities

        val structuredProbe = runProbe {
            val reply = client.request(
                endpoint,
                structuredMessages(),
                maxTokens = 192,
                temperature = 0.0,
                structuredOutput = true,
            ).content
            val parsed = parseJson(reply)
            require(
                parsed?.optBoolean("ok") == true ||
                    reply.contains("YING_OK", ignoreCase = true),
            ) {
                "Expected health JSON. Received: ${reply.take(160)}"
            }
            reply
        }
        checks.put(
            check(
                id = "connection",
                status = if (structuredProbe.ok) "passed" else "failed",
                message = structuredProbe.message,
                latencyMs = structuredProbe.latencyMs,
            ),
        )
        checks.put(
            check(
                id = "structured",
                status = when {
                    !structured -> "skipped"
                    structuredProbe.ok -> "passed"
                    else -> "failed"
                },
                message = when {
                    !structured -> "Not declared by this profile."
                    structuredProbe.ok -> "Returned the requested JSON."
                    else -> structuredProbe.message
                },
                latencyMs = structuredProbe.latencyMs,
            ),
        )

        val toolProbe = if (tools) {
            runProbe {
                val reply = client.request(
                    endpoint,
                    toolMessages(),
                    maxTokens = 192,
                    temperature = 0.0,
                    structuredOutput = true,
                ).content
                val decision = try {
                    YingProtocol.parseDecision(reply)
                } catch (error: IllegalArgumentException) {
                    throw IllegalArgumentException(
                        "${error.message}. Received: ${reply.take(160)}",
                    )
                }
                require(decision.kind == YingDecisionKind.TOOL_CALL) {
                    "The model did not return a tool_call decision."
                }
                require(decision.calls.isNotEmpty()) {
                    "The tool_call decision was empty."
                }
                decision.calls.forEach(YingToolRegistry::validate)
                reply
            }
        } else {
            Probe("Skipped", "", 0L, true)
        }
        checks.put(
            check(
                id = "tools",
                status = when {
                    !tools -> "skipped"
                    toolProbe.ok -> "passed"
                    else -> "failed"
                },
                message = when {
                    !tools -> "Not declared by this profile."
                    toolProbe.ok -> "Returned a valid Ying tool decision."
                    else -> toolProbe.message
                },
                latencyMs = toolProbe.latencyMs,
            ),
        )

        val visionProbe = if (vision) {
            runProbe {
                val reply = client.request(
                    endpoint,
                    visionMessages(),
                    maxTokens = 128,
                    temperature = 0.0,
                ).content
                require(reply.contains("RED", ignoreCase = true)) {
                    "The model did not identify the test image color."
                }
                reply
            }
        } else {
            Probe("Skipped", "", 0L, true)
        }
        checks.put(
            check(
                id = "vision",
                status = when {
                    !vision -> "skipped"
                    visionProbe.ok -> "passed"
                    else -> "failed"
                },
                message = when {
                    !vision -> "Not declared by this profile."
                    visionProbe.ok -> "Read the test image correctly."
                    else -> visionProbe.message
                },
                latencyMs = visionProbe.latencyMs,
            ),
        )

        return result(connection, checks, startedAt, now())
    }

    private fun result(
        connection: JournalModelConnection,
        checks: JSONArray,
        startedAt: Long,
        finishedAt: Long,
    ): JSONObject {
        val failed = statuses(checks).contains("failed")
        val passed = statuses(checks).contains("passed")
        val firstFailure = checks.asObjects().firstOrNull {
            it.optString("status") == "failed"
        }
        val checksById = checks.asObjects().associateBy {
            it.optString("id")
        }
        val yingReady =
            checksById["structured"]?.optString("status") == "passed" &&
                checksById["tools"]?.optString("status") == "passed"
        val overall = when {
            !passed -> "failed"
            !yingReady -> "unsupported"
            failed && yingReady -> "partial"
            failed -> "failed"
            else -> "healthy"
        }
        val failureCode = when (firstFailure?.optString("id")) {
            "configured" -> connection.availabilityCode
            "connection" -> "connection_failed"
            "structured" -> "structured_output_failed"
            "tools" -> "tool_calling_failed"
            "vision" -> "vision_failed"
            else -> if (firstFailure == null) "" else "health_check_failed"
        }
        return connection.describe()
            .put("overall", overall)
            .put("yingReady", yingReady)
            .put(
                "latencyMs",
                (finishedAt - startedAt).coerceAtLeast(0L),
            )
            .put(
                "message",
                firstFailure?.optString("message").orEmpty().ifBlank {
                    if (yingReady) {
                        "Ready for Ying structured decisions and tool calls."
                    } else {
                        "Connected, but this profile cannot run Ying tools."
                    }
                },
            )
            .put("checks", checks)
            .put("failureCode", failureCode)
            .put("checkedAt", finishedAt)
    }

    private fun structuredMessages(): JSONArray = JSONArray()
        .put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    "You are a model health probe. Return JSON only. " +
                        "Do not use markdown or additional text.",
                ),
        )
        .put(
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    "Return exactly {\"ok\":true}.",
                ),
        )

    private fun toolMessages(
        correction: Boolean = false,
    ): JSONArray = JSONArray()
        .put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    "You are a model health probe. Return one Ying JSON " +
                        "decision only. Do not use markdown.",
                ),
        )
        .put(
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    (
                        if (correction) {
                            "The previous JSON was invalid. Return a fresh " +
                                "JSON object with every bracket closed. "
                        } else {
                            ""
                        }
                        ) +
                        "Return exactly " +
                        "{\"kind\":\"tool_call\",\"message\":\"probe\"," +
                        "\"calls\":[{\"id\":\"health-1\"," +
                        "\"tool\":\"list_tasks\",\"arguments\":{}}]}. " +
                        "Use no markdown or extra text.",
                ),
        )

    private fun visionMessages(): JSONArray = JSONArray()
        .put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    "Identify the dominant color in one word.",
                ),
        )
        .put(
            JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "text")
                                .put(
                                    "text",
                                    "Reply with RED, GREEN, or BLUE only.",
                                ),
                        )
                        .put(
                            JSONObject()
                                .put("type", "image_url")
                                .put(
                                    "image_url",
                                    JSONObject().put(
                                        "url",
                                        "data:image/png;base64," +
                                            RED_TEST_IMAGE,
                                    ),
                                ),
                        ),
                ),
        )

    private fun runProbe(block: () -> String): Probe {
        val startedAt = System.nanoTime()
        return runCatching {
            val reply = block().trim()
            Probe(
                status = "Passed",
                message = "Response: ${reply.take(160)}",
                latencyMs = elapsedMs(startedAt),
                ok = true,
            )
        }.getOrElse {
            Probe(
                status = "Failed",
                message = safeDetail(it),
                latencyMs = elapsedMs(startedAt),
                ok = false,
            )
        }
    }

    private fun parseJson(value: String): JSONObject? {
        val clean = value.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            JSONObject(clean.substring(start, end + 1))
        }.getOrNull()
    }

    private fun unavailableMessage(
        connection: JournalModelConnection,
    ): String = when {
        !connection.profile.enabled -> "Profile is disabled."
        connection.profile.baseUrl.isBlank() -> "API base is missing."
        connection.profile.model.isBlank() -> "Model is missing."
        else -> "API key is missing."
    }

    private fun safeDetail(error: Throwable): String =
        (error.message ?: error.javaClass.simpleName)
            .replace(
                Regex(
                    """(?i)(bearer\s+|api[_ -]?key[=: ]+|token[=: ]+|key=)[^\s,;]+""",
                ),
                "$1[redacted]",
            )
            .take(240)

    private fun elapsedMs(startedAt: Long): Long =
        ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L)

    private fun statuses(checks: JSONArray): Set<String> =
        checks.asObjects().mapTo(linkedSetOf()) {
            it.optString("status")
        }

    private fun JSONArray.asObjects(): List<JSONObject> =
        buildList {
            for (index in 0 until length()) {
                optJSONObject(index)?.let(::add)
            }
        }

    private fun check(
        id: String,
        status: String,
        message: String,
        latencyMs: Long = 0L,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("status", status)
        .put("message", message.take(300))
        .put("latencyMs", latencyMs)

    private data class Probe(
        val status: String,
        val message: String,
        val latencyMs: Long,
        val ok: Boolean,
    )

    companion object {
        private const val RED_TEST_IMAGE =
            "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAAXNS" +
                "R0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7D" +
                "AcdvqGQAAAAWSURBVChTY/jPwPAfH2ZAF0DHw0MBAMLXf4F1N6FE" +
                "AAAAAElFTkSuQmCC"
    }
}
