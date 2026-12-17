package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object YingToolOutputArchive {
    const val MAX_OBSERVATION_BYTES = 12_000
    const val MAX_SUMMARY_CHARS = 1_200
    const val ORDERED_PAGE_CHARS = 1_800
    private const val MAX_HIT_CHARS = 700
    private const val CHUNK_CHARS = 900
    private const val CHUNK_OVERLAP_CHARS = 120
    private const val MAX_INDEX_CHARS_PER_EVENT = 512_000
    private const val MAX_SEARCH_EVENTS = 120
    private const val MAX_HITS = 5

    private val errorLine = Regex(
        """(?i)(error|exception|failed|failure|fatal|stack trace|""" +
            """caused by|build failed|tests? failed|错误|失败|异常|无法|崩溃)""",
    )

    fun utf8Bytes(text: String): Int =
        text.toByteArray(Charsets.UTF_8).size

    fun shouldArchive(text: String, eventId: Long): Boolean =
        eventId > 0 && utf8Bytes(text) > MAX_OBSERVATION_BYTES

    fun compactObservation(
        tool: String,
        text: String,
        eventId: Long,
    ): String {
        val originalBytes = utf8Bytes(text)
        val summary = summarize(text, MAX_SUMMARY_CHARS)
            .ifBlank { "No concise summary could be extracted." }
        return buildString {
            appendLine("[tool output archived locally]")
            appendLine("tool: ${tool.trim().ifBlank { "tool" }}")
            appendLine("eventId: $eventId")
            appendLine("originalChars: ${text.length}")
            appendLine("originalBytes: $originalBytes")
            appendLine("summary:")
            appendLine(summary)
            append(
                "Next: call tool_output_search with eventId=$eventId " +
                    "and a query, or use offset=$ORDERED_PAGE_CHARS " +
                    "to read exact sections. The full result remains " +
                    "on this phone in the current Ying session.",
            )
        }
    }

    fun summarize(
        text: String,
        maxChars: Int = MAX_SUMMARY_CHARS,
    ): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val budget = maxChars.coerceIn(120, 4_000)
        jsonSummary(clean, budget)?.let { return it }
        val lines = clean.lineSequence()
            .map { it.trim() }
            .filter(String::isNotBlank)
            .toList()
        if (lines.size == 1) {
            return prefixUtf8(clean, budget)
        }
        val errors = lines.asSequence()
            .filter(errorLine::containsMatchIn)
            .distinct()
            .take(12)
            .toList()
        val selected = if (errors.isNotEmpty()) {
            errors
        } else if (lines.size <= 18) {
            lines
        } else {
            lines.take(8) + listOf("…") + lines.takeLast(8)
        }
        return compactLines(selected, budget)
    }

    fun search(
        events: JSONArray,
        query: String = "",
        runId: String = "",
        eventId: Long = 0L,
        offset: Int = 0,
        limit: Int = MAX_HITS,
    ): JSONObject {
        val cleanQuery = query.trim()
        require(cleanQuery.isNotBlank() || eventId > 0L) {
            "Provide a search query or an archived eventId."
        }
        val cleanRunId = runId.trim()
        val candidates = buildList {
            val count = minOf(events.length(), MAX_SEARCH_EVENTS)
            for (index in 0 until count) {
                val event = events.optJSONObject(index) ?: continue
                if (
                    eventId > 0L &&
                    event.optLong("id") != eventId
                ) {
                    continue
                }
                if (
                    cleanRunId.isNotBlank() &&
                    event.optString("runId").isNotBlank() &&
                    event.optString("runId") != cleanRunId
                ) {
                    continue
                }
                add(event)
            }
        }
        if (cleanQuery.isBlank()) {
            return orderedRead(
                event = candidates.firstOrNull(),
                eventId = eventId,
                offset = offset,
                totalEvents = candidates.size,
            )
        }
        val terms = searchTerms(cleanQuery)
        val matches = mutableListOf<Hit>()
        candidates.forEach { event ->
            val text = textFromEvent(event)
                .take(MAX_INDEX_CHARS_PER_EVENT)
            if (text.isBlank()) return@forEach
            var start = 0
            while (start < text.length) {
                val end = minOf(text.length, start + CHUNK_CHARS)
                val chunk = text.substring(start, end)
                val lower = chunk.lowercase()
                var score = 0.0
                var firstOffset = -1
                terms.forEach { term ->
                    var cursor = lower.indexOf(term)
                    if (cursor >= 0 && (firstOffset < 0 || cursor < firstOffset)) {
                        firstOffset = cursor
                    }
                    while (cursor >= 0) {
                        score += maxOf(2, term.length)
                        cursor = lower.indexOf(term, cursor + term.length)
                    }
                }
                if (score > 0.0 && firstOffset >= 0) {
                    val absoluteOffset = start + firstOffset
                    val excerptStart = (
                        absoluteOffset - MAX_HIT_CHARS / 3
                        ).coerceIn(start, end)
                    val excerptEnd = minOf(
                        end,
                        excerptStart + MAX_HIT_CHARS,
                    )
                    matches += Hit(
                        event = event,
                        offset = excerptStart,
                        excerpt = text.substring(excerptStart, excerptEnd),
                        score = score,
                    )
                }
                if (end >= text.length) break
                start += CHUNK_CHARS - CHUNK_OVERLAP_CHARS
            }
        }
        val ranked = matches
            .sortedWith(
                compareByDescending<Hit> { it.score }
                    .thenByDescending { it.event.optLong("id") }
                    .thenBy { it.offset },
            )
            .fold(mutableListOf<Hit>()) { unique, hit ->
                val duplicate = unique.any {
                    it.event.optLong("id") == hit.event.optLong("id") &&
                        kotlin.math.abs(it.offset - hit.offset) <
                        MAX_HIT_CHARS / 2
                }
                if (!duplicate) unique += hit
                unique
            }
            .take(limit.coerceIn(1, MAX_HITS))
        return JSONObject()
            .put("query", cleanQuery)
            .put("eventId", eventId.takeIf { it > 0L } ?: JSONObject.NULL)
            .put("totalEvents", candidates.size)
            .put(
                "matches",
                JSONArray().apply {
                    ranked.forEach { hit ->
                        val eventIdValue = hit.event.optLong("id")
                        val pageEnd = minOf(
                            textFromEvent(hit.event).length,
                            hit.offset + hit.excerpt.length,
                        )
                        put(
                            JSONObject()
                                .put("eventId", eventIdValue)
                                .put(
                                    "runId",
                                    hit.event.optString("runId"),
                                )
                                .put("tool", hit.event.optString("tool"))
                                .put("offset", hit.offset)
                                .put("length", hit.excerpt.length)
                                .put("excerpt", hit.excerpt)
                                .put("score", hit.score)
                                .put("nextOffset", pageEnd)
                                .put(
                                    "hasMore",
                                    pageEnd < textFromEvent(hit.event).length,
                                ),
                        )
                    }
                },
            )
    }

    private fun orderedRead(
        event: JSONObject?,
        eventId: Long,
        offset: Int,
        totalEvents: Int,
    ): JSONObject {
        if (event == null) {
            return JSONObject()
                .put("eventId", eventId)
                .put("totalEvents", totalEvents)
                .put("matches", JSONArray())
                .put("hasMore", false)
                .put("message", "No matching archived tool output was found.")
        }
        val text = textFromEvent(event)
        val start = offset.coerceIn(0, text.length)
        val end = minOf(start + ORDERED_PAGE_CHARS, text.length)
        val excerpt = text.substring(start, end)
        val hasMore = end < text.length
        return JSONObject()
            .put("eventId", eventId)
            .put("runId", event.optString("runId"))
            .put("tool", event.optString("tool"))
            .put("totalEvents", totalEvents)
            .put("totalChars", text.length)
            .put("offset", start)
            .put("returnedChars", excerpt.length)
            .put("nextOffset", end)
            .put("hasMore", hasMore)
            .put(
                "matches",
                JSONArray().put(
                    JSONObject()
                        .put("eventId", event.optLong("id"))
                        .put("runId", event.optString("runId"))
                        .put("tool", event.optString("tool"))
                        .put("offset", start)
                        .put("length", excerpt.length)
                        .put("excerpt", excerpt)
                        .put("nextOffset", end)
                        .put("hasMore", hasMore),
                ),
            )
    }

    fun textFromEvent(event: JSONObject): String {
        val result = event.optJSONObject("result")
            ?: return event.optString("result")
        return textFromResult(result)
    }

    fun textFromResult(result: JSONObject): String {
        val modelContent = result.optString("modelContent")
        if (modelContent.isNotBlank()) return modelContent
        val text = result.optString("text")
        if (text.isNotBlank()) return text
        val stdout = result.optString("stdout")
        val stderr = result.optString("stderr")
        if (stdout.isNotBlank() || stderr.isNotBlank()) {
            return listOf(stdout, stderr)
                .filter(String::isNotBlank)
                .joinToString("\n")
        }
        return result.toString()
    }

    private fun searchTerms(query: String): List<String> {
        val lower = query.lowercase()
        val terms = linkedSetOf<String>()
        lower.split(Regex("[\\s,，。;；:：!?！？/\\\\]+"))
            .filter { it.length >= 2 }
            .forEach(terms::add)
        val cjk = lower.filter { it.code in 0x3400..0x9FFF }
        if (cjk.length == 1) terms += cjk
        for (index in 0 until (cjk.length - 1).coerceAtLeast(0)) {
            terms += cjk.substring(index, index + 2)
        }
        return terms.toList().take(24)
    }

    private fun jsonSummary(text: String, budget: Int): String? {
        if (!text.startsWith("{") && !text.startsWith("[")) return null
        val objectValue = runCatching { JSONObject(text) }.getOrNull()
        if (objectValue != null) {
            val keys = objectValue.keys().asSequence().toList()
            val selected = keys.take(12).map { key ->
                val value = objectValue.opt(key)
                val rendered = if (value is JSONArray) {
                    "array(${value.length()})"
                } else if (value is JSONObject) {
                    "object(${value.length()} keys)"
                } else {
                    value?.toString().orEmpty().take(120)
                }
                "$key=$rendered"
            }
            return prefixUtf8(
                "JSON object keys: ${keys.joinToString(", ")}\n" +
                    selected.joinToString("\n"),
                budget,
            )
        }
        val arrayValue = runCatching { JSONArray(text) }.getOrNull()
        if (arrayValue != null) {
            val first = arrayValue.optJSONObject(0)
            val firstKeys = first?.keys()?.asSequence()?.toList().orEmpty()
            return prefixUtf8(
                "JSON array items: ${arrayValue.length()}" +
                    if (firstKeys.isEmpty()) {
                        ""
                    } else {
                        "\nfirst item keys: ${firstKeys.joinToString(", ")}"
                    },
                budget,
            )
        }
        return null
    }

    private fun compactLines(
        lines: List<String>,
        budget: Int,
    ): String {
        val result = StringBuilder()
        lines.forEach { line ->
            val clean = line.replace(Regex("\\s+"), " ").take(260)
            if (clean.isBlank()) return@forEach
            val remaining = budget - utf8Bytes(result.toString())
            if (remaining <= 12) return result.toString()
            val addition = prefixUtf8(clean, remaining - 2)
            if (addition.isNotBlank()) {
                if (result.isNotEmpty()) result.append('\n')
                result.append(addition)
            }
        }
        return result.toString()
    }

    fun prefixUtf8(text: String, maxBytes: Int): String {
        val clean = text.trim()
        if (maxBytes <= 0 || clean.isEmpty()) return ""
        if (utf8Bytes(clean) <= maxBytes) return clean
        var low = 0
        var high = clean.length
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (utf8Bytes(clean.substring(0, middle)) <= maxBytes) {
                low = middle
            } else {
                high = middle - 1
            }
        }
        val safeEnd = if (
            low > 0 &&
            low < clean.length &&
            Character.isHighSurrogate(clean[low - 1])
        ) {
            low - 1
        } else {
            low
        }
        return clean.substring(0, safeEnd).trimEnd()
    }

    private data class Hit(
        val event: JSONObject,
        val offset: Int,
        val excerpt: String,
        val score: Double,
    )
}

