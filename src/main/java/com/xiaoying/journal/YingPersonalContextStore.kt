package com.xiaoying.journal

import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class YingLongTermMemory(
    val id: String,
    val category: String,
    val text: String,
    val source: String,
    val importance: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val status: String = "confirmed",
    val replacesId: String = "",
    val supersededById: String = "",
    val sourceRunId: String = "",
    val scope: String = "personal",
    val lastUsedAt: Long = 0,
    val useCount: Int = 0,
    val memoryType: String = "",
    val validFrom: Long = 0,
    val validUntil: Long = 0,
    val verifiedAt: Long = 0,
    val reviewAfterDays: Int = 0,
    val evidence: List<YingMemoryEvidence> = emptyList(),
    val lastReviewedAt: Long = 0,
    val reviewOutcome: String = "",
    val reviewNote: String = "",
    val outcome: String = "",
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val lastOutcomeAt: Long = 0,
    val lastOutcomeRunId: String = "",
    val lastOutcomeNote: String = "",
)

data class YingExperienceRule(
    val id: String,
    val text: String,
    val taskTypes: Set<String>,
    val sourceRunId: String,
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

object YingExperienceTaskClassifier {
    fun classify(
        query: String,
        page: String = "",
        skillIds: Set<String> = emptySet(),
    ): Set<String> {
        val lower = query.lowercase()
        val result = linkedSetOf<String>()
        if (
            page == "editor" ||
            "journal-editor" in skillIds ||
            Regex("""编辑|排版|css|html|markdown|format|layout""")
                .containsMatchIn(lower)
        ) {
            result += "editor"
        }
        if (
            "travel-recap" in skillIds ||
            Regex("""摩旅|骑行|路线|旅程|travel|route|ride""")
                .containsMatchIn(lower)
        ) {
            result += "travel"
        }
        if (
            "web-brief" in skillIds ||
            Regex("""搜索|网页|链接|文章|新闻|研究|web|search|link|article""")
                .containsMatchIn(lower)
        ) {
            result += "research"
        }
        if (
            "receipt-organizer" in skillIds ||
            Regex("""文件|文档|pdf|word|docx|ppt|pptx|excel|xlsx|receipt|report""")
                .containsMatchIn(lower)
        ) {
            result += "documents"
        }
        if (
            Regex("""任务|待办|提醒|完成|task|todo|reminder""")
                .containsMatchIn(lower)
        ) {
            result += "tasks"
        }
        if (
            Regex("""日历|预约|复诊|日程|calendar|appointment""")
                .containsMatchIn(lower)
        ) {
            result += "calendar"
        }
        if (
            Regex("""记忆|偏好|资料|档案|memory|profile""")
                .containsMatchIn(lower)
        ) {
            result += "memory"
        }
        if (
            Regex(
                """随记|笔记|回顾|总结|整理|日记|journal|note|summary|review|recap""",
            )
                .containsMatchIn(lower)
        ) {
            result += "journal"
        }
        return result.ifEmpty { setOf("general") }
    }
}

class YingPersonalContextStore(root: File) {
    private val directory = File(root, "personal").apply { mkdirs() }
    private val identityFile = File(directory, "identity.md")
    private val profileFile = File(directory, "profile.md")
    private val experienceFile = File(directory, "experience.md")
    private val experienceRulesFile = File(directory, "experience-rules.json")
    private val memoriesFile = File(directory, "memories.json")
    private val memoriesMarkdownFile = File(directory, "memories.md")
    private val lock = Any()

    init {
        if (!identityFile.isFile) {
            identityFile.writeText(DEFAULT_IDENTITY)
        }
        if (!profileFile.isFile) {
            profileFile.writeText(DEFAULT_PROFILE)
        }
        if (!experienceFile.isFile) {
            experienceFile.writeText(DEFAULT_EXPERIENCE)
        }
        stripLegacyHeading(identityFile, "Ying Identity")
        stripLegacyHeading(profileFile, "User Profile")
        stripLegacyHeading(experienceFile, "Working Rules")
        migrateLegacyExperience()
    }

    fun identity(): String = synchronized(lock) {
        identityFile.readText().take(MAX_DOCUMENT_CHARS)
    }

    fun profile(): String = synchronized(lock) {
        profileFile.readText().take(MAX_DOCUMENT_CHARS)
    }

    fun experience(): String = synchronized(lock) {
        experienceDocument(
            readExperienceRules().filter { it.enabled },
        )
    }

    fun updateIdentity(text: String) =
        writeDocument(identityFile, withoutLegacyHeading(text, "Ying Identity"))

    fun updateProfile(text: String) =
        writeDocument(profileFile, withoutLegacyHeading(text, "User Profile"))

    fun restoreIdentity(text: String) {
        synchronized(lock) {
            atomicWrite(identityFile, text)
        }
    }

    fun restoreProfile(text: String) {
        synchronized(lock) {
            atomicWrite(profileFile, text)
        }
    }

    fun snapshotExperienceRules(): JSONArray = experienceRules()

    fun restoreExperienceRules(snapshot: JSONArray) {
        synchronized(lock) {
            val rules = buildList {
                for (index in 0 until snapshot.length()) {
                    val item = snapshot.optJSONObject(index) ?: continue
                    val taskTypes = item.optJSONArray("taskTypes")
                        ?: JSONArray()
                    add(
                        YingExperienceRule(
                            id = item.optString("id"),
                            text = item.optString("text"),
                            taskTypes = buildSet {
                                for (
                                    taskIndex in 0 until taskTypes.length()
                                ) {
                                    taskTypes.optString(taskIndex)
                                        .takeIf(String::isNotBlank)
                                        ?.let(::add)
                                }
                            }.ifEmpty { setOf("general") },
                            sourceRunId = item.optString("sourceRunId"),
                            enabled = item.optBoolean("enabled", true),
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt"),
                        ),
                    )
                }
            }
            writeExperienceRules(rules)
        }
    }

    fun updateExperience(text: String) {
        val cleaned = withoutLegacyHeading(text, "Working Rules").trim()
        require(cleaned.length <= MAX_DOCUMENT_CHARS) {
            "Personal context document is too long."
        }
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val rules = cleaned.lineSequence()
                .map(::cleanRuleLine)
                .filter(String::isNotBlank)
                .map { ruleText ->
                    YingExperienceRule(
                        id = "rule-${UUID.randomUUID()}",
                        text = ruleText,
                        taskTypes = setOf("general"),
                        sourceRunId = "",
                        enabled = true,
                        createdAt = now,
                        updatedAt = now,
                    )
                }
                .toList()
            writeExperienceRules(rules)
        }
    }

    fun experienceRules(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readExperienceRules()
                .sortedWith(
                    compareBy<YingExperienceRule> { it.createdAt }
                        .thenBy { it.id },
                )
                .forEach { put(describe(it)) }
        }
    }

    fun rememberExperience(
        text: String,
        taskTypes: Collection<String>,
        sourceRunId: String = "",
    ): JSONObject = synchronized(lock) {
        val cleanText = cleanExperienceText(text)
        val cleanTaskTypes = cleanTaskTypes(taskTypes)
        val rules = readExperienceRules()
        val duplicate = rules.firstOrNull {
            it.text.equals(cleanText, ignoreCase = true) &&
                it.taskTypes == cleanTaskTypes &&
                it.enabled
        }
        if (duplicate != null) return describe(duplicate)
        require(rules.size < MAX_EXPERIENCE_RULES) {
            "Working rule limit reached."
        }
        val now = System.currentTimeMillis()
        val rule = YingExperienceRule(
            id = "rule-${UUID.randomUUID()}",
            text = cleanText,
            taskTypes = cleanTaskTypes,
            sourceRunId = sourceRunId.trim().take(120),
            enabled = true,
            createdAt = now,
            updatedAt = now,
        )
        writeExperienceRules(rules + rule)
        describe(rule)
    }

    fun updateExperienceRule(
        id: String,
        text: String,
        taskTypes: Collection<String>,
        enabled: Boolean,
    ): JSONObject = synchronized(lock) {
        val rules = readExperienceRules()
        val current = rules.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException(
                "Working rule is unavailable.",
            )
        val next = current.copy(
            text = cleanExperienceText(text),
            taskTypes = cleanTaskTypes(taskTypes),
            enabled = enabled,
            updatedAt = System.currentTimeMillis(),
        )
        writeExperienceRules(
            rules.map { if (it.id == id) next else it },
        )
        describe(next)
    }

    fun setExperienceEnabled(id: String, enabled: Boolean): JSONObject {
        val current = synchronized(lock) {
            readExperienceRules().firstOrNull { it.id == id }
                ?: throw IllegalArgumentException(
                    "Working rule is unavailable.",
                )
        }
        return updateExperienceRule(
            id,
            current.text,
            current.taskTypes,
            enabled,
        )
    }

    fun removeExperience(id: String) {
        synchronized(lock) {
            val rules = readExperienceRules()
            require(rules.any { it.id == id }) {
                "Working rule is unavailable."
            }
            writeExperienceRules(rules.filterNot { it.id == id })
        }
    }

    fun mergeExperienceRulesFrom(file: File) {
        if (!file.isFile) return
        synchronized(lock) {
            val existing = readExperienceRules()
            val currentIds = existing.map { it.id }.toSet()
            val additions = runCatching {
                readExperienceRules(file)
            }.getOrDefault(emptyList())
                .filter { rule ->
                    rule.id !in currentIds &&
                        existing.none {
                            it.text.equals(rule.text, ignoreCase = true) &&
                                it.taskTypes == rule.taskTypes
                        }
                }
            if (additions.isNotEmpty()) {
                writeExperienceRules(existing + additions)
            }
        }
    }

    fun mergeFrom(sourceDirectory: File) {
        if (!sourceDirectory.isDirectory) return
        synchronized(lock) {
            mergeDefaultDocument(
                source = File(sourceDirectory, "identity.md"),
                target = identityFile,
                defaultText = DEFAULT_IDENTITY,
                forbiddenHeading = "Ying Identity",
            )
            mergeDefaultDocument(
                source = File(sourceDirectory, "profile.md"),
                target = profileFile,
                defaultText = DEFAULT_PROFILE,
                forbiddenHeading = "User Profile",
            )
            val incomingMemories = readMemories(
                File(sourceDirectory, "memories.json"),
            )
            val currentMemories = readMemories()
            val ids = currentMemories.map { it.id }.toSet()
            val added = incomingMemories.filter {
                it.id.isNotBlank() && it.id !in ids
            }.take(MAX_MEMORIES - currentMemories.size)
            if (added.isNotEmpty()) {
                writeMemories(currentMemories + added)
            }
            mergeExperienceRulesFrom(
                File(sourceDirectory, "experience-rules.json"),
            )
        }
    }

    fun remember(
        category: String,
        text: String,
        source: String = "",
        importance: Int = 3,
        sourceRunId: String = "",
        scope: String = "personal",
        memoryType: String = "",
        validFrom: Long = 0,
        validUntil: Long = 0,
        reviewAfterDays: Int = 0,
        outcome: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject = synchronized(lock) {
        val cleanText = cleanMemoryText(text)
        val cleanCategory = cleanMemoryCategory(category)
        val cleanScope = cleanMemoryScope(scope)
        val cleanType = cleanMemoryType(memoryType, cleanCategory)
        val cleanOutcome = cleanMemoryOutcome(outcome, cleanType)
        val cleanValidFrom = validFrom.coerceAtLeast(0)
        val cleanValidUntil = validUntil.coerceAtLeast(0)
        val cleanReviewDays = reviewAfterDays.coerceIn(
            0,
            MAX_REVIEW_AFTER_DAYS,
        )
        validateMemoryWindow(
            cleanValidFrom,
            cleanValidUntil,
            nowMillis,
        )
        val memories = readMemories()
        val duplicate = memories.firstOrNull {
            lifecycleOf(it, nowMillis) in CURRENT_OR_PENDING_LIFECYCLES &&
                it.category == cleanCategory &&
                it.text.equals(cleanText, ignoreCase = true) &&
                it.scope == cleanScope &&
                it.memoryType == cleanType
        }
        if (duplicate != null) return describe(duplicate, nowMillis)
        require(
            memories.count { it.status != "retracted" } < MAX_MEMORIES,
        ) {
            "Long-term memory limit reached."
        }
        val memory = YingLongTermMemory(
            id = "mem-${UUID.randomUUID()}",
            category = cleanCategory,
            text = cleanText,
            source = source.trim().take(500),
            importance = importance.coerceIn(1, 5),
            createdAt = nowMillis,
            updatedAt = nowMillis,
            status = "confirmed",
            sourceRunId = sourceRunId.trim().take(120),
            scope = cleanScope,
            memoryType = cleanType,
            validFrom = cleanValidFrom,
            validUntil = cleanValidUntil,
            verifiedAt = nowMillis,
            reviewAfterDays = cleanReviewDays,
            outcome = cleanOutcome,
        )
        writeMemories(memories + memory)
        describe(memory, nowMillis)
    }

    fun propose(
        category: String,
        text: String,
        source: String = "",
        importance: Int = 3,
        replacesId: String = "",
        sourceRunId: String = "",
        scope: String = "personal",
        memoryType: String = "",
        validFrom: Long = 0,
        validUntil: Long = 0,
        reviewAfterDays: Int = 0,
        outcome: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject = synchronized(lock) {
        val cleanText = cleanMemoryText(text)
        val cleanCategory = cleanMemoryCategory(category)
        val cleanSource = source.trim().take(500)
        val cleanImportance = importance.coerceIn(1, 5)
        val cleanSourceRunId = sourceRunId.trim().take(120)
        val cleanScope = cleanMemoryScope(scope)
        val cleanType = cleanMemoryType(memoryType, cleanCategory)
        val cleanOutcome = cleanMemoryOutcome(outcome, cleanType)
        val cleanValidFrom = validFrom.coerceAtLeast(0)
        val cleanValidUntil = validUntil.coerceAtLeast(0)
        val cleanReviewDays = reviewAfterDays.coerceIn(
            0,
            MAX_REVIEW_AFTER_DAYS,
        )
        validateMemoryWindow(
            cleanValidFrom,
            cleanValidUntil,
            nowMillis,
        )
        val memories = readMemories()
        val duplicate = memories.firstOrNull {
            lifecycleOf(it, nowMillis) in CURRENT_OR_PENDING_LIFECYCLES &&
                it.category == cleanCategory &&
                it.text.equals(cleanText, ignoreCase = true) &&
                it.scope == cleanScope &&
                it.memoryType == cleanType
        }
        if (duplicate != null) {
            return@synchronized JSONObject()
                .put("status", "duplicate")
                .put("memory", describe(duplicate, nowMillis))
        }
        val replacement = replacesId.trim()
        if (replacement.isNotBlank()) {
            val current = memories.firstOrNull { it.id == replacement }
                ?: throw IllegalArgumentException(
                    "Memory to replace is unavailable.",
                )
            val next = YingLongTermMemory(
                id = "mem-${UUID.randomUUID()}",
                category = cleanCategory,
                text = cleanText,
                source = cleanSource,
                importance = cleanImportance,
                createdAt = nowMillis,
                updatedAt = nowMillis,
                status = "proposed",
                replacesId = current.id,
                sourceRunId = cleanSourceRunId,
                scope = cleanScope,
                memoryType = cleanType,
                validFrom = cleanValidFrom,
                validUntil = cleanValidUntil,
                reviewAfterDays = cleanReviewDays,
                outcome = cleanOutcome,
            )
            require(
                memories.count {
                    it.status != "retracted" && it.id != current.id
                } < MAX_MEMORIES,
            ) {
                "Long-term memory limit reached."
            }
            writeMemories(memories + next)
            return@synchronized JSONObject()
                .put("status", "proposed")
                .put("memory", describe(next, nowMillis))
        }
        val conflicts = memories.filter {
            lifecycleOf(it, nowMillis) in CURRENT_OR_PENDING_LIFECYCLES &&
                it.category == cleanCategory &&
                memorySimilarity(it.text, cleanText) >=
                CONFLICT_SIMILARITY_THRESHOLD
        }
        if (conflicts.isNotEmpty()) {
            return@synchronized JSONObject()
                .put("status", "review_required")
                .put(
                    "candidate",
                    JSONObject()
                        .put("category", cleanCategory)
                        .put("memoryType", cleanType)
                        .put("text", cleanText)
                        .put("source", cleanSource)
                        .put("importance", cleanImportance)
                        .put("scope", cleanScope)
                        .put("outcome", cleanOutcome),
                )
                .put(
                    "conflicts",
                    JSONArray().apply {
                        conflicts.forEach {
                            put(describe(it, nowMillis))
                        }
                    },
                )
        }
        require(
            memories.count { it.status != "retracted" } < MAX_MEMORIES,
        ) {
            "Long-term memory limit reached."
        }
        val memory = YingLongTermMemory(
            id = "mem-${UUID.randomUUID()}",
            category = cleanCategory,
            text = cleanText,
            source = cleanSource,
            importance = cleanImportance,
            createdAt = nowMillis,
            updatedAt = nowMillis,
            status = "proposed",
            sourceRunId = cleanSourceRunId,
            scope = cleanScope,
            memoryType = cleanType,
            validFrom = cleanValidFrom,
            validUntil = cleanValidUntil,
            reviewAfterDays = cleanReviewDays,
            outcome = cleanOutcome,
        )
        writeMemories(memories + memory)
        JSONObject()
            .put("status", "proposed")
            .put("memory", describe(memory, nowMillis))
    }

    fun list(): JSONArray = synchronized(lock) {
        val now = System.currentTimeMillis()
        JSONArray().apply {
            readMemories()
                .filter { it.status == "confirmed" }
                .sortedWith(
                    compareBy<YingLongTermMemory> {
                        lifecycleRank(lifecycleOf(it, now))
                    }.thenByDescending {
                        it.importance
                    }.thenByDescending { it.updatedAt },
                )
                .forEach { put(describe(it, now)) }
        }
    }

    fun proposals(): JSONArray = synchronized(lock) {
        val now = System.currentTimeMillis()
        JSONArray().apply {
            readMemories()
                .filter { it.status == "proposed" }
                .sortedByDescending { it.updatedAt }
                .forEach { put(describe(it, now)) }
        }
    }

    fun confirm(id: String): Boolean = synchronized(lock) {
        val memories = readMemories()
        val current = memories.firstOrNull { it.id == id }
            ?: return@synchronized false
        if (current.status != "proposed") {
            return@synchronized current.status == "confirmed"
        }
        val now = System.currentTimeMillis()
        if (current.validUntil > 0 && current.validUntil <= now) {
            return@synchronized false
        }
        val confirmed = current.copy(
            status = "confirmed",
            updatedAt = now,
            verifiedAt = now,
            lastReviewedAt = now,
            reviewOutcome = YingMemoryReviewService.OUTCOME_SUPPORTED,
            reviewNote = "user_confirmed",
        )
        val replaced = current.replacesId.trim()
        writeMemories(
            memories.map { memory ->
                when {
                    memory.id == current.id -> confirmed
                    replaced.isNotBlank() && memory.id == replaced ->
                        memory.copy(
                            status = "retracted",
                            supersededById = confirmed.id,
                            updatedAt = now,
                        )
                    else -> memory
                }
            },
        )
        true
    }

    fun renew(
        id: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = synchronized(lock) {
        val memories = readMemories()
        val current = memories.firstOrNull { it.id == id }
            ?: return@synchronized false
        if (current.status != "confirmed") return@synchronized false
        val next = current.copy(
            verifiedAt = nowMillis,
            updatedAt = nowMillis,
            lastReviewedAt = nowMillis,
            reviewOutcome = YingMemoryReviewService.OUTCOME_SUPPORTED,
            reviewNote = "user_confirmed",
        )
        writeMemories(memories.map { if (it.id == id) next else it })
        true
    }

    fun retract(id: String): Boolean = synchronized(lock) {
        val memories = readMemories()
        val current = memories.firstOrNull { it.id == id }
            ?: return@synchronized false
        if (current.status == "retracted") return@synchronized true
        writeMemories(
            memories.map {
                if (it.id == id) {
                    it.copy(
                        status = "retracted",
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    it
                }
            },
        )
        true
    }

    fun snapshotMemories(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readMemories().forEach { put(describe(it)) }
        }
    }

    fun restoreMemories(snapshot: JSONArray) {
        synchronized(lock) {
            val memories = buildList {
                for (index in 0 until snapshot.length()) {
                    val item = snapshot.optJSONObject(index) ?: continue
                    add(parseMemory(item))
                }
            }
            writeMemories(memories)
        }
    }

    fun bindRunEvidence(
        runId: String,
        sessionId: String,
        request: String,
        response: String,
        events: JSONArray = JSONArray(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Int = synchronized(lock) {
        val cleanRunId = runId.trim()
        if (cleanRunId.isBlank()) return@synchronized 0
        val memories = readMemories()
        val targets = memories.filter {
            it.sourceRunId == cleanRunId ||
                it.lastOutcomeRunId == cleanRunId
        }
        if (targets.isEmpty()) return@synchronized 0
        val updated = memories.map { memory ->
            if (memory !in targets) return@map memory
            val refs = linkedMapOf<String, YingMemoryEvidence>()
            memory.evidence.forEach { refs[it.id] = it }
            listOf(
                YingMemoryEvidenceRules.fromText(
                    YingMemoryEvidenceRules.KIND_USER_REQUEST,
                    request,
                    sessionId = sessionId,
                    runId = cleanRunId,
                    observedAt = nowMillis,
                ),
                YingMemoryEvidenceRules.fromText(
                    YingMemoryEvidenceRules.KIND_RUN_RESULT,
                    response,
                    sessionId = sessionId,
                    runId = cleanRunId,
                    observedAt = nowMillis,
                ),
            ).filterNotNull().forEach { refs[it.id] = it }

            val matchingEvents = buildList {
                for (index in 0 until events.length()) {
                    val event = events.optJSONObject(index) ?: continue
                    val tool = event.optString("tool")
                    val args = event.optJSONObject("arguments") ?: JSONObject()
                    val result = event.optJSONObject("result") ?: JSONObject()
                    val memoryTool = tool == "memory_remember" &&
                        (
                            args.optString("text")
                                .equals(memory.text, ignoreCase = true) ||
                                result.toString().contains(memory.id)
                            )
                    if (memoryTool) add(event)
                }
                if (
                    isEmpty() &&
                    memory.memoryType in setOf(
                        MEMORY_TYPE_AGENT_CASE,
                        MEMORY_TYPE_WORKFLOW,
                    )
                ) {
                    val nonReadEvents = buildList {
                        for (index in 0 until events.length()) {
                            val event =
                                events.optJSONObject(index) ?: continue
                            if (
                                event.optString("effect")
                                    .equals("READ", ignoreCase = true)
                            ) {
                                continue
                            }
                            add(event)
                        }
                    }
                    addAll(nonReadEvents.takeLast(MAX_CASE_EVIDENCE_EVENTS))
                }
            }
            matchingEvents.forEach { event ->
                val args = event.optJSONObject("arguments") ?: JSONObject()
                val result = event.optJSONObject("result") ?: JSONObject()
                val quote = buildString {
                    append(args.toString())
                    append('\n')
                    append(result.toString())
                }
                YingMemoryEvidenceRules.fromText(
                    YingMemoryEvidenceRules.KIND_TOOL_EVENT,
                    quote,
                    sessionId = sessionId,
                    runId = cleanRunId,
                    eventId = event.optLong("id"),
                    observedAt = event.optLong(
                        "createdAt",
                        nowMillis,
                    ),
                )?.let { refs[it.id] = it }
            }
            memory.copy(
                evidence = refs.values
                    .sortedBy { it.observedAt }
                    .takeLast(MAX_EVIDENCE_ITEMS),
            )
        }
        writeMemories(updated)
        targets.size
    }

    fun recordOutcome(
        id: String,
        success: Boolean,
        note: String = "",
        sourceRunId: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject = synchronized(lock) {
        val memories = readMemories()
        val current = memories.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException(
                "Long-term memory is unavailable.",
            )
        require(current.status == "confirmed") {
            "Only confirmed memory can record an outcome."
        }
        val next = current.copy(
            successCount = current.successCount + if (success) 1 else 0,
            failureCount = current.failureCount + if (success) 0 else 1,
            lastOutcomeAt = nowMillis,
            lastOutcomeRunId = sourceRunId.trim().take(120),
            lastOutcomeNote = note.trim()
                .replace(Regex("\\s+"), " ")
                .take(MAX_OUTCOME_NOTE_CHARS),
        )
        writeMemories(memories.map { if (it.id == id) next else it })
        describe(next, nowMillis)
    }

    internal fun reviewCandidates(
        limit: Int,
        nowMillis: Long,
    ): List<YingLongTermMemory> = synchronized(lock) {
        val recentlyReviewedBefore =
            nowMillis - RECENT_REVIEW_WINDOW_MILLIS
        readMemories()
            .filter {
                it.status == "confirmed" &&
                    lifecycleOf(it, nowMillis) in
                    CURRENT_MEMORY_LIFECYCLES + LIFECYCLE_EXPIRED
            }
            .sortedWith(
                compareBy<YingLongTermMemory> { memory ->
                    val lifecycle = lifecycleOf(memory, nowMillis)
                    val recentlyReviewed =
                        memory.lastReviewedAt > recentlyReviewedBefore
                    when {
                        recentlyReviewed -> 3
                        lifecycle == LIFECYCLE_REVIEW_DUE -> 0
                        lifecycle == LIFECYCLE_EXPIRED -> 1
                        memory.lastReviewedAt == 0L -> 2
                        else -> 2
                    }
                }.thenBy { it.lastReviewedAt }
                    .thenByDescending { it.importance }
                    .thenBy { it.createdAt },
            )
            .take(limit.coerceIn(1, MAX_REVIEW_ITEMS))
    }

    internal fun reviewLifecycle(
        memory: YingLongTermMemory,
        nowMillis: Long,
    ): String = lifecycleOf(memory, nowMillis)

    internal fun recordEvidenceReview(
        id: String,
        outcome: String,
        note: String,
        nowMillis: Long,
    ): Boolean = synchronized(lock) {
        val cleanOutcome = outcome.trim().lowercase()
        if (cleanOutcome !in REVIEW_OUTCOMES) return@synchronized false
        val memories = readMemories()
        val current = memories.firstOrNull {
            it.id == id && it.status == "confirmed"
        } ?: return@synchronized false
        val next = current.copy(
            lastReviewedAt = nowMillis,
            reviewOutcome = cleanOutcome,
            reviewNote = note.trim().take(MAX_REVIEW_NOTE_CHARS),
        )
        writeMemories(memories.map { if (it.id == id) next else it })
        true
    }

    fun search(
        query: String,
        limit: Int = 6,
        scope: String = "",
        includeHistory: Boolean = false,
        includeProfile: Boolean = false,
        excerptLimit: Int = MAX_MEMORY_CHARS,
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject {
        val cleanQuery = query.trim()
        val terms = memoryTerms(cleanQuery)
        val cleanScope = scope.trim().lowercase()
        synchronized(lock) {
            val allMemories = readMemories()
            val now = nowMillis
            val ranked = if (terms.isEmpty()) {
                emptyList()
            } else {
                val candidates = allMemories
                    .filter {
                        val lifecycle = lifecycleOf(it, now)
                        it.status == "confirmed" &&
                            (
                                cleanScope.isBlank() ||
                                    it.scope == cleanScope
                                ) &&
                            (
                                lifecycle in CURRENT_MEMORY_LIFECYCLES ||
                                    (
                                        includeHistory &&
                                            lifecycle == LIFECYCLE_EXPIRED
                                        )
                                ) &&
                            (
                                includeProfile ||
                                    it.memoryType != MEMORY_TYPE_PROFILE
                                )
                    }
                    .mapNotNull { memory ->
                        val haystack = (
                            memory.text + " " + memory.category + " " +
                                memory.memoryType
                            ).lowercase()
                        val matched = terms.filter(haystack::contains)
                        val lexical =
                            matched.sumOf { maxOf(1, it.length) }
                        val minimumMatches =
                            if (terms.size >= 4) 2 else 1
                        if (
                            matched.size < minimumMatches ||
                            lexical < MIN_MEMORY_MATCH_SCORE
                        ) {
                            null
                        } else {
                            val anchor = maxOf(
                                memory.lastUsedAt,
                                memory.updatedAt,
                                memory.createdAt,
                            )
                            val ageDays = (
                                (now - anchor).coerceAtLeast(0L) /
                                    MILLIS_PER_DAY
                                )
                            val recencyWindow =
                                if (memory.lastUsedAt > 0) 30.0 else 180.0
                            val recency = 1.0 /
                                (1.0 + ageDays / recencyWindow)
                            val usage =
                                kotlin.math.ln(1.0 + memory.useCount)
                            val score = lexical.toDouble() +
                                memory.importance * 0.35 +
                                recency * 0.4 +
                                usage * 0.25
                            MemoryRanking(
                                memory,
                                score,
                                lifecycleOf(memory, now),
                            )
                        }
                    }
                    .sortedWith(
                        compareByDescending<MemoryRanking> {
                            it.lifecycle in CURRENT_MEMORY_LIFECYCLES
                        }.thenByDescending { it.score }
                            .thenByDescending { it.memory.importance }
                            .thenByDescending { it.memory.updatedAt },
                    )
                val bestScore = candidates.firstOrNull()?.score ?: 0.0
                candidates
                    .filter {
                        it.score >=
                            bestScore * MIN_RELATIVE_MEMORY_SCORE
                    }
                    .take(limit.coerceIn(1, 12))
            }
            val currentRankedIds = ranked
                .filter {
                    it.lifecycle in CURRENT_MEMORY_LIFECYCLES
                }
                .map { it.memory.id }
                .toSet()
            if (currentRankedIds.isNotEmpty()) {
                writeMemories(
                    allMemories.map { memory ->
                        if (memory.id in currentRankedIds) {
                            memory.copy(
                                lastUsedAt = now,
                                useCount = memory.useCount + 1,
                            )
                        } else {
                            memory
                        }
                    },
                )
            }
            val citations = JSONArray()
            ranked.forEachIndexed { index, ranking ->
                val memory = ranking.memory
                val excerpt = memory.text.take(
                    excerptLimit.coerceIn(
                        MIN_MEMORY_EXCERPT_CHARS,
                        MAX_MEMORY_CHARS,
                    ),
                )
                citations.put(
                    JSONObject()
                        .put("id", "M${index + 1}")
                        .put("memoryId", memory.id)
                        .put("title", "Memory · ${memory.category}")
                        .put("category", memory.category)
                        .put("memoryType", memory.memoryType)
                        .put("excerpt", excerpt)
                        .put(
                            "excerptTruncated",
                            excerpt.length < memory.text.length,
                        )
                        .put("source", memory.source)
                        .put("sourceRunId", memory.sourceRunId)
                        .put("scope", memory.scope)
                        .put("useCount", memory.useCount)
                        .put("via", "memory")
                        .put("importance", memory.importance)
                        .put("lifecycle", ranking.lifecycle)
                        .put(
                            "current",
                            ranking.lifecycle in CURRENT_MEMORY_LIFECYCLES,
                        )
                        .put(
                            "reviewRequired",
                            ranking.lifecycle == LIFECYCLE_REVIEW_DUE,
                        )
                        .put("validFrom", memory.validFrom)
                        .put("validUntil", memory.validUntil)
                        .put("verifiedAt", memory.verifiedAt)
                        .put("reviewAfterDays", memory.reviewAfterDays)
                        .put("evidenceCount", memory.evidence.size)
                        .put("outcome", memory.outcome)
                        .put("successCount", memory.successCount)
                        .put("failureCount", memory.failureCount),
                )
            }
            return JSONObject()
                .put("query", cleanQuery)
                .put("citations", citations)
        }
    }

    fun mergeConfirmed(
        keepId: String,
        removeId: String,
    ): JSONObject = synchronized(lock) {
        require(keepId.isNotBlank() && removeId.isNotBlank()) {
            "Both memories are required."
        }
        require(keepId != removeId) {
            "Choose two different memories."
        }
        val memories = readMemories()
        val keep = memories.firstOrNull {
            it.id == keepId && it.status == "confirmed"
        } ?: throw IllegalArgumentException(
            "Memory to keep is unavailable.",
        )
        val remove = memories.firstOrNull {
            it.id == removeId && it.status == "confirmed"
        } ?: throw IllegalArgumentException(
            "Memory to merge is unavailable.",
        )
        val now = System.currentTimeMillis()
        val updatedKeep = keep.copy(
            updatedAt = now,
            verifiedAt = now,
        )
        writeMemories(
            memories.map { memory ->
                when (memory.id) {
                    keepId -> updatedKeep
                    removeId -> remove.copy(
                        status = "retracted",
                        supersededById = keep.id,
                        updatedAt = now,
                    )
                    else -> memory
                }
            },
        )
        describe(updatedKeep)
    }

    fun consolidationSuggestions(
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject = synchronized(lock) {
        val now = nowMillis
        val confirmed = readMemories()
            .filter {
                lifecycleOf(it, now) in CURRENT_MEMORY_LIFECYCLES
            }
        val termsById = confirmed.associate {
            it.id to comparableTerms(it.text)
        }
        val duplicatePairs = JSONArray()
        for (leftIndex in 0 until confirmed.size) {
            if (duplicatePairs.length() >= MAX_CONSOLIDATION_ITEMS) break
            val left = confirmed[leftIndex]
            for (
                rightIndex in leftIndex + 1 until confirmed.size
            ) {
                if (duplicatePairs.length() >= MAX_CONSOLIDATION_ITEMS) {
                    break
                }
                val right = confirmed[rightIndex]
                if (left.category != right.category) continue
                val leftTerms = termsById[left.id].orEmpty()
                val rightTerms = termsById[right.id].orEmpty()
                val smaller = minOf(
                    leftTerms.size,
                    rightTerms.size,
                )
                if (smaller < MIN_CONFLICT_TERMS) continue
                val shared = leftTerms.count(rightTerms::contains)
                if (shared < 2) continue
                val similarity = shared.toDouble() / smaller
                if (similarity < CONFLICT_SIMILARITY_THRESHOLD) continue
                duplicatePairs.put(
                    JSONObject()
                        .put("keepId", left.id)
                        .put("removeId", right.id)
                        .put("keepText", left.text)
                        .put("removeText", right.text)
                        .put(
                            "similarity",
                            (similarity * 100).toInt() / 100.0,
                        ),
                )
            }
        }
        val staleBefore = now - STALE_MEMORY_MILLIS
        val stale = JSONArray()
        confirmed
            .filter { memory ->
                if (lifecycleOf(memory, now) != LIFECYCLE_ACTIVE) {
                    return@filter false
                }
                val touched = maxOf(
                    memory.lastUsedAt,
                    memory.updatedAt,
                    memory.createdAt,
                )
                touched in 1 until staleBefore
            }
            .sortedBy {
                maxOf(it.lastUsedAt, it.updatedAt, it.createdAt)
            }
            .take(MAX_CONSOLIDATION_ITEMS)
            .forEach { memory ->
                stale.put(
                    JSONObject()
                        .put("id", memory.id)
                        .put("text", memory.text)
                        .put("category", memory.category)
                        .put("importance", memory.importance)
                        .put(
                            "lastActivityAt",
                            maxOf(
                                memory.lastUsedAt,
                                memory.updatedAt,
                                memory.createdAt,
                            ),
                        ),
                )
            }
        val reviewDue = JSONArray()
        confirmed
            .filter {
                lifecycleOf(it, now) == LIFECYCLE_REVIEW_DUE
            }
            .sortedBy {
                maxOf(it.verifiedAt, it.updatedAt, it.createdAt)
            }
            .take(MAX_CONSOLIDATION_ITEMS)
            .forEach { memory ->
                reviewDue.put(
                    JSONObject()
                        .put("id", memory.id)
                        .put("text", memory.text)
                        .put("category", memory.category)
                        .put("memoryType", memory.memoryType)
                        .put("importance", memory.importance)
                        .put("reviewAfterDays", memory.reviewAfterDays)
                        .put("verifiedAt", memory.verifiedAt)
                        .put("lifecycle", LIFECYCLE_REVIEW_DUE),
                )
            }
        JSONObject()
            .put("duplicates", duplicatePairs)
            .put("stale", stale)
            .put("reviewDue", reviewDue)
            .put(
                "total",
                duplicatePairs.length() +
                    stale.length() +
                    reviewDue.length(),
            )
    }

    fun update(
        id: String,
        text: String,
        importance: Int? = null,
    ): JSONObject = synchronized(lock) {
        val memories = readMemories()
        val current = memories.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Long-term memory is unavailable.")
        val now = System.currentTimeMillis()
        val next = current.copy(
            text = text.trim().take(MAX_MEMORY_CHARS).ifBlank {
                current.text
            },
            importance = (importance ?: current.importance).coerceIn(1, 5),
            updatedAt = now,
            verifiedAt = now,
            lastReviewedAt = now,
            reviewOutcome = YingMemoryReviewService.OUTCOME_SUPPORTED,
            reviewNote = "user_confirmed",
        )
        writeMemories(memories.map { if (it.id == id) next else it })
        describe(next)
    }

    fun forget(id: String) {
        synchronized(lock) {
            writeMemories(readMemories().filterNot { it.id == id })
        }
    }

    fun contextFor(
        query: String,
        taskTypes: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis(),
    ): JSONObject {
        val relevantTypes = taskTypes.ifEmpty {
            YingExperienceTaskClassifier.classify(query)
        }
        val relevantRules = synchronized(lock) {
            readExperienceRules().filter { rule ->
                rule.enabled && (
                    "general" in rule.taskTypes ||
                        rule.taskTypes.any(relevantTypes::contains)
                    )
            }
        }
        val fullIdentity = identity()
        val fullProfile = profile()
        val injectedIdentity = compactDocumentForInjection(
            fullIdentity,
            MAX_INJECTED_IDENTITY_CHARS,
            "identity_read",
        )
        val injectedProfile = compactDocumentForInjection(
            fullProfile,
            MAX_INJECTED_PROFILE_CHARS,
            "profile_read",
        )
        val injectedRules = relevantRules.take(
            MAX_INJECTED_EXPERIENCE_RULES,
        )
        val memoryContext = search(
            query = query,
            limit = MAX_INJECTED_MEMORIES,
            includeHistory =
                "memory" in relevantTypes ||
                    MEMORY_INTENT.containsMatchIn(query),
            includeProfile =
                "memory" in relevantTypes ||
                    MEMORY_INTENT.containsMatchIn(query),
            excerptLimit = MAX_INJECTED_MEMORY_CHARS,
            nowMillis = nowMillis,
        )
        return JSONObject()
            .put("identity", injectedIdentity)
            .put("profile", injectedProfile)
            .put(
                "experienceRules",
                JSONArray().apply {
                    injectedRules.forEach {
                        put(describeInjectedRule(it))
                    }
                },
            )
            .put("taskTypes", JSONArray(relevantTypes.sorted()))
            .put("memories", memoryContext)
            .put(
                "budget",
                JSONObject()
                    .put("identityChars", injectedIdentity.length)
                    .put(
                        "identityOriginalChars",
                        fullIdentity.trim().length,
                    )
                    .put(
                        "identityTruncated",
                        injectedIdentity.length < fullIdentity.trim().length,
                    )
                    .put("profileChars", injectedProfile.length)
                    .put(
                        "profileOriginalChars",
                        fullProfile.trim().length,
                    )
                    .put(
                        "profileTruncated",
                        injectedProfile.length < fullProfile.trim().length,
                    )
                    .put("ruleCount", injectedRules.size)
                    .put(
                        "omittedRules",
                        (relevantRules.size - injectedRules.size)
                            .coerceAtLeast(0),
                    )
                    .put(
                        "memoryExcerptLimit",
                        MAX_INJECTED_MEMORY_CHARS,
                    )
                    .put(
                        "fullDetailsVia",
                        JSONArray()
                            .put("identity_read")
                            .put("profile_read")
                            .put("experience_list")
                            .put("memory_search"),
                    ),
            )
    }

    private fun compactDocumentForInjection(
        text: String,
        maxChars: Int,
        sourceTool: String,
    ): String {
        val cleaned = text.trim()
        if (cleaned.length <= maxChars) return cleaned
        val suffix = "\n[truncated; call $sourceTool for full]\n"
        val keep = (maxChars - suffix.length).coerceAtLeast(1)
        return cleaned.take(keep).trimEnd() + suffix
    }

    private fun describeInjectedRule(
        rule: YingExperienceRule,
    ): JSONObject = JSONObject()
        .put("id", rule.id)
        .put("text", rule.text)
        .put(
            "taskTypes",
            JSONArray(rule.taskTypes.sorted()),
        )
        .put("sourceRunId", rule.sourceRunId)

    private fun migrateLegacyExperience() {
        if (experienceRulesFile.isFile) return
        val legacy = withoutLegacyHeading(
            experienceFile.readText(),
            "Working Rules",
        )
        val now = System.currentTimeMillis()
        val rules = legacy.lineSequence()
            .map(::cleanRuleLine)
            .filter(String::isNotBlank)
            .map { ruleText ->
                YingExperienceRule(
                    id = "rule-${UUID.randomUUID()}",
                    text = ruleText,
                    taskTypes = setOf("general"),
                    sourceRunId = "legacy-document",
                    enabled = true,
                    createdAt = now,
                    updatedAt = now,
                )
            }
            .toList()
        writeExperienceRules(rules)
    }

    private fun readExperienceRules(): List<YingExperienceRule> =
        readExperienceRules(experienceRulesFile)

    private fun readExperienceRules(file: File): List<YingExperienceRule> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val tasks = item.optJSONArray("taskTypes")
                        ?: JSONArray()
                    add(
                        YingExperienceRule(
                            id = item.optString("id"),
                            text = item.optString("text"),
                            taskTypes = buildSet {
                                for (
                                    taskIndex in 0 until tasks.length()
                                ) {
                                    tasks.optString(taskIndex)
                                        .takeIf(String::isNotBlank)
                                        ?.let(::add)
                                }
                            }.ifEmpty { setOf("general") },
                            sourceRunId = item.optString("sourceRunId"),
                            enabled = item.optBoolean("enabled", true),
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeExperienceRules(rules: List<YingExperienceRule>) {
        require(rules.size <= MAX_EXPERIENCE_RULES) {
            "Working rule limit reached."
        }
        val array = JSONArray()
        rules.forEach { array.put(describe(it)) }
        atomicWrite(experienceRulesFile, array.toString())
        atomicWrite(
            experienceFile,
            experienceDocument(rules.filter { it.enabled }).let {
                if (it.isBlank()) "" else "$it\n"
            },
        )
    }

    private fun describe(rule: YingExperienceRule): JSONObject =
        JSONObject()
            .put("id", rule.id)
            .put("text", rule.text)
            .put("taskTypes", JSONArray(rule.taskTypes.sorted()))
            .put("sourceRunId", rule.sourceRunId)
            .put("enabled", rule.enabled)
            .put("createdAt", rule.createdAt)
            .put("updatedAt", rule.updatedAt)

    private fun experienceDocument(
        rules: List<YingExperienceRule>,
    ): String = rules
        .sortedBy { it.createdAt }
        .joinToString("\n") { "- ${it.text}" }
        .take(MAX_DOCUMENT_CHARS)

    private fun cleanExperienceText(text: String): String {
        val cleaned = text.trim()
            .replace(Regex("\\s+"), " ")
            .removePrefix("- ")
            .trim()
        require(cleaned.isNotBlank()) { "Working rule text is required." }
        require(cleaned.length <= MAX_EXPERIENCE_TEXT_CHARS) {
            "Working rule is too long."
        }
        return cleaned
    }

    private fun cleanRuleLine(text: String): String {
        val cleaned = text.trim()
            .replace(Regex("^[-*]\\s*(?:\\[[ xX]]\\s*)?"), "")
            .trim()
        return if (
            cleaned.isBlank() ||
            cleaned.startsWith("#")
        ) {
            ""
        } else {
            cleaned.take(MAX_EXPERIENCE_TEXT_CHARS)
        }
    }

    private fun cleanTaskTypes(
        values: Collection<String>,
    ): Set<String> {
        val result = values.map { it.trim().lowercase() }
            .filter(String::isNotBlank)
            .toCollection(linkedSetOf())
        require(result.size <= MAX_EXPERIENCE_TASK_TYPES) {
            "Too many working rule task types."
        }
        require(result.all { it in EXPERIENCE_TASK_TYPES }) {
            "Working rule task type is unsupported."
        }
        return result.ifEmpty { setOf("general") }
    }

    private fun writeDocument(file: File, text: String) {
        require(text.isNotBlank()) { "Personal context cannot be empty." }
        require(text.length <= MAX_DOCUMENT_CHARS) {
            "Personal context document is too long."
        }
        synchronized(lock) {
            atomicWrite(file, text.trim() + "\n")
        }
    }

    private fun readMemories(): List<YingLongTermMemory> =
        readMemories(memoriesFile)

    private fun readMemories(source: File): List<YingLongTermMemory> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(parseMemory(item))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseMemory(item: JSONObject): YingLongTermMemory {
        val category = cleanMemoryCategory(item.optString("category"))
        return YingLongTermMemory(
            id = item.optString("id"),
            category = category,
            text = item.optString("text"),
            source = item.optString("source"),
            importance = item.optInt("importance", 3).coerceIn(1, 5),
            createdAt = item.optLong("createdAt").coerceAtLeast(0),
            updatedAt = item.optLong("updatedAt").coerceAtLeast(0),
            status = item.optString("status").ifBlank { "confirmed" },
            replacesId = item.optString("replacesId"),
            supersededById = item.optString("supersededById"),
            sourceRunId = item.optString("sourceRunId"),
            scope = cleanMemoryScope(item.optString("scope")),
            lastUsedAt = item.optLong("lastUsedAt").coerceAtLeast(0),
            useCount = item.optInt("useCount").coerceAtLeast(0),
            memoryType = cleanMemoryType(
                item.optString("memoryType"),
                category,
            ),
            validFrom = item.optLong("validFrom").coerceAtLeast(0),
            validUntil = item.optLong("validUntil").coerceAtLeast(0),
            verifiedAt = item.optLong("verifiedAt").coerceAtLeast(0),
            reviewAfterDays = item.optInt("reviewAfterDays")
                .coerceIn(0, MAX_REVIEW_AFTER_DAYS),
            evidence = parseEvidence(item.optJSONArray("evidence")),
            lastReviewedAt = item.optLong("lastReviewedAt")
                .coerceAtLeast(0),
            reviewOutcome = item.optString("reviewOutcome")
                .trim()
                .lowercase()
                .takeIf { it in REVIEW_OUTCOMES }
                .orEmpty(),
            reviewNote = item.optString("reviewNote")
                .take(MAX_REVIEW_NOTE_CHARS),
            outcome = item.optString("outcome")
                .trim()
                .lowercase()
                .takeIf { it in MEMORY_OUTCOMES }
                .orEmpty(),
            successCount = item.optInt("successCount").coerceAtLeast(0),
            failureCount = item.optInt("failureCount").coerceAtLeast(0),
            lastOutcomeAt = item.optLong("lastOutcomeAt")
                .coerceAtLeast(0),
            lastOutcomeRunId = item.optString("lastOutcomeRunId")
                .take(120),
            lastOutcomeNote = item.optString("lastOutcomeNote")
                .take(MAX_OUTCOME_NOTE_CHARS),
        )
    }

    private fun parseEvidence(
        array: JSONArray?,
    ): List<YingMemoryEvidence> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val kind = item.optString("kind").trim().lowercase()
                val quote = item.optString("quote")
                if (id.isBlank() || kind.isBlank() || quote.isBlank()) {
                    continue
                }
                add(
                    YingMemoryEvidence(
                        id = id,
                        kind = kind,
                        sessionId = item.optString("sessionId").take(120),
                        runId = item.optString("runId").take(120),
                        eventId = item.optLong("eventId")
                            .coerceAtLeast(0),
                        entryId = item.optString("entryId").take(160),
                        quote = quote.take(
                            YingMemoryEvidenceRules.MAX_QUOTE_CHARS,
                        ),
                        quoteDigest = item.optString("quoteDigest"),
                        observedAt = item.optLong("observedAt")
                            .coerceAtLeast(0),
                    ),
                )
            }
        }.takeLast(MAX_EVIDENCE_ITEMS)
    }

    private fun writeMemories(memories: List<YingLongTermMemory>) {
        val now = System.currentTimeMillis()
        val array = JSONArray()
        memories.forEach { array.put(describe(it, now)) }
        atomicWrite(memoriesFile, array.toString())
        val markdown = buildString {
            appendLine("# Ying Long-Term Memory")
            appendLine()
            memories.sortedByDescending { it.importance }.forEach { memory ->
                val details = buildList {
                    add(lifecycleOf(memory, now))
                    if (memory.memoryType.isNotBlank()) {
                        add(memory.memoryType)
                    }
                    if (memory.scope.isNotBlank()) add(memory.scope)
                    if (memory.sourceRunId.isNotBlank()) {
                        add("run:${memory.sourceRunId}")
                    }
                    if (memory.source.isNotBlank()) {
                        add("source:${memory.source}")
                    }
                    if (memory.evidence.isNotEmpty()) {
                        add("evidence:${memory.evidence.size}")
                    }
                    if (memory.reviewOutcome.isNotBlank()) {
                        add("review:${memory.reviewOutcome}")
                    }
                    if (memory.outcome.isNotBlank()) {
                        add("outcome:${memory.outcome}")
                    }
                }.joinToString(", ")
                appendLine(
                    "- `${memory.id}` [${memory.category}] ${memory.text}" +
                        " _($details)_",
                )
            }
        }
        atomicWrite(memoriesMarkdownFile, markdown)
    }

    private fun describe(
        memory: YingLongTermMemory,
        now: Long = System.currentTimeMillis(),
    ): JSONObject {
        val lifecycle = lifecycleOf(memory, now)
        return JSONObject()
            .put("id", memory.id)
            .put("category", memory.category)
            .put("memoryType", memory.memoryType)
            .put("text", memory.text)
            .put("source", memory.source)
            .put("importance", memory.importance)
            .put("createdAt", memory.createdAt)
            .put("updatedAt", memory.updatedAt)
            .put("status", memory.status)
            .put("replacesId", memory.replacesId)
            .put("supersededById", memory.supersededById)
            .put("sourceRunId", memory.sourceRunId)
            .put("scope", memory.scope)
            .put("lastUsedAt", memory.lastUsedAt)
            .put("useCount", memory.useCount)
            .put("validFrom", memory.validFrom)
            .put("validUntil", memory.validUntil)
            .put("verifiedAt", memory.verifiedAt)
            .put("reviewAfterDays", memory.reviewAfterDays)
            .put(
                "evidence",
                JSONArray().apply {
                    memory.evidence.forEach { put(describeEvidence(it)) }
                },
            )
            .put("evidenceCount", memory.evidence.size)
            .put("lastReviewedAt", memory.lastReviewedAt)
            .put("reviewOutcome", memory.reviewOutcome)
            .put("reviewNote", memory.reviewNote)
            .put("outcome", memory.outcome)
            .put("successCount", memory.successCount)
            .put("failureCount", memory.failureCount)
            .put("lastOutcomeAt", memory.lastOutcomeAt)
            .put("lastOutcomeRunId", memory.lastOutcomeRunId)
            .put("lastOutcomeNote", memory.lastOutcomeNote)
            .put("lifecycle", lifecycle)
            .put("current", lifecycle in CURRENT_MEMORY_LIFECYCLES)
            .put("reviewRequired", lifecycle == LIFECYCLE_REVIEW_DUE)
    }

    private fun describeEvidence(
        evidence: YingMemoryEvidence,
    ): JSONObject = JSONObject()
        .put("id", evidence.id)
        .put("kind", evidence.kind)
        .put("sessionId", evidence.sessionId)
        .put("runId", evidence.runId)
        .put("eventId", evidence.eventId)
        .put("entryId", evidence.entryId)
        .put("quote", evidence.quote)
        .put("quoteDigest", evidence.quoteDigest)
        .put("observedAt", evidence.observedAt)

    private fun memoryTerms(query: String): List<String> {
        val lower = query.lowercase()
        val words = lower.split(Regex("[\\s,，。;；:：!?！？/]+"))
            .filter { it.length >= 2 }
            .toMutableSet()
        val cjk = lower.filter { it.code in 0x3400..0x9FFF }
        for (index in 0 until (cjk.length - 1).coerceAtLeast(0)) {
            words += cjk.substring(index, index + 2)
        }
        return words.toList().take(30)
    }

    private fun cleanMemoryType(type: String, category: String): String {
        val normalized = type.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        if (normalized in MEMORY_TYPES) return normalized
        return when (category) {
            "preference", "like", "habit" -> MEMORY_TYPE_PREFERENCE
            "profile", "identity", "user-profile" -> MEMORY_TYPE_PROFILE
            "boundary", "limit", "rule" -> MEMORY_TYPE_BOUNDARY
            "decision" -> MEMORY_TYPE_DECISION
            "workflow", "process", "routine" -> MEMORY_TYPE_WORKFLOW
            "case", "agent-case", "experience" -> MEMORY_TYPE_AGENT_CASE
            "open-loop", "open_loop", "pending", "todo" ->
                MEMORY_TYPE_OPEN_LOOP
            "fact", "project", "note" -> MEMORY_TYPE_FACT
            else -> MEMORY_TYPE_GENERAL
        }
    }

    private fun cleanMemoryOutcome(
        outcome: String,
        memoryType: String,
    ): String {
        val clean = outcome.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        if (memoryType == MEMORY_TYPE_AGENT_CASE) {
            require(clean in VERIFIED_CASE_OUTCOMES) {
                "Agent case memory needs a verified outcome."
            }
        }
        if (clean.isNotBlank()) {
            require(clean in MEMORY_OUTCOMES) {
                "Unsupported memory outcome."
            }
        }
        return clean
    }

    private fun validateMemoryWindow(
        validFrom: Long,
        validUntil: Long,
        now: Long,
    ) {
        require(validUntil == 0L || validUntil > now) {
            "Memory validity end must be in the future."
        }
        require(
            validFrom == 0L ||
                validUntil == 0L ||
                validUntil > validFrom,
        ) {
            "Memory validity end must be after its start."
        }
    }

    private fun lifecycleOf(
        memory: YingLongTermMemory,
        now: Long,
    ): String {
        val stored = memory.status.trim().lowercase()
        if (stored == "proposed") return LIFECYCLE_PROPOSED
        if (stored == "retracted") {
            return if (memory.supersededById.isNotBlank()) {
                LIFECYCLE_SUPERSEDED
            } else {
                LIFECYCLE_RETRACTED
            }
        }
        if (stored != "confirmed") return LIFECYCLE_RETRACTED
        if (memory.validFrom > now) return LIFECYCLE_SCHEDULED
        if (memory.validUntil in 1..now) return LIFECYCLE_EXPIRED
        val verified = memory.verifiedAt
            .takeIf { it > 0 }
            ?: memory.updatedAt.takeIf { it > 0 }
            ?: memory.createdAt
        if (
            memory.reviewAfterDays > 0 &&
            verified > 0 &&
            now - verified >=
            memory.reviewAfterDays.toLong() * MILLIS_PER_DAY_LONG
        ) {
            return LIFECYCLE_REVIEW_DUE
        }
        return LIFECYCLE_ACTIVE
    }

    private fun lifecycleRank(lifecycle: String): Int = when (lifecycle) {
        LIFECYCLE_ACTIVE -> 0
        LIFECYCLE_REVIEW_DUE -> 1
        LIFECYCLE_SCHEDULED -> 2
        LIFECYCLE_EXPIRED -> 3
        LIFECYCLE_PROPOSED -> 4
        LIFECYCLE_SUPERSEDED -> 5
        else -> 6
    }

    private fun mergeDefaultDocument(
        source: File,
        target: File,
        defaultText: String,
        forbiddenHeading: String,
    ) {
        if (!source.isFile) return
        val incoming = withoutLegacyHeading(
            source.readText(Charsets.UTF_8),
            forbiddenHeading,
        ).trim()
        if (incoming.isBlank()) return
        val current = target.takeIf(File::isFile)
            ?.readText(Charsets.UTF_8)
            .orEmpty()
            .trim()
        if (current.isBlank() || current == defaultText.trim()) {
            atomicWrite(target, incoming + "\n")
        }
    }

    private fun cleanMemoryText(text: String): String {
        val cleanText = text.trim().replace(Regex("\\s+"), " ")
        require(cleanText.isNotBlank()) { "Memory text is required." }
        require(cleanText.length <= MAX_MEMORY_CHARS) {
            "Memory text is too long."
        }
        require(!SENSITIVE_MEMORY.containsMatchIn(cleanText)) {
            "Secrets and credentials cannot be stored in long-term memory."
        }
        return cleanText
    }

    private fun cleanMemoryCategory(category: String): String =
        category.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .trim('-')
            .ifBlank { "general" }
            .take(40)

    private fun cleanMemoryScope(scope: String): String =
        scope.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .trim('-')
            .ifBlank { "personal" }
            .take(40)

    private fun memorySimilarity(left: String, right: String): Double {
        val leftTerms = comparableTerms(left)
        val rightTerms = comparableTerms(right)
        val smaller = minOf(leftTerms.size, rightTerms.size)
        if (smaller < MIN_CONFLICT_TERMS) return 0.0
        val shared = leftTerms.count(rightTerms::contains)
        if (shared < 2) return 0.0
        return shared.toDouble() / smaller
    }

    private fun comparableTerms(text: String): Set<String> {
        val lower = text.lowercase()
        val terms = buildSet {
            lower.split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 2 && it !in CONFLICT_STOP_WORDS }
                .forEach(::add)
            val cjk = lower.filter { it.code in 0x3400..0x9FFF }
            cjk.forEach { add(it.toString()) }
            for (index in 0 until (cjk.length - 1).coerceAtLeast(0)) {
                add(cjk.substring(index, index + 2))
            }
        }
        return terms
    }

    private fun atomicWrite(file: File, value: String) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(value)
        if (!temporary.renameTo(file)) {
            file.writeText(value)
            temporary.delete()
        }
    }

    private fun stripLegacyHeading(file: File, heading: String) {
        val current = file.readText()
        val cleaned = withoutLegacyHeading(current, heading)
        if (cleaned != current) {
            file.writeText(cleaned)
        }
    }

    private fun withoutLegacyHeading(text: String, heading: String): String =
        text.replaceFirst(
            Regex(
                "\\A\\s*#\\s*${Regex.escape(heading)}\\s*\\r?\\n+",
                RegexOption.IGNORE_CASE,
            ),
            "",
        ).trimStart()

    private data class MemoryRanking(
        val memory: YingLongTermMemory,
        val score: Double,
        val lifecycle: String,
    )

    companion object {
        private const val MAX_DOCUMENT_CHARS = 20_000
        private const val MAX_MEMORY_CHARS = 2_000
        private const val MAX_MEMORIES = 500
        private const val MAX_EXPERIENCE_RULES = 200
        private const val MAX_EXPERIENCE_TEXT_CHARS = 500
        private const val MAX_EXPERIENCE_TASK_TYPES = 8
        private const val MAX_INJECTED_IDENTITY_CHARS = 1_800
        private const val MAX_INJECTED_PROFILE_CHARS = 1_800
        private const val MAX_INJECTED_EXPERIENCE_RULES = 12
        private const val MAX_INJECTED_MEMORIES = 6
        private const val MAX_INJECTED_MEMORY_CHARS = 480
        private const val MIN_MEMORY_EXCERPT_CHARS = 80
        private const val MIN_MEMORY_MATCH_SCORE = 2
        private const val MIN_RELATIVE_MEMORY_SCORE = 0.55
        private const val MIN_CONFLICT_TERMS = 4
        private const val CONFLICT_SIMILARITY_THRESHOLD = 0.6
        private const val MAX_REVIEW_AFTER_DAYS = 3_650
        private const val MILLIS_PER_DAY = 86_400_000.0
        private const val MILLIS_PER_DAY_LONG = 86_400_000L
        private const val STALE_MEMORY_DAYS = 180L
        private const val STALE_MEMORY_MILLIS =
            STALE_MEMORY_DAYS * 86_400_000L
        private const val MAX_CONSOLIDATION_ITEMS = 6
        private const val MAX_REVIEW_ITEMS = 12
        private const val MAX_EVIDENCE_ITEMS = 8
        private const val MAX_CASE_EVIDENCE_EVENTS = 3
        private const val MAX_OUTCOME_NOTE_CHARS = 500
        private const val MAX_REVIEW_NOTE_CHARS = 120
        private const val RECENT_REVIEW_WINDOW_MILLIS = 86_400_000L
        private const val LIFECYCLE_ACTIVE = "active"
        private const val LIFECYCLE_REVIEW_DUE = "review_due"
        private const val LIFECYCLE_EXPIRED = "expired"
        private const val LIFECYCLE_SCHEDULED = "scheduled"
        private const val LIFECYCLE_PROPOSED = "proposed"
        private const val LIFECYCLE_SUPERSEDED = "superseded"
        private const val LIFECYCLE_RETRACTED = "retracted"
        private const val MEMORY_TYPE_PROFILE = "profile"
        private const val MEMORY_TYPE_PREFERENCE = "preference"
        private const val MEMORY_TYPE_BOUNDARY = "boundary"
        private const val MEMORY_TYPE_DECISION = "decision"
        private const val MEMORY_TYPE_WORKFLOW = "workflow"
        private const val MEMORY_TYPE_AGENT_CASE = "agent_case"
        private const val MEMORY_TYPE_OPEN_LOOP = "open_loop"
        private const val MEMORY_TYPE_FACT = "fact"
        private const val MEMORY_TYPE_GENERAL = "general"
        private val CURRENT_MEMORY_LIFECYCLES = setOf(
            LIFECYCLE_ACTIVE,
            LIFECYCLE_REVIEW_DUE,
        )
        private val CURRENT_OR_PENDING_LIFECYCLES =
            CURRENT_MEMORY_LIFECYCLES + setOf(
                LIFECYCLE_PROPOSED,
                LIFECYCLE_SCHEDULED,
            )
        private val MEMORY_TYPES = setOf(
            MEMORY_TYPE_PROFILE,
            MEMORY_TYPE_PREFERENCE,
            MEMORY_TYPE_BOUNDARY,
            MEMORY_TYPE_DECISION,
            MEMORY_TYPE_WORKFLOW,
            MEMORY_TYPE_AGENT_CASE,
            MEMORY_TYPE_OPEN_LOOP,
            MEMORY_TYPE_FACT,
            MEMORY_TYPE_GENERAL,
        )
        private val VERIFIED_CASE_OUTCOMES = setOf(
            "verified_success",
            "verified_fix",
        )
        private val MEMORY_OUTCOMES = VERIFIED_CASE_OUTCOMES + setOf(
            "lesson",
        )
        private val REVIEW_OUTCOMES = setOf(
            YingMemoryReviewService.OUTCOME_SUPPORTED,
            YingMemoryReviewService.OUTCOME_OUTDATED,
            YingMemoryReviewService.OUTCOME_UNVERIFIABLE,
            YingMemoryReviewService.OUTCOME_CONFLICT,
        )
        private val MEMORY_INTENT = Regex(
            """记忆|记得|记住|资料|档案|偏好|用户画像|""" +
                """memory|memories|profile|preference|""" +
                """what do you remember""",
            RegexOption.IGNORE_CASE,
        )
        private val SENSITIVE_MEMORY = Regex(
            """(?:密码|口令|验证码|银行卡号|身份证号)\s*""" +
                """(?:是|为|[:：])|""" +
                """(?:api[\s_-]*key|access[\s_-]*token|""" +
                """refresh[\s_-]*token|password|passcode|secret)""" +
                """\b\s*[:=：]\s*\S+|""" +
                """\bsk-[a-z0-9_-]{8,}\b""",
            RegexOption.IGNORE_CASE,
        )
        private val CONFLICT_STOP_WORDS = setOf(
            "a",
            "an",
            "and",
            "for",
            "the",
            "to",
            "with",
        )
        private val EXPERIENCE_TASK_TYPES = setOf(
            "general",
            "journal",
            "editor",
            "travel",
            "research",
            "documents",
            "tasks",
            "calendar",
            "memory",
        )

        private val DEFAULT_IDENTITY = """
            我是 Ying，小樱随记中的手机原生智能体。

            - 我的职责是理解目标、检索证据、制定可执行步骤并完成工作。
            - 我优先使用手机本地能力和用户主动授权的工具。
            - 我不冒充用户，也不把推断当作事实。
            - 资料性回答优先引用来源；不确定时明确说明。
            - 写入笔记、文件和外部服务前遵守权限、预览、撤销和审计规则。
            - 我可以长期记住明确、可编辑、可删除的用户偏好和事实。
        """.trimIndent()

        private val DEFAULT_PROFILE = """
            - 称呼：用户
            - 主要语言：中文
            - 交互偏好：简洁、直接、先确认再执行
            - 数据原则：核心能力在本机独立可用，重要操作可预览和撤销
        """.trimIndent()

        private const val DEFAULT_EXPERIENCE = ""
    }
}
