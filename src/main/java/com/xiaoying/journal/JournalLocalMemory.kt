package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object JournalLocalMemory {
    fun search(
        payload: JSONObject,
        query: String,
        limit: Int = 20,
        semantic: JournalSemanticRetriever? = null,
    ): JSONObject {
        val clean = query.trim()
        require(clean.isNotBlank()) { "Search query is required" }
        val lexicalHits = rank(payload, clean)
            .associateBy { it.getJSONObject("entry").optString("id") }
        val semanticScores = semantic?.let { retriever ->
            runCatching { retriever.retrieve(payload, clean) }
                .getOrDefault(emptyMap())
        }.orEmpty()
        val hits = if (semanticScores.isNotEmpty()) {
            rankHybrid(payload, lexicalHits, semanticScores)
        } else {
            lexicalHits.values.sortedWith(
                compareByDescending<JSONObject> {
                    it.optDouble("score")
                }.thenByDescending {
                    it.getJSONObject("entry")
                        .optString("created_at_utc")
                },
            )
        }.take(limit.coerceIn(1, 50))
        return JSONObject()
            .put("query", clean)
            .put(
                "retrieval_mode",
                if (semanticScores.isNotEmpty()) "semantic" else "lexical",
            )
            .put(
                "fusion_mode",
                if (semanticScores.isNotEmpty()) "rrf" else "none",
            )
            .put("semantic_rerank", semanticScores.isNotEmpty())
            .put(
                "items",
                JSONArray().apply {
                    hits.forEach { put(it) }
                },
            )
    }

    fun ask(
        payload: JSONObject,
        question: String,
        limit: Int = 8,
        semantic: JournalSemanticRetriever? = null,
    ): JSONObject {
        val clean = question.trim()
        require(clean.isNotBlank()) { "Question is required" }
        val search = search(
            payload,
            clean,
            limit = 50,
            semantic = semantic,
        )
        val hits = (search.optJSONArray("items") ?: JSONArray())
            .let { source ->
                buildList {
                    for (index in 0 until source.length()) {
                        source.optJSONObject(index)?.let(::add)
                    }
                }
            }
            .ifEmpty {
                if (search.optString("retrieval_mode") == "semantic") {
                    return@ifEmpty emptyList()
                }
                items(payload)
                    .sortedByDescending { it.optString("created_at_utc") }
                    .take(limit.coerceIn(1, 12))
                    .map { entry ->
                        JSONObject()
                            .put("entry", entry)
                            .put("score", 0.0)
                            .put("reason", "最近随记")
                            .put("excerpt", entryText(entry).take(360))
                    }
            }
            .take(limit.coerceIn(1, 12))
        if (hits.isEmpty()) {
            return JSONObject()
                .put("answer", "随记里没有找到可引用的相关内容。")
                .put("citations", JSONArray())
                .put("query", clean)
                .put("retrieval_mode", search.optString("retrieval_mode"))
        }
        val citations = JSONArray()
        val lines = mutableListOf("根据手机本地随记：")
        hits.forEachIndexed { index, hit ->
            val entry = hit.getJSONObject("entry")
            val label = "J${index + 1}"
            val excerpt = hit.optString("excerpt")
            lines.add("[$label] ${entry.optString("local_date")}：$excerpt")
            citations.put(citation(label, entry, excerpt))
        }
        return JSONObject()
            .put("answer", lines.joinToString("\n"))
            .put("citations", citations)
            .put("query", clean)
            .put("retrieval_mode", search.optString("retrieval_mode"))
    }

    fun summary(
        payload: JSONObject,
        startDate: String,
        endDate: String,
    ): JSONObject {
        val selected = items(payload)
            .filter {
                val date = it.optString("local_date")
                date >= startDate &&
                    date <= endDate &&
                    entryText(it).isNotBlank()
            }
            .sortedBy { it.optString("created_at_utc") }
        if (selected.isEmpty()) {
            return JSONObject()
                .put("summary", "这个时间段内没有随记。")
                .put("citations", JSONArray())
                .put("start_date", startDate)
                .put("end_date", endDate)
        }
        val citations = JSONArray()
        val lines = mutableListOf("$startDate 至 $endDate 的随记要点：")
        selected.take(30).forEachIndexed { index, entry ->
            val label = "J${index + 1}"
            val excerpt = entryText(entry).take(180)
            lines.add("[$label] ${entry.optString("local_date")}：$excerpt")
            citations.put(citation(label, entry, excerpt))
        }
        return JSONObject()
            .put("summary", lines.joinToString("\n"))
            .put("citations", citations)
            .put("start_date", startDate)
            .put("end_date", endDate)
    }

    fun review(
        payload: JSONObject,
        startDate: String,
        endDate: String,
    ): JSONObject {
        val summary = summary(payload, startDate, endDate)
        val selected = items(payload).filter {
            val date = it.optString("local_date")
            date >= startDate &&
                date <= endDate &&
                entryText(it).isNotBlank()
        }
        val tagCounts = linkedMapOf<String, Int>()
        selected.forEach { entry ->
            val tags = entry.optJSONArray("tags") ?: JSONArray()
            for (index in 0 until tags.length()) {
                val tag = tags.optString(index).trim()
                if (
                    tag.isNotBlank() &&
                    tag !in setOf("旧日记迁移", "日记迁移", "迁移", "导入")
                ) {
                    tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                }
            }
        }
        val topTags = JSONArray()
        tagCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(6)
            .forEach { (name, count) ->
                topTags.put(JSONObject().put("name", name).put("count", count))
            }
        val themes = JSONArray()
        for (tagIndex in 0 until topTags.length()) {
            val tag = topTags.getJSONObject(tagIndex)
            val name = tag.optString("name").trim()
            if (name.isBlank()) continue
            val tagged = selected.filter { entry ->
                val tags = entry.optJSONArray("tags") ?: JSONArray()
                (0 until tags.length()).any {
                    tags.optString(it).trim() == name
                }
            }
            if (tagged.isEmpty()) continue
            val citations = JSONArray()
            tagged.take(4).forEachIndexed { index, entry ->
                citations.put(
                    citation(
                        "J${index + 1}",
                        entry,
                        entryText(entry).take(220),
                    ),
                )
            }
            themes.put(
                JSONObject()
                    .put("name", name)
                    .put("count", tagged.size)
                    .put(
                        "summary",
                        "${tagged.size} 篇随记围绕「$name」；最早出现于 " +
                            tagged.first().optString("local_date") + "。",
                    )
                    .put("citations", citations),
            )
        }
        val prompts = JSONArray()
        reflectionPrompts(startDate, endDate, topTags).forEach(prompts::put)
        return summary
            .put("mode", "local")
            .put("entry_count", selected.size)
            .put(
                "active_days",
                selected.map { it.optString("local_date") }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .size,
            )
            .put("top_tags", topTags)
            .put("themes", themes)
            .put("theme_mode", "local")
            .put("prompts", prompts)
    }

    fun actions(
        payload: JSONObject,
        startDate: String,
        endDate: String,
    ): JSONObject {
        val actionable = listOf(
            "提醒", "记得", "别忘", "预约", "复诊", "复查",
            "住院", "出院", "买", "吃药", "服药", "打电话", "缴费",
            "交费", "拿药", "取药",
        )
        val goAction = Regex(
            "去(?:医院|火葬场|殡仪馆|公园|超市|银行|公司|学校|" +
                "机场|车站|药店|诊所|看|见|买|拿|办)",
        )
        val items = JSONArray()
        val seen = mutableSetOf<String>()
        items(payload)
            .filter {
                val itemDate = it.optString("local_date")
                itemDate >= startDate && itemDate <= endDate
            }
            .forEach { entry ->
                entryText(entry)
                    .split(Regex("[。！？!?\\n]+"))
                    .forEach { sentence ->
                        val text = sentence.trim()
                        if (
                            text.isBlank() ||
                            (
                                actionable.none(text::contains) &&
                                    !goAction.containsMatchIn(text)
                                )
                        ) {
                            return@forEach
                        }
                        val kind = when {
                            "药" in text || "服药" in text -> "medication"
                            "复诊" in text || "复查" in text -> "follow_up"
                            "预约" in text || "挂号" in text -> "appointment"
                            "提醒" in text || "记得" in text || "别忘" in text ->
                                "reminder"
                            else -> "task"
                        }
                        val dueAt = actionDueAt(text, entry.optString("local_date"))
                        val title = text.replace(
                            Regex("^(请|记得|提醒我|别忘记|别忘了)+"),
                            "",
                        ).take(300)
                        if (!seen.add("$kind|$title|$dueAt")) return@forEach
                        items.put(
                            JSONObject()
                                .put("kind", kind)
                                .put("title", title)
                                .put("due_at", dueAt)
                                .put("evidence", text.take(500))
                                .put(
                                    "citations",
                                    JSONArray().put(
                                        citation("", entry, text.take(360)),
                                    ),
                                ),
                        )
                    }
            }
        return JSONObject()
            .put("mode", "local")
            .put("items", items)
            .put("count", items.length())
    }

    fun counsel(messages: JSONArray): JSONObject {
        val userMessages = buildList {
            for (index in 0 until messages.length()) {
                val message = messages.optJSONObject(index) ?: continue
                if (message.optString("role") == "user") {
                    val content = message.optString("content").trim()
                    if (content.isNotBlank()) add(content)
                }
            }
        }
        if (userMessages.isEmpty()) {
            return JSONObject().put("mode", "local").put("reply", "")
        }
        val text = userMessages.last()
        val reply = when {
            listOf("累", "疲惫", "撑不住", "没力气").any(text::contains) ->
                "听起来你真的很累。先让这一刻被记下来，不用马上逼自己振作。"
            listOf("难过", "舍不得", "告别", "失去", "想念").any(text::contains) ->
                "这份难过和不舍很重。想说什么就慢慢写，我会陪你把它放在这里。"
            listOf("担心", "害怕", "焦虑", "不安").any(text::contains) ->
                "这件事让你心里一直悬着。先写下最担心的那一部分，或许会稍微清楚一点。"
            listOf("生气", "委屈", "烦", "气死").any(text::contains) ->
                "这件事让你很不好受。你的感受值得被看见，不必急着装作没事。"
            listOf("安心", "轻松", "高兴", "开心").any(text::contains) ->
                "能听出你心里松开了一点。把这份安稳留在随记里很好。"
            else ->
                "我听见了。先把此刻最真实的感受留下来，不必急着整理成答案。"
        }
        return JSONObject().put("mode", "local").put("reply", reply)
    }

    fun entryInsight(payload: JSONObject, entryId: String): JSONObject {
        val entry = items(payload)
            .firstOrNull { it.optString("id") == entryId }
            ?: throw IllegalArgumentException("Note was not found")
        require(!JournalAiAccessPolicy.isExcluded(entry)) {
            "AI is off for this note."
        }
        val text = entryText(entry)
        val date = entry.optString("local_date")
        val index = entities(payload)
        fun filtered(name: String): JSONArray {
            val source = index.optJSONArray(name) ?: JSONArray()
            return JSONArray().apply {
                for (position in 0 until source.length()) {
                    val item = source.optJSONObject(position) ?: continue
                    val citations = item.optJSONArray("citations")
                        ?: JSONArray()
                    val matches = (0 until citations.length()).any {
                        citations.optJSONObject(it)
                            ?.optString("entry_id") == entryId
                    }
                    if (matches) put(item)
                }
            }
        }
        val allActions = actions(payload, date, date)
            .optJSONArray("items") ?: JSONArray()
        val entryActions = JSONArray().apply {
            for (position in 0 until allActions.length()) {
                val item = allActions.optJSONObject(position) ?: continue
                val citations = item.optJSONArray("citations")
                    ?: JSONArray()
                val matches = (0 until citations.length()).any {
                    citations.optJSONObject(it)
                        ?.optString("entry_id") == entryId
                }
                if (matches) put(item)
            }
        }
        val title = text.split(Regex("[。！？!?\\n]+"))
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.take(48)
            .orEmpty()
        val topics = JSONArray()
        val tags = entry.optJSONArray("tags") ?: JSONArray()
        for (position in 0 until tags.length()) {
            val name = tags.optString(position).trim()
            if (
                name.isBlank() ||
                name in setOf("旧日记迁移", "日记迁移", "迁移", "导入")
            ) continue
            topics.put(
                JSONObject()
                    .put("name", name)
                    .put("count", 1)
                    .put(
                        "citations",
                        JSONArray().put(citation("J1", entry, text.take(360))),
                    ),
            )
        }
        return JSONObject()
            .put("mode", "local")
            .put("entry_id", entryId)
            .put("title", title)
            .put("summary", text.replace(Regex("\\s+"), " ").take(360))
            .put("people", filtered("people"))
            .put("places", filtered("places"))
            .put("events", filtered("events"))
            .put("topics", topics)
            .put("actions", entryActions)
            .put("action_mode", "local")
            .put("cloud_available", false)
            .put(
                "citations",
                JSONArray().put(citation("J1", entry, text.take(360))),
            )
    }

    fun related(
        payload: JSONObject,
        entryId: String,
        limit: Int = 3,
        semantic: JournalSemanticRetriever? = null,
    ): JSONObject {
        val all = items(payload).filter {
            !JournalAiAccessPolicy.isExcluded(it) &&
                it.optBoolean("is_archived", false) != true
        }
        val target = all.firstOrNull {
            it.optString("id") == entryId
        } ?: return JSONObject()
            .put("entryId", entryId)
            .put("items", JSONArray())
            .put("reason", "Note not found")
        val targetText = entryText(target)
        val targetTags = target.optJSONArray("tags")
            ?.let { values ->
                buildSet {
                    for (index in 0 until values.length()) {
                        values.optString(index).trim()
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
            }
            .orEmpty()
        val targetPlace = target.optString("place_name").trim()
        val targetDay = runCatching {
            LocalDate.parse(target.optString("local_date"))
        }.getOrNull()
        val query = buildString {
            append(targetText.take(1_500))
            if (targetTags.isNotEmpty()) {
                append(' ')
                append(targetTags.joinToString(" "))
            }
            if (targetPlace.isNotBlank()) {
                append(' ')
                append(targetPlace)
            }
        }.trim()
        val lexicalHits = if (query.isBlank()) {
            emptyMap()
        } else {
            runCatching {
                rank(payload, query)
                    .associateBy {
                        it.getJSONObject("entry").optString("id")
                    }
            }.getOrDefault(emptyMap())
        }
        val semanticScores = if (query.isBlank() || semantic == null) {
            emptyMap()
        } else {
            runCatching {
                semantic.retrieve(payload, query)
            }.getOrDefault(emptyMap())
        }
        val results = all.asSequence()
            .filter { it.optString("id") != entryId }
            .mapNotNull { candidate ->
                val candidateId = candidate.optString("id")
                val candidateTags = candidate.optJSONArray("tags")
                    ?.let { values ->
                        buildSet {
                            for (index in 0 until values.length()) {
                                values.optString(index).trim()
                                    .takeIf(String::isNotBlank)
                                    ?.let(::add)
                            }
                        }
                    }
                    .orEmpty()
                val sharedTags = targetTags.intersect(candidateTags)
                val samePlace = targetPlace.isNotBlank() &&
                    targetPlace == candidate.optString("place_name").trim()
                val candidateDay = runCatching {
                    LocalDate.parse(candidate.optString("local_date"))
                }.getOrNull()
                val sameDayEarlier = targetDay != null &&
                    candidateDay != null &&
                    candidateDay.year < targetDay.year &&
                    candidateDay.month == targetDay.month &&
                    candidateDay.dayOfMonth == targetDay.dayOfMonth
                val lexicalScore =
                    lexicalHits[candidateId]?.optDouble("score") ?: 0.0
                val semanticScore = semanticScores[candidateId] ?: 0.0
                if (
                    lexicalScore <= 0.0 &&
                    semanticScore <= 0.0 &&
                    sharedTags.isEmpty() &&
                    !samePlace &&
                    !sameDayEarlier
                ) {
                    return@mapNotNull null
                }
                val score =
                    semanticScore * 0.62 +
                        (lexicalScore / 20.0).coerceIn(0.0, 1.0) * 0.18 +
                        sharedTags.size.coerceAtMost(3) * 0.10 +
                        if (samePlace) 0.25 else 0.0 +
                        if (sameDayEarlier) 0.35 else 0.0
                val strongSemantic = semanticScore >= 0.58
                if (
                    !sameDayEarlier &&
                    !samePlace &&
                    sharedTags.size < 2 &&
                    !strongSemantic
                ) {
                    return@mapNotNull null
                }
                if (score < MIN_RELATED_SCORE) {
                    return@mapNotNull null
                }
                val reasons = buildList {
                    if (sameDayEarlier) add("往年同一天")
                    if (samePlace) add("同一地点")
                    if (sharedTags.isNotEmpty()) {
                        add("共同主题 " + sharedTags.take(2).joinToString("、"))
                    }
                    if (semanticScore >= MIN_SEMANTIC_SCORE) {
                        add("内容相近")
                    } else if (lexicalScore > 0.0) {
                        add("关键词相近")
                    }
                }
                JSONObject()
                    .put("id", candidateId)
                    .put("local_date", candidate.optString("local_date"))
                    .put("place_name", candidate.optString("place_name"))
                    .put(
                        "excerpt",
                        readableEntryExcerpt(candidate).take(180),
                    )
                    .put("reason", reasons.joinToString(" · "))
                    .put("score", score)
            }
            .sortedWith(
                compareByDescending<JSONObject> { it.optDouble("score") }
                    .thenByDescending { it.optString("local_date") },
            )
            .take(limit.coerceIn(1, 5))
            .toList()
        return JSONObject()
            .put("entryId", entryId)
            .put(
                "retrieval_mode",
                if (semanticScores.isNotEmpty()) {
                    "semantic+local"
                } else {
                    "local"
                },
            )
            .put("items", JSONArray().apply { results.forEach(::put) })
    }

    private fun reflectionPrompts(
        startDate: String,
        endDate: String,
        topTags: JSONArray,
    ): List<String> {
        val prompts = mutableListOf(
            "这段时间里，哪一刻最值得你慢下来记住？",
            "有没有一件反复出现的小事，正在悄悄影响你的选择？",
            "如果用三个词概括这段时间，你会选哪三个？",
            "这段时间里，你对谁或对自己多了一点理解？",
            "有什么话当时没有说出口，现在想怎样写下来？",
            "接下来一周，你最想主动照顾的一件事是什么？",
        )
        val selected = mutableListOf<String>()
        val topTag = topTags.optJSONObject(0)?.optString("name").orEmpty()
        if (topTag.isNotBlank()) {
            selected += "“$topTag”在这段时间反复出现。它对你意味着什么？"
        }
        val seed = (startDate + endDate).sumOf { it.code }
        val start = seed.mod(prompts.size)
        for (offset in prompts.indices) {
            val prompt = prompts[(start + offset) % prompts.size]
            if (prompt !in selected) selected += prompt
            if (selected.size == 3) break
        }
        return selected
    }

    fun entities(payload: JSONObject): JSONObject {
        val topics = linkedMapOf<String, MutableList<JSONObject>>()
        val people = linkedMapOf<String, MutableList<JSONObject>>()
        val places = linkedMapOf<String, MutableList<JSONObject>>()
        val events = linkedMapOf<String, MutableList<JSONObject>>()
        val roles = listOf(
            "家人", "妈妈", "爸爸", "爷爷", "奶奶", "阿姨",
            "叔叔", "老师", "医生", "大夫", "主任", "护士",
        )
        val eventWords = listOf(
            "复诊", "复查", "住院", "出院", "检查", "就医",
            "火葬", "告别", "祭奠", "生日", "旅行", "搬家", "面试",
        )
        val placePattern = Regex(
            "(?:去|到|在|从|回)" +
                "([\\u3400-\\u9fff]{0,12}(?:医院|公园|小区|广场|" +
                "中心|大学|学校|车站|机场|街道|镇|区|市|省|" +
                "火葬场|殡仪馆|教堂|寺|庙))",
        )
        items(payload).forEach { entry ->
            val tags = entry.optJSONArray("tags") ?: JSONArray()
            for (index in 0 until tags.length()) {
                val name = tags.optString(index).trim()
                if (name.isNotBlank()) {
                    topics.getOrPut(name) { mutableListOf() }.add(entry)
                }
            }
            val text = entryText(entry)
            roles.forEach { role ->
                if (role in text) {
                    people.getOrPut(role) { mutableListOf() }.add(entry)
                }
            }
            placePattern.findAll(text).forEach { match ->
                places.getOrPut(match.groupValues[1]) { mutableListOf() }
                    .add(entry)
            }
            eventWords.forEach { event ->
                if (event in text) {
                    events.getOrPut(event) { mutableListOf() }.add(entry)
                }
            }
        }
        return JSONObject()
            .put("mode", "local")
            .put("people", localEntityRows(people))
            .put("places", localEntityRows(places))
            .put("events", localEntityRows(events))
            .put(
                "topics",
                JSONArray().apply {
                    topics.entries
                        .sortedWith(
                            compareByDescending<Map.Entry<String, List<JSONObject>>> {
                                it.value.size
                            }.thenBy { it.key },
                        )
                        .forEach { (name, entries) ->
                            put(
                                JSONObject()
                                    .put("name", name)
                                    .put("count", entries.size)
                                    .put(
                                        "citations",
                                        JSONArray().apply {
                                            entries.take(12).forEach {
                                                put(
                                                    citation(
                                                        "",
                                                        it,
                                                        entryText(it).take(180),
                                                    ),
                                                )
                                            }
                                        },
                                    ),
                            )
                        }
                },
            )
    }

    private fun localEntityRows(
        values: Map<String, List<JSONObject>>,
    ): JSONArray = JSONArray().apply {
        values.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<JSONObject>>> {
                    it.value.size
                }.thenBy { it.key },
            )
            .forEach { (name, entries) ->
                put(
                    JSONObject()
                        .put("name", name)
                        .put("count", entries.size)
                        .put("summary", "")
                        .put(
                            "citations",
                            JSONArray().apply {
                                entries.take(12).forEach { entry ->
                                    put(
                                        citation(
                                            "",
                                            entry,
                                            entryText(entry).take(220),
                                        ),
                                    )
                                }
                            },
                        ),
                )
            }
    }

    private fun actionDueAt(text: String, dateKey: String): String {
        var day = runCatching { LocalDate.parse(dateKey) }
            .getOrElse { LocalDate.now() }
        val explicit = Regex("(20\\d{2})-(\\d{1,2})-(\\d{1,2})").find(text)
        val monthDay = Regex("(\\d{1,2})月(\\d{1,2})日?").find(text)
        if (explicit != null) {
            day = runCatching {
                LocalDate.of(
                    explicit.groupValues[1].toInt(),
                    explicit.groupValues[2].toInt(),
                    explicit.groupValues[3].toInt(),
                )
            }.getOrDefault(day)
        } else if (monthDay != null) {
            day = runCatching {
                LocalDate.of(
                    day.year,
                    monthDay.groupValues[1].toInt(),
                    monthDay.groupValues[2].toInt(),
                )
            }.getOrDefault(day)
        } else if ("后天" in text) {
            day = day.plusDays(2)
        } else if ("明天" in text || "明日" in text) {
            day = day.plusDays(1)
        } else {
            val weekday = Regex("(?:下|本)?周([一二三四五六日天])")
                .find(text)
            if (weekday != null) {
                val values = mapOf(
                    "一" to 0, "二" to 1, "三" to 2, "四" to 3,
                    "五" to 4, "六" to 5, "日" to 6, "天" to 6,
                )
                var monday = day.minusDays(
                    day.dayOfWeek.value.toLong() - 1,
                )
                if ("下" in weekday.value) monday = monday.plusWeeks(1)
                day = monday.plusDays(
                    values[weekday.groupValues[1]]!!.toLong(),
                )
            }
        }
        val clock = Regex("(\\d{1,2})(?:点|:：)(半|\\d{1,2}分?)?").find(text)
        val hasDate = listOf("明天", "明日", "今天", "今日", "后天", "周", "月", "日")
            .any(text::contains)
        if (clock == null && !hasDate) return ""
        val hour = clock?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = when (clock?.groupValues?.get(2).orEmpty()) {
            "半" -> 30
            "" -> 0
            else -> clock?.groupValues?.get(2)
                .orEmpty()
                .filter(Char::isDigit)
                .toIntOrNull()
                ?.coerceIn(0, 59) ?: 0
        }
        return LocalDateTime.of(day, LocalTime.of(hour, minute))
            .atZone(ZoneId.of("Asia/Shanghai"))
            .toOffsetDateTime()
            .toString()
    }

    private fun rank(
        payload: JSONObject,
        query: String,
    ): List<JSONObject> {
        val normalized = query.lowercase()
        val tokens = tokens(normalized)
        return items(payload).mapNotNull { entry ->
            val body = entry.optString("body")
            val bodyLower = body.lowercase()
            val transcript = entry.optString("transcript")
            val tags = entry.optJSONArray("tags")?.joinStrings().orEmpty()
            val files = entry.optJSONArray("attachments")?.let { attachments ->
                buildList {
                    for (index in 0 until attachments.length()) {
                        val file = attachments.optJSONObject(index)
                            ?: continue
                        add(file.optString("file_name"))
                        add(file.optString("extracted_text"))
                        add(file.optString("transcript"))
                        add(file.optString("summary"))
                    }
                }.joinToString(" ")
            }.orEmpty()
            val place = listOf(
                entry.optString("place_name"),
                entry.optString("place_address"),
                entry.optString("place_city"),
            ).joinToString(" ")
            val searchable = buildString {
                append(bodyLower)
                append(' ')
                append(transcript.lowercase())
                append(' ')
                append(tags.lowercase())
                append(' ')
                append(files.lowercase())
                append(' ')
                append(place.lowercase())
            }
            var score = 0.0
            if (normalized in searchable) score += 12.0
            tokens.forEach { token ->
                val count = countOccurrences(searchable, token)
                score += minOf(6, count) *
                    if (token in bodyLower) 3.0 else 1.5
            }
            if (score <= 0.0) return@mapNotNull null
            JSONObject()
                .put("entry", entry)
                .put("score", score)
                .put("reason", "本地关键词匹配")
                .put("excerpt", entryText(entry).take(360))
        }.sortedWith(
            compareByDescending<JSONObject> { it.optDouble("score") }
                .thenByDescending {
                    it.getJSONObject("entry").optString("created_at_utc")
                },
        )
    }

    private fun countOccurrences(
        searchable: String,
        token: String,
        limit: Int = 6,
    ): Int {
        if (token.isEmpty()) return 0
        var count = 0
        var offset = 0
        while (count < limit) {
            val found = searchable.indexOf(token, offset)
            if (found < 0) break
            count += 1
            offset = found + token.length
        }
        return count
    }

    private fun rankHybrid(
        payload: JSONObject,
        lexicalHits: Map<String, JSONObject>,
        semanticScores: Map<String, Double>,
    ): List<JSONObject> {
        data class Candidate(
            val entry: JSONObject,
            val id: String,
            val lexical: JSONObject?,
            val lexicalScore: Double,
            val semanticScore: Double,
        )
        val candidates = items(payload).mapNotNull { entry ->
            val id = entry.optString("id")
            val lexical = lexicalHits[id]
            val semanticScore = semanticScores[id] ?: 0.0
            if (
                lexical == null &&
                semanticScore < MIN_SEMANTIC_SCORE
            ) {
                null
            } else {
                Candidate(
                    entry = entry,
                    id = id,
                    lexical = lexical,
                    lexicalScore =
                        lexical?.optDouble("score") ?: 0.0,
                    semanticScore = semanticScore,
                )
            }
        }
        val semanticRanks = candidates
            .filter { it.semanticScore >= MIN_SEMANTIC_SCORE }
            .sortedWith(
                compareByDescending<Candidate> { it.semanticScore }
                    .thenBy { it.id },
            )
            .mapIndexed { index, candidate ->
                candidate.id to (index + 1)
            }
            .toMap()
        val lexicalRanks = candidates
            .filter { it.lexical != null }
            .sortedWith(
                compareByDescending<Candidate> { it.lexicalScore }
                    .thenBy { it.id },
            )
            .mapIndexed { index, candidate ->
                candidate.id to (index + 1)
            }
            .toMap()
        return candidates.map { candidate ->
            val semanticRank = semanticRanks[candidate.id]
            val lexicalRank = lexicalRanks[candidate.id]
            val rrf = buildList {
                semanticRank?.let {
                    add(1.0 / (RRF_K + it))
                }
                lexicalRank?.let {
                    add(RRF_LEXICAL_WEIGHT / (RRF_K + it))
                }
            }.sum()
            val exactBoost = if (
                candidate.lexical != null &&
                candidate.lexical.optString("reason") ==
                "本地关键词匹配" &&
                candidate.lexicalScore >= 12.0
            ) {
                0.10
            } else {
                0.0
            }
            val score = rrf * (RRF_K + 1.0) + exactBoost
            JSONObject()
                .put("entry", candidate.entry)
                .put("score", score)
                .put(
                    "reason",
                    when {
                        candidate.lexical != null &&
                            candidate.semanticScore > 0.0 ->
                            "本地语义与关键词匹配"
                        candidate.semanticScore > 0.0 ->
                            "本地语义匹配"
                        else -> "本地关键词匹配"
                    },
                )
                .put("semantic_score", candidate.semanticScore)
                .put("lexical_score", candidate.lexicalScore)
                .put(
                    "rrf_score",
                    (rrf * (RRF_K + 1.0) * 10_000)
                        .toInt() / 10_000.0,
                )
                .put(
                    "semantic_rank",
                    semanticRank ?: 0,
                )
                .put(
                    "lexical_rank",
                    lexicalRank ?: 0,
                )
                .put("excerpt", entryText(candidate.entry).take(360))
        }.sortedWith(
            compareByDescending<JSONObject> { it.optDouble("score") }
                .thenByDescending {
                    it.getJSONObject("entry")
                        .optString("created_at_utc")
                },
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

    private fun tokens(query: String): List<String> {
        val latin = Regex("[a-z0-9_]{2,}")
            .findAll(query)
            .map { it.value }
            .toList()
        val cjk = query.filter {
            it.code in 0x3400..0x9fff
        }
        val bigrams = cjk.windowed(2)
        val cjkTokens = if (bigrams.isNotEmpty()) {
            bigrams
        } else {
            cjk.map(Char::toString)
        }
        return (latin + cjkTokens)
            .distinct()
    }

    private fun citation(
        label: String,
        entry: JSONObject,
        excerpt: String,
    ): JSONObject = JSONObject()
        .put("label", label)
        .put("entry_id", entry.optString("id"))
        .put("local_date", entry.optString("local_date"))
        .put("excerpt", excerpt)

    private fun entryText(entry: JSONObject): String =
        listOf(
            entry.optString("body"),
            entry.optString("transcript"),
            entry.optJSONArray("attachments")?.let { attachments ->
                buildList {
                    for (index in 0 until attachments.length()) {
                        val attachment = attachments.optJSONObject(index)
                            ?: continue
                        add(attachment.optString("extracted_text"))
                        add(attachment.optString("transcript"))
                        add(attachment.optString("summary"))
                    }
                }.filter(String::isNotBlank).joinToString(" ")
            }.orEmpty(),
        ).filter { it.isNotBlank() }.joinToString(" ").trim()

    internal fun readableEntryExcerpt(entry: JSONObject): String =
        entryText(entry)
            .replace(
                Regex("""(?s):::\s*gallery\b[^\n]*\n.*?\n\s*:::"""),
                " ",
            )
            .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), " ")
            .replace(Regex("""(?i)<img\b[^>]*>"""), " ")
            .replace(Regex("""attachment:[^\s)]+"""), " ")
            .replace(Regex("""<[^>]+>"""), " ")
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\n[ \t]*\n+"""), "\n")
            .trim()

    private fun JSONArray.joinStrings(): String = buildList {
        for (index in 0 until length()) {
            add(optString(index))
        }
    }.joinToString(" ")

    private const val MIN_SEMANTIC_SCORE = 0.36
    private const val MIN_RELATED_SCORE = 0.12
    private const val RRF_K = 60.0
    private const val RRF_LEXICAL_WEIGHT = 0.9
}
