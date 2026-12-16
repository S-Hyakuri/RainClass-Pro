package com.rainclass.pro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rainclass.pro.core.ai.AvailableModelsResult
import com.rainclass.pro.core.ai.ConnectivityTestResult
import com.rainclass.pro.core.ai.LlmStreamOutcome
import com.rainclass.pro.core.ai.StreamCancelSignal
import com.rainclass.pro.core.ai.StreamProgress
import com.rainclass.pro.data.aiAttachmentIdentityKey
import com.rainclass.pro.data.deduplicateAiAttachments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.AiAttachment
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningCapabilities
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.AiWorkspaceMode
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DEFAULT_AI_SESSION_ID
import com.rainclass.pro.core.model.DataSourceMode
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.ExtensionSlotDescriptor
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.LessonEvent
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.PdfExportTask
import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.core.model.ProtocolLogEntry
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SimulatorConfig
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideSourceMode
import com.rainclass.pro.core.model.ThemeMode
import com.rainclass.pro.core.model.ThemePreferences
import com.rainclass.pro.core.model.WebLoginCapture
import com.rainclass.pro.core.pdf.PdfShareHelper
import com.rainclass.pro.core.service.LessonMonitorService
import com.rainclass.pro.data.CoursewareSessionExpiredException
import com.rainclass.pro.data.DashboardSyncResult
import com.rainclass.pro.data.MockRainClassRepository
import com.rainclass.pro.data.RainClassRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MainDestination(val id: String, val label: String) {
    HOME("home", "首页"),
    CLASSROOM("classroom", "课堂"),
    COURSEWARE("courseware", "课件"),
    AI("ai", "AI 伴学"),
}

enum class FullscreenSource {
    CLASSROOM,
    READER,
}

enum class AiOriginKind {
    CLASSROOM,
    READER,
}

enum class DownloadsOrigin {
    COURSEWARE_HUB,
    COURSEWARE_DETAIL,
    SETTINGS,
}

/**
 * Preserves the exact origin slide deck & page snapshot when jumping from Courseware Reader
 * or Classroom Studio into AI Companion, preventing `availableSlides` from falling back to the
 * wrong deck after closing the Reader overlay and enabling 1-tap return to the exact slide page.
 */
data class AiOriginAnchor(
    val kind: AiOriginKind,
    val courseName: String,
    val title: String,
    val slidePageIndex: Int,
    val deck: CoursewareDeck? = null,
    val slidesSnapshot: List<SlideItem> = emptyList(),
)

/**
 * Offline preview scenario switch so the user can inspect 1-live-course (default),
 * 2-concurrent-live-courses, and 0-live-courses (idle) UI states directly on device.
 */
enum class DemoLiveScenario(val label: String) {
    SINGLE("演示: 1门课"),
    MULTI("演示: 2门课"),
    EMPTY("演示: 无课"),
}

enum class SettingsSubPage(val title: String, val subtitle: String) {
    ACCOUNT("账号与雨课堂连接", "雨课堂账号登录、多账号切换与同步"),
    AI_MODELS("AI 模型与 API 密钥", "多模型配置、思考深度与连通测试"),
    ALERTS_MONITOR("课堂提醒与后台监听", "后台监听、自定义提示音与提醒测试"),
    APPEARANCE("外观与主题", "浅色深色模式、动态取色与视觉主题"),
    DIAGNOSTICS("高级设置与诊断", "课件导出参数、本地仿真与脱敏日志"),
}

data class RainClassUiState(
    val selectedDestination: MainDestination = MainDestination.HOME,
    val showSettings: Boolean = false,
    val settingsSubPage: SettingsSubPage? = null,
    val settingsEnteredDirectlyToSubPage: Boolean = false,
    val showLoginOverlay: Boolean = false,
    val loginTargetHost: RainHost = RainHost.CHANGJIANG,
    val isSlideFullscreen: Boolean = false,
    val fullscreenSource: FullscreenSource = FullscreenSource.CLASSROOM,
    val host: RainHost = RainHost.CHANGJIANG,
    val connectionState: ConnectionState = ConnectionState.OFFLINE,
    val themePreferences: ThemePreferences = ThemePreferences(),
    // 0.2.0 Multi-Account & Real Changjiang Data State
    val dataSourceMode: DataSourceMode = DataSourceMode.OFFLINE_DEMO,
    val accounts: List<AccountProfile> = emptyList(),
    val activeAccount: AccountProfile? = null,
    val isSyncingDashboard: Boolean = false,
    val isLoadingMoreFeed: Boolean = false,
    val canLoadMoreFeed: Boolean = true,
    val isSyncingCourseDecks: Boolean = false,
    val serverClockOffsetMs: Long = 0L,
    val liveAccountCourses: List<Course> = emptyList(),
    val liveAccountFeedItems: List<FeedItem> = emptyList(),
    val liveAccountSessions: List<LiveClassSession> = emptyList(),
    val liveAccountDecks: List<CoursewareDeck> = emptyList(),
    // Demo Live Scenario (defaults to typical single live course when signed out / demo mode)
    val demoLiveScenario: DemoLiveScenario = DemoLiveScenario.SINGLE,
    val allDemoCourses: List<Course> = MockRainClassRepository.courses(),
    val demoFeedItems: List<FeedItem> = MockRainClassRepository.feedItems(),
    val allDemoLiveSessions: List<LiveClassSession> = MockRainClassRepository.liveSessions(),
    val demoDecks: List<CoursewareDeck> = MockRainClassRepository.decks(),
    val activeLiveSessionId: String = "sess_calc_live",
    // Courseware Hub (Level 1: Courses -> Level 2: Course Decks / Downloads -> Level 3: HD Reader)
    val openedCoursewareCourseId: String? = null,
    val courseDecksSyncError: String? = null,
    val courseDecksSessionExpired: Boolean = false,
    val deckPreviewThumbnails: Map<String, Map<Int, String>> = emptyMap(),
    val showDownloadsManager: Boolean = false,
    val downloadsOrigin: DownloadsOrigin? = null,
    val selectedDeckIds: Set<String> = emptySet(),
    val selectedDeckFilter: DeckSource? = null,
    val onlyProblemDecks: Boolean = false,
    val pdfDedupEnabled: Boolean = true,
    val pdfTask: PdfExportTask = MockRainClassRepository.initialPdfTask(),
    val pdfQueuedDeckIds: List<String> = emptyList(),
    // Level 3: Native HD Courseware Reader (Coil 3 + Pinch-to-Zoom)
    val readingPosition: ReadingPosition? = null,
    val openedReaderDeck: CoursewareDeck? = null,
    val readerSlides: List<SlideItem> = emptyList(),
    val readerCurrentPageIndex: Int = 1,
    val isLoadingReaderSlides: Boolean = false,
    val readerLoadingStatus: String = "",
    val readerErrorMessage: String? = null,
    val readerSessionExpired: Boolean = false,
    // AI Companion (0.4.2: clean empty defaults, multi-session history, default 10-line collapsed thinking)
    val aiProfiles: List<AiProfile> = emptyList(),
    val activeAiProfileId: String = "",
    val aiMode: AiWorkspaceMode = AiWorkspaceMode.SOLVE,
    val slideSourceMode: SlideSourceMode = SlideSourceMode.TEACHER,
    val aiSessions: List<AiChatSession> = emptyList(),
    val activeAiSessionId: String = DEFAULT_AI_SESSION_ID,
    val aiMessages: List<AiChatMessage> = emptyList(),
    val aiAttachments: List<AiAttachment> = emptyList(),
    val aiDraftBySession: Map<String, String> = emptyMap(),
    val aiContextAnchor: AiOriginAnchor? = null,
    val collapseThinkingEnabled: Boolean = true,
    val expandedThinkingIds: Set<String> = emptySet(),
    val isAiStreaming: Boolean = false,
    // Settings, Notifications & 0.3.0 Live Monitor / Simulator Diagnostics
    val notifyEnabled: Boolean = true,
    val notifyVolume: Float = 0.7f,
    val alertTone: ClassroomAlertTone = ClassroomAlertTone.CRYSTAL_CHIME,
    val backgroundMonitorEnabled: Boolean = false,
    val isMonitorServiceRunning: Boolean = false,
    val protocolDebugLogEnabled: Boolean = false,
    val protocolLogs: List<ProtocolLogEntry> = emptyList(),
    val simulatorConfig: SimulatorConfig = SimulatorConfig(),
    val isConnectingSimulator: Boolean = false,
    val inAppQuizBanner: LessonEvent.ProblemUnlocked? = null,
    val extensionSlots: List<ExtensionSlotDescriptor> = MockRainClassRepository.extensionSlots(),
    val snackbarMessage: String? = null,
) {
    val isLiveAccountMode: Boolean
        get() = dataSourceMode == DataSourceMode.LIVE_ACCOUNT && activeAccount != null

    val isSimulatorSessionActive: Boolean
        get() = isLiveAccountMode && activeAccount?.accountId == RainClassRepository.SIMULATOR_ACCOUNT_ID && simulatorConfig.enabled

    /** Currently active live sessions according to real account or offline demo scenario. */
    val liveSessions: List<LiveClassSession> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (isLiveAccountMode) {
            liveAccountSessions
        } else {
            when (demoLiveScenario) {
                DemoLiveScenario.SINGLE -> allDemoLiveSessions.take(1)
                DemoLiveScenario.MULTI -> allDemoLiveSessions
                DemoLiveScenario.EMPTY -> emptyList()
            }
        }
    }

    /** Courses list with live badges dynamically synchronized to current live sessions. */
    val courses: List<Course> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val base = (if (isLiveAccountMode) liveAccountCourses else allDemoCourses).distinctBy { it.id }
        val liveMap = liveSessions.associateBy { it.classroomId.ifBlank { it.courseId } }
        base.map { course ->
            val cid = course.classroomId.ifBlank { course.id }
            val live = liveMap[cid]
            if (live != null) {
                val hasPending = live.hasActiveProblem && live.submittedOption == null
                course.copy(
                    isLiveNow = true,
                    statusBadge = if (hasPending) "上课中 · 有题" else "上课中",
                    latestNote = "正在讲授：${live.teacherSlide.title} · P${live.teacherSlidePage}",
                )
            } else {
                course.copy(
                    isLiveNow = false,
                    statusBadge = if (course.statusBadge.startsWith("上课中") || course.statusBadge == "已同步") {
                        ""
                    } else {
                        course.statusBadge
                    },
                    latestNote = if (course.latestNote.startsWith("正在讲授") || course.latestNote.startsWith("检测到正在实时授课")) {
                        course.className.ifBlank { course.termName }
                    } else {
                        course.latestNote
                    },
                )
            }
        }
    }

    val feedItems: List<FeedItem>
        get() = if (isLiveAccountMode) liveAccountFeedItems else demoFeedItems

    val decks: List<CoursewareDeck>
        get() = if (isLiveAccountMode) liveAccountDecks else demoDecks

    val activeAiProfile: AiProfile? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        aiProfiles.firstOrNull { it.id == activeAiProfileId } ?: aiProfiles.firstOrNull()
    }

    /** The session currently displayed in Home & Classroom Studio (null when 0 live courses). */
    val activeSession: LiveClassSession? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        liveSessions.firstOrNull { it.sessionId == activeLiveSessionId }
            ?: liveSessions.firstOrNull()
    }

    private val fallbackSession: LiveClassSession
        get() = activeSession ?: allDemoLiveSessions.first()

    val liveCourseName: String
        get() = fallbackSession.courseName

    val liveSlides: List<SlideItem>
        get() = fallbackSession.slides

    val totalSlideCount: Int
        get() = fallbackSession.totalSlideCount

    val teacherSlidePage: Int
        get() = fallbackSession.teacherSlidePage

    val currentSlidePage: Int
        get() = fallbackSession.currentSlidePage

    val followTeacher: Boolean
        get() = fallbackSession.followTeacher

    val hasActiveProblem: Boolean
        get() = activeSession?.hasActiveProblem ?: false

    val activeProblem: ClassroomProblem
        get() = fallbackSession.activeProblem ?: MockRainClassRepository.activeProblem()

    val remainingSeconds: Int
        get() = fallbackSession.remainingSeconds

    val selectedOption: String
        get() = fallbackSession.selectedOption

    val submittedOption: String?
        get() = fallbackSession.submittedOption

    val currentSlide: SlideItem
        get() = fallbackSession.currentSlide

    val teacherSlide: SlideItem
        get() = fallbackSession.teacherSlide

    val currentReaderSlide: SlideItem?
        get() = readerSlides.firstOrNull { it.pageIndex == readerCurrentPageIndex }
            ?: readerSlides.firstOrNull()

    val totalPendingProblemsCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        liveSessions.count { it.hasUnansweredActiveProblem }
    }

    val openedCoursewareCourse: Course? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        openedCoursewareCourseId?.let { id ->
            courses.firstOrNull { it.id == id || it.classroomId == id }
        }
    }

    fun decksForCourse(courseId: String): List<CoursewareDeck> =
        decks.filter { it.courseId == courseId || it.classroomId == courseId }.distinctBy { it.id }

    val filteredCourseDecks: List<CoursewareDeck> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val cid = openedCoursewareCourseId ?: return@lazy emptyList()
        decks.filter { deck ->
            (deck.courseId == cid || deck.classroomId == cid) &&
                (selectedDeckFilter == null || deck.source == selectedDeckFilter) &&
                (!onlyProblemDecks || deck.problemCount > 0)
        }.distinctBy { it.id }
    }

    val downloadedDecks: List<CoursewareDeck> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        decks
            .filter { it.isExportedPdf }
            .distinctBy { it.id }
            .sortedByDescending { if (it.exportedAtMs > 0L) it.exportedAtMs else it.createdAtMs }
    }

    val queuedDownloadDecks: List<CoursewareDeck> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        pdfQueuedDeckIds.mapNotNull { id -> decks.firstOrNull { it.id == id } }.distinctBy { it.id }
    }
}

internal fun deckPreviewCacheKey(accountId: String, deckId: String, revision: Long): String =
    "$accountId:$deckId:$revision"

