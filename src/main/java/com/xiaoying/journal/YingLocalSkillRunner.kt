package com.xiaoying.journal

import java.time.LocalDate
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class YingLocalSkillAnswer(
    val skillId: String,
    val message: String,
    val citations: JSONArray,
    val draft: YingLocalSkillDraft? = null,
    val coverage: JSONObject? = null,
)

data class YingLocalSkillDraft(
    val title: String,
    val body: String,
    val tags: List<String>,
)

class YingLocalSkillRunner(
    private val skills: YingSkillStore? = null,
    private val timeline: () -> JSONObject,
) {
    fun run(
        requestedSkillIds: Set<String>,
        prompt: String,
        context: JSONObject,
    ): YingLocalSkillAnswer? {
        val effectiveIds = if (requestedSkillIds.isNotEmpty()) {
            requestedSkillIds
        } else {
            inferFromPrompt(prompt)
        }
        val workflow = effectiveIds
            .mapNotNull { id -> skills?.find(id) }
        val researchWorkflow = workflow.firstOrNull {
            it.workflow?.optString("type") == "research-note"
        }
        val periodWorkflow = workflow.firstOrNull {
            it.workflow?.optString("type") == "period-review"
        }
        return when {
            researchWorkflow != null ->
                researchNote(researchWorkflow, prompt, context)
            periodWorkflow != null ->
                periodReview(periodWorkflow, prompt, context)
            "travel-recap" in effectiveIds ->
                travelRecap(prompt)
            "daily-reflection" in effectiveIds ->
                dailyReflection(context)
            else -> null
        }
    }

    private fun inferFromPrompt(prompt: String): Set<String> {
        val lower = prompt.lowercase()
        return buildSet {
            if (
                "travel recap" in lower ||
                (
                    Regex("""摩旅|骑行|路线""").containsMatchIn(prompt) &&
                        Regex("""回顾|整理|总结|recap""")
                            .containsMatchIn(prompt)
                    )
            ) {
                add("travel-recap")
            }
            if (
                "daily reflection" in lower ||
                (
                    Regex("""今日回顾|每日回顾|今天总结""")
                        .containsMatchIn(prompt)
                    )
            ) {
                add("daily-reflection")
            }
            if (
                "weekly review" in lower ||
                Regex("""周回顾|每周回顾|一周总结|period review""")
                    .containsMatchIn(prompt)
            ) {
                add("weekly-review")
            }
            if (
                "research note" in lower ||
                Regex(
                    """整理(?:这份|这篇|这个)?(?:资料|文章|文档|截图)|""" +
                        """提取(?:摘要|要点|待办|标签)|""" +
                        """生成(?:研究)?笔记草稿""",
                ).containsMatchIn(prompt)
            ) {
                add("research-note-studio")
            }
        }
    }

    private fun researchNote(
        skill: YingInstalledSkill,
        prompt: String,
        context: JSONObject,
    ): YingLocalSkillAnswer {
        val attachments = context.optJSONArray("attachmentContext")
            ?: JSONArray()
        val attachmentText = buildList {
            for (index in 0 until attachments.length()) {
                val item = attachments.optJSONObject(index) ?: continue
                item.optString("text").trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }.joinToString("\n\n")
        val selection = context.optJSONObject("selection")
            ?.optString("text")
            .orEmpty()
            .trim()
        val current = context.optJSONObject("currentPost")
        val currentBody = current
            ?.optString("body")
            .orEmpty()
            .trim()
        val source = listOf(
            attachmentText,
            selection,
            currentBody,
        ).firstOrNull(String::isNotBlank)
            ?: prompt.trim()
        val title = sourceTitle(
            source = source,
            prompt = prompt,
            context = context,
        )
        val sentences = sentences(source)
        val summary = sentences.take(4)
            .joinToString(" ")
            .take(900)
            .ifBlank { source.take(900) }
        val keyPoints = sentences
            .distinct()
            .take(6)
            .map { "- ${it.take(360)}" }
            .ifEmpty { listOf("- Source contains no additional points.") }
        val todos = sentenceCandidates(source)
            .filter(::looksLikeTodo)
            .distinct()
            .take(8)
            .map { "- [ ] ${it.take(360)}" }
        val tags = researchTags(source, current, context)
        val related = relatedNotes(source, context)
        val citations = context.optJSONArray("citations")
            ?: JSONArray()
        val body = buildString {
            append("# ").append(title).append("\n\n")
            append("> ").append(summary).append("\n\n")
            append("## 摘要\n\n").append(summary).append("\n\n")
            append("## 要点\n\n")
            appendLine(keyPoints.joinToString("\n"))
            append("\n## 待办\n\n")
            appendLine(
                if (todos.isEmpty()) {
                    "- [ ] Review the source and confirm next steps."
                } else {
                    todos.joinToString("\n")
                },
            )
            if (tags.isNotEmpty()) {
                append("\n## 标签\n\n")
                appendLine(tags.joinToString(" ") { "#$it" })
            }
            if (related.isNotEmpty()) {
                append("\n## 相关帖子\n\n")
                appendLine(related.joinToString("\n"))
            }
        }.trim()
        val message = buildString {
            appendLine("Research Note Studio")
            appendLine()
            appendLine("摘要：$summary")
            appendLine()
            appendLine(
                "待办：" + if (todos.isEmpty()) {
                    "已生成一个待确认事项"
                } else {
                    "${todos.size} 项"
                },
            )
            appendLine(
                "标签：" + tags.joinToString(" ") {
                    "#$it"
                }.ifBlank { "未识别到可靠标签" },
            )
            appendLine(
                "相关帖子：" + related.size,
            )
            append("已生成可编辑的本地草稿。")
        }
        return YingLocalSkillAnswer(
            skillId = skill.id,
            message = message,
            citations = citations,
            draft = YingLocalSkillDraft(
                title = title,
                body = body,
                tags = tags,
            ),
        )
    }

    private fun sourceTitle(
        source: String,
        prompt: String,
        context: JSONObject,
    ): String {
        Regex("(?m)^#\\s+(.+)$").find(source)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.take(120)
            ?.takeIf(String::isNotBlank)
            ?.let { return it }
        val attachmentName = context.optJSONArray("attachmentContext")
            ?.optJSONObject(0)
            ?.optString("name")
            .orEmpty()
            .trim()
        if (attachmentName.isNotBlank()) {
            return attachmentName.substringBeforeLast('.')
                .replace('-', ' ')
                .replace('_', ' ')
                .replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase() else it.toString()
                }
                .take(120)
        }
        val date = context.optJSONObject("now")
            ?.optString("localDate")
            .orEmpty()
        return if (date.isBlank()) "Research Note" else "Research Note · $date"
    }

    private fun sentences(source: String): List<String> =
        source.replace("\r\n", "\n")
            .split(
                Regex(
                    """(?<=[。！？!?])|(?<=\.)\s+|\n{2,}""",
                ),
            )
            .map {
                it.replace(Regex("\\s+"), " ").trim()
            }
            .filter {
                it.length >= 12 &&
                    !it.startsWith("#") &&
                    !it.startsWith("Source:")
            }
            .distinct()

    private fun sentenceCandidates(source: String): List<String> =
        source.replace("\r\n", "\n")
            .split(Regex("""(?<=[。！？!?])|(?<=\.)\s+|\n+"""))
            .map {
                it.replace(Regex("^\\s*[-*]\\s+"), "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            .filter { it.length >= 8 }

    private fun looksLikeTodo(value: String): Boolean =
        Regex(
            """(?i)\b(?:todo|next|must|remember|review|compare|follow\s*up|prepare)\b|""" +
                """待办|记得|需要|下一步|准备|确认|比较|复核|跟进|完成""",
        ).containsMatchIn(value)

    private fun researchTags(
        source: String,
        current: JSONObject?,
        context: JSONObject,
    ): List<String> {
        val tags = linkedSetOf<String>()
        fun addTag(value: String) {
            val clean = value.trim().removePrefix("#").take(40)
            if (clean.isNotBlank()) tags += clean
        }
        current?.optJSONArray("tags")?.let {
            for (index in 0 until it.length()) addTag(it.optString(index))
        }
        val retrieved = context.optJSONArray("retrieved") ?: JSONArray()
        val timelineById = items(timeline())
            .associateBy {
                it.optString("id").ifBlank {
                    it.optString("client_entry_id")
                }
            }
        for (index in 0 until retrieved.length()) {
            val entryId = retrieved.optJSONObject(index)
                ?.optString("entryId")
                .orEmpty()
            val entry = timelineById[entryId] ?: continue
            val entryTags = entry.optJSONArray("tags") ?: continue
            for (tagIndex in 0 until entryTags.length()) {
                addTag(entryTags.optString(tagIndex))
            }
        }
        Regex("[A-Za-z][A-Za-z0-9_-]{3,20}")
            .findAll(source)
            .map { it.value.lowercase() }
            .filter { it !in TAG_STOP_WORDS }
            .take(6)
            .forEach(::addTag)
        return tags.take(8)
    }

    private fun relatedNotes(
        source: String,
        context: JSONObject,
    ): List<String> {
        val timelineById = items(timeline())
            .associateBy {
                it.optString("id").ifBlank {
                    it.optString("client_entry_id")
                }
            }
        val sourceTokens = relevanceTokens(source)
        val related = context.optJSONArray("retrieved") ?: JSONArray()
        return buildList {
            for (index in 0 until related.length()) {
                val item = related.optJSONObject(index) ?: continue
                val entryId = item.optString("entryId").trim()
                if (entryId.isBlank()) continue
                val entry = timelineById[entryId]
                val entryText = listOf(
                    entry?.optString("body").orEmpty(),
                    entry?.optString("transcript").orEmpty(),
                    item.optString("text"),
                ).joinToString(" ")
                if (
                    sourceTokens.intersect(
                        relevanceTokens(entryText),
                    ).isEmpty()
                ) {
                    continue
                }
                val date = entry?.optString("local_date")
                    .orEmpty()
                val excerpt = item.optString("text")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(90)
                val label = listOf(
                    item.optString("citationId"),
                    date,
                    excerpt,
                ).filter(String::isNotBlank)
                    .joinToString(" · ")
                add("- [$label](xiaoying://journal/$entryId)")
                if (size >= 3) break
            }
        }.distinct()
    }

    private fun relevanceTokens(value: String): Set<String> = buildSet {
        Regex("[A-Za-z][A-Za-z0-9_-]{3,30}")
            .findAll(value)
            .map { it.value.lowercase() }
            .filter { it !in TAG_STOP_WORDS }
            .forEach(::add)
        Regex("\\p{IsHan}{2,}")
            .findAll(value)
            .forEach { match ->
                val text = match.value
                if (text.length <= 8) add(text)
                if (text.length >= 4) {
                    for (index in 0..text.length - 2) {
                        add(text.substring(index, index + 2))
                    }
                }
            }
    }

    private fun periodReview(
        skill: YingInstalledSkill,
        prompt: String,
        context: JSONObject,
    ): YingLocalSkillAnswer {
        val parameters = context.optJSONObject("skillParameters")
            ?: JSONObject()
        val days = parameterDays(parameters, prompt)
        val end = runCatching {
            LocalDate.parse(
                context.optJSONObject("now")
                    ?.optString("localDate")
                    .orEmpty(),
            )
        }.getOrElse { LocalDate.now() }
        val start = end.minusDays((days - 1).toLong())
        val focus = parameterFocus(parameters, prompt)
        val all = items(timeline())
            .filter { entry ->
                val date = runCatching {
                    LocalDate.parse(entry.optString("local_date"))
                }.getOrNull()
                date != null && !date.isBefore(start) && !date.isAfter(end)
            }
            .sortedBy { it.optString("created_at_utc") }
        val matched = if (focus.isBlank()) {
            all
        } else {
            all.filter { entry ->
                val haystack = listOf(
                    entry.optString("body"),
                    entry.optString("transcript"),
                    entry.optString("place_name"),
                    entry.optString("tags"),
                ).joinToString(" ")
                haystack.contains(focus, ignoreCase = true)
            }
        }
        val ranked = selectReviewEvidence(matched, MAX_PERIOD_REVIEW_ENTRIES)
        val coverage = reviewCoverage(
            total = all.size,
            eligible = matched.size,
            included = ranked.size,
            focus = focus,
            maxEntries = MAX_PERIOD_REVIEW_ENTRIES,
        )
        val citations = JSONArray()
        val lines = mutableListOf(
            "${skill.title} · last $days days",
            "$start – $end",
        )
        if (focus.isNotBlank()) {
            lines += "Focus: $focus"
        }
        val places = ranked.mapNotNull {
            it.optString("place_name").trim()
                .takeIf(String::isNotBlank)
        }.distinct()
        val journalDays = ranked.mapNotNull {
            it.optString("local_date").takeIf(String::isNotBlank)
        }.distinct()
        lines += "${ranked.size} entries · ${journalDays.size} days · " +
            "${places.size} places"
        if (focus.isNotBlank()) {
            lines += "Focus matched ${matched.size} of ${all.size} entries " +
                "in this period."
        }
        if (coverage.optInt("omitted_count") > 0) {
            lines += "Coverage: ${coverage.optInt("included_count")} of " +
                "${coverage.optInt("eligible_count")} matched entries cited; " +
                "${coverage.optInt("omitted_count")} extra entries omitted " +
                "after daily coverage plus recent fill."
        }
        ranked.forEachIndexed { index, entry ->
            val label = "J${index + 1}"
            val details = buildList {
                entry.optString("local_date").takeIf(String::isNotBlank)
                    ?.let(::add)
                entry.optString("place_name").takeIf(String::isNotBlank)
                    ?.let(::add)
                entry.optString("mood").takeIf(String::isNotBlank)
                    ?.let(::add)
            }.joinToString(" · ")
            val body = entry.optString("body")
                .ifBlank { entry.optString("transcript") }
                .replace(Regex("\\s+"), " ")
                .trim()
            lines += "- [$label] $details"
            if (body.isNotBlank()) lines += "  ${body.take(240)}"
            citations.put(
                citation(
                    label,
                    entry,
                    listOf(details, body).filter(String::isNotBlank)
                        .joinToString("：")
                        .take(380),
                ),
            )
        }
        if (ranked.isEmpty()) {
            lines += "- No journal entries were found in this period."
        }
        return YingLocalSkillAnswer(
            skillId = skill.id,
            message = lines.joinToString("\n"),
            citations = citations,
            coverage = coverage,
        )
    }

    private fun parameterDays(
        parameters: JSONObject,
        prompt: String,
    ): Int {
        val explicit = parameters.optInt("days", 0)
            .takeIf { it > 0 }
        val chinese = Regex("""(\d{1,2})\s*天""")
            .find(prompt)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        val english = Regex(
            """(?:last|past)\s+(\d{1,2})\s+days?""",
            RegexOption.IGNORE_CASE,
        ).find(prompt)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        return (explicit ?: chinese ?: english ?: 7)
            .coerceIn(1, 31)
    }

    private fun parameterFocus(
        parameters: JSONObject,
        prompt: String,
    ): String {
        val explicit = parameters.optString("focus").trim()
        if (explicit.isNotBlank()) return explicit.take(120)
        val match = Regex(
            """(?:关注|关于|focus(?:\s+on)?)[:：\s]+(.{1,120})""",
            RegexOption.IGNORE_CASE,
        ).find(prompt)
        return match?.groupValues?.getOrNull(1)
            ?.trim()
            ?.take(120)
            .orEmpty()
    }

    private fun travelRecap(prompt: String): YingLocalSkillAnswer {
        val all = items(timeline())
        val placeNames = all.mapNotNull {
            it.optString("place_name").trim()
                .takeIf(String::isNotBlank)
        }.distinct()
        val requestedPlace = placeNames
            .sortedByDescending(String::length)
            .firstOrNull { it in prompt }
        val matched = all
            .filter { entry ->
                val route = entry.optJSONObject("route")
                    ?: entry.optJSONObject("route_metadata")
                val place = entry.optString("place_name")
                val matchesPlace = requestedPlace == null ||
                    place == requestedPlace ||
                    entry.optString("body").contains(requestedPlace) ||
                    entry.optString("transcript").contains(requestedPlace)
                route != null ||
                    (matchesPlace && place.isNotBlank()) ||
                    (
                        requestedPlace != null &&
                            (
                                entry.optString("body")
                                    .contains(requestedPlace) ||
                                    entry.optString("transcript")
                                        .contains(requestedPlace)
                                )
                        )
            }
            .distinctBy {
                it.optString("id").ifBlank {
                    it.optString("client_entry_id")
                }
            }
            .sortedBy {
                it.optString("created_at_utc")
            }
        val selected = selectReviewEvidence(
            matched,
            MAX_TRAVEL_RECAP_ENTRIES,
        )
        val coverage = reviewCoverage(
            total = all.size,
            eligible = matched.size,
            included = selected.size,
            focus = requestedPlace.orEmpty(),
            maxEntries = MAX_TRAVEL_RECAP_ENTRIES,
        )
        val citations = JSONArray()
        val lines = mutableListOf(
            if (requestedPlace.isNullOrBlank()) {
                "Travel Recap"
            } else {
                "$requestedPlace · Travel Recap"
            },
            "来自本机真实路线和地点记录：",
        )
        if (matched.isNotEmpty()) {
            lines += "Coverage: ${selected.size} of ${matched.size} " +
                "matched records cited."
            if (coverage.optInt("omitted_count") > 0) {
                lines += "Selection used daily coverage plus recent fill; " +
                    "${coverage.optInt("omitted_count")} extra records " +
                    "were omitted."
            }
        }
        selected.forEachIndexed { index, entry ->
            val label = "J${index + 1}"
            val route = entry.optJSONObject("route")
                ?: entry.optJSONObject("route_metadata")
            val details = buildList {
                entry.optString("local_date").takeIf(String::isNotBlank)
                    ?.let(::add)
                entry.optString("place_name").takeIf(String::isNotBlank)
                    ?.let(::add)
                route?.let(::routeSummary)?.takeIf(String::isNotBlank)
                    ?.let(::add)
            }.joinToString(" · ")
            val body = entry.optString("body")
                .ifBlank { entry.optString("transcript") }
                .replace(Regex("\\s+"), " ")
                .trim()
            lines += "- [$label] $details"
            if (body.isNotBlank()) {
                lines += "  ${body.take(240)}"
            }
            citations.put(
                citation(
                    label,
                    entry,
                    listOf(details, body).filter(String::isNotBlank)
                        .joinToString("：")
                        .take(380),
                ),
            )
        }
        if (selected.isEmpty()) {
            lines += "- 没有找到匹配的真实路线或地点记录。"
        }
        return YingLocalSkillAnswer(
            skillId = "travel-recap",
            message = lines.joinToString("\n"),
            citations = citations,
            coverage = coverage,
        )
    }

    private fun routeSummary(route: JSONObject): String {
        val distanceMeters = route.optDouble("distance_m", 0.0)
        val distanceKm = route.optDouble("distance_km", 0.0)
            .takeIf { it > 0.0 }
            ?: (distanceMeters / 1000.0).takeIf { it > 0.0 }
        val durationSeconds = route.optLong("duration_s", 0L)
            .takeIf { it > 0L }
            ?: route.optLong("duration_seconds", 0L)
                .takeIf { it > 0L }
        val points = route.optJSONArray("preview_points")?.length()
            ?: route.optInt("point_count", 0)
        return buildList {
            if (distanceKm != null) {
                add(String.format(Locale.US, "%.1f km", distanceKm))
            }
            if (durationSeconds != null) {
                val hours = durationSeconds / 3600
                val minutes = (durationSeconds % 3600) / 60
                add(if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m")
            }
            if (points > 0) add("$points points")
        }.joinToString(" · ")
    }

    private fun selectReviewEvidence(
        candidates: List<JSONObject>,
        maxEntries: Int,
    ): List<JSONObject> {
        if (candidates.size <= maxEntries) return candidates
        val chosen = mutableListOf<JSONObject>()
        val chosenKeys = mutableSetOf<String>()
        val days = candidates
            .groupBy { it.optString("local_date") }
            .toSortedMap()
            .values
            .toList()
        if (days.size >= maxEntries) {
            for (slot in 0 until maxEntries) {
                val index = (
                    slot.toDouble() *
                        (days.lastIndex.toDouble()) /
                        (maxEntries - 1).toDouble()
                    ).toInt().coerceIn(days.indices)
                val entry = days[index].last()
                if (chosenKeys.add(reviewEntryKey(entry))) chosen += entry
            }
        } else {
            days.forEach { day ->
                val entry = day.last()
                if (chosenKeys.add(reviewEntryKey(entry))) chosen += entry
            }
        }
        candidates.asReversed().forEach { entry ->
            if (chosen.size >= maxEntries) return@forEach
            if (chosenKeys.add(reviewEntryKey(entry))) chosen += entry
        }
        return chosen
            .sortedBy { it.optString("created_at_utc") }
            .take(maxEntries)
    }

    private fun reviewEntryKey(entry: JSONObject): String =
        entry.optString("id").ifBlank {
            entry.optString("client_entry_id")
        }.ifBlank {
            entry.optString("local_date") + "|" +
                entry.optString("created_at_utc") + "|" +
                entry.optString("body").take(80)
        }

    private fun reviewCoverage(
        total: Int,
        eligible: Int,
        included: Int,
        focus: String,
        maxEntries: Int,
    ): JSONObject = JSONObject()
        .put("total_entry_count", total)
        .put("eligible_count", eligible)
        .put("included_count", included)
        .put("omitted_count", (eligible - included).coerceAtLeast(0))
        .put(
            "selection_strategy",
            if (eligible <= maxEntries) {
                "all"
            } else {
                "daily-coverage-plus-recent"
            },
        )
        .put("focus", focus)

    private fun dailyReflection(
        context: JSONObject,
    ): YingLocalSkillAnswer {
        val date = runCatching {
            LocalDate.parse(
                context.optJSONObject("now")
                    ?.optString("localDate")
                    .orEmpty(),
            )
        }.getOrElse { LocalDate.now() }
            .toString()
        val summary = JournalLocalMemory.summary(
            timeline(),
            date,
            date,
        )
        val citations = JSONArray()
        val source = summary.optJSONArray("citations") ?: JSONArray()
        for (index in 0 until source.length()) {
            val value = source.optJSONObject(index) ?: continue
            val id = value.optString("label").ifBlank {
                "J${index + 1}"
            }
            citations.put(
                JSONObject()
                    .put("id", id)
                    .put("entryId", value.optString("entry_id"))
                    .put("date", value.optString("local_date"))
                    .put("excerpt", value.optString("excerpt")),
            )
        }
        return YingLocalSkillAnswer(
            skillId = "daily-reflection",
            message = summary.optString("summary")
                .ifBlank { "今天没有随记。" },
            citations = citations,
        )
    }

    private fun items(payload: JSONObject): List<JSONObject> {
        val source = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun citation(
        id: String,
        entry: JSONObject,
        excerpt: String,
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("entryId", entry.optString("id"))
        .put("date", entry.optString("local_date"))
        .put("excerpt", excerpt)

    private companion object {
        const val MAX_PERIOD_REVIEW_ENTRIES = 20
        const val MAX_TRAVEL_RECAP_ENTRIES = 10
        val TAG_STOP_WORDS = setOf(
            "the",
            "and",
            "with",
            "this",
            "that",
            "from",
            "into",
            "were",
            "was",
            "for",
            "have",
            "will",
            "next",
            "review",
            "source",
            "began",
            "spring",
        )
    }
}
