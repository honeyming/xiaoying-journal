package com.xiaoying.journal

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject

data class JournalPortableAttachment(
    val sourceId: String,
    val name: String,
    val mimeType: String,
    val archivePath: String,
    val sha256: String = "",
    val byteSize: Long = 0L,
)

data class JournalPortableEntry(
    val sourceKey: String,
    val sourceId: String,
    val kind: String,
    val body: String,
    val tags: List<String>,
    val createdAt: String,
    val isPrivate: Boolean,
    val bodyHtml: String,
    val themeId: String,
    val attachments: List<JournalPortableAttachment>,
    val raw: JSONObject,
)

data class JournalPortableArchiveScan(
    val sourceName: String,
    val createdAt: String,
    val entries: List<JournalPortableEntry>,
    val mediaCount: Int,
    val unknownFileCount: Int,
    val duplicateCount: Int,
    val archiveId: String = "",
    val manifestVersion: Int = 1,
) {
    fun previewJson(requestId: String): JSONObject = JSONObject()
        .put("phase", "preview")
        .put("requestId", requestId)
        .put("sourceName", sourceName)
        .put("createdAt", createdAt)
        .put("archiveId", archiveId)
        .put("manifestVersion", manifestVersion)
        .put("entryCount", entries.size)
        .put("newCount", (entries.size - duplicateCount).coerceAtLeast(0))
        .put("duplicateCount", duplicateCount)
        .put("mediaCount", mediaCount)
        .put("unknownFileCount", unknownFileCount)
        .put(
            "dateRange",
            if (entries.isEmpty()) {
                ""
            } else {
                entries.minOf { it.localDate() } +
                    " – " +
                    entries.maxOf { it.localDate() }
            },
        )
}

object JournalPortableArchiveParser {
    const val FORMAT = "xiaoying-portable-journal-v2"
    const val LEGACY_FORMAT = "xiaoying-portable-journal-v1"
    private const val MAX_JSON_BYTES = 20L * 1024 * 1024
    private const val MAX_MEDIA_BYTES = 100L * 1024 * 1024

    fun scan(
        archive: File,
        sourceName: String,
        knownSourceKeys: Set<String> = emptySet(),
    ): JournalPortableArchiveScan {
        require(archive.isFile && archive.length() > 0L) {
            "Portable archive is missing."
        }
        ZipFile(archive).use { zip ->
            val manifest = readJson(zip, "manifest.json")
            val format = manifest.optString("format")
            if (format != FORMAT && format != LEGACY_FORMAT) {
                throw IOException("Unsupported portable archive format.")
            }
            val rawEntries = readJsonArray(zip, "entries.json")
            val mediaByEntry = mediaByEntry(manifest.optJSONArray("media"))
            val stableUids = stableUids(
                manifest.optJSONArray("entriesManifest"),
            )
            val entries = buildList {
                val seen = mutableSetOf<String>()
                for (index in 0 until rawEntries.length()) {
                    val raw = rawEntries.optJSONObject(index) ?: continue
                    val entry = parseEntry(
                        raw,
                        mediaByEntry,
                        stableUids,
                    )
                    if (seen.add(entry.sourceKey)) add(entry)
                }
            }
            val knownFiles = buildSet {
                add("manifest.json")
                add("entries.json")
                add("entries.csv")
                entries.flatMapTo(this) { entry ->
                    entry.attachments.map { it.archivePath }
                }
            }
            val archiveFiles = zip.entries().asSequence()
                .filterNot { it.isDirectory }
                .map { it.name }
                .toList()
            return JournalPortableArchiveScan(
                sourceName = sourceName.ifBlank { archive.name },
                createdAt = manifest.optString("createdAt"),
                archiveId = manifest.optString("archiveId"),
                manifestVersion = manifest.optInt(
                    "manifestVersion",
                    if (format == LEGACY_FORMAT) 1 else 2,
                ),
                entries = entries,
                mediaCount = entries.sumOf { it.attachments.size },
                unknownFileCount = archiveFiles.count {
                    it !in knownFiles &&
                        !it.startsWith("entries/")
                },
                duplicateCount = entries.count {
                    it.sourceKey in knownSourceKeys ||
                        JournalPortableImportPlanner.copyLedgerKey(
                            it.sourceKey,
                            manifest.optString("archiveId"),
                            sourceName.ifBlank { archive.name },
                        ) in knownSourceKeys
                },
            )
        }
    }

