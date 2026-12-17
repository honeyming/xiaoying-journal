package com.xiaoying.journal

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class JournalMediaRepairResult(
    val status: String,
    val display: File? = null,
    val original: File? = null,
)

class JournalMediaCache(context: Context) {
    private val root = File(context.filesDir, "journal-media").apply { mkdirs() }
    private val thumbnailRoot = File(
        context.filesDir,
        "journal-video-thumbnails",
    ).apply { mkdirs() }
    private val storage = JournalStorageManager(context)
    private val mediaHolds = JournalMediaHolds(
        File(context.filesDir, "journal-media-holds.json"),
    )
    val registry = JournalMediaRegistry(
        File(context.filesDir, "journal-media-registry.json"),
        mediaHolds,
    )

    fun find(attachmentId: String): File? {
        registry.findByAttachmentId(attachmentId)?.let { content ->
            File(content.originalPath)
                .takeIf { it.isFile && it.length() > 0L }
                ?.let { return it }
            if (content.mimeType.startsWith("image/")) {
                File(content.displayPath)
                    .takeIf { it.isFile && it.length() > 0L }
                    ?.let { return it }
            }
        }
        val folder = folder(attachmentId) ?: return null
        return folder.listFiles()
            ?.firstOrNull { it.isFile && it.length() > 0L && !it.name.endsWith(".part") }
    }

    fun findDisplay(attachmentId: String): File? {
        registry.findByAttachmentId(attachmentId)?.let { content ->
            if (content.mimeType.startsWith("image/")) {
                File(content.displayPath)
                    .takeIf { it.isFile && it.length() > 0L }
                    ?.let { return it }
            }
            File(content.originalPath)
                .takeIf { it.isFile && it.length() > 0L }
                ?.let { return it }
        }
        return find(attachmentId)
    }

    fun findTimelineDisplay(attachmentId: String): File? {
        registry.findByAttachmentId(attachmentId)?.let { content ->
            if (content.mimeType.startsWith("image/")) {
                storage.timelineVariant(
                    File(content.originalPath),
                )?.let { return it }
                File(content.displayPath)
                    .takeIf { it.isFile && it.length() > 0L }
                    ?.let { return it }
            }
            File(content.originalPath)
                .takeIf { it.isFile && it.length() > 0L }
                ?.let { return it }
        }
        return findDisplay(attachmentId)
    }

    fun ensureOutboxTimelineDisplay(source: File): String? {
        if (!source.isFile || source.length() <= 0L) return null
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(source.extension.lowercase())
            ?: return null
        return storage.ensureOutboxTimelineVariant(source, mime)
            ?.absolutePath
    }

    fun repairLocalVariants(
        attachmentId: String,
    ): JournalMediaRepairResult {
        val content = registry.findByAttachmentId(attachmentId)
            ?: return JournalMediaRepairResult("mapping_missing")
        val original = File(content.originalPath)
            .takeIf { it.isFile && it.length() > 0L }
        val isImage = content.mimeType.startsWith("image/")
        val originalReadable = original != null &&
            (!isImage || readableImage(original))
        if (!isImage) {
            return if (originalReadable) {
                JournalMediaRepairResult(
                    status = "ok",
                    original = original,
                )
            } else {
                JournalMediaRepairResult("missing_original")
            }
        }
        val oldDisplay = File(content.displayPath)
            .takeIf { it.isFile && it.length() > 0L }
        val displayReadable = oldDisplay?.let(::readableImage) == true
        if (originalReadable && displayReadable) {
            return JournalMediaRepairResult(
                status = "ok",
                display = oldDisplay,
                original = original,
            )
        }
        if (originalReadable) {
            val sourceOriginal = original
            oldDisplay
                ?.takeIf { !displayReadable }
                ?.delete()
            File(content.thumbnailPath)
                .takeIf {
                    it.isFile &&
                        it.length() > 0L &&
                        !readableImage(it)
                }
                ?.delete()
            val variants = storage.ensureDisplayVariants(
                sourceOriginal,
                content.mimeType,
            )
            val display = variants.first
                .takeIf {
                    it.isFile &&
                        it.length() > 0L &&
                        readableImage(it)
                }
                ?: sourceOriginal
            val thumbnail = variants.second
                .takeIf {
                    it.isFile &&
                        it.length() > 0L &&
                        readableImage(it)
                }
                ?: sourceOriginal
            val now = System.currentTimeMillis()
            registry.recordContent(
                content.copy(
                    displayPath = display.absolutePath,
                    thumbnailPath = thumbnail.absolutePath,
                    updatedAt = now,
                ),
            )
            return JournalMediaRepairResult(
                status = if (display == sourceOriginal) {
                    "unreadable"
                } else {
                    "regenerated"
                },
                display = display,
                original = sourceOriginal,
            )
        }
        if (displayReadable) {
            return JournalMediaRepairResult(
                status = "display_only",
                display = oldDisplay,
            )
        }
        return JournalMediaRepairResult(
            status = "unreadable",
            original = original,
        )
    }

