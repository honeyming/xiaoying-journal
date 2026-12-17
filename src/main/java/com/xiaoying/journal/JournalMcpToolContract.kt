package com.xiaoying.journal

data class JournalMcpToolDescriptor(
    val name: String,
    val effect: YingToolEffect,
    val repeatPolicy: YingToolRepeatPolicy,
    val maxBatchItems: Int,
) {
    val readOnly: Boolean
        get() = effect == YingToolEffect.READ

    val destructive: Boolean
        get() = effect == YingToolEffect.DANGEROUS

    val idempotent: Boolean
        get() = repeatPolicy == YingToolRepeatPolicy.SAFE
}

object JournalMcpToolContract {
    private val yingBindings = mapOf(
        "xiaoying_list_notes" to "search_notes",
        "xiaoying_search_notes" to "search_notes",
        "xiaoying_read_note" to "read_note",
        "xiaoying_get_day_context" to "read_note",
        "xiaoying_list_calendar" to "list_calendar",
        "xiaoying_list_tasks" to "list_tasks",
        "xiaoying_search_media" to "read_media_index",
        "xiaoying_get_entry_place_route" to "read_note",
        "xiaoying_create_note_draft" to "stage_new_note",
        "xiaoying_create_edit_draft" to "stage_editor_plan",
    )

    private val additionalEffects = mapOf(
        "xiaoying_list_agent_drafts" to YingToolEffect.READ,
        "xiaoying_read_agent_draft" to YingToolEffect.READ,
        "xiaoying_save_conversation" to YingToolEffect.ARTIFACT,
        "xiaoying_list_agent_tasks" to YingToolEffect.READ,
        "xiaoying_claim_agent_task" to YingToolEffect.EXTERNAL_ACTION,
        "xiaoying_complete_agent_task" to YingToolEffect.EXTERNAL_ACTION,
        "xiaoying_update_agent_task_progress" to
            YingToolEffect.EXTERNAL_ACTION,
        "xiaoying_agent_heartbeat" to YingToolEffect.EXTERNAL_ACTION,
    )

    fun describe(name: String): JournalMcpToolDescriptor {
        val yingName = yingBindings[name]
        if (yingName != null) {
            val shared = YingToolRegistry.descriptor(yingName)
            return JournalMcpToolDescriptor(
                name = name,
                effect = shared.effect,
                repeatPolicy = shared.repeatPolicy,
                maxBatchItems = shared.maxBatchItems,
            )
        }
        val effect = additionalEffects[name]
            ?: throw IllegalArgumentException("Unknown MCP tool: $name")
        val repeatPolicy =
            if (effect == YingToolEffect.READ) {
                YingToolRepeatPolicy.SAFE
            } else {
                YingToolRepeatPolicy.DEDUPE_BY_CALL_ID
            }
        return JournalMcpToolDescriptor(
            name = name,
            effect = effect,
            repeatPolicy = repeatPolicy,
            maxBatchItems = if (effect == YingToolEffect.READ) 8 else 1,
        )
    }
}
