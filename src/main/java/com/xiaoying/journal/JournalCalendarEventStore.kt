package com.xiaoying.journal

import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class JournalCalendarEvent(
    val id: String,
    val date: String,
    val text: String,
    val createdAt: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("date", date)
        .put("text", text)
        .put("createdAt", createdAt)
}

class JournalCalendarEventStore(
    private val file: File,
) {
    private val lock = Any()

    fun list(date: String = ""): List<JournalCalendarEvent> =
        synchronized(lock) {
            read()
                .filter { date.isBlank() || it.date == date }
                .sortedWith(
                    compareBy<JournalCalendarEvent> { it.date }
                        .thenBy { it.createdAt },
                )
        }

    fun add(date: String, text: String): JournalCalendarEvent {
        val cleanDate = LocalDate.parse(date.trim()).toString()
        val cleanText = text.trim().take(10_000)
        require(cleanText.isNotBlank()) { "Calendar text is required." }
        synchronized(lock) {
            val event = JournalCalendarEvent(
                id = UUID.randomUUID().toString(),
                date = cleanDate,
                text = cleanText,
                createdAt = Instant.now().toString(),
            )
            write(read() + event)
            return event
        }
    }

    fun remove(id: String): Boolean = synchronized(lock) {
        val events = read()
        val remaining = events.filterNot { it.id == id.trim() }
        if (remaining.size == events.size) return false
        write(remaining)
        true
    }

    fun restore(event: JournalCalendarEvent) {
        require(event.id.isNotBlank()) { "Calendar event id is required." }
        synchronized(lock) {
            write(read().filterNot { it.id == event.id } + event)
        }
    }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = read()
            val ids = current.map { it.id }.toSet()
            val additions = read(source).filter { it.id !in ids }
            if (additions.isNotEmpty()) {
                write((current + additions).distinctBy { it.id })
            }
        }
    }

    fun asJson(): JSONArray = JSONArray().apply {
        list().forEach { put(it.toJson()) }
    }

    private fun read(): List<JournalCalendarEvent> = read(file)

    private fun read(source: File): List<JournalCalendarEvent> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText(Charsets.UTF_8))
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    val date = LocalDate.parse(
                        item.optString("date"),
                    ).toString()
                    val text = item.optString("text").trim()
                    if (id.isBlank() || text.isBlank()) continue
                    add(
                        JournalCalendarEvent(
                            id = id,
                            date = date,
                            text = text,
                            createdAt = item.optString("createdAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(events: List<JournalCalendarEvent>) {
        val array = JSONArray()
        events.forEach { array.put(it.toJson()) }
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(array.toString(), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            file.writeText(array.toString(), Charsets.UTF_8)
            temporary.delete()
        }
    }
}
