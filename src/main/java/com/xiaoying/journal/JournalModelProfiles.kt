package com.xiaoying.journal

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

enum class JournalModelCapability(val wireName: String) {
    TOOL_CALLING("tool_calling"),
    VISION("vision"),
    STRUCTURED_OUTPUT("structured_output"),
    ;

    companion object {
        fun parse(value: String): JournalModelCapability? =
            entries.firstOrNull { it.wireName == value.trim() }
    }
}

enum class JournalModelProtocol(val wireName: String) {
    OPENAI_CHAT("openai_chat"),
    OPENAI_RESPONSES("openai_responses"),
    ANTHROPIC_MESSAGES("anthropic_messages"),
    GEMINI_GENERATE_CONTENT("gemini_generate_content"),
    ;

    companion object {
        fun parse(value: String): JournalModelProtocol? =
            entries.firstOrNull { it.wireName == value.trim() }
    }
}

enum class JournalModelProvider(val wireName: String, val label: String) {
    DEEPSEEK("deepseek", "DeepSeek"),
    MINIMAX("minimax", "MiniMax"),
    OPENAI("openai", "OpenAI"),
    QWEN("qwen", "Qwen"),
    GEMINI("gemini", "Gemini"),
    ANTHROPIC("anthropic", "Claude"),
    DOUBAO("doubao", "Doubao"),
    MOONSHOT("moonshot", "Kimi"),
    OLLAMA("ollama", "Ollama"),
    LM_STUDIO("lmstudio", "LM Studio"),
    OPENAI_COMPATIBLE("openai_compatible", "Compatible API"),
    ;

    companion object {
        fun parse(value: String): JournalModelProvider? =
            entries.firstOrNull { it.wireName == value.trim() }
    }
}

data class JournalModelProfile(
    val id: String,
    val presetId: String,
    val label: String,
    val baseUrl: String,
    val model: String,
    val provider: JournalModelProvider =
        JournalModelProvider.OPENAI_COMPATIBLE,
    val enabled: Boolean,
    val apiKeyOptional: Boolean,
    val priority: Int,
    val capabilities: Set<JournalModelCapability>,
    val protocol: JournalModelProtocol = JournalModelProtocol.OPENAI_CHAT,
    val contextLength: Int = 32_768,
    val maxOutput: Int = 4_096,
) {
    fun supports(required: Set<JournalModelCapability>): Boolean =
        capabilities.containsAll(required)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("presetId", presetId)
        .put("label", label)
        .put("baseUrl", baseUrl)
        .put("model", model)
        .put("provider", provider.wireName)
        .put("enabled", enabled)
        .put("apiKeyOptional", apiKeyOptional)
        .put("priority", priority)
        .put("protocol", protocol.wireName)
        .put("contextLength", contextLength)
        .put("maxOutput", maxOutput)
        .put(
            "capabilities",
            JSONArray().apply {
                JournalModelCapability.entries.forEach { capability ->
                    if (capability in capabilities) put(capability.wireName)
                }
            },
        )
}

class JournalModelConnection(
    val profile: JournalModelProfile,
    val apiKey: String,
) {
    val available: Boolean
        get() = profile.enabled &&
            profile.baseUrl.isNotBlank() &&
            profile.model.isNotBlank() &&
            (apiKey.isNotBlank() || profile.apiKeyOptional)

    val availabilityCode: String
        get() = when {
            !profile.enabled -> "profile_disabled"
            profile.baseUrl.isBlank() -> "base_url_missing"
            profile.model.isBlank() -> "model_missing"
            apiKey.isBlank() && !profile.apiKeyOptional ->
                "credential_missing"
            else -> "available"
        }

    fun describe(): JSONObject = JSONObject(profile.toJson().toString())
        .put("credentialConfigured", apiKey.isNotBlank())
        .put("available", available)
        .put("availabilityCode", availabilityCode)

    override fun toString(): String =
        "JournalModelConnection(profile=${profile.id}, apiKey=[redacted])"
}

