package com.xiaoying.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JournalPlaybackServiceInstrumentedTest {
    @Test(timeout = 30_000)
    fun serviceOwnsPlaybackWithoutAnActivity() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext.applicationContext
        val preferences = context.getSharedPreferences(
            "journal-playback",
            android.content.Context.MODE_PRIVATE,
        )
        val originalSpeed = preferences.getFloat("speed", 1.0f)
        val folder = File(context.cacheDir, "journal-drafts").apply {
            mkdirs()
        }
        val audio = File(folder, "voice-service-test.wav")
        instrumentation.context.assets.open("offline-en.wav").use { input ->
            audio.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        val states = LinkedBlockingQueue<Pair<String, String?>>()
        val position = AtomicInteger(0)
        val latestSpeed = AtomicReference(1.0f)
        val listener = object : JournalPlaybackRemote.Listener {
            override fun onPlaybackState(
                id: String,
                state: String,
                message: String?,
            ) {
                states.offer(id to state)
            }

            override fun onPlaybackProgress(
                id: String,
                positionMs: Int,
                durationMs: Int,
                speed: Float,
            ) {
                position.set(positionMs)
                latestSpeed.set(speed)
            }
        }
        JournalPlaybackRemote.attach(listener)
        try {
            val id = "service-owned-test"
            JournalPlaybackRemote.play(
                context = context,
                id = id,
                path = audio.absolutePath,
                title = "Playback test",
                startPositionMs = 0,
                restoreSavedPosition = false,
            )
            assertTrue(
                "Service did not reach playing",
                awaitState(states, id, "playing"),
            )
            val playing = JournalPlaybackRemote.snapshot()
            assertNotNull("Service snapshot is missing", playing)
            assertTrue(
                "Service did not prepare audio",
                (playing?.durationMs ?: 0) > 0,
            )
            Thread.sleep(300)

            assertTrue(JournalPlaybackRemote.pause())
            assertTrue(
                "Service did not pause",
                awaitState(states, id, "paused"),
            )
            val paused = JournalPlaybackRemote.snapshot()
            assertTrue(
                "Paused playback lost its position",
                (paused?.positionMs ?: 0) > 0,
            )

            assertTrue(JournalPlaybackRemote.resume())
            assertTrue(
                "Service did not resume",
                awaitState(states, id, "playing"),
            )
            JournalPlaybackRemote.setSpeed(1.25f)
            JournalPlaybackRemote.seek(600)
            assertTrue(
                "Service did not apply seek and speed",
                awaitCondition {
                    position.get() >= 500 &&
                        kotlin.math.abs(latestSpeed.get() - 1.25f) < 0.001f
                },
            )

            assertTrue(JournalPlaybackRemote.stop())
            assertTrue(
                "Service did not stop",
                awaitState(states, id, "stopped"),
            )
            assertTrue(
                "Service instance was not released",
                awaitCondition {
                    JournalPlaybackRemote.snapshot() == null
                },
            )
            preferences.edit()
                .putFloat("speed", originalSpeed)
                .remove("position:$id")
                .commit()
        } finally {
            JournalPlaybackRemote.stop()
            JournalPlaybackRemote.detach(listener)
            preferences.edit()
                .putFloat("speed", originalSpeed)
                .remove("position:service-owned-test")
                .commit()
            audio.delete()
        }
    }

    private fun awaitState(
        states: LinkedBlockingQueue<Pair<String, String?>>,
        id: String,
        expected: String,
    ): Boolean {
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            val next = states.poll(50, TimeUnit.MILLISECONDS) ?: continue
            if (next.first == id && next.second == expected) return true
            if (next.second == "error") return false
        }
        return false
    }

    private fun awaitCondition(condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(30)
        }
        return condition()
    }
}
