package com.xiaoying.journal

object YingSkillPolicy {
    fun scope(
        enabledSkills: List<YingInstalledSkill>,
        requestedIds: Set<String>,
    ): List<YingInstalledSkill> {
        if (requestedIds.isEmpty()) return enabledSkills
        return enabledSkills.filter { it.id in requestedIds }
    }

    fun allows(
        tool: String,
        effect: YingToolEffect,
        enabledSkills: List<YingInstalledSkill>,
    ): Boolean {
        if (effect == YingToolEffect.READ) return true
        val allowed = enabledSkills
            .flatMap { it.allowedTools }
            .toSet()
        return allowed.isEmpty() || tool in allowed
    }
}
