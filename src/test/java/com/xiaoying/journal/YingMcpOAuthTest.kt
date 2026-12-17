package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMcpOAuthTest {
    @Test
    fun computesRfc7636Challenge() {
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            YingPkce.challenge(
                "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk",
            ),
        )
    }

    @Test
    fun discoversRegistersAuthorizesAndRefreshesWithoutPersistingSecrets() {
        val root = Files.createTempDirectory("ying-mcp-oauth").toFile()
        val store = YingMcpStore(root, reversibleCipher())
        val transport = FakeTransport()
        var clock = 1_000_000L
        val manager = YingMcpOAuthManager(
            store = store,
            transport = transport,
            now = { clock },
        )

        val started = manager.begin(
            "Research",
            "https://mcp.example.com/mcp",
        )
        val authorizationUrl = started.getString("authorizationUrl")
            .toHttpUrl()
        assertEquals("code", authorizationUrl.queryParameter("response_type"))
        assertEquals(
            "S256",
            authorizationUrl.queryParameter("code_challenge_method"),
        )
        assertEquals(
            "client-123",
            authorizationUrl.queryParameter("client_id"),
        )
        assertFalse(
            authorizationUrl.queryParameter("code_challenge").isNullOrBlank(),
        )

        val state = authorizationUrl.queryParameter("state").orEmpty()
        val completed = manager.complete(
            YingMcpOAuthManager.REDIRECT_URI +
                "?code=auth-code&state=$state",
        )
        assertEquals("research", completed.getString("serverId"))
        val authorized = store.servers().first()
        assertEquals(
            "Bearer access-1",
            authorized.headers.getString("Authorization"),
        )
        assertEquals("client-secret-1", transport.lastForm["client_secret"])
        assertEquals("refresh-1", authorized.oauth?.refreshToken)
        assertEquals(1_060_000L, authorized.oauth?.expiresAtMillis)
        assertFalse(
            File(root, "mcp/index.json").readText()
                .contains("access-1"),
        )
        assertFalse(
            File(root, "mcp/index.json").readText()
                .contains("refresh-1"),
        )
        assertFalse(
            File(root, "mcp/index.json").readText()
                .contains("client-secret-1"),
        )

        clock += 61_000
        val refreshed = manager.ensureFreshToken(authorized)
        assertEquals(
            "Bearer access-2",
            refreshed.headers.getString("Authorization"),
        )
        assertEquals("refresh-2", refreshed.oauth?.refreshToken)
        assertEquals(
            "refresh_token",
            transport.lastForm["grant_type"],
        )
        assertEquals("client-secret-1", transport.lastForm["client_secret"])
    }

    @Test
    fun rejectsUnknownCallbackStateAndRevokedRefresh() {
        val root = Files.createTempDirectory("ying-mcp-oauth-state").toFile()
        val store = YingMcpStore(root, reversibleCipher())
        val manager = YingMcpOAuthManager(
            store = store,
            transport = FakeTransport(),
        )

        assertThrows(IllegalArgumentException::class.java) {
            manager.complete(
                YingMcpOAuthManager.REDIRECT_URI +
                    "?code=code&state=unknown",
            )
        }
        val started = manager.begin(
            "Research",
            "https://mcp.example.com/mcp",
        )
        val state = started.getString("authorizationUrl")
            .toHttpUrl()
            .queryParameter("state")
            .orEmpty()
        manager.complete(
            YingMcpOAuthManager.REDIRECT_URI +
                "?code=code&state=$state",
        )
        val server = store.servers().first()
            .copy(oauth = store.servers().first().oauth?.copy(
                refreshToken = "",
            ))
        assertThrows(IllegalArgumentException::class.java) {
            manager.ensureFreshToken(server, forceRefresh = true)
        }
    }

    private fun reversibleCipher(): YingSecretCipher =
        object : YingSecretCipher {
            override fun encrypt(value: String): String =
                Base64.getEncoder().encodeToString(
                    value.toByteArray(Charsets.UTF_8),
                )

            override fun decrypt(value: String): String =
                Base64.getDecoder().decode(value)
                    .toString(Charsets.UTF_8)
        }

    private class FakeTransport : YingOAuthTransport {
        var lastForm: Map<String, String> = emptyMap()
        private var tokenCount = 0

        override fun getJson(url: String): JSONObject? = when (url) {
            "https://mcp.example.com/.well-known/oauth-protected-resource/mcp" ->
                null
            "https://mcp.example.com/.well-known/oauth-protected-resource" ->
                JSONObject()
                    .put(
                        "authorization_servers",
                        org.json.JSONArray()
                            .put("https://auth.example.com"),
                    )
                    .put("resource", "https://mcp.example.com/mcp")
                    .put(
                        "scopes_supported",
                        org.json.JSONArray().put("journal.read"),
                    )
            "https://auth.example.com/.well-known/oauth-authorization-server" ->
                JSONObject()
                    .put(
                        "authorization_endpoint",
                        "https://auth.example.com/authorize",
                    )
                    .put(
                        "token_endpoint",
                        "https://auth.example.com/token",
                    )
                    .put(
                        "registration_endpoint",
                        "https://auth.example.com/register",
                    )
                    .put(
                        "code_challenge_methods_supported",
                        org.json.JSONArray().put("S256"),
                    )
            else -> null
        }

        override fun postJson(
            url: String,
            body: JSONObject,
        ): JSONObject {
            assertEquals("https://auth.example.com/register", url)
            return JSONObject()
                .put("client_id", "client-123")
                .put("client_secret", "client-secret-1")
                .put(
                    "token_endpoint_auth_method",
                    "client_secret_post",
                )
        }

        override fun postForm(
            url: String,
            values: Map<String, String>,
            basicAuth: Pair<String, String>?,
        ): JSONObject {
            assertEquals("https://auth.example.com/token", url)
            lastForm = values
            tokenCount += 1
            return if (values["grant_type"] == "refresh_token") {
                JSONObject()
                    .put("access_token", "access-2")
                    .put("refresh_token", "refresh-2")
                    .put("expires_in", 60)
            } else {
                assertFalse(values["code"].isNullOrBlank())
                assertFalse(values["code_verifier"].isNullOrBlank())
                JSONObject()
                    .put("access_token", "access-1")
                    .put("refresh_token", "refresh-1")
                    .put("expires_in", 60)
            }.also {
                assertTrue(tokenCount <= 2)
            }
        }
    }
}
