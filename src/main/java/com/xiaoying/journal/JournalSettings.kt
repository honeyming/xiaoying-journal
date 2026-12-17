package com.xiaoying.journal

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.SecureRandom
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

enum class JournalAiTask(
    val wireName: String,
    val label: String,
    val requiredCapabilities: Set<JournalModelCapability>,
) {
    EDITOR(
        "editor",
        "Post editor",
        setOf(JournalModelCapability.STRUCTURED_OUTPUT),
    ),
    SUMMARY(
        "summary",
        "Quick summary",
        setOf(JournalModelCapability.STRUCTURED_OUTPUT),
    ),
    DOCUMENT(
        "document",
        "Documents",
        setOf(JournalModelCapability.STRUCTURED_OUTPUT),
    ),
    YING(
        "ying",
        "Ying tools",
        setOf(
            JournalModelCapability.STRUCTURED_OUTPUT,
            JournalModelCapability.TOOL_CALLING,
        ),
    ),
    YING_VISION(
        "ying_vision",
        "Ying with images",
        setOf(
            JournalModelCapability.STRUCTURED_OUTPUT,
            JournalModelCapability.TOOL_CALLING,
            JournalModelCapability.VISION,
        ),
    ),
    IMAGE(
        "image",
        "Image tasks",
        setOf(JournalModelCapability.VISION),
    ),
    ;

    companion object {
        fun parse(value: String): JournalAiTask? =
            entries.firstOrNull { it.wireName == value.trim() }
    }
}

