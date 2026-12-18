package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalAppearanceStoreTest {
    @Test
    fun defaultsAreVersionedAndReadable() {
        val file = Files.createTempDirectory("appearance-default")
            .resolve("journal-appearance.json")
            .toFile()
        val store = JournalAppearanceStore(file)

        val value = store.load()

        assertEquals(1, value.getInt("version"))
        assertEquals(
            "system",
            value.getJSONObject("appearance").getString("mode"),
        )
        assertEquals(
            100,
            value.getJSONObject("appearance").getInt("fontScale"),
        )
        assertEquals(
            0,
            value.getJSONObject("appearance").getInt("firstLineIndent"),
        )
        assertEquals(
            "comfortable",
            value.getJSONObject("cardStyle").getString("density"),
        )
        assertEquals(
            "flow",
            value.getJSONObject("cardStyle").getString("style"),
        )
        assertTrue(
            value.getJSONObject("readingStyle")
                .getBoolean("rememberScrollPosition"),
        )
        assertEquals(
            0,
            value.getJSONObject("homeTools")
                .getJSONArray("hidden").length(),
        )
    }

    @Test
    fun saveNormalizesUnsafeOrOutOfRangeValues() {
        val file = Files.createTempDirectory("appearance-save")
            .resolve("journal-appearance.json")
            .toFile()
        val store = JournalAppearanceStore(file)
        val saved = store.save(
            JSONObject()
                .put(
                    "appearance",
                    JSONObject()
                        .put("mode", "neon")
                        .put("accent", "unknown")
                        .put("fontScale", 180)
                        .put("lineHeight", 9.0)
                        .put("paragraphSpacing", -5)
                        .put("letterSpacing", 5.0)
                        .put("firstLineIndent", 8)
                        .put("bodyFont", "remote-font"),
                )
                .put(
                    "cardStyle",
                    JSONObject()
                        .put("density", "tiny")
                        .put("style", "unknown-style"),
                )
                .put(
                    "readingStyle",
                    JSONObject()
                        .put("maxWidth", 100)
                        .put("headingToc", false)
                        .put("rememberScrollPosition", false),
                )
                .put(
                    "homeTools",
                    JSONObject().put(
                        "hidden",
                        org.json.JSONArray()
                            .put("mood")
                            .put("not-a-tool")
                            .put("mood")
                            .put("map"),
                    ),
                ),
        )

        val appearance = saved.getJSONObject("appearance")
        assertEquals("system", appearance.getString("mode"))
        assertEquals("sakura", appearance.getString("accent"))
        assertEquals(125, appearance.getInt("fontScale"))
        assertEquals(2.1, appearance.getDouble("lineHeight"), 0.001)
        assertEquals(0, appearance.getInt("paragraphSpacing"))
        assertEquals(1.2, appearance.getDouble("letterSpacing"), 0.001)
        assertEquals(0, appearance.getInt("firstLineIndent"))
        assertEquals("system", appearance.getString("bodyFont"))
        assertEquals(
            "comfortable",
            saved.getJSONObject("cardStyle").getString("density"),
        )
        assertEquals(
            "flow",
            saved.getJSONObject("cardStyle").getString("style"),
        )
        assertEquals(
            52,
            saved.getJSONObject("readingStyle").getInt("maxWidth"),
        )
        val hidden = saved.getJSONObject("homeTools")
            .getJSONArray("hidden")
        assertEquals(2, hidden.length())
        assertEquals("mood", hidden.getString(0))
        assertEquals("map", hidden.getString(1))
        assertEquals(saved.toString(), JournalAppearanceStore(file).load().toString())
    }

    @Test
    fun keepsUserWritingTemplatesAcrossSaveAndLoad() {
        val file = Files.createTempDirectory("appearance-templates")
            .resolve("journal-appearance.json")
            .toFile()
        val store = JournalAppearanceStore(file)
        val template = JSONObject()
            .put("id", "user-rider")
            .put("title", "Ride notes")
            .put("category", "Mine")
            .put("body", "# Ride\n\nWhat I saw")

        store.save(
            JSONObject().put(
                "templates",
                JSONObject().put(
                    "items",
                    org.json.JSONArray().put(template),
                ),
            ),
        )

        val restored = JournalAppearanceStore(file).load()
        val items = restored.getJSONObject("templates")
            .getJSONArray("items")
        assertEquals(1, items.length())
        assertEquals(
            "Ride notes",
            items.getJSONObject(0).getString("title"),
        )
        assertEquals(
            "# Ride\n\nWhat I saw",
            items.getJSONObject(0).getString("body"),
        )
    }

    @Test
    fun persistsSupportedPostCardStyle() {
        val file = Files.createTempDirectory("appearance-card-style")
            .resolve("journal-appearance.json")
            .toFile()
        val store = JournalAppearanceStore(file)

        store.save(
            JSONObject().put(
                "cardStyle",
                JSONObject().put("style", "magazine"),
            ),
        )

        assertEquals(
            "magazine",
            JournalAppearanceStore(file).load()
                .getJSONObject("cardStyle")
                .getString("style"),
        )
    }

    @Test
    fun mergeRestoresBackupOnlyWhenLocalFileIsMissing() {
        val root = Files.createTempDirectory("appearance-merge")
        val source = root.resolve("source.json").toFile()
        val target = root.resolve("target.json").toFile()
        source.writeText(
            JournalAppearanceStore(source).save(
                JSONObject().put(
                    "appearance",
                    JSONObject()
                        .put("mode", "dark")
                        .put("accent", "sage"),
                ),
            ).toString(),
        )

        JournalAppearanceStore(target).mergeFrom(source)

        val restored = JournalAppearanceStore(target).load()
        assertEquals(
            "dark",
            restored.getJSONObject("appearance").getString("mode"),
        )
        assertEquals(
            "sage",
            restored.getJSONObject("appearance").getString("accent"),
        )

        JournalAppearanceStore(target).save(
            JSONObject().put(
                "appearance",
                JSONObject().put("mode", "light"),
            ),
        )
        JournalAppearanceStore(target).mergeFrom(source)
        assertEquals(
            "light",
            JournalAppearanceStore(target).load()
                .getJSONObject("appearance")
                .getString("mode"),
        )
        assertFalse(JournalAppearanceStore(target).load().has("error"))
    }
}
