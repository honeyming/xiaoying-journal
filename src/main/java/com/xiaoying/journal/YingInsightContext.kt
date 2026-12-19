package com.xiaoying.journal

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

object YingInsightContext {
    const val TASK_MODE = "journal-insight"

    private const val WINDOW_DAYS = 30
    private const val MAX_ENTRIES = 24
    private const val MAX_EXCERPT_CHARS = 200
    private const val MAX_STAT_ITEMS = 6
    private val SHORT_DATE = DateTimeFormatter.ofPattern("MM.dd")
    private val MIGRATION_TAGS = setOf(
        "旧日记迁移",
        "日记迁移",
        "迁移",
        "导入",
    )
    private val MOOD_LABELS = listOf(
        "Low",
        "Tired",
        "Irritable",
        "Calm",
        "Good",
        "Happy",
        "Tipsy",
        "Drunk",
        "Let it go",
        "No more fighting",
        "At peace",
        "Delighted",
        "Missing",
        "Weary",
        "Exhausted",
        "Restless",
        "Cynical",
        "Disdainful",
        "Lonely",
        "Dejected",
        "Confident",
        "Hopeful",
        "Coding",
        "Proud",
        "Post-ride",
        "Pacing",
        "Remembering",
        "Disappointed",
        "Displeased",
        "Self-pity",
        "Grateful",
        "Relieved",
        "Curious",
        "Inspired",
        "Focused",
        "Sleepless",
    )

    fun build(
        payload: JSONObject,
        now: ZonedDateTime = ZonedDateTime.now(
            ZoneId.of("Asia/Shanghai"),
        ),
    ): JSONObject {
        val endDate = now.toLocalDate()
        val startDate = endDate.minusDays((WINDOW_DAYS - 1).toLong())
        val selected = timelineEntries(payload)
            .mapNotNull { entry ->
                val date = parseDate(entry.optString("local_date"))
                    ?: return@mapNotNull null
                if (date < startDate || date > endDate) {
                    return@mapNotNull null
                }
                val excerpt = JournalLocalMemory.readableEntryExcerpt(entry)
                    .ifBlank {
                        when {
                            entry.optJSONArray("attachments")
                                ?.length()
                                ?.let { it > 0 } == true -> "（仅媒体记录）"
                            entry.optInt("journal_mood", 0) > 0 ||
                                entry.optString("place_name").isNotBlank() ->
                                "（仅元数据记录）"
                            else -> ""
                        }
                    }
                if (excerpt.isBlank()) return@mapNotNull null
                InsightEntry(entry, date, excerpt)
            }
            .sortedWith(
                compareBy<InsightEntry> { it.date }
                    .thenBy { it.entry.optString("created_at_utc") },
            )
        val sampled = evenlySample(selected, MAX_ENTRIES)
        val entries = JSONArray()
        sampled.forEach { item ->
            val fitted = YingContextBudget.fitPrefix(
                item.excerpt,
                MAX_EXCERPT_CHARS,
            )
            entries.put(
                JSONObject()
                    .put("entryId", item.entry.optString("id").take(120))
                    .put("date", item.date.toString())
                    .put("shortDate", SHORT_DATE.format(item.date))
                    .put(
                        "place",
                        item.entry.optString("place_name").trim().take(80),
                    )
                    .put("mood", moodLabel(item.entry.optInt("journal_mood", 0)))
                    .put("tags", meaningfulTags(item.entry))
                    .put(
                        "weather",
                        item.entry.optJSONObject("journal_weather")
                            ?.optString("condition_text")
                            ?.trim()
                            ?.take(80)
                            .orEmpty(),
                    )
                    .put("excerpt", fitted.getString("text"))
                    .put("excerptBudget", YingContextBudget.metadata(fitted)),
            )
        }
        return JSONObject()
            .put("mode", TASK_MODE)
            .put("windowDays", WINDOW_DAYS)
            .put("startDate", startDate.toString())
            .put("endDate", endDate.toString())
            .put("timezone", "Asia/Shanghai")
            .put("totalEntries", selected.size)
            .put(
                "activeDays",
                selected.map { it.date }.distinct().size,
            )
            .put("includedEntries", sampled.size)
            .put(
                "coverage",
                if (sampled.size == selected.size) {
                    "complete"
                } else {
                    "sampled-evenly"
                },
            )
            .put("topTags", rankedCounts(selected.flatMap(::tagsOf)))
            .put("topPlaces", rankedCounts(selected.map(::placeOf)))
            .put("moods", rankedCounts(selected.map(::moodOf)))
            .put("weather", rankedCounts(selected.map(::weatherOf)))
            .put("periods", periods(selected, startDate, endDate))
            .put("entries", entries)
    }

