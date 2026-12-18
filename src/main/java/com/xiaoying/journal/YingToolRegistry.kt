package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

enum class YingToolEffect {
    READ,
    ARTIFACT,
    NOTE_MUTATION,
    EXTERNAL_ACTION,
    DANGEROUS,
}

enum class YingToolSurface {
    YING,
    MCP,
    TELEGRAM,
}

enum class YingToolRepeatPolicy {
    SAFE,
    DEDUPE_BY_CALL_ID,
}

data class YingToolDescriptor(
    val name: String,
    val effect: YingToolEffect,
    val surfaces: Set<YingToolSurface>,
    val repeatPolicy: YingToolRepeatPolicy,
    val maxBatchItems: Int,
)

data class YingValidatedToolCall(
    val call: YingToolCall,
    val effect: YingToolEffect,
)

private enum class YingArgumentType {
    STRING,
    OBJECT,
    NUMBER,
    ARRAY,
    BOOLEAN,
}

private data class YingArgumentSpec(
    val type: YingArgumentType,
    val required: Boolean = true,
)

private data class YingToolSpec(
    val effect: YingToolEffect,
    val arguments: Map<String, YingArgumentSpec>,
)

object YingToolRegistry {
    fun descriptor(tool: String): YingToolDescriptor {
        val spec = specs[tool]
            ?: throw IllegalArgumentException("Unknown Ying tool: $tool")
        val surfaces = buildSet {
            add(YingToolSurface.YING)
            if (tool in MCP_SHARED_TOOLS) add(YingToolSurface.MCP)
            if (tool in TELEGRAM_ONLY_TOOLS) {
                add(YingToolSurface.TELEGRAM)
            }
        }
        return YingToolDescriptor(
            name = tool,
            effect = spec.effect,
            surfaces = surfaces,
            repeatPolicy = if (spec.effect == YingToolEffect.READ) {
                YingToolRepeatPolicy.SAFE
            } else {
                YingToolRepeatPolicy.DEDUPE_BY_CALL_ID
            },
            maxBatchItems = if (spec.effect == YingToolEffect.READ) 8 else 1,
        )
    }

