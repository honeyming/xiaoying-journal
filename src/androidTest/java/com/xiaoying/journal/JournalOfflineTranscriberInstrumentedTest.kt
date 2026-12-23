package com.xiaoying.journal

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JournalOfflineTranscriberInstrumentedTest {
    @Test(timeout = 180_000)
    fun recognizesEnglishWithoutNetwork() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val audio = File(context.cacheDir, "offline-english-test.wav")
        instrumentation.context.assets.open("offline-en.wav").use { input ->
            audio.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        try {
            assertEquals(
                106_844,
                JournalOfflineTranscriber.readPcm16Wave(audio).size,
            )
            val text = JournalOfflineTranscriber.transcribe(context, audio)
            val normalized = text.lowercase()
            assertTrue(
                "Unexpected offline transcript: $text",
                normalized.contains("offline") ||
                    normalized.contains("speech") ||
                    normalized.contains("test") ||
                    normalized.contains("recognition"),
            )
        } finally {
            audio.delete()
        }
    }

    @Test(timeout = 180_000)
    fun streamsLiveCaptionsFromOfflinePcm() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val audio = File(context.cacheDir, "offline-live-caption-test.wav")
        instrumentation.context.assets.open("offline-en.wav").use { input ->
            audio.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        val live = JournalOfflineTranscriber.openLiveCaption(
            context,
            preferChinese = false,
        )
        try {
            val pcm = JournalOfflineTranscriber.readPcm16Wave(audio)
            val captions = mutableListOf<String>()
            var offset = 0
            while (offset < pcm.size) {
                val count = minOf(8_192, pcm.size - offset)
                val caption = live.accept(
                    pcm.copyOfRange(offset, offset + count),
                )
                if (caption.isNotBlank()) captions.add(caption)
                offset += count
            }
            val final = live.finish()
            assertTrue(
                "Expected at least one live partial caption",
                captions.isNotEmpty(),
            )
            val combined = (
                captions.lastOrNull().orEmpty() + " " + final
                ).lowercase()
            assertTrue(
                "Unexpected live offline caption: $combined",
                combined.contains("offline") ||
                    combined.contains("speech") ||
                    combined.contains("test") ||
                    combined.contains("recognition"),
            )
        } finally {
            live.close()
            audio.delete()
        }
    }

    @Test(timeout = 180_000)
    fun recognizesEnglishWithOnDeviceSenseVoiceModel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(
            "SenseVoice model is not installed on this phone",
            JournalSenseVoiceTranscriber.isAvailable(context),
        )
        val audio = File(context.cacheDir, "offline-sensevoice-test.wav")
        instrumentation.context.assets.open("offline-en.wav").use { input ->
            audio.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        try {
            val result = JournalSenseVoiceTranscriber.transcribeDetailed(
                context,
                audio,
            )
            val normalized = result.text.lowercase()
            assertTrue(
                "Unexpected SenseVoice transcript: ${result.text}",
                normalized.contains("offline") ||
                    normalized.contains("speech") ||
                    normalized.contains("test") ||
                    normalized.contains("recognition"),
            )
            assertTrue(
                "SenseVoice did not return timed segments: $result",
                result.segments.isNotEmpty(),
            )
            result.segments.zipWithNext().forEach { (first, second) ->
                assertTrue(
                    "SenseVoice segment times went backwards: " +
                        "${result.segments}",
                    first.startMs <= first.endMs &&
                        second.startMs >= first.startMs,
                )
            }
            Log.i(
                "XiaoyingSenseVoiceTest",
                "text=${result.text} segments=${result.segments}",
            )
        } finally {
            audio.delete()
        }
    }

    @Test(timeout = 180_000)
    fun reconcilesExistingSenseVoiceFilesWithoutDownloading() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(
            "SenseVoice files are not installed on this phone",
            JournalSenseVoiceTranscriber.isAvailable(context),
        )

        val state = JournalSpeechModelManager(context) {}
            .reconcileInstalled()

        assertTrue(
            "Existing SenseVoice files were not verified: $state",
            state.optBoolean("installed", false),
        )
        assertEquals("installed", state.optString("state"))
        assertEquals(
            JournalSpeechModelSpecs.senseVoice.totalBytes,
            state.optLong("installedBytes"),
        )
    }

    @Test(timeout = 180_000)
    fun recognizesChineseAudioStoredOnPhone() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audio = File(context.filesDir, "journal-audio")
            .listFiles()
            ?.filter { it.isFile && it.extension == "wav" }
            ?.maxByOrNull { it.length() }
        assumeTrue("No local Chinese voice note is available", audio != null)

        val text = JournalOfflineTranscriber.transcribe(context, audio!!)

        assertTrue(
            "Offline transcript did not contain Chinese characters: $text",
            text.any { character ->
                character.code in 0x3400..0x9FFF
            },
        )
    }

    @Test
    fun cachedTimelineAndImagesAreAvailableWithoutWindows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outbox = JournalOutbox(context)
        val payload = outbox.cachedTimelineSnapshot()
        val mediaCache = JournalMediaCache(context)
        val indexed = JournalAttachmentIndex.withExistingCachePaths(payload) {
            mediaCache.find(it)?.absolutePath
        }
        val items = indexed.optJSONArray("items")
        assertNotNull(items)
        assertTrue("Expected cached journal items", items!!.length() >= 14)
        val dates = mutableSetOf<String>()
        var imageCount = 0
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val date = item.optString("local_date")
            assertTrue("Cached item is missing its date", date.isNotBlank())
            dates.add(date)
            val attachments = item.optJSONArray("attachments") ?: continue
            for (attachmentIndex in 0 until attachments.length()) {
                val attachment = attachments.getJSONObject(attachmentIndex)
                if (!attachment.optString("mime_type").startsWith("image/")) {
                    continue
                }
                imageCount += 1
                val path = attachment.optString("cached_path")
                assertTrue(
                    "Cached image has no local path: ${attachment.optString("file_name")}",
                    path.isNotBlank() && File(path).isFile,
                )
            }
        }
        assertTrue("Expected all cached journal dates", dates.size >= 5)
        assertTrue("Expected cached images", imageCount >= 3)
    }

    @Test(timeout = 180_000)
    fun createsAutomaticDownloadBackup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(
            "journal-safety-backup",
            android.content.Context.MODE_PRIVATE,
        ).edit().clear().commit()

        val uri = JournalExternalBackup.maybeCreate(
            context,
            JournalOutbox(context),
        )

        assertNotNull("Automatic safety backup was not created", uri)
        val name = context.contentResolver.query(
            uri!!,
            arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        assertTrue(
            "Unexpected automatic backup name: $name",
            name?.startsWith("xiaoying-auto-") == true &&
                name.endsWith(".zip"),
        )
        val latest = JournalExternalBackup.latest(context)
        assertNotNull("Latest safety backup was not discoverable", latest)
        assertEquals(uri, latest!!.uri)
    }

    @Test(timeout = 60_000)
    fun localJournalMemoryWorksWithoutModelsOrWindows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val payload = JournalOutbox(context).cachedTimelineSnapshot()

        val search = JournalLocalMemory.search(payload, "医院")
        val answer = JournalLocalMemory.ask(payload, "最近去过哪些地方？")
        val entities = JournalLocalMemory.entities(payload)
        val actions = JournalLocalMemory.actions(
            payload,
            "2026-11-01",
            "2026-11-30",
        )

        assertTrue(search.getJSONArray("items").length() > 0)
        assertTrue(answer.getString("answer").contains("[J1]"))
        assertTrue(answer.getJSONArray("citations").length() > 0)
        assertTrue(entities.getJSONArray("topics").length() > 0)
        assertTrue(actions.getJSONArray("items").length() > 0)
    }

    @Test(timeout = 180_000)
    fun restoresWindowsBackupIntoTimeline() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dateKey = "2099-01-01"
        val entryId = "windows-import-entry"
        val attachmentId = "windows-import-image"
        val stage = File(context.cacheDir, "windows-import-test").apply {
            deleteRecursively()
            mkdirs()
        }
        val sourceImage = File(stage, "附件/2099-01/photo.jpg").apply {
            parentFile?.mkdirs()
            writeText("test-image")
        }
        val databaseFile = File(stage, "sync.sqlite3")
        val database = SQLiteDatabase.openOrCreateDatabase(
            databaseFile,
            null,
        )
        database.execSQL(
            """
            CREATE TABLE journal_entries (
                sequence INTEGER PRIMARY KEY AUTOINCREMENT,
                id TEXT NOT NULL,
                client_entry_id TEXT NOT NULL,
                created_at_utc TEXT NOT NULL,
                local_date TEXT NOT NULL,
                source_device TEXT NOT NULL,
                source_name TEXT NOT NULL,
                kind TEXT NOT NULL,
                body TEXT NOT NULL,
                transcript TEXT NOT NULL,
                tags_json TEXT NOT NULL,
                status TEXT NOT NULL,
                error TEXT NOT NULL DEFAULT '',
                deleted_at TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE journal_attachments (
                id TEXT NOT NULL,
                entry_id TEXT NOT NULL,
                file_name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                byte_size INTEGER NOT NULL,
                sha256 TEXT NOT NULL,
                storage_path TEXT NOT NULL,
                thumbnail_path TEXT NOT NULL,
                width INTEGER,
                height INTEGER,
                duration_ms INTEGER,
                status TEXT NOT NULL,
                error TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        database.insertOrThrow(
            "journal_entries",
            null,
            ContentValues().apply {
                put("id", entryId)
                put("client_entry_id", entryId)
                put("created_at_utc", "2099-01-01T01:00:00+00:00")
                put("local_date", dateKey)
                put("source_device", "windows")
                put("source_name", "Windows")
                put("kind", "image")
                put("body", "Windows backup import test")
                put("transcript", "")
                put("tags_json", "[]")
                put("status", "written")
            },
        )
        database.insertOrThrow(
            "journal_attachments",
            null,
            ContentValues().apply {
                put("id", attachmentId)
                put("entry_id", entryId)
                put("file_name", "photo.jpg")
                put("mime_type", "image/jpeg")
                put("byte_size", sourceImage.length())
                put("sha256", "test")
                put("storage_path", "附件/2099-01/photo.jpg")
                put("thumbnail_path", "")
                put("status", "ready")
            },
        )
        database.close()
        val outbox = JournalOutbox(context)
        val mediaCache = JournalMediaCache(context)
        try {
            val result = outbox.restoreWindowsBackup(
                databaseFile,
                stage,
                mediaCache,
            )
            assertEquals(1, result.optInt("entryCount"))
            assertNotNull(mediaCache.find(attachmentId))
            val cached = outbox.cachedTimelineSnapshot()
            val items = cached.getJSONArray("items")
            assertTrue(
                (0 until items.length()).any {
                    items.getJSONObject(it).optString("local_date") == dateKey
                },
            )
        } finally {
            outbox.writableDatabase.delete(
                "timeline_cache",
                "date_key=?",
                arrayOf(dateKey),
            )
            mediaCache.delete(attachmentId)
            stage.deleteRecursively()
        }
    }
}
