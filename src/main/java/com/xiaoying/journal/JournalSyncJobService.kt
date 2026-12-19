package com.xiaoying.journal

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

class JournalSyncJobService : JobService() {
    private val executor = Executors.newSingleThreadExecutor()

    override fun onStartJob(params: JobParameters?): Boolean {
        executor.execute {
            try {
                val needsReschedule = JournalSyncRunner.sync(this)
                if (needsReschedule) schedule(this, retry = true)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val JOB_ID = 2188

        fun schedule(context: Context, retry: Boolean = false) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val component = ComponentName(context, JournalSyncJobService::class.java)
            val job = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setMinimumLatency(if (retry) RETRY_LATENCY_MS else 1_000L)
                .setOverrideDeadline(
                    if (retry) RETRY_DEADLINE_MS else 15_000L,
                )
                .build()
            scheduler.schedule(job)
        }

        private const val RETRY_LATENCY_MS = 60_000L
        private const val RETRY_DEADLINE_MS = 5 * 60_000L
    }
}

object JournalSyncRunner {
    private val lock = Any()

    fun sync(context: Context): Boolean = synchronized(lock) {
        val settings = JournalSettings.load(context)
        if (!settings.isConfigured) return@synchronized false
        val outbox = JournalOutbox(context)
        val mediaCache = JournalMediaCache(context)
        val localMetadataStore = JournalLocalEntryMetadataStore(
            File(context.filesDir, "journal-local-entry-metadata.json"),
        )
        val attachmentCandidates =
            localMetadataStore.localAttachmentBindingCandidates()
        attachmentCandidates.forEach { candidate ->
            outbox.enqueueAttachmentBinding(candidate)
        }
        outbox.pruneAttachmentBindings(
            attachmentCandidates.mapTo(mutableSetOf()) { it.key },
        )
        if (
            outbox.pending().isEmpty() &&
            outbox.pendingEdits().isEmpty() &&
            outbox.pendingPrivacy().isEmpty() &&
            outbox.pendingAiExcluded().isEmpty() &&
            outbox.pendingFlags().isEmpty() &&
            outbox.pendingDeletes().isEmpty() &&
            outbox.pendingAttachmentBindings().isEmpty()
        ) {
            return@synchronized false
        }
        val api = JournalApiClient(settings)
        val capabilities = try {
            api.mediaCapabilities()
        } catch (exc: JournalApiException) {
            if (exc.status == 404) {
                JournalMediaCapabilities.conservative()
            } else {
                return@synchronized JournalSyncPolicy.isRetryable(exc)
            }
        } catch (exc: Exception) {
            return@synchronized JournalSyncPolicy.isRetryable(exc)
        }
        var needsReschedule = false
        for (deletion in outbox.pendingDeletes()) {
            try {
                if (deletion.attachmentId.isBlank()) {
                    api.deleteEntry(deletion.entryId)
                } else {
                    api.deleteAttachment(
                        deletion.entryId,
                        deletion.attachmentId,
                    )
                }
                outbox.markDeleteConfirmed(
                    deletion.entryId,
                    deletion.attachmentId,
                )
            } catch (exc: Exception) {
                if ("HTTP 404" in exc.message.orEmpty()) {
                    outbox.markDeleteConfirmed(
                        deletion.entryId,
                        deletion.attachmentId,
                    )
                    continue
                }
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            }
        }
        for (edit in outbox.pendingEdits()) {
            try {
                val updated = api.editEntry(
                    entryId = edit.entryId,
                    body = edit.body,
                    tags = edit.tags,
                    expectedRevision = edit.expectedRevision,
                )
                outbox.commitEditLocally(
                    edit.entryId,
                    edit.body,
                    edit.tags,
                )
                outbox.pendingPrivacy()
                    .firstOrNull { it.entryId == edit.entryId }
                    ?.let { privacy ->
                        outbox.queuePrivacy(
                            edit.entryId,
                            privacy.isPrivate,
                            updated.optString("markdown_revision"),
                        )
                    }
                outbox.pendingAiExcluded()
                    .firstOrNull { it.entryId == edit.entryId }
                    ?.let { access ->
                        outbox.queueAiExcluded(
                            edit.entryId,
                            access.aiExcluded,
                            updated.optString("markdown_revision"),
                        )
                    }
            } catch (exc: Exception) {
                val message = exc.message.orEmpty()
                if ("HTTP 409" in message) {
                    val revision = runCatching {
                        val timeline = api.timeline()
                        val items = timeline.optJSONArray("items")
                            ?: JSONArray()
                        for (index in 0 until items.length()) {
                            val item = items.optJSONObject(index)
                            if (item?.optString("id") == edit.entryId) {
                                return@runCatching item.optString(
                                    "markdown_revision",
                                )
                            }
                        }
                        ""
                    }.getOrDefault("")
                    if (revision.isNotBlank()) {
                        outbox.queueEdit(
                            edit.entryId,
                            edit.body,
                            edit.tags,
                            revision,
                        )
                        needsReschedule = true
                    }
                    break
                }
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            }
        }
        for (privacy in outbox.pendingPrivacy()) {
            try {
                api.setEntryPrivate(
                    privacy.entryId,
                    privacy.isPrivate,
                    privacy.expectedRevision,
                )
                outbox.removePendingPrivacy(privacy.entryId)
            } catch (exc: Exception) {
                val message = exc.message.orEmpty()
                if ("HTTP 409" in message) {
                    val revision = runCatching {
                        val timeline = api.timeline()
                        val items = timeline.optJSONArray("items")
                            ?: JSONArray()
                        for (index in 0 until items.length()) {
                            val item = items.optJSONObject(index)
                            if (item?.optString("id") == privacy.entryId) {
                                return@runCatching item.optString(
                                    "markdown_revision",
                                )
                            }
                        }
                        ""
                    }.getOrDefault("")
                    if (revision.isNotBlank()) {
                        outbox.queuePrivacy(
                            privacy.entryId,
                            privacy.isPrivate,
                            revision,
                        )
                        needsReschedule = true
                    }
                    break
                }
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            }
        }
        for (access in outbox.pendingAiExcluded()) {
            try {
                api.setEntryAiExcluded(
                    access.entryId,
                    access.aiExcluded,
                    access.expectedRevision,
                )
                outbox.removePendingAiExcluded(access.entryId)
            } catch (exc: Exception) {
                val message = exc.message.orEmpty()
                if ("HTTP 409" in message) {
                    val revision = runCatching {
                        val timeline = api.timeline()
                        val items = timeline.optJSONArray("items")
                            ?: JSONArray()
                        for (index in 0 until items.length()) {
                            val item = items.optJSONObject(index)
                            if (item?.optString("id") == access.entryId) {
                                return@runCatching item.optString(
                                    "markdown_revision",
                                )
                            }
                        }
                        ""
                    }.getOrDefault("")
                    if (revision.isNotBlank()) {
                        outbox.queueAiExcluded(
                            access.entryId,
                            access.aiExcluded,
                            revision,
                        )
                        needsReschedule = true
                    }
                    break
                }
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            }
        }
        val uploadedItems = mutableListOf<Pair<OutboxItem, Boolean>>()
        for (item in outbox.pending()) {
            val preparedFiles = item.files.map(JournalMediaFiles::prepare)
            val preparedItem = item.copy(files = preparedFiles)
            outbox.persistMediaMetadata(item.id, preparedFiles)
            val hasOversizeImage = item.files.any { local ->
                JournalUploadImageCompactor.shouldCompact(
                    File(local.path),
                    local.mimeType,
                )
            }
            val mediaLimitFailure =
                item.error.contains("attachment_too_large") ||
                    item.error.contains(
                        "Attachments are too large",
                        ignoreCase = true,
                    ) ||
                    item.error.contains("Server video limit") ||
                    item.error.contains("Server attachment total")
            if (
                item.status == "failed" &&
                !outbox.isRetryableStoredError(item.error) &&
                !hasOversizeImage &&
                !mediaLimitFailure
            ) {
                continue
            }
            val rejection = capabilities.rejection(preparedFiles)
            if (rejection != null) {
                outbox.markFailed(
                    item.id,
                    "Media needs attention: $rejection",
                )
                continue
            }
            val uploadTemps = mutableListOf<File>()
            try {
                val uploadItem = prepareUploadItem(
                    preparedItem,
                    context.cacheDir,
                    uploadTemps,
                )
                val submitted = if (
                    uploadItem.files.isNotEmpty() &&
                    capabilities.chunkUpload
                ) {
                    submitChunked(
                        api,
                        outbox,
                        uploadItem,
                        capabilities.chunkSizeBytes,
                    )
                } else {
                    api.submit(uploadItem)
                }
                val mediaMapped = mapSubmittedMedia(
                    uploadItem,
                    submitted,
                    mediaCache,
                )
                val submittedEntryId = submitted.optString("id")
                val localPlace = localMetadataStore.placeFor(
                    item.id,
                    item.id,
                )
                if (submittedEntryId.isNotBlank() && localPlace != null) {
                    api.updateEntryLocation(submittedEntryId, localPlace)
                }
                uploadedItems += item to mediaMapped
            } catch (exc: Exception) {
                outbox.markFailed(item.id, exc.message.orEmpty())
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            } finally {
                uploadTemps.forEach { it.delete() }
            }
        }
        if (uploadedItems.isNotEmpty()) {
            try {
                val remote = api.timeline()
                outbox.replaceTimelineSnapshot(
                    outbox.withoutPendingDeletes(remote),
                )
                uploadedItems.forEach { (item, mediaMapped) ->
                    if (mediaMapped) outbox.deleteCachedFiles(item)
                    outbox.markSent(item.id)
                }
            } catch (exc: Exception) {
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                }
            }
        }
        if (capabilities.attachmentBind) {
            for (binding in outbox.pendingAttachmentBindings()) {
                if (
                    binding.status == "failed" &&
                    !outbox.isRetryableStoredError(binding.error)
                ) {
                    continue
                }
                var remoteEntryId = binding.entryId
                if (
                    remoteEntryId.isBlank() ||
                    remoteEntryId.startsWith("local-")
                ) {
                    remoteEntryId = outbox.remoteEntryIdForClientId(
                        binding.clientEntryId,
                    )
                    if (remoteEntryId.isBlank()) {
                        try {
                            val remote = api.timeline()
                            outbox.replaceTimelineSnapshot(
                                outbox.withoutPendingDeletes(remote),
                            )
                            remoteEntryId =
                                outbox.remoteEntryIdForClientId(
                                    binding.clientEntryId,
                                )
                        } catch (exc: Exception) {
                            outbox.markAttachmentBindingFailed(
                                binding.key,
                                exc.message.orEmpty(),
                            )
                            if (JournalSyncPolicy.isRetryable(exc)) {
                                needsReschedule = true
                            }
                            continue
                        }
                    }
                    if (remoteEntryId.isBlank()) {
                        outbox.markAttachmentBindingFailed(
                            binding.key,
                            "Remote post not found",
                        )
                        continue
                    }
                    outbox.updateAttachmentBindingEntryId(
                        binding.key,
                        remoteEntryId,
                    )
                }
                val uploadTemps = mutableListOf<File>()
                try {
                    val preparedFiles = binding.files.map {
                        JournalMediaFiles.prepare(it.file)
                    }
                    val preparedItem = prepareUploadItem(
                        OutboxItem(
                            id = binding.clientEntryId.ifBlank {
                                binding.key
                            },
                            kind = "mixed",
                            body = "",
                            tags = emptyList(),
                            createdAt = JournalProtocol.nowIso(),
                            files = preparedFiles,
                            status = "pending",
                            error = "",
                        ),
                        context.cacheDir,
                        uploadTemps,
                    )
                    val uploadFiles = preparedItem.files.map(
                        JournalMediaFiles::prepare,
                    )
                    val rejection = capabilities.rejection(uploadFiles)
                    if (rejection != null) {
                        outbox.markAttachmentBindingFailed(
                            binding.key,
                            "Media needs attention: $rejection",
                        )
                        continue
                    }
                    if (!capabilities.chunkUpload) {
                        outbox.markAttachmentBindingFailed(
                            binding.key,
                            "Server does not support attachment uploads",
                        )
                        continue
                    }
                    val uploads = uploadAttachmentFiles(
                        api = api,
                        clientEntryId = binding.clientEntryId.ifBlank {
                            binding.key
                        },
                        files = uploadFiles,
                        chunkSize = capabilities.chunkSizeBytes,
                    ).mapIndexed { index, uploadId ->
                        uploadId to binding.files[index].attachmentId
                    }
                    val bound = try {
                        api.bindAttachments(remoteEntryId, uploads)
                    } catch (exc: JournalApiException) {
                        if (exc.status != 404) throw exc
                        var resolvedId = outbox.remoteEntryIdForClientId(
                            binding.clientEntryId,
                        )
                        if (resolvedId.isBlank()) {
                            val restored = api.timeline()
                            outbox.replaceTimelineSnapshot(
                                outbox.withoutPendingDeletes(restored),
                            )
                            resolvedId = outbox.remoteEntryIdForClientId(
                                binding.clientEntryId,
                            )
                        }
                        if (
                            resolvedId.isBlank() ||
                            resolvedId == remoteEntryId
                        ) {
                            throw exc
                        }
                        remoteEntryId = resolvedId
                        outbox.updateAttachmentBindingEntryId(
                            binding.key,
                            remoteEntryId,
                        )
                        api.bindAttachments(remoteEntryId, uploads)
                    }
                    val mappedAliases = cacheBoundAttachments(
                        localFiles = binding.files,
                        uploadFiles = uploadFiles,
                        submitted = bound,
                        mediaCache = mediaCache,
                    )
                    val boundClientId = binding.clientEntryId
                        .ifBlank {
                            bound.optString("client_entry_id")
                        }
                    localMetadataStore.recordAttachmentAliases(
                        remoteEntryId,
                        boundClientId,
                        mappedAliases,
                    )
                    val remote = api.timeline()
                    outbox.replaceTimelineSnapshot(
                        outbox.withoutPendingDeletes(remote),
                    )
                    localMetadataStore.removeLocalAttachments(
                        remoteEntryId,
                        boundClientId,
                        mappedAliases.keys,
                    )
                    outbox.removeAttachmentBinding(binding.key)
                } catch (exc: Exception) {
                    outbox.markAttachmentBindingFailed(
                        binding.key,
                        exc.message.orEmpty(),
                    )
                    if (JournalSyncPolicy.isRetryable(exc)) {
                        needsReschedule = true
                        break
                    }
                } finally {
                    uploadTemps.forEach { it.delete() }
                }
            }
        }
        for (flags in outbox.pendingFlags()) {
            try {
                var remoteId = flags.entryId
                try {
                    api.setEntryFlags(
                        entryId = remoteId,
                        favorite = flags.isFavorite,
                        pinned = flags.isPinned,
                        archived = flags.isArchived,
                        expectedRevision = flags.expectedRevision,
                    )
                } catch (exc: Exception) {
                    if ("HTTP 404" !in exc.message.orEmpty()) throw exc
                    val timeline = api.timeline()
                    val items = timeline.optJSONArray("items") ?: JSONArray()
                    val resolved = (0 until items.length())
                        .mapNotNull(items::optJSONObject)
                        .firstOrNull {
                            it.optString("id") == flags.entryId ||
                                it.optString("client_entry_id") ==
                                flags.entryId
                        }
                    if (resolved == null) {
                        outbox.removePendingFlags(flags.entryId)
                        continue
                    }
                    remoteId = resolved.optString("id")
                    api.setEntryFlags(
                        entryId = remoteId,
                        favorite = flags.isFavorite,
                        pinned = flags.isPinned,
                        archived = flags.isArchived,
                        expectedRevision = resolved.optString(
                            "markdown_revision",
                        ),
                    )
                }
                outbox.commitFlagsLocally(
                    flags.entryId,
                    flags.isFavorite,
                    flags.isPinned,
                    flags.isArchived,
                )
            } catch (exc: Exception) {
                if ("HTTP 409" in exc.message.orEmpty()) {
                    val revision = runCatching {
                        val timeline = api.timeline()
                        val items = timeline.optJSONArray("items")
                            ?: JSONArray()
                        (0 until items.length())
                            .mapNotNull(items::optJSONObject)
                            .firstOrNull {
                                it.optString("id") == flags.entryId ||
                                    it.optString("client_entry_id") ==
                                    flags.entryId
                            }
                            ?.optString("markdown_revision")
                            .orEmpty()
                    }.getOrDefault("")
                    if (revision.isNotBlank()) {
                        outbox.queueFlags(
                            flags.entryId,
                            flags.isFavorite,
                            flags.isPinned,
                            flags.isArchived,
                            revision,
                        )
                        needsReschedule = true
                    }
                    break
                }
                if (JournalSyncPolicy.isRetryable(exc)) {
                    needsReschedule = true
                    break
                }
            }
        }
        needsReschedule
    }

