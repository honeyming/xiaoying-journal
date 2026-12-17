package com.xiaoying.journal

import java.io.File
import java.net.URI
import java.time.Instant
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

data class YingMcpServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean,
    val headers: JSONObject,
    val tools: JSONArray,
    val resources: JSONArray = JSONArray(),
    val prompts: JSONArray = JSONArray(),
    val oauth: YingMcpOAuthConfig? = null,
    val credentialPurpose: String = "",
    val revoked: Boolean = false,
)

private data class YingMcpRevocation(
    val id: String,
    val url: String,
    val revokedAt: String,
)

data class YingMcpOAuthConfig(
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val clientId: String,
    val redirectUri: String,
    val scopes: String = "",
    val resource: String = "",
    val clientSecret: String = "",
    val refreshToken: String = "",
    val expiresAtMillis: Long = 0,
    val tokenAuthMethod: String = "none",
)

data class YingMcpOAuthPending(
    val serverId: String,
    val serverName: String,
    val serverUrl: String,
    val state: String,
    val codeVerifier: String,
    val redirectUri: String,
    val createdAtMillis: Long,
)

class YingMcpStore(
    root: File,
    private val cipher: YingSecretCipher = YingIdentitySecretCipher,
) {
    private val directory = File(root, "mcp").apply { mkdirs() }
    private val indexFile = File(directory, "index.json")
    private val revocationFile = File(directory, "revoked.json")
    private val pendingOAuthFile = File(directory, "oauth-pending.json")
    private val lock = Any()

    fun install(
        name: String,
        url: String,
        headers: JSONObject = JSONObject(),
        credentialPurpose: String = "",
    ): JSONObject = synchronized(lock) {
        val cleanName = name.trim().take(80)
        val cleanUrl = url.trim()
        require(cleanName.isNotBlank()) { "MCP server name is required." }
        val uri = runCatching { URI(cleanUrl) }.getOrElse {
            throw IllegalArgumentException("MCP server URL is invalid.")
        }
        require(
            uri.scheme == "https" &&
                !uri.host.isNullOrBlank(),
        ) { "MCP servers must use an HTTPS endpoint." }
        val id = idFor(cleanName)
        require(id.isNotBlank()) { "MCP server id is invalid." }
        require(
            readRevocations().none {
                it.id == id && it.url == cleanUrl
            },
        ) {
            "MCP server $id was revoked and cannot be installed again " +
                "with the same endpoint."
        }
        val cleanHeaders = sanitizeHeaders(headers)
        val cleanPurpose = credentialPurpose.trim().take(200)
        require(cleanHeaders.length() == 0 || cleanPurpose.isNotBlank()) {
            "Credential purpose is required for MCP headers."
        }
        val server = YingMcpServerConfig(
            id = id,
            name = cleanName,
            url = cleanUrl,
            enabled = true,
            headers = cleanHeaders,
            tools = JSONArray(),
            resources = JSONArray(),
            prompts = JSONArray(),
            credentialPurpose = cleanPurpose,
        )
        writeAll(readAll().filterNot { it.id == id } + server)
        describe(server)
    }

    fun ensure(name: String, url: String): JSONObject =
        synchronized(lock) {
            val cleanName = name.trim().take(80)
            val cleanUrl = url.trim()
            val id = idFor(cleanName)
            val existing = readAll().firstOrNull { it.id == id }
            if (existing != null) {
                require(existing.url == cleanUrl) {
                    "MCP server name is already used by another URL."
                }
                return describe(existing)
            }
            install(cleanName, cleanUrl)
        }

    fun list(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readAll().forEach { put(describe(it)) }
        }
    }

    fun servers(): List<YingMcpServerConfig> = synchronized(lock) {
        readAll()
    }

    fun enabled(): List<YingMcpServerConfig> = synchronized(lock) {
        readAll().filter { it.enabled }
    }

    fun setEnabled(id: String, enabled: Boolean): JSONObject =
        synchronized(lock) {
            val all = readAll()
            val current = all.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("MCP server $id is not installed.")
            require(!enabled || !current.revoked) {
                "MCP server $id was revoked and cannot be enabled."
            }
            val next = current.copy(enabled = enabled)
            writeAll(all.map { if (it.id == id) next else it })
            describe(next)
        }

    fun revoke(id: String): JSONObject = synchronized(lock) {
        val all = readAll()
        val current = all.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("MCP server $id is not installed.")
        val next = current.copy(enabled = false, revoked = true)
        writeRevocations(
            (readRevocations().filterNot {
                it.id == id && it.url == current.url
            } + YingMcpRevocation(
                id = id,
                url = current.url,
                revokedAt = Instant.now().toString(),
            )).takeLast(200),
        )
        writeAll(all.map { if (it.id == id) next else it })
        describe(next)
    }

    fun updateTools(id: String, tools: JSONArray): JSONObject =
        synchronized(lock) {
            val all = readAll()
            val current = all.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("MCP server $id is not installed.")
            val next = current.copy(tools = JSONArray(tools.toString()))
            writeAll(all.map { if (it.id == id) next else it })
            describe(next)
        }

    fun updateCatalog(
        id: String,
        tools: JSONArray,
        resources: JSONArray,
        prompts: JSONArray,
    ): JSONObject = synchronized(lock) {
        val all = readAll()
        val current = all.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("MCP server $id is not installed.")
        val next = current.copy(
            tools = JSONArray(tools.toString()),
            resources = JSONArray(resources.toString()),
            prompts = JSONArray(prompts.toString()),
        )
        writeAll(all.map { if (it.id == id) next else it })
        describe(next)
    }

    fun updateOAuth(id: String, oauth: YingMcpOAuthConfig?): JSONObject =
        synchronized(lock) {
            val all = readAll()
            val current = all.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("MCP server $id is not installed.")
            val next = current.copy(oauth = oauth)
            writeAll(all.map { if (it.id == id) next else it })
            describe(next)
        }

    fun updateAuthorization(
        id: String,
        accessToken: String,
        refreshedOAuth: YingMcpOAuthConfig,
    ): JSONObject = synchronized(lock) {
        require(accessToken.isNotBlank()) { "OAuth access token is empty." }
        val all = readAll()
        val current = all.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("MCP server $id is not installed.")
        val headers = JSONObject(current.headers.toString())
            .put("Authorization", "Bearer $accessToken")
        val next = current.copy(
            headers = sanitizeHeaders(headers),
            oauth = refreshedOAuth,
        )
        writeAll(all.map { if (it.id == id) next else it })
        describe(next)
    }

    fun saveOAuthPending(pending: YingMcpOAuthPending) {
        synchronized(lock) {
            val payload = JSONObject()
                .put("serverId", pending.serverId)
                .put("serverName", pending.serverName)
                .put("serverUrl", pending.serverUrl)
                .put("state", pending.state)
                .put("codeVerifier", pending.codeVerifier)
                .put("redirectUri", pending.redirectUri)
                .put("createdAtMillis", pending.createdAtMillis)
            val encrypted = ENCRYPTED_PREFIX + cipher.encrypt(
                payload.toString(),
            )
            pendingOAuthFile.writeText(
                JSONObject().put("payload", encrypted).toString(),
            )
        }
    }

    fun pendingOAuth(state: String): YingMcpOAuthPending? =
        synchronized(lock) {
            if (!pendingOAuthFile.isFile) return null
            val stored = runCatching {
                JSONObject(pendingOAuthFile.readText())
                    .optString("payload")
            }.getOrDefault("")
            if (!stored.startsWith(ENCRYPTED_PREFIX)) return null
            val payload = runCatching {
                JSONObject(
                    cipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX)),
                )
            }.getOrNull() ?: return null
            if (payload.optString("state") != state) return null
            YingMcpOAuthPending(
                serverId = payload.optString("serverId"),
                serverName = payload.optString("serverName"),
                serverUrl = payload.optString("serverUrl"),
                state = payload.optString("state"),
                codeVerifier = payload.optString("codeVerifier"),
                redirectUri = payload.optString("redirectUri"),
                createdAtMillis = payload.optLong("createdAtMillis"),
            )
        }

    fun clearOAuthPending(state: String? = null) {
        synchronized(lock) {
            if (
                state != null &&
                pendingOAuthFile.isFile &&
                pendingOAuth(state) == null
            ) {
                return
            }
            pendingOAuthFile.delete()
        }
    }

    fun mergeConfigurationsFrom(source: File) {
        if (!source.isFile) return
        synchronized(lock) {
            val current = readAll()
            val ids = current.map { it.id }.toSet()
            val additions = readAll(source)
                .filter {
                    it.id.isNotBlank() &&
                        it.id !in ids &&
                        !it.revoked
                }
                .map {
                    it.copy(
                        headers = JSONObject(),
                        oauth = null,
                    )
                }
            if (additions.isNotEmpty()) {
                writeAll(current + additions)
            }
        }
    }

    fun remove(id: String) {
        synchronized(lock) {
            writeAll(readAll().filterNot { it.id == id })
        }
    }

    fun snapshotState(): JSONObject = synchronized(lock) {
        JSONObject()
            .put(
                "index",
                encodedFile(indexFile),
            )
            .put(
                "revoked",
                encodedFile(revocationFile),
            )
    }

    fun restoreState(snapshot: JSONObject) {
        synchronized(lock) {
            restoreFile(indexFile, snapshot.optString("index"))
            restoreFile(
                revocationFile,
                snapshot.optString("revoked"),
            )
        }
    }

    private fun readAll(): List<YingMcpServerConfig> {
        val revocations = readRevocations()
        return readAll(indexFile).map { server ->
            if (
                revocations.any {
                    it.id == server.id && it.url == server.url
                }
            ) {
                server.copy(enabled = false, revoked = true)
            } else {
                server
            }
        }
    }

    private fun readAll(source: File): List<YingMcpServerConfig> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        YingMcpServerConfig(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            url = item.optString("url"),
                            enabled = item.optBoolean("enabled", true),
                            headers = readHeaders(
                                item.optJSONObject("headers") ?: JSONObject(),
                            ),
                            tools = item.optJSONArray("tools") ?: JSONArray(),
                            resources = item.optJSONArray("resources")
                                ?: JSONArray(),
                            prompts = item.optJSONArray("prompts")
                                ?: JSONArray(),
                            oauth = readOAuth(
                                item.optJSONObject("oauth"),
                            ),
                            credentialPurpose = item.optString(
                                "credentialPurpose",
                            ).ifBlank {
                                if (
                                    (
                                        item.optJSONObject("headers")
                                            ?.length() ?: 0
                                    ) > 0
                                ) {
                                    "Authentication for ${serverName(item)}"
                                } else {
                                    ""
                                }
                            },
                            revoked = item.optBoolean("revoked", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAll(servers: List<YingMcpServerConfig>) {
        val array = JSONArray()
        servers.sortedBy { it.id }.forEach { server ->
            array.put(
                JSONObject()
                    .put("id", server.id)
                    .put("name", server.name)
                    .put("url", server.url)
                    .put("enabled", server.enabled)
                    .put("headers", writeHeaders(server.headers))
                    .put("tools", server.tools)
                    .put("resources", server.resources)
                    .put("prompts", server.prompts)
                    .put("credentialPurpose", server.credentialPurpose)
                    .put("revoked", server.revoked)
                    .put("oauth", writeOAuth(server.oauth)),
            )
        }
        val temporary = File(directory, "index.json.tmp")
        temporary.writeText(array.toString())
        if (!temporary.renameTo(indexFile)) {
            indexFile.writeText(array.toString())
            temporary.delete()
        }
    }

    private fun describe(server: YingMcpServerConfig): JSONObject {
        val headerNames = JSONArray()
        server.headers.keys().forEach(headerNames::put)
        val headerNameList = buildList {
            server.headers.keys().forEach(::add)
        }
        val oauthScopes = server.oauth?.scopes
            .orEmpty()
            .split(Regex("[,\\s]+"))
            .filter(String::isNotBlank)
        val toolNames = buildList {
            for (index in 0 until server.tools.length()) {
                val name = server.tools.optJSONObject(index)
                    ?.optString("name")
                    .orEmpty()
                if (name.isNotBlank()) add(name)
            }
        }
        val manifestDigest = YingMutationContract.digest(
            JSONObject()
                .put("url", server.url)
                .put("headerNames", headerNames)
                .put("credentialPurpose", server.credentialPurpose)
                .put("tools", JSONArray(toolNames.sorted()))
                .put("oauth", server.oauth != null)
                .put("oauthScopes", JSONArray(oauthScopes.sorted()))
                .toString(),
        )
        return JSONObject()
            .put("id", server.id)
            .put(
                "namespace",
                YingExtensionManifest.namespace("mcp", server.id),
            )
            .put("name", server.name)
            .put("url", server.url)
            .put("enabled", server.enabled)
            .put("revoked", server.revoked)
            .put("headerNames", headerNames)
            .put("credentialPurpose", server.credentialPurpose)
            .put("oauthScopes", JSONArray(oauthScopes))
            .put("toolCount", server.tools.length())
            .put("resourceCount", server.resources.length())
            .put("promptCount", server.prompts.length())
            .put(
                "resources",
                safeCatalog(server.resources, RESOURCE_FIELDS),
            )
            .put("prompts", safeCatalog(server.prompts, PROMPT_FIELDS))
            .put("oauth", server.oauth != null)
            .put(
                "oauthStatus",
                when {
                    server.oauth == null -> "none"
                    server.headers.has("Authorization") -> "authorized"
                    else -> "authorization-required"
                },
            )
            .put("oauthExpiresAt", server.oauth?.expiresAtMillis ?: 0L)
            .put(
                "manifest",
                YingExtensionManifest.mcp(
                    id = server.id,
                    url = server.url,
                    digest = manifestDigest,
                    tools = toolNames,
                    headerNames = headerNameList,
                    credentialPurpose = server.credentialPurpose,
                    oauth = server.oauth != null,
                    oauthScopes = oauthScopes,
                    revoked = server.revoked,
                ),
            )
    }

    private fun serverName(item: JSONObject): String =
        item.optString("name").trim().ifBlank {
            item.optString("id").trim().ifBlank { "MCP server" }
        }

    private fun readOAuth(stored: JSONObject?): YingMcpOAuthConfig? {
        if (stored == null) return null
        val encrypted = stored.optString("payload")
        if (!encrypted.startsWith(ENCRYPTED_PREFIX)) return null
        return runCatching {
            val item = JSONObject(
                cipher.decrypt(encrypted.removePrefix(ENCRYPTED_PREFIX)),
            )
            YingMcpOAuthConfig(
                authorizationEndpoint = item.optString(
                    "authorizationEndpoint",
                ),
                tokenEndpoint = item.optString("tokenEndpoint"),
                clientId = item.optString("clientId"),
                redirectUri = item.optString("redirectUri"),
                scopes = item.optString("scopes"),
                resource = item.optString("resource"),
                clientSecret = item.optString("clientSecret"),
                refreshToken = item.optString("refreshToken"),
                expiresAtMillis = item.optLong("expiresAtMillis"),
                tokenAuthMethod = item.optString(
                    "tokenAuthMethod",
                    "none",
                ),
            )
        }.getOrNull()
    }

    private fun writeOAuth(oauth: YingMcpOAuthConfig?): Any {
        if (oauth == null) return JSONObject.NULL
        val payload = JSONObject()
            .put("authorizationEndpoint", oauth.authorizationEndpoint)
            .put("tokenEndpoint", oauth.tokenEndpoint)
            .put("clientId", oauth.clientId)
            .put("redirectUri", oauth.redirectUri)
            .put("scopes", oauth.scopes)
            .put("resource", oauth.resource)
            .put("clientSecret", oauth.clientSecret)
            .put("refreshToken", oauth.refreshToken)
            .put("expiresAtMillis", oauth.expiresAtMillis)
            .put("tokenAuthMethod", oauth.tokenAuthMethod)
        return JSONObject().put(
            "payload",
            ENCRYPTED_PREFIX + cipher.encrypt(payload.toString()),
        )
    }

    private fun readHeaders(stored: JSONObject): JSONObject {
        val result = JSONObject()
        stored.keys().forEach { name ->
            val value = stored.optString(name)
            if (value.startsWith(ENCRYPTED_PREFIX)) {
                runCatching {
                    cipher.decrypt(value.removePrefix(ENCRYPTED_PREFIX))
                }.getOrNull()?.let { result.put(name, it) }
            } else {
                result.put(name, value)
            }
        }
        return result
    }

    private fun writeHeaders(headers: JSONObject): JSONObject {
        val result = JSONObject()
        headers.keys().forEach { name ->
            result.put(
                name,
                ENCRYPTED_PREFIX + cipher.encrypt(
                    headers.optString(name),
                ),
            )
        }
        return result
    }

    private fun sanitizeHeaders(headers: JSONObject): JSONObject {
        val result = JSONObject()
        headers.keys().forEach { name ->
            val value = headers.optString(name).trim()
            if (
                name.matches(Regex("[A-Za-z0-9-]{1,80}")) &&
                value.length <= 4_096 &&
                '\n' !in value &&
                '\r' !in value
            ) {
                result.put(name, value)
            }
        }
        return result
    }

    private fun idFor(name: String): String =
        name.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .trim('-')
            .take(80)

    private fun safeCatalog(
        source: JSONArray,
        fields: Set<String>,
    ): JSONArray = JSONArray().apply {
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index) ?: continue
            val safe = JSONObject()
            fields.forEach { field ->
                item.opt(field)?.let { safe.put(field, it) }
            }
            put(safe)
        }
    }

    private fun readRevocations(): List<YingMcpRevocation> {
        if (!revocationFile.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(revocationFile.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val url = item.optString("url").trim()
                    if (id.isBlank() || url.isBlank()) continue
                    add(
                        YingMcpRevocation(
                            id = id,
                            url = url,
                            revokedAt = item.optString("revokedAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRevocations(items: List<YingMcpRevocation>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("url", item.url)
                    .put("revokedAt", item.revokedAt),
            )
        }
        val temporary = File(directory, "revoked.json.tmp")
        temporary.writeText(array.toString())
        if (!temporary.renameTo(revocationFile)) {
            revocationFile.writeText(array.toString())
            temporary.delete()
        }
    }

    private fun encodedFile(file: File): Any =
        if (file.isFile) {
            Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(file.readBytes())
        } else {
            JSONObject.NULL
        }

    private fun restoreFile(file: File, encoded: String) {
        if (encoded.isBlank() || encoded.equals("null", true)) {
            file.delete()
            return
        }
        val bytes = Base64.getUrlDecoder().decode(encoded)
        val temporary = File(directory, "${file.name}.restore.tmp")
        temporary.writeBytes(bytes)
        if (!temporary.renameTo(file)) {
            file.writeBytes(bytes)
            temporary.delete()
        }
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "enc:"
        private val RESOURCE_FIELDS = setOf(
            "uri",
            "name",
            "title",
            "description",
            "mimeType",
        )
        private val PROMPT_FIELDS = setOf(
            "name",
            "title",
            "description",
            "arguments",
        )
    }
}