    fun replaceAttachment(
        attachmentId: String,
        source: File,
        fileName: String,
        mimeType: String,
    ): File? {
        val previous = registry.findByAttachmentId(attachmentId)
        val stored = store(
            attachmentId = attachmentId,
            source = source,
            fileName = fileName,
            mimeType = mimeType,
        ) ?: return null
        val newHash = stored.parentFile?.name.orEmpty()
        if (
            previous != null &&
            newHash.isNotBlank() &&
            previous.hash != newHash
        ) {
            registry.removeReference(
                previous.hash,
                sourceType = SOURCE_ATTACHMENT,
                sourceId = attachmentId,
                attachmentId = attachmentId,
            )
        }
        return stored
    }

    fun diagnoseAttachment(attachmentId: String): JSONObject {
        val content = registry.findByAttachmentId(attachmentId)
            ?: return JSONObject()
                .put("status", "mapping_missing")
                .put("kind", "mapping_missing")
        val diagnosis = diagnoseContent(content)
        val status = diagnosis.optString("status")
        if (status != "ok") {
            diagnosis.put("kind", issueKindForMediaStatus(status))
        }
        return diagnosis
    }

    fun registryIntegrityIssues(): JSONArray {
        val issues = JSONArray()
        registry.allContents().forEach { content ->
            val diagnosis = diagnoseContent(content)
            val status = diagnosis.optString("status")
            if (status == "ok") return@forEach
            val references = registry.references(content.hash)
            val attachmentId = references
                .firstOrNull {
                    it.sourceType == SOURCE_ATTACHMENT &&
                        !it.attachmentId.startsWith("local-")
                }
                ?.attachmentId
                ?.takeIf(String::isNotBlank)
                ?: references
                    .firstOrNull {
                        it.sourceType == SOURCE_ATTACHMENT
                    }
                    ?.attachmentId
                    .orEmpty()
            if (attachmentId.isBlank()) return@forEach
            issues.put(
                JSONObject()
                    .put("attachmentId", attachmentId)
                    .put(
                        "fileName",
                        File(content.originalPath).name
                            .ifBlank { "attachment" },
                    )
                    .put("mimeType", content.mimeType)
                    .put("kind", issueKindForMediaStatus(status)),
            )
        }
        return issues
    }

    private fun diagnoseContent(
        content: JournalMediaContent,
    ): JSONObject {
        val original = File(content.originalPath)
            .takeIf { it.isFile && it.length() > 0L }
        val isImage = content.mimeType.startsWith("image/")
        val originalReadable = original != null &&
            (!isImage || readableImage(original))
        if (!isImage) {
            return JSONObject().put(
                "status",
                if (originalReadable) "ok" else "missing_original",
            )
        }
        val display = File(content.displayPath)
            .takeIf { it.isFile && it.length() > 0L }
        val displayReadable = display?.let(::readableImage) == true
        val status = when {
            originalReadable &&
                (
                    displayReadable ||
                        content.displayPath == content.originalPath
                    ) -> "ok"
            originalReadable -> "invalid_variant"
            displayReadable -> "display_only"
            else -> "unreadable"
        }
        return JSONObject().put("status", status)
    }

    private fun issueKindForMediaStatus(status: String): String =
        when (status) {
            "invalid_variant" -> "invalid_variant"
            "display_only" -> "missing_original"
            "unreadable" -> "invalid_local_media"
            else -> "missing_file"
        }

