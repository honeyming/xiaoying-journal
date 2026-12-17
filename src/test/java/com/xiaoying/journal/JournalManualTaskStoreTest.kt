package com.xiaoying.journal

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalManualTaskStoreTest {
    @Test
    fun persistsExplicitTaskMarksAndCompletion() {
        val file = File.createTempFile("journal-manual-tasks", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalManualTaskStore(file)
        val timeline = timeline()

        store.setMarked("a", true)
        val reopened = JournalManualTaskStore(file)
        val decorated = reopened.decorate(timeline)
        val entry = decorated.getJSONArray("items").getJSONObject(0)

        assertTrue(entry.getBoolean("is_task"))
        assertFalse(entry.getBoolean("task_done"))

        val task = reopened.tasks(decorated).getJSONObject(0)
        assertEquals("manual:a", task.getString("key"))
        assertEquals("买药", task.getString("title"))
        assertEquals("", task.getString("due_at"))
        assertFalse(task.getBoolean("done"))

        reopened.setDone("a", true)
        assertTrue(
            JournalManualTaskStore(file)
                .tasks(timeline())
                .getJSONObject(0)
                .getBoolean("done"),
        )
    }

    @Test
    fun unmarkingRemovesTheTaskWithoutTouchingThePost() {
        val file = File.createTempFile("journal-manual-tasks", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalManualTaskStore(file)
        store.setMarked("a", true)
        store.setMarked("a", false)

        assertEquals(0, store.tasks(timeline()).length())
        assertEquals(
            "买药\n晚上记得取药",
            timeline().getJSONArray("items").getJSONObject(0).getString("body"),
        )
    }

    @Test
    fun restoringAManualTaskBackupPreservesCurrentMarks() {
        val sourceFile = File.createTempFile("journal-manual-source", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val targetFile = File.createTempFile("journal-manual-target", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        JournalManualTaskStore(sourceFile).setMarked("a", true)
        val target = JournalManualTaskStore(targetFile)
        target.setMarked("b", true)

        target.mergeFrom(sourceFile)

        assertTrue(target.isMarked("a"))
        assertTrue(target.isMarked("b"))
    }

    @Test
    fun persistsStandaloneTasksAndCompletion() {
        val file = File.createTempFile("journal-manual-tasks", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalManualTaskStore(file)

        val created = store.addStandaloneTask(
            title = "带身份证",
            dueAt = "2026-12-01T10:00:00+08:00",
            sourceRunId = "run-1",
        )
        val key = created.getString("key")

        assertTrue(key.startsWith("standalone:"))
        assertEquals("带身份证", created.getString("title"))
        assertEquals(1, store.tasks(timeline()).length())

        store.setDoneByKey(key, true)
        val reopened = JournalManualTaskStore(file)
            .tasks(timeline())
            .getJSONObject(0)
        assertEquals(key, reopened.getString("key"))
        assertEquals("standalone", reopened.getString("kind"))
        assertEquals("run-1", reopened.getString("source_run_id"))
        assertTrue(reopened.getBoolean("done"))
    }

    @Test
    fun removesAStandaloneTaskWithoutTouchingJournalEntries() {
        val file = File.createTempFile("journal-manual-tasks", ".json").also {
            it.delete()
            it.deleteOnExit()
        }
        val store = JournalManualTaskStore(file)
        val key = store.addStandaloneTask(
            "临时任务",
            "",
            "run-2",
        ).getString("key")

        store.removeByKey(key)

        assertEquals(0, store.tasks(timeline()).length())
        assertEquals(
            "买药\n晚上记得取药",
            timeline().getJSONArray("items").getJSONObject(0).getString("body"),
        )
    }

    private fun timeline(): JSONObject =
        JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "a")
                    .put("local_date", "2026-11-28")
                    .put("body", "买药\n晚上记得取药")
                    .put("kind", "text")
                    .put("source_device", "phone"),
            ),
        )
}
