package com.xiaoying.journal

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject

object JournalImportSourceParser {
    fun scan(
        file: File,
        sourceName: String,
        knownSourceKeys: Set<String> = emptySet(),
    ): JournalPortableArchiveScan {
        require(file.isFile && file.length() > 0L) {
            "Import source is missing."
        }
        return if (JournalExternalImportParser.isZip(file)) {
            JournalExternalImportParser.scanZip(
                file,
                sourceName,
                knownSourceKeys,
            )
        } else {
            JournalExternalImportParser.scanFile(
                file,
                sourceName,
                knownSourceKeys,
            )
        }
    }
}

object JournalExternalImportParser {
    private const val MAX_SOURCE_BYTES = 20L * 1024 * 1024
    private const val MAX_ZIP_FILES = 10_000
    private val TEXT_EXTENSIONS = setOf(
        "md",
        "markdown",
        "txt",
        "text",
        "html",
        "htm",
    )
    private val MEDIA_EXTENSIONS = setOf(
        "jpg",
        "jpeg",
        "png",
        "webp",
        "gif",
        "heic",
        "heif",
        "mp3",
        "m4a",
        "aac",
        "wav",
        "mp4",
        "mov",
        "m4v",
        "pdf",
    )

    fun isSupportedText(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in TEXT_EXTENSIONS

    fun isSupportedMetadata(name: String): Boolean =
        name.substringAfterLast('.', "").equals("json", true)

    fun isSupportedMedia(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in MEDIA_EXTENSIONS

    fun isZip(file: File): Boolean {
        if (file.length() < 4L) return false
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4b.toByte() &&
                (
                    header[2] == 0x03.toByte() ||
                        header[2] == 0x05.toByte()
                    )
        }
    }

    fun scanFile(
        file: File,
        sourceName: String,
        knownSourceKeys: Set<String> = emptySet(),
    ): JournalPortableArchiveScan {
        if (file.length() > MAX_SOURCE_BYTES) {
            throw IOException("Import source is too large.")
        }
        val text = file.readText(Charsets.UTF_8)
        val parsed = parseContent(
            text = text,
            sourceName = sourceName.ifBlank { file.name },
            lastModified = file.lastModified(),
        )
        return scanResult(
            sourceName = sourceName.ifBlank { file.name },
            records = parsed,
            knownSourceKeys = knownSourceKeys,
            unknownFileCount = 0,
        )
    }

    fun scanZip(
        file: File,
        sourceName: String,
        knownSourceKeys: Set<String> = emptySet(),
    ): JournalPortableArchiveScan {
        ZipFile(file).use { zip ->
            zip.getEntry("manifest.json")?.let { manifestEntry ->
                val manifest = runCatching {
                    JSONObject(readZipText(zip, manifestEntry))
                }.getOrNull()
                if (
                    manifest?.optString("format") ==
                    JournalPortableArchiveParser.FORMAT
                ) {
                    return JournalPortableArchiveParser.scan(
                        file,
                        sourceName,
                        knownSourceKeys,
                    )
                }
            }
            val records = mutableListOf<ParsedRecord>()
            var unknown = 0
            val files = zip.entries().asSequence()
                .filterNot { it.isDirectory }
                .take(MAX_ZIP_FILES + 1)
                .toList()
            require(files.size <= MAX_ZIP_FILES) {
                "Import archive contains too many files."
            }
            val mediaIndex = ZipMediaIndex(files)
            val usedMedia = mutableSetOf<String>()
            files.forEach { entry ->
                    val name = entry.name
                    val extension = name.substringAfterLast('.')
                        .lowercase()
                    when {
                        extension == "json" -> {
                            records += parseJson(
                                text = readZipText(zip, entry),
                                sourcePath = name,
                                timestamp = entry.time,
                                mediaIndex = mediaIndex,
                                usedMedia = usedMedia,
                            )
                        }
                        extension in TEXT_EXTENSIONS -> {
                            records += parseContent(
                                text = readZipText(zip, entry),
                                sourceName = name.substringAfterLast('/'),
                                lastModified = entry.time,
                                sourcePath = name,
                                mediaIndex = mediaIndex,
                                usedMedia = usedMedia,
                            )
                        }
                        extension in MEDIA_EXTENSIONS -> Unit
                        else -> unknown += 1
                    }
                }
            return scanResult(
                sourceName = sourceName.ifBlank { file.name },
                records = records,
                knownSourceKeys = knownSourceKeys,
                unknownFileCount = unknown +
                    mediaIndex.usedPathsSnapshot().count {
                        it !in usedMedia
                    },
                includeRecordMedia = false,
            )
        }
    }

    private fun parseContent(
        text: String,
        sourceName: String,
        lastModified: Long,
        sourcePath: String = "",
        mediaIndex: ZipMediaIndex? = null,
        usedMedia: MutableSet<String>? = null,
    ): List<ParsedRecord> {
        val trimmed = text.trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching {
                parseJson(
                    text = text,
                    sourcePath = sourcePath.ifBlank { sourceName },
                    timestamp = lastModified,
                    mediaIndex = mediaIndex,
                    usedMedia = usedMedia,
                )
            }.getOrNull()?.let { return it }
        }
        val frontMatter = parseFrontMatter(text)
        val body = frontMatter?.body ?: text
        val metadata = frontMatter?.metadata ?: JSONObject()
        val createdAt = normalizeDate(
            firstString(
                metadata,
                "created_at",
                "createdAt",
                "date",
                "datetime",
                "time",
            ),
            lastModified,
        )
        val sourceId = firstString(metadata, "id", "uuid", "entry_id")
        val tags = parseTags(
            metadata.opt("tags") ?: metadata.opt("tag"),
        )
        val isHtml = sourceName.endsWith(".html", true) ||
            sourceName.endsWith(".htm", true)
        val media = resolveLinkedMedia(
            body = body,
            sourcePath = sourcePath.ifBlank { sourceName },
            mediaIndex = mediaIndex,
            usedMedia = usedMedia,
        )
        val entry = JournalPortableEntry(
            sourceKey = sourceKey(sourceId, createdAt, body),
            sourceId = sourceId,
            kind = "text",
            body = if (isHtml) {
                plainText(media.rewrittenBody)
            } else {
                media.rewrittenBody.trim()
            },
            tags = tags,
            createdAt = createdAt,
            isPrivate = metadata.optBoolean("private", false),
            bodyHtml = if (isHtml) media.rewrittenBody else "",
            themeId = "sakura-paper",
            attachments = media.attachments,
            raw = JSONObject()
                .put("format", "external-text")
                .put("sourcePath", sourcePath.ifBlank { sourceName })
                .put("frontMatter", metadata)
                .put("text", text),
        )
        return listOf(ParsedRecord(entry, 0))
    }