data class JournalModelPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val model: String,
    val provider: JournalModelProvider =
        JournalModelProvider.OPENAI_COMPATIBLE,
    val priority: Int,
    val apiKeyOptional: Boolean,
    val capabilities: Set<JournalModelCapability>,
    val protocol: JournalModelProtocol = JournalModelProtocol.OPENAI_CHAT,
    val contextLength: Int = 32_768,
    val maxOutput: Int = 4_096,
) {
    fun describe(): JSONObject = JSONObject()
        .put("id", id)
        .put("label", label)
        .put("baseUrl", baseUrl)
        .put("model", model)
        .put("provider", provider.wireName)
        .put("priority", priority)
        .put("apiKeyOptional", apiKeyOptional)
        .put("protocol", protocol.wireName)
        .put("contextLength", contextLength)
        .put("maxOutput", maxOutput)
        .put(
            "capabilities",
            JSONArray().apply {
                JournalModelCapability.entries.forEach { capability ->
                    if (capability in capabilities) put(capability.wireName)
                }
            },
        )
}

object JournalModelPresetCatalog {
    val presets: List<JournalModelPreset> = listOf(
        preset(
            "deepseek",
            "DeepSeek",
            "https://api.deepseek.com/v1",
            "deepseek-chat",
            10,
            structured = true,
            tools = true,
            contextLength = 64_000,
            maxOutput = 8_192,
        ),
        preset(
            "minimax",
            "MiniMax",
            "https://api.minimaxi.com/v1",
            "MiniMax-M3",
            20,
            structured = true,
            tools = true,
            vision = true,
            contextLength = 128_000,
            maxOutput = 8_192,
        ),
        preset(
            "openai",
            "OpenAI",
            "https://api.openai.com/v1",
            "gpt-4.1-mini",
            30,
            structured = true,
            tools = true,
            vision = true,
            protocol = JournalModelProtocol.OPENAI_RESPONSES,
            contextLength = 1_000_000,
            maxOutput = 32_768,
        ),
        preset(
            "qwen",
            "Qwen",
            "https://dashscope.aliyuncs.com/compatible-mode/v1",
            "qwen-plus",
            40,
            structured = true,
            tools = true,
            contextLength = 128_000,
            maxOutput = 8_192,
        ),
        preset(
            "gemini",
            "Gemini",
            "https://generativelanguage.googleapis.com/v1beta",
            "gemini-3.5-flash-lite",
            50,
            structured = true,
            tools = true,
            vision = true,
            protocol =
                JournalModelProtocol.GEMINI_GENERATE_CONTENT,
            contextLength = 1_000_000,
            maxOutput = 8_192,
        ),
        preset(
            "claude",
            "Claude",
            "https://api.anthropic.com/v1",
            "claude-sonnet-4-5",
            55,
            structured = true,
            tools = true,
            vision = true,
            protocol = JournalModelProtocol.ANTHROPIC_MESSAGES,
            contextLength = 200_000,
            maxOutput = 16_384,
        ),
        preset(
            "doubao",
            "Doubao",
            "https://ark.cn-beijing.volces.com/api/v3",
            "",
            60,
            structured = true,
            tools = true,
            contextLength = 32_768,
            maxOutput = 4_096,
        ),
        preset(
            "kimi",
            "Kimi",
            "https://api.moonshot.cn/v1",
            "kimi-k2.5",
            58,
            structured = true,
            tools = true,
            provider = JournalModelProvider.MOONSHOT,
            contextLength = 256_000,
            maxOutput = 8_192,
        ),
        preset(
            "ollama",
            "Ollama",
            "http://127.0.0.1:11434/v1",
            "llama3.2",
            70,
            structured = true,
            tools = true,
            apiKeyOptional = true,
            contextLength = 32_768,
            maxOutput = 4_096,
        ),
        preset(
            "lmstudio",
            "LM Studio",
            "http://127.0.0.1:1234/v1",
            "local-model",
            65,
            structured = true,
            tools = true,
            apiKeyOptional = true,
            contextLength = 32_768,
            maxOutput = 4_096,
        ),
        preset(
            "openai_compatible",
            "Compatible",
            "https://example.com/v1",
            "",
            100,
            structured = true,
            tools = true,
            apiKeyOptional = true,
            contextLength = 32_768,
            maxOutput = 4_096,
        ),
    )

    fun byId(id: String): JournalModelPreset? =
        presets.firstOrNull { it.id == id.trim() }

