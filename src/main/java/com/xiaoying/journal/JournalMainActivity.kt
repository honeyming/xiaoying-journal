package com.xiaoying.journal

import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.SearchManager
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.inputmethod.InputMethodManager
import android.view.View
import android.view.ViewGroup
import android.os.Build
import android.os.BatteryManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.exifinterface.media.ExifInterface
import androidx.fragment.app.FragmentActivity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

class JournalMainActivity : FragmentActivity() {
    private lateinit var webView: WebView
    private lateinit var contentRoot: android.widget.FrameLayout
    private lateinit var privacyCover: android.view.View
    private lateinit var outbox: JournalOutbox
    private lateinit var mediaCache: JournalMediaCache
    private lateinit var peerPairingCoordinator: JournalPeerPairingCoordinator
    private lateinit var localMetadataStore: JournalLocalEntryMetadataStore
    private lateinit var voiceTranscriptStore: JournalVoiceTranscriptStore
    private lateinit var localRouteStore: JournalLocalRouteStore
    private lateinit var searchIndexStore: JournalSearchIndexStore
    private lateinit var versionStore: JournalVersionStore
    private lateinit var manualTaskStore: JournalManualTaskStore
    private lateinit var postMetadataStore: JournalPostMetadataStore
    private lateinit var calendarEventStore: JournalCalendarEventStore
    private lateinit var moodCheckinStore: JournalMoodCheckinStore
    private lateinit var editorDraftStore: JournalEditorDraftStore
    private lateinit var widgetSnapshotStore: JournalWidgetSnapshotStore
    private lateinit var appearanceStore: JournalAppearanceStore
    private lateinit var appLockStore: JournalAppLockStore
    private lateinit var captureInbox: JournalCaptureInbox
    private lateinit var mcpAccessStore: JournalMcpAccessStore
    private lateinit var agentDraftStore: JournalAgentDraftStore
    private lateinit var aiConversationStore: JournalAiConversationStore
    private lateinit var customCssStore: JournalCustomCssStore
    private lateinit var writingPromptStore: JournalWritingPromptStore
    private lateinit var yingSessionStore: YingSessionStore
    private lateinit var yingMemoryReviewService: YingMemoryReviewService
    private lateinit var yingCoordinator: YingCoordinator
    private lateinit var yingWorkspaceStore: YingWorkspaceStore
    private lateinit var yingWorkspaceTools: YingWorkspaceTools
    private lateinit var yingDocumentExtractor: YingDocumentExtractor
    private lateinit var yingDocumentTools: YingDocumentTools
    private lateinit var yingMutationUndoService: YingMutationUndoService
    private lateinit var yingTaskCalendarMutations: YingTaskCalendarMutations
    private lateinit var yingTelegramControlHandler: YingTelegramControlHandler
    private lateinit var yingWebTools: YingWebTools
    private lateinit var yingSkillStore: YingSkillStore
    private lateinit var yingKnowledgeStore: YingKnowledgeStore
    private lateinit var yingPersonalContextStore: YingPersonalContextStore
    private lateinit var yingMcpStore: YingMcpStore
    private lateinit var yingMcpClient: YingMcpClient
    private lateinit var yingMcpOAuthManager: YingMcpOAuthManager
    private lateinit var yingImaCredentials: YingImaCredentialStore
    private lateinit var yingImaClient: YingImaClient
    private lateinit var yingTavilyCredentials: YingTavilyCredentialStore
    private lateinit var yingTavilyClient: YingTavilyClient
    private lateinit var yingSearchProviderKeys: YingSearchProviderKeyStore
    private lateinit var yingExaClient: YingExaSearchClient
    private lateinit var yingParallelClient: YingParallelSearchClient
    private lateinit var yingSearchRouter: YingRoutedSearchProvider
    private lateinit var yingTelegramCredentials: YingTelegramCredentialStore
    private lateinit var yingTelegramClient: YingTelegramClient
    private lateinit var yingTelegramDelegations:
        YingTelegramDelegationStore
    private lateinit var yingAgentWorkerStatuses:
        YingAgentWorkerStatusStore
    private lateinit var yingWorkflows: YingWorkflowStore
    private lateinit var yingTelegramTools: YingTelegramTools
    private lateinit var yingTelegramState: YingTelegramStateStore
    private val yingSkillSourceInstaller = YingSkillSourceInstaller()
    private lateinit var yingExtensionTools: YingExtensionTools
    private lateinit var yingBackgroundTaskStore: YingBackgroundTaskStore
    private val weatherClient = JournalWeatherClient()
    private val styleCaptureClient = JournalStyleCapture()
    private lateinit var dictionaryLookup: JournalDictionaryLookup
    private lateinit var referenceLookup: JournalReferenceLookup
    private val styleReferenceExtractor = YingStyleReferenceExtractor()
    private val captureArticleExtractor = JournalCaptureArticleExtractor()
    private val captureImageArchiver by lazy {
        JournalCaptureImageArchiver(
            root = File(filesDir, "journal-captures"),
            transport = JournalCaptureImageArchiver.okHttpTransport(),
        )
    }
    private val geminiNanoProvider = GeminiNanoProvider()
    private val yingModelHealthChecker = YingModelHealthChecker()
    private val searchTextExtractor = JournalSearchTextExtractor()
    private val searchIndexing = AtomicBoolean(false)
    private val mediaReconciliationInFlight = AtomicBoolean(false)
    private val legacyDraftRecoveryStarted = AtomicBoolean(false)
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val attachmentExecutor = Executors.newFixedThreadPool(2)
    private val viewerExecutor = Executors.newSingleThreadExecutor()
    private val attachmentFlights =
        JournalSingleFlight<String, Pair<File, String>>()
    private val timelineExecutor = Executors.newSingleThreadExecutor()
    private val backupExecutor = Executors.newSingleThreadExecutor()
    private val restoreJob = JournalRestoreJob()
    private val portableImportRunning = AtomicBoolean(false)
    private val reviewExecutor = Executors.newSingleThreadExecutor()
    private val referenceExecutor = Executors.newSingleThreadExecutor()
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val modelHealthExecutor = Executors.newFixedThreadPool(2)
    private val yingExecutor = Executors.newSingleThreadExecutor()
    private val yingToolExecutor = Executors.newFixedThreadPool(4)
    private val mediaExecutor = Executors.newFixedThreadPool(2)
    private val timelineLatencyFileLock = Any()
    private val timelineScheduler = JournalTimelineScheduler(
        localExecutor = timelineExecutor,
        remoteExecutor = ioExecutor,
        mediaExecutor = mediaExecutor,
        onMetrics = ::storeTimelineLatencyMetrics,
    )
    private val mapExecutor = Executors.newSingleThreadExecutor()
    private val albumExecutor = Executors.newSingleThreadExecutor()
    private val captureExecutor = Executors.newSingleThreadExecutor()
    private val peerPairingExecutor = Executors.newSingleThreadExecutor()
    private val desktopPairingExecutor = Executors.newSingleThreadExecutor()
    private val semanticExecutor = Executors.newSingleThreadExecutor()
    private val mapHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val safetyBackupLock = Any()
    private var safetyBackupRunning = false
    private var safetyBackupPending = false
    private val draftFiles = mutableListOf<OutboxFile>()
    private val yingAttachmentFiles = mutableListOf<OutboxFile>()
    private val draftLock = Any()
    private var pageReady = false
    private var pendingDesktopPairingInvite = ""
    @Volatile private var activityResumed = false
    private var appLockUnlocked = false
    private var appLockBackgroundedAt = 0L
    private var appLockDigits = ""
    private var appLockOverlay: android.widget.FrameLayout? = null
    private var appLockDots: android.widget.TextView? = null
    private var appLockMessage: android.widget.TextView? = null
    private var appLockKeypad: android.widget.GridLayout? = null
    private var safeTopPx = 0
    private var safeBottomPx = 0
    private var keyboardBottomPx = 0
    private var pendingQuickCommand: String? = null
    private var pendingCameraFile: File? = null
    private var pendingFilesForYing = false
    private var pendingCameraForYing = false
    private var yingVoiceActive = false
    private var pendingCurrentPlaceRequestId = ""
    private var currentPlaceLookupTicket = 0
    private val currentPlaceSignals = mutableListOf<CancellationSignal>()
    private var currentPlaceFusedCancellation: CancellationTokenSource? = null
    private var pendingGpxEntryId = ""
    private var pendingGpxRequestId = ""
    private var pendingStyleSheetRequestId = ""
    private var pendingMindMapImportRequestId = ""
    private var pendingStyleReferenceName = ""
    private var pendingStyleReferenceScope = "template"
    private var pendingStyleReferenceRequestId = ""
    private var pendingRepairReattachEntryId = ""
    private var pendingRepairReattachPath = ""
    private var pendingYingWorkspacePath = ""
    private var pendingPortableExportOptions: JournalPortableExportOptions? = null
    private var pendingPortableImportRequestId = ""
    private var pendingPortableImportArchive: File? = null
    private var pendingPortableImportScan: JournalPortableArchiveScan? = null
    private val semanticStatusListener: (JSONObject) -> Unit = { payload ->
        emit("onSemanticRagStatus", payload)
    }
    @Volatile private var backendOnline: Boolean? = null
    @Volatile private var remoteTimelineRetryAfterMs = 0L
    @Volatile private var remoteTimelineBackoffMs = 0L
    @Volatile private var weatherRefreshInFlight = false
    private val timelineLoadLock = Any()
    private var timelineLoadInFlight = false
    private var timelineReloadPending = false
    private val timelineLocalCallbacks = mutableListOf<() -> Unit>()
    private val stateDeliveryLock = Any()
    private var stateDeliveryInFlight = false
    private var stateDeliveryPending = false
    private val releaseUpdateLock = Any()
    private var releaseUpdateDownloadInFlight = false
    @Volatile private var verifiedReleaseUpdatePath = ""
    @Volatile private var verifiedReleaseUpdateRequestId = ""
    private var liveClient: JournalLiveClient? = null
    private var playingAttachmentId: String? = null
    private val speechModelManager by lazy {
        JournalSpeechModelManager(applicationContext) { payload ->
            mainHandler.post {
                emit("onSpeechModelState", payload)
            }
        }
    }
    private val playbackRemoteListener =
        object : JournalPlaybackRemote.Listener {
            override fun onPlaybackState(
                id: String,
                state: String,
                message: String?,
            ) {
                mainHandler.post {
                    if (
                        state == "loading" ||
                        state == "playing" ||
                        state == "paused"
                    ) {
                        playingAttachmentId = id
                    } else if (
                        state == "completed" ||
                        state == "stopped" ||
                        state == "error"
                    ) {
                        if (playingAttachmentId == id) {
                            playingAttachmentId = null
                        }
                    }
                    emitPlaybackState(id, state, message)
                }
            }

            override fun onPlaybackProgress(
                id: String,
                positionMs: Int,
                durationMs: Int,
                speed: Float,
            ) {
                mainHandler.post {
                    if (playingAttachmentId == null) {
                        playingAttachmentId = id
                    }
                    emitPlaybackProgress(
                        id,
                        positionMs,
                        durationMs,
                        speed,
                    )
                }
            }
        }
    private var reviewSpeech: TextToSpeech? = null
    private var reviewSpeechReady = false
    private var pendingReviewSpeech: String? = null
    private var activeReviewUtteranceId = ""
    private var reviewAudioPlayer: MediaPlayer? = null
    private var reviewSpeechGeneration = 0
    private var yingBackupSpeech: TextToSpeech? = null
    private var yingBackupSpeechReady = false
    private var pendingYingBackupSpeech = ""
    private var activeYingBackupUtteranceId = ""
    private var yingBackupTtsGeneration = 0L
    private var yingBackupQwenTts: YingQwenBackupTtsClient? = null
    private var yingBackupQwenPlayer: MediaPlayer? = null
    private var yingBackupQwenFile: File? = null
    private var yingBackupFallbackScript = ""
    private var videoCustomView: android.view.View? = null
    private var videoCustomViewCallback:
        WebChromeClient.CustomViewCallback? = null
    private var suppressBackUntil = 0L
    private val phoneEntryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!pageReady) return
            loadTimeline()
            deliverState()
        }
    }

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile private var recording = false
    @Volatile private var recordingPaused = false
    @Volatile private var voiceStopRequested = false
    @Volatile private var voiceTailDeadlineMs = 0L
    @Volatile private var voiceLastAudibleAtMs = 0L
    @Volatile private var pendingStandardVoiceCapture = false
    private val voiceRecorderPolicy = JournalVoiceRecorderPolicy()
    private var voiceRecorderFocusRequest: AudioFocusRequest? = null
    private var voiceRecorderGuardActive = false
    private var voiceRecorderNoisyRegistered = false
    private var lastVoiceLevelEventAt = 0L
    @Volatile private var editorVoiceCaptureActive = false
    @Volatile private var commandDictation = false
    @Volatile private var commandTranscriptionGeneration = 0
    @Volatile private var commandTranscriptionFile: File? = null
    private val recordedPcm = ByteArrayOutputStream()
    private val liveCaptionQueue = ArrayBlockingQueue<ByteArray>(32)
    private var liveCaptionThread: Thread? = null
    @Volatile private var liveCaptionEnabled = false
    @Volatile private var liveCaptionGeneration = 0
    private var yingVoiceSessionClient: YingVoiceClient? = null
    private var yingVoiceAudioEngine: YingVoiceAudioEngine? = null
    private val yingVoiceSessionController = YingVoiceSessionController()
    private val yingVoiceBargeInDetector = YingVoiceBargeInDetector()
    private val yingVoiceBargeInLock = Any()
    private val yingVoicePrerollLock = Any()
    private val yingVoicePreroll = YingPcmPrerollBuffer(maxChunks = 150)
    private val yingVoiceAssistantSpeaking = AtomicBoolean(false)
    private val yingVoiceInterruptInFlight = AtomicBoolean(false)
    private val yingVoiceAudioStarted = AtomicBoolean(false)
    private val yingVoicePlaybackActive = AtomicBoolean(false)
    @Volatile private var yingVoiceAecAvailable = false
    @Volatile private var yingVoicePlaybackPeakRms = 0f
    @Volatile private var yingVoiceSessionGeneration = 0L
    @Volatile private var yingVoiceSessionActive = false
    @Volatile private var yingVoiceDirectQwenActive = false
    @Volatile private var yingVoiceStartedAtElapsed = 0L
    @Volatile private var yingVoiceLastActivityAt = 0L
    private var pendingYingVoiceStart: PendingYingVoiceStart? = null
    private var yingVoiceWeatherCall: Call? = null
    private var yingVoiceWeatherRequestSeq = 0L
    private var yingVoiceWeatherRequestToken = 0L
    private var yingVoiceWeatherCache: JournalWeatherForecast? = null
    private var yingVoiceWeatherCacheAt = 0L
    private var yingVoiceWeatherCacheKey = ""
    private var yingVoiceStoredSessionId = ""
    private var yingVoiceStoredSurface = "global"
    private var yingVoicePendingRunId = ""
    private val yingVoiceIdleRunnable: Runnable = Runnable {
        val generation = yingVoiceSessionGeneration
        if (yingVoiceSessionController.state == YingVoiceState.Reconnecting) {
            mainHandler.postDelayed(yingVoiceIdleRunnable, 5_000L)
            return@Runnable
        }
        if (
            yingVoiceSessionActive &&
            generation == yingVoiceSessionGeneration &&
            SystemClock.elapsedRealtime() - yingVoiceLastActivityAt >=
            YING_VOICE_IDLE_TIMEOUT_MS
        ) {
            failYingVoiceSession(
                code = "idle_timeout",
                message = "Voice closed after a quiet pause.",
                retryable = true,
                generation = generation,
            )
        }
    }
    private val yingVoiceMaxSessionRunnable = Runnable {
        val generation = yingVoiceSessionGeneration
        if (
            yingVoiceSessionActive &&
            generation == yingVoiceSessionGeneration &&
            SystemClock.elapsedRealtime() - yingVoiceStartedAtElapsed >=
            YING_VOICE_MAX_SESSION_MS
        ) {
            failYingVoiceSession(
                code = "session_limit",
                message = "Voice session reached its time limit.",
                retryable = true,
                generation = generation,
            )
        }
    }

    private data class PendingYingVoiceStart(
        val surface: String,
        val context: String,
        val allowCloud: Boolean,
        val conversationId: String,
        val noteAiAllowed: Boolean,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JournalPlaybackRemote.attach(playbackRemoteListener)
        if (
            applicationInfo.flags and
            ApplicationInfo.FLAG_DEBUGGABLE != 0
        ) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        runCatching {
            JournalUpgradeGuard.prepareBeforeMigrations(
                applicationContext,
            )
        }.onFailure {
            Log.w(TAG, "Pre-upgrade checkpoint failed", it)
        }
        outbox = JournalOutbox(this)
        outbox.migratePersistentMedia()
        outbox.purgeEmptyLocalEntries()
        mediaCache = JournalMediaCache(this)
        localMetadataStore = JournalLocalEntryMetadataStore(
            File(filesDir, "journal-local-entry-metadata.json"),
        )
        voiceTranscriptStore = JournalVoiceTranscriptStore(
            File(filesDir, "journal-voice-transcripts.json"),
        )
        localRouteStore = JournalLocalRouteStore(
            File(filesDir, "journal-local-routes"),
        )
        searchIndexStore = JournalSearchIndexStore(
            File(filesDir, "journal-search-index.json"),
        )
        versionStore = JournalVersionStore(
            File(filesDir, "journal-entry-versions.json"),
        )
        manualTaskStore = JournalManualTaskStore(
            File(filesDir, "journal-manual-tasks.json"),
        )
        postMetadataStore = JournalPostMetadataStore(
            File(filesDir, "journal-post-metadata.json"),
        )
        calendarEventStore = JournalCalendarEventStore(
            File(filesDir, "journal-calendar-events.json"),
        )
        moodCheckinStore = JournalMoodCheckinStore(
            File(filesDir, "journal-mood-checkins.json"),
        )
        editorDraftStore = JournalEditorDraftStore(
            File(filesDir, "journal-editor-drafts.json"),
        )
        widgetSnapshotStore = JournalWidgetSnapshotStore(
            File(filesDir, "journal-widget-snapshot.json"),
        )
        appearanceStore = JournalAppearanceStore(
            File(filesDir, "journal-appearance.json"),
        )
        appLockStore = JournalAppLockStore(
            File(filesDir, "journal-app-lock.json"),
        )
        appLockUnlocked = !appLockStore.status().enabled
        captureInbox = JournalCaptureInbox(
            File(filesDir, "journal-capture-inbox.json"),
            File(filesDir, "journal-captures"),
        )
        mcpAccessStore = JournalMcpAccessStore(
            File(filesDir, "journal-mcp-access.json"),
        )
        agentDraftStore = JournalAgentDraftStore(
            File(filesDir, "journal-agent-drafts.json"),
        )
        aiConversationStore = JournalAiConversationStore(
            File(filesDir, "journal-ai-conversations.json"),
        )
        customCssStore = JournalCustomCssStore(
            File(filesDir, "journal-custom-theme.css"),
        )
        dictionaryLookup = JournalDictionaryLookup(
            assets,
            File(filesDir, "journal-local-dictionary.sqlite"),
        )
        referenceLookup = JournalReferenceLookup(
            File(filesDir, "journal-reference-cache.json"),
        )
        writingPromptStore = JournalWritingPromptStore(
            File(filesDir, "journal-writing-prompts.json"),
        )
        yingWorkspaceStore = YingWorkspaceStore(
            File(filesDir, "ying-runtime/workspace"),
        )
        yingWorkspaceTools = YingWorkspaceTools(yingWorkspaceStore)
        val pdfTextExtractor = AndroidPdfTextExtractor(this)
        yingDocumentExtractor = YingDocumentExtractor(
            pdfTextExtractor = pdfTextExtractor::extract,
        )
        yingDocumentTools = YingDocumentTools(
            yingWorkspaceStore,
            pdfWriter = { document ->
                yingPdfBytes(document, ::yingDocumentImage)
            },
            mutationTools = yingWorkspaceTools,
            extractor = yingDocumentExtractor,
            imageLoader = ::yingDocumentImage,
        )
        yingTavilyCredentials = YingTavilyCredentialStore(
            File(filesDir, "ying-runtime"),
            AndroidYingSecretCipher(),
        )
        yingTavilyClient = YingTavilyClient(yingTavilyCredentials)
        yingSearchProviderKeys = YingSearchProviderKeyStore(
            File(filesDir, "ying-runtime"),
            AndroidYingSecretCipher(),
        )
        yingExaClient = YingExaSearchClient(yingSearchProviderKeys)
        yingParallelClient = YingParallelSearchClient(
            yingSearchProviderKeys,
        )
        yingSearchRouter = YingRoutedSearchProvider(
            providers = linkedMapOf(
                "tavily" to yingTavilyClient,
                "exa" to yingExaClient,
                "parallel" to yingParallelClient,
            ),
            preferredProvider = yingSearchProviderKeys::preferred,
        )
        yingWebTools = YingWebTools(
            configuredProvider = yingSearchRouter,
        )
        yingTelegramCredentials = YingTelegramCredentialStore(
            File(filesDir, "ying-runtime"),
            AndroidYingSecretCipher(),
        )
        yingTelegramClient = YingTelegramClient(yingTelegramCredentials)
        val telegramRoot = File(filesDir, "ying-runtime/telegram")
        yingTelegramDelegations = YingTelegramDelegationStore(
            File(telegramRoot, "delegations.json"),
        )
        yingAgentWorkerStatuses = YingAgentWorkerStatusStore(
            File(telegramRoot, "workers.json"),
        )
        yingWorkflows = YingWorkflowStore(
            File(telegramRoot, "workflows.json"),
        )
        yingTelegramTools = YingTelegramTools(
            yingTelegramClient,
            yingTelegramDelegations,
            yingAgentWorkerStatuses,
            yingWorkflows,
            {
                val credentials = yingTelegramCredentials.load()
                if (credentials == null || credentials.chatId.isBlank()) {
                    null
                } else {
                    JSONObject().put(
                        "telegram",
                        JSONObject()
                            .put("chatId", credentials.chatId)
                            .put("isGroup", true)
                            .put("botUsername", credentials.botUsername)
                            .put("allowDelegation", true)
                            .put("taskQueue", true),
                    )
                }
            },
        )
        yingTelegramState = YingTelegramStateStore(
            File(telegramRoot, "state.json"),
        )
        yingSkillStore = YingSkillStore(
            File(filesDir, "ying-runtime"),
        )
        runCatching { syncInstalledBuiltinSkills() }
        PhoneSemanticRag.start(this, ::aiTimelinePayload)
        PhoneSemanticRag.subscribe(semanticStatusListener)
        yingKnowledgeStore = YingKnowledgeStore(
            File(filesDir, "ying-runtime"),
            encoderProvider = PhoneSemanticRag::textEncoder,
        )
        yingPersonalContextStore = YingPersonalContextStore(
            File(filesDir, "ying-runtime"),
            encoderProvider = PhoneSemanticRag::textEncoder,
        )
        yingMcpStore = YingMcpStore(
            File(filesDir, "ying-runtime"),
            AndroidYingSecretCipher(),
        )
        yingMcpOAuthManager = YingMcpOAuthManager(yingMcpStore)
        yingMcpClient = YingMcpClient(
            tokenResolver = { server, force ->
                yingMcpOAuthManager.ensureFreshToken(server, force)
            },
        )
        yingImaCredentials = YingImaCredentialStore(
            File(filesDir, "ying-runtime"),
            AndroidYingSecretCipher(),
        )
        yingImaClient = YingImaClient(yingImaCredentials)
        yingBackgroundTaskStore = YingBackgroundTaskStore(
            File(filesDir, "ying-runtime"),
        )
        yingSessionStore = YingSessionStore(outbox)
        yingMemoryReviewService = YingMemoryReviewService(
            personal = yingPersonalContextStore,
            runEvidence = yingSessionStore::runEvidence,
            journalEntry = ::findAiAllowedTimelineEntry,
        )
        yingExtensionTools = YingExtensionTools(
            skills = yingSkillStore,
            knowledge = yingKnowledgeStore,
            documentIngestor = YingDocumentIngestor(
                yingWorkspaceStore,
                yingKnowledgeStore,
                extractor = yingDocumentExtractor,
            ),
            personal = yingPersonalContextStore,
            mcpStore = yingMcpStore,
            mcpClient = yingMcpClient,
            skillSourceInstaller = yingSkillSourceInstaller,
            ima = yingImaClient,
            backgroundTasks = yingBackgroundTaskStore,
            memoryReview = yingMemoryReviewService::review,
        )
        yingTaskCalendarMutations = YingTaskCalendarMutations(
            yingSessionStore,
            calendarEventStore,
            manualTaskStore,
            onScheduleReminder = ::scheduleActionReminder,
            onCancelReminder = ::cancelActionReminder,
        )
        yingMutationUndoService = YingMutationUndoService(
            yingSessionStore,
            yingWorkspaceTools,
            yingExtensionTools,
            yingTaskCalendarMutations,
        )
        yingTelegramControlHandler = YingTelegramControlHandler(
            runStore = yingSessionStore,
            mutationUndoService = yingMutationUndoService,
            taskCalendarMutations = yingTaskCalendarMutations,
            onCalendarChanged = {
                mainHandler.post {
                    emitCalendarEvents("telegram-control")
                }
            },
            onTaskChanged = {
                mainHandler.post {
                    listJournalTasks("telegram-control")
                }
            },
        )
        yingCoordinator = YingCoordinator(
            sessionStore = yingSessionStore,
            contextAssembler = YingContextAssembler(
                timeline = ::localTimelinePayload,
                conversation = { sessionId ->
                    yingSessionStore.recentConversation(
                        sessionId,
                        YingConversationRollup.RECENT_TURNS,
                    )
                },
                summary = { sessionId ->
                    yingSessionStore.conversationSummary(sessionId)
                },
                semantic = PhoneSemanticRag,
            ),
            localSkillRunner = YingLocalSkillRunner(
                skills = yingSkillStore,
                timeline = ::aiTimelinePayload,
            ),
            readTools = YingLocalReadTools(
                timeline = ::aiTimelinePayload,
                entry = ::findAiAllowedTimelineEntry,
                tasks = manualTaskStore::tasks,
                calendarEvents = calendarEventStore::asJson,
                semantic = PhoneSemanticRag,
                conversationSearch = { query, limit ->
                    yingSessionStore.searchSessions(query, limit)
                },
            ),
            agentDraftStore = agentDraftStore,
            webTools = yingWebTools,
            workspaceTools = yingWorkspaceTools,
            documentTools = yingDocumentTools,
            skillStore = yingSkillStore,
            knowledgeStore = yingKnowledgeStore,
            extensionTools = yingExtensionTools,
            personalContextStore = yingPersonalContextStore,
            ima = yingImaClient,
            telegramTools = yingTelegramTools,
            styleReferenceCapture = ::captureYingStyleReference,
            settingsProvider = { JournalSettings.load(this) },
            executor = yingExecutor,
            toolScheduler = YingToolScheduler(yingToolExecutor),
            backgroundStore = yingBackgroundTaskStore,
            localModel = geminiNanoProvider,
            onRunStarted = {
                YingForegroundTaskService.start(this, "Ying is working")
            },
            onRunFinished = {
                YingForegroundTaskService.stop(this)
            },
            eventSink = { requestId, payload ->
                mainHandler.post {
                    emit(
                        "onYingEvent",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("payload", payload),
                    )
                    YingTelegramRuntime.dispatch(requestId, payload)
                }
            },
            localAsk = { prompt ->
                JournalLocalMemory.ask(
                    aiTimelinePayload(),
                    prompt,
                    semantic = PhoneSemanticRag,
                )
            },
        )
        YingTelegramRuntime.attach { requestJson, requestId ->
            yingCoordinator.start(
                prepareYingRequest(requestJson),
                requestId,
            )
        }
        YingTelegramRuntime.attachControl(
            yingTelegramControlHandler::handle,
        )
        YingTelegramRuntime.attachCanceller(
            yingCoordinator::cancel,
        )
        privacyCover = buildPrivacyCover()
        peerPairingCoordinator = JournalPeerPairingCoordinator(
            context = this,
            canUsePairing = { activityResumed },
            onStateChanged = { payload ->
                emit("onPeerPairingState", payload)
            },
            onError = { message ->
                emit(
                    "onPeerPairingError",
                    JSONObject().put("error", message),
                )
            },
            localRecordsProvider = {
                JournalPeerRecordBuilder.fromTimeline(
                    localTimelinePayload(),
                )
            },
            localMediaProvider = { record ->
                if (record.entityType != JournalPeerSyncKeys.ATTACHMENT) {
                    null
                } else {
                    val id = record.payload.optString("id").trim()
                    val path = record.payload.optString("local_path")
                        .ifBlank {
                            record.payload.optString("cached_path")
                        }
                    val file = File(path).takeIf {
                        it.isFile && it.length() > 0L
                    } ?: mediaCache.find(id)
                    file?.let {
                        JournalPeerMediaSource(
                            attachmentId = id,
                            fileName = record.payload.optString("file_name")
                                .ifBlank { it.name },
                            mimeType = record.payload.optString("mime_type")
                                .ifBlank { "application/octet-stream" },
                            sha256 = record.payload.optString(
                                "content_sha256",
                            ),
                            file = it,
                        )
                    }
                }
            },
            commitSyncResult = { _, result, stagedMedia ->
                val deletedClientIds = result.mergedRecords
                    .filter(JournalPeerRecord::isDeleted)
                    .map {
                        it.payload.optString("client_entry_id")
                    }
                    .filter(String::isNotBlank)
                    .toSet()
                val stagedById = stagedMedia.associateBy {
                    it.attachmentId
                }
                val stagedProjection = stagedById.mapValues {
                    (_, staged) -> JournalPeerLocalMedia(
                        attachmentId = staged.attachmentId,
                        cachedPath = staged.file.absolutePath,
                        displayPath = staged.file.absolutePath,
                        thumbnailPath = staged.file.absolutePath,
                        sha256 = staged.sha256,
                        byteSize = staged.byteSize,
                    )
                }
                val stagedItems = JournalPeerSyncProjection
                    .timelinePayload(
                        result.mergedRecords,
                        stagedProjection,
                    )
                    .optJSONArray("items")
                    ?: JSONArray()
                outbox.applyPeerSyncTimeline(
                    incomingItems = stagedItems,
                    deletedClientIds = deletedClientIds,
                )
                try {
                    val mediaById =
                        linkedMapOf<String, JournalPeerLocalMedia>()
                    stagedMedia.forEach { staged ->
                        val target = checkNotNull(
                            mediaCache.store(
                                attachmentId = staged.attachmentId,
                                source = staged.file,
                                fileName = staged.fileName,
                                mimeType = staged.mimeType,
                            ),
                        ) {
                            "Could not commit peer media."
                        }
                        val metadata = mediaCache.metadata(
                            staged.attachmentId,
                        )
                        mediaById[staged.attachmentId] =
                            JournalPeerLocalMedia(
                                attachmentId = staged.attachmentId,
                                cachedPath = target.absolutePath,
                                displayPath = metadata?.optString(
                                    "display_path",
                                ).orEmpty().ifBlank {
                                    target.absolutePath
                                },
                                thumbnailPath = metadata?.optString(
                                    "thumbnail_path",
                                ).orEmpty(),
                                sha256 = metadata?.optString(
                                    "content_sha256",
                                ).orEmpty().ifBlank {
                                    staged.sha256
                                },
                                byteSize = metadata?.optLong(
                                    "byte_size",
                                    staged.byteSize,
                                ) ?: staged.byteSize,
                            )
                    }
                    val finalItems = JournalPeerSyncProjection
                        .timelinePayload(
                            result.mergedRecords,
                            mediaById,
                        )
                        .optJSONArray("items")
                        ?: JSONArray()
                    outbox.applyPeerSyncTimeline(
                        incomingItems = finalItems,
                        deletedClientIds = deletedClientIds,
                    )
                    mainHandler.post {
                        loadTimeline()
                        scheduleSafetyBackup()
                    }
                } catch (error: Exception) {
                    throw error
                }
            },
        )
        webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(27, 24, 27))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.setSupportMultipleWindows(false)
            if (Build.VERSION.SDK_INT >= 26) {
                settings.safeBrowsingEnabled = true
            }
            settings.mediaPlaybackRequiresUserGesture = false
            settings.textZoom = 100
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: android.webkit.WebResourceRequest?,
                ): Boolean {
                    val target = request?.url?.toString().orEmpty()
                    return when (
                        JournalWebNavigationPolicy.decide(target)
                    ) {
                        JournalWebNavigationAction.ALLOW_IN_APP -> false
                        JournalWebNavigationAction.OPEN_EXTERNAL -> {
                            runCatching {
                                startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(target),
                                    ).addFlags(
                                        Intent.FLAG_ACTIVITY_NO_HISTORY,
                                    ),
                                )
                            }
                            true
                        }
                        JournalWebNavigationAction.BLOCK -> true
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    pageReady = true
                    applySafeArea()
                    deliverState()
                    syncPlaybackFromService()
                    emitDeviceCompatibility()
                    loadTimelineWithLocalCallback {
                        syncPlaybackFromService()
                    }
                    emit("onSemanticRagStatus", PhoneSemanticRag.status())
                    emitCaptureInbox()
                    recoverYingBackgroundTasks()
                    flushPendingQuickCommand()
                    flushPendingDesktopPairing()
                    reconcileMediaReferencesInBackground()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(
                    message: android.webkit.ConsoleMessage,
                ): Boolean {
                    Log.i(
                        "JournalWeb",
                        "${message.message()} @ ${message.lineNumber()}",
                    )
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?,
                ): Boolean {
                    if (result == null) return false
                    AlertDialog.Builder(this@JournalMainActivity)
                        .setMessage(message.orEmpty())
                        .setPositiveButton("Restore") { _, _ ->
                            result.confirm()
                        }
                        .setNegativeButton("Discard") { _, _ ->
                            result.cancel()
                        }
                        .setOnCancelListener {
                            result.cancel()
                        }
                        .show()
                    return true
                }

                override fun onShowCustomView(
                    view: android.view.View,
                    callback: CustomViewCallback,
                ) {
                    if (videoCustomView != null) {
                        callback.onCustomViewHidden()
                        return
                    }
                    videoCustomView = view
                    videoCustomViewCallback = callback
                    val root = android.widget.FrameLayout(this@JournalMainActivity).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        addView(
                            view,
                            android.widget.FrameLayout.LayoutParams(
                                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                    setContentView(root)
                    attachPrivacyCover()
                    if (
                        appLockOverlay?.visibility ==
                        android.view.View.VISIBLE
                    ) {
                        attachAppLockOverlay()
                    }
                    WindowCompat.getInsetsController(window, root).apply {
                        systemBarsBehavior =
                            WindowInsetsControllerCompat
                                .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsetsCompat.Type.systemBars())
                    }
                }

                override fun onHideCustomView() {
                    closeVideoCustomView()
                }
            }
            addJavascriptInterface(JournalNativeBridge(), "JournalBridge")
            val packageInfo = packageManager.getPackageInfo(packageName, 0)
            val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            loadUrl(
                "file:///android_asset/journal.html?v=$versionCode",
            )
        }
        contentRoot = android.widget.FrameLayout(this).apply {
            addView(
                webView,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        setContentView(contentRoot)
        reconcileMediaReferencesInBackground()
        attachPrivacyCover()
        updatePrivacyProtection()
        if (appLockStore.status().enabled) {
            showAppLockOverlay()
        }
        if (Build.VERSION.SDK_INT >= 35) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, webView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
            ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout(),
                )
                val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
                safeTopPx = bars.top
                safeBottomPx = bars.bottom
                keyboardBottomPx = ime.bottom
                applySafeArea()
                insets
            }
            webView.requestApplyInsets()
        }
        handleIntent(intent)
        ContextCompat.registerReceiver(
            this,
            phoneEntryReceiver,
            IntentFilter(JournalLocalServer.ACTION_ENTRY_ACCEPTED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        backupExecutor.execute {
            runCatching {
                JournalUpgradeGuard.checkpointIfNeeded(
                    applicationContext,
                    outbox,
                )
            }.onFailure {
                Log.w(TAG, "Upgrade checkpoint failed", it)
            }
        }
        scheduleLegacyDraftRecovery()
        JournalSyncJobService.schedule(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        activityResumed = true
        updatePrivacyProtection()
        val appLockStatus = appLockStore.status()
        if (
            appLockStatus.enabled &&
            (
                !appLockUnlocked ||
                    (
                        appLockBackgroundedAt > 0L &&
                            SystemClock.elapsedRealtime() -
                            appLockBackgroundedAt >= APP_LOCK_GRACE_MS
                        )
                )
        ) {
            showAppLockOverlay()
        }
        flushPendingQuickCommand()
        flushPendingDesktopPairing()
        emitDeviceCompatibility()
        val settings = JournalSettings.load(this)
        if (settings.token.isNotBlank() || settings.mcpReadEnabled) {
            JournalLocalServerService.start(this)
        }
        if (settings.isConfigured) {
            JournalSyncJobService.schedule(this)
            startLiveUpdates()
        }
        if (
            yingTelegramState.enabled() &&
            yingTelegramCredentials.status()
                .optBoolean("configured", false)
        ) {
            YingTelegramService.start(this)
        }
        loadTimelineWithLocalCallback {
            syncPlaybackFromService()
        }
        syncPlaybackFromService()
        maybeRunChargingMemoryReview()
        backupExecutor.execute {
            runCatching {
                JournalExternalBackup.maybeCreate(
                    applicationContext,
                    outbox,
                )
            }.onFailure {
                Log.e(TAG, "Automatic safety backup failed", it)
            }
        }
    }

    private fun maybeRunChargingMemoryReview() {
        if (!::yingMemoryReviewService.isInitialized) return
        if (appLockStore.status().enabled && !appLockUnlocked) return
        val batteryManager = getSystemService(BatteryManager::class.java)
        if (batteryManager?.isCharging != true) return
        val preferences = getSharedPreferences(
            "ying-memory-review",
            MODE_PRIVATE,
        )
        val now = System.currentTimeMillis()
        val previous = preferences.getLong("lastAutoReviewAt", 0L)
        if (now - previous < AUTO_MEMORY_REVIEW_INTERVAL_MS) return
        preferences.edit().putLong("lastAutoReviewAt", now).apply()
        yingExecutor.execute {
            val checked = runCatching {
                yingMemoryReviewService.review(
                    limit = 2,
                    nowMillis = now,
                ).optJSONObject("summary")?.optInt("checked", 0) ?: 0
            }.getOrDefault(0)
            if (checked > 0) {
                runOnUiThread { scheduleSafetyBackup() }
            }
        }
    }

    override fun onPause() {
        if (appLockStore.status().enabled) {
            appLockBackgroundedAt = SystemClock.elapsedRealtime()
        }
        activityResumed = false
        updatePrivacyProtection()
        super.onPause()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (
            level >= android.content.ComponentCallbacks2
                .TRIM_MEMORY_UI_HIDDEN &&
            ::webView.isInitialized
        ) {
            runCatching { webView.freeMemory() }
        }
    }

    override fun onUserLeaveHint() {
        showPrivacyCoverIfEnabled()
        super.onUserLeaveHint()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            updatePrivacyProtection()
            if (
                appLockOverlay?.visibility == android.view.View.VISIBLE
            ) {
                attachAppLockOverlay()
            }
        } else {
            showPrivacyCoverIfEnabled()
        }
    }

    private fun scheduleSafetyBackup() {
        synchronized(safetyBackupLock) {
            if (safetyBackupRunning) {
                safetyBackupPending = true
                return
            }
            safetyBackupRunning = true
        }
        backupExecutor.execute {
            var shouldRun = true
            while (shouldRun) {
                synchronized(safetyBackupLock) {
                    safetyBackupPending = false
                }
                runCatching {
                    JournalExternalBackup.maybeCreate(
                        applicationContext,
                        outbox,
                    )
                }.onFailure {
                    Log.e(TAG, "Post-change safety backup failed", it)
                }
                shouldRun = synchronized(safetyBackupLock) {
                    if (safetyBackupPending) {
                        true
                    } else {
                        safetyBackupRunning = false
                        false
                    }
                }
            }
        }
    }

    override fun onStop() {
        stopYingVoiceSessionInternal(emitClosed = true)
        stopYingBackupSpeech(emitStopped = false)
        updatePrivacyProtection()
        super.onStop()
    }

    override fun onDestroy() {
        JournalPlaybackRemote.detach(playbackRemoteListener)
        stopYingVoiceSessionInternal(emitClosed = false)
        stopYingBackupSpeech(emitStopped = false)
        yingBackupSpeech?.shutdown()
        yingBackupSpeech = null
        PhoneSemanticRag.unsubscribe(semanticStatusListener)
        mainHandler.removeCallbacksAndMessages(null)
        closeVideoCustomView()
        stopRecordingIfNeeded(
            deliver = false,
            replaceExistingVoice = !editorVoiceCaptureActive,
        )
        pendingReviewSpeech = null
        reviewSpeech?.stop()
        reviewSpeech?.shutdown()
        reviewSpeech = null
        releaseReviewAudio()
        runCatching {
            unregisterReceiver(phoneEntryReceiver)
        }
        liveClient?.stop()
        liveClient = null
        ioExecutor.shutdown()
        attachmentExecutor.shutdown()
        viewerExecutor.shutdown()
        timelineExecutor.shutdown()
        reviewExecutor.shutdown()
        referenceExecutor.shutdown()
        modelHealthExecutor.shutdown()
        mediaExecutor.shutdown()
        mapExecutor.shutdown()
        albumExecutor.shutdown()
        captureExecutor.shutdown()
        semanticExecutor.shutdown()
        peerPairingExecutor.shutdown()
        desktopPairingExecutor.shutdown()
        if (::peerPairingCoordinator.isInitialized) {
            peerPairingCoordinator.shutdown()
        }
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (appLockOverlay?.visibility == android.view.View.VISIBLE) {
            return
        }
        if (videoCustomView != null) {
            closeVideoCustomView()
            return
        }
        if (System.currentTimeMillis() < suppressBackUntil) return
        if (!::webView.isInitialized) {
            super.onBackPressed()
            return
        }
        webView.evaluateJavascript(
            "(function(){return !!(window.handleAndroidBack&&window.handleAndroidBack());})()",
        ) { handled ->
            mainHandler.post {
                if (handled != "true") {
                    finish()
                }
            }
        }
    }

    private fun closeVideoCustomView() {
        val view = videoCustomView ?: return
        videoCustomView = null
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        videoCustomViewCallback?.onCustomViewHidden()
        videoCustomViewCallback = null
        setContentView(contentRoot)
        attachPrivacyCover()
        if (appLockOverlay?.visibility == android.view.View.VISIBLE) {
            attachAppLockOverlay()
        }
        WindowCompat.getInsetsController(window, contentRoot)
            .show(WindowInsetsCompat.Type.systemBars())
        webView.evaluateJavascript(
            "window.closeVideoFullscreenFromNative&&" +
                "window.closeVideoFullscreenFromNative()",
            null,
        )
        webView.requestApplyInsets()
        suppressBackUntil = System.currentTimeMillis() + 750
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        Log.d(
            TAG,
            "onActivityResult request=$requestCode result=$resultCode " +
                "uri=${data?.data} clips=${data?.clipData?.itemCount ?: 0}",
        )
        if (resultCode != RESULT_OK) {
            pendingFilesForYing = false
            if (requestCode == REQUEST_CAMERA) {
                pendingCameraFile?.delete()
                pendingCameraFile = null
                pendingCameraForYing = false
            }
            if (requestCode == REQUEST_BACKUP_RESTORE) {
                emit(
                    "onBackupRestored",
                    JSONObject().put("cancelled", true),
                )
            }
            if (requestCode == REQUEST_GPX_ROUTE) {
                pendingGpxEntryId = ""
                pendingGpxRequestId = ""
            }
            if (requestCode == REQUEST_STYLE_SHEET) {
                val requestId = pendingStyleSheetRequestId
                pendingStyleSheetRequestId = ""
                emit(
                    "onJournalStyleSheetLoaded",
                    JSONObject()
                        .put("requestId", requestId)
                        .put("cancelled", true),
                )
            }
            if (requestCode == REQUEST_MIND_MAP_IMPORT) {
                val requestId = pendingMindMapImportRequestId
                pendingMindMapImportRequestId = ""
                emit(
                    "onMindMapImportLoaded",
                    JSONObject()
                        .put("requestId", requestId)
                        .put("cancelled", true),
                )
            }
            if (requestCode == REQUEST_STYLE_REFERENCE) {
                val requestId = pendingStyleReferenceRequestId
                clearPendingStyleReference()
                emit(
                    "onJournalStyleCaptured",
                    JSONObject()
                        .put("requestId", requestId)
                        .put("cancelled", true),
                )
            }
            if (requestCode == REQUEST_REPAIR_REATTACH) {
                clearPendingRepairReattach()
                emit(
                    "onStorageReattached",
                    JSONObject().put("cancelled", true),
                )
            }
            if (
                requestCode == REQUEST_PORTABLE_IMPORT ||
                requestCode == REQUEST_IMPORT_FOLDER
            ) {
                emitPortableImport(
                    JSONObject()
                        .put("requestId", pendingPortableImportRequestId)
                        .put("phase", "cancelled"),
                )
                pendingPortableImportRequestId = ""
            }
            return
        }
        when (requestCode) {
            REQUEST_CAMERA -> importCameraCapture()
            REQUEST_EDIT_IMAGE -> {
                val resultPath = data
                    ?.getStringExtra(JournalImageEditorActivity.EXTRA_RESULT_PATH)
                    .orEmpty()
                val resultFile = runCatching {
                    File(resultPath).canonicalFile.takeIf { it.isFile }
                }.getOrNull() ?: return
                val resultName = data
                    ?.getStringExtra(JournalImageEditorActivity.EXTRA_RESULT_NAME)
                    .orEmpty()
                    .ifBlank { resultFile.name }
                val resultMime = data
                    ?.getStringExtra(JournalImageEditorActivity.EXTRA_RESULT_MIME)
                    .orEmpty()
                    .ifBlank { "image/jpeg" }
                synchronized(draftLock) {
                    draftFiles.removeAll { it.path == resultFile.absolutePath }
                    draftFiles.add(
                        0,
                        OutboxFile(
                            resultFile.absolutePath,
                            resultName,
                            resultMime,
                        ),
                    )
                }
                emit("onDraft", draftPayload(""))
                toast("Edited copy added to your draft")
            }
            REQUEST_FILES -> {
                if (data == null) return
                val uris =
                    when {
                        data.clipData != null ->
                            (0 until data.clipData!!.itemCount).map {
                                data.clipData!!.getItemAt(it).uri
                            }
                        data.data != null -> listOf(data.data!!)
                        else -> emptyList()
                    }
                if (pendingFilesForYing) {
                    pendingFilesForYing = false
                    importYingUris(uris)
                } else {
                    importUris(uris)
                }
            }
            REQUEST_BACKUP -> {
                data?.data?.let(::writeBackupTo)
            }
            REQUEST_PORTABLE_EXPORT -> {
                val destination = data?.data
                if (destination == null) {
                    pendingPortableExportOptions = null
                    emit(
                        "onPortableExport",
                        JSONObject().put("cancelled", true),
                    )
                } else {
                    writePortableExportTo(destination)
                }
            }
            REQUEST_PORTABLE_IMPORT -> {
                val source = data?.data
                if (source == null) {
                    emitPortableImport(
                        JSONObject()
                            .put("requestId", pendingPortableImportRequestId)
                            .put("cancelled", true),
                    )
                    pendingPortableImportRequestId = ""
                } else {
                    previewPortableImport(
                        source,
                        pendingPortableImportRequestId,
                    )
                }
            }
            REQUEST_IMPORT_FOLDER -> {
                val source = data?.data
                if (source == null) {
                    emitPortableImport(
                        JSONObject()
                            .put("requestId", pendingPortableImportRequestId)
                            .put("phase", "cancelled"),
                    )
                    pendingPortableImportRequestId = ""
                } else {
                    previewImportFolder(
                        source,
                        pendingPortableImportRequestId,
                    )
                }
            }
            REQUEST_BACKUP_RESTORE -> {
                data?.data?.let(::restoreBackupFrom)
            }
            REQUEST_GPX_ROUTE -> {
                data?.data?.let(::importGpxRouteFrom)
            }
            REQUEST_STYLE_SHEET -> {
                data?.data?.let(::importJournalStyleSheetFrom)
            }
            REQUEST_MIND_MAP_IMPORT -> {
                val source = data?.data
                if (source == null) {
                    val requestId = pendingMindMapImportRequestId
                    pendingMindMapImportRequestId = ""
                    emit(
                        "onMindMapImportLoaded",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("cancelled", true),
                    )
                } else {
                    importMindMapFileFrom(source)
                }
            }
            REQUEST_STYLE_REFERENCE -> {
                data?.data?.let(::importJournalStyleReferenceFrom)
            }
            REQUEST_REPAIR_REATTACH -> {
                data?.data?.let(::importRepairReattachment)
            }
            REQUEST_YING_WORKSPACE_IMPORT -> {
                data?.data?.let(::finishYingWorkspaceImport)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO_PERMISSION) {
            val pendingVoice = pendingYingVoiceStart
            pendingYingVoiceStart = null
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                val startStandardVoice = pendingStandardVoiceCapture
                pendingStandardVoiceCapture = false
                if (pendingVoice != null) {
                    startYingVoiceSessionInternal(
                        pendingVoice.surface,
                        pendingVoice.context,
                        pendingVoice.allowCloud,
                        pendingVoice.conversationId,
                        pendingVoice.noteAiAllowed,
                    )
                } else if (yingVoiceActive || commandDictation) {
                    startRecording()
                } else if (startStandardVoice) {
                    startRecording()
                }
            } else {
                val wasCommandDictation = commandDictation
                val wasYingVoice = yingVoiceActive
                commandDictation = false
                yingVoiceActive = false
                pendingStandardVoiceCapture = false
                editorVoiceCaptureActive = false
                emitVoiceRecorderState("idle", "permission_denied")
                toast("Microphone permission is required for voice notes.")
                if (wasCommandDictation) {
                    emitCommand("command-dictation-stopped")
                    emit(
                        "onJournalCommandTranscript",
                        JSONObject().put(
                            "error",
                            "Microphone permission is required.",
                        ),
                    )
                }
                if (wasYingVoice) {
                    emit(
                        "onYingVoiceTranscript",
                        JSONObject().put(
                            "error",
                            "Microphone permission is required.",
                        ),
                    )
                }
                if (pendingVoice != null) {
                    emitYingVoiceError(
                        code = "permission_denied",
                        message = "Microphone permission is required for voice.",
                        retryable = true,
                    )
                }
            }
        } else if (requestCode == REQUEST_LOCATION_PERMISSION) {
            val requestId = pendingCurrentPlaceRequestId
            pendingCurrentPlaceRequestId = ""
            if (
                grantResults.any {
                    it == PackageManager.PERMISSION_GRANTED
                }
            ) {
                beginCurrentPlaceLookup(requestId)
            } else {
                emitCurrentPlaceError(
                    requestId,
                    "Location permission is required for Current place.",
                )
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (handleYingMcpOAuthCallback(intent)) return
        if (handleDesktopPairingIntent(intent)) return
        val quickCommand = JournalQuickCapture.commandForAction(intent.action)
        if (quickCommand != null) {
            if (pageReady && activityResumed) {
                emitCommand(quickCommand)
            } else {
                pendingQuickCommand = quickCommand
            }
            return
        }
        if (intent.action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            importSharedCapture(
                text = text,
                uris = listOfNotNull(uri),
                subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty(),
                mimeType = intent.type.orEmpty(),
            )
        } else if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                .orEmpty()
            importSharedCapture(
                text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty(),
                uris = uris,
                subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty(),
                mimeType = intent.type.orEmpty(),
            )
        }
    }

    private fun handleDesktopPairingIntent(intent: Intent): Boolean {
        val link = intent.data ?: return false
        val scheme = link.scheme?.lowercase().orEmpty()
        val host = link.host?.lowercase().orEmpty()
        if (
            scheme !in setOf("xiaoying", "xiaoyingjournal") ||
            host != "pair"
        ) {
            return false
        }
        pendingDesktopPairingInvite = link.toString()
        flushPendingDesktopPairing()
        return true
    }

    private fun flushPendingDesktopPairing() {
        val invite = pendingDesktopPairingInvite.trim()
        if (
            invite.isBlank() ||
            !pageReady ||
            !activityResumed ||
            appLockOverlay?.visibility == View.VISIBLE
        ) {
            return
        }
        pendingDesktopPairingInvite = ""
        emit(
            "onDesktopPairingInvite",
            JSONObject().put("invite", invite),
        )
    }

    private fun beginDesktopPairing(rawInvite: String) {
        val invite = rawInvite.trim()
        if (invite.isBlank()) return
        emit(
            "onDesktopPairingStatus",
            JSONObject()
                .put("status", "pairing")
                .put("ok", false),
        )
        desktopPairingExecutor.execute {
            val result = runCatching {
                val settings = JournalSettings.load(applicationContext)
                val parsed = JournalDesktopPairing.parseInvite(invite)
                val claimed = JournalDesktopPairing.claim(
                    parsed,
                    settings.deviceName,
                )
                JournalSettings.save(
                    applicationContext,
                    claimed.serverUrl,
                    "",
                    claimed.token,
                    settings.deviceName,
                    "",
                )
                claimed
            }
            mainHandler.post {
                result.onSuccess { claimed ->
                    deliverState()
                    startLiveUpdates()
                    loadTimeline()
                    JournalLocalServerService.start(this)
                    emit(
                        "onDesktopPairingStatus",
                        JSONObject()
                            .put("status", "paired")
                            .put("ok", true)
                            .put("serverUrl", claimed.serverUrl)
                            .put("deviceName", claimed.deviceName),
                    )
                }.onFailure { error ->
                    emit(
                        "onDesktopPairingStatus",
                        JSONObject()
                            .put("status", "failed")
                            .put("ok", false)
                            .put(
                                "error",
                                error.message?.takeIf(String::isNotBlank)
                                    ?: "Could not pair with Windows.",
                            ),
                    )
                }
            }
        }
    }

    private fun emitDeviceCompatibility() {
        emit(
            "onDeviceCompatibility",
            JournalDeviceCompatibility.collect(this),
        )
    }

    private fun openDeviceBatterySettings() {
        val battery = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val opened = runCatching {
            startActivity(battery)
        }.isSuccess
        if (!opened) openDeviceAppSettings()
    }

    private fun openDeviceAppSettings() {
        val details = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        )
        runCatching {
            startActivity(details)
        }.onFailure {
            toast("System settings are unavailable on this phone.")
        }
    }

    private fun handleYingMcpOAuthCallback(intent: Intent): Boolean {
        val callback = intent.data ?: return false
        if (
            callback.scheme != "xiaoyingjournal" ||
            callback.host != "mcp-oauth" ||
            callback.path != "/callback"
        ) {
            return false
        }
        yingToolExecutor.execute {
            val result = runCatching {
                val completed = yingMcpOAuthManager.complete(
                    callback.toString(),
                )
                val serverId = completed.getString("serverId")
                val server = yingMcpStore.servers()
                    .firstOrNull { it.id == serverId }
                    ?: throw IllegalStateException(
                        "Authorized MCP server is unavailable.",
                    )
                val catalog = yingMcpClient.refreshCatalog(server)
                yingMcpStore.updateCatalog(
                    serverId,
                    catalog.getJSONArray("tools"),
                    catalog.getJSONArray("resources"),
                    catalog.getJSONArray("prompts"),
                ).put("catalog", catalog)
            }
            mainHandler.post {
                emit(
                    "onYingExtensions",
                    JSONObject()
                        .put("action", "mcp_oauth")
                        .put("ok", result.isSuccess)
                        .put(
                            "item",
                            result.getOrNull() ?: JSONObject.NULL,
                        )
                        .put(
                            "error",
                            result.exceptionOrNull()?.message.orEmpty(),
                        ),
                )
            }
        }
        return true
    }

    private fun importSharedCapture(
        text: String,
        uris: List<Uri>,
        subject: String,
        mimeType: String,
    ) {
        if (text.isBlank() && uris.isEmpty()) {
            toast("Nothing was shared.")
            return
        }
        val locked = JournalCaptureSource.lock(text)
        val sourceUrl = locked?.sourceUrl.orEmpty()
        val canonicalIdentity = locked?.canonicalIdentity.orEmpty()
        val selectedText = locked?.selectedText.orEmpty()
        val captureKind = locked?.kind?.name?.lowercase() ?: "page"
        val captureId = UUID.randomUUID().toString()
        captureExecutor.execute {
            val imported = uris.mapNotNull { uri ->
                copyUriToCapture(uri, captureId)
            }
            captureInbox.findByCanonicalIdentity(canonicalIdentity)
                ?.takeIf {
                    selectedText.isBlank() &&
                        it.extractionStatus in setOf(
                            "extracting",
                            "ready",
                            "partial",
                        )
                }
                ?.let { existing ->
                    mainHandler.post {
                        toast("This source is already in Capture.")
                        emitCaptureInbox(existing.id)
                    }
                    return@execute
                }
            val fallbackTitle = subject.trim().let { title ->
                if (title.isNotBlank()) title else when {
                    sourceUrl.isNotBlank() ->
                        runCatching {
                            java.net.URI(sourceUrl).host
                                ?.removePrefix("www.")
                        }.getOrNull().orEmpty()
                    imported.any {
                        it.mimeType.startsWith("image/")
                    } -> "Shared image"
                    imported.isNotEmpty() -> imported.first().name
                    mimeType.startsWith("text/") -> "Shared text"
                    else -> "Shared capture"
                }
            }
            val initialStatus = when {
                selectedText.isNotBlank() -> "ready"
                sourceUrl.isNotBlank() -> "extracting"
                text.isNotBlank() || imported.isNotEmpty() -> "ready"
                else -> "source"
            }
            val initialBody = if (selectedText.isNotBlank()) {
                selectedText
            } else {
                text
            }
            val capture = runCatching {
                captureInbox.add(
                    id = captureId,
                    title = fallbackTitle,
                    sourceUrl = sourceUrl,
                    sharedText = text,
                    body = initialBody,
                    extractionStatus = initialStatus,
                    extractionError = "",
                    files = imported,
                    canonicalIdentity = canonicalIdentity,
                    selectedText = selectedText,
                    captureKind = captureKind,
                )
            }.getOrElse { error ->
                mainHandler.post {
                    toast(error.message ?: "Could not save the shared item.")
                }
                return@execute
            }
            mainHandler.post {
                emitCaptureInbox(capture.id)
            }
            val initialKnowledgeIds = mutableListOf<String>()
            if (sourceUrl.isBlank() || selectedText.isNotBlank()) {
                ingestCaptureKnowledge(
                    title = fallbackTitle,
                    path = canonicalIdentity.ifBlank {
                        "capture://${capture.id}/text"
                    },
                    mimeType = "text/plain",
                    text = initialBody,
                )?.let(initialKnowledgeIds::add)
            }
            initialKnowledgeIds += indexCaptureAttachments(
                capture = capture,
                files = imported,
            )
            if (initialKnowledgeIds.isNotEmpty()) {
                captureInbox.addKnowledgeSourceIds(
                    capture.id,
                    initialKnowledgeIds,
                )
            }
            if (sourceUrl.isBlank() || selectedText.isNotBlank()) {
                return@execute
            }
            val extraction = runCatching {
                captureArticleExtractor.fetch(sourceUrl)
            }
            extraction.onSuccess { article ->
                if (article.canonicalIdentity != canonicalIdentity) {
                    captureInbox.updateExtraction(
                        id = capture.id,
                        title = fallbackTitle,
                        body = initialBody,
                        status = "source",
                        error = "The page changed to another source " +
                            "before capture.",
                    )
                } else {
                    val archive = runCatching {
                        captureImageArchiver.archive(
                            captureId = capture.id,
                            images = article.images,
                            maxImages = (
                                JournalCaptureInbox.MAX_FILES -
                                    capture.files.size
                                ).coerceAtLeast(0),
                        )
                    }.getOrElse {
                        JournalCaptureImageArchive(
                            files = emptyList(),
                            total = article.images.size,
                            succeeded = 0,
                            failed = article.images.size,
                        )
                    }
                    val status = if (archive.failed > 0) {
                        "partial"
                    } else {
                        "ready"
                    }
                    val extractionError = if (archive.failed > 0) {
                        "正文已保存，图片 " +
                            "${archive.succeeded}/${archive.total}"
                    } else {
                        ""
                    }
                    val knowledgeText = buildString {
                        append(article.text)
                        article.images.forEachIndexed { index, image ->
                            if (isNotEmpty()) append("\n\n")
                            append("Image ${index + 1}: ")
                            append(image.alt.ifBlank { image.url })
                            append(" - ")
                            append(image.url)
                        }
                    }
                    val knowledgeSource =
                        ingestCaptureKnowledge(
                            title = article.title,
                            path = canonicalIdentity,
                            mimeType = "text/html",
                            text = knowledgeText,
                        )
                    captureInbox.updateExtraction(
                        id = capture.id,
                        title = article.title,
                        body = article.text,
                        status = status,
                        error = extractionError,
                        archivedFiles = archive.files,
                        knowledgeSourceIds = listOfNotNull(
                            knowledgeSource,
                        ),
                    )
                }
            }.onFailure { error ->
                captureInbox.updateExtraction(
                    id = capture.id,
                    title = fallbackTitle,
                    body = initialBody,
                    status = "source",
                    error = error.message
                        ?: "Article extraction failed.",
                )
            }
            mainHandler.post {
                emitCaptureInbox()
            }
        }
    }

    private fun indexCaptureAttachments(
        capture: JournalCapture,
        files: List<OutboxFile>,
    ): List<String> = buildList {
        files.forEach { file ->
            val source = File(file.path)
            if (!source.isFile) return@forEach
            val extracted = runCatching {
                yingDocumentExtractor.extract(
                    source,
                    file.mimeType,
                )
            }.getOrNull() ?: return@forEach
            ingestCaptureKnowledge(
                title = file.name,
                path = "capture://${capture.id}/${file.name}",
                mimeType = file.mimeType,
                text = extracted.text,
            )?.let(::add)
        }
    }

    private fun ingestCaptureKnowledge(
        title: String,
        path: String,
        mimeType: String,
        text: String,
    ): String? {
        val clean = text.trim()
        if (clean.isBlank()) return null
        return runCatching {
            yingKnowledgeStore.ingest(
                title = title,
                path = path,
                mimeType = mimeType,
                text = clean,
            ).getJSONObject("source").getString("id")
        }.getOrNull()
    }

    private fun importUris(uris: List<Uri>) {
        Log.d(TAG, "importUris count=${uris.size}")
        if (uris.isEmpty()) return
        toast("Loading attachments...")
        mediaExecutor.execute {
            val rejected = mutableListOf<String>()
            val imported = uris.mapNotNull { uri ->
                copyUriToCache(uri) { message ->
                    if (message !in rejected) rejected += message
                }
            }
            Log.d(TAG, "importUris imported=${imported.size}")
            if (imported.isEmpty()) {
                toast(
                    rejected.firstOrNull()
                        ?: "No usable attachments were selected.",
                )
            } else {
                stageImportedFiles(imported)
            }
        }
    }

    private fun importYingUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        mediaExecutor.execute {
            val rejected = mutableListOf<String>()
            val imported = uris.mapNotNull { uri ->
                copyUriToCache(uri) { message ->
                    if (message !in rejected) rejected += message
                }
            }
            if (imported.isEmpty()) {
                emit(
                    "onYingAttachments",
                    JSONObject()
                        .put("files", yingAttachmentsPayload())
                        .put(
                            "error",
                            rejected.firstOrNull()
                                ?: "No usable attachments were selected.",
                        ),
                )
                return@execute
            }
            synchronized(draftLock) {
                yingAttachmentFiles.removeAll { current ->
                    imported.any { it.path == current.path }
                }
                yingAttachmentFiles.addAll(imported)
            }
            emit(
                "onYingAttachments",
                JSONObject().put("files", yingAttachmentsPayload()),
            )
        }
    }

    private fun stageImportedFiles(files: List<OutboxFile>) {
        if (files.isEmpty()) return
        synchronized(draftLock) {
            val staged = JournalComposerPolicy.stageFiles(
                existing = draftFiles.toList(),
                incoming = files,
            )
            draftFiles.clear()
            draftFiles.addAll(staged)
        }
        emit(
            "onDraft",
            draftPayload("").put(
                "incoming",
                JSONArray().apply {
                    files.forEach { put(outboxFilePayload(it)) }
                },
            ),
        )
        toast(
            if (
                files.size == 1 &&
                files.first().mimeType.startsWith("image/")
            ) "Photo added. Add text or tap Send."
            else "${files.size} attachments added to this note.",
        )
    }

    private fun importCameraCapture() {
        val file = pendingCameraFile ?: return
        pendingCameraFile = null
        val forYing = pendingCameraForYing
        pendingCameraForYing = false
        if (!file.isFile || file.length() <= 0L) {
            file.delete()
            toast("The photo was not saved.")
            return
        }
        val imported = listOf(
            OutboxFile(file.absolutePath, "Camera.jpg", "image/jpeg"),
        )
        if (forYing) {
            synchronized(draftLock) {
                yingAttachmentFiles.addAll(imported)
            }
            emit(
                "onYingAttachments",
                JSONObject().put("files", yingAttachmentsPayload()),
            )
        } else {
            stageImportedFiles(imported)
        }
    }

    private fun openAttachmentPicker(type: String, forYing: Boolean) {
        if (type == "camera") {
            openCamera(forYing)
            return
        }
        fun launch(intent: Intent): Boolean {
            pendingFilesForYing = forYing
            return runCatching {
                startActivityForResult(intent, REQUEST_FILES)
            }.onFailure {
                pendingFilesForYing = false
            }.isSuccess
        }
        if (type == "image" && Build.VERSION.SDK_INT >= 33) {
            val photoPicker = Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                this.type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                putExtra(
                    MediaStore.EXTRA_PICK_IMAGES_MAX,
                    JournalComposerPolicy.MAX_IMAGE_SELECTION,
                )
            }
            if (
                packageManager.resolveActivity(
                    photoPicker,
                    PackageManager.MATCH_DEFAULT_ONLY,
                ) != null && launch(photoPicker)
            ) {
                return
            }
        }
        if (type == "image") {
            val photoPicker = Intent(
                Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            ).apply {
                this.type = "image/*"
                setPackage("com.sec.android.gallery3d")
            }
            if (
                packageManager.resolveActivity(
                    photoPicker,
                    PackageManager.MATCH_DEFAULT_ONLY,
                ) != null && launch(photoPicker)
            ) {
                return
            }
        }
        if (type == "video" && Build.VERSION.SDK_INT >= 33) {
            val videoPicker = Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                this.type = "video/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                putExtra(
                    MediaStore.EXTRA_PICK_IMAGES_MAX,
                    JournalComposerPolicy.MAX_VIDEO_SELECTION,
                )
            }
            if (
                packageManager.resolveActivity(
                    videoPicker,
                    PackageManager.MATCH_DEFAULT_ONLY,
                ) != null && launch(videoPicker)
            ) {
                return
            }
        }
        if (type == "video") {
            val videoPicker = Intent(
                Intent.ACTION_PICK,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            ).apply {
                this.type = "video/*"
                setPackage("com.sec.android.gallery3d")
            }
            if (
                packageManager.resolveActivity(
                    videoPicker,
                    PackageManager.MATCH_DEFAULT_ONLY,
                ) != null && launch(videoPicker)
            ) {
                return
            }
        }
        val documentPicker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            this.type = when (type) {
                "image" -> "image/*"
                "audio" -> "audio/*"
                "video" -> "video/*"
                else -> "*/*"
            }
        }
        if (!launch(documentPicker)) {
            toast("Could not open the attachment picker.")
        }
    }

    private fun openCamera(forYing: Boolean = false) {
        val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
        val target = File(folder, "camera-${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            target,
        )
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        pendingCameraFile = target
        pendingCameraForYing = forYing
        runCatching {
            startActivityForResult(intent, REQUEST_CAMERA)
        }.onFailure {
            pendingCameraFile = null
            pendingCameraForYing = false
            target.delete()
            toast("Could not open the camera.")
        }
    }

    private fun copyUriToCache(
        uri: Uri,
        onRejected: (String) -> Unit = {},
    ): OutboxFile? {
        val resolver = contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var declaredSize = -1L
        val name = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                declaredSize = cursor.getLong(1)
                cursor.getString(0)
            } else {
                null
            }
        } ?: "attachment"
        val limit = JournalComposerPolicy.attachmentLimitBytes(mime)
        if (declaredSize > limit) {
            onRejected(
                JournalComposerPolicy.attachmentRejection(
                    mime,
                    declaredSize,
                ) ?: "Attachment is larger than the upload limit.",
            )
            return null
        }
        val extension = name.substringAfterLast('.', "").takeIf { it.isNotBlank() }
        val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
        val target = File(
            folder,
            UUID.randomUUID().toString() + extension?.let { ".$it" }.orEmpty(),
        )
        return try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: error("input stream unavailable")
            if (target.length() > limit) {
                val actualSize = target.length()
                target.delete()
                onRejected(
                    JournalComposerPolicy.attachmentRejection(
                        mime,
                        actualSize,
                    ) ?: "Attachment is larger than the upload limit.",
                )
                return null
            }
            OutboxFile(target.absolutePath, name, mime)
        } catch (exc: Exception) {
            target.delete()
            Log.e(TAG, "copyUriToCache failed uri=$uri mime=$mime", exc)
            onRejected("Could not read the selected attachment.")
            null
        }
    }

    private fun copyUriToCapture(
        uri: Uri,
        captureId: String,
    ): OutboxFile? {
        val resolver = contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var declaredSize = -1L
        val name = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                declaredSize = cursor.getLong(1)
                cursor.getString(0)
            } else {
                null
            }
        } ?: "attachment"
        val limit = JournalComposerPolicy.attachmentLimitBytes(mime)
        if (declaredSize > limit) {
            mainHandler.post {
                toast(
                    JournalComposerPolicy.attachmentRejection(
                        mime,
                        declaredSize,
                    ) ?: "Attachment is larger than the share limit.",
                )
            }
            return null
        }
        val extension = name.substringAfterLast('.', "")
            .takeIf(String::isNotBlank)
        val folder = File(
            filesDir,
            "journal-captures/$captureId",
        ).apply { mkdirs() }
        val target = File(
            folder,
            UUID.randomUUID().toString() +
                extension?.let { ".$it" }.orEmpty(),
        )
        return try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: error("input stream unavailable")
            if (target.length() > limit) {
                val actualSize = target.length()
                target.delete()
                mainHandler.post {
                    toast(
                        JournalComposerPolicy.attachmentRejection(
                            mime,
                            actualSize,
                        ) ?: "Attachment is larger than the share limit.",
                    )
                }
                return null
            }
            OutboxFile(target.absolutePath, name, mime)
        } catch (exc: Exception) {
            target.delete()
            Log.e(
                TAG,
                "copyUriToCapture failed uri=$uri mime=$mime",
                exc,
            )
            mainHandler.post {
                toast("Could not save one shared attachment.")
            }
            null
        }
    }

    private fun importYingWorkspaceFile(relativePath: String) {
        pendingYingWorkspacePath = relativePath.trim()
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(picker, REQUEST_YING_WORKSPACE_IMPORT)
    }

    private fun recoverYingBackgroundTasks() {
        yingBackgroundTaskStore.recoverable().forEach { task ->
            val requestId = task.optString("requestId")
            val request = task.optString("request")
            when {
                requestId.isBlank() || request.isBlank() ->
                    yingBackgroundTaskStore.fail(
                        requestId,
                        "Background request is invalid.",
                    )
                task.optString("status") == "running" -> {
                    if (
                        yingBackgroundTaskStore.requeueInterrupted(
                            requestId,
                        )
                    ) {
                        yingCoordinator.start(request, requestId)
                    }
                }
                else -> yingCoordinator.start(request, requestId)
            }
        }
    }

    private fun finishYingWorkspaceImport(uri: Uri) {
        val requested = pendingYingWorkspacePath
        pendingYingWorkspacePath = ""
        val name = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.takeIf { it.isNotBlank() } ?: "imported-file"
        val safeName = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .take(120)
            .ifBlank { "imported-file" }
        val path = requested.ifBlank { "inbox/$safeName" }
        val mime = contentResolver.getType(uri).orEmpty()
        ioExecutor.execute {
            val result = runCatching {
                contentResolver.openInputStream(uri)?.use { input ->
                    yingWorkspaceStore.writeStream(path, input, "import")
                } ?: throw IllegalStateException(
                    "Could not read the selected file.",
                )
            }
            val knowledge = result.getOrNull()?.let {
                runCatching {
                    YingDocumentIngestor(
                        yingWorkspaceStore,
                        yingKnowledgeStore,
                        extractor = yingDocumentExtractor,
                    ).ingest(path, mime)
                }.getOrNull()
            }
            mainHandler.post {
                emit(
                    "onYingWorkspace",
                    JSONObject()
                        .put("action", "import")
                        .put("ok", result.isSuccess)
                        .put("item", result.getOrNull() ?: JSONObject.NULL)
                        .put("knowledge", knowledge ?: JSONObject.NULL)
                        .put(
                            "error",
                            result.exceptionOrNull()?.message.orEmpty(),
                        ),
                )
            }
        }
    }

    private fun shareYingWorkspaceFile(relativePath: String, open: Boolean) {
        val file = runCatching {
            yingWorkspaceStore.canonicalFile(relativePath)
        }.getOrElse {
            toast(it.message ?: "Workspace file is unavailable.")
            return
        }
        if (!file.isFile) {
            toast("Workspace file is unavailable.")
            return
        }
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            file,
        )
        val intent = if (open) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = contentResolver.getType(uri) ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        runCatching {
            startActivity(Intent.createChooser(intent, "Ying file"))
        }.onFailure { toast("No app can open this file.") }
    }

    private fun shareYingSession(sessionId: String) {
        val selectedId = sessionId.trim().ifBlank {
            yingSessionStore.listSessions()
                .optJSONObject(0)
                ?.optString("id")
                .orEmpty()
        }
        if (selectedId.isBlank()) {
            toast("No Ying conversation is available to export.")
            return
        }
        val details = yingSessionStore.listSessionDetails(selectedId)
        if (!details.optBoolean("available")) {
            toast("This Ying conversation is unavailable.")
            return
        }
        val markdown = runCatching {
            YingTranscriptExporter.markdown(details)
        }.getOrElse {
            toast(it.message ?: "Could not export this Ying conversation.")
            return
        }
        val title = details.optJSONObject("session")
            ?.optString("title")
            .orEmpty()
            .ifBlank { "ying-conversation" }
        shareTextDocument(
            fileName = "ying-$title.md",
            mimeType = "text/markdown",
            content = markdown,
        )
    }

    private val voiceRecorderFocusListener =
        AudioManager.OnAudioFocusChangeListener { change ->
            if (
                change == AudioManager.AUDIOFOCUS_LOSS ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
            ) {
                mainHandler.post {
                    finishVoiceRecordingAutomatically("audio_focus")
                }
            }
        }

    private val voiceRecorderNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (
                intent?.action ==
                AudioManager.ACTION_AUDIO_BECOMING_NOISY
            ) {
                finishVoiceRecordingAutomatically("audio_route")
            }
        }
    }

    private val voiceRecorderTicker = object : Runnable {
        override fun run() {
            if (!recording) return
            val now = SystemClock.elapsedRealtime()
            if (voiceRecorderPolicy.shouldAutoFinish(now)) {
                finishVoiceRecordingAutomatically("time_limit")
                return
            }
            emitVoiceRecorderState(
                if (recordingPaused) "paused" else "recording",
            )
            mainHandler.postDelayed(this, 250L)
        }
    }

    private fun requestVoiceRecorderAudioFocus(): Boolean {
        val manager = getSystemService(AudioManager::class.java)
        val request = AudioFocusRequest.Builder(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE,
        ).setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        ).setOnAudioFocusChangeListener(
            voiceRecorderFocusListener,
            mainHandler,
        ).build()
        val granted = manager.requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted) voiceRecorderFocusRequest = request
        return granted
    }

    private fun abandonVoiceRecorderAudioFocus() {
        val request = voiceRecorderFocusRequest ?: return
        voiceRecorderFocusRequest = null
        runCatching {
            getSystemService(AudioManager::class.java)
                .abandonAudioFocusRequest(request)
        }
    }

    private fun startVoiceRecorderGuard() {
        voiceRecorderGuardActive = true
        runCatching {
            JournalVoiceRecordingGuardService.start(this)
        }.onFailure {
            voiceRecorderGuardActive = false
            emitVoiceRecorderState("recording", "guard_unavailable")
        }
    }

    private fun stopVoiceRecorderGuard() {
        if (!voiceRecorderGuardActive) return
        voiceRecorderGuardActive = false
        runCatching {
            JournalVoiceRecordingGuardService.stop(this)
        }
    }

    private fun registerVoiceRecorderNoiseReceiver() {
        if (voiceRecorderNoisyRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                voiceRecorderNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            voiceRecorderNoisyRegistered = true
        }
    }

    private fun unregisterVoiceRecorderNoiseReceiver() {
        if (!voiceRecorderNoisyRegistered) return
        voiceRecorderNoisyRegistered = false
        runCatching { unregisterReceiver(voiceRecorderNoisyReceiver) }
    }

    private fun emitVoiceRecorderState(
        state: String,
        reason: String = "",
        file: File? = null,
    ) {
        val payload = JSONObject()
            .put("state", state)
            .put(
                "elapsedMs",
                voiceRecorderPolicy.elapsedMs(
                    SystemClock.elapsedRealtime(),
                ),
            )
        if (reason.isNotBlank()) payload.put("reason", reason)
        if (file != null) {
            val pcmBytes = (file.length() - 44L).coerceAtLeast(0L)
            payload
                .put("path", file.absolutePath)
                .put(
                    "durationMs",
                    pcmBytes * 1_000L / (
                        WavWriter.SAMPLE_RATE.toLong() * 2L
                        ),
                )
        }
        emit("onVoiceRecorderState", payload)
    }

    private fun pauseActiveVoiceRecording() {
        mainHandler.post {
            val now = SystemClock.elapsedRealtime()
            if (!recordingPaused && voiceRecorderPolicy.pause(now)) {
                recordingPaused = true
                runCatching { audioRecord?.stop() }
                emitVoiceRecorderState("paused")
            }
        }
    }

    private fun resumeActiveVoiceRecording() {
        mainHandler.post {
            val now = SystemClock.elapsedRealtime()
            if (!recordingPaused || !voiceRecorderPolicy.resume(now)) {
                return@post
            }
            val resumed = runCatching {
                audioRecord?.startRecording()
                audioRecord?.recordingState ==
                    AudioRecord.RECORDSTATE_RECORDING
            }.getOrDefault(false)
            if (!resumed) {
                finishVoiceRecordingAutomatically("microphone_unavailable")
                return@post
            }
            recordingPaused = false
            emitVoiceRecorderState("recording")
        }
    }

    private fun finishVoiceRecordingAutomatically(reason: String) {
        mainHandler.post {
            if (!recording) return@post
            val editorCapture = editorVoiceCaptureActive
            editorVoiceCaptureActive = false
            val now = SystemClock.elapsedRealtime()
            voiceRecorderPolicy.onAudioFocusLost(now)
            val file = stopRecordingIfNeeded(
                deliver = true,
                replaceExistingVoice = !editorCapture,
            )
            emitCommand(
                if (file == null) {
                    "recording-too-short"
                } else {
                    "recording-stopped"
                },
            )
            emitVoiceRecorderState(
                if (file == null) "idle" else "saved",
                reason,
                file,
            )
            if (file != null) {
                toast(
                    when (reason) {
                        "time_limit" ->
                            "Voice recording saved at 30 minutes"
                        "audio_focus" ->
                            "Voice recording saved after audio focus changed"
                        "audio_route" ->
                            "Voice recording saved after audio route changed"
                        else -> "Voice recording saved"
                    },
                )
            }
        }
    }

    private fun startVoiceCapture() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingStandardVoiceCapture = true
            requestPermissions(
                arrayOf(android.Manifest.permission.RECORD_AUDIO),
                REQUEST_AUDIO_PERMISSION,
            )
            return
        }
        startRecording()
    }

    private fun startRecording() {
        if (recording) return
        if (
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            toast("Microphone permission is required for voice notes.")
            return
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            WavWriter.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) {
            editorVoiceCaptureActive = false
            emitVoiceRecorderState("idle", "microphone_unavailable")
            toast("Could not start the microphone.")
            return
        }
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            WavWriter.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuffer * 2,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            editorVoiceCaptureActive = false
            emitVoiceRecorderState("idle", "microphone_unavailable")
            toast("Microphone initialization failed.")
            return
        }
        if (!requestVoiceRecorderAudioFocus()) {
            recorder.release()
            editorVoiceCaptureActive = false
            emitVoiceRecorderState("idle", "audio_focus_unavailable")
            toast("Another app is using audio. Try again in a moment.")
            return
        }
        if (!voiceRecorderPolicy.start(SystemClock.elapsedRealtime())) {
            recorder.release()
            abandonVoiceRecorderAudioFocus()
            emitVoiceRecorderState("idle", "recorder_unavailable")
            return
        }
        recordingPaused = false
        voiceStopRequested = false
        voiceTailDeadlineMs = 0L
        voiceLastAudibleAtMs = 0L
        synchronized(recordedPcm) { recordedPcm.reset() }
        liveCaptionGeneration += 1
        val captionGeneration = liveCaptionGeneration
        liveCaptionQueue.clear()
        liveCaptionEnabled = !commandDictation && !yingVoiceActive
        if (liveCaptionEnabled) {
            startLiveVoiceCaptionWorker(captionGeneration)
        }
        recording = true
        audioRecord = recorder
        recorder.startRecording()
        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            recording = false
            audioRecord = null
            runCatching { recorder.release() }
            voiceRecorderPolicy.reset()
            abandonVoiceRecorderAudioFocus()
            editorVoiceCaptureActive = false
            emitVoiceRecorderState("idle", "microphone_unavailable")
            toast("Could not start the microphone.")
            return
        }
        registerVoiceRecorderNoiseReceiver()
        startVoiceRecorderGuard()
        mainHandler.removeCallbacks(voiceRecorderTicker)
        mainHandler.post(voiceRecorderTicker)
        recordingThread = Thread {
            val buffer = ByteArray(minBuffer)
            while (
                recording ||
                (
                    voiceStopRequested &&
                        SystemClock.elapsedRealtime() < voiceTailDeadlineMs
                    )
            ) {
                if (recordingPaused) {
                    if (voiceStopRequested) break
                    runCatching { Thread.sleep(25L) }
                    continue
                }
                val count = recorder.read(buffer, 0, buffer.size)
                if (count > 0) {
                    synchronized(recordedPcm) {
                        recordedPcm.write(buffer, 0, count)
                    }
                    var energy = 0.0
                    val samples = count / 2
                    for (index in 0 until samples) {
                        val offset = index * 2
                        val raw = (
                            (buffer[offset].toInt() and 0xff) or
                                (buffer[offset + 1].toInt() shl 8)
                            ).toShort().toDouble()
                        energy += raw * raw
                    }
                    val level = if (samples > 0) {
                        (
                            Math.sqrt(energy / samples) / 32768.0
                            ).coerceIn(0.0, 1.0)
                    } else {
                        0.0
                    }
                    val now = SystemClock.elapsedRealtime()
                    if (level >= VOICE_AUDIBLE_RMS) {
                        voiceLastAudibleAtMs = now
                    }
                    if (
                        now - lastVoiceLevelEventAt >= 80L
                    ) {
                        lastVoiceLevelEventAt = now
                        mainHandler.post {
                            if (recording) {
                                emit(
                                    "onVoiceLevel",
                                    JSONObject().put("level", level),
                                )
                            }
                        }
                    }
                    if (
                        liveCaptionEnabled &&
                        captionGeneration == liveCaptionGeneration
                    ) {
                        val chunk = buffer.copyOf(count)
                        if (!liveCaptionQueue.offer(chunk)) {
                            liveCaptionQueue.clear()
                            liveCaptionQueue.offer(chunk)
                        }
                    }
                    if (
                        voiceStopRequested &&
                        now >= voiceTailDeadlineMs
                    ) {
                        break
                    }
                } else if (count < 0 && !recordingPaused) {
                    mainHandler.post {
                        finishVoiceRecordingAutomatically(
                            "microphone_unavailable",
                        )
                    }
                    break
                }
            }
        }.also { it.start() }
        emitCommand(
            if (commandDictation) {
                "command-dictation-started"
            } else {
                "recording-started"
            },
        )
    }

    private fun startLiveVoiceCaptionWorker(generation: Int) {
        liveCaptionThread?.interrupt()
        liveCaptionThread = Thread({
            val session = runCatching {
                JournalOfflineTranscriber.openLiveCaption(
                    applicationContext,
                )
            }.getOrNull()
            if (session == null) {
                mainHandler.post {
                    if (
                        generation == liveCaptionGeneration &&
                        liveCaptionEnabled
                    ) {
                        emit(
                            "onVoiceCaption",
                            JSONObject().put("available", false),
                        )
                    }
                }
                return@Thread
            }
            var lastCaption = ""
            try {
                while (
                    liveCaptionEnabled &&
                    generation == liveCaptionGeneration
                ) {
                    val chunk = liveCaptionQueue.poll(
                        80,
                        TimeUnit.MILLISECONDS,
                    ) ?: continue
                    val caption = runCatching {
                        session.accept(chunk)
                    }.getOrNull().orEmpty()
                    if (
                        caption.isNotBlank() &&
                        caption != lastCaption
                    ) {
                        lastCaption = caption
                        mainHandler.post {
                            if (
                                recording &&
                                liveCaptionEnabled &&
                                generation == liveCaptionGeneration
                            ) {
                                emit(
                                    "onVoiceCaption",
                                    JSONObject()
                                        .put("text", caption)
                                        .put("final", false),
                                )
                            }
                        }
                    }
                }
            } catch (_: InterruptedException) {
                // Recording finished or was cancelled.
            } finally {
                runCatching { session.close() }
            }
        }, "journal-live-voice-caption").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopLiveVoiceCaption() {
        liveCaptionEnabled = false
        liveCaptionGeneration += 1
        liveCaptionQueue.clear()
        liveCaptionThread?.interrupt()
        liveCaptionThread = null
    }

    private fun stopRecordingIfNeeded(
        deliver: Boolean,
        addToDraft: Boolean = true,
        replaceExistingVoice: Boolean = true,
    ): File? {
        if (!recording && audioRecord == null) return null
        mainHandler.removeCallbacks(voiceRecorderTicker)
        stopVoiceRecorderGuard()
        abandonVoiceRecorderAudioFocus()
        unregisterVoiceRecorderNoiseReceiver()
        val stopNow = SystemClock.elapsedRealtime()
        voiceTailDeadlineMs = if (recordingPaused) {
            stopNow
        } else {
            voiceRecorderPolicy.tailCaptureEndMs(
                stopNow,
                voiceLastAudibleAtMs,
            )
        }
        voiceStopRequested = true
        stopLiveVoiceCaption()
        recording = false
        recordingPaused = false
        runCatching { recordingThread?.join(1_800) }
        recordingThread = null
        voiceStopRequested = false
        voiceTailDeadlineMs = 0L
        audioRecord?.let { recorder ->
            runCatching { recorder.stop() }
            recorder.release()
        }
        audioRecord = null
        val pcm = synchronized(recordedPcm) { recordedPcm.toByteArray() }
        if (pcm.size < WavWriter.SAMPLE_RATE / 4) {
            voiceRecorderPolicy.reset()
            if (deliver) toast("The recording is too short.")
            return null
        }
        val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
        val file = File(folder, "voice-${UUID.randomUUID()}.wav")
        WavWriter.writePcm16(file, pcm)
        val incoming = OutboxFile(
            file.absolutePath,
            "voice.wav",
            "audio/wav",
        )
        if (addToDraft) {
            val updated = JournalVoiceDraftPolicy.updated(
                existing = synchronized(draftLock) { draftFiles.toList() },
                incoming = incoming,
                replaceExistingVoice = replaceExistingVoice,
            )
            synchronized(draftLock) {
                draftFiles.clear()
                draftFiles.addAll(updated)
            }
            if (deliver) {
                emit(
                    "onDraft",
                    draftPayload("").put(
                        "incoming",
                        JSONArray().put(outboxFilePayload(incoming)),
                    ),
                )
            }
        }
        if (deliver && !addToDraft) emit("onDraft", draftPayload(""))
        voiceRecorderPolicy.reset()
        return file
    }

    private fun voiceAudioSha256(file: File): String? {
        val contentAddress = JournalMediaFiles.contentAddressSha256(
            file.absolutePath,
        )?.lowercase()?.takeIf {
            Regex("[0-9a-f]{64}").matches(it)
        }
        if (contentAddress != null) return contentAddress
        return runCatching {
            JournalMediaFiles.sha256(file).lowercase()
        }.getOrNull()?.takeIf {
            Regex("[0-9a-f]{64}").matches(it)
        }
    }

    private fun voiceDurationMs(file: File): Long {
        val pcmBytes = (file.length() - 44L).coerceAtLeast(0L)
        return pcmBytes * 1_000L / (
            WavWriter.SAMPLE_RATE.toLong() * 2L
            )
    }

    private fun saveOriginalVoiceTranscript(
        file: File,
        text: String,
        engine: String,
        segments: List<JournalVoiceTranscriptSegment> = emptyList(),
    ): JournalVoiceTranscriptRecord? {
        val key = voiceAudioSha256(file) ?: return null
        return runCatching {
            voiceTranscriptStore.saveOriginal(
                audioSha256 = key,
                originalText = text,
                segments = segments,
                engine = engine,
                durationMs = voiceDurationMs(file),
            )
        }.getOrNull()
    }

    private fun originalTranscriptJson(
        record: JournalVoiceTranscriptRecord,
    ): JSONObject = JSONObject()
        .put("available", true)
        .put("audioSha256", record.audioSha256)
        .put("originalText", record.originalText)
        .put("engine", record.engine)
        .put("durationMs", record.durationMs)
        .put("segments", voiceSegmentsJson(record.segments))

    private fun voiceSegmentsJson(
        segments: List<JournalVoiceTranscriptSegment>,
    ): JSONArray = JSONArray().apply {
        segments.forEach { segment ->
            put(
                JSONObject()
                    .put("startMs", segment.startMs)
                    .put("endMs", segment.endMs)
                    .put("text", segment.text),
            )
        }
    }

    private fun requestOriginalTranscript(
        attachmentId: String,
        localPath: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val file = localAudioFile(localPath)
                ?: audioCacheFile(attachmentId)
            val key = file?.let(::voiceAudioSha256)
            val record = key?.let(voiceTranscriptStore::get)
            val payload = if (record == null) {
                JSONObject()
                    .put("available", false)
                    .put("attachmentId", attachmentId)
                    .put("requestId", requestId)
            } else {
                originalTranscriptJson(record)
                    .put("attachmentId", attachmentId)
                    .put("requestId", requestId)
                    .put("localPath", file?.absolutePath.orEmpty())
            }
            emit("onOriginalTranscript", payload)
        }
    }

    private fun transcribeCurrentVoice() {
        val voice = synchronized(draftLock) {
            draftFiles.firstOrNull { it.mimeType == "audio/wav" }
        } ?: return
        emitCommand("transcribing")
        ioExecutor.execute {
            val local = runCatching {
                JournalOfflineTranscriber.transcribeDetailed(
                    applicationContext,
                    File(voice.path),
                )
            }
            local.getOrNull()?.takeIf {
                it.text.isNotBlank()
            }?.let { transcription ->
                val text = transcription.text
                val file = File(voice.path)
                val original = saveOriginalVoiceTranscript(
                    file = file,
                    text = text,
                    engine = "vosk",
                    segments = transcription.segments,
                )
                emit(
                    "onTranscript",
                    JSONObject()
                        .put("text", text)
                        .put("original", true)
                        .put(
                            "originalTranscript",
                            original?.let(::originalTranscriptJson)
                                ?: JSONObject.NULL,
                        ),
                )
                return@execute
            }
            val message = local.exceptionOrNull()?.message
                ?: "On-device transcription could not read this recording. The audio is still saved."
            toast(message)
            emit(
                "onVoiceTranscriptError",
                JSONObject().put("message", message),
            )
        }
    }

    private fun refineCurrentVoice() {
        val voice = synchronized(draftLock) {
            draftFiles.firstOrNull { it.mimeType == "audio/wav" }
        } ?: return
        if (!JournalSenseVoiceTranscriber.isAvailable(this)) {
            emit(
                "onVoiceRefineResult",
                JSONObject().put(
                    "error",
                    "SenseVoice model is not installed on this phone.",
                ),
            )
            return
        }
        val file = File(voice.path)
        ioExecutor.execute {
            runCatching {
                JournalSenseVoiceTranscriber.transcribeDetailed(
                    applicationContext,
                    file,
                )
            }.fold(
                onSuccess = { transcription ->
                    val text = transcription.text
                    val current = synchronized(draftLock) {
                        draftFiles.firstOrNull {
                            it.mimeType == "audio/wav"
                        }?.path
                    }
                    if (current == file.absolutePath && text.isNotBlank()) {
                        emit(
                            "onVoiceRefineResult",
                            JSONObject()
                                .put("text", text)
                                .put("refined", true)
                                .put(
                                    "segments",
                                    voiceSegmentsJson(
                                        transcription.segments,
                                    ),
                                ),
                        )
                    }
                },
                onFailure = {
                    val current = synchronized(draftLock) {
                        draftFiles.firstOrNull {
                            it.mimeType == "audio/wav"
                        }?.path
                    }
                    if (current == file.absolutePath) {
                        emit(
                            "onVoiceRefineResult",
                            JSONObject().put(
                                "error",
                                "On-device SenseVoice refinement failed.",
                            ),
                        )
                    }
                },
            )
        }
    }

    private fun localVideoThumbnail(video: File): ByteArray {
        require(video.isFile && video.length() > 0L) {
            "Video is unavailable."
        }
        val retriever = android.media.MediaMetadataRetriever()
        var bitmap: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            retriever.setDataSource(video.absolutePath)
            val durationMs = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: 0L
            val frameTimeUs = (
                if (durationMs >= 3_000L) 1_000L else 0L
                ) * 1_000L
            bitmap = retriever.getFrameAtTime(
                frameTimeUs,
                android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            ) ?: error("Video frame is unavailable.")
            val source = bitmap
            val maxWidth = 720
            scaled = if (source.width > maxWidth) {
                val height = (source.height.toDouble() * maxWidth / source.width)
                    .toInt()
                    .coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, maxWidth, height, true)
            } else {
                source
            }
            ByteArrayOutputStream().use { output ->
                check(scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                    "Could not encode video thumbnail."
                }
                output.toByteArray()
            }
        } finally {
            if (scaled != null && scaled !== bitmap) scaled.recycle()
            bitmap?.recycle()
            retriever.release()
        }
    }

    private fun submitText(body: String, tagsJson: String) {
        submitText(
            body,
            tagsJson,
            synchronized(draftLock) { draftFiles.toList() },
            "",
        )
    }

    private fun submitTextForDate(
        body: String,
        tagsJson: String,
        dateKey: String,
    ) {
        val requestedDate = runCatching {
            LocalDate.parse(dateKey.trim())
        }.getOrNull() ?: return
        val createdAt = if (requestedDate == LocalDate.now()) {
            JournalProtocol.nowIso()
        } else {
            requestedDate
                .atTime(12, 0)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toString()
        }
        submitText(
            body,
            tagsJson,
            emptyList(),
            "",
            createdAt = createdAt,
        )
    }

    private fun submitEditorEntry(
        body: String,
        tagsJson: String,
        draftFilesJson: String,
        requestId: String,
        bodyHtml: String = "",
        themeId: String = "sakura-paper",
        bodyDocumentJson: String = "",
    ) {
        val requested = runCatching { JSONArray(draftFilesJson) }
            .getOrDefault(JSONArray())
        val files = (0 until requested.length()).mapNotNull { index ->
            val file = requested.optJSONObject(index) ?: return@mapNotNull null
            val path = file.optString("path")
            val source = File(path)
            if (!source.isFile || source.length() <= 0L) return@mapNotNull null
            OutboxFile(
                path = source.absolutePath,
                name = file.optString("name", source.name),
                mimeType = file.optString(
                    "mimeType",
                    "application/octet-stream",
                ),
            )
        }
        submitText(
            body,
            tagsJson,
            files,
            requestId,
            bodyHtml,
            themeId,
            bodyDocumentJson = bodyDocumentJson,
        )
    }

    private fun submitEditorEntryHtml(
        body: String,
        bodyHtml: String,
        tagsJson: String,
        draftFilesJson: String,
        requestId: String,
        themeId: String,
        bodyDocumentJson: String = "",
    ) {
        submitEditorEntry(
            body,
            tagsJson,
            draftFilesJson,
            requestId,
            bodyHtml,
            themeId,
            bodyDocumentJson,
        )
    }

    private fun submitText(
        body: String,
        tagsJson: String,
        files: List<OutboxFile>,
        editorRequestId: String,
        bodyHtml: String = "",
        themeId: String = "sakura-paper",
        bodyDocumentJson: String = "",
        createdAt: String = JournalProtocol.nowIso(),
    ) {
        if (body.isBlank() && files.isEmpty()) {
            return
        }
        val tags = runCatching {
            val array = JSONArray(tagsJson)
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
        val kind = JournalComposerPolicy.entryKind(body, files)
        val clientEntryId = UUID.randomUUID().toString()
        timelineScheduler.markPostSubmitted(clientEntryId)
        val normalizedBody = body.replace(
            Regex("""attachment:draft-(\d+)"""),
        ) { match ->
            val index = match.groupValues[1].toIntOrNull() ?: -1
            if (index in files.indices) {
                "attachment:local-$clientEntryId-$index"
            } else {
                match.value
            }
        }
        val queued = outbox.enqueue(
            kind,
            normalizedBody.trim(),
            tags,
            files,
            createdAt = createdAt,
            clientEntryId = clientEntryId,
        )
        val replacementPaths = files.zip(queued.files)
            .associate { (source, persisted) ->
                source.path to persisted.path
            }
        if (bodyHtml.isNotBlank()) {
            val normalizedHtml = JournalHtmlDraftNormalizer.normalize(
                bodyHtml,
                clientEntryId,
                replacementPaths = replacementPaths,
            )
            localMetadataStore.setBodyHtml(
                clientEntryId,
                clientEntryId,
                normalizedHtml,
            )
        }
        if (bodyDocumentJson.isNotBlank()) {
            val normalizedDocument =
                JournalDocumentDraftNormalizer.normalize(
                    bodyDocumentJson,
                    clientEntryId,
                    replacementPaths = replacementPaths,
                )
            if (normalizedDocument != null) {
                localMetadataStore.setBodyDocument(
                    clientEntryId,
                    clientEntryId,
                    normalizedDocument,
                )
            }
        }
        localMetadataStore.setThemeId(
            clientEntryId,
            clientEntryId,
            themeId,
        )
        scheduleSafetyBackup()
        synchronized(draftLock) { draftFiles.clear() }
        emit("onDraft", draftPayload(""))
        deliverState()
        val timelineScheduled = loadTimelineWithLocalCallback {
            timelineScheduler.markPostVisible(clientEntryId)
            if (editorRequestId.isNotBlank()) {
                emit(
                    "onEditorSubmitted",
                    JSONObject()
                        .put("requestId", editorRequestId)
                        .put("error", ""),
                )
            }
        }
        if (!timelineScheduled && editorRequestId.isNotBlank()) {
            emit(
                "onEditorSubmitted",
                JSONObject()
                    .put("requestId", editorRequestId)
                    .put("error", ""),
            )
        }
        ioExecutor.execute {
            val needsReschedule = runCatching {
                JournalSyncRunner.sync(applicationContext)
            }.getOrDefault(true)
            if (needsReschedule) {
                JournalSyncJobService.schedule(this)
            }
            mainHandler.post {
                deliverState()
                loadTimeline()
            }
        }
    }

    private fun agentDraftJson(
        draft: JournalAgentDraft,
        includeBody: Boolean = true,
    ): JSONObject = JSONObject()
        .put("id", draft.id)
        .put("kind", draft.kind)
        .put("status", draft.status)
        .put("clientId", draft.clientId)
        .put("clientName", draft.clientName)
        .put("targetEntryId", draft.targetEntryId)
        .put("title", draft.title)
        .put("tags", JSONArray(draft.tags))
        .put("summary", draft.summary)
        .put("localDate", draft.localDate)
        .put("createdAt", draft.createdAt)
        .put("appliedEntryId", draft.appliedEntryId)
        .put("appliedAt", draft.appliedAt ?: JSONObject.NULL)
        .apply {
            if (includeBody) {
                put("contentMarkdown", draft.contentMarkdown)
            }
        }

    private fun agentDraftPreview(draftId: String): JSONObject {
        val draft = agentDraftStore.get(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "Agent draft not found.")
        val current = if (draft.kind == "edit") {
            findLocalTimelineEntry(draft.targetEntryId)
        } else {
            null
        }
        val conflict = draft.kind == "edit" && (
            current == null ||
                JournalAgentDraftProtocol.entryRevision(current) !=
                draft.baseRevision ||
                agentDraftEntryHash(current) != draft.baseContentHash
            )
        return JSONObject()
            .put("ok", true)
            .put("draft", agentDraftJson(draft))
            .put(
                "before",
                current?.let {
                    JSONObject()
                        .put(
                            "body",
                            it.optString("body")
                                .ifBlank {
                                    it.optString("transcript")
                                },
                        )
                        .put(
                            "tags",
                            it.optJSONArray("tags") ?: JSONArray(),
                        )
                        .put(
                            "revision",
                            JournalAgentDraftProtocol.entryRevision(it),
                        )
                } ?: JSONObject.NULL,
            )
            .put("conflict", conflict)
            .put(
                "error",
                if (conflict) {
                    "This post changed after the Agent draft was created."
                } else {
                    ""
                },
            )
    }

    private fun applyAgentDraft(
        draftId: String,
        bodyHtml: String,
    ): JSONObject {
        val draft = agentDraftStore.get(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "Agent draft not found.")
        if (draft.status != "draft") {
            return JSONObject()
                .put("ok", false)
                .put("error", "This Agent draft is no longer pending.")
        }
        if (draft.kind == "edit") {
            val editingEntry = findLocalTimelineEntry(draft.targetEntryId)
            val editingClientId = editingEntry
                ?.optString("client_entry_id")
                .orEmpty()
            if (
                JournalEditingSessionRegistry.blocksEntry(
                    draft.targetEntryId,
                    editingClientId,
                )
            ) {
                return JSONObject()
                    .put("ok", false)
                    .put("conflict", true)
                    .put(
                        "error",
                        "This post is open in the editor. Close that edit before applying an Agent draft.",
                    )
            }
        }
        val appliedBody = materializeAgentDraftBody(draft)
        val undo = JSONObject()
        val resultEntryId: String
        val resultClientEntryId: String
        if (draft.kind == "new") {
            val clientEntryId = "agent-${draft.id}"
            val createdAt = runCatching {
                LocalDate.parse(draft.localDate)
                    .atTime(12, 0)
                    .atZone(ZoneId.of("Asia/Shanghai"))
                    .toInstant()
                    .toString()
            }.getOrDefault(JournalProtocol.nowIso())
            outbox.enqueue(
                "text",
                appliedBody,
                draft.tags,
                emptyList(),
                createdAt = createdAt,
                clientEntryId = clientEntryId,
            )
            if (bodyHtml.isNotBlank()) {
                localMetadataStore.setBodyHtml(
                    clientEntryId,
                    clientEntryId,
                    bodyHtml,
                )
                localMetadataStore.clearBodyDocument(
                    clientEntryId,
                    clientEntryId,
                )
            }
            localMetadataStore.setThemeId(
                clientEntryId,
                clientEntryId,
                "sakura-paper",
            )
            resultEntryId = "local-$clientEntryId"
            resultClientEntryId = clientEntryId
            undo.put("kind", "new")
                .put("entryId", resultEntryId)
                .put("clientEntryId", clientEntryId)
        } else {
            val entry = findLocalTimelineEntry(draft.targetEntryId)
                ?: return JSONObject()
                    .put("ok", false)
                    .put(
                        "error",
                        "The target post is no longer available.",
                    )
            val revision = JournalAgentDraftProtocol.entryRevision(entry)
            val hash = agentDraftEntryHash(entry)
            if (
                revision != draft.baseRevision ||
                hash != draft.baseContentHash
            ) {
                return JSONObject()
                    .put("ok", false)
                    .put("conflict", true)
                    .put(
                        "error",
                        "This post changed after the Agent draft was created.",
                    )
            }
            val clientEntryId = entry.optString("client_entry_id")
                .ifBlank { entry.optString("id") }
            val previousBody = entry.optString("body")
                .ifBlank { entry.optString("transcript") }
            val previousTags = entry.optJSONArray("tags") ?: JSONArray()
            val previousBodyHtml = entry.optString("body_html")
            val previousTheme = entry.optString("theme_id")
                .ifBlank { "sakura-paper" }
            undo.put("kind", "edit")
                .put("entryId", draft.targetEntryId)
                .put("clientEntryId", clientEntryId)
                .put("body", previousBody)
                .put("tags", previousTags)
                .put("bodyHtml", previousBodyHtml)
                .put("themeId", previousTheme)
                .put("revision", revision)
            findLocalTimelineEntry(draft.targetEntryId)?.let(
                versionStore::snapshot,
            )
            if (entry.optBoolean("local_pending")) {
                outbox.updatePendingText(
                    clientEntryId,
                    appliedBody,
                    draft.tags,
                )
            } else {
                outbox.queueEdit(
                    draft.targetEntryId,
                    appliedBody,
                    draft.tags,
                    revision,
                )
            }
            if (bodyHtml.isBlank()) {
                localMetadataStore.clearBodyHtml(
                    draft.targetEntryId,
                    clientEntryId,
                )
            } else {
                localMetadataStore.setBodyHtml(
                    draft.targetEntryId,
                    clientEntryId,
                    bodyHtml,
                )
            }
            localMetadataStore.clearBodyDocument(
                draft.targetEntryId,
                clientEntryId,
            )
            resultEntryId = draft.targetEntryId
            resultClientEntryId = clientEntryId
        }
        val applied = agentDraftStore.markApplied(
            id = draft.id,
            appliedEntryId = resultEntryId,
            appliedClientEntryId = resultClientEntryId,
            undo = undo,
        ) ?: return JSONObject()
            .put("ok", false)
            .put("error", "The Agent draft changed before it was applied.")
        scheduleSafetyBackup()
        loadTimeline()
        JournalSyncJobService.schedule(this)
        return JSONObject()
            .put("ok", true)
            .put("draft", agentDraftJson(applied))
            .put("entryId", resultEntryId)
    }

    private fun undoAgentDraft(draftId: String): JSONObject {
        val draft = agentDraftStore.get(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "Agent draft not found.")
        val undo = agentDraftStore.peekUndo(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "This Agent draft has no Undo state.")
        if (undo.optString("kind") == "new") {
            val clientEntryId = undo.optString("clientEntryId")
            val trashed = outbox.trashLocal(clientEntryId)
            if (trashed == null) {
                val entryId = undo.optString("entryId")
                val current = findLocalTimelineEntry(entryId)
                    ?: findTimelineEntryByClientId(clientEntryId)
                if (current == null) {
                    return JSONObject()
                        .put("ok", false)
                        .put("error", "The applied post was not found.")
                }
                deleteJournalEntry(current.optString("id"), "")
            }
        } else {
            val entryId = undo.optString("entryId")
            val clientEntryId = undo.optString("clientEntryId")
            val current = findLocalTimelineEntry(entryId)
                ?: findTimelineEntryByClientId(clientEntryId)
                ?: return JSONObject()
                    .put("ok", false)
                    .put("error", "The edited post was not found.")
            val body = undo.optString("body")
            val tags = undo.optJSONArray("tags")
                ?.let { array ->
                    buildList {
                        for (index in 0 until array.length()) {
                            array.optString(index)
                                .takeIf(String::isNotBlank)
                                ?.let(::add)
                        }
                    }
                }
                .orEmpty()
            if (current.optBoolean("local_pending")) {
                outbox.updatePendingText(
                    clientEntryId,
                    body,
                    tags,
                )
            } else {
                outbox.queueEdit(
                    current.optString("id"),
                    body,
                    tags,
                    JournalAgentDraftProtocol.entryRevision(current),
                )
            }
            val bodyHtml = undo.optString("bodyHtml")
            if (bodyHtml.isBlank()) {
                localMetadataStore.clearBodyHtml(
                    current.optString("id"),
                    clientEntryId,
                )
            } else {
                localMetadataStore.setBodyHtml(
                    current.optString("id"),
                    clientEntryId,
                    bodyHtml,
                )
            }
            localMetadataStore.clearBodyDocument(
                current.optString("id"),
                clientEntryId,
            )
            localMetadataStore.setThemeId(
                current.optString("id"),
                clientEntryId,
                undo.optString("themeId").ifBlank {
                    "sakura-paper"
                },
            )
            versionStore.snapshot(current)
        }
        val updated = agentDraftStore.markUndone(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "This Undo state was already consumed.")
        scheduleSafetyBackup()
        loadTimeline()
        JournalSyncJobService.schedule(this)
        return JSONObject()
            .put("ok", true)
            .put("draft", agentDraftJson(updated))
    }

    private fun undoYingMutation(
        runId: String,
        callId: String,
    ): JSONObject = runCatching {
        yingMutationUndoService.undoOne(runId, callId)
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put(
                "error",
                it.message ?: "Could not undo this Ying change.",
            )
    }

    private fun skipYingMutation(
        runId: String,
        callId: String,
    ): JSONObject = runCatching {
        yingMutationUndoService.skipOne(runId, callId)
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("skipped", 0)
            .put(
                "error",
                it.message ?: "Could not skip this Ying change.",
            )
    }

    private fun skipYingRun(runId: String): JSONObject = runCatching {
        yingMutationUndoService.skipRun(runId)
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("skipped", 0)
            .put(
                "error",
                it.message ?: "Could not skip these Ying changes.",
            )
    }

    private fun applyYingDangerousMutation(
        runId: String,
        callId: String,
    ): JSONObject = runCatching {
        yingMutationUndoService.applyDangerous(runId, callId)
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put(
                "error",
                it.message ?: "Could not apply this Ying change.",
            )
    }

    private fun undoYingRun(runId: String): JSONObject = runCatching {
        yingMutationUndoService.undoRun(runId)
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put(
                "error",
                it.message ?: "Could not undo this Ying run.",
            )
    }

    private fun applyYingCalendarEvent(
        runId: String,
        callId: String,
        date: String,
        text: String,
        requestId: String,
    ): JSONObject = runCatching {
        yingTaskCalendarMutations.applyCalendarEvent(
            runId,
            callId,
            date,
            text,
        ).also {
            mainHandler.post { emitCalendarEvents(requestId) }
        }
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put(
                "error",
                it.message ?: "Could not add the calendar event.",
            )
    }

    private fun applyYingCalendarDeletion(
        runId: String,
        callId: String,
        eventId: String,
        requestId: String,
    ): JSONObject = runCatching {
        yingTaskCalendarMutations.applyCalendarDeletion(
            runId,
            callId,
            eventId,
        ).also {
            mainHandler.post { emitCalendarEvents(requestId) }
        }
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put(
                "error",
                it.message ?: "Could not delete the calendar event.",
            )
    }

    private fun applyYingTask(
        runId: String,
        callId: String,
        title: String,
        dueAt: String,
    ): JSONObject = runCatching {
        yingTaskCalendarMutations.applyTask(
            runId,
            callId,
            title,
            dueAt,
        ).also { payload ->
            mainHandler.post {
                emit(
                    "onJournalTaskCreated",
                    JSONObject()
                        .put("task", payload.optJSONObject("task"))
                        .put("error", ""),
                )
            }
        }
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("error", it.message ?: "Could not create the task.")
    }

    private fun applyYingTaskCompletion(
        runId: String,
        callId: String,
        taskKey: String,
        done: Boolean,
    ): JSONObject = runCatching {
        yingTaskCalendarMutations.applyTaskCompletion(
            runId,
            callId,
            taskKey,
            done,
        ).also {
            mainHandler.post {
                emit(
                    "onJournalTaskUpdated",
                    JSONObject()
                        .put("key", taskKey)
                        .put("done", done),
                )
            }
        }
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("error", it.message ?: "Could not update the task.")
    }

    private fun applyYingTaskDeletion(
        runId: String,
        callId: String,
        taskKey: String,
    ): JSONObject = runCatching {
        yingTaskCalendarMutations.applyTaskDeletion(
            runId,
            callId,
            taskKey,
        ).also {
            mainHandler.post {
                emit(
                    "onJournalTaskUpdated",
                    JSONObject()
                        .put("key", taskKey)
                        .put("removed", true),
                )
            }
        }
    }.getOrElse {
        JSONObject()
            .put("ok", false)
            .put("error", it.message ?: "Could not delete the task.")
    }

    private fun discardAgentDraft(draftId: String): JSONObject {
        val draft = agentDraftStore.discard(draftId)
            ?: return JSONObject()
                .put("ok", false)
                .put("error", "This Agent draft cannot be discarded.")
        return JSONObject()
            .put("ok", true)
            .put("draft", agentDraftJson(draft))
    }

    private fun materializeAgentDraftBody(
        draft: JournalAgentDraft,
    ): String {
        val body = draft.contentMarkdown.trim()
        if (
            draft.kind != "new" ||
            draft.title.isBlank() ||
            body.trimStart().startsWith("#")
        ) {
            return body
        }
        return "# ${draft.title.trim()}\n\n$body"
    }

    private fun agentDraftEntryHash(entry: JSONObject): String {
        return JournalAgentDraftProtocol.entryContentHash(entry)
    }

    private fun findTimelineEntryByClientId(
        clientEntryId: String,
    ): JSONObject? {
        if (clientEntryId.isBlank()) return null
        val items = localTimelinePayload()
            .optJSONArray("items")
            ?: return null
        return findTimelineEntryByClientId(items, clientEntryId)
    }

    private fun findTimelineEntryByClientId(
        items: JSONArray,
        clientEntryId: String,
    ): JSONObject? {
        if (clientEntryId.isBlank()) return null
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            if (entry.optString("client_entry_id") == clientEntryId) {
                return entry
            }
        }
        return null
    }

    private fun findSyncedTimelineEntryByClientId(
        clientEntryId: String,
    ): JSONObject? {
        if (clientEntryId.isBlank()) return null
        val local = findTimelineEntryByClientId(clientEntryId)
        if (local != null && !local.optBoolean("local_pending", false)) {
            return local
        }
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured) return local
        return runCatching {
            val remote = JournalApiClient(settings).timeline()
            outbox.replaceTimelineSnapshot(
                outbox.withoutPendingDeletes(remote),
            )
            findTimelineEntryByClientId(clientEntryId)
        }.getOrNull() ?: local
    }

    private fun loadTimeline() {
        loadTimelineWithLocalCallback(null)
    }

    private fun scheduleLegacyDraftRecovery() {
        if (!legacyDraftRecoveryStarted.compareAndSet(false, true)) return
        mediaExecutor.execute {
            val repaired = runCatching {
                recoverLegacyDraftAttachments()
            }.onFailure {
                Log.w(TAG, "Legacy draft attachment recovery failed", it)
            }.getOrDefault(0)
            if (repaired > 0) {
                scheduleSafetyBackup()
                JournalSyncJobService.schedule(this)
                mainHandler.post { loadTimeline() }
            }
        }
    }

    private fun recoverLegacyDraftAttachments(): Int {
        val payload = outbox.cachedTimelineSnapshot()
        val items = payload.optJSONArray("items") ?: return 0
        var repaired = 0
        for (itemIndex in 0 until items.length()) {
            val item = items.optJSONObject(itemIndex) ?: continue
            val entryId = item.optString("id").trim()
            if (entryId.isBlank()) continue
            val clientEntryId = item.optString("client_entry_id")
                .trim()
                .ifBlank { entryId }
            val body = item.optString("body")
            val bodyHtml = localMetadataStore.bodyHtmlFor(
                entryId,
                clientEntryId,
            )
            if (
                bodyHtml.contains("/cache/journal-drafts/") &&
                repairCachedLocalAttachmentPaths(
                    entryId,
                    clientEntryId,
                    bodyHtml,
                )
            ) {
                repaired += 1
            }
            if (
                !body.contains("attachment:draft-") &&
                !bodyHtml.contains("draft-")
            ) {
                continue
            }
            val references = JournalLegacyDraftRecovery.references(
                body,
                bodyHtml,
            )
            if (references.isEmpty()) continue

            val existingAttachments = buildList {
                val array = item.optJSONArray("attachments")
                    ?: JSONArray()
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let(::add)
                }
            }
            val draftIds = linkedMapOf<Int, String>()
            val recovered = mutableListOf<RecoveredDraftAttachment>()
            references.forEach { (index, reference) ->
                val matched = existingAttachments.firstOrNull {
                    val id = it.optString("id").trim()
                    id.isNotBlank() &&
                        !id.startsWith("draft-") &&
                        reference.fileName.isNotBlank() &&
                        it.optString("file_name") == reference.fileName
                } ?: existingAttachments.getOrNull(index)?.takeIf {
                    val id = it.optString("id").trim()
                    id.isNotBlank() &&
                        !id.startsWith("draft-") &&
                        (
                            reference.fileName.isBlank() ||
                                it.optString("file_name") ==
                                reference.fileName
                            )
                }
                if (matched != null) {
                    draftIds[index] = matched.optString("id").trim()
                    return@forEach
                }
                val source = resolveLocalFile(reference.sourcePath)
                    ?.takeIf { it.isFile && it.length() > 0L }
                    ?: return@forEach
                val stableId = "local-$clientEntryId-$index"
                draftIds[index] = stableId
                recovered += RecoveredDraftAttachment(
                    draftIndex = index,
                    attachmentId = stableId,
                    sourcePath = reference.sourcePath,
                    file = OutboxFile(
                        path = source.absolutePath,
                        name = reference.fileName.ifBlank {
                            source.name
                        },
                        mimeType = normalizedMime(
                            source,
                            reference.mimeHint,
                        ),
                    ),
                )
            }
            if (draftIds.isEmpty()) continue

            val persisted = if (recovered.isNotEmpty()) {
                runCatching {
                    outbox.persistEditorAttachments(
                        entryId,
                        recovered.map(RecoveredDraftAttachment::file),
                    )
                }.getOrNull() ?: emptyList()
            } else {
                emptyList()
            }
            val persistedByIndex =
                if (persisted.size == recovered.size) {
                    recovered.zip(persisted)
                        .associate { (reference, file) ->
                            reference.draftIndex to file
                        }
                } else {
                    recovered.forEach {
                        draftIds.remove(it.draftIndex)
                    }
                    emptyMap()
                }
            if (draftIds.isEmpty()) continue

            val replacementPaths = recovered
                .mapNotNull { reference ->
                    val persistedFile =
                        persistedByIndex[reference.draftIndex]
                            ?: return@mapNotNull null
                    val sourcePath = reference.sourcePath
                    if (sourcePath == persistedFile.path) {
                        null
                    } else {
                        sourcePath to persistedFile.path
                    }
                }
                .toMap()

            val localAttachments =
                localMetadataStore.localAttachmentsFor(
                    entryId,
                    clientEntryId,
                )
            val knownLocalIds = buildSet {
                for (index in 0 until localAttachments.length()) {
                    localAttachments.optJSONObject(index)
                        ?.optString("id")
                        ?.takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            var localChanged = false
            recovered.forEach { reference ->
                if (reference.attachmentId in knownLocalIds) {
                    return@forEach
                }
                val persistedFile =
                    persistedByIndex[reference.draftIndex]
                        ?: return@forEach
                localAttachments.put(
                    localAttachmentPayload(
                        reference.attachmentId,
                        persistedFile,
                    ),
                )
                localChanged = true
            }
            if (localChanged) {
                localMetadataStore.setLocalAttachments(
                    entryId,
                    clientEntryId,
                    localAttachments,
                )
            }

            val rewrittenHtml = if (bodyHtml.isNotBlank()) {
                JournalLegacyDraftRecovery.rewriteHtml(
                    bodyHtml,
                    draftIds,
                    replacementPaths,
                )
            } else {
                ""
            }
            var changed = localChanged
            if (
                rewrittenHtml.isNotBlank() &&
                rewrittenHtml != bodyHtml
            ) {
                localMetadataStore.setBodyHtml(
                    entryId,
                    clientEntryId,
                    rewrittenHtml,
                )
                localMetadataStore.clearBodyDocument(
                    entryId,
                    clientEntryId,
                )
                changed = true
            }
            val rewrittenBody =
                JournalLegacyDraftRecovery.rewriteMarkdown(
                    body,
                    draftIds,
                )
            if (rewrittenBody != body) {
                val tags = buildList {
                    val array = item.optJSONArray("tags")
                        ?: JSONArray()
                    for (index in 0 until array.length()) {
                        array.optString(index)
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
                outbox.queueEdit(
                    entryId,
                    rewrittenBody,
                    tags,
                    item.optString("markdown_revision"),
                )
                changed = true
            }
            if (changed) repaired += 1
        }
        return repaired
    }

    private data class RecoveredDraftAttachment(
        val draftIndex: Int,
        val attachmentId: String,
        val sourcePath: String,
        val file: OutboxFile,
    )

    private fun repairCachedLocalAttachmentPaths(
        entryId: String,
        clientEntryId: String,
        bodyHtml: String,
    ): Boolean {
        val localAttachments =
            localMetadataStore.localAttachmentsFor(
                entryId,
                clientEntryId,
            )
        if (localAttachments.length() == 0) return false
        val sourcePaths =
            JournalLegacyDraftRecovery.pathsByAttachmentId(bodyHtml)
        val replacements = mutableMapOf<String, String>()
        for (index in 0 until localAttachments.length()) {
            val attachment = localAttachments.optJSONObject(index)
                ?: continue
            val id = attachment.optString("id").trim()
            val sourcePath = sourcePaths[id] ?: continue
            val durablePath = attachment.optString("local_path")
                .ifBlank { attachment.optString("cached_path") }
            if (
                durablePath.isNotBlank() &&
                durablePath != sourcePath &&
                File(durablePath).isFile
            ) {
                replacements[sourcePath] = durablePath
            }
        }
        if (replacements.isEmpty()) return false
        val rewritten = JournalLegacyDraftRecovery.rewriteHtml(
            bodyHtml,
            emptyMap(),
            replacements,
        )
        if (rewritten == bodyHtml) return false
        localMetadataStore.setBodyHtml(
            entryId,
            clientEntryId,
            rewritten,
        )
        localMetadataStore.clearBodyDocument(entryId, clientEntryId)
        return true
    }

    private fun isPhoneLocalAttachmentId(id: String): Boolean =
        id.startsWith("local-") || id.startsWith("draft-")

    private fun syncInstalledBuiltinSkills() {
        val catalog = YingSkillCatalog.list()
        for (index in 0 until catalog.length()) {
            val id = catalog.optJSONObject(index)
                ?.optString("id")
                ?.trim()
                .orEmpty()
            if (id.isBlank()) continue
            yingSkillStore.syncBuiltin(
                YingSkillCatalog.bundle(id).toString(),
            )
        }
    }

    private fun storeTimelineLatencyMetrics(
        metrics: JournalTimelineLatencyMetrics,
    ) {
        synchronized(timelineLatencyFileLock) {
            runCatching {
                val target = File(
                    filesDir,
                    "journal-timeline-latency.json",
                )
                val temporary = File(
                    filesDir,
                    "journal-timeline-latency.json.part",
                )
                temporary.writeText(
                    metrics.toJson().toString(),
                    Charsets.UTF_8,
                )
                if (!temporary.renameTo(target)) {
                    target.writeText(
                        metrics.toJson().toString(),
                        Charsets.UTF_8,
                    )
                    temporary.delete()
                }
            }
        }
    }

    private fun loadTimelineWithLocalCallback(
        onLocalLoaded: (() -> Unit)?,
    ): Boolean {
        synchronized(timelineLoadLock) {
            if (onLocalLoaded != null) {
                timelineLocalCallbacks.add(onLocalLoaded)
            }
            if (timelineLoadInFlight) {
                timelineReloadPending = true
                return true
            }
            timelineLoadInFlight = true
        }
        val scheduled = timelineScheduler.scheduleLocal {
            val local = runCatching { localTimelinePayload() }
            mainHandler.post {
                val callbacks: List<() -> Unit>
                synchronized(timelineLoadLock) {
                    timelineLoadInFlight = false
                    callbacks = timelineLocalCallbacks.toList()
                    timelineLocalCallbacks.clear()
                }
                local.onSuccess {
                    emit("onTimeline", it)
                }.onFailure {
                    Log.e(TAG, "Local timeline load failed", it)
                }
                callbacks.forEach { it() }
                refreshJournalWeatherIfNeeded()
                val reload = synchronized(timelineLoadLock) {
                    timelineReloadPending.also {
                        timelineReloadPending = false
                    }
                }
                if (reload) loadTimeline()
            }
            scheduleRemoteTimelineRefresh()
        }
        if (!scheduled) {
            synchronized(timelineLoadLock) {
                timelineLoadInFlight = false
                if (onLocalLoaded != null) {
                    timelineLocalCallbacks.remove(onLocalLoaded)
                }
            }
        }
        return scheduled
    }

    private fun scheduleRemoteTimelineRefresh() {
        timelineScheduler.scheduleRemote {
            if (
                backendOnline == false &&
                SystemClock.elapsedRealtime() <
                remoteTimelineRetryAfterMs
            ) {
                return@scheduleRemote
            }
            val settings = runCatching {
                JournalSettings.load(this)
            }.getOrElse {
                mainHandler.post {
                    backendOnline = false
                    deliverState()
                }
                return@scheduleRemote
            }
            if (!settings.isConfigured) {
                mainHandler.post {
                    backendOnline = false
                    deliverState()
                }
                return@scheduleRemote
            }
            runCatching {
                JournalApiClient(settings).timeline()
            }.onSuccess { payload ->
                backendOnline = true
                remoteTimelineBackoffMs = 0L
                remoteTimelineRetryAfterMs = 0L
                val filtered = outbox.withoutPendingDeletes(
                    JSONObject(payload.toString()),
                )
                outbox.replaceTimelineSnapshot(filtered)
                timelineScheduler.scheduleLocal {
                    val refreshed = runCatching {
                        localTimelinePayload()
                    }.getOrNull()
                    mainHandler.post {
                        if (refreshed != null) {
                            emit("onTimeline", refreshed)
                        }
                        deliverState()
                    }
                }
                scheduleTimelineMediaCache(filtered)
            }.onFailure { error ->
                backendOnline = false
                val nextBackoff = if (
                    remoteTimelineBackoffMs <= 0L
                ) {
                    15_000L
                } else {
                    minOf(remoteTimelineBackoffMs * 2L, 120_000L)
                }
                remoteTimelineBackoffMs = nextBackoff
                remoteTimelineRetryAfterMs =
                    SystemClock.elapsedRealtime() + nextBackoff
                mainHandler.post {
                    emit(
                        "onSyncStatus",
                        JSONObject()
                            .put("offline", true)
                            .put("message", error.message.orEmpty()),
                    )
                    deliverState()
                }
            }
        }
    }

    private fun scheduleTimelineMediaCache(payload: JSONObject) {
        timelineScheduler.scheduleMedia {
            cacheTimelineMedia(payload)
        }
    }

    private fun localDraftFile(path: String): File? {
        val root = File(cacheDir, "journal-drafts").canonicalFile
        val file = File(path).canonicalFile
        if (
            !file.path.startsWith(root.path + File.separator) ||
            !file.isFile
        ) {
            return null
        }
        return file
    }

    private fun localAudioFile(path: String): File? {
        val roots = listOf(
            File(cacheDir, "journal-drafts").canonicalFile,
            File(filesDir, "journal-audio").canonicalFile,
            File(filesDir, "journal-media").canonicalFile,
            File(filesDir, "journal-media-objects").canonicalFile,
            File(filesDir, "journal-outbox").canonicalFile,
        )
        val file = File(path).canonicalFile
        if (
            roots.none {
                file.path.startsWith(it.path + File.separator)
            } ||
            !file.isFile
        ) {
            return null
        }
        return file
    }

    private fun removeDraftFile(path: String) {
        val removed = synchronized(draftLock) {
            draftFiles.firstOrNull { it.path == path }?.also {
                draftFiles.remove(it)
            }
        } ?: return
        localDraftFile(removed.path)?.delete()
        emit("onDraft", draftPayload(""))
    }

    private fun emitPlaybackState(
        id: String,
        state: String,
        message: String? = null,
    ) {
        emit(
            "onPlaybackState",
            JSONObject()
                .put("id", id)
                .put("state", state)
                .apply {
                    if (!message.isNullOrBlank()) put("message", message)
                },
        )
    }

    private fun speakReview(payloadJson: String, period: String) {
        mainHandler.post {
            val payload = runCatching { JSONObject(payloadJson) }.getOrNull()
            if (payload == null) {
                emitReviewSpeech("error", "The review could not be read.")
                return@post
            }
            val script = JournalReviewSpeech.script(
                period = period,
                entryCount = payload.optInt("entry_count"),
                activeDays = payload.optInt("active_days"),
                summary = payload.optString("summary"),
                prompt = payload.optJSONArray("prompts")
                    ?.optString(0)
                    .orEmpty(),
            )
            if (script.isBlank()) {
                emitReviewSpeech("error", "There is no review to read.")
                return@post
            }
            reviewSpeech?.stop()
            pendingReviewSpeech = null
            activeReviewUtteranceId = ""
            releaseReviewAudio()
            val generation = ++reviewSpeechGeneration
            val settings = JournalSettings.load(this)
            if (
                Regex("[\\u3400-\\u9fff]").containsMatchIn(script) &&
                settings.isConfigured
            ) {
                pendingReviewSpeech = null
                activeReviewUtteranceId = ""
                reviewSpeech?.stop()
                releaseReviewAudio()
                emitReviewSpeech("preparing")
                ioExecutor.execute {
                    val file = runCatching {
                        JournalApiClient(settings).reviewSpeechToFile(
                            script,
                            File(cacheDir, "journal-review-tts"),
                        )
                    }.getOrElse {
                        mainHandler.post {
                            if (generation == reviewSpeechGeneration) {
                                speakReviewLocally(script)
                            }
                        }
                        return@execute
                    }
                    mainHandler.post {
                        if (generation == reviewSpeechGeneration) {
                            playReviewAudio(file)
                        }
                    }
                }
                return@post
            }
            speakReviewLocally(script)
        }
    }

    private fun speakReviewLocally(script: String) {
        if (reviewSpeech == null) {
            val engine = TextToSpeech(this) { status ->
                mainHandler.post {
                    if (status != TextToSpeech.SUCCESS) {
                        reviewSpeechReady = false
                        pendingReviewSpeech = null
                        emitReviewSpeech(
                            "error",
                            "The device speech service is unavailable.",
                        )
                        return@post
                    }
                    val locale = pendingReviewSpeech
                        ?.let(::reviewLocale)
                        ?: Locale.SIMPLIFIED_CHINESE
                    val language = reviewSpeech
                        ?.setLanguage(locale)
                        ?: TextToSpeech.LANG_NOT_SUPPORTED
                    if (
                        language == TextToSpeech.LANG_MISSING_DATA ||
                        language == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        reviewSpeechReady = false
                        pendingReviewSpeech = null
                        emitReviewSpeech(
                            "error",
                            "A Chinese device voice is not installed.",
                        )
                        return@post
                    }
                    reviewSpeech?.setSpeechRate(0.96f)
                    reviewSpeech?.setPitch(1.0f)
                    reviewSpeechReady = true
                    pendingReviewSpeech?.let { pending ->
                        pendingReviewSpeech = null
                        speakReviewNow(pending)
                    }
                }
            }
            engine.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId == activeReviewUtteranceId) {
                            emitReviewSpeech("playing")
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == activeReviewUtteranceId) {
                            activeReviewUtteranceId = ""
                            emitReviewSpeech("completed")
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == activeReviewUtteranceId) {
                            activeReviewUtteranceId = ""
                            emitReviewSpeech(
                                "error",
                                "The review could not be spoken.",
                            )
                        }
                    }
                },
            )
            reviewSpeech = engine
        }
        if (!reviewSpeechReady) {
            pendingReviewSpeech = script
            emitReviewSpeech("preparing")
        } else {
            speakReviewNow(script)
        }
    }

    private fun playReviewAudio(file: File) {
        releaseReviewAudio()
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        reviewAudioPlayer = player
        player.setOnPreparedListener {
            emitReviewSpeech("playing")
            it.start()
        }
        player.setOnCompletionListener {
            releaseReviewAudio()
            emitReviewSpeech("completed")
        }
        player.setOnErrorListener { _, _, _ ->
            releaseReviewAudio()
            emitReviewSpeech("error", "The review could not be spoken.")
            true
        }
        runCatching {
            player.setDataSource(file.absolutePath)
            player.prepareAsync()
        }.onFailure {
            releaseReviewAudio()
            emitReviewSpeech("error", "The review audio cannot be read.")
        }
    }

    private fun releaseReviewAudio() {
        runCatching { reviewAudioPlayer?.release() }
        reviewAudioPlayer = null
    }

    private fun speakReviewNow(script: String) {
        val engine = reviewSpeech ?: return
        val locale = reviewLocale(script)
        val language = engine.setLanguage(locale)
        if (
            language == TextToSpeech.LANG_MISSING_DATA ||
            language == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            activeReviewUtteranceId = ""
            emitReviewSpeech(
                "error",
                "The device speech service does not support this language.",
            )
            return
        }
        stopJournalPlayback()
        activeReviewUtteranceId = "journal-review-${System.nanoTime()}"
        emitReviewSpeech("preparing")
        val result = engine.speak(
            script,
            TextToSpeech.QUEUE_FLUSH,
            null,
            activeReviewUtteranceId,
        )
        if (result == TextToSpeech.ERROR) {
            activeReviewUtteranceId = ""
            emitReviewSpeech("error", "The review could not be spoken.")
        }
    }

    private fun reviewLocale(script: String): Locale =
        if (Regex("[\\u3400-\\u9fff]").containsMatchIn(script)) {
            Locale.SIMPLIFIED_CHINESE
        } else {
            Locale.ENGLISH
        }

    private fun stopReviewSpeech() {
        reviewSpeechGeneration += 1
        pendingReviewSpeech = null
        activeReviewUtteranceId = ""
        reviewSpeech?.stop()
        releaseReviewAudio()
        emitReviewSpeech("stopped")
    }

    private fun emitReviewSpeech(state: String, message: String = "") {
        emit(
            "onReviewSpeech",
            JSONObject()
                .put("state", state)
                .put("message", message),
        )
    }

    private fun emitPlaybackProgress(
        id: String,
        positionMs: Int,
        durationMs: Int,
        speed: Float,
    ) {
        emit(
            "onPlaybackProgress",
            JSONObject()
                .put("id", id)
                .put("positionMs", positionMs.coerceAtLeast(0))
                .put("durationMs", durationMs.coerceAtLeast(0))
                .put("speed", speed),
        )
    }

    private fun syncPlaybackFromService() {
        if (!pageReady) return
        val snapshot = JournalPlaybackRemote.snapshot()
        if (snapshot == null) {
            val staleId = playingAttachmentId
            if (staleId != null) {
                playingAttachmentId = null
                emitPlaybackState(staleId, "stopped")
            }
            return
        }
        playingAttachmentId = snapshot.id
        emitPlaybackState(snapshot.id, snapshot.state)
        emitPlaybackProgress(
            snapshot.id,
            snapshot.positionMs,
            snapshot.durationMs,
            snapshot.speed,
        )
    }

    private fun stopJournalPlayback() {
        if (JournalPlaybackRemote.stop()) return
        val id = playingAttachmentId
        playingAttachmentId = null
        if (id != null) emitPlaybackState(id, "stopped")
    }

    private fun pauseJournalPlayback() {
        if (!JournalPlaybackRemote.pause()) {
            syncPlaybackFromService()
        }
    }

    private fun resumeJournalPlayback() {
        if (!JournalPlaybackRemote.resume()) {
            syncPlaybackFromService()
        }
    }

    private fun seekJournalPlayback(positionMs: Double) {
        JournalPlaybackRemote.seek(positionMs.roundToInt())
    }

    private fun skipJournalPlayback(deltaMs: Int) {
        JournalPlaybackRemote.skip(deltaMs)
    }

    private fun setJournalPlaybackSpeed(value: Float) {
        JournalPlaybackRemote.setSpeed(
            JournalPlaybackRules.normalizeSpeed(value),
        )
    }

    private fun startJournalPlayer(
        id: String,
        file: File,
        startPositionMs: Int = 0,
        restoreSavedPosition: Boolean = true,
    ) {
        mainHandler.post {
            if (
                activeReviewUtteranceId.isNotEmpty() ||
                reviewAudioPlayer != null
            ) {
                stopReviewSpeech()
            }
            playingAttachmentId = id
            val title = if (file.name.startsWith("voice-")) {
                "Voice"
            } else {
                file.name.substringBeforeLast('.').ifBlank {
                    "Voice"
                }
            }
            JournalPlaybackRemote.play(
                context = this,
                id = id,
                path = file.absolutePath,
                title = title,
                startPositionMs = startPositionMs,
                restoreSavedPosition = restoreSavedPosition,
            )
        }
    }

    private fun audioCacheFile(id: String): File? {
        val target = id.substringBeforeLast('.', id)
        return File(filesDir, "journal-audio")
            .takeIf { it.isDirectory }
            ?.listFiles()
            ?.firstOrNull {
                it.isFile && it.name.substringBeforeLast('.') == target
            }
    }

    private fun cacheRemoteAudio(
        client: JournalApiClient,
        id: String,
    ): File {
        audioCacheFile(id)?.let { return it }
        val folder = File(filesDir, "journal-audio").apply { mkdirs() }
        val temporary = File(folder, "$id.download")
        val mime = client.downloadAttachment(id, temporary)
        val target = File(
            folder,
            "$id${JournalAudioFileRules.extensionFor(mime, temporary)}",
        )
        target.delete()
        check(temporary.renameTo(target)) {
            "Could not finalize journal audio"
        }
        return target
    }

    private fun withCachedAttachmentPaths(payload: JSONObject): JSONObject {
        val indexed = JournalAttachmentIndex.withExistingCachePaths(
            payload,
        ) { id ->
            mediaCache.find(id)?.absolutePath
                ?: audioCacheFile(id)?.absolutePath
        }
        mediaCache.registerTimelineReferences(indexed)
        return JournalAttachmentIndex.withMediaMetadata(indexed) { id ->
            mediaCache.metadata(id)
        }
    }

    private fun cacheTimelineMedia(payload: JSONObject) {
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured) return
        val plan = JournalTimelineMediaPrefetchPolicy.plan(
            payload = payload,
            needsCache = { id, kind ->
                when (kind) {
                    "audio" -> audioCacheFile(id) == null
                    "image" -> mediaCache.find(id) == null
                    "video-cover" ->
                        mediaCache.findThumbnail(id) == null
                    else -> false
                }
            },
        )
        if (plan.batch.isEmpty()) return
        val client = JournalApiClient(settings)
        var cachedAny = false
        var needsFullTimelineRefresh = false
        val cachedImages = mutableListOf<JSONObject>()
        plan.batch.forEach { candidate ->
            runCatching {
                when (candidate.kind) {
                    "audio" -> {
                        cacheRemoteAudio(
                            client,
                            candidate.attachmentId,
                        )
                        needsFullTimelineRefresh = true
                    }
                    "video-cover" -> {
                        mediaCache.storeThumbnail(
                            candidate.attachmentId,
                            client.attachmentThumbnail(
                                candidate.attachmentId,
                            ),
                        )
                        needsFullTimelineRefresh = true
                    }
                    else -> {
                        val (original, _) = fetchAttachmentFile(
                            id = candidate.attachmentId,
                            fileName = candidate.fileName,
                            claimedMime = candidate.mimeType,
                        )
                        val display = mediaCache.findTimelineDisplay(
                            candidate.attachmentId,
                        ) ?: original
                        cachedImages += JSONObject()
                            .put("id", candidate.attachmentId)
                            .put("localPath", display.absolutePath)
                            .put("originalPath", original.absolutePath)
                    }
                }
            }.onSuccess {
                cachedAny = true
            }
        }
        if (!cachedAny) return
        cachedImages.forEach { emit("onAttachment", it) }
        if (needsFullTimelineRefresh) {
            loadTimeline()
        }
        deliverState()
    }

    private fun fetchVideoAttachment(
        id: String,
        fileName: String,
        mimeType: String,
    ) {
        mediaCache.find(id)?.let { cached ->
            emit(
                "onVideoAttachment",
                JSONObject()
                    .put("id", id)
                    .put("localPath", cached.absolutePath),
            )
            return
        }
        downloadRemoteAttachment(id, fileName) { file, mime ->
            emit(
                "onVideoAttachment",
                JSONObject()
                    .put("id", id)
                    .put("localPath", file.absolutePath)
                    .put("mimeType", mime.ifBlank { mimeType }),
            )
        }
    }

    private fun loadVideoThumbnail(
        id: String,
        requestId: String,
        localPath: String = "",
    ) {
        mediaExecutor.execute {
            val result = runCatching {
                mediaCache.findThumbnail(id)?.readBytes()
                    ?: run {
                        val localVideo = localPath
                            .takeIf(String::isNotBlank)
                            ?.let(::File)
                            ?.takeIf { file ->
                                file.isFile &&
                                    file.length() > 0L &&
                                    (
                                        file.canonicalPath.startsWith(
                                            filesDir.canonicalPath + File.separator,
                                        ) ||
                                            file.canonicalPath.startsWith(
                                                cacheDir.canonicalPath + File.separator,
                                            )
                                        )
                            }
                        (mediaCache.find(id) ?: localVideo)?.let { video ->
                            val bytes = localVideoThumbnail(video)
                            return@run mediaCache.storeThumbnail(id, bytes)
                                ?.readBytes()
                                ?: bytes
                        }
                        val settings = JournalSettings.load(this)
                        require(settings.isConfigured && backendOnline != false) {
                            "Video thumbnail is unavailable on this phone."
                        }
                        val bytes = JournalApiClient(settings)
                            .attachmentThumbnail(id)
                        mediaCache.storeThumbnail(id, bytes)?.readBytes() ?: bytes
                    }
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess { bytes ->
                    payload.put(
                        "dataUrl",
                        "data:image/jpeg;base64," +
                            Base64.encodeToString(bytes, Base64.NO_WRAP),
                    )
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Video thumbnail is unavailable.",
                    )
                }
                emit("onVideoThumbnail", payload)
            }
        }
    }

    private fun playJournalAttachment(id: String) {
        mainHandler.post {
            if (JournalPlaybackRemote.currentId() == id) {
                stopJournalPlayback()
                return@post
            }
            emitPlaybackState(id, "loading")
            audioCacheFile(id)?.let {
                startJournalPlayer(id, it)
                return@post
            }
        }
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured) {
            emitPlaybackState(
                id,
                "error",
                "This voice note is not cached on the phone yet.",
            )
            return
        }
        ioExecutor.execute {
            runCatching {
                cacheRemoteAudio(JournalApiClient(settings), id)
            }.onSuccess { file ->
                startJournalPlayer(id, file)
            }.onFailure {
                emitPlaybackState(
                    id,
                    "error",
                    "This voice note will download when sync is available.",
                )
            }
        }
    }

    private fun playLocalJournalAudio(path: String) {
        mainHandler.post {
            val id = "local:$path"
            if (JournalPlaybackRemote.currentId() == id) {
                stopJournalPlayback()
                return@post
            }
            val file = localAudioFile(path)
            if (file == null) {
                emitPlaybackState(id, "error")
            } else {
                startJournalPlayer(id, file)
            }
        }
    }

    private fun playJournalAttachmentAt(
        id: String,
        startPositionMs: Int,
    ) {
        mainHandler.post {
            val cached = audioCacheFile(id)
            if (cached != null) {
                startJournalPlayer(
                    id,
                    cached,
                    startPositionMs.coerceAtLeast(0),
                    restoreSavedPosition = false,
                )
            } else {
                playJournalAttachment(id)
            }
        }
    }

    private fun playLocalJournalAudioAt(
        path: String,
        startPositionMs: Int,
    ) {
        mainHandler.post {
            val file = localAudioFile(path)
            if (file == null) {
                emitPlaybackState("local:$path", "error")
            } else {
                startJournalPlayer(
                    "local:$path",
                    file,
                    startPositionMs.coerceAtLeast(0),
                    restoreSavedPosition = false,
                )
            }
        }
    }

    private fun normalizedMime(file: File, claimedMime: String): String {
        val claimed = claimedMime.substringBefore(';').trim()
        if (claimed.contains('/')) return claimed
        return MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase())
            ?: "application/octet-stream"
    }

    private fun launchOpenFile(file: File, claimedMime: String) {
        mainHandler.post {
            val mime = normalizedMime(file, claimedMime)
            if (mime == "application/pdf") {
                startActivity(
                    Intent(this, JournalPdfPreviewActivity::class.java)
                        .putExtra(
                            JournalPdfPreviewActivity.EXTRA_PATH,
                            file.absolutePath,
                        ),
                )
                return@post
            }
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { startActivity(intent) }
                .onFailure { toast("No app can open this file.") }
        }
    }

    private fun launchAlbum(file: File) {
        mainHandler.post {
            startActivity(
                Intent(this, JournalAlbumActivity::class.java)
                    .putExtra(
                        JournalAlbumActivity.EXTRA_PATH,
                        file.absolutePath,
                    ),
            )
        }
    }

    private fun launchShareFile(file: File, claimedMime: String) {
        mainHandler.post {
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file,
            )
            val mime = normalizedMime(file, claimedMime)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
                startActivity(Intent.createChooser(intent, "Share file"))
            }.onFailure { toast("No app is available for sharing.") }
        }
    }

    private fun resolveLocalFile(path: String): File? =
        JournalLocalFilePolicy.resolve(
            path,
            listOf(
                File(cacheDir, "journal-drafts"),
                File(cacheDir, "journal-open"),
                File(filesDir, "journal-audio"),
                File(filesDir, "journal-outbox"),
            ),
            mediaCache::contains,
        )

    private fun openLocalFile(path: String, claimedMime: String) {
        val file = resolveLocalFile(path)
        if (file == null) {
            toast("This file is no longer available.")
        } else {
            launchOpenFile(file, claimedMime)
        }
    }

    private fun forwardLocalFile(path: String, claimedMime: String) {
        val file = resolveLocalFile(path)
        if (file == null) {
            toast("This file is no longer available.")
        } else {
            launchShareFile(file, claimedMime)
        }
    }

    private fun downloadRemoteAttachment(
        id: String,
        fileName: String,
        onFailure: (Throwable) -> Unit = {},
        onSuccess: (File, String) -> Unit,
    ) {
        mediaCache.find(id)?.let { cached ->
            onSuccess(cached, "")
            return
        }
        if (isPhoneLocalAttachmentId(id)) {
            onFailure(
                IllegalStateException(
                    "This attachment is not available on this phone.",
                ),
            )
            return
        }
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured || backendOnline == false) {
            val error = IllegalStateException(
                "This attachment is not cached on the phone yet.",
            )
            emit(
                "onError",
                JSONObject().put("message", error.message),
            )
            onFailure(error)
            return
        }
        toast("Loading attachment")
        attachmentExecutor.execute {
            runCatching {
                fetchAttachmentFile(id, fileName, "")
            }.onSuccess { (file, mime) ->
                onSuccess(file, mime)
            }.onFailure { error ->
                emit(
                    "onError",
                    JSONObject().put(
                        "message",
                        "Could not load this attachment: ${error.message.orEmpty()}",
                    ),
                )
                onFailure(error)
            }
        }
    }

    private fun fetchAttachmentFile(
        id: String,
        fileName: String,
        claimedMime: String,
    ): Pair<File, String> {
        mediaCache.find(id)?.let { cached ->
            return cached to ""
        }
        return attachmentFlights.run(id) {
            mediaCache.find(id)?.let { cached ->
                return@run cached to ""
            }
            val settings = JournalSettings.load(this)
            check(settings.isConfigured) {
                "Journal sync is not configured."
            }
            val folder = File(cacheDir, "journal-open").apply { mkdirs() }
            val extension = fileName
                .substringAfterLast('.', "")
                .takeIf { it.isNotBlank() && it.length <= 10 }
                ?.let { ".${it.lowercase()}" }
                .orEmpty()
            val safeName = fileName
                .substringBeforeLast('.', fileName)
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(48)
                .ifBlank { "attachment" }
            val target = mediaCache.target(
                id,
                safeName + extension,
                "",
            )
            if (target.isFile && target.length() > 0L) {
                target to ""
            } else {
                val temporary = File(
                    folder,
                    "$id-${UUID.randomUUID()}.download",
                )
                val mime = runCatching {
                    JournalApiClient(settings)
                        .downloadAttachment(id, temporary)
                }.onFailure {
                    temporary.delete()
                }.getOrThrow()
                val cached = runCatching {
                    mediaCache.store(
                        id,
                        temporary,
                        fileName.ifBlank { "attachment" },
                        claimedMime.ifBlank { mime },
                    )
                }.onFailure {
                    temporary.delete()
                }.getOrThrow()
                temporary.delete()
                checkNotNull(cached) { "Could not cache attachment" } to mime
            }
        }
    }

    private fun openRemoteAttachment(
        id: String,
        fileName: String,
        claimedMime: String,
    ) {
        downloadRemoteAttachment(id, fileName) { file, mime ->
            launchOpenFile(file, mime.ifBlank { claimedMime })
        }
    }

    private fun forwardRemoteAttachment(
        id: String,
        fileName: String,
        claimedMime: String,
    ) {
        downloadRemoteAttachment(id, fileName) { file, mime ->
            launchShareFile(file, mime.ifBlank { claimedMime })
        }
    }

    private fun repairTimelineAttachment(
        id: String,
        fileName: String,
        mimeType: String,
    ) {
        if (id.isBlank()) return
        if (isPhoneLocalAttachmentId(id)) {
            emit(
                "onAttachment",
                JSONObject()
                    .put("id", id)
                    .put(
                        "error",
                        "This attachment is not available on this phone.",
                    )
                    .put("state", "local_unavailable"),
            )
            return
        }
        mediaExecutor.execute {
            val local = runCatching {
                mediaCache.repairLocalVariants(id)
            }.getOrNull()
            if (
                local != null &&
                local.status in setOf("regenerated", "ok", "display_only")
            ) {
                val display = mediaCache.findTimelineDisplay(id)
                    ?: local.display
                    ?: local.original
                if (display != null && display.isFile) {
                    emit(
                        "onAttachment",
                        JSONObject()
                            .put("id", id)
                            .put("localPath", display.absolutePath)
                            .put(
                                "originalPath",
                                local.original?.absolutePath.orEmpty(),
                            )
                            .put(
                                "state",
                                if (local.status == "regenerated") {
                                    "regenerated"
                                } else {
                                    "ready"
                                },
                            )
                            .put("repaired", true),
                    )
                    return@execute
                }
            }
            val settings = JournalSettings.load(this)
            if (!settings.isConfigured || backendOnline == false) {
                emit(
                    "onAttachment",
                    JSONObject()
                        .put("id", id)
                        .put(
                            "error",
                            "Image is unavailable while this phone is offline.",
                        )
                        .put("state", "offline"),
                )
                return@execute
            }
            runCatching {
                val client = JournalApiClient(settings)
                val folder = File(cacheDir, "journal-repair")
                    .apply { mkdirs() }
                val temporary = File(
                    folder,
                    "$id-${System.currentTimeMillis()}.repair",
                )
                val resolvedMime = client.downloadAttachment(
                    id,
                    temporary,
                )
                val stored = mediaCache.replaceAttachment(
                    attachmentId = id,
                    source = temporary,
                    fileName = fileName.ifBlank { "image.jpg" },
                    mimeType = resolvedMime.ifBlank {
                        mimeType.ifBlank { "image/jpeg" }
                    },
                )
                temporary.delete()
                checkNotNull(stored) {
                    "Could not store repaired image."
                }
            }.onSuccess { original ->
                val display = mediaCache.findTimelineDisplay(id)
                    ?: original
                emit(
                    "onAttachment",
                    JSONObject()
                        .put("id", id)
                        .put("localPath", display.absolutePath)
                        .put("originalPath", original.absolutePath)
                        .put("state", "redownloaded")
                        .put("repaired", true),
                )
            }.onFailure { error ->
                emit(
                    "onAttachment",
                    JSONObject()
                        .put("id", id)
                        .put(
                            "error",
                            error.message
                                ?: "Image could not be repaired.",
                        )
                        .put("state", "failed"),
                )
            }
        }
    }

    private fun withLocalImage(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        onFailure: (Throwable) -> Unit = {},
        onReady: (File, String) -> Unit,
    ) {
        mediaCache.find(id)?.let {
            onReady(it, mimeType.ifBlank { "image/*" })
            return
        }
        resolveLocalFile(path)?.let {
            onReady(it, mimeType.ifBlank { "image/*" })
            return
        }
        if (isPhoneLocalAttachmentId(id)) {
            onFailure(
                IllegalStateException(
                    "This attachment is not available on this phone.",
                ),
            )
            return
        }
        downloadRemoteAttachment(
            id = id,
            fileName = fileName.ifBlank { "image" },
            onSuccess = { file, mime ->
                onReady(file, mime.ifBlank { mimeType.ifBlank { "image/*" } })
            },
            onFailure = onFailure,
        )
    }

    private fun prepareImageViewer(
        id: String,
        path: String,
    ) {
        if (id.isBlank() && path.isBlank()) {
            emitImagePreviewError(id, "This photo is not available on this phone.")
            return
        }
        withLocalImage(
            id,
            path,
            "image",
            "image/*",
            onReady = { file, _ ->
                viewerExecutor.execute {
                    runCatching {
                        JournalImageTools.preview(
                            file,
                            cacheDir,
                            IMAGE_VIEWER_MAX_EDGE,
                        )
                    }.onSuccess { preview ->
                        emit(
                            "onImagePreview",
                            JSONObject()
                                .put("id", id)
                                .put("localPath", preview.absolutePath),
                        )
                    }.onFailure { error ->
                        emitImagePreviewError(
                            id,
                            "Could not prepare this photo: ${error.message.orEmpty()}",
                        )
                    }
                }
            },
            onFailure = { error ->
                emitImagePreviewError(id, error.message.orEmpty())
            },
        )
    }

    private fun emitImagePreviewError(id: String, message: String) {
        emit(
            "onImagePreview",
            JSONObject()
                .put("id", id)
                .put(
                    "error",
                    message.ifBlank { "Could not prepare this photo." },
                ),
        )
    }

    private fun editImageAttachment(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        startMode: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mainHandler.post {
                openImageEditor(
                    file,
                    fileName.ifBlank { file.name },
                    startMode,
                )
            }
        }
    }

    private fun openImageEditor(
        file: File,
        fileName: String,
        startMode: String = "",
    ) {
        if (isFinishing || isDestroyed) return
        startActivityForResult(
            Intent(this, JournalImageEditorActivity::class.java)
                .putExtra(
                    JournalImageEditorActivity.EXTRA_PATH,
                    file.absolutePath,
                )
                .putExtra(
                    JournalImageEditorActivity.EXTRA_NAME,
                    fileName,
                )
                .putExtra(JournalImageEditorActivity.EXTRA_START_MODE, startMode),
            REQUEST_EDIT_IMAGE,
        )
    }

    private fun processImageWithAi(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        requestId: String,
        task: String,
        prompt: String,
    ) {
        if (isAttachmentOwnedByAiExcludedEntry(id, path)) {
            emitImageAi(
                requestId,
                error = "AI is off for this note.",
            )
            return
        }
        if (task in setOf("describe", "summarize", "translate")) {
            processImageLocally(
                id = id,
                path = path,
                fileName = fileName,
                mimeType = mimeType,
                requestId = requestId,
                task = task,
            )
            return
        }
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured || backendOnline == false) {
            runDeepSeekImageFallback(
                id = id,
                path = path,
                fileName = fileName,
                mimeType = mimeType,
                requestId = requestId,
                task = task,
                prompt = prompt,
                settings = settings,
                serverFailure = settings.isConfigured,
            )
            return
        }
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                runCatching {
                    encodeImageDataUrl(file)
                }.onSuccess { dataUrl ->
                    ioExecutor.execute {
                        runCatching {
                            JournalApiClient(settings).analyzeImage(
                                imageDataUrl = dataUrl,
                                task = task,
                                prompt = prompt,
                                fileName = fileName,
                            )
                        }.onSuccess { result ->
                            val text = result.optString("text").trim()
                            if (text.isBlank() && !result.has("structured")) {
                                emitImageAi(
                                    requestId,
                                    error = "Xiaoying AI returned an empty response.",
                                )
                            } else {
                                emitImageAi(
                                    requestId,
                                    text = text,
                                    structured = result.optJSONObject("structured"),
                                )
                            }
                        }.onFailure {
                            runDeepSeekImageFallback(
                                id = id,
                                path = path,
                                fileName = fileName,
                                mimeType = mimeType,
                                requestId = requestId,
                                task = task,
                                prompt = prompt,
                                settings = settings,
                                serverFailure = true,
                            )
                        }
                    }
                }.onFailure {
                    emitImageAi(
                        requestId,
                        error = "This image could not be prepared for AI.",
                    )
                }
            }
        }
    }

    private fun runDeepSeekImageFallback(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        requestId: String,
        task: String,
        prompt: String,
        settings: JournalSettings,
        serverFailure: Boolean,
    ) {
        if (!settings.aiEnabled) {
            emitImageAi(
                requestId,
                error = "AI features are off.",
            )
            return
        }
        val structuredTask = task in JournalDocumentExtraction.structuredTasks
        val aiTask = if (structuredTask) {
            JournalAiTask.DOCUMENT
        } else {
            JournalAiTask.IMAGE
        }
        val endpoint = OnlineAiRouting.resolve(
            settings,
            settings.modelProfileIdFor(aiTask),
            if (structuredTask) {
                setOf(JournalModelCapability.STRUCTURED_OUTPUT)
            } else {
                emptySet()
            },
        )
        if (endpoint == null) {
            emitImageAi(
                requestId,
                error = if (serverFailure) {
                    "The Windows image AI is offline, and no compatible phone model is available."
                } else {
                    "Connect the Windows service or configure a compatible phone model."
                },
            )
            return
        }
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                val bitmap = runCatching {
                    decodeImageForLocalAi(file)
                }.getOrElse {
                    emitImageAi(
                        requestId,
                        error = "This image could not be prepared for phone AI.",
                    )
                    return@execute
                }
                recognizeImageContext(bitmap) { labels, text ->
                    bitmap.recycle()
                    aiExecutor.execute {
                        runCatching {
                            DeepSeekJournalAi(
                                endpoint.apiKey,
                                endpoint.baseUrl,
                                endpoint.model,
                            ).explain(
                                fileName = fileName,
                                task = task,
                                prompt = if (structuredTask) {
                                    """
                                    $prompt
                                    Return exactly one JSON object with keys:
                                    kind, title, date, provider, summary, fields,
                                    actions, warnings. fields must contain label
                                    and value. actions must contain kind, title,
                                    and due_at. Use empty strings and arrays for
                                    missing data. Return JSON only.
                                    """.trimIndent()
                                } else {
                                    prompt
                                },
                                labels = labels,
                                recognizedText = text,
                            )
                        }.onSuccess { result ->
                            if (structuredTask) {
                                val structured = runCatching {
                                    JournalDocumentExtraction.parse(result, task)
                                }.getOrElse {
                                    JournalDocumentExtraction.fromOcr(
                                        kind = task,
                                        title = fileName,
                                        recognizedText = text,
                                    )
                                }
                                emitImageAi(
                                    requestId,
                                    text = structured.optString("summary"),
                                    structured = structured,
                                )
                            } else {
                                emitImageAi(requestId, text = result)
                            }
                        }.onFailure { failure ->
                            Log.w(TAG, "Phone image AI failed", failure)
                            if (structuredTask) {
                                emitImageAi(
                                    requestId,
                                    structured = JournalDocumentExtraction.fromOcr(
                                        kind = task,
                                        title = fileName,
                                        recognizedText = text,
                                    ),
                                )
                            } else {
                                emitImageAi(
                                    requestId,
                                    error = "Both Windows image AI and the " +
                                        "configured phone model are unavailable.",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun recognizeImageContext(
        bitmap: Bitmap,
        onReady: (labels: List<String>, text: String) -> Unit,
    ) {
        val input = InputImage.fromBitmap(bitmap, 0)
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
        val labelsReady = AtomicBoolean(false)
        fun continueWithLabels(labels: List<String>) {
            if (!labelsReady.compareAndSet(false, true)) return
            labeler.close()
            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build(),
            )
            runCatching {
                recognizer.process(input)
            }.onFailure {
                Log.w(TAG, "On-device OCR could not start", it)
                recognizer.close()
                onReady(labels, "")
            }.onSuccess { task ->
                task
                    .addOnSuccessListener { result ->
                        onReady(labels, result.text.trim())
                    }
                    .addOnFailureListener {
                        onReady(labels, "")
                    }
                    .addOnCompleteListener {
                        recognizer.close()
                    }
            }
        }
        mainHandler.postDelayed(
            { continueWithLabels(emptyList()) },
            4_000,
        )
        runCatching {
            labeler.process(input)
        }.onFailure {
            Log.w(TAG, "On-device image labeling could not start", it)
            continueWithLabels(emptyList())
        }.onSuccess { task ->
            task.addOnCompleteListener { labelTask ->
                val labels = if (labelTask.isSuccessful) {
                    labelTask.result
                        .sortedByDescending { it.confidence }
                        .take(10)
                        .map { it.text }
                } else {
                    emptyList()
                }
                continueWithLabels(labels)
            }
        }
    }

    private fun enhanceImage(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        mode: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                runCatching {
                    JournalImageTools.enhance(file, cacheDir, mode)
                }.onSuccess { enhanced ->
                    mainHandler.post {
                        openImageEditor(
                            enhanced,
                            "enhanced-${fileName.ifBlank { enhanced.name }}",
                        )
                    }
                }.onFailure {
                    mainHandler.post {
                        toast("Could not enhance this image.")
                    }
                }
            }
        }
    }

    private fun createSticker(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                JournalSubjectTools.createSticker(
                    source = file,
                    cacheDir = cacheDir,
                    onSuccess = { sticker ->
                        addDraftFile(sticker, sticker.name, "image/png")
                        mainHandler.post { toast("Sticker added to your draft.") }
                    },
                    onFailure = {
                        runCatching {
                            JournalImageTools.createSticker(file, cacheDir)
                        }.onSuccess { sticker ->
                            addDraftFile(sticker, sticker.name, "image/png")
                            mainHandler.post {
                                toast("Sticker added to your draft.")
                            }
                        }.onFailure {
                            mainHandler.post {
                                toast("Could not create a sticker.")
                            }
                        }
                    },
                )
            }
        }
    }

    private fun changeImageBackground(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        colorName: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            val color = when (colorName) {
                "pink" -> android.graphics.Color.rgb(244, 167, 185)
                "black" -> android.graphics.Color.BLACK
                "blue" -> android.graphics.Color.rgb(64, 116, 170)
                "transparent" -> android.graphics.Color.TRANSPARENT
                else -> android.graphics.Color.WHITE
            }
            mediaExecutor.execute {
                JournalSubjectTools.changeBackground(
                    source = file,
                    cacheDir = cacheDir,
                    backgroundColor = color,
                    onSuccess = { changed ->
                        mainHandler.post {
                            openImageEditor(
                                changed,
                                "background-${fileName.ifBlank { changed.name }}",
                            )
                        }
                    },
                    onFailure = {
                        mainHandler.post {
                            toast("Could not separate the subject from the background.")
                        }
                    },
                )
            }
        }
    }

    private fun expandImage(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        transformImageForEditor(
            id,
            path,
            fileName,
            mimeType,
            "expanded",
        ) { file ->
            JournalImageTools.expand(file, cacheDir)
        }
    }

    private fun upscaleImage(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        transformImageForEditor(
            id,
            path,
            fileName,
            mimeType,
            "upscaled",
        ) { file ->
            JournalImageTools.upscale(file, cacheDir)
        }
    }

    private fun transformImageForEditor(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        prefix: String,
        transform: (File) -> File,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                runCatching { transform(file) }
                    .onSuccess { result ->
                        mainHandler.post {
                            openImageEditor(
                                result,
                                "$prefix-${fileName.ifBlank { result.name }}",
                            )
                        }
                    }
                    .onFailure {
                        mainHandler.post {
                            toast("Could not process this image.")
                        }
                    }
            }
        }
    }

    private fun rememberImage(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, resolvedMime ->
            mediaExecutor.execute {
                runCatching {
                    JournalImageTools.remember(
                        applicationContext,
                        file,
                        id,
                        fileName,
                        resolvedMime.ifBlank { mimeType },
                    )
                }.onSuccess {
                    mainHandler.post { toast("Image remembered on this phone.") }
                }.onFailure {
                    mainHandler.post { toast("Could not remember this image.") }
                }
            }
        }
    }

    private fun createImageInfoFile(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                val bitmap = runCatching {
                    decodeImageForLocalAi(file)
                }.getOrElse {
                    mainHandler.post { toast("Could not read this image.") }
                    return@execute
                }
                val input = InputImage.fromBitmap(bitmap, 0)
                val labeler = ImageLabeling.getClient(
                    ImageLabelerOptions.DEFAULT_OPTIONS,
                )
                labeler.process(input).addOnCompleteListener { labelTask ->
                    val labels = if (labelTask.isSuccessful) {
                        labelTask.result
                            .sortedByDescending { it.confidence }
                            .take(8)
                            .map { it.text }
                    } else {
                        emptyList()
                    }
                    labeler.close()
                    val recognizer = TextRecognition.getClient(
                        ChineseTextRecognizerOptions.Builder().build(),
                    )
                    recognizer.process(input)
                        .addOnSuccessListener { result ->
                            runCatching {
                                JournalImageTools.createInfoMarkdown(
                                    cacheDir,
                                    fileName,
                                    labels,
                                    result.text,
                                )
                            }.onSuccess { markdown ->
                                addDraftFile(
                                    markdown,
                                    markdown.name,
                                    "text/markdown",
                                )
                                mainHandler.post {
                                    toast("Image information added to your draft.")
                                }
                            }.onFailure {
                                mainHandler.post {
                                    toast("Could not create the information file.")
                                }
                            }
                        }
                        .addOnFailureListener {
                            mainHandler.post {
                                toast("Could not read this image.")
                            }
                        }
                        .addOnCompleteListener {
                            recognizer.close()
                            bitmap.recycle()
                        }
                }
            }
        }
    }

    private fun addDraftFile(file: File, name: String, mimeType: String) {
        synchronized(draftLock) {
            draftFiles.removeAll { it.path == file.absolutePath }
            draftFiles.add(
                0,
                OutboxFile(file.absolutePath, name, mimeType),
            )
        }
        emit("onDraft", draftPayload(""))
    }

    private fun processImageLocally(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
        requestId: String,
        task: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                val bitmap = runCatching {
                    decodeImageForLocalAi(file)
                }.getOrElse {
                    emitImageAi(
                        requestId,
                        error = "This image could not be prepared on the phone.",
                    )
                    return@execute
                }
                recognizeImageLocally(
                    bitmap = bitmap,
                    requestId = requestId,
                    task = task,
                )
            }
        }
    }

    private fun recognizeImageLocally(
        bitmap: Bitmap,
        requestId: String,
        task: String,
    ) {
        val input = InputImage.fromBitmap(bitmap, 0)
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
        labeler.process(input).addOnCompleteListener { labelTask ->
            val labels = if (labelTask.isSuccessful) {
                labelTask.result
                    .sortedByDescending { it.confidence }
                    .take(8)
                    .map { it.text }
            } else {
                emptyList()
            }
            labeler.close()
            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build(),
            )
            recognizer.process(input)
                .addOnSuccessListener { textResult ->
                    val text = textResult.text.trim()
                    if (task == "translate") {
                        translateLocalText(
                            text = text,
                            requestId = requestId,
                            bitmap = bitmap,
                        )
                    } else {
                        val result = if (task == "summarize") {
                            localImageSummary(labels, text)
                        } else {
                            localImageDescription(labels, text)
                        }
                        emitImageAi(requestId, text = result)
                        bitmap.recycle()
                    }
                }
                .addOnFailureListener {
                    emitImageAi(
                        requestId,
                        error = "On-device image recognition failed.",
                    )
                    bitmap.recycle()
                }
                .addOnCompleteListener {
                    recognizer.close()
                }
        }
    }

    private fun translateLocalText(
        text: String,
        requestId: String,
        bitmap: Bitmap,
    ) {
        if (text.isBlank()) {
            emitImageAi(
                requestId,
                error = "No readable text was found in this image.",
            )
            bitmap.recycle()
            return
        }
        val sourceLanguage = if (
            text.any {
                Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN
            }
        ) {
            TranslateLanguage.CHINESE
        } else {
            TranslateLanguage.ENGLISH
        }
        bitmap.recycle()
        if (sourceLanguage == TranslateLanguage.ENGLISH) {
            emitImageAi(
                requestId,
                text = "The image text is already in English:\n\n$text",
            )
            return
        }
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build(),
        )
        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(text)
                    .addOnSuccessListener { translated ->
                        emitImageAi(requestId, text = translated)
                    }
                    .addOnFailureListener {
                        emitImageAi(
                            requestId,
                            error = "On-device translation failed.",
                        )
                    }
                    .addOnCompleteListener {
                        translator.close()
                    }
            }
            .addOnFailureListener {
                emitImageAi(
                    requestId,
                    error = "The English translation model could not be downloaded.",
                )
                translator.close()
            }
    }

    private fun localImageDescription(
        labels: List<String>,
        text: String,
    ): String {
        val labelLine = labels.take(6).joinToString(", ")
            .ifBlank { "No confident scene labels" }
        val textLine = localTextExcerpt(text)
            .ifBlank { "No readable text detected" }
        return "On-device description\n\n" +
            "Scene labels: $labelLine\n\n" +
            "Visible text: $textLine"
    }

    private fun localImageSummary(
        labels: List<String>,
        text: String,
    ): String {
        val labelLine = labels.take(5).joinToString(", ")
            .ifBlank { "No confident scene labels" }
        val sentences = text
            .split(Regex("[。！？!?\\n]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(3)
        val textSummary = sentences
            .joinToString("。")
            .ifBlank { "No readable text detected" }
        return "On-device summary\n\n" +
            "Main subjects: $labelLine\n\n" +
            "Text essentials: $textSummary"
    }

    private fun localTextExcerpt(text: String): String {
        val compact = text.replace(Regex("\\s+"), " ").trim()
        return if (compact.length <= 500) compact else compact.take(500) + "..."
    }

    private fun decodeImageForLocalAi(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (
            bounds.outWidth / sample > AI_LOCAL_MAX_EDGE ||
            bounds.outHeight / sample > AI_LOCAL_MAX_EDGE
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            },
        ) ?: error("Could not decode image")
        val oriented = orientBitmapForAi(file, decoded)
        if (oriented !== decoded) decoded.recycle()
        return oriented
    }

    private fun encodeImageDataUrl(file: File): String {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Invalid image")
        }
        var sample = 1
        while (
            bounds.outWidth / sample > AI_IMAGE_MAX_EDGE ||
            bounds.outHeight / sample > AI_IMAGE_MAX_EDGE
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            },
        ) ?: error("Could not decode image")
        val oriented = orientBitmapForAi(file, decoded)
        val output = ByteArrayOutputStream()
        var quality = 86
        oriented.compress(Bitmap.CompressFormat.JPEG, quality, output)
        while (output.size() > AI_IMAGE_TARGET_BYTES && quality > 58) {
            output.reset()
            quality -= 8
            oriented.compress(Bitmap.CompressFormat.JPEG, quality, output)
        }
        if (oriented !== decoded) decoded.recycle()
        oriented.recycle()
        return "data:image/jpeg;base64," +
            Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    private fun orientBitmapForAi(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
    }

    private fun createMindMapNodeImageDataUrl(file: File): String {
        require(file.isFile) { "The selected photo is unavailable." }
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "The selected photo could not be decoded."
        }
        var sample = 1
        while (
            bounds.outWidth / sample > 384 ||
            bounds.outHeight / sample > 384
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            },
        ) ?: error("The selected photo could not be decoded.")
        val oriented = orientBitmapForAi(file, decoded)
        val edge = maxOf(oriented.width, oriented.height).coerceAtLeast(1)
        val ratio = 192f / edge
        val sized = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * ratio).toInt().coerceAtLeast(1),
                (oriented.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            oriented
        }
        val flattened = Bitmap.createBitmap(
            sized.width,
            sized.height,
            Bitmap.Config.ARGB_8888,
        )
        Canvas(flattened).apply {
            drawColor(Color.WHITE)
            drawBitmap(sized, 0f, 0f, null)
        }
        val output = ByteArrayOutputStream()
        var quality = 74
        flattened.compress(Bitmap.CompressFormat.JPEG, quality, output)
        while (output.size() > 36 * 1024 && quality > 34) {
            quality -= 6
            output.reset()
            flattened.compress(Bitmap.CompressFormat.JPEG, quality, output)
        }
        if (sized !== oriented) sized.recycle()
        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()
        flattened.recycle()
        require(output.size() <= 40 * 1024) {
            "This photo could not be made compact enough for a topic."
        }
        return "data:image/jpeg;base64," + Base64.encodeToString(
            output.toByteArray(),
            Base64.NO_WRAP,
        )
    }

    private fun emitImageAi(
        requestId: String,
        text: String = "",
        error: String = "",
        structured: JSONObject? = null,
    ) {
        val payload = JSONObject()
            .put("requestId", requestId)
            .put("text", text)
            .put("error", error)
        if (structured != null) payload.put("structured", structured)
        emit("onImageAi", payload)
    }

    private fun copyImageToClipboard(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file,
            )
            val clipboard = getSystemService(
                Context.CLIPBOARD_SERVICE,
            ) as ClipboardManager
            clipboard.setPrimaryClip(
                ClipData.newUri(contentResolver, fileName, uri),
            )
            toast("Image copied")
        }
    }

    private fun copyTextToClipboard(text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Xiaoying note", text),
        )
        toast("Copied")
    }

    private fun copyRichHtmlToClipboard(
        html: String,
        plainText: String,
        successMessage: String = "Rich text copied",
    ) {
        val normalizedHtml = html.take(4 * 1024 * 1024)
        val normalizedPlain = plainText
            .take(4 * 1024 * 1024)
            .ifBlank {
                normalizedHtml
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newHtmlText(
                "Xiaoying note",
                normalizedPlain,
                normalizedHtml,
            ),
        )
        toast(successMessage)
    }

    private fun wechatCopyMessage(audit: JournalWechatAudit): String =
        if (
            audit.warnings.any {
                it.code == "wechat-image-reupload"
            }
        ) {
            "Copied for WeChat. Re-upload photos if needed."
        } else {
            "Copied for WeChat"
        }

    private fun saveJournalLongImage(
        fileStem: String,
        html: String,
        requestId: String,
    ) {
        val density = resources.displayMetrics.density
        val captureWidth = (750 * density).roundToInt().coerceAtLeast(1)
        val captureView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.blockNetworkLoads = true
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(captureWidth, 1)
        }
        contentRoot.addView(captureView)
        captureView.translationX = -(captureWidth + 200).toFloat()

        fun cleanup() {
            runCatching { contentRoot.removeView(captureView) }
            runCatching { captureView.destroy() }
        }

        fun fail(message: String) {
            cleanup()
            emit(
                "onJournalLongImageSaved",
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", message),
            )
        }

        captureView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?,
            ): Boolean = true

            override fun onPageFinished(view: WebView, url: String?) {
                view.postDelayed({
                    view.evaluateJavascript(
                        "Math.ceil(Math.max(" +
                            "document.body.scrollHeight," +
                            "document.documentElement.scrollHeight))",
                    ) { rawHeight ->
                        val cssHeight = rawHeight
                            .trim()
                            .trim('"')
                            .toDoubleOrNull()
                            ?.toInt()
                            ?: 0
                        if (cssHeight <= 0) {
                            fail("The published page could not be measured.")
                            return@evaluateJavascript
                        }
                        val totalHeight = (cssHeight * density)
                            .roundToInt()
                            .coerceAtLeast(1)
                        if (totalHeight > 60_000) {
                            fail("This note is too long for one long-image export.")
                            return@evaluateJavascript
                        }
                        val pageHeight = (JournalLongImageExport.PAGE_CSS_HEIGHT * density)
                            .roundToInt()
                            .coerceAtLeast(1)
                        val pageCount = JournalLongImageExport.pageCount(
                            totalHeight,
                            pageHeight,
                        )
                        view.measure(
                            View.MeasureSpec.makeMeasureSpec(
                                captureWidth,
                                View.MeasureSpec.EXACTLY,
                            ),
                            View.MeasureSpec.makeMeasureSpec(
                                totalHeight,
                                View.MeasureSpec.EXACTLY,
                            ),
                        )
                        view.layout(0, 0, captureWidth, totalHeight)
                        view.post {
                            runCatching {
                                val folder = File(
                                    cacheDir,
                                    "journal-long-image/${UUID.randomUUID()}",
                                ).apply {
                                    deleteRecursively()
                                    mkdirs()
                                }
                                repeat(pageCount) { index ->
                                    val top = index * pageHeight
                                    val currentHeight = minOf(
                                        pageHeight,
                                        totalHeight - top,
                                    )
                                    val bitmap = Bitmap.createBitmap(
                                        captureWidth,
                                        currentHeight,
                                        Bitmap.Config.ARGB_8888,
                                    )
                                    val canvas = Canvas(bitmap)
                                    canvas.drawColor(Color.WHITE)
                                    canvas.translate(0f, -top.toFloat())
                                    view.draw(canvas)
                                    val name = JournalLongImageExport.pageName(
                                        fileStem,
                                        index,
                                        pageCount,
                                    )
                                    val output = File(folder, name)
                                    output.outputStream().use { stream ->
                                        check(
                                            bitmap.compress(
                                                Bitmap.CompressFormat.PNG,
                                                100,
                                                stream,
                                            ),
                                        )
                                    }
                                    bitmap.recycle()
                                    saveFileToDownloads(
                                        output,
                                        name,
                                        "image/png",
                                    )
                                }
                                emit(
                                    "onJournalLongImageSaved",
                                    JSONObject()
                                        .put("requestId", requestId)
                                        .put("pages", pageCount),
                                )
                                cleanup()
                            }.onFailure {
                                fail(it.message ?: "Could not save the long image.")
                            }
                        }
                    }
                }, 350)
            }
        }
        captureView.loadDataWithBaseURL(
            "file:///android_asset/",
            html,
            "text/html",
            "UTF-8",
            null,
        )
    }

    private fun forwardText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Forward note"))
    }

    private fun shareTextToPackage(
        text: String,
        packageName: String,
    ) {
        val target = packageName.trim()
        if (!target.matches(Regex("[A-Za-z0-9_.]+"))) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(target)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            startActivity(intent)
        }.onFailure {
            toast(
                if (target == "com.tencent.mm") {
                    "WeChat is not available on this phone."
                } else {
                    "This app is not available on this phone."
                },
            )
        }
    }

    private fun shareTextDocument(
        fileName: String,
        mimeType: String,
        content: String,
    ) {
        val normalizedMime = mimeType
            .ifBlank { "text/plain" }
            .take(100)
        val extension = when (normalizedMime) {
            "text/html" -> "html"
            "text/markdown" -> "md"
            else -> "txt"
        }
        val requested = fileName
            .ifBlank { "xiaoying-note.$extension" }
            .let { if (it.contains('.')) it else "$it.$extension" }
        val safeName = JournalShareRules.safeFileName(requested, 0)
        val folder = File(
            cacheDir,
            "journal-export/${UUID.randomUUID()}",
        ).apply {
            deleteRecursively()
            mkdirs()
        }
        val document = File(folder, safeName)
        document.writeText(
            content.take(4 * 1024 * 1024),
            Charsets.UTF_8,
        )
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            document,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = normalizedMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.nameWithoutExtension)
            clipData = ClipData.newRawUri(document.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(
            Intent.createChooser(intent, "Export note"),
        )
    }

    private fun shareXMindDocument(
        fileName: String,
        content: String,
    ) {
        val bytes = JournalXMindArchive.create(content)
        val requested = fileName
            .ifBlank { "xiaoying-mind-map.xmind" }
            .let {
                if (it.endsWith(".xmind", ignoreCase = true)) {
                    it
                } else {
                    "$it.xmind"
                }
            }
        val safeName = JournalShareRules.safeFileName(requested, 0)
        val folder = File(
            cacheDir,
            "journal-export/${UUID.randomUUID()}",
        ).apply {
            deleteRecursively()
            mkdirs()
        }
        val document = File(folder, safeName)
        document.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            document,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.xmind.workbook"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.nameWithoutExtension)
            clipData = ClipData.newRawUri(document.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(
            Intent.createChooser(intent, "Export mind map"),
        )
    }

    private fun downloadTextDocument(
        fileName: String,
        mimeType: String,
        content: String,
    ) {
        val normalizedMime = mimeType
            .ifBlank { "text/plain" }
            .take(100)
        val extension = when (normalizedMime) {
            "text/html" -> "html"
            "text/markdown" -> "md"
            else -> "txt"
        }
        val requested = fileName
            .ifBlank { "xiaoying-note.$extension" }
            .let { if (it.contains('.')) it else "$it.$extension" }
        val safeName = JournalShareRules.safeFileName(requested, 0)
        val folder = File(
            cacheDir,
            "journal-download/${UUID.randomUUID()}",
        ).apply {
            deleteRecursively()
            mkdirs()
        }
        val document = File(folder, safeName)
        document.writeText(
            content.take(4 * 1024 * 1024),
            Charsets.UTF_8,
        )
        saveFileToDownloads(
            document,
            safeName,
            normalizedMime,
            Environment.DIRECTORY_DOWNLOADS,
        )
    }

    private fun shareRasterDocument(
        fileName: String,
        mimeType: String,
        dataUrl: String,
    ) {
        val comma = dataUrl.indexOf(',')
        require(comma in 1 until dataUrl.length - 1) {
            "Image export data is invalid."
        }
        val bytes = Base64.decode(
            dataUrl.substring(comma + 1),
            Base64.DEFAULT,
        )
        require(bytes.size in 1..25 * 1024 * 1024) {
            "Image export is too large."
        }
        val normalizedMime = mimeType
            .ifBlank { "image/png" }
            .take(100)
        val extension = when (normalizedMime) {
            "application/pdf" -> "pdf"
            "image/jpeg" -> "jpg"
            else -> "png"
        }
        val requested = fileName
            .ifBlank { "xiaoying-mind-map.$extension" }
            .let { if (it.contains('.')) it else "$it.$extension" }
        val safeName = JournalShareRules.safeFileName(requested, 0)
        val folder = File(
            cacheDir,
            "journal-export/${UUID.randomUUID()}",
        ).apply {
            deleteRecursively()
            mkdirs()
        }
        val document = File(folder, safeName)
        if (normalizedMime == "application/pdf") {
            val bitmap = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
            ) ?: throw IllegalArgumentException(
                "Image export could not be decoded.",
            )
            val pageWidth = 595
            val pageHeight = (
                pageWidth.toFloat() * bitmap.height /
                    bitmap.width.coerceAtLeast(1)
                ).roundToInt().coerceIn(300, 4_200)
            val pdf = PdfDocument()
            val page = pdf.startPage(
                PdfDocument.PageInfo.Builder(
                    pageWidth,
                    pageHeight,
                    1,
                ).create(),
            )
            page.canvas.drawColor(Color.WHITE)
            val scale = minOf(
                pageWidth.toFloat() / bitmap.width.coerceAtLeast(1),
                pageHeight.toFloat() / bitmap.height.coerceAtLeast(1),
            )
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (pageWidth - drawWidth) / 2f
            val top = (pageHeight - drawHeight) / 2f
            page.canvas.drawBitmap(
                bitmap,
                null,
                RectF(
                    left,
                    top,
                    left + drawWidth,
                    top + drawHeight,
                ),
                Paint(
                    Paint.ANTI_ALIAS_FLAG or
                        Paint.FILTER_BITMAP_FLAG,
                ),
            )
            pdf.finishPage(page)
            FileOutputStream(document).use(pdf::writeTo)
            pdf.close()
            bitmap.recycle()
        } else {
            document.writeBytes(bytes)
        }
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            document,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = normalizedMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.nameWithoutExtension)
            clipData = ClipData.newRawUri(document.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(
            Intent.createChooser(intent, "Export mind map"),
        )
    }

    private fun shareJournalEntry(entryId: String, format: String) {
        val entry = findLocalTimelineEntry(entryId)
            ?: throw IllegalArgumentException("Note was not found.")
        val normalizedFormat = format.trim().lowercase()
        val isHtml = normalizedFormat == "html" ||
            normalizedFormat.startsWith("html-")
        if (
            normalizedFormat !in setOf(
                "markdown",
                "html",
                "html-editorial",
                "html-journal",
                "html-minimal",
                "html-wechat",
            )
        ) {
            throw IllegalArgumentException("Unsupported export format.")
        }
        val folder = File(
            cacheDir,
            "journal-share/${UUID.randomUUID()}",
        ).apply {
            deleteRecursively()
            mkdirs()
        }
        val sharedAttachments = mutableListOf<JournalExportAttachment>()
        val shared = mutableListOf<File>()
        val attachments = entry.optJSONArray("attachments")
        if (attachments != null) {
            for (index in 0 until attachments.length()) {
                val attachment = attachments.optJSONObject(index) ?: continue
                val source = journalAttachmentFile(attachment) ?: continue
                val safeName = JournalShareRules.safeFileName(
                    attachment.optString("file_name").ifBlank {
                        source.name
                    },
                    index,
                )
                val target = File(folder, safeName)
                val mimeType = attachment.optString("mime_type")
                    .ifBlank { normalizedMime(source, "") }
                val embeddedImage =
                    isHtml && mimeType.startsWith("image/")
                val shareImageFile =
                    embeddedImage && normalizedFormat == "html-wechat"
                if (!embeddedImage || shareImageFile) {
                    if (target.exists()) continue
                    source.copyTo(target, overwrite = false)
                    shared += target
                }
                sharedAttachments += JournalExportAttachment(
                    fileName = safeName,
                    mimeType = mimeType,
                    bytes = if (embeddedImage) {
                        source.readBytes()
                    } else {
                        ByteArray(0)
                    },
                    attachmentId = attachment.optString("id"),
                    href = if (embeddedImage) {
                        ""
                    } else {
                        safeName
                    },
                )
            }
        }
        val template = when (normalizedFormat) {
            "html-editorial" -> "editorial"
            "html-journal" -> "journal"
            "html-wechat" -> "wechat"
            else -> "minimal"
        }
        val content = if (isHtml) {
            JournalEntryExporter.renderHtml(
                entry,
                template,
                sharedAttachments,
            )
        } else {
            JournalEntryExporter.renderMarkdown(entry)
        }
        val extension = if (isHtml) "html" else "md"
        val mime = if (isHtml) "text/html" else "text/markdown"
        val document = File(
            folder,
            "${JournalEntryExporter.fileStem(entry)}.$extension",
        )
        document.writeText(content, Charsets.UTF_8)
        shared.add(0, document)
        val uris = shared.map { file ->
            FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file,
            )
        }
        val clip = ClipData.newRawUri(
            shared.first().name,
            uris.first(),
        )
        uris.drop(1).forEach { uri ->
            clip.addItem(ClipData.Item(uri))
        }
        val body = entry.optString("body")
            .ifBlank { entry.optString("transcript") }
            .trim()
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    ArrayList(uris),
                )
            }
        }.apply {
            putExtra(Intent.EXTRA_SUBJECT, document.nameWithoutExtension)
            putExtra(Intent.EXTRA_TEXT, body.take(600))
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(
            Intent.createChooser(
                intent,
                "Share note",
            ),
        )
    }

    private fun shareJournalEntryToWeChat(entryId: String) {
        val entry = findLocalTimelineEntry(entryId)
            ?: throw IllegalArgumentException("Note was not found.")
        val text = JournalShareRules.entryText(entry)
        if (text.isBlank()) {
            throw IllegalArgumentException("Note is empty.")
        }
        shareTextToPackage(text, "com.tencent.mm")
    }

    private fun copyJournalEntryWeChatRich(entryId: String) {
        val entry = findLocalTimelineEntry(entryId)
            ?: throw IllegalArgumentException("Note was not found.")
        val plainText = JournalShareRules.entryText(entry)
        ioExecutor.execute {
            runCatching {
                val embedded = mutableListOf<JournalExportAttachment>()
                entry.optJSONArray("attachments")?.let { attachments ->
                    for (index in 0 until attachments.length()) {
                        val attachment =
                            attachments.optJSONObject(index) ?: continue
                        val source = journalAttachmentFile(attachment)
                            ?: continue
                        val mimeType = attachment.optString("mime_type")
                            .ifBlank { normalizedMime(source, "") }
                        if (!mimeType.startsWith("image/")) continue
                        embedded += JournalExportAttachment(
                            fileName = JournalShareRules.safeFileName(
                                attachment.optString("file_name")
                                    .ifBlank { source.name },
                                index,
                            ),
                            mimeType = mimeType,
                            bytes = source.readBytes(),
                            attachmentId = attachment.optString("id"),
                            href = "",
                        )
                    }
                }
                JournalEntryExporter.renderWechatClipboard(
                    entry,
                    embedded,
                )
            }.onSuccess { clipboard ->
                mainHandler.post {
                    copyRichHtmlToClipboard(
                        clipboard.html,
                        plainText,
                        wechatCopyMessage(clipboard.audit),
                    )
                }
            }.onFailure {
                mainHandler.post {
                    toast(it.message ?: "Could not copy this note.")
                }
            }
        }
    }

    private fun journalAttachmentFile(attachment: JSONObject): File? {
        val id = attachment.optString("id")
        val direct = sequenceOf(
            attachment.optString("cached_path"),
            attachment.optString("local_path"),
        ).filter(String::isNotBlank)
            .map(::resolveLocalFile)
            .firstOrNull { it != null }
        return direct
            ?: id.takeIf(String::isNotBlank)?.let(mediaCache::find)
            ?: id.takeIf(String::isNotBlank)?.let(::audioCacheFile)
    }

    private fun resolveAttachmentPath(
        id: String,
        fileName: String,
    ): String {
        mediaCache.find(id.trim())?.let { return it.absolutePath }
        val cleanName = File(fileName.trim()).name
        if (cleanName.isBlank()) return ""
        return File(filesDir, "journal-outbox")
            .walkTopDown()
            .maxDepth(4)
            .filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    !file.name.endsWith(".display.jpg") &&
                    !file.name.endsWith(".part") &&
                    (
                        file.name == cleanName ||
                            file.name.endsWith("-$cleanName")
                        )
            }
            .maxByOrNull(File::lastModified)
            ?.absolutePath
            .orEmpty()
    }

    private fun searchText(text: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, text)
        }
        runCatching {
            startActivity(intent)
        }.onFailure {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "https://www.google.com/search?q=" +
                            Uri.encode(text),
                    ),
                ),
            )
        }
    }

    private fun translateJournalText(
        text: String,
        requestId: String,
    ) {
        val clean = text.trim().take(5_000)
        if (clean.isBlank()) {
            emitTextTranslation(
                requestId,
                error = "There is no text to translate.",
            )
            return
        }
        val targetIsEnglish =
            JournalTextTools.translationTarget(clean) == "en"
        val source = if (targetIsEnglish) {
            TranslateLanguage.CHINESE
        } else {
            TranslateLanguage.ENGLISH
        }
        val target = if (targetIsEnglish) {
            TranslateLanguage.ENGLISH
        } else {
            TranslateLanguage.CHINESE
        }
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build(),
        )
        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(clean)
                    .addOnSuccessListener { translated ->
                        emitTextTranslation(
                            requestId,
                            text = translated,
                        )
                    }
                    .addOnFailureListener {
                        emitTextTranslation(
                            requestId,
                            error = "On-device translation failed.",
                        )
                    }
                    .addOnCompleteListener {
                        translator.close()
                    }
            }
            .addOnFailureListener {
                emitTextTranslation(
                    requestId,
                    error = "The translation model could not be downloaded.",
                )
                translator.close()
            }
    }

    private fun emitTextTranslation(
        requestId: String,
        text: String = "",
        error: String = "",
    ) {
        emit(
            "onTextTranslation",
            JSONObject()
                .put("requestId", requestId)
                .put("text", text)
                .put("error", error),
        )
    }

    private fun setJournalEntryMood(
        entryId: String,
        mood: Int,
        requestId: String,
    ) {
        ioExecutor.execute {
            runCatching {
                postMetadataStore.setMood(
                    entryId,
                    mood.takeIf { it in 1..JOURNAL_MOOD_COUNT },
                )
            }.onSuccess {
                mainHandler.post {
                    emit(
                        "onJournalEntryMoodSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("entryId", entryId)
                            .put(
                                "mood",
                                mood.takeIf {
                                    it in 1..JOURNAL_MOOD_COUNT
                                } ?: JSONObject.NULL,
                            )
                            .put("error", ""),
                    )
                    loadTimeline()
                }
            }.onFailure { error ->
                mainHandler.post {
                    emit(
                        "onJournalEntryMoodSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("entryId", entryId)
                            .put(
                                "error",
                                error.message ?: "Could not save mood",
                            ),
                    )
                }
            }
        }
    }

    private fun setJournalEntryAiExcluded(
        entryId: String,
        excluded: Boolean,
        requestId: String,
    ) {
        ioExecutor.execute {
            val result = runCatching {
                val existing = findLocalTimelineEntry(entryId)
                    ?: throw IllegalArgumentException("Note was not found.")
                val clientEntryId = existing.optString("client_entry_id")
                localMetadataStore.setAiExcluded(
                    entryId,
                    clientEntryId,
                    excluded,
                )
                val localPending = outbox.setLocalAiExcluded(
                    clientEntryId,
                    excluded,
                )
                if (localPending == null && !entryId.startsWith("local-")) {
                    outbox.queueAiExcluded(
                        entryId,
                        excluded,
                        existing.optString("markdown_revision"),
                    )
                }
                JournalSyncJobService.schedule(this)
                val evidenceIds = listOf(entryId, clientEntryId)
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .distinct()
                evidenceIds.forEach { id ->
                    if (excluded) {
                        yingPersonalContextStore.suppressMemoriesForEntry(id)
                        yingSessionStore.deleteSessionsForEntry(id)
                    } else {
                        yingPersonalContextStore.restoreMemoriesForEntry(id)
                    }
                }
                val snapshot = localEntrySnapshot(entryId)
                PhoneSemanticRag.refresh(aiTimelinePayload())
                snapshot
            }
            mainHandler.post {
                val payload = JSONObject()
                    .put("requestId", requestId)
                    .put("entryId", entryId)
                    .put("aiExcluded", excluded)
                result.onSuccess { entry ->
                    payload
                        .put("entry", entry)
                        .put("error", "")
                    loadTimeline()
                }.onFailure { error ->
                    payload.put(
                        "error",
                        error.message ?: "AI access could not be saved.",
                    )
                }
                emit("onJournalEntryAiExcluded", payload)
            }
        }
    }

    private fun setJournalEntryCover(
        entryId: String,
        attachmentId: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val result = runCatching {
                val existing = findLocalTimelineEntry(entryId)
                    ?: throw IllegalArgumentException("Note was not found.")
                val cleanId = attachmentId.trim()
                if (cleanId.isNotBlank()) {
                    val attachments = existing.optJSONArray("attachments")
                        ?: JSONArray()
                    val valid = (0 until attachments.length())
                        .mapNotNull(attachments::optJSONObject)
                        .any { file ->
                            file.optString("id") == cleanId &&
                                file.optString("mime_type")
                                    .startsWith("image/")
                        } ||
                        existing.optString("body_html")
                            .contains(cleanId)
                    require(valid) {
                        "Choose a photo from this note."
                    }
                }
                localMetadataStore.setCover(
                    entryId,
                    existing.optString("client_entry_id"),
                    cleanId,
                )
                localEntrySnapshot(entryId)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    payload
                        .put("entryId", entryId)
                        .put(
                            "coverAttachmentId",
                            it.optString("journal_cover_attachment_id"),
                        )
                        .put("entry", it)
                        .put("error", "")
                    loadTimeline()
                }.onFailure { error ->
                    payload.put(
                        "error",
                        error.message ?: "Cover could not be saved.",
                    )
                }
                emit("onJournalEntryCoverSaved", payload)
            }
        }
    }

    private fun emitCalendarEvents(
        requestId: String,
        error: String = "",
        addedId: String = "",
    ) {
        emit(
            "onCalendarEvents",
            JSONObject()
                .put("requestId", requestId)
                .put("items", calendarEventStore.asJson())
                .put("addedId", addedId)
                .put("error", error),
        )
    }

    private fun loadMoodCheckins(limit: Int): String =
        runCatching {
            JSONObject()
                .put("ok", true)
                .put("items", moodCheckinStore.list(limit))
                .toString()
        }.getOrElse { error ->
            JSONObject()
                .put("ok", false)
                .put("items", JSONArray())
                .put(
                    "error",
                    error.message ?: "Could not load mood check-ins.",
                )
                .toString()
        }

    private fun saveMoodCheckin(payloadJson: String): String =
        runCatching {
            val item = moodCheckinStore.save(JSONObject(payloadJson))
            JSONObject()
                .put("ok", true)
                .put("item", item)
                .toString()
        }.getOrElse { error ->
            JSONObject()
                .put("ok", false)
                .put(
                    "error",
                    error.message ?: "Could not save mood check-in.",
                )
                .toString()
        }

    private fun deleteMoodCheckin(id: String): String =
        runCatching {
            val deleted = moodCheckinStore.delete(id)
            JSONObject()
                .put("ok", deleted)
                .put(
                    "error",
                    if (deleted) {
                        ""
                    } else {
                        "Mood check-in was not found."
                    },
                )
                .toString()
        }.getOrElse { error ->
            JSONObject()
                .put("ok", false)
                .put(
                    "error",
                    error.message ?: "Could not delete mood check-in.",
                )
                .toString()
        }

    private fun saveCalendarEvent(
        date: String,
        text: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val result = runCatching {
                calendarEventStore.add(date, text)
            }
            mainHandler.post {
                emitCalendarEvents(
                    requestId,
                    result.exceptionOrNull()?.message.orEmpty(),
                    result.getOrNull()?.id.orEmpty(),
                )
            }
        }
    }

    private fun deleteCalendarEvent(
        id: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val removed = runCatching {
                calendarEventStore.remove(id)
            }
            mainHandler.post {
                emitCalendarEvents(
                    requestId,
                    if (removed.getOrNull() == false) {
                        "Calendar event was not found."
                    } else {
                        removed.exceptionOrNull()?.message.orEmpty()
                    },
                )
            }
        }
    }

    private fun restoreCalendarEvent(
        eventJson: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val result = runCatching {
                val value = JSONObject(eventJson)
                val event = JournalCalendarEvent(
                    id = value.optString("id").trim(),
                    date = LocalDate.parse(
                        value.optString("date").trim(),
                    ).toString(),
                    text = value.optString("text").trim().take(10_000),
                    createdAt = value.optString("createdAt").trim(),
                )
                require(event.id.isNotBlank()) {
                    "Calendar event id is required."
                }
                require(event.text.isNotBlank()) {
                    "Calendar text is required."
                }
                calendarEventStore.restore(event)
            }
            mainHandler.post {
                emitCalendarEvents(
                    requestId,
                    result.exceptionOrNull()?.message.orEmpty(),
                )
            }
        }
    }

    private fun refreshJournalWeatherIfNeeded(force: Boolean = false) {
        val settings = JournalSettings.load(this)
        val latitude = settings.weatherLatitude ?: return
        val longitude = settings.weatherLongitude ?: return
        if (!settings.weatherConfigured) return
        val date = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString()
        val cached = postMetadataStore.getWeather(date)
        if (!force && cached?.observedAt?.startsWith(date) == true) return
        if (weatherRefreshInFlight) return
        weatherRefreshInFlight = true
        ioExecutor.execute {
            weatherClient.fetchToday(
                latitude,
                longitude,
                settings.weatherLocationName,
            ) { result ->
                result.onSuccess { weather ->
                    postMetadataStore.setWeather(date, weather)
                    mainHandler.post {
                        weatherRefreshInFlight = false
                        loadTimeline()
                    }
                }.onFailure {
                    weatherRefreshInFlight = false
                }
            }
        }
    }

    private fun saveEditorDraft(payloadJson: String, requestId: String) {
        val savedAtMillis = requestId.toLongOrNull()
            ?: System.currentTimeMillis()
        val stored = runCatching {
            val payload = JSONObject(payloadJson)
            val tags = payload.optJSONArray("tags")
                ?.let { values ->
                    (0 until values.length()).map(values::optString)
                }
                .orEmpty()
            val draftFiles = payload.optJSONArray("draftFiles")
                ?: JSONArray()
            val draftId = payload.optString("draftId")
            editorDraftStore.save(
                draftId = draftId,
                entryId = payload.optString("entryId"),
                body = payload.optString("body"),
                tags = tags,
                expectedRevision = payload.optString("expectedRevision"),
                mode = payload.optString("mode", "edit"),
                draftFilesJson = draftFiles.toString(),
                themeId = payload.optString(
                    "themeId",
                    "sakura-paper",
                ),
                html = payload.optString("html"),
                bodyDocument = payload.optJSONObject("document"),
                editor = payload.optString("editor", "v2"),
                clientEntryId = payload.optString("clientEntryId"),
                localPending = payload.optBoolean("localPending", false),
                title = payload.optString("title"),
                themeCss = payload.optString("themeCss"),
                savedAtMillis = savedAtMillis,
            )
            draftId to draftFiles
        }
        val storedValue = stored.getOrElse { error ->
            mainHandler.post {
                emit(
                    "onEditorDraftSaved",
                    JSONObject()
                        .put("requestId", requestId)
                        .put(
                            "error",
                            error.message ?: "Could not save editor draft",
                        ),
                )
            }
            return
        }
        val (draftId, draftFiles) = storedValue
        ioExecutor.execute {
            runCatching {
                mediaCache.replaceFileReferences(
                    sourceType = "draft",
                    sourceId = draftId,
                    files = draftFiles,
                )
                val holdOwner = "editor-draft:$draftId"
                mediaCache.releaseAttachmentHold(holdOwner)
                mediaCache.holdDraftFiles(holdOwner, draftFiles)
            }.onSuccess {
                mainHandler.post {
                    emit(
                        "onEditorDraftSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("error", ""),
                    )
                }
            }.onFailure { error ->
                mainHandler.post {
                    emit(
                        "onEditorDraftSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put(
                                "error",
                                error.message ?: "Could not save editor draft",
                            ),
                    )
                }
            }
        }
    }

    private fun updateJournalWidgetSnapshot(todayCount: Int) {
        ioExecutor.execute {
            runCatching {
                widgetSnapshotStore.update(todayCount)
                mainHandler.post {
                    JournalWidgetProvider.updateAll(this)
                }
            }
        }
    }

    private fun reconcileDraftMediaReferences() {
        editorDraftStore.list(100).forEach { summary ->
            val draftId = summary.optString("draftId")
            if (draftId.isBlank()) return@forEach
            val draft = editorDraftStore.load(draftId) ?: return@forEach
            mediaCache.replaceFileReferences(
                sourceType = "draft",
                sourceId = draftId,
                files = draft.optJSONArray("draftFiles") ?: JSONArray(),
            )
        }
    }

    private fun reconcileMediaReferencesInBackground() {
        if (!mediaReconciliationInFlight.compareAndSet(false, true)) {
            return
        }
        mediaExecutor.execute {
            try {
                val migrated = mediaCache.migrateLegacyCache()
                reconcileDraftMediaReferences()
                reconcileVersionMediaReferences()
                reconcileYingWorkspaceMediaReferences()
                reconcileDirectoryMediaReferences(
                    File(filesDir, "journal-albums"),
                    "album",
                )
                reconcileDirectoryMediaReferences(
                    File(filesDir, "journal-map-previews"),
                    "map_cache",
                )
                reconcileDirectoryMediaReferences(
                    File(filesDir, "journal-captures"),
                    "capture",
                )
                val variantsBackfilled =
                    mediaCache.backfillOutboxImageVariants(
                        File(filesDir, "journal-outbox"),
                        maxItems = 4,
                    ) +
                        mediaCache.backfillImageVariants(maxItems = 8)
                mediaCache.purgeReclaimable()
                if (
                    (
                        migrated > 0 ||
                            variantsBackfilled > 0
                        ) &&
                    pageReady
                ) {
                    mainHandler.post {
                        if (variantsBackfilled > 0) {
                            webView.evaluateJavascript(
                                "window.refreshJournalTimelineMedia&&" +
                                    "window.refreshJournalTimelineMedia()",
                                null,
                            )
                        }
                        loadTimeline()
                    }
                }
            } finally {
                mediaReconciliationInFlight.set(false)
            }
        }
    }

    private fun reconcileYingWorkspaceMediaReferences() {
        val files = mutableListOf<Pair<String, File>>()
        collectYingWorkspaceFiles("", files)
        val bySource = linkedMapOf<String, JSONArray>()
        files.forEach { (relativePath, file) ->
            val extension = file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extension)
                ?: "application/octet-stream"
            bySource[relativePath] = JSONArray().put(
                JSONObject()
                    .put("path", file.absolutePath)
                    .put("name", file.name)
                    .put("mimeType", mime),
            )
        }
        mediaCache.replaceSourceFileSet("ying_workspace", bySource)
    }

    private fun reconcileVersionMediaReferences() {
        val bySource = linkedMapOf<String, JSONArray>()
        versionStore.listForMediaReference().forEach { (sourceId, body) ->
            val paths = linkedSetOf<String>()
            Regex(
                """!\[[^\]]*]\(\s*<?([^)>\s]+)>?(?:\s+["'][^"']*["'])?\s*\)""",
            ).findAll(body).forEach { match ->
                paths += match.groupValues[1]
            }
            Regex(
                """(?is)<img\b[^>]*\bsrc\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s>]+))""",
            ).findAll(body).forEach { match ->
                match.groupValues.drop(1)
                    .firstOrNull(String::isNotBlank)
                    ?.let(paths::add)
            }
            val files = JSONArray()
            paths.forEach { rawPath ->
                val path = Uri.decode(
                    rawPath
                        .removePrefix("file://")
                        .substringBefore('?')
                        .substringBefore('#'),
                )
                if (
                    path.isBlank() ||
                    path.startsWith("data:") ||
                    path.startsWith("http://") ||
                    path.startsWith("https://")
                ) {
                    return@forEach
                }
                val file = File(path)
                if (!file.isFile || file.length() <= 0L) {
                    return@forEach
                }
                val mime = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(file.extension.lowercase())
                    ?: "application/octet-stream"
                files.put(
                    JSONObject()
                        .put("path", file.absolutePath)
                        .put("name", file.name)
                        .put("mimeType", mime),
                )
            }
            bySource[sourceId] = files
        }
        mediaCache.replaceSourceFileSet("version", bySource)
    }

    private fun collectYingWorkspaceFiles(
        relativePath: String,
        output: MutableList<Pair<String, File>>,
    ) {
        if (output.size >= MAX_MEDIA_REFERENCE_SCAN_FILES) return
        val items = runCatching {
            yingWorkspaceStore.list(relativePath)
        }.getOrNull() ?: return
        for (index in 0 until items.length()) {
            if (output.size >= MAX_MEDIA_REFERENCE_SCAN_FILES) return
            val item = items.optJSONObject(index) ?: continue
            val path = item.optString("path")
            if (path.isBlank()) continue
            if (item.optString("type") == "directory") {
                collectYingWorkspaceFiles(path, output)
            } else {
                val file = runCatching {
                    yingWorkspaceStore.fileFor(path)
                }.getOrNull() ?: continue
                if (file.isFile && file.length() > 0L) {
                    output += path to file
                }
            }
        }
    }

    private fun reconcileDirectoryMediaReferences(
        root: File,
        sourceType: String,
    ) {
        if (!root.isDirectory) {
            mediaCache.replaceSourceFileSet(
                sourceType,
                emptyMap(),
            )
            return
        }
        val files = mutableListOf<Pair<String, File>>()
        collectDirectoryFiles(root, root, files)
        val bySource = linkedMapOf<String, JSONArray>()
        files.forEach { (relativePath, file) ->
            if (bySource.size >= MAX_MEDIA_REFERENCE_SCAN_FILES) {
                return@forEach
            }
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(file.extension.lowercase())
                ?: "application/octet-stream"
            bySource[relativePath] = JSONArray().put(
                JSONObject()
                    .put("path", file.absolutePath)
                    .put("name", file.name)
                    .put("mimeType", mime),
            )
        }
        mediaCache.replaceSourceFileSet(sourceType, bySource)
    }

    private fun collectDirectoryFiles(
        root: File,
        directory: File,
        output: MutableList<Pair<String, File>>,
    ) {
        if (output.size >= MAX_MEDIA_REFERENCE_SCAN_FILES) return
        val files = directory.listFiles().orEmpty().sortedBy { it.name }
        files.forEach { file ->
            if (output.size >= MAX_MEDIA_REFERENCE_SCAN_FILES) {
                return@forEach
            }
            if (file.isDirectory) {
                collectDirectoryFiles(root, file, output)
            } else if (file.isFile && file.length() > 0L) {
                val relative = file.relativeTo(root).path
                    .replace(File.separatorChar, '/')
                output += relative to file
            }
        }
    }

    private fun loadEditorDraft(draftId: String): String =
        editorDraftStore.load(draftId)?.toString().orEmpty()

    private fun isEditorDraftDiscarded(draftId: String): Boolean =
        editorDraftStore.isDiscarded(draftId)

    private fun listEditorDrafts(): String {
        val items = JSONArray()
        editorDraftStore.list(50).forEach(items::put)
        return items.toString()
    }

    private fun trashEditorDraft(draftId: String): Boolean {
        val trashed = editorDraftStore.trash(draftId)
        if (trashed) {
            mediaCache.unregisterSourceReferences("draft", draftId)
            mediaCache.releaseAttachmentHold("editor-draft:$draftId")
        }
        return trashed
    }

    private fun trashAllEditorDrafts(): String {
        val ids = editorDraftStore.trashAll()
        ids.forEach { draftId ->
            mediaCache.unregisterSourceReferences("draft", draftId)
            mediaCache.releaseAttachmentHold("editor-draft:$draftId")
        }
        return JSONArray(ids).toString()
    }

    private fun restoreEditorDraft(draftId: String): Boolean {
        val restored = editorDraftStore.restore(draftId)
        if (restored) {
            val files = editorDraftStore.load(draftId)
                ?.optJSONArray("draftFiles")
                ?: JSONArray()
            mediaCache.holdDraftFiles(
                "editor-draft:$draftId",
                files,
            )
        }
        return restored
    }

    private fun pickJournalStyleSheet(requestId: String) {
        pendingStyleSheetRequestId = requestId
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf(
                    "text/css",
                    "text/plain",
                    "application/json",
                    "application/vnd.xiaoying.pack+json",
                    "application/x-xiaoyingpack",
                    "application/octet-stream",
                ),
            )
        }
        startActivityForResult(intent, REQUEST_STYLE_SHEET)
    }

    private fun pickMindMapFile(requestId: String) {
        val normalized = requestId.trim().take(80)
        if (normalized.isBlank()) return
        pendingMindMapImportRequestId = normalized
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf(
                    "text/x-opml",
                    "text/xml",
                    "application/xml",
                    "application/x-freemind",
                    "text/markdown",
                    "text/plain",
                    "application/json",
                    "application/vnd.xmind.workbook",
                    "application/x-xmind",
                    "application/zip",
                    "application/octet-stream",
                ),
            )
        }
        runCatching {
            startActivityForResult(intent, REQUEST_MIND_MAP_IMPORT)
        }.onFailure {
            pendingMindMapImportRequestId = ""
            emit(
                "onMindMapImportLoaded",
                JSONObject()
                    .put("requestId", normalized)
                    .put(
                        "error",
                        "Could not open the mind map file picker.",
                    ),
            )
        }
    }

    private fun pickJournalStyleReference(
        name: String,
        scope: String,
        requestId: String,
    ) {
        if (requestId.isBlank()) return
        pendingStyleReferenceName = name.trim().take(80)
        pendingStyleReferenceScope =
            scope.trim().lowercase().takeIf {
                it == "component"
            } ?: "template"
        pendingStyleReferenceRequestId = requestId
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(intent, REQUEST_STYLE_REFERENCE)
    }

    private fun clearPendingStyleReference() {
        pendingStyleReferenceName = ""
        pendingStyleReferenceScope = "template"
        pendingStyleReferenceRequestId = ""
    }

    private fun importJournalStyleReferenceFrom(uri: Uri) {
        val requestId = pendingStyleReferenceRequestId
        val name = pendingStyleReferenceName
        val scope = pendingStyleReferenceScope
        clearPendingStyleReference()
        if (requestId.isBlank()) return
        ioExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            runCatching {
                val imported = copyUriToCache(uri)
                    ?: error("The selected screenshot is unavailable.")
                captureYingStyleReference(
                    JSONObject()
                        .put("path", imported.path)
                        .put("sourceName", imported.name)
                        .put("requestedName", name)
                        .put("scope", scope)
                        .put("autoSave", false),
                )
            }.onSuccess {
                event.put("result", it)
            }.onFailure {
                event.put(
                    "error",
                    it.message ?: "Could not analyze the screenshot.",
                )
            }
            mainHandler.post {
                emit("onJournalStyleCaptured", event)
            }
        }
    }

    private fun captureYingStyleReference(
        arguments: JSONObject,
    ): JSONObject {
        val requestedName = arguments.optString("requestedName")
            .trim()
            .take(80)
        val scope = arguments.optString("scope")
            .trim()
            .lowercase()
            .takeIf { it == "component" }
            ?: "template"
        val autoSave = arguments.optBoolean("autoSave", false)
        val url = arguments.optString("url").trim()
        if (url.isNotBlank()) {
            val result = styleCaptureClient.capture(url)
            if (requestedName.isNotBlank()) {
                result.put("name", requestedName)
            }
            return result
                .put("kind", "template")
                .put("autoSave", autoSave)
        }
        val settings = JournalSettings.load(this)
        require(settings.yingCloudConsent) {
            "Enable Online AI before sending a screenshot for visual analysis."
        }
        val sourceName = arguments.optString("sourceName")
            .trim()
            .take(240)
        val path = arguments.optString("path").trim()
        val file = File(path).canonicalFile
        require(file.isFile) { "The reference screenshot is unavailable." }
        require(
            file.startsWith(filesDir.canonicalFile) ||
                file.startsWith(cacheDir.canonicalFile),
        ) {
            "The reference screenshot is outside the phone workspace."
        }
        val dataUrl = encodeImageDataUrl(file)
        return styleReferenceExtractor.extract(
            settings = settings,
            preferredProvider =
                settings.modelProfileIdFor(JournalAiTask.IMAGE)
                    .ifBlank { "minimax" },
            imageDataUrl = dataUrl,
            requestedName = requestedName,
            scope = scope,
            sourceName = sourceName.ifBlank { file.name },
        ).put("autoSave", autoSave)
    }

    private fun importJournalStyleSheetFrom(uri: Uri) {
        val requestId = pendingStyleSheetRequestId
        pendingStyleSheetRequestId = ""
        if (requestId.isBlank()) return
        mediaExecutor.execute {
            val result = runCatching {
                val name = contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else ""
                }.orEmpty().ifBlank {
                    uri.lastPathSegment ?: "stylesheet.css"
                }
                val limit = 1024 * 1024
                val text = StringBuilder()
                contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { reader ->
                        val buffer = CharArray(8192)
                        while (text.length < limit) {
                            val count = reader.read(
                                buffer,
                                0,
                                minOf(buffer.size, limit - text.length),
                            )
                            if (count < 0) break
                            text.append(buffer, 0, count)
                        }
                    }
                check(text.isNotBlank()) { "The stylesheet is empty." }
                JSONObject()
                    .put("requestId", requestId)
                    .put("name", name)
                    .put("css", text.toString())
                    .put("error", "")
            }.getOrElse { error ->
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", error.message ?: "Could not read stylesheet")
            }
            mainHandler.post {
                emit("onJournalStyleSheetLoaded", result)
            }
        }
    }

    private fun importMindMapFileFrom(uri: Uri) {
        val requestId = pendingMindMapImportRequestId
        pendingMindMapImportRequestId = ""
        if (requestId.isBlank()) return
        mediaExecutor.execute {
            val result = runCatching {
                val name = contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else ""
                }.orEmpty().ifBlank {
                    uri.lastPathSegment ?: "mind-map"
                }
                val isXMind = name.endsWith(
                    ".xmind",
                    ignoreCase = true,
                )
                val limit = if (isXMind) {
                    20 * 1024 * 1024
                } else {
                    1024 * 1024
                }
                val bytes = ByteArrayOutputStream()
                contentResolver.openInputStream(uri)
                    ?.use { input ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= limit) {
                                if (isXMind) {
                                    "XMind file is larger than 20 MB."
                                } else {
                                    "Mind map file is larger than 1 MB."
                                }
                            }
                            bytes.write(buffer, 0, count)
                        }
                    } ?: error("The mind map file could not be opened.")
                val raw = bytes.toByteArray()
                val extracted = if (isXMind) {
                    JournalXMindArchive.extract(raw)
                } else {
                    null
                }
                val content = extracted?.content
                    ?: raw.toString(Charsets.UTF_8)
                check(content.isNotBlank()) {
                    "The mind map file is empty."
                }
                JSONObject()
                    .put("requestId", requestId)
                    .put("name", name)
                    .put("content", content)
                    .put("format", extracted?.format.orEmpty())
                    .put("error", "")
            }.getOrElse { error ->
                JSONObject()
                    .put("requestId", requestId)
                    .put(
                        "error",
                        error.message ?: "Could not read mind map file.",
                    )
            }
            mainHandler.post {
                emit("onMindMapImportLoaded", result)
            }
        }
    }

    private fun loadJournalCustomCss(): String = customCssStore.load()

    private fun loadJournalAppearance(): String =
        appearanceStore.load().toString()

    private fun saveJournalAppearance(payload: String): String =
        appearanceStore.save(JSONObject(payload)).toString()

    private fun resetJournalAppearance(): String =
        appearanceStore.reset().toString()

    private fun saveJournalCustomCss(css: String, requestId: String) {
        ioExecutor.execute {
            runCatching {
                customCssStore.save(css)
            }.onSuccess { normalized ->
                mainHandler.post {
                    emit(
                        "onJournalCssSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("css", normalized)
                            .put("error", ""),
                    )
                }
            }.onFailure { error ->
                mainHandler.post {
                    emit(
                        "onJournalCssSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put(
                                "error",
                                error.message ?: "Could not save custom CSS",
                            ),
                    )
                }
            }
        }
    }

    private fun resetJournalCustomCss(requestId: String) {
        ioExecutor.execute {
            runCatching {
                customCssStore.reset()
            }.onSuccess {
                mainHandler.post {
                    emit(
                        "onJournalCssSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("css", "")
                            .put("error", ""),
                    )
                }
            }.onFailure { error ->
                mainHandler.post {
                    emit(
                        "onJournalCssSaved",
                        JSONObject()
                            .put("requestId", requestId)
                            .put(
                                "error",
                                error.message ?: "Could not reset custom CSS",
                            ),
                    )
                }
            }
        }
    }

    private fun deleteEditorDraft(draftId: String) {
        if (draftId.isBlank()) return
        editorDraftStore.remove(
            draftId,
            System.currentTimeMillis(),
        )
        if (!ioExecutor.isShutdown) {
            ioExecutor.execute {
                mediaCache.unregisterSourceReferences("draft", draftId)
                mediaCache.releaseAttachmentHold("editor-draft:$draftId")
            }
        }
    }

    private fun scheduleTextReminder(text: String) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATIONS,
            )
        }
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.now(zone)
        DatePickerDialog(
            this,
            R.style.Theme_Xiaoying_Dialog,
            { _, year, month, day ->
                TimePickerDialog(
                    this,
                    R.style.Theme_Xiaoying_Dialog,
                    { _, hour, minute ->
                        val triggerAt = JournalTextTools.futureReminderMillis(
                            year = year,
                            month = month + 1,
                            day = day,
                            hour = hour,
                            minute = minute,
                            nowMillis = System.currentTimeMillis(),
                            zone = zone,
                        )
                        if (triggerAt == null) {
                            toast("Choose a future time for the reminder.")
                        } else {
                            setTextReminder(
                                text = text,
                                triggerAtMillis = triggerAt,
                            )
                        }
                    },
                    now.hour,
                    now.minute,
                    true,
                ).show()
            },
            now.year,
            now.monthValue - 1,
            now.dayOfMonth,
        ).show()
    }

    private fun setTextReminder(
        text: String,
        triggerAtMillis: Long,
    ) {
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val requestCode = (triggerAtMillis xor text.hashCode().toLong())
            .toInt()
        val pending = PendingIntent.getBroadcast(
            this,
            requestCode,
            Intent(this, JournalReminderReceiver::class.java)
                .putExtra(JournalReminderReceiver.EXTRA_TEXT, text),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
        alarm.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pending,
        )
        toast("Reminder set")
    }

    private fun checkStorageHealth() {
        ioExecutor.execute {
            emit("onStorageHealth", storageHealthPayload())
        }
    }

    private fun storageHealthPayload(): JSONObject {
        val payload = outbox.cachedTimelineSnapshot()
        val items = payload.optJSONArray("items")
        val issues = JSONArray()
        val issueKeys = mutableSetOf<String>()
        fun addIssue(value: JSONObject) {
            val key = value.optString("kind") + ":" +
                value.optString("attachmentId") + ":" +
                value.optString("entryId") + ":" +
                value.optString("path")
            if (issueKeys.add(key)) issues.put(value)
        }
        val registryIssues = mediaCache.registryIntegrityIssues()
        for (index in 0 until registryIssues.length()) {
            registryIssues.optJSONObject(index)?.let(::addIssue)
        }
        var attachmentCount = 0
        if (items != null) {
            for (itemIndex in 0 until items.length()) {
                val attachments = items
                    .optJSONObject(itemIndex)
                    ?.optJSONArray("attachments")
                    ?: continue
                for (attachmentIndex in 0 until attachments.length()) {
                    val attachment = attachments.optJSONObject(
                        attachmentIndex,
                    ) ?: continue
                    attachmentCount += 1
                    val id = attachment.optString("id")
                    val local = sequenceOf(
                        attachment.optString("cached_path"),
                        attachment.optString("local_path"),
                    ).map(::File)
                        .firstOrNull { it.isFile && it.length() > 0L }
                    if (
                        local == null &&
                        mediaCache.find(id) == null &&
                        audioCacheFile(id) == null
                    ) {
                        val diagnosis =
                            mediaCache.diagnoseAttachment(id)
                        addIssue(
                            JSONObject()
                                .put("attachmentId", id)
                                .put(
                                    "fileName",
                                    attachment.optString("file_name"),
                                )
                                .put(
                                    "mimeType",
                                    attachment.optString("mime_type"),
                                )
                                .put(
                                    "kind",
                                    diagnosis.optString("kind")
                                        .ifBlank { "missing_file" },
                                ),
                        )
                    }
                }
            }
        }
        val pending = outbox.pending()
        pending.forEach { item ->
            item.files.forEach { file ->
                if (!File(file.path).isFile) {
                    addIssue(
                        JSONObject()
                            .put("attachmentId", item.id)
                            .put("entryId", item.id)
                            .put("path", file.path)
                            .put("fileName", file.name)
                            .put("mimeType", file.mimeType)
                            .put("kind", "missing_pending_file"),
                    )
                }
            }
        }
        return JSONObject()
            .put(
                "status",
                if (issues.length() == 0 && pending.none { it.status == "failed" })
                    "ok"
                else "warning",
            )
            .put("entryCount", items?.length() ?: 0)
            .put("attachmentCount", attachmentCount)
            .put("pendingCount", pending.size)
            .put(
                "failedCount",
                pending.count { it.status == "failed" },
            )
            .put(
                "lastSyncError",
                pending.lastOrNull { it.error.isNotBlank() }?.error.orEmpty(),
            )
            .put("issueCount", issues.length())
            .put("issues", issues)
    }

    private fun databaseMigrationSelfTest(): JSONObject {
        check(
            applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        ) {
            "Database migration self-test is debug-only."
        }
        val databaseName = "journal-migration-self-test.sqlite3"
        val databaseFile = getDatabasePath(databaseName)
        listOf(
            databaseFile,
            File("${databaseFile.path}-wal"),
            File("${databaseFile.path}-shm"),
        ).forEach(File::delete)
        databaseFile.parentFile?.mkdirs()
        var upgraded: JournalOutbox? = null
        try {
            SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { legacy ->
                legacy.execSQL(
                    """
                    CREATE TABLE outbox (
                        id TEXT PRIMARY KEY,
                        kind TEXT NOT NULL,
                        body TEXT NOT NULL,
                        tags_json TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        files_json TEXT NOT NULL,
                        status TEXT NOT NULL,
                        error TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                legacy.execSQL(
                    """
                    CREATE TABLE timeline_cache (
                        date_key TEXT PRIMARY KEY,
                        payload_json TEXT NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                legacy.execSQL(
                    """
                    CREATE TABLE pending_deletes (
                        entry_id TEXT NOT NULL,
                        attachment_id TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        PRIMARY KEY(entry_id, attachment_id)
                    )
                    """.trimIndent(),
                )
                legacy.execSQL(
                    """
                    CREATE TABLE trashed_outbox (
                        id TEXT PRIMARY KEY,
                        kind TEXT NOT NULL,
                        body TEXT NOT NULL,
                        tags_json TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        files_json TEXT NOT NULL,
                        status TEXT NOT NULL,
                        error TEXT NOT NULL,
                        deleted_at TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                legacy.insertOrThrow(
                    "outbox",
                    null,
                    ContentValues().apply {
                        put("id", "migration-legacy")
                        put("kind", "text")
                        put("body", "legacy body")
                        put("tags_json", "[]")
                        put("created_at", "2026-01-01T00:00:00Z")
                        put("files_json", "[]")
                        put("status", "pending")
                        put("error", "")
                    },
                )
                legacy.insertOrThrow(
                    "pending_deletes",
                    null,
                    ContentValues().apply {
                        put("entry_id", "legacy-entry")
                        put("attachment_id", "legacy-image")
                        put("created_at", 1L)
                    },
                )
                legacy.version = 4
            }

            upgraded = JournalOutbox(this, databaseName)
            val database = upgraded.writableDatabase
            check(database.version == 12) {
                "Expected schema version 12, found ${database.version}."
            }
            val quickCheck = database.rawQuery(
                "PRAGMA quick_check",
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else ""
            }
            check(quickCheck == "ok") { "SQLite quick_check failed: $quickCheck" }
            val expectedTables = listOf(
                "outbox",
                "timeline_cache",
                "pending_deletes",
                "pending_edits",
                "pending_privacy",
                "pending_flags",
                "trashed_outbox",
                "ying_sessions",
                "ying_runs",
                "ying_tool_events",
            )
            expectedTables.forEach { table ->
                val present = database.rawQuery(
                    "SELECT COUNT(*) FROM sqlite_master " +
                        "WHERE type='table' AND name=?",
                    arrayOf(table),
                ).use { cursor ->
                    cursor.moveToFirst() && cursor.getInt(0) == 1
                }
                check(present) { "Migration did not create $table." }
            }
            val sessionColumns = mutableSetOf<String>()
            database.rawQuery(
                "PRAGMA table_info(ying_sessions)",
                null,
            ).use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    sessionColumns += cursor.getString(nameIndex)
                }
            }
            listOf(
                "summary",
                "summary_turn_count",
                "summary_updated_at",
            ).forEach { column ->
                check(column in sessionColumns) {
                    "Migration did not add ying_sessions.$column."
                }
            }
            database.rawQuery(
                "SELECT body, is_private FROM outbox " +
                    "WHERE id='migration-legacy'",
                null,
            ).use { cursor ->
                check(cursor.moveToFirst()) {
                    "Migration deleted the legacy outbox row."
                }
                check(cursor.getString(0) == "legacy body")
                check(cursor.getInt(1) == 0)
            }
            database.rawQuery(
                "SELECT confirmed_at FROM pending_deletes " +
                    "WHERE entry_id='legacy-entry'",
                null,
            ).use { cursor ->
                check(cursor.moveToFirst()) {
                    "Migration deleted the legacy pending delete."
                }
                check(cursor.getInt(0) == 0)
            }
            return JSONObject()
                .put("success", true)
                .put("schemaVersion", database.version)
                .put("quickCheck", quickCheck)
                .put("tables", JSONArray(expectedTables))
                .put("legacyOutboxPreserved", true)
                .put("legacyPendingDeletePreserved", true)
        } finally {
            upgraded?.close()
            listOf(
                databaseFile,
                File("${databaseFile.path}-wal"),
                File("${databaseFile.path}-shm"),
            ).forEach(File::delete)
        }
    }

    private fun repairJournalStorage() {
        ioExecutor.execute {
            val before = storageHealthPayload()
            var repairedAttachments = 0
            var failedAttachments = 0
            var removedMissingFiles = 0
            val settings = JournalSettings.load(this)
            val issues = before.optJSONArray("issues") ?: JSONArray()
            val client = if (settings.isConfigured && backendOnline != false) {
                JournalApiClient(settings)
            } else {
                null
            }
            val folder = File(cacheDir, "journal-repair").apply { mkdirs() }
            for (index in 0 until issues.length()) {
                val issue = issues.optJSONObject(index) ?: continue
                if (issue.optString("kind") == "missing_pending_file") {
                    val removed = outbox.removePendingFile(
                        issue.optString("entryId"),
                        issue.optString("path"),
                    )
                    if (removed != null) removedMissingFiles += 1
                    if (removed != null) scheduleSafetyBackup()
                    else failedAttachments += 1
                    continue
                }
                val kind = issue.optString("kind")
                val id = issue.optString("attachmentId")
                if (id.isBlank()) continue
                if (
                    kind == "invalid_variant" ||
                    kind == "missing_original" ||
                    kind == "display_only"
                ) {
                    val local = mediaCache.repairLocalVariants(id)
                    if (
                        local.status == "regenerated" ||
                        local.status == "ok"
                    ) {
                        repairedAttachments += 1
                        continue
                    }
                    if (
                        local.status == "display_only" &&
                        local.display?.isFile == true &&
                        client == null
                    ) {
                        continue
                    }
                }
                if (client == null) {
                    failedAttachments += 1
                    continue
                }
                val result = runCatching {
                    val fileName = issue.optString("fileName")
                        .ifBlank { "attachment" }
                    val temporary = File(
                        folder,
                        "$id-${System.currentTimeMillis()}.repair",
                    )
                    val mime = client.downloadAttachment(id, temporary)
                    val cached = mediaCache.replaceAttachment(
                        id,
                        temporary,
                        fileName,
                        mime.ifBlank {
                            issue.optString("mimeType")
                                .ifBlank { "image/jpeg" }
                        },
                    )
                    temporary.delete()
                    checkNotNull(cached) {
                        "Could not cache attachment"
                    }
                }
                if (result.isSuccess) repairedAttachments += 1
                else failedAttachments += 1
            }
            val requeued = outbox.resetFailedToPending()
            if (settings.isConfigured) {
                JournalSyncJobService.schedule(this)
            }
            val after = storageHealthPayload()
            emit(
                "onStorageRepair",
                JSONObject()
                    .put("repairedAttachments", repairedAttachments)
                    .put("removedMissingFiles", removedMissingFiles)
                    .put("failedAttachments", failedAttachments)
                    .put("requeuedItems", requeued)
                    .put("health", after),
            )
            if (repairedAttachments > 0 || removedMissingFiles > 0) {
                loadTimeline()
            }
        }
    }

    private fun chooseRepairReattachment(
        entryId: String,
        path: String,
        mimeType: String,
    ) {
        if (entryId.isBlank() || path.isBlank()) return
        pendingRepairReattachEntryId = entryId
        pendingRepairReattachPath = path
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType.ifBlank { "*/*" }
        }
        runCatching {
            startActivityForResult(picker, REQUEST_REPAIR_REATTACH)
        }.onFailure {
            clearPendingRepairReattach()
            toast("Could not open the file picker.")
        }
    }

    private fun importRepairReattachment(uri: Uri) {
        val entryId = pendingRepairReattachEntryId
        val missingPath = pendingRepairReattachPath
        clearPendingRepairReattach()
        if (entryId.isBlank() || missingPath.isBlank()) return
        mediaExecutor.execute {
            val replacement = copyUriToCache(uri)
            if (replacement == null) {
                emit(
                    "onStorageReattached",
                    JSONObject().put("error", "The selected file could not be read."),
                )
                return@execute
            }
            val updated = outbox.replacePendingFile(
                entryId,
                missingPath,
                replacement,
            )
            if (updated == null) {
                replacement.path.let { File(it).delete() }
                emit(
                    "onStorageReattached",
                    JSONObject().put("error", "This attachment is no longer queued."),
                )
                return@execute
            }
            scheduleSafetyBackup()
            loadTimeline()
            emit("onStorageHealth", storageHealthPayload())
            toast("Missing attachment reattached")
        }
    }

    private fun clearPendingRepairReattach() {
        pendingRepairReattachEntryId = ""
        pendingRepairReattachPath = ""
    }

    private fun exportSyncDiagnostics() {
        ioExecutor.execute {
            val health = storageHealthPayload()
            val settings = JournalSettings.load(this)
            val packageInfo = packageManager.getPackageInfo(packageName, 0)
            val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            val diagnostics = JSONObject()
                .put("generated_at", Instant.now().toString())
                .put("app_version", packageInfo.versionName.orEmpty())
                .put("version_code", versionCode)
                .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("android", Build.VERSION.RELEASE)
                .put("backend_configured", settings.isConfigured)
                .put("backend_online", backendOnline)
                .put("entry_count", health.optInt("entryCount"))
                .put("attachment_count", health.optInt("attachmentCount"))
                .put("pending_count", health.optInt("pendingCount"))
                .put("failed_count", health.optInt("failedCount"))
                .put(
                    "last_sync_error",
                    health.optString("lastSyncError"),
                )
                .put(
                    "storage_issues",
                    health.optJSONArray("issues") ?: JSONArray(),
                )
            val text = diagnostics.toString(2)
            mainHandler.post {
                startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "Xiaoying sync diagnostics",
                            )
                            putExtra(Intent.EXTRA_TEXT, text)
                        },
                        "Export sync diagnostics",
                    ),
                )
            }
        }
    }

    private fun requestBackupExport() {
        mainHandler.post {
            val stamp = java.text.SimpleDateFormat(
                "yyyyMMdd-HHmmss",
                java.util.Locale.US,
            ).format(java.util.Date())
            startActivityForResult(
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                    putExtra(
                        Intent.EXTRA_TITLE,
                        "xiaoying-journal-backup-$stamp.xyjb",
                    )
                },
                REQUEST_BACKUP,
            )
        }
    }

    private fun requestBackupRestore() {
        mainHandler.post {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf(
                            "application/octet-stream",
                            "application/zip",
                        ),
                    )
                },
                REQUEST_BACKUP_RESTORE,
            )
        }
    }

    private fun restoreLatestSafetyBackup() {
        val external = JournalExternalBackup.latest(this)
        val local = JournalUpgradeGuard.latestLocalCheckpoint(this)
        val uri = external?.uri ?: local?.let(Uri::fromFile)
        if (uri == null) {
            emit(
                "onBackupRestored",
                JSONObject().put(
                    "error",
                    "No recent safety backup is available. Use Import backup to choose one.",
                ),
            )
            return
        }
        restoreBackupFrom(uri)
    }

    private fun restoreBackupFrom(uri: Uri) {
        if (!restoreJob.start()) {
            emit(
                "onBackupRestored",
                JSONObject().put("error", "A backup restore is already running."),
            )
            return
        }
        toast("Restoring backup")
        ioExecutor.execute {
            val archive = File(cacheDir, "journal-restore.zip")
            val extracted = File(cacheDir, "journal-restore")
            var safetyBackup: JSONObject? = null
            var restoreCheckpoint: JournalRestoreCheckpoint? = null
            try {
                checkpointRestore("opening", 10)
                contentResolver.openInputStream(uri)?.use { input ->
                    archive.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("Could not open backup")
                checkpointRestore("extracting", 25)
                val backup = JournalBackupArchive.extractBackup(
                    archive,
                    extracted,
                    JournalSettings.load(this).token,
                )
                checkpointRestore("verifying", 45)
                val preflight = JournalBackupPreflight.inspect(
                    extracted,
                    backup.database,
                )
                checkpointRestore("safety-backup", 60)
                safetyBackup = createRestoreSafetySnapshot()
                checkpointRestore("checkpoint", 68)
                outbox.readableDatabase
                    .rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                    .use { it.moveToFirst() }
                restoreCheckpoint = JournalRestoreCheckpoint.capture(
                    sourceRoot = filesDir,
                    databaseFile = getDatabasePath(
                        "journal-outbox.sqlite3",
                    ),
                    snapshotRoot = File(
                        cacheDir,
                        "journal-restore-checkpoint-${UUID.randomUUID()}",
                    ),
                )
                checkpointRestore("applying", 75, cancellable = false)
                val result = if (backup.kind == "windows") {
                    outbox.restoreWindowsBackup(
                        backup.database,
                        extracted,
                        mediaCache,
                    )
                } else {
                    outbox.restoreLocalBackup(
                        backup.database,
                        extracted,
                    )
                }
                result.put("preflight", preflight)
                safetyBackup?.let { result.put("safetyBackup", it) }
                checkpointRestore("metadata", 90, cancellable = false)
                val restoredManualTasks = File(
                    extracted,
                    "files/journal-manual-tasks.json",
                )
                manualTaskStore.mergeFrom(restoredManualTasks)
                localMetadataStore.mergeFrom(
                    File(
                        extracted,
                        "files/journal-local-entry-metadata.json",
                    ),
                )
                postMetadataStore.mergeFrom(
                    File(extracted, "files/journal-post-metadata.json"),
                )
                editorDraftStore.mergeFrom(
                    File(extracted, "files/journal-editor-drafts.json"),
                )
                appearanceStore.mergeFrom(
                    File(extracted, "files/journal-appearance.json"),
                )
                calendarEventStore.mergeFrom(
                    File(extracted, "files/journal-calendar-events.json"),
                )
                moodCheckinStore.mergeFrom(
                    File(extracted, "files/journal-mood-checkins.json"),
                )
                captureInbox.mergeFrom(
                    File(extracted, "files/journal-capture-inbox.json"),
                )
                aiConversationStore.mergeFrom(
                    File(extracted, "files/journal-ai-conversations.json"),
                )
                val agentDraftsMerged = agentDraftStore.mergeFrom(
                    File(extracted, "files/journal-agent-drafts.json"),
                )
                val agentTasksMerged = yingTelegramDelegations.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/telegram/delegations.json",
                    ),
                )
                val workflowsMerged = yingWorkflows.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/telegram/workflows.json",
                    ),
                )
                versionStore.mergeFrom(
                    File(extracted, "files/journal-entry-versions.json"),
                )
                yingPersonalContextStore.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/personal",
                    ),
                )
                yingSkillStore.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/skills/index.json",
                    ),
                )
                yingKnowledgeStore.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/knowledge",
                    ),
                )
                yingBackgroundTaskStore.mergeFrom(
                    File(
                        extracted,
                        "files/ying-runtime/tasks/index.json",
                    ),
                )
                yingMcpStore.mergeConfigurationsFrom(
                    File(
                        extracted,
                        "files/ying-runtime/mcp/index.json",
                    ),
                )
                mediaCache.mergeHoldsFrom(
                    File(
                        extracted,
                        "files/journal-media-holds.json",
                    ),
                )
                var restoredAssetFiles = 0
                JournalBackupAssets.USER_DIRECTORIES.forEach { relative ->
                    restoredAssetFiles += copyMissingDirectory(
                        File(extracted, "files/$relative"),
                        File(filesDir, relative),
                    )
                }
                val restoredCustomCss = File(
                    extracted,
                    "files/journal-custom-theme.css",
                )
                if (
                    restoredCustomCss.isFile &&
                    customCssStore.load().isBlank()
                ) {
                    runCatching {
                        customCssStore.save(
                            restoredCustomCss.readText(Charsets.UTF_8),
                        )
                    }
                }
                val restoredPromptPack = File(
                    extracted,
                    "files/journal-writing-prompts.json",
                )
                val promptPackTarget = File(
                    filesDir,
                    "journal-writing-prompts.json",
                )
                if (restoredPromptPack.isFile && !promptPackTarget.exists()) {
                    promptPackTarget.parentFile?.mkdirs()
                    restoredPromptPack.copyTo(
                        promptPackTarget,
                        overwrite = false,
                    )
                }
                result.put("assetFilesRestored", restoredAssetFiles)
                result.put("agentDraftsMerged", agentDraftsMerged)
                result.put("agentTasksMerged", agentTasksMerged)
                result.put("workflowsMerged", workflowsMerged)
                checkpointRestore("completed", 100, cancellable = false)
                mainHandler.post {
                    emit("onBackupRestored", result)
                    deliverState()
                    loadTimeline()
                }
            } catch (cancelled: JournalRestoreCancelled) {
                mainHandler.post {
                    emit(
                        "onBackupRestored",
                        JSONObject()
                            .put("cancelled", true)
                            .put(
                                "safetyBackup",
                                safetyBackup ?: JSONObject.NULL,
                            ),
                    )
                }
            } catch (error: Exception) {
                val rolledBack = restoreCheckpoint?.let { checkpoint ->
                    runCatching {
                        checkpoint.rollbackFiles()
                        outbox.restoreDatabaseSnapshot(
                            checkpoint.databaseSnapshot(),
                        )
                    }.isSuccess
                } ?: false
                Log.e(TAG, "Journal backup restore failed", error)
                mainHandler.post {
                    emit(
                        "onBackupRestored",
                        JSONObject()
                            .put(
                                "error",
                                error.message ?: "Backup restore failed",
                            )
                            .put(
                                "safetyBackup",
                                safetyBackup ?: JSONObject.NULL,
                            )
                            .put("rolledBack", rolledBack),
                    )
                }
            } finally {
                archive.delete()
                extracted.deleteRecursively()
                restoreCheckpoint?.close()
                restoreJob.finish()
                emitRestoreStatus()
            }
        }
    }

    private fun checkpointRestore(
        stage: String,
        progress: Int,
        cancellable: Boolean = true,
    ) {
        restoreJob.checkpoint(stage, progress, cancellable)
        emitRestoreStatus()
    }

    private fun emitRestoreStatus() {
        val snapshot = restoreJob.snapshot()
        mainHandler.post {
            emit("onBackupRestoreStatus", snapshot)
        }
    }

    private fun cancelJournalRestore(): Boolean = restoreJob.cancel()

    private fun createRestoreSafetySnapshot(): JSONObject {
        runCatching {
            JournalExternalBackup.createNow(this, outbox)
        }.getOrNull()?.let { uri ->
            return JSONObject()
                .put("available", true)
                .put("kind", "encrypted-backup")
                .put("uri", uri.toString())
        }
        val stamp = Instant.now().toString()
            .replace(":", "-")
            .replace(".", "-")
        val output = File(
            cacheDir,
            "journal-restore-safety-$stamp.zip",
        )
        JournalBackupAssets.build(this, outbox).use { assets ->
            if (assets.entries.isEmpty()) {
                return JSONObject()
                    .put("available", false)
                    .put("kind", "empty-journal")
            }
            JournalBackupArchive.write(
                output = output,
                entries = assets.entries,
                manifest = JSONObject()
                    .put("format", "xiaoying-journal-backup-v1")
                    .put("created_at", Instant.now().toString())
                    .put("source", "pre-restore-safety-snapshot")
                    .put("files", assets.entries.size),
            )
        }
        return JSONObject()
            .put("available", true)
            .put("kind", "staging-backup")
            .put("name", output.name)
    }

    private fun writeBackupTo(uri: Uri) {
        toast("Creating backup")
        ioExecutor.execute {
            runCatching {
                outbox.readableDatabase
                    .rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                    .use { it.moveToFirst() }
                JournalBackupAssets.build(this, outbox).use { assets ->
                    if (assets.entries.isEmpty()) {
                        error("No journal data is available to export")
                    }
                    val temporary = File(cacheDir, "journal-backup.zip")
                    val encrypted = File(cacheDir, "journal-backup.xyjb")
                    val manifest = JSONObject()
                        .put("format", "xiaoying-journal-backup-v1")
                        .put("created_at", Instant.now().toString())
                        .put("files", assets.entries.size)
                    JournalBackupArchive.write(
                        output = temporary,
                        entries = assets.entries,
                        manifest = manifest,
                    )
                    try {
                        JournalBackupArchive.verify(temporary)
                        val password = JournalSettings.load(this).token
                        if (password.isBlank()) {
                            error("Connect a journal service before exporting")
                        }
                        JournalBackupCipher.encrypt(
                            temporary,
                            encrypted,
                            password,
                        )
                        contentResolver.openOutputStream(uri)?.use { output ->
                            encrypted.inputStream().use { input ->
                                input.copyTo(output)
                            }
                        } ?: error("Could not open backup destination")
                    } finally {
                        temporary.delete()
                        encrypted.delete()
                    }
                }
            }.onSuccess {
                toast("Backup exported")
            }.onFailure {
                Log.e(TAG, "Journal backup export failed", it)
                toast("Backup export failed")
            }
        }
    }

    private fun requestPortableArchivePreview(requestId: String) {
        val ticket = requestId.trim()
        if (ticket.isBlank()) return
        pendingPortableImportRequestId = ticket
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        "application/zip",
                        "application/octet-stream",
                        "application/json",
                        "text/plain",
                        "text/markdown",
                        "text/html",
                    ),
                )
            },
            REQUEST_PORTABLE_IMPORT,
        )
    }

    private fun requestImportFolderPreview(requestId: String) {
        val ticket = requestId.trim()
        if (ticket.isBlank()) return
        pendingPortableImportRequestId = ticket
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                )
            },
            REQUEST_IMPORT_FOLDER,
        )
    }

    private fun previewPortableImport(uri: Uri, requestId: String) {
        backupExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            runCatching {
                val archive = File(
                    cacheDir,
                    "journal-import-source",
                )
                archive.delete()
                contentResolver.openInputStream(uri)?.use { input ->
                    archive.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= MAX_PORTABLE_IMPORT_BYTES) {
                                "Portable archive is too large."
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: error("Could not open the portable archive.")
                val sourceName = contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else ""
                }.orEmpty()
                val scan = JournalImportSourceParser.scan(
                    archive,
                    sourceName,
                    portableImportLedger().sourceKeys(),
                )
                pendingPortableImportArchive = archive
                pendingPortableImportScan = scan
                scan.previewJson(requestId)
            }.onSuccess { preview ->
                emitPortableImport(preview)
            }.onFailure { error ->
                pendingPortableImportArchive?.delete()
                pendingPortableImportArchive = null
                pendingPortableImportScan = null
                emitPortableImport(
                    event
                        .put("phase", "error")
                        .put(
                            "error",
                            error.message
                                ?: "Portable archive preview failed.",
                        ),
                )
            }
        }
    }

    private fun previewImportFolder(uri: Uri, requestId: String) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        backupExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            runCatching {
                val archive = File(cacheDir, "journal-folder-import.zip")
                archive.delete()
                val sourceName = documentDisplayName(uri)
                    .ifBlank { "Selected folder" }
                val copied = copyImportFolderToZip(uri, archive)
                require(copied > 0) {
                    "No Markdown, text, HTML or JSON files were found."
                }
                val scan = JournalImportSourceParser.scan(
                    archive,
                    sourceName,
                    portableImportLedger().sourceKeys(),
                )
                pendingPortableImportArchive = archive
                pendingPortableImportScan = scan
                scan.previewJson(requestId)
            }.onSuccess { preview ->
                emitPortableImport(preview)
            }.onFailure { error ->
                File(cacheDir, "journal-folder-import.zip").delete()
                pendingPortableImportArchive = null
                pendingPortableImportScan = null
                emitPortableImport(
                    event
                        .put("phase", "error")
                        .put(
                            "error",
                            error.message
                                ?: "Folder import preview failed.",
                        ),
                )
            }
        }
    }

    private fun copyImportFolderToZip(
        treeUri: Uri,
        outputFile: File,
    ): Int {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        var copied = 0
        var totalBytes = 0L
        ZipOutputStream(outputFile.outputStream().buffered()).use { zip ->
            val written = mutableSetOf<String>()
            fun visit(documentId: String, prefix: String, depth: Int) {
                if (copied >= MAX_IMPORT_FOLDER_FILES || depth > 24) {
                    return
                }
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    documentId,
                )
                val items = mutableListOf<Triple<String, String, String>>()
                contentResolver.query(
                    children,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        items += Triple(
                            cursor.getString(0),
                            cursor.getString(1).orEmpty(),
                            cursor.getString(2).orEmpty(),
                        )
                    }
                }
                for ((childId, name, mime) in items) {
                    if (copied >= MAX_IMPORT_FOLDER_FILES) break
                    val displayName = name.ifBlank {
                        "document-$copied"
                    }
                    val childPath = listOf(
                        prefix,
                        safeZipName(displayName),
                    ).filter(String::isNotBlank)
                        .joinToString("/")
                    if (
                        mime == DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        visit(childId, childPath, depth + 1)
                        continue
                    }
                    val isText =
                        JournalExternalImportParser.isSupportedText(
                            displayName,
                        ) ||
                            JournalExternalImportParser
                                .isSupportedMetadata(displayName)
                    val isMedia =
                        JournalExternalImportParser.isSupportedMedia(
                            displayName,
                        )
                    if (!isText && !isMedia) {
                        continue
                    }
                    val documentUri =
                        DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            childId,
                        )
                    val bytes = contentResolver
                        .openInputStream(documentUri)
                        ?.use { input ->
                            val limit = if (isMedia) {
                                MAX_IMPORT_FOLDER_MEDIA_BYTES
                            } else {
                                MAX_IMPORT_FOLDER_FILE_BYTES
                            }
                            val value = input.readNBytes(
                                limit.toInt() + 1,
                            )
                            require(value.size.toLong() <= limit) {
                                "Import file is too large: $displayName"
                            }
                            value
                        } ?: continue
                    totalBytes += bytes.size
                    require(
                        totalBytes <= MAX_IMPORT_FOLDER_TOTAL_BYTES,
                    ) {
                        "Import folder is too large."
                    }
                    var entryName = childPath
                    var suffix = 2
                    while (!written.add(entryName)) {
                        entryName = "$childPath-$suffix"
                        suffix += 1
                    }
                    zip.putNextEntry(ZipEntry(entryName))
                    zip.write(bytes)
                    zip.closeEntry()
                    copied += 1
                }
            }
            visit(rootId, "", 0)
        }
        return copied
    }

    private fun documentDisplayName(uri: Uri): String =
        runCatching {
            val documentId = DocumentsContract.getTreeDocumentId(uri)
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                uri,
                documentId,
            )
            contentResolver.query(
                documentUri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else ""
            }.orEmpty()
        }.getOrDefault("")

    private fun safeZipName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-', '.')
            .take(120)
            .ifBlank { "document" }

    private fun confirmPortableImport(
        requestId: String,
        modeValue: String = "skip",
    ) {
        val archive = pendingPortableImportArchive
        val scan = pendingPortableImportScan
        val importMode = JournalPortableImportMode.parse(modeValue)
        if (
            requestId != pendingPortableImportRequestId ||
            archive == null ||
            scan == null
        ) {
            emitPortableImport(
                JSONObject()
                    .put("requestId", requestId)
                    .put("phase", "error")
                    .put("error", "Portable import preview is unavailable."),
            )
            return
        }
        if (!portableImportRunning.compareAndSet(false, true)) {
            emitPortableImport(
                JSONObject()
                    .put("requestId", requestId)
                    .put("phase", "error")
                    .put("error", "A portable import is already running."),
            )
            return
        }
        backupExecutor.execute {
            val ledger = portableImportLedger()
            val known = ledger.sourceKeys().toMutableSet()
            val previousClientIds = ledger.localClientIds()
            val completed = mutableListOf<JournalPortableImportedItem>()
            val importedIds = JSONArray()
            val failures = JSONArray()
            val runId = UUID.randomUUID().toString()
            val startedAt = Instant.now().toString()
            var imported = 0
            var skipped = 0
            var replaced = 0
            var copied = 0
            var mediaImported = 0
            var finalStatus = "completed"
            var finalError = ""
            try {
                scan.entries.forEach { entry ->
                    val decision = JournalPortableImportPlanner.decide(
                        sourceKey = entry.sourceKey,
                        knownKeys = known,
                        mode = importMode,
                        archiveId = scan.archiveId,
                        sourceName = scan.sourceName,
                    )
                    if (
                        decision.action ==
                        JournalPortableImportAction.SKIP
                    ) {
                        skipped += 1
                        return@forEach
                    }
                    val clientEntryId = UUID.randomUUID().toString()
                    val staging = File(
                        cacheDir,
                        "journal-portable-stage/$clientEntryId",
                    )
                    var enqueued = false
                    runCatching {
                        val files =
                            JournalPortableArchiveParser.materializeAttachments(
                                archive,
                                entry,
                                staging,
                            )
                        val replacement = entry.attachments
                            .mapIndexedNotNull { index, attachment ->
                                attachment.sourceId.takeIf(
                                    String::isNotBlank,
                                )?.let {
                                    it to "local-$clientEntryId-$index"
                                }
                            }
                            .toMap()
                        var body = entry.body
                        var bodyHtml = entry.bodyHtml
                        replacement.forEach { (sourceId, localId) ->
                            body = body.replace(
                                "attachment:$sourceId",
                                "attachment:$localId",
                            )
                            bodyHtml = bodyHtml
                                .replace(
                                    "data-attachment-id=\"$sourceId\"",
                                    "data-attachment-id=\"$localId\"",
                                )
                                .replace(
                                    "data-attachment-id='$sourceId'",
                                    "data-attachment-id='$localId'",
                                )
                        }
                        val kind = entry.kind.takeIf {
                            it in setOf(
                                "text",
                                "voice",
                                "photo",
                                "video",
                                "music",
                                "file",
                            )
                        } ?: if (files.isEmpty()) "text" else "file"
                        outbox.enqueue(
                            kind = kind,
                            body = body.trim(),
                            tags = entry.tags,
                            files = files,
                            createdAt = entry.createdAt,
                            clientEntryId = clientEntryId,
                            isPrivate = entry.isPrivate,
                        )
                        enqueued = true
                        if (bodyHtml.isNotBlank()) {
                            localMetadataStore.setBodyHtml(
                                clientEntryId,
                                clientEntryId,
                                bodyHtml,
                            )
                            localMetadataStore.clearBodyDocument(
                                clientEntryId,
                                clientEntryId,
                            )
                        }
                        localMetadataStore.setThemeId(
                            clientEntryId,
                            clientEntryId,
                            entry.themeId,
                        )
                        completed += JournalPortableImportedItem(
                            sourceKey = decision.ledgerKey,
                            sourceName = scan.sourceName,
                            localClientId = clientEntryId,
                            raw = entry.raw,
                        )
                        importedIds.put(clientEntryId)
                        known += decision.ledgerKey
                        when (decision.action) {
                            JournalPortableImportAction.REPLACE -> {
                                val previous =
                                    previousClientIds[entry.sourceKey]
                                if (!previous.isNullOrBlank()) {
                                    val trashed =
                                        outbox.trashLocal(previous)
                                    if (trashed == null) {
                                        val remoteId = runCatching {
                                            findTimelineEntryByClientId(
                                                previous,
                                            )?.optString("id")
                                        }.getOrNull().orEmpty()
                                        outbox.queueDelete(
                                            remoteId.ifBlank { previous },
                                            "",
                                        )
                                    }
                                    replaced += 1
                                }
                            }
                            JournalPortableImportAction.COPY ->
                                copied += 1
                            else -> Unit
                        }
                        imported += 1
                        mediaImported += files.size
                    }.onFailure { error ->
                        if (enqueued) {
                            outbox.delete(clientEntryId)?.let(
                                outbox::deleteCachedFiles,
                            )
                        }
                        known.remove(decision.ledgerKey)
                        failures.put(
                            JSONObject()
                                .put("sourceKey", entry.sourceKey)
                                .put(
                                    "error",
                                    error.message
                                        ?: "Entry import failed.",
                                ),
                        )
                    }.also {
                        staging.deleteRecursively()
                    }
                    val processed = imported + failures.length() + skipped
                    if (
                        processed % 5 == 0 ||
                        processed == scan.entries.size
                    ) {
                        emitPortableImport(
                            JSONObject()
                                .put("requestId", requestId)
                                .put("phase", "progress")
                                .put("processedCount", processed)
                                .put("totalCount", scan.entries.size)
                                .put("importedCount", imported)
                                .put("failedCount", failures.length()),
                        )
                    }
                }
                if (imported > 0) {
                    scheduleSafetyBackup()
                    mainHandler.post {
                        loadTimeline()
                        deliverState()
                    }
                }
                emitPortableImport(
                    JSONObject()
                        .put("requestId", requestId)
                        .put("phase", "done")
                        .put("runId", runId)
                        .put("importedCount", imported)
                        .put("skippedCount", skipped)
                        .put("replacedCount", replaced)
                        .put("copiedCount", copied)
                        .put("mode", importMode.wireName)
                        .put("failedCount", failures.length())
                        .put("mediaCount", mediaImported)
                        .put("failures", failures),
                )
            } catch (error: Throwable) {
                finalStatus = "error"
                finalError = error.message ?: "Portable import failed."
                Log.e(TAG, "Portable archive import failed", error)
                emitPortableImport(
                    JSONObject()
                        .put("requestId", requestId)
                        .put("phase", "error")
                        .put("runId", runId)
                        .put(
                            "error",
                            finalError,
                        )
                        .put("failures", failures),
                )
            } finally {
                runCatching {
                    ledger.markImportedBatch(completed)
                }.onFailure {
                    Log.e(TAG, "Portable import ledger update failed", it)
                }
                runCatching {
                    ledger.recordRun(
                        JSONObject()
                            .put("runId", runId)
                            .put("status", finalStatus)
                            .put("sourceName", scan.sourceName)
                            .put("startedAt", startedAt)
                            .put("finishedAt", Instant.now().toString())
                            .put("entryCount", scan.entries.size)
                            .put("importedCount", imported)
                            .put("skippedCount", skipped)
                            .put("replacedCount", replaced)
                            .put("copiedCount", copied)
                            .put("mode", importMode.wireName)
                            .put("failedCount", failures.length())
                            .put("mediaCount", mediaImported)
                            .put("importedClientIds", importedIds)
                            .put("failures", failures)
                            .put("error", finalError),
                    )
                }.onFailure {
                    Log.e(TAG, "Portable import manifest update failed", it)
                }
                archive.delete()
                pendingPortableImportArchive = null
                pendingPortableImportScan = null
                pendingPortableImportRequestId = ""
                portableImportRunning.set(false)
            }
        }
    }

    private fun cancelPortableImport(requestId: String) {
        pendingPortableImportArchive?.delete()
        pendingPortableImportArchive = null
        pendingPortableImportScan = null
        pendingPortableImportRequestId = ""
        emitPortableImport(
            JSONObject()
                .put("requestId", requestId)
                .put("phase", "cancelled"),
        )
    }

    private fun portableImportLedger(): JournalPortableImportLedger =
        JournalPortableImportLedger(
            File(filesDir, "journal-portable-import-ledger.json"),
        )

    private fun emitPortableImport(payload: JSONObject) {
        emit("onPortableImport", payload)
    }

    private fun openPortableArchiveExport(optionsJson: String) {
        val options = runCatching {
            JournalPortableExportOptions.fromJson(
                JSONObject(optionsJson),
            )
        }.getOrElse {
            emit(
                "onPortableExport",
                JSONObject().put("error", it.message.orEmpty()),
            )
            return
        }
        pendingPortableExportOptions = options
        val stamp = OffsetDateTime.now(
            ZoneId.of("Asia/Shanghai"),
        ).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(
                Intent.EXTRA_TITLE,
                "xiaoying-portable-$stamp.zip",
            )
        }
        startActivityForResult(intent, REQUEST_PORTABLE_EXPORT)
    }

    private fun writePortableExportTo(uri: Uri) {
        val options = pendingPortableExportOptions
        pendingPortableExportOptions = null
        if (options == null) {
            emit(
                "onPortableExport",
                JSONObject().put("error", "Export options are missing."),
            )
            return
        }
        emit("onPortableExport", JSONObject().put("status", "exporting"))
        backupExecutor.execute {
            val result = runCatching {
                val entries = JournalPortableExporter.filterEntries(
                    localTimelinePayload(),
                    options,
                )
                require(entries.length() > 0) {
                    "No journal entries match these export filters."
                }
                val summary = contentResolver.openOutputStream(uri)
                    ?.use { output ->
                        JournalPortableExporter.write(
                            output,
                            entries,
                            options,
                            attachmentResolver = ::journalAttachmentFile,
                        )
                    } ?: error("Could not open the export destination.")
                summary
            }
            mainHandler.post {
                emit(
                    "onPortableExport",
                    result.getOrElse {
                        JSONObject().put("error", it.message.orEmpty())
                    },
                )
            }
        }
    }

    private fun copyMissingDirectory(
        source: File,
        destination: File,
    ): Int {
        if (!source.isDirectory) return 0
        val destinationRoot = destination.canonicalFile
        var copied = 0
        source.walkTopDown()
            .filter { it.isFile && it.length() > 0L }
            .forEach { file ->
                val relative = file.relativeTo(source)
                val target = File(destinationRoot, relative.path)
                    .canonicalFile
                if (
                    target != destinationRoot &&
                    !target.path.startsWith(
                        destinationRoot.path + File.separator,
                    )
                ) {
                    return@forEach
                }
                if (target.exists()) return@forEach
                target.parentFile?.mkdirs()
                file.copyTo(target, overwrite = false)
                copied += 1
            }
        return copied
    }

    private fun extractImageText(
        id: String,
        path: String,
        fileName: String,
        mimeType: String,
    ) {
        withLocalImage(id, path, fileName, mimeType) { file, _ ->
            mediaExecutor.execute {
                val recognizer = TextRecognition.getClient(
                    ChineseTextRecognizerOptions.Builder().build(),
                )
                runCatching {
                    val options = BitmapFactory.Options().apply {
                        inJustDecodeBounds = true
                    }
                    BitmapFactory.decodeFile(file.absolutePath, options)
                    var sample = 1
                    while (
                        options.outWidth / sample > 2400 ||
                        options.outHeight / sample > 2400
                    ) {
                        sample *= 2
                    }
                    val bitmap = BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                        },
                    ) ?: error("Could not decode image")
                    InputImage.fromBitmap(bitmap, 0)
                }.onSuccess { input ->
                    recognizer.process(input)
                        .addOnSuccessListener { result ->
                            emit(
                                "onImageText",
                                JSONObject()
                                    .put("title", fileName)
                                    .put("text", result.text),
                            )
                        }
                        .addOnFailureListener {
                            emit(
                                "onError",
                                JSONObject().put(
                                    "message",
                                    "Could not extract text: ${it.message.orEmpty()}",
                                ),
                            )
                        }
                        .addOnCompleteListener {
                            recognizer.close()
                        }
                }.onFailure {
                    recognizer.close()
                    emit(
                        "onError",
                        JSONObject().put(
                            "message",
                            "Could not read this image.",
                        ),
                    )
                }
            }
        }
    }

    private fun saveFileToDownloads(
        source: File,
        displayName: String,
        claimedMime: String,
        relativePath: String =
            "${Environment.DIRECTORY_DOWNLOADS}/小樱随记",
    ) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving to Downloads is not supported on this Android version.")
            return
        }
        runCatching {
            val safeName = displayName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .ifBlank { source.name }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(
                    MediaStore.Downloads.MIME_TYPE,
                    normalizedMime(source, claimedMime),
                )
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    relativePath,
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values,
            ) ?: error("Could not create the download file")
            try {
                contentResolver.openOutputStream(uri)?.use { output ->
                    source.inputStream().use { input ->
                        input.copyTo(output)
                    }
                } ?: error("Could not write the download file")
                contentResolver.update(
                    uri,
                    ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    },
                    null,
                    null,
                )
            } catch (exc: Exception) {
                contentResolver.delete(uri, null, null)
                throw exc
            }
        }.onSuccess {
            toast("Saved to $relativePath")
        }.onFailure {
            emit(
                "onError",
                JSONObject().put(
                    "message",
                    "Download failed: ${it.message.orEmpty()}",
                ),
            )
        }
    }

    private fun downloadLocalFile(
        path: String,
        fileName: String,
        claimedMime: String,
    ) {
        val file = resolveLocalFile(path)
        if (file == null) {
            toast("This file is no longer available.")
            return
        }
        mediaExecutor.execute {
            saveFileToDownloads(file, fileName, claimedMime)
        }
    }

    private fun downloadRemoteAttachment(
        id: String,
        fileName: String,
        claimedMime: String,
    ) {
        downloadRemoteAttachment(id, fileName) { file, mime ->
            saveFileToDownloads(
                file,
                fileName.ifBlank { file.name },
                mime.ifBlank { claimedMime },
            )
        }
    }

    private fun deleteCachedAttachment(attachmentId: String) {
        if (attachmentId.isBlank()) return
        mediaCache.delete(attachmentId)
        listOf(
            File(filesDir, "journal-audio"),
            File(cacheDir, "journal-open"),
        ).forEach { folder ->
            folder.listFiles()
                ?.filter {
                    it.isFile && (
                        it.name.contains(attachmentId) ||
                            it.name.substringBeforeLast(".") == attachmentId
                        )
                }
                ?.forEach { it.delete() }
        }
    }

    private fun deleteJournalEntry(
        entryId: String,
        attachmentId: String,
    ) {
        val deletionEntry = findLocalTimelineEntry(entryId)
        val deleteWholeEntry =
            deletionEntry?.let {
                JournalDeletePolicy.deletesWholeEntry(it, attachmentId)
            } ?: attachmentId.isBlank()
        val effectiveAttachmentId =
            if (deleteWholeEntry) "" else attachmentId
        if (effectiveAttachmentId.isNotBlank()) {
            findLocalTimelineEntry(entryId)?.let { entry ->
                val clientEntryId = entry.optString("client_entry_id")
                val bodyHtml = entry.optString("body_html")
                val cleaned = JournalHtmlDraftNormalizer.withoutAttachment(
                    bodyHtml,
                    effectiveAttachmentId,
                )
                if (cleaned != bodyHtml) {
                    localMetadataStore.setBodyHtml(
                        entryId,
                        clientEntryId,
                        cleaned,
                    )
                    localMetadataStore.clearBodyDocument(
                        entryId,
                        clientEntryId,
                    )
                }
                localMetadataStore.removeAttachments(
                    entryId,
                    clientEntryId,
                    setOf(effectiveAttachmentId),
                )
                if (effectiveAttachmentId.startsWith("local-")) {
                    localMetadataStore.removeLocalAttachments(
                        entryId,
                        clientEntryId,
                        setOf(effectiveAttachmentId),
                    )
                }
            }
        }
        if (effectiveAttachmentId.isBlank()) {
            findLocalTimelineEntry(entryId)?.let { entry ->
                val sourceId = entry.optString("client_entry_id")
                    .ifBlank { entry.optString("id") }
                if (sourceId.isNotBlank()) {
                    mediaCache.unregisterSourceReferences(
                        "post",
                        sourceId,
                    )
                }
                val attachments = entry.optJSONArray("attachments")
                for (index in 0 until (attachments?.length() ?: 0)) {
                    attachments?.optJSONObject(index)
                        ?.optString("id")
                        ?.takeIf(String::isNotBlank)
                        ?.let(mediaCache::delete)
                }
            }
        }
        if (effectiveAttachmentId.isBlank()) {
            findLocalTimelineEntry(entryId)?.let(versionStore::remove)
        }
        if (entryId.startsWith("local-")) {
            val clientEntryId = entryId.removePrefix("local-")
            mediaExecutor.execute {
                if (effectiveAttachmentId.isBlank()) {
                    // Recycle-bin restores keep the phone files, so keep
                    // their original transcript sidecar with them.
                    outbox.trashLocal(clientEntryId)
                    toast("Moved to recycle bin")
                } else {
                    deleteVoiceTranscriptsForEntry(
                        deletionEntry,
                        effectiveAttachmentId,
                    )
                    outbox.removeLocalAttachment(
                        clientEntryId,
                        attachmentId,
                    )
                    toast("Attachment deleted. Note kept.")
                }
                scheduleSafetyBackup()
                deliverState()
                loadTimeline()
            }
            return
        }
        val settings = JournalSettings.load(this)
        outbox.queueDelete(entryId, effectiveAttachmentId)
        scheduleSafetyBackup()
        if (effectiveAttachmentId.isBlank()) {
            outbox.removePendingEdit(entryId)
        }
        mediaExecutor.execute {
            deleteVoiceTranscriptsForEntry(
                deletionEntry,
                effectiveAttachmentId,
            )
            if (effectiveAttachmentId.isNotBlank()) {
                deleteCachedAttachment(attachmentId)
            }
        }
        loadTimeline()
        if (!settings.isConfigured) {
            toast(
                if (effectiveAttachmentId.isBlank()) {
                    "Deleted from this phone."
                } else {
                    "Image deleted from this phone. Note kept."
                },
            )
            return
        }
        if (backendOnline == false) {
            toast(
                if (effectiveAttachmentId.isBlank()) {
                    "Deleted from this phone. The change will sync later."
                } else {
                    "Image deleted from this phone. The change will sync later."
                },
            )
            JournalSyncJobService.schedule(this)
            return
        }
        ioExecutor.execute {
            runCatching {
                if (effectiveAttachmentId.isBlank()) {
                    JournalApiClient(settings).deleteEntry(entryId)
                } else {
                    JournalApiClient(settings).deleteAttachment(
                        entryId,
                        attachmentId,
                    )
                }
            }.onSuccess {
                outbox.markDeleteConfirmed(
                    entryId,
                    effectiveAttachmentId,
                )
                toast(
                    if (effectiveAttachmentId.isBlank()) "Deleted"
                    else "Image deleted. Note kept.",
                )
                loadTimeline()
            }.onFailure {
                if ("HTTP 404" in it.message.orEmpty()) {
                    outbox.markDeleteConfirmed(
                        entryId,
                        effectiveAttachmentId,
                    )
                    toast(
                        if (effectiveAttachmentId.isBlank()) "Deleted"
                        else "Image deleted. Note kept.",
                    )
                    loadTimeline()
                    return@onFailure
                }
                JournalSyncJobService.schedule(this)
                toast(
                    if (effectiveAttachmentId.isBlank()) {
                        "Deleted from this phone. The change will sync later."
                    } else {
                        "Image deleted from this phone. The change will sync later."
                    },
                )
            }
        }
    }

    private fun deleteVoiceTranscriptsForEntry(
        entry: JSONObject?,
        attachmentId: String,
    ) {
        val attachments = JournalVoiceTranscriptCleanup.audioAttachments(
            entry,
            attachmentId,
        )
        attachments.forEach { attachment ->
            val keys = JournalVoiceTranscriptCleanup
                .shaKeys(attachment)
                .toMutableSet()
            val file = listOf(
                attachment.optString("local_path"),
                attachment.optString("cached_path"),
                attachment.optString("original_path"),
                attachment.optString("viewer_path"),
            ).firstNotNullOfOrNull { path ->
                path.takeIf(String::isNotBlank)?.let(::localAudioFile)
            } ?: attachment.optString("id")
                .takeIf(String::isNotBlank)
                ?.let(::audioCacheFile)
            if (file != null) {
                voiceAudioSha256(file)?.let(keys::add)
            }
            keys.forEach { key ->
                runCatching { voiceTranscriptStore.delete(key) }
            }
        }
    }

    private fun listJournalEntryVersions(
        entryId: String,
        requestId: String,
    ) {
        mediaExecutor.execute {
            val entry = findLocalTimelineEntry(entryId)
            val payload = JSONObject().put("requestId", requestId)
            if (entry == null) {
                payload.put("error", "Note was not found.")
            } else {
                payload.put("versions", versionStore.list(entry))
            }
            emit("onJournalEntryVersions", payload)
        }
    }

    private fun restoreJournalEntryVersion(
        entryId: String,
        versionId: String,
        requestId: String,
    ) {
        val entry = findLocalTimelineEntry(entryId)
        if (entry == null) {
            emit(
                "onEntryVersionRestored",
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", "Note was not found."),
            )
            return
        }
        val version = versionStore.find(entry, versionId)
        val body = version?.optString("body")
            .orEmpty()
            .ifBlank { version?.optString("transcript").orEmpty() }
            .trim()
        if (version == null || body.isBlank()) {
            emit(
                "onEntryVersionRestored",
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", "This version cannot be restored."),
            )
            return
        }
        editJournalEntry(
            entry.optString("id"),
            entry.optString("client_entry_id"),
            entry.optBoolean("local_pending"),
            body,
            version.optJSONArray("tags")?.toString() ?: "[]",
            entry.optString("markdown_revision"),
            requestId,
        )
        emit(
            "onEntryVersionRestored",
            JSONObject()
                .put("requestId", requestId)
                .put("entryId", entryId)
                .put("started", true),
        )
    }

    private fun editJournalEntry(
        entryId: String,
        clientEntryId: String,
        localPending: Boolean,
        body: String,
        tagsJson: String,
        expectedRevision: String,
        requestId: String,
        bodyHtml: String = "",
        themeId: String = "sakura-paper",
        draftFilesJson: String = "[]",
        removedAttachmentIdsJson: String = "[]",
        bodyDocumentJson: String = "",
    ) {
        val editRequest = JournalEntryEditRequest.parse(
            body = body,
            tagsJson = tagsJson,
            draftFilesJson = draftFilesJson,
            removedAttachmentIdsJson = removedAttachmentIdsJson,
        )
        val cleanBody = editRequest.body
        val tags = editRequest.tags
        val additionalFiles = editRequest.additionalFiles
        val removedAttachmentIds = editRequest.removedAttachmentIds
        if (cleanBody.isBlank()) {
            emit(
                "onEntryEditResult",
                JSONObject()
                    .put("requestId", requestId)
                    .put("success", false)
                    .put("error", "Write something before saving."),
            )
            return
        }
        if (localPending) {
            mediaExecutor.execute {
                val effectiveClientEntryId = clientEntryId
                    .ifBlank { entryId.removePrefix("local-") }
                if (outbox.pendingByClientId(effectiveClientEntryId) == null) {
                    val syncedEntry = findSyncedTimelineEntryByClientId(
                        effectiveClientEntryId,
                    )
                    if (
                        syncedEntry != null &&
                        !syncedEntry.optBoolean("local_pending", false)
                    ) {
                        editJournalEntry(
                            entryId = syncedEntry.optString("id"),
                            clientEntryId = effectiveClientEntryId,
                            localPending = false,
                            body = cleanBody,
                            tagsJson = tagsJson,
                            expectedRevision = syncedEntry.optString(
                                "markdown_revision",
                            ),
                            requestId = requestId,
                            bodyHtml = bodyHtml,
                            themeId = themeId,
                            draftFilesJson = draftFilesJson,
                            removedAttachmentIdsJson =
                                removedAttachmentIdsJson,
                            bodyDocumentJson = bodyDocumentJson,
                        )
                        return@execute
                    }
                }
                val existingAttachments = findLocalTimelineEntry(entryId)
                    ?.optJSONArray("attachments")
                    ?: JSONArray()
                val persistedAttachments =
                    outbox.persistEditorAttachments(entryId, additionalFiles)
                val replacementPaths =
                    additionalFiles.zip(persistedAttachments)
                        .associate { (source, persisted) ->
                            source.path to persisted.path
                        }
                val normalizedBody =
                    JournalHtmlDraftNormalizer.normalize(
                        cleanBody,
                        effectiveClientEntryId,
                        existingAttachments.length(),
                        replacementPaths,
                    )
                val normalizedHtml =
                    JournalHtmlDraftNormalizer.normalize(
                        bodyHtml,
                        effectiveClientEntryId,
                        existingAttachments.length(),
                        replacementPaths,
                    )
                val normalizedDocument =
                    if (bodyDocumentJson.isNotBlank()) {
                        JournalDocumentDraftNormalizer.normalize(
                            bodyDocumentJson,
                            effectiveClientEntryId,
                            existingAttachments.length(),
                            replacementPaths,
                        )
                    } else {
                        null
                    }
                localMetadataStore.removeAttachments(
                    entryId,
                    effectiveClientEntryId,
                    removedAttachmentIds.toSet(),
                )
                localMetadataStore.removeLocalAttachments(
                    entryId,
                    effectiveClientEntryId,
                    removedAttachmentIds.toSet(),
                )
                if (bodyHtml.isBlank()) {
                    localMetadataStore.clearBodyHtml(
                        entryId,
                        clientEntryId,
                    )
                } else {
                    localMetadataStore.setBodyHtml(
                        entryId,
                        clientEntryId,
                        normalizedHtml,
                    )
                }
                if (normalizedDocument != null) {
                    localMetadataStore.setBodyDocument(
                        entryId,
                        clientEntryId,
                        normalizedDocument,
                    )
                } else {
                    localMetadataStore.clearBodyDocument(
                        entryId,
                        clientEntryId,
                    )
                }
                localMetadataStore.setThemeId(
                    entryId,
                    clientEntryId,
                    themeId,
                )
                findLocalTimelineEntry(entryId)?.let {
                    versionStore.snapshot(it)
                }
                val updated = outbox.updatePendingText(
                    clientEntryId,
                    normalizedBody,
                    tags,
                    persistedAttachments,
                )
                if (!updated) {
                    val syncedEntry =
                        findSyncedTimelineEntryByClientId(
                            effectiveClientEntryId,
                        )
                    if (
                        syncedEntry != null &&
                        !syncedEntry.optBoolean("local_pending", false)
                    ) {
                        editJournalEntry(
                            entryId = syncedEntry.optString("id"),
                            clientEntryId = effectiveClientEntryId,
                            localPending = false,
                            body = cleanBody,
                            tagsJson = tagsJson,
                            expectedRevision = syncedEntry.optString(
                                "markdown_revision",
                            ),
                            requestId = requestId,
                            bodyHtml = bodyHtml,
                            themeId = themeId,
                            draftFilesJson = draftFilesJson,
                            removedAttachmentIdsJson =
                                removedAttachmentIdsJson,
                            bodyDocumentJson = bodyDocumentJson,
                        )
                        return@execute
                    }
                }
                removedAttachmentIds.forEach { attachmentId ->
                    outbox.removeLocalAttachment(
                        clientEntryId,
                        attachmentId,
                    )
                    deleteCachedAttachment(attachmentId)
                }
                val receipt = if (updated) {
                    entrySaveReceipt(
                        expectedBody = normalizedBody,
                        expectedHtml = normalizedHtml,
                        expectedThemeId = themeId,
                        storedBody = outbox.pendingByClientId(
                            effectiveClientEntryId,
                        )?.body,
                        storedHtml = localMetadataStore.bodyHtmlFor(
                            entryId,
                            effectiveClientEntryId,
                        ),
                        storedThemeId = localMetadataStore.themeIdFor(
                            entryId,
                            effectiveClientEntryId,
                        ),
                        mode = "local-draft",
                        expectedDocumentJson =
                            normalizedDocument?.toString(),
                        storedDocumentJson = localMetadataStore
                            .bodyDocumentFor(
                                entryId,
                                effectiveClientEntryId,
                            )
                            ?.toString(),
                    )
                } else {
                    JSONObject()
                        .put("version", 1)
                        .put("verified", false)
                }
                val verified = updated &&
                    receipt.optBoolean("verified", false)
                mainHandler.post {
                    if (updated) {
                        scheduleSafetyBackup()
                        loadTimeline()
                    }
                    emit(
                        "onEntryEditResult",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("success", verified)
                            .put("localOnly", true)
                            .put("receipt", receipt)
                            .put(
                                "error",
                                if (verified) {
                                    ""
                                } else if (updated) {
                                    "Saved content could not be verified. " +
                                        "Reopen this note before editing again."
                                } else {
                                    "This local note is no longer editable."
                                },
                            ),
                    )
                }
            }
            return
        }
        mediaExecutor.execute {
            val effectiveClientEntryId = clientEntryId.ifBlank { entryId }
            val existingAttachments = findLocalTimelineEntry(entryId)
                ?.optJSONArray("attachments")
                ?: JSONArray()
            val persistedAttachments =
                outbox.persistEditorAttachments(entryId, additionalFiles)
            val replacementPaths =
                additionalFiles.zip(persistedAttachments)
                    .associate { (source, persisted) ->
                        source.path to persisted.path
                    }
            val normalizedBody = JournalHtmlDraftNormalizer.normalize(
                cleanBody,
                effectiveClientEntryId,
                existingAttachments.length(),
                replacementPaths,
            )
            val normalizedHtml = JournalHtmlDraftNormalizer.normalize(
                bodyHtml,
                effectiveClientEntryId,
                existingAttachments.length(),
                replacementPaths,
            )
            val normalizedDocument =
                if (bodyDocumentJson.isNotBlank()) {
                    JournalDocumentDraftNormalizer.normalize(
                        bodyDocumentJson,
                        effectiveClientEntryId,
                        existingAttachments.length(),
                        replacementPaths,
                    )
                } else {
                    null
                }
            if (persistedAttachments.isNotEmpty()) {
                val localAttachments =
                    localMetadataStore.localAttachmentsFor(
                        entryId,
                        clientEntryId,
                    )
                persistedAttachments.forEachIndexed { index, file ->
                    localAttachments.put(
                        localAttachmentPayload(
                            "local-$effectiveClientEntryId-" +
                                (existingAttachments.length() + index),
                            file,
                        ),
                    )
                }
                localMetadataStore.setLocalAttachments(
                    entryId,
                    clientEntryId,
                    localAttachments,
                )
            }
            if (bodyHtml.isBlank()) {
                localMetadataStore.clearBodyHtml(entryId, clientEntryId)
            } else {
                localMetadataStore.setBodyHtml(
                    entryId,
                    clientEntryId,
                    normalizedHtml,
                )
            }
            if (normalizedDocument != null) {
                localMetadataStore.setBodyDocument(
                    entryId,
                    clientEntryId,
                    normalizedDocument,
                )
            } else {
                localMetadataStore.clearBodyDocument(
                    entryId,
                    clientEntryId,
                )
            }
            localMetadataStore.setThemeId(
                entryId,
                clientEntryId,
                themeId,
            )
            findLocalTimelineEntry(entryId)?.let {
                versionStore.snapshot(it)
            }
            localMetadataStore.removeAttachments(
                entryId,
                effectiveClientEntryId,
                removedAttachmentIds.toSet(),
            )
            localMetadataStore.removeLocalAttachments(
                entryId,
                effectiveClientEntryId,
                removedAttachmentIds.toSet(),
            )
            removedAttachmentIds.forEach { attachmentId ->
                if (!attachmentId.startsWith("local-")) {
                    outbox.queueDelete(entryId, attachmentId)
                }
                deleteCachedAttachment(attachmentId)
            }
            outbox.queueEdit(
                entryId,
                normalizedBody,
                tags,
                expectedRevision,
            )
            val receipt = entrySaveReceipt(
                expectedBody = normalizedBody,
                expectedHtml = normalizedHtml,
                expectedThemeId = themeId,
                storedBody = outbox.pendingEdits()
                    .firstOrNull { it.entryId == entryId }
                    ?.body,
                storedHtml = localMetadataStore.bodyHtmlFor(
                    entryId,
                    clientEntryId,
                ),
                storedThemeId = localMetadataStore.themeIdFor(
                    entryId,
                    clientEntryId,
                ),
                mode = "saved-on-phone",
                expectedDocumentJson =
                    normalizedDocument?.toString(),
                storedDocumentJson = localMetadataStore
                    .bodyDocumentFor(entryId, clientEntryId)
                    ?.toString(),
            )
            val verified = receipt.optBoolean("verified", false)
            scheduleSafetyBackup()
            mainHandler.post {
                loadTimeline()
                emit(
                    "onEntryEditResult",
                    JSONObject()
                        .put("requestId", requestId)
                        .put("success", verified)
                        .put("localOnly", true)
                        .put("receipt", receipt)
                        .put(
                            "error",
                            if (verified) {
                                ""
                            } else {
                                "Saved content could not be verified. " +
                                    "Reopen this note before editing again."
                            },
                        )
                        .put(
                            "message",
                            if (verified) {
                                "Saved on this phone and verified. " +
                                    "It will sync when available."
                            } else {
                                ""
                            },
                        ),
                )
            }
            if (!verified) return@execute
            val settings = JournalSettings.load(this)
            if (
                !settings.isConfigured ||
                backendOnline == false
            ) {
                JournalSyncJobService.schedule(this)
                return@execute
            }
            ioExecutor.execute {
                val result = runCatching {
                    JournalApiClient(settings).editEntry(
                        entryId = entryId,
                        body = normalizedBody,
                        tags = tags,
                        expectedRevision = expectedRevision,
                    )
                }
                val conflictRevision = result.exceptionOrNull()
                    ?.message
                    ?.takeIf { "HTTP 409" in it }
                    ?.let {
                        runCatching {
                            val timeline =
                                JournalApiClient(settings).timeline()
                            val items = timeline.optJSONArray("items")
                                ?: JSONArray()
                            for (index in 0 until items.length()) {
                                val item = items.optJSONObject(index)
                                if (item?.optString("id") == entryId) {
                                    return@runCatching item.optString(
                                        "markdown_revision",
                                    )
                                }
                            }
                            ""
                        }.getOrDefault("")
                    }
                mainHandler.post {
                    result.onSuccess {
                        outbox.commitEditLocally(
                            entryId,
                            normalizedBody,
                            tags,
                        )
                        loadTimeline()
                    }.onFailure {
                        if (
                            !conflictRevision.isNullOrBlank()
                        ) {
                            outbox.queueEdit(
                                entryId,
                                normalizedBody,
                                tags,
                                conflictRevision,
                            )
                            scheduleSafetyBackup()
                        }
                        JournalSyncJobService.schedule(this)
                        loadTimeline()
                    }
                }
            }
        }
    }

    private fun editJournalEntryHtml(
        entryId: String,
        clientEntryId: String,
        localPending: Boolean,
        body: String,
        bodyHtml: String,
        tagsJson: String,
        expectedRevision: String,
        requestId: String,
        themeId: String,
        draftFilesJson: String,
        removedAttachmentIdsJson: String,
        bodyDocumentJson: String = "",
    ) {
        editJournalEntry(
            entryId,
            clientEntryId,
            localPending,
            body,
            tagsJson,
            expectedRevision,
            requestId,
            bodyHtml,
            themeId,
            draftFilesJson,
            removedAttachmentIdsJson,
            bodyDocumentJson,
        )
    }

    private fun entrySaveReceipt(
        expectedBody: String,
        expectedHtml: String,
        expectedThemeId: String,
        storedBody: String?,
        storedHtml: String?,
        storedThemeId: String?,
        mode: String,
        expectedDocumentJson: String? = null,
        storedDocumentJson: String? = null,
    ): JSONObject = JournalEntrySaveReceipt.build(
        expectedBody = expectedBody,
        expectedHtml = expectedHtml,
        expectedThemeId = expectedThemeId.trim()
            .ifBlank { "sakura-paper" },
        storedBody = storedBody,
        storedHtml = storedHtml,
        storedThemeId = storedThemeId?.trim().orEmpty(),
        mode = mode,
        expectedDocumentJson = expectedDocumentJson,
        storedDocumentJson = storedDocumentJson,
    )

    private fun saveEditorHtml(
        entryId: String,
        clientEntryId: String,
        bodyHtml: String,
    ) {
        mediaExecutor.execute {
            if (bodyHtml.isBlank()) {
                localMetadataStore.clearBodyHtml(entryId, clientEntryId)
            } else {
                localMetadataStore.setBodyHtml(
                    entryId,
                    clientEntryId,
                    bodyHtml,
                )
            }
            localMetadataStore.clearBodyDocument(entryId, clientEntryId)
            scheduleSafetyBackup()
            mainHandler.post {
                emit(
                    "onEditorHtmlSaved",
                    JSONObject()
                        .put("entryId", entryId)
                        .put("success", true),
                )
            }
        }
    }

    private fun setJournalEntryFlags(
        entryId: String,
        clientEntryId: String,
        favorite: Boolean,
        pinned: Boolean,
        archived: Boolean,
        expectedRevision: String,
    ) {
        val targetId = if (entryId.startsWith("local-")) {
            clientEntryId
        } else {
            entryId
        }.ifBlank { entryId }
        mediaExecutor.execute {
            outbox.queueFlags(
                targetId,
                favorite,
                pinned,
                archived,
                expectedRevision,
            )
            scheduleSafetyBackup()
            JournalSyncJobService.schedule(this)
            mainHandler.post { loadTimeline() }
        }
    }

    private fun showRecycleBin() {
        ioExecutor.execute {
            val local = outbox.recycleItems()
            val merged = JSONArray()
            val seen = mutableSetOf<String>()
            for (index in 0 until local.length()) {
                val item = local.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isNotBlank() && seen.add(id)) merged.put(item)
            }
            val settings = JournalSettings.load(this)
            var offline = false
            if (settings.isConfigured) {
                runCatching {
                    JournalApiClient(settings).recycleBin()
                }.onSuccess { payload ->
                    val remote = payload.optJSONArray("items") ?: JSONArray()
                    for (index in 0 until remote.length()) {
                        val item = remote.optJSONObject(index) ?: continue
                        val id = item.optString("id")
                        if (id.isNotBlank() && seen.add(id)) merged.put(item)
                    }
                }.onFailure {
                    offline = true
                }
            }
            emit(
                "onRecycleBin",
                JSONObject()
                    .put("items", merged)
                    .put("count", merged.length())
                    .put("offline", offline),
            )
        }
    }

    private fun restoreRecycleEntry(entryId: String) {
        ioExecutor.execute {
            try {
                if (entryId.startsWith("local-")) {
                    check(outbox.restoreTrashed(entryId.removePrefix("local-")))
                } else {
                    val settings = JournalSettings.load(this)
                    val pendingLocalDelete = outbox.hasPendingDelete(entryId)
                    if (settings.isConfigured) {
                        try {
                            JournalApiClient(settings).restoreEntry(entryId)
                        } catch (error: Exception) {
                            if (!pendingLocalDelete) throw error
                        }
                    } else if (!pendingLocalDelete) {
                        error("Connect the sync service first.")
                    }
                    outbox.removeDelete(entryId)
                }
                mainHandler.post {
                    emit(
                        "onRecycleRestored",
                        JSONObject().put("id", entryId),
                    )
                    toast("Restored")
                    deliverState()
                    loadTimeline()
                }
            } catch (error: Exception) {
                mainHandler.post {
                    emit(
                        "onRecycleRestored",
                        JSONObject()
                            .put("id", entryId)
                            .put(
                                "error",
                                error.message ?: "Restore failed",
                            ),
                    )
                }
            }
        }
    }

    private fun askJournalMemory(question: String, cloud: Boolean) {
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val raw = localTimelinePayload()
            val local = JournalAiAccessPolicy.safePayload(raw)
            val cloudAllowed =
                JournalAiAccessPolicy.excludedCount(raw) == 0
            val result = if (
                settings.aiEnabled &&
                settings.isConfigured &&
                backendOnline != false &&
                cloudAllowed
            ) {
                runCatching {
                    JournalApiClient(settings).memoryAsk(question, cloud)
                }.getOrElse {
                    JournalLocalMemory.ask(
                        local,
                        question,
                        semantic = if (settings.aiEnabled) {
                            PhoneSemanticRag
                        } else {
                            null
                        },
                    )
                }
            } else {
                JournalLocalMemory.ask(
                    local,
                    question,
                    semantic = if (settings.aiEnabled) {
                        PhoneSemanticRag
                    } else {
                        null
                    },
                )
            }
            emit(
                "onMemoryResult",
                JSONObject()
                    .put("operation", "ask")
                    .put("payload", result),
            )
        }
    }

    private fun summarizeJournalMemory(
        startDate: String,
        endDate: String,
        cloud: Boolean,
    ) {
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val raw = localTimelinePayload()
            val local = JournalAiAccessPolicy.safePayload(raw)
            val cloudAllowed =
                JournalAiAccessPolicy.excludedCount(raw) == 0
            val result = if (
                settings.aiEnabled &&
                settings.isConfigured &&
                backendOnline != false &&
                cloudAllowed
            ) {
                runCatching {
                    JournalApiClient(settings).memorySummary(
                        startDate,
                        endDate,
                        cloud,
                    )
                }.getOrElse {
                    JournalLocalMemory.summary(
                        local,
                        startDate,
                        endDate,
                    )
                }
            } else {
                JournalLocalMemory.summary(
                    local,
                    startDate,
                    endDate,
                )
            }
            emit(
                "onMemoryResult",
                JSONObject()
                    .put("operation", "summary")
                    .put("payload", result),
            )
        }
    }

    private fun reviewJournalMemory(
        startDate: String,
        endDate: String,
        cloud: Boolean,
    ) {
        reviewExecutor.execute {
            val settings = JournalSettings.load(this)
            val raw = localTimelinePayload()
            val local = JournalAiAccessPolicy.safePayload(raw)
            val cloudAllowed =
                JournalAiAccessPolicy.excludedCount(raw) == 0
            if (JournalReviewPolicy.useLocalFirst()) {
                val localResult = runCatching {
                    JournalLocalMemory.review(
                        local,
                        startDate,
                        endDate,
                    )
                }.getOrElse {
                    JSONObject()
                        .put("summary", "手机本地随记读取失败：${it.message.orEmpty()}")
                        .put("citations", JSONArray())
                        .put("start_date", startDate)
                        .put("end_date", endDate)
                        .put("mode", "local-error")
                        .put("entry_count", 0)
                        .put("active_days", 0)
                        .put("top_tags", JSONArray())
                        .put("prompts", JSONArray())
                }
                emit(
                    "onMemoryResult",
                    JSONObject()
                        .put("operation", "review")
                        .put("payload", localResult),
                )
            }
            if (
                !JournalReviewPolicy.refreshRemote(
                    settings.aiEnabled && settings.isConfigured && cloudAllowed,
                    backendOnline,
                )
            ) {
                return@execute
            }
            ioExecutor.execute {
                runCatching {
                    JournalApiClient(settings).memoryReview(
                        startDate,
                        endDate,
                        cloud,
                    )
                }.onSuccess { result ->
                    emit(
                        "onMemoryResult",
                        JSONObject()
                            .put("operation", "review")
                            .put("payload", result),
                    )
                }
            }
        }
    }

    private fun createJournalAlbum(
        startDate: String,
        endDate: String,
        title: String,
        entryIdsJson: String,
    ) {
        val entryIds = runCatching {
            val values = JSONArray(entryIdsJson)
            buildList {
                for (index in 0 until values.length()) {
                    val value = values.optString(index).trim()
                    if (value.isNotEmpty() && value !in this) add(value)
                }
            }
        }.getOrDefault(emptyList())
        albumExecutor.execute {
            runCatching {
                JournalLocalAlbum.create(
                    timeline = localTimelinePayload(),
                    startDate = startDate,
                    endDate = endDate,
                    title = title,
                    entryIds = entryIds.toSet(),
                    targetDirectory = File(filesDir, "journal-albums"),
                )
            }.onSuccess { album ->
                mainHandler.post {
                    launchAlbum(album)
                    emit(
                        "onAlbumCreated",
                        JSONObject()
                            .put("success", true)
                            .put("fileName", album.name),
                    )
                }
            }.onFailure {
                emit(
                    "onAlbumCreated",
                    JSONObject().put(
                        "error",
                        "Album creation failed: ${it.message.orEmpty()}",
                    ),
                )
            }
        }
    }

    private fun listJournalMemoryEntities(cloud: Boolean) {
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val raw = localTimelinePayload()
            val local = JournalAiAccessPolicy.safePayload(raw)
            val cloudAllowed =
                JournalAiAccessPolicy.excludedCount(raw) == 0
            val result = if (
                settings.isConfigured &&
                backendOnline != false &&
                cloudAllowed
            ) {
                runCatching {
                    JournalApiClient(settings).memoryEntities(cloud)
                }.getOrElse {
                    JournalLocalMemory.entities(
                        local,
                    )
                }
            } else {
                JournalLocalMemory.entities(
                    local,
                )
            }
            emit(
                "onMemoryResult",
                JSONObject()
                    .put("operation", "entities")
                    .put("payload", result),
            )
        }
    }

    private fun understandJournalEntry(
        entryId: String,
        cloud: Boolean,
        requestId: String,
    ) {
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val localEntry = findLocalTimelineEntry(entryId)
            if (
                localEntry != null &&
                JournalAiAccessPolicy.isExcluded(localEntry)
            ) {
                mainHandler.post {
                    emit(
                        "onEntryInsight",
                        JSONObject()
                            .put("requestId", requestId)
                            .put("error", "AI is off for this note."),
                    )
                }
                return@execute
            }
            val remote = if (
                settings.aiEnabled &&
                settings.isConfigured &&
                backendOnline != false
            ) {
                runCatching {
                    JournalApiClient(settings).entryInsight(
                        entryId,
                        cloud,
                    )
                }.getOrNull()
            } else {
                null
            }
            val directAiEndpoint = if (
                remote == null &&
                settings.aiEnabled &&
                cloud &&
                localEntry != null
            ) {
                OnlineAiRouting.resolve(
                    settings,
                    settings.modelProfileIdFor(JournalAiTask.SUMMARY),
                    setOf(JournalModelCapability.STRUCTURED_OUTPUT),
                )
            } else {
                null
            }
            val directAi = if (
                directAiEndpoint != null &&
                localEntry != null
            ) {
                runCatching {
                    DeepSeekJournalAi(
                        directAiEndpoint.apiKey,
                        directAiEndpoint.baseUrl,
                        directAiEndpoint.model,
                    )
                        .insight(localEntry)
                }.onFailure {
                    Log.w(TAG, "Phone journal insight failed", it)
                }.getOrNull()
            } else {
                null
            }
            val payload = remote ?: directAi ?: runCatching {
                JournalLocalMemory.entryInsight(
                    aiTimelinePayload(),
                    entryId,
                ).apply {
                    if (cloud) {
                        put(
                            "warning",
                            "AI enhancement is unavailable; showing local insight.",
                        )
                    }
                }
            }.getOrNull()
            mainHandler.post {
                val event = JSONObject().put("requestId", requestId)
                if (payload != null) {
                    event.put("payload", payload)
                } else {
                    event.put("error", "This note could not be understood.")
                }
                emit("onEntryInsight", event)
            }
        }
    }

    private fun planJournalEdit(
        snapshotJson: String,
        command: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            val settings = JournalSettings.load(this)
            runCatching {
                require(settings.aiEnabled) {
                    "AI features are off."
                }
                val snapshot = JSONObject(snapshotJson)
                val endpoints = OnlineAiRouting.candidates(
                    settings,
                    settings.modelProfileIdFor(JournalAiTask.EDITOR),
                    setOf(JournalModelCapability.STRUCTURED_OUTPUT),
                )
                if (endpoints.isEmpty()) {
                    error(
                        "No model profile supports structured editor plans.",
                    )
                }
                var lastFailure: Throwable? = null
                for (endpoint in endpoints) {
                    val planned = runCatching {
                        JournalAiDirectorClient(
                            providerName = endpoint.provider,
                            deepSeekRequest =
                                JournalAiDirectorClient.directRequester(
                                    apiKey = endpoint.apiKey,
                                    baseUrl = endpoint.baseUrl,
                                    model = endpoint.model,
                                    protocol = endpoint.protocol,
                                    capabilities = endpoint.capabilities,
                                    maxOutput = endpoint.maxOutput,
                                ),
                        ).plan(snapshot, command)
                    }.getOrElse {
                        lastFailure = it
                        null
                    }
                    if (planned != null) return@runCatching planned
                }
                throw lastFailure
                    ?: error("No editor model could create a plan.")
            }.onSuccess { result ->
                event.put("provider", result.optString("provider"))
                event.put("plan", result.optJSONObject("plan"))
            }.onFailure { error ->
                Log.w(TAG, "Journal AI editor plan failed", error)
                event.put(
                    "error",
                    error.message ?: "AI could not create an edit plan.",
                )
            }
            mainHandler.post {
                emit("onJournalEditPlan", event)
            }
        }
    }

    private fun planJournalLayout(
        requestJson: String,
        requestId: String,
    ) {
        ioExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            val settings = JournalSettings.load(this)
            runCatching {
                require(settings.aiEnabled) {
                    "AI features are off."
                }
                val request = JSONObject(requestJson)
                val endpoints = OnlineAiRouting.candidates(
                    settings,
                    settings.modelProfileIdFor(JournalAiTask.EDITOR),
                    setOf(JournalModelCapability.STRUCTURED_OUTPUT),
                )
                if (endpoints.isEmpty()) {
                    error(
                        "No model profile supports structured layout plans.",
                    )
                }
                var lastFailure: Throwable? = null
                for (endpoint in endpoints) {
                    val planned = runCatching {
                        JournalAiDirectorClient(
                            providerName = endpoint.provider,
                            deepSeekRequest =
                                JournalAiDirectorClient.directRequester(
                                    apiKey = endpoint.apiKey,
                                    baseUrl = endpoint.baseUrl,
                                    model = endpoint.model,
                                    protocol = endpoint.protocol,
                                    capabilities = endpoint.capabilities,
                                    maxOutput = endpoint.maxOutput,
                                ),
                        ).planLayout(
                            JSONObject()
                                .put(
                                    "structure",
                                    request.optJSONObject("structure")
                                        ?: JSONObject(),
                                )
                                .put(
                                    "currentPack",
                                    request.optString("currentPack"),
                                ),
                        )
                    }.getOrElse {
                        lastFailure = it
                        null
                    }
                    if (planned != null) return@runCatching planned
                }
                throw lastFailure
                    ?: error("No layout model could create a plan.")
            }.onSuccess { result ->
                event.put("provider", result.optString("provider"))
                event.put("plan", result.optJSONObject("plan"))
            }.onFailure { error ->
                Log.w(TAG, "Journal Ying Layout failed", error)
                event.put(
                    "error",
                    error.message ?: "Ying Layout is unavailable.",
                )
            }
            mainHandler.post {
                emit("onJournalLayoutPlan", event)
            }
        }
    }

    private fun captureJournalStyle(url: String, requestId: String) {
        ioExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            val result = runCatching {
                styleCaptureClient.capture(url)
            }
            if (result.isSuccess) {
                event.put("result", result.getOrThrow())
            } else {
                val error = result.exceptionOrNull()
                Log.w(TAG, "Journal style capture failed", error)
                event.put(
                    "error",
                    error?.message ?: "Could not capture this article.",
                )
            }
            mainHandler.post {
                emit("onJournalStyleCaptured", event)
            }
        }
    }

    private fun lookupDictionary(term: String, requestId: String) {
        if (requestId.isBlank()) return
        ioExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            runCatching {
                dictionaryLookup.lookup(term)
            }.onSuccess { result ->
                event.put("result", result)
            }.onFailure { error ->
                event.put(
                    "error",
                    error.message ?: "Dictionary lookup failed.",
                )
            }
            mainHandler.post {
                emit("onDictionaryLookup", event)
            }
        }
    }

    private fun lookupEncyclopedia(
        term: String,
        source: String,
        requestId: String,
    ) {
        if (requestId.isBlank()) return
        referenceExecutor.execute {
            val event = JSONObject().put("requestId", requestId)
            runCatching {
                referenceLookup.lookup(term, source)
            }.onSuccess { result ->
                event.put("result", result)
            }.onFailure { error ->
                event.put(
                    "error",
                    error.message ?: "Reference lookup failed.",
                )
            }
            mainHandler.post {
                emit("onEncyclopediaLookup", event)
            }
        }
    }

    private fun captureCurrentPlace(requestId: String) {
        if (requestId.isBlank()) return
        if (hasLocationPermission()) {
            beginCurrentPlaceLookup(requestId)
            return
        }
        pendingCurrentPlaceRequestId = requestId
        requestPermissions(
            arrayOf(
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            ),
            REQUEST_LOCATION_PERMISSION,
        )
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

    private fun beginCurrentPlaceLookup(requestId: String) {
        if (requestId.isBlank()) return
        if (
            checkSelfPermission(
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            emitCurrentPlaceError(
                requestId,
                "Location permission is required for Current place.",
            )
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        val providerCandidates = buildList {
            if (Build.VERSION.SDK_INT >= 31) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        val providers = providerCandidates.distinct().filter {
            runCatching { manager.isProviderEnabled(it) }.getOrDefault(false)
        }
        if (providers.isEmpty()) {
            emitCurrentPlaceError(
                requestId,
                "Turn on phone location and try again.",
            )
            return
        }

        val ticket = ++currentPlaceLookupTicket
        currentPlaceSignals.forEach { it.cancel() }
        currentPlaceSignals.clear()
        val completed = AtomicBoolean(false)
        fun complete(
            location: Location?,
            error: String? = null,
            allowRecentFallback: Boolean = false,
        ) {
            if (location != null && !allowRecentFallback) {
                val age = System.currentTimeMillis() - location.time
                if (age > 10_000L || age < -5_000L) return
            }
            if (!completed.compareAndSet(false, true)) return
            currentPlaceFusedCancellation?.cancel()
            currentPlaceFusedCancellation = null
            currentPlaceSignals.forEach { it.cancel() }
            currentPlaceSignals.clear()
            if (location != null) {
                resolveCurrentPlace(
                    location,
                    requestId,
                    ticket,
                    recentFallback = allowRecentFallback,
                )
            } else {
                emitCurrentPlaceError(
                    requestId,
                    error ?: "Current place could not be found.",
                )
            }
        }

        val now = System.currentTimeMillis()
        val lastKnown = providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }
                .getOrNull()
                ?.let { provider to it }
        }
        val lastKnownIndex =
            JournalLocationCandidateRules.bestIndex(
                lastKnown.map { (provider, location) ->
                    JournalLocationCandidate(
                        provider = provider,
                        timeMillis = location.time,
                        accuracyMeters = location.accuracy,
                    )
                },
                now,
                maxAgeMillis = 30_000L,
            )
        if (lastKnownIndex != null) {
            complete(
                lastKnown[lastKnownIndex].second,
                allowRecentFallback = true,
            )
            return
        }

        val liveCandidates = mutableListOf<Pair<Location, String>>()
        var livePickerScheduled = false
        fun considerLive(location: Location, provider: String) {
            if (completed.get()) return
            liveCandidates += location to provider
            if (livePickerScheduled) return
            livePickerScheduled = true
            mainHandler.postDelayed(
                {
                    val index = JournalLocationCandidateRules.bestIndex(
                        liveCandidates.map { (candidate, name) ->
                            JournalLocationCandidate(
                                provider = name,
                                timeMillis = candidate.time,
                                accuracyMeters = candidate.accuracy,
                            )
                        },
                        System.currentTimeMillis(),
                        maxAgeMillis = 20_000L,
                    )
                    if (index != null) {
                        complete(
                            liveCandidates[index].first,
                            allowRecentFallback = true,
                        )
                    }
                },
                400L,
            )
        }

        val fusedCancellation = CancellationTokenSource()
        currentPlaceFusedCancellation?.cancel()
        currentPlaceFusedCancellation = fusedCancellation
        runCatching {
            LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    fusedCancellation.token,
                )
                .addOnSuccessListener { location ->
                    if (location != null) {
                        considerLive(location, "fused")
                    }
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Fused current place lookup failed", error)
                }
        }.onFailure {
            Log.w(TAG, "Fused location client is unavailable", it)
        }

        providers.forEach { provider ->
            val signal = CancellationSignal()
            currentPlaceSignals += signal
            runCatching {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(this),
                ) { location ->
                    if (location != null) {
                        considerLive(location, provider)
                    }
                }
            }.onFailure {
                Log.w(TAG, "Current place provider failed: $provider", it)
            }
        }
        mainHandler.postDelayed(
            {
                if (ticket != currentPlaceLookupTicket) return@postDelayed
                val fallbackIndex =
                    JournalLocationCandidateRules.bestIndex(
                        lastKnown.map { (provider, location) ->
                            JournalLocationCandidate(
                                provider = provider,
                                timeMillis = location.time,
                                accuracyMeters = location.accuracy,
                            )
                        },
                        System.currentTimeMillis(),
                        maxAgeMillis = 2L * 60L * 1000L,
                    )
                val recentFallback = fallbackIndex
                    ?.let { lastKnown[it].second }
                if (recentFallback != null) {
                    complete(
                        recentFallback,
                        allowRecentFallback = true,
                    )
                } else {
                    complete(
                        null,
                        "Current place timed out. Search for a place or try again.",
                    )
                }
            },
            5_000,
        )
    }

    private fun resolveCurrentPlace(
        location: Location,
        requestId: String,
        ticket: Int,
        recentFallback: Boolean,
    ) {
        val latitude = location.latitude
        val longitude = location.longitude
        if (
            !latitude.isFinite() ||
            !longitude.isFinite() ||
            latitude !in -90.0..90.0 ||
            longitude !in -180.0..180.0
        ) {
            emitCurrentPlaceError(requestId, "Current place is unavailable.")
            return
        }
        mapExecutor.execute {
            val amapConfig = JournalSettings.loadCachedAmapConfig(this)
            val amapPlace = amapConfig?.let { (_, key) ->
                runCatching {
                    JournalCurrentPlace.parseAmapReverseGeocode(
                        fetchPhoneAmapReverseGeocode(
                            latitude,
                            longitude,
                            key,
                        ),
                        latitude,
                        longitude,
                    )
                }.getOrNull()
            }
            val devicePlace = if (amapPlace == null) {
                reverseGeocodeOnDevice(latitude, longitude)
            } else {
                null
            }
            val place = amapPlace
                ?: devicePlace
                ?: JournalCurrentPlace.fallback(latitude, longitude)
            if (recentFallback) {
                place.put("source", "gps-recent")
            }
            mainHandler.post {
                if (ticket != currentPlaceLookupTicket) return@post
                emit(
                    "onCurrentPlaceResult",
                    JSONObject()
                        .put("requestId", requestId)
                        .put("place", place),
                )
            }
        }
    }

    private fun reverseGeocodeOnDevice(
        latitude: Double,
        longitude: Double,
    ): JSONObject? {
        val geocoder = Geocoder(this)
        if (!Geocoder.isPresent()) return null
        val address = runCatching {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latitude, longitude, 1)
                ?.firstOrNull()
        }.getOrNull() ?: return null
        val label = sequenceOf(
            address.featureName,
            address.thoroughfare,
            address.subLocality,
            address.locality,
            address.adminArea,
        ).firstOrNull { !it.isNullOrBlank() } ?: "Current location"
        return JSONObject()
            .put("label", label)
            .put("lat", latitude)
            .put("lon", longitude)
            .put("country", address.countryName.orEmpty())
            .put("region", address.adminArea.orEmpty())
            .put("city", address.locality.orEmpty())
            .put("address", address.getAddressLine(0).orEmpty())
            .put("source", "gps-device")
    }

    private fun fetchPhoneAmapReverseGeocode(
        latitude: Double,
        longitude: Double,
        key: String,
    ): JSONObject {
        val gcj = JournalPhoneMap.wgs84ToGcj02(latitude, longitude)
        val url = "https://restapi.amap.com/v3/geocode/regeo"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", key)
            .addQueryParameter(
                "location",
                String.format(Locale.US, "%.6f,%.6f", gcj.second, gcj.first),
            )
            .addQueryParameter("radius", "1000")
            .addQueryParameter("extensions", "all")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Xiaoying-Journal-Android")
            .build()
        return mapHttpClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "Current place lookup failed."
            }
            val body = response.body?.string().orEmpty()
            runCatching { JSONObject(body) }
                .getOrElse {
                    throw IllegalStateException(
                        "Amap returned an invalid response.",
                    )
                }
        }
    }

    private fun emitCurrentPlaceError(
        requestId: String,
        message: String,
    ) {
        if (requestId.isBlank()) return
        mainHandler.post {
            emit(
                "onCurrentPlaceResult",
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", message),
            )
        }
    }

    private fun searchJournalPlaces(query: String, requestId: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        mapExecutor.execute {
            val settings = JournalSettings.load(this)
            val amapConfig = JournalSettings.loadCachedAmapConfig(this)
            var directError: Throwable? = null
            val result = runCatching {
                if (amapConfig != null) {
                    runCatching {
                        fetchPhoneAmapSearch(clean, amapConfig.second)
                    }.onSuccess {
                        return@runCatching it
                    }.onFailure {
                        directError = it
                    }
                }
                require(settings.isConfigured) {
                    directError?.message
                        ?: "Configure Amap or the journal service to search places."
                }
                JournalApiClient(settings).searchPlaces(clean)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess { payload.put("items", it) }
                    .onFailure {
                        payload.put(
                            "error",
                            it.message ?: "Place search failed.",
                        )
                    }
                emit("onPlaceSearchResult", payload)
            }
        }
    }

    private fun fetchPhoneAmapSearch(
        query: String,
        key: String,
    ): JSONArray {
        val combined = JSONArray()
        for (page in 1..3) {
            val payload = if (page == 1) {
                fetchPhoneAmapPage(query, key, page)
            } else {
                runCatching {
                    fetchPhoneAmapPage(query, key, page)
                }.getOrNull() ?: break
            }
            val pois = payload.optJSONArray("pois") ?: break
            for (index in 0 until pois.length()) {
                pois.optJSONObject(index)?.let { combined.put(it) }
            }
            if (pois.length() < 25) break
        }
        return JournalPhoneMap.parseSearchResponse(
            JSONObject().put("pois", combined),
        )
    }

    private fun fetchPhoneAmapPage(
        query: String,
        key: String,
        page: Int,
    ): JSONObject {
        val url = "https://restapi.amap.com/v3/place/text"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", key)
            .addQueryParameter("keywords", query)
            .addQueryParameter("offset", "25")
            .addQueryParameter("page", page.toString())
            .addQueryParameter("citylimit", "false")
            .addQueryParameter("extensions", "base")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Xiaoying-Journal-Android")
            .build()
        return mapHttpClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "Amap place search failed."
            }
            val body = response.body?.string().orEmpty()
            val payload = runCatching { JSONObject(body) }
                .getOrElse {
                    throw IllegalStateException("Amap returned an invalid response.")
                }
            require(payload.optString("status") == "1") {
                payload.optString("info").ifBlank {
                    "Amap place search failed."
                }
            }
            return payload
        }
    }

    private fun setJournalEntryLocation(
        entryId: String,
        placeJson: String,
        requestId: String,
    ) {
        mapExecutor.execute {
            val settings = JournalSettings.load(this)
            val result = runCatching {
                val place = JournalCurrentPlace.normalizeEntryPlace(
                    JSONObject(placeJson),
                )
                val existing = findLocalTimelineEntry(entryId)
                localMetadataStore.setPlace(
                    entryId,
                    existing?.optString("client_entry_id").orEmpty(),
                    place,
                )
                localEntrySnapshot(entryId)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    payload.put("entry", it)
                    loadTimeline()
                    if (
                        settings.isConfigured &&
                        backendOnline != false &&
                        !entryId.startsWith("local-")
                    ) {
                        ioExecutor.execute {
                            runCatching {
                                val source = JSONObject(placeJson)
                                JournalApiClient(settings).updateEntryLocation(
                                    entryId,
                                    JSONObject()
                                        .put(
                                            "place_name",
                                            source.optString("label")
                                                .ifBlank {
                                                    source.optString("place_name")
                                                },
                                        )
                                        .put("country", source.optString("country"))
                                        .put("region", source.optString("region"))
                                        .put("city", source.optString("city"))
                                        .put("address", source.optString("address"))
                                        .put("latitude", source.opt("lat"))
                                        .put("longitude", source.opt("lon"))
                                        .put("source", source.optString("source")),
                                )
                            }
                        }
                    }
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Place could not be saved.",
                    )
                }
                emit("onEntryLocationUpdated", payload)
            }
        }
    }

    private fun setJournalEntryHighlight(
        entryId: String,
        selectionJson: String,
        requestId: String,
    ) {
        mapExecutor.execute {
            val result = runCatching {
                val selection = JSONObject(selectionJson)
                val text = selection.optString("text").trim()
                require(text.isNotBlank()) { "Select text to highlight." }
                val start = selection.optInt("start")
                val end = selection.optInt("end")
                require(end > start) { "Select text to highlight." }
                val existing = findLocalTimelineEntry(entryId)
                    ?: throw IllegalArgumentException("Note was not found.")
                localMetadataStore.setHighlight(
                    entryId,
                    existing.optString("client_entry_id").orEmpty(),
                    JSONObject()
                        .put("text", text)
                        .put("start", start)
                        .put("end", end),
                )
                localEntrySnapshot(entryId)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    payload.put("entry", it)
                    loadTimeline()
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Highlight could not be saved.",
                    )
                }
                emit("onEntryHighlightUpdated", payload)
            }
        }
    }

    private fun clearJournalEntryLocation(
        entryId: String,
        requestId: String,
    ) {
        mapExecutor.execute {
            val settings = JournalSettings.load(this)
            val result = runCatching {
                val existing = findLocalTimelineEntry(entryId)
                localMetadataStore.clearPlace(
                    entryId,
                    existing?.optString("client_entry_id").orEmpty(),
                )
                localEntrySnapshot(entryId)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    payload.put("entry", it)
                    loadTimeline()
                    if (
                        settings.isConfigured &&
                        backendOnline != false &&
                        !entryId.startsWith("local-")
                    ) {
                        ioExecutor.execute {
                            runCatching {
                                JournalApiClient(settings)
                                    .clearEntryLocation(entryId)
                            }.onSuccess {
                                val existing = findLocalTimelineEntry(entryId)
                                localMetadataStore.confirmCleared(
                                    entryId,
                                    existing?.optString("client_entry_id").orEmpty(),
                                )
                            }
                        }
                    }
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Place could not be removed.",
                    )
                }
                emit("onEntryLocationDeleted", payload)
            }
        }
    }

    private fun findLocalTimelineEntry(entryId: String): JSONObject? {
        val items = localTimelinePayload()
            .optJSONArray("items")
            ?: return null
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            if (entry.optString("id") == entryId) return entry
        }
        return null
    }

    private fun localEntrySnapshot(entryId: String): JSONObject =
        findLocalTimelineEntry(entryId)
            ?: throw IllegalArgumentException("Note was not found.")

    private fun confirmRemoveJournalPlace(entryId: String) {
        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle("Remove place?")
                .setMessage(
                    "The note and its files will stay. Only the place " +
                        "attachment will be removed.",
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove") { _, _ ->
                    clearJournalEntryLocation(
                        entryId,
                        UUID.randomUUID().toString(),
                    )
                }
                .show()
        }
    }

    private fun loadJournalRoute(entryId: String, requestId: String) {
        mapExecutor.execute {
            val settings = JournalSettings.load(this)
            val existing = findLocalTimelineEntry(entryId)
            val clientEntryId = existing?.optString("client_entry_id").orEmpty()
            val result = runCatching {
                localRouteStore.load(entryId, clientEntryId)?.let {
                    return@runCatching it
                }
                if (localRouteStore.isDeleted(entryId, clientEntryId)) {
                    throw IllegalStateException("Route was deleted.")
                }
                require(settings.isConfigured) {
                    "Connect the journal service to load this route."
                }
                val route = JournalApiClient(settings).entryRoute(entryId)
                localRouteStore.save(entryId, clientEntryId, route)
                route
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess { payload.put("route", it) }
                    .onFailure {
                        payload.put(
                            "error",
                            it.message ?: "Route could not be loaded.",
                        )
                    }
                emit("onJournalRoute", payload)
            }
        }
    }

    private fun loadJournalAmapConfig(requestId: String) {
        val cached = JournalSettings.loadCachedAmapConfig(this)
        if (cached != null) {
            emit(
                "onJournalAmapConfig",
                JSONObject()
                    .put("requestId", requestId)
                    .put("enabled", cached.first)
                    .put("key", cached.second),
            )
            return
        }
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val result = runCatching {
                require(settings.isConfigured) {
                    "Connect the journal service to load the map."
                }
                JournalApiClient(settings).amapConfig()
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    val enabled = it.optBoolean("enabled")
                    val key = it.optString("key")
                    payload.put("enabled", enabled)
                    payload.put("key", key)
                    JournalSettings.saveCachedAmapConfig(
                        this@JournalMainActivity,
                        enabled,
                        key,
                    )
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Amap configuration failed.",
                    )
                }
                emit("onJournalAmapConfig", payload)
            }
        }
    }

    private fun discoverJournalRoutePlaces(
        routeJson: String,
        requestId: String,
    ) {
        val settings = JournalSettings.load(this)
        mapExecutor.execute {
            val result = runCatching {
                var key = JournalSettings
                    .loadCachedAmapConfig(this)
                    ?.takeIf { it.first }
                    ?.second
                    .orEmpty()
                if (key.isBlank() && settings.isConfigured) {
                    val config = JournalApiClient(settings).amapConfig()
                    key = config.optString("key").trim()
                    if (config.optBoolean("enabled") && key.isNotBlank()) {
                        JournalSettings.saveCachedAmapConfig(
                            this,
                            true,
                            key,
                        )
                    }
                }
                require(key.isNotBlank()) {
                    "Amap key is not configured."
                }
                JournalRoutePlaceFinder(key).discover(
                    JSONObject(routeJson),
                )
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess { payload.put("places", it) }
                    .onFailure {
                        payload.put(
                            "error",
                            it.message ?: "Route places could not be loaded.",
                        )
                    }
                emit("onRoutePlaces", payload)
            }
        }
    }

    private fun deleteJournalRoute(entryId: String) {
        mainHandler.post {
            AlertDialog.Builder(this)
                .setTitle("Delete route?")
                .setMessage("The note, text, photos, and files will stay.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete") { _, _ ->
                    mapExecutor.execute {
                        val settings = JournalSettings.load(this)
                        val existing = findLocalTimelineEntry(entryId)
                        val clientEntryId =
                            existing?.optString("client_entry_id").orEmpty()
                        localRouteStore.delete(entryId, clientEntryId)
                        val result = runCatching {
                            localEntrySnapshot(entryId)
                        }
                        mainHandler.post {
                            val payload = JSONObject().put(
                                "entryId",
                                entryId,
                            )
                            result.onSuccess {
                                payload.put("entry", it)
                                loadTimeline()
                                if (
                                    settings.isConfigured &&
                                    backendOnline != false &&
                                    !entryId.startsWith("local-")
                                ) {
                                    ioExecutor.execute {
                                        JournalApiClient(settings)
                                            .deleteRoute(entryId)
                                    }
                                }
                            }.onFailure {
                                payload.put(
                                    "error",
                                    it.message ?: "Route deletion failed.",
                                )
                            }
                            emit("onEntryRouteDeleted", payload)
                        }
                    }
                }
                .show()
        }
    }

    private fun loadJournalStaticMap(
        placeJson: String,
        requestId: String,
    ) {
        val place = runCatching { JSONObject(placeJson) }.getOrNull()
        val lat = place?.optDouble("lat") ?: Double.NaN
        val lon = place?.optDouble("lon") ?: Double.NaN
        if (lat.isNaN() || lon.isNaN()) {
            emit(
                "onJournalStaticMap",
                JSONObject()
                    .put("requestId", requestId)
                    .put("error", "This place has no coordinates."),
            )
            return
        }
        mapExecutor.execute {
            val settings = JournalSettings.load(this)
            val amapConfig = JournalSettings.loadCachedAmapConfig(this)
            val cacheSalt = amapConfig?.second ?: "journal-backend"
            val cachedPreview = runCatching {
                mapPreviewFile(lat, lon, cacheSalt)
                    .takeIf { it.isFile && it.length() > 0L }
                    ?.readBytes()
            }.getOrNull()
            var directError: Throwable? = null
            val result = runCatching {
                cachedPreview?.let { return@runCatching it }
                if (amapConfig != null) {
                    runCatching {
                        fetchPhoneAmapStaticMap(lat, lon, amapConfig.second)
                    }.onSuccess {
                        storeMapPreview(lat, lon, cacheSalt, it)
                        return@runCatching it
                    }.onFailure {
                        directError = it
                    }
                }
                require(settings.isConfigured) {
                    directError?.message
                        ?: "Connect the journal service to load the map preview."
                }
                JournalApiClient(settings).staticMap(lat, lon)
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess { bytes ->
                    if (
                        cachedPreview == null &&
                        !mapPreviewFile(lat, lon, cacheSalt).isFile
                    ) {
                        storeMapPreview(lat, lon, cacheSalt, bytes)
                    }
                    payload.put(
                        "dataUrl",
                        "data:image/png;base64," +
                            Base64.encodeToString(bytes, Base64.NO_WRAP),
                    )
                }
                    .onFailure {
                        payload.put(
                            "error",
                            it.message ?: "Map preview failed.",
                        )
                    }
                emit("onJournalStaticMap", payload)
            }
        }
    }

    private fun fetchPhoneAmapStaticMap(
        lat: Double,
        lon: Double,
        key: String,
    ): ByteArray {
        val gcj = wgs84ToGcj02(lat, lon)
        val position = String.format(
            Locale.US,
            "%.6f,%.6f",
            gcj.second,
            gcj.first,
        )
        val url = "https://restapi.amap.com/v3/staticmap"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", key)
            .addQueryParameter("location", position)
            .addQueryParameter("zoom", "14")
            .addQueryParameter("size", "720*420")
            .addQueryParameter("markers", "mid,,A:$position")
            .addQueryParameter("scale", "2")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Xiaoying-Journal-Android")
            .build()
        return mapHttpClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) {
                "Amap static map request failed."
            }
            val contentType = response.header("Content-Type").orEmpty()
            require(contentType.startsWith("image/")) {
                "Amap static map request failed."
            }
            response.body?.bytes()?.takeIf { it.isNotEmpty() }
                ?: error("Amap returned an empty map.")
        }
    }

    private fun mapPreviewFile(
        lat: Double,
        lon: Double,
        salt: String,
    ): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "%.8f,%.8f,720,420,14,%s"
                    .format(Locale.US, lat, lon, salt)
                    .toByteArray(Charsets.UTF_8),
            )
            .joinToString("") { "%02x".format(it) }
        return File(
            File(filesDir, "journal-map-previews").apply { mkdirs() },
            "$digest.png",
        )
    }

    private fun storeMapPreview(
        lat: Double,
        lon: Double,
        salt: String,
        bytes: ByteArray,
    ) {
        if (bytes.isEmpty()) return
        val target = mapPreviewFile(lat, lon, salt)
        val temporary = File(target.parentFile, target.name + ".part")
        runCatching {
            FileOutputStream(temporary).use { it.write(bytes) }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target))
        }.onFailure {
            temporary.delete()
        }
    }

    private fun chooseJournalRouteSource(entryId: String, rideDate: String) {
        mainHandler.post {
            AlertDialog.Builder(this)
                .setTitle("Add ride route")
                .setItems(
                    arrayOf(
                        "Import from Zontes",
                        "Choose GPX / KML / KMZ",
                    ),
                ) {
                    _, which ->
                    if (which == 0) {
                        showZontesRouteDialog(entryId, rideDate)
                    } else {
                        pickJournalGpx(
                            entryId,
                            UUID.randomUUID().toString(),
                        )
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun showZontesRouteDialog(entryId: String, rideDate: String) {
        val density = resources.displayMetrics.density
        val padding = (18 * density).toInt()
        val gap = (10 * density).toInt()
        val dateInput = android.widget.EditText(this).apply {
            hint = "Ride date (YYYY-MM-DD)"
            inputType = android.text.InputType.TYPE_CLASS_DATETIME
            setText(rideDate.ifBlank { LocalDate.now().toString() })
            setSingleLine(true)
        }
        val userInput = android.widget.EditText(this).apply {
            hint = "Zontes phone number"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
        }
        val passwordInput = android.widget.EditText(this).apply {
            hint = "Zontes password"
            inputType = (
                android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
            setSingleLine(true)
        }
        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(padding, gap, padding, 0)
            addView(dateInput)
            addView(
                userInput,
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = gap },
            )
            addView(
                passwordInput,
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = gap },
            )
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Zontes ride")
            .setMessage("Used once for this import. Nothing is saved.")
            .setView(content)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Import", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val selectedDate = dateInput.text.toString().trim()
                    val usercode = userInput.text.toString().trim()
                    val credential = passwordInput.text.toString()
                    if (!selectedDate.matches(
                            Regex("""\d{4}-\d{2}-\d{2}"""),
                        )
                    ) {
                        toast("Use the ride date format YYYY-MM-DD.")
                        return@setOnClickListener
                    }
                    if (usercode.isBlank() || credential.isBlank()) {
                        toast("Enter the Zontes phone and password.")
                        return@setOnClickListener
                    }
                    dialog.dismiss()
                    importZontesRoute(
                        entryId,
                        usercode,
                        credential,
                        selectedDate,
                    )
                }
        }
        dialog.show()
    }

    private fun importZontesRoute(
        entryId: String,
        usercode: String,
        credential: String,
        rideDate: String,
    ) {
        toast("Loading Zontes ride...")
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val result = runCatching {
                require(settings.isConfigured) {
                    "Connect the journal service to import a ride."
                }
                val route = JournalApiClient(settings).importZontesRoute(
                    entryId,
                    usercode,
                    credential,
                    rideDate,
                )
                localRouteStore.save(entryId, "", route)
                route
            }
            mainHandler.post {
                val payload = JSONObject()
                result.onSuccess {
                    payload.put("route", it)
                    loadTimeline()
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Zontes route import failed.",
                    )
                }
                emit("onEntryRouteImported", payload)
            }
        }
    }

    private fun pickJournalGpx(entryId: String, requestId: String) {
        pendingGpxEntryId = entryId
        pendingGpxRequestId = requestId
        mainHandler.post {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf(
                            "application/gpx+xml",
                            "application/vnd.google-earth.kml+xml",
                            "application/vnd.google-earth.kmz",
                            "application/xml",
                            "text/xml",
                            "text/plain",
                            "application/octet-stream",
                        ),
                    )
                },
                REQUEST_GPX_ROUTE,
            )
        }
    }

    private fun importGpxRouteFrom(uri: Uri) {
        val entryId = pendingGpxEntryId
        val requestId = pendingGpxRequestId
        pendingGpxEntryId = ""
        pendingGpxRequestId = ""
        if (entryId.isBlank() || requestId.isBlank()) return
        val name = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }.orEmpty().ifBlank { "ride.gpx" }
        mapExecutor.execute {
            val result = runCatching {
                val output = ByteArrayOutputStream()
                contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 20 * 1024 * 1024) {
                            "Route file is larger than 20 MB."
                        }
                        output.write(buffer, 0, count)
                    }
                } ?: error("Route file could not be opened.")
                val route = localRouteStore.parseRoute(
                    output.toByteArray(),
                    name,
                )
                val existing = findLocalTimelineEntry(entryId)
                localRouteStore.save(
                    entryId,
                    existing?.optString("client_entry_id").orEmpty(),
                    route,
                )
                route
            }
            mainHandler.post {
                val payload = JSONObject().put("requestId", requestId)
                result.onSuccess {
                    payload.put("route", it)
                    loadTimeline()
                    val settings = JournalSettings.load(this)
                    if (
                        settings.isConfigured &&
                        backendOnline != false &&
                        !entryId.startsWith("local-")
                    ) {
                        ioExecutor.execute {
                            val existing = findLocalTimelineEntry(entryId)
                            val bytes = runCatching {
                                contentResolver.openInputStream(uri)?.use {
                                    it.readBytes()
                                }
                            }.getOrNull()
                            if (bytes != null) {
                                runCatching {
                                    JournalApiClient(settings).importRouteBytes(
                                        entryId,
                                        bytes,
                                        name,
                                    )
                                }
                            }
                        }
                    }
                }.onFailure {
                    payload.put(
                        "error",
                        it.message ?: "Route import failed.",
                    )
                }
                emit("onEntryRouteImported", payload)
            }
        }
    }

    private fun openJournalPlaceInAmap(
        placeJson: String,
        mode: String,
    ) {
        val place = runCatching { JSONObject(placeJson) }.getOrNull() ?: return
        val lat = place.optDouble("lat")
        val lon = place.optDouble("lon")
        if (lat.isNaN() || lon.isNaN()) {
            toast("This place has no coordinates.")
            return
        }
        val label = place.optString(
            "label",
            place.optString("place_name", "Journal place"),
        )
        val gcj = wgs84ToGcj02(lat, lon)
        val uri = if (mode == "route") {
            Uri.parse("androidamap://route")
                .buildUpon()
                .appendQueryParameter("sourceApplication", "xiaoying-journal")
                .appendQueryParameter("dlat", gcj.first.toString())
                .appendQueryParameter("dlon", gcj.second.toString())
                .appendQueryParameter("dname", label)
                .appendQueryParameter("dev", "0")
                .appendQueryParameter("m", "0")
                .appendQueryParameter("t", "0")
                .build()
        } else {
            Uri.parse("androidamap://viewMap")
                .buildUpon()
                .appendQueryParameter("sourceApplication", "xiaoying-journal")
                .appendQueryParameter("poiname", label)
                .appendQueryParameter("lat", gcj.first.toString())
                .appendQueryParameter("lon", gcj.second.toString())
                .appendQueryParameter("dev", "0")
                .build()
        }
        runCatching {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .setPackage("com.autonavi.minimap")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            toast("Amap is not available on this phone.")
        }
    }

    private fun openJournalRouteInAmap(routeJson: String) {
        val route = runCatching { JSONObject(routeJson) }.getOrNull() ?: return
        val points = route.optJSONArray("points")
            ?: route.optJSONArray("preview_points")
            ?: return
        val first = points.optJSONObject(0) ?: return
        val lat = first.optDouble("lat")
        val lon = first.optDouble("lon")
        if (lat.isNaN() || lon.isNaN()) {
            toast("This route has no coordinates.")
            return
        }
        val gcj = if (JournalRouteCoordinates.isGcj02(route)) {
            lat to lon
        } else {
            wgs84ToGcj02(lat, lon)
        }
        val label = route.optString("source_ref", "Zontes route")
        val uri = Uri.parse("androidamap://viewMap")
            .buildUpon()
            .appendQueryParameter("sourceApplication", "xiaoying-journal")
            .appendQueryParameter("poiname", label)
            .appendQueryParameter("lat", gcj.first.toString())
            .appendQueryParameter("lon", gcj.second.toString())
            .appendQueryParameter("dev", "0")
            .build()
        runCatching {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .setPackage("com.autonavi.minimap")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            toast("Amap is not available on this phone.")
        }
    }

    private fun wgs84ToGcj02(lat: Double, lon: Double): Pair<Double, Double> {
        if (
            lon < 72.004 || lon > 137.8347 ||
            lat < 0.8293 || lat > 55.8271
        ) {
            return lat to lon
        }
        val dLatValue = transformLat(lon - 105.0, lat - 35.0)
        val dLonValue = transformLon(lon - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * Math.PI
        var magic = Math.sin(radLat)
        magic = 1 - 0.00669342162296594323 * magic * magic
        val sqrtMagic = Math.sqrt(magic)
        val dLat = dLatValue * 180.0 /
            ((6335552.717000426 / (magic * sqrtMagic)) * Math.PI)
        val dLon = dLonValue * 180.0 /
            ((6378245.0 / sqrtMagic * Math.cos(radLat)) * Math.PI)
        return (lat + dLat) to (lon + dLon)
    }

    private fun transformLat(lon: Double, lat: Double): Double {
        var value = -100.0 + 2.0 * lon + 3.0 * lat +
            0.2 * lat * lat + 0.1 * lon * lat +
            0.2 * Math.sqrt(Math.abs(lon))
        value += (
            20.0 * Math.sin(6.0 * lon * Math.PI) +
                20.0 * Math.sin(2.0 * lon * Math.PI)
            ) * 2.0 / 3.0
        value += (
            20.0 * Math.sin(lat * Math.PI) +
                40.0 * Math.sin(lat / 3.0 * Math.PI)
            ) * 2.0 / 3.0
        value += (
            160.0 * Math.sin(lat / 12.0 * Math.PI) +
                320.0 * Math.sin(lat * Math.PI / 30.0)
            ) * 2.0 / 3.0
        return value
    }

    private fun transformLon(lon: Double, lat: Double): Double {
        var value = 300.0 + lon + 2.0 * lat +
            0.1 * lon * lon + 0.1 * lon * lat +
            0.1 * Math.sqrt(Math.abs(lon))
        value += (
            20.0 * Math.sin(6.0 * lon * Math.PI) +
                20.0 * Math.sin(2.0 * lon * Math.PI)
            ) * 2.0 / 3.0
        value += (
            20.0 * Math.sin(lon * Math.PI) +
                40.0 * Math.sin(lon / 3.0 * Math.PI)
            ) * 2.0 / 3.0
        value += (
            150.0 * Math.sin(lon / 12.0 * Math.PI) +
                300.0 * Math.sin(lon / 30.0 * Math.PI)
            ) * 2.0 / 3.0
        return value
    }

    private fun counselJournal(messagesJson: String, cloud: Boolean) {
        val messages = runCatching { JSONArray(messagesJson) }
            .getOrElse { JSONArray() }
        ioExecutor.execute {
            val settings = JournalSettings.load(this)
            val result = if (settings.isConfigured && backendOnline != false) {
                runCatching {
                    JournalApiClient(settings).journalCounsel(
                        messages,
                        cloud,
                    )
                }.getOrElse {
                    JournalLocalMemory.counsel(messages)
                }
            } else {
                JournalLocalMemory.counsel(messages)
            }
            emit("onCounselReply", result)
        }
    }

    private fun listJournalTasks(requestId: String) {
        ioExecutor.execute {
            val timeline = localTimelinePayload()
            val payload = JSONObject().put("requestId", requestId)
            payload.put("items", manualTaskStore.tasks(timeline))
            emit("onJournalTasks", payload)
        }
    }

    private fun setJournalTaskDone(taskKey: String, done: Boolean) {
        ioExecutor.execute {
            if (taskKey.startsWith("manual:")) {
                manualTaskStore.setDone(
                    taskKey.removePrefix("manual:"),
                    done,
                )
            } else {
                manualTaskStore.setDoneByKey(taskKey, done)
            }
            emit(
                "onJournalTaskUpdated",
                JSONObject()
                    .put("key", taskKey)
                    .put("done", done),
            )
        }
    }

    private fun createJournalTask(
        title: String,
        dueAt: String,
        sourceRunId: String,
    ) {
        ioExecutor.execute {
            runCatching {
                manualTaskStore.addStandaloneTask(
                    title,
                    dueAt,
                    sourceRunId,
                )
            }.onSuccess { task ->
                mainHandler.post {
                    emit(
                        "onJournalTaskCreated",
                        JSONObject()
                            .put("task", task)
                            .put("error", ""),
                    )
                    if (dueAt.isNotBlank()) {
                        scheduleActionReminder(title, dueAt)
                    }
                }
            }.onFailure { error ->
                mainHandler.post {
                    emit(
                        "onJournalTaskCreated",
                        JSONObject().put(
                            "error",
                            error.message ?: "Could not create task.",
                        ),
                    )
                }
            }
        }
    }

    private fun deleteJournalTask(taskKey: String) {
        ioExecutor.execute {
            manualTaskStore.removeByKey(taskKey)
            mainHandler.post {
                emit(
                    "onJournalTaskUpdated",
                    JSONObject()
                        .put("key", taskKey)
                        .put("deleted", true),
                )
            }
        }
    }

    private fun setJournalEntryTask(entryId: String, marked: Boolean) {
        ioExecutor.execute {
            manualTaskStore.setMarked(entryId, marked)
            mainHandler.post {
                emit(
                    "onJournalTaskMarked",
                    JSONObject()
                        .put("entryId", entryId)
                        .put("marked", marked),
                )
                loadTimeline()
            }
        }
    }

    private fun scheduleActionReminder(title: String, dueAt: String) {
        val triggerAt = runCatching {
            OffsetDateTime.parse(dueAt).toInstant().toEpochMilli()
        }.recoverCatching {
            LocalDate.parse(dueAt)
                .atTime(9, 0)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
        if (triggerAt == null || triggerAt <= System.currentTimeMillis()) {
            toast("This item has no future reminder time.")
            return
        }
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATIONS,
            )
        }
        setTextReminder(
            text = title,
            triggerAtMillis = triggerAt,
        )
    }

    private fun cancelActionReminder(title: String, dueAt: String) {
        val triggerAt = runCatching {
            OffsetDateTime.parse(dueAt).toInstant().toEpochMilli()
        }.recoverCatching {
            LocalDate.parse(dueAt)
                .atTime(9, 0)
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli()
        }.getOrNull() ?: return
        val requestCode = (triggerAt xor title.hashCode().toLong()).toInt()
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            this,
            requestCode,
            Intent(this, JournalReminderReceiver::class.java)
                .putExtra(JournalReminderReceiver.EXTRA_TEXT, title),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            alarm.cancel(pending)
            pending.cancel()
        }
    }

    private fun transcribeJournalAudio(
        attachmentId: String,
        localPath: String,
    ) {
        val settings = JournalSettings.load(this)
        emitCommand("transcribing")
        ioExecutor.execute {
            val localFile = localAudioFile(localPath)
                ?: audioCacheFile(attachmentId)
            if (localFile != null) {
                val local = runCatching {
                    JournalOfflineTranscriber.transcribeDetailed(
                        applicationContext,
                        localFile,
                    )
                }
                local.getOrNull()?.takeIf {
                    it.text.isNotBlank()
                }?.let { transcription ->
                    val text = transcription.text
                    val original = saveOriginalVoiceTranscript(
                        file = localFile,
                        text = text,
                        engine = "vosk",
                        segments = transcription.segments,
                    )
                    emit(
                        "onAudioTranscript",
                        JSONObject()
                            .put("text", text)
                            .put("attachmentId", attachmentId)
                            .put("original", true)
                            .put("offline", true),
                    )
                    if (original != null) {
                        emit(
                            "onOriginalTranscript",
                            originalTranscriptJson(original)
                                .put("attachmentId", attachmentId)
                                .put(
                                    "localPath",
                                    localFile.absolutePath,
                                ),
                        )
                    }
                    return@execute
                }
            }
            if (!settings.isConfigured || backendOnline == false) {
                emit(
                    "onError",
                    JSONObject().put(
                        "message",
                        "On-device transcription could not read this recording. The audio is still saved.",
                    )
                )
                return@execute
            }
            runCatching {
                val client = JournalApiClient(settings)
                val file = localFile
                    ?: cacheRemoteAudio(client, attachmentId)
                file to client.transcribe(file)
            }.onSuccess { (file, text) ->
                val original = saveOriginalVoiceTranscript(
                    file = file,
                    text = text,
                    engine = "journal-backend",
                )
                emit(
                    "onAudioTranscript",
                    JSONObject()
                        .put("text", text)
                        .put("attachmentId", attachmentId)
                        .put("original", true)
                        .put("offline", false),
                )
                if (original != null) {
                    emit(
                        "onOriginalTranscript",
                        originalTranscriptJson(original)
                            .put("attachmentId", attachmentId)
                            .put("localPath", file.absolutePath),
                    )
                }
            }.onFailure {
                emit(
                    "onError",
                    JSONObject().put(
                        "message",
                        "Voice transcription failed: ${it.message.orEmpty()}",
                    ),
                )
            }
        }
    }

    private fun refineJournalAudio(
        attachmentId: String,
        localPath: String,
    ) {
        emitCommand("transcribing")
        ioExecutor.execute {
            runCatching {
                val file = localAudioFile(localPath)
                    ?: audioCacheFile(attachmentId)
                    ?: run {
                        val settings = JournalSettings.load(this)
                        require(settings.isConfigured) {
                            "This voice note is not cached on the phone yet."
                        }
                        cacheRemoteAudio(
                            JournalApiClient(settings),
                            attachmentId,
                        )
                    }
                JournalSenseVoiceTranscriber.transcribeDetailed(
                    applicationContext,
                    file,
                )
            }.onSuccess { transcription ->
                emit(
                    "onAudioTranscript",
                    JSONObject()
                        .put("text", transcription.text)
                        .put("attachmentId", attachmentId)
                        .put("refined", true)
                        .put("offline", true)
                        .put(
                            "segments",
                            voiceSegmentsJson(
                                transcription.segments,
                            ),
                        ),
                )
            }.onFailure { error ->
                emit(
                    "onError",
                    JSONObject().put(
                        "message",
                        error.message
                            ?: "SenseVoice refinement failed.",
                    ),
                )
            }
        }
    }

    private fun finishVoiceMessage() {
        val file = stopRecordingIfNeeded(deliver = false)
        if (file == null) {
            toast("The recording is too short.")
            emitCommand("recording-too-short")
            return
        }
        val voice = synchronized(draftLock) {
            draftFiles.firstOrNull {
                it.mimeType.startsWith("audio/") && it.path == file.absolutePath
            }
        } ?: return
        outbox.enqueue("voice", "", emptyList(), listOf(voice))
        scheduleSafetyBackup()
        synchronized(draftLock) { draftFiles.remove(voice) }
        emit("onDraft", draftPayload(""))
        toast("Voice note saved")
        JournalSyncJobService.schedule(this)
        deliverState()
        loadTimeline()
    }

    private fun finishCommandDictation() {
        commandDictation = false
        val file = stopRecordingIfNeeded(
            deliver = false,
            addToDraft = false,
        )
        emitCommand("command-dictation-stopped")
        if (file == null) {
            emit(
                "onJournalCommandTranscript",
                JSONObject().put("error", "Hold a little longer and try again."),
            )
            return
        }
        emitCommand("command-dictation-transcribing")
        val generation = ++commandTranscriptionGeneration
        commandTranscriptionFile = file
        val settings = JournalSettings.load(this)
        ioExecutor.execute {
            try {
                if (generation != commandTranscriptionGeneration) {
                    return@execute
                }
                val local = runCatching {
                    JournalOfflineTranscriber.transcribe(
                        applicationContext,
                        file,
                        shouldCancel = {
                            generation != commandTranscriptionGeneration
                        },
                    )
                }.getOrNull()?.takeIf { it.isNotBlank() }
                if (generation != commandTranscriptionGeneration) {
                    return@execute
                }
                val text = local ?: if (
                    settings.isConfigured &&
                    backendOnline != false
                ) {
                    runCatching {
                        JournalApiClient(settings).transcribe(file)
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                if (generation != commandTranscriptionGeneration) {
                    return@execute
                }
                if (text == null) {
                    emit(
                        "onJournalCommandTranscript",
                        JSONObject().put(
                            "error",
                            "Voice command transcription failed.",
                        ),
                    )
                } else {
                    emit(
                        "onJournalCommandTranscript",
                        JSONObject().put("text", text),
                    )
                }
            } finally {
                file.delete()
                if (generation == commandTranscriptionGeneration) {
                    commandTranscriptionFile = null
                }
            }
        }
    }

    private fun cancelCommandTranscription() {
        commandTranscriptionGeneration += 1
        val file = commandTranscriptionFile
        commandTranscriptionFile = null
        file?.delete()
        emitCommand("command-dictation-transcription-cancelled")
    }

    private fun cancelCommandDictation() {
        commandDictation = false
        val file = stopRecordingIfNeeded(
            deliver = false,
            addToDraft = false,
        )
        file?.delete()
        emitCommand("command-dictation-stopped")
    }

    private fun cancelVoiceMessage() {
        val file = stopRecordingIfNeeded(deliver = false)
        synchronized(draftLock) {
            draftFiles.removeAll { it.mimeType.startsWith("audio/") }
        }
        file?.delete()
        emit("onDraft", draftPayload(""))
        emitCommand("recording-stopped")
    }

    private fun finishYingVoice() {
        yingVoiceActive = false
        val file = stopRecordingIfNeeded(
            deliver = false,
            addToDraft = false,
        )
        if (file == null) {
            emit(
                "onYingVoiceTranscript",
                JSONObject().put(
                    "error",
                    "Hold a little longer and try again.",
                ),
            )
            return
        }
        emit(
            "onYingVoiceTranscript",
            JSONObject().put("status", "transcribing"),
        )
        yingExecutor.execute {
            val result = runCatching {
                JournalOfflineTranscriber.transcribe(
                    applicationContext,
                    file,
                )
            }
            mainHandler.post {
                result.fold(
                    onSuccess = { text ->
                        emit(
                            "onYingVoiceTranscript",
                            JSONObject().put("text", text),
                        )
                    },
                    onFailure = {
                        emit(
                            "onYingVoiceTranscript",
                            JSONObject().put(
                                "error",
                                it.message
                                    ?.take(240)
                                    ?: "Voice transcription failed.",
                            ),
                        )
                    },
                )
            }
            file.delete()
        }
    }

    private fun cancelYingVoice() {
        yingVoiceActive = false
        val file = stopRecordingIfNeeded(
            deliver = false,
            addToDraft = false,
        )
        file?.delete()
        emit(
            "onYingVoiceTranscript",
            JSONObject().put("cancelled", true),
        )
    }

    private fun speakYingBackupReply(
        text: String,
        allowCloud: Boolean = true,
    ) {
        val script = text.trim().takeIf(String::isNotBlank) ?: return
        stopYingBackupSpeech(emitStopped = false)
        val generation = yingBackupTtsGeneration
        yingBackupFallbackScript = script
        val qwen = if (allowCloud) {
            runCatching {
                preferredYingVoiceQwen(JournalSettings.load(this))?.apiKey
            }.getOrNull()
        } else {
            null
        }
        if (qwen.isNullOrBlank()) {
            speakYingBackupReplyLocal(script)
            return
        }
        val client = YingQwenBackupTtsClient(apiKey = qwen)
        yingBackupQwenTts = client
        emitYingVoiceEvent(
            JSONObject()
                .put("type", "backup_speech_preparing")
                .put("engine", "qwen-tts")
                .put("voice", YingQwenBackupTtsClient.DEFAULT_VOICE),
        )
        ioExecutor.execute {
            client.synthesize(script) { result ->
                mainHandler.post {
                    if (generation != yingBackupTtsGeneration) return@post
                    if (yingBackupQwenTts === client) {
                        yingBackupQwenTts = null
                    }
                    result.fold(
                        onSuccess = { audio ->
                            playYingBackupQwenAudio(audio, generation)
                        },
                        onFailure = {
                            emitYingVoiceEvent(
                                JSONObject()
                                    .put("type", "backup_speech_fallback")
                                    .put("engine", "device-tts"),
                            )
                            speakYingBackupReplyLocal(script)
                        },
                    )
                }
            }
        }
    }

    private fun playYingBackupQwenAudio(
        audio: YingQwenBackupTtsClient.Audio,
        generation: Long,
    ) {
        if (generation != yingBackupTtsGeneration) return
        releaseYingBackupQwenAudio()
        val extension = when {
            "mpeg" in audio.contentType || "mp3" in audio.contentType -> "mp3"
            "ogg" in audio.contentType -> "ogg"
            else -> "wav"
        }
        val folder = File(cacheDir, "ying-backup-tts").apply {
            mkdirs()
        }
        val file = File(
            folder,
            "ying-backup-${System.nanoTime()}.$extension",
        )
        runCatching {
            file.writeBytes(audio.bytes)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(
                            AudioAttributes.CONTENT_TYPE_SPEECH,
                        )
                        .build(),
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { ready ->
                    if (generation != yingBackupTtsGeneration) {
                        releaseYingBackupQwenAudio()
                        return@setOnPreparedListener
                    }
                    ready.start()
                    emitYingVoiceEvent(
                        JSONObject()
                            .put("type", "backup_speaking")
                            .put("engine", "qwen-tts")
                            .put(
                                "voice",
                                YingQwenBackupTtsClient.DEFAULT_VOICE,
                            ),
                    )
                }
                setOnCompletionListener {
                    releaseYingBackupQwenAudio()
                    if (generation == yingBackupTtsGeneration) {
                        emitYingVoiceEvent(
                            JSONObject()
                                .put("type", "backup_reply_done")
                                .put("engine", "qwen-tts"),
                        )
                    }
                }
                setOnErrorListener { _, _, _ ->
                    releaseYingBackupQwenAudio()
                    if (generation == yingBackupTtsGeneration) {
                        emitYingVoiceEvent(
                            JSONObject()
                                .put("type", "backup_speech_fallback")
                                .put("engine", "device-tts"),
                        )
                        speakYingBackupReplyLocal(
                            yingBackupFallbackScript,
                        )
                    }
                    true
                }
                prepareAsync()
            }
            yingBackupQwenPlayer = player
            yingBackupQwenFile = file
        }.onFailure {
            file.delete()
            emitYingVoiceEvent(
                JSONObject()
                    .put("type", "backup_speech_fallback")
                    .put("engine", "device-tts"),
            )
            speakYingBackupReplyLocal(yingBackupFallbackScript)
        }
    }

    private fun releaseYingBackupQwenAudio() {
        runCatching { yingBackupQwenPlayer?.release() }
        yingBackupQwenPlayer = null
        yingBackupQwenFile?.delete()
        yingBackupQwenFile = null
    }

    private fun speakYingBackupReplyLocal(text: String) {
        val script = text.trim().takeIf(String::isNotBlank) ?: return
        mainHandler.post {
            if (yingBackupSpeech == null) {
                pendingYingBackupSpeech = script
                yingBackupSpeechReady = false
                emitYingVoiceEvent(
                    JSONObject().put("type", "backup_speech_preparing"),
                )
                val engine = TextToSpeech(this) { status ->
                    mainHandler.post {
                        if (status != TextToSpeech.SUCCESS) {
                            yingBackupSpeechReady = false
                            pendingYingBackupSpeech = ""
                            emitYingVoiceEvent(
                                JSONObject()
                                    .put("type", "backup_speech_error")
                                    .put(
                                        "message",
                                        "The device speech service is unavailable.",
                                    ),
                            )
                            return@post
                        }
                        val pending = pendingYingBackupSpeech
                        val language = yingBackupSpeech?.setLanguage(
                            yingBackupLocale(pending),
                        ) ?: TextToSpeech.LANG_NOT_SUPPORTED
                        if (
                            language == TextToSpeech.LANG_MISSING_DATA ||
                            language == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            yingBackupSpeechReady = false
                            pendingYingBackupSpeech = ""
                            emitYingVoiceEvent(
                                JSONObject()
                                    .put("type", "backup_speech_error")
                                    .put(
                                        "message",
                                        "A device voice for this language is not installed.",
                                    ),
                            )
                            return@post
                        }
                        yingBackupSpeech?.setSpeechRate(0.98f)
                        yingBackupSpeech?.setPitch(1.0f)
                        yingBackupSpeechReady = true
                        if (pending.isNotBlank()) {
                            pendingYingBackupSpeech = ""
                            speakYingBackupNow(pending)
                        }
                    }
                }
                engine.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            if (utteranceId == activeYingBackupUtteranceId) {
                                mainHandler.post {
                                    emitYingVoiceEvent(
                                        JSONObject()
                                            .put("type", "backup_speaking"),
                                    )
                                }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == activeYingBackupUtteranceId) {
                                activeYingBackupUtteranceId = ""
                                mainHandler.post {
                                    emitYingVoiceEvent(
                                        JSONObject()
                                            .put("type", "backup_reply_done"),
                                    )
                                }
                            }
                        }

                        override fun onError(
                            utteranceId: String?,
                            errorCode: Int,
                        ) {
                            if (utteranceId == activeYingBackupUtteranceId) {
                                activeYingBackupUtteranceId = ""
                                mainHandler.post {
                                    emitYingVoiceEvent(
                                        JSONObject()
                                            .put("type", "backup_speech_error")
                                            .put(
                                                "message",
                                                "The backup reply could not be spoken.",
                                            ),
                                    )
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == activeYingBackupUtteranceId) {
                                activeYingBackupUtteranceId = ""
                                mainHandler.post {
                                    emitYingVoiceEvent(
                                        JSONObject()
                                            .put("type", "backup_speech_error")
                                            .put(
                                                "message",
                                                "The backup reply could not be spoken.",
                                            ),
                                    )
                                }
                            }
                        }
                    },
                )
                yingBackupSpeech = engine
                return@post
            }
            if (!yingBackupSpeechReady) {
                pendingYingBackupSpeech = script
            } else {
                speakYingBackupNow(script)
            }
        }
    }

    private fun speakYingBackupNow(script: String) {
        val engine = yingBackupSpeech ?: return
        val locale = yingBackupLocale(script)
        val language = engine.setLanguage(locale)
        if (
            language == TextToSpeech.LANG_MISSING_DATA ||
            language == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            activeYingBackupUtteranceId = ""
            emitYingVoiceEvent(
                JSONObject()
                    .put("type", "backup_speech_error")
                    .put(
                        "message",
                        "A device voice for this language is not installed.",
                    ),
            )
            return
        }
        activeYingBackupUtteranceId =
            "ying-backup-${System.nanoTime()}"
        val result = engine.speak(
            script,
            TextToSpeech.QUEUE_FLUSH,
            null,
            activeYingBackupUtteranceId,
        )
        if (result == TextToSpeech.ERROR) {
            activeYingBackupUtteranceId = ""
            emitYingVoiceEvent(
                JSONObject()
                    .put("type", "backup_speech_error")
                    .put(
                        "message",
                        "The backup reply could not be spoken.",
                    ),
            )
        }
    }

    private fun yingBackupLocale(script: String): Locale =
        if (Regex("[\\u3400-\\u9fff]").containsMatchIn(script)) {
            Locale.SIMPLIFIED_CHINESE
        } else {
            Locale.ENGLISH
        }

    private fun stopYingBackupSpeech(emitStopped: Boolean = true) {
        yingBackupTtsGeneration += 1
        yingBackupQwenTts?.cancel()
        yingBackupQwenTts = null
        releaseYingBackupQwenAudio()
        yingBackupFallbackScript = ""
        pendingYingBackupSpeech = ""
        activeYingBackupUtteranceId = ""
        runCatching { yingBackupSpeech?.stop() }
        if (emitStopped) {
            emitYingVoiceEvent(
                JSONObject().put("type", "backup_speech_stopped"),
            )
        }
    }

    private fun preferredYingVoiceQwen(
        settings: JournalSettings,
    ): JournalModelConnection? =
        settings.modelProfiles
            .filter {
                it.profile.enabled &&
                    it.profile.provider == JournalModelProvider.QWEN &&
                    it.apiKey.isNotBlank()
            }
            .sortedWith(
                compareBy<JournalModelConnection> {
                    if (it.profile.presetId == "qwen") 0 else 1
                }.thenBy { it.profile.priority },
            )
            .firstOrNull()

    private fun yingVoiceWeatherCacheKey(
        settings: JournalSettings,
    ): String = listOf(
        settings.weatherLatitude,
        settings.weatherLongitude,
        settings.weatherLocationName,
    ).joinToString("|")

    private fun yingVoiceCachedWeatherForecast(
        key: String,
    ): JournalWeatherForecast? {
        val forecast = yingVoiceWeatherCache ?: return null
        val age = SystemClock.elapsedRealtime() -
            yingVoiceWeatherCacheAt
        if (
            key != yingVoiceWeatherCacheKey ||
            age < 0 ||
            age > YING_VOICE_WEATHER_CACHE_MS
        ) {
            return null
        }
        return forecast
    }

    private fun yingVoiceBudgetPrefs() =
        getSharedPreferences("journal-ying-voice-budget", MODE_PRIVATE)

    private fun loadYingVoiceBudget(): YingVoiceDailyBudget {
        val prefs = yingVoiceBudgetPrefs()
        return YingVoiceDailyBudget(
            dayKey = prefs.getString("day_key", "").orEmpty(),
            usedMs = prefs.getLong("used_ms", 0L).coerceAtLeast(0L),
        )
    }

    private fun saveYingVoiceBudget(budget: YingVoiceDailyBudget) {
        yingVoiceBudgetPrefs().edit()
            .putString("day_key", budget.dayKey)
            .putLong("used_ms", budget.usedMs.coerceAtLeast(0L))
            .apply()
    }

    private fun yingVoiceDayKey(): String =
        LocalDate.now(ZoneId.of("Asia/Shanghai")).toString()

    private fun yingVoiceRecentConversationContext(
        sessionId: String,
    ): String {
        if (sessionId.isBlank()) return ""
        val summary = yingSessionStore.conversationSummary(sessionId)
            .trim()
            .take(600)
        val messages = yingSessionStore.recentConversation(
            sessionId,
            YingConversationRollup.RECENT_TURNS,
        )
        val lines = mutableListOf<String>()
        var used = 0
        for (index in messages.length() - 1 downTo 0) {
                val item = messages.optJSONObject(index) ?: continue
                val role = if (item.optString("role") == "user") {
                    "用户"
                } else {
                    "Ying"
                }
                val content = item.optString("content")
                    .replace('\n', ' ')
                    .trim()
                    .take(260)
                if (content.isBlank()) continue
                val line = "$role：$content"
                if (used + line.length > 1_150) break
                lines += line
                used += line.length + 1
        }
        lines.reverse()
        val sections = buildList {
            if (summary.isNotBlank()) add(summary)
            if (lines.isNotEmpty()) {
                add(
                    "最近对话（用于保持上下文和指代）：\n" +
                        lines.joinToString("\n"),
                )
            }
        }
        return sections.joinToString("\n\n").take(1_800)
    }

    private fun beginYingVoiceStoredRun(request: String) {
        val clean = request.trim()
        if (clean.isBlank()) return
        if (yingVoicePendingRunId.isNotBlank()) {
            finishYingVoiceStoredRun(
                status = "completed",
                assistantText = "",
                interrupted = true,
            )
        }
        if (yingVoiceStoredSessionId.isBlank()) {
            yingVoiceStoredSessionId = yingSessionStore.openSession(
                requestedSessionId = "",
                title = "Ying voice",
                entryId = "",
            )
        }
        val context = JSONObject()
            .put("surface", yingVoiceStoredSurface)
            .put("source", "voice")
            .put("provider", "qwen-audio-realtime")
        val runId = yingSessionStore.startRun(
            yingVoiceStoredSessionId,
            clean,
            context.toString(),
        )
        yingSessionStore.updateRunProgress(
            runId,
            "qwen-audio-realtime",
            1,
        )
        yingVoicePendingRunId = runId
    }

    private fun finishYingVoiceStoredRun(
        status: String,
        assistantText: String,
        interrupted: Boolean = false,
    ) {
        val runId = yingVoicePendingRunId
        if (runId.isBlank()) return
        val result = JSONObject()
            .put("message", assistantText.trim())
            .put("provider", "qwen-audio-realtime")
            .put("voice", true)
            .put("interrupted", interrupted)
        runCatching {
            yingSessionStore.finishRun(
                runId,
                status,
                result.toString(),
            )
        }
        yingVoicePendingRunId = ""
    }

    private fun startYingVoiceSession(
        surface: String,
        context: String,
        allowCloud: Boolean,
        conversationId: String,
        noteAiAllowed: Boolean,
    ) {
        if (yingVoiceSessionActive) return
        if (recording || yingVoiceActive) {
            emitYingVoiceError(
                code = "microphone_busy",
                message = "The microphone is already in use.",
                retryable = true,
            )
            return
        }
        val settings = JournalSettings.load(this)
        val transportConfigured =
            preferredYingVoiceQwen(settings) != null
        if (
            !YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = allowCloud,
                serverConfigured = transportConfigured,
                globalAiEnabled = settings.aiEnabled,
                cloudConsent = settings.yingCloudConsent,
                noteAiAllowed = noteAiAllowed,
            )
        ) {
            when {
                !noteAiAllowed -> emitYingVoiceError(
                    code = "note_private",
                    message = "Voice is unavailable for this private note.",
                    retryable = true,
                )
                !allowCloud ||
                    !settings.aiEnabled ||
                    !settings.yingCloudConsent -> emitYingVoiceError(
                        code = "cloud_disabled",
                        message = "Cloud voice is off for this note.",
                        retryable = true,
                    )
                else -> emitYingVoiceError(
                    code = "server_unconfigured",
                    message = "Configure a Qwen API key before using Ying voice.",
                    retryable = true,
                )
            }
            return
        }
        if (
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingYingVoiceStart = PendingYingVoiceStart(
                surface = surface,
                context = context,
                allowCloud = allowCloud,
                conversationId = conversationId,
                noteAiAllowed = noteAiAllowed,
            )
            requestPermissions(
                arrayOf(android.Manifest.permission.RECORD_AUDIO),
                REQUEST_AUDIO_PERMISSION,
            )
            return
        }
        startYingVoiceSessionInternal(
            surface,
            context,
            allowCloud,
            conversationId,
            noteAiAllowed,
        )
    }

    private fun startYingVoiceSessionInternal(
        surface: String,
        context: String,
        allowCloud: Boolean,
        conversationId: String,
        noteAiAllowed: Boolean,
    ) {
        val settings = JournalSettings.load(this)
        val qwenConnection = preferredYingVoiceQwen(settings)
        val transportConfigured =
            qwenConnection != null
        if (
            !YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = allowCloud,
                serverConfigured = transportConfigured,
                globalAiEnabled = settings.aiEnabled,
                cloudConsent = settings.yingCloudConsent,
                noteAiAllowed = noteAiAllowed,
            )
        ) {
            emitYingVoiceError(
                code = if (!noteAiAllowed) {
                    "note_private"
                } else {
                    if (!transportConfigured) {
                        "server_unconfigured"
                    } else {
                        "cloud_disabled"
                    }
                },
                message = if (!noteAiAllowed) {
                    "Voice is unavailable for this private note."
                } else {
                    if (!transportConfigured) {
                        "Configure a Qwen API key before using Ying voice."
                    } else {
                        "Cloud voice is off for this note."
                    }
                },
                retryable = true,
            )
            return
        }
        val activeQwen = qwenConnection ?: return
        val cleanSurface = surface.trim().takeIf { it == "post" } ?: "global"
        val cleanContext = context.trim().take(2_000)
        val cleanConversation = conversationId.trim().ifBlank {
            UUID.randomUUID().toString()
        }
        yingVoiceStoredSessionId = yingSessionStore.openSession(
            requestedSessionId = cleanConversation,
            title = "Ying voice",
            entryId = "",
        )
        yingVoiceStoredSurface = cleanSurface
        yingVoiceDirectQwenActive = true
        yingVoicePendingRunId = ""
        val today = yingVoiceDayKey()
        val budget = loadYingVoiceBudget().rollover(today)
        if (!budget.allowsStart(YING_VOICE_DAILY_LIMIT_MS)) {
            emitYingVoiceError(
                code = "quota_exhausted",
                message = "Daily Ying voice time is used up.",
                retryable = false,
            )
            return
        }
        saveYingVoiceBudget(budget)
        val generation = yingVoiceSessionController.beginSession()
        yingVoiceSessionGeneration = generation
        yingVoiceSessionActive = true
        yingVoiceAecAvailable = false
        yingVoiceAssistantSpeaking.set(false)
        yingVoiceInterruptInFlight.set(false)
        yingVoiceAudioStarted.set(false)
        yingVoicePlaybackActive.set(false)
        yingVoiceStartedAtElapsed = SystemClock.elapsedRealtime()
        yingVoiceLastActivityAt = yingVoiceStartedAtElapsed
        mainHandler.removeCallbacks(yingVoiceIdleRunnable)
        mainHandler.removeCallbacks(yingVoiceMaxSessionRunnable)
        mainHandler.postDelayed(
            yingVoiceIdleRunnable,
            YING_VOICE_IDLE_TIMEOUT_MS,
        )
        mainHandler.postDelayed(
            yingVoiceMaxSessionRunnable,
            YING_VOICE_MAX_SESSION_MS,
        )
        synchronized(yingVoiceBargeInLock) {
            yingVoiceBargeInDetector.reset()
        }
        val weatherKey = yingVoiceWeatherCacheKey(settings)
        val cachedForecast = yingVoiceCachedWeatherForecast(weatherKey)
        val initialWeatherContext = cachedForecast?.voiceContext().orEmpty()
        fun launchTransport(weatherContext: String) {
            fun currentTransportContext(): String {
                val recent = yingVoiceRecentConversationContext(
                    yingVoiceStoredSessionId,
                )
                val memoryQuery = if (cleanSurface == "post") {
                    ""
                } else {
                    recent.takeLast(900)
                }
                val longTerm = runCatching {
                    YingVoiceContext.formatLongTerm(
                        yingPersonalContextStore.contextFor(
                            memoryQuery,
                            emptySet(),
                        ),
                    )
                }.getOrDefault("")
                return YingVoiceContext.assembleTransport(
                    recent = recent,
                    current = cleanContext,
                    longTerm = longTerm,
                    weather = weatherContext,
                )
            }
            var refreshContextOnReady = false
            val transportListener = object : YingVoiceClient.Listener {
                override fun onOpen() {
                    mainHandler.post {
                        if (
                            generation != yingVoiceSessionGeneration ||
                            !yingVoiceSessionActive
                        ) {
                            return@post
                        }
                        val connected =
                            this@JournalMainActivity.yingVoiceSessionClient
                        if (connected == null) {
                            failYingVoiceSession(
                                code = "connection_failed",
                                message = "Ying voice could not start.",
                                retryable = true,
                                generation = generation,
                            )
                            return@post
                        }
                        ioExecutor.execute {
                            val context = runCatching {
                                currentTransportContext()
                            }.getOrDefault("")
                            mainHandler.post {
                                if (
                                    generation !=
                                    yingVoiceSessionGeneration ||
                                    !yingVoiceSessionActive ||
                                    yingVoiceSessionClient !== connected
                                ) {
                                    return@post
                                }
                                if (
                                    !connected.sendStart(
                                        conversationId = cleanConversation,
                                        surface = cleanSurface,
                                        context = context,
                                        allowCloud = allowCloud,
                                    )
                                ) {
                                    failYingVoiceSession(
                                        code = "connection_failed",
                                        message = "Ying voice could not start.",
                                        retryable = true,
                                        generation = generation,
                                    )
                                }
                            }
                        }
                    }
                }

                override fun onEvent(event: YingVoiceEvent) {
                    if (event is YingVoiceEvent.Reconnecting) {
                        refreshContextOnReady = true
                    } else if (
                        event is YingVoiceEvent.Ready &&
                        refreshContextOnReady
                    ) {
                        refreshContextOnReady = false
                        val connected =
                            this@JournalMainActivity.yingVoiceSessionClient
                        if (
                            connected != null &&
                            yingVoiceDirectQwenActive
                        ) {
                            ioExecutor.execute {
                                val context = runCatching {
                                    currentTransportContext()
                                }.getOrDefault("")
                                mainHandler.post {
                                    if (
                                        generation ==
                                        yingVoiceSessionGeneration &&
                                        yingVoiceSessionActive &&
                                        yingVoiceSessionClient === connected
                                    ) {
                                        connected.sendStart(
                                            conversationId = cleanConversation,
                                            surface = cleanSurface,
                                            context = context,
                                            allowCloud = allowCloud,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    mainHandler.post {
                        handleYingVoiceEvent(event, generation)
                    }
                }

                override fun onClosed() {
                    mainHandler.post {
                        if (
                            generation == yingVoiceSessionGeneration &&
                            yingVoiceSessionActive
                        ) {
                            stopYingVoiceSessionInternal(emitClosed = true)
                        }
                    }
                }

                override fun onFailure(message: String) {
                    mainHandler.post {
                        failYingVoiceSession(
                            code = "connection_failed",
                            message = message.ifBlank {
                                "Ying voice connection failed."
                            },
                            retryable = true,
                            generation = generation,
                        )
                    }
                }
            }
        val client: YingVoiceClient = YingDirectQwenVoiceClient(
            apiKey = activeQwen.apiKey,
            listener = transportListener,
        )
        val engine = YingVoiceAudioEngine(
            applicationContext,
            object : YingVoiceAudioEngine.Listener {
                override fun onPcm16k(pcm: ByteArray, rms: Float) {
                    if (
                        generation != yingVoiceSessionGeneration ||
                        !yingVoiceSessionActive
                    ) {
                        return
                    }
                    val activeClient =
                        this@JournalMainActivity.yingVoiceSessionClient
                    if (!yingVoicePlaybackActive.get()) {
                        activeClient?.sendAudio(pcm)
                        return
                    }
                    synchronized(yingVoicePrerollLock) {
                        yingVoicePreroll.append(pcm)
                    }
                    if (rms > yingVoicePlaybackPeakRms) {
                        yingVoicePlaybackPeakRms = rms
                    }
                    if (
                        !yingVoiceAssistantSpeaking.get() ||
                        !YingVoiceAudioPolicy.allowsAutomaticBargeIn(
                            yingVoiceAecAvailable,
                        )
                    ) {
                        return
                    }
                    val triggered = synchronized(yingVoiceBargeInLock) {
                        yingVoiceBargeInDetector.feed(
                            level = rms,
                            nowMs = SystemClock.elapsedRealtime(),
                        )
                    }
                    if (
                        triggered &&
                        yingVoiceInterruptInFlight.compareAndSet(
                            false,
                            true,
                        )
                    ) {
                        Log.d(
                            "YingVoice",
                            "automatic barge rms=$rms " +
                                "threshold=${yingVoiceBargeInDetector.activeThreshold}",
                        )
                        mainHandler.post {
                            try {
                                interruptYingVoiceSessionInternal(
                                    generation,
                                    automatic = true,
                                )
                            } finally {
                                yingVoiceInterruptInFlight.set(false)
                            }
                        }
                    }
                }

                override fun onPlaybackDrained() {
                    mainHandler.post {
                        if (generation == yingVoiceSessionGeneration) {
                            yingVoicePlaybackActive.set(false)
                            yingVoiceAssistantSpeaking.set(false)
                            Log.d("YingVoice", "playback gate open")
                            Log.d(
                                "YingVoice",
                                "playback peak=${yingVoicePlaybackPeakRms} " +
                                    "echoFloor=${yingVoiceBargeInDetector.calibratedEchoFloor} " +
                                    "threshold=${yingVoiceBargeInDetector.activeThreshold}",
                            )
                            synchronized(yingVoicePrerollLock) {
                                yingVoicePreroll.clear()
                            }
                            synchronized(yingVoiceBargeInLock) {
                                yingVoiceBargeInDetector.reset()
                            }
                            if (
                                yingVoiceSessionController.state !=
                                YingVoiceState.Reconnecting
                            ) {
                                emitYingVoiceEvent(
                                    JSONObject()
                                        .put("type", "playback_done")
                                        .put("state", "listening"),
                                )
                            }
                        }
                    }
                }

                override fun onPlaybackStarted() {
                    mainHandler.post {
                        if (
                            generation == yingVoiceSessionGeneration &&
                            yingVoiceSessionActive
                        ) {
                            synchronized(yingVoiceBargeInLock) {
                                yingVoiceBargeInDetector
                                    .beginAssistantSpeech(
                                        SystemClock.elapsedRealtime(),
                                    )
                            }
                            yingVoicePlaybackPeakRms = 0f
                        }
                    }
                }

                override fun onAudioFocusLost() {
                    mainHandler.post {
                        failYingVoiceSession(
                            code = "audio_focus_lost",
                            message = "Voice paused because audio focus changed.",
                            retryable = true,
                            generation = generation,
                        )
                    }
                }

                override fun onError(message: String) {
                    mainHandler.post {
                        failYingVoiceSession(
                            code = "audio_unavailable",
                            message = message.ifBlank {
                                "Ying voice audio failed."
                            },
                            retryable = true,
                            generation = generation,
                        )
                    }
                }
            },
        )
        yingVoiceSessionClient = client
        yingVoiceAudioEngine = engine
        if (!client.connect()) {
            failYingVoiceSession(
                code = "connection_failed",
                message = "Ying voice is unavailable.",
                retryable = true,
                generation = generation,
            )
        }
        }
        launchTransport(initialWeatherContext)
        if (cachedForecast == null && yingVoiceSessionActive) {
            yingVoiceWeatherCall?.cancel()
            val token = ++yingVoiceWeatherRequestSeq
            yingVoiceWeatherRequestToken = token
            yingVoiceWeatherCall = fetchYingVoiceForecast { result ->
                mainHandler.post {
                    if (token != yingVoiceWeatherRequestToken) return@post
                    yingVoiceWeatherCall = null
                    if (
                        generation != yingVoiceSessionGeneration ||
                        !yingVoiceSessionActive
                    ) {
                        return@post
                    }
                    result.onSuccess { forecast ->
                        yingVoiceWeatherCache = forecast
                        yingVoiceWeatherCacheAt =
                            SystemClock.elapsedRealtime()
                        yingVoiceWeatherCacheKey = weatherKey
                    }
                }
            }
        }
    }

    private fun startYingVoiceAudio(generation: Long) {
        if (
            generation != yingVoiceSessionGeneration ||
            !yingVoiceSessionActive ||
            !yingVoiceAudioStarted.compareAndSet(false, true)
        ) {
            return
        }
        val engine = yingVoiceAudioEngine
        if (engine == null || !engine.startSession()) {
            failYingVoiceSession(
                code = "audio_unavailable",
                message = "Could not start the microphone.",
                retryable = true,
                generation = generation,
            )
            return
        }
        yingVoiceAecAvailable = engine.diagnostics?.aecEnabled == true
        val diagnostics = engine.diagnostics
        emitYingVoiceEvent(
            JSONObject()
                .put("type", "diagnostics")
                .put("aec_available", diagnostics?.aecAvailable == true)
                .put("aec_enabled", diagnostics?.aecEnabled == true)
                .put(
                    "noise_suppressor",
                    diagnostics?.noiseSuppressorEnabled == true,
                )
                .put("gain_control", diagnostics?.gainControlEnabled == true)
                .put("source", diagnostics?.source.orEmpty()),
        )
    }

    private fun interruptYingVoiceSession() {
        interruptYingVoiceSessionInternal(
            generation = yingVoiceSessionGeneration,
            automatic = false,
        )
    }

    private fun interruptYingVoiceSessionInternal(
        generation: Long,
        automatic: Boolean,
    ) {
        if (
            generation != yingVoiceSessionGeneration ||
            !yingVoiceSessionActive
        ) {
            return
        }
        val state = yingVoiceSessionController.state
        if (
            state != YingVoiceState.Speaking &&
            state != YingVoiceState.Thinking &&
            !yingVoicePlaybackActive.get()
        ) {
            return
        }
        val engine = yingVoiceAudioEngine
        val playedMs = engine?.playedMs() ?: 0
        val preroll = synchronized(yingVoicePrerollLock) {
            yingVoicePreroll.drain()
        }
        engine?.flushPlayback()
        yingVoiceAssistantSpeaking.set(false)
        yingVoicePlaybackActive.set(false)
        synchronized(yingVoiceBargeInLock) {
            yingVoiceBargeInDetector.reset()
        }
        yingVoiceSessionController.onLocalBargeIn(generation)
        val client = yingVoiceSessionClient
        client?.sendCancel(playedMs)
        preroll.forEach { client?.sendAudio(it) }
        emitYingVoiceEvent(
            JSONObject()
                .put("type", "canceled")
                .put("played_ms", playedMs.coerceAtLeast(0))
                .put("automatic", automatic)
                .put("local", true)
                .put("state", yingVoiceStateName()),
        )
    }

    private fun handleYingVoiceEvent(
        event: YingVoiceEvent,
        generation: Long,
    ) {
        if (
            generation != yingVoiceSessionGeneration ||
            !yingVoiceSessionActive
        ) {
            return
        }
        yingVoiceLastActivityAt = SystemClock.elapsedRealtime()
        mainHandler.removeCallbacks(yingVoiceIdleRunnable)
        mainHandler.postDelayed(
            yingVoiceIdleRunnable,
            YING_VOICE_IDLE_TIMEOUT_MS,
        )
        if (!yingVoiceSessionController.apply(event, generation)) return
        Log.d(
            "YingVoice",
            "event=${event::class.simpleName} state=${yingVoiceStateName()}",
        )
        when (event) {
            is YingVoiceEvent.Ready -> {
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "ready")
                        .put("provider", event.provider)
                        .put("model", event.model)
                        .put("state", yingVoiceStateName()),
                )
                startYingVoiceAudio(generation)
            }
            YingVoiceEvent.Listening -> {
                markYingVoicePlaybackIdle()
                emitYingVoiceEvent(
                    JSONObject().put("type", "listening"),
                )
            }
            is YingVoiceEvent.Reconnecting -> {
                yingVoiceAudioEngine?.flushPlayback()
                markYingVoicePlaybackIdle()
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "reconnecting")
                        .put("attempt", event.attempt)
                        .put("max_attempts", event.maxAttempts)
                        .put("state", yingVoiceStateName()),
                )
            }
            is YingVoiceEvent.AsrPartial -> {
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "asr_partial")
                        .put("text", event.text),
                )
            }
            is YingVoiceEvent.AsrFinal -> {
                val route = if (yingVoiceDirectQwenActive) {
                    YingVoiceRoute.Conversation
                } else {
                    YingVoiceActionGate.route(event.text)
                }
                if (route is YingVoiceRoute.Conversation) {
                    beginYingVoiceStoredRun(event.text)
                } else {
                    finishYingVoiceStoredRun(
                        status = "completed",
                        assistantText = "",
                        interrupted = true,
                    )
                }
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "asr_final")
                        .put("text", event.text)
                        .put("final", true)
                        .put(
                            "journal_action",
                            route is YingVoiceRoute.JournalAction,
                        ),
                )
            }
            YingVoiceEvent.Thinking -> {
                emitYingVoiceEvent(
                    JSONObject().put("type", "thinking"),
                )
            }
            is YingVoiceEvent.ReplyDelta -> {
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "reply_delta")
                        .put("text", event.text),
                )
            }
            is YingVoiceEvent.AudioChunk -> {
                if (yingVoicePlaybackActive.compareAndSet(false, true)) {
                    Log.d("YingVoice", "playback gate closed")
                }
                yingVoiceAudioEngine?.enqueuePcm24k(event.pcm24k)
            }
            YingVoiceEvent.Speaking -> {
                yingVoiceAssistantSpeaking.set(true)
                synchronized(yingVoiceBargeInLock) {
                    yingVoiceBargeInDetector.reset()
                }
                emitYingVoiceEvent(
                    JSONObject().put("type", "speaking"),
                )
            }
            is YingVoiceEvent.Canceled -> {
                finishYingVoiceStoredRun(
                    status = "completed",
                    assistantText = "",
                    interrupted = true,
                )
                markYingVoicePlaybackIdle()
                yingVoiceAudioEngine?.flushPlayback()
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "canceled")
                        .put("played_ms", event.playedMs.coerceAtLeast(0))
                        .put("automatic", false)
                        .put("local", false)
                        .put("state", yingVoiceStateName()),
                )
            }
            is YingVoiceEvent.ReplyDone -> {
                finishYingVoiceStoredRun(
                    status = "completed",
                    assistantText = event.text,
                )
                yingVoiceAudioEngine?.finishPlayback()
                if (!yingVoicePlaybackActive.get()) {
                    markYingVoicePlaybackIdle()
                }
                emitYingVoiceEvent(
                    JSONObject()
                        .put("type", "reply_done")
                        .put("text", event.text)
                        .put("final", true)
                        .put("audio_pending", yingVoicePlaybackActive.get())
                        .put("state", yingVoiceStateName()),
                )
            }
            is YingVoiceEvent.ToolRequest -> {
                if (event.name == "get_device_weather") {
                    handleYingVoiceWeatherTool(event, generation)
                } else {
                    emitYingVoiceEvent(
                        JSONObject()
                            .put("type", "tool_request")
                            .put("call_id", event.callId)
                            .put("name", event.name)
                            .put("arguments", event.arguments),
                    )
                }
            }
            is YingVoiceEvent.Error -> {
                failYingVoiceSession(
                    code = event.code,
                    message = event.message,
                    retryable = event.retryable,
                    generation = generation,
                )
            }
            is YingVoiceEvent.Unknown -> {
                if (
                    event.type == "speech_started" &&
                    !yingVoicePlaybackActive.get()
                ) {
                    emitYingVoiceEvent(
                        JSONObject().put("type", "speech_started"),
                    )
                    if (
                        yingVoiceSessionController.state ==
                        YingVoiceState.Speaking
                    ) {
                        interruptYingVoiceSessionInternal(
                            generation,
                            automatic = true,
                        )
                    }
                }
            }
        }
    }

    private fun handleYingVoiceWeatherTool(
        event: YingVoiceEvent.ToolRequest,
        generation: Long,
    ) {
        val dayOffset = event.arguments
            .optInt("day_offset", 1)
            .coerceIn(0, 1)
        fun respond(result: Result<JournalWeatherForecast>) {
            if (
                generation != yingVoiceSessionGeneration ||
                !yingVoiceSessionActive
            ) {
                return
            }
            val output = result.fold(
                onSuccess = { forecast ->
                    val day = if (dayOffset == 0) {
                        forecast.today
                    } else {
                        forecast.tomorrow
                    }
                    JSONObject()
                        .put("ok", true)
                        .put("location", forecast.locationName)
                        .put("day_offset", dayOffset)
                        .put("date", day.date)
                        .put("condition", day.conditionText)
                        .put(
                            "temperature_min_c",
                            day.temperatureMinC,
                        )
                        .put(
                            "temperature_max_c",
                            day.temperatureMaxC,
                        )
                        .put("provider", forecast.provider)
                },
                onFailure = { error ->
                    JSONObject()
                        .put("ok", false)
                        .put(
                            "error",
                            "实时天气暂时不可用",
                        )
                        .put(
                            "detail",
                            error.message.orEmpty().take(160),
                        )
                },
            ).toString()
            val sent = yingVoiceSessionClient
                ?.sendToolResult(event.callId, output) == true
            if (!sent) {
                failYingVoiceSession(
                    code = "tool_result_failed",
                    message = "Ying could not return the weather result.",
                    retryable = true,
                    generation = generation,
                )
            }
        }
        val key = yingVoiceWeatherCacheKey(JournalSettings.load(this))
        val cached = yingVoiceCachedWeatherForecast(key)
        if (cached != null) {
            respond(Result.success(cached))
            return
        }
        yingVoiceWeatherRequestToken = 0L
        yingVoiceWeatherCall?.cancel()
        yingVoiceWeatherCall = null
        val token = ++yingVoiceWeatherRequestSeq
        yingVoiceWeatherRequestToken = token
        yingVoiceWeatherCall = fetchYingVoiceForecast { result ->
            mainHandler.post {
                if (token != yingVoiceWeatherRequestToken) return@post
                yingVoiceWeatherCall = null
                if (
                    generation != yingVoiceSessionGeneration ||
                    !yingVoiceSessionActive
                ) {
                    return@post
                }
                result.onSuccess { forecast ->
                    yingVoiceWeatherCache = forecast
                    yingVoiceWeatherCacheAt =
                        SystemClock.elapsedRealtime()
                    yingVoiceWeatherCacheKey = key
                }
                respond(result)
            }
        }
    }

    private fun fetchYingVoiceForecast(
        callback: (Result<JournalWeatherForecast>) -> Unit,
    ): Call? {
        val settings = JournalSettings.load(this)
        val latitude = settings.weatherLatitude
        val longitude = settings.weatherLongitude
        if (
            latitude == null ||
            longitude == null ||
            !settings.weatherConfigured
        ) {
            callback(
                Result.failure(
                    IOException("Weather location is not configured."),
                ),
            )
            return null
        }
        return weatherClient.fetchForecast(
            latitude,
            longitude,
            settings.weatherLocationName,
            callback,
        )
    }

    private fun markYingVoicePlaybackIdle() {
        yingVoiceAssistantSpeaking.set(false)
        yingVoicePlaybackActive.set(false)
        synchronized(yingVoicePrerollLock) {
            yingVoicePreroll.clear()
        }
        synchronized(yingVoiceBargeInLock) {
            yingVoiceBargeInDetector.reset()
        }
    }

    private fun failYingVoiceSession(
        code: String,
        message: String,
        retryable: Boolean,
        generation: Long,
    ) {
        if (
            generation != yingVoiceSessionGeneration ||
            !yingVoiceSessionActive
        ) {
            return
        }
        yingVoiceSessionController.apply(
            YingVoiceEvent.Error(
                code = code,
                message = message,
                retryable = retryable,
            ),
            generation,
        )
        emitYingVoiceError(code, message, retryable)
        finishYingVoiceStoredRun(
            status = "error",
            assistantText = "",
        )
        stopYingVoiceSessionInternal(emitClosed = false)
    }

    private fun emitYingVoiceError(
        code: String,
        message: String,
        retryable: Boolean,
    ) {
        emitYingVoiceEvent(
            JSONObject()
                .put("type", "error")
                .put("code", code)
                .put("message", message)
                .put("retryable", retryable),
        )
    }

    private fun emitYingVoiceEvent(payload: JSONObject) {
        emit("onYingVoiceEvent", payload)
    }

    private fun yingVoiceStateName(): String =
        yingVoiceSessionController.state.name.lowercase(Locale.ROOT)

    private fun stopYingVoiceSessionInternal(emitClosed: Boolean) {
        finishYingVoiceStoredRun(
            status = "completed",
            assistantText = "",
            interrupted = true,
        )
        yingVoiceWeatherRequestToken = 0L
        yingVoiceWeatherCall?.cancel()
        yingVoiceWeatherCall = null
        val wasActive =
            yingVoiceSessionActive ||
                yingVoiceSessionClient != null ||
                yingVoiceAudioEngine != null
        if (wasActive && yingVoiceStartedAtElapsed > 0L) {
            val today = yingVoiceDayKey()
            val elapsed = (
                SystemClock.elapsedRealtime() - yingVoiceStartedAtElapsed
                ).coerceAtLeast(0L)
            saveYingVoiceBudget(
                loadYingVoiceBudget().record(
                    dayKey = today,
                    elapsedMs = elapsed,
                    limitMs = YING_VOICE_DAILY_LIMIT_MS,
                ),
            )
        }
        yingVoiceStartedAtElapsed = 0L
        yingVoiceStoredSessionId = ""
        yingVoiceStoredSurface = "global"
        yingVoicePendingRunId = ""
        yingVoiceSessionActive = false
        yingVoiceDirectQwenActive = false
        pendingYingVoiceStart = null
        yingVoiceSessionGeneration += 1
        yingVoiceSessionController.stop()
        yingVoiceAssistantSpeaking.set(false)
        yingVoiceInterruptInFlight.set(false)
        yingVoiceAudioStarted.set(false)
        yingVoicePlaybackActive.set(false)
        mainHandler.removeCallbacks(yingVoiceIdleRunnable)
        mainHandler.removeCallbacks(yingVoiceMaxSessionRunnable)
        synchronized(yingVoiceBargeInLock) {
            yingVoiceBargeInDetector.reset()
        }
        val client = yingVoiceSessionClient
        val engine = yingVoiceAudioEngine
        yingVoiceSessionClient = null
        yingVoiceAudioEngine = null
        client?.disconnect(graceful = true)
        runCatching { engine?.stopSession() }
        if (emitClosed && wasActive) {
            emitYingVoiceEvent(JSONObject().put("type", "closed"))
        }
    }

    private fun localTimelinePayload(): JSONObject {
        val settings = JournalSettings.load(this)
        val syncPending =
            settings.isConfigured && backendOnline == true
        val activePendingIds = outbox.pending().mapTo(mutableSetOf()) { it.id }
        val cached = JournalProtocol.withoutInactiveLocalPending(
            outbox.cachedTimelineSnapshot(),
            activePendingIds,
        )
        val pending = outbox.pendingTimelineItems(syncPending)
        val filtered = outbox.withoutPendingDeletes(cached)
        val edited = outbox.applyPendingEdits(filtered)
        val privacyUpdated = outbox.applyPendingPrivacy(edited)
        val aiUpdated = outbox.applyPendingAiExcluded(privacyUpdated)
        val merged = withCachedAttachmentPaths(
            JournalProtocol.mergePendingItems(
                aiUpdated,
                pending,
            ),
        )
        val flagsUpdated = outbox.applyPendingFlags(merged)
        val searchIndexed = searchIndexStore.apply(flagsUpdated)
        val enriched = postMetadataStore.decorate(
            localRouteStore.apply(
                localMetadataStore.apply(searchIndexed),
            ),
        )
        return JournalTimelineVisibility.filter(
            manualTaskStore.decorate(enriched),
        )
            .put(
                "pending",
                if (syncPending) outbox.activePendingCount() else 0,
            )
            .put("cached", true)
            .put("offline", backendOnline != true)
    }

    private fun aiTimelinePayload(): JSONObject =
        JournalAiAccessPolicy.safePayload(localTimelinePayload())

    private fun isAttachmentOwnedByAiExcludedEntry(
        attachmentId: String,
        path: String,
    ): Boolean = JournalAiAccessPolicy.items(localTimelinePayload())
        .asSequence()
        .filter(JournalAiAccessPolicy::isExcluded)
        .flatMap { entry ->
            val files = entry.optJSONArray("attachments") ?: JSONArray()
            (0 until files.length()).asSequence()
                .mapNotNull(files::optJSONObject)
        }
        .any { file ->
            val id = file.optString("id").trim()
            val localPath = file.optString("local_path").trim()
            (attachmentId.isNotBlank() && id == attachmentId) ||
                (path.isNotBlank() && localPath == path)
        }

    private fun findAiAllowedTimelineEntry(entryId: String): JSONObject? =
        findLocalTimelineEntry(entryId)?.takeUnless(
            JournalAiAccessPolicy::isExcluded,
        )

    private fun yingDocumentImage(source: String): YingDocumentImage? {
        val value = source.trim()
        if (value.isBlank()) return null
        val file = when {
            value.startsWith("attachment:") -> mediaCache.find(
                value.removePrefix("attachment:").substringBefore('#'),
            )
            value.startsWith("file://") -> runCatching {
                File(Uri.parse(value).path.orEmpty())
            }.getOrNull()
            value.contains("://") -> null
            File(value).isAbsolute -> File(value)
            else -> runCatching {
                yingWorkspaceStore.canonicalFile(value)
            }.getOrNull()
        }
        YingDocumentImageFactory.fromFile(file)?.let { return it }
        if (value.startsWith("data:image/")) {
            val encoded = value.substringAfter(',', "")
            if (encoded.isNotBlank()) {
                return runCatching {
                    YingDocumentImageFactory.fromBytes(
                        Base64.decode(encoded, Base64.DEFAULT),
                    )
                }.getOrNull()
            }
        }
        if (!value.startsWith("content://")) return null
        return runCatching {
            contentResolver.openInputStream(Uri.parse(value))?.use {
                val bytes = it.readBytes()
                if (bytes.size > 25 * 1024 * 1024) {
                    null
                } else {
                    YingDocumentImageFactory.fromBytes(bytes)
                }
            }
        }.getOrNull()
    }

    private fun yingPdfBytes(
        model: YingSemanticDocument,
        imageLoader: (String) -> YingDocumentImage?,
    ): ByteArray {
        val pdf = PdfDocument()
        val accent = when (model.style) {
            "rose" -> "#A64C66"
            "mint" -> "#3D7663"
            "ink", "newsprint" -> "#722F34"
            "dusk" -> "#D59AAB"
            else -> "#9F5065"
        }
        val ink = if (model.style == "dusk") "#F2EBE8" else "#302A2C"
        val muted = if (model.style == "dusk") "#B9ADAA" else "#6E6265"
        val paper = if (model.style == "dusk") "#2C282B" else "#FFFFFF"
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(ink)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(accent)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(ink)
            textSize = 15f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(muted)
            textSize = 12f
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(accent)
            strokeWidth = 2f
        }
        val left = 48f
        val contentWidth = 499f
        var pageNumber = 1
        var page = pdf.startPage(
            PdfDocument.PageInfo.Builder(595, 842, pageNumber).create(),
        )
        var canvas = page.canvas
        var y = 58f

        fun drawFooter() {
            canvas.drawText(
                "Ying · 小樱随记 · $pageNumber",
                left,
                824f,
                mutedPaint,
            )
        }

        fun nextPage() {
            drawFooter()
            pdf.finishPage(page)
            pageNumber += 1
            page = pdf.startPage(
                PdfDocument.PageInfo.Builder(
                    595,
                    842,
                    pageNumber,
                ).create(),
            )
            canvas = page.canvas
            canvas.drawColor(Color.parseColor(paper))
            y = 58f
        }

        fun wrap(text: String, paint: Paint, width: Float): List<String> {
            if (text.isBlank()) return listOf("")
            val lines = mutableListOf<String>()
            val current = StringBuilder()
            text.forEach { character ->
                val candidate = current.toString() + character
                if (
                    current.isNotEmpty() &&
                    paint.measureText(candidate) > width
                ) {
                    lines += current.toString()
                    current.setLength(0)
                }
                current.append(character)
            }
            if (current.isNotEmpty()) lines += current.toString()
            return lines
        }

        fun drawText(
            text: String,
            paint: Paint,
            lineHeight: Float,
            after: Float = 8f,
            width: Float = contentWidth,
            indent: Float = 0f,
        ) {
            wrap(text, paint, width).forEach { line ->
                if (y > 790f) nextPage()
                canvas.drawText(line, left + indent, y, paint)
                y += lineHeight
            }
            y += after
        }

        fun drawStyledText(
            block: YingSemanticBlock,
            paint: Paint,
            lineHeight: Float,
            after: Float = 8f,
            width: Float = contentWidth,
            indent: Float = 0f,
            prefix: String = "",
        ) {
            val runs = block.runs.ifEmpty {
                listOf(YingSemanticRun(block.text))
            }
            val value = SpannableString(
                prefix + runs.joinToString("") { it.text },
            )
            var offset = prefix.length
            runs.forEach { run ->
                val end = (offset + run.text.length).coerceAtMost(value.length)
                if (end > offset) {
                    if (run.bold || run.italic) {
                        val style = when {
                            run.bold && run.italic ->
                                Typeface.BOLD_ITALIC
                            run.bold -> Typeface.BOLD
                            else -> Typeface.ITALIC
                        }
                        value.setSpan(
                            StyleSpan(style),
                            offset,
                            end,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                    if (run.link.isNotBlank()) {
                        value.setSpan(
                            ForegroundColorSpan(Color.parseColor("#1E64A7")),
                            offset,
                            end,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                        value.setSpan(
                            UnderlineSpan(),
                            offset,
                            end,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                    }
                }
                offset += run.text.length
            }
            val textPaint = TextPaint(paint)
            textPaint.textSize = paint.textSize
            val layout = StaticLayout.Builder.obtain(
                value,
                0,
                value.length,
                textPaint,
                width.toInt().coerceAtLeast(1),
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(
                    (lineHeight - paint.textSize).coerceAtLeast(0f),
                    1f,
                )
                .build()
            var line = 0
            while (line < layout.lineCount) {
                if (y > 790f) nextPage()
                val available = 790f - y
                var last = line
                while (
                    last + 1 < layout.lineCount &&
                    layout.getLineBottom(last + 1) -
                    layout.getLineTop(line) <= available
                ) {
                    last += 1
                }
                if (
                    last == line &&
                    layout.getLineBottom(line) - layout.getLineTop(line) >
                    available
                ) {
                    nextPage()
                }
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(last)
                canvas.save()
                canvas.clipRect(
                    left + indent,
                    y,
                    left + indent + width,
                    790f,
                )
                canvas.translate(left + indent, y - top)
                layout.draw(canvas)
                canvas.restore()
                y += bottom - top
                line = last + 1
                if (line < layout.lineCount) nextPage()
            }
            y += after
        }

        fun drawTable(rows: List<List<String>>) {
            if (rows.isEmpty()) return
            val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val cellWidth = contentWidth / columns
            rows.forEach { row ->
                val lines = (0 until columns).map { column ->
                    wrap(
                        row.getOrElse(column) { "" },
                        mutedPaint,
                        cellWidth - 10f,
                    )
                }
                val lineCount = (
                    lines.maxOfOrNull { it.size } ?: 1
                ).coerceAtLeast(1)
                val rowHeight = 12f + lineCount * 17f
                if (y + rowHeight > 790f) nextPage()
                val top = y - 12f
                (0..columns).forEach { column ->
                    canvas.drawLine(
                        left + column * cellWidth,
                        top,
                        left + column * cellWidth,
                        top + rowHeight,
                        mutedPaint,
                    )
                }
                lines.forEachIndexed { column, cellLines ->
                    cellLines.forEachIndexed { lineIndex, text ->
                        canvas.drawText(
                            text,
                            left + column * cellWidth + 5f,
                            y + lineIndex * 17f,
                            mutedPaint,
                        )
                    }
                }
                canvas.drawLine(
                    left,
                    top + rowHeight,
                    left + contentWidth,
                    top + rowHeight,
                    mutedPaint,
                )
                y += rowHeight + 4f
            }
            y += 8f
        }

        canvas.drawColor(Color.parseColor(paper))
        drawText(model.title, titlePaint, 35f, 5f)
        drawText(
            "${model.template} · ${model.style}",
            mutedPaint,
            18f,
            18f,
        )
        model.blocks.forEach { block ->
            when (block.type) {
                "heading" -> {
                    if (y > 730f) nextPage()
                    val paint = Paint(headingPaint).apply {
                        textSize = when (block.level) {
                            1 -> 22f
                            2 -> 19f
                            else -> 16f
                        }
                    }
                    drawStyledText(block, paint, 25f, 8f)
                }
                "lead" -> drawStyledText(
                    block,
                    bodyPaint,
                    23f,
                    10f,
                )
                "quote" -> {
                    val top = y - 16f
                    drawStyledText(
                        block,
                        Paint(bodyPaint).apply {
                            color = Color.parseColor(muted)
                            textSize = 14f
                        },
                        22f,
                        12f,
                        contentWidth - 20f,
                        20f,
                    )
                    canvas.drawLine(
                        left + 8f,
                        top,
                        left + 8f,
                        y - 8f,
                        rulePaint,
                    )
                }
                "list" -> block.items.forEachIndexed { index, item ->
                    val itemBlock = YingSemanticBlock(
                        type = "paragraph",
                        text = item,
                        runs = block.itemRuns.getOrElse(index) {
                            listOf(YingSemanticRun(item))
                        },
                    )
                    drawStyledText(
                        block = itemBlock,
                        paint = bodyPaint,
                        lineHeight = 22f,
                        after = 4f,
                        width = contentWidth - 18f,
                        indent = 18f,
                        prefix = if (block.ordered) {
                            "${index + 1}. "
                        } else {
                            "• "
                        },
                    )
                }
                "table" -> drawTable(block.rows)
                "image" -> {
                    val imageData = imageLoader(block.source)
                    val bitmap = imageData?.let {
                        BitmapFactory.decodeByteArray(
                            it.bytes,
                            0,
                            it.bytes.size,
                        )
                    }
                    if (bitmap == null) {
                        drawText(
                            "[图片] " + block.alt.ifBlank { block.source },
                            mutedPaint,
                            18f,
                            4f,
                        )
                    } else {
                        val maxWidth = contentWidth
                        val maxHeight = 300f
                        val scale = minOf(
                            maxWidth / bitmap.width.coerceAtLeast(1),
                            maxHeight / bitmap.height.coerceAtLeast(1),
                            1f,
                        )
                        val drawWidth = bitmap.width * scale
                        val drawHeight = bitmap.height * scale
                        if (y + drawHeight > 785f) nextPage()
                        val destination = RectF(
                            left + (contentWidth - drawWidth) / 2f,
                            y,
                            left + (contentWidth + drawWidth) / 2f,
                            y + drawHeight,
                        )
                        canvas.drawBitmap(
                            bitmap,
                            null,
                            destination,
                            Paint(Paint.FILTER_BITMAP_FLAG),
                        )
                        y += drawHeight + 8f
                        bitmap.recycle()
                    }
                }
                "caption", "footer", "meta" ->
                    drawStyledText(block, mutedPaint, 18f, 8f)
                "code" -> drawStyledText(block, mutedPaint, 19f, 10f)
                "divider" -> {
                    if (y > 780f) nextPage()
                    canvas.drawLine(left + 210f, y, left + 289f, y, rulePaint)
                    y += 22f
                }
                else -> drawStyledText(block, bodyPaint, 22f, 8f)
            }
        }
        drawFooter()
        pdf.finishPage(page)
        val output = ByteArrayOutputStream()
        pdf.writeTo(output)
        pdf.close()
        return output.toByteArray()
    }

    private fun indexJournalSearchMedia() {
        if (!searchIndexing.compareAndSet(false, true)) return
        mediaExecutor.execute {
            var indexed = 0
            var skipped = 0
            var failed = 0
            val uploads = mutableListOf<JSONObject>()
            try {
                val snapshot = localTimelinePayload()
                val items = snapshot.optJSONArray("items") ?: JSONArray()
                for (itemIndex in 0 until items.length()) {
                    val entry = items.optJSONObject(itemIndex) ?: continue
                    val attachments = entry.optJSONArray("attachments")
                        ?: continue
                    for (attachmentIndex in 0 until attachments.length()) {
                        val attachment = attachments.optJSONObject(
                            attachmentIndex,
                        ) ?: continue
                        val mime = attachment.optString("mime_type")
                        if (
                            !mime.startsWith("image/") &&
                            mime != "application/pdf"
                        ) {
                            continue
                        }
                        val attachmentId = attachment.optString("id")
                        val fileName = attachment.optString("file_name")
                        val declaredSize = attachment.optLong(
                            "byte_size",
                            0L,
                        )
                        val file = sequenceOf(
                            attachment.optString("cached_path"),
                            attachment.optString("local_path"),
                        ).map(::File)
                            .firstOrNull { it.isFile && it.length() > 0L }
                            ?: mediaCache.find(attachmentId)
                            ?: audioCacheFile(attachmentId)
                        val identitySize = if (declaredSize > 0L) {
                            declaredSize
                        } else {
                            file?.length() ?: 0L
                        }
                        if (file == null) {
                            skipped += 1
                            continue
                        }
                        var cached = searchIndexStore.current(
                            attachmentId,
                            fileName,
                            identitySize,
                        )
                        if (cached == null) {
                            val extraction = runCatching {
                                searchTextExtractor.extract(file, mime)
                            }
                            if (extraction.isFailure) {
                                failed += 1
                                continue
                            }
                            val extracted = extraction.getOrThrow()
                            searchIndexStore.put(
                                attachmentId,
                                fileName,
                                identitySize,
                                extracted.text,
                                extracted.source,
                            )
                            cached = searchIndexStore.current(
                                attachmentId,
                                fileName,
                                identitySize,
                            )
                            indexed += 1
                        }
                        val text = cached?.optString("text").orEmpty()
                        val source = cached?.optString("source").orEmpty()
                        val entryId = entry.optString("id")
                        if (
                            text.isNotBlank() &&
                            source.isNotBlank() &&
                            !entryId.startsWith("local-") &&
                            !attachmentId.startsWith("local-")
                        ) {
                            uploads += JSONObject()
                                .put("entry_id", entryId)
                                .put("attachment_id", attachmentId)
                                .put("text", text)
                                .put("source", source)
                        }
                    }
                }
                val settings = JournalSettings.load(this)
                if (
                    settings.isConfigured &&
                    backendOnline == true
                ) {
                    uploads.forEach { upload ->
                        runCatching {
                            JournalApiClient(settings).setAttachmentText(
                                upload.optString("entry_id"),
                                upload.optString("attachment_id"),
                                upload.optString("text"),
                                upload.optString("source"),
                            )
                        }
                    }
                }
                emit(
                    "onSearchIndexUpdated",
                    JSONObject()
                        .put("indexed", indexed)
                        .put("skipped", skipped)
                        .put("failed", failed),
                )
            } finally {
                searchIndexing.set(false)
            }
        }
    }

    private fun startLiveUpdates() {
        val settings = JournalSettings.load(this)
        if (!settings.isConfigured) return
        liveClient?.stop()
        liveClient = JournalLiveClient(
            settings,
            onEvent = {
                mainHandler.post {
                    loadTimeline()
                    deliverState()
                }
            },
            onDisconnected = {
                mainHandler.postDelayed(
                    {
                        if (activityResumed) startLiveUpdates()
                    },
                    5_000,
                )
            },
        ).also { it.start() }
    }

    private fun deliverState() {
        if (ioExecutor.isShutdown) return
        synchronized(stateDeliveryLock) {
            if (stateDeliveryInFlight) {
                stateDeliveryPending = true
                return
            }
            stateDeliveryInFlight = true
        }
        ioExecutor.execute {
            val payload = runCatching {
                val settings = JournalSettings.load(this)
                val packageInfo = packageManager.getPackageInfo(
                    packageName,
                    0,
                )
                val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                    packageInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    packageInfo.versionCode.toLong()
                }
                val appLock = appLockStore.status()
                JSONObject()
                    .put("configured", settings.isConfigured)
                    .put("serverUrl", settings.serverUrl)
                    .put("tailscaleUrl", settings.tailscaleUrl)
                    .put("deviceName", settings.deviceName)
                    .put(
                        "weatherLatitude",
                        settings.weatherLatitude ?: JSONObject.NULL,
                    )
                    .put(
                        "weatherLongitude",
                        settings.weatherLongitude ?: JSONObject.NULL,
                    )
                    .put(
                        "weatherLocationName",
                        settings.weatherLocationName,
                    )
                    .put("language", settings.language)
                    .put(
                        "deepSeekFallbackConfigured",
                        settings.hasDeepSeekFallback,
                    )
                    .put(
                        "miniMaxConfigured",
                        settings.miniMaxApiKey.isNotBlank(),
                    )
                    .put(
                        "preferredModelProfileId",
                        settings.preferredModelProfileId,
                    )
                    .put(
                        "modelProfileCount",
                        settings.modelProfiles.size,
                    )
                    .put(
                        "hideInBackground",
                        settings.hideInBackground,
                    )
                    .put(
                        "blockScreenshots",
                        settings.blockScreenshots,
                    )
                    .put(
                        "appVersionName",
                        packageInfo.versionName.orEmpty(),
                    )
                    .put("appVersionCode", versionCode)
                    .put("appLockEnabled", appLock.enabled)
                    .put("appLockLength", appLock.length)
                    .put(
                        "appLockRemainingMillis",
                        appLock.lockRemainingMillis,
                    )
                    .put(
                        "pending",
                        if (
                            settings.isConfigured &&
                            backendOnline == true
                        ) {
                            outbox.activePendingCount()
                        } else {
                            0
                        },
                    )
                    .put(
                        "connection",
                        when (backendOnline) {
                            true -> "online"
                            false -> "offline"
                            null -> "checking"
                        },
                    )
            }.getOrNull()
            mainHandler.post {
                synchronized(stateDeliveryLock) {
                    stateDeliveryInFlight = false
                }
                if (payload != null) emit("onState", payload)
                val next = synchronized(stateDeliveryLock) {
                    stateDeliveryPending.also {
                        stateDeliveryPending = false
                    }
                }
                if (next) deliverState()
            }
        }
    }

    private fun modelProfileCatalogJson(): String {
        val settings = JournalSettings.load(this)
        return JSONObject()
            .put(
                "presets",
                JSONArray().apply {
                    JournalModelPresetCatalog.presets.forEach {
                        put(it.describe())
                    }
                },
            )
            .put(
                "profiles",
                JSONArray().apply {
                    settings.modelProfiles.forEach {
                        put(it.describe())
                    }
                },
            )
            .put(
                "preferredProfileId",
                settings.preferredModelProfileId,
            )
            .put(
                "taskRoutes",
                JSONObject().apply {
                    JournalAiTask.entries.forEach { task ->
                        put(
                            task.wireName,
                            settings.modelTaskRoutes[task].orEmpty(),
                        )
                    }
                },
            )
            .toString()
    }

    private fun testYingModelHealth(
        profileId: String,
        requestId: String,
    ) {
        val id = profileId.trim()
        val connection = OnlineAiRouting.connections(
            JournalSettings.load(this),
        ).firstOrNull { it.profile.id == id }
        if (connection == null) {
            emit(
                "onYingModelHealth",
                JSONObject()
                    .put("requestId", requestId)
                    .put("profileId", id)
                    .put("overall", "failed")
                    .put("yingReady", false)
                    .put("message", "Model profile is unavailable.")
                    .put("checks", JSONArray()),
            )
            return
        }
        modelHealthExecutor.execute {
            val result = yingModelHealthChecker.check(connection)
                .put("requestId", requestId)
            emit("onYingModelHealth", result)
        }
    }

    private fun outboxFilePayload(file: OutboxFile): JSONObject =
        JSONObject()
            .put("name", file.name)
            .put("mimeType", file.mimeType)
            .put("path", file.path)
            .put("size", File(file.path).length())
            .put(
                "role",
                when {
                    file.mimeType.startsWith("audio/") &&
                        file.name == "voice.wav" -> "voice"
                    file.mimeType.startsWith("image/") -> "image"
                    file.mimeType.startsWith("video/") -> "video"
                    else -> "file"
                },
            )

    private fun localAttachmentPayload(
        attachmentId: String,
        file: OutboxFile,
    ): JSONObject {
        val payload = JSONObject()
            .put("id", attachmentId)
            .put("file_name", file.name)
            .put("mime_type", file.mimeType)
            .put("local_path", file.path)
            .put("cached_path", file.path)
            .put("byte_size", File(file.path).length())
            .put(
                "sha256",
                file.sha256.ifBlank {
                    JournalMediaFiles
                        .contentAddressSha256(file.path)
                        .orEmpty()
                },
            )
            .put("pending", false)
            .put("local_only", true)
        if (file.mimeType.startsWith("image/")) {
            mediaCache.ensureOutboxTimelineDisplay(
                File(file.path),
            )?.let { displayPath ->
                payload.put("display_path", displayPath)
            }
        }
        return payload
    }

    private fun draftPayload(text: String): JSONObject {
        val files = synchronized(draftLock) { draftFiles.toList() }
        return JSONObject()
            .put("text", text)
            .put(
                "files",
                JSONArray().apply {
                    files.forEach { put(outboxFilePayload(it)) }
                },
            )
    }

    private fun emitCaptureInbox(openCaptureId: String = "") {
        emit(
            "onCaptureInbox",
            captureInboxPayload(openCaptureId),
        )
    }

    private fun captureInboxPayload(openCaptureId: String = ""): JSONObject {
        val items = captureInbox.list()
        return JSONObject()
            .put("open", openCaptureId.isNotBlank())
            .put("openCaptureId", openCaptureId)
            .put(
                "items",
                JSONArray().apply {
                    items.forEach { capture ->
                        put(captureSummaryJson(capture))
                    }
                },
            )
    }

    private fun captureSummaryJson(capture: JournalCapture): JSONObject {
        val host = runCatching {
            java.net.URI(capture.sourceUrl).host?.removePrefix("www.")
        }.getOrNull().orEmpty()
        val excerpt = capture.body.ifBlank { capture.sharedText }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(220)
        return JSONObject()
            .put("id", capture.id)
            .put("title", capture.title)
            .put("sourceUrl", capture.sourceUrl)
            .put("sourceHost", host)
            .put("capturedAt", capture.capturedAt)
            .put("status", capture.extractionStatus)
            .put("error", capture.extractionError)
            .put("excerpt", excerpt)
            .put("fileCount", capture.files.size)
            .put(
                "knowledgeSourceCount",
                capture.knowledgeSourceIds.size,
            )
    }

    private fun captureJson(capture: JournalCapture): JSONObject =
        captureSummaryJson(capture)
            .put("body", capture.body)
            .put("sharedText", capture.sharedText)
            .put(
                "files",
                JSONArray().apply {
                    capture.files.forEach { file ->
                        put(
                            JSONObject()
                                .put("path", file.path)
                                .put("name", file.name)
                                .put("mimeType", file.mimeType)
                                .put("size", File(file.path).length()),
                        )
                    }
                },
            )

    private fun openCapture(captureId: String) {
        val capture = captureInbox.get(captureId) ?: run {
            toast("This capture is no longer available.")
            emitCaptureInbox()
            return
        }
        val files = capture.files.filter {
            runCatching { File(it.path).isFile }.getOrDefault(false)
        }
        synchronized(draftLock) {
            draftFiles.clear()
            draftFiles.addAll(files)
        }
        emit(
            "onDraft",
            draftPayload(JournalCaptureDraft.compose(capture, files)),
        )
    }

    private fun askYingCapture(captureId: String) {
        val capture = captureInbox.get(captureId) ?: run {
            toast("This capture is no longer available.")
            emitCaptureInbox()
            return
        }
        emit(
            "onCaptureToYing",
            captureJson(capture).put(
                "suggestedPrompt",
                "Review this shared source. Summarize the key points, " +
                    "surface any tasks or reminders, and offer a concise " +
                    "journal draft.",
            ),
        )
    }

    private fun deleteCapture(captureId: String) {
        if (!captureInbox.remove(captureId)) {
            toast("This capture was already removed.")
        }
        emitCaptureInbox()
    }

    private fun yingAttachmentsPayload(): JSONArray {
        val files = synchronized(draftLock) {
            yingAttachmentFiles.toList()
        }
        return JSONArray().apply {
            files.forEach { file ->
                put(
                    JSONObject()
                        .put("name", file.name)
                        .put("mimeType", file.mimeType)
                        .put("path", file.path)
                        .put("size", File(file.path).length()),
                )
            }
        }
    }

    private fun removeYingAttachment(path: String) {
        if (path.isBlank()) return
        val removed = synchronized(draftLock) {
            yingAttachmentFiles
                .filter { it.path == path }
                .also { yingAttachmentFiles.removeAll(it) }
        }
        removed.forEach { file ->
            runCatching { File(file.path).delete() }
        }
        emit(
            "onYingAttachments",
            JSONObject().put("files", yingAttachmentsPayload()),
        )
    }

    private fun prepareYingRequest(requestJson: String): String {
        val request = runCatching { JSONObject(requestJson) }
            .getOrElse { return requestJson }
        YingRequestPolicy.ensurePrompt(request)
        val source = request.optJSONArray("attachments") ?: JSONArray()
        val metadata = JSONArray()
        val context = JSONArray()
        val imageData = JSONArray()
        var remainingText = 48_000
        for (index in 0 until source.length().coerceAtMost(8)) {
            val item = source.optJSONObject(index) ?: continue
            val name = item.optString("name").trim().take(240)
                .ifBlank { "Attachment ${index + 1}" }
            val mimeType = item.optString("mimeType").trim().take(120)
            val path = item.optString("path").trim()
            val file = path.takeIf(String::isNotBlank)
                ?.let(::File)
                ?.takeIf(File::isFile)
            var text = ""
            var textSource = ""
            var error = ""
            var workspacePath = ""
            var knowledgeSourceId = ""
            if (file == null) {
                error = "This attachment is no longer available."
            } else {
                val safeName = name
                    .replace(Regex("[^A-Za-z0-9._ -]"), "_")
                    .take(120)
                    .ifBlank { "attachment" }
                workspacePath =
                    "copilot-attachments/${UUID.randomUUID()}-$safeName"
                val stored = runCatching {
                    file.inputStream().use { input ->
                        yingWorkspaceStore.writeStream(
                            workspacePath,
                            input,
                            "ying",
                        )
                    }
                }
                if (stored.isFailure) {
                    error = stored.exceptionOrNull()?.message
                        ?.replace(Regex("\\s+"), " ")
                        ?.take(500)
                        .orEmpty()
                } else {
                    val indexed = runCatching {
                        val ingested = YingDocumentIngestor(
                            yingWorkspaceStore,
                            yingKnowledgeStore,
                            extractor = yingDocumentExtractor,
                        ).ingest(
                            workspacePath,
                            mimeType,
                            request.optString(
                                "projectId",
                                YingKnowledgeStore.DEFAULT_COLLECTION_ID,
                            ).ifBlank {
                                YingKnowledgeStore.DEFAULT_COLLECTION_ID
                            },
                        )
                        val id = ingested
                            .getJSONObject("source")
                            .getString("id")
                        knowledgeSourceId = id
                        val sourceText = yingKnowledgeStore
                            .read(id, 240_000)
                            .getString("text")
                        text = sourceText
                        textSource = "knowledge-source"
                    }
                    if (indexed.isFailure) {
                        runCatching {
                            when {
                                mimeType.startsWith("image/") ||
                                    mimeType == "application/pdf" -> {
                                    val extracted = searchTextExtractor.extract(
                                        file,
                                        mimeType,
                                    )
                                    text = extracted.text
                                    textSource = extracted.source
                                }
                                mimeType.startsWith("audio/") -> {
                                    val wave = JournalAudioTranscoder
                                        .toPcm16Wave(file, cacheDir)
                                    try {
                                        text =
                                            JournalOfflineTranscriber
                                                .transcribe(
                                                    applicationContext,
                                                    wave,
                                                )
                                        textSource = "voice-transcript"
                                    } finally {
                                        if (wave != file) wave.delete()
                                    }
                                }
                                isTextAttachment(file, mimeType) -> {
                                    text = file.readText().take(16_000)
                                    textSource = "text-file"
                                }
                            }
                        }.onFailure {
                            error = it.message
                                ?.replace(Regex("\\s+"), " ")
                                ?.take(500)
                                .orEmpty()
                        }
                    }
                }
            }
            val boundedText = text.trim().take(remainingText)
            remainingText = (remainingText - boundedText.length)
                .coerceAtLeast(0)
            if (
                file != null &&
                mimeType.startsWith("image/", ignoreCase = true)
            ) {
                runCatching {
                    imageData.put(encodeImageDataUrl(file))
                }
            }
            metadata.put(
                JSONObject()
                    .put("name", name)
                    .put("mimeType", mimeType)
                    .put("path", path)
                    .put("size", item.optLong("size").coerceAtLeast(0L)),
            )
            context.put(
                JSONObject()
                    .put("name", name)
                    .put("mimeType", mimeType)
                    .put("source", textSource)
                    .put("knowledgeSourceId", knowledgeSourceId)
                    .put("workspacePath", workspacePath)
                    .put("text", boundedText)
                    .put("error", error),
            )
        }
        request.put("attachments", metadata)
        request.put("attachmentContext", context)
        request.put("imageData", imageData)
        return request.toString()
    }

    private fun isTextAttachment(file: File, mimeType: String): Boolean {
        if (
            mimeType.startsWith("text/") ||
            mimeType == "application/json" ||
            mimeType == "application/xml" ||
            mimeType == "application/x-yaml"
        ) {
            return true
        }
        return file.extension.lowercase() in setOf(
            "txt",
            "md",
            "markdown",
            "json",
            "csv",
            "tsv",
            "xml",
            "yaml",
            "yml",
            "log",
        )
    }

    private fun emit(name: String, payload: JSONObject) {
        val quotedPayload = runCatching {
            JSONObject.quote(payload.toString())
        }.getOrElse {
            JSONObject.quote(
                JSONObject()
                    .put("error", "The native event payload could not be read.")
                    .toString(),
            )
        }
        mainHandler.post {
            if (!pageReady) return@post
            webView.evaluateJavascript(
                "window.JournalNative && window.JournalNative.$name($quotedPayload)",
                null,
            )
        }
    }

    private fun emitCommand(command: String) {
        emit("onCommand", JSONObject().put("command", command))
    }

    private fun flushPendingQuickCommand() {
        if (
            !pageReady ||
            !activityResumed ||
            appLockOverlay?.visibility == android.view.View.VISIBLE
        ) {
            return
        }
        val command = pendingQuickCommand ?: return
        pendingQuickCommand = null
        emitCommand(command)
    }

    private fun showAppLockOverlay() {
        val status = appLockStore.status()
        if (!status.enabled) {
            appLockUnlocked = true
            appLockOverlay?.visibility = android.view.View.GONE
            return
        }
        appLockUnlocked = false
        appLockDigits = ""
        val overlay = ensureAppLockOverlay()
        attachAppLockOverlay()
        privacyCover.visibility = android.view.View.GONE
        overlay.visibility = android.view.View.VISIBLE
        overlay.bringToFront()
        overlay.requestFocus()
        refreshAppLockOverlay()
    }

    private fun ensureAppLockOverlay(): android.widget.FrameLayout {
        appLockOverlay?.let { return it }
        val density = resources.displayMetrics.density
        fun size(value: Int): Int = (value * density).roundToInt()
        fun key(
            value: String,
            label: String = value,
            action: () -> Unit,
        ): android.widget.TextView =
            android.widget.TextView(this).apply {
                text = label
                textSize = if (label.length > 1) 12f else 22f
                setTextColor(Color.rgb(246, 239, 241))
                gravity = android.view.Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = label
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.rgb(49, 43, 47))
                    setStroke(size(1), Color.rgb(102, 79, 88))
                }
                setOnClickListener { action() }
            }

        val dots = android.widget.TextView(this).apply {
            textSize = 27f
            letterSpacing = 0.22f
            setTextColor(Color.rgb(224, 151, 174))
            gravity = android.view.Gravity.CENTER
        }
        val message = android.widget.TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(187, 169, 175))
            gravity = android.view.Gravity.CENTER
        }
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 3
            rowCount = 4
            useDefaultMargins = false
            alignmentMode = android.widget.GridLayout.ALIGN_BOUNDS
        }
        val keys = listOf(
            "1", "2", "3",
            "4", "5", "6",
            "7", "8", "9",
            "clear", "0", "back",
        )
        keys.forEach { value ->
            val button = when (value) {
                "clear" -> key(value, "Clear") {
                    appLockDigits = ""
                    refreshAppLockOverlay()
                }
                "back" -> key(value, "⌫") {
                    if (appLockDigits.isNotEmpty()) {
                        appLockDigits = appLockDigits.dropLast(1)
                        refreshAppLockOverlay()
                    }
                }
                else -> key(value) {
                    appendAppLockDigit(value)
                }
            }
            grid.addView(
                button,
                android.widget.GridLayout.LayoutParams().apply {
                    width = size(68)
                    height = size(62)
                    setMargins(
                        size(5),
                        size(5),
                        size(5),
                        size(5),
                    )
                },
            )
        }
        val column = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(size(24), size(28), size(24), size(28))
            addView(
                android.widget.ImageView(this@JournalMainActivity).apply {
                    setImageResource(R.drawable.ic_xiaoying_logo)
                },
                android.widget.LinearLayout.LayoutParams(
                    size(68),
                    size(68),
                ),
            )
            addView(
                android.widget.TextView(this@JournalMainActivity).apply {
                    text = getString(R.string.app_name)
                    textSize = 22f
                    setTextColor(Color.rgb(248, 242, 244))
                    typeface = Typeface.create(
                        "sans-serif-medium",
                        Typeface.NORMAL,
                    )
                    gravity = android.view.Gravity.CENTER
                },
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = size(14)
                },
            )
            addView(
                android.widget.TextView(this@JournalMainActivity).apply {
                    text = "Enter passcode"
                    textSize = 13f
                    setTextColor(Color.rgb(171, 154, 160))
                    gravity = android.view.Gravity.CENTER
                },
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = size(7)
                },
            )
            addView(
                dots,
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    size(46),
                ).apply {
                    topMargin = size(24)
                },
            )
            addView(
                message,
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    size(42),
                ),
            )
            addView(
                grid,
                android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    gravity = android.view.Gravity.CENTER_HORIZONTAL
                    topMargin = size(12)
                },
            )
        }
        val overlay = android.widget.FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(30, 27, 29))
            isClickable = true
            isFocusable = true
            visibility = android.view.View.GONE
            addView(
                column,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER,
                ),
            )
        }
        appLockOverlay = overlay
        appLockDots = dots
        appLockMessage = message
        appLockKeypad = grid
        return overlay
    }

    private fun attachAppLockOverlay() {
        val overlay = appLockOverlay ?: return
        val content = findViewById<android.view.ViewGroup>(
            android.R.id.content,
        ) ?: return
        val parent = overlay.parent as? android.view.ViewGroup
        if (parent !== content) {
            parent?.removeView(overlay)
            content.addView(
                overlay,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        overlay.bringToFront()
    }

    private fun appendAppLockDigit(value: String) {
        val status = appLockStore.status()
        if (
            !status.enabled ||
            status.lockRemainingMillis > 0L ||
            appLockDigits.length >= status.length
        ) {
            return
        }
        appLockDigits += value
        if (appLockDigits.length == status.length) {
            val result = appLockStore.verify(appLockDigits)
            if (result.ok) {
                appLockUnlocked = true
                appLockBackgroundedAt = 0L
                appLockDigits = ""
                appLockOverlay?.visibility = android.view.View.GONE
                deliverState()
                flushPendingQuickCommand()
                flushPendingDesktopPairing()
                return
            }
            appLockDigits = ""
            refreshAppLockOverlay(
                if (result.status.lockRemainingMillis > 0L) {
                    ""
                } else {
                    "Incorrect passcode · ${result.remainingAttempts} " +
                        "attempts left"
                },
            )
        } else {
            refreshAppLockOverlay()
        }
    }

    private fun refreshAppLockOverlay(overrideMessage: String = "") {
        val status = appLockStore.status()
        val length = status.length.coerceAtLeast(4)
        appLockDots?.text = buildString {
            repeat(length) { index ->
                append(if (index < appLockDigits.length) "●" else "○")
                if (index + 1 < length) append("  ")
            }
        }
        val locked = status.lockRemainingMillis > 0L
        appLockKeypad?.let { grid ->
            for (index in 0 until grid.childCount) {
                grid.getChildAt(index).isEnabled = !locked
                grid.getChildAt(index).alpha = if (locked) 0.38f else 1f
            }
        }
        appLockMessage?.text = when {
            locked -> {
                val seconds = (
                    (status.lockRemainingMillis + 999L) / 1_000L
                    ).coerceAtLeast(1L)
                "Try again in ${seconds}s"
            }
            overrideMessage.isNotBlank() -> overrideMessage
            appLockDigits.isEmpty() -> "4–8 digit local passcode"
            else -> ""
        }
        if (locked && appLockOverlay?.visibility == android.view.View.VISIBLE) {
            mainHandler.postDelayed(
                {
                    if (
                        appLockOverlay?.visibility ==
                        android.view.View.VISIBLE
                    ) {
                        refreshAppLockOverlay()
                    }
                },
                500L,
            )
        }
    }

    private fun buildPrivacyCover(): android.view.View =
        android.widget.FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(247, 242, 239))
            isClickable = true
            isFocusable = true
            visibility = android.view.View.GONE
            addView(
                android.widget.LinearLayout(this@JournalMainActivity).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    gravity = android.view.Gravity.CENTER
                    setPadding(28, 28, 28, 28)
                    addView(
                        android.widget.ImageView(this@JournalMainActivity).apply {
                            setImageResource(R.drawable.ic_xiaoying_logo)
                        },
                        android.widget.LinearLayout.LayoutParams(72, 72),
                    )
                    addView(
                        android.widget.TextView(this@JournalMainActivity).apply {
                            text = getString(R.string.app_name)
                            setTextColor(Color.rgb(58, 46, 50))
                            textSize = 20f
                            typeface = Typeface.create(
                                "sans-serif-medium",
                                Typeface.NORMAL,
                            )
                        },
                        android.widget.LinearLayout.LayoutParams(
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            topMargin = 14
                        },
                    )
                },
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER,
                ),
            )
        }

    private fun attachPrivacyCover() {
        val content = findViewById<android.view.ViewGroup>(
            android.R.id.content,
        ) ?: return
        val parent = privacyCover.parent as? android.view.ViewGroup
        if (parent !== content) {
            parent?.removeView(privacyCover)
            content.addView(
                privacyCover,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        privacyCover.bringToFront()
    }

    private fun updatePrivacyProtection() {
        val settings = JournalSettings.load(this)
        if (
            JournalPrivacyPolicy.shouldSecureWindow(
                settings.blockScreenshots,
            )
        ) {
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
            )
        } else {
            window.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
            )
        }
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(!settings.hideInBackground)
        }
        val showCover = JournalPrivacyPolicy.shouldShowCover(
            settings.hideInBackground,
            activityResumed,
        )
        privacyCover.visibility = if (showCover) {
            android.view.View.VISIBLE
        } else {
            android.view.View.GONE
        }
        if (showCover) attachPrivacyCover()
    }

    private fun showPrivacyCoverIfEnabled() {
        if (!JournalSettings.load(this).hideInBackground) return
        privacyCover.visibility = android.view.View.VISIBLE
        attachPrivacyCover()
    }

    private fun applySafeArea() {
        if (!pageReady) return
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val safeTopCss = safeTopPx / density
        val safeBottomCss = safeBottomPx / density
        val keyboardBottomCss = keyboardBottomPx / density
        val composerBottomCss = if (keyboardBottomPx > 0) 0f else safeBottomCss
        mainHandler.post {
            webView.evaluateJavascript(
                "document.documentElement.style.setProperty(" +
                    "'--safe-top','${safeTopCss}px');" +
                    "document.documentElement.style.setProperty(" +
                    "'--safe-bottom','${safeBottomCss}px');" +
                    "document.documentElement.style.setProperty(" +
                    "'--keyboard-bottom','${keyboardBottomCss}px');" +
                    "document.documentElement.style.setProperty(" +
                    "'--composer-safe-bottom','${composerBottomCss}px');",
                null,
            )
        }
    }

    private fun toast(message: String) {
        emit("onToast", JSONObject().put("message", message))
    }

    private fun peerPairingErrorMessage(error: Throwable): String =
        error.message
            ?.take(300)
            ?.ifBlank { "Peer pairing failed." }
            ?: "Peer pairing failed."

    private fun peerPairingErrorPayload(error: Throwable): JSONObject =
        JSONObject()
            .put("success", false)
            .put("error", peerPairingErrorMessage(error))

    private fun peerPairingAllowedNow(): Boolean =
        activityResumed &&
            privacyCover.visibility != android.view.View.VISIBLE

    private fun downloadReleaseUpdate(
        apkUrl: String,
        checksumUrl: String,
        requestId: String,
    ) {
        val cleanId = requestId.trim().take(120)
        if (cleanId.isBlank()) return
        synchronized(releaseUpdateLock) {
            if (releaseUpdateDownloadInFlight) {
                emit(
                    "onReleaseUpdateVerified",
                    JSONObject()
                        .put("requestId", cleanId)
                        .put("success", false)
                        .put("error", "update_busy")
                        .put(
                            "message",
                            "Another update download is already running.",
                        ),
                )
                return
            }
            releaseUpdateDownloadInFlight = true
            verifiedReleaseUpdatePath = ""
            verifiedReleaseUpdateRequestId = ""
        }
        ioExecutor.execute {
            var lastProgressPercent = -1
            var lastProgressAt = 0L
            try {
                val file = JournalReleaseUpdateClient().download(
                    apkUrl = apkUrl,
                    checksumUrl = checksumUrl,
                    destinationDirectory = File(filesDir, "release-updates"),
                ) { downloaded, total ->
                    val now = SystemClock.elapsedRealtime()
                    val percent = if (total > 0L) {
                        ((downloaded * 100L) / total)
                            .toInt()
                            .coerceIn(0, 100)
                    } else {
                        -1
                    }
                    if (
                        percent != lastProgressPercent &&
                        (percent == 100 || now - lastProgressAt >= 250L)
                    ) {
                        lastProgressPercent = percent
                        lastProgressAt = now
                        emit(
                            "onReleaseUpdateProgress",
                            JSONObject()
                                .put("requestId", cleanId)
                                .put("downloaded", downloaded)
                                .put("total", total)
                                .put("percent", percent),
                        )
                    }
                }
                if (!verifyDownloadedReleaseUpdate(file)) {
                    file.delete()
                    throw JournalReleaseUpdateException(
                        "signature_mismatch",
                        "Downloaded update is not a newer build signed by this app.",
                    )
                }
                val archive = runCatching {
                    packageManager.getPackageArchiveInfo(
                        file.absolutePath,
                        packageSigningFlags(),
                    )
                }.getOrNull()
                synchronized(releaseUpdateLock) {
                    verifiedReleaseUpdatePath = file.absolutePath
                    verifiedReleaseUpdateRequestId = cleanId
                }
                emit(
                    "onReleaseUpdateVerified",
                    JSONObject()
                        .put("requestId", cleanId)
                        .put("success", true)
                        .put("version", archive?.versionName.orEmpty())
                        .put("size", file.length()),
                )
            } catch (error: Exception) {
                val code = (error as? JournalReleaseUpdateException)
                    ?.code
                    ?: "update_download_failed"
                emit(
                    "onReleaseUpdateVerified",
                    JSONObject()
                        .put("requestId", cleanId)
                        .put("success", false)
                        .put("error", code)
                        .put(
                            "message",
                            if (error is JournalReleaseUpdateException) {
                                error.message.orEmpty()
                            } else {
                                "The update could not be downloaded."
                            },
                        ),
                )
            } finally {
                synchronized(releaseUpdateLock) {
                    releaseUpdateDownloadInFlight = false
                }
            }
        }
    }

    private fun packageSigningFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun packageVersionCode(
        info: android.content.pm.PackageInfo,
    ): Long = if (Build.VERSION.SDK_INT >= 28) {
        info.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
    }

    private fun packageSignerDigests(
        info: android.content.pm.PackageInfo,
    ): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners ?: return emptySet()
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: return emptySet()
        }
        return signatures.mapTo(mutableSetOf()) { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") {
                    (it.toInt() and 0xff)
                        .toString(16)
                        .padStart(2, '0')
                }
        }
    }

    private fun verifyDownloadedReleaseUpdate(file: File): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        val flags = packageSigningFlags()
        val installed = runCatching {
            packageManager.getPackageInfo(packageName, flags)
        }.getOrNull() ?: return false
        val archive = runCatching {
            packageManager.getPackageArchiveInfo(
                file.absolutePath,
                flags,
            )
        }.getOrNull() ?: return false
        if (archive.packageName != packageName) return false
        if (
            packageVersionCode(archive) <= packageVersionCode(installed)
        ) {
            return false
        }
        val installedSigners = packageSignerDigests(installed)
        return installedSigners.isNotEmpty() &&
            installedSigners == packageSignerDigests(archive)
    }

    private fun installVerifiedReleaseUpdate(requestId: String): JSONObject {
        val cleanId = requestId.trim().take(120)
        val path = synchronized(releaseUpdateLock) {
            if (
                cleanId.isBlank() ||
                cleanId != verifiedReleaseUpdateRequestId
            ) {
                ""
            } else {
                verifiedReleaseUpdatePath
            }
        }
        val file = File(path)
        if (path.isBlank() || !file.isFile) {
            return JSONObject()
                .put("opened", false)
                .put("error", "update_not_verified")
        }
        if (
            Build.VERSION.SDK_INT >= 26 &&
            !packageManager.canRequestPackageInstalls()
        ) {
            mainHandler.post {
                runCatching {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName"),
                        ),
                    )
                }
            }
            return JSONObject()
                .put("opened", false)
                .put("permissionRequired", true)
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    uri,
                    "application/vnd.android.package-archive",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            mainHandler.post { startActivity(intent) }
            JSONObject().put("opened", true)
        }.getOrElse {
            JSONObject()
                .put("opened", false)
                .put("error", "installer_unavailable")
        }
    }

    inner class JournalNativeBridge {
        @JavascriptInterface
        fun getState() = deliverState()

        @JavascriptInterface
        fun beginEditingSession(payloadJson: String): String =
            JournalEditingSessionRegistry.begin(payloadJson).toString()

        @JavascriptInterface
        fun endEditingSession(token: String) {
            JournalEditingSessionRegistry.end(token)
        }

        @JavascriptInterface
        fun mediaGovernanceSummary(): String =
            mediaCache.governanceSummary().toString()

        @JavascriptInterface
        fun peerPairingState(): String =
            peerPairingCoordinator.state().toString()

        @JavascriptInterface
        fun createPeerPairingOffer(displayName: String): String {
            if (!peerPairingAllowedNow()) {
                return peerPairingErrorPayload(
                    JournalPeerPairingException(
                        "Open Settings in the foreground before pairing.",
                    ),
                ).toString()
            }
            return runCatching {
                peerPairingCoordinator.createOffer(displayName).toString()
            }.getOrElse { error ->
                peerPairingErrorPayload(error).toString()
            }
        }

        @JavascriptInterface
        fun cancelPeerPairingOffer() {
            peerPairingCoordinator.cancelOffer()
            emit(
                "onPeerPairingState",
                peerPairingCoordinator.state(),
            )
        }

        @JavascriptInterface
        fun acceptPeerPairingOffer(
            offerToken: String,
            code: String,
            displayName: String,
        ): String {
            if (!peerPairingAllowedNow()) {
                return peerPairingErrorPayload(
                    JournalPeerPairingException(
                        "Open Settings in the foreground before pairing.",
                    ),
                ).toString()
            }
            peerPairingExecutor.execute {
                runCatching {
                    peerPairingCoordinator.acceptOffer(
                        offerToken = offerToken,
                        code = code,
                        displayName = displayName,
                    )
                }.onFailure { error ->
                    emit(
                        "onPeerPairingError",
                        JSONObject().put(
                            "error",
                            peerPairingErrorMessage(error),
                        ),
                    )
                }
            }
            return JSONObject()
                .put("success", false)
                .put("pending", true)
                .toString()
        }

        @JavascriptInterface
        fun removePeerPairingDevice(fingerprint: String): String =
            runCatching {
                peerPairingCoordinator
                    .removeTrustedDevice(fingerprint)
                    .toString()
            }.getOrElse { error ->
                peerPairingErrorPayload(error).toString()
            }

        @JavascriptInterface
        fun confirmPeerSyncResult(): String {
            peerPairingExecutor.execute {
                runCatching {
                    peerPairingCoordinator.confirmPendingSync()
                }.onFailure { error ->
                    emit(
                        "onPeerPairingError",
                        JSONObject().put(
                            "error",
                            peerPairingErrorMessage(error),
                        ),
                    )
                }
            }
            return JSONObject()
                .put("success", false)
                .put("pending", true)
                .toString()
        }

        @JavascriptInterface
        fun discardPeerSyncResult(): String =
            runCatching {
                peerPairingCoordinator.discardPendingSync().toString()
            }.getOrElse { error ->
                peerPairingErrorPayload(error).toString()
            }

        @JavascriptInterface
        fun copyPeerPairingInvite(offerToken: String) {
            val clipboard = getSystemService(
                ClipboardManager::class.java,
            )
            clipboard?.setPrimaryClip(
                ClipData.newPlainText(
                    "Xiaoying device pairing",
                    offerToken,
                ),
            )
            toast("Pairing invite copied")
        }

        @JavascriptInterface
        fun sharePeerPairingInvite(offerToken: String) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Pair with Xiaoying Journal",
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Open Xiaoying Journal > Settings > Devices & pairing, " +
                        "then paste this one-time invite:\n\n$offerToken",
                )
            }
            startActivity(
                Intent.createChooser(
                    intent,
                    "Share pairing invite",
                ),
            )
        }

        @JavascriptInterface
        fun searchJournalEntries(query: String, requestId: String) {
            val clean = query.trim()
            if (clean.isBlank()) return
            val activity = this@JournalMainActivity
            activity.semanticExecutor.execute {
                val startedAt = System.nanoTime()
                var timelineMs = 0L
                var retrievalMs = 0L
                val payload = runCatching {
                    val timelineStartedAt = System.nanoTime()
                    val timeline = activity.localTimelinePayload()
                    timelineMs = (
                        System.nanoTime() - timelineStartedAt
                        ) / 1_000_000L
                    val retrievalStartedAt = System.nanoTime()
                    JournalLocalMemory.search(
                        timeline,
                        clean,
                        limit = 80,
                        semantic = PhoneSemanticRag,
                    ).also {
                        retrievalMs = (
                            System.nanoTime() - retrievalStartedAt
                            ) / 1_000_000L
                    }
                }.getOrElse { error ->
                    JSONObject()
                        .put("query", clean)
                        .put("items", JSONArray())
                        .put(
                            "error",
                            error.message.orEmpty()
                                .take(240)
                                .ifBlank { "Search failed." },
                        )
                }
                payload.put("requestId", requestId)
                payload.put(
                    "timings",
                    JSONObject()
                        .put("timeline_ms", timelineMs)
                        .put("retrieval_ms", retrievalMs)
                        .put(
                            "total_ms",
                            (System.nanoTime() - startedAt) / 1_000_000L,
                        ),
                )
                activity.emit("onSemanticSearchResults", payload)
            }
        }

        @JavascriptInterface
        fun listCaptureInbox(): String =
            captureInboxPayload().toString()

        @JavascriptInterface
        fun openCapture(captureId: String) {
            this@JournalMainActivity.openCapture(captureId)
        }

        @JavascriptInterface
        fun askYingCapture(captureId: String) {
            this@JournalMainActivity.askYingCapture(captureId)
        }

        @JavascriptInterface
        fun deleteCapture(captureId: String) {
            this@JournalMainActivity.deleteCapture(captureId)
        }

        @JavascriptInterface
        fun saveSettings(
            serverUrl: String,
            tailscaleUrl: String,
            token: String,
            deviceName: String,
            deepSeekApiKey: String,
        ) {
            JournalSettings.save(
                this@JournalMainActivity,
                serverUrl,
                tailscaleUrl,
                token,
                deviceName,
                deepSeekApiKey,
            )
            deliverState()
            startLiveUpdates()
            loadTimeline()
            JournalLocalServerService.start(this@JournalMainActivity)
        }

        @JavascriptInterface
        fun pairDesktop(invite: String) {
            mainHandler.post {
                beginDesktopPairing(invite)
            }
        }

        @JavascriptInterface
        fun getDeviceCompatibility(): String =
            JournalDeviceCompatibility.collect(this@JournalMainActivity)
                .toString()

        @JavascriptInterface
        fun openBatterySettings() {
            mainHandler.post {
                openDeviceBatterySettings()
            }
        }

        @JavascriptInterface
        fun openAppSettings() {
            mainHandler.post {
                openDeviceAppSettings()
            }
        }

        @JavascriptInterface
        fun saveWeatherLocation(
            latitude: Double,
            longitude: Double,
            locationName: String,
        ): Boolean {
            val saved = JournalSettings.saveWeatherLocation(
                this@JournalMainActivity,
                latitude,
                longitude,
                locationName,
            )
            if (saved) {
                weatherRefreshInFlight = false
                refreshJournalWeatherIfNeeded(force = true)
                deliverState()
            }
            return saved
        }

        @JavascriptInterface
        fun clearWeatherLocation() {
            JournalSettings.clearWeatherLocation(this@JournalMainActivity)
            weatherRefreshInFlight = false
            deliverState()
        }

        @JavascriptInterface
        fun saveLanguage(language: String): Boolean {
            val saved = JournalSettings.saveLanguage(
                this@JournalMainActivity,
                language,
            )
            if (saved) deliverState()
            return saved
        }

        @JavascriptInterface
        fun getPhoneServerStatus(): String =
            JournalLocalServerService.status(
                this@JournalMainActivity,
            ).toString()

        @JavascriptInterface
        fun startPhoneServer() {
            mainHandler.post {
                JournalLocalServerService.start(
                    this@JournalMainActivity,
                )
            }
        }

        @JavascriptInterface
        fun stopPhoneServer() {
            mainHandler.post {
                JournalLocalServerService.stop(
                    this@JournalMainActivity,
                )
            }
        }

        @JavascriptInterface
        fun getMcpReadStatus(): String =
            mcpReadStatus().toString()

        @JavascriptInterface
        fun enableMcpRead(): String {
            JournalSettings.enableMcpRead(this@JournalMainActivity)
            mainHandler.post {
                JournalLocalServerService.start(
                    this@JournalMainActivity,
                )
            }
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun createMcpClient(
            name: String,
            allowedToolsJson: String,
        ): String {
            val created = mcpAccessStore.createClient(
                name,
                parseMcpTools(allowedToolsJson),
            )
            JournalSettings.setMcpReadEnabled(
                this@JournalMainActivity,
                true,
            )
            mainHandler.post {
                JournalLocalServerService.start(
                    this@JournalMainActivity,
                )
            }
            return mcpReadStatus()
                .put("issuedClientId", created.client.id)
                .put("issuedToken", created.token)
                .toString()
        }

        @JavascriptInterface
        fun setMcpClientEnabled(
            clientId: String,
            enabled: Boolean,
        ): String {
            mcpAccessStore.setEnabled(clientId, enabled)
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun setMcpClientTools(
            clientId: String,
            allowedToolsJson: String,
        ): String {
            mcpAccessStore.setAllowedTools(
                clientId,
                parseMcpTools(allowedToolsJson),
            )
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun rotateMcpClientToken(clientId: String): String {
            val rotated = mcpAccessStore.rotateToken(clientId)
            return mcpReadStatus()
                .put(
                    "issuedClientId",
                    rotated?.client?.id ?: JSONObject.NULL,
                )
                .put(
                    "issuedToken",
                    rotated?.token ?: JSONObject.NULL,
                )
                .toString()
        }

        @JavascriptInterface
        fun deleteMcpClient(clientId: String): String {
            mcpAccessStore.deleteClient(clientId)
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun getAgentDraftPreview(draftId: String): String =
            this@JournalMainActivity
                .agentDraftPreview(draftId)
                .toString()

        @JavascriptInterface
        fun listAgentDrafts(): String {
            val items = JSONArray()
            agentDraftStore.list(80)
                .filter { it.status == "draft" }
                .forEach { draft ->
                    items.put(agentDraftJson(draft, includeBody = false))
                }
            return JSONObject()
                .put("ok", true)
                .put("items", items)
                .put("count", items.length())
                .toString()
        }

        @JavascriptInterface
        fun applyAgentDraft(
            draftId: String,
            bodyHtml: String,
        ): String =
            this@JournalMainActivity
                .applyAgentDraft(draftId, bodyHtml)
                .toString()

        @JavascriptInterface
        fun undoAgentDraft(draftId: String): String =
            this@JournalMainActivity
                .undoAgentDraft(draftId)
                .toString()

        @JavascriptInterface
        fun discardAgentDraft(draftId: String): String =
            this@JournalMainActivity
                .discardAgentDraft(draftId)
                .toString()

        @JavascriptInterface
        fun listAiConversations(): String {
            val items = aiConversationStore.list(100)
            return JSONObject()
                .put(
                    "items",
                    JSONArray().apply {
                        items.forEach {
                            put(
                                JSONObject()
                                    .put("id", it.id)
                                    .put("source", it.source)
                                    .put(
                                        "externalConversationId",
                                        it.externalConversationId,
                                    )
                                    .put("title", it.title)
                                    .put(
                                        "participants",
                                        JSONArray(it.participants),
                                    )
                                    .put("occurredAt", it.occurredAt)
                                    .put("importedAt", it.importedAt)
                                    .put("updatedAt", it.updatedAt)
                                    .put("summary", it.summary)
                                    .put("messageCount", it.messageCount)
                                    .put("citationCount", it.citationCount),
                            )
                        }
                    },
                )
                .put("count", items.size)
                .toString()
        }

        @JavascriptInterface
        fun readAiConversation(id: String): String =
            aiConversationStore.get(id)?.detailJson()?.toString()
                ?: JSONObject()
                    .put("error", "AI conversation not found.")
                    .toString()

        @JavascriptInterface
        fun deleteAiConversation(id: String): String =
            JSONObject()
                .put("ok", aiConversationStore.remove(id))
                .put("count", aiConversationStore.list(100).size)
                .toString()

        private fun parseMcpTools(raw: String): Set<String> =
            runCatching {
                if (raw.isBlank()) {
                    return JournalMcpAccessStore.READ_TOOL_NAMES
                }
                val source = JSONArray(raw)
                buildSet {
                    for (index in 0 until source.length()) {
                        source.optString(index)
                            .takeIf {
                                it in JournalMcpAccessStore.ALL_TOOL_NAMES
                            }
                            ?.let(::add)
                    }
                }
            }.getOrDefault(JournalMcpAccessStore.READ_TOOL_NAMES)

        @JavascriptInterface
        fun disableMcpRead(): String {
            JournalSettings.disableMcpRead(this@JournalMainActivity)
            val settings = JournalSettings.load(this@JournalMainActivity)
            if (settings.token.isBlank()) {
                mainHandler.post {
                    JournalLocalServerService.stop(
                        this@JournalMainActivity,
                    )
                }
            }
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun rotateMcpReadToken(): String {
            JournalSettings.rotateMcpReadToken(
                this@JournalMainActivity,
            )
            mcpAccessStore.clients()
                .filter { it.name == "Existing client" }
                .forEach { mcpAccessStore.deleteClient(it.id) }
            return mcpReadStatus().toString()
        }

        @JavascriptInterface
        fun copyMcpReadToken() {
            val token = JournalSettings.load(
                this@JournalMainActivity,
            ).mcpReadToken
            if (token.isBlank()) {
                toast("MCP access is not enabled.")
                return
            }
            mainHandler.post {
                copyTextToClipboard(token)
                toast("Read-only MCP token copied")
            }
        }

        private fun mcpReadStatus(): JSONObject {
            val settings = JournalSettings.load(
                this@JournalMainActivity,
            )
            val endpointItems =
                JournalLocalServer.networkEndpoints(
                    JournalLocalServerService.PORT,
                )
            val endpoints = JSONArray()
            val endpointDetails = JSONArray()
            if (settings.mcpReadEnabled) {
                endpointItems.forEach { endpoint ->
                    endpoints.put(endpoint.url)
                    endpointDetails.put(endpoint.toJson())
                }
            }
            val clients = JSONArray()
            mcpAccessStore.clients().forEach { client ->
                clients.put(
                    JSONObject()
                        .put("id", client.id)
                        .put("name", client.name)
                        .put("enabled", client.enabled)
                        .put(
                            "allowedTools",
                            JSONArray(client.allowedTools),
                        )
                        .put("createdAt", client.createdAt)
                        .put(
                            "lastUsedAt",
                            client.lastUsedAt ?: JSONObject.NULL,
                        ),
                )
            }
            val audit = JSONArray()
            mcpAccessStore.audit(40).forEach { event ->
                audit.put(
                    JSONObject()
                        .put(
                            "clientId",
                            event.clientId ?: JSONObject.NULL,
                        )
                        .put("clientName", event.clientName)
                        .put("tool", event.tool)
                        .put("entryId", event.entryId)
                        .put("status", event.status)
                        .put("detail", event.detail)
                        .put("durationMs", event.durationMs)
                        .put("createdAt", event.createdAt),
                )
            }
            val drafts = JSONArray()
            agentDraftStore.list(40).forEach { draft ->
                drafts.put(
                    JSONObject()
                        .put("id", draft.id)
                        .put("kind", draft.kind)
                        .put("status", draft.status)
                        .put("clientId", draft.clientId)
                        .put("clientName", draft.clientName)
                        .put("targetEntryId", draft.targetEntryId)
                        .put("title", draft.title)
                        .put("summary", draft.summary)
                        .put("localDate", draft.localDate)
                        .put("createdAt", draft.createdAt)
                        .put("appliedEntryId", draft.appliedEntryId)
                        .put(
                            "appliedAt",
                            draft.appliedAt ?: JSONObject.NULL,
                        ),
                )
            }
            return JSONObject()
                .put("enabled", settings.mcpReadEnabled)
                .put("tokenConfigured", settings.mcpReadToken.isNotBlank())
                .put(
                    "running",
                    JournalLocalServerService.status(
                        this@JournalMainActivity,
                    ).optBoolean("running"),
                )
                .put("port", JournalLocalServerService.PORT)
                .put("endpoints", endpoints)
                .put("endpointDetails", endpointDetails)
                .put(
                    "tools",
                    JSONArray(JournalMcpAccessStore.ALL_TOOL_NAMES),
                )
                .put("clients", clients)
                .put("audit", audit)
                .put("drafts", drafts)
        }

        @JavascriptInterface
        fun clearDeepSeekApiKey() {
            JournalSettings.clearDeepSeekKey(this@JournalMainActivity)
            deliverState()
        }

        @JavascriptInterface
        fun saveDeepSeekApiKey(key: String) {
            JournalSettings.saveDeepSeekKey(
                this@JournalMainActivity,
                key,
            )
            deliverState()
        }

        @JavascriptInterface
        fun clearMiniMaxApiKey() {
            JournalSettings.clearMiniMaxKey(this@JournalMainActivity)
            deliverState()
        }

        @JavascriptInterface
        fun saveMiniMaxApiKey(key: String) {
            JournalSettings.saveMiniMaxKey(
                this@JournalMainActivity,
                key,
            )
            deliverState()
        }

        @JavascriptInterface
        fun getModelProfileCatalog(): String =
            modelProfileCatalogJson()

        @JavascriptInterface
        fun saveModelProfile(requestJson: String): String {
            JournalSettings.saveModelProfile(
                this@JournalMainActivity,
                requestJson,
            )
            deliverState()
            return modelProfileCatalogJson()
        }

        @JavascriptInterface
        fun deleteModelProfile(id: String): String {
            JournalSettings.deleteModelProfile(
                this@JournalMainActivity,
                id,
            )
            deliverState()
            return modelProfileCatalogJson()
        }

        @JavascriptInterface
        fun clearModelProfileCredential(id: String): String {
            JournalSettings.clearModelProfileCredential(
                this@JournalMainActivity,
                id,
            )
            deliverState()
            return modelProfileCatalogJson()
        }

        @JavascriptInterface
        fun setPreferredModelProfile(id: String): String {
            JournalSettings.setPreferredModelProfile(
                this@JournalMainActivity,
                id,
            )
            deliverState()
            return modelProfileCatalogJson()
        }

        @JavascriptInterface
        fun setModelTaskProfile(
            taskId: String,
            profileId: String,
        ): String {
            val task = JournalAiTask.parse(taskId)
                ?: throw IllegalArgumentException("Unknown AI task.")
            JournalSettings.setTaskModelProfile(
                this@JournalMainActivity,
                task,
                profileId,
            )
            deliverState()
            return modelProfileCatalogJson()
        }

        @JavascriptInterface
        fun testYingModelHealth(profileId: String, requestId: String) {
            this@JournalMainActivity.testYingModelHealth(
                profileId,
                requestId,
            )
        }

        @JavascriptInterface
        fun saveAmapKey(key: String) {
            val value = key.trim()
            if (value.isBlank()) return
            JournalSettings.saveCachedAmapConfig(
                this@JournalMainActivity,
                true,
                value,
            )
        }

        @JavascriptInterface
        fun savePrivacy(
            hideInBackground: Boolean,
            blockScreenshots: Boolean,
        ) {
            JournalSettings.savePrivacy(
                this@JournalMainActivity,
                hideInBackground,
                blockScreenshots,
            )
            mainHandler.post {
                updatePrivacyProtection()
                deliverState()
            }
        }

        @JavascriptInterface
        fun getAppLockStatus(): String =
            appLockStore.status().toJson().toString()

        @JavascriptInterface
        fun setAppLockPasscode(pin: String): String {
            val result = runCatching {
                appLockStore.setPasscode(pin.trim())
            }.getOrElse {
                return JSONObject()
                    .put("ok", false)
                    .put("error", it.message.orEmpty())
                    .toString()
            }
            appLockUnlocked = true
            mainHandler.post {
                appLockOverlay?.visibility = android.view.View.GONE
                deliverState()
            }
            return result.toJson().toString()
        }

        @JavascriptInterface
        fun clearAppLockPasscode(): String {
            appLockStore.clear()
            appLockUnlocked = true
            mainHandler.post {
                appLockOverlay?.visibility = android.view.View.GONE
                deliverState()
            }
            return appLockStore.status().toJson().toString()
        }

        @JavascriptInterface
        fun lockNow() {
            appLockUnlocked = false
            mainHandler.post { showAppLockOverlay() }
        }

        @JavascriptInterface
        fun openExternalUrl(url: String): Boolean = runCatching {
            val value = url.trim()
            require(
                value.startsWith("https://") ||
                    value.startsWith("http://"),
            ) {
                "Unsupported external URL."
            }
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(value))
                    .addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY),
            )
            true
        }.getOrDefault(false)

        @JavascriptInterface
        fun downloadReleaseUpdate(
            apkUrl: String,
            checksumUrl: String,
            requestId: String,
        ) {
            this@JournalMainActivity.downloadReleaseUpdate(
                apkUrl,
                checksumUrl,
                requestId,
            )
        }

        @JavascriptInterface
        fun installVerifiedReleaseUpdate(requestId: String): String =
            this@JournalMainActivity.installVerifiedReleaseUpdate(
                requestId,
            ).toString()

        @JavascriptInterface
        fun refreshTimeline() = loadTimeline()

        @JavascriptInterface
        fun sendText(body: String, tagsJson: String) =
            submitText(body, tagsJson)

        @JavascriptInterface
        fun sendTextForDate(
            body: String,
            tagsJson: String,
            dateKey: String,
        ) = submitTextForDate(body, tagsJson, dateKey)

        @JavascriptInterface
        fun loadCalendarEvents(requestId: String) {
            mainHandler.post {
                emitCalendarEvents(requestId)
            }
        }

        @JavascriptInterface
        fun saveCalendarEvent(
            date: String,
            text: String,
            requestId: String,
        ) {
            this@JournalMainActivity.saveCalendarEvent(
                date,
                text,
                requestId,
            )
        }

        @JavascriptInterface
        fun deleteCalendarEvent(id: String, requestId: String) {
            this@JournalMainActivity.deleteCalendarEvent(id, requestId)
        }

        @JavascriptInterface
        fun restoreCalendarEvent(eventJson: String, requestId: String) {
            this@JournalMainActivity.restoreCalendarEvent(
                eventJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun setTheme(theme: String) {
            mainHandler.post {
                val light = theme == "light"
                val background = if (light) {
                    android.graphics.Color.rgb(247, 242, 239)
                } else {
                    android.graphics.Color.rgb(27, 24, 27)
                }
                webView.setBackgroundColor(background)
                window.decorView.setBackgroundColor(background)
                @Suppress("DEPRECATION")
                window.statusBarColor = background
                @Suppress("DEPRECATION")
                window.navigationBarColor = background
                if (Build.VERSION.SDK_INT >= 35) {
                    WindowCompat.getInsetsController(window, webView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
            }
        }

        @JavascriptInterface
        fun pickJournalStyleSheet(requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.pickJournalStyleSheet(requestId)
            }
        }

        @JavascriptInterface
        fun pickFiles(type: String) {
            mainHandler.post {
                openAttachmentPicker(type, forYing = false)
            }
        }

        @JavascriptInterface
        fun pickYingFiles(type: String) {
            mainHandler.post {
                openAttachmentPicker(type, forYing = true)
            }
        }

        @JavascriptInterface
        fun hideKeyboard() {
            mainHandler.post {
                val keyboard = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                keyboard.hideSoftInputFromWindow(webView.windowToken, 0)
            }
        }

        @JavascriptInterface
        fun showKeyboard() {
            mainHandler.post {
                val keyboard = getSystemService(
                    INPUT_METHOD_SERVICE,
                ) as InputMethodManager
                webView.postDelayed(
                    {
                        keyboard.showSoftInput(webView, 0)
                    },
                    80,
                )
            }
        }

        @JavascriptInterface
        fun startVoice() {
            mainHandler.post { startVoiceCapture() }
        }

        @JavascriptInterface
        fun startEditorVoice() {
            mainHandler.post {
                editorVoiceCaptureActive = true
                startVoiceCapture()
            }
        }

        @JavascriptInterface
        fun stopVoice() {
            mainHandler.post {
                val file = stopRecordingIfNeeded(deliver = true)
                emitVoiceRecorderState(
                    if (file == null) "idle" else "saved",
                    file = file,
                )
                emitCommand(
                    if (file == null) {
                        "recording-too-short"
                    } else {
                        "recording-stopped"
                    },
                )
            }
        }

        @JavascriptInterface
        fun pauseVoice() {
            pauseActiveVoiceRecording()
        }

        @JavascriptInterface
        fun resumeVoice() {
            resumeActiveVoiceRecording()
        }

        @JavascriptInterface
        fun finishLongVoice() {
            mainHandler.post {
                val file = stopRecordingIfNeeded(deliver = true)
                emitVoiceRecorderState(
                    if (file == null) "idle" else "saved",
                    file = file,
                )
                emitCommand(
                    if (file == null) {
                        "recording-too-short"
                    } else {
                        "recording-stopped"
                    },
                )
            }
        }

        @JavascriptInterface
        fun stopEditorVoice() {
            mainHandler.post {
                val editorCapture = editorVoiceCaptureActive
                editorVoiceCaptureActive = false
                val file = stopRecordingIfNeeded(
                    deliver = true,
                    replaceExistingVoice = !editorCapture,
                )
                emitVoiceRecorderState(
                    if (file == null) "idle" else "saved",
                    file = file,
                )
                emitCommand(
                    if (file == null) {
                        "recording-too-short"
                    } else {
                        "recording-stopped"
                    },
                )
            }
        }

        @JavascriptInterface
        fun cancelEditorVoice() {
            mainHandler.post {
                editorVoiceCaptureActive = false
                val file = stopRecordingIfNeeded(
                    deliver = false,
                    addToDraft = false,
                )
                file?.delete()
                emitVoiceRecorderState("idle")
                emitCommand("recording-stopped")
            }
        }

        @JavascriptInterface
        fun finishVoiceMessage() {
            mainHandler.post { this@JournalMainActivity.finishVoiceMessage() }
        }

        @JavascriptInterface
        fun cancelVoiceMessage() {
            mainHandler.post { this@JournalMainActivity.cancelVoiceMessage() }
        }

        @JavascriptInterface
        fun transcribeVoice() = transcribeCurrentVoice()

        @JavascriptInterface
        fun refineVoice() = refineCurrentVoice()

        @JavascriptInterface
        fun localRefineAvailable(): Boolean =
            JournalSenseVoiceTranscriber.isAvailable(
                this@JournalMainActivity,
            )

        @JavascriptInterface
        fun speechModelStatus(): String =
            speechModelManager.snapshot().toString()

        @JavascriptInterface
        fun reconcileSpeechModel() {
            ioExecutor.execute {
                speechModelManager.reconcileInstalled()
            }
        }

        @JavascriptInterface
        fun downloadSpeechModel() {
            speechModelManager.startDownload()
        }

        @JavascriptInterface
        fun cancelSpeechModelDownload() {
            speechModelManager.cancelDownload()
        }

        @JavascriptInterface
        fun deleteSpeechModel() {
            runCatching {
                speechModelManager.delete()
            }.onFailure {
                emit(
                    "onSpeechModelState",
                    speechModelManager.snapshot()
                        .put("state", "error")
                        .put("error", it.message.orEmpty()),
                )
            }
        }

        @JavascriptInterface
        fun setSpeechModelWifiOnly(enabled: Boolean) {
            speechModelManager.wifiOnly = enabled
        }

        @JavascriptInterface
        fun startCommandDictation() {
            mainHandler.post {
                if (recording) {
                    emit(
                        "onJournalCommandTranscript",
                        JSONObject().put(
                            "error",
                            "The microphone is already in use.",
                        ),
                    )
                    return@post
                }
                commandTranscriptionGeneration += 1
                commandTranscriptionFile?.delete()
                commandTranscriptionFile = null
                commandDictation = true
                startVoiceCapture()
            }
        }

        @JavascriptInterface
        fun finishCommandDictation() {
            mainHandler.post {
                this@JournalMainActivity.finishCommandDictation()
            }
        }

        @JavascriptInterface
        fun cancelCommandDictation() {
            mainHandler.post {
                this@JournalMainActivity.cancelCommandDictation()
            }
        }

        @JavascriptInterface
        fun cancelCommandTranscription() {
            mainHandler.post {
                this@JournalMainActivity.cancelCommandTranscription()
            }
        }

        @JavascriptInterface
        fun playAttachment(id: String) {
            playJournalAttachment(id)
        }

        @JavascriptInterface
        fun playLocalAudio(path: String) {
            playLocalJournalAudio(path)
        }

        @JavascriptInterface
        fun playAttachmentAt(id: String, positionMs: Int) {
            playJournalAttachmentAt(id, positionMs)
        }

        @JavascriptInterface
        fun playLocalAudioAt(path: String, positionMs: Int) {
            playLocalJournalAudioAt(path, positionMs)
        }

        @JavascriptInterface
        fun speakReview(payloadJson: String, period: String) {
            this@JournalMainActivity.speakReview(payloadJson, period)
        }

        @JavascriptInterface
        fun stopReviewSpeech() {
            this@JournalMainActivity.stopReviewSpeech()
        }

        @JavascriptInterface
        fun openLocalFile(path: String, mimeType: String) {
            this@JournalMainActivity.openLocalFile(path, mimeType)
        }

        @JavascriptInterface
        fun openAttachment(
            id: String,
            fileName: String,
            mimeType: String,
        ) {
            openRemoteAttachment(id, fileName, mimeType)
        }

        @JavascriptInterface
        fun forwardLocalFile(path: String, mimeType: String) {
            this@JournalMainActivity.forwardLocalFile(path, mimeType)
        }

        @JavascriptInterface
        fun forwardAttachment(
            id: String,
            fileName: String,
            mimeType: String,
        ) {
            forwardRemoteAttachment(id, fileName, mimeType)
        }

        @JavascriptInterface
        fun editImageAttachment(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
            startMode: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.editImageAttachment(
                    id,
                    path,
                    fileName,
                    mimeType,
                    startMode,
                )
            }
        }

        @JavascriptInterface
        fun processImageWithAi(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
            requestId: String,
            task: String,
            prompt: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.processImageWithAi(
                    id,
                    path,
                    fileName,
                    mimeType,
                    requestId,
                    task,
                    prompt,
                )
            }
        }

        @JavascriptInterface
        fun enhanceImage(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
            mode: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.enhanceImage(
                    id,
                    path,
                    fileName,
                    mimeType,
                    mode,
                )
            }
        }

        @JavascriptInterface
        fun createSticker(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.createSticker(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun changeImageBackground(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
            colorName: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.changeImageBackground(
                    id,
                    path,
                    fileName,
                    mimeType,
                    colorName,
                )
            }
        }

        @JavascriptInterface
        fun expandImage(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.expandImage(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun upscaleImage(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.upscaleImage(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun rememberImage(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.rememberImage(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun createImageInfoFile(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.createImageInfoFile(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun copyImageToClipboard(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.copyImageToClipboard(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun copyText(text: String) {
            mainHandler.post {
                this@JournalMainActivity.copyTextToClipboard(text)
            }
        }

        @JavascriptInterface
        fun copyRichHtml(html: String, plainText: String) {
            mainHandler.post {
                this@JournalMainActivity.copyRichHtmlToClipboard(
                    html,
                    plainText,
                )
            }
        }

        @JavascriptInterface
        fun getTimelineLatencyMetrics(): String =
            timelineScheduler.metrics().toJson().toString()

        @JavascriptInterface
        fun copyWechatRichHtml(html: String, plainText: String) {
            ioExecutor.execute {
                runCatching {
                    val prepared =
                        JournalWechatExportValidator.prepareFragment(html)
                    require(prepared.audit.ready) {
                        "WeChat export validation failed: " +
                            prepared.audit.errors.joinToString {
                                it.code
                            }
                    }
                    prepared
                }.onSuccess { prepared ->
                    mainHandler.post {
                        this@JournalMainActivity.copyRichHtmlToClipboard(
                            prepared.html,
                            plainText,
                            wechatCopyMessage(prepared.audit),
                        )
                    }
                }.onFailure { error ->
                    mainHandler.post {
                        toast(
                            error.message
                                ?: "Could not copy for WeChat.",
                        )
                    }
                }
            }
        }

        @JavascriptInterface
        fun saveJournalBodyHtml(
            entryId: String,
            clientEntryId: String,
            bodyHtml: String,
        ) {
            if (bodyHtml.length > 2 * 1024 * 1024) return
            mediaExecutor.execute {
                localMetadataStore.setBodyHtml(
                    entryId,
                    clientEntryId,
                    bodyHtml,
                )
                localMetadataStore.clearBodyDocument(
                    entryId,
                    clientEntryId,
                )
            }
        }

        @JavascriptInterface
        fun saveJournalLongImage(
            fileStem: String,
            html: String,
            requestId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.saveJournalLongImage(
                    fileStem,
                    html,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun forwardText(text: String) {
            mainHandler.post {
                this@JournalMainActivity.forwardText(text)
            }
        }

        @JavascriptInterface
        fun shareTextToPackage(text: String, packageName: String) {
            mainHandler.post {
                this@JournalMainActivity.shareTextToPackage(
                    text,
                    packageName,
                )
            }
        }

        @JavascriptInterface
        fun shareTextDocument(
            fileName: String,
            mimeType: String,
            content: String,
        ) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.shareTextDocument(
                        fileName,
                        mimeType,
                        content,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not export this note.")
                }
            }
        }

        @JavascriptInterface
        fun shareRasterDocument(
            fileName: String,
            mimeType: String,
            dataUrl: String,
        ) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.shareRasterDocument(
                        fileName,
                        mimeType,
                        dataUrl,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not export this mind map.")
                }
            }
        }

        @JavascriptInterface
        fun pickMindMapFile(requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.pickMindMapFile(requestId)
            }
        }

        @JavascriptInterface
        fun shareXMindDocument(
            fileName: String,
            content: String,
        ) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.shareXMindDocument(
                        fileName,
                        content,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not export this mind map.")
                }
            }
        }

        @JavascriptInterface
        fun createMindMapNodeImage(localPath: String): String =
            runCatching {
                val path = if (localPath.startsWith("file://")) {
                    Uri.parse(localPath).path.orEmpty()
                } else {
                    localPath
                }
                val dataUrl = this@JournalMainActivity
                    .createMindMapNodeImageDataUrl(File(path))
                JSONObject()
                    .put("dataUrl", dataUrl)
                    .put("error", "")
                    .toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("dataUrl", "")
                    .put(
                        "error",
                        error.message ?: "Could not prepare this photo.",
                    )
                    .toString()
            }

        @JavascriptInterface
        fun downloadTextDocument(
            fileName: String,
            mimeType: String,
            content: String,
        ) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.downloadTextDocument(
                        fileName,
                        mimeType,
                        content,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not download this note.")
                }
            }
        }

        @JavascriptInterface
        fun shareJournalEntry(entryId: String, format: String) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.shareJournalEntry(
                        entryId,
                        format,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not share this note.")
                }
            }
        }

        @JavascriptInterface
        fun shareJournalEntryToWeChat(entryId: String) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.shareJournalEntryToWeChat(
                        entryId,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not share this note.")
                }
            }
        }

        @JavascriptInterface
        fun copyJournalEntryWeChatRich(entryId: String) {
            mainHandler.post {
                runCatching {
                    this@JournalMainActivity.copyJournalEntryWeChatRich(
                        entryId,
                    )
                }.onFailure {
                    toast(it.message ?: "Could not copy this note.")
                }
            }
        }

        @JavascriptInterface
        fun searchText(text: String) {
            mainHandler.post {
                this@JournalMainActivity.searchText(text)
            }
        }

        @JavascriptInterface
        fun translateText(text: String, requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.translateJournalText(
                    text,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun remindText(text: String) {
            mainHandler.post {
                this@JournalMainActivity.scheduleTextReminder(text)
            }
        }

        @JavascriptInterface
        fun editJournalEntry(
            entryId: String,
            clientEntryId: String,
            localPending: Boolean,
            body: String,
            tagsJson: String,
            expectedRevision: String,
            requestId: String,
        ) {
            this@JournalMainActivity.editJournalEntry(
                entryId,
                clientEntryId,
                localPending,
                body,
                tagsJson,
                expectedRevision,
                requestId,
            )
        }

        @JavascriptInterface
        fun editJournalEntryHtml(
            entryId: String,
            clientEntryId: String,
            localPending: Boolean,
            body: String,
            bodyHtml: String,
            tagsJson: String,
            expectedRevision: String,
            requestId: String,
            themeId: String,
            draftFilesJson: String,
            removedAttachmentIdsJson: String,
        ) {
            this@JournalMainActivity.editJournalEntryHtml(
                entryId,
                clientEntryId,
                localPending,
                body,
                bodyHtml,
                tagsJson,
                expectedRevision,
                requestId,
                themeId,
                draftFilesJson,
                removedAttachmentIdsJson,
            )
        }

        @JavascriptInterface
        fun editJournalEntryHtmlDocument(
            entryId: String,
            clientEntryId: String,
            localPending: Boolean,
            body: String,
            bodyHtml: String,
            tagsJson: String,
            expectedRevision: String,
            requestId: String,
            themeId: String,
            draftFilesJson: String,
            removedAttachmentIdsJson: String,
            bodyDocumentJson: String,
        ) {
            this@JournalMainActivity.editJournalEntryHtml(
                entryId,
                clientEntryId,
                localPending,
                body,
                bodyHtml,
                tagsJson,
                expectedRevision,
                requestId,
                themeId,
                draftFilesJson,
                removedAttachmentIdsJson,
                bodyDocumentJson,
            )
        }

        @JavascriptInterface
        fun saveEditorHtml(
            entryId: String,
            clientEntryId: String,
            bodyHtml: String,
        ) {
            this@JournalMainActivity.saveEditorHtml(
                entryId,
                clientEntryId,
                bodyHtml,
            )
        }

        @JavascriptInterface
        fun listJournalEntryVersions(entryId: String, requestId: String) {
            this@JournalMainActivity.listJournalEntryVersions(
                entryId,
                requestId,
            )
        }

        @JavascriptInterface
        fun restoreJournalEntryVersion(
            entryId: String,
            versionId: String,
            requestId: String,
        ) {
            this@JournalMainActivity.restoreJournalEntryVersion(
                entryId,
                versionId,
                requestId,
            )
        }

        @JavascriptInterface
        fun setJournalEntryFlags(
            entryId: String,
            clientEntryId: String,
            favorite: Boolean,
            pinned: Boolean,
            archived: Boolean,
            expectedRevision: String,
        ) {
            this@JournalMainActivity.setJournalEntryFlags(
                entryId,
                clientEntryId,
                favorite,
                pinned,
                archived,
                expectedRevision,
            )
        }

        @JavascriptInterface
        fun indexJournalSearchMedia() {
            this@JournalMainActivity.indexJournalSearchMedia()
        }

        @JavascriptInterface
        fun checkStorageHealth() {
            this@JournalMainActivity.checkStorageHealth()
        }

        @JavascriptInterface
        fun repairJournalStorage() {
            this@JournalMainActivity.repairJournalStorage()
        }

        @JavascriptInterface
        fun runDatabaseMigrationSelfTest(): String =
            runCatching {
                databaseMigrationSelfTest().toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("success", false)
                    .put(
                        "error",
                        error.message ?: "Database migration self-test failed.",
                    )
                    .toString()
            }

        @JavascriptInterface
        fun reattachMissingJournalFile(
            entryId: String,
            path: String,
            mimeType: String,
        ) {
            mainHandler.post {
                chooseRepairReattachment(entryId, path, mimeType)
            }
        }

        @JavascriptInterface
        fun exportSyncDiagnostics() {
            this@JournalMainActivity.exportSyncDiagnostics()
        }

        @JavascriptInterface
        fun exportBackup() {
            this@JournalMainActivity.requestBackupExport()
        }

        @JavascriptInterface
        fun exportPortableArchive(optionsJson: String) {
            mainHandler.post {
                this@JournalMainActivity.openPortableArchiveExport(
                    optionsJson,
                )
            }
        }

        @JavascriptInterface
        fun previewPortableArchive(requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.requestPortableArchivePreview(
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun previewImportFolder(requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.requestImportFolderPreview(
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun confirmPortableImport(
            requestId: String,
            mode: String,
        ) {
            this@JournalMainActivity.confirmPortableImport(
                requestId,
                mode,
            )
        }

        @JavascriptInterface
        fun cancelPortableImport(requestId: String) {
            this@JournalMainActivity.cancelPortableImport(requestId)
        }

        @JavascriptInterface
        fun importBackup() {
            this@JournalMainActivity.requestBackupRestore()
        }

        @JavascriptInterface
        fun restoreLatestBackup() {
            mainHandler.post {
                this@JournalMainActivity.restoreLatestSafetyBackup()
            }
        }

        @JavascriptInterface
        fun cancelJournalRestore(): Boolean =
            this@JournalMainActivity.cancelJournalRestore()

        @JavascriptInterface
        fun askJournalMemory(question: String, cloud: Boolean) {
            this@JournalMainActivity.askJournalMemory(question, cloud)
        }

        @JavascriptInterface
        fun buildContextualReflection(requestJson: String): String =
            runCatching {
                JournalContextualReflection.build(
                    localTimelinePayload(),
                    JSONObject(requestJson),
                ).toString()
            }.getOrElse {
                JSONObject()
                    .put("error", it.message.orEmpty())
                    .toString()
            }

        @JavascriptInterface
        fun requestRelatedJournalMemories(
            entryId: String,
            requestId: String,
            limit: Int,
        ) {
            val ticket = requestId.trim()
            if (ticket.isBlank() || entryId.trim().isBlank()) return
            ioExecutor.execute {
                val result = runCatching {
                    JournalLocalMemory.related(
                        localTimelinePayload(),
                        entryId.trim(),
                        limit,
                        if (JournalSettings.load(
                                this@JournalMainActivity,
                            ).aiEnabled
                        ) {
                            PhoneSemanticRag
                        } else {
                            null
                        },
                    )
                }
                mainHandler.post {
                    emit(
                        "onRelatedJournalMemories",
                        JSONObject()
                            .put("requestId", ticket)
                            .put("entryId", entryId.trim())
                            .put(
                                "payload",
                                result.getOrNull()
                                    ?: JSONObject().put(
                                        "error",
                                        result.exceptionOrNull()
                                            ?.message
                                            .orEmpty(),
                                    ),
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun startYingRun(requestJson: String, requestId: String) {
            val hasAttachments = runCatching {
                JSONObject(requestJson)
                    .optJSONArray("attachments")
                    ?.length() ?: 0
            }.getOrDefault(0) > 0
            if (hasAttachments) {
                mediaExecutor.execute {
                    val prepared = prepareYingRequest(requestJson)
                    this@JournalMainActivity.yingCoordinator.start(
                        prepared,
                        requestId,
                    )
                }
            } else {
                this@JournalMainActivity.yingCoordinator.start(
                    requestJson,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun getYingModelState(): String {
            val settings = JournalSettings.load(this@JournalMainActivity)
            return JSONObject()
                .put(
                    "preferredProfileId",
                    settings.preferredModelProfileId,
                )
                .put(
                    "models",
                    JSONArray().apply {
                        put(geminiNanoProvider.describe())
                        settings.modelProfiles.forEach { connection ->
                            put(connection.describe())
                        }
                    },
                )
                .put(
                    "taskRoutes",
                    JSONObject().apply {
                        JournalAiTask.entries.forEach { task ->
                            put(
                                task.wireName,
                                settings.modelTaskRoutes[task].orEmpty(),
                            )
                        }
                    },
                )
                .toString()
        }

        @JavascriptInterface
        fun getGeminiNanoStatus(): String =
            geminiNanoProvider.describe().toString()

        @JavascriptInterface
        fun prepareGeminiNano(requestId: String) {
            val ticket = requestId.trim()
            if (ticket.isBlank()) return
            ioExecutor.execute {
                try {
                    runBlocking {
                        geminiNanoProvider.prepare { status ->
                            emit(
                                "onGeminiNanoStatus",
                                JSONObject(status.toString())
                                    .put("requestId", ticket),
                            )
                        }
                    }
                } catch (error: Throwable) {
                    emit(
                        "onGeminiNanoStatus",
                        geminiNanoProvider.describe()
                            .put("requestId", ticket)
                            .put("status", "error")
                            .put("available", false)
                            .put(
                                "message",
                                error.message
                                    ?: "Gemini Nano could not be prepared.",
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun testGeminiNano(
            requestId: String,
            prompt: String,
        ) {
            val ticket = requestId.trim()
            if (ticket.isBlank()) return
            ioExecutor.execute {
                try {
                    val messages = JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "content",
                                prompt.trim().ifBlank {
                                    "Reply exactly NANO_OK"
                                },
                            ),
                    )
                    val reply = geminiNanoProvider.generate(
                        messages,
                        256,
                    )
                    emit(
                        "onGeminiNanoStatus",
                        JSONObject()
                            .put("requestId", ticket)
                            .put("status", "result")
                            .put("available", true)
                            .put("message", reply.content),
                    )
                } catch (error: Throwable) {
                    emit(
                        "onGeminiNanoStatus",
                        JSONObject()
                            .put("requestId", ticket)
                            .put("status", "error")
                            .put("available", false)
                            .put(
                                "message",
                                error.message
                                    ?: "Gemini Nano test failed.",
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun testGeminiNanoHealth(requestId: String) {
            val ticket = requestId.trim()
            if (ticket.isBlank()) return
            modelHealthExecutor.execute {
                val result = yingModelHealthChecker.checkLocal(
                    geminiNanoProvider,
                ).put("requestId", ticket)
                    .put("profileId", "gemini-nano")
                emit("onYingModelHealth", result)
            }
        }

        @JavascriptInterface
        fun removeYingAttachment(path: String) {
            this@JournalMainActivity.removeYingAttachment(path)
        }

        @JavascriptInterface
        fun startYingVoice() {
            mainHandler.post {
                if (recording) {
                    emit(
                        "onYingVoiceTranscript",
                        JSONObject().put(
                            "error",
                            "The microphone is already in use.",
                        ),
                    )
                    return@post
                }
                yingVoiceActive = true
                startVoiceCapture()
            }
        }

        @JavascriptInterface
        fun finishYingVoice() {
            mainHandler.post {
                this@JournalMainActivity.finishYingVoice()
            }
        }

        @JavascriptInterface
        fun cancelYingVoice() {
            mainHandler.post {
                this@JournalMainActivity.cancelYingVoice()
            }
        }

        @JavascriptInterface
        fun startYingVoiceSession(
            surface: String,
            context: String,
            allowCloud: Boolean,
            conversationId: String,
            noteAiAllowed: Boolean,
        ) {
            mainHandler.post {
                this@JournalMainActivity.startYingVoiceSession(
                    surface,
                    context,
                    allowCloud,
                    conversationId,
                    noteAiAllowed,
                )
            }
        }

        @JavascriptInterface
        fun interruptYingVoiceSession() {
            mainHandler.post {
                this@JournalMainActivity.interruptYingVoiceSession()
            }
        }

        @JavascriptInterface
        fun touchYingVoiceSession(): Boolean {
            val active = yingVoiceSessionActive
            mainHandler.post {
                if (!yingVoiceSessionActive) return@post
                yingVoiceLastActivityAt = SystemClock.elapsedRealtime()
                mainHandler.removeCallbacks(yingVoiceIdleRunnable)
                mainHandler.postDelayed(
                    yingVoiceIdleRunnable,
                    YING_VOICE_IDLE_TIMEOUT_MS,
                )
            }
            return active
        }

        @JavascriptInterface
        fun speakYingBackupReply(
            text: String,
            allowCloud: Boolean,
        ): Boolean {
            if (text.isBlank()) return false
            this@JournalMainActivity.speakYingBackupReply(
                text,
                allowCloud,
            )
            return true
        }

        @JavascriptInterface
        fun stopYingBackupSpeech() {
            mainHandler.post {
                this@JournalMainActivity.stopYingBackupSpeech()
            }
        }

        @JavascriptInterface
        fun sendYingVoiceToolResult(callId: String, output: String): Boolean {
            val accepted = yingVoiceSessionActive &&
                yingVoiceSessionClient != null
            mainHandler.post {
                val generation = yingVoiceSessionGeneration
                if (
                    generation != yingVoiceSessionGeneration ||
                    !yingVoiceSessionActive
                ) {
                    return@post
                }
                val client = yingVoiceSessionClient ?: return@post
                if (client.sendToolResult(callId.trim(), output)) return@post
                failYingVoiceSession(
                    code = "tool_result_failed",
                    message = "Ying could not return the journal result.",
                    retryable = true,
                    generation = generation,
                )
            }
            return accepted
        }

        @JavascriptInterface
        fun stopYingVoiceSession() {
            mainHandler.post {
                this@JournalMainActivity.stopYingVoiceSessionInternal(
                    emitClosed = true,
                )
            }
        }

        @JavascriptInterface
        fun isYingVoiceSessionActive(): Boolean =
            yingVoiceSessionActive

        @JavascriptInterface
        fun listYingSessions(): String =
            this@JournalMainActivity.yingSessionStore
                .listSessions()
                .toString()

        @JavascriptInterface
        fun getYingUnifiedCenter(): String {
            val tasks = this@JournalMainActivity
                .yingTelegramDelegations
                .list("all", "", 100)
            return YingUnifiedCenter.snapshot(
                sessions = this@JournalMainActivity
                    .yingSessionStore
                    .listSessions(),
                tasks = tasks,
                workers = this@JournalMainActivity
                    .yingAgentWorkerStatuses
                    .list(),
                agentMetrics = YingAgentQualityRouter.metrics(tasks),
                workflows = this@JournalMainActivity
                    .yingWorkflows
                    .list(),
            ).toString()
        }

        @JavascriptInterface
        fun runYingWorkflow(workflowId: String): String =
            runCatching {
                val credentials = this@JournalMainActivity
                    .yingTelegramCredentials
                    .load()
                    ?: throw IllegalStateException(
                        "Link the Telegram group before running workflows.",
                    )
                require(credentials.chatId.isNotBlank()) {
                    "Link the Telegram group before running workflows."
                }
                this@JournalMainActivity.yingTelegramTools.runWorkflow(
                    workflowId,
                    JSONObject(),
                )
            }.fold(
                onSuccess = {
                    JSONObject()
                        .put("ok", true)
                        .put("result", it)
                        .toString()
                },
                onFailure = {
                    JSONObject()
                        .put("ok", false)
                        .put(
                            "error",
                            it.message?.take(240)
                                ?: "Workflow could not start.",
                        )
                        .toString()
                },
            )

        @JavascriptInterface
        fun deleteYingWorkflow(workflowId: String): String =
            runCatching {
                this@JournalMainActivity.yingWorkflows.delete(workflowId)
            }.fold(
                onSuccess = {
                    JSONObject()
                        .put("ok", it)
                        .toString()
                },
                onFailure = {
                    JSONObject()
                        .put("ok", false)
                        .put(
                            "error",
                            it.message?.take(240)
                                ?: "Workflow could not be deleted.",
                        )
                        .toString()
                },
            )

        @JavascriptInterface
        fun loadYingAgentTask(taskId: String): String {
            val task = this@JournalMainActivity
                .yingTelegramDelegations
                .find(taskId)
            return if (task == null) {
                JSONObject().put("available", false).toString()
            } else {
                JSONObject()
                    .put("available", true)
                    .put("task", task)
                    .toString()
            }
        }

        @JavascriptInterface
        fun controlYingAgentTask(
            taskId: String,
            action: String,
            agent: String,
        ): String = runCatching {
            val task = when (action.trim().lowercase()) {
                "retry" -> this@JournalMainActivity
                    .yingTelegramDelegations
                    .retry(taskId)
                "reassign" -> this@JournalMainActivity
                    .yingTelegramDelegations
                    .reassign(taskId, agent)
                "cancel" -> this@JournalMainActivity
                    .yingTelegramDelegations
                    .cancel(taskId)
                "approve" -> this@JournalMainActivity
                    .yingTelegramDelegations
                    .approve(taskId, "owner")
                else -> throw IllegalArgumentException(
                    "Unknown agent task action.",
                )
            }
            JSONObject()
                .put("available", true)
                .put("task", task)
                .toString()
        }.getOrElse { error ->
            JSONObject()
                .put("available", false)
                .put(
                    "error",
                    error.message?.take(240)
                        ?: "Agent task update failed.",
                )
                .toString()
        }

        @JavascriptInterface
        fun loadYingSession(sessionId: String): String =
            this@JournalMainActivity.yingSessionStore
                .listSessionDetails(sessionId)
                .toString()

        @JavascriptInterface
        fun searchYingSessions(query: String): String =
            JSONObject()
                .put(
                    "items",
                    this@JournalMainActivity.yingSessionStore
                        .searchSessions(query, 24),
                )
                .put("query", query.trim())
                .toString()

        @JavascriptInterface
        fun shareYingSession(sessionId: String) {
            mainHandler.post {
                this@JournalMainActivity.shareYingSession(sessionId)
            }
        }

        @JavascriptInterface
        fun getYingCloudConsent(): Boolean =
            JournalSettings.load(
                this@JournalMainActivity,
            ).yingCloudConsent

        @JavascriptInterface
        fun setYingCloudConsent(enabled: Boolean) {
            JournalSettings.saveYingCloudConsent(
                this@JournalMainActivity,
                enabled,
            )
        }

        @JavascriptInterface
        fun getJournalAiEnabled(): Boolean =
            JournalSettings.load(
                this@JournalMainActivity,
            ).aiEnabled

        @JavascriptInterface
        fun setJournalAiEnabled(enabled: Boolean) {
            JournalSettings.setAiEnabled(
                this@JournalMainActivity,
                enabled,
            )
            mainHandler.post {
                emit(
                    "onJournalAiEnabled",
                    JSONObject().put("enabled", enabled),
                )
            }
        }

        @JavascriptInterface
        fun cancelYingRun(requestId: String) {
            this@JournalMainActivity.yingCoordinator.cancel(requestId)
        }

        @JavascriptInterface
        fun undoYingMutation(runId: String, callId: String): String =
            this@JournalMainActivity
                .undoYingMutation(runId, callId)
                .toString()

        @JavascriptInterface
        fun skipYingMutation(runId: String, callId: String): String =
            this@JournalMainActivity
                .skipYingMutation(runId, callId)
                .toString()

        @JavascriptInterface
        fun skipYingRun(runId: String): String =
            this@JournalMainActivity
                .skipYingRun(runId)
                .toString()

        @JavascriptInterface
        fun applyYingDangerousMutation(runId: String, callId: String): String =
            this@JournalMainActivity
                .applyYingDangerousMutation(runId, callId)
                .toString()

        @JavascriptInterface
        fun undoYingRun(runId: String): String =
            this@JournalMainActivity
                .undoYingRun(runId)
                .toString()

        @JavascriptInterface
        fun applyYingCalendarEvent(
            runId: String,
            callId: String,
            date: String,
            text: String,
            requestId: String,
        ): String =
            this@JournalMainActivity
                .applyYingCalendarEvent(
                    runId,
                    callId,
                    date,
                    text,
                    requestId,
                )
                .toString()

        @JavascriptInterface
        fun applyYingCalendarDeletion(
            runId: String,
            callId: String,
            eventId: String,
            requestId: String,
        ): String =
            this@JournalMainActivity
                .applyYingCalendarDeletion(
                    runId,
                    callId,
                    eventId,
                    requestId,
                )
                .toString()

        @JavascriptInterface
        fun applyYingTask(
            runId: String,
            callId: String,
            title: String,
            dueAt: String,
        ): String =
            this@JournalMainActivity
                .applyYingTask(runId, callId, title, dueAt)
                .toString()

        @JavascriptInterface
        fun applyYingTaskCompletion(
            runId: String,
            callId: String,
            taskKey: String,
            done: Boolean,
        ): String =
            this@JournalMainActivity
                .applyYingTaskCompletion(
                    runId,
                    callId,
                    taskKey,
                    done,
                )
                .toString()

        @JavascriptInterface
        fun applyYingTaskDeletion(
            runId: String,
            callId: String,
            taskKey: String,
        ): String =
            this@JournalMainActivity
                .applyYingTaskDeletion(runId, callId, taskKey)
                .toString()

        @JavascriptInterface
        fun deleteYingSession(sessionId: String) {
            val activity = this@JournalMainActivity
            activity.yingExecutor.execute {
                runCatching {
                    activity.yingSessionStore.deleteSession(sessionId)
                }.onFailure {
                    Log.w(TAG, "Could not delete Ying session", it)
                }
            }
        }

        @JavascriptInterface
        fun deleteAllYingSessions() {
            val activity = this@JournalMainActivity
            activity.yingExecutor.execute {
                runCatching {
                    activity.yingSessionStore.deleteAllSessions()
                }.onFailure {
                    Log.w(TAG, "Could not delete Ying history", it)
                }
            }
        }

        @JavascriptInterface
        fun summarizeJournalMemory(
            startDate: String,
            endDate: String,
            cloud: Boolean,
        ) {
            this@JournalMainActivity.summarizeJournalMemory(
                startDate,
                endDate,
                cloud,
            )
        }

        @JavascriptInterface
        fun reviewJournalMemory(
            startDate: String,
            endDate: String,
            cloud: Boolean,
        ) {
            this@JournalMainActivity.reviewJournalMemory(
                startDate,
                endDate,
                cloud,
            )
        }

        @JavascriptInterface
        fun createJournalAlbum(
            startDate: String,
            endDate: String,
            title: String,
            entryIdsJson: String,
        ) {
            this@JournalMainActivity.createJournalAlbum(
                startDate,
                endDate,
                title,
                entryIdsJson,
            )
        }

        @JavascriptInterface
        fun listJournalMemoryEntities(cloud: Boolean) {
            this@JournalMainActivity.listJournalMemoryEntities(cloud)
        }

        @JavascriptInterface
        fun listJournalTasks(requestId: String) {
            this@JournalMainActivity.listJournalTasks(requestId)
        }

        @JavascriptInterface
        fun setJournalEntryTask(entryId: String, marked: Boolean) {
            this@JournalMainActivity.setJournalEntryTask(entryId, marked)
        }

        @JavascriptInterface
        fun setJournalTaskDone(taskKey: String, done: Boolean) {
            this@JournalMainActivity.setJournalTaskDone(taskKey, done)
        }

        @JavascriptInterface
        fun createJournalTask(
            title: String,
            dueAt: String,
            sourceRunId: String,
        ) {
            this@JournalMainActivity.createJournalTask(
                title,
                dueAt,
                sourceRunId,
            )
        }

        @JavascriptInterface
        fun deleteJournalTask(taskKey: String) {
            this@JournalMainActivity.deleteJournalTask(taskKey)
        }

        @JavascriptInterface
        fun loadMoodCheckins(limit: Int): String =
            this@JournalMainActivity.loadMoodCheckins(limit)

        @JavascriptInterface
        fun saveMoodCheckin(payloadJson: String): String =
            this@JournalMainActivity.saveMoodCheckin(payloadJson)

        @JavascriptInterface
        fun deleteMoodCheckin(id: String): String =
            this@JournalMainActivity.deleteMoodCheckin(id)

        @JavascriptInterface
        fun setJournalEntryMood(
            entryId: String,
            mood: Int,
            requestId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.setJournalEntryMood(
                    entryId,
                    mood,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun setJournalEntryAiExcluded(
            entryId: String,
            excluded: Boolean,
            requestId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.setJournalEntryAiExcluded(
                    entryId,
                    excluded,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun setJournalEntryCover(
            entryId: String,
            attachmentId: String,
            requestId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.setJournalEntryCover(
                    entryId,
                    attachmentId,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun saveEditorDraft(payloadJson: String, requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.saveEditorDraft(
                    payloadJson,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun updateJournalWidgetSnapshot(todayCount: Int) {
            mainHandler.post {
                this@JournalMainActivity.updateJournalWidgetSnapshot(
                    todayCount,
                )
            }
        }

        @JavascriptInterface
        fun listYingRuntime(): String {
            val workspace = runCatching {
                yingWorkspaceStore.list()
            }.getOrDefault(JSONArray())
            val skills = runCatching {
                yingSkillStore.list()
            }.getOrDefault(JSONArray())
            val mcp = runCatching {
                yingMcpStore.list()
            }.getOrDefault(JSONArray())
            val skillCatalog = runCatching {
                YingSkillCatalog.list()
            }.getOrDefault(JSONArray())
            val knowledge = runCatching {
                yingKnowledgeStore.list()
            }.getOrDefault(JSONArray())
            val knowledgeCollections = runCatching {
                yingKnowledgeStore.listCollections()
            }.getOrDefault(JSONArray())
            val memories = runCatching {
                yingPersonalContextStore.list()
            }.getOrDefault(JSONArray())
            val memoryProposals = runCatching {
                yingPersonalContextStore.proposals()
            }.getOrDefault(JSONArray())
            val memoryCuration = runCatching {
                yingPersonalContextStore.consolidationSuggestions()
            }.getOrDefault(
                JSONObject()
                    .put("duplicates", JSONArray())
                    .put("stale", JSONArray())
                    .put("reviewDue", JSONArray())
                    .put("total", 0),
            )
            val memoryRecallAudit = runCatching {
                yingSessionStore.recallAudit(6)
            }.getOrDefault(JSONArray())
            val memoryConsolidation = runCatching {
                yingPersonalContextStore.consolidationStatus()
            }.getOrDefault(
                JSONObject()
                    .put("status", "none")
                    .put("canUndo", false)
                    .put("operationCount", 0),
            )
            return JSONObject()
                .put("workspace", workspace)
                .put("skills", skills)
                .put("skillCatalog", skillCatalog)
                .put("knowledge", knowledge)
                .put("knowledgeCollections", knowledgeCollections)
                .put(
                    "identity",
                    yingPersonalContextStore.identity(),
                )
                .put(
                    "profile",
                    yingPersonalContextStore.profile(),
                )
                .put(
                    "experience",
                    yingPersonalContextStore.experience(),
                )
                .put(
                    "experienceRules",
                    yingPersonalContextStore.experienceRules(),
                )
                .put("memories", memories)
                .put("memoryProposals", memoryProposals)
                .put("memoryCuration", memoryCuration)
                .put("memoryConsolidation", memoryConsolidation)
                .put("memoryRecallAudit", memoryRecallAudit)
                .put("mcp", mcp)
                .put("ima", yingImaClient.status())
                .put("tavily", yingTavilyClient.status())
                .put(
                    "searchProviders",
                    yingSearchProviderKeys.status(),
                )
                .put("telegram", telegramStatus())
                .put("tasks", yingBackgroundTaskStore.list())
                .toString()
        }

        @JavascriptInterface
        fun saveImaCredentials(clientId: String, apiKey: String): String =
            runCatching {
                yingImaCredentials.save(clientId, apiKey).toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("configured", false)
                    .put("error", error.message ?: "Could not save IMA")
                    .toString()
            }

        @JavascriptInterface
        fun testImaConnection(): String =
            runCatching {
                yingImaClient.testConnection().toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("connected", false)
                    .put("error", error.message ?: "IMA test failed")
                    .toString()
            }

        @JavascriptInterface
        fun listImaKnowledgeBases(): String =
            runCatching {
                yingImaClient.listKnowledgeBases().toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("bases", JSONArray())
                    .put("error", error.message ?: "Could not load IMA knowledge bases")
                    .toString()
            }

        @JavascriptInterface
        fun saveImaKnowledgeSelection(itemsJson: String): String =
            runCatching {
                yingImaClient.saveKnowledgeSelection(
                    JSONArray(itemsJson.ifBlank { "[]" }),
                ).toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("error", error.message ?: "Could not save IMA knowledge selection")
                    .toString()
            }

        @JavascriptInterface
        fun clearImaCredentials(): String {
            yingImaCredentials.clear()
            return yingImaClient.status().toString()
        }

        @JavascriptInterface
        fun saveTavilyKey(apiKey: String): String =
            runCatching {
                yingTavilyCredentials.save(apiKey)
                JSONObject(
                    yingSearchProviderKeys.setPreferred("tavily")
                        .toString(),
                ).put("configured", true).toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("configured", false)
                    .put("error", error.message ?: "Could not save Tavily")
                    .toString()
            }

        @JavascriptInterface
        fun testTavilyConnection(): String =
            runCatching {
                yingTavilyClient.testConnection().toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("connected", false)
                    .put("error", error.message ?: "Tavily test failed")
                    .toString()
            }

        @JavascriptInterface
        fun clearTavilyKey(): String {
            yingTavilyCredentials.clear()
            yingSearchProviderKeys.setPreferred("duckduckgo")
            return JSONObject(
                yingSearchProviderKeys.status().toString(),
            ).put("configured", false).toString()
        }

        @JavascriptInterface
        fun saveYingSearchProviderKey(
            provider: String,
            apiKey: String,
        ): String = runCatching {
            yingSearchProviderKeys.save(provider, apiKey)
            yingSearchProviderKeys.setPreferred(provider).toString()
        }.getOrElse { error ->
            JSONObject()
                .put("error", error.message.orEmpty())
                .toString()
        }

        @JavascriptInterface
        fun testYingSearchProvider(provider: String): String =
            runCatching {
                val id = provider.trim().lowercase()
                val client: YingWebSearchProvider = when (id) {
                    "exa" -> yingExaClient
                    "parallel" -> yingParallelClient
                    else -> throw IllegalArgumentException(
                        "Unknown search provider.",
                    )
                }
                client.search("search provider connection test", 1)
                    .put("provider", id)
                    .put("connected", true)
                    .toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("connected", false)
                    .put("error", error.message.orEmpty())
                    .toString()
            }

        @JavascriptInterface
        fun clearYingSearchProviderKey(provider: String): String {
            yingSearchProviderKeys.clear(provider)
            if (
                yingSearchProviderKeys.preferred()
                    .equals(provider, ignoreCase = true)
            ) {
                yingSearchProviderKeys.setPreferred("duckduckgo")
            }
            return yingSearchProviderKeys.status().toString()
        }

        @JavascriptInterface
        fun setYingSearchPreferredProvider(provider: String): String =
            runCatching {
                yingSearchProviderKeys.setPreferred(provider).toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("error", error.message.orEmpty())
                    .toString()
            }

        @JavascriptInterface
        fun saveTelegramBot(
            botToken: String,
            botUsername: String,
            chatId: String,
        ): String = runCatching {
            yingTelegramCredentials.save(
                botToken,
                botUsername,
                chatId,
            )
            telegramStatus().toString()
        }.getOrElse { error ->
            JSONObject()
                .put("configured", false)
                .put("error", error.message ?: "Could not save Telegram")
                .toString()
        }

        @JavascriptInterface
        fun testTelegramConnection(): String =
            runCatching {
                yingTelegramClient.testConnection()
                telegramStatus().put("connected", true).toString()
            }.getOrElse { error ->
                JSONObject()
                    .put("connected", false)
                    .put("error", error.message ?: "Telegram test failed")
                    .toString()
            }

        @JavascriptInterface
        fun linkTelegramChat(): String =
            runCatching {
                val discovered = runCatching {
                    yingTelegramClient.discoverChat()
                }.getOrElse { error ->
                    val candidate = yingTelegramState.candidateChat()
                        ?: throw error
                    yingTelegramCredentials.updateChat(
                        candidate.optString("chatId"),
                        candidate.optString("chatType"),
                        candidate.optString("chatTitle"),
                    )
                    telegramStatus()
                        .put("chatId", candidate.optString("chatId"))
                        .put(
                            "chatName",
                            candidate.optString("chatTitle"),
                        )
                }
                discovered.toString()
            }.getOrElse { error ->
                telegramStatus()
                    .put("error", error.message ?: "Could not link Telegram")
                    .toString()
            }

        @JavascriptInterface
        fun setYingTelegramEnabled(enabled: Boolean): String =
            runCatching {
                if (enabled) {
                    yingTelegramState.setEnabled(true)
                    YingTelegramService.start(this@JournalMainActivity)
                } else {
                    yingTelegramState.setEnabled(false)
                    YingTelegramService.stop(this@JournalMainActivity)
                }
                telegramStatus().toString()
            }.getOrElse { error ->
                telegramStatus()
                    .put("error", error.message ?: "Could not update Telegram")
                    .toString()
            }

        @JavascriptInterface
        fun clearTelegramBot(): String {
            YingTelegramService.stop(this@JournalMainActivity)
            yingTelegramCredentials.clear()
            yingTelegramState.setEnabled(false)
            yingTelegramState.setError("")
            return telegramStatus().toString()
        }

        private fun telegramStatus(): JSONObject {
            val runtime = yingTelegramState.status()
            return yingTelegramClient.status()
                .put("agents", YingTelegramAgentCatalog.asJson())
                .put("enabled", runtime.optBoolean("enabled", false))
                .put("lastError", runtime.optString("lastError"))
                .put("updateOffset", runtime.optLong("offset", 0L))
                .put(
                    "candidateChatAvailable",
                    runtime.optString("candidateChatId").isNotBlank(),
                )
                .put("stateUpdatedAt", runtime.optLong("updatedAt", 0L))
                .put(
                    "pendingDelegations",
                    yingTelegramDelegations.status()
                        .optInt("pending", 0),
                )
        }

        @JavascriptInterface
        fun saveYingPersonalDocument(kind: String, text: String): Boolean =
            runCatching {
                when (kind) {
                    "agent", "identity" ->
                        yingPersonalContextStore.updateIdentity(text)
                    "user", "profile" ->
                        yingPersonalContextStore.updateProfile(text)
                    "experience" ->
                        yingPersonalContextStore.updateExperience(text)
                    else -> throw IllegalArgumentException(
                        "Unknown personal document.",
                    )
                }
                true
            }.getOrDefault(false)

        @JavascriptInterface
        fun saveYingExperienceRule(
            id: String,
            text: String,
            taskTypesJson: String,
            enabled: Boolean,
        ): Boolean = runCatching {
            val taskTypes = JSONArray(
                taskTypesJson.ifBlank { "[]" },
            ).let { array ->
                buildList {
                    for (index in 0 until array.length()) {
                        array.optString(index)
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }
            }
            if (id.isBlank()) {
                yingPersonalContextStore.rememberExperience(
                    text,
                    taskTypes,
                    sourceRunId = "profile-panel",
                )
            } else {
                yingPersonalContextStore.updateExperienceRule(
                    id,
                    text,
                    taskTypes,
                    enabled,
                )
            }
            scheduleSafetyBackup()
            true
        }.getOrDefault(false)

        @JavascriptInterface
        fun removeYingExperienceRule(id: String): Boolean =
            runCatching {
                yingPersonalContextStore.removeExperience(id)
                scheduleSafetyBackup()
                true
            }.getOrDefault(false)

        @JavascriptInterface
        fun updateYingMemory(
            id: String,
            text: String,
            importance: Int,
        ): Boolean = runCatching {
            yingPersonalContextStore.update(id, text, importance)
            true
        }.getOrDefault(false)

        @JavascriptInterface
        fun confirmYingMemory(id: String): Boolean = runCatching {
            yingPersonalContextStore.confirm(id).also { confirmed ->
                if (confirmed) scheduleSafetyBackup()
            }
        }.getOrDefault(false)

        @JavascriptInterface
        fun reviewYingMemories(): String = runCatching {
            val report = yingMemoryReviewService.review(6)
            val checked = report.optJSONObject("summary")
                ?.optInt("checked", 0) ?: 0
            if (checked > 0) {
                scheduleSafetyBackup()
            }
            report.toString()
        }.getOrDefault("")

        @JavascriptInterface
        fun mergeYingMemories(keepId: String, removeId: String): Boolean =
            runCatching {
                yingPersonalContextStore.mergeConfirmed(
                    keepId,
                    removeId,
                )
                scheduleSafetyBackup()
                true
            }.getOrDefault(false)

        @JavascriptInterface
        fun previewYingMemoryConsolidation(): String = runCatching {
            yingPersonalContextStore.previewConsolidation().toString()
        }.getOrElse {
            JSONObject()
                .put("error", "Memory consolidation preview failed.")
                .toString()
        }

        @JavascriptInterface
        fun applyYingMemoryConsolidation(requestJson: String): String =
            runCatching {
                val result = yingPersonalContextStore
                    .applyConsolidation(JSONObject(requestJson))
                if (result.optBoolean("ok", false)) {
                    scheduleSafetyBackup()
                }
                result.toString()
            }.getOrElse {
                JSONObject()
                    .put("ok", false)
                    .put(
                        "error",
                        "Memory consolidation could not be applied.",
                    )
                    .toString()
            }

        @JavascriptInterface
        fun undoYingMemoryConsolidation(): String = runCatching {
            val result = yingPersonalContextStore.undoConsolidation()
            if (result.optBoolean("ok", false)) {
                scheduleSafetyBackup()
            }
            result.toString()
        }.getOrElse {
            JSONObject()
                .put("ok", false)
                .put("error", "Memory consolidation undo failed.")
                .toString()
        }

        @JavascriptInterface
        fun addYingMemory(
            category: String,
            text: String,
            importance: Int,
        ): Boolean = runCatching {
            yingPersonalContextStore.remember(
                category,
                text,
                source = "profile-panel",
                importance = importance,
            )
            true
        }.getOrDefault(false)

        @JavascriptInterface
        fun forgetYingMemory(id: String): Boolean = runCatching {
            yingPersonalContextStore.retract(id).also { retracted ->
                if (retracted) scheduleSafetyBackup()
            }
        }.getOrDefault(false)

        @JavascriptInterface
        fun installYingSkill(bundleJson: String, digest: String) {
            runYingExtensionAction("skill_install") {
                yingSkillStore.install(bundleJson, digest)
            }
        }

        @JavascriptInterface
        fun installYingCatalogSkill(id: String) {
            runYingExtensionAction("skill_install") {
                yingSkillStore.install(
                    YingSkillCatalog.bundle(id).toString(),
                    permissionsApproved = true,
                )
            }
        }

        @JavascriptInterface
        fun searchYingSkillMarketplace(query: String) {
            val activity = this@JournalMainActivity
            activity.yingToolExecutor.execute {
                val result = runCatching {
                    activity.yingSkillSourceInstaller.search(query)
                }
                activity.mainHandler.post {
                    activity.emit(
                        "onYingSkillMarketplace",
                        JSONObject()
                            .put("query", query)
                            .put(
                                "items",
                                result.getOrNull() ?: JSONArray(),
                            )
                            .put(
                                "error",
                                result.exceptionOrNull()
                                    ?.message
                                    .orEmpty(),
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun installYingSkillFromGithub(repo: String) {
            runYingExtensionAction("skill_install_github") {
                val bundle = yingSkillSourceInstaller.install(repo)
                yingSkillStore.install(
                    bundle.toString(),
                    permissionsApproved = true,
                )
                    .put("sourceUrl", bundle.optString("sourceUrl"))
                    .put("description", bundle.optString("description"))
            }
        }

        @JavascriptInterface
        fun inspectYingSkillRepository(repo: String) {
            val activity = this@JournalMainActivity
            activity.yingToolExecutor.execute {
                val result = runCatching {
                    activity.yingSkillSourceInstaller.inspect(repo)
                }
                activity.mainHandler.post {
                    activity.emit(
                        "onYingSkillRepoInspection",
                        JSONObject()
                            .put("repo", repo)
                            .put(
                                "candidates",
                                result.getOrNull()
                                    ?.optJSONArray("candidates")
                                    ?: JSONArray(),
                            )
                            .put(
                                "truncated",
                                result.getOrNull()
                                    ?.optBoolean("truncated")
                                    ?: false,
                            )
                            .put(
                                "error",
                                result.exceptionOrNull()
                                    ?.message
                                    .orEmpty(),
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun installYingSkillFromGithubPath(
            repo: String,
            path: String,
            commit: String,
            digest: String,
        ) {
            runYingExtensionAction("skill_install_github") {
                val bundle = yingSkillSourceInstaller.install(
                    repo,
                    path,
                    commit,
                    digest,
                )
                yingSkillStore.install(
                    bundle.toString(),
                    permissionsApproved = true,
                )
                    .put("sourceUrl", bundle.optString("sourceUrl"))
                    .put("sourcePath", bundle.optString("sourcePath"))
                    .put("sourceCommit", bundle.optString("sourceCommit"))
                    .put("sourceRef", bundle.optString("sourceRef"))
                    .put("description", bundle.optString("description"))
            }
        }

        @JavascriptInterface
        fun setYingSkillEnabled(id: String, enabled: Boolean) {
            runYingExtensionAction("skill_toggle") {
                yingSkillStore.setEnabled(id, enabled)
            }
        }

        @JavascriptInterface
        fun removeYingSkill(id: String) {
            runYingExtensionAction("skill_remove") {
                yingSkillStore.remove(id)
                JSONObject().put("removed", id)
            }
        }

        @JavascriptInterface
        fun revokeYingSkill(id: String) {
            runYingExtensionAction("skill_revoke") {
                yingSkillStore.revoke(id)
            }
        }

        @JavascriptInterface
        fun installYingMcpServer(
            name: String,
            url: String,
            headersJson: String,
            credentialPurpose: String,
        ) {
            runYingExtensionAction("mcp_install") {
                val headers = headersJson.trim().takeIf(String::isNotBlank)
                    ?.let(::JSONObject)
                    ?: JSONObject()
                val before = yingMcpStore.snapshotState()
                try {
                    val installed = yingMcpStore.install(
                        name,
                        url,
                        headers,
                        credentialPurpose,
                    )
                    val id = installed.optString("id")
                    val server = yingMcpStore.servers()
                        .firstOrNull { it.id == id }
                        ?: throw IllegalStateException(
                            "Installed MCP server is unavailable.",
                        )
                    val catalog = yingMcpClient.refreshCatalog(server)
                    yingMcpStore.updateCatalog(
                        id,
                        catalog.getJSONArray("tools"),
                        catalog.getJSONArray("resources"),
                        catalog.getJSONArray("prompts"),
                    ).put("catalog", catalog)
                } catch (error: Exception) {
                    yingMcpStore.restoreState(before)
                    throw error
                }
            }
        }

        @JavascriptInterface
        fun beginYingMcpOAuth(
            name: String,
            url: String,
            clientId: String,
        ) {
            startYingMcpOAuth("mcp_oauth_started") {
                yingMcpOAuthManager.begin(name, url, clientId)
            }
        }

        @JavascriptInterface
        fun authorizeYingMcpServer(id: String) {
            startYingMcpOAuth("mcp_oauth_started") {
                val server = yingMcpStore.servers()
                    .firstOrNull { it.id == id }
                    ?: throw IllegalArgumentException(
                        "MCP server is not installed.",
                    )
                require(server.enabled && !server.revoked) {
                    "MCP server is disabled or revoked."
                }
                yingMcpOAuthManager.begin(id)
            }
        }

        @JavascriptInterface
        fun refreshYingMcpServer(id: String) {
            runYingExtensionAction("mcp_refresh") {
                val server = yingMcpStore.servers()
                    .firstOrNull { it.id == id && it.enabled && !it.revoked }
                    ?: throw IllegalArgumentException(
                        "MCP server is not enabled.",
                    )
                val catalog = yingMcpClient.refreshCatalog(server)
                yingMcpStore.updateCatalog(
                    id,
                    catalog.getJSONArray("tools"),
                    catalog.getJSONArray("resources"),
                    catalog.getJSONArray("prompts"),
                ).put("catalog", catalog)
            }
        }

        @JavascriptInterface
        fun setYingMcpEnabled(id: String, enabled: Boolean) {
            runYingExtensionAction("mcp_toggle") {
                yingMcpStore.setEnabled(id, enabled)
            }
        }

        @JavascriptInterface
        fun removeYingMcpServer(id: String) {
            runYingExtensionAction("mcp_remove") {
                yingMcpStore.remove(id)
                JSONObject().put("removed", id)
            }
        }

        @JavascriptInterface
        fun revokeYingMcpServer(id: String) {
            runYingExtensionAction("mcp_revoke") {
                yingMcpStore.revoke(id)
            }
        }

        @JavascriptInterface
        fun readYingMcpResource(serverId: String, uri: String) {
            runYingMcpSelection("resource") {
                val server = yingMcpStore.servers()
                    .firstOrNull { it.id == serverId && it.enabled }
                    ?: throw IllegalArgumentException(
                        "MCP server is not enabled.",
                    )
                val result = yingMcpClient.readResource(server, uri)
                val contents = result.optJSONArray("contents")
                    ?: JSONArray()
                val text = buildList {
                    for (index in 0 until contents.length()) {
                        val item = contents.optJSONObject(index) ?: continue
                        item.optString("text").takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }.joinToString("\n\n")
                require(text.isNotBlank()) {
                    "This MCP resource has no readable text."
                }
                val resource = (0 until server.resources.length())
                    .mapNotNull { server.resources.optJSONObject(it) }
                    .firstOrNull { it.optString("uri") == uri }
                val title = resource?.optString("title")
                    ?.takeIf(String::isNotBlank)
                    ?: resource?.optString("name")
                        ?.takeIf(String::isNotBlank)
                    ?: uri.substringAfterLast('/').ifBlank {
                        "MCP resource"
                    }
                val ingested = yingKnowledgeStore.ingest(
                    title = title,
                    path = "mcp://${server.id}/$uri",
                    mimeType = resource?.optString("mimeType")
                        ?.ifBlank { "text/plain" }
                        ?: "text/plain",
                    text = text,
                )
                JSONObject()
                    .put("kind", "resource")
                    .put("serverId", server.id)
                    .put("label", title)
                    .put("uri", uri)
                    .put("sourceId", ingested.optJSONObject("source")
                        ?.optString("id")
                        .orEmpty())
                    .put(
                        "message",
                        "Added to Ying knowledge: $title",
                    )
            }
        }

        @JavascriptInterface
        fun loadYingMcpPrompt(
            serverId: String,
            name: String,
            argumentsJson: String,
        ) {
            runYingMcpSelection("prompt") {
                val server = yingMcpStore.servers()
                    .firstOrNull { it.id == serverId && it.enabled }
                    ?: throw IllegalArgumentException(
                        "MCP server is not enabled.",
                    )
                val arguments = argumentsJson.trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::JSONObject)
                    ?: JSONObject()
                val result = yingMcpClient.getPrompt(
                    server,
                    name,
                    arguments,
                )
                val messages = result.optJSONArray("messages")
                    ?: JSONArray()
                val text = buildList {
                    for (index in 0 until messages.length()) {
                        val content = messages.optJSONObject(index)
                            ?.optJSONObject("content")
                            ?: continue
                        content.optString("text")
                            .takeIf(String::isNotBlank)
                            ?.let(::add)
                    }
                }.joinToString("\n\n")
                require(text.isNotBlank()) {
                    "This MCP prompt has no readable text."
                }
                JSONObject()
                    .put("kind", "prompt")
                    .put("serverId", server.id)
                    .put("label", result.optString("description", name))
                    .put("text", text)
            }
        }

        private fun runYingMcpSelection(
            kind: String,
            block: () -> JSONObject,
        ) {
            val activity = this@JournalMainActivity
            activity.yingToolExecutor.execute {
                val result = runCatching(block)
                activity.mainHandler.post {
                    activity.emit(
                        "onYingMcpSelection",
                        result.getOrElse {
                            JSONObject()
                                .put("kind", kind)
                                .put("error", it.message.orEmpty())
                        },
                    )
                }
            }
        }

        private fun startYingMcpOAuth(
            action: String,
            block: () -> JSONObject,
        ) {
            val activity = this@JournalMainActivity
            activity.yingToolExecutor.execute {
                val result = runCatching(block)
                activity.mainHandler.post {
                    val opened = result.mapCatching { item ->
                        val authorizationUrl =
                            item.getString("authorizationUrl")
                        activity.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(authorizationUrl),
                            ).addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY),
                        )
                        item
                    }
                    activity.emit(
                        "onYingExtensions",
                        JSONObject()
                            .put("action", action)
                            .put("ok", opened.isSuccess)
                            .put(
                                "item",
                                opened.getOrNull() ?: JSONObject.NULL,
                            )
                            .put(
                                "error",
                                opened.exceptionOrNull()
                                    ?.message
                                    .orEmpty(),
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun createYingDocument(
            format: String,
            path: String,
            title: String,
            body: String,
        ): String = runCatching {
            val arguments = JSONObject()
                .put("format", format)
                .put("path", path)
                .put("title", title)
                .put("body", body)
            yingDocumentTools.execute(
                YingValidatedToolCall(
                    YingToolCall(
                        "bridge-document",
                        "document_create",
                        arguments,
                    ),
                    YingToolEffect.ARTIFACT,
                ),
            ).toString()
        }.getOrElse {
            JSONObject()
                .put("error", it.message.orEmpty())
                .toString()
        }

        @JavascriptInterface
        fun executeYingDocumentTool(
            tool: String,
            argumentsJson: String,
        ): String = runCatching {
            require(tool in YingDocumentTools.TOOL_NAMES) {
                "Unsupported document tool."
            }
            val validated = YingToolRegistry.validate(
                YingToolCall(
                    "bridge-document-tool",
                    tool,
                    argumentsJson.trim()
                        .takeIf(String::isNotBlank)
                        ?.let(::JSONObject)
                        ?: JSONObject(),
                ),
            )
            yingDocumentTools.execute(validated).toString()
        }.getOrElse {
            Log.e(
                "YingDocumentBridge",
                "Structured document tool failed.",
                it,
            )
            JSONObject()
                .put("error", it.message.orEmpty())
                .toString()
        }

        private fun runYingExtensionAction(
            action: String,
            block: () -> JSONObject,
        ) {
            val activity = this@JournalMainActivity
            activity.yingToolExecutor.execute {
                val result = runCatching(block)
                activity.mainHandler.post {
                    activity.emit(
                        "onYingExtensions",
                        JSONObject()
                            .put("action", action)
                            .put("ok", result.isSuccess)
                            .put(
                                "item",
                                result.getOrNull() ?: JSONObject.NULL,
                            )
                            .put(
                                "error",
                                result.exceptionOrNull()
                                    ?.message
                                    .orEmpty(),
                            ),
                    )
                }
            }
        }

        @JavascriptInterface
        fun createYingKnowledgeCollection(
            name: String,
            instructions: String,
        ): String = runCatching {
            yingKnowledgeStore.createCollection(name, instructions).toString()
        }.getOrElse {
            JSONObject().put("error", it.message.orEmpty()).toString()
        }

        @JavascriptInterface
        fun importYingWorkspaceFile(relativePath: String) {
            mainHandler.post {
                this@JournalMainActivity.importYingWorkspaceFile(
                    relativePath,
                )
            }
        }

        @JavascriptInterface
        fun shareYingWorkspaceFile(relativePath: String) {
            mainHandler.post {
                this@JournalMainActivity.shareYingWorkspaceFile(
                    relativePath,
                    open = false,
                )
            }
        }

        @JavascriptInterface
        fun openYingWorkspaceFile(relativePath: String) {
            mainHandler.post {
                this@JournalMainActivity.shareYingWorkspaceFile(
                    relativePath,
                    open = true,
                )
            }
        }

        @JavascriptInterface
        fun cancelYingRuntimeTask(requestId: String) {
            yingCoordinator.cancel(requestId)
        }

        @JavascriptInterface
        fun loadEditorDraft(draftId: String): String =
            this@JournalMainActivity.loadEditorDraft(draftId)

        @JavascriptInterface
        fun readEditorDraft(draftId: String): String =
            this@JournalMainActivity.loadEditorDraft(draftId)

        @JavascriptInterface
        fun isEditorDraftDiscarded(draftId: String): Boolean =
            this@JournalMainActivity.isEditorDraftDiscarded(draftId)

        @JavascriptInterface
        fun listEditorDrafts(): String =
            this@JournalMainActivity.listEditorDrafts()

        @JavascriptInterface
        fun trashEditorDraft(draftId: String): Boolean =
            this@JournalMainActivity.trashEditorDraft(draftId)

        @JavascriptInterface
        fun trashAllEditorDrafts(): String =
            this@JournalMainActivity.trashAllEditorDrafts()

        @JavascriptInterface
        fun restoreEditorDraft(draftId: String): Boolean =
            this@JournalMainActivity.restoreEditorDraft(draftId)

        @JavascriptInterface
        fun removeEditorDraft(draftId: String) {
            this@JournalMainActivity.deleteEditorDraft(draftId)
        }

        @JavascriptInterface
        fun loadJournalCustomCss(): String =
            this@JournalMainActivity.loadJournalCustomCss()

        @JavascriptInterface
        fun loadJournalAppearance(): String =
            this@JournalMainActivity.loadJournalAppearance()

        @JavascriptInterface
        fun saveJournalAppearance(payload: String): String =
            this@JournalMainActivity.saveJournalAppearance(payload)

        @JavascriptInterface
        fun resetJournalAppearance(): String =
            this@JournalMainActivity.resetJournalAppearance()

        @JavascriptInterface
        fun saveJournalCustomCss(css: String, requestId: String) {
            this@JournalMainActivity.saveJournalCustomCss(css, requestId)
        }

        @JavascriptInterface
        fun resetJournalCustomCss(requestId: String) {
            this@JournalMainActivity.resetJournalCustomCss(requestId)
        }

        @JavascriptInterface
        fun loadJournalWritingPrompts(): String = writingPromptStore.load()

        @JavascriptInterface
        fun saveJournalWritingPrompts(promptPackJson: String): String =
            writingPromptStore.save(promptPackJson)

        @JavascriptInterface
        fun deleteEditorDraft(draftId: String) {
            this@JournalMainActivity.deleteEditorDraft(draftId)
        }

        @JavascriptInterface
        fun submitEditorEntry(
            body: String,
            tagsJson: String,
            draftFilesJson: String,
            requestId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.submitEditorEntry(
                    body,
                    tagsJson,
                    draftFilesJson,
                    requestId,
                )
            }
        }

        @JavascriptInterface
        fun submitEditorEntryHtml(
            body: String,
            bodyHtml: String,
            tagsJson: String,
            draftFilesJson: String,
            requestId: String,
            themeId: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.submitEditorEntryHtml(
                    body,
                    bodyHtml,
                    tagsJson,
                    draftFilesJson,
                    requestId,
                    themeId,
                )
            }
        }

        @JavascriptInterface
        fun submitEditorEntryHtmlDocument(
            body: String,
            bodyHtml: String,
            tagsJson: String,
            draftFilesJson: String,
            requestId: String,
            themeId: String,
            bodyDocumentJson: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.submitEditorEntryHtml(
                    body,
                    bodyHtml,
                    tagsJson,
                    draftFilesJson,
                    requestId,
                    themeId,
                    bodyDocumentJson,
                )
            }
        }

        @JavascriptInterface
        fun understandJournalEntry(
            entryId: String,
            cloud: Boolean,
            requestId: String,
        ) {
            this@JournalMainActivity.understandJournalEntry(
                entryId,
                cloud,
                requestId,
            )
        }

        @JavascriptInterface
        fun planJournalEdit(
            snapshotJson: String,
            command: String,
            requestId: String,
        ) {
            this@JournalMainActivity.planJournalEdit(
                snapshotJson,
                command,
                requestId,
            )
        }

        @JavascriptInterface
        fun planJournalLayout(
            requestJson: String,
            requestId: String,
        ) {
            this@JournalMainActivity.planJournalLayout(
                requestJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun captureJournalStyle(url: String, requestId: String) {
            this@JournalMainActivity.captureJournalStyle(url, requestId)
        }

        @JavascriptInterface
        fun lookupDictionary(term: String, requestId: String) {
            this@JournalMainActivity.lookupDictionary(term, requestId)
        }

        @JavascriptInterface
        fun lookupEncyclopedia(
            term: String,
            source: String,
            requestId: String,
        ) {
            this@JournalMainActivity.lookupEncyclopedia(
                term,
                source,
                requestId,
            )
        }

        @JavascriptInterface
        fun pickJournalStyleReference(
            name: String,
            scope: String,
            requestId: String,
        ) {
            this@JournalMainActivity.pickJournalStyleReference(
                name,
                scope,
                requestId,
            )
        }

        @JavascriptInterface
        fun searchJournalPlaces(query: String, requestId: String) {
            this@JournalMainActivity.searchJournalPlaces(
                query,
                requestId,
            )
        }

        @JavascriptInterface
        fun captureCurrentPlace(requestId: String) {
            mainHandler.post {
                this@JournalMainActivity.captureCurrentPlace(requestId)
            }
        }

        @JavascriptInterface
        fun setJournalEntryLocation(
            entryId: String,
            placeJson: String,
            requestId: String,
        ) {
            this@JournalMainActivity.setJournalEntryLocation(
                entryId,
                placeJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun setJournalEntryHighlight(
            entryId: String,
            selectionJson: String,
            requestId: String,
        ) {
            this@JournalMainActivity.setJournalEntryHighlight(
                entryId,
                selectionJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun clearJournalEntryLocation(entryId: String, requestId: String) {
            this@JournalMainActivity.clearJournalEntryLocation(
                entryId,
                requestId,
            )
        }

        @JavascriptInterface
        fun loadJournalRoute(entryId: String, requestId: String) {
            this@JournalMainActivity.loadJournalRoute(entryId, requestId)
        }

        @JavascriptInterface
        fun discoverJournalRoutePlaces(routeJson: String, requestId: String) {
            this@JournalMainActivity.discoverJournalRoutePlaces(
                routeJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun loadJournalAmapConfig(requestId: String) {
            this@JournalMainActivity.loadJournalAmapConfig(requestId)
        }

        @JavascriptInterface
        fun deleteJournalRoute(entryId: String) {
            this@JournalMainActivity.deleteJournalRoute(entryId)
        }

        @JavascriptInterface
        fun chooseJournalRouteSource(entryId: String, rideDate: String) {
            this@JournalMainActivity.chooseJournalRouteSource(
                entryId,
                rideDate,
            )
        }

        @JavascriptInterface
        fun pickJournalGpx(entryId: String, requestId: String) {
            this@JournalMainActivity.pickJournalGpx(entryId, requestId)
        }

        @JavascriptInterface
        fun confirmRemoveJournalPlace(entryId: String) {
            this@JournalMainActivity.confirmRemoveJournalPlace(entryId)
        }

        @JavascriptInterface
        fun loadJournalStaticMap(placeJson: String, requestId: String) {
            this@JournalMainActivity.loadJournalStaticMap(
                placeJson,
                requestId,
            )
        }

        @JavascriptInterface
        fun openJournalPlaceInAmap(placeJson: String, mode: String) {
            this@JournalMainActivity.openJournalPlaceInAmap(
                placeJson,
                mode,
            )
        }

        @JavascriptInterface
        fun openJournalRouteInAmap(routeJson: String) {
            mainHandler.post {
                this@JournalMainActivity.openJournalRouteInAmap(routeJson)
            }
        }

        @JavascriptInterface
        fun scheduleActionReminder(title: String, dueAt: String) {
            mainHandler.post {
                this@JournalMainActivity.scheduleActionReminder(
                    title,
                    dueAt,
                )
            }
        }

        @JavascriptInterface
        fun counselJournal(messagesJson: String, cloud: Boolean) {
            this@JournalMainActivity.counselJournal(messagesJson, cloud)
        }

        @JavascriptInterface
        fun listRecycleBin() {
            this@JournalMainActivity.showRecycleBin()
        }

        @JavascriptInterface
        fun restoreRecycleEntry(entryId: String) {
            this@JournalMainActivity.restoreRecycleEntry(entryId)
        }

        @JavascriptInterface
        fun extractImageText(
            id: String,
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            mainHandler.post {
                this@JournalMainActivity.extractImageText(
                    id,
                    path,
                    fileName,
                    mimeType,
                )
            }
        }

        @JavascriptInterface
        fun downloadLocalFile(
            path: String,
            fileName: String,
            mimeType: String,
        ) {
            this@JournalMainActivity.downloadLocalFile(
                path,
                fileName,
                mimeType,
            )
        }

        @JavascriptInterface
        fun downloadAttachment(
            id: String,
            fileName: String,
            mimeType: String,
        ) {
            this@JournalMainActivity.downloadRemoteAttachment(
                id,
                fileName,
                mimeType,
            )
        }

        @JavascriptInterface
        fun deleteEntry(entryId: String, attachmentId: String) {
            deleteJournalEntry(entryId, attachmentId)
        }

        @JavascriptInterface
        fun transcribeAudio(attachmentId: String, localPath: String) {
            transcribeJournalAudio(attachmentId, localPath)
        }

        @JavascriptInterface
        fun originalTranscript(
            attachmentId: String,
            localPath: String,
            requestId: String,
        ) {
            requestOriginalTranscript(
                attachmentId,
                localPath,
                requestId,
            )
        }

        @JavascriptInterface
        fun refineAudio(attachmentId: String, localPath: String) {
            refineJournalAudio(attachmentId, localPath)
        }

        @JavascriptInterface
        fun stopAudio() {
            mainHandler.post { stopJournalPlayback() }
        }

        @JavascriptInterface
        fun pauseAudio() {
            pauseJournalPlayback()
        }

        @JavascriptInterface
        fun resumeAudio() {
            resumeJournalPlayback()
        }

        @JavascriptInterface
        fun seekAudio(positionMs: Double) {
            seekJournalPlayback(positionMs)
        }

        @JavascriptInterface
        fun skipAudio(deltaMs: Int) {
            skipJournalPlayback(deltaMs)
        }

        @JavascriptInterface
        fun setAudioPlaybackSpeed(speed: Float) {
            setJournalPlaybackSpeed(speed)
        }

        @JavascriptInterface
        fun discardDraft() {
            synchronized(draftLock) { draftFiles.clear() }
            emit("onDraft", draftPayload(""))
        }

        @JavascriptInterface
        fun removeDraftFile(path: String) {
            mainHandler.post {
                this@JournalMainActivity.removeDraftFile(path)
            }
        }

        @JavascriptInterface
        fun fetchVideoAttachment(
            id: String,
            fileName: String,
            mimeType: String,
        ) {
            this@JournalMainActivity.fetchVideoAttachment(
                id,
                fileName,
                mimeType,
            )
        }

        @JavascriptInterface
        fun loadVideoThumbnail(
            id: String,
            requestId: String,
            localPath: String,
        ) {
            this@JournalMainActivity.loadVideoThumbnail(
                id,
                requestId,
                localPath,
            )
        }

        @JavascriptInterface
        fun prepareImageViewer(
            id: String,
            localPath: String,
        ) {
            this@JournalMainActivity.prepareImageViewer(
                id,
                localPath,
            )
        }

        @JavascriptInterface
        fun fetchAttachment(id: String) {
            mediaCache.find(id)?.let { cached ->
                val display = mediaCache.findTimelineDisplay(id)
                    ?: cached
                emit(
                    "onAttachment",
                    JSONObject()
                        .put("id", id)
                        .put("localPath", display.absolutePath)
                        .put("originalPath", cached.absolutePath),
                )
                return
            }
            if (isPhoneLocalAttachmentId(id)) return
            downloadRemoteAttachment(
                id = id,
                fileName = "image",
                onSuccess = { file, _ ->
                    emit(
                        "onAttachment",
                        JSONObject()
                            .put("id", id)
                            .put("localPath", file.absolutePath),
                    )
                },
                onFailure = { error ->
                    emit(
                        "onAttachment",
                        JSONObject()
                            .put("id", id)
                            .put("error", error.message.orEmpty()),
                    )
                },
            )
        }

        @JavascriptInterface
        fun repairJournalAttachment(
            id: String,
            fileName: String,
            mimeType: String,
        ) {
            this@JournalMainActivity.repairTimelineAttachment(
                id,
                fileName,
                mimeType,
            )
        }

        @JavascriptInterface
        fun resolveAttachmentPath(
            id: String,
            fileName: String,
        ): String = this@JournalMainActivity.resolveAttachmentPath(
            id,
            fileName,
        )

    }

    companion object {
        private const val TAG = "XiaoyingJournal"
        private const val VOICE_AUDIBLE_RMS = 0.008
        private const val REQUEST_FILES = 41
        private const val REQUEST_AUDIO_PERMISSION = 42
        private const val REQUEST_CAMERA = 43
        private const val REQUEST_EDIT_IMAGE = 44
        private const val REQUEST_NOTIFICATIONS = 45
        private const val REQUEST_BACKUP = 46
        private const val REQUEST_BACKUP_RESTORE = 47
        private const val REQUEST_GPX_ROUTE = 48
        private const val REQUEST_REPAIR_REATTACH = 49
        private const val REQUEST_STYLE_SHEET = 50
        private const val REQUEST_YING_WORKSPACE_IMPORT = 51
        private const val REQUEST_PORTABLE_EXPORT = 52
        private const val REQUEST_LOCATION_PERMISSION = 53
        private const val REQUEST_STYLE_REFERENCE = 54
        private const val REQUEST_PORTABLE_IMPORT = 55
        private const val REQUEST_IMPORT_FOLDER = 56
        private const val REQUEST_MIND_MAP_IMPORT = 57
        private const val APP_LOCK_GRACE_MS = 30_000L
        private const val AUTO_MEMORY_REVIEW_INTERVAL_MS =
            24L * 60L * 60L * 1_000L
        private const val MAX_PORTABLE_IMPORT_BYTES =
            1024L * 1024L * 1024L
        private const val MAX_IMPORT_FOLDER_FILES = 10_000
        private const val MAX_IMPORT_FOLDER_FILE_BYTES =
            20L * 1024 * 1024
        private const val MAX_IMPORT_FOLDER_MEDIA_BYTES =
            100L * 1024 * 1024
        private const val MAX_IMPORT_FOLDER_TOTAL_BYTES =
            1024L * 1024L * 1024L
        private const val AI_IMAGE_MAX_EDGE = 1800
        private const val AI_LOCAL_MAX_EDGE = 2200
        private const val AI_IMAGE_TARGET_BYTES = 6 * 1024 * 1024
        private const val IMAGE_VIEWER_MAX_EDGE = 2048
        private const val MAX_MEDIA_REFERENCE_SCAN_FILES = 1_000
        private const val YING_VOICE_IDLE_TIMEOUT_MS = 45_000L
        private const val YING_VOICE_MAX_SESSION_MS = 300_000L
        private const val YING_VOICE_DAILY_LIMIT_MS = 30L * 60L * 1_000L
        private const val YING_VOICE_WEATHER_CACHE_MS = 3 * 60 * 1_000L
    }
}
