package com.xiaoying.journal

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

class YingExtensionTools(
    private val skills: YingSkillStore? = null,
    private val knowledge: YingKnowledgeStore? = null,
    private val documentIngestor: YingDocumentIngestor? = null,
    private val personal: YingPersonalContextStore? = null,
    private val mcpStore: YingMcpStore? = null,
    private val mcpClient: YingMcpClient = YingMcpClient(),
    private val skillSourceInstaller: YingSkillSourceInstaller? = null,
    private val ima: YingImaClient? = null,
    private val backgroundTasks: YingBackgroundTaskStore? = null,
    private val memoryReview: ((Int) -> JSONObject)? = null,
) {
    fun executeUndoable(
        validated: YingValidatedToolCall,
        sourceRunId: String = "",
    ): JSONObject {
        if (
            validated.call.tool in setOf(
                "memory_remember",
                "memory_record_outcome",
                "memory_update",
                "memory_forget",
            )
        ) {
            return executeUndoableMemories(validated, sourceRunId)
        }
        if (
            validated.call.tool in setOf(
                "experience_remember",
                "experience_rule_update",
                "experience_forget",
            )
        ) {
            return executeUndoableExperienceRules(
                validated,
                sourceRunId,
            )
        }
        if (validated.call.tool in TRACKED_EXTENSION_TOOLS) {
            return executeUndoableExtension(validated, sourceRunId)
        }
        val document = when (validated.call.tool) {
            "identity_update" -> "identity"
            "profile_update" -> "profile"
            "experience_update" -> "experience"
            else -> return execute(validated, sourceRunId)
        }
        val store = requirePersonal()
        val before = personalDocument(store, document)
        val beforeRules = if (document == "experience") {
            store.snapshotExperienceRules()
        } else {
            JSONArray()
        }
        val beforeDigest = personalDigest(store, document)
        val result = execute(validated, sourceRunId)
        val afterDigest = personalDigest(store, document)
        return result
            .put(
                "_mutationPreview",
                "Update Ying's $document document.",
            )
            .put(
                "_mutationBeforeDigest",
                beforeDigest,
            )
            .put(
                "_mutationAfterDigest",
                afterDigest,
            )
            .put("_mutationUndoKind", "personal_context")
            .put("_mutationReversible", true)
            .put(
                "_mutationUndoData",
                JSONObject()
                    .put("kind", "personal_context")
                    .put("document", document)
                    .put("before", before)
                    .put("beforeRules", beforeRules)
                    .put(
                        "afterDigest",
                        afterDigest,
                    ),
            )
    }

    private fun executeUndoableExtension(
        validated: YingValidatedToolCall,
        sourceRunId: String,
    ): JSONObject {
        val before = extensionState(validated)
        val result = try {
            execute(validated, sourceRunId)
        } catch (error: Exception) {
            runCatching { restoreExtensionState(before) }
            throw error
        }
        val after = extensionState(validated)
        if (before.toString() == after.toString()) {
            return result
                .put("_mutationPreview", "No extension data changed.")
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        val afterDigest = YingMutationContract.digest(after.toString())
        return result
            .put("_mutationPreview", extensionPreview(validated.call.tool))
            .put(
                "_mutationBeforeDigest",
                YingMutationContract.digest(before.toString()),
            )
            .put("_mutationAfterDigest", afterDigest)
            .put("_mutationUndoKind", "extension_state")
            .put("_mutationReversible", true)
            .put(
                "_mutationUndoData",
                JSONObject()
                    .put("kind", "extension_state")
                    .put("stateKind", before.optString("stateKind"))
                    .put("beforeState", before)
                    .put("afterDigest", afterDigest),
            )
    }

    private fun executeUndoableMemories(
        validated: YingValidatedToolCall,
        sourceRunId: String,
    ): JSONObject {
        val store = requirePersonal()
        val before = store.snapshotMemories()
        val result = execute(validated, sourceRunId)
        val after = store.snapshotMemories()
        return result
            .put(
                "_mutationPreview",
                "Update Ying's long-term memory.",
            )
            .put(
                "_mutationBeforeDigest",
                YingMutationContract.digest(before.toString()),
            )
            .put(
                "_mutationAfterDigest",
                YingMutationContract.digest(after.toString()),
            )
            .put("_mutationUndoKind", "memory")
            .put("_mutationReversible", true)
            .put(
                "_mutationUndoData",
                JSONObject()
                    .put("kind", "memory")
                    .put("beforeMemories", before)
                    .put(
                        "afterDigest",
                        YingMutationContract.digest(after.toString()),
                    ),
            )
    }

    private fun executeUndoableExperienceRules(
        validated: YingValidatedToolCall,
        sourceRunId: String,
    ): JSONObject {
        val store = requirePersonal()
        val before = store.snapshotExperienceRules()
        val result = execute(validated, sourceRunId)
        val after = store.snapshotExperienceRules()
        return result
            .put(
                "_mutationPreview",
                "Update Ying's working rules.",
            )
            .put(
                "_mutationBeforeDigest",
                YingMutationContract.digest(before.toString()),
            )
            .put(
                "_mutationAfterDigest",
                YingMutationContract.digest(after.toString()),
            )
            .put("_mutationUndoKind", "experience_rules")
            .put("_mutationReversible", true)
            .put(
                "_mutationUndoData",
                JSONObject()
                    .put("kind", "experience_rules")
                    .put("beforeRules", before)
                    .put(
                        "afterDigest",
                        YingMutationContract.digest(after.toString()),
                    ),
            )
    }

    fun preflightUndo(undoData: JSONObject) {
        when (undoData.optString("kind")) {
            "extension_state" -> {
                val afterDigest = undoData.optString("afterDigest")
                check(
                    YingMutationContract.digest(
                        currentExtensionState(undoData).toString(),
                    ) == afterDigest,
                ) {
                    "Extension data changed before Undo."
                }
            }
            "personal_context" -> {
                val store = requirePersonal()
                val document = undoData.optString("document")
                check(
                    personalDigest(store, document) ==
                        undoData.optString("afterDigest"),
                ) {
                    "This personal-context document changed before Undo."
                }
            }
            "experience_rules" -> {
                val store = requirePersonal()
                check(
                    YingMutationContract.digest(
                        store.snapshotExperienceRules().toString(),
                    ) == undoData.optString("afterDigest"),
                ) {
                    "Working rules changed before Undo."
                }
            }
            "memory" -> {
                val store = requirePersonal()
                check(
                    YingMutationContract.digest(
                        store.snapshotMemories().toString(),
                    ) == undoData.optString("afterDigest"),
                ) {
                    "Long-term memory changed before Undo."
                }
            }
            else -> throw IllegalArgumentException(
                "This personal-context change cannot be undone.",
            )
        }
    }

    fun undoMutation(undoData: JSONObject): JSONObject {
        preflightUndo(undoData)
        if (undoData.optString("kind") == "extension_state") {
            val before = undoData.getJSONObject("beforeState")
            restoreExtensionState(before)
            return JSONObject()
                .put("ok", true)
                .put("extension", before.optString("stateKind"))
                .put("restored", true)
        }
        val store = requirePersonal()
        if (undoData.optString("kind") == "experience_rules") {
            store.restoreExperienceRules(
                undoData.optJSONArray("beforeRules") ?: JSONArray(),
            )
            return JSONObject()
                .put("ok", true)
                .put("document", "experience_rules")
                .put("restored", true)
        }
        if (undoData.optString("kind") == "memory") {
            store.restoreMemories(
                undoData.optJSONArray("beforeMemories") ?: JSONArray(),
            )
            return JSONObject()
                .put("ok", true)
                .put("document", "memory")
                .put("restored", true)
        }
        val document = undoData.optString("document")
        val before = undoData.optString("before")
        when (document) {
            "identity" -> store.restoreIdentity(before)
            "profile" -> store.restoreProfile(before)
            "experience" -> store.restoreExperienceRules(
                undoData.optJSONArray("beforeRules") ?: JSONArray(),
            )
            else -> throw IllegalArgumentException(
                "Unknown personal-context document.",
            )
        }
        return JSONObject()
            .put("ok", true)
            .put("document", document)
            .put("restored", true)
    }

    private fun extensionState(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val kind = extensionStateKind(validated.call.tool)
        val data = when (kind) {
            "knowledge_collections" -> JSONObject().put(
                "items",
                requireKnowledge().collectionsSnapshot(),
            )
            "knowledge_source_ids" -> JSONObject().put(
                "items",
                JSONArray(requireKnowledge().sourceIds()),
            )
            "knowledge_source" -> {
                val sourceId = validated.call.arguments
                    .optString("sourceId")
                JSONObject()
                    .put("sourceId", sourceId)
                    .put(
                        "source",
                        requireKnowledge().sourceSnapshot(sourceId)
                            ?: JSONObject.NULL,
                    )
            }
            "skill_state" -> requireSkills().snapshotState()
            "mcp_state" -> requireMcpStore().snapshotState()
            else -> throw IllegalArgumentException(
                "Unsupported extension mutation state.",
            )
        }
        return JSONObject()
            .put("stateKind", kind)
            .put("data", data)
    }

    private fun currentExtensionState(undoData: JSONObject): JSONObject {
        val before = undoData.getJSONObject("beforeState")
        val kind = before.optString("stateKind")
        val beforeData = before.optJSONObject("data") ?: JSONObject()
        val data = when (kind) {
            "knowledge_collections" -> JSONObject().put(
                "items",
                requireKnowledge().collectionsSnapshot(),
            )
            "knowledge_source_ids" -> JSONObject().put(
                "items",
                JSONArray(requireKnowledge().sourceIds()),
            )
            "knowledge_source" -> {
                val sourceId = beforeData.optString("sourceId")
                JSONObject()
                    .put("sourceId", sourceId)
                    .put(
                        "source",
                        requireKnowledge().sourceSnapshot(sourceId)
                            ?: JSONObject.NULL,
                    )
            }
            "skill_state" -> requireSkills().snapshotState()
            "mcp_state" -> requireMcpStore().snapshotState()
            else -> throw IllegalArgumentException(
                "Unsupported extension mutation state.",
            )
        }
        return JSONObject()
            .put("stateKind", kind)
            .put("data", data)
    }

    private fun restoreExtensionState(before: JSONObject) {
        val kind = before.optString("stateKind")
        val data = before.optJSONObject("data") ?: JSONObject()
        when (kind) {
            "knowledge_collections" -> requireKnowledge()
                .restoreCollections(
                    data.optJSONArray("items") ?: JSONArray(),
                )
            "knowledge_source_ids" -> {
                val keep = data.optJSONArray("items")
                    ?.let { items ->
                        buildSet {
                            for (index in 0 until items.length()) {
                                val id = items.optString(index).trim()
                                if (id.isNotBlank()) add(id)
                            }
                        }
                    }
                    .orEmpty()
                requireKnowledge().sourceIds()
                    .filterNot(keep::contains)
                    .forEach(requireKnowledge()::remove)
            }
            "knowledge_source" -> {
                data.optJSONObject("source")?.let {
                    requireKnowledge().restoreSource(it)
                }
            }
            "skill_state" -> requireSkills().restoreState(data)
            "mcp_state" -> requireMcpStore().restoreState(data)
            else -> throw IllegalArgumentException(
                "Unsupported extension mutation state.",
            )
        }
    }

    private fun extensionStateKind(tool: String): String = when (tool) {
        "knowledge_create_collection",
        "knowledge_rename_collection",
        "knowledge_remove_collection",
        "knowledge_update_collection_instructions",
        -> "knowledge_collections"
        "knowledge_ingest" -> "knowledge_source_ids"
        "knowledge_remove" -> "knowledge_source"
        "skill_install",
        "skill_install_catalog",
        "skill_install_github",
        "skill_enable",
        "skill_disable",
        "skill_remove",
        "skill_revoke",
        -> "skill_state"
        "mcp_install",
        "mcp_refresh",
        "mcp_enable",
        "mcp_disable",
        "mcp_remove",
        "mcp_revoke",
        -> "mcp_state"
        else -> throw IllegalArgumentException(
            "Unsupported extension mutation: $tool",
        )
    }

    private fun extensionPreview(tool: String): String = when (tool) {
        "knowledge_ingest" -> "Add a source to the local knowledge library."
        "knowledge_remove" -> "Remove a source from the local knowledge library."
        "knowledge_create_collection" -> "Create a knowledge collection."
        "knowledge_rename_collection" ->
            "Rename a knowledge collection."
        "knowledge_remove_collection" ->
            "Remove an empty knowledge collection."
        "knowledge_update_collection_instructions" ->
            "Update knowledge collection instructions."
        "skill_install",
        "skill_install_catalog",
        "skill_install_github",
        -> "Install or update a Skill."
        "skill_enable" -> "Enable a Skill."
        "skill_disable" -> "Disable a Skill."
        "skill_remove" -> "Remove a Skill."
        "skill_revoke" -> "Revoke an installed Skill version."
        "mcp_install" -> "Install or replace an MCP server."
        "mcp_refresh" -> "Refresh an MCP server catalog."
        "mcp_enable" -> "Enable an MCP server."
        "mcp_disable" -> "Disable an MCP server."
        "mcp_remove" -> "Remove an MCP server."
        "mcp_revoke" -> "Revoke an installed MCP endpoint."
        else -> "Update Ying extension data."
    }

    fun execute(
        validated: YingValidatedToolCall,
        sourceRunId: String = "",
    ): JSONObject {
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "identity_read" -> JSONObject()
                .put("identity", requirePersonal().identity())
            "identity_update" -> {
                requirePersonal().updateIdentity(args.optString("text"))
                JSONObject().put("updated", true)
            }
            "profile_read" -> JSONObject()
                .put("profile", requirePersonal().profile())
            "profile_update" -> {
                requirePersonal().updateProfile(args.optString("text"))
                JSONObject().put("updated", true)
            }
            "experience_read" -> JSONObject()
                .put("experience", requirePersonal().experience())
            "experience_update" -> {
                requirePersonal().updateExperience(args.optString("text"))
                JSONObject().put("updated", true)
            }
            "experience_list" -> JSONObject()
                .put("items", requirePersonal().experienceRules())
                .put("document", requirePersonal().experience())
            "experience_remember" -> requirePersonal()
                .rememberExperience(
                    args.optString("text"),
                    stringList(args.optJSONArray("taskTypes")),
                    args.optString("sourceRunId")
                        .ifBlank { sourceRunId },
                )
            "experience_rule_update" -> {
                val current = currentExperience(
                    args.optString("id"),
                )
                requirePersonal().updateExperienceRule(
                    args.optString("id"),
                    args.optString("text"),
                    args.optJSONArray("taskTypes")
                        ?.let(::stringList)
                        ?: stringList(
                            current.optJSONArray("taskTypes"),
                        ),
                    if (args.has("enabled")) {
                        args.optBoolean("enabled")
                    } else {
                        current.optBoolean("enabled", true)
                    },
                )
            }
            "experience_forget" -> {
                requirePersonal().removeExperience(
                    args.optString("id"),
                )
                JSONObject().put("forgotten", args.optString("id"))
            }
            "memory_list" -> JSONObject()
                .put("items", requirePersonal().list())
            "memory_search" -> requirePersonal().search(
                args.optString("query"),
                args.optInt("limit", 6),
                args.optString("scope"),
                includeHistory = if (args.has("includeHistory")) {
                    args.optBoolean("includeHistory")
                } else {
                    true
                },
                includeProfile = if (args.has("includeProfile")) {
                    args.optBoolean("includeProfile")
                } else {
                    true
                },
            )
            "memory_review" -> (
                memoryReview
                    ?: throw IllegalStateException(
                        "Memory review runtime is unavailable.",
                    )
                )(args.optInt("limit", 6))
            "memory_consolidation_preview" ->
                requirePersonal().previewConsolidation()
            "memory_consolidation_apply" ->
                requirePersonal().applyConsolidation(
                    JSONObject()
                        .put(
                            "watermark",
                            args.optString("watermark"),
                        )
                        .put(
                            "merges",
                            args.optJSONArray("merges")
                                ?: JSONArray(),
                        ),
                )
            "memory_consolidation_undo" ->
                requirePersonal().undoConsolidation()
            "memory_consolidation_status" ->
                requirePersonal().consolidationStatus()
            "memory_remember" -> {
                val store = requirePersonal()
                val result = store.propose(
                    args.optString("category"),
                    args.optString("text"),
                    args.optString("source"),
                    args.optInt("importance", 3),
                    args.optString("replacesId"),
                    sourceRunId = sourceRunId,
                    scope = args.optString("scope"),
                    memoryType = args.optString("memoryType"),
                    validFrom = memoryTimestamp(
                        args.optString("validFrom"),
                        endOfDay = false,
                    ),
                    validUntil = memoryTimestamp(
                        args.optString("validUntil"),
                        endOfDay = true,
                    ),
                    reviewAfterDays = args.optInt("reviewAfterDays", 0),
                    outcome = args.optString("outcome"),
                )
                if (
                    args.optBoolean("explicit", false) &&
                    result.optString("status") == "proposed"
                ) {
                    val id = result.optJSONObject("memory")
                        ?.optString("id")
                        .orEmpty()
                    if (id.isNotBlank() && store.confirm(id)) {
                        val confirmed = store.snapshotMemories()
                            .let { memories ->
                                (0 until memories.length())
                                    .map { memories.getJSONObject(it) }
                                    .firstOrNull {
                                        it.optString("id") == id
                                    }
                            }
                        result.put("status", "confirmed")
                            .put("confirmed", true)
                        if (confirmed != null) {
                            result.put("memory", confirmed)
                        }
                    }
                }
                result
            }
            "memory_record_outcome" -> requirePersonal().recordOutcome(
                id = args.optString("id"),
                success = args.optBoolean("success", false),
                note = args.optString("note"),
                sourceRunId = sourceRunId,
            )
            "memory_update" -> requirePersonal().update(
                args.optString("id"),
                args.optString("text"),
                if (args.has("importance")) {
                    args.optInt("importance")
                } else {
                    null
                },
            )
            "memory_forget" -> {
                requirePersonal().forget(args.optString("id"))
                JSONObject().put("forgotten", args.optString("id"))
            }
            "knowledge_ingest" -> {
                val ingestor = documentIngestor
                    ?: throw IllegalStateException(
                        "Knowledge ingestion is unavailable.",
                    )
                ingestor.ingest(
                    args.optString("path"),
                    args.optString("mimeType"),
                    args.optString(
                        "collectionId",
                        YingKnowledgeStore.DEFAULT_COLLECTION_ID,
                    ),
                )
            }
            "knowledge_list" -> {
                val collectionId = args.optString("collectionId")
                JSONObject().put(
                    "items",
                    if (collectionId.isBlank()) {
                        requireKnowledge().list()
                    } else {
                        requireKnowledge().list(collectionId)
                    },
                )
            }
            "knowledge_list_collections" -> JSONObject()
                .put("items", requireKnowledge().listCollections())
            "knowledge_create_collection" ->
                requireKnowledge().createCollection(
                    args.optString("name"),
                    args.optString("instructions"),
                )
            "knowledge_rename_collection" ->
                requireKnowledge().renameCollection(
                    args.optString("collectionId"),
                    args.optString("name"),
                )
            "knowledge_remove_collection" -> {
                requireKnowledge().removeCollection(
                    args.optString("collectionId"),
                )
                JSONObject().put(
                    "removed",
                    args.optString("collectionId"),
                )
            }
            "knowledge_update_collection_instructions" ->
                requireKnowledge().updateCollectionInstructions(
                    args.optString("collectionId"),
                    args.optString("instructions"),
                )
            "knowledge_search" -> requireKnowledge().search(
                args.optString("query"),
                args.optInt("limit", 8),
                args.optString("collectionId"),
            )
            "knowledge_read" -> requireKnowledge().read(
                args.optString("sourceId"),
                args.optInt("maxChars", 30_000),
            )
            "knowledge_remove" -> {
                requireKnowledge().remove(args.optString("sourceId"))
                JSONObject().put("removed", args.optString("sourceId"))
            }
            "skill_install" -> {
                val store = requireSkills()
                store.install(
                    args.getJSONObject("bundle").toString(),
                    args.optString("digest"),
                )
            }
            "skill_list" -> JSONObject()
                .put("items", requireSkills().list())
            "skill_search_github" -> JSONObject().put(
                "items",
                requireSkillSourceInstaller().search(
                    args.optString("query"),
                ),
            )
            "skill_install_catalog" -> requireSkills().install(
                YingSkillCatalog.bundle(args.optString("id")).toString(),
            )
            "skill_install_github" -> {
                val bundle = requireSkillSourceInstaller().install(
                    args.optString("repo"),
                    args.optString("path"),
                    args.optString("commit"),
                    args.optString("digest"),
                )
                requireSkills().install(
                    bundle.toString(),
                )
                    .put("sourceUrl", bundle.optString("sourceUrl"))
                    .put("sourceCommit", bundle.optString("sourceCommit"))
                    .put("sourceRef", bundle.optString("sourceRef"))
                    .put("description", bundle.optString("description"))
            }
            "skill_enable" -> requireSkills().setEnabled(
                args.optString("id"),
                true,
            )
            "skill_disable" -> requireSkills().setEnabled(
                args.optString("id"),
                false,
            )
            "skill_remove" -> {
                requireSkills().remove(args.optString("id"))
                JSONObject().put("removed", args.optString("id"))
            }
            "skill_revoke" -> requireSkills().revoke(
                args.optString("id"),
            )
            "mcp_install" -> requireMcpStore().install(
                args.optString("name"),
                args.optString("url"),
                args.optJSONObject("headers") ?: JSONObject(),
                args.optString("credentialPurpose"),
            )
            "mcp_list" -> JSONObject()
                .put("items", requireMcpStore().list())
            "mcp_refresh" -> {
                val store = requireMcpStore()
                val server = server(store, args.optString("serverId"))
                val catalog = mcpClient.refreshCatalog(server)
                store.updateCatalog(
                    server.id,
                    catalog.getJSONArray("tools"),
                    catalog.getJSONArray("resources"),
                    catalog.getJSONArray("prompts"),
                ).put("catalog", catalog)
            }
            "mcp_enable" -> requireMcpStore().setEnabled(
                args.optString("serverId"),
                true,
            )
            "mcp_disable" -> requireMcpStore().setEnabled(
                args.optString("serverId"),
                false,
            )
            "mcp_remove" -> {
                requireMcpStore().remove(args.optString("serverId"))
                JSONObject().put("removed", args.optString("serverId"))
            }
            "mcp_revoke" -> requireMcpStore().revoke(
                args.optString("serverId"),
            )
            "background_task_queue" -> {
                val prompt = args.optString("prompt").trim()
                require(prompt.isNotBlank()) {
                    "Background task prompt is required."
                }
                require(prompt.length <= 8_000) {
                    "Background task prompt is too long."
                }
                val dependencies = JSONArray().apply {
                    val source = args.optJSONArray("dependsOn")
                        ?: JSONArray()
                    for (index in 0 until source.length()) {
                        val id = source.optString(index).trim()
                        if (id.isNotBlank()) put(id)
                    }
                }
                val request = JSONObject()
                    .put("prompt", prompt)
                    .put("cloud", true)
                    .put("source", "background-agent")
                    .put("dependsOn", dependencies)
                args.optString("idempotencyKey")
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let {
                        request.put("idempotencyKey", it)
                    }
                args.optString("provider")
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?.let {
                        request.put("provider", it)
                    }
                val requestId = "bg-${UUID.randomUUID()}"
                val canonical = requireBackgroundTasks().enqueue(
                    requestId,
                    request.toString(),
                )
                requireBackgroundTasks().get(canonical)
                    ?: throw IllegalStateException(
                        "Queued background task is unavailable.",
                    )
            }
            "background_task_list" -> {
                val status = args.optString("status").trim()
                val limit = args.optInt("limit", 20).coerceIn(1, 30)
                val source = requireBackgroundTasks().list()
                val items = JSONArray()
                for (index in 0 until source.length()) {
                    val task = source.optJSONObject(index) ?: continue
                    if (
                        status.isNotBlank() &&
                        task.optString("status") != status
                    ) {
                        continue
                    }
                    items.put(JSONObject(task.toString()))
                    if (items.length() >= limit) break
                }
                JSONObject().put("items", items)
            }
            "ima_status",
            "ima_note_list",
            "ima_note_search",
            "ima_note_read",
            "ima_note_create",
            "ima_note_append",
            "ima_knowledge_base_search",
            "ima_knowledge_search",
            "ima_knowledge_add_url",
            "ima_add_note_to_knowledge",
            -> requireIma().execute(validated)
            else -> executeDynamic(validated)
        }
    }

    fun dynamicPrompt(): String {
        val store = mcpStore ?: return ""
        val lines = mutableListOf<String>()
        store.enabled().forEach { server ->
            val tools = server.tools
            for (index in 0 until tools.length()) {
                val tool = tools.optJSONObject(index) ?: continue
                val name = cleanToolName(tool.optString("name"))
                if (name.isBlank()) continue
                val description = tool.optString("description")
                    .replace('\n', ' ')
                    .take(240)
                lines += "mcp.${server.id}.$name(arguments: an object) -> " +
                    "external action${if (description.isBlank()) "" else ": $description"}"
            }
        }
        return lines.joinToString("\n")
    }

    fun validateDynamic(call: YingToolCall): YingValidatedToolCall? {
        if (!call.tool.startsWith("mcp.")) return null
        val (serverId, toolName) = parseDynamicName(call.tool)
        val server = requireMcpStore().servers()
            .firstOrNull { it.id == serverId && it.enabled }
            ?: throw IllegalArgumentException(
                "MCP server $serverId is not enabled.",
            )
        val tool = (0 until server.tools.length())
            .mapNotNull { index -> server.tools.optJSONObject(index) }
            .firstOrNull {
                cleanToolName(it.optString("name")) == toolName
            }
            ?: throw IllegalArgumentException(
                "MCP tool ${call.tool} is not available.",
            )
        validateSchema(
            call.arguments,
            tool.optJSONObject("inputSchema") ?: JSONObject(),
        )
        return YingValidatedToolCall(call, YingToolEffect.EXTERNAL_ACTION)
    }

    private fun executeDynamic(
        validated: YingValidatedToolCall,
    ): JSONObject {
        require(validated.call.tool.startsWith("mcp.")) {
            "Unknown Ying extension tool: ${validated.call.tool}"
        }
        val (serverId, toolName) = parseDynamicName(validated.call.tool)
        val server = server(requireMcpStore(), serverId)
        require(server.enabled) { "MCP server $serverId is disabled." }
        return mcpClient.call(
            server,
            toolName,
            validated.call.arguments,
        )
    }

    private fun server(store: YingMcpStore, id: String): YingMcpServerConfig =
        store.servers().firstOrNull {
            it.id == id && it.enabled && !it.revoked
        } ?: throw IllegalArgumentException(
            "MCP server $id is not enabled.",
        )

    private fun parseDynamicName(name: String): Pair<String, String> {
        val parts = name.removePrefix("mcp.").split('.', limit = 2)
        require(parts.size == 2 && parts.all(String::isNotBlank)) {
            "MCP tool name is invalid: $name"
        }
        return parts[0] to parts[1]
    }

    private fun cleanToolName(value: String): String =
        value.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(100)

    private fun validateSchema(arguments: JSONObject, schema: JSONObject) {
        val required = schema.optJSONArray("required") ?: return
        for (index in 0 until required.length()) {
            val name = required.optString(index)
            require(name.isNotBlank() && arguments.has(name)) {
                "MCP tool argument is missing: $name"
            }
        }
        val properties = schema.optJSONObject("properties") ?: return
        val keys = arguments.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val definition = properties.optJSONObject(name)
                ?: continue
            val type = definition.optString("type")
            val value = arguments.opt(name)
            val valid = when (type) {
                "string" -> value is String
                "number", "integer" ->
                    value is Number &&
                        (type != "integer" || value.toDouble() % 1.0 == 0.0)
                "boolean" -> value is Boolean
                "array" -> value is org.json.JSONArray
                "object" -> value is JSONObject
                else -> true
            }
            require(valid) {
                "MCP tool argument $name must be $type."
            }
        }
    }

    private fun requireSkills(): YingSkillStore =
        skills ?: throw IllegalStateException("Skill runtime is unavailable.")

    private fun requireKnowledge(): YingKnowledgeStore =
        knowledge ?: throw IllegalStateException(
            "Knowledge runtime is unavailable.",
        )

    private fun requirePersonal(): YingPersonalContextStore =
        personal ?: throw IllegalStateException(
            "Personal context runtime is unavailable.",
        )

    private fun personalDocument(
        store: YingPersonalContextStore,
        document: String,
    ): String = when (document) {
        "identity" -> store.identity()
        "profile" -> store.profile()
        "experience" -> store.experience()
        else -> throw IllegalArgumentException(
            "Unknown personal-context document.",
        )
    }

    private fun personalDigest(
        store: YingPersonalContextStore,
        document: String,
    ): String = when (document) {
        "experience" -> YingMutationContract.digest(
            store.snapshotExperienceRules().toString(),
        )
        else -> YingMutationContract.digest(
            personalDocument(store, document),
        )
    }

    private fun requireMcpStore(): YingMcpStore =
        mcpStore ?: throw IllegalStateException("MCP runtime is unavailable.")

    private fun requireIma(): YingImaClient =
        ima ?: throw IllegalStateException("IMA runtime is unavailable.")

    private fun requireBackgroundTasks(): YingBackgroundTaskStore =
        backgroundTasks ?: throw IllegalStateException(
            "Background task runtime is unavailable.",
        )

    private fun currentExperience(id: String): JSONObject {
        val rules = requirePersonal().experienceRules()
        for (index in 0 until rules.length()) {
            val item = rules.optJSONObject(index) ?: continue
            if (item.optString("id") != id) continue
            return item
        }
        throw IllegalArgumentException("Working rule is unavailable.")
    }

    private fun stringList(source: JSONArray?): List<String> {
        if (source == null) return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optString(index)
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
    }

    private fun memoryTimestamp(
        raw: String,
        endOfDay: Boolean,
    ): Long {
        val value = raw.trim()
        if (value.isBlank()) return 0L
        val zone = ZoneId.systemDefault()
        return runCatching {
            Instant.parse(value).toEpochMilli()
        }.recoverCatching {
            OffsetDateTime.parse(value).toInstant().toEpochMilli()
        }.recoverCatching {
            LocalDateTime.parse(value)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }.recoverCatching {
            val date = LocalDate.parse(value)
            val targetDate = if (endOfDay) {
                date.plusDays(1)
            } else {
                date
            }
            targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        }.getOrElse {
            throw IllegalArgumentException(
                "Memory date must use ISO-8601.",
            )
        }
    }

    private fun requireSkillSourceInstaller(): YingSkillSourceInstaller =
        skillSourceInstaller ?: throw IllegalStateException(
            "GitHub Skill installation is unavailable.",
        )

    companion object {
        private val TRACKED_EXTENSION_TOOLS = setOf(
            "knowledge_ingest",
            "knowledge_create_collection",
            "knowledge_rename_collection",
            "knowledge_remove_collection",
            "knowledge_update_collection_instructions",
            "knowledge_remove",
            "skill_install",
            "skill_install_catalog",
            "skill_install_github",
            "skill_enable",
            "skill_disable",
            "skill_remove",
            "skill_revoke",
            "mcp_install",
            "mcp_refresh",
            "mcp_enable",
            "mcp_disable",
            "mcp_remove",
            "mcp_revoke",
        )
    }
}
