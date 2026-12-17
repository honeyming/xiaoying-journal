package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineAiRoutingTest {
    @Test
    fun prefersDirectDeepSeekWhenBothKeysExist() {
        val endpoint = OnlineAiRouting.resolve(
            settings(
                deepSeekKey = "deepseek-key",
                miniMaxKey = "minimax-key",
            ),
        )

        assertEquals("deepseek", endpoint?.provider)
        assertEquals("deepseek-chat", endpoint?.model)
        assertEquals("https://api.deepseek.com/v1", endpoint?.baseUrl)
        assertEquals(
            JournalModelProvider.DEEPSEEK,
            endpoint?.providerType,
        )
    }

    @Test
    fun selectedMiniMaxOverridesDeepSeekOrder() {
        val endpoint = OnlineAiRouting.resolve(
            settings(
                deepSeekKey = "deepseek-key",
                miniMaxKey = "minimax-key",
            ),
            preferredProvider = "minimax",
        )

        assertEquals("minimax", endpoint?.provider)
        assertEquals("MiniMax-M3", endpoint?.model)
    }

    @Test
    fun selectedProviderWithoutItsKeyFallsBackToTheAvailableProvider() {
        val endpoints = OnlineAiRouting.candidates(
            settings(deepSeekKey = "deepseek-key"),
            preferredProvider = "minimax",
        )

        assertEquals(1, endpoints.size)
        assertEquals("deepseek", endpoints.first().provider)
    }

    @Test
    fun ordersThePreferredProviderBeforeTheFallbackProvider() {
        val providers = OnlineAiRouting.candidates(
            settings(
                deepSeekKey = "deepseek-key",
                miniMaxKey = "minimax-key",
            ),
            preferredProvider = "minimax",
        ).map { it.provider }

        assertEquals(listOf("minimax", "deepseek"), providers)
    }

    @Test
    fun usesDirectMiniMaxWhenOnlyThatKeyExists() {
        val endpoint = OnlineAiRouting.resolve(
            settings(miniMaxKey = "minimax-key"),
        )

        assertEquals("minimax", endpoint?.provider)
        assertEquals("MiniMax-M3", endpoint?.model)
        assertEquals("https://api.minimaxi.com/v1", endpoint?.baseUrl)
    }

    @Test
    fun returnsNoEndpointWithoutAKey() {
        assertNull(OnlineAiRouting.resolve(settings()))
    }

    @Test
    fun prefersConfiguredProfileAndFiltersByStructuredOutput() {
        val profiles = listOf(
            connection(
                id = "plain-chat",
                priority = 1,
                capabilities = emptySet(),
                apiKey = "plain-key",
            ),
            connection(
                id = "structured",
                priority = 20,
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                ),
                apiKey = "structured-key",
            ),
        )

        val candidates = OnlineAiRouting.candidates(
            settings(profiles = profiles),
            preferredProvider = "plain-chat",
            requiredCapabilities = setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
            ),
        )

        assertEquals(listOf("structured"), candidates.map { it.profileId })
    }

    @Test
    fun preferredCompatibleProfileMovesBeforeFallbacks() {
        val profiles = listOf(
            connection(
                id = "deepseek",
                priority = 10,
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                ),
                apiKey = "deepseek-key",
            ),
            connection(
                id = "openai",
                priority = 30,
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                    JournalModelCapability.VISION,
                ),
                apiKey = "openai-key",
            ),
        )

        val candidates = OnlineAiRouting.candidates(
            settings(profiles = profiles),
            preferredProvider = "openai",
            requiredCapabilities = setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
            ),
        )

        assertEquals(
            listOf("openai", "deepseek"),
            candidates.map { it.profileId },
        )
        assertTrue(
            JournalModelCapability.VISION in
                candidates.first().capabilities,
        )
    }

    @Test
    fun optionalKeyProfileIsAvailableForOllama() {
        val endpoint = OnlineAiRouting.resolve(
            settings(
                profiles = listOf(
                    connection(
                        id = "ollama",
                        priority = 70,
                        capabilities = setOf(
                            JournalModelCapability.STRUCTURED_OUTPUT,
                        ),
                        apiKey = "",
                        apiKeyOptional = true,
                    ),
                ),
            ),
        )

        assertEquals("ollama", endpoint?.profileId)
        assertEquals("", endpoint?.apiKey)
    }

    @Test
    fun disabledProfilesAreNeverRouted() {
        val candidates = OnlineAiRouting.candidates(
            settings(
                profiles = listOf(
                    connection(
                        id = "disabled",
                        priority = 1,
                        capabilities = setOf(
                            JournalModelCapability.STRUCTURED_OUTPUT,
                        ),
                        apiKey = "key",
                        enabled = false,
                    ),
                ),
            ),
        )

        assertTrue(candidates.isEmpty())
    }

    @Test
    fun filtersProfilesThatCannotHoldTheRequiredContext() {
        val profiles = listOf(
            connection(
                id = "small",
                priority = 1,
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                ),
                apiKey = "small-key",
                contextLength = 16_000,
            ),
            connection(
                id = "large",
                priority = 20,
                capabilities = setOf(
                    JournalModelCapability.STRUCTURED_OUTPUT,
                ),
                apiKey = "large-key",
                contextLength = 128_000,
            ),
        )

        val candidates = OnlineAiRouting.candidates(
            settings(profiles = profiles),
            preferredProvider = "small",
            requiredCapabilities = setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
            ),
            requiredContextTokens = 20_000,
        )

        assertEquals(listOf("large"), candidates.map { it.profileId })
    }

    @Test
    fun taskRoutesOverrideThePrimaryOnlyForTheirOwnTask() {
        val settings = settings(
            preferredModelProfileId = "deepseek",
            modelTaskRoutes = mapOf(
                JournalAiTask.EDITOR to "openai",
                JournalAiTask.IMAGE to "minimax",
            ),
        )

        assertEquals(
            "openai",
            settings.modelProfileIdFor(JournalAiTask.EDITOR),
        )
        assertEquals(
            "minimax",
            settings.modelProfileIdFor(JournalAiTask.IMAGE),
        )
        assertEquals(
            "deepseek",
            settings.modelProfileIdFor(JournalAiTask.DOCUMENT),
        )
    }

    @Test
    fun taskRequirementsMatchTheirExecutionCapabilities() {
        assertEquals(
            setOf(JournalModelCapability.STRUCTURED_OUTPUT),
            JournalAiTask.EDITOR.requiredCapabilities,
        )
        assertEquals(
            setOf(JournalModelCapability.STRUCTURED_OUTPUT),
            JournalAiTask.SUMMARY.requiredCapabilities,
        )
        assertEquals(
            setOf(JournalModelCapability.STRUCTURED_OUTPUT),
            JournalAiTask.DOCUMENT.requiredCapabilities,
        )
        assertEquals(
            setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
                JournalModelCapability.TOOL_CALLING,
            ),
            JournalAiTask.YING.requiredCapabilities,
        )
        assertEquals(
            setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
                JournalModelCapability.TOOL_CALLING,
                JournalModelCapability.VISION,
            ),
            JournalAiTask.YING_VISION.requiredCapabilities,
        )
        assertEquals(
            setOf(JournalModelCapability.VISION),
            JournalAiTask.IMAGE.requiredCapabilities,
        )
    }

    private fun settings(
        deepSeekKey: String = "",
        miniMaxKey: String = "",
        profiles: List<JournalModelConnection> = emptyList(),
        preferredModelProfileId: String = "",
        modelTaskRoutes: Map<JournalAiTask, String> = emptyMap(),
    ) = JournalSettings(
        serverUrl = "",
        tailscaleUrl = "",
        token = "",
        deviceName = "test",
        deepSeekApiKey = deepSeekKey,
        miniMaxApiKey = miniMaxKey,
        modelProfiles = profiles,
        preferredModelProfileId = preferredModelProfileId,
        modelTaskRoutes = modelTaskRoutes,
    )

    private fun connection(
        id: String,
        priority: Int,
        capabilities: Set<JournalModelCapability>,
        apiKey: String,
        enabled: Boolean = true,
        apiKeyOptional: Boolean = false,
        contextLength: Int = 32_768,
    ): JournalModelConnection = JournalModelConnection(
        JournalModelProfile(
            id = id,
            presetId = id,
            label = id,
            baseUrl = "https://$id.example/v1",
            model = "$id-model",
            enabled = enabled,
            apiKeyOptional = apiKeyOptional,
            priority = priority,
            capabilities = capabilities,
            contextLength = contextLength,
        ),
        apiKey,
    )
}
