package com.xiaoying.journal

import java.io.File
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class JournalCapture(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val sharedText: String,
    val body: String,
    val capturedAt: String,
    val extractionStatus: String,
    val extractionError: String,
    val files: List<OutboxFile>,
    val canonicalIdentity: String = "",
    val selectedText: String = "",
    val captureKind: String = "page",
    val knowledgeSourceIds: List<String> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("sourceUrl", sourceUrl)
        .put("sharedText", sharedText)
        .put("body", body)
        .put("capturedAt", capturedAt)
        .put("extractionStatus", extractionStatus)
        .put("extractionError", extractionError)
        .put(
            "files",
            JSONArray().apply {
                files.forEach { file ->
                    put(
                        JSONObject()
                            .put("path", file.path)
                            .put("name", file.name)
                            .put("mimeType", file.mimeType)
                            .put("byteSize", file.byteSize)
                            .put("sha256", file.sha256)
                            .put("uploadId", file.uploadId)
                            .put("uploadedBytes", file.uploadedBytes),
                    )
                }
            },
        )
        .put("canonicalIdentity", canonicalIdentity)
        .put("selectedText", selectedText)
        .put("captureKind", captureKind)
        .put("knowledgeSourceIds", JSONArray(knowledgeSourceIds))
}

class JournalCaptureInbox(
    private val file: File,
    private val ownedFilesRoot: File? = null,
) {
    private val lock = Any()

    fun add(
        id: String = UUID.randomUUID().toString(),
        title: String,
        sourceUrl: String,
        sharedText: String,
        body: String,
        extractionStatus: String,
        extractionError: String,
        files: List<OutboxFile>,
        canonicalIdentity: String = "",
        selectedText: String = "",
        captureKind: String = "page",
        knowledgeSourceIds: List<String> = emptyList(),
        capturedAt: Instant = Instant.now(),
    ): JournalCapture = synchronized(lock) {
        val cleanId = id.trim().take(96)
        require(cleanId.isNotBlank()) { "Capture ID is required." }
        val capture = JournalCapture(
            id = cleanId,
            title = title.trim().take(MAX_TITLE_CHARS),
            sourceUrl = sourceUrl.trim().take(MAX_URL_CHARS),
            sharedText = sharedText.trim().take(MAX_TEXT_CHARS),
            body = body.trim().take(MAX_TEXT_CHARS),
            capturedAt = capturedAt.toString(),
            extractionStatus = extractionStatus.trim().take(32),
            extractionError = extractionError.trim().take(500),
            files = files.take(MAX_FILES),
            canonicalIdentity = canonicalIdentity.trim()
                .take(MAX_URL_CHARS),
            selectedText = selectedText.trim().take(MAX_TEXT_CHARS),
            captureKind = captureKind.trim().take(32)
                .ifBlank { "page" },
            knowledgeSourceIds = knowledgeSourceIds
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .take(MAX_KNOWLEDGE_SOURCES),
        )
        val items = list().toMutableList()
        items.add(0, capture)
        check(write(items.take(MAX_CAPTURES))) {
            "Could not persist the capture."
        }
        capture
    }

    fun list(): List<JournalCapture> = synchronized(lock) {
        read(file).sortedByDescending { it.capturedAt }
    }

    fun get(id: String): JournalCapture? = synchronized(lock) {
        list().firstOrNull { it.id == id }
    }

    fun findByCanonicalIdentity(identity: String): JournalCapture? =
        synchronized(lock) {
            val clean = identity.trim()
            if (clean.isBlank()) return@synchronized null
            list().firstOrNull { it.canonicalIdentity == clean }
        }

    fun updateExtraction(
        id: String,
        title: String,
        body: String,
        status: String,
        error: String,
        archivedFiles: List<OutboxFile> = emptyList(),
        knowledgeSourceIds: List<String> = emptyList(),
    ): JournalCapture? = synchronized(lock) {
        val items = list().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val current = items[index]
        val mergedFiles = (current.files + archivedFiles)
            .distinctBy { candidate ->
                runCatching {
                    File(candidate.path).canonicalPath
                }.getOrDefault(candidate.path)
            }
            .take(MAX_FILES)
        val updated = current.copy(
            title = title.trim().take(MAX_TITLE_CHARS)
                .ifBlank { current.title },
            body = body.trim().take(MAX_TEXT_CHARS)
                .ifBlank { current.body },
            extractionStatus = status.trim().take(32),
            extractionError = error.trim().take(500),
            files = mergedFiles,
            knowledgeSourceIds = (
                current.knowledgeSourceIds + knowledgeSourceIds
                )
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .take(MAX_KNOWLEDGE_SOURCES),
        )
        items[index] = updated
        check(write(items)) {
            "Could not update the capture."
        }
        updated
    }

    fun addKnowledgeSourceIds(
        id: String,
        ids: List<String>,
    ): JournalCapture? = synchronized(lock) {
        if (ids.isEmpty()) return get(id)
        val items = list().toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val current = items[index]
        val updated = current.copy(
            knowledgeSourceIds = (
                current.knowledgeSourceIds + ids
                )
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .take(MAX_KNOWLEDGE_SOURCES),
        )
        items[index] = updated
        check(write(items)) {
            "Could not link capture knowledge."
        }
        updated
    }

    fun remove(id: String): Boolean = synchronized(lock) {
        val items = list()
        val target = items.firstOrNull { it.id == id } ?: return false
        if (!write(items.filterNot { it.id == id })) return false
        target.files
            .map { File(it.path) }
            .filter(::isOwnedFile)
            .forEach { item ->
                runCatching { item.delete() }
            }
        target.files
            .map { File(it.path).parentFile }
            .filterNotNull()
            .filter(::isOwnedFile)
            .distinctBy { it.absolutePath }
            .filter { it.name == target.id }
            .forEach { directory ->
                runCatching {
                    if (directory.listFiles().isNullOrEmpty()) {
                        directory.delete()
                    }
                }
            }
        true
    }

    private fun isOwnedFile(candidate: File): Boolean {
        val root = ownedFilesRoot ?: return true
        return runCatching {
            candidate.canonicalPath.startsWith(
                root.canonicalPath + File.separator,
            )
        }.getOrDefault(false)
    }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = list()
            val ids = current.map { it.id }.toSet()
            val additions = read(source).filter { it.id !in ids }
            if (additions.isNotEmpty()) {
                write(
                    (current + additions)
                        .distinctBy { it.id }
                        .sortedByDescending { it.capturedAt }
                        .take(MAX_CAPTURES),
                )
            }
        }
    }

    private fun read(source: File): List<JournalCapture> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(source.readText(Charsets.UTF_8))
            val items = root.optJSONArray("items") ?: JSONArray()
            buildList {
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    if (id.isBlank()) continue
                    val sourceUrl = item.optString("sourceUrl").trim()
                    val sharedText = item.optString("sharedText")
                        .take(MAX_TEXT_CHARS)
                    val body = item.optString("body").take(MAX_TEXT_CHARS)
                    val files = item.optJSONArray("files") ?: JSONArray()
                    val parsedFiles = buildList {
                        for (fileIndex in 0 until files.length()) {
                            val entry = files.optJSONObject(fileIndex)
                                ?: continue
                            val path = entry.optString("path").trim()
                            if (path.isBlank()) continue
                            add(
                                OutboxFile(
                                    path = path,
                                    name = entry.optString("name")
                                        .ifBlank { File(path).name },
                                    mimeType = entry.optString("mimeType")
                                        .ifBlank { "application/octet-stream" },
                                    byteSize = entry.optLong("byteSize"),
                                    sha256 = entry.optString("sha256"),
                                    uploadId = entry.optString("uploadId"),
                                    uploadedBytes = entry.optLong(
                                        "uploadedBytes",
                                    ),
                                ),
                            )
                        }
                    }
                    if (
                        sourceUrl.isBlank() &&
                        sharedText.isBlank() &&
                        body.isBlank() &&
                        parsedFiles.isEmpty()
                    ) {
                        continue
                    }
                    add(
                        JournalCapture(
                            id = id,
                            title = item.optString("title")
                                .take(MAX_TITLE_CHARS),
                            sourceUrl = sourceUrl.take(MAX_URL_CHARS),
                            sharedText = sharedText,
                            body = body,
                            capturedAt = item.optString("capturedAt"),
                            extractionStatus = item.optString(
                                "extractionStatus",
                                "source",
                            ).take(32),
                            extractionError = item.optString(
                                "extractionError",
                            ).take(500),
                            files = parsedFiles,
                            canonicalIdentity = item.optString(
                                "canonicalIdentity",
                            ).take(MAX_URL_CHARS),
                            selectedText = item.optString("selectedText")
                                .take(MAX_TEXT_CHARS),
                            captureKind = item.optString(
                                "captureKind",
                                "page",
                            ).take(32).ifBlank { "page" },
                            knowledgeSourceIds = item.optJSONArray(
                                "knowledgeSourceIds",
                            )?.let { values ->
                                buildList {
                                    for (
                                        sourceIndex in
                                        0 until values.length()
                                    ) {
                                        values.optString(sourceIndex)
                                            .trim()
                                            .takeIf(String::isNotBlank)
                                            ?.let(::add)
                                    }
                                }
                            }.orEmpty(),
                        ),
                    )
                }
            }.take(MAX_CAPTURES)
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<JournalCapture>): Boolean {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        val root = JSONObject().put(
            "version",
            1,
        ).put(
            "items",
            JSONArray().apply {
                items.forEach { put(it.toJson()) }
            },
        )
        return runCatching {
            temporary.writeText(root.toString(), Charsets.UTF_8)
            if (!temporary.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                temporary.delete()
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val MAX_FILES = 20
        private const val MAX_CAPTURES = 60
        private const val MAX_KNOWLEDGE_SOURCES = 20
        private const val MAX_TITLE_CHARS = 240
        private const val MAX_URL_CHARS = 4_000
        private const val MAX_TEXT_CHARS = 60_000
    }
}