    fun materializeAttachments(
        archive: File,
        entry: JournalPortableEntry,
        destination: File,
    ): List<OutboxFile> {
        if (entry.attachments.isEmpty()) return emptyList()
        if (!JournalExternalImportParser.isZip(archive)) {
            throw IOException(
                "External media files must be packaged in a ZIP archive.",
            )
        }
        destination.mkdirs()
        ZipFile(archive).use { zip ->
            return entry.attachments.mapIndexed { index, attachment ->
                val archivePath = safeArchivePath(attachment.archivePath)
                val zipEntry = zip.getEntry(archivePath)
                    ?: throw IOException(
                        "Portable media file is missing: $archivePath",
                    )
                if (zipEntry.size > MAX_MEDIA_BYTES) {
                    throw IOException(
                        "Portable media file is too large: $archivePath",
                    )
                }
                val target = File(
                    destination,
                    "${index + 1}-${safeName(attachment.name)}",
                )
                val temporary = File(destination, target.name + ".part")
                zip.getInputStream(zipEntry).use { input ->
                    temporary.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (
                    attachment.byteSize > 0L &&
                    temporary.length() != attachment.byteSize
                ) {
                    temporary.delete()
                    throw IOException(
                        "Portable media size check failed: $archivePath",
                    )
                }
                if (attachment.sha256.isNotBlank()) {
                    val actual = fileSha256(temporary)
                    if (actual != attachment.sha256.lowercase()) {
                        temporary.delete()
                        throw IOException(
                            "Portable media hash check failed: $archivePath",
                        )
                    }
                }
                if (target.exists()) target.delete()
                check(temporary.renameTo(target)) {
                    "Could not stage portable media."
                }
                OutboxFile(
                    path = target.absolutePath,
                    name = attachment.name.ifBlank { target.name },
                    mimeType = attachment.mimeType.ifBlank {
                        "application/octet-stream"
                    },
                )
            }
        }
    }

    private fun parseEntry(
        raw: JSONObject,
        mediaByEntry: Map<String, List<JournalPortableAttachment>>,
        stableUids: Map<String, String>,
    ): JournalPortableEntry {
        val sourceId = raw.optString("client_entry_id")
            .ifBlank { raw.optString("id") }
        val createdAt = normalizedCreatedAt(raw)
        val body = raw.optString("body")
            .ifBlank { raw.optString("transcript") }
        val tags = raw.optJSONArray("tags")?.let { values ->
            buildList {
                for (index in 0 until values.length()) {
                    values.optString(index)
                        .trim()
                        .removePrefix("#")
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
        }.orEmpty()
        val attachments = buildList {
            val source = raw.optJSONArray("attachments") ?: JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                val sourceAttachmentId = item.optString("id")
                val stagedCandidates = (
                    mediaByEntry[sourceId].orEmpty() +
                        mediaByEntry[raw.optString("id")].orEmpty()
                    ).distinctBy { it.archivePath }
                val staged = stagedCandidates
                    .firstOrNull {
                        it.sourceId == sourceAttachmentId
                    }
                if (staged != null) add(staged)
            }
        }
        return JournalPortableEntry(
            sourceKey = stableUids[sourceId]
                .orEmpty()
                .ifBlank { sourceKey(sourceId, createdAt, body) },
            sourceId = sourceId,
            kind = raw.optString("kind").ifBlank { "text" },
            body = body,
            tags = tags,
            createdAt = createdAt,
            isPrivate = raw.optBoolean("is_private", false),
            bodyHtml = raw.optString("body_html"),
            themeId = raw.optString("theme_id", "sakura-paper"),
            attachments = attachments,
            raw = JSONObject(raw.toString()),
        )
    }

    private fun normalizedCreatedAt(raw: JSONObject): String {
        val stored = raw.optString("created_at_utc")
            .ifBlank { raw.optString("created_at") }
        runCatching { Instant.parse(stored) }.getOrNull()?.let {
            return it.toString()
        }
        val date = runCatching {
            LocalDate.parse(raw.optString("local_date"))
        }.getOrNull() ?: LocalDate.now(ZoneId.of("Asia/Shanghai"))
        return date.atTime(12, 0)
            .atZone(ZoneId.of("Asia/Shanghai"))
            .toInstant()
            .toString()
    }

    private fun sourceKey(
        sourceId: String,
        createdAt: String,
        body: String,
    ): String {
        val value = if (sourceId.isNotBlank()) {
            "id:$sourceId"
        } else {
            "$createdAt\n$body"
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") {
                (it.toInt() and 0xff)
                    .toString(16)
                    .padStart(2, '0')
            }
    }

    private fun mediaByEntry(
        media: JSONArray?,
    ): Map<String, List<JournalPortableAttachment>> {
        if (media == null) return emptyMap()
        val grouped = linkedMapOf<String, MutableList<JournalPortableAttachment>>()
        for (index in 0 until media.length()) {
            val item = media.optJSONObject(index) ?: continue
            val entryId = item.optString("entryId")
            val archivePath = item.optString("archivePath")
            if (entryId.isBlank() || archivePath.isBlank()) continue
            grouped.getOrPut(entryId) { mutableListOf() } +=
                JournalPortableAttachment(
                    sourceId = item.optString("attachmentId"),
                    name = item.optString("name"),
                    mimeType = item.optString("mimeType"),
                    archivePath = archivePath,
                    sha256 = item.optString("sha256"),
                    byteSize = item.optLong("byteSize", 0L),
                )
        }
        return grouped
    }

    private fun readJson(zip: ZipFile, name: String): JSONObject =
        JSONObject(readText(zip, name))

    private fun readJsonArray(zip: ZipFile, name: String): JSONArray =
        JSONArray(readText(zip, name))

    private fun readText(zip: ZipFile, name: String): String {
        val entry = zip.getEntry(name)
            ?: throw IOException("$name is missing.")
        if (entry.size > MAX_JSON_BYTES) {
            throw IOException("$name is too large.")
        }
        return zip.getInputStream(entry).use { input ->
            ByteArrayOutputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_JSON_BYTES) {
                        throw IOException("$name is too large.")
                    }
                    output.write(buffer, 0, read)
                }
                output.toString(Charsets.UTF_8.name())
            }
        }
    }

    private fun stableUids(records: JSONArray?): Map<String, String> {
        if (records == null) return emptyMap()
        val result = linkedMapOf<String, String>()
        for (index in 0 until records.length()) {
            val item = records.optJSONObject(index) ?: continue
            val sourceId = item.optString("sourceEntryId").trim()
            val uid = item.optString("uid").trim()
            if (sourceId.isNotBlank() && uid.isNotBlank()) {
                result[sourceId] = uid
            }
        }
        return result
    }

    private fun fileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }

    private fun safeArchivePath(value: String): String {
        val normalized = value.replace('\\', '/')
        if (
            normalized.isBlank() ||
            normalized.startsWith("/") ||
            normalized.split('/').any { it == ".." || it == "." }
        ) {
            throw IOException("Unsafe portable archive path.")
        }
        return normalized
    }

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-', '.')
            .take(120)
            .ifBlank { "attachment" }
}