    fun profile(
        id: String,
        presetId: String = id,
    ): JournalModelProfile {
        val preset = byId(presetId)
            ?: throw IllegalArgumentException("Unknown model preset.")
        return JournalModelProfile(
            id = id.trim(),
            presetId = preset.id,
            label = preset.label,
            baseUrl = preset.baseUrl,
            model = preset.model,
            provider = preset.provider,
            enabled = true,
            apiKeyOptional = preset.apiKeyOptional,
            priority = preset.priority,
            capabilities = preset.capabilities,
            protocol = preset.protocol,
            contextLength = preset.contextLength,
            maxOutput = preset.maxOutput,
        )
    }

    private fun preset(
        id: String,
        label: String,
        baseUrl: String,
        model: String,
        priority: Int,
        structured: Boolean,
        tools: Boolean,
        vision: Boolean = false,
        provider: JournalModelProvider =
            JournalModelProvider.parse(id)
                ?: JournalModelProvider.OPENAI_COMPATIBLE,
        apiKeyOptional: Boolean = false,
        protocol: JournalModelProtocol =
            JournalModelProtocol.OPENAI_CHAT,
        contextLength: Int = 32_768,
        maxOutput: Int = 4_096,
    ): JournalModelPreset = JournalModelPreset(
        id = id,
        label = label,
        baseUrl = baseUrl,
        model = model,
        provider = provider,
        priority = priority,
        apiKeyOptional = apiKeyOptional,
        protocol = protocol,
        contextLength = contextLength,
        maxOutput = maxOutput,
        capabilities = buildSet {
            if (tools) add(JournalModelCapability.TOOL_CALLING)
            if (vision) add(JournalModelCapability.VISION)
            if (structured) add(JournalModelCapability.STRUCTURED_OUTPUT)
        },
    )
}

