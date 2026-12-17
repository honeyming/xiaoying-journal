package com.xiaoying.journal

import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class YingImaCredentials(
    val clientId: String,
    val apiKey: String,
)

class YingImaCredentialStore(
    root: File,
    private val cipher: YingSecretCipher = YingIdentitySecretCipher,
) {
    private val directory = File(root, "ima").apply { mkdirs() }
    private val file = File(directory, "credentials.json")
    private val selectionFile = File(
        directory,
        "knowledge-selection.json",
    )
    private val lock = Any()

    fun save(clientId: String, apiKey: String): JSONObject {
        val cleanId = clientId.trim()
        val cleanKey = apiKey.trim()
        require(cleanId.isNotBlank()) { "IMA Client ID is required." }
        require(cleanKey.isNotBlank()) { "IMA API Key is required." }
        require(cleanId.length <= 256 && cleanKey.length <= 4_096) {
            "IMA credentials are too long."
        }
        synchronized(lock) {
            val payload = JSONObject()
                .put("clientId", cleanId)
                .put("apiKey", cleanKey)
            val encrypted = ENCRYPTED_PREFIX + cipher.encrypt(
                payload.toString(),
            )
            file.writeText(
                JSONObject()
                    .put("payload", encrypted)
                    .put("updatedAt", System.currentTimeMillis())
                    .toString(),
            )
        }
        return status()
    }

    fun load(): YingImaCredentials? = synchronized(lock) {
        if (!file.isFile) return null
        runCatching {
            val stored = JSONObject(file.readText()).optString("payload")
            if (!stored.startsWith(ENCRYPTED_PREFIX)) return null
            val payload = JSONObject(
                cipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX)),
            )
            val clientId = payload.optString("clientId").trim()
            val apiKey = payload.optString("apiKey").trim()
            if (clientId.isBlank() || apiKey.isBlank()) {
                null
            } else {
                YingImaCredentials(clientId, apiKey)
            }
        }.getOrNull()
    }

    fun status(): JSONObject {
        val configured = load() != null
        return JSONObject()
            .put("configured", configured)
            .put("skillVersion", SKILL_VERSION)
            .put("knowledgeSelection", knowledgeSelection())
    }

    fun clear() {
        synchronized(lock) {
            file.delete()
        }
    }

    fun knowledgeSelection(): JSONArray = synchronized(lock) {
        readKnowledgeSelection()
    }

    fun saveKnowledgeSelection(items: JSONArray): JSONArray =
        synchronized(lock) {
            val selected = JSONArray()
            val seen = mutableSetOf<String>()
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optString("id")
                    .ifBlank { item.optString("knowledgeBaseId") }
                    .trim()
                    .take(160)
                val name = item.optString("name")
                    .ifBlank { item.optString("knowledgeBase") }
                    .trim()
                    .take(160)
                if (
                    id.isBlank() ||
                    name.isBlank() ||
                    !seen.add(id) ||
                    selected.length() >= MAX_SELECTED_KNOWLEDGE_BASES
                ) {
                    continue
                }
                selected.put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name),
                )
            }
            val temporary = File(
                selectionFile.parentFile,
                selectionFile.name + ".tmp",
            )
            temporary.writeText(selected.toString())
            if (!temporary.renameTo(selectionFile)) {
                selectionFile.writeText(selected.toString())
                temporary.delete()
            }
            JSONArray(selected.toString())
        }

    private fun readKnowledgeSelection(): JSONArray {
        if (!selectionFile.isFile) return JSONArray()
        val result = JSONArray()
        runCatching {
            val stored = JSONArray(selectionFile.readText())
            val seen = mutableSetOf<String>()
            for (index in 0 until stored.length()) {
                val item = stored.optJSONObject(index) ?: continue
                val id = item.optString("id").trim().take(160)
                val name = item.optString("name").trim().take(160)
                if (
                    id.isBlank() ||
                    name.isBlank() ||
                    !seen.add(id) ||
                    result.length() >= MAX_SELECTED_KNOWLEDGE_BASES
                ) {
                    continue
                }
                result.put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name),
                )
            }
        }
        return result
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "enc:"
        private const val MAX_SELECTED_KNOWLEDGE_BASES = 6
        const val SKILL_VERSION = "1.1.10"
    }
}