class JournalPortableImportLedger(private val file: File) {
    fun sourceKeys(): Set<String> = synchronized(lock) {
        read().keys
    }

    fun localClientIds(): Map<String, String> = synchronized(lock) {
        read().mapValues { (_, value) ->
            value.optString("localClientId").trim()
        }.filterValues(String::isNotBlank)
    }

    fun markImported(
        sourceKey: String,
        sourceName: String,
        localClientId: String,
    ) {
        synchronized(lock) {
            val root = readRoot()
            root.optJSONObject("sources")
                ?.put(
                    sourceKey,
                    JSONObject()
                        .put("sourceName", sourceName)
                        .put("localClientId", localClientId)
                        .put("importedAt", Instant.now().toString()),
                )
            write(root)
        }
    }

    fun markImportedBatch(
        items: List<JournalPortableImportedItem>,
    ) {
        if (items.isEmpty()) return
        synchronized(lock) {
            val root = readRoot()
            val sources = root.getJSONObject("sources")
            val records = root.getJSONObject("records")
            val now = Instant.now().toString()
            items.forEach { item ->
                sources.put(
                    item.sourceKey,
                    JSONObject()
                        .put("sourceName", item.sourceName)
                        .put("localClientId", item.localClientId)
                        .put("importedAt", now),
                )
                records.put(
                    item.sourceKey,
                    JSONObject(item.raw.toString()),
                )
            }
            write(root)
        }
    }

