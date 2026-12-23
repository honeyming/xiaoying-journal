package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

data class JournalVoiceTranscriptRecord(
    val audioSha256: String,
    val originalText: String,
    val segments: List<JournalVoiceTranscriptSegment>,
    val engine: String,
    val durationMs: Long,
    val createdAt: String,
)

class JournalVoiceTranscriptStore(
    private val file: File,
) {
    private val lock = Any()

    fun get(audioSha256: String): JournalVoiceTranscriptRecord? =
        synchronized(lock) {
            read().firstOrNull {
                it.audioSha256 == audioSha256
            }
        }

    fun saveOriginal(
        audioSha256: String,
        originalText: String,
        segments: List<JournalVoiceTranscriptSegment>,
        engine: String,
        durationMs: Long,
    ): JournalVoiceTranscriptRecord = synchronized(lock) {
        require(SHA256.matches(audioSha256)) {
            "Audio SHA-256 is invalid."
        }
        val text = originalText.trim()
        require(text.isNotEmpty()) {
            "Original transcript is empty."
        }
        val records = read()
        records.firstOrNull {
            it.audioSha256 == audioSha256
        }?.let { return@synchronized it }
        val record = JournalVoiceTranscriptRecord(
            audioSha256 = audioSha256,
            originalText = text,
            segments = segments
                .filter { it.text.isNotBlank() }
                .map {
                    it.copy(
                        startMs = it.startMs.coerceAtLeast(0L),
                        endMs = it.endMs.coerceAtLeast(
                            it.startMs.coerceAtLeast(0L),
                        ),
                        text = it.text.trim(),
                    )
                },
            engine = engine.trim().take(40).ifBlank { "offline" },
            durationMs = durationMs.coerceAtLeast(0L),
            createdAt = Instant.now().toString(),
        )
        write(records + record)
        record
    }

    fun delete(audioSha256: String) = synchronized(lock) {
        val records = read()
        val next = records.filterNot {
            it.audioSha256 == audioSha256
        }
        if (next.size != records.size) write(next)
    }

    private fun read(): List<JournalVoiceTranscriptRecord> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val values = root.optJSONArray("records") ?: JSONArray()
            buildList {
                for (index in 0 until values.length()) {
                    val item = values.optJSONObject(index) ?: continue
                    val key = item.optString("audioSha256")
                    val text = item.optString("originalText").trim()
                    if (!SHA256.matches(key) || text.isEmpty()) continue
                    val segments = item.optJSONArray("segments")
                    add(
                        JournalVoiceTranscriptRecord(
                            audioSha256 = key,
                            originalText = text,
                            segments = buildList {
                                if (segments == null) return@buildList
                                for (
                                    segmentIndex in 0 until segments.length()
                                ) {
                                    val segment = segments.optJSONObject(
                                        segmentIndex,
                                    ) ?: continue
                                    val segmentText = segment
                                        .optString("text")
                                        .trim()
                                    if (segmentText.isEmpty()) continue
                                    val start = segment
                                        .optLong("startMs")
                                        .coerceAtLeast(0L)
                                    add(
                                        JournalVoiceTranscriptSegment(
                                            startMs = start,
                                            endMs = segment
                                                .optLong("endMs")
                                                .coerceAtLeast(start),
                                            text = segmentText,
                                        ),
                                    )
                                }
                            },
                            engine = item.optString("engine"),
                            durationMs = item
                                .optLong("durationMs")
                                .coerceAtLeast(0L),
                            createdAt = item.optString("createdAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(records: List<JournalVoiceTranscriptRecord>) {
        file.parentFile?.mkdirs()
        val values = JSONArray()
        records.forEach { record ->
            values.put(
                JSONObject()
                    .put("audioSha256", record.audioSha256)
                    .put("originalText", record.originalText)
                    .put(
                        "segments",
                        JSONArray().apply {
                            record.segments.forEach { segment ->
                                put(
                                    JSONObject()
                                        .put("startMs", segment.startMs)
                                        .put("endMs", segment.endMs)
                                        .put("text", segment.text),
                                )
                            }
                        },
                    )
                    .put("engine", record.engine)
                    .put("durationMs", record.durationMs)
                    .put("createdAt", record.createdAt),
            )
        }
        val temporary = File(
            file.parentFile,
            file.name + ".tmp",
        )
        temporary.writeText(
            JSONObject()
                .put("version", 1)
                .put("records", values)
                .toString(),
        )
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.onFailure {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    companion object {
        private val SHA256 = Regex("[0-9a-f]{64}")
    }
}

object JournalVoiceTranscriptCleanup {
    private val SHA256 = Regex("[0-9a-f]{64}")
    private val AUDIO_EXTENSIONS = setOf(
        "wav",
        "m4a",
        "mp3",
        "aac",
        "ogg",
        "opus",
        "amr",
        "flac",
    )

    fun audioAttachments(
        entry: JSONObject?,
        attachmentId: String,
    ): List<JSONObject> {
        val attachments = entry?.optJSONArray("attachments")
            ?: return emptyList()
        val target = attachmentId.trim()
        return buildList {
            for (index in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(index)
                    ?: continue
                if (
                    target.isNotEmpty() &&
                    attachment.optString("id").trim() != target
                ) {
                    continue
                }
                if (looksLikeAudio(attachment)) add(attachment)
            }
        }
    }

    fun shaKeys(attachment: JSONObject): Set<String> = buildSet {
        listOf("content_sha256", "sha256", "audio_sha256").forEach { key ->
            val value = attachment.optString(key)
                .trim()
                .lowercase()
            if (SHA256.matches(value)) add(value)
        }
        listOf(
            "local_path",
            "cached_path",
            "original_path",
            "viewer_path",
        ).forEach { key ->
            JournalMediaFiles.contentAddressSha256(
                attachment.optString(key),
            )?.lowercase()?.takeIf(SHA256::matches)?.let(::add)
        }
    }

    private fun looksLikeAudio(attachment: JSONObject): Boolean {
        val mime = attachment.optString("mime_type")
            .ifBlank { attachment.optString("mimeType") }
            .trim()
            .lowercase()
        if (mime.startsWith("audio/")) return true
        val names = listOf(
            attachment.optString("file_name"),
            attachment.optString("name"),
        )
        return names.any { name ->
            val extension = name.substringAfterLast('.', "")
                .trim()
                .lowercase()
            extension in AUDIO_EXTENSIONS
        }
    }
}
