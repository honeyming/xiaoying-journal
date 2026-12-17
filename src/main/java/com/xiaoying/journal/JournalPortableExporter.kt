package com.xiaoying.journal

import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

data class JournalPortableExportOptions(
    val startDate: String = "",
    val endDate: String = "",
    val tag: String = "",
    val place: String = "",
    val favoriteOnly: Boolean = false,
    val mediaType: String = "all",
    val includeMedia: Boolean = true,
) {
    companion object {
        fun fromJson(value: JSONObject): JournalPortableExportOptions {
            val start = value.optString("startDate").trim().let(::validDate)
            val end = value.optString("endDate").trim().let(::validDate)
            if (start.isNotBlank() && end.isNotBlank()) {
                require(start <= end) {
                    "Export start date must be before the end date."
                }
            }
            val media = value.optString("mediaType", "all")
                .trim()
                .lowercase()
            require(media in setOf("all", "image", "video", "audio", "file")) {
                "Export media type is invalid."
            }
            return JournalPortableExportOptions(
                startDate = start,
                endDate = end,
                tag = value.optString("tag").trim().take(80),
                place = value.optString("place").trim().take(120),
                favoriteOnly = value.optBoolean("favoriteOnly", false),
                mediaType = media,
                includeMedia = value.optBoolean("includeMedia", true),
            )
        }

        private fun validDate(value: String): String {
            if (value.isBlank()) return ""
            return LocalDate.parse(value).toString()
        }
    }
}

object JournalPortableExporter {
    const val FORMAT = "xiaoying-portable-journal-v2"
    const val MANIFEST_VERSION = 2

    fun filterEntries(
        timeline: JSONObject,
        options: JournalPortableExportOptions,
    ): JSONArray {
        val source = timeline.optJSONArray("items") ?: JSONArray()
        val tag = options.tag.removePrefix("#").lowercase()
        val placeQuery = options.place.lowercase()
        return JSONArray().apply {
            for (index in 0 until source.length()) {
                val entry = source.optJSONObject(index) ?: continue
                val date = entry.optString("local_date")
                if (
                    options.startDate.isNotBlank() &&
                    date < options.startDate
                ) continue
                if (
                    options.endDate.isNotBlank() &&
                    date > options.endDate
                ) continue
                if (
                    options.favoriteOnly &&
                    entry.optBoolean("is_favorite", false).not()
                ) continue
                if (
                    tag.isNotBlank() &&
                    !tags(entry).any {
                        it.lowercase() == tag
                    }
                ) continue
                if (
                    placeQuery.isNotBlank() &&
                    !placeText(entry).lowercase().contains(placeQuery)
                ) continue
                if (!matchesMedia(entry, options.mediaType)) continue
                put(JSONObject(entry.toString()))
            }
        }
    }

    fun write(
        output: OutputStream,
        entries: JSONArray,
        options: JournalPortableExportOptions,
        attachmentResolver: (JSONObject) -> File? = { null },
    ): JSONObject {
        val written = mutableSetOf<String>()
        val media = JSONArray()
        val entryRecords = JSONArray()
        var mediaCount = 0
        ZipOutputStream(output).use { archive ->
            fun entry(name: String, value: String) {
                if (!written.add(name)) return
                archive.putNextEntry(ZipEntry(name))
                archive.write(value.toByteArray(Charsets.UTF_8))
                archive.closeEntry()
            }
            val identifiers = mutableMapOf<String, Int>()
            val stems = buildList {
                for (index in 0 until entries.length()) {
                    val entry = entries.optJSONObject(index) ?: continue
                    val base = JournalEntryExporter.fileStem(entry)
                    val count = (identifiers[base] ?: 0) + 1
                    identifiers[base] = count
                    add(
                        String.format(
                            "%04d-%s%s",
                            index + 1,
                            base,
                            if (count == 1) "" else "-$count",
                        ),
                    )
                }
            }
            entries.toString().let {
                entry("entries.json", it)
            }
            entry("entries.csv", csv(entries))
            for (index in 0 until entries.length()) {
                val item = entries.optJSONObject(index) ?: continue
                val stem = stems.getOrNull(index) ?: "entry-${index + 1}"
                val attachments = mediaForEntry(
                    item,
                    stem,
                    options.includeMedia,
                    attachmentResolver,
                )
                attachments.forEach { (metadata, file) ->
                    metadata.put("sha256", sha256(file))
                    metadata.put("byteSize", file.length())
                    media.put(metadata)
                }
                val exportAttachments = attachments.map { (metadata, _) ->
                    JournalExportAttachment(
                        fileName = metadata.optString("name"),
                        mimeType = metadata.optString("mimeType"),
                        attachmentId = metadata.optString("attachmentId"),
                        href = "../${metadata.optString("archivePath")}",
                    )
                }
                val markdown = markdownWithLinks(
                    item,
                    exportAttachments,
                )
                entry("entries/$stem.md", markdown)
                val html = htmlWithLinks(
                    item,
                    exportAttachments,
                )
                entry("entries/$stem.html", html)
                val uid = stableUid(item, markdown)
                entryRecords.put(
                    JSONObject()
                        .put("uid", uid)
                        .put("sourceEntryId", entryId(item))
                        .put("sha256", sha256(item.toString()))
                        .put("markdownPath", "entries/$stem.md")
                        .put("htmlPath", "entries/$stem.html")
                        .put(
                            "media",
                            JSONArray().apply {
                                attachments.forEach { (metadata, _) ->
                                    put(
                                        JSONObject()
                                            .put(
                                                "archivePath",
                                                metadata.optString(
                                                    "archivePath",
                                                ),
                                            )
                                            .put(
                                                "sha256",
                                                metadata.optString("sha256"),
                                            ),
                                    )
                                }
                            },
                        ),
                )
                attachments.forEach { (metadata, file) ->
                    val archiveName = metadata.getString("archivePath")
                    if (!written.add(archiveName)) return@forEach
                    archive.putNextEntry(ZipEntry(archiveName))
                    file.inputStream().use { it.copyTo(archive) }
                    archive.closeEntry()
                    mediaCount += 1
                }
            }
            val manifest = JSONObject()
                .put("format", FORMAT)
                .put("manifestVersion", MANIFEST_VERSION)
                .put(
                    "archiveId",
                    UUID.randomUUID().toString(),
                )
                .put("createdAt", Instant.now().toString())
                .put("entryCount", entries.length())
                .put("mediaCount", mediaCount)
                .put("includeMedia", options.includeMedia)
                .put(
                    "filters",
                    JSONObject()
                        .put("startDate", options.startDate)
                        .put("endDate", options.endDate)
                        .put("tag", options.tag)
                        .put("place", options.place)
                        .put("favoriteOnly", options.favoriteOnly)
                        .put("mediaType", options.mediaType),
                )
                .put("entriesManifest", entryRecords)
                .put("media", media)
            entry("manifest.json", manifest.toString())
        }
        return JSONObject()
            .put("entries", entries.length())
            .put("media", mediaCount)
            .put("manifestVersion", MANIFEST_VERSION)
    }

