package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.UUID
import org.json.JSONObject

class JournalPostMetadataStore(private val file: File) {
    private val lock = Any()

    fun getMood(entryId: String): Int? = synchronized(lock) {
        read().moods[entryId]?.value
    }

    fun setMood(entryId: String, mood: Int?) {
        if (entryId.isBlank()) return
        require(mood == null || mood in 1..JOURNAL_MOOD_COUNT)
        synchronized(lock) {
            val current = read()
            val moods = current.moods.toMutableMap()
            if (mood == null) {
                moods.remove(entryId)
            } else {
                moods[entryId] = JournalMoodRecord(
                    value = mood,
                    updatedAt = Instant.now().toString(),
                )
            }
            write(JournalPostMetadataFile(moods, current.weather))
        }
    }

    fun getWeather(date: String): JournalWeatherSnapshot? = synchronized(lock) {
        read().weather[date]
    }

    fun setWeather(date: String, weather: JournalWeatherSnapshot) {
        synchronized(lock) {
            val current = read()
            val weatherByDate = current.weather.toMutableMap()
            weatherByDate[date] = weather
            write(JournalPostMetadataFile(current.moods, weatherByDate))
        }
    }

    fun decorate(timeline: JSONObject): JSONObject {
        val metadata = synchronized(lock) { read() }
        val items = timeline.optJSONArray("items") ?: return timeline
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            val entryId = entry.optString("id")
                .ifBlank { entry.optString("client_entry_id") }
            metadata.moods[entryId]?.let {
                entry.put("journal_mood", it.value)
            }
            metadata.weather[entry.optString("local_date")]?.let {
                entry.put("journal_weather", it.toJson())
            }
        }
        return timeline
    }

    fun mergeFrom(source: File) {
        if (!source.isFile || source.length() == 0L) return
        val incoming = runCatching {
            JournalPostMetadataStore(source).read()
        }.getOrNull() ?: return
        synchronized(lock) {
            val current = read()
            val moods = current.moods.toMutableMap()
            incoming.moods.forEach { (entryId, candidate) ->
                val existing = moods[entryId]
                if (
                    existing == null ||
                    candidate.updatedAt > existing.updatedAt
                ) {
                    moods[entryId] = candidate
                }
            }
            val weather = current.weather.toMutableMap()
            incoming.weather.forEach { (date, candidate) ->
                val existing = weather[date]
                if (
                    existing == null ||
                    candidate.observedAt > existing.observedAt
                ) {
                    weather[date] = candidate
                }
            }
            write(JournalPostMetadataFile(moods, weather))
        }
    }

    private fun read(): JournalPostMetadataFile {
        if (!file.isFile) return JournalPostMetadataFile()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val moodsJson = root.optJSONObject("moods") ?: JSONObject()
            val moods = buildMap {
                val keys = moodsJson.keys()
                while (keys.hasNext()) {
                    val entryId = keys.next()
                    JournalMoodRecord.fromJson(
                        moodsJson.optJSONObject(entryId),
                    )?.let { put(entryId, it) }
                }
            }
            val weatherJson = root.optJSONObject("weather") ?: JSONObject()
            val weather = buildMap {
                val keys = weatherJson.keys()
                while (keys.hasNext()) {
                    val date = keys.next()
                    JournalWeatherSnapshot.fromJson(
                        weatherJson.optJSONObject(date),
                    )?.let { put(date, it) }
                }
            }
            JournalPostMetadataFile(moods, weather)
        }.getOrElse {
            write(JournalPostMetadataFile())
            JournalPostMetadataFile()
        }
    }

    private fun write(value: JournalPostMetadataFile) {
        file.parentFile?.mkdirs()
        val moods = JSONObject()
        value.moods.toSortedMap().forEach { (entryId, mood) ->
            moods.put(entryId, mood.toJson())
        }
        val weather = JSONObject()
        value.weather.toSortedMap().forEach { (date, snapshot) ->
            weather.put(date, snapshot.toJson())
        }
        val root = JSONObject()
            .put("version", 1)
            .put("moods", moods)
            .put("weather", weather)
        val temporary = File(
            file.parentFile,
            file.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use {
            it.write(root.toString().toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }
}
