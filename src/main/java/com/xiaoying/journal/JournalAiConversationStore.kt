package com.xiaoying.journal

import java.io.File
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

data class JournalAiConversationMessage(
    val role: String,
    val content: String,
    val timestamp: String,
)

data class JournalAiConversationCitation(
    val entryId: String,
    val date: String,
    val excerpt: String,
)

data class JournalAiConversation(
    val id: String,
    val source: String,
    val externalConversationId: String,
    val title: String,
    val participants: List<String>,
    val occurredAt: String,
    val importedAt: String,
    val updatedAt: String,
    val summary: String,
    val messages: List<JournalAiConversationMessage>,
    val citations: List<JournalAiConversationCitation>,
    val clientId: String,
    val clientName: String,
) {
    fun summaryJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("source", source)
        .put("externalConversationId", externalConversationId)
        .put("title", title)
        .put("participants", JSONArray(participants))
        .put("occurredAt", occurredAt)
        .put("importedAt", importedAt)
        .put("updatedAt", updatedAt)
        .put("summary", summary)
        .put("messageCount", messages.size)
        .put("citationCount", citations.size)

    fun detailJson(): JSONObject = summaryJson()
        .put(
            "messages",
            JSONArray().apply {
                messages.forEach { message ->
                    put(
                        JSONObject()
                            .put("role", message.role)
                            .put("content", message.content)
                            .put("timestamp", message.timestamp),
                    )
                }
            },
        )
        .put(
            "citations",
            JSONArray().apply {
                citations.forEach { citation ->
                    put(
                        JSONObject()
                            .put("entryId", citation.entryId)
                            .put("date", citation.date)
                            .put("excerpt", citation.excerpt),
                    )
                }
            },
        )
        .put("clientId", clientId)
        .put("clientName", clientName)
}

data class JournalAiConversationSummary(
    val id: String,
    val source: String,
    val externalConversationId: String,
    val title: String,
    val participants: List<String>,
    val occurredAt: String,
    val importedAt: String,
    val updatedAt: String,
    val summary: String,
    val messageCount: Int,
    val citationCount: Int,
)