    private fun readableImage(file: File): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth > 0 && options.outHeight > 0
    }

    fun holdAttachment(
        owner: String,
        attachmentId: String,
        ttlMillis: Long = JournalMediaHolds.DEFAULT_TTL_MILLIS,
    ): Boolean {
        val content = registry.findByAttachmentId(attachmentId)
            ?: return false
        return registry.hold(content.hash, owner, ttlMillis)
    }

    fun releaseAttachmentHold(owner: String): Int =
        registry.releaseHolds(owner)

    fun mergeHoldsFrom(source: File) {
        mediaHolds.mergeFrom(source)
    }

    fun holdDraftFiles(
        owner: String,
        files: JSONArray,
        ttlMillis: Long = DRAFT_HOLD_TTL_MILLIS,
    ): Int {
        var held = 0
        for (index in 0 until files.length()) {
            val file = files.optJSONObject(index) ?: continue
            val path = file.optString("path")
                .ifBlank { file.optString("local_path") }
                .ifBlank { file.optString("cached_path") }
            if (path.isBlank()) continue
            val referenceId = file.optString("id")
                .ifBlank { File(path).absolutePath }
            val content = registry.findByAttachmentId(referenceId)
                ?: continue
            if (registry.hold(content.hash, owner, ttlMillis)) {
                held += 1
            }
        }
        return held
    }

    fun target(
        attachmentId: String,
        fileName: String,
        mimeType: String,
    ): File {
        val folder = folder(attachmentId)
            ?: error("Invalid attachment id")
        folder.mkdirs()
        val extension = extensionFor(fileName, mimeType)
        val safeName = fileName
            .substringBeforeLast('.', fileName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(64)
            .ifBlank { "attachment" }
        return File(folder, safeName + extension)
    }

    fun store(
        attachmentId: String,
        source: File,
        fileName: String,
        mimeType: String,
        createVariants: Boolean = true,
    ): File? {
        if (!source.isFile || source.length() <= 0L) return null
        val stored = storage.import(
            source,
            fileName,
            mimeType,
            createVariants,
        ) ?: return null
        val now = System.currentTimeMillis()
        val recorded = registry.recordContent(
            JournalMediaContent(
                hash = stored.hash,
                byteSize = stored.byteSize,
                mimeType = stored.mimeType,
                width = stored.width,
                height = stored.height,
                orientation = stored.orientation,
                originalPath = stored.original.absolutePath,
                displayPath = stored.display.absolutePath,
                thumbnailPath = stored.thumbnail.absolutePath
                    .takeIf { stored.mimeType.startsWith("image/") }
                    .orEmpty(),
                createdAt = now,
                updatedAt = now,
                durationMillis = stored.durationMillis,
            ),
        )
        if (!recorded) return null
        check(
            registry.addReference(
                stored.hash,
                JournalMediaReference(
                    sourceType = SOURCE_ATTACHMENT,
                    sourceId = attachmentId,
                    attachmentId = attachmentId,
                    location = "attachment",
                    updatedAt = now,
                ),
            ),
        )
        return stored.original
    }

    fun delete(attachmentId: String) {
        val content = registry.findByAttachmentId(attachmentId)
        if (content != null) {
            registry.removeReference(
                content.hash,
                sourceType = SOURCE_ATTACHMENT,
                sourceId = attachmentId,
                attachmentId = attachmentId,
            )
            registry.requestDelete(content.hash)
            return
        }
        val legacy = folder(attachmentId) ?: return
        val tombstone = File(
            legacy.parentFile,
            legacy.name + ".deleted-" + System.currentTimeMillis(),
        )
        runCatching { Files.move(legacy.toPath(), tombstone.toPath()) }
        thumbnail(attachmentId)?.let { old ->
            runCatching {
                Files.move(
                    old.toPath(),
                    File(
                        old.parentFile,
                        old.name + ".deleted-" + System.currentTimeMillis(),
                    ).toPath(),
                )
            }
        }
    }

    fun contains(file: File): Boolean =
        storage.contains(file) ||
            file.canonicalPath.startsWith(root.canonicalPath + File.separator)

    fun findThumbnail(attachmentId: String): File? {
        registry.findByAttachmentId(attachmentId)
            ?.thumbnailPath
            ?.takeIf(String::isNotBlank)
            ?.let(::File)
            ?.takeIf { it.isFile && it.length() > 0L }
            ?.let { return it }
        return thumbnail(attachmentId)
            ?.takeIf { it.isFile && it.length() > 0L }
    }

    fun storeThumbnail(attachmentId: String, payload: ByteArray): File? {
        if (payload.isEmpty()) return null
        val content = registry.findByAttachmentId(attachmentId)
        if (content != null) {
            val target = storage.storeThumbnail(content.hash, payload)
                ?: return null
            val now = System.currentTimeMillis()
            registry.recordContent(
                content.copy(
                    thumbnailPath = target.absolutePath,
                    updatedAt = now,
                ),
            )
            return target
        }
        val target = thumbnail(attachmentId) ?: return null
        val temporary = File(
            target.parentFile,
            target.name + ".${UUID.randomUUID()}.part",
        )
        return runCatching {
            FileOutputStream(temporary).use {
                it.write(payload)
                it.fd.sync()
            }
            runCatching {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }.getOrElse {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            target
        }.getOrElse {
            temporary.delete()
            null
        }
    }

    fun metadata(attachmentId: String): JSONObject? {
        val content = registry.findByAttachmentId(attachmentId)
            ?: return null
        val timeline = storage.timelineVariant(
            File(content.originalPath),
        )
        val references = registry.references(content.hash)
        val locations = JSONArray()
        references.map { it.location }
            .filter(String::isNotBlank)
            .distinct()
            .forEach(locations::put)
        return JSONObject()
            .put("content_sha256", content.hash)
            .put("byte_size", content.byteSize)
            .put("width", content.width)
            .put("height", content.height)
            .put("orientation", content.orientation)
            .put("duration_ms", content.durationMillis)
            .put("original_path", content.originalPath)
            .put(
                "display_path",
                timeline?.absolutePath ?: content.displayPath,
            )
            .put("viewer_path", content.displayPath)
            .put("thumbnail_path", content.thumbnailPath)
            .put("media_reference_count", references.size)
            .put("media_reference_locations", locations)
    }

    fun backfillImageVariants(
        maxItems: Int = 8,
        pauseMillis: Long = 180L,
    ): Int {
        if (maxItems <= 0) return 0
        var updated = 0
        val candidates = registry.allContents()
            .asSequence()
            .filter { content ->
                content.mimeType.startsWith("image/") &&
                    content.mimeType != "image/gif"
            }
            .filter { content ->
                val original = File(content.originalPath)
                val display = File(content.displayPath)
                val timeline = File(
                    original.parentFile,
                    "timeline.jpg",
                )
                val thumbnail = File(content.thumbnailPath)
                original.isFile && original.length() > 0L &&
                    (
                        !display.isFile ||
                            display.length() <= 0L ||
                            display.absolutePath == original.absolutePath ||
                            !timeline.isFile ||
                            timeline.length() <= 0L ||
                            !thumbnail.isFile ||
                            thumbnail.length() <= 0L ||
                            thumbnail.absolutePath == original.absolutePath
                        )
            }
            .sortedByDescending { content ->
                maxOf(content.updatedAt, content.createdAt)
            }
            .take(maxItems)
            .toList()
        candidates.forEach { content ->
            val original = File(content.originalPath)
            val variants = storage.ensureDisplayVariants(
                original,
                content.mimeType,
            )
            val display = variants.first.takeIf {
                it.isFile &&
                    it.length() > 0L &&
                    it.absolutePath != original.absolutePath
            }
            val thumbnail = variants.second.takeIf {
                it.isFile &&
                    it.length() > 0L &&
                    it.absolutePath != original.absolutePath
            }
            if (display == null && thumbnail == null) return@forEach
            registry.recordContent(
                content.copy(
                    displayPath = display?.absolutePath
                        ?: content.displayPath,
                    thumbnailPath = thumbnail?.absolutePath
                        ?: content.thumbnailPath,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            updated += 1
            if (pauseMillis > 0L) {
                runCatching { Thread.sleep(pauseMillis) }
            }
        }
        return updated
    }

    fun backfillOutboxImageVariants(
        root: File,
        maxItems: Int = 4,
        pauseMillis: Long = 180L,
    ): Int {
        if (!root.isDirectory || maxItems <= 0) return 0
        var updated = 0
        val candidates = root.walkTopDown()
            .asSequence()
            .filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    !file.name.contains(".display.", ignoreCase = true) &&
                    file.extension.lowercase() in setOf(
                        "jpg",
                        "jpeg",
                        "png",
                        "webp",
                    )
            }
            .filter { file ->
                val display = File(
                    file.parentFile,
                    file.name.substringBeforeLast('.') + ".display.jpg",
                )
                val timeline = File(
                    file.parentFile,
                    file.name.substringBeforeLast('.') + ".timeline.jpg",
                )
                !display.isFile ||
                    display.length() <= 0L ||
                    !timeline.isFile ||
                    timeline.length() <= 0L
            }
            .sortedByDescending(File::lastModified)
            .take(maxItems)
            .toList()
        candidates.forEach { original ->
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(original.extension.lowercase())
                ?: "image/jpeg"
            if (
                storage.ensureOutboxDisplayVariant(original, mime) != null
            ) {
                updated += 1
            }
            storage.ensureOutboxTimelineVariant(original, mime)
            if (pauseMillis > 0L) {
                runCatching { Thread.sleep(pauseMillis) }
            }
        }
        return updated
    }

    fun migrateLegacyCache(): Int {
        var migrated = 0
        root.listFiles()
            ?.filter {
                it.isDirectory &&
                    !it.name.contains(".deleted-") &&
                    !it.name.contains(".migrated-")
            }
            ?.forEach { folder ->
                val attachmentId = folder.name
                if (registry.findByAttachmentId(attachmentId) != null) {
                    return@forEach
                }
                val file = folder.listFiles()
                    ?.firstOrNull {
                        it.isFile &&
                            it.length() > 0L &&
                            !it.name.endsWith(".part")
                    }
                    ?: return@forEach
                val extension = file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extension)
                    ?: "application/octet-stream"
                if (store(
                        attachmentId = attachmentId,
                        source = file,
                        fileName = file.name,
                        mimeType = mime,
                        createVariants = false,
                    ) != null
                ) {
                    migrated += 1
                }
            }
        return migrated
    }

    fun registerTimelineReferences(payload: JSONObject) {
        val items = payload.optJSONArray("items") ?: return
        val now = System.currentTimeMillis()
        val activeBySource = linkedMapOf<String, MutableSet<String>>()
        for (itemIndex in 0 until items.length()) {
            val entry = items.optJSONObject(itemIndex) ?: continue
            val sourceId = entry.optString("client_entry_id")
                .ifBlank { entry.optString("id") }
                .trim()
            if (sourceId.isBlank()) continue
            val location = "post:" +
                entry.optString("local_date").ifBlank { sourceId }
            val attachments = entry.optJSONArray("attachments")
            if (attachments != null) {
                for (attachmentIndex in 0 until attachments.length()) {
                    val attachment = attachments.optJSONObject(
                        attachmentIndex,
                    ) ?: continue
                    val attachmentId = attachment.optString("id").trim()
                    if (attachmentId.isBlank()) continue
                    val content = registry.findByAttachmentId(attachmentId)
                        ?: registerLocalAttachment(attachment, attachmentId)
                        ?: continue
                    registry.addReference(
                        content.hash,
                        JournalMediaReference(
                            sourceType = "post",
                            sourceId = sourceId,
                            attachmentId = attachmentId,
                            location = location,
                            updatedAt = now,
                        ),
                    )
                    activeBySource.getOrPut(sourceId) {
                        linkedSetOf()
                    } += attachmentId
                }
            }
            activeBySource.getOrPut(sourceId) {
                linkedSetOf()
            } += registerEmbeddedFileReferences(
                entry = entry,
                sourceId = sourceId,
                location = location,
                now = now,
            )
        }
        registry.pruneSourceAttachmentReferences(
            sourceType = "post",
            activeBySource = activeBySource,
        ).distinct().forEach { hash ->
            registry.requestDelete(hash)
        }
    }

    fun replaceFileReferences(
        sourceType: String,
        sourceId: String,
        files: JSONArray,
    ) {
        replaceSourceFileSet(sourceType, mapOf(sourceId to files))
    }

    fun replaceSourceFileSet(
        sourceType: String,
        filesBySource: Map<String, JSONArray>,
    ) {
        if (sourceType.isBlank()) return
        val now = System.currentTimeMillis()
        val imported = buildList<
            Pair<JournalMediaContent, JournalMediaReference>
            > {
            filesBySource.forEach { (sourceId, files) ->
                if (sourceId.isBlank()) return@forEach
                for (index in 0 until files.length()) {
                    val file = files.optJSONObject(index) ?: continue
                    val path = file.optString("path")
                        .ifBlank { file.optString("local_path") }
                        .ifBlank { file.optString("cached_path") }
                    val source = File(path)
                    if (!source.isFile || source.length() <= 0L) continue
                    val name = file.optString("name")
                        .ifBlank { file.optString("file_name") }
                        .ifBlank { source.name }
                    val mime = file.optString("mimeType")
                        .ifBlank { file.optString("mime_type") }
                        .ifBlank { "application/octet-stream" }
                    val stored = storage.import(
                        source,
                        name,
                        mime,
                        createVariants = false,
                    )
                        ?: continue
                    val content = registry.content(stored.hash) ?: continue
                    add(
                        content to JournalMediaReference(
                            sourceType = sourceType,
                            sourceId = sourceId,
                            attachmentId = file.optString("id")
                                .ifBlank { source.absolutePath },
                            location = sourceType + ":" + sourceId,
                            updatedAt = now,
                        ),
                    )
                }
            }
        }
        val activeBySource = imported
            .groupBy { it.second.sourceId }
            .mapValues { (_, values) ->
                values.mapTo(linkedSetOf()) {
                    it.second.attachmentId
                }
            }
        val removed = registry.pruneSourceAttachmentReferences(
            sourceType,
            activeBySource,
        )
        imported.forEach { (content, reference) ->
            registry.addReference(content.hash, reference)
        }
        removed.distinct().forEach { hash ->
            registry.requestDelete(hash)
        }
    }

    fun unregisterSourceReferences(
        sourceType: String,
        sourceId: String,
    ) {
        registry.removeSourceReferences(sourceType, sourceId)
            .distinct()
            .forEach { hash ->
                registry.requestDelete(hash)
            }
    }

    fun pruneSourceReferences(
        sourceType: String,
        activeSourceIds: Set<String>,
    ) {
        registry.pruneSourceReferences(sourceType, activeSourceIds)
            .distinct()
            .forEach { hash ->
                registry.requestDelete(hash)
            }
    }

    fun governanceSummary(): JSONObject {
        val stats = registry.contentStatistics()
        val hashes = registry.exportJson()
            .optJSONObject("contents")
            ?.keys()
            ?.asSequence()
            ?.toList()
            .orEmpty()
        var reclaimable = 0
        hashes.forEach { hash ->
            if (registry.canReclaim(hash)) reclaimable += 1
        }
        return stats.put("reclaimable", reclaimable)
    }

    fun purgeReclaimable(): Int {
        val reclaimable = registry.takeReclaimable()
        reclaimable.forEach {
            storage.deleteObject(it.hash)
        }
        return reclaimable.size
    }

    private fun registerEmbeddedFileReferences(
        entry: JSONObject,
        sourceId: String,
        location: String,
        now: Long,
    ): Set<String> {
        val paths = linkedSetOf<String>()
        val attachmentIds = linkedSetOf<String>()
        listOf(entry.optString("body_html"), entry.optString("body"))
            .filter(String::isNotBlank)
            .forEach { html ->
                HTML_MEDIA_SOURCE.findAll(html).forEach { match ->
                    match.groupValues.drop(1)
                        .firstOrNull(String::isNotBlank)
                        ?.let(paths::add)
                }
                MARKDOWN_MEDIA_SOURCE.findAll(html).forEach { match ->
                    match.groupValues[1]
                        .takeIf(String::isNotBlank)
                        ?.let(paths::add)
                }
            }
        paths.forEach { rawPath ->
            val path = Uri.decode(
                rawPath
                    .removePrefix("file://")
                    .substringBefore('?')
                    .substringBefore('#'),
            )
            if (
                path.isBlank() ||
                path.startsWith("data:") ||
                path.startsWith("http://") ||
                path.startsWith("https://")
            ) {
                return@forEach
            }
            val source = File(path)
            if (!source.isFile || source.length() <= 0L) return@forEach
            val attachmentId = "embedded:" + stableReferenceId(
                sourceType = "post",
                sourceId = sourceId,
                path = source.absolutePath,
            )
            attachmentIds += attachmentId
            val existing = registry.findByAttachmentId(attachmentId)
            if (existing != null) {
                registry.addReference(
                    existing.hash,
                    JournalMediaReference(
                        sourceType = "post",
                        sourceId = sourceId,
                        attachmentId = attachmentId,
                        location = location,
                        updatedAt = now,
                    ),
                )
                return@forEach
            }
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(source.extension.lowercase())
                ?: "application/octet-stream"
            val stored = storage.import(
                source,
                source.name,
                mime,
                createVariants = false,
            )
                ?: return@forEach
            registry.recordContent(
                JournalMediaContent(
                    hash = stored.hash,
                    byteSize = stored.byteSize,
                    mimeType = stored.mimeType,
                    width = stored.width,
                    height = stored.height,
                    orientation = stored.orientation,
                    originalPath = stored.original.absolutePath,
                    displayPath = stored.display.absolutePath,
                    thumbnailPath = stored.thumbnail.absolutePath
                        .takeIf { stored.mimeType.startsWith("image/") }
                        .orEmpty(),
                    createdAt = now,
                    updatedAt = now,
                    durationMillis = stored.durationMillis,
                ),
            )
            registry.addReference(
                stored.hash,
                JournalMediaReference(
                    sourceType = "post",
                    sourceId = sourceId,
                    attachmentId = attachmentId,
                    location = location,
                    updatedAt = now,
                ),
            )
        }
        return attachmentIds
    }

    private fun registerLocalAttachment(
        attachment: JSONObject,
        attachmentId: String,
    ): JournalMediaContent? {
        val path = attachment.optString("local_path")
            .ifBlank { attachment.optString("cached_path") }
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return null
        val mime = attachment.optString("mime_type")
            .ifBlank {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    file.extension.lowercase(),
                ).orEmpty()
            }
            .ifBlank { "application/octet-stream" }
        val stored = storage.import(
            file,
            attachment.optString("file_name").ifBlank { file.name },
            mime,
            createVariants = false,
        ) ?: return null
        val now = System.currentTimeMillis()
        if (
            !registry.recordContent(
                JournalMediaContent(
                    hash = stored.hash,
                    byteSize = stored.byteSize,
                    mimeType = stored.mimeType,
                    width = stored.width,
                    height = stored.height,
                    orientation = stored.orientation,
                    originalPath = stored.original.absolutePath,
                    displayPath = stored.display.absolutePath,
                    thumbnailPath = stored.thumbnail.absolutePath
                        .takeIf {
                            stored.mimeType.startsWith("image/")
                        }
                        .orEmpty(),
                    createdAt = now,
                    updatedAt = now,
                    durationMillis = stored.durationMillis,
                ),
            )
        ) {
            return null
        }
        registry.addReference(
            stored.hash,
            JournalMediaReference(
                sourceType = SOURCE_ATTACHMENT,
                sourceId = attachmentId,
                attachmentId = attachmentId,
                location = "attachment",
                updatedAt = now,
            ),
        )
        return registry.content(stored.hash)
    }

    private fun stableReferenceId(
        sourceType: String,
        sourceId: String,
        path: String,
    ): String = MessageDigest.getInstance("SHA-256")
        .digest(
            "$sourceType\u0000$sourceId\u0000$path"
                .toByteArray(Charsets.UTF_8),
        )
        .joinToString("") { "%02x".format(it) }
        .take(32)

    private fun folder(attachmentId: String): File? =
        safeFolderName(attachmentId)?.let { File(root, it) }

    private fun thumbnail(attachmentId: String): File? =
        safeFolderName(attachmentId)?.let {
            File(thumbnailRoot, "$it.jpg")
        }

    private fun extensionFor(fileName: String, mimeType: String): String {
        val fromName = fileName.substringAfterLast('.', "")
        if (fromName.isNotBlank() && fromName.length <= 10) {
            return ".${fromName.lowercase()}"
        }
        return when {
            mimeType == "image/jpeg" -> ".jpg"
            mimeType == "image/png" -> ".png"
            mimeType == "image/webp" -> ".webp"
            mimeType == "image/gif" -> ".gif"
            mimeType == "application/pdf" -> ".pdf"
            mimeType.startsWith("audio/") -> ".m4a"
            mimeType.startsWith("video/") -> ".mp4"
            else -> ""
        }
    }

    companion object {
        private const val DRAFT_HOLD_TTL_MILLIS =
            7L * 24L * 60L * 60L * 1000L

        private const val SOURCE_ATTACHMENT = "attachment"
        private val HTML_MEDIA_SOURCE = Regex(
            """(?is)<(?:img|video|audio)\b[^>]*\bsrc\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s>]+))""",
        )
        private val MARKDOWN_MEDIA_SOURCE = Regex(
            """!\[[^\]]*]\(\s*<?([^)>\s]+)>?(?:\s+["'][^"']*["'])?\s*\)""",
        )

        internal fun safeFolderName(attachmentId: String): String? =
            attachmentId
                .trim()
                .takeIf { it.isNotBlank() }
                ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
