package com.xiaoying.journal

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.io.File
import java.nio.file.Files
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingCoordinatorTest {
    @Test
    fun idempotencyKeyPreventsASecondCoordinatorRun() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val background = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-coordinator-idempotency")
                .toFile(),
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            backgroundStore = background,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        entered.countDown()
                        release.await(2, TimeUnit.SECONDS)
                        """{"kind":"answer","message":"done"}"""
                    },
                )
            },
        )
        val request =
            """
                {
                  "prompt":"prepare the weekly review",
                  "cloud":true,
                  "idempotencyKey":"weekly-request"
                }
            """.trimIndent()
        try {
            coordinator.start(request, "weekly-a")
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            coordinator.start(request, "weekly-b")
            release.countDown()
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(1, store.sessionsCreated)
            assertEquals(1, background.list().length())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun startsDependentBackgroundTaskAfterTheDependencyCompletes() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val calls = CountDownLatch(2)
        val background = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-coordinator-dependency")
                .toFile(),
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            backgroundStore = background,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        calls.countDown()
                        """{"kind":"answer","message":"done"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "prompt":"summarize the source",
                      "cloud":true,
                      "dependsOn":["collect-source"]
                    }
                """.trimIndent(),
                "summarize-source",
            )
            coordinator.start(
                """{"prompt":"collect the source","cloud":true}""",
                "collect-source",
            )

            assertTrue(calls.await(5, TimeUnit.SECONDS))
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            assertEquals(
                "completed",
                background.get("collect-source")?.getString("status"),
            )
            assertEquals(
                "completed",
                background.get("summarize-source")?.getString("status"),
            )
            assertEquals(2, store.sessionsCreated)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun agentQueuesAFollowUpBackgroundTaskWithDependencies() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val background = YingBackgroundTaskStore(
            Files.createTempDirectory("ying-agent-background-tool")
                .toFile(),
        )
        background.enqueue(
            "source-collection",
            """{"prompt":"collect sources"}""",
        )
        var calls = 0
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            backgroundStore = background,
            extensionTools = YingExtensionTools(
                backgroundTasks = background,
            ),
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        calls += 1
                        if (calls == 1) {
                            """
                                {
                                  "kind":"tool_call",
                                  "message":"Queue the follow-up",
                                  "calls":[{
                                    "id":"queue-1",
                                    "tool":"background_task_queue",
                                    "arguments":{
                                      "prompt":"summarize the collected sources",
                                      "idempotencyKey":"source-summary-1",
                                      "dependsOn":["source-collection"]
                                    }
                                  }]
                                }
                            """.trimIndent()
                        } else {
                            """{"kind":"final","message":"Queued."}"""
                        }
                    },
                )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"prepare a bounded research plan","cloud":true}""",
                "plan-source-work",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val queued = background.list()
                .let { array ->
                    (0 until array.length())
                        .map(array::getJSONObject)
                }
                .first {
                    it.optString("request").contains(
                        "summarize the collected sources",
                    )
                }
            assertEquals("blocked", queued.getString("status"))
            assertEquals(
                "source-collection",
                queued.getJSONArray("dependencies").getString(0),
            )
            assertEquals("research", queued.getString("expert"))
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun duplicateRequestIdDoesNotCreateASecondRun() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val starts = AtomicInteger()
        val finishes = AtomicInteger()
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            onRunStarted = { starts.incrementAndGet() },
            onRunFinished = { finishes.incrementAndGet() },
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        entered.countDown()
                        release.await(2, TimeUnit.SECONDS)
                        """{"kind":"answer","message":"done"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"long task","cloud":true}""",
                "same-request",
            )
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            coordinator.start(
                """{"prompt":"long task","cloud":true}""",
                "same-request",
            )
            release.countDown()
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(1, store.sessionsCreated)
            assertEquals(1, starts.get())
            assertEquals(1, finishes.get())
            assertEquals(listOf("answer"), store.finishedStatuses)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun dangerousWorkspaceToolIsStagedBeforeConfirmation() {
        val root = File.createTempFile("ying-danger", "").apply {
            delete()
            mkdirs()
        }
        try {
            val workspace = YingWorkspaceStore(root)
            workspace.writeText("notes/keep.md", "keep me")
            val events = CopyOnWriteArrayList<JSONObject>()
            val store = FakeRunStore()
            val executor = Executors.newSingleThreadExecutor()
            val callCount = AtomicInteger()
            val coordinator = coordinator(
                store = store,
                executor = executor,
                events = events,
                workspaceTools = YingWorkspaceTools(workspace),
                routerFactory = {
                    YingProviderRouter(
                        deepSeek = {
                            when (callCount.incrementAndGet()) {
                                1 -> """{"kind":"plan","message":"Delete file"}"""
                                2 -> """
                                    {"kind":"tool_call","calls":[{
                                      "id":"delete-1",
                                      "tool":"workspace_delete",
                                      "arguments":{"path":"notes/keep.md"}
                                    }]}
                                """.trimIndent()
                                else -> """{"kind":"final","message":"Review"}"""
                            }
                        },
                    )
                },
            )
            try {
                coordinator.start(
                    """{"prompt":"Delete the file","cloud":true}""",
                    "danger-request",
                )
                executor.shutdown()
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

                val toolEvent = events.first {
                    it.getString("type") == "tool"
                }
                val mutation = toolEvent.getJSONObject("result")
                    .getJSONObject("mutation")
                assertEquals("DANGEROUS", mutation.getString("effect"))
                assertFalse(mutation.getBoolean("applied"))
                assertTrue(
                    workspace.canonicalFile("notes/keep.md").exists(),
                )
            } finally {
                executor.shutdownNow()
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun remoteChannelCannotMutatePhoneData() {
        val root = File.createTempFile("ying-telegram-readonly", "").apply {
            delete()
            mkdirs()
        }
        try {
            val workspace = YingWorkspaceStore(root)
            workspace.writeText("notes/keep.md", "keep me")
            val events = CopyOnWriteArrayList<JSONObject>()
            val store = FakeRunStore()
            val executor = Executors.newSingleThreadExecutor()
            val callCount = AtomicInteger()
            val coordinator = coordinator(
                store = store,
                executor = executor,
                events = events,
                workspaceTools = YingWorkspaceTools(workspace),
                routerFactory = {
                    YingProviderRouter(
                        deepSeek = {
                            when (callCount.incrementAndGet()) {
                                1 -> """{"kind":"plan","message":"Delete file"}"""
                                2 -> """
                                    {"kind":"tool_call","calls":[{
                                      "id":"delete-1",
                                      "tool":"workspace_delete",
                                      "arguments":{"path":"notes/keep.md"}
                                    }]}
                                """.trimIndent()
                                else -> """{"kind":"final","message":"Read-only"}"""
                            }
                        },
                    )
                },
            )
            try {
                coordinator.start(
                    """
                        {
                          "prompt":"Delete the file",
                          "cloud":true,
                          "source":"telegram",
                          "remoteReadOnly":true
                        }
                    """.trimIndent(),
                    "telegram-readonly",
                )
                executor.shutdown()
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

                assertTrue(
                    workspace.canonicalFile("notes/keep.md").exists(),
                )
                assertTrue(
                    events.none { event ->
                        event.optJSONObject("result")
                            ?.optJSONObject("mutation")
                            ?.optBoolean("applied") == true
                    },
                )
            } finally {
                executor.shutdownNow()
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun journalInsightCannotMutatePhoneData() {
        val root = File.createTempFile("ying-insight-readonly", "").apply {
            delete()
            mkdirs()
        }
        try {
            val workspace = YingWorkspaceStore(root)
            workspace.writeText("notes/keep.md", "keep me")
            val events = CopyOnWriteArrayList<JSONObject>()
            val store = FakeRunStore()
            val executor = Executors.newSingleThreadExecutor()
            val callCount = AtomicInteger()
            val coordinator = coordinator(
                store = store,
                executor = executor,
                events = events,
                workspaceTools = YingWorkspaceTools(workspace),
                routerFactory = {
                    YingProviderRouter(
                        deepSeek = {
                            when (callCount.incrementAndGet()) {
                                1 -> """{"kind":"plan","message":"Try delete"}"""
                                2 -> """
                                    {"kind":"tool_call","calls":[{
                                      "id":"delete-insight",
                                      "tool":"workspace_delete",
                                      "arguments":{"path":"notes/keep.md"}
                                    }]}
                                """.trimIndent()
                                else -> {
                                    """{"kind":"answer","message":"Read-only"}"""
                                }
                            }
                        },
                    )
                },
            )
            try {
                coordinator.start(
                    """
                        {
                          "prompt":"回顾最近三十天",
                          "cloud":true,
                          "taskMode":"journal-insight"
                        }
                    """.trimIndent(),
                    "insight-readonly",
                )
                executor.shutdown()
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

                assertTrue(
                    workspace.canonicalFile("notes/keep.md").exists(),
                )
                assertTrue(
                    events.none { event ->
                        event.optJSONObject("result")
                            ?.optJSONObject("mutation")
                            ?.optBoolean("applied") == true
                    },
                )
                val policy = JSONObject(store.lastContextJson)
                    .getJSONObject("remotePolicy")
                assertTrue(policy.getBoolean("readOnly"))
                assertTrue(
                    policy.getString("message").contains(
                        "Journal Insight runs are read-only",
                    ),
                )
            } finally {
                executor.shutdownNow()
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun cancelBeforeStartStopsModelAndEmitsCancelled() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var modelCalls = 0
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        modelCalls += 1
                        """{"kind":"answer","message":"late"}"""
                    },
                )
            },
        )
        try {
            coordinator.cancel("request-1")
            coordinator.start(
                """{"prompt":"查询青岚湖"}""",
                "request-1",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(0, modelCalls)
            assertEquals(0, store.sessionsCreated)
            assertEquals(
                listOf("cancelled"),
                events.map { it.getString("type") },
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun cancellingActiveLocalGenerationEmitsCancelled() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val local = object : YingLocalModel {
            override fun isAvailable() = true

            override fun describe() = JSONObject().put("id", "gemini-nano")

            override fun generate(
                messages: JSONArray,
                maxTokens: Int,
            ): YingModelReply {
                entered.countDown()
                release.await(2, TimeUnit.SECONDS)
                return YingModelReply(
                    """{"kind":"answer","message":"late"}""",
                )
            }
        }
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            localModel = local,
        )
        try {
            coordinator.start(
                """
                    {
                      "prompt":"写一句话",
                      "provider":"gemini-nano",
                      "cloud":true
                    }
                """.trimIndent(),
                "local-cancel",
            )
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            coordinator.cancel("local-cancel")
            release.countDown()
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(
                "cancelled",
                events.last {
                    it.getString("type") in setOf(
                        "cancelled",
                        "completed",
                        "error",
                    )
                }.getString("type"),
            )
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun sessionCreationFailureIsReportedAndRedacted() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore().apply {
            createFailure = IllegalStateException(
                "api_key=secret-value could not open",
            )
        }
        val executor = Executors.newSingleThreadExecutor()
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
        )
        try {
            coordinator.start(
                """{"prompt":"整理帖子"}""",
                "request-2",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val error = events.single()
            assertEquals("error", error.getString("type"))
            assertTrue(error.getString("message").contains("[redacted]"))
            assertFalse(error.getString("message").contains("secret-value"))
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun emitsPlanToolAndResultEventsForSuccessfulRun() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val callCount = AtomicInteger()
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        when (callCount.incrementAndGet()) {
                            1 -> """{"kind":"plan","message":"先读任务"}"""
                            2 -> """
                                {"kind":"tool_call","calls":[
                                  {"id":"c1","tool":"list_tasks","arguments":{}}
                                ]}
                            """.trimIndent()
                            else -> """{"kind":"answer","message":"完成"}"""
                        }
                    },
                )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"看看任务","cloud":true,"intent":"ask"}""",
                "request-3",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val types = events.map { it.getString("type") }
            assertTrue(types.contains("plan"))
            assertTrue(types.contains("tool"))
            assertTrue(types.contains("result"))
            val tool = events.first { it.getString("type") == "tool" }
            assertEquals("list_tasks", tool.getString("tool"))
            assertEquals("READ", tool.getString("effect"))
            assertEquals(listOf("answer"), store.finishedStatuses)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun stagedWorkOutputKeepsToolEffectForExplicitConfirmation() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val callCount = AtomicInteger()
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        when (callCount.incrementAndGet()) {
                            1 -> """{"kind":"plan","message":"创建提醒"}"""
                            2 -> """
                                {"kind":"tool_call","calls":[{
                                  "id":"c1",
                                  "tool":"create_reminder",
                                  "arguments":{
                                    "text":"取快递",
                                    "dueAt":"2026-12-01T18:00:00+08:00"
                                  }
                                }]}
                            """.trimIndent()
                            else -> """{"kind":"final","message":"提醒已准备"}"""
                        }
                    },
                )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"明晚六点提醒我取快递","cloud":true}""",
                "request-work-output",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val result = events.firstOrNull {
                it.getString("type") == "result"
            } ?: error("Ying emitted no result: $events")
            val staged = result
                .getJSONObject("result")
                .getJSONArray("staged")
                .getJSONObject(0)
            assertEquals("create_reminder", staged.getString("tool"))
            assertEquals("EXTERNAL_ACTION", staged.getString("effect"))
            assertEquals(
                "取快递",
                staged.getJSONObject("arguments").getString("text"),
            )
            assertTrue(staged.has("mutation"))
            assertTrue(
                staged.getJSONObject("mutation")
                    .getBoolean("requiresConfirmation"),
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun stageNewNoteCreatesAPersistentPhoneDraft() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val draftFile = File.createTempFile("ying-local-draft-", ".json")
            .apply { delete() }
        val agentDrafts = JournalAgentDraftStore(
            draftFile,
            clock = { Instant.parse("2026-12-05T10:00:00Z") },
        )
        val callCount = AtomicInteger()
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            agentDraftStore = agentDrafts,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        when (callCount.incrementAndGet()) {
                            1 -> """{"kind":"plan","message":"Create a local draft"}"""
                            2 -> """
                                {"kind":"tool_call","calls":[{
                                  "id":"draft-1",
                                  "tool":"stage_new_note",
                                  "arguments":{
                                    "title":"傍晚的小记",
                                    "body":"风从河边吹过来。",
                                    "tags":["河畔"]
                                  }
                                }]}
                            """.trimIndent()
                            else -> """
                                {"kind":"final","message":"Draft created",
                                 "result":{"created":true}}
                            """.trimIndent()
                        }
                    },
                )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"写成只存本地的草稿","cloud":true}""",
                "request-local-draft",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val drafts = agentDrafts.listForClient("ying")
            assertEquals(1, drafts.size)
            assertEquals("傍晚的小记", drafts.single().title)
            assertEquals("风从河边吹过来。", drafts.single().contentMarkdown)

            val result = events.first { it.getString("type") == "result" }
            val staged = result.getJSONObject("result")
                .getJSONArray("staged")
                .getJSONObject(0)
            assertEquals("stage_new_note", staged.getString("tool"))
            assertTrue(staged.getBoolean("created"))
            assertEquals(
                drafts.single().id,
                staged.getString("draftId"),
            )
        } finally {
            executor.shutdownNow()
            draftFile.delete()
        }
    }

    @Test
    fun completedDocumentArtifactGetsOpenShareAndUndoData() {
        val root = File.createTempFile("ying-document-artifact", "").apply {
            delete()
            mkdirs()
        }
        try {
            val workspace = YingWorkspaceStore(root)
            val workspaceTools = YingWorkspaceTools(workspace)
            val events = CopyOnWriteArrayList<JSONObject>()
            val store = FakeRunStore()
            val executor = Executors.newSingleThreadExecutor()
            val callCount = AtomicInteger()
            val coordinator = coordinator(
                store = store,
                executor = executor,
                events = events,
                workspaceTools = workspaceTools,
                documentTools = YingDocumentTools(
                    workspace,
                    mutationTools = workspaceTools,
                ),
                routerFactory = {
                    YingProviderRouter(
                        deepSeek = {
                            when (callCount.incrementAndGet()) {
                                1 -> """
                                    {"kind":"plan","message":"Create a document"}
                                """.trimIndent()
                                2 -> """
                                    {"kind":"tool_call","calls":[{
                                      "id":"document-1",
                                      "tool":"document_create",
                                      "arguments":{
                                        "format":"docx",
                                        "path":"documents/result.docx",
                                        "title":"Result",
                                        "body":"Phone-local document."
                                      }
                                    }]}
                                """.trimIndent()
                                else -> """
                                    {"kind":"final","message":"Saved"}
                                """.trimIndent()
                            }
                        },
                    )
                },
            )
            try {
                coordinator.start(
                    """{"prompt":"Create the document","cloud":true}""",
                    "document-request",
                )
                executor.shutdown()
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

                val result = events.last {
                    it.getString("type") == "result"
                }
                val staged = result.getJSONObject("result")
                    .getJSONArray("staged")
                val document = staged.getJSONObject(0)
                assertEquals("document_create", document.getString("tool"))
                assertEquals(
                    "documents/result.docx",
                    document.getString("path"),
                )
                val mutation = document.getJSONObject("mutation")
                assertTrue(mutation.getBoolean("applied"))
                assertTrue(mutation.getBoolean("reversible"))
                assertEquals("document-1", mutation.getString("callId"))
            } finally {
                executor.shutdownNow()
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun localResearchSkillCreatesAReviewableDraft() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val skillRoot = Files.createTempDirectory("ying-research-local").toFile()
        val skills = YingSkillStore(skillRoot)
        skills.install(
            YingSkillCatalog.bundle("research-note-studio").toString(),
        )
        val draftFile = File.createTempFile(
            "ying-research-draft-",
            ".json",
        ).apply { delete() }
        val agentDrafts = JournalAgentDraftStore(
            draftFile,
            clock = { Instant.parse("2026-12-09T10:00:00Z") },
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            agentDraftStore = agentDrafts,
            localSkillRunner = YingLocalSkillRunner(skills) {
                JSONObject()
            },
        )
        try {
            coordinator.start(
                JSONObject()
                    .put("prompt", "整理这份资料")
                    .put(
                        "selection",
                        "The restoration team must review water quality. " +
                            "Volunteers planted native reeds.",
                    )
                    .put("cloud", true)
                    .toString(),
                "request-research-local",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val drafts = agentDrafts.listForClient("ying")
            assertEquals(1, drafts.size)
            assertTrue(drafts.single().contentMarkdown.contains("## 待办"))
            val result = events.first {
                it.getString("type") == "result"
            }
            val staged = result.getJSONObject("result")
                .getJSONArray("staged")
                .getJSONObject(0)
            assertEquals("stage_new_note", staged.getString("tool"))
            assertEquals(drafts.single().id, staged.getString("draftId"))
        } finally {
            executor.shutdownNow()
            draftFile.delete()
            skillRoot.deleteRecursively()
        }
    }

    @Test
    fun screenshotReferenceRunsThroughThePhoneStyleCaptureTool() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        var requestedPath = ""
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            styleReferenceCapture = { arguments ->
                requestedPath = arguments.getString("path")
                JSONObject()
                    .put("id", "captured-layout")
                    .put("name", arguments.getString("requestedName"))
                    .put("kind", "component")
                    .put(
                        "html",
                        "<section style=\"padding:16px\">Reusable</section>",
                    )
            },
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                JSONObject()
                    .put(
                        "prompt",
                        "把这张图做成名为“卡片”的可复用元素",
                    )
                    .put(
                        "attachments",
                        JSONArray().put(
                            JSONObject()
                                .put("name", "reference.jpg")
                                .put("mimeType", "image/jpeg")
                                .put("path", "/phone/cache/reference.jpg"),
                        ),
                    )
                    .put("cloud", true)
                    .toString(),
                "request-style-reference",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals("/phone/cache/reference.jpg", requestedPath)
            val staged = events.first {
                it.getString("type") == "result"
            }.getJSONObject("result")
                .getJSONArray("staged")
                .getJSONObject(0)
            assertEquals("capture_style_reference", staged.getString("tool"))
            assertEquals(
                "卡片",
                staged.getJSONObject("capturedStyle").getString("name"),
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun deterministicReminderDoesNotCallTheModel() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "prompt":"明天上午10点提醒我带身份证",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-local-reminder",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val result = events.first {
                it.getString("type") == "result"
            }
            assertEquals("local-command", result.getString("provider"))
            assertEquals(
                "create_reminder",
                result.getJSONObject("result")
                    .getJSONArray("staged")
                    .getJSONObject(0)
                    .getString("tool"),
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun deterministicEditorLayoutReturnsAReviewablePlanWithoutTheModel() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "prompt":"帮我排版布局",
                      "cloud":true,
                      "page":"editor",
                      "editorSnapshot":{
                        "blocks":[
                          {"id":"blk-title","type":"paragraph","text":"青岚湖"},
                          {"id":"blk-lead","type":"paragraph","text":"下午出发"},
                          {"id":"blk-gallery","type":"mediaGallery","mediaCount":2},
                          {"id":"blk-end","type":"paragraph","text":"回程"}
                        ]
                      }
                    }
                """.trimIndent(),
                "request-local-editor-layout",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val result = events.first { it.getString("type") == "result" }
            assertEquals("local-command", result.getString("provider"))
            assertEquals(
                "stage_editor_plan",
                result.getJSONObject("result")
                    .getJSONArray("staged")
                    .getJSONObject(0)
                    .getString("tool"),
            )
            assertTrue(
                result.getJSONObject("result")
                    .getJSONObject("plan")
                    .getJSONArray("operations")
                    .length() > 1,
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun reusesExistingSessionInsteadOfCreatingANewOne() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val sessionId = store.createSession("Existing", "")
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        """{"kind":"answer","message":"仍然记得"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "sessionId":"$sessionId",
                      "prompt":"继续刚才的话题",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-resume",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val started = events.first {
                it.getString("type") == "started"
            }
            assertEquals(sessionId, started.getString("sessionId"))
            assertEquals(1, store.sessionsCreated)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun createsRequestedSessionBeforeAssemblingConversationContext() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val assembler = YingContextAssembler(
            conversation = { sessionId ->
                if (sessionId == "telegram-42") {
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "刚才聊到青溪河"),
                    ).put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "住宿在附近"),
                    )
                } else {
                    JSONArray()
                }
            },
            timeline = { JSONObject() },
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            contextAssembler = assembler,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        """{"kind":"answer","message":"记得"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "sessionId":"telegram-42",
                      "prompt":"继续刚才那个",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-requested-session",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val started = events.first {
                it.getString("type") == "started"
            }
            assertEquals(
                "telegram-42",
                started.getString("sessionId"),
            )
            val context = JSONObject(store.lastContextJson)
            assertEquals(
                "刚才聊到青溪河",
                context.getJSONArray("conversation")
                    .getJSONObject(0)
                    .getString("content"),
            )
            assertTrue(
                context.getString("retrievalQuery")
                    .contains("刚才聊到青溪河"),
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun contextualQueryFeedsPersonalMemoryAndKnowledgeRetrieval() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val root = Files.createTempDirectory("ying-contextual-recall")
            .toFile()
        val personal = YingPersonalContextStore(root)
        personal.remember(
            category = "fact",
            text = "青溪河住宿在青溪镇。",
        )
        val knowledge = YingKnowledgeStore(root)
        knowledge.ingest(
            title = "摩旅计划",
            path = "plan.md",
            mimeType = "text/markdown",
            text = "青溪河的返程路线建议走北线。",
        )
        val assembler = YingContextAssembler(
            conversation = { sessionId ->
                if (sessionId == "session-contextual") {
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", "我在规划青溪河路线"),
                        )
                        .put(
                            JSONObject()
                                .put("role", "assistant")
                                .put("content", "好的"),
                        )
                } else {
                    JSONArray()
                }
            },
            timeline = { JSONObject() },
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            contextAssembler = assembler,
            personalContextStore = personal,
            knowledgeStore = knowledge,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        """{"kind":"answer","message":"查到了"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "sessionId":"session-contextual",
                      "prompt":"那住宿呢",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-contextual-recall",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val context = JSONObject(store.lastContextJson)
            val memories = context.getJSONObject("personalContext")
                .getJSONObject("memories")
                .getJSONArray("citations")
            val knowledgeCitations = context
                .getJSONObject("knowledgeContext")
                .getJSONArray("citations")
            assertTrue(memories.length() >= 1)
            assertEquals(
                "青溪河住宿在青溪镇。",
                memories.getJSONObject(0).getString("excerpt"),
            )
            assertTrue(knowledgeCitations.length() >= 1)
            assertTrue(
                knowledgeCitations.toString().contains("青溪河"),
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun selectedImaSourcesAreAutoRecalledIntoYingContext() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val root = Files.createTempDirectory("ying-ima-context").toFile()
        val credentials = YingImaCredentialStore(root).apply {
            save("client", "key")
            saveKnowledgeSelection(
                JSONArray().put(
                    JSONObject()
                        .put("id", "kb-a")
                        .put("name", "示例知识库"),
                ),
            )
        }
        val ima = YingImaClient(
            credentials = credentials,
            transport = object : YingImaTransport {
                override fun post(
                    path: String,
                    body: JSONObject,
                    credentials: YingImaCredentials,
                ): JSONObject = JSONObject()

                override fun postQuick(
                    path: String,
                    body: JSONObject,
                    credentials: YingImaCredentials,
                ): JSONObject = JSONObject()
                    .put("code", 0)
                    .put(
                        "data",
                        JSONObject().put(
                            "info_list",
                            JSONArray().put(
                                JSONObject()
                                    .put("media_id", "m1")
                                    .put("title", "青溪河住宿笔记")
                                    .put(
                                        "highlight_content",
                                        "青溪镇住宿",
                                    ),
                            ),
                        ),
                    )
            },
        )
        val assembler = YingContextAssembler(
            conversation = { sessionId ->
                if (sessionId == "session-ima") {
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", "我在规划青溪河路线"),
                    ).put(
                        JSONObject()
                            .put("role", "assistant")
                            .put("content", "好的"),
                    )
                } else {
                    JSONArray()
                }
            },
            timeline = { JSONObject() },
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            contextAssembler = assembler,
            ima = ima,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        """{"kind":"answer","message":"查到了"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "sessionId":"session-ima",
                      "prompt":"住宿怎么安排",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-ima-recall",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val context = JSONObject(store.lastContextJson)
            val recalled = context.getJSONObject("imaContext")
            assertTrue(
                recalled.getString("query")
                    .contains("青溪河路线"),
            )
            assertEquals(
                "青溪河住宿笔记",
                recalled.getJSONArray("citations")
                    .getJSONObject(0)
                    .getString("title"),
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun successfulTurnCreatesPendingStablePreferenceProposal() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        val personal = YingPersonalContextStore(
            Files.createTempDirectory("ying-auto-memory").toFile(),
        )
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            personalContextStore = personal,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = {
                        """{"kind":"answer","message":"记住了偏好"}"""
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "prompt":"以后都用浅色模板",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-auto-memory",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(0, personal.list().length())
            val proposals = personal.proposals()
            assertEquals(1, proposals.length())
            assertEquals(
                "以后都用浅色模板",
                proposals.getJSONObject(0).getString("text"),
            )
            assertEquals(
                "auto-conversation",
                proposals.getJSONObject(0).getString("source"),
            )
            assertEquals(
                "run-1",
                proposals.getJSONObject(0).getString("sourceRunId"),
            )
            val evidence = proposals.getJSONObject(0)
                .getJSONArray("evidence")
            assertTrue(evidence.length() >= 2)
            val evidenceKinds = (0 until evidence.length())
                .map { evidence.getJSONObject(it).getString("kind") }
                .toSet()
            assertTrue("user_request" in evidenceKinds)
            assertTrue("run_result" in evidenceKinds)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun resumesCompactStateAndSearchesArchivedToolOutputWithinSession() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore().apply {
            sessionEvents.put(
                JSONObject()
                    .put("id", 7L)
                    .put("runId", "runearlier")
                    .put("tool", "workspace_terminal")
                    .put("effect", "READ")
                    .put("arguments", JSONObject().put("command", "gradlew test"))
                    .put(
                        "result",
                        JSONObject().put(
                            "modelContent",
                            "FAILURE: the attachment needle caused the build to stop",
                        ),
                    )
                    .put("createdAt", 10L),
            )
            recovery = JSONObject()
                .put("goal", "Fix the attachment build")
                .put("lastAnswer", "Waiting on the failed test")
                .put(
                    "steps",
                    JSONArray().put(
                        JSONObject()
                            .put("tool", "workspace_terminal")
                            .put("status", "error"),
                    ),
                )
        }
        val executor = Executors.newSingleThreadExecutor()
        var calls = 0
        var secondCall = ""
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                YingProviderRouter(
                    deepSeek = { messages ->
                        calls += 1
                        if (calls == 1) {
                            """
                            {"kind":"tool_call","calls":[
                              {"id":"search-1","tool":"tool_output_search",
                               "arguments":{"eventId":7,"query":"needle"}}
                            ]}
                            """.trimIndent()
                        } else {
                            secondCall = messages.toString()
                            """{"kind":"answer","message":"找到了附件构建错误"}"""
                        }
                    },
                )
            },
        )
        try {
            coordinator.start(
                """
                    {
                      "sessionId":"session-resume",
                      "prompt":"继续找刚才构建里的 needle 错误",
                      "cloud":true
                    }
                """.trimIndent(),
                "request-resume-search",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val context = JSONObject(store.lastContextJson)
            assertEquals(
                "Fix the attachment build",
                context.getJSONObject("recoveryState").getString("goal"),
            )
            assertTrue(secondCall.contains("attachment needle"))
            assertTrue(secondCall.contains("tool_output_search"))
            assertTrue(events.any { it.optString("type") == "result" })
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun localAskWithCloudOffNeverBuildsModelRouter() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
            localAsk = {
                JSONObject()
                    .put("answer", "本地找到青岚湖")
                    .put(
                        "citations",
                        JSONArray().put(
                            JSONObject()
                                .put("label", "J1")
                                .put("entry_id", "e1")
                                .put("local_date", "2026-11-29")
                                .put("excerpt", "青岚湖骑行"),
                        ),
                    )
            },
        )
        try {
            coordinator.start(
                """{"prompt":"青岚湖","cloud":false,"intent":"ask"}""",
                "request-4",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val result = events.first { it.getString("type") == "result" }
            assertEquals("local", result.getString("provider"))
            assertEquals("J1", result.getJSONArray("citations").getString(0))
            assertEquals(
                "e1",
                result.getJSONArray("contextCitations")
                    .getJSONObject(0)
                    .getString("entryId"),
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun cloudOffMutationRequestIsBlockedWithoutModelCall() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                """{"prompt":"重排帖子","cloud":false,"intent":"polish"}""",
                "request-5",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            val error = events.last { it.getString("type") == "error" }
            assertEquals("error", error.getString("type"))
            assertTrue(
                error.getString("message")
                    .contains("Online AI is off"),
            )
            assertFalse(routerBuilt)
            assertEquals(listOf("blocked"), store.finishedStatuses)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun cloudRequestWithoutStoredConsentIsBlocked() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            consent = false,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                """{"prompt":"总结一下","cloud":true,"intent":"summarize"}""",
                "request-6",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(
                "error",
                events.last { it.getString("type") == "error" }
                    .getString("type"),
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun globalAiOffBlocksModelWithoutBuildingARouter() {
        val events = CopyOnWriteArrayList<JSONObject>()
        val store = FakeRunStore()
        val executor = Executors.newSingleThreadExecutor()
        var routerBuilt = false
        val coordinator = coordinator(
            store = store,
            executor = executor,
            events = events,
            aiEnabled = false,
            routerFactory = {
                routerBuilt = true
                YingProviderRouter(null)
            },
        )
        try {
            coordinator.start(
                """{"prompt":"总结一下","cloud":true}""",
                "request-ai-off",
            )
            executor.shutdown()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))

            assertEquals(
                "AI features are off.",
                events.last { it.getString("type") == "error" }
                    .getString("message"),
            )
            assertFalse(routerBuilt)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun coordinator(
        store: FakeRunStore,
        executor: java.util.concurrent.ExecutorService,
        events: MutableList<JSONObject>,
        consent: Boolean = true,
        aiEnabled: Boolean = true,
        routerFactory: ((JournalSettings) -> YingProviderRouter)? = null,
        localAsk: ((String) -> JSONObject)? = null,
        agentDraftStore: JournalAgentDraftStore? = null,
        styleReferenceCapture: ((JSONObject) -> JSONObject)? = null,
        workspaceTools: YingWorkspaceTools? = null,
        documentTools: YingDocumentTools? = null,
        onRunStarted: () -> Unit = {},
        onRunFinished: () -> Unit = {},
        localModel: YingLocalModel? = null,
        localSkillRunner: YingLocalSkillRunner? = null,
        generationSlot: YingGenerationSlot = YingGenerationSlot(),
        backgroundStore: YingBackgroundTaskStore? = null,
        extensionTools: YingExtensionTools? = null,
        personalContextStore: YingPersonalContextStore? = null,
        knowledgeStore: YingKnowledgeStore? = null,
        ima: YingImaClient? = null,
        contextAssembler: YingContextAssembler =
            YingContextAssembler { JSONObject() },
    ): YingCoordinator = YingCoordinator(
        sessionStore = store,
        contextAssembler = contextAssembler,
        localSkillRunner = localSkillRunner,
        readTools = YingLocalReadTools(
            timeline = { JSONObject() },
            entry = { null },
            tasks = { JSONArray() },
        ),
        agentDraftStore = agentDraftStore,
        workspaceTools = workspaceTools,
        documentTools = documentTools,
        extensionTools = extensionTools,
        personalContextStore = personalContextStore,
        knowledgeStore = knowledgeStore,
        ima = ima,
        styleReferenceCapture = styleReferenceCapture,
        settingsProvider = {
            JournalSettings(
                "",
                "",
                "",
                "test-device",
                yingCloudConsent = consent,
                aiEnabled = aiEnabled,
            )
        },
        executor = executor,
        backgroundStore = backgroundStore,
        onRunStarted = onRunStarted,
        onRunFinished = onRunFinished,
        eventSink = { _, event ->
            events += JSONObject(event.toString())
        },
        localAsk = localAsk,
        routerFactory = routerFactory,
        localModel = localModel,
        generationSlot = generationSlot,
    )

    private class FakeRunStore : YingRunStore {
        var createFailure: Throwable? = null
        var sessionsCreated = 0
        val finishedStatuses = mutableListOf<String>()
        private val toolEvents = JSONArray()
        val sessionEvents = JSONArray()
        var recovery = JSONObject()
        private var nextEventId = 0L
        private val sessions = mutableSetOf<String>()
        var lastContextJson = ""

        override fun createSession(title: String, entryId: String): String {
            createFailure?.let { throw it }
            sessionsCreated += 1
            return "session-1".also(sessions::add)
        }

        override fun openSession(
            requestedSessionId: String,
            title: String,
            entryId: String,
        ): String {
            val requested = requestedSessionId.trim()
            if (requested.isNotBlank()) {
                sessions += requested
                return requested
            }
            return createSession(title, entryId)
        }

        override fun startRun(
            sessionId: String,
            request: String,
            contextJson: String,
        ): String {
            lastContextJson = contextJson
            return "run-1"
        }

        override fun updateRunProgress(
            runId: String,
            provider: String,
            rounds: Int,
        ) = Unit

        override fun finishRun(
            runId: String,
            status: String,
            resultJson: String,
        ) {
            finishedStatuses += status
        }

        override fun appendToolEvent(
            runId: String,
            toolName: String,
            effect: String,
            argsJson: String,
            resultJson: String,
        ): Long {
            nextEventId += 1
            toolEvents.put(
                JSONObject()
                    .put("id", nextEventId)
                    .put("tool", toolName)
                    .put("effect", effect)
                    .put("arguments", JSONObject(argsJson))
                    .put("result", JSONObject(resultJson)),
            )
            return nextEventId
        }

        override fun listSessions(): JSONArray = JSONArray()

        override fun listRuns(sessionId: String): JSONArray = JSONArray()

        override fun listSessionDetails(sessionId: String): JSONObject =
            JSONObject().put("available", false)

        override fun searchSessions(query: String, limit: Int): JSONArray =
            JSONArray()

        override fun listEvents(runId: String): JSONArray =
            JSONArray(toolEvents.toString())

        override fun sessionToolEvents(sessionId: String): JSONArray =
            JSONArray(sessionEvents.toString())

        override fun recoveryState(sessionId: String): JSONObject =
            JSONObject(recovery.toString())

        override fun hasRun(runId: String): Boolean = false

        override fun hasSession(sessionId: String): Boolean =
            sessionId in sessions

        override fun recentConversation(
            sessionId: String,
            limit: Int,
        ): JSONArray = JSONArray()

        override fun deleteSession(sessionId: String) = Unit

        override fun deleteAllSessions() = Unit
    }
}