object YingRecoveryState {
    private const val MAX_CONTEXT_BYTES = 2_048
    private const val MAX_STEPS = 4

    fun build(
        goal: String,
        lastAnswer: String,
        events: JSONArray,
        updatedAt: Long = System.currentTimeMillis(),
    ): JSONObject {
        val steps = JSONArray()
        val recent = buildList {
            for (index in 0 until events.length()) {
                events.optJSONObject(index)?.let(::add)
            }
        }.takeLast(MAX_STEPS)
        recent.forEach { event ->
            val args = event.optJSONObject("arguments") ?: JSONObject()
            val result = event.optJSONObject("result") ?: JSONObject()
            val error = result.optString("error")
            val failed = error.isNotBlank() ||
                !result.optBoolean("ok", true) ||
                result.optBoolean("isError", false) ||
                result.optBoolean("is_error", false)
            val note = when {
                failed -> error.ifBlank {
                    result.optString("message")
                        .ifBlank {
                            result.optString(
                                "modelContent",
                            )
                        }
                }
                else -> result.optString("message")
                    .ifBlank {
                        result.optString("modelContent")
                    }
            }
            steps.put(
                JSONObject()
                    .put("tool", event.optString("tool"))
                    .put("target", eventTarget(args))
                    .put("status", if (failed) "error" else "ok")
                    .put(
                        "note",
                        YingToolOutputArchive.prefixUtf8(
                            note.replace(Regex("\\s+"), " "),
                            180,
                        ),
                    ),
            )
        }
        val state = JSONObject()
            .put(
                "goal",
                YingToolOutputArchive.prefixUtf8(goal, 360),
            )
            .put(
                "lastAnswer",
                YingToolOutputArchive.prefixUtf8(lastAnswer, 420),
            )
            .put("steps", steps)
            .put("updatedAt", updatedAt)
        while (
            YingToolOutputArchive.utf8Bytes(state.toString()) >
            MAX_CONTEXT_BYTES &&
            steps.length() > 1
        ) {
            steps.remove(0)
        }
        if (
            YingToolOutputArchive.utf8Bytes(state.toString()) >
            MAX_CONTEXT_BYTES
        ) {
            state.remove("steps")
            state.put(
                "goal",
                YingToolOutputArchive.prefixUtf8(goal, 180),
            )
            state.put(
                "lastAnswer",
                YingToolOutputArchive.prefixUtf8(lastAnswer, 220),
            )
        }
        return state
    }

    private fun eventTarget(args: JSONObject): String {
        val keys = listOf(
            "path",
            "sourcePath",
            "destinationPath",
            "entryId",
            "url",
            "query",
            "command",
            "id",
            "title",
            "eventId",
            "serverId",
        )
        val selected = keys.firstNotNullOfOrNull { key ->
            args.optString(key)
                .takeIf(String::isNotBlank)
                ?.let { "$key=$it" }
        } ?: args.keys().asSequence().take(4).joinToString(" ") { key ->
            "$key=${args.opt(key)?.toString().orEmpty()}"
        }
        return YingToolOutputArchive.prefixUtf8(
            selected.replace(Regex("\\s+"), " "),
            170,
        )
    }
}
