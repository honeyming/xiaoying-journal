package com.xiaoying.journal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.io.File

data class JournalPlaybackSnapshot(
    val id: String,
    val state: String,
    val title: String,
    val positionMs: Int,
    val durationMs: Int,
    val speed: Float,
)

object JournalPlaybackRemote {
    interface Listener {
        fun onPlaybackState(
            id: String,
            state: String,
            message: String?,
        )

        fun onPlaybackProgress(
            id: String,
            positionMs: Int,
            durationMs: Int,
            speed: Float,
        )
    }

    @Volatile
    private var service: JournalPlaybackService? = null

    @Volatile
    private var listener: Listener? = null

    internal fun registerService(value: JournalPlaybackService) {
        service = value
    }

    internal fun unregisterService(value: JournalPlaybackService) {
        if (service === value) service = null
    }

    fun attach(value: Listener) {
        listener = value
    }

    fun detach(value: Listener) {
        if (listener === value) listener = null
    }

    internal fun dispatchState(
        id: String,
        state: String,
        message: String? = null,
    ) {
        listener?.onPlaybackState(id, state, message)
    }

    internal fun dispatchProgress(
        id: String,
        positionMs: Int,
        durationMs: Int,
        speed: Float,
    ) {
        listener?.onPlaybackProgress(
            id,
            positionMs,
            durationMs,
            speed,
        )
    }

    fun play(
        context: Context,
        id: String,
        path: String,
        title: String,
        startPositionMs: Int,
        restoreSavedPosition: Boolean,
    ) {
        JournalPlaybackService.start(
            context = context,
            id = id,
            path = path,
            title = title,
            startPositionMs = startPositionMs,
            restoreSavedPosition = restoreSavedPosition,
        )
    }

    fun currentId(): String? = service?.activeId()

    fun snapshot(): JournalPlaybackSnapshot? = service?.snapshot()

    fun pause(): Boolean {
        val active = service ?: return false
        active.pausePlayback()
        return true
    }

    fun resume(): Boolean {
        val active = service ?: return false
        active.resumePlayback()
        return true
    }

    fun rewind() {
        service?.skipPlayback(-10_000)
    }

    fun forward() {
        service?.skipPlayback(10_000)
    }

    fun seek(positionMs: Int) {
        service?.seekPlayback(positionMs)
    }

    fun skip(deltaMs: Int) {
        service?.skipPlayback(deltaMs)
    }

    fun setSpeed(value: Float) {
        service?.setPlaybackSpeed(value)
    }

    fun stop(): Boolean {
        val active = service ?: return false
        active.stopPlayback()
        return true
    }
}

