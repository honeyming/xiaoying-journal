package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

data class JournalLocalAttachmentBindingCandidate(
    val key: String,
    val entryId: String,
    val clientEntryId: String,
    val files: List<JournalPendingAttachment>,
)

class JournalLocalEntryMetadataStore(
    private val file: File,
) {
    private val lock = Any()
    private var cachedPayload: JSONObject? = null
    private var cachedLength: Long = -1L
    private var cachedModified: Long = -1L

    fun setPlace(
        entryId: String,
        clientEntryId: String,
        place: JSONObject,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                val placeKeys = place.keys()
                while (placeKeys.hasNext()) {
                    val placeKey = placeKeys.next()
                    value.put(placeKey, place.opt(placeKey))
                }
                value.remove("cleared")
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun placeFor(
        entryId: String,
        clientEntryId: String,
    ): JSONObject? {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return null
        if (value.optBoolean("cleared")) return null
        val name = value.optString("place_name").trim()
        if (name.isBlank()) return null
        return JSONObject()
            .put("place_name", name)
            .put("country", value.optString("country"))
            .put("region", value.optString("region"))
            .put("city", value.optString("city"))
            .put("address", value.optString("address"))
            .put(
                "latitude",
                value.optDouble("latitude", Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: JSONObject.NULL,
            )
            .put(
                "longitude",
                value.optDouble("longitude", Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: JSONObject.NULL,
            )
            .put("source", value.optString("source"))
            .put("selection_text", value.optString("selection_text"))
            .put(
                "selection_start",
                if (value.has("selection_start")) {
                    value.opt("selection_start")
                } else {
                    JSONObject.NULL
                },
            )
            .put(
                "selection_end",
                if (value.has("selection_end")) {
                    value.opt("selection_end")
                } else {
                    JSONObject.NULL
                },
            )
    }

    fun clearPlace(
        entryId: String,
        clientEntryId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put("cleared", true)
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun setHighlight(
        entryId: String,
        clientEntryId: String,
        selection: JSONObject,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put(
                    "highlight_text",
                    selection.optString("text").trim().take(500),
                )
                value.put(
                    "highlight_start",
                    selection.optInt("start"),
                )
                value.put(
                    "highlight_end",
                    selection.optInt("end"),
                )
                value.put(
                    "highlight_updated_at",
                    Instant.now().toString(),
                )
                value.remove("highlight_cleared")
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun confirmCleared(
        entryId: String,
        clientEntryId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: return@forEach
                PLACE_KEYS.forEach(value::remove)
                value.remove("cleared")
                if (value.length() == 0) payload.remove(key)
                else payload.put(key, value)
            }
            write(payload)
        }
    }

    fun setBodyHtml(
        entryId: String,
        clientEntryId: String,
        html: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put("body_html", html)
                value.remove("body_html_cleared")
                value.put("body_html_updated_at", Instant.now().toString())
                value.remove("body_document")
                value.put("body_document_cleared", true)
                value.put(
                    "body_document_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun clearBodyHtml(
        entryId: String,
        clientEntryId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.remove("body_html")
                value.put("body_html_cleared", true)
                value.put("body_html_updated_at", Instant.now().toString())
                value.remove("body_document")
                value.put("body_document_cleared", true)
                value.put(
                    "body_document_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun bodyHtmlFor(
        entryId: String,
        clientEntryId: String,
    ): String {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return ""
        if (value.optBoolean("body_html_cleared")) return ""
        return value.optString("body_html")
    }

    fun setBodyDocument(
        entryId: String,
        clientEntryId: String,
        document: JSONObject,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put(
                    "body_document",
                    JSONObject(document.toString()),
                )
                value.remove("body_document_cleared")
                value.put(
                    "body_document_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun clearBodyDocument(
        entryId: String,
        clientEntryId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.remove("body_document")
                value.put("body_document_cleared", true)
                value.put(
                    "body_document_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun bodyDocumentFor(
        entryId: String,
        clientEntryId: String,
    ): JSONObject? {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return null
        if (value.optBoolean("body_document_cleared")) return null
        return value.optJSONObject("body_document")?.let {
            JSONObject(it.toString())
        }
    }

    fun localAttachmentsFor(
        entryId: String,
        clientEntryId: String,
    ): JSONArray {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return JSONArray()
        return JSONArray(
            value.optJSONArray("local_attachments")?.toString() ?: "[]",
        )
    }

    fun localAttachmentBindingCandidates():
        List<JournalLocalAttachmentBindingCandidate> {
        val metadata = synchronized(lock) { read() }
        val builders = linkedMapOf<String, BindingCandidateBuilder>()
        val keys = metadata.keys()
        while (keys.hasNext()) {
            val entryKey = keys.next().trim()
            if (entryKey.isBlank() || entryKey.startsWith("local-")) {
                continue
            }
            val value = metadata.optJSONObject(entryKey) ?: continue
            val attachments = value.optJSONArray("local_attachments")
                ?: continue
            if (attachments.length() == 0) continue
            val publishedId = value
                .optString("published_entry_id")
                .trim()
            for (index in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(index)
                    ?: continue
                val attachmentId = attachment.optString("id").trim()
                if (attachmentId.isBlank()) continue
                val clientEntryId = value
                    .optString("client_entry_id")
                    .trim()
                    .ifBlank {
                        clientIdFromLocalAttachmentId(attachmentId)
                    }
                val resolvedEntryId = publishedId.ifBlank {
                    if (
                        entryKey != clientEntryId &&
                        !entryKey.startsWith("local-")
                    ) {
                        entryKey
                    } else {
                        ""
                    }
                }
                val candidateKey = clientEntryId.ifBlank {
                    resolvedEntryId
                }
                if (candidateKey.isBlank()) continue
                val path = attachment
                    .optString("local_path")
                    .ifBlank {
                        attachment.optString("cached_path")
                    }
                if (path.isBlank() || !File(path).isFile) continue
                val file = OutboxFile(
                    path = path,
                    name = attachment.optString(
                        "file_name",
                        "attachment",
                    ),
                    mimeType = attachment.optString(
                        "mime_type",
                        "application/octet-stream",
                    ),
                    byteSize = attachment.optLong("byte_size", 0L),
                    sha256 = attachment.optString("sha256", ""),
                )
                val builder = builders.getOrPut(candidateKey) {
                    BindingCandidateBuilder(
                        key = candidateKey,
                        entryId = resolvedEntryId,
                        clientEntryId = clientEntryId,
                    )
                }
                if (
                    builder.entryId.isBlank() &&
                    resolvedEntryId.isNotBlank()
                ) {
                    builder.entryId = resolvedEntryId
                }
                if (builder.clientEntryId.isBlank()) {
                    builder.clientEntryId = clientEntryId
                }
                builder.files.putIfAbsent(
                    attachmentId,
                    JournalPendingAttachment(
                        attachmentId = attachmentId,
                        file = file,
                    ),
                )
            }
        }
        return builders.values.map { builder ->
            JournalLocalAttachmentBindingCandidate(
                key = builder.key,
                entryId = builder.entryId,
                clientEntryId = builder.clientEntryId,
                files = builder.files.values.toList(),
            )
        }
    }

    fun setLocalAttachments(
        entryId: String,
        clientEntryId: String,
        attachments: JSONArray,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put("local_attachments", JSONArray(attachments.toString()))
                val resolvedClientId = clientEntryId.trim().ifBlank {
                    if (entryId.startsWith("local-")) {
                        entryId.removePrefix("local-")
                    } else {
                        ""
                    }
                }
                if (resolvedClientId.isNotBlank()) {
                    value.put("client_entry_id", resolvedClientId)
                }
                if (
                    entryId.isNotBlank() &&
                    !entryId.startsWith("local-")
                ) {
                    value.put("published_entry_id", entryId)
                }
                value.put(
                    "local_attachments_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun removeLocalAttachments(
        entryId: String,
        clientEntryId: String,
        attachmentIds: Set<String>,
    ) {
        if (attachmentIds.isEmpty()) return
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: return@forEach
                val current = value.optJSONArray("local_attachments")
                    ?: return@forEach
                val retained = JSONArray()
                for (index in 0 until current.length()) {
                    val attachment = current.optJSONObject(index) ?: continue
                    if (attachment.optString("id") in attachmentIds) continue
                    retained.put(attachment)
                }
                value.put("local_attachments", retained)
                value.put(
                    "local_attachments_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun recordAttachmentAliases(
        entryId: String,
        clientEntryId: String,
        aliases: Map<String, String>,
    ) {
        if (aliases.isEmpty()) return
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: return@forEach
                val storedAliases = value.optJSONObject(
                    "attachment_aliases",
                ) ?: JSONObject()
                val removed = value.optJSONArray(
                    "removed_attachment_ids",
                ) ?: JSONArray()
                val removedIds = buildSet {
                    for (index in 0 until removed.length()) {
                        removed.optString(index)
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }.toMutableSet()
                for ((localId, remoteId) in aliases) {
                    val local = localId.trim()
                    val remote = remoteId.trim()
                    if (local.isBlank() || remote.isBlank()) continue
                    storedAliases.put(local, remote)
                    if (local in removedIds) removedIds += remote
                }
                value.put("attachment_aliases", storedAliases)
                if (removedIds.isNotEmpty()) {
                    value.put(
                        "removed_attachment_ids",
                        JSONArray(removedIds.sorted().toString()),
                    )
                }
                value.put(
                    "attachment_aliases_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun removeAttachments(
        entryId: String,
        clientEntryId: String,
        attachmentIds: Set<String>,
    ) {
        if (attachmentIds.isEmpty()) return
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                val removed = value.optJSONArray(
                    "removed_attachment_ids",
                ) ?: JSONArray()
                val current = buildSet {
                    for (index in 0 until removed.length()) {
                        removed.optString(index)
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
                val aliases = value.optJSONObject("attachment_aliases")
                val expanded = buildSet {
                    for (localId in attachmentIds) {
                        add(localId)
                        val remoteId = aliases
                            ?.optString(localId)
                            ?.takeIf(String::isNotBlank)
                        if (remoteId != null) add(remoteId)
                    }
                }
                value.put(
                    "removed_attachment_ids",
                    JSONArray(
                        (current + expanded).sorted().toString(),
                    ),
                )
                value.put(
                    "removed_attachment_ids_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun setThemeId(
        entryId: String,
        clientEntryId: String,
        themeId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put(
                    "theme_id",
                    themeId.trim().ifBlank { "sakura-paper" },
                )
                value.put("theme_id_updated_at", Instant.now().toString())
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun themeIdFor(
        entryId: String,
        clientEntryId: String,
    ): String {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return ""
        return value.optString("theme_id").trim()
    }

    fun setCover(
        entryId: String,
        clientEntryId: String,
        attachmentId: String,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                val cleanId = attachmentId.trim()
                if (cleanId.isBlank()) {
                    value.remove("cover_attachment_id")
                    value.put("cover_cleared", true)
                } else {
                    value.put("cover_attachment_id", cleanId)
                    value.remove("cover_cleared")
                }
                value.put("cover_updated_at", Instant.now().toString())
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun setAiExcluded(
        entryId: String,
        clientEntryId: String,
        excluded: Boolean,
    ) {
        synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId).forEach { key ->
                val value = payload.optJSONObject(key) ?: JSONObject()
                value.put("ai_excluded", excluded)
                value.put(
                    "ai_excluded_updated_at",
                    Instant.now().toString(),
                )
                payload.put(key, value)
            }
            write(payload)
        }
    }

    fun aiExcludedFor(
        entryId: String,
        clientEntryId: String,
    ): Boolean? {
        val value = synchronized(lock) {
            val payload = read()
            keys(entryId, clientEntryId)
                .firstNotNullOfOrNull(payload::optJSONObject)
        } ?: return null
        return if (value.has("ai_excluded")) {
            value.optBoolean("ai_excluded", false)
        } else {
            null
        }
    }

    fun apply(timeline: JSONObject): JSONObject {
        val metadata = synchronized(lock) { read() }
        val items = timeline.optJSONArray("items") ?: return timeline
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            val entryId = entry.optString("id")
            val clientEntryId = entry.optString("client_entry_id")
            val value =
                metadata.optJSONObject(clientEntryId)
                    ?: metadata.optJSONObject(entryId)
                    ?: continue
            if (value.has("body_html")) {
                entry.put("body_html", value.optString("body_html"))
            }
            if (value.optBoolean("body_html_cleared")) {
                entry.remove("body_html")
            }
            if (value.has("body_document")) {
                value.optJSONObject("body_document")?.let {
                    entry.put(
                        "body_document",
                        JSONObject(it.toString()),
                    )
                }
            }
            if (value.optBoolean("body_document_cleared")) {
                entry.remove("body_document")
            }
            if (value.has("theme_id")) {
                entry.put("theme_id", value.optString("theme_id"))
            }
            val removedAttachments =
                value.optJSONArray("removed_attachment_ids")
            val removedIds = if (removedAttachments != null) {
                buildSet {
                    for (
                        removedIndex in 0 until removedAttachments.length()
                    ) {
                        removedAttachments.optString(removedIndex)
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
            } else {
                emptySet()
            }
            if (removedIds.isNotEmpty()) {
                val source = entry.optJSONArray("attachments")
                    ?: JSONArray()
                val retained = JSONArray()
                for (
                    attachmentIndex in 0 until source.length()
                ) {
                    val attachment = source.optJSONObject(
                        attachmentIndex,
                    ) ?: continue
                    if (attachment.optString("id") !in removedIds) {
                        retained.put(attachment)
                    }
                }
                entry.put("attachments", retained)
            }
            val localAttachments = value.optJSONArray("local_attachments")
            if (localAttachments != null) {
                val localIds = buildSet {
                    for (localIndex in 0 until localAttachments.length()) {
                        localAttachments.optJSONObject(localIndex)
                            ?.optString("id")
                            ?.takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
                val sourceAttachments = entry.optJSONArray("attachments")
                    ?: JSONArray()
                val attachments = JSONArray()
                for (
                    attachmentIndex in 0 until sourceAttachments.length()
                ) {
                    val attachment = sourceAttachments.optJSONObject(
                        attachmentIndex,
                    ) ?: continue
                    if (
                        attachment.optBoolean("local_only") &&
                        attachment.optString("id") !in localIds
                    ) {
                        continue
                    }
                    attachments.put(attachment)
                }
                for (localIndex in 0 until localAttachments.length()) {
                    val local = localAttachments.optJSONObject(localIndex)
                        ?: continue
                    val localId = local.optString("id")
                    if (localId.isBlank() || localId in removedIds) {
                        continue
                    }
                    val normalizedLocal = JSONObject(local.toString())
                    if (!normalizedLocal.has("display_path")) {
                        val localPath = normalizedLocal
                            .optString("local_path")
                            .ifBlank {
                                normalizedLocal.optString("cached_path")
                            }
                        val source = File(localPath)
                        val parent = source.parentFile
                        if (parent != null) {
                            val timeline = File(
                                parent,
                                source.name.substringBeforeLast('.') +
                                    ".timeline.jpg",
                            )
                            if (
                                timeline.isFile &&
                                timeline.length() > 0L
                            ) {
                                normalizedLocal.put(
                                    "display_path",
                                    timeline.absolutePath,
                                )
                            }
                        }
                    }
                    var replaced = false
                    for (
                        attachmentIndex in 0 until attachments.length()
                    ) {
                        val attachment = attachments.optJSONObject(
                            attachmentIndex,
                        ) ?: continue
                        if (attachment.optString("id") != localId) continue
                        attachments.put(
                            attachmentIndex,
                            normalizedLocal,
                        )
                        replaced = true
                        break
                    }
                    if (!replaced) {
                        attachments.put(normalizedLocal)
                    }
                }
                entry.put("attachments", attachments)
            }
            if (value.optBoolean("cover_cleared")) {
                entry.remove("journal_cover_attachment_id")
            } else if (value.optString("cover_attachment_id").isNotBlank()) {
                entry.put(
                    "journal_cover_attachment_id",
                    value.optString("cover_attachment_id"),
                )
            }
            if (value.has("ai_excluded")) {
                entry.put(
                    "ai_excluded",
                    value.optBoolean("ai_excluded", false),
                )
            }
            if (value.optBoolean("cleared")) {
                PLACE_KEYS.forEach(entry::remove)
            } else {
                entry.put("place_name", value.optString("place_name"))
                entry.put("place_country", value.optString("country"))
                entry.put("place_region", value.optString("region"))
                entry.put("place_city", value.optString("city"))
                entry.put("place_address", value.optString("address"))
                entry.put("place_latitude", value.opt("latitude"))
                entry.put("place_longitude", value.opt("longitude"))
                entry.put(
                    "place_source",
                    value.optString("source").ifBlank { "phone" },
                )
                entry.put(
                    "place_selection_text",
                    value.optString("selection_text"),
                )
                entry.put(
                    "place_selection_start",
                    value.opt("selection_start") ?: JSONObject.NULL,
                )
                entry.put(
                    "place_selection_end",
                    value.opt("selection_end") ?: JSONObject.NULL,
                )
            }
            if (value.optBoolean("highlight_cleared")) {
                HIGHLIGHT_KEYS.forEach(entry::remove)
            } else if (value.optString("highlight_text").isNotBlank()) {
                entry.put(
                    "highlight_selection_text",
                    value.optString("highlight_text"),
                )
                entry.put(
                    "highlight_selection_start",
                    value.opt("highlight_start") ?: JSONObject.NULL,
                )
                entry.put(
                    "highlight_selection_end",
                    value.opt("highlight_end") ?: JSONObject.NULL,
                )
            }
        }
        return timeline
    }

    fun mergeFrom(source: File) {
        if (!source.isFile || source.length() == 0L) return
        val incoming = JournalLocalEntryMetadataStore(source).read()
        synchronized(lock) {
            val current = read()
            val incomingKeys = incoming.keys()
            while (incomingKeys.hasNext()) {
                val key = incomingKeys.next()
                val candidate = incoming.optJSONObject(key) ?: continue
                val existing = current.optJSONObject(key) ?: JSONObject()
                val candidateUpdated =
                    candidate.optString("body_html_updated_at")
                val existingUpdated =
                    existing.optString("body_html_updated_at")
                if (candidateUpdated > existingUpdated) {
                    if (candidate.has("body_html")) {
                        existing.put(
                            "body_html",
                            candidate.optString("body_html"),
                        )
                    } else {
                        existing.remove("body_html")
                    }
                    if (candidate.optBoolean("body_html_cleared")) {
                        existing.put("body_html_cleared", true)
                    } else {
                        existing.remove("body_html_cleared")
                    }
                    if (candidateUpdated.isNotBlank()) {
                        existing.put(
                            "body_html_updated_at",
                            candidateUpdated,
                        )
                    }
                }
                val candidateDocumentUpdated =
                    candidate.optString("body_document_updated_at")
                val existingDocumentUpdated =
                    existing.optString("body_document_updated_at")
                if (
                    candidateDocumentUpdated >
                    existingDocumentUpdated
                ) {
                    val incomingDocument =
                        candidate.optJSONObject("body_document")
                    if (incomingDocument != null) {
                        existing.put(
                            "body_document",
                            JSONObject(incomingDocument.toString()),
                        )
                    } else {
                        existing.remove("body_document")
                    }
                    if (
                        candidate.optBoolean(
                            "body_document_cleared",
                        )
                    ) {
                        existing.put(
                            "body_document_cleared",
                            true,
                        )
                    } else {
                        existing.remove(
                            "body_document_cleared",
                        )
                    }
                    if (candidateDocumentUpdated.isNotBlank()) {
                        existing.put(
                            "body_document_updated_at",
                            candidateDocumentUpdated,
                        )
                    }
                } else if (
                    candidateUpdated > existingDocumentUpdated
                ) {
                    existing.remove("body_document")
                    existing.put("body_document_cleared", true)
                    existing.put(
                        "body_document_updated_at",
                        candidateUpdated,
                    )
                }
                val candidateAttachmentsUpdated =
                    candidate.optString("local_attachments_updated_at")
                val existingAttachmentsUpdated =
                    existing.optString("local_attachments_updated_at")
                if (candidateAttachmentsUpdated > existingAttachmentsUpdated) {
                    if (candidate.has("local_attachments")) {
                        existing.put(
                            "local_attachments",
                            JSONArray(
                                candidate.optJSONArray("local_attachments")
                                    ?.toString() ?: "[]",
                            ),
                        )
                    }
                    if (candidateAttachmentsUpdated.isNotBlank()) {
                        existing.put(
                            "local_attachments_updated_at",
                            candidateAttachmentsUpdated,
                        )
                    }
                }
                val candidateThemeUpdated =
                    candidate.optString("theme_id_updated_at")
                val existingThemeUpdated =
                    existing.optString("theme_id_updated_at")
                if (candidateThemeUpdated > existingThemeUpdated) {
                    if (candidate.has("theme_id")) {
                        existing.put(
                            "theme_id",
                            candidate.optString("theme_id"),
                        )
                    }
                    if (candidateThemeUpdated.isNotBlank()) {
                        existing.put(
                            "theme_id_updated_at",
                            candidateThemeUpdated,
                        )
                    }
                }
                val candidateCoverUpdated =
                    candidate.optString("cover_updated_at")
                val existingCoverUpdated =
                    existing.optString("cover_updated_at")
                if (candidateCoverUpdated > existingCoverUpdated) {
                    existing.remove("cover_attachment_id")
                    existing.remove("cover_cleared")
                    if (candidate.optBoolean("cover_cleared")) {
                        existing.put("cover_cleared", true)
                    } else if (
                        candidate.optString("cover_attachment_id").isNotBlank()
                    ) {
                        existing.put(
                            "cover_attachment_id",
                            candidate.optString("cover_attachment_id"),
                        )
                    }
                    if (candidateCoverUpdated.isNotBlank()) {
                        existing.put(
                            "cover_updated_at",
                            candidateCoverUpdated,
                        )
                    }
                }
                val candidateAiExcludedUpdated =
                    candidate.optString("ai_excluded_updated_at")
                val existingAiExcludedUpdated =
                    existing.optString("ai_excluded_updated_at")
                if (
                    candidateAiExcludedUpdated >
                    existingAiExcludedUpdated
                ) {
                    existing.put(
                        "ai_excluded",
                        candidate.optBoolean("ai_excluded", false),
                    )
                    if (candidateAiExcludedUpdated.isNotBlank()) {
                        existing.put(
                            "ai_excluded_updated_at",
                            candidateAiExcludedUpdated,
                        )
                    }
                }
                val candidateHighlightUpdated =
                    candidate.optString("highlight_updated_at")
                val existingHighlightUpdated =
                    existing.optString("highlight_updated_at")
                if (candidateHighlightUpdated > existingHighlightUpdated) {
                    HIGHLIGHT_KEYS.forEach(existing::remove)
                    if (candidate.has("highlight_text")) {
                        existing.put(
                            "highlight_text",
                            candidate.optString("highlight_text"),
                        )
                        existing.put(
                            "highlight_start",
                            candidate.opt("highlight_start"),
                        )
                        existing.put(
                            "highlight_end",
                            candidate.opt("highlight_end"),
                        )
                    }
                    if (candidate.optBoolean("highlight_cleared")) {
                        existing.put("highlight_cleared", true)
                    }
                    if (candidateHighlightUpdated.isNotBlank()) {
                        existing.put(
                            "highlight_updated_at",
                            candidateHighlightUpdated,
                        )
                    }
                }
                current.put(key, existing)
            }
            write(current)
        }
    }

    private fun keys(
        entryId: String,
        clientEntryId: String,
    ): List<String> = buildList {
        entryId.trim().takeIf(String::isNotBlank)?.let(::add)
        clientEntryId.trim().takeIf(String::isNotBlank)?.let(::add)
        if (entryId.startsWith("local-")) {
            entryId.removePrefix("local-")
                .takeIf(String::isNotBlank)
                ?.let(::add)
        }
    }.distinct()

    private fun read(): JSONObject {
        if (!file.isFile) {
            cachedPayload = null
            cachedLength = -1L
            cachedModified = -1L
            return JSONObject()
        }
        val length = file.length()
        val modified = file.lastModified()
        cachedPayload?.let { cached ->
            if (
                cachedLength == length &&
                cachedModified == modified
            ) {
                return cached
            }
        }
        val parsed = runCatching {
            JSONObject(file.readText(Charsets.UTF_8))
        }.getOrElse { JSONObject() }
        cachedPayload = parsed
        cachedLength = length
        cachedModified = modified
        return parsed
    }

    private fun write(payload: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".part")
        val text = payload.toString()
        FileOutputStream(temporary).use {
            it.write(text.toByteArray(Charsets.UTF_8))
        }
        if (file.exists()) file.delete()
        check(temporary.renameTo(file)) {
            "Could not save local entry metadata."
        }
        cachedPayload = payload
        cachedLength = file.length()
        cachedModified = file.lastModified()
    }

    companion object {
        private data class BindingCandidateBuilder(
            val key: String,
            var entryId: String,
            var clientEntryId: String,
            val files: LinkedHashMap<String, JournalPendingAttachment> =
                linkedMapOf(),
        )

        private fun clientIdFromLocalAttachmentId(
            attachmentId: String,
        ): String {
            if (!attachmentId.startsWith("local-")) return ""
            val suffix = attachmentId.removePrefix("local-")
            val slot = suffix.substringAfterLast("-", "")
            if (slot.toIntOrNull() == null) return ""
            return suffix.substringBeforeLast("-")
        }

        private val PLACE_KEYS = listOf(
            "place_name",
            "place_country",
            "place_region",
            "place_city",
            "place_address",
            "place_latitude",
            "place_longitude",
            "place_source",
            "place_selection_text",
            "place_selection_start",
            "place_selection_end",
        )
        private val HIGHLIGHT_KEYS = listOf(
            "highlight_selection_text",
            "highlight_selection_start",
            "highlight_selection_end",
        )
    }
}
