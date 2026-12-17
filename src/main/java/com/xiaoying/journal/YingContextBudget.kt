package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object YingContextBudget {
    fun fitPrefix(
        raw: String,
        maxChars: Int,
    ): JSONObject {
        val text = raw.trim()
        val budget = maxChars.coerceAtLeast(1)
        val included = text.take(budget)
        val truncated = included.length < text.length
        return JSONObject()
            .put("text", included)
            .put("originalChars", text.length)
            .put("includedChars", included.length)
            .put(
                "omittedChars",
                (text.length - included.length).coerceAtLeast(0),
            )
            .put("truncated", truncated)
            .put("strategy", if (truncated) "prefix" else "full")
            .put(
                "segments",
                JSONArray().put(
                    JSONObject()
                        .put("label", "prefix")
                        .put("start", 0)
                        .put("end", included.length),
                ),
            )
    }

    fun fit(
        raw: String,
        maxChars: Int,
    ): JSONObject {
        val text = raw.trim()
        val budget = maxChars.coerceAtLeast(4)
        if (text.length <= budget) {
            return JSONObject()
                .put("text", text)
                .put("originalChars", text.length)
                .put("includedChars", text.length)
                .put("omittedChars", 0)
                .put("truncated", false)
                .put("strategy", "full")
                .put(
                    "segments",
                    JSONArray().put(
                        JSONObject()
                            .put("label", "full")
                            .put("start", 0)
                            .put("end", text.length),
                    ),
                )
        }
        val markerBudget = minOf(180, budget / 4)
        val available = (budget - markerBudget).coerceAtLeast(3)
        val headLength = (available * 0.4).toInt()
            .coerceAtLeast(1)
        val middleLength = (available * 0.2).toInt()
            .coerceAtLeast(1)
        val tailLength = (
            available - headLength - middleLength
            ).coerceAtLeast(1)
        val middleStart = maxOf(
            headLength,
            (text.length - middleLength) / 2,
        )
        val tailStart = maxOf(
            middleStart + middleLength,
            text.length - tailLength,
        )
        val head = text.substring(0, headLength)
        val middle = text.substring(
            middleStart,
            (middleStart + middleLength).coerceAtMost(text.length),
        )
        val tail = text.substring(tailStart)
        val rendered = buildString {
            appendLine("【正文开头】")
            appendLine(head)
            appendLine()
            appendLine(
                "【中间省略，保留正文中部；原文共 ${text.length} 字】",
            )
            appendLine(middle)
            appendLine()
            appendLine("【正文结尾】")
            append(tail)
        }
        val included = head.length + middle.length + tail.length
        return JSONObject()
            .put("text", rendered)
            .put("originalChars", text.length)
            .put("includedChars", included)
            .put(
                "omittedChars",
                (text.length - included).coerceAtLeast(0),
            )
            .put("truncated", true)
            .put("strategy", "head-middle-tail")
            .put(
                "segments",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("label", "head")
                            .put("start", 0)
                            .put("end", headLength),
                    )
                    .put(
                        JSONObject()
                            .put("label", "middle")
                            .put("start", middleStart)
                            .put(
                                "end",
                                (middleStart + middleLength)
                                    .coerceAtMost(text.length),
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("label", "tail")
                            .put("start", tailStart)
                            .put("end", text.length),
                    ),
            )
    }

    fun metadata(fitted: JSONObject): JSONObject =
        JSONObject(fitted.toString()).apply {
            remove("text")
        }
}
