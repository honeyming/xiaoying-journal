package com.xiaoying.journal

import android.content.ContentValues
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

interface YingRunStore {
    fun createSession(title: String, entryId: String): String

    fun openSession(
        requestedSessionId: String,
        title: String,
        entryId: String,
    ): String {
        val requested = requestedSessionId.trim()
        if (requested.isNotBlank() && hasSession(requested)) {
            return requested
        }
        return createSession(title, entryId)
    }

    fun startRun(
        sessionId: String,
        request: String,
        contextJson: String,
    ): String

    fun updateRunProgress(runId: String, provider: String, rounds: Int)

    fun finishRun(runId: String, status: String, resultJson: String)

    fun appendToolEvent(
        runId: String,
        toolName: String,
        effect: String,
        argsJson: String,
        resultJson: String,
    ): Long

    fun listSessions(): JSONArray

    fun listRuns(sessionId: String): JSONArray

    fun listSessionDetails(sessionId: String): JSONObject

    fun searchSessions(query: String, limit: Int): JSONArray

    fun listEvents(runId: String): JSONArray

    fun runEvidence(runId: String): JSONObject = JSONObject()

    fun sessionToolEvents(sessionId: String): JSONArray = JSONArray()

    fun recoveryState(sessionId: String): JSONObject = JSONObject()

    fun hasRun(runId: String): Boolean

    fun hasSession(sessionId: String): Boolean

    fun recentConversation(sessionId: String, limit: Int): JSONArray

    fun conversationSummary(sessionId: String): String = ""

    fun deleteSession(sessionId: String)

    fun deleteSessionsForEntry(entryId: String): Int = 0

    fun deleteAllSessions()

    fun markToolEventUndone(eventId: Long, resultJson: String) = Unit

    fun markToolEventApplied(eventId: Long, resultJson: String) = Unit

    fun markToolEventRejected(eventId: Long, resultJson: String) = Unit

    fun updateRunChangeSet(
        runId: String,
        changeSet: JSONObject,
    ) = Unit
}

