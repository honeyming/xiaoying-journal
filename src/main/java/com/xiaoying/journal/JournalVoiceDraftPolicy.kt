package com.xiaoying.journal

object JournalVoiceDraftPolicy {
    fun updated(
        existing: List<OutboxFile>,
        incoming: OutboxFile,
        replaceExistingVoice: Boolean,
    ): List<OutboxFile> =
        if (replaceExistingVoice) {
            listOf(incoming) + existing.filterNot {
                it.mimeType.startsWith("audio/")
            }
        } else {
            existing.filterNot { it.path == incoming.path } + incoming
        }
}
