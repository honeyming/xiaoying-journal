package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSkillCatalogTest {
    @Test
    fun includesPhoneSafeEditorialAndStudySkills() {
        val editorial = YingSkillCatalog.bundle("editorial-studio")
        val study = YingSkillCatalog.bundle("source-study-kit")

        assertTrue(
            editorial.getJSONArray("allowedTools")
                .toString().contains("stage_editor_plan"),
        )
        assertTrue(
            study.getJSONArray("allowedTools")
                .toString().contains("mind_map_create"),
        )
        assertTrue(
            study.getJSONArray("allowedTools")
                .toString().contains("mind_map_update"),
        )
        assertEquals("1.1.0", study.getString("version"))
        assertTrue(
            study.getString("instructions").contains("paywalls"),
        )
        assertEquals("1.2.0", editorial.getString("version"))
        assertTrue(
            editorial.getString("instructions").contains("wechatDesign"),
        )
        assertTrue(
            editorial.getString("instructions").contains("resolved palette"),
        )
        assertTrue(
            editorial.getString("instructions").contains("two dark cards"),
        )
        assertTrue(
            editorial.getString("instructions").contains("formulaic phrases"),
        )
        assertTrue(
            editorial.getString("instructions").contains("actual sentence change"),
        )
        assertTrue(
            editorial.getString("instructions").contains("concrete detail"),
        )
        assertEquals(0, editorial.getJSONArray("networkDomains").length())
        assertEquals(
            "*",
            study.getJSONArray("networkDomains").getString(0),
        )
        val templates = YingSkillCatalog.bundle("xiaoying-post-templates")
        assertEquals("1.0.0", templates.getString("version"))
        assertEquals(0, templates.getJSONArray("networkDomains").length())
        assertTrue(
            templates.getString("instructions")
                .contains("DesignProfile"),
        )
        assertTrue(
            templates.getString("instructions")
                .contains("Demo entries are examples only"),
        )
        assertTrue(
            templates.getString("instructions")
                .contains("data-moto-block"),
        )
    }

    @Test
    fun catalogEntriesInstallAsValidBoundedSkills() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skill-catalog").toFile(),
        )

        val catalog = YingSkillCatalog.list()
        assertTrue(catalog.length() >= 5)
        for (index in 0 until catalog.length()) {
            val item = catalog.getJSONObject(index)
            val installed = store.install(
                YingSkillCatalog.bundle(item.getString("id")).toString(),
            )
            assertEquals(item.getString("id"), installed.getString("id"))
            assertTrue(installed.getInt("toolCount") > 0)
        }
        assertEquals(catalog.length(), store.enabled().size)
    }
}
