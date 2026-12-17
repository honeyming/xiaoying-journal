package com.xiaoying.journal

import java.io.File
import java.net.URLConnection
import org.json.JSONObject

class YingDocumentIngestor(
    private val workspace: YingWorkspaceStore,
    private val knowledge: YingKnowledgeStore,
    private val ocrExtractor:
        (File, String) -> JournalExtractedAttachmentText =
        JournalSearchTextExtractor()::extract,
    private val extractor: YingDocumentExtractor =
        YingDocumentExtractor(ocrExtractor = ocrExtractor),
) {
    fun ingest(
        path: String,
        mimeType: String = "",
        collectionId: String = YingKnowledgeStore.DEFAULT_COLLECTION_ID,
    ): JSONObject {
        val file = workspace.canonicalFile(path)
        require(file.isFile) { "Workspace source is unavailable." }
        val mime = mimeType.trim().ifBlank {
            URLConnection.guessContentTypeFromName(file.name)
                ?: "application/octet-stream"
        }
        val extracted = extractor.extract(file, mime)
        return knowledge.ingest(
            title = file.name,
            path = path,
            mimeType = mime,
            text = extracted.text,
            collectionId = collectionId,
        ).put(
            "extraction",
            extracted.toJson().put("text", ""),
        )
    }
}