class JournalAiConversationStore(
    private val file: File,
    private val clock: () -> Instant = Instant::now,
) {
    private val lock = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    fun save(
        source: String,
        externalConversationId: String,
        title: String,
        participants: List<String>,
        occurredAt: String,
        summary: String,
        messages: List<JournalAiConversationMessage>,
        citations: List<JournalAiConversationCitation>,
        clientId: String,
        clientName: String,
    ): JournalAiConversation = synchronized(lock) {
        val cleanSource = source.trim().take(80)
        require(cleanSource.isNotBlank()) { "Conversation source is required." }
        val cleanExternalId = externalConversationId.trim().take(200)
        val cleanMessages = boundedMessages(messages)
        require(cleanMessages.isNotEmpty()) {
            "At least one conversation message is required."
        }
        val cleanCitations = citations
            .distinctBy { it.entryId }
            .take(MAX_CITATIONS)
            .map {
                it.copy(
                    entryId = it.entryId.trim().take(160),
                    date = it.date.trim().take(40),
                    excerpt = it.excerpt.trim().replace(Regex("\\s+"), " ")
                        .take(480),
                )
            }
            .filter { it.entryId.isNotBlank() }
        val items = read()
        val existing = if (cleanExternalId.isBlank()) {
            null
        } else {
            items.firstOrNull {
                it.optString("source").equals(
                    cleanSource,
                    ignoreCase = true,
                ) &&
                    it.optString("clientId") == clientId.trim() &&
                    it.optString("externalConversationId") ==
                    cleanExternalId
            }
        }
        val now = clock().toString()
        val conversation = JournalAiConversation(
            id = existing?.optString("id")
                ?.takeIf(String::isNotBlank)
                ?: UUID.randomUUID().toString(),
            source = cleanSource,
            externalConversationId = cleanExternalId,
            title = title.trim().take(160)
                .ifBlank { "External AI conversation" },
            participants = participants
                .map { it.trim().take(80) }
                .filter(String::isNotBlank)
                .distinct()
                .take(MAX_PARTICIPANTS),
            occurredAt = normalizeTime(occurredAt, now),
            importedAt = existing?.optString("importedAt")
                ?.takeIf(String::isNotBlank)
                ?: now,
            updatedAt = now,
            summary = summary.trim().take(MAX_SUMMARY_CHARS),
            messages = cleanMessages,
            citations = cleanCitations,
            clientId = clientId.trim().take(160),
            clientName = clientName.trim().take(80),
        )
        val next = items
            .filterNot { it.optString("id") == conversation.id }
            .plus(conversation.toJson())
            .sortedByDescending { it.optString("updatedAt") }
            .take(MAX_CONVERSATIONS)
        write(next)
        conversation
    }

    fun list(limit: Int = 100): List<JournalAiConversationSummary> =
        synchronized(lock) {
            read()
                .mapNotNull(::toConversation)
                .sortedByDescending { it.updatedAt }
                .take(limit.coerceIn(1, MAX_CONVERSATIONS))
                .map {
                    JournalAiConversationSummary(
                        id = it.id,
                        source = it.source,
                        externalConversationId =
                            it.externalConversationId,
                        title = it.title,
                        participants = it.participants,
                        occurredAt = it.occurredAt,
                        importedAt = it.importedAt,
                        updatedAt = it.updatedAt,
                        summary = it.summary,
                        messageCount = it.messages.size,
                        citationCount = it.citations.size,
                    )
                }
        }

    fun get(id: String): JournalAiConversation? = synchronized(lock) {
        read()
            .firstOrNull { it.optString("id") == id.trim() }
            ?.let(::toConversation)
    }

    fun remove(id: String): Boolean = synchronized(lock) {
        val items = read()
        val remaining = items.filterNot {
            it.optString("id") == id.trim()
        }
        if (remaining.size == items.size) return false
        write(remaining)
        true
    }

    fun mergeFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = read()
            val keys = current.map(::conversationKey).toSet()
            val additions = read(source).filter {
                conversationKey(it) !in keys
            }
            if (additions.isNotEmpty()) {
                write(
                    (current + additions)
                        .distinctBy(::conversationKey)
                        .sortedByDescending {
                            it.optString("updatedAt")
                        }
                        .take(MAX_CONVERSATIONS),
                )
            }
        }
    }

    private fun JournalAiConversation.toJson(): JSONObject = detailJson()

    private fun toConversation(
        item: JSONObject,
    ): JournalAiConversation? {
        val id = item.optString("id").trim()
        val source = item.optString("source").trim()
        if (id.isBlank() || source.isBlank()) return null
        val participants = stringList(item.optJSONArray("participants"))
        val messages = JSONArray()
        item.optJSONArray("messages")?.let { sourceMessages ->
            for (index in 0 until sourceMessages.length()) {
                sourceMessages.optJSONObject(index)?.let(messages::put)
            }
        }
        val citations = JSONArray()
        item.optJSONArray("citations")?.let { sourceCitations ->
            for (index in 0 until sourceCitations.length()) {
                sourceCitations.optJSONObject(index)?.let(citations::put)
            }
        }
        return JournalAiConversation(
            id = id,
            source = source,
            externalConversationId = item.optString(
                "externalConversationId",
            ),
            title = item.optString("title")
                .ifBlank { "External AI conversation" },
            participants = participants,
            occurredAt = item.optString("occurredAt"),
            importedAt = item.optString("importedAt"),
            updatedAt = item.optString("updatedAt"),
            summary = item.optString("summary").take(MAX_SUMMARY_CHARS),
            messages = messagesJsonToMessages(messages),
            citations = citationsJsonToCitations(citations),
            clientId = item.optString("clientId"),
            clientName = item.optString("clientName"),
        )
    }

    private fun boundedMessages(
        source: List<JournalAiConversationMessage>,
    ): List<JournalAiConversationMessage> {
        var remaining = MAX_TOTAL_MESSAGE_CHARS
        return buildList {
            source.take(MAX_MESSAGES).forEach { raw ->
                if (remaining <= 0) return@forEach
                val content = raw.content.trim()
                    .take(minOf(MAX_MESSAGE_CHARS, remaining))
                if (content.isBlank()) return@forEach
                remaining -= content.length
                add(
                    raw.copy(
                        role = raw.role.trim().lowercase().take(32)
                            .ifBlank { "unknown" },
                        content = content,
                        timestamp = raw.timestamp.trim().take(80),
                    ),
                )
            }
        }
    }

    private fun messagesJsonToMessages(
        source: JSONArray,
    ): List<JournalAiConversationMessage> = buildList {
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            val content = item.optString("content")
            if (content.isBlank()) continue
            add(
                JournalAiConversationMessage(
                    role = item.optString("role").ifBlank { "unknown" },
                    content = content,
                    timestamp = item.optString("timestamp"),
                ),
            )
        }
    }

    private fun citationsJsonToCitations(
        source: JSONArray,
    ): List<JournalAiConversationCitation> = buildList {
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            val entryId = item.optString("entryId").trim()
            if (entryId.isBlank()) continue
            add(
                JournalAiConversationCitation(
                    entryId = entryId,
                    date = item.optString("date"),
                    excerpt = item.optString("excerpt"),
                ),
            )
        }
    }

    private fun normalizeTime(value: String, fallback: String): String =
        runCatching { Instant.parse(value.trim()).toString() }
            .getOrDefault(fallback)

    private fun read(): List<JSONObject> = read(file)

    private fun read(source: File): List<JSONObject> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(source.readText(Charsets.UTF_8))
            val items = root.optJSONArray("conversations") ?: JSONArray()
            buildList {
                for (index in 0 until items.length()) {
                    items.optJSONObject(index)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<JSONObject>) {
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("version", 1)
            .put(
                "conversations",
                JSONArray().apply { items.forEach { put(it) } },
            )
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(root.toString(), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temporary.delete()
        }
    }

    private fun conversationKey(item: JSONObject): String {
        val external = item.optString("externalConversationId").trim()
        return if (external.isBlank()) {
            "id:${item.optString("id")}"
        } else {
            "external:${item.optString("clientId")}:" +
                "${item.optString("source").lowercase()}:$external"
        }
    }

    private fun stringList(source: JSONArray?): List<String> {
        if (source == null) return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optString(index)
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    companion object {
        private const val MAX_CONVERSATIONS = 100
        private const val MAX_MESSAGES = 200
        private const val MAX_MESSAGE_CHARS = 12_000
        private const val MAX_TOTAL_MESSAGE_CHARS = 160_000
        private const val MAX_SUMMARY_CHARS = 20_000
        private const val MAX_PARTICIPANTS = 20
        private const val MAX_CITATIONS = 30
        private val locks = ConcurrentHashMap<String, Any>()
    }
}
