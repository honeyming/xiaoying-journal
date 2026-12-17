package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalBackupAssetsTest {
    @Test
    fun inventoryCoversEveryUserOwnedPath() {
        val paths = JournalBackupAssets.expectedUserArchivePaths()

        listOf(
            "files/journal-agent-drafts.json",
            "files/journal-ai-conversations.json",
            "files/journal-appearance.json",
            "files/journal-calendar-events.json",
            "files/journal-capture-inbox.json",
            "files/journal-editor-drafts.json",
            "files/journal-entry-versions.json",
            "files/journal-local-entry-metadata.json",
            "files/journal-manual-tasks.json",
            "files/journal-post-metadata.json",
            "files/journal-writing-prompts.json",
            "files/journal-local-routes/",
            "files/journal-captures/",
            "files/journal-albums/",
            "files/journal-memories/",
            "files/ying-runtime/personal/",
            "files/ying-runtime/skills/",
            "files/ying-runtime/knowledge/",
            "files/ying-runtime/tasks/",
            "files/ying-runtime/workspace/",
            "files/ying-runtime/mcp/index.json",
            "files/ying-runtime/telegram/delegations.json",
            "files/ying-runtime/telegram/workflows.json",
        ).forEach { assertTrue(it, it in paths) }
        assertFalse("files/journal-search-index.json" in paths)
        assertFalse(
            "files/ying-runtime/telegram/credentials.json" in paths,
        )
        assertFalse("files/ying-runtime/telegram/workers.json" in paths)
        assertFalse("files/ying-runtime/telegram/inbox/" in paths)
    }

    @Test
    fun automaticSafetyBackupExcludesMediaTrees() {
        val paths = JournalBackupAssets.expectedSafetyArchivePaths()

        assertTrue("database/journal-outbox.sqlite3" in paths)
        assertTrue("files/journal-local-entry-metadata.json" in paths)
        assertTrue("files/journal-editor-drafts.json" in paths)
        assertTrue("files/ying-runtime/mcp/index.json" in paths)
        listOf(
            "files/journal-media/",
            "files/journal-outbox/",
            "files/journal-captures/",
            "files/ying-runtime/workspace/",
        ).forEach { assertFalse(it, it in paths) }
    }

    @Test
    fun safetyBackupIncludesReferencedLocalOnlyAttachments() {
        val root = Files.createTempDirectory(
            "safety-local-only-media",
        ).toFile()
        try {
            val outbox = root.resolve("journal-outbox/post-edit")
            outbox.mkdirs()
            val recovered = outbox.resolve("recovered.jpg").apply {
                writeBytes("recovered-photo".toByteArray())
            }
            val ignored = outbox.resolve("unreferenced.jpg").apply {
                writeBytes("not-referenced".toByteArray())
            }
            val metadata = org.json.JSONObject().put(
                "entry-1",
                org.json.JSONObject().put(
                    "local_attachments",
                    JSONArray().put(
                        JSONObject()
                            .put("id", "local-client-0")
                            .put("local_path", recovered.absolutePath)
                            .put("local_only", true),
                    ),
                ),
            )
            root.resolve("journal-local-entry-metadata.json")
                .writeText(metadata.toString(), Charsets.UTF_8)

            val files = JournalBackupAssets.safetyLocalOnlyFiles(root)

            assertEquals(1, files.size)
            val archivePath = files.single().first
            assertTrue(
                archivePath.startsWith(
                    "files/journal-outbox/post-edit/",
                ),
            )
            assertEquals(recovered.absolutePath, files.single().second.absolutePath)
            assertFalse(files.any { it.second == ignored })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun mergesCalendarAndVersionHistoryWithoutDuplicates() {
        val root = Files.createTempDirectory("backup-calendar").toFile()
        val sourceCalendar = JournalCalendarEventStore(
            File(root, "source-calendar.json"),
        )
        val targetCalendar = JournalCalendarEventStore(
            File(root, "target-calendar.json"),
        )
        val event = sourceCalendar.add("2026-12-03", "Backup note")
        val sourceCalendarFile = File(root, "source-calendar.json")
        targetCalendar.mergeFrom(sourceCalendarFile)
        targetCalendar.mergeFrom(sourceCalendarFile)
        assertEquals(1, targetCalendar.list().size)
        assertEquals(event.id, targetCalendar.list().first().id)

        val sourceVersions = JournalVersionStore(
            File(root, "source-versions.json"),
        )
        val targetVersions = JournalVersionStore(
            File(root, "target-versions.json"),
        )
        val entry = JSONObject()
            .put("id", "entry-1")
            .put("body", "Version body")
            .put("tags", JSONArray())
        sourceVersions.snapshot(entry, now = 1_000L)
        targetVersions.mergeFrom(
            File(root, "source-versions.json"),
        )
        targetVersions.mergeFrom(
            File(root, "source-versions.json"),
        )
        assertEquals(1, targetVersions.list(entry).length())
    }

    @Test
    fun mergesSkillsKnowledgeTasksAndPersonalContext() {
        val root = Files.createTempDirectory("backup-ying").toFile()
        val sourceRoot = root.resolve("source").apply { mkdirs() }
        val targetRoot = root.resolve("target").apply { mkdirs() }
        val sourceSkills = YingSkillStore(sourceRoot)
        val targetSkills = YingSkillStore(targetRoot)
        sourceSkills.install(
            YingSkillCatalog.bundle("daily-reflection").toString(),
        )
        targetSkills.mergeFrom(
            sourceRoot.resolve("skills/index.json"),
        )
        assertEquals(1, targetSkills.list().length())

        val sourceKnowledge = YingKnowledgeStore(sourceRoot)
        val targetKnowledge = YingKnowledgeStore(targetRoot)
        sourceKnowledge.ingest(
            "Backup document",
            "backup.txt",
            "text/plain",
            "Portable journal knowledge",
        )
        targetKnowledge.mergeFrom(sourceRoot.resolve("knowledge"))
        assertEquals(1, targetKnowledge.list().length())

        val sourceTasks = YingBackgroundTaskStore(sourceRoot)
        val targetTasks = YingBackgroundTaskStore(targetRoot)
        sourceTasks.enqueue("task-1", """{"prompt":"backup task"}""")
        targetTasks.mergeFrom(
            sourceRoot.resolve("tasks/index.json"),
        )
        assertEquals(1, targetTasks.list().length())

        val sourcePersonal = YingPersonalContextStore(sourceRoot)
        val targetPersonal = YingPersonalContextStore(targetRoot)
        sourcePersonal.updateIdentity("Restored Ying identity")
        sourcePersonal.remember("fact", "Restored memory")
        sourcePersonal.rememberExperience(
            "Restored rule",
            listOf("journal"),
        )
        targetPersonal.mergeFrom(sourceRoot.resolve("personal"))
        assertTrue(targetPersonal.identity().contains("Restored Ying"))
        assertEquals(1, targetPersonal.list().length())
        assertEquals(1, targetPersonal.experienceRules().length())
    }

    @Test
    fun importsMcpConfigurationWithoutAuthorizationSecrets() {
        val source = Files.createTempFile("mcp-backup", ".json").toFile()
        source.writeText(
            JSONArray().put(
                JSONObject()
                    .put("id", "research")
                    .put("name", "Research")
                    .put("url", "https://mcp.example.com/mcp")
                    .put("enabled", true)
                    .put("tools", JSONArray())
                    .put("resources", JSONArray())
                    .put("prompts", JSONArray())
                    .put("headers", JSONObject())
                    .put("oauth", JSONObject.NULL),
            ).toString(),
        )
        val store = YingMcpStore(
            Files.createTempDirectory("backup-mcp").toFile(),
        )

        store.mergeConfigurationsFrom(source)

        val server = store.servers().single()
        assertEquals("research", server.id)
        assertEquals(0, server.headers.length())
        assertTrue(server.oauth == null)
    }
}
