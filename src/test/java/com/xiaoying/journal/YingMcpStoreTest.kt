package com.xiaoying.journal

import java.nio.file.Files
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMcpStoreTest {
    @Test
    fun installsUpdatesAndRemovesServerWithoutExposingSecrets() {
        val store = YingMcpStore(
            Files.createTempDirectory("ying-mcp").toFile(),
        )
        val installed = store.install(
            "Research",
            "https://mcp.example.com/mcp",
            JSONObject().put("Authorization", "Bearer secret"),
            "Authenticate research requests.",
        )

        assertEquals("research", installed.getString("id"))
        assertEquals(
            "Authorization",
            installed.getJSONArray("headerNames").getString(0),
        )
        assertFalse(installed.toString().contains("Bearer secret"))
        assertEquals("mcp:research", installed.getString("namespace"))
        assertEquals(
            "Authenticate research requests.",
            installed.getString("credentialPurpose"),
        )

        store.updateTools(
            "research",
            JSONArray().put(JSONObject().put("name", "search")),
        )
        assertEquals(1, store.enabled().first().tools.length())
        val catalog = store.updateCatalog(
            "research",
            JSONArray().put(JSONObject().put("name", "search")),
            JSONArray().put(
                JSONObject()
                    .put("uri", "https://example.com/report")
                    .put("name", "report")
                    .put("mimeType", "text/plain"),
            ),
            JSONArray().put(
                JSONObject()
                    .put("name", "summarize")
                    .put("description", "Summarize a report")
                    .put("arguments", JSONArray()),
            ),
        )
        assertEquals(1, catalog.getInt("resourceCount"))
        assertEquals(1, catalog.getInt("promptCount"))
        assertEquals(
            "https://example.com/report",
            catalog.getJSONArray("resources")
                .getJSONObject(0)
                .getString("uri"),
        )

        store.setEnabled("research", false)
        assertTrue(store.enabled().isEmpty())
        store.remove("research")
        assertEquals(0, store.list().length())
    }

    @Test
    fun rejectsNonHttpsEndpoints() {
        val store = YingMcpStore(
            Files.createTempDirectory("ying-mcp-url").toFile(),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.install("Local", "http://127.0.0.1:9000/mcp")
        }
    }

    @Test
    fun requiresCredentialPurposeBeforeStoringHeaders() {
        val store = YingMcpStore(
            Files.createTempDirectory("ying-mcp-purpose").toFile(),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.install(
                "Research",
                "https://mcp.example.com/mcp",
                JSONObject().put("Authorization", "Bearer secret"),
            )
        }
    }

    @Test
    fun encryptsPersistedMcpHeadersAndRestoresThemInMemory() {
        val root = Files.createTempDirectory("ying-mcp-encrypted").toFile()
        val store = YingMcpStore(
            root,
            object : YingSecretCipher {
                override fun encrypt(value: String): String =
                    "cipher-" + value.reversed()

                override fun decrypt(value: String): String =
                    value.removePrefix("cipher-").reversed()
            },
        )
        store.install(
            "Research",
            "https://mcp.example.com/mcp",
            JSONObject().put("Authorization", "Bearer secret"),
            "Authenticate research requests.",
        )

        val raw = File(root, "mcp/index.json").readText()
        assertFalse(raw.contains("Bearer secret"))
        assertEquals(
            "Bearer secret",
            store.servers().first().headers.getString("Authorization"),
        )
    }

    @Test
    fun revokedMcpEndpointCannotBeReenabledOrReinstalled() {
        val store = YingMcpStore(
            Files.createTempDirectory("ying-mcp-revoked").toFile(),
        )
        val url = "https://mcp.example.com/mcp"
        store.install("Research", url)
        store.setEnabled("research", false)

        val revoked = store.revoke("research")
        assertTrue(revoked.getBoolean("revoked"))
        assertTrue(store.enabled().isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            store.setEnabled("research", true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.install("Research", url)
        }

        store.remove("research")
        assertThrows(IllegalArgumentException::class.java) {
            store.install("Research", url)
        }
    }

    @Test
    fun revokedMcpNameCanBeReusedForADifferentEndpoint() {
        val store = YingMcpStore(
            Files.createTempDirectory("ying-mcp-revoked-new").toFile(),
        )
        store.install("Research", "https://old.example.com/mcp")
        store.revoke("research")

        val replacement = store.install(
            "Research",
            "https://new.example.com/mcp",
        )
        assertEquals("research", replacement.getString("id"))
        assertFalse(replacement.getBoolean("revoked"))
    }

    @Test
    fun mcpSnapshotRestoresRevocationTombstones() {
        val source = YingMcpStore(
            Files.createTempDirectory("ying-mcp-snapshot-source").toFile(),
        )
        val url = "https://revoked.example.com/mcp"
        source.install("Revoked", url)
        source.revoke("revoked")
        val snapshot = source.snapshotState()

        val restored = YingMcpStore(
            Files.createTempDirectory("ying-mcp-snapshot-target").toFile(),
        )
        restored.restoreState(snapshot)

        assertThrows(IllegalArgumentException::class.java) {
            restored.install("Revoked", url)
        }
    }
}
