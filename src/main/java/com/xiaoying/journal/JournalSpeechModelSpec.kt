package com.xiaoying.journal

import java.io.File
import java.net.URI
import org.json.JSONObject

data class JournalSpeechModelFile(
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
)

data class JournalSpeechModelSpec(
    val id: String,
    val displayName: String,
    val version: String,
    val files: List<JournalSpeechModelFile>,
) {
    val totalBytes: Long get() = files.sumOf { it.sizeBytes }

    companion object {
        private val ID = Regex("[a-z0-9][a-z0-9._-]{0,63}")
        private val SHA = Regex("[0-9a-f]{64}")
        private const val REPOSITORY_PREFIX =
            "/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/"

        fun validate(
            spec: JournalSpeechModelSpec,
        ): JournalSpeechModelSpec {
            require(ID.matches(spec.id)) {
                "Speech model id is invalid."
            }
            require(spec.displayName.isNotBlank()) {
                "Speech model name is required."
            }
            require(spec.version.isNotBlank()) {
                "Speech model version is required."
            }
            require(spec.files.isNotEmpty()) {
                "Speech model files are required."
            }
            require(
                spec.files.map { it.fileName }.distinct().size ==
                    spec.files.size,
            ) {
                "Speech model file names must be unique."
            }
            spec.files.forEach { file ->
                require(
                    file.fileName.isNotBlank() &&
                        '/' !in file.fileName &&
                        '\\' !in file.fileName &&
                        file.fileName != "." &&
                        file.fileName != "..",
                ) {
                    "Speech model file name is invalid."
                }
                val uri = runCatching { URI(file.url) }.getOrNull()
                require(
                    uri != null &&
                        uri.scheme.equals("https", ignoreCase = true) &&
                        uri.host.equals(
                            "huggingface.co",
                            ignoreCase = true,
                        ) &&
                        uri.path.startsWith(REPOSITORY_PREFIX) &&
                        uri.path.endsWith("/${file.fileName}"),
                ) {
                    "Speech model files require the pinned official HTTPS source."
                }
                require(file.sizeBytes > 0L) {
                    "Speech model file size must be positive."
                }
                require(SHA.matches(file.sha256)) {
                    "Speech model SHA-256 is invalid."
                }
            }
            return spec
        }
    }
}

object JournalSpeechModelSpecs {
    private const val BASE =
        "https://huggingface.co/csukuangfj/" +
            "sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/" +
            "resolve/main/"

    val senseVoice = JournalSpeechModelSpec.validate(
        JournalSpeechModelSpec(
            id = "sense-voice",
            displayName = "SenseVoice",
            version = "2024-07-17",
            files = listOf(
                JournalSpeechModelFile(
                    fileName = "model.int8.onnx",
                    url = BASE + "model.int8.onnx",
                    sizeBytes = 239_233_841L,
                    sha256 =
                        "c71f0ce00bec95b07744e116345e33d8" +
                            "cbbe08cef896382cf907bf4b51a2cd51",
                ),
                JournalSpeechModelFile(
                    fileName = "tokens.txt",
                    url = BASE + "tokens.txt",
                    sizeBytes = 315_894L,
                    sha256 =
                        "f449eb28dc567533d7fa59be34e2abca" +
                            "8784f771850c78a47fb731a31429a1dc",
                ),
            ),
        ),
    )
}

object JournalSpeechModelStorage {
    private const val MARKER = ".installed.json"

    fun hasCompleteFiles(
        root: File,
        spec: JournalSpeechModelSpec,
    ): Boolean = spec.files.all { expected ->
        val file = File(root, expected.fileName)
        file.isFile && file.length() == expected.sizeBytes
    }

    fun isVerified(
        root: File,
        spec: JournalSpeechModelSpec,
    ): Boolean {
        if (!hasCompleteFiles(root, spec)) return false
        val marker = File(root, MARKER)
        if (!marker.isFile) return false
        return runCatching {
            val payload = JSONObject(marker.readText())
            if (
                payload.optString("id") != spec.id ||
                payload.optString("version") != spec.version
            ) {
                return@runCatching false
            }
            val values = payload.optJSONObject("files")
                ?: return@runCatching false
            spec.files.all { expected ->
                val item = values.optJSONObject(expected.fileName)
                    ?: return@all false
                item.optLong("sizeBytes") == expected.sizeBytes &&
                    item.optString("sha256") == expected.sha256
            }
        }.getOrDefault(false)
    }

    fun markVerified(
        root: File,
        spec: JournalSpeechModelSpec,
    ) {
        val files = JSONObject()
        spec.files.forEach { expected ->
            files.put(
                expected.fileName,
                JSONObject()
                    .put("sizeBytes", expected.sizeBytes)
                    .put("sha256", expected.sha256),
            )
        }
        File(root, MARKER).writeText(
            JSONObject()
                .put("id", spec.id)
                .put("version", spec.version)
                .put("files", files)
                .toString(),
        )
    }

    fun installedBytes(
        root: File,
        spec: JournalSpeechModelSpec,
    ): Long = spec.files.sumOf { expected ->
        File(root, expected.fileName)
            .takeIf { it.isFile }
            ?.length()
            ?: 0L
    }

    fun delete(
        root: File,
        spec: JournalSpeechModelSpec,
    ) {
        spec.files.forEach { expected ->
            runCatching {
                File(root, expected.fileName).delete()
            }
            runCatching {
                File(root, expected.fileName + ".part").delete()
            }
        }
        runCatching { File(root, MARKER).delete() }
    }
}
