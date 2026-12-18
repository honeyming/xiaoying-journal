package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.json.JSONObject

class JournalAppearanceStore(private val file: File) {
    private val lock = Any()

    fun load(): JSONObject = synchronized(lock) {
        val root = if (file.isFile) {
            runCatching {
                JSONObject(file.readText(Charsets.UTF_8))
            }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }
        normalize(root)
    }

    fun save(value: JSONObject): JSONObject = synchronized(lock) {
        val normalized = normalize(value)
        atomicWrite(normalized)
        normalized
    }

    fun reset(): JSONObject = save(JSONObject())

    fun mergeFrom(source: File) {
        if (!source.isFile || source.length() == 0L) return
        synchronized(lock) {
            if (file.isFile && file.length() > 0L) return
            val incoming = runCatching {
                JSONObject(source.readText(Charsets.UTF_8))
            }.getOrNull() ?: return
            atomicWrite(normalize(incoming))
        }
    }

    private fun normalize(value: JSONObject): JSONObject {
        val appearance = value.optJSONObject("appearance") ?: JSONObject()
        val card = value.optJSONObject("cardStyle") ?: JSONObject()
        val reading = value.optJSONObject("readingStyle") ?: JSONObject()
        val homeTools = value.optJSONObject("homeTools") ?: JSONObject()
        val mode = appearance.optString("mode")
            .takeIf { it in setOf("system", "light", "dark") }
            ?: "system"
        val accent = appearance.optString("accent")
            .takeIf {
                it in setOf("sakura", "sage", "sky", "amber", "graphite")
            }
            ?: "sakura"
        val font = appearance.optString("bodyFont")
            .takeIf { it in setOf("system", "serif", "round") }
            ?: "system"
        val density = card.optString("density")
            .takeIf { it in setOf("comfortable", "compact") }
            ?: "comfortable"
        val imageMode = card.optString("imageMode")
            .takeIf { it in setOf("natural", "uniform") }
            ?: "natural"
        val cardStyle = card.optString("style")
            .takeIf {
                it in setOf(
                    "flow",
                    "paper",
                    "minimal",
                    "journal",
                    "magazine",
                )
            }
            ?: "flow"
        val lineHeight = appearance.optDouble("lineHeight", 1.72)
            .coerceIn(1.45, 2.1)
            .let { (it * 100).toInt() / 100.0 }
        val paragraphSpacing = appearance.optInt("paragraphSpacing", 10)
            .coerceIn(0, 24)
        val letterSpacing = appearance.optDouble("letterSpacing", 0.0)
            .coerceIn(-0.2, 1.2)
            .let { (it * 100).toInt() / 100.0 }
        val maxWidth = reading.optInt("maxWidth", 42)
            .coerceIn(36, 52)
        val hiddenHomeTools = org.json.JSONArray()
        val hiddenSet = mutableSetOf<String>()
        val hiddenSource = homeTools.optJSONArray("hidden")
        if (hiddenSource != null) {
            for (index in 0 until hiddenSource.length()) {
                val id = hiddenSource.optString(index).trim()
                if (id in ALLOWED_HOME_TOOLS && hiddenSet.add(id)) {
                    hiddenHomeTools.put(id)
                }
            }
        }
        return JSONObject()
            .put("version", 1)
            .put(
                "appearance",
                JSONObject()
                    .put("schema", "journal.globalAppearance.v1")
                    .put("mode", mode)
                    .put("accent", accent)
                    .put(
                        "fontScale",
                        appearance.optInt("fontScale", 100)
                            .coerceIn(85, 125),
                    )
                    .put("bodyFont", font)
                    .put("lineHeight", lineHeight)
                    .put("paragraphSpacing", paragraphSpacing)
                    .put("letterSpacing", letterSpacing)
                    .put("firstLineIndent", 0)
                    .put(
                        "panguSpacing",
                        appearance.optBoolean("panguSpacing", false),
                    ),
            )
            .put(
                "cardStyle",
                JSONObject()
                    .put("schema", "journal.cardStyle.v1")
                    .put("style", cardStyle)
                    .put("density", density)
                    .put("imageMode", imageMode)
                    .put(
                        "showWeatherMood",
                        card.optBoolean("showWeatherMood", true),
                    ),
            )
            .put(
                "readingStyle",
                JSONObject()
                    .put("schema", "journal.readingStyle.v1")
                    .put("maxWidth", maxWidth)
                    .put(
                        "headingToc",
                        reading.optBoolean("headingToc", true),
                    )
                    .put(
                        "rememberScrollPosition",
                        reading.optBoolean(
                            "rememberScrollPosition",
                            true,
                        ),
                    ),
            )
            .put(
                "templates",
                JSONObject()
                    .put("schema", "journal.templates.v1")
                    .put("items", value.optJSONArray("templates") ?: value.optJSONObject("templates")?.optJSONArray("items") ?: org.json.JSONArray()),
            )
            .put(
                "homeTools",
                JSONObject()
                    .put("schema", "journal.homeTools.v1")
                    .put("hidden", hiddenHomeTools),
            )
    }

    private fun atomicWrite(value: JSONObject) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(value.toString(), Charsets.UTF_8)
        runCatching {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                temporary.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private companion object {
        val ALLOWED_HOME_TOOLS = setOf(
            "mood",
            "ying",
            "aiChats",
            "calendar",
            "capture",
            "search",
            "media",
            "map",
        )
    }
}
