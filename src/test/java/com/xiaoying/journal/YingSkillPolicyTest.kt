package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSkillPolicyTest {
    private val skill = YingInstalledSkill(
        id = "writer",
        version = "1",
        title = "Writer",
        instructions = "Write notes.",
        allowedTools = setOf("stage_new_note"),
        enabled = true,
        digest = "digest",
    )

    @Test
    fun allowsReadsAndDeclaredWrites() {
        assertTrue(
            YingSkillPolicy.allows(
                "search_notes",
                YingToolEffect.READ,
                listOf(skill),
            ),
        )
        assertTrue(
            YingSkillPolicy.allows(
                "stage_new_note",
                YingToolEffect.NOTE_MUTATION,
                listOf(skill),
            ),
        )
    }

    @Test
    fun blocksUndeclaredWrites() {
        assertFalse(
            YingSkillPolicy.allows(
                "workspace_delete",
                YingToolEffect.DANGEROUS,
                listOf(skill),
            ),
        )
    }

    @Test
    fun scopesAnExplicitUseRequestToOneInstalledSkill() {
        val other = skill.copy(
            id = "travel",
            title = "Travel",
            allowedTools = setOf("list_routes"),
        )

        assertEquals(
            listOf(other),
            YingSkillPolicy.scope(
                listOf(skill, other),
                setOf("travel"),
            ),
        )
        assertEquals(
            listOf(skill, other),
            YingSkillPolicy.scope(
                listOf(skill, other),
                emptySet(),
            ),
        )
    }
}
