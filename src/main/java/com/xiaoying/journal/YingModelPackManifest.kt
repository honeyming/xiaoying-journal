package com.xiaoying.journal

import java.net.URI
import org.json.JSONObject

data class YingModelPack(
    val id: String,
    val name: String,
    val version: String,
    val downloadUrl: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val minRamBytes: Long,
    val contextLength: Int,
    val quantization: String,
    val capabilities: Set<String>,
)

object YingModelPackManifest {
    private val ID = Regex("[a-z0-9][a-z0-9._-]{0,79}")
    private val SHA = Regex("[0-9a-f]{64}")
    private val CAPABILITIES = setOf(
        "structured_output",
        "tool_calling",
        "vision",
    )

    fun parse(raw: String): List<YingModelPack> {
        val packs = JSONObject(raw).optJSONArray("packs")
            ?: throw IllegalArgumentException("Model packs are required.")
        val parsed = buildList {
            for (index in 0 until packs.length()) {
                val item = packs.optJSONObject(index)
                    ?: throw IllegalArgumentException(
                        "Model pack $index must be an object.",
                    )
                add(parsePack(item))
            }
        }
        require(parsed.map(YingModelPack::id).distinct().size == parsed.size) {
            "Model pack ids must be unique."
        }
        return parsed
    }

    private fun parsePack(value: JSONObject): YingModelPack {
        val id = value.optString("id").trim()
        require(ID.matches(id)) { "Invalid model pack id." }
        val name = value.optString("name").trim()
        require(name.isNotBlank()) { "Model pack name is required." }
        val version = value.optString("version").trim()
        require(version.isNotBlank()) { "Model pack version is required." }
        val url = value.optString("downloadUrl").trim()
        val uri = runCatching { URI(url) }.getOrNull()
        require(
            uri != null &&
                uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank(),
        ) { "Model packs require an HTTPS download URL." }
        val fileName = value.optString("fileName").trim()
        require(
            fileName.endsWith(".gguf", ignoreCase = true) &&
                '/' !in fileName &&
                '\\' !in fileName,
        ) { "Model pack fileName must be a plain GGUF filename." }
        val size = value.optLong("sizeBytes")
        require(size > 0) { "Model pack size must be positive." }
        val sha = value.optString("sha256").trim().lowercase()
        require(SHA.matches(sha)) { "Model pack SHA-256 is invalid." }
        val ram = value.optLong("minRamBytes")
        require(ram > 0) { "Minimum RAM must be positive." }
        val context = value.optInt("contextLength")
        require(context in 512..131_072) { "Context length is invalid." }
        val capabilities = buildSet {
            val values = value.optJSONArray("capabilities")
                ?: return@buildSet
            for (index in 0 until values.length()) {
                add(values.optString(index).trim())
            }
        }
        require(capabilities.all(CAPABILITIES::contains)) {
            "Model pack contains an unsupported capability."
        }
        return YingModelPack(
            id = id,
            name = name.take(80),
            version = version.take(40),
            downloadUrl = url,
            fileName = fileName,
            sizeBytes = size,
            sha256 = sha,
            minRamBytes = ram,
            contextLength = context,
            quantization = value.optString("quantization")
                .trim()
                .take(32),
            capabilities = capabilities,
        )
    }
}