data class JournalSettings(
    val serverUrl: String,
    val tailscaleUrl: String,
    val token: String,
    val deviceName: String,
    val preferTailscale: Boolean = false,
    val deepSeekApiKey: String = "",
    val yingCloudConsent: Boolean = false,
    val miniMaxApiKey: String = "",
    val hideInBackground: Boolean = false,
    val blockScreenshots: Boolean = false,
    val mcpReadEnabled: Boolean = false,
    val mcpReadToken: String = "",
    val modelProfiles: List<JournalModelConnection> = emptyList(),
    val preferredModelProfileId: String = "",
    val modelTaskRoutes: Map<JournalAiTask, String> = emptyMap(),
    val aiEnabled: Boolean = true,
    val weatherLatitude: Double? = null,
    val weatherLongitude: Double? = null,
    val weatherLocationName: String = "",
    val language: String = "system",
) {
    val serverUrls: List<String>
        get() = (
            if (preferTailscale) listOf(tailscaleUrl, serverUrl)
            else listOf(serverUrl, tailscaleUrl)
            )
            .map { it.trim().trimEnd('/') }
            .filter { JournalLocalSecurity.isAllowedTransportUrl(it) }
            .distinct()

    val isConfigured: Boolean
        get() = serverUrls.isNotEmpty() && token.isNotBlank()

    val hasDeepSeekFallback: Boolean
        get() = deepSeekApiKey.isNotBlank()

    val weatherConfigured: Boolean
        get() = isValidWeatherCoordinates(
            weatherLatitude,
            weatherLongitude,
        )

    fun modelProfileIdFor(task: JournalAiTask): String =
        modelTaskRoutes[task]
            .orEmpty()
            .trim()
            .ifBlank { preferredModelProfileId }

    companion object {
        private const val PREFS = "journal-settings"
        private const val KEY_SERVER = "server_url"
        private const val KEY_TAILSCALE = "tailscale_url"
        private const val KEY_TOKEN = "lan_token"
        private const val KEY_TOKEN_CIPHERTEXT =
            "lan_token_ciphertext"
        private const val KEY_TOKEN_IV = "lan_token_iv"
        private const val KEY_DEVICE = "device_name"
        private const val KEY_DEEPSEEK_CIPHERTEXT = "deepseek_api_key_ciphertext"
        private const val KEY_DEEPSEEK_IV = "deepseek_api_key_iv"
        private const val KEY_MINIMAX_CIPHERTEXT = "minimax_api_key_ciphertext"
        private const val KEY_MINIMAX_IV = "minimax_api_key_iv"
        private const val KEY_MCP_READ_ENABLED = "mcp_read_enabled"
        private const val KEY_MCP_READ_CIPHERTEXT = "mcp_read_token_ciphertext"
        private const val KEY_MCP_READ_IV = "mcp_read_token_iv"
        private const val KEY_AMAP_ENABLED = "amap_enabled"
        private const val KEY_AMAP_KEY = "amap_key"
        private const val KEY_HIDE_IN_BACKGROUND = "hide_in_background"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_YING_CLOUD_CONSENT = "ying_cloud_consent"
        private const val KEY_AI_ENABLED = "ai_enabled"
        private const val KEY_WEATHER_LATITUDE = "weather_latitude"
        private const val KEY_WEATHER_LONGITUDE = "weather_longitude"
        private const val KEY_WEATHER_LOCATION = "weather_location_name"
        private const val KEY_LANGUAGE = "ui_language"
        private const val KEY_PREFERRED_MODEL_PROFILE =
            "preferred_model_profile"
        private const val KEY_MODEL_TASK_ROUTE_PREFIX =
            "model_task_route_"
        private const val MODEL_PROFILES_FILE =
            "journal-model-profiles.json"
        private const val KEY_STORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "xiaoying-journal-deepseek-fallback"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        fun load(context: Context): JournalSettings {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val connectivity = context.getSystemService(
                Context.CONNECTIVITY_SERVICE,
            ) as ConnectivityManager
            val capabilities = connectivity.activeNetwork?.let {
                connectivity.getNetworkCapabilities(it)
            }
            val onWifi = capabilities?.hasTransport(
                NetworkCapabilities.TRANSPORT_WIFI,
            ) == true
            val mcpToken = loadEncryptedKey(
                prefs,
                KEY_MCP_READ_CIPHERTEXT,
                KEY_MCP_READ_IV,
            )
            val deepSeekKey = loadDeepSeekKey(prefs)
            val miniMaxKey = loadMiniMaxKey(prefs)
            val profiles = loadModelConnections(
                context,
                deepSeekKey,
                miniMaxKey,
            )
            return JournalSettings(
                serverUrl = prefs.getString(KEY_SERVER, "")!!.trimEnd('/'),
                tailscaleUrl = prefs.getString(KEY_TAILSCALE, "")!!.trimEnd('/'),
                token = loadLanToken(prefs),
                deviceName = prefs.getString(
                    KEY_DEVICE,
                    Build.MODEL.trim().ifBlank { "This phone" },
                )!!,
                // Prefer the direct LAN path whenever Wi-Fi is present, even
                // when Tailscale is also active. The VPN path remains fallback.
                preferTailscale = !onWifi,
                deepSeekApiKey = deepSeekKey,
                yingCloudConsent = prefs.getBoolean(
                    KEY_YING_CLOUD_CONSENT,
                    true,
                ),
                miniMaxApiKey = miniMaxKey,
                hideInBackground = prefs.getBoolean(
                    KEY_HIDE_IN_BACKGROUND,
                    false,
                ),
                blockScreenshots = prefs.getBoolean(
                    KEY_BLOCK_SCREENSHOTS,
                    false,
                ),
                mcpReadEnabled = prefs.getBoolean(
                    KEY_MCP_READ_ENABLED,
                    false,
                ),
                mcpReadToken = mcpToken,
                modelProfiles = profiles,
                preferredModelProfileId = prefs.getString(
                    KEY_PREFERRED_MODEL_PROFILE,
                    "",
                ).orEmpty().trim(),
                modelTaskRoutes = buildMap {
                    JournalAiTask.entries.forEach { task ->
                        prefs.getString(
                            taskPreferenceKey(task),
                            "",
                        )
                            .orEmpty()
                            .trim()
                            .takeIf(String::isNotBlank)
                            ?.let { put(task, it) }
                    }
                },
                aiEnabled = prefs.getBoolean(KEY_AI_ENABLED, true),
                weatherLatitude = prefs.getString(
                    KEY_WEATHER_LATITUDE,
                    "",
                ).orEmpty().toDoubleOrNull(),
                weatherLongitude = prefs.getString(
                    KEY_WEATHER_LONGITUDE,
                    "",
                ).orEmpty().toDoubleOrNull(),
                weatherLocationName = prefs.getString(
                    KEY_WEATHER_LOCATION,
                    "",
                ).orEmpty().trim(),
                language = normalizeLanguage(
                    prefs.getString(KEY_LANGUAGE, "system").orEmpty(),
                ),
            )
        }

        fun isValidWeatherCoordinates(
            latitude: Double?,
            longitude: Double?,
        ): Boolean =
            latitude != null &&
                longitude != null &&
                latitude.isFinite() &&
                longitude.isFinite() &&
                latitude in -90.0..90.0 &&
                longitude in -180.0..180.0

        fun normalizeLanguage(value: String): String = when (
            value.trim().lowercase()
        ) {
            "zh", "zh-cn", "zh_cn" -> "zh-CN"
            "en", "en-us", "en_us" -> "en"
            else -> "system"
        }

        fun enableMcpRead(context: Context): String {
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            var token = loadEncryptedKey(
                prefs,
                KEY_MCP_READ_CIPHERTEXT,
                KEY_MCP_READ_IV,
            )
            if (token.isBlank()) {
                token = newMcpReadToken()
                saveEncryptedKey(
                    prefs,
                    KEY_MCP_READ_CIPHERTEXT,
                    KEY_MCP_READ_IV,
                    token,
                )
            }
            setMcpReadEnabled(context, true)
            return token
        }

        fun rotateMcpReadToken(context: Context): String {
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            val token = newMcpReadToken()
            saveEncryptedKey(
                prefs,
                KEY_MCP_READ_CIPHERTEXT,
                KEY_MCP_READ_IV,
                token,
            )
            setMcpReadEnabled(context, true)
            return token
        }

        fun disableMcpRead(context: Context) {
            setMcpReadEnabled(context, false)
        }

        fun setMcpReadEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_MCP_READ_ENABLED, enabled)
                .apply()
        }

        fun saveYingCloudConsent(
            context: Context,
            enabled: Boolean,
        ) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_YING_CLOUD_CONSENT, enabled)
                .apply()
        }

        fun setAiEnabled(
            context: Context,
            enabled: Boolean,
        ) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AI_ENABLED, enabled)
                .apply()
        }

        fun saveWeatherLocation(
            context: Context,
            latitude: Double,
            longitude: Double,
            locationName: String,
        ): Boolean {
            if (!isValidWeatherCoordinates(latitude, longitude)) {
                return false
            }
            val cleanName = locationName.trim().take(80)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_WEATHER_LATITUDE, latitude.toString())
                .putString(KEY_WEATHER_LONGITUDE, longitude.toString())
                .putString(KEY_WEATHER_LOCATION, cleanName)
                .apply()
            return true
        }

        fun clearWeatherLocation(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_WEATHER_LATITUDE)
                .remove(KEY_WEATHER_LONGITUDE)
                .remove(KEY_WEATHER_LOCATION)
                .apply()
        }

        fun saveLanguage(context: Context, language: String): Boolean {
            val clean = normalizeLanguage(language)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE, clean)
                .apply()
            return true
        }

        fun save(
            context: Context,
            serverUrl: String,
            tailscaleUrl: String,
            token: String,
            deviceName: String,
            deepSeekApiKey: String,
        ) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs
                .edit()
                .putString(KEY_SERVER, serverUrl.trim().trimEnd('/'))
                .putString(KEY_TAILSCALE, tailscaleUrl.trim().trimEnd('/'))
                .putString(KEY_DEVICE, deviceName.trim())
                .apply()
            saveLanToken(prefs, token)
            if (deepSeekApiKey.isNotBlank()) {
                saveDeepSeekKey(prefs, deepSeekApiKey.trim())
                saveBuiltInModelProfile(
                    context,
                    "deepseek",
                    deepSeekApiKey.trim(),
                )
            }
        }

        fun clearDeepSeekKey(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_DEEPSEEK_CIPHERTEXT)
                .remove(KEY_DEEPSEEK_IV)
                .apply()
            modelProfileStore(context).clearCredential("deepseek")
        }

        fun saveMiniMaxKey(context: Context, apiKey: String) {
            val clean = apiKey.trim()
            if (clean.isBlank()) return
            saveEncryptedKey(
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                KEY_MINIMAX_CIPHERTEXT,
                KEY_MINIMAX_IV,
                clean,
            )
            saveBuiltInModelProfile(context, "minimax", clean)
        }

        fun clearMiniMaxKey(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_MINIMAX_CIPHERTEXT)
                .remove(KEY_MINIMAX_IV)
                .apply()
            modelProfileStore(context).clearCredential("minimax")
        }

        fun saveDeepSeekKey(context: Context, apiKey: String) {
            val clean = apiKey.trim()
            if (clean.isBlank()) return
            saveDeepSeekKey(
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                clean,
            )
            saveBuiltInModelProfile(context, "deepseek", clean)
        }

        fun listModelProfiles(context: Context): JSONArray {
            val profiles = loadModelConnections(
                context,
                loadDeepSeekKey(
                    context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE,
                    ),
                ),
                loadMiniMaxKey(
                    context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE,
                    ),
                ),
            )
            return JSONArray().apply {
                profiles.forEach { put(it.describe()) }
            }
        }

        fun saveModelProfile(
            context: Context,
            requestJson: String,
        ): JSONArray {
            val request = JSONObject(requestJson)
            val id = request.optString("id").trim()
            require(id.isNotBlank()) { "Model profile ID is required." }
            val capabilities = buildSet {
                val values = request.optJSONArray("capabilities")
                    ?: JSONArray()
                for (index in 0 until values.length()) {
                    JournalModelCapability
                        .parse(values.optString(index))
                        ?.let(::add)
                }
            }
            val presetId = request.optString("presetId")
                .ifBlank { id }
            val preset = JournalModelPresetCatalog.byId(presetId)
            val profile = JournalModelProfile(
                id = id,
                presetId = presetId,
                label = request.optString("label"),
                baseUrl = request.optString("baseUrl"),
                model = request.optString("model"),
                provider =
                    JournalModelProvider.parse(
                        request.optString("provider"),
                    )
                        ?: preset?.provider
                        ?: JournalModelProvider.OPENAI_COMPATIBLE,
                enabled = request.optBoolean("enabled", true),
                apiKeyOptional = request.optBoolean(
                    "apiKeyOptional",
                    false,
                ),
                priority = request.optInt("priority", 100),
                capabilities = capabilities,
                protocol =
                    JournalModelProtocol.parse(
                        request.optString("protocol"),
                    )
                        ?: preset?.protocol
                        ?: JournalModelProtocol.OPENAI_CHAT,
                contextLength = request.optInt(
                    "contextLength",
                    preset?.contextLength ?: 32_768,
                ),
                maxOutput = request.optInt(
                    "maxOutput",
                    preset?.maxOutput ?: 4_096,
                ),
            )
            val apiKey = request.optString("apiKey")
                .trim()
                .takeIf(String::isNotBlank)
            modelProfileStore(context).save(profile, apiKey)
            if (profile.presetId == "deepseek" && apiKey != null) {
                saveDeepSeekKey(
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                    apiKey,
                )
            } else if (profile.presetId == "minimax" && apiKey != null) {
                saveEncryptedKey(
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                    KEY_MINIMAX_CIPHERTEXT,
                    KEY_MINIMAX_IV,
                    apiKey,
                )
            }
            return listModelProfiles(context)
        }

        fun deleteModelProfile(
            context: Context,
            id: String,
        ): JSONArray {
            modelProfileStore(context).remove(id)
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            if (id == "deepseek") {
                prefs.edit()
                    .remove(KEY_DEEPSEEK_CIPHERTEXT)
                    .remove(KEY_DEEPSEEK_IV)
                    .apply()
            } else if (id == "minimax") {
                prefs.edit()
                    .remove(KEY_MINIMAX_CIPHERTEXT)
                    .remove(KEY_MINIMAX_IV)
                    .apply()
            }
            val routeEditor = prefs.edit()
            if (prefs.getString(KEY_PREFERRED_MODEL_PROFILE, "") == id) {
                routeEditor.remove(KEY_PREFERRED_MODEL_PROFILE)
            }
            JournalAiTask.entries.forEach { task ->
                val key = taskPreferenceKey(task)
                if (prefs.getString(key, "") == id) {
                    routeEditor.remove(key)
                }
            }
            routeEditor.apply()
            return listModelProfiles(context)
        }

        fun clearModelProfileCredential(
            context: Context,
            id: String,
        ): JSONArray {
            when (id) {
                "deepseek" -> clearDeepSeekKey(context)
                "minimax" -> clearMiniMaxKey(context)
                else -> modelProfileStore(context).clearCredential(id)
            }
            return listModelProfiles(context)
        }

        fun setPreferredModelProfile(
            context: Context,
            id: String,
        ): JSONArray {
            val clean = id.trim()
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            val profiles = loadModelConnections(
                context,
                loadDeepSeekKey(prefs),
                loadMiniMaxKey(prefs),
            )
            val connection = profiles.firstOrNull {
                it.profile.id == clean
            }
            require(connection != null && connection.available) {
                "Model profile is not available."
            }
            prefs.edit()
                .putString(KEY_PREFERRED_MODEL_PROFILE, clean)
                .apply()
            return listModelProfiles(context)
        }

        fun setTaskModelProfile(
            context: Context,
            task: JournalAiTask,
            id: String,
        ): JSONArray {
            val clean = id.trim()
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            if (clean.isBlank()) {
                prefs.edit()
                    .remove(taskPreferenceKey(task))
                    .apply()
                return listModelProfiles(context)
            }
            val profiles = loadModelConnections(
                context,
                loadDeepSeekKey(prefs),
                loadMiniMaxKey(prefs),
            )
            val connection = profiles.firstOrNull {
                it.profile.id == clean
            }
            require(
                connection != null &&
                    connection.available &&
                    connection.profile.supports(
                        task.requiredCapabilities,
                    ),
            ) {
                "Model profile does not support this AI task."
            }
            prefs.edit()
                .putString(taskPreferenceKey(task), clean)
                .apply()
            return listModelProfiles(context)
        }

        fun savePrivacy(
            context: Context,
            hideInBackground: Boolean,
            blockScreenshots: Boolean,
        ) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HIDE_IN_BACKGROUND, hideInBackground)
                .putBoolean(KEY_BLOCK_SCREENSHOTS, blockScreenshots)
                .apply()
        }

        fun loadCachedAmapConfig(
            context: Context,
        ): Pair<Boolean, String>? {
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE,
            )
            val enabled = prefs.getBoolean(KEY_AMAP_ENABLED, false)
            val key = prefs.getString(KEY_AMAP_KEY, "").orEmpty().trim()
            return key.takeIf { enabled && it.isNotBlank() }
                ?.let { true to it }
        }

        fun saveCachedAmapConfig(
            context: Context,
            enabled: Boolean,
            key: String,
        ) {
            if (!enabled || key.isBlank()) return
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AMAP_ENABLED, true)
                .putString(KEY_AMAP_KEY, key.trim())
                .apply()
        }

        private fun saveDeepSeekKey(
            prefs: android.content.SharedPreferences,
            apiKey: String,
        ) {
            saveEncryptedKey(
                prefs,
                KEY_DEEPSEEK_CIPHERTEXT,
                KEY_DEEPSEEK_IV,
                apiKey,
            )
        }

        private fun saveLanToken(
            prefs: android.content.SharedPreferences,
            token: String,
        ) {
            val clean = token.trim()
            if (clean.isBlank()) {
                prefs.edit()
                    .remove(KEY_TOKEN)
                    .remove(KEY_TOKEN_CIPHERTEXT)
                    .remove(KEY_TOKEN_IV)
                    .apply()
                return
            }
            saveEncryptedKey(
                prefs,
                KEY_TOKEN_CIPHERTEXT,
                KEY_TOKEN_IV,
                clean,
            )
            prefs.edit().remove(KEY_TOKEN).apply()
        }

        private fun loadLanToken(
            prefs: android.content.SharedPreferences,
        ): String {
            val encrypted = loadEncryptedKey(
                prefs,
                KEY_TOKEN_CIPHERTEXT,
                KEY_TOKEN_IV,
            )
            if (encrypted.isNotBlank()) return encrypted
            val legacy = prefs.getString(KEY_TOKEN, "")
                .orEmpty()
                .trim()
            if (legacy.isBlank()) return ""
            return runCatching {
                saveLanToken(prefs, legacy)
                legacy
            }.getOrDefault(legacy)
        }

        private fun modelProfileStore(
            context: Context,
        ): JournalModelProfileStore = JournalModelProfileStore(
            File(context.filesDir, MODEL_PROFILES_FILE),
            AndroidYingSecretCipher(),
        )

        private fun taskPreferenceKey(task: JournalAiTask): String =
            KEY_MODEL_TASK_ROUTE_PREFIX + task.wireName

        private fun saveBuiltInModelProfile(
            context: Context,
            id: String,
            apiKey: String,
        ) {
            val store = modelProfileStore(context)
            val existing = store.connections()
                .firstOrNull { it.profile.id == id }
            val profile = existing?.profile
                ?: JournalModelPresetCatalog.profile(id)
            store.save(profile, apiKey)
        }

        private fun loadModelConnections(
            context: Context,
            deepSeekKey: String,
            miniMaxKey: String,
        ): List<JournalModelConnection> {
            val stored = modelProfileStore(context).connections()
                .toMutableList()
            listOf(
                "deepseek" to deepSeekKey,
                "minimax" to miniMaxKey,
            ).forEach { (id, key) ->
                val index = stored.indexOfFirst {
                    it.profile.id == id
                }
                if (index < 0) {
                    stored += JournalModelConnection(
                        JournalModelPresetCatalog.profile(id),
                        key,
                    )
                } else if (
                    key.isNotBlank() &&
                    stored[index].apiKey.isBlank()
                ) {
                    stored[index] = JournalModelConnection(
                        stored[index].profile,
                        key,
                    )
                }
            }
            return stored
                .sortedWith(JournalModelProfileStore.profileOrder)
        }

        private fun saveEncryptedKey(
            prefs: android.content.SharedPreferences,
            ciphertextKey: String,
            ivKey: String,
            apiKey: String,
        ) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString(
                    ciphertextKey,
                    Base64.encodeToString(encrypted, Base64.NO_WRAP),
                )
                .putString(
                    ivKey,
                    Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
                )
                .apply()
        }

        private fun loadDeepSeekKey(
            prefs: android.content.SharedPreferences,
        ): String = loadEncryptedKey(
            prefs,
            KEY_DEEPSEEK_CIPHERTEXT,
            KEY_DEEPSEEK_IV,
        )

        private fun loadMiniMaxKey(
            prefs: android.content.SharedPreferences,
        ): String = loadEncryptedKey(
            prefs,
            KEY_MINIMAX_CIPHERTEXT,
            KEY_MINIMAX_IV,
        )

        private fun loadEncryptedKey(
            prefs: android.content.SharedPreferences,
            ciphertextKey: String,
            ivKey: String,
        ): String {
            val encrypted = prefs.getString(ciphertextKey, "") ?: ""
            val iv = prefs.getString(ivKey, "") ?: ""
            if (encrypted.isBlank() || iv.isBlank()) return ""
            return runCatching {
                val keyStore = KeyStore.getInstance(KEY_STORE).apply {
                    load(null)
                }
                val secretKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                    ?: return@runCatching ""
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    GCMParameterSpec(
                        128,
                        Base64.decode(iv, Base64.NO_WRAP),
                    ),
                )
                String(
                    cipher.doFinal(
                        Base64.decode(encrypted, Base64.NO_WRAP),
                    ),
                    Charsets.UTF_8,
                )
            }.getOrElse {
                prefs.edit()
                    .remove(ciphertextKey)
                    .remove(ivKey)
                    .apply()
                ""
            }
        }

        private fun getOrCreateSecretKey(): SecretKey {
            val keyStore = KeyStore.getInstance(KEY_STORE).apply {
                load(null)
            }
            (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let {
                return it
            }
            return KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE)
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                            KEY_ALIAS,
                            KeyProperties.PURPOSE_ENCRYPT or
                                KeyProperties.PURPOSE_DECRYPT,
                        )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(
                                KeyProperties.ENCRYPTION_PADDING_NONE,
                            )
                            .build(),
                    )
                }
                .generateKey()
        }

        private fun newMcpReadToken(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return "xymcp_" + Base64.encodeToString(
                bytes,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        }
    }
}
