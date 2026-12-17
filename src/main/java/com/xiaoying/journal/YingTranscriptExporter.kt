package com.xiaoying.journal

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

object YingTranscriptExporter {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val dateTime = DateTimeFormatter.ofPattern(
        "yyyy-MM-dd HH:mm",
    ).withZone(zone)

    fun markdown(details: JSONObject): String {
        require(details.optBoolean("available")) {
            "Ying conversation is unavailable."
        }
        val session = details.optJSONObject("session") ?: JSONObject()
        val title = session.optString("title")
            .trim()
            .ifBlank { "Ying conversation" }
        val output = StringBuilder()
        output.append("# ").append(title).append("\n\n")
        output.append("- Source: Ying\n")
        output.append("- Session: ")
            .append(session.optString("id"))
            .append('\n')
        output.append("- Started: ")
            .append(time(session.optLong("createdAt")))
            .append("\n")
        output.append("- Exported: ")
            .append(dateTime.format(Instant.now()))
            .append("\n\n")
        val runs = details.optJSONArray("runs") ?: JSONArray()
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            output.append("## Turn ").append(index + 1).append("\n\n")
            output.append("### You\n\n")
                .append(run.optString("request").trim())
                .append("\n\n")
            val result = run.optJSONObject("result") ?: JSONObject()
            val response = result.optString("message").trim()
                .ifBlank { result.optString("summary").trim() }
            output.append("### Ying\n\n")
            if (response.isNotBlank()) {
                output.append(response).append("\n\n")
            }
            val meta = listOf(
                run.optString("provider").trim(),
                run.optString("status").trim(),
                time(run.optLong("createdAt")),
            ).filter(String::isNotBlank)
            if (meta.isNotEmpty()) {
                output.append("_").append(meta.joinToString(" · "))
                    .append("_\n\n")
            }
            val events = run.optJSONArray("events") ?: JSONArray()
            if (events.length() > 0) {
                output.append("Tools:\n\n")
                for (
                    eventIndex in 0 until events.length()
                ) {
                    val event = events.optJSONObject(eventIndex) ?: continue
                    output.append("- `")
                        .append(event.optString("tool"))
                        .append("` · ")
                        .append(event.optString("effect"))
                        .append('\n')
                }
                output.append('\n')
            }
            val citations =
                result.optJSONArray("contextCitations") ?: JSONArray()
            if (citations.length() > 0) {
                output.append("Citations:\n\n")
                for (
                    citationIndex in 0 until citations.length()
                ) {
                    val citation = citations.optJSONObject(citationIndex)
                        ?: continue
                    output.append("- ")
                    val date = citation.optString("date").trim()
                    if (date.isNotBlank()) {
                        output.append(date).append(" · ")
                    }
                    output.append(
                        citation.optString("excerpt").trim()
                            .replace(Regex("\\s+"), " "),
                    ).append('\n')
                }
                output.append('\n')
            }
        }
        return output.toString().trimEnd().take(MAX_EXPORT_CHARS)
    }

    private fun time(value: Long): String =
        if (value <= 0L) "" else dateTime.format(Instant.ofEpochMilli(value))

    private const val MAX_EXPORT_CHARS = 4 * 1024 * 1024
}
