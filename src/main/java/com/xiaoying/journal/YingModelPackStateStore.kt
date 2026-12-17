package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

enum class YingModelPackStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    READY,
    FAILED,
}

data class YingModelPackState(
    val packId: String,
    val status: YingModelPackStatus,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val etag: String,
    val error: String,
    val updatedAt: String,
)

class YingModelPackStateStore(
    private val file: File,
) {
    private val lock = Any()

    fun list(): List<YingModelPackState> = synchronized(lock) {
        read()
    }

    fun get(packId: String): YingModelPackState? = synchronized(lock) {
        read().firstOrNull { it.packId == packId }
    }

    fun update(state: YingModelPackState) = synchronized(lock) {
        require(state.packId.isNotBlank()) { "Pack id is required." }
        val next = read()
            .filterNot { it.packId == state.packId } + state
        write(next)
    }

    private fun read(): List<YingModelPackState> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val values = root.optJSONArray("packs") ?: JSONArray()
            buildList {
                for (index in 0 until values.length()) {
                    val item = values.optJSONObject(index) ?: continue
                    val status = runCatching {
                        YingModelPackStatus.valueOf(
                            item.optString("status"),
                        )
                    }.getOrNull() ?: continue
                    add(
                        YingModelPackState(
                            packId = item.optString("packId"),
                            status = status,
                            downloadedBytes = item.optLong(
                                "downloadedBytes",
                            ).coerceAtLeast(0),
                            totalBytes = item.optLong("totalBytes")
                                .coerceAtLeast(0),
                            etag = item.optString("etag").take(256),
                            error = item.optString("error").take(500),
                            updatedAt = item.optString("updatedAt"),
                        ),
                    )
                }
            }.filter { it.packId.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun write(values: List<YingModelPackState>) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        val root = JSONObject().put(
            "version",
            1,
        ).put(
            "packs",
            JSONArray().apply {
                values.forEach { state ->
                    put(
                        JSONObject()
                            .put("packId", state.packId)
                            .put("status", state.status.name)
                            .put(
                                "downloadedBytes",
                                state.downloadedBytes,
                            )
                            .put("totalBytes", state.totalBytes)
                            .put("etag", state.etag)
                            .put("error", state.error)
                            .put("updatedAt", state.updatedAt),
                    )
                }
            },
        )
        temporary.writeText(root.toString())
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}