    private fun submitChunked(
        api: JournalApiClient,
        outbox: JournalOutbox,
        item: OutboxItem,
        chunkSize: Long,
    ): JSONObject {
        val uploadIds = mutableListOf<String>()
        item.files.forEach { file ->
            val source = File(file.path)
            if (!source.isFile) {
                throw java.io.IOException("Local media is missing")
            }
            val began = api.beginUpload(item.id, file)
            val uploadId = began.optString("upload_id")
            if (uploadId.isBlank()) {
                throw java.io.IOException("Upload session was not created")
            }
            var offset = began.optLong("write_offset", 0L)
            outbox.updateMediaTransfer(
                item.id,
                file.path,
                file.sha256,
                file.byteSize,
                uploadId,
                offset,
            )
            while (offset < file.byteSize) {
                val nextChunk = minOf(
                    chunkSize,
                    file.byteSize - offset,
                )
                val written = api.uploadChunk(
                    uploadId,
                    offset,
                    source,
                    nextChunk,
                )
                offset = written.optLong("write_offset", offset + nextChunk)
                outbox.updateMediaTransfer(
                    item.id,
                    file.path,
                    file.sha256,
                    file.byteSize,
                    uploadId,
                    offset,
                )
            }
            api.finishUpload(uploadId)
            uploadIds += uploadId
        }
        return api.submitChunked(item, uploadIds)
    }

