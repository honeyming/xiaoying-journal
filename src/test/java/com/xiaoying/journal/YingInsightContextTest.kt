package com.xiaoying.journal

import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingInsightContextTest {
    private val now = ZonedDateTime.parse("2026-12-17T12:00:00+08:00")

    @Test
    fun buildsAnInclusiveThirtyDayWindow() {
        val payload = timeline(
            entry("old", "2026-11-17", "太早的帖子"),
            entry("start", "2026-11-18", "窗口第一天"),
            entry("middle", "2026-12-03", "窗口中间"),
            entry("end", "2026-12-17", "窗口最后一天"),
        )

        val pack = YingInsightContext.build(payload, now)

        assertEquals("2026-11-18", pack.getString("startDate"))
        assertEquals("2026-12-17", pack.getString("endDate"))
        assertEquals(3, pack.getInt("totalEntries"))
        assertEquals(3, pack.getInt("activeDays"))
        assertEquals("complete", pack.getString("coverage"))
        val dates = pack.getJSONArray("entries").objects()
            .map { it.getString("shortDate") }
        assertEquals(listOf("11.18", "12.03", "12.17"), dates)
    }

    @Test
    fun summarizesTagsPlacesMoodWeatherAndThreePeriods() {
        val payload = timeline(
            entry("e1", "2026-11-19", "青岚湖清晨骑行")
                .put("tags", JSONArray().put("骑行").put("日常"))
                .put("place_name", "青岚湖")
                .put("journal_mood", 4)
                .put("journal_weather", JSONObject().put("condition_text", "晴")),
            entry("e2", "2026-12-02", "工作后沿河散步")
                .put("tags", JSONArray().put("骑行").put("工作"))
                .put("place_name", "青岚湖")
                .put("journal_mood", 5)
                .put("journal_weather", JSONObject().put("condition_text", "晴")),
            entry("e3", "2026-12-11", "加班很累")
                .put("tags", JSONArray().put("工作"))
                .put("place_name", "公司")
                .put("journal_mood", 14),
            entry("e4", "2026-12-16", "恢复骑行")
                .put("tags", JSONArray().put("工作").put("骑行"))
                .put("place_name", "青岚湖")
                .put("journal_mood", 4),
        )

        val pack = YingInsightContext.build(payload, now)

        assertEquals(3, countFor(pack.getJSONArray("topTags"), "工作"))
        assertEquals(3, countFor(pack.getJSONArray("topTags"), "骑行"))
        assertEquals(3, countFor(pack.getJSONArray("topPlaces"), "青岚湖"))
        assertEquals(2, countFor(pack.getJSONArray("moods"), "Calm"))
        assertEquals(1, countFor(pack.getJSONArray("moods"), "Weary"))
        assertEquals(2, countFor(pack.getJSONArray("weather"), "晴"))
        val periods = pack.getJSONArray("periods")
        assertEquals(3, periods.length())
        assertEquals(1, periods.getJSONObject(0).getInt("entries"))
        assertEquals(1, periods.getJSONObject(1).getInt("entries"))
        assertEquals(2, periods.getJSONObject(2).getInt("entries"))
        assertEquals("11.18–11.27", periods.getJSONObject(0).getString("range"))
        assertEquals("12.08–12.17", periods.getJSONObject(2).getString("range"))
    }

    @Test
    fun samplesEvenlyAcrossTheWholeWindowWhenThereAreManyEntries() {
        val items = JSONArray()
        var day = java.time.LocalDate.parse("2026-11-08")
        repeat(40) { index ->
            items.put(
                entry("e$index", day.toString(), "第 ${index + 1} 条记录")
                    .put("created_at_utc", "$day" + "T01:00:00Z"),
            )
            day = day.plusDays(1)
        }

        val pack = YingInsightContext.build(
            JSONObject().put("items", items),
            now,
        )

        assertEquals(30, pack.getInt("totalEntries"))
        assertEquals(24, pack.getInt("includedEntries"))
        assertEquals("sampled-evenly", pack.getString("coverage"))
        val entries = pack.getJSONArray("entries")
        assertEquals(24, entries.length())
        assertEquals("11.18", entries.getJSONObject(0).getString("shortDate"))
        assertEquals("12.17", entries.getJSONObject(23).getString("shortDate"))
    }

    @Test
    fun keepsMediaOnlyEntriesAndRemovesHtmlFromExcerpts() {
        val mediaOnly = entry("media", "2026-12-10", "")
            .put(
                "attachments",
                JSONArray().put(
                    JSONObject().put("id", "a1").put("mime_type", "image/jpeg"),
                ),
            )
        val html = entry(
            "html",
            "2026-12-11",
            "<p>河岸骑行<br><img src=\"private.jpg\">风很轻</p>",
        )

        val pack = YingInsightContext.build(
            timeline(mediaOnly, html),
            now,
        )

        val entries = pack.getJSONArray("entries")
        val excerpts = entries.objects().map { it.getString("excerpt") }
        assertTrue(excerpts[0].contains("仅媒体记录"))
        assertTrue(excerpts[1].contains("河岸骑行"))
        assertTrue(excerpts[1].contains("风很轻"))
        assertFalse(excerpts[1].contains("<p>"))
        assertFalse(excerpts[1].contains("private.jpg"))
        entries.objects().forEach { item ->
            assertTrue(item.getString("excerpt").length <= 200)
        }
    }

    private fun countFor(items: JSONArray, name: String): Int =
        items.objects()
            .firstOrNull { it.optString("name") == name }
            ?.optInt("count")
            ?: 0

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }

    private fun timeline(vararg entries: JSONObject): JSONObject =
        JSONObject().put("items", JSONArray(entries.toList()))

    private fun entry(
        id: String,
        date: String,
        body: String,
    ): JSONObject =
        JSONObject()
            .put("id", id)
            .put("local_date", date)
            .put("created_at_utc", "${date}T01:00:00Z")
            .put("body", body)
            .put("body_html", "")
            .put("transcript", "")
            .put("attachments", JSONArray())
            .put("tags", JSONArray())
}
