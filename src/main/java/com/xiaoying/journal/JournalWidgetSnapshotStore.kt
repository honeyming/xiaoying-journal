package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONObject

data class JournalWidgetSnapshot(
    val subtitle: String,
    val todayCount: Int,
)

class JournalWidgetSnapshotStore(
    private val file: File,
) {
    private val lock = Any()

    fun update(todayCount: Int): JournalWidgetSnapshot =
        synchronized(lock) {
            val count = todayCount.coerceIn(0, MAX_COUNT)
            val snapshot = JournalWidgetSnapshot(
                subtitle = when (count) {
                    0 -> DEFAULT_SUBTITLE
                    1 -> "今天 1 条随记"
                    else -> "今天 $count 条随记"
                },
                todayCount = count,
            )
            if (load() == snapshot) return@synchronized snapshot
            write(snapshot)
            snapshot
        }

    fun load(): JournalWidgetSnapshot = synchronized(lock) {
        val parsed = runCatching {
            JSONObject(file.readText(Charsets.UTF_8))
        }.getOrNull()
        val count = parsed?.optInt("todayCount", 0)?.coerceIn(0, MAX_COUNT)
            ?: 0
        val subtitle = parsed?.optString("subtitle").orEmpty()
            .trim()
            .takeIf(String::isNotBlank)
            ?: defaultSubtitle(count)
        JournalWidgetSnapshot(subtitle, count)
    }

    private fun write(snapshot: JournalWidgetSnapshot) {
        file.parentFile?.mkdirs()
        val temporary = File(
            file.parentFile,
            file.name + "." + UUID.randomUUID() + ".part",
        )
        FileOutputStream(temporary).use { output ->
            output.write(
                JSONObject()
                    .put("version", 1)
                    .put("todayCount", snapshot.todayCount)
                    .put("subtitle", snapshot.subtitle)
                    .toString()
                    .toByteArray(Charsets.UTF_8),
            )
            output.fd.sync()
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

    private fun defaultSubtitle(count: Int): String = when (count) {
        0 -> DEFAULT_SUBTITLE
        1 -> "今天 1 条随记"
        else -> "今天 $count 条随记"
    }

    companion object {
        const val DEFAULT_SUBTITLE = "留下此刻，也会被好好收藏"
        private const val MAX_COUNT = 9_999
    }
}