    private fun uploadAttachmentFiles(
        api: JournalApiClient,
        clientEntryId: String,
        files: List<OutboxFile>,
        chunkSize: Long,
    ): List<String> = files.map { file ->
        val source = File(file.path)
        if (!source.isFile) {
            throw IllegalStateException("Local attachment is missing")
        }
        if (file.byteSize <= 0L || file.sha256.isBlank()) {
            throw IllegalStateException("Local attachment metadata is incomplete")
        }
        val began = api.beginUpload(clientEntryId, file)
        val uploadId = began.optString("upload_id")
        if (uploadId.isBlank()) {
            throw java.io.IOException("Upload session was not created")
        }
        var offset = began.optLong("write_offset", 0L)
        while (offset < file.byteSize) {
            val nextChunk = minOf(chunkSize, file.byteSize - offset)
            val written = api.uploadChunk(
                uploadId,
                offset,
                source,
                nextChunk,
            )
            offset = written.optLong("write_offset", offset + nextChunk)
        }
        api.finishUpload(uploadId)
        uploadId
    }

    private fun cacheBoundAttachments(
        localFiles: List<JournalPendingAttachment>,
        uploadFiles: List<OutboxFile>,
        submitted: JSONObject,
        mediaCache: JournalMediaCache,
    ): Map<String, String> {
        val attachments = submitted.optJSONArray("attachments")
            ?: throw java.io.IOException("Bound attachment response was empty")
        val mapped = linkedMapOf<String, String>()
        localFiles.forEachIndexed { index, local ->
            val uploaded = uploadFiles.getOrNull(index)
                ?: return@forEachIndexed
            val remote = (0 until attachments.length())
                .mapNotNull(attachments::optJSONObject)
                .firstOrNull { attachment ->
                    attachment.optString("sha256")
                        .equals(uploaded.sha256, ignoreCase = true)
                }
                ?: return@forEachIndexed
            val remoteId = remote.optString("id").trim()
            if (remoteId.isBlank()) return@forEachIndexed
            val stored = mediaCache.store(
                remoteId,
                File(local.file.path),
                local.file.name,
                local.file.mimeType,
            ) ?: return@forEachIndexed
            if (stored.isFile) mapped[local.attachmentId] = remoteId
        }
        if (mapped.size != localFiles.size) {
            throw java.io.IOException("Bound attachment mapping was incomplete")
        }
        return mapped
    }