class MainViewModel(
    private val repository: RainClassRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RainClassUiState())
    val uiState: StateFlow<RainClassUiState> = _uiState.asStateFlow()

    /**
     * Decoupled destination stream so switching tabs only updates the lightweight bottom nav dock
     * and RenderNode graphicsLayer visibility without recomposing RainClassApp / Scaffold / overlays.
     */
    val selectedDestination: StateFlow<MainDestination> = _uiState
        .map { it.selectedDestination }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value.selectedDestination)

    /**
     * Normalized content stream with `selectedDestination` pinned to HOME so tab switches never
     * emit a new top-level state to RainClassApp when no overlays/content changed.
     */
    val contentUiState: StateFlow<RainClassUiState> = _uiState
        .map { it.copy(selectedDestination = MainDestination.HOME) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value.copy(selectedDestination = MainDestination.HOME))

    /**
     * Decoupled 1Hz countdown stream so ticking timers only recompose tiny countdown badges,
     * never triggering full-app recomposition across RainClassApp / NavBar / other tabs.
     */
    private val _countdownSeconds = MutableStateFlow(
        computeCountdownMap(_uiState.value.liveSessions, 0L),
    )
    val countdownSeconds: StateFlow<Map<String, Int>> = _countdownSeconds.asStateFlow()

    private var pdfJob: Job? = null
    private var reconcilePdfJob: Job? = null
    private var coverHydrationJob: Job? = null
    private var accountDataJob: Job? = null
    private var syncDashboardJob: Job? = null
    private var loadMoreFeedJob: Job? = null
    private var syncDecksJob: Job? = null
    private var loadSlidesJob: Job? = null
    private var aiStreamJob: Job? = null
    private var aiSessionMessagesJob: Job? = null
    private val aiSessionSeq = AtomicLong(0L)
    private val aiRequestSeq = AtomicLong(0L)
    private val activeAiRequestId = AtomicLong(0L)
    private val pendingAiDbWrites = java.util.concurrent.atomic.AtomicInteger(0)
    private var activeAiGeneration: ActiveAiGeneration? = null
    private var nextFeedHistoryPage: Int = 1
    private var userForcedDemoMode: Boolean = false
    private var lastAutoSyncedAccountId: String? = null
    private var demoProblemCycleIndex: Int = 0
    private val bookmarkWrites = kotlinx.coroutines.channels.Channel<ReadingPosition>(kotlinx.coroutines.channels.Channel.CONFLATED)

    private data class ActiveAiGeneration(
        val requestId: Long,
        val sessionId: String,
        val userMsgId: String,
        val aiMsgId: String,
        val createdAtMs: Long,
        val historyCountBeforeSend: Int,
        val sessionTitle: String,
        val sessionCreatedAtMs: Long,
        val sessionModelDisplayName: String,
        val sessionModelId: String,
        val sessionProviderId: String,
        val sessionProviderBaseUrl: String,
        val cancelSignal: StreamCancelSignal,
        val job: Job,
    )

    private fun createBlankAiSessionId(): String =
        "ai_sess_${System.currentTimeMillis()}_${aiSessionSeq.incrementAndGet()}"

    init {
        // Cold start always begins on a clean blank AI session; history list only populates directory
        _uiState.update { it.copy(activeAiSessionId = createBlankAiSessionId()) }
        loadPersistedSettings()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            for (position in bookmarkWrites) {
                if (position.owner == uiState.value.readingOwner) {
                    repository?.saveReadingPosition(position.owner, position.revision, position.page)
                }
            }
        }
        observeRealAccountState()
        observeLiveSessionEngine()
        startCountdownTicker()
        observeReadingPosition()
    }

    private fun loadPersistedSettings() {
        val repo = repository ?: return
        val savedProfiles = repo.loadAiProfiles()
        val savedActiveAiId = repo.loadActiveAiProfileId()
            ?.takeIf { id -> savedProfiles.any { it.id == id } }
            ?: savedProfiles.firstOrNull()?.id
            ?: ""
        _uiState.update { state ->
            state.copy(
                themePreferences = repo.loadThemePreferences(),
                notifyEnabled = repo.loadNotifyEnabled(),
                notifyVolume = repo.loadNotifyVolume(),
                alertTone = repo.loadAlertTone(),
                backgroundMonitorEnabled = repo.loadBackgroundMonitorEnabled(),
                protocolDebugLogEnabled = repo.loadProtocolDebugLogEnabled(),
                simulatorConfig = repo.loadSimulatorConfig(),
                collapseThinkingEnabled = repo.loadCollapseThinkingEnabled(),
                pdfDedupEnabled = repo.loadPdfDedupEnabled(),
                aiProfiles = savedProfiles,
                activeAiProfileId = savedActiveAiId,
            )
        }
        viewModelScope.launch {
            repo.observeAiSessions().collect { sessions ->
                // History subscription only updates directory; active session is determined by explicit entry events
                _uiState.update { it.copy(aiSessions = sessions) }
            }
        }
    }

    private fun observeActiveAiSessionMessages(sessionId: String) {
        val repo = repository ?: return
        aiSessionMessagesJob?.cancel()
        aiSessionMessagesJob = viewModelScope.launch {
            repo.observeAiMessages(sessionId).collect { persisted ->
                _uiState.update { s ->
                    if (s.isAiStreaming || s.activeAiSessionId != sessionId || pendingAiDbWrites.get() > 0) s
                    else s.copy(aiMessages = persisted)
                }
            }
        }
    }

    private fun observeLiveSessionEngine() {
        val repo = repository ?: return

        viewModelScope.launch {
            LessonMonitorService.isRunning.collect { running ->
                _uiState.update { it.copy(isMonitorServiceRunning = running) }
            }
        }

        viewModelScope.launch {
            repo.protocolLogs.collect { logs ->
                _uiState.update { it.copy(protocolLogs = logs) }
            }
        }

        viewModelScope.launch {
            repo.lessonSessionManager.sessions.collect { engineSessions ->
                _uiState.update { state ->
                    if (!state.isLiveAccountMode) return@update state
                    val nextActiveId = when {
                        engineSessions.any { it.sessionId == state.activeLiveSessionId } -> state.activeLiveSessionId
                        engineSessions.isNotEmpty() -> engineSessions.first().sessionId
                        else -> state.activeLiveSessionId
                    }
                    state.copy(
                        liveAccountSessions = engineSessions,
                        activeLiveSessionId = nextActiveId,
                        isSlideFullscreen = if (engineSessions.isEmpty() && state.fullscreenSource == FullscreenSource.CLASSROOM) {
                            false
                        } else {
                            state.isSlideFullscreen
                        },
                    )
                }
                val snap = _uiState.value
                _countdownSeconds.value = computeCountdownMap(snap.liveSessions, snap.serverClockOffsetMs)
            }
        }

        viewModelScope.launch {
            repo.lessonSessionManager.connectionState.collect { liveConn ->
                _uiState.update { state ->
                    if (!state.isLiveAccountMode || state.isSyncingDashboard) return@update state
                    if (state.liveAccountSessions.isNotEmpty() || liveConn == ConnectionState.SESSION_EXPIRED) {
                        state.copy(connectionState = liveConn)
                    } else {
                        state
                    }
                }
            }
        }

        viewModelScope.launch {
            repo.lessonSessionManager.events.collect { event ->
                when (event) {
                    is LessonEvent.ProblemUnlocked -> {
                        _uiState.update { state ->
                            val showBanner = state.selectedDestination != MainDestination.CLASSROOM ||
                                state.activeSession?.sessionId != event.sessionId
                            state.copy(
                                inAppQuizBanner = if (showBanner) event else state.inAppQuizBanner,
                                snackbarMessage = if (event.recoveredFromPendingQueue) {
                                    "已通过竞态重放队列补齐「${event.courseName}」新题：${event.problem.type.label}"
                                } else {
                                    state.snackbarMessage
                                },
                            )
                        }
                    }
                    is LessonEvent.ProblemTimeExtended -> {
                        _uiState.update {
                            it.copy(snackbarMessage = "「${event.courseName}」老师已为本题延时 +${event.extraSeconds} 秒")
                        }
                    }
                    is LessonEvent.ProblemFinished -> {
                        _uiState.update { it.copy(snackbarMessage = "当前课堂题目已结束收题") }
                    }
                    is LessonEvent.LessonFinished -> {
                        _uiState.update {
                            it.copy(
                                inAppQuizBanner = if (it.inAppQuizBanner?.lessonId == event.lessonId) null else it.inAppQuizBanner,
                                snackbarMessage = "「${event.courseName}」已下课，实时 PPT 已保存至课件中心",
                            )
                        }
                    }
                    is LessonEvent.SlideChanged -> Unit
                }
            }
        }
    }

    private fun observeRealAccountState() {
        val repo = repository ?: return

        viewModelScope.launch {
            repo.serverClockOffsetMs.collect { offset ->
                _uiState.update { it.copy(serverClockOffsetMs = offset) }
            }
        }

        viewModelScope.launch {
            repo.observeAccounts().collect { accounts ->
                _uiState.update { it.copy(accounts = accounts) }
            }
        }

        viewModelScope.launch {
            repo.observeActiveAccount().collect { active ->
                accountDataJob?.cancel()
                if (active == null) {
                    lastAutoSyncedAccountId = null
                    _uiState.update {
                        it.copy(
                            activeAccount = null,
                            host = RainHost.CHANGJIANG,
                            dataSourceMode = DataSourceMode.OFFLINE_DEMO,
                            connectionState = ConnectionState.OFFLINE,
                            liveAccountCourses = emptyList(),
                            liveAccountFeedItems = emptyList(),
                            liveAccountSessions = emptyList(),
                            liveAccountDecks = emptyList(),
                        )
                    }
                } else {
                    val targetMode = if (userForcedDemoMode) {
                        DataSourceMode.OFFLINE_DEMO
                    } else {
                        DataSourceMode.LIVE_ACCOUNT
                    }
                    _uiState.update {
                        it.copy(
                            activeAccount = active,
                            host = active.host,
                            dataSourceMode = targetMode,
                            connectionState = when {
                                targetMode == DataSourceMode.OFFLINE_DEMO -> ConnectionState.OFFLINE
                                !active.sessionValid -> ConnectionState.SESSION_EXPIRED
                                else -> ConnectionState.AUTHENTICATED
                            },
                        )
                    }

                    accountDataJob = viewModelScope.launch {
                        combine(
                            repo.observeCourses(active.accountId),
                            repo.observeFeedItems(active.accountId),
                            repo.observeDecks(active.accountId),
                        ) { courses, feed, decks ->
                            Triple(courses, feed, decks)
                        }.collect { (courses, feed, decks) ->
                            _uiState.update { s ->
                                s.copy(
                                    liveAccountCourses = courses,
                                    liveAccountFeedItems = feed,
                                    liveAccountDecks = decks,
                                )
                            }
                        }
                    }

                    if (!userForcedDemoMode && lastAutoSyncedAccountId != active.accountId) {
                        lastAutoSyncedAccountId = active.accountId
                        refreshLiveDashboard(silent = true)
                    }
                }
            }
        }
    }

    private fun computeCountdownMap(
        sessions: List<LiveClassSession>,
        serverClockOffsetMs: Long,
    ): Map<String, Int> =
        sessions.associate { session ->
            val prob = session.activeProblem
            val remain = if (!session.hasActiveProblem || prob == null) {
                0
            } else {
                val deadline = ProblemTiming.deadlineFromLimitMs(
                    unlockedAtMs = prob.unlockedAtMs,
                    limitSeconds = prob.limitSeconds,
                )
                ProblemTiming.remainingSeconds(
                    deadlineMs = deadline,
                    serverClockOffsetMs = serverClockOffsetMs,
                )
            }
            session.sessionId to remain
        }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val snapshot = _uiState.value
                _countdownSeconds.value = computeCountdownMap(
                    sessions = snapshot.liveSessions,
                    serverClockOffsetMs = snapshot.serverClockOffsetMs,
                )
            }
        }
    }

    // --- 0.2.0 Authentication & Multi-Account Operations ---

    fun openLogin(host: RainHost = RainHost.CHANGJIANG) {
        _uiState.update {
            it.copy(
                showLoginOverlay = true,
                loginTargetHost = host,
                isSlideFullscreen = false,
            )
        }
    }

    fun closeLogin() {
        _uiState.update { it.copy(showLoginOverlay = false) }
    }

    suspend fun verifyWebLogin(capture: WebLoginCapture): Result<AccountProfile> {
        val repo = repository
            ?: return Result.failure(IllegalStateException("本地存储尚未初始化"))
        return repo.verifyAndSaveLogin(capture)
    }

    fun onWebLoginSuccess(profile: AccountProfile) {
        userForcedDemoMode = false
        lastAutoSyncedAccountId = profile.accountId
        _uiState.update {
            it.copy(
                showLoginOverlay = false,
                dataSourceMode = DataSourceMode.LIVE_ACCOUNT,
                activeAccount = profile,
                host = profile.host,
                connectionState = ConnectionState.AUTHENTICATED,
                openedCoursewareCourseId = null,
                openedReaderDeck = null,
                snackbarMessage = "登录成功：${profile.displayName}（已销毁登录网页并加密保存凭据）",
            )
        }
        refreshLiveDashboard(silent = false)
    }

    fun switchAccount(accountId: String) {
        val repo = repository ?: return
        userForcedDemoMode = false
        viewModelScope.launch {
            repo.switchAccount(accountId)
            _uiState.update {
                it.copy(
                    dataSourceMode = DataSourceMode.LIVE_ACCOUNT,
                    openedCoursewareCourseId = null,
                    openedReaderDeck = null,
                    readerSlides = emptyList(),
                    snackbarMessage = "已切换账号，正在同步课程数据…",
                )
            }
        }
    }

    fun removeAccount(accountId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.removeAccount(accountId)
            _uiState.update {
                it.copy(
                    openedCoursewareCourseId = null,
                    openedReaderDeck = null,
                    readerSlides = emptyList(),
                    snackbarMessage = "账号凭据与本地缓存已安全清除",
                )
            }
        }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        userForcedDemoMode = enabled
        _uiState.update { state ->
            val nextMode = if (enabled || state.activeAccount == null) {
                DataSourceMode.OFFLINE_DEMO
            } else {
                DataSourceMode.LIVE_ACCOUNT
            }
            state.copy(
                dataSourceMode = nextMode,
                connectionState = when {
                    nextMode == DataSourceMode.OFFLINE_DEMO -> ConnectionState.OFFLINE
                    state.activeAccount?.sessionValid == false -> ConnectionState.SESSION_EXPIRED
                    else -> ConnectionState.AUTHENTICATED
                },
                openedCoursewareCourseId = null,
                openedReaderDeck = null,
                readerSlides = emptyList(),
                snackbarMessage = if (nextMode == DataSourceMode.OFFLINE_DEMO) {
                    "已切换至离线演示模式"
                } else {
                    "已切回真实长江雨课堂账号"
                },
            )
        }
        if (!enabled && _uiState.value.activeAccount != null) {
            refreshLiveDashboard(silent = true)
        }
    }

    fun refreshLiveDashboard(silent: Boolean = false) {
        val repo = repository ?: return
        val account = _uiState.value.activeAccount ?: return
        if (!_uiState.value.isLiveAccountMode) return

        syncDashboardJob?.cancel()
        syncDashboardJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingDashboard = true,
                    connectionState = ConnectionState.SYNCING,
                )
            }
            when (val res = repo.refreshDashboard(account)) {
                is DashboardSyncResult.Success -> {
                    nextFeedHistoryPage = 1
                    _uiState.update { state ->
                        val nextSessionId = res.liveSessions.firstOrNull()?.sessionId
                            ?: state.activeLiveSessionId
                        state.copy(
                            isSyncingDashboard = false,
                            canLoadMoreFeed = res.courseCount > 0,
                            connectionState = ConnectionState.AUTHENTICATED,
                            liveAccountSessions = res.liveSessions,
                            activeLiveSessionId = nextSessionId,
                            snackbarMessage = if (!silent) {
                                val liveNote = if (res.liveSessions.isNotEmpty()) {
                                    "，检测到 ${res.liveSessions.size} 门正在上课"
                                } else {
                                    ""
                                }
                                "同步完成：${res.courseCount} 门课程、${res.feedCount} 条动态$liveNote"
                            } else {
                                state.snackbarMessage
                            },
                        )
                    }
                    reconcileExportedPdfFiles(showNoticeIfCleared = false)
                }
                is DashboardSyncResult.SessionExpired -> {
                    _uiState.update {
                        it.copy(
                            isSyncingDashboard = false,
                            connectionState = ConnectionState.SESSION_EXPIRED,
                            snackbarMessage = res.message,
                        )
                    }
                }
                is DashboardSyncResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncingDashboard = false,
                            connectionState = ConnectionState.AUTHENTICATED,
                            snackbarMessage = if (!silent) res.message else it.snackbarMessage,
                        )
                    }
                }
            }
        }
    }

    fun loadMoreFeedHistory() {
        val repo = repository ?: return
        val state = _uiState.value
        val account = state.activeAccount ?: return
        if (!state.isLiveAccountMode || state.isLoadingMoreFeed || !state.canLoadMoreFeed) return

        loadMoreFeedJob?.cancel()
        loadMoreFeedJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreFeed = true) }
            val result = repo.loadMoreFeedHistory(account, nextPage = nextFeedHistoryPage)
            result.onSuccess { added ->
                if (added > 0) {
                    nextFeedHistoryPage += 1
                    _uiState.update {
                        it.copy(
                            isLoadingMoreFeed = false,
                            canLoadMoreFeed = nextFeedHistoryPage <= 4,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingMoreFeed = false,
                            canLoadMoreFeed = false,
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingMoreFeed = false,
                        snackbarMessage = err.message ?: "加载更多动态失败",
                    )
                }
            }
        }
    }

    fun refreshOpenedCourseDecks(silent: Boolean = false) {
        val course = _uiState.value.openedCoursewareCourse ?: return
        refreshCourseDecksInternal(course, silent)
    }

    private fun refreshCourseDecksInternal(course: Course, silent: Boolean) {
        val repo = repository ?: return
        val account = _uiState.value.activeAccount ?: return
        if (!_uiState.value.isLiveAccountMode) return
        val targetCourseId = course.classroomId.ifBlank { course.id }

        syncDecksJob?.cancel()
        syncDecksJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingCourseDecks = true,
                    courseDecksSyncError = null,
                    courseDecksSessionExpired = false,
                )
            }
            val result = repo.refreshCourseDecks(account.accountId, course)
            if (!isActive) return@launch
            val currentOpened = _uiState.value.openedCoursewareCourseId
            val stillSameCourse = currentOpened == targetCourseId || currentOpened == course.id
            if (!stillSameCourse) {
                _uiState.update { it.copy(isSyncingCourseDecks = false) }
                return@launch
            }
            result.onSuccess { decks ->
                _uiState.update {
                    it.copy(
                        isSyncingCourseDecks = false,
                        courseDecksSyncError = null,
                        courseDecksSessionExpired = false,
                        snackbarMessage = if (!silent) {
                            "已同步「${course.name}」共 ${decks.size} 份课件记录"
                        } else {
                            it.snackbarMessage
                        },
                    )
                }
                reconcileExportedPdfFiles(showNoticeIfCleared = false)
                loadCachedStackedPreviewThumbnails(account.accountId, decks)
                hydrateMissingCoversInBackground(account.accountId, decks)
            }.onFailure { err ->
                val isSessionExpired = err is CoursewareSessionExpiredException
                val message = err.message ?: "获取课程课件失败"
                _uiState.update {
                    it.copy(
                        isSyncingCourseDecks = false,
                        courseDecksSyncError = message,
                        courseDecksSessionExpired = isSessionExpired,
                        snackbarMessage = if (!silent || isSessionExpired) {
                            message
                        } else {
                            it.snackbarMessage
                        },
                    )
                }
            }
        }
    }

    // --- Level-3 Native HD Courseware Reader (Coil 3 + Pinch-to-Zoom) ---

    private fun observeReadingPosition() {
        val repo = repository ?: return
        viewModelScope.launch {
            uiState.map { it.readingOwner }.distinctUntilChanged().collectLatest { owner ->
                val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    repo.loadReadingPosition(owner)?.let { ReadingPosition(owner, it.first, it.second) }
                }
                _uiState.update { s ->
                    if (s.readingOwner == owner && s.readingPosition?.owner != owner) s.copy(readingPosition = saved) else s
                }
            }
        }
    }

    fun openDeckReader(deck: CoursewareDeck, forceRefresh: Boolean = false, requestedPage: Int? = null) {
        val state = _uiState.value
        loadSlidesJob?.cancel()
        val owner = state.readingOwner
        cancelPreviewWork()
        fun startPage(slides: List<SlideItem>): Int =
            requestedPage?.takeIf { target -> slides.any { it.pageIndex == target } }
                ?: state.readingPosition?.restore(owner, deck, slides)
                ?: slides.firstOrNull()?.pageIndex ?: 1

        if (!state.isLiveAccountMode) {
            val demoSlides = if (deck.courseId == "cls_cn_2026") {
                MockRainClassRepository.networkLiveSlides()
            } else {
                MockRainClassRepository.liveSlides()
            }.distinctBy { it.id }
            _uiState.update {
                it.copy(
                    openedReaderDeck = deck,
                    readerSlides = demoSlides,
                    readerCurrentPageIndex = startPage(demoSlides),
                    isLoadingReaderSlides = false,
                    readerErrorMessage = null,
                    readerSessionExpired = false,
                )
            }
            return
        }

        val repo = repository ?: return
        val account = state.activeAccount ?: return
        _uiState.update {
            it.copy(
                openedReaderDeck = deck,
                readerSlides = emptyList(),
                readerCurrentPageIndex = 1,
                isLoadingReaderSlides = true,
                readerLoadingStatus = when (deck.source) {
                    DeckSource.HISTORY_ARCHIVE -> "正在通过直连接口或后台静默采集历史课堂课件…"
                    DeckSource.CLASS_CARD -> "正在获取班级上传原画质课件页面…"
                    DeckSource.LIVE_CACHE -> "正在读取本地课堂实录缓存…"
                },
                readerErrorMessage = null,
                readerSessionExpired = false,
            )
        }
        loadSlidesJob = viewModelScope.launch {
            val result = repo.loadDeckSlides(
                accountId = account.accountId,
                deck = deck,
                forceRefresh = forceRefresh,
                onStatusMessage = { status ->
                    _uiState.update { s ->
                        if (isActive && s.readingOwner == owner && s.openedReaderDeck?.id == deck.id) s.copy(readerLoadingStatus = status) else s
                    }
                },
            )
            if (!isActive || _uiState.value.readingOwner != owner || _uiState.value.openedReaderDeck?.id != deck.id) return@launch
            result.onSuccess { rawSlides ->
                val slides = rawSlides.distinctBy { it.id }
                _uiState.update { s ->
                    val updatedDeck = s.openedReaderDeck?.let { cur ->
                        if (cur.id == deck.id) {
                            cur.copy(
                                pageCount = slides.size,
                                problemCount = slides.count { it.hasProblem },
                            )
                        } else cur
                    }
                    s.copy(
                        openedReaderDeck = updatedDeck,
                        readerSlides = slides,
                        readerCurrentPageIndex = startPage(slides),
                        isLoadingReaderSlides = false,
                        readerLoadingStatus = "",
                        readerErrorMessage = null,
                        readerSessionExpired = false,
                    )
                }
            }.onFailure { err ->
                val isSessionExpired = err is CoursewareSessionExpiredException
                _uiState.update {
                    it.copy(
                        isLoadingReaderSlides = false,
                        readerLoadingStatus = "",
                        readerErrorMessage = err.message ?: "无法加载课件页面",
                        readerSessionExpired = isSessionExpired,
                    )
                }
            }
        }
    }

    fun retryLoadReaderDeck() {
        val deck = _uiState.value.openedReaderDeck ?: return
        openDeckReader(deck, forceRefresh = true)
    }

    fun closeDeckReader() {
        loadSlidesJob?.cancel()
        _uiState.update {
            it.copy(
                openedReaderDeck = null,
                isLoadingReaderSlides = false,
                readerErrorMessage = null,
                readerSessionExpired = false,
            )
        }
    }

    fun selectReaderSlide(pageIndex: Int) {
        val state = _uiState.value
        val deck = state.openedReaderDeck ?: return
        if (state.readerSlides.none { it.pageIndex == pageIndex }) return
        val position = ReadingPosition(state.readingOwner, deck.readingRevision(), pageIndex)
        if (state.readerCurrentPageIndex == pageIndex && position == state.readingPosition) return
        _uiState.update { it.copy(readerCurrentPageIndex = pageIndex, readingPosition = position) }
        if (position != state.readingPosition) {
            bookmarkWrites.trySend(position)
        }
    }

    fun askAiAboutDeckSlide(deck: CoursewareDeck, pageIndex: Int) {
        val currentState = _uiState.value
        val currentReaderSlides = currentState.readerSlides
        val slide = currentReaderSlides.firstOrNull { it.pageIndex == pageIndex }
        val attachment = AiAttachment(
            id = "deck_${deck.id}_p$pageIndex",
            label = "${deck.title.take(10)} P$pageIndex",
            slidePageIndex = pageIndex,
            sourceUrl = slide?.imageUrl,
            deckTitle = deck.title,
            slideTextContext = buildSlideTextContext(slide),
        )
        val anchor = AiOriginAnchor(
            kind = AiOriginKind.READER,
            courseName = deck.courseName,
            title = deck.title,
            slidePageIndex = pageIndex,
            deck = deck,
            slidesSnapshot = currentReaderSlides,
        )
        val shouldStartFresh = currentState.aiMessages.isNotEmpty() ||
            currentState.aiSessions.any { it.id == currentState.activeAiSessionId }
        if (shouldStartFresh && currentState.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        val targetSessionId = if (shouldStartFresh) {
            aiSessionMessagesJob?.cancel()
            createBlankAiSessionId()
        } else {
            currentState.activeAiSessionId
        }
        _uiState.update { s ->
            val baseAttachments = if (shouldStartFresh) emptyList() else s.aiAttachments
            val dedup = deduplicateAiAttachments(baseAttachments.filterNot { it.id == attachment.id } + attachment)
            s.copy(
                selectedDestination = MainDestination.AI,
                showDownloadsManager = false,
                downloadsOrigin = null,
                openedReaderDeck = null,
                openedCoursewareCourseId = null,
                activeAiSessionId = targetSessionId,
                aiMessages = if (shouldStartFresh) emptyList() else s.aiMessages,
                expandedThinkingIds = if (shouldStartFresh) emptySet() else s.expandedThinkingIds,
                aiAttachments = dedup.takeLast(4),
                aiContextAnchor = anchor,
            )
        }
    }

    fun updateAiDraft(sessionId: String, text: String) {
        val key = sessionId.ifBlank { DEFAULT_AI_SESSION_ID }
        _uiState.update { s ->
            if (s.aiDraftBySession[key] == text) s
            else s.copy(aiDraftBySession = s.aiDraftBySession + (key to text))
        }
    }

    fun clearAiContextAnchor() {
        _uiState.update { it.copy(aiContextAnchor = null) }
    }

    fun returnToAiContextAnchor() {
        val anchor = _uiState.value.aiContextAnchor ?: return
        when (anchor.kind) {
            AiOriginKind.READER -> {
                val deck = anchor.deck
                if (deck != null) {
                    if (anchor.slidesSnapshot.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                openedReaderDeck = deck,
                                readerSlides = anchor.slidesSnapshot,
                                readerCurrentPageIndex = anchor.slidePageIndex,
                                isLoadingReaderSlides = false,
                                readerErrorMessage = null,
                            )
                        }
                    } else {
                        openDeckReader(deck, requestedPage = anchor.slidePageIndex)
                    }
                }
            }
            AiOriginKind.CLASSROOM -> {
                _uiState.update {
                    it.copy(
                        selectedDestination = MainDestination.CLASSROOM,
                        openedReaderDeck = null,
                        showSettings = false,
                        showDownloadsManager = false,
                    )
                }
                if (anchor.slidePageIndex > 0) {
                    jumpToSlide(anchor.slidePageIndex)
                }
            }
        }
    }

    // --- Existing Session & Navigation Logic ---

    private inline fun updateActiveSession(
        crossinline transform: (LiveClassSession) -> LiveClassSession,
    ) {
        _uiState.update { state ->
            val targetId = state.activeSession?.sessionId ?: return@update state
            if (state.isLiveAccountMode) {
                state.copy(
                    liveAccountSessions = state.liveAccountSessions.map { session ->
                        if (session.sessionId == targetId) transform(session) else session
                    },
                )
            } else {
                state.copy(
                    allDemoLiveSessions = state.allDemoLiveSessions.map { session ->
                        if (session.sessionId == targetId) transform(session) else session
                    },
                )
            }
        }
    }

    fun cycleDemoLiveScenario() {
        _uiState.update { state ->
            val next = when (state.demoLiveScenario) {
                DemoLiveScenario.SINGLE -> DemoLiveScenario.MULTI
                DemoLiveScenario.MULTI -> DemoLiveScenario.EMPTY
                DemoLiveScenario.EMPTY -> DemoLiveScenario.SINGLE
            }
            val nextSessions = when (next) {
                DemoLiveScenario.SINGLE -> state.allDemoLiveSessions.take(1)
                DemoLiveScenario.MULTI -> state.allDemoLiveSessions
                DemoLiveScenario.EMPTY -> emptyList()
            }
            state.copy(
                demoLiveScenario = next,
                activeLiveSessionId = nextSessions.firstOrNull()?.sessionId ?: state.activeLiveSessionId,
                isSlideFullscreen = if (next == DemoLiveScenario.EMPTY) false else state.isSlideFullscreen,
            )
        }
    }

    fun selectDestination(dest: MainDestination) {
        val before = _uiState.value
        val enteringAiFromOtherTab = dest == MainDestination.AI && before.selectedDestination != MainDestination.AI
        if (enteringAiFromOtherTab) {
            prepareFreshBlankAiSessionOnMainTabEntry()
        }
        _uiState.update { state ->
            state.copy(
                selectedDestination = dest,
                showSettings = false,
                showDownloadsManager = if (dest != MainDestination.COURSEWARE) false else state.showDownloadsManager,
                downloadsOrigin = if (dest != MainDestination.COURSEWARE) null else state.downloadsOrigin,
                openedReaderDeck = if (dest != MainDestination.COURSEWARE) null else state.openedReaderDeck,
                openedCoursewareCourseId = if (dest != MainDestination.COURSEWARE) null else state.openedCoursewareCourseId,
                inAppQuizBanner = if (dest == MainDestination.CLASSROOM) null else state.inAppQuizBanner,
            )
        }
        if (dest == MainDestination.COURSEWARE) {
            reconcileExportedPdfFiles(showNoticeIfCleared = false)
        }
    }

    /**
     * When navigating to standalone AI Companion from another main tab:
     * - Opens a clean blank session without mutating Room history.
     * - Stops any active generation first (saving its partial output to its original session).
     * - Preserves unsent drafts keyed by their original session ID so they never leak into the new blank page.
     * - Re-entering an already-clean blank session stays blank without allocating unnecessary history.
     */
    private fun prepareFreshBlankAiSessionOnMainTabEntry() {
        val current = _uiState.value
        if (current.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        val latest = _uiState.value
        val currentDraft = latest.aiDraftBySession[latest.activeAiSessionId].orEmpty()
        val isPersistedSession = latest.aiSessions.any { it.id == latest.activeAiSessionId }
        val alreadyCleanBlank = latest.aiMessages.isEmpty() &&
            !isPersistedSession &&
            currentDraft.isBlank() &&
            latest.aiAttachments.isEmpty() &&
            latest.aiContextAnchor == null
        if (alreadyCleanBlank) return

        aiSessionMessagesJob?.cancel()
        val freshId = createBlankAiSessionId()
        _uiState.update {
            it.copy(
                isAiStreaming = false,
                activeAiSessionId = freshId,
                aiMessages = emptyList(),
                aiAttachments = emptyList(),
                aiContextAnchor = null,
                expandedThinkingIds = emptySet(),
            )
        }
    }

    fun selectLiveSession(sessionId: String) {
        _uiState.update { state ->
            if (state.liveSessions.any { it.sessionId == sessionId }) {
                state.copy(activeLiveSessionId = sessionId)
            } else {
                state
            }
        }
    }

    fun enterLiveSession(sessionId: String) {
        _uiState.update { state ->
            val validId = state.liveSessions.firstOrNull { it.sessionId == sessionId }?.sessionId
                ?: state.activeLiveSessionId
            state.copy(
                activeLiveSessionId = validId,
                selectedDestination = MainDestination.CLASSROOM,
                showSettings = false,
                openedReaderDeck = null,
                openedCoursewareCourseId = null,
            )
        }
    }

    fun openCourse(course: Course) {
        val state = _uiState.value
        val cid = course.classroomId.ifBlank { course.id }
        val liveMatch = state.liveSessions.firstOrNull {
            it.classroomId == cid || it.courseId == cid
        }
        if (course.isLiveNow && liveMatch != null) {
            syncDecksJob?.cancel()
            loadSlidesJob?.cancel()
            _uiState.update {
                it.copy(
                    activeLiveSessionId = liveMatch.sessionId,
                    selectedDestination = MainDestination.CLASSROOM,
                    showSettings = false,
                    openedReaderDeck = null,
                    openedCoursewareCourseId = null,
                    isSyncingCourseDecks = false,
                    courseDecksSyncError = null,
                    courseDecksSessionExpired = false,
                )
            }
        } else {
            loadSlidesJob?.cancel()
            _uiState.update {
                it.copy(
                    openedCoursewareCourseId = cid,
                    courseDecksSyncError = null,
                    courseDecksSessionExpired = false,
                    openedReaderDeck = null,
                    readerErrorMessage = null,
                    readerSessionExpired = false,
                    selectedDeckIds = emptySet(),
                    selectedDeckFilter = null,
                    onlyProblemDecks = false,
                    showSettings = false,
                )
            }
            reconcileExportedPdfFiles(showNoticeIfCleared = false)
            if (state.isLiveAccountMode) {
                val cachedDecks = state.decksForCourse(cid)
                val activeAccountId = state.activeAccount?.accountId
                if (cachedDecks.isNotEmpty() && activeAccountId != null) {
                    loadCachedStackedPreviewThumbnails(activeAccountId, cachedDecks)
                    hydrateMissingCoversInBackground(activeAccountId, cachedDecks)
                }
                refreshCourseDecksInternal(course, silent = true)
            }
        }
    }

    fun openFeedItem(item: FeedItem) {
        val state = _uiState.value
        val liveMatch = state.liveSessions.firstOrNull {
            it.classroomId == item.courseId || it.courseId == item.courseId
        }
        val matchedCourse = state.courses.firstOrNull { c ->
            (item.courseId.isNotBlank() && (c.id == item.courseId || c.classroomId == item.courseId)) ||
                c.name == item.courseName
        }
        when (item.kind) {
            FeedKind.LIVE_QUIZ, FeedKind.LIVE_START, FeedKind.CHECKIN -> {
                if (liveMatch != null) {
                    _uiState.update {
                        it.copy(
                            activeLiveSessionId = liveMatch.sessionId,
                            selectedDestination = MainDestination.CLASSROOM,
                            showSettings = false,
                            openedReaderDeck = null,
                            openedCoursewareCourseId = null,
                        )
                    }
                } else if (matchedCourse != null) {
                    _uiState.update {
                        it.copy(
                            openedCoursewareCourseId = matchedCourse.classroomId.ifBlank { matchedCourse.id },
                            openedReaderDeck = null,
                            selectedDeckIds = emptySet(),
                            selectedDeckFilter = null,
                            onlyProblemDecks = false,
                            showSettings = false,
                        )
                    }
                    if (state.isLiveAccountMode) {
                        refreshCourseDecksInternal(matchedCourse, silent = true)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            selectedDestination = MainDestination.CLASSROOM,
                            showSettings = false,
                            openedReaderDeck = null,
                            openedCoursewareCourseId = null,
                        )
                    }
                }
            }
            FeedKind.COURSEWARE -> {
                val targetCid = matchedCourse?.classroomId?.ifBlank { matchedCourse.id }
                    ?: item.courseId.takeIf { id -> id.isNotBlank() }
                if (targetCid != null) {
                    _uiState.update {
                        it.copy(
                            openedCoursewareCourseId = targetCid,
                            openedReaderDeck = null,
                            selectedDeckIds = emptySet(),
                            selectedDeckFilter = null,
                            onlyProblemDecks = false,
                            showSettings = false,
                        )
                    }
                    if (state.isLiveAccountMode && matchedCourse != null) {
                        refreshCourseDecksInternal(matchedCourse, silent = true)
                    }
                }
            }
            FeedKind.PAPER, FeedKind.EXAM, FeedKind.ASSIGNMENT -> {
                _uiState.update {
                    it.copy(
                        snackbarMessage = "「${item.courseName}」${item.kind.label}「${item.title}」· 试卷与考试回顾将在 1.1.0 接入",
                    )
                }
            }
            FeedKind.ANNOUNCEMENT -> {
                _uiState.update {
                    it.copy(
                        snackbarMessage = "「${item.courseName}」${item.title}：${item.subtitle}",
                    )
                }
            }
        }
    }

    fun openSettings(initialSubPage: SettingsSubPage? = null) {
        _uiState.update {
            it.copy(
                showSettings = true,
                showDownloadsManager = false,
                downloadsOrigin = null,
                settingsSubPage = initialSubPage,
                settingsEnteredDirectlyToSubPage = initialSubPage != null,
                isSlideFullscreen = false,
            )
        }
    }

    fun selectSettingsSubPage(subPage: SettingsSubPage?) {
        _uiState.update {
            it.copy(
                settingsSubPage = subPage,
                settingsEnteredDirectlyToSubPage = false,
            )
        }
    }

    fun navigateBackFromSettings() {
        _uiState.update { state ->
            if (state.settingsSubPage != null && !state.settingsEnteredDirectlyToSubPage) {
                state.copy(settingsSubPage = null)
            } else {
                state.copy(
                    showSettings = false,
                    settingsSubPage = null,
                    settingsEnteredDirectlyToSubPage = false,
                )
            }
        }
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                showSettings = false,
                settingsSubPage = null,
                settingsEnteredDirectlyToSubPage = false,
            )
        }
    }

    fun openSlideFullscreen(source: FullscreenSource = FullscreenSource.CLASSROOM) {
        _uiState.update {
            it.copy(
                isSlideFullscreen = true,
                fullscreenSource = source,
            )
        }
    }

    fun closeSlideFullscreen() {
        _uiState.update { it.copy(isSlideFullscreen = false) }
    }

    fun toggleFollowTeacher() {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.toggleFollowTeacher(activeId)
            return
        }
        updateActiveSession { session ->
            val next = !session.followTeacher
            session.copy(
                followTeacher = next,
                currentSlidePage = if (next) session.teacherSlidePage else session.currentSlidePage,
            )
        }
    }

    fun jumpToSlide(pageIndex: Int) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.jumpToSlide(activeId, pageIndex)
            return
        }
        updateActiveSession { session ->
            session.copy(
                currentSlidePage = pageIndex,
                followTeacher = pageIndex == session.teacherSlidePage,
            )
        }
    }

    fun focusProblem(problemId: String) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.focusProblem(activeId, problemId)
            return
        }
        updateActiveSession { session ->
            val target = session.problems.firstOrNull { it.problemId == problemId } ?: return@updateActiveSession session
            session.copy(
                hasActiveProblem = true,
                activeProblem = target,
                currentSlidePage = target.slideIndex,
            )
        }
    }

    fun selectOption(key: String) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.updateSingleOrJudgeOption(activeId, key)
            return
        }
        updateActiveSession { session ->
            session.copy(
                selectedOption = key,
                selectedOptions = setOf(key),
            )
        }
    }

    fun toggleMultiOption(key: String) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.toggleMultiOption(activeId, key)
            return
        }
        updateActiveSession { session ->
            val next = session.selectedOptions.toMutableSet()
            if (!next.add(key)) next.remove(key)
            val sorted = next.sorted()
            session.copy(
                selectedOptions = next,
                selectedOption = sorted.joinToString("、"),
            )
        }
    }

    fun updateFillBlankInput(blankIndex: Int, value: String) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.updateFillBlank(activeId, blankIndex, value)
            return
        }
        updateActiveSession { session ->
            val count = maxOf(session.activeProblem?.blankCount ?: 1, blankIndex + 1)
            val list = MutableList(count) { idx -> session.fillBlankInputs.getOrElse(idx) { "" } }
            list[blankIndex] = value
            session.copy(fillBlankInputs = list)
        }
    }

    fun updateSubjectiveInput(text: String) {
        val state = _uiState.value
        val activeId = state.activeSession?.sessionId ?: return
        if (state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.updateSubjectiveText(activeId, text)
            return
        }
        updateActiveSession { session ->
            session.copy(subjectiveInput = text)
        }
    }

    fun submitAnswer(forceRetry: Boolean = false) {
        val state = _uiState.value
        val activeSession = state.activeSession ?: return
        if (state.isLiveAccountMode && repository != null) {
            viewModelScope.launch {
                // Result feedback renders inline inside the Classroom quiz card via lastSubmitMessage (no intrusive black Snackbar)
                repository.submitLiveProblemAnswer(activeSession.sessionId, forceRetry = forceRetry)
            }
            return
        }

        // Offline demo submission supporting all 6 question types with canonical protocol answer storage
        val prob = activeSession.activeProblem ?: return
        val canonicalList = activeSession.canonicalDraftAnswers(prob)
        val summary = when (prob.type) {
            QuestionType.SINGLE -> activeSession.selectedOption.trim()
            QuestionType.JUDGE -> {
                val key = activeSession.selectedOption.trim()
                prob.options.firstOrNull { it.key.equals(key, ignoreCase = true) }?.text ?: key
            }
            QuestionType.MULTIPLE, QuestionType.VOTE ->
                canonicalList.joinToString("、")
            QuestionType.FILL -> activeSession.fillBlankInputs
                .mapIndexed { idx, v -> "${idx + 1}:${v.trim()}" }
                .filter { !it.endsWith(":") }
                .joinToString(" / ")
            QuestionType.SUBJECTIVE -> activeSession.subjectiveInput.trim().let {
                if (it.length > 24) "${it.take(24)}…" else it
            }
        }
        if (canonicalList.isEmpty() || summary.isBlank()) {
            updateActiveSession { it.copy(lastSubmitMessage = "请先选择或填写答案后再提交", lastSubmitFailed = true) }
            return
        }
        val cdSecs = _countdownSeconds.value[activeSession.sessionId] ?: activeSession.remainingSeconds
        val viaRetry = forceRetry || (prob.limitSeconds > 0 && cdSecs <= 0)
        updateActiveSession { session ->
            val updatedProb = prob.copy(
                submittedAnswer = canonicalList,
                submittedAtMs = System.currentTimeMillis(),
                submittedViaRetry = viaRetry,
            )
            val updatedProblems = session.problems.map {
                if (it.problemId == updatedProb.problemId) updatedProb else it
            }
            session.copy(
                activeProblem = updatedProb,
                problems = updatedProblems,
                submittedOption = summary,
                lastSubmitMessage = if (viaRetry) "已超时补交：$summary" else "已提交：$summary",
                lastSubmitFailed = false,
            )
        }
    }

    fun cycleDemoQuestionType() {
        val state = _uiState.value
        if (state.isLiveAccountMode) return
        val demos = MockRainClassRepository.allDemoProblems(System.currentTimeMillis())
        demoProblemCycleIndex = (demoProblemCycleIndex + 1) % demos.size
        val nextProb = demos[demoProblemCycleIndex]
        updateActiveSession { session ->
            val defaultSingle = if (nextProb.type == QuestionType.SINGLE || nextProb.type == QuestionType.JUDGE) {
                nextProb.options.firstOrNull()?.key.orEmpty()
            } else {
                ""
            }
            session.copy(
                hasActiveProblem = true,
                activeProblem = nextProb,
                remainingSeconds = nextProb.limitSeconds,
                selectedOption = defaultSingle,
                selectedOptions = if (defaultSingle.isNotBlank()) setOf(defaultSingle) else emptySet(),
                fillBlankInputs = List(nextProb.blankCount.coerceAtLeast(1)) { "" },
                subjectiveInput = "",
                submittedOption = null,
                lastSubmitMessage = null,
            )
        }
        val snap = _uiState.value
        _countdownSeconds.value = computeCountdownMap(snap.liveSessions, snap.serverClockOffsetMs)
    }

    fun handleNotificationOpenClassroom(sessionId: String?) {
        _uiState.update { state ->
            val matched = sessionId?.let { id -> state.liveSessions.firstOrNull { it.sessionId == id } }?.sessionId
                ?: state.liveSessions.firstOrNull()?.sessionId
                ?: state.activeLiveSessionId
            state.copy(
                selectedDestination = MainDestination.CLASSROOM,
                activeLiveSessionId = matched,
                showSettings = false,
                showDownloadsManager = false,
                downloadsOrigin = null,
                showLoginOverlay = false,
                openedReaderDeck = null,
                openedCoursewareCourseId = null,
                inAppQuizBanner = null,
            )
        }
    }

    fun dismissInAppQuizBanner() {
        _uiState.update { it.copy(inAppQuizBanner = null) }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun toggleMockActiveProblem() {
        updateActiveSession { session ->
            val nextActive = !session.hasActiveProblem
            val baseProblem = session.activeProblem ?: MockRainClassRepository.activeProblem()
            val updatedProblem = if (nextActive) {
                baseProblem.copy(unlockedAtMs = System.currentTimeMillis())
            } else {
                baseProblem
            }
            session.copy(
                hasActiveProblem = nextActive,
                activeProblem = updatedProblem,
                remainingSeconds = if (nextActive) updatedProblem.limitSeconds else 0,
                submittedOption = if (nextActive) null else session.submittedOption,
            )
        }
        val snapshot = _uiState.value
        _countdownSeconds.value = computeCountdownMap(snapshot.liveSessions, snapshot.serverClockOffsetMs)
    }

    fun resetMockProblemTimer() {
        updateActiveSession { session ->
            val baseProblem = session.activeProblem ?: MockRainClassRepository.activeProblem()
            val resetProblem = baseProblem.copy(unlockedAtMs = System.currentTimeMillis())
            session.copy(
                hasActiveProblem = true,
                activeProblem = resetProblem,
                remainingSeconds = resetProblem.limitSeconds,
                submittedOption = null,
            )
        }
        val snapshot = _uiState.value
        _countdownSeconds.value = computeCountdownMap(snapshot.liveSessions, snapshot.serverClockOffsetMs)
    }

    // --- Level-2 Courseware Download Manager ---

    fun openCoursewareForCourse(courseId: String) {
        val state = _uiState.value
        val course = state.courses.firstOrNull { it.id == courseId || it.classroomId == courseId }
        loadSlidesJob?.cancel()
        _uiState.update {
            it.copy(
                openedCoursewareCourseId = courseId,
                courseDecksSyncError = null,
                courseDecksSessionExpired = false,
                showDownloadsManager = false,
                openedReaderDeck = null,
                readerErrorMessage = null,
                readerSessionExpired = false,
                selectedDeckIds = emptySet(),
                selectedDeckFilter = null,
                onlyProblemDecks = false,
            )
        }
        reconcileExportedPdfFiles(showNoticeIfCleared = false)
        if (state.isLiveAccountMode && course != null) {
            val cachedDecks = state.decksForCourse(courseId)
            val activeAccountId = state.activeAccount?.accountId
            if (cachedDecks.isNotEmpty() && activeAccountId != null) {
                loadCachedStackedPreviewThumbnails(activeAccountId, cachedDecks)
                hydrateMissingCoversInBackground(activeAccountId, cachedDecks)
            }
            refreshCourseDecksInternal(course, silent = true)
        }
    }

    fun closeCoursewareDetail() {
        syncDecksJob?.cancel()
        loadSlidesJob?.cancel()
        cancelPreviewWork()
        _uiState.update {
            it.copy(
                openedCoursewareCourseId = null,
                isSyncingCourseDecks = false,
                courseDecksSyncError = null,
                courseDecksSessionExpired = false,
                openedReaderDeck = null,
                isLoadingReaderSlides = false,
                readerErrorMessage = null,
                readerSessionExpired = false,
                selectedDeckIds = emptySet(),
            )
        }
    }

    fun openDownloadsManager(origin: DownloadsOrigin? = null) {
        val current = _uiState.value
        // Prevent duplicate pushes when tapping rapidly; preserve underlying layer (Settings or Course Detail)
        if (current.showDownloadsManager) {
            reconcileExportedPdfFiles(showNoticeIfCleared = false)
            return
        }
        val resolvedOrigin = origin ?: when {
            current.showSettings -> DownloadsOrigin.SETTINGS
            current.openedCoursewareCourseId != null -> DownloadsOrigin.COURSEWARE_DETAIL
            else -> DownloadsOrigin.COURSEWARE_HUB
        }
        _uiState.update {
            it.copy(
                showDownloadsManager = true,
                downloadsOrigin = resolvedOrigin,
                openedReaderDeck = null,
            )
        }
        reconcileExportedPdfFiles(showNoticeIfCleared = false)
    }

    fun closeDownloadsManager() {
        _uiState.update {
            it.copy(
                showDownloadsManager = false,
                downloadsOrigin = null,
            )
        }
    }

    /**
     * Checks local exported PDF URIs against Android MediaStore / filesystem.
     * Any PDF that the user deleted externally in system File Manager is reverted immediately.
     */
    fun reconcileExportedPdfFiles(showNoticeIfCleared: Boolean = false) {
        val repo = repository ?: return
        reconcilePdfJob?.cancel()
        reconcilePdfJob = viewModelScope.launch {
            val snapshot = _uiState.value
            var totalCleared = 0

            // 1. Reconcile real account Room cache
            val activeAccount = snapshot.activeAccount
            if (snapshot.isLiveAccountMode && activeAccount != null) {
                totalCleared += runCatching {
                    repo.reconcileExportedPdfs(activeAccount.accountId)
                }.getOrDefault(0)
            }

            // 2. Reconcile offline demo decks that were actually exported to disk (non-blank URI)
            val missingDemoIds = snapshot.demoDecks
                .filter { it.isExportedPdf && it.exportedPdfUri.isNotBlank() && !repo.isPdfUriReadable(it.exportedPdfUri) }
                .map { it.id }
                .toSet()
            totalCleared += missingDemoIds.size

            // 3. Reconcile pdfTask.lastExportedUri & openedReaderDeck
            val lastUri = snapshot.pdfTask.lastExportedUri
            val lastUriMissing = !snapshot.pdfTask.isRunning &&
                lastUri.isNotBlank() &&
                !repo.isPdfUriReadable(lastUri)
            val readerDeck = snapshot.openedReaderDeck
            val readerPdfMissing = readerDeck != null &&
                readerDeck.isExportedPdf &&
                readerDeck.exportedPdfUri.isNotBlank() &&
                !repo.isPdfUriReadable(readerDeck.exportedPdfUri)

            if (missingDemoIds.isNotEmpty() || lastUriMissing || readerPdfMissing || (showNoticeIfCleared && totalCleared > 0)) {
                _uiState.update { s ->
                    val nextDemos = if (missingDemoIds.isNotEmpty()) {
                        s.demoDecks.map { item ->
                            if (item.id in missingDemoIds) {
                                item.copy(
                                    isExportedPdf = false,
                                    dedupSavedPages = 0,
                                    badge = item.source.label,
                                    exportedPdfUri = "",
                                    exportedFileName = "",
                                    exportedFileSizeBytes = 0L,
                                    exportedAtMs = 0L,
                                )
                            } else {
                                item
                            }
                        }
                    } else {
                        s.demoDecks
                    }
                    val nextTask = if (lastUriMissing) {
                        s.pdfTask.copy(
                            lastExportedUri = "",
                            lastExportedFileName = "",
                            lastExportedDisplayPath = "",
                            lastExportedSizeBytes = 0L,
                            statusNote = "",
                        )
                    } else {
                        s.pdfTask
                    }
                    val nextReader = if (readerPdfMissing && s.openedReaderDeck != null) {
                        s.openedReaderDeck.copy(
                            isExportedPdf = false,
                            dedupSavedPages = 0,
                            badge = s.openedReaderDeck.source.label,
                            exportedPdfUri = "",
                            exportedFileName = "",
                            exportedFileSizeBytes = 0L,
                            exportedAtMs = 0L,
                        )
                    } else {
                        s.openedReaderDeck
                    }
                    s.copy(
                        demoDecks = nextDemos,
                        pdfTask = nextTask,
                        openedReaderDeck = nextReader,
                        snackbarMessage = if (showNoticeIfCleared && totalCleared > 0) {
                            "检测到 $totalCleared 份本地 PDF 已被移除，已同步更新下载状态"
                        } else {
                            s.snackbarMessage
                        },
                    )
                }
            }
        }
    }

    private val previewSlots = Semaphore(2)
    private val previewJobs = mutableMapOf<String, Job>()

    private fun cancelPreviewWork() {
        coverHydrationJob?.cancel()
        previewJobs.values.toList().forEach { it.cancel() }
    }

    private fun loadCachedStackedPreviewThumbnails(accountId: String, decks: List<CoursewareDeck>) {
        val repo = repository ?: return
        if (decks.isEmpty()) return
        viewModelScope.launch {
            val loaded = runCatching {
                repo.loadStackedPreviewThumbnails(accountId, decks.map { it.id })
            }.getOrDefault(emptyMap())
            if (loaded.isEmpty()) return@launch
            val revisionById = decks.associate { it.id to it.createdAtMs }
            _uiState.update { s ->
                val merged = LinkedHashMap(s.deckPreviewThumbnails)
                loaded.forEach { (deckId, pagesMap) ->
                    val rev = revisionById[deckId] ?: 0L
                    val key = deckPreviewCacheKey(accountId, deckId, rev)
                    val prev = merged[key].orEmpty()
                    merged[key] = prev + pagesMap
                }
                s.copy(deckPreviewThumbnails = merged)
            }
        }
    }

    fun requestVisibleDeckPreviewSample(deck: CoursewareDeck) {
        val state = _uiState.value
        val repo = repository ?: return
        if (!state.isLiveAccountMode || deck.pageCount <= 0) return
        val accountId = state.activeAccount?.accountId ?: return
        val key = deckPreviewCacheKey(accountId, deck.id, deck.createdAtMs)
        val existing = state.deckPreviewThumbnails[key].orEmpty()
        val expected = com.rainclass.pro.ui.components.stackedPreviewSlidePages(deck.pageCount)
        if (expected.isEmpty() || expected.all { it in existing }) return
        if (previewJobs[key]?.isActive == true) return
        val job = viewModelScope.launch {
            previewSlots.withPermit {
                val current = _uiState.value
                if (current.activeAccount?.accountId != accountId || current.openedReaderDeck != null ||
                    current.openedCoursewareCourseId !in listOf(deck.courseId, deck.classroomId) ||
                    expected.all { it in current.deckPreviewThumbnails[key].orEmpty() }
                ) return@withPermit
                val sampled = runCatching { repo.sampleDeckPreviewThumbnails(accountId, deck) }
                    .getOrDefault(emptyMap())
                if (isActive && sampled.isNotEmpty()) {
                    _uiState.update { s ->
                        val prev = s.deckPreviewThumbnails[key].orEmpty()
                        if (s.activeAccount?.accountId != accountId || prev == sampled) s
                        else s.copy(deckPreviewThumbnails = s.deckPreviewThumbnails + (key to (prev + sampled)))
                    }
                }
            }
        }
        previewJobs[key] = job
        job.invokeOnCompletion { previewJobs.remove(key, job) }
    }

    private fun hydrateMissingCoversInBackground(accountId: String, decks: List<CoursewareDeck>) {
        val repo = repository ?: return
        // Positive page counts are handled by the visible-row sampler. Avoid a second full fetch.
        val missingCounts = decks.filter { it.pageCount <= 0 }
        val needsHydration = missingCounts.any {
            it.coverUrl.isNullOrBlank() && (it.source == DeckSource.CLASS_CARD || it.source == DeckSource.LIVE_CACHE)
        }
        if (!needsHydration) return
        coverHydrationJob?.cancel()
        coverHydrationJob = viewModelScope.launch {
            runCatching {
                repo.hydrateMissingDeckCovers(accountId = accountId, decks = missingCounts)
            }
        }
    }

    fun setDeckFilter(source: DeckSource?) {
        _uiState.update { it.copy(selectedDeckFilter = source) }
    }

    fun toggleOnlyProblemDecks() {
        _uiState.update { it.copy(onlyProblemDecks = !it.onlyProblemDecks) }
    }

    fun toggleDeckSelection(deckId: String) {
        _uiState.update { state ->
            val next = state.selectedDeckIds.toMutableSet()
            if (!next.add(deckId)) next.remove(deckId)
            state.copy(selectedDeckIds = next)
        }
    }

    fun selectAllCourseDecks(onlyUndownloaded: Boolean) {
        _uiState.update { state ->
            val targetIds = state.filteredCourseDecks
                .filter { !onlyUndownloaded || !it.isExportedPdf }
                .map { it.id }
                .toSet()
            state.copy(selectedDeckIds = targetIds)
        }
    }

    fun clearSelectedDecks() {
        _uiState.update { it.copy(selectedDeckIds = emptySet()) }
    }

    fun setPdfDedupEnabled(enabled: Boolean) {
        repository?.savePdfDedupEnabled(enabled)
        _uiState.update {
            it.copy(
                pdfDedupEnabled = enabled,
            )
        }
    }

    fun startBatchPdfExport() {
        val state = _uiState.value
        val targets = state.filteredCourseDecks.filter { it.id in state.selectedDeckIds }
        if (targets.isEmpty()) return
        runNativePdfExportQueue(targets)
    }

    fun exportSingleDeckToPdf(deck: CoursewareDeck) {
        runNativePdfExportQueue(listOf(deck))
    }

    private fun buildDemoSlidesForExport(deck: CoursewareDeck): List<SlideItem> {
        val base = if (deck.courseId == "cls_cn_2026") {
            MockRainClassRepository.networkLiveSlides()
        } else {
            MockRainClassRepository.liveSlides()
        }
        // Append 2 visual-duplicate slides in demo decks so 8x8 perceptual dedup visibly exercises on device
        val extras = listOfNotNull(
            base.firstOrNull()?.copy(id = "${deck.id}_dup_1", pageIndex = base.size + 1, problemId = null, hasProblem = false),
            base.getOrNull(1)?.copy(id = "${deck.id}_dup_2", pageIndex = base.size + 2, problemId = null, hasProblem = false),
        )
        return (base + extras).mapIndexed { idx, slide ->
            slide.copy(id = "${deck.id}_demo_p${idx + 1}", pageIndex = idx + 1)
        }
    }

    private fun runNativePdfExportQueue(targets: List<CoursewareDeck>) {
        if (targets.isEmpty()) return
        val repo = repository
        if (repo == null) {
            runFallbackSimulatedExport(targets)
            return
        }

        val stateSnapshot = _uiState.value
        val accountId = if (stateSnapshot.isLiveAccountMode) stateSnapshot.activeAccount?.accountId else null
        val dedupEnabled = stateSnapshot.pdfDedupEnabled

        pdfJob?.cancel()
        pdfJob = viewModelScope.launch {
            var completed = 0
            var failed = 0
            var totalDedupSaved = 0
            var lastUri = ""
            var lastFileName = ""
            var lastDisplayPath = ""
            var lastSizeBytes = 0L
            var lastErrorMsg: String? = null

            try {
                targets.forEachIndexed { idx, deck ->
                    val remainingQueued = targets.drop(idx + 1).map { it.id }
                    val preloadedSlides = when {
                        accountId == null -> buildDemoSlidesForExport(deck)
                        _uiState.value.openedReaderDeck?.id == deck.id && _uiState.value.readerSlides.isNotEmpty() ->
                            _uiState.value.readerSlides
                        else -> null
                    }
                    val estTotal = (preloadedSlides?.size ?: deck.pageCount).coerceAtLeast(1)

                    _uiState.update {
                        it.copy(
                            pdfQueuedDeckIds = remainingQueued,
                            pdfTask = PdfExportTask(
                                deckId = deck.id,
                                title = deck.title,
                                currentPage = 0,
                                totalPages = estTotal,
                                cacheHits = 0,
                                skippedDuplicates = 0,
                                isRunning = true,
                                batchIndex = idx + 1,
                                batchTotal = targets.size,
                                completedCount = completed,
                                statusNote = "准备拉取页面并校验本地断点续传缓存…",
                                stageLabel = if (deck.source == DeckSource.HISTORY_ARCHIVE) "采集历史课堂" else "准备课件页图",
                                lastExportedUri = lastUri,
                                lastExportedFileName = lastFileName,
                                lastExportedDisplayPath = lastDisplayPath,
                                lastExportedSizeBytes = lastSizeBytes,
                                failedCount = failed,
                            ),
                        )
                    }

                    val res = repo.exportDeckToPdf(
                        accountId = accountId,
                        deck = deck,
                        preloadedSlides = preloadedSlides,
                        enableDedup = dedupEnabled,
                        onStatusMessage = { msg ->
                            _uiState.update { s ->
                                s.copy(
                                    pdfTask = s.pdfTask.copy(
                                        stageLabel = "采集课件页面",
                                        statusNote = msg,
                                    ),
                                )
                            }
                        },
                        onProgress = { prog ->
                            _uiState.update { s ->
                                s.copy(
                                    pdfTask = s.pdfTask.copy(
                                        currentPage = prog.currentPage,
                                        totalPages = prog.totalPages.coerceAtLeast(1),
                                        cacheHits = prog.cacheHits,
                                        skippedDuplicates = prog.skippedDuplicates,
                                        isRunning = true,
                                        stageLabel = prog.stage.label,
                                        statusNote = "${deck.title} · ${prog.stage.label} (${prog.currentPage}/${prog.totalPages})",
                                    ),
                                )
                            }
                        },
                    )

                    res.onSuccess { exported ->
                        completed += 1
                        totalDedupSaved += exported.skippedDuplicates
                        lastUri = exported.uriString
                        lastFileName = exported.fileName
                        lastDisplayPath = exported.displayPath
                        lastSizeBytes = exported.fileSizeBytes
                        val nowMs = System.currentTimeMillis()

                        _uiState.update { s ->
                            val nextDemoDecks = if (accountId == null) {
                                s.demoDecks.map { item ->
                                    if (item.id == deck.id) {
                                        item.copy(
                                            isExportedPdf = true,
                                            badge = "已下载 PDF",
                                            dedupSavedPages = exported.skippedDuplicates,
                                            exportedPdfUri = exported.uriString,
                                            exportedFileName = exported.fileName,
                                            exportedFileSizeBytes = exported.fileSizeBytes,
                                            exportedAtMs = nowMs,
                                        )
                                    } else item
                                }
                            } else {
                                s.demoDecks
                            }
                            val nextReaderDeck = s.openedReaderDeck?.let { rd ->
                                if (rd.id == deck.id) {
                                    rd.copy(
                                        isExportedPdf = true,
                                        badge = "已下载 PDF",
                                        dedupSavedPages = exported.skippedDuplicates,
                                        exportedPdfUri = exported.uriString,
                                        exportedFileName = exported.fileName,
                                        exportedFileSizeBytes = exported.fileSizeBytes,
                                        exportedAtMs = nowMs,
                                    )
                                } else rd
                            }
                            s.copy(
                                demoDecks = nextDemoDecks,
                                openedReaderDeck = nextReaderDeck,
                                selectedDeckIds = s.selectedDeckIds - deck.id,
                                pdfTask = s.pdfTask.copy(
                                    completedCount = completed,
                                    lastExportedUri = exported.uriString,
                                    lastExportedFileName = exported.fileName,
                                    lastExportedDisplayPath = exported.displayPath,
                                    lastExportedSizeBytes = exported.fileSizeBytes,
                                ),
                            )
                        }
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        failed += 1
                        lastErrorMsg = err.message ?: "导出失败"
                        _uiState.update { s ->
                            s.copy(
                                pdfTask = s.pdfTask.copy(
                                    failedCount = failed,
                                    statusNote = "「${deck.title}」导出失败：$lastErrorMsg",
                                ),
                            )
                        }
                    }
                }

                val sizeLabel = PdfShareHelper.formatFileSize(lastSizeBytes)
                val dedupSuffix = if (totalDedupSaved > 0) "，8×8 去重省 $totalDedupSaved 页" else ""
                val finishSummary = when {
                    completed == 0 -> "导出未成功：${lastErrorMsg ?: "未能获取到有效课件页面"}"
                    targets.size == 1 -> buildString {
                        append("已导出零白边 PDF")
                        if (sizeLabel.isNotBlank()) append(" ($sizeLabel)")
                        append(dedupSuffix)
                        append(" · $lastDisplayPath")
                    }
                    failed == 0 -> "批量导出完成：共 $completed 份零白边 PDF$dedupSuffix（已存入 Download/RainClassPro/）"
                    else -> "批量导出完成：成功 $completed 份，失败 $failed 份$dedupSuffix"
                }

                _uiState.update { s ->
                    s.copy(
                        pdfQueuedDeckIds = emptyList(),
                        pdfTask = s.pdfTask.copy(
                            isRunning = false,
                            stageLabel = if (completed > 0) "导出完成" else "导出中断",
                            statusNote = finishSummary,
                            completedCount = completed,
                            failedCount = failed,
                            lastExportedUri = lastUri,
                            lastExportedFileName = lastFileName,
                            lastExportedDisplayPath = lastDisplayPath,
                            lastExportedSizeBytes = lastSizeBytes,
                        ),
                        snackbarMessage = finishSummary,
                    )
                }
            } catch (_: CancellationException) {
                val remaining = (targets.size - completed).coerceAtLeast(0)
                val cancelNote = "已取消导出：已完成 $completed 份，剩余 $remaining 份（已下载页图已保留，再次导出秒续传）"
                _uiState.update { s ->
                    s.copy(
                        pdfQueuedDeckIds = emptyList(),
                        pdfTask = s.pdfTask.copy(
                            isRunning = false,
                            stageLabel = "已暂停（可断点续传）",
                            statusNote = cancelNote,
                            completedCount = completed,
                            failedCount = failed,
                            lastExportedUri = lastUri,
                            lastExportedFileName = lastFileName,
                            lastExportedDisplayPath = lastDisplayPath,
                            lastExportedSizeBytes = lastSizeBytes,
                        ),
                        snackbarMessage = cancelNote,
                    )
                }
            }
        }
    }

    private fun runFallbackSimulatedExport(targets: List<CoursewareDeck>) {
        if (targets.isEmpty()) return
        pdfJob?.cancel()
        pdfJob = viewModelScope.launch {
            var completed = 0
            try {
                targets.forEachIndexed { idx, deck ->
                    _uiState.update {
                        it.copy(
                            pdfQueuedDeckIds = targets.drop(idx + 1).map { d -> d.id },
                            pdfTask = PdfExportTask(
                                deckId = deck.id,
                                title = deck.title,
                                currentPage = 0,
                                totalPages = deck.pageCount.coerceAtLeast(1),
                                cacheHits = 0,
                                skippedDuplicates = 0,
                                isRunning = true,
                                batchIndex = idx + 1,
                                batchTotal = targets.size,
                                completedCount = completed,
                                stageLabel = "零白边组装 + 8×8 去重",
                                statusNote = "正在收集页面并执行 8×8 感知去重…",
                            ),
                        )
                    }
                    val steps = 4
                    for (s in 1..steps) {
                        delay(40L)
                        val page = ((deck.pageCount.coerceAtLeast(1) * s) / steps)
                            .coerceAtMost(deck.pageCount.coerceAtLeast(1))
                        _uiState.update {
                            it.copy(
                                pdfTask = it.pdfTask.copy(
                                    currentPage = page,
                                    cacheHits = (page * 0.58f).toInt(),
                                    skippedDuplicates = (page / 13).coerceAtMost(deck.dedupSavedPages.coerceAtLeast(2)),
                                    isRunning = true,
                                ),
                            )
                        }
                    }
                    completed += 1
                    _uiState.update { s ->
                        s.copy(
                            demoDecks = s.demoDecks.map {
                                if (it.id == deck.id) {
                                    it.copy(
                                        isExportedPdf = true,
                                        badge = "已下载 PDF",
                                        dedupSavedPages = it.dedupSavedPages.coerceAtLeast(2),
                                    )
                                } else it
                            },
                            selectedDeckIds = s.selectedDeckIds - deck.id,
                            pdfTask = s.pdfTask.copy(completedCount = completed),
                        )
                    }
                }
                val finishSummary = "批量下载完成：共 ${targets.size} 份零白边横屏 PDF"
                _uiState.update { s ->
                    s.copy(
                        pdfQueuedDeckIds = emptyList(),
                        pdfTask = s.pdfTask.copy(isRunning = false, statusNote = finishSummary),
                        snackbarMessage = finishSummary,
                    )
                }
            } catch (_: CancellationException) {
                val remaining = (targets.size - completed).coerceAtLeast(0)
                val cancelNote = "已取消下载：已完成 $completed 份，未下载 $remaining 份（已完成文件已保留）"
                _uiState.update { s ->
                    s.copy(
                        pdfQueuedDeckIds = emptyList(),
                        pdfTask = s.pdfTask.copy(isRunning = false, statusNote = cancelNote),
                        snackbarMessage = cancelNote,
                    )
                }
            }
        }
    }

    fun cancelPdfExport() {
        pdfJob?.cancel()
    }

    // --- 0.4.0 Unified AI Companion Workbench & Answer Engine V2 ---

    fun setAiMode(mode: AiWorkspaceMode) {
        _uiState.update { it.copy(aiMode = mode) }
    }

    fun toggleSlideSourceMode() {
        _uiState.update { state ->
            val next = if (state.slideSourceMode == SlideSourceMode.TEACHER) {
                SlideSourceMode.SELECTED
            } else {
                SlideSourceMode.TEACHER
            }
            state.copy(slideSourceMode = next)
        }
    }

    fun toggleAttachCurrentSlide() {
        val state = _uiState.value
        val boundSlide = resolveCurrentSlideForCompanion(state)
        if (boundSlide == null) {
            _uiState.update { it.copy(snackbarMessage = "当前暂无可附带的课堂或课件页面") }
            return
        }
        val exists = state.aiAttachments.any {
            it.slidePageIndex == boundSlide.pageIndex && it.localUri == null
        }
        _uiState.update { s ->
            val next = if (exists) {
                s.aiAttachments.filterNot { it.slidePageIndex == boundSlide.pageIndex && it.localUri == null }
            } else {
                val deckTitle = s.activeSession?.presentationTitle?.ifBlank { s.activeSession?.courseName }
                    ?: s.openedReaderDeck?.title
                    ?: s.aiContextAnchor?.title
                val added = AiAttachment(
                    id = "slide_${boundSlide.id}",
                    label = "PPT 第 ${boundSlide.pageIndex} 页",
                    slidePageIndex = boundSlide.pageIndex,
                    sourceUrl = boundSlide.imageUrl,
                    deckTitle = deckTitle,
                    slideTextContext = buildSlideTextContext(boundSlide),
                )
                deduplicateAiAttachments(s.aiAttachments + added).takeLast(4)
            }
            s.copy(aiAttachments = next)
        }
    }

    private fun resolveCurrentSlideForCompanion(state: RainClassUiState): SlideItem? {
        val liveSlide = if (state.activeSession != null && state.liveSlides.isNotEmpty()) {
            if (state.slideSourceMode == SlideSourceMode.TEACHER) {
                state.activeSession?.teacherSlide
            } else {
                state.activeSession?.currentSlide
            }
        } else {
            null
        }
        if (liveSlide != null) return liveSlide
        if (state.openedReaderDeck != null && state.readerSlides.isNotEmpty()) {
            return state.currentReaderSlide
        }
        val anchor = state.aiContextAnchor
        if (anchor != null && anchor.slidesSnapshot.isNotEmpty()) {
            return anchor.slidesSnapshot.firstOrNull { it.pageIndex == anchor.slidePageIndex }
                ?: anchor.slidesSnapshot.firstOrNull()
        }
        return null
    }

    fun attachCurrentSlideForCompanion(): Boolean {
        val state = _uiState.value
        val slide = resolveCurrentSlideForCompanion(state)
        if (slide == null) {
            _uiState.update { it.copy(snackbarMessage = "当前未进入课堂且无已打开课件，无法附带当前页") }
            return false
        }
        val deckTitle = state.activeSession?.presentationTitle?.ifBlank { state.activeSession?.courseName }
            ?: state.openedReaderDeck?.title
            ?: state.aiContextAnchor?.title
        val candidate = AiAttachment(
            id = "slide_${slide.id}",
            label = "PPT 第 ${slide.pageIndex} 页",
            slidePageIndex = slide.pageIndex,
            sourceUrl = slide.imageUrl,
            deckTitle = deckTitle,
            slideTextContext = buildSlideTextContext(slide),
        )
        val alreadyAttached = state.aiAttachments.any {
            aiAttachmentIdentityKey(it) == aiAttachmentIdentityKey(candidate) ||
                (it.slidePageIndex == slide.pageIndex && it.localUri == null)
        }
        if (alreadyAttached) {
            _uiState.update { it.copy(snackbarMessage = "第 ${slide.pageIndex} 页已在附件列表中") }
            return true
        }
        _uiState.update { s ->
            val next = deduplicateAiAttachments(s.aiAttachments + candidate).takeLast(4)
            val warning = if (s.activeAiProfile?.supportsVision == false && candidate.slideTextContext.isBlank()) {
                "已附带第 ${slide.pageIndex} 页，但当前模型不支持识图，发送前请切换多模态模型"
            } else {
                s.snackbarMessage
            }
            s.copy(aiAttachments = next, snackbarMessage = warning)
        }
        return true
    }

    fun toggleSlideAttachment(slide: SlideItem) {
        val attId = "slide_${slide.id}"
        _uiState.update { state ->
            val exists = state.aiAttachments.any { it.id == attId || (it.slidePageIndex == slide.pageIndex && it.localUri == null) }
            val next = if (exists) {
                state.aiAttachments.filterNot { it.id == attId || (it.slidePageIndex == slide.pageIndex && it.localUri == null) }
            } else {
                val deckTitle = state.activeSession?.presentationTitle?.ifBlank { state.activeSession?.courseName }
                    ?: state.openedReaderDeck?.title
                    ?: state.aiContextAnchor?.title
                deduplicateAiAttachments(
                    state.aiAttachments + AiAttachment(
                        id = attId,
                        label = "PPT 第 ${slide.pageIndex} 页",
                        slidePageIndex = slide.pageIndex,
                        sourceUrl = slide.imageUrl,
                        deckTitle = deckTitle,
                        slideTextContext = buildSlideTextContext(slide),
                    ),
                ).takeLast(4)
            }
            state.copy(aiAttachments = next)
        }
    }

    fun addLocalPhotoAttachment(uriString: String) {
        val cleanUri = uriString.trim()
        if (cleanUri.isEmpty()) return
        val existingDup = _uiState.value.aiAttachments.any { it.localUri?.trim() == cleanUri }
        if (existingDup) {
            _uiState.update { it.copy(snackbarMessage = "该图片已在附件列表中") }
            return
        }
        val attId = "photo_${System.currentTimeMillis()}_${aiRequestSeq.incrementAndGet()}"
        // Leave visible label empty so chat bubbles never display "相册 1" / "相册图片 1" badges (#22)
        val att = AiAttachment(
            id = attId,
            label = "",
            localUri = cleanUri,
        )
        _uiState.update { state ->
            val next = deduplicateAiAttachments(state.aiAttachments + att).takeLast(4)
            val notice = if (state.activeAiProfile?.supportsVision == false) {
                "当前模型不支持图片输入，请切换多模态模型或移除图片后再发送"
            } else {
                state.snackbarMessage
            }
            state.copy(
                aiAttachments = next,
                snackbarMessage = notice,
            )
        }
        val repo = repository ?: return
        viewModelScope.launch {
            val persistedUri = repo.persistLocalAttachmentPhoto(cleanUri)
            if (persistedUri != cleanUri) {
                _uiState.update { state ->
                    val updated = state.aiAttachments.map { item ->
                        if (item.id == attId) item.copy(localUri = persistedUri) else item
                    }
                    state.copy(aiAttachments = deduplicateAiAttachments(updated))
                }
            }
        }
    }

    fun removeAiAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(aiAttachments = state.aiAttachments.filterNot { it.id == attachmentId })
        }
    }

    fun setCollapseThinkingEnabled(enabled: Boolean) {
        repository?.saveCollapseThinkingEnabled(enabled)
        _uiState.update { it.copy(collapseThinkingEnabled = enabled) }
    }

    fun startNewAiSession() {
        if (_uiState.value.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        aiSessionMessagesJob?.cancel()
        val newSessionId = createBlankAiSessionId()
        _uiState.update {
            it.copy(
                isAiStreaming = false,
                activeAiSessionId = newSessionId,
                aiMessages = emptyList(),
                aiAttachments = emptyList(),
                aiContextAnchor = null,
                expandedThinkingIds = emptySet(),
            )
        }
    }

    fun selectAiSession(sessionId: String) {
        val current = _uiState.value
        if (sessionId == current.activeAiSessionId && (current.aiMessages.isNotEmpty() || current.isAiStreaming)) {
            return
        }
        if (current.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        _uiState.update {
            it.copy(
                isAiStreaming = false,
                activeAiSessionId = sessionId,
                aiMessages = emptyList(),
                aiAttachments = emptyList(),
                aiContextAnchor = null,
                expandedThinkingIds = emptySet(),
            )
        }
        observeActiveAiSessionMessages(sessionId)
    }

    fun deleteAiSession(sessionId: String) {
        val wasActive = _uiState.value.activeAiSessionId == sessionId
        if (wasActive) {
            val gen = activeAiGeneration
            if (gen != null && gen.sessionId == sessionId) {
                activeAiGeneration = null
                activeAiRequestId.compareAndSet(gen.requestId, 0L)
                gen.job.cancel(CancellationException("Session deleted"))
                viewModelScope.launch(Dispatchers.IO) { gen.cancelSignal.cancel() }
            }
            aiStreamJob = null
            aiSessionMessagesJob?.cancel()
        }
        viewModelScope.launch {
            val deleted = runCatching {
                repository?.deleteAiSession(sessionId)
            }
            deleted.onSuccess {
                if (wasActive) {
                    val freshId = createBlankAiSessionId()
                    _uiState.update {
                        it.copy(
                            isAiStreaming = false,
                            activeAiSessionId = freshId,
                            aiMessages = emptyList(),
                            aiAttachments = emptyList(),
                            aiContextAnchor = null,
                            expandedThinkingIds = emptySet(),
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = err.message ?: "删除历史会话失败，请稍后重试")
                }
            }
        }
    }

    fun clearAiChat() {
        startNewAiSession()
    }

    fun stopAiStreaming(showNotice: Boolean = true) {
        val gen = activeAiGeneration
        if (gen == null) {
            // Idempotent repeat tap: ensure streaming flag is cleared without side effects
            _uiState.update { s ->
                if (s.isAiStreaming) s.copy(isAiStreaming = false) else s
            }
            return
        }

        // 1. Synchronously revoke write authority before touching network or coroutines
        activeAiGeneration = null
        activeAiRequestId.compareAndSet(gen.requestId, 0L)
        aiStreamJob = null

        // 2. Snapshot currently displayed partial content & restore send-ready UI immediately
        var stoppedPartialToPersist: AiChatMessage? = null
        _uiState.update { s ->
            if (s.activeAiSessionId != gen.sessionId) {
                s.copy(
                    isAiStreaming = false,
                    snackbarMessage = if (showNotice) "已停止生成" else s.snackbarMessage,
                )
            } else {
                val existingAi = s.aiMessages.firstOrNull { it.id == gen.aiMsgId }
                val nextMessages = if (
                    existingAi != null &&
                    (existingAi.content.isNotBlank() || existingAi.thinking.isNotBlank())
                ) {
                    val stoppedMsg = existingAi.copy(isStopped = true)
                    stoppedPartialToPersist = stoppedMsg
                    s.aiMessages.map { if (it.id == gen.aiMsgId) stoppedMsg else it }
                } else {
                    // Zero output: never leave an empty assistant bubble behind
                    s.aiMessages.filterNot { it.id == gen.aiMsgId }
                }
                s.copy(
                    isAiStreaming = false,
                    aiMessages = nextMessages,
                    expandedThinkingIds = s.expandedThinkingIds - gen.aiMsgId,
                    snackbarMessage = if (showNotice) "已停止生成" else s.snackbarMessage,
                )
            }
        }

        // 3. Cancel coroutine and abort HTTP socket/stream immediately on IO dispatcher
        gen.job.cancel(CancellationException("User stopped AI generation"))
        viewModelScope.launch(Dispatchers.IO) {
            gen.cancelSignal.cancel()
        }

        // 4. Persist partial stopped reply ONCE (outside cancelled job scope)
        val repo = repository
        val toSave = stoppedPartialToPersist
        if (repo != null && toSave != null) {
            pendingAiDbWrites.incrementAndGet()
            viewModelScope.launch(Dispatchers.IO + NonCancellable) {
                try {
                    runCatching {
                        repo.upsertAiMessage(toSave)
                        val latestTitle = _uiState.value.aiSessions
                            .firstOrNull { it.id == gen.sessionId }
                            ?.title
                            ?.takeIf { it.isNotBlank() }
                            ?: gen.sessionTitle
                        val previewText = toSave.content.ifBlank { toSave.thinking }
                            .replace('\n', ' ')
                            .take(60)
                        repo.upsertAiSession(
                            AiChatSession(
                                id = gen.sessionId,
                                title = latestTitle,
                                preview = previewText,
                                messageCount = gen.historyCountBeforeSend + 2,
                                createdAtMs = gen.sessionCreatedAtMs,
                                updatedAtMs = System.currentTimeMillis(),
                                modelDisplayName = gen.sessionModelDisplayName,
                                modelId = gen.sessionModelId,
                                providerId = gen.sessionProviderId,
                                providerBaseUrl = gen.sessionProviderBaseUrl,
                            ),
                        )
                    }
                } finally {
                    pendingAiDbWrites.decrementAndGet()
                }
            }
        }
    }

    fun toggleThinkingExpanded(messageId: String) {
        _uiState.update { state ->
            val next = state.expandedThinkingIds.toMutableSet()
            if (!next.add(messageId)) next.remove(messageId)
            state.copy(expandedThinkingIds = next)
        }
    }

    /**
     * Triggered from Classroom Studio's "AI 解析" / "AI 讲解本页" button:
     * attaches the active problem or current slide and launches Answer Engine V2 immediately.
     * In Dual-Pane Split-Screen mode ([stayInClassroom] = true), stays on the Classroom tab so
     * the embedded right-pane AI Companion streams right beside the PPT without leaving class.
     */
    fun triggerClassroomAiSolve(stayInClassroom: Boolean = false) {
        val state = _uiState.value
        val activeSession = state.activeSession
        if (activeSession == null) {
            selectDestination(MainDestination.AI)
            return
        }
        val activeProfile = state.activeAiProfile
        if (activeProfile == null || !activeProfile.hasApiKey) {
            openSettings(SettingsSubPage.AI_MODELS)
            return
        }
        val activeProb = activeSession.activeProblem
        val hasProblem = activeProb != null && activeSession.hasActiveProblem
        val probSlide = if (activeProb != null && activeSession.hasActiveProblem) {
            activeSession.slides.firstOrNull { it.pageIndex == activeProb.slideIndex }
                ?: activeSession.teacherSlide
        } else {
            activeSession.currentSlide
        }
        val autoAttachments = listOf(
            AiAttachment(
                id = if (hasProblem) "solve_${probSlide.id}" else "slide_${probSlide.id}",
                label = if (hasProblem) "题目页 P${probSlide.pageIndex}" else "PPT 第 ${probSlide.pageIndex} 页",
                slidePageIndex = probSlide.pageIndex,
                sourceUrl = probSlide.imageUrl,
                deckTitle = activeSession.presentationTitle.ifBlank { activeSession.courseName },
                slideTextContext = buildSlideTextContext(probSlide),
            ),
        )

        val classroomAnchor = AiOriginAnchor(
            kind = AiOriginKind.CLASSROOM,
            courseName = activeSession.courseName,
            title = activeSession.courseName,
            slidePageIndex = probSlide.pageIndex,
            slidesSnapshot = activeSession.slides,
        )

        if (state.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        val latestState = _uiState.value
        val shouldStartFresh = latestState.aiMessages.isNotEmpty() ||
            latestState.aiSessions.any { it.id == latestState.activeAiSessionId }
        val targetSessionId = if (shouldStartFresh) {
            aiSessionMessagesJob?.cancel()
            createBlankAiSessionId()
        } else {
            latestState.activeAiSessionId
        }

        _uiState.update {
            it.copy(
                selectedDestination = if (stayInClassroom) MainDestination.CLASSROOM else MainDestination.AI,
                activeAiSessionId = targetSessionId,
                aiMessages = if (shouldStartFresh) emptyList() else it.aiMessages,
                expandedThinkingIds = if (shouldStartFresh) emptySet() else it.expandedThinkingIds,
                aiAttachments = autoAttachments,
                aiContextAnchor = classroomAnchor,
                showSettings = false,
                showDownloadsManager = false,
                downloadsOrigin = null,
                settingsSubPage = null,
                settingsEnteredDirectlyToSubPage = false,
            )
        }
        val promptText = if (hasProblem) "" else "请讲解第 ${probSlide.pageIndex} 页课件的核心要点。"
        sendAiMessage(promptText, forceSolveActiveProblem = hasProblem)
    }

    fun applyAiAnswersToClassroom(answers: List<String>, questionType: QuestionType?) {
        if (answers.isEmpty()) return
        val state = _uiState.value
        val activeSession = state.activeSession
        if (activeSession != null && state.isLiveAccountMode && repository != null) {
            repository.lessonSessionManager.applyAiDraftAnswer(
                sessionId = activeSession.sessionId,
                answers = answers,
                questionType = questionType,
            )
        } else if (activeSession != null) {
            val resolvedType = questionType ?: activeSession.activeProblem?.type ?: QuestionType.SINGLE
            updateActiveSession { s ->
                when (resolvedType) {
                    QuestionType.SINGLE, QuestionType.JUDGE -> {
                        val key = answers.first()
                        s.copy(selectedOption = key, selectedOptions = setOf(key))
                    }
                    QuestionType.MULTIPLE, QuestionType.VOTE -> {
                        s.copy(selectedOptions = answers.toSet(), selectedOption = answers.sorted().joinToString("、"))
                    }
                    QuestionType.FILL -> {
                        val count = maxOf(s.activeProblem?.blankCount ?: 1, answers.size)
                        s.copy(fillBlankInputs = List(count) { idx -> answers.getOrElse(idx) { "" } })
                    }
                    QuestionType.SUBJECTIVE -> {
                        s.copy(subjectiveInput = answers.joinToString("\n"))
                    }
                }
            }
        }
        _uiState.update {
            it.copy(
                selectedDestination = MainDestination.CLASSROOM,
            )
        }
    }

    fun retryLastAiMessage() {
        val state = _uiState.value
        if (state.isAiStreaming) return
        val lastUser = state.aiMessages.lastOrNull { it.isUser } ?: return
        sendAiMessage(lastUser.content)
    }

    fun sendAiMessage(
        rawPrompt: String,
        forceSolveActiveProblem: Boolean = false,
    ): Boolean {
        val state = _uiState.value
        if (state.isAiStreaming) return false

        val activeProfile = state.activeAiProfile
        val repo = repository
        if (repo == null || activeProfile == null || !activeProfile.hasApiKey) {
            openSettings(SettingsSubPage.AI_MODELS)
            return false
        }

        val trimmedPrompt = rawPrompt.trim()
        val effectiveAttachments = deduplicateAiAttachments(state.aiAttachments)
        val activeSession = state.activeSession
        val classroomProblem = activeSession?.takeIf { it.hasActiveProblem }?.activeProblem

        // Unified AI Companion: ONLY invoke Answer Engine V2 when explicitly triggered from Classroom's
        // "AI 解析" action (`forceSolveActiveProblem = true`), never hijacking standalone questions!
        val solveProblemTarget = if (forceSolveActiveProblem) classroomProblem else null

        if (trimmedPrompt.isEmpty() && solveProblemTarget == null && effectiveAttachments.isEmpty()) {
            return false
        }

        val hasImageAttachments = effectiveAttachments.any { !it.localUri.isNullOrBlank() || !it.sourceUrl.isNullOrBlank() }
        if (hasImageAttachments && !activeProfile.supportsVision && effectiveAttachments.all { it.slideTextContext.isBlank() }) {
            _uiState.update {
                it.copy(snackbarMessage = "当前模型不支持图片输入，请切换多模态模型或移除图片后再发送")
            }
            return false
        }

        val userText = when {
            trimmedPrompt.isNotEmpty() -> trimmedPrompt
            solveProblemTarget != null ->
                "【Answer Engine V2 速解】第 ${solveProblemTarget.slideIndex} 页${solveProblemTarget.type.label}：${solveProblemTarget.body.take(48)}"
            else -> ""
        }

        val now = System.currentTimeMillis()
        val currentSessionId = state.activeAiSessionId.ifBlank { createBlankAiSessionId() }
        val usedModelDisplayName = activeProfile.activeModelDisplayName
            .ifBlank { activeProfile.effectiveModel.ifBlank { activeProfile.name } }
        val usedModelId = activeProfile.effectiveModel
        val usedProviderId = activeProfile.providerId
        val usedProviderBaseUrl = activeProfile.baseUrl
        val requestId = aiRequestSeq.incrementAndGet()
        val cancelSignal = StreamCancelSignal()

        val userMsg = AiChatMessage(
            id = "u_${now}_$requestId",
            sessionId = currentSessionId,
            isUser = true,
            content = userText,
            attachedSlidePage = effectiveAttachments.firstOrNull()?.slidePageIndex,
            attachedPages = effectiveAttachments.mapNotNull { it.slidePageIndex },
            attachmentLabels = effectiveAttachments.map { it.label },
            attachmentMediaUris = effectiveAttachments.map { it.localUri ?: it.sourceUrl.orEmpty() },
            createdAtMs = now,
        )
        val aiMsgId = "a_${now + 1}_$requestId"
        val initialAiMsg = AiChatMessage(
            id = aiMsgId,
            sessionId = currentSessionId,
            isUser = false,
            content = "",
            thinking = "",
            createdAtMs = now + 1,
            modelDisplayName = usedModelDisplayName,
            modelId = usedModelId,
            providerId = usedProviderId,
            providerBaseUrl = usedProviderBaseUrl,
        )

        val historyBeforeSend = state.aiMessages
        val isFirstTurnInSession = historyBeforeSend.isEmpty()
        val existingSession = state.aiSessions.firstOrNull { it.id == currentSessionId }
        val fallbackSessionTitle = userText.replace('\n', ' ').trim().take(28).ifBlank {
            effectiveAttachments.firstOrNull()?.let { att ->
                att.slidePageIndex?.let { "课件第 $it 页提问" } ?: "图片提问"
            } ?: "新对话"
        }
        val sessionTitle = existingSession?.title?.takeIf { it.isNotBlank() } ?: fallbackSessionTitle
        val sessionCreatedAt = existingSession?.createdAtMs ?: now
        // Preserve the historical session's original recorded model so later model switches never mutate past sessions
        val sessionModelDisplayName = existingSession?.modelDisplayName?.takeIf { it.isNotBlank() } ?: usedModelDisplayName
        val sessionModelId = existingSession?.modelId?.takeIf { it.isNotBlank() } ?: usedModelId
        val sessionProviderId = existingSession?.providerId?.takeIf { it.isNotBlank() } ?: usedProviderId
        val sessionProviderBaseUrl = existingSession?.providerBaseUrl?.takeIf { it.isNotBlank() } ?: usedProviderBaseUrl
        val titleUserContext = buildString {
            when {
                solveProblemTarget != null -> {
                    append("${solveProblemTarget.type.label}：${solveProblemTarget.body.take(320)}")
                    if (trimmedPrompt.isNotBlank()) append("\n补充要求：$trimmedPrompt")
                }
                userText.isNotBlank() -> append(userText.take(400))
                else -> append("图片或课件提问")
            }
            if (effectiveAttachments.isNotEmpty()) {
                append("\n附带内容：")
                append(effectiveAttachments.joinToString("、") { it.label })
            }
        }.trim()
        val promptForLlm = userText.ifBlank { "请结合我附带的图片或课件内容，讲解核心要点并给出解答。" }

        activeAiRequestId.set(requestId)
        _uiState.update {
            it.copy(
                isAiStreaming = true,
                activeAiSessionId = currentSessionId,
                aiMessages = it.aiMessages + userMsg + initialAiMsg,
                aiAttachments = emptyList(),
                aiDraftBySession = it.aiDraftBySession - currentSessionId - state.activeAiSessionId,
                expandedThinkingIds = it.expandedThinkingIds + aiMsgId,
            )
        }
        observeActiveAiSessionMessages(currentSessionId)

        val launchedJob = viewModelScope.launch {
            fun hasWriteAuthority(): Boolean =
                activeAiRequestId.get() == requestId && !cancelSignal.isCancelled

            val persistedAttachments = deduplicateAiAttachments(
                effectiveAttachments.map { att ->
                    val rawLocal = att.localUri
                    if (!rawLocal.isNullOrBlank() && !rawLocal.startsWith("file://")) {
                        att.copy(localUri = repo.persistLocalAttachmentPhoto(rawLocal))
                    } else {
                        att
                    }
                },
            )
            val persistedUserMsg = userMsg.copy(
                attachmentMediaUris = persistedAttachments.map { it.localUri ?: it.sourceUrl.orEmpty() },
            )
            if (persistedUserMsg.attachmentMediaUris != userMsg.attachmentMediaUris && hasWriteAuthority()) {
                updateAiMessageInUi(currentSessionId, userMsg.id) { persistedUserMsg }
            }
            // User's submitted prompt is persisted even if assistant generation is stopped before first token
            pendingAiDbWrites.incrementAndGet()
            try {
                withContext(NonCancellable) {
                    repo.upsertAiMessage(persistedUserMsg)
                    repo.upsertAiSession(
                        AiChatSession(
                            id = currentSessionId,
                            title = sessionTitle,
                            preview = userText.ifBlank {
                                effectiveAttachments.firstOrNull()?.label ?: "图片提问"
                            }.replace('\n', ' ').take(60),
                            messageCount = historyBeforeSend.size + 1,
                            createdAtMs = sessionCreatedAt,
                            updatedAtMs = now,
                            modelDisplayName = sessionModelDisplayName,
                            modelId = sessionModelId,
                            providerId = sessionProviderId,
                            providerBaseUrl = sessionProviderBaseUrl,
                        ),
                    )
                }
            } finally {
                pendingAiDbWrites.decrementAndGet()
            }

            if (!hasWriteAuthority()) return@launch

            var autoCollapsedThinking = false
            var lastUiEmitMs = 0L
            val handleStreamProgress: (StreamProgress) -> Unit = { progress ->
                if (hasWriteAuthority()) {
                    val shouldAutoCollapse = shouldAutoCollapseThinking(autoCollapsedThinking, progress.content)
                    if (shouldAutoCollapse) {
                        autoCollapsedThinking = true
                    }
                    val nowMs = System.currentTimeMillis()
                    // Immediate emit on first token or thinking->answer auto-collapse; ~25Hz (40ms) throttle in between
                    if (shouldAutoCollapse || lastUiEmitMs == 0L || (nowMs - lastUiEmitMs) >= 40L) {
                        lastUiEmitMs = nowMs
                        _uiState.update { s ->
                            if (!hasWriteAuthority() || s.activeAiSessionId != currentSessionId) {
                                s
                            } else {
                                s.copy(
                                    expandedThinkingIds = if (shouldAutoCollapse) s.expandedThinkingIds - aiMsgId else s.expandedThinkingIds,
                                    aiMessages = s.aiMessages.map { msg ->
                                        if (msg.id == aiMsgId) {
                                            msg.copy(
                                                content = progress.content,
                                                thinking = progress.thinking,
                                                thinkingDurationSec = progress.thinkingDurationSec,
                                            )
                                        } else {
                                            msg
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            try {
                if (solveProblemTarget != null) {
                    val slideCtx = persistedAttachments.joinToString("\n\n") { it.slideTextContext }.trim()
                    val execution = repo.runAnswerEngineSolve(
                        profile = activeProfile,
                        problem = solveProblemTarget,
                        attachments = persistedAttachments,
                        slideContextText = slideCtx,
                        extraInstruction = trimmedPrompt,
                        cancelSignal = cancelSignal,
                        onProgress = handleStreamProgress,
                    )
                    if (!hasWriteAuthority()) return@launch
                    when (val out = execution.outcome) {
                        is LlmStreamOutcome.Success -> {
                            if (!autoCollapsedThinking) {
                                autoCollapsedThinking = true
                                _uiState.update { s ->
                                    if (!hasWriteAuthority()) s else s.copy(expandedThinkingIds = s.expandedThinkingIds - aiMsgId)
                                }
                            }
                            val parsed = execution.parsedAnswer
                            val validAnswers = parsed?.takeIf { it.isValid }?.answers.orEmpty()
                            val displayLines = if (validAnswers.isNotEmpty()) {
                                formatAnswerDisplayLines(solveProblemTarget, validAnswers)
                            } else {
                                emptyList()
                            }
                            val resolvedContent = execution.strippedDisplayContent.ifBlank {
                                resolveEmptyContentFallback(out)
                            }
                            val finalMsg = AiChatMessage(
                                id = aiMsgId,
                                sessionId = currentSessionId,
                                isUser = false,
                                content = resolvedContent,
                                thinking = out.thinking,
                                thinkingDurationSec = out.thinkingDurationSec,
                                suggestedOption = parsed?.takeIf { it.isValid }?.formattedAnswerSummary,
                                suggestedAnswers = validAnswers,
                                suggestedAnswerDisplayLines = displayLines,
                                suggestedQuestionType = parsed?.questionType,
                                suggestedProblemId = solveProblemTarget.problemId,
                                suggestedConfidence = parsed?.takeIf { it.isValid }?.confidencePercent,
                                parseStageLabel = parsed?.parseStage?.label,
                                createdAtMs = now + 1,
                                modelDisplayName = usedModelDisplayName,
                                modelId = usedModelId,
                                providerId = usedProviderId,
                                providerBaseUrl = usedProviderBaseUrl,
                            )
                            if (!hasWriteAuthority()) return@launch
                            updateAiMessageInUi(currentSessionId, aiMsgId) { finalMsg }
                            repo.upsertAiMessage(finalMsg)
                            val latestTitle = _uiState.value.aiSessions
                                .firstOrNull { it.id == currentSessionId }
                                ?.title
                                ?.takeIf { it.isNotBlank() }
                                ?: sessionTitle
                            repo.upsertAiSession(
                                AiChatSession(
                                    id = currentSessionId,
                                    title = latestTitle,
                                    preview = resolvedContent.replace('\n', ' ').take(60),
                                    messageCount = historyBeforeSend.size + 2,
                                    createdAtMs = sessionCreatedAt,
                                    updatedAtMs = System.currentTimeMillis(),
                                    modelDisplayName = sessionModelDisplayName,
                                    modelId = sessionModelId,
                                    providerId = sessionProviderId,
                                    providerBaseUrl = sessionProviderBaseUrl,
                                ),
                            )
                            if (isFirstTurnInSession) {
                                launchAutoSessionTitleGeneration(
                                    repo = repo,
                                    profile = activeProfile,
                                    sessionId = currentSessionId,
                                    userContext = titleUserContext,
                                    assistantReply = resolvedContent,
                                )
                            }

                            if (parsed != null && parsed.isValid) {
                                if (state.isLiveAccountMode) {
                                    activeSession?.let { sess ->
                                        repo.lessonSessionManager.applyAiRecommendation(
                                            sessionId = sess.sessionId,
                                            problemId = solveProblemTarget.problemId,
                                            suggestedAnswers = parsed.answers,
                                            confidence = parsed.confidence,
                                            shortReason = parsed.reasoningSummary.ifBlank { "Answer Engine V2 校验通过" },
                                        )
                                    }
                                } else {
                                    updateActiveSession { s ->
                                        val updatedProb = s.activeProblem?.takeIf { it.problemId == solveProblemTarget.problemId }?.copy(
                                            aiSuggestedAnswer = parsed.answers,
                                            aiConfidence = parsed.confidence,
                                            aiShortReason = parsed.reasoningSummary.ifBlank { "Answer Engine V2 校验通过" },
                                        )
                                        if (updatedProb != null) s.copy(activeProblem = updatedProb) else s
                                    }
                                }
                            }
                        }
                        is LlmStreamOutcome.HttpError -> finalizeAiError(requestId, aiMsgId, currentSessionId, out.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                        is LlmStreamOutcome.TimeoutError -> finalizeAiError(requestId, aiMsgId, currentSessionId, out.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                        is LlmStreamOutcome.NetworkError -> finalizeAiError(requestId, aiMsgId, currentSessionId, out.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                    }
                } else {
                    val outcome = repo.runAiCompanionChat(
                        profile = activeProfile,
                        history = historyBeforeSend,
                        userPrompt = promptForLlm,
                        attachments = persistedAttachments,
                        cancelSignal = cancelSignal,
                        onProgress = handleStreamProgress,
                    )
                    if (!hasWriteAuthority()) return@launch
                    when (outcome) {
                        is LlmStreamOutcome.Success -> {
                            if (!autoCollapsedThinking) {
                                autoCollapsedThinking = true
                                _uiState.update { s ->
                                    if (!hasWriteAuthority()) s else s.copy(expandedThinkingIds = s.expandedThinkingIds - aiMsgId)
                                }
                            }
                            val resolvedContent = resolveEmptyContentFallback(outcome)
                            val finalMsg = AiChatMessage(
                                id = aiMsgId,
                                sessionId = currentSessionId,
                                isUser = false,
                                content = resolvedContent,
                                thinking = outcome.thinking,
                                thinkingDurationSec = outcome.thinkingDurationSec,
                                createdAtMs = now + 1,
                                modelDisplayName = usedModelDisplayName,
                                modelId = usedModelId,
                                providerId = usedProviderId,
                                providerBaseUrl = usedProviderBaseUrl,
                            )
                            if (!hasWriteAuthority()) return@launch
                            updateAiMessageInUi(currentSessionId, aiMsgId) { finalMsg }
                            repo.upsertAiMessage(finalMsg)
                            val latestTitle = _uiState.value.aiSessions
                                .firstOrNull { it.id == currentSessionId }
                                ?.title
                                ?.takeIf { it.isNotBlank() }
                                ?: sessionTitle
                            repo.upsertAiSession(
                                AiChatSession(
                                    id = currentSessionId,
                                    title = latestTitle,
                                    preview = resolvedContent.replace('\n', ' ').take(60),
                                    messageCount = historyBeforeSend.size + 2,
                                    createdAtMs = sessionCreatedAt,
                                    updatedAtMs = System.currentTimeMillis(),
                                    modelDisplayName = sessionModelDisplayName,
                                    modelId = sessionModelId,
                                    providerId = sessionProviderId,
                                    providerBaseUrl = sessionProviderBaseUrl,
                                ),
                            )
                            if (isFirstTurnInSession) {
                                launchAutoSessionTitleGeneration(
                                    repo = repo,
                                    profile = activeProfile,
                                    sessionId = currentSessionId,
                                    userContext = titleUserContext,
                                    assistantReply = resolvedContent,
                                )
                            }
                        }
                        is LlmStreamOutcome.HttpError -> finalizeAiError(requestId, aiMsgId, currentSessionId, outcome.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                        is LlmStreamOutcome.TimeoutError -> finalizeAiError(requestId, aiMsgId, currentSessionId, outcome.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                        is LlmStreamOutcome.NetworkError -> finalizeAiError(requestId, aiMsgId, currentSessionId, outcome.message, now + 1, repo, trimmedPrompt, persistedAttachments)
                    }
                }
            } catch (_: CancellationException) {
                // Cancellation already finalized synchronously by stopAiStreaming() when user tapped Stop.
                // Nothing further should mutate UI or start retries.
            } finally {
                // Only clear global streaming state if THIS request is still the active one (never clobber next generation!)
                if (activeAiRequestId.compareAndSet(requestId, 0L)) {
                    if (activeAiGeneration?.requestId == requestId) {
                        activeAiGeneration = null
                    }
                    _uiState.update { it.copy(isAiStreaming = false) }
                }
            }
        }
        aiStreamJob = launchedJob
        activeAiGeneration = ActiveAiGeneration(
            requestId = requestId,
            sessionId = currentSessionId,
            userMsgId = userMsg.id,
            aiMsgId = aiMsgId,
            createdAtMs = now + 1,
            historyCountBeforeSend = historyBeforeSend.size,
            sessionTitle = sessionTitle,
            sessionCreatedAtMs = sessionCreatedAt,
            sessionModelDisplayName = sessionModelDisplayName,
            sessionModelId = sessionModelId,
            sessionProviderId = sessionProviderId,
            sessionProviderBaseUrl = sessionProviderBaseUrl,
            cancelSignal = cancelSignal,
            job = launchedJob,
        )
        return true
    }

    /**
     * Non-blocking background title generator (ChatGPT / Gemini style):
     * runs asynchronously after the first turn finishes so it adds zero latency to answers,
     * and atomically updates only the session title in Room if the session still exists.
     */
    private fun launchAutoSessionTitleGeneration(
        repo: RainClassRepository,
        profile: AiProfile,
        sessionId: String,
        userContext: String,
        assistantReply: String,
    ) {
        viewModelScope.launch {
            val generated = runCatching {
                repo.generateAiSessionTitle(
                    profile = profile,
                    userMessage = userContext,
                    assistantReply = assistantReply,
                )
            }.getOrNull()
            if (!generated.isNullOrBlank()) {
                runCatching { repo.updateAiSessionTitle(sessionId, generated) }
            }
        }
    }

    private fun resolveEmptyContentFallback(outcome: LlmStreamOutcome.Success): String {
        if (outcome.content.isNotBlank()) return outcome.content
        if (outcome.thinking.isNotBlank()) {
            return if (outcome.finishReason.equals("length", ignoreCase = true)) {
                "⚠️ 内部深度思考达到上游模型单次输出上限（`finish_reason=length`），尚未进入正文作答。可展开上方思考链查看推导，或直接回复「请基于上述分析直接给出最终结论」继续。"
            } else {
                "⚠️ 模型仅输出了内部思考过程而未生成正文（`finish_reason=${outcome.finishReason ?: "stop"}`），可展开上方思考链查看或追问「总结最终答案」。"
            }
        }
        return "（模型未返回可见文本内容，请检查模型名称或稍后重试）"
    }

    private fun formatAnswerDisplayLines(
        problem: ClassroomProblem,
        answers: List<String>,
    ): List<String> = when (problem.type) {
        QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.VOTE -> answers.map { key ->
            val optText = problem.options.firstOrNull { it.key.equals(key, ignoreCase = true) }?.text
            if (!optText.isNullOrBlank()) "$key · $optText" else "选项 $key"
        }
        QuestionType.JUDGE -> answers.map { raw ->
            val opt = problem.options.firstOrNull { it.key.equals(raw, ignoreCase = true) }
            when {
                raw.equals("true", true) || raw == "对" || raw == "正确" || opt?.text?.contains("对") == true || opt?.text?.contains("正确") == true ->
                    opt?.text ?: "正确"
                raw.equals("false", true) || raw == "错" || raw == "错误" || opt?.text?.contains("错") == true ->
                    opt?.text ?: "错误"
                else -> opt?.text ?: raw
            }
        }
        QuestionType.FILL -> answers.mapIndexed { idx, value -> "第 ${idx + 1} 空：$value" }
        QuestionType.SUBJECTIVE -> answers
    }

    private suspend fun finalizeAiError(
        requestId: Long,
        aiMsgId: String,
        sessionId: String,
        errorMessage: String,
        createdAtMs: Long,
        repo: RainClassRepository,
        restorePromptOnEmptyReply: String = "",
        restoreAttachmentsOnEmptyReply: List<AiAttachment> = emptyList(),
    ) {
        if (activeAiRequestId.get() != requestId) return
        val current = _uiState.value.aiMessages.firstOrNull { it.id == aiMsgId }
        val errMsg = (current ?: AiChatMessage(id = aiMsgId, sessionId = sessionId, isUser = false, content = "", createdAtMs = createdAtMs))
            .copy(sessionId = sessionId, errorMessage = errorMessage)
        updateAiMessageInUi(sessionId, aiMsgId) { errMsg }
        repo.upsertAiMessage(errMsg)
        // keep-input-on-error: if failure occurred before any tokens arrived, restore draft & attachments
        if (errMsg.content.isBlank() && errMsg.thinking.isBlank()) {
            _uiState.update { s ->
                if (activeAiRequestId.get() != requestId || s.activeAiSessionId != sessionId) return@update s
                val curDraft = s.aiDraftBySession[sessionId].orEmpty()
                val nextDrafts = if (curDraft.isBlank() && restorePromptOnEmptyReply.isNotBlank()) {
                    s.aiDraftBySession + (sessionId to restorePromptOnEmptyReply)
                } else {
                    s.aiDraftBySession
                }
                val nextAtts = if (s.aiAttachments.isEmpty() && restoreAttachmentsOnEmptyReply.isNotEmpty()) {
                    restoreAttachmentsOnEmptyReply
                } else {
                    s.aiAttachments
                }
                s.copy(aiDraftBySession = nextDrafts, aiAttachments = nextAtts)
            }
        }
    }

    private inline fun updateAiMessageInUi(
        sessionId: String,
        messageId: String,
        crossinline transform: (AiChatMessage) -> AiChatMessage,
    ) {
        _uiState.update { s ->
            if (s.activeAiSessionId != sessionId) {
                s
            } else {
                s.copy(
                    aiMessages = s.aiMessages.map { msg ->
                        if (msg.id == messageId) transform(msg) else msg
                    },
                )
            }
        }
    }

    private fun buildSlideTextContext(slide: SlideItem?): String {
        if (slide == null) return ""
        return buildString {
            appendLine("页面：第 ${slide.pageIndex} 页 - ${slide.title}")
            if (slide.subtitle.isNotBlank()) appendLine(slide.subtitle)
            slide.bulletPoints.forEach { appendLine("• $it") }
        }.trim()
    }

    fun askAiAboutDeck(deck: CoursewareDeck) {
        val currentState = _uiState.value
        val att = AiAttachment(
            id = "deck_ref_${deck.id}",
            label = deck.title.take(12),
            deckTitle = deck.title,
            slideTextContext = "关联课件：《${deck.courseName}》- ${deck.title}（共 ${deck.pageCount} 页）",
        )
        val anchor = AiOriginAnchor(
            kind = AiOriginKind.READER,
            courseName = deck.courseName,
            title = deck.title,
            slidePageIndex = 1,
            deck = deck,
        )
        val shouldStartFresh = currentState.aiMessages.isNotEmpty() ||
            currentState.aiSessions.any { it.id == currentState.activeAiSessionId }
        if (shouldStartFresh && currentState.isAiStreaming) {
            stopAiStreaming(showNotice = false)
        }
        val targetSessionId = if (shouldStartFresh) {
            aiSessionMessagesJob?.cancel()
            createBlankAiSessionId()
        } else {
            currentState.activeAiSessionId
        }
        _uiState.update { s ->
            val baseAttachments = if (shouldStartFresh) emptyList() else s.aiAttachments
            val dedup = deduplicateAiAttachments(baseAttachments.filterNot { it.id == att.id } + att)
            s.copy(
                selectedDestination = MainDestination.AI,
                showSettings = false,
                showDownloadsManager = false,
                downloadsOrigin = null,
                openedReaderDeck = null,
                openedCoursewareCourseId = null,
                activeAiSessionId = targetSessionId,
                aiMessages = if (shouldStartFresh) emptyList() else s.aiMessages,
                expandedThinkingIds = if (shouldStartFresh) emptySet() else s.expandedThinkingIds,
                aiAttachments = dedup.takeLast(4),
                aiContextAnchor = anchor,
            )
        }
    }

    fun selectAiProfile(profileId: String) {
        repository?.saveActiveAiProfileId(profileId)
        _uiState.update { s ->
            val target = s.aiProfiles.firstOrNull { it.id == profileId }
            val warning = revalidateAttachmentsForProfile(s.aiAttachments, target)
            s.copy(
                activeAiProfileId = profileId,
                snackbarMessage = warning ?: s.snackbarMessage,
            )
        }
    }

    private fun revalidateAttachmentsForProfile(
        attachments: List<AiAttachment>,
        profile: AiProfile?,
    ): String? {
        if (profile == null || attachments.isEmpty()) return null
        val hasImages = attachments.any { !it.localUri.isNullOrBlank() || !it.sourceUrl.isNullOrBlank() }
        if (hasImages && !profile.supportsVision) {
            return "已切换至不支持识图的模型，发送前请移除图片附件或切换多模态模型"
        }
        return null
    }

    /**
     * Switches the active profile & active model ID in a single tap (supports single-key multi-model
     * profiles from the chat composer's left model-icon popover).
     */
    fun selectActiveAiModel(profileId: String, modelId: String) {
        val cleanModel = modelId.trim()
        val repo = repository
        if (repo != null) {
            repo.saveActiveAiProfileId(profileId)
            val updated = repo.updateAiProfileModelAndEffort(
                profileId = profileId,
                modelId = cleanModel.ifBlank { null },
            )
            _uiState.update { s ->
                val target = updated.firstOrNull { it.id == profileId }
                val warning = revalidateAttachmentsForProfile(s.aiAttachments, target)
                s.copy(
                    aiProfiles = updated,
                    activeAiProfileId = profileId,
                    snackbarMessage = warning ?: s.snackbarMessage,
                )
            }
        } else {
            _uiState.update { s ->
                val updated = s.aiProfiles.map { prof ->
                    if (prof.id == profileId && cleanModel.isNotBlank()) {
                        val caps = AiReasoningCapabilities.forChat(
                            baseUrl = prof.baseUrl,
                            model = cleanModel,
                            providerId = prof.providerId,
                            capabilityMeta = prof.capabilityMetaFor(cleanModel),
                        )
                        val clampedEffort = caps.resolveEffort(prof.reasoningEffort)
                        prof.copy(
                            model = cleanModel,
                            models = (prof.configuredModels + cleanModel).distinct(),
                            reasoningEffort = clampedEffort,
                            thinkingEnabled = caps.isSupported && clampedEffort != AiReasoningEffort.OFF,
                        )
                    } else {
                        prof
                    }
                }
                val target = updated.firstOrNull { it.id == profileId }
                val warning = revalidateAttachmentsForProfile(s.aiAttachments, target)
                s.copy(
                    aiProfiles = updated,
                    activeAiProfileId = profileId,
                    snackbarMessage = warning ?: s.snackbarMessage,
                )
            }
        }
    }

    internal fun seedAiProfilesForTest(
        profiles: List<AiProfile>,
        activeProfileId: String = profiles.firstOrNull()?.id.orEmpty(),
    ) {
        _uiState.update { it.copy(aiProfiles = profiles, activeAiProfileId = activeProfileId) }
    }

    /**
     * Shared provider-group reordering across Settings -> AI Models and AI Companion model selector.
     * Persists once on drop and rolls back cleanly with a notice on persistence failure.
     */
    fun reorderAiProfiles(orderedProfileIds: List<String>) {
        val previous = _uiState.value.aiProfiles
        val optimistic = com.rainclass.pro.core.model.reorderAiProfileList(previous, orderedProfileIds)
        if (optimistic == previous) return
        _uiState.update { it.copy(aiProfiles = optimistic) }

        val repo = repository ?: return
        val res = repo.reorderAiProfiles(orderedProfileIds)
        res.onSuccess { saved ->
            _uiState.update { it.copy(aiProfiles = saved) }
        }.onFailure {
            _uiState.update {
                it.copy(
                    aiProfiles = previous,
                    snackbarMessage = "保存供应商排序失败，已恢复原顺序",
                )
            }
        }
    }

    /**
     * Shared in-provider model reordering across Settings -> AI Models and AI Companion model selector.
     * Never moves a model across providers or alters active model, aliases, API key, or effort.
     */
    fun reorderModelsInProfile(profileId: String, orderedModelIds: List<String>) {
        val previous = _uiState.value.aiProfiles
        val optimistic = previous.map { prof ->
            if (prof.id == profileId) {
                com.rainclass.pro.core.model.reorderModelsWithinProfile(prof, orderedModelIds)
            } else {
                prof
            }
        }
        if (optimistic == previous) return
        _uiState.update { it.copy(aiProfiles = optimistic) }

        val repo = repository ?: return
        val res = repo.reorderModelsInProfile(profileId, orderedModelIds)
        res.onSuccess { saved ->
            _uiState.update { it.copy(aiProfiles = saved) }
        }.onFailure {
            _uiState.update {
                it.copy(
                    aiProfiles = previous,
                    snackbarMessage = "保存模型排序失败，已恢复原顺序",
                )
            }
        }
    }

    /**
     * Updates the Codex-style reasoning effort slider on the active AI profile immediately.
     */
    fun setActiveAiReasoningEffort(effort: AiReasoningEffort) {
        val activeId = _uiState.value.activeAiProfile?.id ?: return
        val repo = repository
        if (repo != null) {
            val updated = repo.updateAiProfileModelAndEffort(
                profileId = activeId,
                effort = effort,
            )
            _uiState.update { it.copy(aiProfiles = updated) }
        } else {
            _uiState.update { s ->
                s.copy(
                    aiProfiles = s.aiProfiles.map { prof ->
                        if (prof.id == activeId) {
                            prof.copy(
                                reasoningEffort = effort,
                                thinkingEnabled = effort != AiReasoningEffort.OFF,
                            )
                        } else {
                            prof
                        }
                    },
                )
            }
        }
    }

    suspend fun fetchAvailableAiModels(baseUrl: String, apiKey: String): AvailableModelsResult {
        val repo = repository ?: return AvailableModelsResult(false, emptyList(), "存储未初始化")
        return repo.fetchAvailableAiModels(baseUrl, apiKey)
    }

    fun loadAiApiKey(profileId: String): String =
        repository?.loadAiApiKey(profileId).orEmpty()

    fun saveAiProfile(profile: AiProfile, apiKey: String) {
        val repo = repository ?: return
        val updated = repo.saveAiProfileWithKey(profile, apiKey)
        repo.saveActiveAiProfileId(profile.id)
        _uiState.update {
            it.copy(
                aiProfiles = updated,
                activeAiProfileId = profile.id,
                snackbarMessage = "已加密保存 AI 配置：${profile.name}",
            )
        }
    }

    fun deleteAiProfile(profileId: String) {
        val repo = repository ?: return
        val updated = repo.deleteAiProfile(profileId)
        val nextActive = repo.loadActiveAiProfileId() ?: updated.firstOrNull()?.id ?: ""
        _uiState.update {
            it.copy(
                aiProfiles = updated,
                activeAiProfileId = nextActive,
                snackbarMessage = "已移除该 AI 配置及对应加密 API Key",
            )
        }
    }

    suspend fun testAiConnectivity(profile: AiProfile, apiKey: String): ConnectivityTestResult {
        val repo = repository ?: return ConnectivityTestResult(false, 0L, "存储未初始化")
        return repo.testAiConnectivity(profile, apiKey)
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update {
            val next = it.themePreferences.copy(mode = mode)
            repository?.saveThemePreferences(next)
            it.copy(themePreferences = next)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        _uiState.update {
            val next = it.themePreferences.copy(dynamicColor = enabled)
            repository?.saveThemePreferences(next)
            it.copy(themePreferences = next)
        }
    }

    fun selectVisualStyle(style: AppVisualStyle) {
        selectThemeById(style.id, style.displayName)
    }

    fun selectThemeById(themeId: String, displayName: String? = null) {
        _uiState.update {
            if (it.themePreferences.effectiveThemeId == themeId) {
                return@update it
            }
            val next = it.themePreferences.selectTheme(themeId)
            repository?.saveThemePreferences(next)
            it.copy(
                themePreferences = next,
            )
        }
    }

    fun setNotifyEnabled(enabled: Boolean) {
        repository?.saveNotifyEnabled(enabled)
        _uiState.update { it.copy(notifyEnabled = enabled) }
    }

    fun setNotifyVolume(volume: Float) {
        repository?.saveNotifyVolume(volume)
        _uiState.update { it.copy(notifyVolume = volume) }
    }

    fun setAlertTone(tone: ClassroomAlertTone) {
        repository?.saveAlertTone(tone)
        _uiState.update {
            it.copy(
                alertTone = tone,
            )
        }
    }

    fun setBackgroundMonitorEnabled(enabled: Boolean) {
        repository?.saveBackgroundMonitorEnabled(enabled)
        _uiState.update {
            it.copy(
                backgroundMonitorEnabled = enabled,
                snackbarMessage = if (enabled) {
                    "已开启后台原生保活服务，熄屏后仍可秒收推题提醒"
                } else {
                    "已关闭后台前台保活服务"
                },
            )
        }
    }

    fun setProtocolDebugLogEnabled(enabled: Boolean) {
        repository?.saveProtocolDebugLogEnabled(enabled)
        _uiState.update {
            it.copy(
                protocolDebugLogEnabled = enabled,
            )
        }
    }

    fun clearProtocolLogs() {
        repository?.clearProtocolLogs()
        _uiState.update { it.copy(snackbarMessage = "已清空本地协议调试日志") }
    }

    fun exportProtocolLogsText(): String = repository?.exportProtocolLogsText().orEmpty()

    fun updateSimulatorUrlDraft(url: String) {
        _uiState.update { state ->
            val updated = state.simulatorConfig.copy(baseUrl = url)
            repository?.saveSimulatorConfig(updated)
            state.copy(simulatorConfig = updated)
        }
    }

    fun connectLocalSimulator(url: String) {
        val repo = repository ?: return
        if (_uiState.value.isConnectingSimulator) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConnectingSimulator = true,
                    simulatorConfig = it.simulatorConfig.copy(baseUrl = url),
                )
            }
            val result = repo.connectLocalSimulator(url)
            result.onSuccess { profile ->
                userForcedDemoMode = false
                lastAutoSyncedAccountId = profile.accountId
                _uiState.update {
                    it.copy(
                        isConnectingSimulator = false,
                        simulatorConfig = repo.loadSimulatorConfig(),
                        dataSourceMode = DataSourceMode.LIVE_ACCOUNT,
                        activeAccount = profile,
                        connectionState = ConnectionState.AUTHENTICATED,
                        snackbarMessage = "已连接本地仿真教室！正在拉取模拟课堂与 WebSocket…",
                    )
                }
                refreshLiveDashboard(silent = false)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isConnectingSimulator = false,
                        simulatorConfig = repo.loadSimulatorConfig(),
                        snackbarMessage = err.message ?: "连接本地仿真教室失败",
                    )
                }
            }
        }
    }

    fun disconnectLocalSimulator() {
        val repo = repository ?: return
        viewModelScope.launch {
            val restored = repo.disconnectLocalSimulator()
            _uiState.update {
                it.copy(
                    simulatorConfig = repo.loadSimulatorConfig(),
                    liveAccountSessions = emptyList(),
                    inAppQuizBanner = null,
                    snackbarMessage = if (restored != null) {
                        "已退出仿真教室，自动恢复真实账号：${restored.displayName}"
                    } else {
                        "已退出本地仿真教室"
                    },
                )
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    /**
     * Debug-only in-memory AI UI verification state (never persisted, never invokes external APIs,
     * and never reachable in Release builds). Allows visual QA of unconfigured / streaming / completed
     * AI thread layouts on emulator screenshots without fabricating saved API keys.
     */
    internal fun applyDebugAiPreviewState(mode: String) {
        if (!com.rainclass.pro.BuildConfig.DEBUG) return
        when (mode.lowercase()) {
            "clear", "unconfigured" -> {
                _uiState.update {
                    it.copy(
                        selectedDestination = MainDestination.AI,
                        aiProfiles = emptyList(),
                        activeAiProfileId = "",
                        aiMessages = emptyList(),
                        isAiStreaming = false,
                        expandedThinkingIds = emptySet(),
                    )
                }
            }
            "streaming", "completed" -> {
                val isLive = mode.equals("streaming", ignoreCase = true)
                val previewProfile = AiProfile(
                    id = "debug_preview_deepseek",
                    name = "DeepSeek",
                    baseUrl = "https://api.deepseek.com/v1",
                    model = "deepseek-reasoner",
                    providerId = "deepseek",
                    hasApiKey = true,
                    reasoningEffort = AiReasoningEffort.MEDIUM,
                    models = listOf("deepseek-reasoner"),
                    modelDisplayNames = mapOf("deepseek-reasoner" to "DeepSeek"),
                )
                val userMsg = AiChatMessage(
                    id = "debug_ai_user_1",
                    isUser = true,
                    content = "为什么这里的极限是 3，而不是 1？",
                    attachmentLabels = listOf("微积分 (A) · 第 14 页"),
                )
                val aiMsg = if (isLive) {
                    AiChatMessage(
                        id = "debug_ai_reply_1",
                        isUser = false,
                        thinking = "本题使用重要极限和换元法，令 u = 3x，则 x = u / 3。",
                        thinkingDurationSec = null,
                        content = "**关键在于分母也要换成 3x。**\n\n令 *u = 3x*。当 x 趋近于 0 时，u 也趋近于 0。把原式改写为\n\n\$\$\\lim_{x \\to 0} \\frac{\\sin(3x)}{x} = 3 \\lim_{u \\to 0} \\frac{\\sin u}{u}\$\$\n\n右边的极限等于 1，外面的系数 3",
                        modelDisplayName = "DeepSeek",
                        modelId = "deepseek-reasoner",
                        providerId = "deepseek",
                        providerBaseUrl = "https://api.deepseek.com/v1",
                    )
                } else {
                    AiChatMessage(
                        id = "debug_ai_reply_1",
                        isUser = false,
                        thinking = "本题使用重要极限和换元法，令 u = 3x，把原式化为 3 倍的 sin(u)/u，当 u→0 时极限为 1，因此总极限为 3。",
                        thinkingDurationSec = 2.4f,
                        content = "**关键在于分母也要换成 3x。**\n\n令 *u = 3x*。当 x 趋近于 0 时，u 也趋近于 0。把原式改写为\n\n\$\$\\lim_{x \\to 0} \\frac{\\sin(3x)}{x} = 3 \\lim_{u \\to 0} \\frac{\\sin u}{u}\$\$\n\n右边的极限等于 1，外面的系数 3 要保留。所以结果是 3 × 1 = 3。",
                        suggestedOption = "C",
                        suggestedAnswers = listOf("C"),
                        suggestedAnswerDisplayLines = listOf("选项 C  ·  3"),
                        suggestedQuestionType = QuestionType.SINGLE,
                        suggestedConfidence = 99,
                        modelDisplayName = "DeepSeek",
                        modelId = "deepseek-reasoner",
                        providerId = "deepseek",
                        providerBaseUrl = "https://api.deepseek.com/v1",
                    )
                }
                _uiState.update {
                    it.copy(
                        selectedDestination = MainDestination.AI,
                        aiProfiles = listOf(previewProfile),
                        activeAiProfileId = previewProfile.id,
                        aiMessages = listOf(userMsg, aiMsg),
                        isAiStreaming = isLive,
                        expandedThinkingIds = emptySet(),
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(repository: RainClassRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MainViewModel(repository = repository) as T
            }
    }
}

internal fun shouldAutoCollapseThinking(
    alreadyAutoCollapsed: Boolean,
    streamedContent: String,
): Boolean = !alreadyAutoCollapsed && streamedContent.isNotBlank()