class JournalModelProfileStore(
    private val file: File,
    private val cipher: YingSecretCipher,
) {
    private val lock = locks.computeIfAbsent(
        file.absoluteFile.normalize().path,
    ) { Any() }

    fun connections(): List<JournalModelConnection> = synchronized(lock) {
        read().mapNotNull { item ->
            val profile = parseProfile(item) ?: return@mapNotNull null
            val encrypted = item.optString("credential")
            val credential = if (encrypted.isBlank()) {
                ""
            } else {
                runCatching { cipher.decrypt(encrypted) }.getOrDefault("")
            }
            JournalModelConnection(profile, credential)
        }.sortedWith(profileOrder)
    }

    fun describe(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            connections().forEach { put(it.describe()) }
        }
    }

    fun save(
        profile: JournalModelProfile,
        apiKey: String? = null,
    ): JournalModelConnection = synchronized(lock) {
        val clean = sanitize(profile)
        val items = read().toMutableList()
        val index = items.indexOfFirst { it.optString("id") == clean.id }
        val existingCredential = items.getOrNull(index)
            ?.optString("credential")
            .orEmpty()
        val credential = when {
            apiKey == null -> existingCredential
            apiKey.isBlank() -> ""
            else -> cipher.encrypt(apiKey.trim())
        }
        val item = clean.toJson().put("credential", credential)
        if (index >= 0) items[index] = item else items += item
        write(items)
        JournalModelConnection(clean, apiKey ?: decryptOrBlank(credential))
    }

    fun setEnabled(
        id: String,
        enabled: Boolean,
    ): JournalModelConnection? = update(id) {
        it.copy(enabled = enabled)
    }

    fun clearCredential(id: String): JournalModelConnection? =
        synchronized(lock) {
            val items = read().toMutableList()
            val index = items.indexOfFirst { it.optString("id") == id }
            if (index < 0) return null
            items[index] = JSONObject(items[index].toString())
                .put("credential", "")
            write(items)
            parseProfile(items[index])?.let {
                JournalModelConnection(it, "")
            }
        }

    fun remove(id: String): Boolean = synchronized(lock) {
        val items = read()
        val remaining = items.filterNot { it.optString("id") == id.trim() }
        if (remaining.size == items.size) return false
        write(remaining)
        true
    }

    private fun update(
        id: String,
        transform: (JournalModelProfile) -> JournalModelProfile,
    ): JournalModelConnection? = synchronized(lock) {
        val items = read().toMutableList()
        val index = items.indexOfFirst { it.optString("id") == id }
        if (index < 0) return null
        val current = parseProfile(items[index]) ?: return null
        val next = sanitize(transform(current))
        items[index] = next.toJson().put(
            "credential",
            items[index].optString("credential"),
        )
        write(items)
        JournalModelConnection(
            next,
            decryptOrBlank(items[index].optString("credential")),
        )
    }

    private fun decryptOrBlank(value: String): String =
        value.takeIf(String::isNotBlank)
            ?.let { runCatching { cipher.decrypt(it) }.getOrDefault("") }
            .orEmpty()

    private fun sanitize(profile: JournalModelProfile): JournalModelProfile {
        val id = profile.id.trim().take(64)
        require(id.matches(Regex("[A-Za-z0-9._-]+"))) {
            "Model profile ID is invalid."
        }
        val baseUrl = profile.baseUrl.trim().trimEnd('/')
        require(JournalLocalSecurity.isAllowedTransportUrl(baseUrl)) {
            "Model base URL must use HTTPS or a private/local HTTP address."
        }
        return profile.copy(
            id = id,
            presetId = profile.presetId.trim().take(32),
            label = profile.label.trim().take(80).ifBlank { id },
            baseUrl = baseUrl.take(500),
            model = profile.model.trim().take(160),
            priority = profile.priority.coerceIn(0, 10_000),
            contextLength = profile.contextLength.coerceIn(
                1_024,
                2_000_000,
            ),
            maxOutput = profile.maxOutput.coerceIn(128, 128_000),
        )
    }

    private fun parseProfile(item: JSONObject): JournalModelProfile? {
        val id = item.optString("id").trim()
        if (id.isBlank()) return null
        val storedCapabilities = buildSet {
            val values = item.optJSONArray("capabilities") ?: JSONArray()
            for (index in 0 until values.length()) {
                JournalModelCapability.parse(values.optString(index))
                    ?.let(::add)
            }
        }
        val presetId = item.optString("presetId")
        val storedModel = item.optString("model")
        val model = if (
            presetId == "gemini" &&
            storedModel.equals("gemini-2.5-flash", ignoreCase = true)
        ) {
            JournalModelPresetCatalog.byId("gemini")?.model
                ?: storedModel
        } else {
            storedModel
        }
        val preset = JournalModelPresetCatalog.byId(presetId)
            ?.takeIf { it.model.equals(model, ignoreCase = true) }
        val capabilities = if (
            item.has("capabilities") &&
            !item.isNull("capabilities")
        ) {
            storedCapabilities
        } else {
            preset?.capabilities.orEmpty()
        }
        val protocol =
            JournalModelProtocol.parse(item.optString("protocol"))
                ?: preset?.protocol
                ?: JournalModelProtocol.OPENAI_CHAT
        val provider =
            JournalModelProvider.parse(item.optString("provider"))
                ?: preset?.provider
                ?: JournalModelProvider.parse(presetId)
                ?: JournalModelProvider.OPENAI_COMPATIBLE
        val storedBaseUrl = item.optString("baseUrl")
        val baseUrl =
            if (
                preset?.id == "gemini" &&
                storedBaseUrl.trimEnd('/').endsWith("/openai")
            ) {
                preset.baseUrl
            } else {
                storedBaseUrl
            }
        return JournalModelProfile(
            id = id,
            presetId = presetId,
            label = item.optString("label").ifBlank { id },
            baseUrl = baseUrl,
            model = model,
            provider = provider,
            enabled = item.optBoolean("enabled", true),
            apiKeyOptional = item.optBoolean("apiKeyOptional", false),
            priority = item.optInt("priority", 100),
            capabilities = capabilities,
            protocol = protocol,
            contextLength = item.optInt(
                "contextLength",
                preset?.contextLength ?: 32_768,
            ),
            maxOutput = item.optInt(
                "maxOutput",
                preset?.maxOutput ?: 4_096,
            ),
        )
    }

    private fun read(): List<JSONObject> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val items = root.optJSONArray("profiles") ?: JSONArray()
            buildList {
                for (index in 0 until items.length()) {
                    items.optJSONObject(index)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<JSONObject>) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        val root = JSONObject()
            .put("version", 1)
            .put(
                "profiles",
                JSONArray().apply { items.forEach(::put) },
            )
        temporary.writeText(root.toString(), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            temporary.delete()
        }
    }

    companion object {
        private val locks = ConcurrentHashMap<String, Any>()
        val profileOrder: Comparator<JournalModelConnection> =
            compareBy<JournalModelConnection> {
                it.profile.priority
            }.thenBy { it.profile.label.lowercase() }
    }
}
