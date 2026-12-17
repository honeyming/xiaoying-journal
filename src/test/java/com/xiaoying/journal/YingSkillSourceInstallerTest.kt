package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSkillSourceInstallerTest {
    @Test
    fun parsesGitHubReferencesAndSkillMarkdown() {
        assertEquals(
            "openai" to "skills",
            YingSkillSourceInstaller.parseRepoReference(
                "https://github.com/openai/skills.git",
            ),
        )
        val bundle = YingSkillSourceInstaller.parseSkillMarkdown(
            fullName = "owner/travel-skill",
            version = "main",
            markdown = """
                ---
                name: Travel Planner
                description: Plan a route using local journal evidence.
                network-domains: ["example.com", "*.openai.com"]
                credentials: [{"name":"route-key","purpose":"Read route details."}]
                ---
                Search notes and routes before making a plan.
                Create a draft when the user asks to save it.
            """.trimIndent(),
            sourceUrl = "https://github.com/owner/travel-skill",
            sourceRef = "github:owner/travel-skill@main",
            sourceCommit = "0123456789abcdef0123456789abcdef01234567",
        )

        assertEquals("gh-owner-travel-skill", bundle.getString("id"))
        assertEquals("Travel Planner", bundle.getString("title"))
        assertEquals("0123456789ab", bundle.getString("version"))
        assertEquals(
            "0123456789abcdef0123456789abcdef01234567",
            bundle.getString("sourceCommit"),
        )
        assertEquals(
            "route-key",
            bundle.getJSONArray("credentialGrants")
                .getJSONObject(0)
                .getString("name"),
        )
        assertTrue(bundle.getString("instructions").contains("Search notes"))
        val tools = bundle.getJSONArray("allowedTools")
        assertTrue(
            (0 until tools.length()).any {
                tools.getString(it) == "search_notes"
            },
        )
        assertTrue(
            (0 until tools.length()).any {
                tools.getString(it) == "stage_new_note"
            },
        )
        assertEquals(
            listOf("*.openai.com", "example.com"),
            (0 until bundle.getJSONArray("networkDomains").length())
                .map {
                    bundle.getJSONArray("networkDomains").getString(it)
                }
                .sorted(),
        )
    }

    @Test
    fun webSkillsWithoutAnExplicitDomainDeclarationRequireBroadReview() {
        val bundle = YingSkillSourceInstaller.parseSkillMarkdown(
            fullName = "owner/web-skill",
            version = "main",
            markdown = """
                ---
                name: Web Reader
                ---
                Use web_fetch to read the requested page.
            """.trimIndent(),
        )

        assertEquals(
            "*",
            bundle.getJSONArray("networkDomains").getString(0),
        )
    }

    @Test
    fun listsEveryBoundedRepositorySkillAndKeepsIdsDistinct() {
        val paths = YingSkillSourceInstaller.skillPaths(
            JSONArray()
                .put(
                    JSONObject()
                        .put("type", "blob")
                        .put("path", "skills/travel/SKILL.md"),
                )
                .put(
                    JSONObject()
                        .put("type", "blob")
                        .put("path", "SKILL.md"),
                )
                .put(
                    JSONObject()
                        .put("type", "blob")
                        .put("path", "skills/editor/SKILL.md"),
                )
                .put(
                    JSONObject()
                        .put("type", "blob")
                        .put("path", "skills/travel/README.md"),
                ),
        )
        assertEquals(
            listOf(
                "SKILL.md",
                "skills/editor/SKILL.md",
                "skills/travel/SKILL.md",
            ),
            paths,
        )

        val travel = YingSkillSourceInstaller.parseSkillMarkdown(
            fullName = "owner/skills",
            version = "main",
            markdown = "---\nname: Travel\n---\nUse travel evidence.",
            sourcePath = "skills/travel/SKILL.md",
        )
        val editor = YingSkillSourceInstaller.parseSkillMarkdown(
            fullName = "owner/skills",
            version = "main",
            markdown = "---\nname: Editor\n---\nUse editor evidence.",
            sourcePath = "skills/editor/SKILL.md",
        )
        assertEquals("gh-owner-skills-travel", travel.getString("id"))
        assertEquals("gh-owner-skills-editor", editor.getString("id"))
    }
}
