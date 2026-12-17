package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object JournalDocumentExtraction {
    val structuredTasks = setOf("receipt", "medical_report", "medicine")

    fun parse(raw: String, kind: String): JSONObject {
        val text = raw.trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start >= 0 && end > start) {
            "AI returned invalid structured data"
        }
        return normalize(JSONObject(text.substring(start, end + 1)), kind)
    }

    fun fromOcr(
        kind: String,
        title: String,
        recognizedText: String,
    ): JSONObject {
        val cleanLines = recognizedText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(20)
            .toList()
        val fields = JSONArray()
        cleanLines.forEach { line ->
            fields.put(
                JSONObject()
                    .put("label", "")
                    .put("value", line.take(800)),
            )
        }
        val fallbackTitle = when (kind) {
            "receipt" -> "Receipt"
            "medical_report" -> "Medical report"
            "medicine" -> "Medicine"
            else -> "Document"
        }
        val summary = cleanLines
            .take(3)
            .joinToString(" · ")
            .ifBlank { title.trim() }
        return JSONObject()
            .put("kind", kind)
            .put("title", title.trim().ifBlank { fallbackTitle })
            .put("date", "")
            .put("provider", "")
            .put("summary", summary.take(2_000))
            .put("fields", fields)
            .put("actions", JSONArray())
            .put("warnings", JSONArray())
    }

    fun noteText(payload: JSONObject): String {
        val lines = mutableListOf<String>()
        val title = payload.optString("title").trim()
        if (title.isNotEmpty()) lines += title
        val kind = when (payload.optString("kind")) {
            "receipt" -> "收据"
            "medical_report" -> "医疗报告"
            "medicine" -> "药品信息"
            else -> "图片信息"
        }
        lines += "类型：$kind"
        val date = payload.optString("date").trim()
        if (date.isNotEmpty()) lines += "日期：$date"
        val provider = payload.optString("provider").trim()
        if (provider.isNotEmpty()) lines += "机构：$provider"

        val fields = payload.optJSONArray("fields") ?: JSONArray()
        for (index in 0 until fields.length()) {
            val field = fields.optJSONObject(index) ?: continue
            val label = field.optString("label").trim()
            val value = field.optString("value").trim()
            if (value.isNotEmpty()) {
                lines += if (label.isEmpty()) value else "$label：$value"
            }
        }
        val actions = payload.optJSONArray("actions") ?: JSONArray()
        if (actions.length() > 0) {
            lines += "提醒"
            for (index in 0 until actions.length()) {
                val action = actions.optJSONObject(index) ?: continue
                val actionTitle = action.optString("title").trim()
                if (actionTitle.isEmpty()) continue
                val dueAt = action.optString("due_at").trim()
                lines += if (dueAt.isEmpty()) "• $actionTitle" else "• $actionTitle（$dueAt）"
            }
        }
        val warnings = payload.optJSONArray("warnings") ?: JSONArray()
        for (index in 0 until warnings.length()) {
            val warning = warnings.optString(index).trim()
            if (warning.isNotEmpty()) {
                lines += "注意：$warning"
            }
        }
        return lines.joinToString("\n")
    }

    private fun normalize(source: JSONObject, kind: String): JSONObject {
        val fields = JSONArray()
        val sourceFields = source.optJSONArray("fields") ?: JSONArray()
        for (index in 0 until sourceFields.length().coerceAtMost(30)) {
            val raw = sourceFields.opt(index)
            if (raw is JSONObject) {
                val label = raw.optString("label").trim().take(120)
                val value = raw.optString("value").trim().take(800)
                if (label.isNotEmpty() || value.isNotEmpty()) {
                    fields.put(
                        JSONObject()
                            .put("label", label)
                            .put("value", value),
                    )
                }
            } else {
                val value = raw?.toString()?.trim()?.take(800).orEmpty()
                if (value.isNotEmpty()) {
                    fields.put(JSONObject().put("label", "").put("value", value))
                }
            }
        }

        val actions = JSONArray()
        val sourceActions = source.optJSONArray("actions") ?: JSONArray()
        val allowedActionKinds = setOf(
            "reminder",
            "task",
            "appointment",
            "follow_up",
            "medication",
        )
        for (index in 0 until sourceActions.length().coerceAtMost(12)) {
            val raw = sourceActions.optJSONObject(index) ?: continue
            val title = raw.optString("title").trim().take(500)
            if (title.isEmpty()) continue
            val actionKind = raw
                .optString("kind")
                .ifBlank { raw.optString("type") }
                .takeIf { it in allowedActionKinds }
                ?: "task"
            actions.put(
                JSONObject()
                    .put("kind", actionKind)
                    .put("title", title)
                    .put("due_at", raw.optString("due_at").trim().take(80)),
            )
        }

        val warnings = JSONArray()
        val sourceWarnings = source.optJSONArray("warnings") ?: JSONArray()
        for (index in 0 until sourceWarnings.length().coerceAtMost(8)) {
            val warning = sourceWarnings.optString(index).trim().take(400)
            if (warning.isNotEmpty()) warnings.put(warning)
        }

        var summary = source.optString("summary").trim().take(2_000)
        if (summary.isEmpty()) {
            summary = buildList {
                val title = source.optString("title").trim()
                if (title.isNotEmpty()) add(title)
                for (index in 0 until fields.length().coerceAtMost(3)) {
                    val value = fields
                        .optJSONObject(index)
                        ?.optString("value")
                        ?.trim()
                        .orEmpty()
                    if (value.isNotEmpty()) add(value)
                }
            }.joinToString(" · ")
        }
        return JSONObject()
            .put("kind", kind)
            .put("title", source.optString("title").trim().take(200))
            .put("date", source.optString("date").trim().take(80))
            .put("provider", source.optString("provider").trim().take(200))
            .put("summary", summary)
            .put("fields", fields)
            .put("actions", actions)
            .put("warnings", warnings)
    }
}
