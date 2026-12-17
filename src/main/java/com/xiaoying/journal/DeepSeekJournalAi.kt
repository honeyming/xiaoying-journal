package com.xiaoying.journal

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

class DeepSeekJournalAi(
    private val apiKey: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val model: String = DEFAULT_MODEL,
) {
    fun explain(
        fileName: String,
        task: String,
        prompt: String,
        labels: List<String>,
        recognizedText: String,
    ): String {
        require(apiKey.isNotBlank()) { "DeepSeek API key is missing" }
        val payload = buildRequest(
            model = model,
            fileName = fileName,
            task = task,
            prompt = prompt,
            labels = labels,
            recognizedText = recognizedText,
        )
        return request(payload)
    }

    fun insight(entry: JSONObject): JSONObject {
        require(apiKey.isNotBlank()) { "DeepSeek API key is missing" }
        val text = entry.optString("body")
            .ifBlank { entry.optString("transcript") }
            .trim()
            .take(6_000)
        require(text.isNotBlank()) { "Journal note is empty" }
        val tags = entry.optJSONArray("tags")
            ?.let { values ->
                buildList {
                    for (index in 0 until values.length()) {
                        values.optString(index)
                            .trim()
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
            }
            .orEmpty()
        val payload = JSONObject()
            .put("model", model)
            .put("stream", false)
            .put("temperature", 0.2)
            .put("max_tokens", 1_200)
            .put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "system")
                            .put(
                                "content",
                                """
                                    Analyze exactly one private journal note and return JSON only:
                                    {"title":"...","summary":"...","people":[],"places":[],
                                    "events":[],"topics":[]}
                                    Use only facts explicitly present in the note. Do not infer diagnoses,
                                    identities, relationships, motives, or unstated dates. Each item in
                                    people/places/events/topics must be {"name":"...","summary":"..."}.
                                    Reply in Simplified Chinese. Keep the summary concise and practical.
                                """.trimIndent(),
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "content",
                                buildString {
                                    appendLine("Date: ${entry.optString("local_date")}")
                                    if (tags.isNotEmpty()) {
                                        appendLine("Tags: ${tags.joinToString(", ")}")
                                    }
                                    appendLine("Note:")
                                    append(text)
                                },
                            ),
                    ),
            )
        return parseInsight(request(payload), entry)
    }

    private fun request(payload: JSONObject): String {
        val connection = (
            URL("${baseUrl.trimEnd('/')}/chat/completions")
                .openConnection() as HttpURLConnection
            ).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 50_000
            doOutput = true
            doInput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
                it.write(payload.toString())
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
            if (status !in 200..299) {
                throw DeepSeekException(status, raw.take(800))
            }
            return extractText(raw)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com/v1"
        const val DEFAULT_MODEL = "deepseek-chat"

        internal fun parseInsight(
            content: String,
            entry: JSONObject,
        ): JSONObject {
        val clean = content
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        val json = if (start >= 0 && end > start) {
            clean.substring(start, end + 1)
        } else {
            clean
        }
        val parsed = runCatching { JSONObject(json) }.getOrElse {
            throw IOException("DeepSeek returned invalid insight JSON")
        }
        val title = parsed.optString("title").trim()
        val summary = parsed.optString("summary").trim()
        if (title.isBlank() || summary.isBlank()) {
            throw IOException("DeepSeek returned incomplete insight")
        }
        return JSONObject()
            .put("mode", "cloud")
            .put("entry_id", entry.optString("id"))
            .put("title", title.take(120))
            .put("summary", summary.take(1_000))
            .put("people", normalizedEntities(parsed, "people"))
            .put("places", normalizedEntities(parsed, "places"))
            .put("events", normalizedEntities(parsed, "events"))
            .put("topics", normalizedEntities(parsed, "topics"))
            .put("cloud_available", true)
        }

        internal fun buildRequest(
            model: String = DEFAULT_MODEL,
            fileName: String,
            task: String,
            prompt: String,
            labels: List<String>,
            recognizedText: String,
        ): JSONObject {
            val labelContext = labels
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)
                .joinToString(", ")
                .ifBlank { "none" }
            val textContext = recognizedText
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(5_000)
                .ifBlank { "none" }
            val question = prompt.trim().ifBlank {
                "Explain what this image most likely shows and point out any useful details."
            }
            val system = """
                You are Xiaoying, the user's thoughtful journal assistant.
                This is the phone fallback mode: you cannot see the image pixels.
                Use only the on-device scene labels and OCR text supplied by the user.
                Never invent visual details, people, places, brands, or text that are not supported by that context.
                If the context is insufficient, say so briefly instead of guessing.
                Answer in the language of the user's question. If the question is only "Explain image",
                answer in concise Simplified Chinese.
            """.trimIndent()
            val user = """
                Image file: $fileName
                Task: $task
                Question: $question
                On-device scene labels: $labelContext
                On-device OCR text: $textContext
            """.trimIndent()
            return JSONObject()
                .put("model", model)
                .put("stream", false)
                .put("temperature", 0.25)
                .put("max_tokens", 1_000)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", system),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", user),
                        ),
                )
        }

        internal fun extractText(raw: String): String {
            val root = runCatching { JSONObject(raw) }.getOrElse {
                throw IOException("DeepSeek returned an invalid response")
            }
            val text = root
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
                .trim()
            if (text.isBlank()) {
                throw IOException("DeepSeek returned an empty response")
            }
            return text
        }

        private fun normalizedEntities(
            root: JSONObject,
            name: String,
        ): JSONArray {
            val source = root.optJSONArray(name) ?: return JSONArray()
            return JSONArray().apply {
                for (index in 0 until source.length()) {
                    when (val value = source.opt(index)) {
                        is JSONObject -> {
                            val label = value.optString("name").trim()
                            if (label.isNotBlank()) {
                                put(
                                    JSONObject()
                                        .put("name", label)
                                        .put(
                                            "summary",
                                            value.optString("summary").trim(),
                                        ),
                                )
                            }
                        }
                        is String -> {
                            val label = value.trim()
                            if (label.isNotBlank()) {
                                put(
                                    JSONObject()
                                        .put("name", label)
                                        .put("summary", ""),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class DeepSeekException(
    val status: Int,
    val detail: String,
) : IOException("DeepSeek HTTP $status")