    private data class InsightEntry(
        val entry: JSONObject,
        val date: LocalDate,
        val excerpt: String,
    )

    private fun periods(
        selected: List<InsightEntry>,
        startDate: LocalDate,
        endDate: LocalDate,
    ): JSONArray = JSONArray().apply {
        val span = WINDOW_DAYS / 3
        for (index in 0 until 3) {
            val from = startDate.plusDays((index * span).toLong())
            val to = minOf(from.plusDays((span - 1).toLong()), endDate)
            val rows = selected.filter { it.date in from..to }
            put(
                JSONObject()
                    .put(
                        "range",
                        SHORT_DATE.format(from) + "–" + SHORT_DATE.format(to),
                    )
                    .put("entries", rows.size)
                    .put(
                        "topTags",
                        rankedCounts(
                            rows.flatMap(::tagsOf),
                            limit = 4,
                        ),
                    )
                    .put(
                        "topPlaces",
                        rankedCounts(
                            rows.map(::placeOf),
                            limit = 4,
                        ),
                    )
                    .put(
                        "moods",
                        rankedCounts(
                            rows.map(::moodOf),
                            limit = 4,
                        ),
                    ),
            )
        }
    }

    private fun tagsOf(item: InsightEntry): List<String> {
        val tags = item.entry.optJSONArray("tags") ?: return emptyList()
        return buildList {
            for (index in 0 until tags.length()) {
                val tag = tags.optString(index).trim().take(60)
                if (tag.isNotBlank() && tag !in MIGRATION_TAGS) add(tag)
            }
        }
    }

    private fun meaningfulTags(entry: JSONObject): JSONArray =
        JSONArray().apply {
            val tags = entry.optJSONArray("tags") ?: return@apply
            val seen = linkedSetOf<String>()
            for (index in 0 until tags.length()) {
                val tag = tags.optString(index).trim().take(60)
                if (tag.isNotBlank() && tag !in MIGRATION_TAGS) {
                    seen += tag
                }
            }
            seen.take(MAX_STAT_ITEMS).forEach(::put)
        }

    private fun placeOf(item: InsightEntry): String =
        item.entry.optString("place_name").trim().take(80)

    private fun moodOf(item: InsightEntry): String =
        moodLabel(item.entry.optInt("journal_mood", 0))

    private fun weatherOf(item: InsightEntry): String =
        item.entry.optJSONObject("journal_weather")
            ?.optString("condition_text")
            ?.trim()
            ?.take(80)
            .orEmpty()

    private fun moodLabel(value: Int): String =
        MOOD_LABELS.getOrNull(value - 1).orEmpty()

    private fun rankedCounts(
        values: List<String>,
        limit: Int = MAX_STAT_ITEMS,
    ): JSONArray {
        val counts = linkedMapOf<String, Int>()
        values.filter(String::isNotBlank).forEach { value ->
            counts[value] = (counts[value] ?: 0) + 1
        }
        return JSONArray().apply {
            counts.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenBy { it.key },
                )
                .take(limit)
                .forEach { (name, count) ->
                    put(
                        JSONObject()
                            .put("name", name)
                            .put("count", count),
                    )
                }
        }
    }

    private fun evenlySample(
        values: List<InsightEntry>,
        limit: Int,
    ): List<InsightEntry> {
        if (values.size <= limit) return values
        if (limit <= 1) return listOf(values.last())
        return (0 until limit)
            .map { index ->
                val position = (
                    index.toDouble() *
                        (values.lastIndex.toDouble()) /
                        (limit - 1).toDouble()
                    ).roundToInt()
                values[position.coerceIn(values.indices)]
            }
            .distinctBy { it.entry.optString("id") to it.date }
    }

    private fun timelineEntries(payload: JSONObject): List<JSONObject> {
        val source = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)
                    ?.takeUnless(JournalAiAccessPolicy::isExcluded)
                    ?.let(::add)
            }
        }
    }

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.trim()) }.getOrNull()
}
