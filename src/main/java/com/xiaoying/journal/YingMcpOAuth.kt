package com.xiaoying.journal

import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

interface YingOAuthTransport {
    fun getJson(url: String): JSONObject?

    fun postJson(url: String, body: JSONObject): JSONObject

    fun postForm(
        url: String,
        values: Map<String, String>,
        basicAuth: Pair<String, String>? = null,
    ): JSONObject
}

class OkHttpYingOAuthTransport(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build(),
) : YingOAuthTransport {
    override fun getJson(url: String): JSONObject? {
        requireHttps(url)
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()
        return execute(request, allowNotFound = true)
    }

    override fun postJson(url: String, body: JSONObject): JSONObject {
        requireHttps(url)
        val request = Request.Builder()
            .url(url)
            .post(
                body.toString()
                    .toRequestBody("application/json".toMediaType()),
            )
            .header("Accept", "application/json")
            .build()
        return requireNotNull(execute(request)) {
            "OAuth server returned no response."
        }
    }

    override fun postForm(
        url: String,
        values: Map<String, String>,
        basicAuth: Pair<String, String>?,
    ): JSONObject {
        requireHttps(url)
        val body = values.entries.joinToString("&") { (name, value) ->
            "${encode(name)}=${encode(value)}"
        }
        val request = Request.Builder()
            .url(url)
            .post(
                body.toRequestBody(
                    "application/x-www-form-urlencoded".toMediaType(),
                ),
            )
            .header("Accept", "application/json")
            .apply {
                basicAuth?.let { (name, secret) ->
                    val encoded = Base64.getEncoder().encodeToString(
                        "$name:$secret".toByteArray(Charsets.UTF_8),
                    )
                    header("Authorization", "Basic $encoded")
                }
            }
            .build()
        return requireNotNull(execute(request)) {
            "OAuth server returned no response."
        }
    }

    private fun execute(
        request: Request,
        allowNotFound: Boolean = false,
    ): JSONObject? = http.newCall(request).execute().use { response ->
        if (allowNotFound && response.code == 404) return null
        if (!response.isSuccessful) {
            throw IllegalStateException(
                "OAuth request failed with HTTP ${response.code}.",
            )
        }
        val body = response.body?.string().orEmpty()
        require(body.length <= 2_000_000) {
            "OAuth response is too large."
        }
        require(body.isNotBlank()) {
            "OAuth server returned an empty response."
        }
        JSONObject(body)
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    private fun requireHttps(url: String) {
        val uri = runCatching { URI(url) }.getOrElse {
            throw IllegalArgumentException("OAuth URL is invalid.")
        }
        require(
            uri.scheme == "https" && !uri.host.isNullOrBlank(),
        ) {
            "OAuth endpoints must use HTTPS."
        }
    }
}

object YingPkce {
    fun challenge(verifier: String): String {
        require(verifier.matches(Regex("[A-Za-z0-9._~-]{43,128}"))) {
            "PKCE verifier is invalid."
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(digest)
    }
}

class YingMcpOAuthManager(
    private val store: YingMcpStore,
    private val transport: YingOAuthTransport =
        OkHttpYingOAuthTransport(),
    private val now: () -> Long = System::currentTimeMillis,
    private val random: SecureRandom = SecureRandom(),
) {
    fun begin(
        name: String,
        url: String,
        requestedClientId: String = "",
    ): JSONObject {
        val installedId = store.ensure(name, url).getString("id")
        val existing = store.servers().firstOrNull { it.id == installedId }
            ?: throw IllegalStateException(
                "Installed MCP server is unavailable.",
            )
        val metadata = discover(existing.url)
        val previous = existing.oauth
        var clientId = requestedClientId.trim()
            .ifBlank { previous?.clientId.orEmpty() }
        var clientSecret = if (previous?.clientId == clientId) {
            previous.clientSecret
        } else {
            ""
        }
        var tokenAuthMethod = if (previous?.clientId == clientId) {
            previous.tokenAuthMethod
        } else {
            "none"
        }
        if (clientId.isBlank()) {
            val registrationEndpoint = metadata.registrationEndpoint
                ?: throw IllegalStateException(
                    "This OAuth provider requires a Client ID.",
                )
            val registration = transport.postJson(
                registrationEndpoint,
                JSONObject()
                    .put("client_name", "Xiaoying Journal")
                    .put(
                        "redirect_uris",
                        JSONArray().put(REDIRECT_URI),
                    )
                    .put(
                        "grant_types",
                        JSONArray()
                            .put("authorization_code")
                            .put("refresh_token"),
                    )
                    .put(
                        "response_types",
                        JSONArray().put("code"),
                    )
                    .put("token_endpoint_auth_method", "none"),
            )
            clientId = registration.optString("client_id")
            clientSecret = registration.optString("client_secret")
            tokenAuthMethod = registration.optString(
                "token_endpoint_auth_method",
            ).ifBlank {
                if (clientSecret.isBlank()) {
                    "none"
                } else {
                    "client_secret_basic"
                }
            }
        }
        require(clientId.isNotBlank()) {
            "OAuth provider did not return a Client ID."
        }
        val oauth = YingMcpOAuthConfig(
            authorizationEndpoint = metadata.authorizationEndpoint,
            tokenEndpoint = metadata.tokenEndpoint,
            clientId = clientId,
            redirectUri = REDIRECT_URI,
            scopes = metadata.scopes,
            resource = metadata.resource.ifBlank { existing.url },
            clientSecret = clientSecret,
            tokenAuthMethod = tokenAuthMethod,
        )
        store.updateOAuth(existing.id, oauth)
        val state = randomToken(32)
        val verifier = randomToken(48)
        store.saveOAuthPending(
            YingMcpOAuthPending(
                serverId = existing.id,
                serverName = existing.name,
                serverUrl = existing.url,
                state = state,
                codeVerifier = verifier,
                redirectUri = REDIRECT_URI,
                createdAtMillis = now(),
            ),
        )
        return JSONObject()
            .put("serverId", existing.id)
            .put(
                "authorizationUrl",
                authorizationUrl(oauth, state, verifier),
            )
    }

    fun begin(serverId: String): JSONObject {
        val server = store.servers().firstOrNull { it.id == serverId }
            ?: throw IllegalArgumentException(
                "MCP server $serverId is not installed.",
            )
        return begin(
            server.name,
            server.url,
            server.oauth?.clientId.orEmpty(),
        )
    }

    fun complete(callbackUrl: String): JSONObject {
        val callback = runCatching { URI(callbackUrl) }.getOrElse {
            throw IllegalArgumentException("OAuth callback is invalid.")
        }
        require(
            callback.scheme == "xiaoyingjournal" &&
                callback.host == "mcp-oauth" &&
                callback.path == "/callback",
        ) {
            "OAuth callback does not belong to Xiaoying Journal."
        }
        val query = parseQuery(callback.rawQuery.orEmpty())
        val state = query["state"].orEmpty()
        val pending = store.pendingOAuth(state)
            ?: throw IllegalArgumentException(
                "OAuth callback state is invalid or expired.",
            )
        require(
            now() - pending.createdAtMillis <= PENDING_LIFETIME_MILLIS,
        ) {
            store.clearOAuthPending(state)
            throw IllegalArgumentException("OAuth authorization expired.")
        }
        val providerError = query["error"]
        if (!providerError.isNullOrBlank()) {
            store.clearOAuthPending(state)
            throw IllegalStateException(
                query["error_description"].orEmpty().ifBlank {
                    "OAuth authorization was cancelled."
                },
            )
        }
        val code = query["code"].orEmpty()
        require(code.isNotBlank()) {
            "OAuth callback did not include an authorization code."
        }
        val server = store.servers()
            .firstOrNull { it.id == pending.serverId }
            ?: throw IllegalArgumentException(
                "OAuth MCP server is no longer installed.",
            )
        val oauth = server.oauth
            ?: throw IllegalStateException(
                "OAuth configuration is missing.",
            )
        try {
            val response = transport.postForm(
                oauth.tokenEndpoint,
                tokenRequest(
                    oauth,
                    mapOf(
                        "grant_type" to "authorization_code",
                        "code" to code,
                        "code_verifier" to pending.codeVerifier,
                        "redirect_uri" to pending.redirectUri,
                    ),
                ),
                basicAuth(oauth),
            )
            return updateTokens(server, oauth, response)
                .put("serverId", server.id)
        } finally {
            store.clearOAuthPending(state)
        }
    }

    fun ensureFreshToken(
        server: YingMcpServerConfig,
        forceRefresh: Boolean = false,
    ): YingMcpServerConfig {
        val oauth = server.oauth ?: return server
        val expiresSoon = oauth.expiresAtMillis > 0 &&
            oauth.expiresAtMillis - now() <= EXPIRY_SKEW_MILLIS
        if (!forceRefresh && !expiresSoon) return server
        require(oauth.refreshToken.isNotBlank()) {
            "MCP authorization has expired."
        }
        val response = transport.postForm(
            oauth.tokenEndpoint,
            tokenRequest(
                oauth,
                mapOf(
                    "grant_type" to "refresh_token",
                    "refresh_token" to oauth.refreshToken,
                ),
            ),
            basicAuth(oauth),
        )
        updateTokens(server, oauth, response)
        return store.servers().firstOrNull { it.id == server.id }
            ?: throw IllegalStateException(
                "Refreshed MCP server is unavailable.",
            )
    }

    private fun updateTokens(
        server: YingMcpServerConfig,
        oauth: YingMcpOAuthConfig,
        response: JSONObject,
    ): JSONObject {
        val accessToken = response.optString("access_token")
        require(accessToken.isNotBlank()) {
            "OAuth provider did not return an access token."
        }
        val expiresIn = response.optLong("expires_in")
        val expiresAt = if (expiresIn > 0) {
            now() + expiresIn.coerceAtMost(
                Long.MAX_VALUE / 1_000 - now(),
            ) * 1_000
        } else {
            0
        }
        val refreshedOAuth = oauth.copy(
            refreshToken = response.optString("refresh_token")
                .ifBlank { oauth.refreshToken },
            expiresAtMillis = expiresAt,
            tokenAuthMethod = response.optString(
                "token_endpoint_auth_method",
                oauth.tokenAuthMethod,
            ),
        )
        return store.updateAuthorization(
            server.id,
            accessToken,
            refreshedOAuth,
        )
    }

    private fun tokenRequest(
        oauth: YingMcpOAuthConfig,
        additional: Map<String, String>,
    ): Map<String, String> = buildMap {
        putAll(additional)
        put("client_id", oauth.clientId)
        if (oauth.resource.isNotBlank()) {
            put("resource", oauth.resource)
        }
        if (
            oauth.clientSecret.isNotBlank() &&
            oauth.tokenAuthMethod == "client_secret_post"
        ) {
            put("client_secret", oauth.clientSecret)
        }
    }

    private fun basicAuth(
        oauth: YingMcpOAuthConfig,
    ): Pair<String, String>? =
        if (
            oauth.clientSecret.isNotBlank() &&
            oauth.tokenAuthMethod == "client_secret_basic"
        ) {
            oauth.clientId to oauth.clientSecret
        } else {
            null
        }

    private fun authorizationUrl(
        oauth: YingMcpOAuthConfig,
        state: String,
        verifier: String,
    ): String {
        val builder = runCatching {
            oauth.authorizationEndpoint.toHttpUrl().newBuilder()
        }.getOrElse {
            throw IllegalArgumentException(
                "OAuth authorization endpoint is invalid.",
            )
        }
        builder.addQueryParameter("response_type", "code")
        builder.addQueryParameter("client_id", oauth.clientId)
        builder.addQueryParameter("redirect_uri", oauth.redirectUri)
        builder.addQueryParameter("state", state)
        builder.addQueryParameter("code_challenge", YingPkce.challenge(verifier))
        builder.addQueryParameter("code_challenge_method", "S256")
        if (oauth.scopes.isNotBlank()) {
            builder.addQueryParameter("scope", oauth.scopes)
        }
        if (oauth.resource.isNotBlank()) {
            builder.addQueryParameter("resource", oauth.resource)
        }
        return builder.build().toString()
    }

    private fun discover(resourceUrl: String): YingOAuthMetadata {
        val resourceMetadata = wellKnownResourceUrls(resourceUrl)
            .firstNotNullOfOrNull(transport::getJson)
        val authorizationServers = resourceMetadata
            ?.optJSONArray("authorization_servers")
        val issuers = buildList {
            if (authorizationServers != null) {
                for (index in 0 until authorizationServers.length()) {
                    authorizationServers.optString(index)
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            if (isEmpty()) {
                add(originOf(resourceUrl))
            }
        }
        val authorizationMetadata = issuers.asSequence()
            .flatMap { wellKnownAuthorizationUrls(it).asSequence() }
            .mapNotNull(transport::getJson)
            .firstOrNull()
            ?: throw IllegalStateException(
                "OAuth authorization metadata was not found.",
            )
        val authorizationEndpoint = authorizationMetadata.optString(
            "authorization_endpoint",
        )
        val tokenEndpoint = authorizationMetadata.optString(
            "token_endpoint",
        )
        require(
            authorizationEndpoint.startsWith("https://") &&
                tokenEndpoint.startsWith("https://"),
        ) {
            "OAuth metadata does not define secure endpoints."
        }
        val challenges = authorizationMetadata.optJSONArray(
            "code_challenge_methods_supported",
        )
        if (challenges != null && challenges.length() > 0) {
            var supportsS256 = false
            for (index in 0 until challenges.length()) {
                if (challenges.optString(index) == "S256") {
                    supportsS256 = true
                }
            }
            require(supportsS256) {
                "OAuth provider does not support PKCE S256."
            }
        }
        return YingOAuthMetadata(
            authorizationEndpoint = authorizationEndpoint,
            tokenEndpoint = tokenEndpoint,
            registrationEndpoint = authorizationMetadata.optString(
                "registration_endpoint",
            ),
            resource = resourceMetadata?.optString("resource").orEmpty(),
            scopes = scopes(
                resourceMetadata,
                authorizationMetadata,
            ),
        )
    }

    private fun scopes(vararg metadata: JSONObject?): String {
        metadata.forEach { item ->
            val values = item?.optJSONArray("scopes_supported")
                ?: return@forEach
            val scopes = buildList {
                for (index in 0 until values.length()) {
                    values.optString(index)
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            if (scopes.isNotEmpty()) return scopes.joinToString(" ")
        }
        return ""
    }

    private fun wellKnownResourceUrls(resourceUrl: String): List<String> {
        val uri = URI(resourceUrl)
        val origin = originOf(resourceUrl)
        val path = uri.path.orEmpty().let {
            if (it.isBlank() || it == "/") "" else it
        }
        return listOf(
            "$origin/.well-known/oauth-protected-resource$path",
            "$origin/.well-known/oauth-protected-resource",
        ).distinct()
    }

    private fun wellKnownAuthorizationUrls(issuer: String): List<String> {
        val uri = runCatching { URI(issuer) }.getOrElse {
            throw IllegalArgumentException("OAuth issuer is invalid.")
        }
        require(
            uri.scheme == "https" && !uri.host.isNullOrBlank(),
        ) {
            "OAuth issuer must use HTTPS."
        }
        val origin = originOf(issuer)
        val path = uri.path.orEmpty().trimEnd('/')
        return listOf(
            "$origin/.well-known/oauth-authorization-server$path",
            "$origin${if (path.isBlank()) "" else path}" +
                "/.well-known/openid-configuration",
            "$origin/.well-known/openid-configuration$path",
        ).distinct()
    }

    private fun originOf(url: String): String {
        val uri = runCatching { URI(url) }.getOrElse {
            throw IllegalArgumentException("OAuth endpoint is invalid.")
        }
        require(
            uri.scheme == "https" && !uri.host.isNullOrBlank(),
        ) {
            "OAuth endpoint must use HTTPS."
        }
        val port = if (uri.port > 0) ":${uri.port}" else ""
        return "${uri.scheme}://${uri.host}$port"
    }

    private fun parseQuery(raw: String): Map<String, String> =
        raw.split('&')
            .filter(String::isNotBlank)
            .associate { part ->
                val pair = part.split('=', limit = 2)
                decode(pair[0]) to decode(pair.getOrElse(1) { "" })
            }

    private fun decode(value: String): String =
        java.net.URLDecoder.decode(value, "UTF-8")

    private fun randomToken(bytes: Int): String {
        val value = ByteArray(bytes)
        random.nextBytes(value)
        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(value)
    }

    private data class YingOAuthMetadata(
        val authorizationEndpoint: String,
        val tokenEndpoint: String,
        val registrationEndpoint: String,
        val resource: String,
        val scopes: String,
    )

    companion object {
        const val REDIRECT_URI =
            "xiaoyingjournal://mcp-oauth/callback"
        private const val PENDING_LIFETIME_MILLIS = 10 * 60 * 1_000L
        private const val EXPIRY_SKEW_MILLIS = 60 * 1_000L
    }
}
