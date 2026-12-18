package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingPersonalContextStoreTest {
    @Test
    fun storesProfileIdentityAndSearchableMemories() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal").toFile(),
        )
        store.updateProfile("# User Profile\n\n- Prefers direct answers.")
        store.updateIdentity("# Ying Identity\n\n- Phone-native copilot.")
        store.updateExperience("- Use short headings for layout reviews.")
        val memory = store.remember(
            category = "preference",
            text = "Prefers concise project summaries.",
            source = "conversation",
            importance = 5,
        )

        assertTrue(store.profile().contains("direct answers"))
        assertTrue(store.identity().contains("Phone-native"))
        assertTrue(store.experience().contains("short headings"))
        assertFalse(store.profile().contains("# User Profile"))
        assertFalse(store.identity().contains("# Ying Identity"))
        assertTrue(
            store.contextFor("layout")
                .getJSONArray("experienceRules")
                .toString()
                .contains("short headings"),
        )
        val result = store.search("concise summary")
        assertEquals(
            memory.getString("id"),
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("memoryId"),
        )
    }

    @Test
    fun updatesAndForgetsMemoriesWithoutDuplicates() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-memory").toFile(),
        )
        val first = store.remember("fact", "Uses a Test Phone.")
        val duplicate = store.remember("fact", "Uses a Test Phone.")

        assertEquals(first.getString("id"), duplicate.getString("id"))
        store.update(first.getString("id"), "Uses a Test Phone.", 4)
        assertEquals(
            "Uses a Test Phone.",
            store.list().getJSONObject(0).getString("text"),
        )
        store.forget(first.getString("id"))
        assertEquals(0, store.list().length())
        assertThrows(IllegalArgumentException::class.java) {
            store.update(first.getString("id"), "missing")
        }
    }

    @Test
    fun seedsGenericIdentityAndProfile() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-defaults").toFile(),
        )

        assertTrue(store.identity().contains("手机原生智能体"))
        assertTrue(store.profile().contains("本机独立可用"))
        assertFalse(store.profile().isBlank())
        assertFalse(store.identity().contains("# Ying Identity"))
        assertFalse(store.profile().contains("# User Profile"))
        assertTrue(store.experience().isBlank())
    }

    @Test
    fun removesLegacyDocumentHeadingsFromExistingProfiles() {
        val root = Files.createTempDirectory("ying-personal-headings").toFile()
        val personal = root.resolve("personal").apply { mkdirs() }
        personal.resolve("identity.md").writeText(
            "# Ying Identity\n\n- Phone-native copilot.\n",
        )
        personal.resolve("profile.md").writeText(
            "# User Profile\n\n- Prefers direct answers.\n",
        )
        personal.resolve("experience.md").writeText(
            "# Working Rules\n\n- Keep edits compact.\n",
        )

        val store = YingPersonalContextStore(root)

        assertEquals("- Phone-native copilot.", store.identity().trim())
        assertEquals("- Prefers direct answers.", store.profile().trim())
        assertEquals("- Keep edits compact.", store.experience().trim())
    }

    @Test
    fun doesNotInjectUnrelatedHistoricalMemories() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-relevance").toFile(),
        )
        store.remember("preference", "Prefers quiet hotel rooms.")

        val unrelated = store.search("motorcycle chain maintenance")
        val relevant = store.search("hotel preference")

        assertEquals(0, unrelated.getJSONArray("citations").length())
        assertEquals(1, relevant.getJSONArray("citations").length())
    }

    @Test
    fun proposedMemoryDoesNotParticipateUntilConfirmedAndRetractKeepsTombstone() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-proposed").toFile(),
        )
        val proposed = store.propose(
            category = "fact",
            text = "Uses a Test Phone.",
            source = "explicit-agent-proposal",
        )
        val id = proposed.getJSONObject("memory").getString("id")

        assertEquals("proposed", proposed.getString("status"))
        assertEquals(0, store.list().length())
        assertEquals(1, store.proposals().length())
        assertEquals(
            0,
            store.search("Test Phone")
                .getJSONArray("citations")
                .length(),
        )

        assertTrue(store.confirm(id))
        assertEquals(1, store.list().length())
        assertEquals(
            1,
            store.search("Test Phone")
                .getJSONArray("citations")
                .length(),
        )

        assertTrue(store.retract(id))
        assertEquals(0, store.list().length())
        assertEquals(0, store.proposals().length())
        val snapshot = store.snapshotMemories()
        assertEquals("retracted", snapshot.getJSONObject(0).getString("status"))
    }

    @Test
    fun replacementProposalOnlyRetractsTheOldMemoryAfterConfirmation() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-conflict").toFile(),
        )
        val first = store.remember(
            category = "preference",
            text = "Prefers concise project summaries.",
            source = "conversation",
        )
        val firstId = first.getString("id")
        assertEquals(1, store.list().length())

        val replaced = store.propose(
            category = "preference",
            text = "Prefers detailed project summaries.",
            source = "conversation",
            replacesId = firstId,
        )

        assertEquals("proposed", replaced.getString("status"))
        assertEquals(1, store.list().length())
        assertEquals(
            "Prefers concise project summaries.",
            store.list().getJSONObject(0).getString("text"),
        )
        val replacementId = replaced.getJSONObject("memory").getString("id")
        assertTrue(store.confirm(replacementId))
        assertEquals(1, store.list().length())
        assertEquals(
            "Prefers detailed project summaries.",
            store.list().getJSONObject(0).getString("text"),
        )
        val snapshot = store.snapshotMemories()
        assertTrue(
            (0 until snapshot.length()).any {
                snapshot.getJSONObject(it).getString("id") == firstId &&
                    snapshot.getJSONObject(it).getString("status") ==
                    "retracted"
            },
        )
    }

    @Test
    fun replacementProposalWorksWhenMemoryLimitIsFull() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-full").toFile(),
        )
        val firstId = store.remember(
            category = "fact",
            text = "Memory 0",
            source = "conversation",
        ).getString("id")
        (1 until 500).forEach { index ->
            store.remember(
                category = "fact",
                text = "Memory $index",
                source = "conversation",
            )
        }

        val replacement = store.propose(
            category = "fact",
            text = "Updated memory 0",
            source = "conversation",
            replacesId = firstId,
        )
        val replacementId =
            replacement.getJSONObject("memory").getString("id")

        assertTrue(store.confirm(replacementId))
        assertEquals(500, store.list().length())
        assertEquals(
            "Updated memory 0",
            store.list().getJSONObject(0).getString("text"),
        )
    }

    @Test
    fun ledgerTracksSourceScopeUsageAndSupersededHistory() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-ledger").toFile(),
        )
        val first = store.propose(
            category = "preference",
            text = "Prefers dark mode for design tools.",
            source = "conversation",
            sourceRunId = "run-1",
        )
        val firstId = first.getJSONObject("memory").getString("id")
        assertTrue(store.confirm(firstId))

        val replacement = store.propose(
            category = "preference",
            text = "Prefers light mode for design tools.",
            source = "conversation",
            sourceRunId = "run-2",
            replacesId = firstId,
        )
        val replacementId =
            replacement.getJSONObject("memory").getString("id")
        assertTrue(store.confirm(replacementId))

        val snapshot = store.snapshotMemories()
        val old = (0 until snapshot.length())
            .map { snapshot.getJSONObject(it) }
            .first { it.getString("id") == firstId }
        val current = (0 until snapshot.length())
            .map { snapshot.getJSONObject(it) }
            .first { it.getString("id") == replacementId }

        assertEquals("retracted", old.getString("status"))
        assertEquals("superseded", old.getString("lifecycle"))
        assertFalse(old.getBoolean("current"))
        assertEquals(replacementId, old.getString("supersededById"))
        assertEquals("run-2", current.getString("sourceRunId"))
        assertEquals("personal", current.getString("scope"))
        assertEquals("active", current.getString("lifecycle"))
        assertTrue(current.getBoolean("current"))
        assertEquals(
            1,
            store.search("light mode")
                .getJSONArray("citations")
                .length(),
        )
        val used = store.snapshotMemories()
            .let { memories ->
                (0 until memories.length())
                    .map { memories.getJSONObject(it) }
                    .first {
                        it.getString("id") == replacementId
                    }
            }
        assertEquals(1, used.getInt("useCount"))
        assertTrue(used.getLong("lastUsedAt") > 0)
    }

    @Test
    fun suggestsSimilarMemoriesAndMergesOnlyAfterExplicitChoice() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-memory-care").toFile(),
        )
        val first = store.remember(
            "preference",
            "Prefers concise project summaries.",
        )
        val second = store.remember(
            "preference",
            "Prefers detailed project summaries.",
        )
        val suggestions = store.consolidationSuggestions()
        val duplicates = suggestions.getJSONArray("duplicates")
        assertEquals(1, duplicates.length())
        assertEquals(
            first.getString("id"),
            duplicates.getJSONObject(0).getString("keepId"),
        )
        assertEquals(
            second.getString("id"),
            duplicates.getJSONObject(0).getString("removeId"),
        )

        store.mergeConfirmed(
            first.getString("id"),
            second.getString("id"),
        )

        assertEquals(1, store.list().length())
        val snapshot = store.snapshotMemories()
        val merged = (0 until snapshot.length())
            .map { snapshot.getJSONObject(it) }
            .first { it.getString("id") == second.getString("id") }
        assertEquals("retracted", merged.getString("status"))
        assertEquals(
            first.getString("id"),
            merged.getString("supersededById"),
        )
        assertEquals(
            0,
            store.consolidationSuggestions()
                .getJSONArray("duplicates")
                .length(),
        )
    }

    @Test
    fun migratesAndManagesTaskScopedWorkingRules() {
        val root = Files.createTempDirectory("ying-personal-rules").toFile()
        val personal = root.resolve("personal").apply { mkdirs() }
        personal.resolve("experience.md").writeText(
            "# Working Rules\n\n" +
                "- Keep headings concise.\n" +
                "- Cite map evidence precisely.\n",
        )
        val store = YingPersonalContextStore(root)
        assertEquals(2, store.experienceRules().length())

        val travel = store.rememberExperience(
            "Use real route geometry for travel recaps.",
            listOf("travel"),
            sourceRunId = "run-travel-1",
        )
        val editor = store.rememberExperience(
            "Keep edited paragraphs compact.",
            listOf("editor"),
            sourceRunId = "run-editor-1",
        )
        val travelContext = store.contextFor("Review my motorcycle route")
        val editorContext = store.contextFor("Polish this article layout")

        assertTrue(
            travelContext.getJSONArray("experienceRules")
                .toString()
                .contains("real route geometry"),
        )
        assertFalse(
            travelContext.getJSONArray("experienceRules")
                .toString()
                .contains("edited paragraphs"),
        )
        assertTrue(
            editorContext.getJSONArray("experienceRules")
                .toString()
                .contains("edited paragraphs"),
        )
        val travelRule = travelContext.getJSONArray("experienceRules")
            .let { rules ->
                (0 until rules.length())
                    .map { rules.getJSONObject(it) }
                    .first {
                        it.getString("text")
                            .contains("real route geometry")
                    }
            }
        assertEquals("run-travel-1", travelRule.getString("sourceRunId"))

        store.setExperienceEnabled(travel.getString("id"), false)
        assertFalse(
            store.contextFor("travel route")
                .getJSONArray("experienceRules")
                .toString()
                .contains("real route geometry"),
        )
        store.updateExperienceRule(
            editor.getString("id"),
            "Keep edited paragraphs short.",
            listOf("editor", "documents"),
            enabled = true,
        )
        assertTrue(
            store.contextFor("PDF document polish")
                .getJSONArray("experienceRules")
                .toString()
                .contains("edited paragraphs short"),
        )
        store.removeExperience(editor.getString("id"))
        assertEquals(3, store.experienceRules().length())
    }

    @Test
    fun classifiesTaskTypesBeforeRuleInjection() {
        val travel = YingExperienceTaskClassifier.classify(
            "整理这次骑行路线",
            page = "timeline",
        )
        val editor = YingExperienceTaskClassifier.classify(
            "make this cleaner",
            page = "editor",
            skillIds = setOf("journal-editor"),
        )

        assertTrue("travel" in travel)
        assertTrue("journal" in travel)
        assertTrue("editor" in editor)
        assertFalse("travel" in editor)
    }

    @Test
    fun mergesWorkingRulesFromASafetyBackup() {
        val sourceRoot = Files.createTempDirectory(
            "ying-personal-backup-source",
        ).toFile()
        val source = YingPersonalContextStore(sourceRoot)
        source.rememberExperience(
            "Keep backup rules task-scoped.",
            listOf("editor"),
            sourceRunId = "backup-run",
        )
        val target = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-backup-target").toFile(),
        )

        target.mergeExperienceRulesFrom(
            sourceRoot.resolve(
                "personal/experience-rules.json",
            ),
        )

        assertEquals(1, target.experienceRules().length())
        assertEquals(
            "backup-run",
            target.experienceRules()
                .getJSONObject(0)
                .getString("sourceRunId"),
        )
    }

    @Test
    fun migratesLegacyMemoriesWithTypedLifecycleDefaults() {
        val root = Files.createTempDirectory(
            "ying-personal-legacy-memory",
        ).toFile()
        val personal = root.resolve("personal").apply { mkdirs() }
        personal.resolve("memories.json").writeText(
            """
            [
              {
                "id": "mem-legacy",
                "category": "preference",
                "text": "Prefers compact journal headers.",
                "source": "conversation",
                "importance": 4,
                "createdAt": 1000,
                "updatedAt": 2000,
                "status": "confirmed",
                "scope": "personal"
              }
            ]
            """.trimIndent(),
        )

        val store = YingPersonalContextStore(root)
        val memory = store.list().getJSONObject(0)

        assertEquals("mem-legacy", memory.getString("id"))
        assertEquals("preference", memory.getString("memoryType"))
        assertEquals("active", memory.getString("lifecycle"))
        assertTrue(memory.getBoolean("current"))
        assertEquals(0L, memory.getLong("validFrom"))
        assertEquals(0L, memory.getLong("validUntil"))
        assertEquals(0, memory.getInt("reviewAfterDays"))
    }

    @Test
    fun roundTripsTypedValidityMetadataThroughRestoreAndBackupMerge() {
        val now = 2_000_000_000_000L
        val sourceRoot = Files.createTempDirectory(
            "ying-personal-v2-source",
        ).toFile()
        val source = YingPersonalContextStore(sourceRoot)
        val created = source.remember(
            category = "project",
            text = "The winter journal project uses a muted rose cover.",
            scope = "project-winter",
            memoryType = "decision",
            validFrom = now - 60_000L,
            validUntil = now + 86_400_000L,
            reviewAfterDays = 14,
            nowMillis = now,
        )
        val id = created.getString("id")

        val restored = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-v2-restore").toFile(),
        )
        restored.restoreMemories(source.snapshotMemories())
        val restoredMemory = restored.snapshotMemories().getJSONObject(0)

        assertEquals(id, restoredMemory.getString("id"))
        assertEquals("decision", restoredMemory.getString("memoryType"))
        assertEquals("project-winter", restoredMemory.getString("scope"))
        assertEquals(now - 60_000L, restoredMemory.getLong("validFrom"))
        assertEquals(now + 86_400_000L, restoredMemory.getLong("validUntil"))
        assertEquals(14, restoredMemory.getInt("reviewAfterDays"))
        assertEquals(now, restoredMemory.getLong("verifiedAt"))

        val merged = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-v2-merge").toFile(),
        )
        merged.mergeFrom(sourceRoot.resolve("personal"))
        val mergedMemory = merged.snapshotMemories().getJSONObject(0)

        assertEquals("decision", mergedMemory.getString("memoryType"))
        assertEquals("project-winter", mergedMemory.getString("scope"))
        assertEquals(now + 86_400_000L, mergedMemory.getLong("validUntil"))
        assertEquals(14, mergedMemory.getInt("reviewAfterDays"))
        assertEquals(now, mergedMemory.getLong("verifiedAt"))
    }

    @Test
    fun scheduledAndExpiredMemoriesNeverMasqueradeAsCurrentFacts() {
        val now = System.currentTimeMillis()
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-validity").toFile(),
        )
        store.remember(
            category = "fact",
            text = "The hotel booking code is WinterRiver.",
            memoryType = "decision",
            validFrom = now + 86_400_000L,
            validUntil = now + 172_800_000L,
            nowMillis = now,
        )

        assertEquals(
            0,
            store.search("WinterRiver", nowMillis = now)
                .getJSONArray("citations")
                .length(),
        )
        val active = store.search(
            "WinterRiver",
            nowMillis = now + 86_400_000L + 1_000L,
        ).getJSONArray("citations")
        assertEquals(1, active.length())
        assertEquals("active", active.getJSONObject(0).getString("lifecycle"))
        assertTrue(active.getJSONObject(0).getBoolean("current"))

        val expiredAt = now + 172_800_000L + 1_000L
        assertEquals(
            0,
            store.search("WinterRiver", nowMillis = expiredAt)
                .getJSONArray("citations")
                .length(),
        )
        val history = store.search(
            "WinterRiver",
            includeHistory = true,
            nowMillis = expiredAt,
        ).getJSONArray("citations")
        assertEquals(1, history.length())
        assertEquals("expired", history.getJSONObject(0).getString("lifecycle"))
        assertFalse(history.getJSONObject(0).getBoolean("current"))
        assertEquals(
            0,
            store.contextFor(
                "WinterRiver",
                taskTypes = setOf("general"),
                nowMillis = expiredAt,
            ).getJSONObject("memories")
                .getJSONArray("citations")
                .length(),
        )
        val explicitHistory = store.contextFor(
            "WinterRiver memory",
            taskTypes = setOf("memory"),
            nowMillis = expiredAt,
        ).getJSONObject("memories")
            .getJSONArray("citations")
        assertEquals(1, explicitHistory.length())
        assertFalse(explicitHistory.getJSONObject(0).getBoolean("current"))
    }

    @Test
    fun reviewDueMemoryStaysCurrentUntilRenewed() {
        val now = System.currentTimeMillis()
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-review").toFile(),
        )
        val created = store.remember(
            category = "preference",
            text = "Prefers compact journal headers.",
            memoryType = "preference",
            reviewAfterDays = 7,
            nowMillis = now,
        )
        val id = created.getString("id")
        val afterReview = now + 8L * 86_400_000L

        val due = store.search(
            "compact journal headers",
            nowMillis = afterReview,
        ).getJSONArray("citations")
        assertEquals(1, due.length())
        assertEquals("review_due", due.getJSONObject(0).getString("lifecycle"))
        assertTrue(due.getJSONObject(0).getBoolean("current"))
        assertTrue(due.getJSONObject(0).getBoolean("reviewRequired"))
        val care = store.consolidationSuggestions(afterReview)
        assertEquals(1, care.getJSONArray("reviewDue").length())
        assertTrue(care.getInt("total") >= 1)

        assertTrue(store.renew(id, nowMillis = afterReview))
        val renewed = store.snapshotMemories().getJSONObject(0)
        assertEquals("active", renewed.getString("lifecycle"))
        assertEquals(afterReview, renewed.getLong("verifiedAt"))
        assertFalse(renewed.getBoolean("reviewRequired"))
        assertEquals(
            0,
            store.consolidationSuggestions(afterReview)
                .getJSONArray("reviewDue")
                .length(),
        )
    }

    @Test
    fun profileMemoriesStayOutOfGenericRecallUntilExplicitlyRequested() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-profile-type").toFile(),
        )
        store.remember(
            category = "profile",
            text = "Lives in Yantai and keeps a detailed personal profile.",
            memoryType = "profile",
        )

        assertEquals(
            0,
            store.search("Yantai")
                .getJSONArray("citations")
                .length(),
        )
        assertEquals(
            1,
            store.search("Yantai", includeProfile = true)
                .getJSONArray("citations")
                .length(),
        )
        assertEquals(
            0,
            store.contextFor(
                "Yantai",
                taskTypes = setOf("travel"),
            ).getJSONObject("memories")
                .getJSONArray("citations")
                .length(),
        )
        assertEquals(
            1,
            store.contextFor(
                "Yantai personal profile",
                taskTypes = setOf("memory"),
            ).getJSONObject("memories")
                .getJSONArray("citations")
                .length(),
        )
    }

    @Test
    fun rejectsCredentialsInsteadOfPersistingThemAsMemory() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-secret").toFile(),
        )

        assertThrows(IllegalArgumentException::class.java) {
            store.remember(
                category = "fact",
                text = "API key: sk-1234567890abcdef",
            )
        }
        assertEquals(0, store.snapshotMemories().length())
    }

    @Test
    fun dropsWeakMatchesRelativeToTheBestMemory() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-relative-score").toFile(),
        )
        store.remember(
            category = "fact",
            text = "alpha beta gamma delta strong match",
        )
        store.remember(
            category = "fact",
            text = "alpha beta weak match",
        )

        val citations = store.search("alpha beta gamma delta")
            .getJSONArray("citations")

        assertEquals(1, citations.length())
        assertTrue(
            citations.getJSONObject(0)
                .getString("excerpt")
                .contains("strong match"),
        )
    }

    @Test
    fun bindsRunEvidenceAndRoundTripsItThroughBackupMerge() {
        val now = 2_000_000_000_000L
        val sourceRoot = Files.createTempDirectory(
            "ying-personal-evidence-source",
        ).toFile()
        val source = YingPersonalContextStore(sourceRoot)
        val memory = source.remember(
            category = "preference",
            text = "Prefers light paper templates for long journals.",
            source = "conversation",
            sourceRunId = "run-evidence",
            nowMillis = now,
        )
        val id = memory.getString("id")
        source.bindRunEvidence(
            runId = "run-evidence",
            sessionId = "session-evidence",
            request = "以后长日记请继续用浅色纸张模板。",
            response = "记住了，长日记优先使用浅色纸张模板。",
            events = JSONArray().put(
                JSONObject()
                    .put("id", 42L)
                    .put("tool", "memory_remember")
                    .put("effect", "ARTIFACT")
                    .put("arguments", JSONObject().put("text", memory.getString("text")))
                    .put(
                        "result",
                        JSONObject().put("memory", JSONObject().put("id", id)),
                    ),
            ),
            nowMillis = now,
        )

        val updated = source.snapshotMemories().getJSONObject(0)
        val evidence = updated.getJSONArray("evidence")
        assertTrue(evidence.length() >= 3)
        val kinds = (0 until evidence.length())
            .map { evidence.getJSONObject(it).getString("kind") }
            .toSet()
        assertTrue("user_request" in kinds)
        assertTrue("run_result" in kinds)
        assertTrue("tool_event" in kinds)
        assertEquals("session-evidence", evidence.getJSONObject(0).getString("sessionId"))
        assertTrue(updated.getInt("evidenceCount") >= 3)

        val restored = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-evidence-restored").toFile(),
        )
        restored.restoreMemories(source.snapshotMemories())
        assertEquals(
            evidence.length(),
            restored.snapshotMemories()
                .getJSONObject(0)
                .getJSONArray("evidence")
                .length(),
        )

        val merged = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-evidence-merged").toFile(),
        )
        merged.mergeFrom(sourceRoot.resolve("personal"))
        val mergedMemory = merged.snapshotMemories().getJSONObject(0)
        assertEquals(evidence.length(), mergedMemory.getJSONArray("evidence").length())
        assertEquals("run-evidence", mergedMemory.getString("sourceRunId"))
    }

    @Test
    fun agentCasesRequireVerifiedOutcomeAndTrackRepeatedOutcomes() {
        val now = System.currentTimeMillis()
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-case").toFile(),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.remember(
                category = "workflow",
                text = "Retry layout save once before asking the user.",
                memoryType = "agent_case",
            )
        }
        val memory = store.remember(
            category = "workflow",
            text = "Retry layout save once before asking the user.",
            memoryType = "agent_case",
            outcome = "verified_fix",
            sourceRunId = "run-case-1",
            nowMillis = now,
        )
        val id = memory.getString("id")

        store.recordOutcome(
            id = id,
            success = true,
            note = "Verified on the template round trip.",
            sourceRunId = "run-case-2",
            nowMillis = now + 1_000L,
        )
        store.recordOutcome(
            id = id,
            success = false,
            note = "Photos were not retained.",
            sourceRunId = "run-case-3",
            nowMillis = now + 2_000L,
        )

        val updated = store.snapshotMemories().getJSONObject(0)
        assertEquals("verified_fix", updated.getString("outcome"))
        assertEquals(1, updated.getInt("successCount"))
        assertEquals(1, updated.getInt("failureCount"))
        assertEquals("run-case-3", updated.getString("lastOutcomeRunId"))
        assertEquals(
            "Photos were not retained.",
            updated.getString("lastOutcomeNote"),
        )
    }

    @Test
    fun contextInjectionIsBoundedWhileFullDetailsStayAvailable() {
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-budget").toFile(),
        )
        val identity = buildString {
            repeat(180) { index ->
                appendLine("- Identity guidance line $index for concise work.")
            }
        }
        val profile = buildString {
            repeat(180) { index ->
                appendLine("- Profile preference line $index for phone-first use.")
            }
        }
        val longProfileChars = profile.length
        store.updateIdentity(identity)
        store.updateProfile(profile)
        repeat(20) { index ->
            store.rememberExperience(
                "General workflow rule $index with concrete verification.",
                listOf("general"),
                sourceRunId = "run-$index",
            )
        }
        val longMemory = "alpha beta " + buildString {
            repeat(120) { append("long detail $it; ") }
        }
        assertTrue(longMemory.length > 480)
        store.remember(
            category = "fact",
            text = longMemory,
            importance = 5,
        )

        val context = store.contextFor(
            "alpha beta",
            taskTypes = setOf("general"),
        )

        assertFalse(context.has("experience"))
        assertTrue(context.getString("identity").length <= 1_800)
        assertTrue(context.getString("profile").length <= 1_800)
        assertTrue(context.getString("identity").contains("truncated"))
        assertTrue(context.getString("profile").contains("truncated"))
        assertEquals(12, context.getJSONArray("experienceRules").length())
        val budget = context.getJSONObject("budget")
        assertEquals(8, budget.getInt("omittedRules"))
        assertEquals(480, budget.getInt("memoryExcerptLimit"))
        val citation = context.getJSONObject("memories")
            .getJSONArray("citations")
            .getJSONObject(0)
        assertTrue(citation.getString("excerpt").length <= 480)
        assertTrue(citation.getBoolean("excerptTruncated"))

        assertEquals(identity.trim().length, store.identity().trim().length)
        assertEquals(longProfileChars, store.profile().length)
        assertEquals(20, store.experienceRules().length())
    }

    @Test
    fun retrievalV3UsesRrfDiagnosticsAndHonorsTotalMemoryBudget() {
        val now = 2_000_000_000_000L
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-personal-rrf-budget").toFile(),
        )
        repeat(6) { index ->
            val filler = buildString {
                repeat(80) { line ->
                    append("fact$index detail$line; ")
                }
            }
            store.remember(
                category = "fact",
                text = "project atlas memory$index $filler",
                importance = if (index == 5) 5 else 3,
                nowMillis = now,
            )
        }

        val context = store.contextFor(
            "project atlas",
            taskTypes = setOf("general"),
            nowMillis = now,
        )
        val memories = context.getJSONObject("memories")
        val citations = memories.getJSONArray("citations")
        val budget = context.getJSONObject("budget")

        assertEquals(
            YingMemoryRetrievalV3.MODE,
            memories.getString("retrieval_mode"),
        )
        assertEquals(4, citations.length())
        assertEquals(1_800, budget.getInt("memoryUsedChars"))
        assertEquals(2, budget.getInt("memoriesOmittedForBudget"))
        assertEquals(
            1_800,
            memories.getJSONObject("budget").getInt("usedChars"),
        )
        val first = citations.getJSONObject(0)
        assertEquals(
            YingMemoryRetrievalV3.MODE,
            first.getJSONObject("retrieval").getString("mode"),
        )
        assertTrue(first.has("retrievalScore"))
        assertEquals(
            1,
            first.getJSONObject("retrieval")
                .getJSONObject("ranks")
                .getInt("authority"),
        )
    }

    @Test
    fun previewsAppliesAndUndoesOneConsolidationTransactionAcrossRestart() {
        val now = 2_000_000_000_000L
        val root = Files.createTempDirectory(
            "ying-memory-consolidation",
        ).toFile()
        val store = YingPersonalContextStore(root)
        val first = store.remember(
            category = "preference",
            text = "Prefers concise project summaries.",
            importance = 5,
            sourceRunId = "run-a",
            nowMillis = now,
        )
        val second = store.remember(
            category = "preference",
            text = "Prefers detailed project summaries.",
            importance = 3,
            sourceRunId = "run-b",
            nowMillis = now,
        )
        store.remember(
            category = "fact",
            text = "Uses a Samsung Z Fold7.",
            nowMillis = now,
        )
        store.bindRunEvidence(
            runId = "run-a",
            sessionId = "session-a",
            request = "Keep my summary preference.",
            response = "Prefers concise project summaries.",
            nowMillis = now,
        )
        store.bindRunEvidence(
            runId = "run-b",
            sessionId = "session-b",
            request = "Remember detailed summaries too.",
            response = "Prefers detailed project summaries.",
            nowMillis = now,
        )

        val preview = store.previewConsolidation(now)
        val merges = preview.getJSONArray("merges")
        assertEquals(1, merges.length())
        assertEquals(
            first.getString("id"),
            merges.getJSONObject(0).getString("keepId"),
        )
        assertEquals(
            second.getString("id"),
            merges.getJSONObject(0).getString("removeId"),
        )

        val applied = store.applyConsolidation(
            JSONObject()
                .put("watermark", preview.getString("watermark"))
                .put(
                    "merges",
                    JSONArray().put(
                        JSONObject()
                            .put("keepId", first.getString("id"))
                            .put("removeId", second.getString("id")),
                    ),
                ),
            nowMillis = now + 1_000L,
        )
        assertTrue(applied.getBoolean("ok"))
        assertEquals(1, applied.getInt("mergedCount"))
        assertEquals(2, store.list().length())
        val mergedSnapshot = store.snapshotMemories()
        val mergedKeep = (0 until mergedSnapshot.length())
            .map { mergedSnapshot.getJSONObject(it) }
            .first { it.getString("id") == first.getString("id") }
        val mergedRemove = (0 until mergedSnapshot.length())
            .map { mergedSnapshot.getJSONObject(it) }
            .first { it.getString("id") == second.getString("id") }
        assertEquals(4, mergedKeep.getJSONArray("evidence").length())
        assertEquals("retracted", mergedRemove.getString("status"))
        assertEquals(
            first.getString("id"),
            mergedRemove.getString("supersededById"),
        )
        assertTrue(store.consolidationStatus().getBoolean("canUndo"))

        val reopened = YingPersonalContextStore(root)
        assertTrue(reopened.consolidationStatus().getBoolean("canUndo"))
        assertTrue(
            reopened.search("concise project")
                .getJSONArray("citations")
                .length() == 1,
        )
        val undone = reopened.undoConsolidation(now + 2_000L)
        assertTrue(undone.getBoolean("ok"))
        assertTrue(undone.getBoolean("undone"))
        assertEquals(3, reopened.list().length())
        val restored = reopened.snapshotMemories()
        val restoredKeep = (0 until restored.length())
            .map { restored.getJSONObject(it) }
            .first { it.getString("id") == first.getString("id") }
        val restoredRemove = (0 until restored.length())
            .map { restored.getJSONObject(it) }
            .first { it.getString("id") == second.getString("id") }
        assertEquals("confirmed", restoredRemove.getString("status"))
        assertEquals("", restoredRemove.getString("supersededById"))
        assertEquals(2, restoredKeep.getJSONArray("evidence").length())
        assertTrue(restoredKeep.getInt("useCount") >= 1)
        assertFalse(reopened.consolidationStatus().getBoolean("canUndo"))
    }

    @Test
    fun consolidationRejectsStalePreviewAndChangedUndoTargets() {
        val now = 2_000_000_000_000L
        val store = YingPersonalContextStore(
            Files.createTempDirectory("ying-memory-consolidation-conflict")
                .toFile(),
        )
        val first = store.remember(
            category = "preference",
            text = "Prefers concise project summaries.",
            importance = 5,
            nowMillis = now,
        )
        val second = store.remember(
            category = "preference",
            text = "Prefers detailed project summaries.",
            importance = 3,
            nowMillis = now,
        )
        val preview = store.previewConsolidation(now)
        val request = JSONObject()
            .put("watermark", preview.getString("watermark"))
            .put(
                "merges",
                JSONArray().put(
                    JSONObject()
                        .put("keepId", first.getString("id"))
                        .put("removeId", second.getString("id")),
                ),
            )
        store.update(
            first.getString("id"),
            "Prefers very concise project summaries.",
            5,
        )
        val stale = store.applyConsolidation(request, now + 1_000L)
        assertFalse(stale.getBoolean("ok"))
        assertTrue(stale.getBoolean("conflict"))
        assertEquals(2, store.list().length())

        val fresh = store.previewConsolidation(now + 2_000L)
        val applied = store.applyConsolidation(
            JSONObject()
                .put("watermark", fresh.getString("watermark"))
                .put(
                    "merges",
                    JSONArray().put(
                        JSONObject()
                            .put("keepId", first.getString("id"))
                            .put("removeId", second.getString("id")),
                    ),
                ),
            nowMillis = now + 2_000L,
        )
        assertTrue(applied.getBoolean("ok"))
        store.update(
            first.getString("id"),
            "Manual edit after consolidation.",
            5,
        )
        val blocked = store.undoConsolidation(now + 3_000L)
        assertFalse(blocked.getBoolean("ok"))
        assertTrue(blocked.getBoolean("conflict"))
        val current = store.snapshotMemories()
        assertEquals(
            "Manual edit after consolidation.",
            (0 until current.length())
                .map { current.getJSONObject(it) }
                .first { it.getString("id") == first.getString("id") }
                .getString("text"),
        )
    }

    @Test
    fun semanticRecallFindsParaphrasesAndFallsBackToLexical() {
        val now = 2_000_000_000_000L
        val root = Files.createTempDirectory(
            "ying-personal-semantic",
        ).toFile()
        val encoder = MemoryTestEncoder()
        val store = YingPersonalContextStore(root) { encoder }
        val quiet = store.remember(
            category = "preference",
            text = "订酒店要远离马路",
            importance = 4,
            nowMillis = now,
        ).getString("id")
        val unrelated = store.remember(
            category = "preference",
            text = "周末喜欢热闹的聚会",
            importance = 4,
            nowMillis = now,
        ).getString("id")
        val hybrid = store.remember(
            category = "preference",
            text = "安静住处需要提前确认",
            importance = 3,
            nowMillis = now,
        ).getString("id")

        val result = store.search(
            "喜欢安静住处",
            nowMillis = now,
        )
        val citations = result.getJSONArray("citations")
        val ids = (0 until citations.length())
            .map { citations.getJSONObject(it).getString("memoryId") }
        val byId = (0 until citations.length())
            .map { citations.getJSONObject(it) }
            .associateBy { it.getString("memoryId") }

        assertEquals(YingMemoryRetrievalV3.MODE, result.getString("retrieval_mode"))
        assertTrue(result.getBoolean("semantic_available"))
        assertEquals(PhoneSemanticRag.MODEL_ID, result.getString("semantic_model"))
        assertEquals(listOf(hybrid, quiet), ids)
        assertFalse(unrelated in ids)
        assertEquals("hybrid", byId.getValue(hybrid).getString("matchedRoute"))
        assertEquals("semantic", byId.getValue(quiet).getString("matchedRoute"))
        assertTrue(byId.getValue(quiet).getDouble("semanticScore") > 0.9)
        assertTrue(
            byId.getValue(hybrid).getDouble("retrievalScore") >
                byId.getValue(quiet).getDouble("retrievalScore"),
        )
        assertTrue(
            byId.getValue(hybrid).getJSONObject("retrieval")
                .getJSONObject("ranks").getInt("lexical") > 0,
        )
        assertEquals(
            0,
            byId.getValue(quiet).getJSONObject("retrieval")
                .getJSONObject("ranks").getInt("lexical"),
        )

        val lexicalOnly = YingPersonalContextStore(root).search(
            "喜欢安静住处",
            nowMillis = now,
        )
        assertEquals(
            listOf(hybrid),
            (0 until lexicalOnly.getJSONArray("citations").length())
                .map {
                    lexicalOnly.getJSONArray("citations")
                        .getJSONObject(it).getString("memoryId")
                },
        )
        assertFalse(lexicalOnly.getBoolean("semantic_available"))

        encoder.failQuery = true
        val failedModel = store.search(
            "喜欢安静住处",
            nowMillis = now,
        )
        assertFalse(failedModel.getBoolean("semantic_available"))
        assertEquals(
            listOf(hybrid),
            (0 until failedModel.getJSONArray("citations").length())
                .map {
                    failedModel.getJSONArray("citations")
                        .getJSONObject(it).getString("memoryId")
                },
        )

        encoder.failQuery = false
        val travel = store.remember(
            category = "preference",
            text = "商务酒店要避开车流密集路段",
            scope = "travel",
            nowMillis = now,
        ).getString("id")
        val scoped = store.search(
            "喜欢安静住处",
            scope = "travel",
            nowMillis = now,
        )
        assertEquals(
            listOf(travel),
            (0 until scoped.getJSONArray("citations").length())
                .map {
                    scoped.getJSONArray("citations")
                        .getJSONObject(it).getString("memoryId")
                },
        )
        store.remember(
            category = "preference",
            text = "老酒店房间要安静",
            scope = "old-trip",
            validUntil = now + 1_000L,
            nowMillis = now,
        )
        val expired = store.search(
            "喜欢安静住处",
            scope = "old-trip",
            nowMillis = now + 2_000L,
        )
        assertEquals(0, expired.getJSONArray("citations").length())
    }

    @Test
    fun semanticIndexIsIncrementalAcrossSearchesAndMemoryChanges() {
        val now = 2_000_000_000_000L
        val root = Files.createTempDirectory(
            "ying-personal-semantic-cache",
        ).toFile()
        val encoder = MemoryTestEncoder()
        val store = YingPersonalContextStore(root) { encoder }
        val quietId = store.remember(
            category = "preference",
            text = "订酒店要远离马路",
            nowMillis = now,
        ).getString("id")
        store.remember(
            category = "preference",
            text = "安静住处需要提前确认",
            nowMillis = now,
        )

        store.search("安静住处", nowMillis = now)
        assertEquals(2, encoder.documentEncodes.size)
        assertTrue(File(root, "personal/memory-vectors.json").isFile)

        store.search("安静住处", nowMillis = now)
        assertEquals(2, encoder.documentEncodes.size)

        store.update(
            quietId,
            "夜间开车希望少走小路",
            3,
        )
        store.search("安静住处", nowMillis = now)
        assertEquals(3, encoder.documentEncodes.size)

        store.remember(
            category = "preference",
            text = "雨天打车希望准时",
            nowMillis = now,
        )
        store.search("安静住处", nowMillis = now)
        assertEquals(4, encoder.documentEncodes.size)
    }
}

private class MemoryTestEncoder : SemanticTextEncoder {
    override val id: String = PhoneSemanticRag.MODEL_ID
    var failQuery = false
    val documentEncodes = mutableListOf<String>()

    override fun encodeQuery(text: String): FloatArray? {
        if (failQuery) return null
        return when {
            "安静" in text || "住处" in text ->
                floatArrayOf(1f, 0f, 0f)
            "酒店" in text -> floatArrayOf(1f, 0f, 0f)
            else -> floatArrayOf(0f, 0f, 1f)
        }
    }

    override fun encodeDocument(text: String): FloatArray {
        documentEncodes += text
        return when {
            "远离马路" in text || "安静住处" in text ||
                "车流" in text || ("房间" in text && "安静" in text) ->
                floatArrayOf(1f, 0f, 0f)
            "热闹" in text -> floatArrayOf(0f, 1f, 0f)
            else -> floatArrayOf(0f, 0f, 1f)
        }
    }
}
