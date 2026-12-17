package com.xiaoying.journal

import java.io.File
import org.json.JSONArray

internal data class JournalEntryEditRequest(
    val body: String,
    val tags: List<String>,
    val additionalFiles: List<OutboxFile>,
    val removedAttachmentIds: List<String>,
) {
    companion object {
        fun parse(
            body: String,
            tagsJson: String,
            draftFilesJson: String,
            removedAttachmentIdsJson: String,
        ): JournalEntryEditRequest {
            val tags = runCatching { JSONArray(tagsJson) }
                .getOrNull()
                ?.let { array ->
                    buildList {
                        for (index in 0 until array.length()) {
                            array.optString(index)
                                .trim()
                                .removePrefix("#")
                                .takeIf(String::isNotBlank)
                                ?.let(::add)
                        }
                    }
                }
                .orEmpty()
            val additionalFiles = runCatching {
                JSONArray(draftFilesJson)
            }.getOrDefault(JSONArray()).let { requested ->
                (0 until requested.length()).mapNotNull { index ->
                    val file = requested.optJSONObject(index)
                        ?: return@mapNotNull null
                    val source = File(file.optString("path"))
                    if (!source.isFile || source.length() <= 0L) {
                        return@mapNotNull null
                    }
                    OutboxFile(
                        path = source.absolutePath,
                        name = file.optString("name", source.name),
                        mimeType = file.optString(
                            "mimeType",
                            "application/octet-stream",
                        ),
                    )
                }
            }
            val removedAttachmentIds = runCatching {
                val array = JSONArray(removedAttachmentIdsJson)
                (0 until array.length())
                    .map { array.optString(it).trim() }
                    .filter {
                        it.isNotBlank() && !it.startsWith("draft-")
                    }
                    .distinct()
            }.getOrDefault(emptyList())
            return JournalEntryEditRequest(
                body = body.trim(),
                tags = tags,
                additionalFiles = additionalFiles,
                removedAttachmentIds = removedAttachmentIds,
            )
        }
    }
}
