package com.xiaoying.journal

import org.json.JSONObject

object JournalEditingSessionRegistry {
    private val lock = Any()
    private var sequence = 0L
    private var active: Session? = null

    private data class Session(
        val token: String,
        val surface: String,
        val entryId: String,
        val clientEntryId: String,
        val draftId: String,
        val revision: String,
    )

    fun begin(payloadJson: String): JSONObject = runCatching {
        begin(JSONObject(payloadJson))
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("error", "Editing session payload is invalid.")
    }

    fun begin(payload: JSONObject): JSONObject {
        val surface = payload.optString("surface")
            .trim()
            .takeIf { it in ALLOWED_SURFACES }
            ?: "editor-v2"
        val entryId = payload.optString("entryId").trim()
        val clientEntryId = payload.optString("clientEntryId").trim()
        val draftId = payload.optString("draftId").trim()
        if (
            entryId.isBlank() &&
            clientEntryId.isBlank() &&
            draftId.isBlank()
        ) {
            return JSONObject()
                .put("ok", false)
                .put("error", "Editing session target is missing.")
        }
        val token = synchronized(lock) {
            sequence += 1
            val next = "native-edit-${System.currentTimeMillis()}-$sequence"
            active = Session(
                token = next,
                surface = surface,
                entryId = entryId,
                clientEntryId = clientEntryId,
                draftId = draftId,
                revision = payload.optString("revision").trim(),
            )
            next
        }
        return JSONObject()
            .put("ok", true)
            .put("token", token)
    }

    fun end(token: String): Boolean = synchronized(lock) {
        if (active?.token != token.trim()) return@synchronized false
        active = null
        true
    }

    fun blocksEntry(entryId: String, clientEntryId: String): Boolean =
        synchronized(lock) {
            val session = active ?: return@synchronized false
            val targetEntry = entryId.trim()
            val targetClient = clientEntryId.trim()
            (
                targetEntry.isNotBlank() &&
                    session.entryId.isNotBlank() &&
                    targetEntry == session.entryId
                ) ||
                (
                    targetClient.isNotBlank() &&
                        session.clientEntryId.isNotBlank() &&
                        targetClient == session.clientEntryId
                    )
        }

    internal fun current(): JSONObject? = synchronized(lock) {
        val session = active ?: return@synchronized null
        JSONObject()
            .put("token", session.token)
            .put("surface", session.surface)
            .put("entryId", session.entryId)
            .put("clientEntryId", session.clientEntryId)
            .put("draftId", session.draftId)
            .put("revision", session.revision)
    }

    internal fun resetForTests() {
        synchronized(lock) {
            active = null
            sequence = 0L
        }
    }

    private val ALLOWED_SURFACES = setOf(
        "editor-v2",
        "mixed-editor",
        "note-canvas",
    )
}
