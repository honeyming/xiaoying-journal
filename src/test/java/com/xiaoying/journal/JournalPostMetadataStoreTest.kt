package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JournalPostMetadataStoreTest {
    @Test
    fun persistsMoodPerEntryAndWeatherPerDate() {
        val file = File.createTempFile("journal-post-metadata", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalPostMetadataStore(file)

        store.setMood("entry-a", 6)
        store.setWeather(
            "2026-11-28",
            JournalWeatherSnapshot(
                conditionText = "晴间多云",
                temperatureMinC = 3,
                temperatureMaxC = 12,
                locationName = "青岚市青岚区",
                observedAt = "2026-11-28T07:20",
                provider = "Open-Meteo",
            ),
        )

        val reopened = JournalPostMetadataStore(file)
        assertEquals(6, reopened.getMood("entry-a"))
        assertEquals(
            "晴间多云",
            reopened.getWeather("2026-11-28")!!.conditionText,
        )
    }

    @Test
    fun decoratesTimelineWithoutChangingPostBodyOrDate() {
        val file = File.createTempFile("journal-post-metadata", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalPostMetadataStore(file)
        store.setMood("entry-a", 5)
        store.setWeather(
            "2026-11-28",
            JournalWeatherSnapshot(
                conditionText = "晴",
                temperatureMinC = 2,
                temperatureMaxC = 11,
                locationName = "青岚市青岚区",
                observedAt = "2026-11-28T07:20",
                provider = "Open-Meteo",
            ),
        )
        val timeline = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "entry-a")
                    .put("local_date", "2026-11-28")
                    .put("body", "原文不变"),
            ),
        )

        val decorated = store.decorate(timeline)
        val entry = decorated.getJSONArray("items").getJSONObject(0)

        assertEquals(5, entry.optInt("journal_mood"))
        assertEquals(
            "晴",
            entry.getJSONObject("journal_weather")
                .getString("condition_text"),
        )
        assertEquals("原文不变", entry.getString("body"))
        assertEquals("2026-11-28", entry.getString("local_date"))
    }

    @Test
    fun mergePreservesNewerMoodAndWeather() {
        val source = File.createTempFile("journal-post-source", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val target = File.createTempFile("journal-post-target", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val sourceStore = JournalPostMetadataStore(source)
        sourceStore.setMood("entry-a", 1)
        sourceStore.setMood("entry-b", 3)
        val targetStore = JournalPostMetadataStore(target)
        targetStore.setMood("entry-a", 5)

        targetStore.mergeFrom(source)

        assertEquals(5, targetStore.getMood("entry-a"))
        assertEquals(3, targetStore.getMood("entry-b"))
    }

    @Test
    fun supportsExpandedMoodCatalogAndRejectsOutOfRangeValues() {
        val file = File.createTempFile("journal-post-metadata", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalPostMetadataStore(file)

        store.setMood("entry-expanded", JOURNAL_MOOD_COUNT)

        assertEquals(
            JOURNAL_MOOD_COUNT,
            JournalPostMetadataStore(file).getMood("entry-expanded"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.setMood("entry-expanded", JOURNAL_MOOD_COUNT + 1)
        }
    }
}
