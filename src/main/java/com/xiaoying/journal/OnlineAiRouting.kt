package com.xiaoying.journal

data class OnlineAiEndpoint(
    val profileId: String,
    val provider: String,
    val providerType: JournalModelProvider =
        JournalModelProvider.OPENAI_COMPATIBLE,
    val label: String,
    val apiKey: String,
    val baseUrl: String,
    val model: String,
    val capabilities: Set<JournalModelCapability>,
    val protocol: JournalModelProtocol,
    val contextLength: Int,
    val maxOutput: Int,
)

object OnlineAiRouting {
    const val DEEPSEEK_BASE_URL = "https://api.deepseek.com/v1"
    const val DEEPSEEK_MODEL = "deepseek-chat"
    const val MINIMAX_BASE_URL = "https://api.minimaxi.com/v1"
    const val MINIMAX_MODEL = "MiniMax-M3"

    fun resolve(
        settings: JournalSettings,
        preferredProvider: String = "",
        requiredCapabilities: Set<JournalModelCapability> = emptySet(),
        requiredContextTokens: Int = 0,
    ): OnlineAiEndpoint? =
        candidates(
            settings,
            preferredProvider,
            requiredCapabilities,
            requiredContextTokens,
        ).firstOrNull()

    fun candidates(
        settings: JournalSettings,
        preferredProvider: String = "",
        requiredCapabilities: Set<JournalModelCapability> = emptySet(),
        requiredContextTokens: Int = 0,
    ): List<OnlineAiEndpoint> {
        val available = connections(settings)
            .filter { connection ->
                connection.available &&
                    connection.profile.supports(requiredCapabilities) &&
                    connection.profile.contextLength >=
                    requiredContextTokens.coerceAtLeast(0)
            }
            .map(::endpoint)
        val preferred = preferredProvider.trim().lowercase()
        return available.sortedWith(
            compareBy<OnlineAiEndpoint> {
                if (it.profileId == preferred) 0 else 1
            }.thenBy { endpoint ->
                settings.modelProfiles
                    .firstOrNull {
                        it.profile.id == endpoint.profileId
                    }
                    ?.profile
                    ?.priority
                    ?: if (endpoint.profileId == "deepseek") 10 else
                        if (endpoint.profileId == "minimax") 20 else 100
            }.thenBy { it.label.lowercase() },
        )
    }

    internal fun connections(
        settings: JournalSettings,
    ): List<JournalModelConnection> {
        val profiles = settings.modelProfiles.toMutableList()
        fun addLegacy(id: String, key: String) {
            if (profiles.any { it.profile.id == id }) return
            if (key.isBlank()) return
            profiles += JournalModelConnection(
                JournalModelPresetCatalog.profile(id),
                key,
            )
        }
        addLegacy("deepseek", settings.deepSeekApiKey)
        addLegacy("minimax", settings.miniMaxApiKey)
        return profiles.distinctBy { it.profile.id }
    }

    internal fun endpoint(
        connection: JournalModelConnection,
    ): OnlineAiEndpoint =
        OnlineAiEndpoint(
            profileId = connection.profile.id,
            provider = connection.profile.id,
            providerType = connection.profile.provider,
            label = connection.profile.label,
            apiKey = connection.apiKey,
            baseUrl = connection.profile.baseUrl,
            model = connection.profile.model,
            capabilities = connection.profile.capabilities,
            protocol = connection.profile.protocol,
            contextLength = connection.profile.contextLength,
            maxOutput = connection.profile.maxOutput,
        )
}