    private fun prepareUploadItem(
        item: OutboxItem,
        cacheDir: File,
        temporaryFiles: MutableList<File>,
    ): OutboxItem {
        val files = item.files.map { local ->
            val source = File(local.path)
            if (!JournalUploadImageCompactor.shouldCompact(source, local.mimeType)) {
                return@map local
            }
            val compacted = JournalUploadImageCompactor.compact(
                source,
                cacheDir,
            )
            temporaryFiles.add(compacted)
            OutboxFile(
                path = compacted.absolutePath,
                name = source.nameWithoutExtension
                    .ifBlank { "image" }
                    .take(80) + ".jpg",
                mimeType = "image/jpeg",
            )
        }
        return item.copy(files = files)
    }

    private fun mapSubmittedMedia(
        item: OutboxItem,
        submitted: JSONObject,
        mediaCache: JournalMediaCache,
    ): Boolean {
        if (item.files.isEmpty()) return true
        val attachments = submitted
            .optJSONArray("attachments")
            ?: return false
        var mapped = 0
        item.files.forEachIndexed { index, local ->
            val remote = attachments.optJSONObject(index)
                ?.takeIf {
                    it.optString("file_name") == local.name
                }
                ?: (0 until attachments.length())
                    .mapNotNull(attachments::optJSONObject)
                    .firstOrNull {
                        it.optString("file_name") == local.name &&
                            it.optString("mime_type") == local.mimeType
                    }
            val attachmentId = remote?.optString("id").orEmpty()
            if (attachmentId.isBlank()) return@forEachIndexed
            val source = File(local.path)
            val stored = mediaCache.store(
                attachmentId,
                source,
                local.name,
                local.mimeType,
            )
            if (stored != null) mapped += 1
        }
        return mapped == item.files.size
    }
}
