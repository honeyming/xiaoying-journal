package com.xiaoying.journal

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

object YingLocalReadFormatter {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val dueFormat =
        DateTimeFormatter.ofPattern("MM-dd HH:mm")

    fun format(tool: String, result: JSONObject): String = when (tool) {
        "list_tasks" -> formatTasks(
            result.optJSONArray("items") ?: JSONArray(),
        )
        "list_places" -> formatPlaces(
            result.optJSONArray("items") ?: JSONArray(),
        )
        "list_routes" -> formatRoutes(
            result.optJSONArray("items") ?: JSONArray(),
        )
        "list_calendar_events", "list_calendar" -> formatCalendar(
            result.optJSONArray("items") ?: JSONArray(),
        )
        else -> result.toString()
    }

    private fun formatTasks(items: JSONArray): String {
        if (items.length() == 0) return "目前没有任务。"
        val lines = mutableListOf("任务 · ${items.length()}")
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val title = item.optString("title").ifBlank { "Untitled task" }
            val done = item.optBoolean("done", false)
            lines += buildString {
                append(if (done) "✓ " else "○ ")
                append(title)
                append(" · ")
                append(if (done) "已完成" else "待完成")
                val due = dueLabel(item.optString("due_at"))
                if (due.isNotBlank()) {
                    append(" · ")
                    append(due)
                }
            }
        }
        return lines.joinToString("\n")
    }

    private fun formatPlaces(items: JSONArray): String {
        val names = buildList {
            for (index in 0 until items.length()) {
                items.optString(index).trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }.distinct()
        if (names.isEmpty()) return "随记里还没有地点记录。"
        return "地点 · ${names.size}\n" +
            names.joinToString("\n") { "• $it" }
    }

    private fun formatRoutes(items: JSONArray): String {
        if (items.length() == 0) return "随记里还没有路线记录。"
        val lines = mutableListOf("路线 · ${items.length()}")
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val date = item.optString("date")
            val name = item.optString("name")
                .ifBlank { item.optString("title") }
                .ifBlank { item.optString("place_name") }
                .ifBlank { "骑行路线" }
            val distance = when {
                item.has("distance_km") ->
                    "%.1f km".format(item.optDouble("distance_km"))
                item.has("distance_m") ->
                    "%.1f km".format(
                        item.optDouble("distance_m") / 1_000.0,
                    )
                else -> ""
            }
            lines += listOf(date, name, distance)
                .filter(String::isNotBlank)
                .joinToString(" · ")
        }
        return lines.joinToString("\n")
    }

    private fun formatCalendar(items: JSONArray): String {
        if (items.length() == 0) return "这段时间没有日历备注。"
        val lines = mutableListOf("日程 · ${items.length()}")
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val date = item.optString("date")
            val text = item.optString("text")
                .ifBlank { item.optString("title") }
                .ifBlank { item.optString("note") }
            if (text.isBlank()) continue
            lines += listOf(date, text)
                .filter(String::isNotBlank)
                .joinToString(" · ")
        }
        return lines.joinToString("\n")
    }

    private fun dueLabel(value: String): String {
        if (value.isBlank()) return ""
        val parsed = runCatching {
            Instant.parse(value).atZone(zone)
        }.recoverCatching {
            OffsetDateTime.parse(value).atZoneSameInstant(zone)
        }.getOrNull() ?: return value
        return parsed.format(dueFormat)
    }
}