    fun recordRun(manifest: JSONObject) {
        synchronized(lock) {
            val root = readRoot()
            val existing = root.optJSONArray("runs") ?: JSONArray()
            val runs = JSONArray()
            runs.put(JSONObject(manifest.toString()))
            for (index in 0 until existing.length()) {
                if (runs.length() >= MAX_RUNS) break
                existing.optJSONObject(index)?.let {
                    runs.put(JSONObject(it.toString()))
                }
            }
            root.put("runs", runs)
            write(root)
        }
    }

    private fun read(): Map<String, JSONObject> {
        val sources = readRoot().optJSONObject("sources") ?: return emptyMap()
        return buildMap {
            sources.keys().forEach { key ->
                sources.optJSONObject(key)?.let { put(key, it) }
            }
        }
    }

    private fun readRoot(): JSONObject {
        val existing = if (file.isFile) {
            runCatching {
                JSONObject(file.readText(Charsets.UTF_8))
            }.getOrNull()
        } else {
            null
        }
        return JSONObject()
            .put("version", 1)
            .put(
                "sources",
                existing?.optJSONObject("sources") ?: JSONObject(),
            )
            .put(
                "records",
                existing?.optJSONObject("records") ?: JSONObject(),
            )
            .put(
                "runs",
                existing?.optJSONArray("runs") ?: JSONArray(),
            )
    }

    private fun write(root: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(root.toString(), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temporary.delete()
        }
    }

    private companion object {
        private const val MAX_RUNS = 100
        val lock = Any()
    }
}

data class JournalPortableImportedItem(
    val sourceKey: String,
    val sourceName: String,
    val localClientId: String,
    val raw: JSONObject,
)

enum class JournalPortableImportMode(val wireName: String) {
    SKIP("skip"),
    REPLACE("replace"),
    COPY("copy"),
    ;

    companion object {
        fun parse(value: String): JournalPortableImportMode =
            entries.firstOrNull { it.wireName == value.trim() }
                ?: SKIP
    }
}

enum class JournalPortableImportAction {
    ADD,
    SKIP,
    REPLACE,
    COPY,
}

data class JournalPortableImportDecision(
    val action: JournalPortableImportAction,
    val ledgerKey: String,
)

object JournalPortableImportPlanner {
    fun copyLedgerKey(
        sourceKey: String,
        archiveId: String = "",
        sourceName: String = "",
    ): String {
        val archive = archiveId.trim()
            .ifBlank { sourceName.trim().ifBlank { "archive" } }
        return "copy:${hash("$archive\n$sourceKey")}"
    }

    fun decide(
        sourceKey: String,
        knownKeys: Set<String>,
        mode: JournalPortableImportMode,
        archiveId: String = "",
        sourceName: String = "",
    ): JournalPortableImportDecision {
        val known = sourceKey in knownKeys
        val copyKey = copyLedgerKey(
            sourceKey,
            archiveId,
            sourceName,
        )
        if (!known && copyKey in knownKeys) {
            return JournalPortableImportDecision(
                JournalPortableImportAction.SKIP,
                sourceKey,
            )
        }
        if (!known) {
            return JournalPortableImportDecision(
                JournalPortableImportAction.ADD,
                sourceKey,
            )
        }
        return when (mode) {
            JournalPortableImportMode.SKIP ->
                JournalPortableImportDecision(
                    JournalPortableImportAction.SKIP,
                    sourceKey,
                )
            JournalPortableImportMode.REPLACE ->
                JournalPortableImportDecision(
                    JournalPortableImportAction.REPLACE,
                    sourceKey,
                )
            JournalPortableImportMode.COPY -> {
                JournalPortableImportDecision(
                    action = if (copyKey in knownKeys) {
                        JournalPortableImportAction.SKIP
                    } else {
                        JournalPortableImportAction.COPY
                    },
                    ledgerKey = copyKey,
                )
            }
        }
    }

    private fun hash(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") {
                (it.toInt() and 0xff).toString(16).padStart(2, '0')
            }
}

private fun JournalPortableEntry.localDate(): String =
    Instant.parse(createdAt)
        .atZone(ZoneId.of("Asia/Shanghai"))
        .toLocalDate()
        .toString()