class JournalPlaybackService : Service() {
    private lateinit var session: MediaSession
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    @Volatile private var currentId: String? = null
    @Volatile private var title = "Voice"
    @Volatile private var isPrepared = false
    @Volatile private var isPlaying = false
    @Volatile private var positionMs = 0L
    @Volatile private var durationMs = 0L
    @Volatile private var speed = 1.0f
    private var lastProgressPublishAt = 0L
    private var lastPositionPersistAt = 0L
    private val playbackPreferences by lazy {
        getSharedPreferences("journal-playback", MODE_PRIVATE)
    }
    private val progressRunnable = object : Runnable {
        override fun run() {
            val active = player ?: return
            val id = currentId ?: return
            if (!isPrepared || !isPlaying) return
            positionMs = active.currentPosition
                .coerceAtLeast(0)
                .toLong()
                .let { position ->
                    if (durationMs > 0L) {
                        position.coerceAtMost(durationMs)
                    } else {
                        position
                    }
                }
            val now = SystemClock.elapsedRealtime()
            if (now - lastPositionPersistAt >= 1_000L) {
                lastPositionPersistAt = now
                rememberPlaybackPosition(
                    id,
                    positionMs.toInt(),
                    durationMs.toInt(),
                )
            }
            JournalPlaybackRemote.dispatchProgress(
                id,
                positionMs.toInt(),
                durationMs.toInt(),
                speed,
            )
            if (now - lastProgressPublishAt >= 1_000L) {
                lastProgressPublishAt = now
                publishForegroundNotification()
            }
            handler.postDelayed(this, 250L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Voice playback",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Voice playback controls on the lock screen."
                    setShowBadge(false)
                },
            )
        }
        session = MediaSession(this, "XiaoyingJournalPlayback").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        resumePlayback()
                    }

                    override fun onPause() {
                        pausePlayback()
                    }

                    override fun onRewind() {
                        skipPlayback(-10_000)
                    }

                    override fun onFastForward() {
                        skipPlayback(10_000)
                    }

                    override fun onSeekTo(pos: Long) {
                        seekPlayback(pos.toInt())
                    }

                    override fun onStop() {
                        stopPlayback()
                    }
                },
            )
            isActive = true
        }
        JournalPlaybackRemote.registerService(this)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                if (!startPlayback(intent)) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
            ACTION_CONTROL -> when (intent.getStringExtra(EXTRA_CONTROL)) {
                CONTROL_PAUSE -> pausePlayback()
                CONTROL_RESUME -> resumePlayback()
                CONTROL_REWIND -> skipPlayback(-10_000)
                CONTROL_FORWARD -> skipPlayback(10_000)
                CONTROL_STOP -> stopPlayback()
            }
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(intent: Intent): Boolean {
        val id = intent.getStringExtra(EXTRA_ID).orEmpty().trim()
        val file = allowedAudioFile(
            intent.getStringExtra(EXTRA_PATH).orEmpty(),
        )
        if (id.isEmpty() || file == null) {
            val errorId = id.ifBlank { "voice" }
            currentId = errorId
            title = "Voice"
            isPrepared = false
            isPlaying = false
            publishForegroundNotification()
            JournalPlaybackRemote.dispatchState(
                errorId,
                "error",
                "This voice file cannot be read.",
            )
            currentId = null
            return false
        }
        val previousId = currentId
        if (previousId != null && previousId != id) {
            rememberPlaybackPosition(
                previousId,
                currentPosition().toInt(),
                durationForRules(),
            )
            JournalPlaybackRemote.dispatchState(previousId, "stopped")
        }
        releasePlayer()
        currentId = id
        title = intent.getStringExtra(EXTRA_TITLE)
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: defaultTitle(file)
        isPrepared = false
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
        speed = JournalPlaybackRules.normalizeSpeed(
            intent.getFloatExtra(
                EXTRA_SPEED,
                playbackPreferences.getFloat("speed", 1.0f),
            ),
        )
        val startPositionMs = intent
            .getIntExtra(EXTRA_START_POSITION, 0)
            .coerceAtLeast(0)
        val restoreSavedPosition = intent.getBooleanExtra(
            EXTRA_RESTORE_SAVED,
            true,
        )
        publishForegroundNotification()
        val mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        player = mediaPlayer
        mediaPlayer.setOnPreparedListener { prepared ->
            if (player !== prepared) return@setOnPreparedListener
            durationMs = runCatching { prepared.duration }
                .getOrDefault(0)
                .coerceAtLeast(0)
                .toLong()
            val requested = if (
                restoreSavedPosition &&
                startPositionMs <= 0
            ) {
                savedPlaybackPosition(
                    id,
                    durationMs.toInt(),
                )
            } else {
                JournalPlaybackRules.seek(
                    startPositionMs,
                    durationMs.toInt(),
                )
            }
            if (requested > 0) {
                runCatching { prepared.seekTo(requested) }
            }
            val started = runCatching { prepared.start() }.isSuccess
            if (!started) {
                failPlayback(
                    id,
                    "This voice file cannot be played.",
                )
                return@setOnPreparedListener
            }
            isPrepared = true
            isPlaying = true
            applyPlaybackSpeed()
            positionMs = prepared.currentPosition
                .coerceAtLeast(0)
                .toLong()
            lastProgressPublishAt = SystemClock.elapsedRealtime()
            lastPositionPersistAt = lastProgressPublishAt
            publishForegroundNotification()
            JournalPlaybackRemote.dispatchState(id, "playing")
            JournalPlaybackRemote.dispatchProgress(
                id,
                positionMs.toInt(),
                durationMs.toInt(),
                speed,
            )
            startProgressUpdates()
        }
        mediaPlayer.setOnCompletionListener { completed ->
            if (player !== completed) return@setOnCompletionListener
            val completedId = currentId
            durationMs = runCatching { completed.duration }
                .getOrDefault(durationMs.toInt())
                .coerceAtLeast(0)
                .toLong()
            positionMs = durationMs
            isPlaying = false
            isPrepared = false
            handler.removeCallbacks(progressRunnable)
            if (completedId != null) {
                rememberPlaybackPosition(
                    completedId,
                    durationMs.toInt(),
                    durationMs.toInt(),
                    completed = true,
                )
                JournalPlaybackRemote.dispatchProgress(
                    completedId,
                    durationMs.toInt(),
                    durationMs.toInt(),
                    speed,
                )
                JournalPlaybackRemote.dispatchState(
                    completedId,
                    "completed",
                )
            }
            terminateService()
        }
        mediaPlayer.setOnErrorListener { failed, what, extra ->
            if (player !== failed) return@setOnErrorListener true
            failPlayback(
                currentId.orEmpty(),
                "Voice playback failed ($what/$extra)",
            )
            true
        }
        runCatching {
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.prepareAsync()
        }.onFailure {
            failPlayback(id, "This voice file cannot be read.")
        }
        return true
    }

    fun activeId(): String? = currentId

    fun snapshot(): JournalPlaybackSnapshot? {
        val id = currentId ?: return null
        val state = when {
            !isPrepared -> "loading"
            isPlaying -> "playing"
            else -> "paused"
        }
        return JournalPlaybackSnapshot(
            id = id,
            state = state,
            title = title,
            positionMs = currentPosition().toInt(),
            durationMs = durationForRules(),
            speed = speed,
        )
    }

    fun pausePlayback() {
        handler.post {
            val active = player ?: return@post
            val id = currentId ?: return@post
            if (!isPrepared || !isPlaying) return@post
            runCatching { active.pause() }
            isPlaying = false
            positionMs = active.currentPosition
                .coerceAtLeast(0)
                .toLong()
            handler.removeCallbacks(progressRunnable)
            rememberPlaybackPosition(
                id,
                positionMs.toInt(),
                durationForRules(),
            )
            publishForegroundNotification()
            JournalPlaybackRemote.dispatchProgress(
                id,
                positionMs.toInt(),
                durationForRules(),
                speed,
            )
            JournalPlaybackRemote.dispatchState(id, "paused")
        }
    }

    fun resumePlayback() {
        handler.post {
            val active = player ?: return@post
            val id = currentId ?: return@post
            if (!isPrepared || isPlaying) return@post
            val resumed = runCatching { active.start() }.isSuccess
            if (!resumed) {
                failPlayback(id, "This voice file cannot be played.")
                return@post
            }
            isPlaying = true
            applyPlaybackSpeed()
            positionMs = active.currentPosition
                .coerceAtLeast(0)
                .toLong()
            publishForegroundNotification()
            JournalPlaybackRemote.dispatchState(id, "playing")
            JournalPlaybackRemote.dispatchProgress(
                id,
                positionMs.toInt(),
                durationForRules(),
                speed,
            )
            startProgressUpdates()
        }
    }

    fun seekPlayback(positionMs: Int) {
        handler.post { seekPlaybackOnMain(positionMs) }
    }

    fun skipPlayback(deltaMs: Int) {
        handler.post {
            val duration = durationForRules()
            seekPlaybackOnMain(
                JournalPlaybackRules.skip(
                    currentPosition().toInt(),
                    deltaMs,
                    duration,
                ),
            )
        }
    }

    fun setPlaybackSpeed(value: Float) {
        handler.post {
            speed = JournalPlaybackRules.normalizeSpeed(value)
            playbackPreferences.edit().putFloat("speed", speed).apply()
            applyPlaybackSpeed()
            val id = currentId
            if (id != null && isPrepared) {
                positionMs = currentPosition()
                publishForegroundNotification()
                JournalPlaybackRemote.dispatchProgress(
                    id,
                    positionMs.toInt(),
                    durationForRules(),
                    speed,
                )
            }
        }
    }

    fun stopPlayback() {
        handler.post {
            val id = currentId
            if (id != null && isPrepared) {
                rememberPlaybackPosition(
                    id,
                    currentPosition().toInt(),
                    durationForRules(),
                )
            }
            if (id != null) {
                JournalPlaybackRemote.dispatchState(id, "stopped")
            }
            terminateService()
        }
    }

    private fun seekPlaybackOnMain(requestedMs: Int) {
        if (!isPrepared) return
        val active = player ?: return
        val duration = durationForRules()
        val target = JournalPlaybackRules.seek(
            requestedMs,
            duration,
        )
        runCatching { active.seekTo(target) }
        positionMs = target.toLong()
        val id = currentId ?: return
        rememberPlaybackPosition(id, target, duration)
        publishForegroundNotification()
        JournalPlaybackRemote.dispatchProgress(
            id,
            target,
            duration,
            speed,
        )
    }

    private fun applyPlaybackSpeed() {
        val active = player ?: return
        if (!isPlaying) return
        runCatching {
            active.playbackParams = active.playbackParams.setSpeed(speed)
        }
    }

    private fun startProgressUpdates() {
        handler.removeCallbacks(progressRunnable)
        handler.post(progressRunnable)
    }

    private fun currentPosition(): Long {
        val active = player
        val current = if (active != null && isPrepared) {
            runCatching { active.currentPosition }
                .getOrDefault(positionMs.toInt())
                .coerceAtLeast(0)
                .toLong()
        } else {
            positionMs.coerceAtLeast(0L)
        }
        return if (durationMs > 0L) {
            current.coerceAtMost(durationMs)
        } else {
            current
        }
    }

    private fun durationForRules(): Int =
        durationMs.coerceAtLeast(0L).toInt()

    private fun savedPlaybackPosition(
        id: String,
        durationMs: Int,
    ): Int {
        val saved = playbackPreferences.getInt(
            "position:$id",
            0,
        )
        return JournalPlaybackRules.resumePosition(
            saved,
            durationMs,
        )
    }

    private fun rememberPlaybackPosition(
        id: String,
        positionMs: Int,
        durationMs: Int,
        completed: Boolean = false,
    ) {
        val value = if (completed) {
            0
        } else {
            JournalPlaybackRules.seek(positionMs, durationMs)
        }
        playbackPreferences.edit()
            .putInt("position:$id", value)
            .apply()
    }

    private fun allowedAudioFile(path: String): File? {
        if (path.isBlank()) return null
        val file = runCatching { File(path).canonicalFile }.getOrNull()
            ?: return null
        if (!file.isFile || file.length() <= 0L) return null
        val roots = listOf(
            File(cacheDir, "journal-drafts"),
            File(filesDir, "journal-audio"),
            File(filesDir, "journal-media"),
            File(filesDir, "journal-media-objects"),
            File(filesDir, "journal-outbox"),
        ).mapNotNull {
            runCatching { it.canonicalFile }.getOrNull()
        }
        return file.takeIf {
            roots.any { root ->
                file.path.startsWith(root.path + File.separator)
            }
        }
    }

    private fun defaultTitle(file: File): String =
        if (file.name.startsWith("voice-")) {
            "Voice"
        } else {
            file.name.substringBeforeLast('.').ifBlank { "Voice" }
        }

    private fun publishForegroundNotification() {
        updateSession()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateSession() {
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(
                    MediaMetadata.METADATA_KEY_ARTIST,
                    "Voice · ${speedLabel(speed)}",
                )
                .putLong(
                    MediaMetadata.METADATA_KEY_DURATION,
                    durationMs,
                )
                .build(),
        )
        val playbackState = when {
            !isPrepared -> PlaybackState.STATE_BUFFERING
            isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_FAST_FORWARD or
                        PlaybackState.ACTION_REWIND or
                        PlaybackState.ACTION_STOP,
                )
                .setState(
                    playbackState,
                    positionMs,
                    if (speed > 0f) speed else 1.0f,
                )
                .build(),
        )
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, JournalMainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        val rewind = controlAction(
            CONTROL_REWIND,
            1,
            android.R.drawable.ic_media_rew,
            "Back 10 seconds",
        )
        val toggle = controlAction(
            if (isPlaying) CONTROL_PAUSE else CONTROL_RESUME,
            2,
            if (isPlaying) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            },
            if (isPlaying) "Pause" else "Resume",
        )
        val forward = controlAction(
            CONTROL_FORWARD,
            3,
            android.R.drawable.ic_media_ff,
            "Forward 10 seconds",
        )
        val stop = controlAction(
            CONTROL_STOP,
            4,
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
        )
        val detail = if (!isPrepared) {
            "Preparing voice…"
        } else {
            "${formatTime(positionMs)} / " +
                "${formatTime(durationMs)} · ${speedLabel(speed)}"
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_xiaoying_logo)
            .setContentTitle(title)
            .setContentText(detail)
            .setContentIntent(openApp)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying || !isPrepared)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(rewind)
            .addAction(toggle)
            .addAction(forward)
            .addAction(stop)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun controlAction(
        control: String,
        requestCode: Int,
        icon: Int,
        label: String,
    ): Notification.Action {
        val intent = Intent(
            this,
            JournalPlaybackService::class.java,
        ).apply {
            action = ACTION_CONTROL
            putExtra(EXTRA_CONTROL, control)
        }
        val pending = PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(
            icon,
            label,
            pending,
        ).build()
    }

    private fun failPlayback(id: String, message: String) {
        isPlaying = false
        isPrepared = false
        handler.removeCallbacks(progressRunnable)
        releasePlayer()
        currentId = null
        if (id.isNotBlank()) {
            JournalPlaybackRemote.dispatchState(
                id,
                "error",
                message,
            )
        }
        stopForegroundCompat()
        stopSelf()
    }

    private fun terminateService() {
        releasePlayer()
        currentId = null
        stopForegroundCompat()
        stopSelf()
    }

    private fun releasePlayer() {
        handler.removeCallbacks(progressRunnable)
        val active = player
        player = null
        isPlaying = false
        isPrepared = false
        if (active != null) {
            runCatching { active.reset() }
            runCatching { active.release() }
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        val activeId = currentId
        JournalPlaybackRemote.unregisterService(this)
        releasePlayer()
        currentId = null
        if (activeId != null) {
            JournalPlaybackRemote.dispatchState(activeId, "stopped")
        }
        runCatching { session.isActive = false }
        runCatching { session.release() }
        stopForegroundCompat()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "journal-voice-playback"
        private const val NOTIFICATION_ID = 7605
        private const val ACTION_PLAY =
            "com.xiaoying.journal.PLAYBACK_PLAY"
        private const val ACTION_CONTROL =
            "com.xiaoying.journal.PLAYBACK_CONTROL"
        private const val EXTRA_ID = "id"
        private const val EXTRA_PATH = "path"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_START_POSITION = "startPosition"
        private const val EXTRA_RESTORE_SAVED = "restoreSaved"
        private const val EXTRA_SPEED = "speed"
        private const val EXTRA_CONTROL = "control"
        private const val CONTROL_PAUSE = "pause"
        private const val CONTROL_RESUME = "resume"
        private const val CONTROL_REWIND = "rewind"
        private const val CONTROL_FORWARD = "forward"
        private const val CONTROL_STOP = "stop"

        internal fun start(
            context: Context,
            id: String,
            path: String,
            title: String,
            startPositionMs: Int,
            restoreSavedPosition: Boolean,
        ) {
            val intent = Intent(
                context,
                JournalPlaybackService::class.java,
            ).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_PATH, path)
                putExtra(EXTRA_TITLE, title)
                putExtra(
                    EXTRA_START_POSITION,
                    startPositionMs.coerceAtLeast(0),
                )
                putExtra(
                    EXTRA_RESTORE_SAVED,
                    restoreSavedPosition,
                )
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                JournalPlaybackRemote.dispatchState(
                    id,
                    "error",
                    "Background voice playback could not start.",
                )
            }
        }

        private fun formatTime(milliseconds: Long): String {
            val totalSeconds = (
                milliseconds.coerceAtLeast(0L) / 1_000L
                )
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return "%d:%02d".format(minutes, seconds)
        }

        private fun speedLabel(speed: Float): String =
            if (speed == 1.0f) {
                "1×"
            } else {
                "${speed}×"
            }
    }
}
