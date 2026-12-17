package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalModelProfilesTest {
    @Test
    fun minimaxM3DeclaresVisionForScreenshotReferences() {
        val profile = JournalModelPresetCatalog.profile("minimax")

        assertTrue(
            JournalModelCapability.VISION in profile.capabilities,
        )
        assertTrue(
            JournalModelCapability.STRUCTURED_OUTPUT in
                profile.capabilities,
        )
    }

    @Test
    fun persistsCapabilitiesAndRedactsCredentialFromDescription() {
        val root = Files.createTempDirectory("model-profiles").toFile()
        try {
            val store = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            )
            store.save(
                profile = profile(
                    id = "custom",
                    capabilities = setOf(
                        JournalModelCapability.TOOL_CALLING,
                        JournalModelCapability.VISION,
                        JournalModelCapability.STRUCTURED_OUTPUT,
                    ),
                ).copy(
                    protocol =
                        JournalModelProtocol.ANTHROPIC_MESSAGES,
                    contextLength = 200_000,
                    maxOutput = 16_384,
                ),
                apiKey = "secret-model-key",
            )

            val connection = store.connections().single()

            assertTrue(
                JournalModelCapability.TOOL_CALLING in
                    connection.profile.capabilities,
            )
            assertTrue(
                JournalModelCapability.VISION in
                    connection.profile.capabilities,
            )
            assertTrue(
                JournalModelCapability.STRUCTURED_OUTPUT in
                    connection.profile.capabilities,
            )
            assertEquals(
                JournalModelProtocol.ANTHROPIC_MESSAGES,
                connection.profile.protocol,
            )
            assertEquals(200_000, connection.profile.contextLength)
            assertEquals(16_384, connection.profile.maxOutput)
            assertEquals("secret-model-key", connection.apiKey)
            assertFalse(connection.toString().contains("secret-model-key"))
            assertFalse(
                store.describe().toString().contains("secret-model-key"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun blankApiKeyRetainsExistingCredential() {
        val root = Files.createTempDirectory("model-profile-retain").toFile()
        try {
            val file = File(root, "models.json")
            val store = JournalModelProfileStore(
                file,
                YingIdentitySecretCipher,
            )
            store.save(profile("deepseek"), "existing-key")

            store.save(
                profile("deepseek").copy(label = "DeepSeek updated"),
                apiKey = null,
            )

            val connection = JournalModelProfileStore(
                file,
                YingIdentitySecretCipher,
            ).connections().single()
            assertEquals("existing-key", connection.apiKey)
            assertEquals("DeepSeek updated", connection.profile.label)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun clearCredentialAndEnabledStatePersist() {
        val root = Files.createTempDirectory("model-profile-state").toFile()
        try {
            val file = File(root, "models.json")
            val store = JournalModelProfileStore(
                file,
                YingIdentitySecretCipher,
            )
            store.save(profile("openai"), "key")
            store.setEnabled("openai", false)
            store.clearCredential("openai")

            val reloaded = JournalModelProfileStore(
                file,
                YingIdentitySecretCipher,
            ).connections().single()
            assertFalse(reloaded.profile.enabled)
            assertEquals("", reloaded.apiKey)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun allRequiredPresetsHaveStableConnectionDefaults() {
        val ids = JournalModelPresetCatalog.presets.map { it.id }

        assertEquals(
            listOf(
                "deepseek",
                "minimax",
                "openai",
                "qwen",
                "gemini",
                "claude",
                "doubao",
                "kimi",
                "ollama",
                "lmstudio",
                "openai_compatible",
            ),
            ids,
        )
        JournalModelPresetCatalog.presets.forEach { preset ->
            assertTrue(preset.id.isNotBlank())
            assertTrue(preset.label.isNotBlank())
            assertTrue(preset.baseUrl.startsWith("http"))
        }
        assertTrue(
            JournalModelPresetCatalog.presets
                .first { it.id == "ollama" }
                .apiKeyOptional,
        )
        assertTrue(
            JournalModelPresetCatalog.presets
                .first { it.id == "lmstudio" }
                .apiKeyOptional,
        )
        assertEquals(
            JournalModelProtocol.OPENAI_RESPONSES,
            JournalModelPresetCatalog.byId("openai")?.protocol,
        )
        assertEquals(
            JournalModelProtocol.ANTHROPIC_MESSAGES,
            JournalModelPresetCatalog.byId("claude")?.protocol,
        )
        assertEquals(
            JournalModelProtocol.GEMINI_GENERATE_CONTENT,
            JournalModelPresetCatalog.byId("gemini")?.protocol,
        )
        assertEquals(
            JournalModelProvider.OPENAI,
            JournalModelPresetCatalog.byId("openai")?.provider,
        )
        assertEquals(
            JournalModelProvider.MOONSHOT,
            JournalModelPresetCatalog.byId("kimi")?.provider,
        )
        assertEquals(
            JournalModelProtocol.OPENAI_CHAT,
            JournalModelPresetCatalog.byId("qwen")?.protocol,
        )
    }

    @Test
    fun encryptedProductionShapeDoesNotContainPlaintext() {
        val encrypting = object : YingSecretCipher {
            override fun encrypt(value: String): String =
                "cipher:" + value.reversed()

            override fun decrypt(value: String): String =
                value.removePrefix("cipher:").reversed()
        }
        val root = Files.createTempDirectory("model-profile-cipher").toFile()
        try {
            val file = File(root, "models.json")
            val store = JournalModelProfileStore(file, encrypting)
            store.save(profile("qwen"), "plain-secret")
            val raw = file.readText()

            assertFalse(raw.contains("plain-secret"))
            assertTrue(raw.contains("cipher:"))
            assertNotEquals("", store.connections().single().apiKey)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun storedCapabilitiesRemainAuthoritativeOverPresetDefaults() {
        val root = Files.createTempDirectory("model-profile-capabilities")
            .toFile()
        try {
            val store = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            )
            val minimax = JournalModelPresetCatalog.profile("minimax")
                .copy(
                    capabilities = setOf(
                        JournalModelCapability.STRUCTURED_OUTPUT,
                        JournalModelCapability.TOOL_CALLING,
                    ),
                )
            store.save(minimax, "key")

            val loaded = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            ).connections().single().profile

            assertFalse(
                JournalModelCapability.VISION in loaded.capabilities,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun reportsStableAvailabilityCodeWithoutExposingCredentials() {
        val profile = JournalModelPresetCatalog.profile("openai")
        val missing = JournalModelConnection(profile, "")

        assertEquals("credential_missing", missing.availabilityCode)
        assertFalse(
            missing.describe().toString().contains("secret-model-key"),
        )
        assertEquals(
            "openai",
            missing.describe().getString("provider"),
        )
    }

    @Test
    fun migratesLegacyGeminiOpenAiCompatibilityBaseUrl() {
        val root = Files.createTempDirectory("model-profile-gemini").toFile()
        try {
            val store = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            )
            store.save(
                JournalModelPresetCatalog.profile("gemini").copy(
                    baseUrl =
                        "https://generativelanguage.googleapis.com/" +
                            "v1beta/openai",
                ),
                "key",
            )

            val loaded = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            ).connections().single().profile

            assertEquals(
                "https://generativelanguage.googleapis.com/v1beta",
                loaded.baseUrl,
            )
            assertEquals(
                JournalModelProtocol.GEMINI_GENERATE_CONTENT,
                loaded.protocol,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun migratesRetiredGeminiFlashModelName() {
        val root = Files.createTempDirectory("model-profile-gemini-model")
            .toFile()
        try {
            val store = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            )
            store.save(
                JournalModelPresetCatalog.profile("gemini").copy(
                    model = "gemini-2.5-flash",
                ),
                "key",
            )

            val loaded = JournalModelProfileStore(
                File(root, "models.json"),
                YingIdentitySecretCipher,
            ).connections().single().profile

            assertEquals(
                "gemini-3.5-flash-lite",
                loaded.model,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private fun profile(
        id: String,
        capabilities: Set<JournalModelCapability> = setOf(
            JournalModelCapability.STRUCTURED_OUTPUT,
        ),
    ): JournalModelProfile = JournalModelProfile(
        id = id,
        presetId = id,
        label = id.replaceFirstChar(Char::uppercase),
        baseUrl = "https://$id.example/v1",
        model = "$id-model",
        enabled = true,
        apiKeyOptional = false,
        priority = 100,
        capabilities = capabilities,
    )
}