    private val specs = mapOf(
        "search_notes" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "read_note" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("entryId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "read_media_index" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "kind" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "read_transcript_or_ocr" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("entryId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "conversation_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "tool_output_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "eventId" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "scope" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "offset" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "web_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "web_fetch" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("url" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "telegram_agent_list" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "telegram_delegate" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "agent" to YingArgumentSpec(YingArgumentType.STRING),
                "task" to YingArgumentSpec(YingArgumentType.STRING),
                "depth" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "telegram_orchestrate" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "goal" to YingArgumentSpec(YingArgumentType.STRING),
                "tasks" to YingArgumentSpec(YingArgumentType.ARRAY),
                "priority" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "deadlineMinutes" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "workflow_list" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "workflow_save" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "workflow" to YingArgumentSpec(
                    YingArgumentType.OBJECT,
                ),
            ),
        ),
        "workflow_run" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "workflowId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "workflow_delete" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "workflowId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "ima_status" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "ima_note_list" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "folderId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "sortType" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "cursor" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "ima_note_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "content" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
                "start" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "end" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "ima_note_read" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("noteId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "ima_note_create" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "content" to YingArgumentSpec(YingArgumentType.STRING),
                "folderId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "ima_note_append" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "noteId" to YingArgumentSpec(YingArgumentType.STRING),
                "content" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "ima_knowledge_base_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "cursor" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "ima_knowledge_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "knowledgeBaseId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "cursor" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "ima_knowledge_add_url" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "url" to YingArgumentSpec(YingArgumentType.STRING),
                "knowledgeBaseId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "folderId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "ima_add_note_to_knowledge" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "noteId" to YingArgumentSpec(YingArgumentType.STRING),
                "knowledgeBaseId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "title" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "list_calendar" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "startDate" to YingArgumentSpec(YingArgumentType.STRING),
                "endDate" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "list_calendar_events" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "startDate" to YingArgumentSpec(YingArgumentType.STRING),
                "endDate" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "create_calendar_event" to YingToolSpec(
            YingToolEffect.NOTE_MUTATION,
            mapOf(
                "date" to YingArgumentSpec(YingArgumentType.STRING),
                "text" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "delete_calendar_event" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("eventId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "list_tasks" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "list_places" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "list_routes" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "get_editor_snapshot" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("snapshot" to YingArgumentSpec(YingArgumentType.OBJECT)),
        ),
        "workspace_list" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "path" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "commit" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "digest" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "workspace_stat" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("path" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "workspace_read_text" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "maxBytes" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "workspace_write_text" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "append" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "workspace_mkdir" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("path" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "workspace_copy" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "sourcePath" to YingArgumentSpec(YingArgumentType.STRING),
                "destinationPath" to YingArgumentSpec(YingArgumentType.STRING),
                "overwrite" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "workspace_move" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "sourcePath" to YingArgumentSpec(YingArgumentType.STRING),
                "destinationPath" to YingArgumentSpec(YingArgumentType.STRING),
                "overwrite" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "workspace_delete" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "recursive" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "workspace_terminal" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("command" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "knowledge_ingest" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "mimeType" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "collectionId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "knowledge_list" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "collectionId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "knowledge_list_collections" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "knowledge_create_collection" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "name" to YingArgumentSpec(YingArgumentType.STRING),
                "instructions" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "knowledge_rename_collection" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "collectionId" to YingArgumentSpec(YingArgumentType.STRING),
                "name" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "knowledge_remove_collection" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf(
                "collectionId" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "knowledge_update_collection_instructions" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "collectionId" to YingArgumentSpec(YingArgumentType.STRING),
                "instructions" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "knowledge_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "collectionId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "knowledge_read" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "sourceId" to YingArgumentSpec(YingArgumentType.STRING),
                "maxChars" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "knowledge_remove" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("sourceId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "identity_read" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "identity_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("text" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "profile_read" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "profile_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("text" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "experience_read" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "experience_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("text" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "experience_list" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "experience_remember" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "taskTypes" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
                "sourceRunId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "experience_rule_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "id" to YingArgumentSpec(YingArgumentType.STRING),
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "taskTypes" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
                "enabled" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "experience_forget" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "memory_list" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "memory_search" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "query" to YingArgumentSpec(YingArgumentType.STRING),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "scope" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "includeHistory" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
                "includeProfile" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "memory_review" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "memory_consolidation_preview" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "memory_consolidation_status" to YingToolSpec(
            YingToolEffect.READ,
            emptyMap(),
        ),
        "memory_consolidation_apply" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf(
                "watermark" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "merges" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                ),
            ),
        ),
        "memory_consolidation_undo" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            emptyMap(),
        ),
        "memory_remember" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "category" to YingArgumentSpec(YingArgumentType.STRING),
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "source" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "importance" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "memoryType" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "scope" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "validFrom" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "validUntil" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "reviewAfterDays" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "outcome" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "replacesId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "explicit" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "memory_record_outcome" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "id" to YingArgumentSpec(YingArgumentType.STRING),
                "success" to YingArgumentSpec(YingArgumentType.BOOLEAN),
                "note" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "memory_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "id" to YingArgumentSpec(YingArgumentType.STRING),
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "importance" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "memory_forget" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_install" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "bundle" to YingArgumentSpec(YingArgumentType.OBJECT),
                "digest" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "skill_list" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "skill_search_github" to YingToolSpec(
            YingToolEffect.READ,
            mapOf("query" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_install_catalog" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_install_github" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "repo" to YingArgumentSpec(YingArgumentType.STRING),
                "path" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "skill_enable" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_disable" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_remove" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "skill_revoke" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("id" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "mcp_install" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "name" to YingArgumentSpec(YingArgumentType.STRING),
                "url" to YingArgumentSpec(YingArgumentType.STRING),
                "headers" to YingArgumentSpec(
                    YingArgumentType.OBJECT,
                    required = false,
                ),
                "credentialPurpose" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "background_task_queue" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "prompt" to YingArgumentSpec(YingArgumentType.STRING),
                "idempotencyKey" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "dependsOn" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
                "provider" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "background_task_list" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "status" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "limit" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "mcp_list" to YingToolSpec(YingToolEffect.READ, emptyMap()),
        "mcp_refresh" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("serverId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "mcp_enable" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("serverId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "mcp_disable" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("serverId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "mcp_remove" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("serverId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "mcp_revoke" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("serverId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "stage_editor_plan" to YingToolSpec(
            YingToolEffect.NOTE_MUTATION,
            mapOf("plan" to YingArgumentSpec(YingArgumentType.OBJECT)),
        ),
        "stage_new_note" to YingToolSpec(
            YingToolEffect.NOTE_MUTATION,
            mapOf(
                "body" to YingArgumentSpec(YingArgumentType.STRING),
                "title" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "tags" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
            ),
        ),
        "export_html" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("entryId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "export_markdown" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf("entryId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "document_extract" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "mimeType" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "maxChars" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
            ),
        ),
        "document_preview" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "title" to YingArgumentSpec(YingArgumentType.STRING),
                "body" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "sourcePath" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "template" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "style" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "document_create" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "format" to YingArgumentSpec(YingArgumentType.STRING),
                "title" to YingArgumentSpec(YingArgumentType.STRING),
                "body" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "sourcePath" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "template" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "style" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "path" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "spreadsheet_read" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "maxRows" to YingArgumentSpec(
                    YingArgumentType.NUMBER,
                    required = false,
                ),
                "sheet" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "spreadsheet_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "updates" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
                "appendRows" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
                "sheet" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "spreadsheet_report" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "pathOut" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "title" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "sheet" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "mind_map_create" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "title" to YingArgumentSpec(YingArgumentType.STRING),
                "outline" to YingArgumentSpec(YingArgumentType.STRING),
                "path" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "mind_map_read" to YingToolSpec(
            YingToolEffect.READ,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "mind_map_update" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "expectedRevision" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "operations" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                ),
            ),
        ),
        "image_edit" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "startMode" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "image_extract_text" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "image_ai" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "task" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "prompt" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "image_enhance" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
                "mode" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "image_sticker" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "image_remember" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "media_transcribe" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "attachmentId" to YingArgumentSpec(
                    YingArgumentType.STRING,
                ),
            ),
        ),
        "create_memory_album" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "startDate" to YingArgumentSpec(YingArgumentType.STRING),
                "endDate" to YingArgumentSpec(YingArgumentType.STRING),
                "title" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "entryIds" to YingArgumentSpec(
                    YingArgumentType.ARRAY,
                    required = false,
                ),
            ),
        ),
        "capture_web_style" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "url" to YingArgumentSpec(YingArgumentType.STRING),
                "requestedName" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "scope" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "autoSave" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "capture_style_reference" to YingToolSpec(
            YingToolEffect.ARTIFACT,
            mapOf(
                "path" to YingArgumentSpec(YingArgumentType.STRING),
                "sourceName" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "requestedName" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "scope" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
                "autoSave" to YingArgumentSpec(
                    YingArgumentType.BOOLEAN,
                    required = false,
                ),
            ),
        ),
        "create_task" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "title" to YingArgumentSpec(YingArgumentType.STRING),
                "dueAt" to YingArgumentSpec(
                    YingArgumentType.STRING,
                    required = false,
                ),
            ),
        ),
        "create_reminder" to YingToolSpec(
            YingToolEffect.EXTERNAL_ACTION,
            mapOf(
                "text" to YingArgumentSpec(YingArgumentType.STRING),
                "dueAt" to YingArgumentSpec(YingArgumentType.STRING),
            ),
        ),
        "complete_task" to YingToolSpec(
            YingToolEffect.NOTE_MUTATION,
            mapOf("taskKey" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "delete_task" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("taskKey" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
        "stage_delete_note" to YingToolSpec(
            YingToolEffect.DANGEROUS,
            mapOf("entryId" to YingArgumentSpec(YingArgumentType.STRING)),
        ),
    )

    fun validate(call: YingToolCall): YingValidatedToolCall {
        require(call.id.isNotBlank()) { "Ying tool call id is required" }
        val spec = specs[call.tool]
            ?: throw IllegalArgumentException("Unknown Ying tool: ${call.tool}")
        val keys = call.arguments.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            require(spec.arguments.containsKey(key)) {
                "${call.tool} does not allow argument: $key"
            }
        }
        spec.arguments.forEach { (name, argument) ->
            if (!argument.required && !call.arguments.has(name)) return@forEach
            require(call.arguments.has(name) && !call.arguments.isNull(name)) {
                "${call.tool} is missing: $name"
            }
            require(argument.type.matches(call.arguments.get(name))) {
                "${call.tool}.$name must be ${argument.type.label}"
            }
        }
        return YingValidatedToolCall(call, spec.effect)
    }

    fun tools(): List<String> = specs.keys.sorted()

    fun promptDescription(
        requestText: String = "",
        source: String = "",
    ): String {
        val structured = if (isStructuredDocumentTask(requestText)) {
            specs.entries.filter {
                it.key in STRUCTURED_DOCUMENT_TOOLS
            }
        } else {
            specs.entries
        }
        val entries = structured.filter {
            source == "telegram" ||
                it.key !in TELEGRAM_ONLY_TOOLS
        }
        return entries.joinToString("\n") { (name, spec) ->
            val arguments = spec.arguments.entries.joinToString(", ") {
                (argumentName, argument) ->
                "$argumentName:${argument.type.label}" +
                    if (argument.required) "" else "?"
            }
            "$name($arguments) -> ${spec.effect.name.lowercase()}"
        }
    }

    private val YingArgumentType.label: String
        get() = when (this) {
            YingArgumentType.STRING -> "a string"
            YingArgumentType.OBJECT -> "an object"
            YingArgumentType.NUMBER -> "a number"
            YingArgumentType.ARRAY -> "an array"
            YingArgumentType.BOOLEAN -> "a boolean"
        }

    private fun YingArgumentType.matches(value: Any?): Boolean =
        when (this) {
            YingArgumentType.STRING ->
                value is String && value.isNotBlank()
            YingArgumentType.OBJECT -> value is JSONObject
            YingArgumentType.NUMBER -> value is Number
            YingArgumentType.ARRAY -> value is JSONArray
            YingArgumentType.BOOLEAN -> value is Boolean
        }

    private fun isStructuredDocumentTask(value: String): Boolean =
        STRUCTURED_DOCUMENT_INTENT.containsMatchIn(value)

    private val STRUCTURED_DOCUMENT_INTENT = Regex(
        """(?i)xlsx|csv|excel|spreadsheet|pdf|docx|pptx|""" +
            """表格|文档|报告|报表|思维导图|mind\s*map""",
    )

    private val STRUCTURED_DOCUMENT_TOOLS = setOf(
        "workspace_list",
        "workspace_read_text",
        "document_extract",
            "document_preview",
        "document_create",
        "knowledge_ingest",
        "knowledge_search",
        "knowledge_read",
        "spreadsheet_read",
        "spreadsheet_update",
        "spreadsheet_report",
        "mind_map_create",
        "mind_map_read",
        "mind_map_update",
    )

    private val TELEGRAM_ONLY_TOOLS = setOf(
        "telegram_agent_list",
        "telegram_delegate",
        "telegram_orchestrate",
    )

    private val MCP_SHARED_TOOLS = setOf(
        "search_notes",
        "read_note",
        "read_media_index",
        "list_calendar",
        "list_calendar_events",
        "list_tasks",
        "list_places",
        "list_routes",
    )
}