fun interface YingImaTransport {
    fun post(
        path: String,
        body: JSONObject,
        credentials: YingImaCredentials,
    ): JSONObject

    fun postQuick(
        path: String,
        body: JSONObject,
        credentials: YingImaCredentials,
    ): JSONObject = post(path, body, credentials)
}

class OkHttpYingImaTransport(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build(),
) : YingImaTransport {
    override fun post(
        path: String,
        body: JSONObject,
        credentials: YingImaCredentials,
    ): JSONObject = postWithClient(http, path, body, credentials)

    override fun postQuick(
        path: String,
        body: JSONObject,
        credentials: YingImaCredentials,
    ): JSONObject = postWithClient(
        http.newBuilder()
            .callTimeout(QUICK_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build(),
        path,
        body,
        credentials,
    )

    private fun postWithClient(
        client: OkHttpClient,
        path: String,
        body: JSONObject,
        credentials: YingImaCredentials,
    ): JSONObject {
        require(path.matches(Regex("[a-z0-9_/]+"))) {
            "IMA API path is invalid."
        }
        val request = Request.Builder()
            .url("https://ima.qq.com/$path")
            .post(body.toString().toRequestBody(JSON))
            .header("ima-openapi-clientid", credentials.clientId)
            .header("ima-openapi-apikey", credentials.apiKey)
            .header(
                "ima-openapi-ctx",
                "skill_version=${YingImaCredentialStore.SKILL_VERSION}",
            )
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            require(text.length <= 2_000_000) {
                "IMA response is too large."
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful) {
                val message = json?.optString("msg").orEmpty()
                    .ifBlank { text.take(300) }
                throw IllegalStateException(
                    "IMA request failed with HTTP ${response.code}" +
                        (if (message.isBlank()) "" else ": $message"),
                )
            }
            val parsed = json ?: run {
                throw IllegalStateException("IMA returned invalid JSON.")
            }
            val code = parsed.optInt("code", -1)
            if (code != 0) {
                throw IllegalStateException(
                    "IMA ${parsed.optString("msg").ifBlank { "request failed" }}" +
                        " (${code})",
                )
            }
            return parsed
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val QUICK_CALL_TIMEOUT_MS = 3_500L
    }
}

class YingImaClient(
    private val credentials: YingImaCredentialStore,
    private val transport: YingImaTransport = OkHttpYingImaTransport(),
) {
    fun status(): JSONObject = credentials.status()

    fun knowledgeSelection(): JSONArray = credentials.knowledgeSelection()

    fun saveKnowledgeSelection(items: JSONArray): JSONObject =
        JSONObject().put(
            "knowledgeSelection",
            credentials.saveKnowledgeSelection(items),
        )

    fun testConnection(): JSONObject {
        val response = call(
            "openapi/note/v1/list_notebook",
            JSONObject()
                .put("cursor", "0")
                .put("limit", 1),
        )
        val folders = response.optJSONObject("data")
            ?.optJSONArray("note_folder_infos")
            ?: JSONArray()
        return JSONObject()
            .put("configured", true)
            .put("connected", true)
            .put("hasNotebooks", folders.length() > 0)
            .put("skillVersion", YingImaCredentialStore.SKILL_VERSION)
    }

    fun listKnowledgeBases(): JSONObject {
        val response = call(
            "openapi/wiki/v1/search_knowledge_base",
            JSONObject()
                .put("query", "")
                .put("cursor", "")
                .put("limit", 20),
        )
        val info = response.optJSONObject("data")
            ?.optJSONArray("info_list")
            ?: JSONArray()
        val bases = JSONArray()
        for (index in 0 until info.length()) {
            val item = info.optJSONObject(index) ?: continue
            val id = item.optString("kb_id")
                .ifBlank { item.optString("id") }
                .trim()
            val name = item.optString("kb_name")
                .ifBlank { item.optString("name") }
                .trim()
            if (id.isBlank() || name.isBlank()) continue
            bases.put(
                JSONObject()
                    .put("id", id)
                    .put("name", name)
                    .put(
                        "contentCount",
                        item.optString("content_count")
                            .toLongOrNull()
                            ?: item.optLong("content_count", 0L),
                    )
                    .put(
                        "description",
                        item.optString("description").trim().take(300),
                    ),
            )
        }
        return JSONObject()
            .put("bases", bases)
            .put("knowledgeSelection", credentials.knowledgeSelection())
    }

    fun autoRecall(
        query: String,
        maxResults: Int = 6,
    ): JSONObject? {
        val cleanQuery = query.trim().take(MAX_RECALL_QUERY_CHARS)
        if (cleanQuery.isBlank()) return null
        val selected = credentials.knowledgeSelection()
        val citations = JSONArray()
        val usedBases = JSONArray()
        if (selected.length() == 0) {
            return JSONObject()
                .put("query", cleanQuery)
                .put("citations", citations)
                .put("knowledgeBases", usedBases)
        }
        val target = maxResults.coerceIn(1, 12)
        val seen = mutableSetOf<String>()
        val baseCount = minOf(selected.length(), MAX_AUTO_RECALL_BASES)
        for (baseIndex in 0 until baseCount) {
            if (citations.length() >= target) break
            val base = selected.optJSONObject(baseIndex) ?: continue
            val baseId = base.optString("id").trim()
            val baseName = base.optString("name").trim()
            if (baseId.isBlank() || baseName.isBlank()) continue
            val response = runCatching {
                call(
                    "openapi/wiki/v1/search_knowledge",
                    JSONObject()
                        .put("query", cleanQuery)
                        .put("knowledge_base_id", baseId)
                        .put("cursor", ""),
                    quick = true,
                )
            }.getOrNull() ?: continue
            val info = response.optJSONObject("data")
                ?.optJSONArray("info_list")
                ?: continue
            var baseHits = 0
            for (index in 0 until info.length()) {
                if (baseHits >= MAX_RESULTS_PER_BASE) break
                if (citations.length() >= target) break
                val item = info.optJSONObject(index) ?: continue
                val mediaId = item.optString("media_id").trim()
                val title = item.optString("title").trim()
                    .ifBlank { mediaId }
                    .take(240)
                val excerpt = plainImaText(
                    item.optString("highlight_content"),
                ).ifBlank {
                    plainImaText(item.optString("summary"))
                }
                if (title.isBlank() && excerpt.isBlank()) continue
                val key = "$baseId:$mediaId:$title"
                if (!seen.add(key)) continue
                citations.put(
                    JSONObject()
                        .put("id", "I${citations.length() + 1}")
                        .put("title", title)
                        .put("knowledgeBase", baseName)
                        .put("knowledgeBaseId", baseId)
                        .put("mediaId", mediaId)
                        .put("folderId", item.optString("parent_folder_id"))
                        .put(
                            "excerpt",
                            excerpt.ifBlank { title }.take(600),
                        )
                        .put("via", "ima"),
                )
                baseHits += 1
            }
            if (baseHits > 0) usedBases.put(baseName)
        }
        return JSONObject()
            .put("query", cleanQuery)
            .put("citations", citations)
            .put("knowledgeBases", usedBases)
    }

    fun execute(validated: YingValidatedToolCall): JSONObject {
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "ima_status" -> status()
            "ima_note_list" -> call(
                "openapi/note/v1/list_note",
                JSONObject()
                    .put("folder_id", args.optString("folderId"))
                    .put("sort_type", args.optInt("sortType", 0))
                    .put("cursor", args.optString("cursor"))
                    .put("limit", args.optInt("limit", 20).coerceIn(1, 50)),
            )
            "ima_note_search" -> {
                val query = args.optString("query").trim()
                val content = args.optBoolean("content", false)
                call(
                    "openapi/note/v1/search_note",
                    JSONObject()
                        .put("search_type", if (content) 1 else 0)
                        .put(
                            "query_info",
                            JSONObject().put(
                                if (content) "content" else "title",
                                query,
                            ),
                        )
                        .put("start", args.optInt("start", 0).coerceAtLeast(0))
                        .put(
                            "end",
                            args.optInt("end", 20).coerceIn(1, 100),
                        ),
                )
            }
            "ima_note_read" -> call(
                "openapi/note/v1/get_doc_content",
                JSONObject()
                    .put("note_id", args.optString("noteId"))
                    .put("target_content_format", 0),
            )
            "ima_note_create" -> call(
                "openapi/note/v1/import_doc",
                JSONObject()
                    .put("content_format", 1)
                    .put("content", args.optString("content"))
                    .apply {
                        val folderId = args.optString("folderId").trim()
                        if (folderId.isNotBlank()) put("folder_id", folderId)
                    },
            )
            "ima_note_append" -> call(
                "openapi/note/v1/append_doc",
                JSONObject()
                    .put("note_id", args.optString("noteId"))
                    .put("content_format", 1)
                    .put("content", args.optString("content")),
            )
            "ima_knowledge_base_search" -> call(
                "openapi/wiki/v1/search_knowledge_base",
                JSONObject()
                    .put("query", args.optString("query"))
                    .put("cursor", args.optString("cursor"))
                    .put("limit", args.optInt("limit", 20).coerceIn(1, 20)),
            )
            "ima_knowledge_search" -> call(
                "openapi/wiki/v1/search_knowledge",
                JSONObject()
                    .put("query", args.optString("query"))
                    .put(
                        "knowledge_base_id",
                        args.optString("knowledgeBaseId"),
                    )
                    .put("cursor", args.optString("cursor")),
            )
            "ima_knowledge_add_url" -> {
                val knowledgeBaseId = args.optString("knowledgeBaseId")
                call(
                    "openapi/wiki/v1/import_urls",
                    JSONObject()
                        .put("knowledge_base_id", knowledgeBaseId)
                        .put(
                            "folder_id",
                            args.optString("folderId")
                                .ifBlank { knowledgeBaseId },
                        )
                        .put(
                            "urls",
                            JSONArray().put(args.optString("url").trim()),
                        ),
                )
            }
            "ima_add_note_to_knowledge" -> call(
                "openapi/wiki/v1/add_knowledge",
                JSONObject()
                    .put("media_type", 11)
                    .put(
                        "note_info",
                        JSONObject().put(
                            "content_id",
                            args.optString("noteId"),
                        ),
                    )
                    .put("title", args.optString("title"))
                    .put(
                        "knowledge_base_id",
                        args.optString("knowledgeBaseId"),
                    ),
            )
            else -> throw IllegalArgumentException(
                "Unknown IMA tool: ${validated.call.tool}",
            )
        }
    }

    private fun call(
        path: String,
        body: JSONObject,
        quick: Boolean = false,
    ): JSONObject {
        val active = credentials.load()
            ?: throw IllegalStateException(
                "IMA is not configured on this phone.",
            )
        return if (quick) {
            transport.postQuick(path, body, active)
        } else {
            transport.post(path, body, active)
        }
    }

    private fun plainImaText(value: String): String =
        value.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(600)

    companion object {
        private const val MAX_AUTO_RECALL_BASES = 4
        private const val MAX_RESULTS_PER_BASE = 2
        private const val MAX_RECALL_QUERY_CHARS = 600
    }
}
