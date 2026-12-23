package com.xiaoying.journal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

data class YingVoiceAudioDiagnostics(
    val aecAvailable: Boolean,
    val aecRequested: Boolean,
    val aecEnabled: Boolean,
    val noiseSuppressorEnabled: Boolean,
    val gainControlEnabled: Boolean,
    val source: String,
)

class YingVoiceAudioEngine(
    private val context: Context,
    private val listener: Listener,
) {
    interface Listener {
        fun onPcm16k(pcm: ByteArray, rms: Float)
        fun onPlaybackStarted()
        fun onPlaybackDrained()
        fun onAudioFocusLost()
        fun onError(message: String)
    }

    private val lock = Any()
    private val playbackBuffer = YingPcmPlayoutBuffer(24_000)
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var capturing = false
    @Volatile
    private var playbackActive = false
    @Volatile
    private var playbackEnding = false
    @Volatile
    private var playbackStop = false
    @Volatile
    private var playedBytes = 0

    private var recorder: AudioRecord? = null
    private var captureThread: Thread? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var gainControl: AutomaticGainControl? = null
    private var track: AudioTrack? = null
    private var writerThread: Thread? = null
    private var focusRequest: AudioFocusRequest? = null
    private var previousAudioMode: Int? = null
    private var previousCommunicationDevice: AudioDeviceInfo? = null
    private var modernSpeakerSelected = false
    private var previousSpeakerphoneOn = false
    private var previousVoiceCallVolume: Int? = null

    var diagnostics: YingVoiceAudioDiagnostics? = null
        private set

    fun startSession(): Boolean {
        enableDuplexRoute()
        if (!requestAudioFocus()) {
            restoreAudioRoute()
            listener.onError("Audio focus is unavailable")
            return false
        }
        if (!startCapture()) {
            abandonAudioFocus()
            restoreAudioRoute()
            return false
        }
        synchronized(lock) {
            playbackStop = false
            playbackEnding = false
            playbackBuffer.flush()
        }
        return true
    }

    fun stopSession() {
        stopCapture()
        synchronized(lock) {
            playbackStop = true
            playbackEnding = false
            playbackBuffer.flush()
            val currentTrack = track
            playbackActive = false
            if (currentTrack != null) {
                runCatching { currentTrack.pause() }
                runCatching { currentTrack.flush() }
            }
        }
        val writer = writerThread
        if (writer != null && writer !== Thread.currentThread()) {
            runCatching { writer.join(500) }
        }
        writerThread = null
        releaseTrack()
        abandonAudioFocus()
        restoreAudioRoute()
    }

    @Suppress("DEPRECATION")
    private fun enableDuplexRoute() {
        if (previousAudioMode == null) {
            previousAudioMode = audioManager.mode
            previousSpeakerphoneOn = audioManager.isSpeakerphoneOn
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                previousCommunicationDevice =
                    audioManager.communicationDevice
            }
        }
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        modernSpeakerSelected =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = audioManager
                    .availableCommunicationDevices
                    .firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                speaker != null && runCatching {
                    audioManager.setCommunicationDevice(speaker)
                }.getOrDefault(false)
            } else {
                false
            }
        if (!modernSpeakerSelected) {
            runCatching {
                audioManager.isSpeakerphoneOn = true
            }
        }
        if (previousVoiceCallVolume == null) {
            val stream = AudioManager.STREAM_VOICE_CALL
            val current = audioManager.getStreamVolume(stream)
            val target = (
                audioManager.getStreamMaxVolume(stream) * 3 + 3
                ) / 4
            if (current < target) {
                runCatching {
                    audioManager.setStreamVolume(stream, target, 0)
                }.onSuccess {
                    previousVoiceCallVolume = current
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioRoute() {
        val mode = previousAudioMode ?: return
        previousAudioMode = null
        val previousDevice = previousCommunicationDevice
        val restoreModern =
            modernSpeakerSelected &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        modernSpeakerSelected = false
        previousCommunicationDevice = null
        if (restoreModern) {
            runCatching {
                audioManager.clearCommunicationDevice()
                if (previousDevice != null) {
                    audioManager.setCommunicationDevice(previousDevice)
                }
            }
        }
        runCatching { audioManager.mode = mode }
        runCatching {
            audioManager.isSpeakerphoneOn = previousSpeakerphoneOn
        }
        val previousVolume = previousVoiceCallVolume
        previousVoiceCallVolume = null
        if (previousVolume != null) {
            runCatching {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_VOICE_CALL,
                    previousVolume,
                    0,
                )
            }
        }
    }

    private fun startCapture(): Boolean {
        if (capturing) return true
        if (
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            listener.onError("Microphone permission is required")
            return false
        }
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
        )
        var chosenSource = sources.first()
        var record: AudioRecord? = null
        for (source in sources) {
            chosenSource = source
            record = createRecorder(source)
            if (record != null) break
        }
        val activeRecord = record
        if (activeRecord == null) {
            listener.onError("Microphone initialization failed")
            return false
        }
        val sessionId = activeRecord.audioSessionId
        val aecAvailable = AcousticEchoCanceler.isAvailable()
        echoCanceler = if (aecAvailable) {
            AcousticEchoCanceler.create(sessionId)
        } else {
            null
        }
        echoCanceler?.enabled = aecAvailable
        noiseSuppressor = if (NoiseSuppressor.isAvailable()) {
            NoiseSuppressor.create(sessionId)
        } else {
            null
        }
        noiseSuppressor?.enabled = NoiseSuppressor.isAvailable()
        gainControl = if (AutomaticGainControl.isAvailable()) {
            AutomaticGainControl.create(sessionId)
        } else {
            null
        }
        gainControl?.enabled = AutomaticGainControl.isAvailable()
        diagnostics = YingVoiceAudioDiagnostics(
            aecAvailable = aecAvailable,
            aecRequested = true,
            aecEnabled = echoCanceler?.enabled == true,
            noiseSuppressorEnabled = noiseSuppressor?.enabled == true,
            gainControlEnabled = gainControl?.enabled == true,
            source = if (
                chosenSource == MediaRecorder.AudioSource.VOICE_COMMUNICATION
            ) {
                "voice_communication"
            } else {
                "voice_recognition"
            },
        )
        capturing = true
        recorder = activeRecord
        val started = runCatching {
            activeRecord.startRecording()
            activeRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING
        }.getOrDefault(false)
        if (!started) {
            capturing = false
            recorder = null
            runCatching { activeRecord.stop() }
            runCatching { activeRecord.release() }
            runCatching { echoCanceler?.release() }
            runCatching { noiseSuppressor?.release() }
            runCatching { gainControl?.release() }
            echoCanceler = null
            noiseSuppressor = null
            gainControl = null
            listener.onError("Microphone could not start")
            return false
        }
        captureThread = Thread(
            { captureLoop(activeRecord) },
            "ying-voice-capture",
        ).also { it.start() }
        return true
    }

    private fun createRecorder(source: Int): AudioRecord? {
        if (
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            16_000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return null
        val record = runCatching {
            AudioRecord(
                source,
                16_000,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer * 2, 1280),
            )
        }.getOrNull() ?: return null
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        return record
    }

    private fun captureLoop(record: AudioRecord) {
        val pending = ByteArrayOutputStream()
        val readBuffer = ByteArray(1280)
        try {
            while (capturing) {
                val count = record.read(
                    readBuffer,
                    0,
                    readBuffer.size,
                    AudioRecord.READ_BLOCKING,
                )
                if (count <= 0) continue
                pending.write(readBuffer, 0, count)
                val data = pending.toByteArray()
                var offset = 0
                while (offset + 640 <= data.size) {
                    val chunk = data.copyOfRange(offset, offset + 640)
                    listener.onPcm16k(chunk, rms16(chunk))
                    offset += 640
                }
                pending.reset()
                if (offset < data.size) {
                    pending.write(data, offset, data.size - offset)
                }
            }
        } catch (error: Throwable) {
            if (capturing) {
                listener.onError(
                    error.message?.take(180)
                        ?: "Microphone capture failed",
                )
            }
        }
    }

    fun stopCapture() {
        if (!capturing && recorder == null) return
        capturing = false
        val current = recorder
        recorder = null
        runCatching { current?.stop() }
        runCatching { current?.release() }
        runCatching { echoCanceler?.release() }
        runCatching { noiseSuppressor?.release() }
        runCatching { gainControl?.release() }
        echoCanceler = null
        noiseSuppressor = null
        gainControl = null
        val capture = captureThread
        captureThread = null
        if (capture != null && capture !== Thread.currentThread()) {
            runCatching { capture.join(500) }
        }
    }

    fun enqueuePcm24k(pcm: ByteArray) {
        if (pcm.isEmpty()) return
        val leveled = YingVoicePlaybackLevel.amplifyPcm16(pcm)
        synchronized(lock) {
            if (playbackStop) return
            playbackBuffer.enqueue(leveled)
            ensureWriterLocked()
        }
    }

    private fun ensureWriterLocked() {
        if (writerThread?.isAlive == true) return
        val current = track ?: createTrack().also { track = it }
        if (current.state != AudioTrack.STATE_INITIALIZED) {
            listener.onError("Audio playback initialization failed")
            return
        }
        playbackEnding = false
        writerThread = Thread(
            { playbackLoop(current) },
            "ying-voice-playback",
        ).also { it.start() }
    }

    private fun createTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            24_000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(3840)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(24_000)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBuffer, 9600))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun playbackLoop(activeTrack: AudioTrack) {
        while (true) {
            var chunk: ByteArray? = null
            var shouldDrain = false
            var playbackStarted = false
            synchronized(lock) {
                if (playbackStop) return
                val readyToPlay =
                    playbackBuffer.canStartPlayback() ||
                        (
                            playbackEnding &&
                                playbackBuffer.bufferedBytes > 0
                            )
                if (!playbackActive && readyToPlay) {
                    runCatching { activeTrack.play() }
                    playbackActive = true
                    playedBytes = 0
                    playbackStarted = true
                }
                if (playbackActive) {
                    chunk = playbackBuffer.take(960)
                    if (
                        chunk.isEmpty() &&
                        playbackEnding
                    ) {
                        shouldDrain = true
                    }
                }
            }
            if (playbackStarted) listener.onPlaybackStarted()
            val data = chunk
            if (data != null && data.isNotEmpty()) {
                val written = runCatching {
                    activeTrack.write(
                        data,
                        0,
                        data.size,
                        AudioTrack.WRITE_BLOCKING,
                    )
                }.getOrDefault(-1)
                if (written < 0) {
                    if (!playbackStop) {
                        synchronized(lock) {
                            playbackActive = false
                            playbackEnding = false
                            playbackBuffer.flush()
                        }
                        listener.onError("Audio playback failed")
                    }
                    return
                }
                if (written > 0) playedBytes += written
                continue
            }
            if (shouldDrain) {
                synchronized(lock) {
                    if (playbackBuffer.bufferedBytes == 0) {
                        runCatching { activeTrack.pause() }
                        runCatching { activeTrack.flush() }
                        playbackActive = false
                        playbackEnding = false
                    }
                }
                listener.onPlaybackDrained()
                continue
            }
            runCatching { Thread.sleep(5) }
        }
    }

    fun finishPlayback() {
        synchronized(lock) {
            playbackEnding = true
        }
    }

    fun flushPlayback() {
        synchronized(lock) {
            playbackBuffer.flush()
            playbackEnding = false
            playedBytes = 0
            if (playbackActive) {
                runCatching { track?.pause() }
                runCatching { track?.flush() }
                playbackActive = false
            }
        }
    }

    fun playedMs(): Int =
        (playedBytes.coerceAtLeast(0) / 48)

    private fun releaseTrack() {
        val current = track
        track = null
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (focusRequest != null) return true
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
        )
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { change ->
                if (
                    change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    listener.onAudioFocusLost()
                }
            }
            .build()
        val result = audioManager.requestAudioFocus(request)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            return false
        }
        focusRequest = request
        return true
    }

    private fun abandonAudioFocus() {
        val request = focusRequest ?: return
        focusRequest = null
        runCatching { audioManager.abandonAudioFocusRequest(request) }
    }

    private fun rms16(pcm: ByteArray): Float {
        if (pcm.isEmpty()) return 0f
        var sum = 0.0
        var samples = 0
        var index = 0
        while (index + 1 < pcm.size) {
            val low = pcm[index].toInt() and 0xff
            val high = pcm[index + 1].toInt()
            val sample = (high shl 8) or low
            sum += sample.toDouble() * sample.toDouble()
            samples += 1
            index += 2
        }
        if (samples == 0) return 0f
        return (sqrt(sum / samples) / 32768.0).toFloat()
    }
}