    private fun mediaForEntry(
        entry: JSONObject,
        stem: String,
        includeMedia: Boolean,
        resolver: (JSONObject) -> File?,
    ): List<Pair<JSONObject, File>> {
        if (!includeMedia) return emptyList()
        val source = entry.optJSONArray("attachments") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                val attachment = source.optJSONObject(index) ?: continue
                val file = resolver(JSONObject(attachment.toString()))
                    ?: continue
                val name = safeName(
                    attachment.optString("file_name")
                        .ifBlank { "attachment-${index + 1}" },
                )
                val archivePath = "media/$stem/$name"
                add(
                    JSONObject()
                        .put("entryId", entryId(entry))
                        .put("attachmentId", attachment.optString("id"))
                        .put("name", name)
                        .put("mimeType", attachment.optString("mime_type"))
                        .put("archivePath", archivePath) to file,
                )
            }
        }
    }

    private fun markdownWithLinks(
        entry: JSONObject,
        attachments: List<JournalExportAttachment>,
    ): String = JournalEntryExporter.renderMarkdown(entry, attachments)

    private fun htmlWithLinks(
        entry: JSONObject,
        attachments: List<JournalExportAttachment>,
    ): String = JournalEntryExporter.renderHtml(entry, attachments = attachments)

    private fun csv(entries: JSONArray): String = buildString {
        appendLine(
            "id,date,time,title,body,place,tags,favorite,pinned," +
                "attachment_count,attachment_types",
        )
        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue
            val attachments = entry.optJSONArray("attachments") ?: JSONArray()
            val types = buildSet {
                for (item in 0 until attachments.length()) {
                    attachments.optJSONObject(item)
                        ?.optString("mime_type")
                        ?.substringBefore('/')
                        ?.takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            val values = listOf(
                entryId(entry),
                entry.optString("local_date"),
                entry.optString("created_at_utc"),
                title(entry),
                entry.optString("body")
                    .ifBlank { entry.optString("transcript") },
                placeText(entry),
                tags(entry).joinToString(" "),
                entry.optBoolean("is_favorite", false).toString(),
                entry.optBoolean("is_pinned", false).toString(),
                attachments.length().toString(),
                types.sorted().joinToString(" "),
            )
            appendLine(values.joinToString(",") { csvCell(it) })
        }
    }

    private fun matchesMedia(entry: JSONObject, type: String): Boolean {
        if (type == "all") return true
        val attachments = entry.optJSONArray("attachments") ?: return false
        for (index in 0 until attachments.length()) {
            val mime = attachments.optJSONObject(index)
                ?.optString("mime_type")
                .orEmpty()
            when (type) {
                "image" -> if (mime.startsWith("image/")) return true
                "video" -> if (mime.startsWith("video/")) return true
                "audio" -> if (mime.startsWith("audio/")) return true
                "file" -> if (
                    mime.isNotBlank() &&
                    !mime.startsWith("image/") &&
                    !mime.startsWith("video/") &&
                    !mime.startsWith("audio/")
                ) return true
            }
        }
        return false
    }

    private fun tags(entry: JSONObject): List<String> {
        val source = entry.optJSONArray("tags") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optString(index)
                    .trim()
                    .removePrefix("#")
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun placeText(entry: JSONObject): String = listOf(
        entry.optString("place_name"),
        entry.optString("place_address"),
        entry.optString("place_city"),
        entry.optString("place_region"),
        entry.optString("place_country"),
    ).filter(String::isNotBlank)
        .distinct()
        .joinToString(" · ")

    private fun title(entry: JSONObject): String {
        val body = entry.optString("body")
            .ifBlank { entry.optString("transcript") }
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .removePrefix("#")
            .trim()
        return body.take(80)
    }

    private fun entryId(entry: JSONObject): String =
        entry.optString("id").ifBlank {
            entry.optString("client_entry_id")
        }

    private fun stableUid(entry: JSONObject, fallback: String): String =
        entryId(entry).ifBlank {
            sha256("${entry.optString("created_at_utc")}\n$fallback")
        }

    private fun sha256(file: File): String {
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
            "%02x".format(it.toInt() and 0xff)
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") {
                "%02x".format(it.toInt() and 0xff)
            }

    private fun csvCell(value: String): String =
        "\"${value.replace("\"", "\"\"")}\""

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-', '.')
            .take(120)
            .ifBlank { "attachment" }

}