    private fun parseJson(
        text: String,
        sourcePath: String,
        timestamp: Long,
        mediaIndex: ZipMediaIndex? = null,
        usedMedia: MutableSet<String>? = null,
    ): List<ParsedRecord> {
        val root = text.trimStart().let {
            if (it.startsWith("[")) {
                JSONArray(text)
            } else {
                JSONObject(text)
            }
        }
        return parseJson(
            root,
            sourcePath,
            timestamp,
            mediaIndex,
            usedMedia,
        )
    }

    private fun parseJson(
        root: Any,
        sourcePath: String,
        timestamp: Long,
        mediaIndex: ZipMediaIndex? = null,
        usedMedia: MutableSet<String>? = null,
    ): List<ParsedRecord> {
        val items = when (root) {
            is JSONArray -> root
            is JSONObject -> {
                val nested = root.optJSONArray("entries")
                    ?: root.optJSONArray("items")
                    ?: root.optJSONArray("moments")
                    ?: root.optJSONArray("records")
                nested ?: JSONArray().put(root)
            }
            else -> JSONArray()
        }
        val output = mutableListOf<ParsedRecord>()
        val journivExport = root is JSONObject &&
            root.optString("export_version").isNotBlank() &&
            root.has("moments")
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val nestedEntry = item.optJSONObject("entry")
            val sourceId = nestedEntry?.let {
                firstString(it, "external_id", "uuid", "id")
            }.orEmpty().ifBlank {
                firstString(
                    item,
                    "external_id",
                    "uuid",
                    "id",
                    "entry_id",
                    "client_entry_id",
                )
            }
            val rawBody = firstString(
                item,
                "text",
                "content",
                "body",
                "markdown",
                "transcript",
                "note",
            ).ifBlank {
                nestedEntry?.let {
                    firstString(
                        it,
                        "content_plain_text",
                        "text",
                        "content",
                        "markdown",
                    )
                }.orEmpty()
            }
            val rawHtml = firstString(
                item,
                "html",
                "body_html",
            ).ifBlank {
                nestedEntry?.let {
                    firstString(it, "content_html", "html")
                }.orEmpty()
            }
            val title = nestedEntry?.optString("title")
                .orEmpty()
                .trim()
            var body = rawBody.ifBlank { plainText(rawHtml) }
            if (
                journivExport &&
                body.isBlank() &&
                nestedEntry?.has("content_delta") == true
            ) {
                body =
                    "[Journiv rich-text block preserved in source record]"
            }
            if (title.isNotBlank() && !body.startsWith("# $title")) {
                body = if (body.isBlank()) {
                    "# $title"
                } else {
                    "# $title\n\n$body"
                }
            }
            val createdAt = normalizeDate(
                firstString(
                    item,
                    "creationDate",
                    "created_at",
                    "createdAt",
                    "date",
                    "startDate",
                    "timestamp",
                    "logged_at",
                    "logged_date",
                    "entry_datetime_utc",
                ).ifBlank {
                    nestedEntry?.let {
                        firstString(it, "created_at", "createdAt", "date")
                    }.orEmpty()
                },
                timestamp,
            )
            val tags = parseTags(
                item.opt("tags") ?: item.opt("tag"),
            )
            val structuredMedia = resolveStructuredMedia(
                item = item,
                sourcePath = sourcePath,
                mediaIndex = mediaIndex,
                usedMedia = usedMedia,
            )
            val referencedMedia = resolveLinkedMedia(
                body = body,
                sourcePath = sourcePath,
                mediaIndex = mediaIndex,
                usedMedia = usedMedia,
            )
            val attachments = (
                structuredMedia.attachments +
                    referencedMedia.attachments
                ).distinctBy { it.archivePath }
            if (
                body.isBlank() &&
                rawHtml.isBlank() &&
                attachments.isEmpty()
            ) {
                continue
            }
            var rewrittenBody = body
            referencedMedia.rewrites.forEach { (value, attachmentId) ->
                rewrittenBody = rewrittenBody.replace(
                    value,
                    "attachment:$attachmentId",
                )
            }
            structuredMedia.rewrites.forEach { (value, attachmentId) ->
                if (value.length >= 4) {
                    rewrittenBody = rewrittenBody.replace(
                        value,
                        "attachment:$attachmentId",
                    )
                }
            }
            var rewrittenHtml = rawHtml
            referencedMedia.rewrites.forEach { (value, attachmentId) ->
                rewrittenHtml = rewrittenHtml.replace(
                    value,
                    "attachment:$attachmentId",
                )
            }
            val unsupportedMedia =
                structuredMedia.unresolvedCount
            output += ParsedRecord(
                entry = JournalPortableEntry(
                    sourceKey = sourceKey(sourceId, createdAt, body),
                    sourceId = sourceId,
                    kind = normalizeKind(
                        firstString(item, "kind", "type")
                            .ifBlank {
                                attachments.firstOrNull()
                                    ?.mimeType
                                    .orEmpty()
                            },
                    ),
                    body = rewrittenBody.trim(),
                    tags = tags,
                    createdAt = createdAt,
                    isPrivate = item.optBoolean("is_private", false) ||
                        item.optBoolean("private", false) ||
                        nestedEntry?.optBoolean(
                            "is_private",
                            false,
                        ) == true,
                    bodyHtml = rewrittenHtml,
                    themeId = firstString(item, "theme_id", "themeId")
                        .ifBlank { "sakura-paper" },
                    attachments = attachments,
                    raw = JSONObject(item.toString())
                        .put(
                            "_xiaoying_import_source",
                            sourcePath,
                        ),
                ),
                unsupportedMedia = unsupportedMedia,
            )
        }
        return output
    }

    private fun scanResult(
        sourceName: String,
        records: List<ParsedRecord>,
        knownSourceKeys: Set<String>,
        unknownFileCount: Int,
        includeRecordMedia: Boolean = true,
    ): JournalPortableArchiveScan {
        val entries = records
            .map { it.entry }
            .distinctBy { it.sourceKey }
        return JournalPortableArchiveScan(
            sourceName = sourceName,
            createdAt = Instant.now().toString(),
            entries = entries,
            mediaCount = entries.sumOf { it.attachments.size },
            unknownFileCount = unknownFileCount +
                if (includeRecordMedia) {
                    records.sumOf { it.unsupportedMedia }
                } else {
                    0
                },
            duplicateCount = entries.count {
                it.sourceKey in knownSourceKeys
            },
        )
    }

    private fun readZipText(
        zip: ZipFile,
        entry: java.util.zip.ZipEntry,
    ): String {
        if (entry.size > MAX_SOURCE_BYTES) {
            throw IOException("Import file is too large: ${entry.name}")
        }
        return zip.getInputStream(entry).use { input ->
            val bytes = input.readNBytes(MAX_SOURCE_BYTES.toInt() + 1)
            if (bytes.size.toLong() > MAX_SOURCE_BYTES) {
                throw IOException("Import file is too large: ${entry.name}")
            }
            bytes.toString(Charsets.UTF_8)
        }
    }

    private fun parseFrontMatter(
        text: String,
    ): FrontMatter? {
        if (!text.startsWith("---")) return null
        val end = text.indexOf("\n---", startIndex = 3)
        if (end < 0) return null
        val metadata = JSONObject()
        text.substring(3, end)
            .lineSequence()
            .forEach { line ->
                val split = line.indexOf(':')
                if (split <= 0) return@forEach
                val key = line.substring(0, split).trim()
                val value = line.substring(split + 1)
                    .trim()
                    .trim('"', '\'')
                if (key.isNotBlank()) metadata.put(key, value)
            }
        return FrontMatter(
            metadata = metadata,
            body = text.substring(end + 4).trimStart(),
        )
    }

    private fun parseTags(value: Any?): List<String> = when (value) {
        is JSONArray -> buildList {
            for (index in 0 until value.length()) {
                value.optString(index)
                    .trim()
                    .removePrefix("#")
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
        is String -> value.split(',', ' ')
            .map { it.trim().removePrefix("#") }
            .filter(String::isNotBlank)
        else -> emptyList()
    }

    private fun resolveStructuredMedia(
        item: JSONObject,
        sourcePath: String,
        mediaIndex: ZipMediaIndex?,
        usedMedia: MutableSet<String>?,
    ): MediaResolution {
        val attachments = mutableListOf<JournalPortableAttachment>()
        val rewrites = mutableMapOf<String, String>()
        var unresolved = 0
        listOf(
            "photos",
            "videos",
            "audio",
            "attachments",
            "media",
        ).forEach { key ->
            val values = item.optJSONArray(key) ?: return@forEach
            for (index in 0 until values.length()) {
                val value = values.opt(index)
                val details = value as? JSONObject
                val direct = when (value) {
                    is String -> value
                    else -> ""
                }
                val reference = direct.ifBlank {
                    details?.let {
                        firstString(
                            it,
                            "path",
                            "file_path",
                            "filename",
                            "fileName",
                            "name",
                            "identifier",
                            "md5",
                            "id",
                        )
                    }.orEmpty()
                }
                if (reference.isBlank()) {
                    unresolved += 1
                    continue
                }
                val declaredType = details?.let {
                    firstString(
                        it,
                        "type",
                        "media_type",
                        "mimeType",
                        "extension",
                    )
                }.orEmpty()
                val extension = declaredType
                    .substringAfterLast('/')
                    .removePrefix(".")
                    .lowercase()
                    .replace("jpeg", "jpg")
                val resolved = mediaIndex?.resolve(
                    reference,
                    sourcePath,
                ) ?: extension.takeIf(String::isNotBlank)
                    ?.let { mediaIndex?.resolve("$reference.$it", sourcePath) }
                if (resolved == null) {
                    unresolved += 1
                    continue
                }
                if (usedMedia?.add(resolved.path) == false) continue
                val sourceId = details?.let {
                    firstString(
                        it,
                        "identifier",
                        "id",
                        "md5",
                        "filename",
                        "fileName",
                    )
                }.orEmpty().ifBlank {
                    digest(resolved.path)
                }
                val mimeType = details?.let {
                    firstString(it, "mimeType", "type")
                }.orEmpty().let {
                    normalizeMime(it, resolved.name)
                }
                attachments += JournalPortableAttachment(
                    sourceId = sourceId,
                    name = resolved.name,
                    mimeType = mimeType,
                    archivePath = resolved.path,
                )
                rewrites[reference] = sourceId
                details?.let { media ->
                    listOf(
                        "filename",
                        "fileName",
                        "name",
                        "path",
                        "file_path",
                    ).forEach { field ->
                        val alias = media.optString(field).trim()
                        if (alias.length >= 4) {
                            rewrites[alias] = sourceId
                        }
                    }
                }
            }
        }
        return MediaResolution(
            attachments = attachments,
            rewrites = rewrites,
            unresolvedCount = unresolved,
        )
    }

    private fun resolveLinkedMedia(
        body: String,
        sourcePath: String,
        mediaIndex: ZipMediaIndex?,
        usedMedia: MutableSet<String>?,
    ): MediaResolution {
        if (mediaIndex == null || body.isBlank()) {
            return MediaResolution(rewrittenBody = body)
        }
        val references = linkedMapOf<String, String>()
        Regex("!?\\[[^\\]]*]\\(([^)\\s]+)")
            .findAll(body)
            .forEach { match ->
                val value = match.groupValues[1]
                if (value.substringAfterLast('.', "").lowercase() in
                    MEDIA_EXTENSIONS
                ) {
                    references[value] = value
                }
            }
        Regex("(?i)<img[^>]+src=[\"']([^\"']+)[\"']")
            .findAll(body)
            .forEach { match ->
                val value = match.groupValues[1]
                references[value] = value
            }
        val attachments = mutableListOf<JournalPortableAttachment>()
        val rewrites = mutableMapOf<String, String>()
        references.values.forEach { reference ->
            val resolved = mediaIndex.resolve(reference, sourcePath)
                ?: return@forEach
            if (usedMedia?.add(resolved.path) == false) return@forEach
            val sourceId = digest(resolved.path)
            attachments += JournalPortableAttachment(
                sourceId = sourceId,
                name = resolved.name,
                mimeType = normalizeMime("", resolved.name),
                archivePath = resolved.path,
            )
            rewrites[reference] = sourceId
        }
        var rewrittenBody = body
        rewrites.forEach { (value, attachmentId) ->
            rewrittenBody = rewrittenBody.replace(
                value,
                "attachment:$attachmentId",
            )
        }
        return MediaResolution(
            rewrittenBody = rewrittenBody,
            attachments = attachments,
            rewrites = rewrites,
            unresolvedCount = (references.size - attachments.size)
                .coerceAtLeast(0),
        )
    }

    private fun normalizeMime(value: String, name: String): String {
        val clean = value.trim().lowercase()
        if (clean.startsWith("image/") ||
            clean.startsWith("audio/") ||
            clean.startsWith("video/") ||
            clean == "application/pdf"
        ) {
            return clean
        }
        val extension = name.substringAfterLast('.', "")
            .lowercase()
            .ifBlank { clean.removePrefix(".") }
        return when (extension) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "wav" -> "audio/wav"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") {
                (it.toInt() and 0xff)
                    .toString(16)
                    .padStart(2, '0')
            }

    private class ZipMediaIndex(entries: List<ZipEntry>) {
        private val paths = entries
            .filter {
                it.name.substringAfterLast('.', "").lowercase() in
                    MEDIA_EXTENSIONS
            }
            .associateBy { it.name.lowercase() }
        private val byName = paths.values.groupBy {
            it.name.substringAfterLast('/').lowercase()
        }

        fun resolve(reference: String, sourcePath: String): ZipMedia? {
            val clean = reference.trim()
                .substringBefore('#')
                .substringBefore('?')
                .replace("%20", " ")
            if (
                clean.isBlank() ||
                clean.startsWith("data:") ||
                clean.startsWith("http://") ||
                clean.startsWith("https://")
            ) {
                return null
            }
            val candidates = buildList {
                add(clean)
                add(relativePath(sourcePath, clean))
                add(clean.trimStart('/'))
            }
            candidates.forEach { candidate ->
                paths[candidate.lowercase()]?.let { return it.toMedia() }
            }
            byName[clean.substringAfterLast('/').lowercase()]
                ?.firstOrNull()
                ?.let { return it.toMedia() }
            return null
        }

        fun usedPathsSnapshot(): Set<String> =
            paths.values.map { it.name }.toSet()

        private fun relativePath(
            sourcePath: String,
            reference: String,
        ): String {
            val parent = sourcePath.substringBeforeLast('/', "")
            val combined = if (parent.isBlank()) {
                reference
            } else {
                "$parent/$reference"
            }
            val parts = mutableListOf<String>()
            combined.replace('\\', '/').split('/').forEach { part ->
                when (part) {
                    "", "." -> Unit
                    ".." -> if (parts.isNotEmpty()) {
                        parts.removeAt(parts.lastIndex)
                    }
                    else -> parts += part
                }
            }
            return parts.joinToString("/")
        }

        private fun ZipEntry.toMedia(): ZipMedia = ZipMedia(
            path = name,
            name = name.substringAfterLast('/'),
            mimeType = normalizeMime("", name),
        )
    }

    private data class ZipMedia(
        val path: String,
        val name: String,
        val mimeType: String,
    )

    private fun normalizeKind(value: String): String {
        val clean = value.lowercase()
        return when {
            clean.contains("audio") ||
                clean.contains("voice") -> "voice"
            clean.contains("video") -> "video"
            clean.contains("photo") ||
                clean.contains("image") -> "photo"
            clean.contains("music") -> "music"
            clean.contains("file") -> "file"
            else -> "text"
        }
    }

    private fun normalizeDate(value: String, fallback: Long): String {
        val clean = value.trim()
        if (clean.isBlank()) {
            return Instant.ofEpochMilli(
                fallback.coerceAtLeast(0L),
            ).toString()
        }
        clean.toDoubleOrNull()?.let { numeric ->
            val millis = if (numeric > 10_000_000_000.0) {
                numeric.toLong()
            } else {
                (numeric * 1000).toLong()
            }
            return Instant.ofEpochMilli(millis).toString()
        }
        runCatching { Instant.parse(clean) }.getOrNull()?.let {
            return it.toString()
        }
        runCatching { OffsetDateTime.parse(clean) }.getOrNull()?.let {
            return it.toInstant().toString()
        }
        listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd",
        ).forEach { pattern ->
            runCatching {
                val parsed = if (pattern.contains("H")) {
                    LocalDateTime.parse(
                        clean,
                        DateTimeFormatter.ofPattern(pattern),
                    )
                } else {
                    LocalDate.parse(
                        clean,
                        DateTimeFormatter.ofPattern(pattern),
                    ).atStartOfDay()
                }
                return parsed
                    .atZone(ZoneId.of("Asia/Shanghai"))
                    .toInstant()
                    .toString()
            }
        }
        return Instant.ofEpochMilli(fallback.coerceAtLeast(0L)).toString()
    }

    private fun firstString(
        item: JSONObject,
        vararg keys: String,
    ): String = keys.firstNotNullOfOrNull { key ->
        item.opt(key)?.toString()?.trim()?.takeIf {
            it.isNotBlank() && it != "null"
        }
    }.orEmpty()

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

    private fun plainText(html: String): String =
        html.replace(Regex("(?is)<script.*?</script>"), " ")
            .replace(Regex("(?is)<style.*?</style>"), " ")
            .replace(Regex("(?s)<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

    private data class ParsedRecord(
        val entry: JournalPortableEntry,
        val unsupportedMedia: Int,
    )

    private data class MediaResolution(
        val rewrittenBody: String = "",
        val attachments: List<JournalPortableAttachment> =
            emptyList(),
        val rewrites: Map<String, String> = emptyMap(),
        val unresolvedCount: Int = 0,
    )

    private data class FrontMatter(
        val metadata: JSONObject,
        val body: String,
    )
}
