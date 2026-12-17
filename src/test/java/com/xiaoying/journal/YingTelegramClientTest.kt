package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YingTelegramClientTest {
    @Test
    fun connectsDiscoversChatAndPollsUpdates() {
        val root = Files.createTempDirectory("ying-telegram-test").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "",
            )
            var sentText = ""
            val client = YingTelegramClient(
                credentials,
            ) { method, body ->
                assertEquals("123456:test-token", body.remove("token"))
                when (method) {
                    "getMe" -> JSONObject()
                        .put("username", "JournalAgent_bot")
                        .put("first_name", "Ying")
                    "getUpdates" -> JSONObject().put(
                        "result",
                        JSONArray().put(
                            JSONObject()
                                .put("update_id", 7)
                                .put(
                                    "message",
                                    JSONObject()
                                        .put("text", "/start")
                                        .put(
                                            "chat",
                                            JSONObject().put(
                                                "id",
                                                8502400531L,
                                            ),
                                        ),
                                ),
                        ),
                    )
                    "sendMessage" -> {
                        sentText = body.optString("text")
                        JSONObject()
                    }
                    else -> JSONObject()
                }
            }

            val tested = client.testConnection()
            assertEquals(true, tested.getBoolean("connected"))
            assertEquals("JournalAgent_bot", tested.getString("botUsername"))

            val linked = client.discoverChat()
            assertEquals("8502400531", linked.getString("chatId"))
            assertTrue(credentials.load()?.chatId?.isNotBlank() == true)

            val poll = client.poll(offset = 7, timeoutSeconds = 0)
            assertEquals(8L, poll.nextOffset)
            assertEquals(1, poll.messages.size)
            assertEquals("/start", poll.messages.single().text)

            client.sendMessage("Hello from Ying")
            assertEquals("Hello from Ying", sentText)
            assertFalse(
                client.status().toString().contains("123456:test-token"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun persistsEnabledAndOffsetState() {
        val root = Files.createTempDirectory("ying-telegram-state").toFile()
        try {
            val file = File(root, "telegram/state.json")
            val store = YingTelegramStateStore(file)
            assertFalse(store.enabled())
            store.setEnabled(true)
            store.setOffset(42L)
            store.setError("network")
            store.setCandidateChat(
                "-100123",
                "supergroup",
                "Ying team",
            )

            val reopened = YingTelegramStateStore(file)
            assertTrue(reopened.enabled())
            assertEquals(42L, reopened.offset())
            assertEquals("network", reopened.status().getString("lastError"))
            assertEquals(
                "-100123",
                reopened.candidateChat()?.getString("chatId"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun explicitChatTargetOverridesLinkedGroup() {
        val root = Files.createTempDirectory("ying-telegram-target").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-100123",
            )
            val sentChatIds = mutableMapOf<String, String>()
            val files = FakeTelegramFiles()
            val client = YingTelegramClient(
                credentials,
                files,
            ) { method, body ->
                body.remove("token")
                sentChatIds[method] = body.optString("chat_id")
                JSONObject().put("message_id", 91L)
            }

            client.sendMessage(
                "Private reply",
                chatId = "8502400531",
            )
            client.sendTyping("8502400531")
            client.editMessageText(
                91L,
                "Working",
                chatId = "8502400531",
            )
            client.deleteMessage(91L, chatId = "8502400531")
            val document = File(root, "reply.txt").apply {
                writeText("result")
            }
            client.sendDocument(
                document,
                chatId = "8502400531",
            )

            assertEquals("8502400531", sentChatIds["sendMessage"])
            assertEquals("8502400531", sentChatIds["sendChatAction"])
            assertEquals("8502400531", sentChatIds["editMessageText"])
            assertEquals("8502400531", sentChatIds["deleteMessage"])
            assertEquals(
                "8502400531",
                files.uploadedFields?.optString("chat_id"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun pollsCaptionedMediaAndDownloadsItLocally() {
        val root = Files.createTempDirectory("ying-telegram-media").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "8502400531",
            )
            val media = FakeTelegramFiles()
            val client = YingTelegramClient(
                credentials,
                media,
            ) { method, body ->
                body.remove("token")
                when (method) {
                    "getUpdates" -> JSONObject().put(
                        "result",
                        JSONArray().put(
                            JSONObject()
                                .put("update_id", 21)
                                .put(
                                    "message",
                                    JSONObject()
                                        .put("message_id", 77)
                                        .put(
                                            "chat",
                                            JSONObject()
                                                .put(
                                                    "id",
                                                    8502400531L,
                                                )
                                                .put("type", "private"),
                                        )
                                        .put("caption", "Read this photo")
                                        .put(
                                            "photo",
                                            JSONArray()
                                                .put(
                                                    JSONObject()
                                                        .put(
                                                            "file_id",
                                                            "small",
                                                        )
                                                        .put(
                                                            "file_size",
                                                            100,
                                                        ),
                                                )
                                                .put(
                                                    JSONObject()
                                                        .put(
                                                            "file_id",
                                                            "large",
                                                        )
                                                        .put(
                                                            "file_unique_id",
                                                            "photo-1",
                                                        )
                                                        .put(
                                                            "file_size",
                                                            500,
                                                        )
                                                        .put("width", 1200)
                                                        .put("height", 800),
                                                ),
                                        ),
                                ),
                        ),
                    )
                    "getFile" -> JSONObject()
                        .put("file_path", "photos/full.jpg")
                    else -> JSONObject()
                }
            }

            val poll = client.poll(offset = 0, timeoutSeconds = 0)
            val message = poll.messages.single()

            assertEquals("Read this photo", message.text)
            assertEquals(1, message.attachments.size)
            assertEquals("large", message.attachments.single().fileId)
            assertEquals("image", message.attachments.single().kind)

            val downloaded = client.downloadAttachment(
                message.attachments.single(),
                File(root, "inbox"),
            )
            val file = File(downloaded.getString("path"))
            assertTrue(file.isFile)
            assertEquals(3, file.readBytes().size)
            assertEquals("image/jpeg", downloaded.getString("mimeType"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun uploadsGeneratedFilesWithASizeGuard() {
        val root = Files.createTempDirectory("ying-telegram-upload").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "8502400531",
            )
            val media = FakeTelegramFiles()
            val client = YingTelegramClient(
                credentials,
                media,
            ) { _, _ -> JSONObject() }
            val report = File(root, "report.md").apply {
                writeText("# Ying report")
            }

            val messageId = client.sendDocument(report)

            assertEquals(91L, messageId)
            assertEquals("report.md", media.uploadedName)
            assertEquals("text/markdown", media.uploadedMime)
            assertEquals(
                "8502400531",
                media.uploadedFields?.getString("chat_id"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bindsOneTelegramOwnerAndPreservesItAcrossChatUpdates() {
        val root = Files.createTempDirectory("ying-telegram-owner").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-100123",
            )

            val bound = credentials.bindOwner(42L, "example_owner")
            credentials.bindOwner(99L, "someone_else")
            credentials.updateChat(
                "-100456",
                "supergroup",
                "Ying group",
            )

            assertTrue(bound.getBoolean("ownerBound"))
            assertTrue(credentials.isOwner(42L))
            assertFalse(credentials.isOwner(99L))
            assertEquals(
                "example_owner",
                credentials.load()?.ownerUsername,
            )
            assertEquals("-100456", credentials.load()?.chatId)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun groupPolicyRequiresMentionOrReply() {
        val plain = message("Please summarize this", senderIsBot = false)
        val mention = message(
            "@JournalAgent_bot summarize this",
            senderIsBot = false,
        )
        val botPlain = message(
            "Agent status update",
            senderIsBot = true,
        )
        val reply = message(
            "Agent result",
            senderIsBot = true,
            replyToUsername = "JournalAgent_bot",
        )

        assertTrue(
            YingTelegramGroupPolicy.shouldHandle(
                plain,
                "JournalAgent_bot",
            ),
        )
        assertFalse(
            YingTelegramGroupPolicy.shouldHandle(
                botPlain,
                "JournalAgent_bot",
            ),
        )
        assertTrue(
            YingTelegramGroupPolicy.shouldHandle(
                mention,
                "JournalAgent_bot",
            ),
        )
        assertTrue(
            YingTelegramGroupPolicy.shouldHandle(
                reply,
                "JournalAgent_bot",
            ),
        )
        assertTrue(
            YingTelegramGroupPolicy.promptFor(reply)
                .contains("Do not modify phone data"),
        )
        assertTrue(
            YingTelegramGroupPolicy.allowsHumanWrites(mention),
        )
        assertFalse(
            YingTelegramGroupPolicy.allowsHumanWrites(reply),
        )
        assertTrue(
            YingTelegramGroupPolicy.allowsDelegation(mention),
        )
        assertFalse(
            YingTelegramGroupPolicy.allowsDelegation(reply),
        )
    }

    @Test
    fun delegatesOnlyToRegisteredAgentsInAGroup() {
        val root = Files.createTempDirectory("ying-telegram-delegate").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-1001234567890",
            )
            var delivered = ""
            val client = YingTelegramClient(
                credentials,
            ) { method, body ->
                body.remove("token")
                if (method == "sendMessage") {
                    delivered = body.optString("text")
                }
                JSONObject()
            }
            val delegations = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            val tool = YingTelegramTools(client, delegations)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "delegate-1",
                    "telegram_delegate",
                    JSONObject()
                        .put("agent", "@CodeAgent_bot")
                        .put("task", "Review the editor layout")
                        .put("depth", 1),
                ),
            )
            val context = JSONObject().put(
                "telegram",
                JSONObject()
                    .put("isGroup", true)
                    .put("allowDelegation", true),
            )

            val result = tool.execute(validated, context)

            assertFalse(result.getBoolean("delivered"))
            assertTrue(result.getBoolean("queued"))
            assertEquals("mcp", result.getString("transport"))
            assertEquals("queued", result.getString("deliveryState"))
            assertTrue(result.getString("taskId").startsWith("YX-"))
            assertTrue(delivered.isEmpty())
            assertEquals(1, delegations.status().getInt("pending"))
            assertEquals(
                "CodeAgent_bot",
                delegations.status()
                    .getJSONArray("items")
                    .getJSONObject(0)
                    .getString("agent"),
            )
            assertEquals(
                "LocalAgent_bot",
                YingTelegramAgentCatalog.find("@LocalAgent_bot")?.username,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun processesOnlyOwnerPrivateMessagesAlongsideLinkedGroup() {
        val linked = message(
            "@JournalAgent_bot summarize this",
            senderIsBot = false,
        )
        val ownerDm = linked.copy(
            chatId = "8502400531",
            chatType = "private",
            senderUserId = 42L,
        )
        val otherDm = ownerDm.copy(senderUserId = 99L)
        val otherGroup = linked.copy(chatId = "-100999")

        assertTrue(
            YingTelegramGroupPolicy.shouldProcessChat(
                linked,
                "-100123",
                42L,
            ),
        )
        assertTrue(
            YingTelegramGroupPolicy.shouldProcessChat(
                ownerDm,
                "-100123",
                42L,
            ),
        )
        assertFalse(
            YingTelegramGroupPolicy.shouldProcessChat(
                otherDm,
                "-100123",
                42L,
            ),
        )
        assertFalse(
            YingTelegramGroupPolicy.shouldProcessChat(
                ownerDm,
                "-100123",
                0L,
            ),
        )
        assertFalse(
            YingTelegramGroupPolicy.shouldProcessChat(
                otherGroup,
                "-100123",
                42L,
            ),
        )
    }

    @Test
    fun routesLocalAgentAliasWithoutInterceptingHisDirectBotHandle() {
        val alias = message(
            "@JournalAgent_bot local agent，只回复 LOCAL_AGENT_ALIAS_OK",
            senderIsBot = false,
        )
        val directHandle = alias.copy(text = "@LocalAgent_bot 只回复 OK")

        val routed = YingTelegramAgentAliasRouter.route(
            alias,
            ownerAllowed = true,
            botUsername = "JournalAgent_bot",
        )

        assertEquals("LocalAgent_bot", routed?.profile?.username)
        assertEquals("你，只回复 LOCAL_AGENT_ALIAS_OK", routed?.task)
        assertNull(
            YingTelegramAgentAliasRouter.route(
                directHandle,
                ownerAllowed = true,
            ),
        )
        assertNull(
            YingTelegramAgentAliasRouter.route(
                alias,
                ownerAllowed = false,
            ),
        )
    }

    @Test
    fun mergesAgentTaskHistoryWithoutRollingBackPhoneTasks() {
        val root = Files.createTempDirectory(
            "ying-telegram-task-merge",
        ).toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            val current = store.record(
                taskId = "YX-CURRENT1",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "write",
                messageId = null,
                task = "Keep the current task.",
            )
            val backup = File(root, "delegations-backup.json")
            backup.writeText(
                JSONObject()
                    .put(
                        "tasks",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("taskId", "YX-CURRENT1")
                                    .put("agent", "CodeAgent_bot")
                                    .put("task", "Old backup task.")
                                    .put("status", "answered")
                                    .put(
                                        "createdAt",
                                        current.getLong("createdAt") - 1,
                                    )
                                    .put(
                                        "updatedAt",
                                        current.getLong("updatedAt") - 1,
                                    ),
                            )
                            .put(
                                JSONObject()
                                    .put("taskId", "YX-RESTORE1")
                                    .put("agent", "CodeAgent_bot")
                                    .put("task", "Restored task.")
                                    .put("status", "waiting")
                                    .put(
                                        "createdAt",
                                        current.getLong("createdAt") + 1,
                                    )
                                    .put(
                                        "updatedAt",
                                        current.getLong("updatedAt") + 1,
                                    ),
                            ),
                    )
                    .toString(),
            )

            val merged = store.mergeFrom(backup)

            assertEquals(1, merged)
            assertEquals(
                "Keep the current task.",
                store.find("YX-CURRENT1")?.getString("task"),
            )
            assertEquals(
                "Restored task.",
                store.find("YX-RESTORE1")?.getString("task"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun telegramReplyOmitsSourcesByDefault() {
        val reply = YingTelegramReplyFormatter.format(
            JSONObject()
                .put("message", "I fixed the draft.")
                .put(
                    "contextCitations",
                    JSONArray().put(
                        JSONObject()
                            .put("title", "Internal source")
                            .put("entryId", "entry-1"),
                    ),
                ),
        )

        assertEquals("I fixed the draft.", reply)
        assertFalse(reply.contains("Sources"))
    }

    @Test
    fun pollReportsWhenTheBotJoinsAGroup() {
        val root = Files.createTempDirectory("ying-telegram-join").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "8502400531",
            )
            val client = YingTelegramClient(
                credentials,
            ) { _, body ->
                body.remove("token")
                JSONObject().put(
                    "result",
                    JSONArray().put(
                        JSONObject()
                            .put("update_id", 9)
                            .put(
                                "my_chat_member",
                                JSONObject()
                                    .put(
                                        "chat",
                                        JSONObject()
                                            .put("id", -100123L)
                                            .put("type", "supergroup")
                                            .put("title", "Ying team"),
                                    )
                                    .put(
                                        "new_chat_member",
                                        JSONObject()
                                            .put("status", "member"),
                                    ),
                            ),
                    ),
                )
            }

            val poll = client.poll(offset = 0, timeoutSeconds = 0)

            assertEquals(10L, poll.nextOffset)
            assertEquals(1, poll.joinedChats.size)
            assertEquals(
                "Ying team",
                poll.joinedChats.single().chatTitle,
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun matchesAndClosesDelegatedAgentResponses() {
        val root = Files.createTempDirectory("ying-telegram-tasks").toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            store.record(
                taskId = "YX-ABC12345",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "read_write_computer",
                messageId = 44L,
                task = "Review layout",
            )
            val response = message(
                text = "task_id=YX-ABC12345 complete",
                senderIsBot = true,
            ).copy(
                senderUsername = "CodeAgent_bot",
                replyToMessageId = 44L,
            )

            val matched = store.match(response)

            assertEquals(
                "YX-ABC12345",
                matched?.getString("taskId"),
            )
            assertEquals(1, store.status().getInt("pending"))
            store.markAnswered("YX-ABC12345")
            assertEquals(0, store.status().getInt("pending"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun orchestratesDependentTasksAndExposesOneFanInGroup() {
        val root = Files.createTempDirectory("ying-orchestrate").toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            store.record(
                taskId = "YX-AAAA1111",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "read_write_computer",
                messageId = null,
                task = "Build the report",
                batchId = "YXG-AAAA1111",
                taskKey = "build",
                groupGoal = "Prepare report",
                fanIn = true,
            )
            store.record(
                taskId = "YX-BBBB2222",
                agent = "ServerAgent_bot",
                chatId = "-100123",
                permission = "read_write_server",
                messageId = null,
                task = "Verify the report",
                batchId = "YXG-AAAA1111",
                taskKey = "verify",
                dependencies = listOf("build"),
                groupGoal = "Prepare report",
                fanIn = true,
            )

            val waiting = store.list("waiting", "", 10)
            assertEquals(2, waiting.length())
            assertTrue(waiting.getJSONObject(0).getBoolean("claimable"))
            assertFalse(waiting.getJSONObject(1).getBoolean("claimable"))

            store.claim(
                "YX-AAAA1111",
                "CodeAgent_bot",
                "client-code",
                "CodeAgent",
            )
            store.complete(
                "YX-AAAA1111",
                "CodeAgent_bot",
                "client-code",
                "done",
                "Built",
            )

            val next = store.list("waiting", "", 10)
            assertEquals(1, next.length())
            assertTrue(next.getJSONObject(0).getBoolean("claimable"))
            store.claim(
                "YX-BBBB2222",
                "ServerAgent_bot",
                "client-server",
                "ServerAgent",
            )
            store.complete(
                "YX-BBBB2222",
                "ServerAgent_bot",
                "client-server",
                "done",
                "Verified",
            )

            assertEquals(
                1,
                store.completedFanInGroups().length(),
            )
            assertEquals(
                2,
                store.completedFanInGroups()
                    .getJSONObject(0)
                    .getJSONArray("items")
                    .length(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun selectsAgentByCapabilityForOrchestration() {
        val root = Files.createTempDirectory("ying-capability").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-100123",
            )
            val client = YingTelegramClient(credentials) { _, _ ->
                JSONObject()
            }
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            val tool = YingTelegramTools(client, store)
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "orchestrate-capability",
                    "telegram_orchestrate",
                    JSONObject()
                        .put("goal", "Check server health")
                        .put(
                            "tasks",
                            JSONArray().put(
                                JSONObject()
                                    .put("key", "server-check")
                                    .put("capability", "server")
                                    .put("task", "Check the VPS")
                                    .put(
                                        "fallbackAgents",
                                        JSONArray()
                                            .put("ServerAgent_bot")
                                            .put("CodeAgent_bot"),
                                    )
                                    .put("maxAttempts", 2),
                            ),
                        ),
                ),
            )

            val result = tool.execute(
                validated,
                JSONObject().put(
                    "telegram",
                    JSONObject()
                        .put("chatId", "-100123")
                        .put("isGroup", true)
                        .put("allowDelegation", true),
                ),
            )

            val task = result.getJSONArray("tasks").getJSONObject(0)
            assertEquals("ServerAgent_bot", task.getString("agent"))
            assertEquals("server-check", task.getString("taskKey"))
            assertEquals(2, task.getInt("maxAttempts"))
            assertEquals(
                "CodeAgent_bot",
                task.getJSONArray("fallbackAgents").getString(0),
            )
            assertEquals(
                1,
                task.getJSONArray("fallbackAgents").length(),
            )
            assertEquals(0, task.getJSONArray("attemptHistory").length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun routesCapabilityWorkUsingRecentQuality() {
        val root = Files.createTempDirectory("ying-quality-route").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-100123",
            )
            val client = YingTelegramClient(credentials) { _, _ ->
                JSONObject()
            }
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            fun seed(
                id: String,
                agent: String,
                outcome: String,
            ) {
                store.record(
                    taskId = id,
                    agent = agent,
                    chatId = "-100123",
                    permission = "test",
                    messageId = null,
                    task = "Historical task",
                )
                store.claim(id, agent, "client-$id", agent)
                store.complete(
                    id,
                    agent,
                    "client-$id",
                    outcome,
                    outcome,
                )
            }
            repeat(3) { index ->
                seed(
                    "YX-LH${index}0000",
                    "LocalAgent_bot",
                    "done",
                )
                seed(
                    "YX-MG${index}0000",
                    "AutomationAgent_bot",
                    "failed",
                )
            }
            val workerStatuses = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
            )
            workerStatuses.heartbeat(
                "LocalAgent_bot",
                "client-little-he",
                "LocalAgent",
            )
            workerStatuses.heartbeat(
                "AutomationAgent_bot",
                "client-automation",
                "AutomationAgent",
            )
            val tool = YingTelegramTools(
                client,
                store,
                workerStatuses,
            )
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "orchestrate-quality",
                    "telegram_orchestrate",
                    JSONObject()
                        .put("goal", "Run safe automation")
                        .put(
                            "tasks",
                            JSONArray().put(
                                JSONObject()
                                    .put("key", "automation")
                                    .put("capability", "automation")
                                    .put("task", "Run the workflow"),
                            ),
                        ),
                ),
            )

            val result = tool.execute(
                validated,
                JSONObject().put(
                    "telegram",
                    JSONObject()
                        .put("chatId", "-100123")
                        .put("isGroup", true)
                        .put("allowDelegation", true),
                ),
            )

            val task = result.getJSONArray("tasks").getJSONObject(0)
            assertEquals("LocalAgent_bot", task.getString("agent"))
            assertEquals("automation", task.getString("capability"))
            assertTrue(
                task.getString("routingReason")
                    .contains("100% success"),
            )
            assertEquals(
                "AutomationAgent_bot",
                task.getJSONArray("fallbackAgents").getString(0),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun savesRunsAndDeletesAWorkflowTemplate() {
        val root = Files.createTempDirectory("ying-workflow-run").toFile()
        try {
            val credentials = YingTelegramCredentialStore(root)
            credentials.save(
                botToken = "123456:test-token",
                botUsername = "JournalAgent_bot",
                chatId = "-100123",
            )
            val client = YingTelegramClient(credentials) { _, _ ->
                JSONObject()
            }
            val tasks = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            val workerStatuses = YingAgentWorkerStatusStore(
                File(root, "workers.json"),
            )
            workerStatuses.heartbeat(
                "CodeAgent_bot",
                "client-code",
                "CodeAgent",
            )
            val workflows = YingWorkflowStore(
                File(root, "workflows.json"),
            )
            val tool = YingTelegramTools(
                client,
                tasks,
                workerStatuses,
                workflows,
            )
            val context = JSONObject().put(
                "telegram",
                JSONObject()
                    .put("chatId", "-100123")
                    .put("isGroup", true)
                    .put("allowDelegation", true)
                    .put("taskQueue", true),
            )
            val saved = tool.execute(
                YingToolRegistry.validate(
                    YingToolCall(
                        "workflow-save",
                        "workflow_save",
                        JSONObject().put(
                            "workflow",
                            JSONObject()
                                .put("name", "Draft and review")
                                .put("goal", "Draft and review a note")
                                .put(
                                    "steps",
                                    JSONArray()
                                        .put(
                                            JSONObject()
                                                .put("key", "draft")
                                                .put(
                                                    "task",
                                                    "Draft the note.",
                                                )
                                                .put(
                                                    "capability",
                                                    "writing",
                                                ),
                                        )
                                        .put(
                                            JSONObject()
                                                .put("key", "review")
                                                .put(
                                                    "task",
                                                    "Review the draft.",
                                                )
                                                .put(
                                                    "capability",
                                                    "planning",
                                                )
                                                .put(
                                                    "dependsOn",
                                                    JSONArray().put(
                                                        "draft",
                                                    ),
                                                ),
                                        ),
                                ),
                        ),
                    ),
                ),
                context,
            )
            assertTrue(saved.getBoolean("saved"))
            val workflowId = saved.getJSONObject("workflow")
                .getString("id")

            val run = tool.execute(
                YingToolRegistry.validate(
                    YingToolCall(
                        "workflow-run",
                        "workflow_run",
                        JSONObject().put("workflowId", workflowId),
                    ),
                ),
                context,
            )
            assertTrue(run.getBoolean("delivered"))
            assertEquals(workflowId, run.getString("workflowId"))
            assertEquals(2, run.getJSONArray("tasks").length())

            val deleted = tool.execute(
                YingToolRegistry.validate(
                    YingToolCall(
                        "workflow-delete",
                        "workflow_delete",
                        JSONObject().put("workflowId", workflowId),
                    ),
                ),
                context,
            )
            assertTrue(deleted.getBoolean("deleted"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun reassignsFailedTaskToFallbackAgent() {
        val root = Files.createTempDirectory("ying-reassign").toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            store.record(
                taskId = "YX-CCCC3333",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "read_write_computer",
                messageId = null,
                task = "Build the report",
                fallbackAgents = listOf("AutomationAgent_bot"),
                maxAttempts = 2,
            )
            store.claim(
                "YX-CCCC3333",
                "CodeAgent_bot",
                "client-code",
                "CodeAgent",
            )
            store.complete(
                "YX-CCCC3333",
                "CodeAgent_bot",
                "client-code",
                "failed",
                "Runtime unavailable",
            )

            val reassigned = store.list("waiting", "", 10)
                .getJSONObject(0)

            assertEquals("AutomationAgent_bot", reassigned.getString("agent"))
            assertEquals("waiting", reassigned.getString("status"))
            assertEquals(2, reassigned.getInt("attempt"))
            assertEquals(
                "failed",
                reassigned.getString("lastFailureStatus"),
            )
            assertEquals(
                "CodeAgent_bot",
                reassigned.getString("preferredAgent"),
            )
            assertFalse(reassigned.has("claimedBy"))
            val history = reassigned.getJSONArray("attemptHistory")
            assertEquals(1, history.length())
            assertEquals(
                "CodeAgent_bot",
                history.getJSONObject(0).getString("agent"),
            )
            assertEquals(
                "failed",
                history.getJSONObject(0).getString("status"),
            )

            store.claim(
                "YX-CCCC3333",
                "AutomationAgent_bot",
                "client-automation",
                "AutomationAgent",
            )
            store.complete(
                "YX-CCCC3333",
                "AutomationAgent_bot",
                "client-automation",
                "done",
                "Built",
            )
            assertEquals(
                "answered",
                store.find("YX-CCCC3333")?.getString("status"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun manuallyRetriesReassignsAndCancelsTasks() {
        val root = Files.createTempDirectory("ying-task-controls").toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            store.record(
                taskId = "YX-EEEE5555",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "read_write_computer",
                messageId = null,
                task = "Review the draft",
            )

            val cancelled = store.cancel("YX-EEEE5555")
            assertEquals("cancelled", cancelled.getString("status"))
            assertEquals(
                "cancel",
                cancelled.getJSONArray("attemptHistory")
                    .getJSONObject(0)
                    .getString("action"),
            )

            val retried = store.retry("YX-EEEE5555")
            assertEquals("waiting", retried.getString("status"))
            assertEquals(2, retried.getInt("attempt"))
            assertEquals("CodeAgent_bot", retried.getString("agent"))

            val reassigned = store.reassign(
                "YX-EEEE5555",
                "LocalAgent_bot",
            )
            assertEquals("waiting", reassigned.getString("status"))
            assertEquals(3, reassigned.getInt("attempt"))
            assertEquals("LocalAgent_bot", reassigned.getString("agent"))
            assertEquals(
                "computer_task",
                reassigned.getString("permission"),
            )
            assertEquals(
                3,
                reassigned.getJSONArray("attemptHistory").length(),
            )

            store.claim(
                "YX-EEEE5555",
                "LocalAgent_bot",
                "client-little-he",
                "LocalAgent",
            )
            store.complete(
                "YX-EEEE5555",
                "LocalAgent_bot",
                "client-little-he",
                "done",
                "Reviewed",
            )
            assertEquals(
                "answered",
                store.find("YX-EEEE5555")?.getString("status"),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun expiredDeadlineStopsTaskWithoutReassigningIt() {
        val root = Files.createTempDirectory("ying-deadline").toFile()
        try {
            val store = YingTelegramDelegationStore(
                File(root, "delegations.json"),
            )
            store.record(
                taskId = "YX-DDDD4444",
                agent = "CodeAgent_bot",
                chatId = "-100123",
                permission = "read_write_computer",
                messageId = null,
                task = "Build the report",
                deadlineAt = System.currentTimeMillis() - 1_000L,
                fallbackAgents = listOf("AutomationAgent_bot"),
                maxAttempts = 2,
            )

            val timedOut = store.list("timed_out", "", 10)
                .getJSONObject(0)

            assertEquals("CodeAgent_bot", timedOut.getString("agent"))
            assertEquals(1, timedOut.getInt("attempt"))
            assertEquals(
                "deadline_exceeded",
                timedOut.getString("lastFailureReason"),
            )
            assertEquals(0, store.list("waiting", "", 10).length())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun message(
        text: String,
        senderIsBot: Boolean,
        replyToUsername: String = "",
    ): YingTelegramMessage = YingTelegramMessage(
        updateId = 1,
        chatId = "-100123",
        chatType = "supergroup",
        chatTitle = "Agents",
        messageId = 10,
        text = text,
        sender = if (senderIsBot) "CodeAgent" else "Ma",
        senderUsername = if (senderIsBot) "CodeAgent_bot" else "example_owner",
        senderIsBot = senderIsBot,
        replyToUsername = replyToUsername,
        replyToMessageId = if (replyToUsername.isBlank()) 0 else 9,
    )
}

private class FakeTelegramFiles : YingTelegramFileTransport {
    var uploadedName = ""
    var uploadedMime = ""
    var uploadedFields: JSONObject? = null

    override fun download(url: String, maxBytes: Long): ByteArray {
        require(url.endsWith("/photos/full.jpg"))
        return byteArrayOf(1, 2, 3)
    }

    override fun upload(
        url: String,
        fields: JSONObject,
        file: File,
        fileName: String,
        mimeType: String,
    ): JSONObject {
        require(url.endsWith("/sendDocument"))
        uploadedFields = JSONObject(fields.toString())
        uploadedName = fileName
        uploadedMime = mimeType
        return JSONObject().put("message_id", 91L)
    }
}
