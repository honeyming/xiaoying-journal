package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

object YingTelegramArtifactCollector {
    fun collect(
        payload: JSONObject,
        workspaceRoot: File,
        maxFiles: Int = 4,
    ): List<File> {
        val root = runCatching {
            workspaceRoot.canonicalFile
        }.getOrNull() ?: return emptyList()
        val rootPath = root.path + File.separator
        val seen = linkedSetOf<String>()
        return pathCandidates(payload)
            .mapNotNull { raw ->
                resolve(raw, root)?.takeIf { file ->
                    file.path.startsWith(rootPath) &&
                        file.length() in 1..MAX_FILE_BYTES &&
                        seen.add(file.canonicalPath)
                }
            }
            .take(maxFiles.coerceIn(1, 8))
    }

    fun pathCandidates(payload: JSONObject): List<String> {
        val values = linkedSetOf<String>()
        fun walk(value: Any?) {
            when (value) {
                is JSONObject -> {
                    val names = value.keys()
                    while (names.hasNext()) {
                        val name = names.next()
                        if (name in PATH_KEYS) {
                            value.optString(name)
                                .trim()
                                .takeIf(String::isNotBlank)
                                ?.let(values::add)
                        }
                        walk(value.opt(name))
                    }
                }
                is JSONArray -> {
                    for (index in 0 until value.length()) {
                        walk(value.opt(index))
                    }
                }
            }
        }
        walk(payload)
        return values.toList()
    }

    private fun resolve(raw: String, root: File): File? {
        val clean = raw.take(1_000)
            .removePrefix("/workspace/")
            .removePrefix("/workspace")
        if (clean.isBlank()) return null
        val candidate = File(clean).let {
            if (it.isAbsolute) it else File(root, clean)
        }
        return candidate.canonicalFile.takeIf(File::isFile)
    }

    private val PATH_KEYS = setOf(
        "path",
        "pathOut",
        "filePath",
        "outputPath",
        "workspacePath",
        "artifactPath",
    )
    private const val MAX_FILE_BYTES = 50L * 1024L * 1024L
}