class YingSessionStore(
    private val outbox: JournalOutbox,
) : YingRunStore {
    override fun createSession(title: String, entryId: String): String =
        insertSession(
            id = UUID.randomUUID().toString(),
            title = title,
            entryId = entryId,
        )

    override fun openSession(
        requestedSessionId: String,
        title: String,
        entryId: String,
    ): String {
        val requested = requestedSessionId.trim()
        if (requested.isNotBlank() && hasSession(requested)) {
            return requested
        }
        val id = requested.ifBlank { UUID.randomUUID().toString() }
        return insertSession(id, title, entryId)
    }

    private fun insertSession(
        id: String,
        title: String,
        entryId: String,
    ): String {
        val now = System.currentTimeMillis()
        outbox.writableDatabase.insertWithOnConflict(
            "ying_sessions",
            null,
            ContentValues().apply {
                put("id", id)
                put("title", title.trim().take(160).ifBlank { "Ying" })
                put("entry_id", entryId.trim())
                put("created_at", now)
                put("updated_at", now)
            },
            android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE,
        )
        return id
    }

    override fun startRun(
        sessionId: String,
        request: String,
        contextJson: String,
    ): String {
        require(sessionId.isNotBlank()) { "Ying session id is required" }
        require(request.isNotBlank()) { "Ying request is required" }
        JSONObject(contextJson)
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        outbox.writableDatabase.insertOrThrow(
            "ying_runs",
            null,
            ContentValues().apply {
                put("id", id)
                put("session_id", sessionId.trim())
                put("request", request.trim())
                put("context_json", contextJson)
                put("status", "running")
                put("result_json", "{}")
                put("provider", "")
                put("rounds", 0)
                put("created_at", now)
                put("updated_at", now)
            },
        )
        return id
    }

    override fun updateRunProgress(runId: String, provider: String, rounds: Int) {
        require(runId.isNotBlank()) { "Ying run id is required" }
        require(rounds in 0..YingProtocol.MAX_ROUNDS) {
            "Ying run rounds must be between 0 and ${YingProtocol.MAX_ROUNDS}"
        }
        outbox.writableDatabase.execSQL(
            """
            UPDATE ying_runs
            SET provider=?, rounds=?, updated_at=?
            WHERE id=?
            """.trimIndent(),
            arrayOf<Any?>(
                provider.trim(),
                rounds,
                System.currentTimeMillis(),
                runId,
            ),
        )
    }

    override fun finishRun(runId: String, status: String, resultJson: String) {
        require(runId.isNotBlank()) { "Ying run id is required" }
        require(status.isNotBlank()) { "Ying run status is required" }
        JSONObject(resultJson)
        val now = System.currentTimeMillis()
        outbox.writableDatabase.execSQL(
            """
            UPDATE ying_runs
            SET status=?, result_json=?, updated_at=?
            WHERE id=?
            """.trimIndent(),
            arrayOf<Any?>(status.trim(), resultJson, now, runId),
        )
        outbox.writableDatabase.execSQL(
            """
            UPDATE ying_sessions
            SET updated_at=?
            WHERE id=(SELECT session_id FROM ying_runs WHERE id=?)
            """.trimIndent(),
            arrayOf<Any?>(now, runId),
        )
        val sessionId = outbox.readableDatabase.rawQuery(
            "SELECT session_id FROM ying_runs WHERE id=?",
            arrayOf(runId),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else ""
        }
        if (sessionId.isNotBlank()) {
            refreshConversationSummary(sessionId)
        }
    }

    override fun appendToolEvent(
        runId: String,
        toolName: String,
        effect: String,
        argsJson: String,
        resultJson: String,
    ): Long {
        require(runId.isNotBlank()) { "Ying run id is required" }
        require(toolName.isNotBlank()) { "Ying tool name is required" }
        require(effect.isNotBlank()) { "Ying tool effect is required" }
        JSONObject(argsJson)
        JSONObject(resultJson)
        return outbox.writableDatabase.insertOrThrow(
            "ying_tool_events",
            null,
            ContentValues().apply {
                put("run_id", runId.trim())
                put("tool_name", toolName.trim())
                put("effect", effect.trim())
                put("args_json", argsJson)
                put("result_json", resultJson)
                put("created_at", System.currentTimeMillis())
            },
        )
    }

    override fun listSessions(): JSONArray {
        val result = JSONArray()
        outbox.readableDatabase.rawQuery(
            """
            SELECT id, title, entry_id, created_at, updated_at
            FROM ying_sessions
            ORDER BY updated_at DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.put(
                    JSONObject()
                        .put("id", cursor.getString(0))
                        .put("title", cursor.getString(1))
                        .put("entryId", cursor.getString(2))
                        .put("createdAt", cursor.getLong(3))
                        .put("updatedAt", cursor.getLong(4)),
                )
            }
        }
        return result
    }

    override fun listRuns(sessionId: String): JSONArray {
        require(sessionId.isNotBlank()) { "Ying session id is required" }
        val result = JSONArray()
        outbox.readableDatabase.rawQuery(
            """
            SELECT id, request, status, result_json, provider, rounds,
                   created_at, updated_at
            FROM ying_runs
            WHERE session_id=?
            ORDER BY created_at ASC
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.put(
                    JSONObject()
                        .put("id", cursor.getString(0))
                        .put(
                            "request",
                            YingRequestDisplay.sanitize(
                                cursor.getString(1),
                            ),
                        )
                        .put("status", cursor.getString(2))
                        .put("result", parseObject(cursor.getString(3)))
                        .put("provider", cursor.getString(4))
                        .put("rounds", cursor.getInt(5))
                        .put("createdAt", cursor.getLong(6))
                        .put("updatedAt", cursor.getLong(7)),
                )
            }
        }
        return result
    }

    override fun listSessionDetails(sessionId: String): JSONObject {
        if (sessionId.isBlank()) {
            return JSONObject().put("available", false)
        }
        val session = outbox.readableDatabase.rawQuery(
            """
            SELECT id, title, entry_id, created_at, updated_at,
                   summary, summary_turn_count, summary_updated_at
            FROM ying_sessions
            WHERE id=?
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            JSONObject()
                .put("id", cursor.getString(0))
                .put("title", cursor.getString(1))
                .put("entryId", cursor.getString(2))
                .put("createdAt", cursor.getLong(3))
                .put("updatedAt", cursor.getLong(4))
                .put("summary", cursor.getString(5))
                .put("summaryTurnCount", cursor.getInt(6))
                .put("summaryUpdatedAt", cursor.getLong(7))
        } ?: return JSONObject().put("available", false)
        val runs = listRuns(sessionId)
        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            run.put("events", listEvents(run.optString("id")))
        }
        return JSONObject()
            .put("available", true)
            .put("session", session)
            .put("runs", runs)
    }

    override fun searchSessions(query: String, limit: Int): JSONArray {
        val clean = query.trim()
        require(clean.isNotBlank()) { "Ying search query is required." }
        require(clean.length <= 200) {
            "Ying search query is too long."
        }
        val escaped = clean
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        val pattern = "%$escaped%"
        val result = JSONArray()
        val seen = mutableSetOf<String>()
        outbox.readableDatabase.rawQuery(
            """
            SELECT s.id, s.title, s.updated_at,
                   r.id, r.request, r.result_json, r.provider, r.status,
                   s.summary
            FROM ying_sessions s
            JOIN ying_runs r ON r.session_id=s.id
            WHERE (
                s.title LIKE ? ESCAPE '\'
                OR s.summary LIKE ? ESCAPE '\'
                OR r.request LIKE ? ESCAPE '\'
                OR r.result_json LIKE ? ESCAPE '\'
            )
            AND r.status NOT IN (
                'running', 'blocked', 'error', 'cancelled'
            )
            ORDER BY s.updated_at DESC, r.created_at DESC
            LIMIT 300
            """.trimIndent(),
            arrayOf(pattern, pattern, pattern, pattern),
        ).use { cursor ->
            while (
                cursor.moveToNext() &&
                result.length() < limit.coerceIn(1, 50)
            ) {
                val sessionId = cursor.getString(0)
                if (!seen.add(sessionId)) continue
                val request = cursor.getString(4)
                val displayRequest = YingRequestDisplay.sanitize(request)
                val parsed = parseObject(cursor.getString(5))
                val response = parsed.optString("message")
                val summary = cursor.getString(8).orEmpty()
                result.put(
                    JSONObject()
                        .put("sessionId", sessionId)
                        .put("title", cursor.getString(1))
                        .put("updatedAt", cursor.getLong(2))
                        .put("runId", cursor.getString(3))
                        .put("request", displayRequest.take(2_000))
                        .put("response", response.take(2_000))
                        .put("provider", cursor.getString(6))
                        .put("status", cursor.getString(7))
                        .put("summary", summary.take(6_000))
                        .put(
                            "snippet",
                            YingSessionSearch.snippet(
                                clean,
                                listOf(summary, displayRequest, response)
                                    .filter(String::isNotBlank)
                                    .joinToString("\n"),
                            ),
                        ),
                )
            }
        }
        return result
    }

    override fun listEvents(runId: String): JSONArray {
        require(runId.isNotBlank()) { "Ying run id is required" }
        val result = JSONArray()
        outbox.readableDatabase.rawQuery(
            """
            SELECT id, tool_name, effect, args_json, result_json, created_at
            FROM ying_tool_events
            WHERE run_id=?
            ORDER BY id
            """.trimIndent(),
            arrayOf(runId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.put(
                    JSONObject()
                        .put("id", cursor.getLong(0))
                        .put("tool", cursor.getString(1))
                        .put("effect", cursor.getString(2))
                        .put("arguments", JSONObject(cursor.getString(3)))
                        .put("result", JSONObject(cursor.getString(4)))
                        .put("createdAt", cursor.getLong(5)),
                )
            }
        }
        return result
    }

    override fun runEvidence(runId: String): JSONObject {
        if (runId.isBlank()) return JSONObject()
        var result = JSONObject()
        outbox.readableDatabase.rawQuery(
            """
            SELECT session_id, request, result_json, status
            FROM ying_runs
            WHERE id=?
            """.trimIndent(),
            arrayOf(runId),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val stored = parseObject(cursor.getString(2))
                result = JSONObject()
                    .put("sessionId", cursor.getString(0))
                    .put(
                        "request",
                        YingRequestDisplay.sanitize(
                            cursor.getString(1),
                        ),
                    )
                    .put("response", stored.optString("message"))
                    .put("status", cursor.getString(3))
            }
        }
        if (result.length() == 0) return result
        return result.put("events", listEvents(runId))
    }

    override fun sessionToolEvents(sessionId: String): JSONArray =
        toolEventsForSession(sessionId, MAX_SEARCHABLE_TOOL_EVENTS)

    override fun recoveryState(sessionId: String): JSONObject {
        if (sessionId.isBlank()) return JSONObject()
        var goal = ""
        var answer = ""
        outbox.readableDatabase.rawQuery(
            """
            SELECT request, result_json
            FROM ying_runs
            WHERE session_id=? AND status NOT IN (
                'running', 'blocked', 'error', 'cancelled'
            )
            ORDER BY created_at DESC, rowid DESC
            LIMIT 1
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                goal = YingRequestDisplay.sanitize(
                    cursor.getString(0),
                )
                answer = parseObject(cursor.getString(1))
                    .optString("message")
            }
        }
        val events = toolEventsForSession(
            sessionId,
            MAX_RECOVERY_TOOL_EVENTS,
        )
        if (goal.isBlank() && answer.isBlank() && events.length() == 0) {
            return JSONObject()
        }
        return YingRecoveryState.build(
            goal = goal,
            lastAnswer = answer,
            events = events,
        )
    }

    private fun toolEventsForSession(
        sessionId: String,
        limit: Int,
    ): JSONArray {
        if (sessionId.isBlank()) return JSONArray()
        val result = JSONArray()
        val cap = limit.coerceIn(1, MAX_SEARCHABLE_TOOL_EVENTS)
        outbox.readableDatabase.rawQuery(
            """
            SELECT id, run_id, tool_name, effect, args_json, result_json,
                   created_at
            FROM (
                SELECT e.id, e.run_id, e.tool_name, e.effect, e.args_json,
                       e.result_json, e.created_at
                FROM ying_tool_events e
                JOIN ying_runs r ON r.id=e.run_id
                WHERE r.session_id=?
                ORDER BY e.id DESC
                LIMIT $cap
            )
            ORDER BY id ASC
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.put(
                    JSONObject()
                        .put("id", cursor.getLong(0))
                        .put("runId", cursor.getString(1))
                        .put("tool", cursor.getString(2))
                        .put("effect", cursor.getString(3))
                        .put(
                            "arguments",
                            parseObject(cursor.getString(4)),
                        )
                        .put(
                            "result",
                            parseObject(cursor.getString(5)),
                        )
                        .put("createdAt", cursor.getLong(6)),
                )
            }
        }
        return result
    }

    override fun hasRun(runId: String): Boolean {
        if (runId.isBlank()) return false
        return outbox.readableDatabase.rawQuery(
            "SELECT 1 FROM ying_runs WHERE id=?",
            arrayOf(runId),
        ).use { cursor ->
            cursor.moveToFirst()
        }
    }

    override fun hasSession(sessionId: String): Boolean {
        if (sessionId.isBlank()) return false
        return outbox.readableDatabase.rawQuery(
            "SELECT 1 FROM ying_sessions WHERE id=?",
            arrayOf(sessionId),
        ).use { cursor ->
            cursor.moveToFirst()
        }
    }

    override fun recentConversation(
        sessionId: String,
        limit: Int,
    ): JSONArray {
        if (sessionId.isBlank()) return JSONArray()
        val count = limit.coerceIn(1, 20)
        val runs = mutableListOf<JSONObject>()
        outbox.readableDatabase.rawQuery(
            """
            SELECT request, result_json
            FROM ying_runs
            WHERE session_id=? AND status NOT IN (
                'running', 'blocked', 'error', 'cancelled'
            )
            ORDER BY created_at DESC, rowid DESC
            LIMIT $count
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                runs += JSONObject()
                    .put(
                        "request",
                        YingRequestDisplay.sanitize(
                            cursor.getString(0),
                        ),
                    )
                    .put("result", parseObject(cursor.getString(1)))
            }
        }
        val messages = JSONArray()
        runs.asReversed().forEach { run ->
            val request = run.optString("request").trim()
            val result = run.optJSONObject("result") ?: JSONObject()
            val response = result.optString("message").trim()
            if (request.isNotBlank()) {
                messages.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", request.take(2_000)),
                )
            }
            if (response.isNotBlank()) {
                messages.put(
                    JSONObject()
                        .put("role", "assistant")
                        .put("content", response.take(2_000)),
                )
            }
        }
        return messages
    }

    override fun conversationSummary(sessionId: String): String {
        if (sessionId.isBlank()) return ""
        return outbox.readableDatabase.rawQuery(
            "SELECT summary FROM ying_sessions WHERE id=?",
            arrayOf(sessionId),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0).trim()
            } else {
                ""
            }
        }
    }

    fun recallAudit(limit: Int = 6): JSONArray {
        val result = JSONArray()
        val max = limit.coerceIn(1, 20)
        outbox.readableDatabase.rawQuery(
            """
            SELECT id, session_id, request, context_json, created_at,
                   status
            FROM ying_runs
            WHERE status NOT IN (
                'running', 'blocked', 'error', 'cancelled'
            )
            ORDER BY created_at DESC
            LIMIT 24
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext() && result.length() < max) {
                val context = parseObject(cursor.getString(3))
                val journal = context
                    .optJSONArray("citations")
                    ?.length()
                    ?: 0
                val memories = context
                    .optJSONObject("personalContext")
                    ?.optJSONObject("memories")
                    ?.optJSONArray("citations")
                    ?.length()
                    ?: 0
                val localKnowledge = context
                    .optJSONObject("knowledgeContext")
                    ?.optJSONArray("citations")
                    ?.length()
                    ?: 0
                val imaContext = context.optJSONObject("imaContext")
                val ima = imaContext
                    ?.optJSONArray("citations")
                    ?.length()
                    ?: 0
                val total = journal + memories + localKnowledge + ima
                if (total <= 0) continue
                result.put(
                    JSONObject()
                        .put("runId", cursor.getString(0))
                        .put("sessionId", cursor.getString(1))
                        .put(
                            "request",
                            YingRequestDisplay.sanitize(
                                cursor.getString(2),
                            ).take(300),
                        )
                        .put(
                            "retrievalQuery",
                            context.optString("retrievalQuery")
                                .take(400),
                        )
                        .put("createdAt", cursor.getLong(4))
                        .put("status", cursor.getString(5))
                        .put("journalCount", journal)
                        .put("memoryCount", memories)
                        .put("localKnowledgeCount", localKnowledge)
                        .put("imaCount", ima)
                        .put("total", total)
                        .put(
                            "imaKnowledgeBases",
                            imaContext?.optJSONArray("knowledgeBases")
                                ?: JSONArray(),
                        ),
                )
            }
        }
        return result
    }

    private fun refreshConversationSummary(sessionId: String) {
        val turns = mutableListOf<YingConversationRollup.Turn>()
        outbox.readableDatabase.rawQuery(
            """
            SELECT request, result_json
            FROM ying_runs
            WHERE session_id=? AND status NOT IN (
                'running', 'blocked', 'error', 'cancelled'
            )
            ORDER BY created_at ASC, rowid ASC
            """.trimIndent(),
            arrayOf(sessionId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val result = parseObject(cursor.getString(1))
                turns += YingConversationRollup.Turn(
                    request = YingRequestDisplay.sanitize(
                        cursor.getString(0),
                    ),
                    response = result.optString("message"),
                )
            }
        }
        val recent = YingConversationRollup.RECENT_TURNS
        val older = if (turns.size > recent) {
            turns.dropLast(recent)
        } else {
            emptyList()
        }
        val summary = YingConversationRollup.summarize(older)
        outbox.writableDatabase.execSQL(
            """
            UPDATE ying_sessions
            SET summary=?, summary_turn_count=?, summary_updated_at=?
            WHERE id=?
            """.trimIndent(),
            arrayOf<Any?>(
                summary,
                older.size,
                if (summary.isBlank()) 0L else System.currentTimeMillis(),
                sessionId,
            ),
        )
    }

    override fun deleteSession(sessionId: String) {
        if (sessionId.isBlank()) return
        val database = outbox.writableDatabase
        database.beginTransaction()
        try {
            database.execSQL(
                """
                DELETE FROM ying_tool_events
                WHERE run_id IN (
                    SELECT id FROM ying_runs WHERE session_id=?
                )
                """.trimIndent(),
                arrayOf(sessionId),
            )
            database.delete(
                "ying_runs",
                "session_id=?",
                arrayOf(sessionId),
            )
            database.delete(
                "ying_sessions",
                "id=?",
                arrayOf(sessionId),
            )
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    override fun deleteSessionsForEntry(entryId: String): Int {
        val cleanId = entryId.trim()
        if (cleanId.isBlank()) return 0
        val sessionIds = buildList {
            outbox.readableDatabase.query(
                "ying_sessions",
                arrayOf("id"),
                "entry_id=?",
                arrayOf(cleanId),
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    add(cursor.getString(0))
                }
            }
        }
        sessionIds.forEach(::deleteSession)
        return sessionIds.size
    }

    override fun deleteAllSessions() {
        val database = outbox.writableDatabase
        database.beginTransaction()
        try {
            database.delete("ying_tool_events", null, null)
            database.delete("ying_runs", null, null)
            database.delete("ying_sessions", null, null)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    override fun markToolEventUndone(eventId: Long, resultJson: String) {
        require(eventId > 0) { "Ying tool event id is required" }
        JSONObject(resultJson)
        outbox.writableDatabase.execSQL(
            "UPDATE ying_tool_events SET result_json=? WHERE id=?",
            arrayOf<Any?>(resultJson, eventId),
        )
    }

    override fun markToolEventApplied(eventId: Long, resultJson: String) {
        require(eventId > 0) { "Ying tool event id is required" }
        JSONObject(resultJson)
        outbox.writableDatabase.execSQL(
            "UPDATE ying_tool_events SET result_json=? WHERE id=?",
            arrayOf<Any?>(resultJson, eventId),
        )
    }

    override fun markToolEventRejected(eventId: Long, resultJson: String) {
        require(eventId > 0) { "Ying tool event id is required" }
        JSONObject(resultJson)
        outbox.writableDatabase.execSQL(
            "UPDATE ying_tool_events SET result_json=? WHERE id=?",
            arrayOf<Any?>(resultJson, eventId),
        )
    }

    override fun updateRunChangeSet(
        runId: String,
        changeSet: JSONObject,
    ) {
        require(runId.isNotBlank()) { "Ying run id is required" }
        val database = outbox.writableDatabase
        val stored = database.rawQuery(
            "SELECT result_json FROM ying_runs WHERE id=?",
            arrayOf(runId),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: return
        val root = parseObject(stored)
        val result = root.optJSONObject("result") ?: JSONObject()
        result.put("changeSet", JSONObject(changeSet.toString()))
        root.put("result", result)
        database.execSQL(
            "UPDATE ying_runs SET result_json=?, updated_at=? WHERE id=?",
            arrayOf<Any?>(
                root.toString(),
                System.currentTimeMillis(),
                runId,
            ),
        )
    }

    private fun parseObject(value: String): JSONObject =
        runCatching { JSONObject(value) }.getOrElse { JSONObject() }

    companion object {
        private const val MAX_SEARCHABLE_TOOL_EVENTS = 40
        private const val MAX_RECOVERY_TOOL_EVENTS = 8
    }
}
