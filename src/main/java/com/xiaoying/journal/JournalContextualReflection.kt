package com.xiaoying.journal

import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

object JournalContextualReflection {
    fun build(payload: JSONObject, request: JSONObject): JSONObject {
        val mode = request.optString("mode").ifBlank { "day" }
        val sourceItems = items(payload)
        val all = sourceItems.filterNot(JournalAiAccessPolicy::isExcluded)
        val date = request.optString("date")
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it).toString() }.getOrNull() }
            ?: LocalDate.now().toString()
        val startDate: String
        val endDate: String
        val selected: List<JSONObject>
        when (mode) {
            "note" -> {
                val entryId = request.optString("entryId")
                selected = all.filter { it.optString("id") == entryId }
                startDate = selected.firstOrNull()
                    ?.optString("local_date")
                    .orEmpty()
                endDate = startDate
            }
            "week" -> {
                val start = LocalDate.parse(date).minusDays(6)
                startDate = start.toString()
                endDate = date
                selected = all.filter {
                    it.optString("local_date") in startDate..endDate
                }
            }
            "selection" -> {
                val ids = request.optJSONArray("entryIds")
                    ?.let { values ->
                        buildSet {
                            for (index in 0 until values.length()) {
                                values.optString(index)
                                    .takeIf(String::isNotBlank)
                                    ?.let(::add)
                            }
                        }
                    }
                    .orEmpty()
                selected = all.filter { it.optString("id") in ids }
                startDate = selected.minOfOrNull {
                    it.optString("local_date")
                }.orEmpty()
                endDate = selected.maxOfOrNull {
                    it.optString("local_date")
                }.orEmpty()
            }
            else -> {
                startDate = date
                endDate = date
                selected = all.filter {
                    it.optString("local_date") == date
                }
            }
        }
        val candidates = selected
            .filter { entryText(it).isNotBlank() }
            .sortedBy { it.optString("created_at_utc") }
        val restricted = sourceItems
            .filter(JournalAiAccessPolicy::isExcluded)
            .filter { entryText(it).isNotBlank() }
            .filter { entry -> inScope(entry, mode, request, startDate, endDate) }
        val withText = selectEvidence(candidates, mode)
        val totalCount = candidates.size + restricted.size
        if (withText.isEmpty()) {
            return JSONObject()
                .put("mode", mode)
                .put("entry_count", totalCount)
                .put("eligible_count", candidates.size)
                .put("included_count", 0)
                .put("omitted_count", candidates.size)
                .put("restricted_count", restricted.size)
                .put("source_count", 0)
                .put("selection_strategy", "none")
                .put("start_date", startDate)
                .put("end_date", endDate)
                .put("empty", true)
                .put(
                    "message",
                    if (restricted.isNotEmpty() && candidates.isEmpty()) {
                        if (mode == "note") {
                            "AI is off for this note."
                        } else {
                            "No AI-visible text notes in this range; " +
                                "${restricted.size} AI-off omitted."
                        }
                    } else {
                        "No text notes in this range."
                    },
                )
                .put("citations", JSONArray())
                .put("go_deeper", JSONArray())
        }

        val citations = JSONArray()
        val labelled = withText.mapIndexed { index, entry ->
            val label = "J${index + 1}"
            citations.put(
                JSONObject()
                    .put("label", label)
                    .put("entry_id", entry.optString("id"))
                    .put("local_date", entry.optString("local_date"))
                    .put("excerpt", entryText(entry).take(360)),
            )
            label to entry
        }
        val highlight = highlight(withText)
        highlight.put(
            "citation_label",
            labelled.firstOrNull {
                it.second.optString("id") == highlight.optString("entry_id")
            }?.first.orEmpty(),
        )
        val tagCounts = linkedMapOf<String, Int>()
        val placeCounts = linkedMapOf<String, Int>()
        candidates.forEach { entry ->
            val tags = entry.optJSONArray("tags") ?: JSONArray()
            for (index in 0 until tags.length()) {
                val tag = tags.optString(index).trim()
                if (tag.isNotBlank() && tag !in MIGRATION_TAGS) {
                    tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                }
            }
            val place = entry.optString("place_name").trim()
            if (place.isNotBlank()) {
                placeCounts[place] = (placeCounts[place] ?: 0) + 1
            }
        }
        val activeDays = candidates
            .map { it.optString("local_date") }
            .filter(String::isNotBlank)
            .distinct()
            .size
        val scopeLabel = when (mode) {
            "note" -> startDate
            "week" -> "$startDate to $endDate"
            "selection" -> "${candidates.size} selected notes"
            else -> startDate
        }
        val threads = buildList {
            tagCounts.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { it.key }
                .takeIf(List<String>::isNotEmpty)
                ?.let { add("Themes: " + it.joinToString(", ")) }
            placeCounts.entries
                .sortedByDescending { it.value }
                .take(2)
                .map { it.key }
                .takeIf(List<String>::isNotEmpty)
                ?.let { add("Places: " + it.joinToString(", ")) }
            if (isEmpty()) {
                val noteLabel = if (candidates.size == 1) "note" else "notes"
                val dayLabel = if (activeDays == 1) "day" else "days"
                add("${candidates.size} $noteLabel across $activeDays $dayLabel.")
            }
        }.joinToString(" · ")
        val question = when (mode) {
            "week" -> "What changed across this week that deserves a slower look?"
            "selection" -> "What connects these moments beyond their shared words?"
            else -> "What deserves a slower look in this moment?"
        }
        val goDeeper = JSONArray()
            .put(
                JSONObject()
                    .put("label", "What stands out")
                    .put("text", "\"${highlight.optString("text")}\" — " +
                        highlight.optString("local_date")),
            )
            .put(
                JSONObject()
                    .put("label", "Threads to notice")
                    .put("text", threads),
            )
            .put(
                JSONObject()
                    .put("label", "A question to sit with")
                    .put("text", question),
            )
        val markdown = buildString {
            append("## Highlight\n> ")
            append(highlight.optString("text"))
            append("\n\n## Go Deeper\n")
            for (index in 0 until goDeeper.length()) {
                val item = goDeeper.getJSONObject(index)
                append("**").append(item.optString("label")).append("**\n")
                append(item.optString("text")).append("\n\n")
            }
            append("Sources: ")
            append(
                withText.indices.joinToString(", ") { "J${it + 1}" },
            )
        }
        val evidence = labelled.joinToString("\n") { (label, entry) ->
            "[$label] ${entry.optString("local_date")}: " +
                entryText(entry).take(360)
        }
        val aiPrompt = """
            Reflect gently on the supplied personal journal evidence.
            Use only this evidence. Do not invent events, causes, feelings, diagnoses, or advice.
            Cite every factual claim with the matching [J1]-style label.
            Respond in the evidence's main language with two short paragraphs and one open question.
            Do not save, edit, publish, or delete anything; return review-only prose.

            Scope: $scopeLabel
            $evidence
        """.trimIndent()
        val localReview = if (mode == "week") {
            val countsByDate = candidates.groupingBy {
                it.optString("local_date")
            }.eachCount()
            val days = JSONArray()
            var cursor = runCatching { LocalDate.parse(startDate) }.getOrNull()
            val end = runCatching { LocalDate.parse(endDate) }.getOrNull()
            while (cursor != null && end != null && !cursor.isAfter(end)) {
                val key = cursor.toString()
                val weekday = cursor.dayOfWeek.name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
                days.put(
                    JSONObject()
                        .put("date", key)
                        .put("weekday", weekday)
                        .put("count", countsByDate[key] ?: 0),
                )
                cursor = cursor.plusDays(1)
            }
            JSONObject()
                .put("note_count", candidates.size)
                .put("active_days", activeDays)
                .put("days", days)
                .put(
                    "top_tags",
                    JSONArray().apply {
                        tagCounts.entries
                            .sortedWith(
                                compareByDescending<Map.Entry<String, Int>> {
                                    it.value
                                }.thenBy { it.key },
                            )
                            .take(4)
                            .forEach { (name, count) ->
                                put(
                                    JSONObject()
                                        .put("name", name)
                                        .put("count", count),
                                )
                            }
                    },
                )
                .put(
                    "top_places",
                    JSONArray().apply {
                        placeCounts.entries
                            .sortedWith(
                                compareByDescending<Map.Entry<String, Int>> {
                                    it.value
                                }.thenBy { it.key },
                            )
                            .take(3)
                            .forEach { (name, count) ->
                                put(
                                    JSONObject()
                                        .put("name", name)
                                        .put("count", count),
                                )
                            }
                    },
                )
                .put("restricted_count", restricted.size)
        } else {
            null
        }
        return JSONObject()
            .put("mode", mode)
            .put("entry_count", totalCount)
            .put("eligible_count", candidates.size)
            .put("included_count", withText.size)
            .put("omitted_count", candidates.size - withText.size)
            .put("restricted_count", restricted.size)
            .put("source_count", withText.size)
            .put(
                "selection_strategy",
                if (candidates.size <= MAX_ENTRIES) {
                    "all"
                } else if (mode == "week") {
                    "week-daily-plus-recent"
                } else {
                    "even-with-latest"
                },
            )
            .put("start_date", startDate)
            .put("end_date", endDate)
            .put("scope_label", scopeLabel)
            .put("highlight", highlight)
            .put("go_deeper", goDeeper)
            .put("citations", citations)
            .put("markdown", markdown)
            .put("ai_prompt", aiPrompt)
            .apply {
                if (localReview != null) put("local_review", localReview)
            }
    }

    private fun highlight(entries: List<JSONObject>): JSONObject {
        var bestEntry = entries.first()
        var bestSentence = entryText(bestEntry).take(180)
        var bestScore = -1
        entries.forEach { entry ->
            entryText(entry)
                .split(Regex("[。！？!?；;\\n]+"))
                .map(String::trim)
                .filter { it.length in 4..180 }
                .forEach { sentence ->
                    val signalScore = SIGNAL_WORDS.fold(0) { total, word ->
                        total + if (word in sentence) 3 else 0
                    }
                    val score = signalScore + minOf(8, sentence.length / 12) +
                        if (sentence.contains(Regex("\\d"))) 1 else 0
                    if (score > bestScore) {
                        bestEntry = entry
                        bestSentence = sentence
                        bestScore = score
                    }
                }
        }
        return JSONObject()
            .put("text", bestSentence)
            .put("entry_id", bestEntry.optString("id"))
            .put("local_date", bestEntry.optString("local_date"))
    }

    private fun items(payload: JSONObject): List<JSONObject> {
        val source = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun selectEvidence(
        candidates: List<JSONObject>,
        mode: String,
    ): List<JSONObject> {
        if (candidates.size <= MAX_ENTRIES) return candidates
        if (mode != "week") {
            return (0 until MAX_ENTRIES)
                .map { index ->
                    val position = (
                        index.toDouble() *
                            (candidates.lastIndex.toDouble()) /
                            (MAX_ENTRIES - 1).toDouble()
                        ).toInt()
                    candidates[position.coerceIn(candidates.indices)]
                }
                .distinctBy { entryIdentity(it) }
                .sortedBy { it.optString("created_at_utc") }
        }
        val chosen = mutableListOf<JSONObject>()
        val chosenIds = mutableSetOf<String>()
        candidates
            .groupBy { it.optString("local_date") }
            .toSortedMap()
            .values
            .forEach { day ->
                if (chosen.size >= MAX_ENTRIES) return@forEach
                val latest = day.last()
                val id = entryIdentity(latest)
                if (chosenIds.add(id)) chosen += latest
            }
        candidates.asReversed().forEach { entry ->
            if (chosen.size >= MAX_ENTRIES) return@forEach
            if (chosenIds.add(entryIdentity(entry))) chosen += entry
        }
        return chosen.sortedBy { it.optString("created_at_utc") }
    }

    private fun inScope(
        entry: JSONObject,
        mode: String,
        request: JSONObject,
        startDate: String,
        endDate: String,
    ): Boolean = when (mode) {
        "note" -> entry.optString("id") == request.optString("entryId")
        "selection" -> {
            val ids = request.optJSONArray("entryIds")
            (0 until (ids?.length() ?: 0)).any { index ->
                ids?.optString(index) == entry.optString("id")
            }
        }
        else -> entry.optString("local_date") in startDate..endDate
    }

    private fun entryIdentity(entry: JSONObject): String =
        entry.optString("id").ifBlank {
            entry.optString("created_at_utc") + "|" +
                entry.optString("body").take(24)
        }

    private fun entryText(entry: JSONObject): String {
        val attachmentText = entry.optJSONArray("attachments")
            ?.let { attachments ->
                buildList {
                    for (index in 0 until attachments.length()) {
                        val file = attachments.optJSONObject(index)
                            ?: continue
                        add(file.optString("extracted_text"))
                        add(file.optString("transcript"))
                        add(file.optString("summary"))
                    }
                }
            }
            .orEmpty()
        return listOf(
            entry.optString("body"),
            entry.optString("transcript"),
            attachmentText.joinToString(" "),
        ).filter(String::isNotBlank)
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private const val MAX_ENTRIES = 12
    private val MIGRATION_TAGS = setOf("旧日记迁移", "日记迁移", "迁移", "导入")
    private val SIGNAL_WORDS = listOf(
        "妈妈", "爸爸", "家人", "想念", "舍不得", "难过",
        "高兴", "安心", "担心", "累", "陪", "第一次", "决定",
        "记得", "终于", "一直", "告别", "骑行", "朋友",
    )
}
