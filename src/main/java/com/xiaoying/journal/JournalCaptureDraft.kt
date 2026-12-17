package com.xiaoying.journal

object JournalCaptureDraft {
    fun compose(
        capture: JournalCapture,
        files: List<OutboxFile>,
    ): String = buildString {
        if (capture.title.isNotBlank()) {
            append("# ")
            append(capture.title)
            append("\n\n")
        }
        append(capture.body.ifBlank { capture.sharedText })
        files.forEachIndexed { index, file ->
            if (
                file.mimeType.startsWith("image/") &&
                file.sha256.isNotBlank()
            ) {
                if (isNotEmpty()) append("\n\n")
                append("![")
                append(file.name.escapeMarkdownLabel())
                append("](attachment:draft-")
                append(index)
                append(")")
            }
        }
        if (capture.sourceUrl.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append("Source: ")
            append(capture.sourceUrl)
        }
    }.trim()

    private fun String.escapeMarkdownLabel(): String =
        replace("\\", "\\\\")
            .replace("[", "\\[")
            .replace("]", "\\]")
            .replace(Regex("\\s+"), " ")
            .trim()
}
