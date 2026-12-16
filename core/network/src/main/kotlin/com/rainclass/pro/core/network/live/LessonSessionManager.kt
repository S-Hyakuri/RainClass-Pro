package com.rainclass.pro.core.network.live

import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.LessonEvent
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.LivePresentationSnapshot
import com.rainclass.pro.core.model.ProblemAnswerPayload
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.ProblemSubmitResult
import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.network.client.ChangjiangClient
import com.rainclass.pro.core.network.client.RainApiResult
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import com.rainclass.pro.core.network.ws.RainWebSocketClient
import com.rainclass.pro.core.network.ws.RainWsMessage
import com.rainclass.pro.core.network.ws.WsConnectionState
import com.rainclass.pro.core.network.ws.WsTimelineUnlock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

private data class PendingUnlockEntry(
    val problemId: String,
    val presentationId: String?,
    val slideIndex: Int?,
    val limitSeconds: Int,
    val unlockedAtMs: Long,
    val inlineProblemObj: JsonObject?,
    val attempts: Int = 0,
)

private class ActiveLessonRuntime(
    val lessonId: String,
    val wsClient: RainWebSocketClient,
    val collectorJobs: MutableList<Job> = mutableListOf(),
    val pendingUnlocks: LinkedHashMap<String, PendingUnlockEntry> = LinkedHashMap(),
    val notifiedProblemIds: MutableSet<String> = LinkedHashSet(),
    var replayJob: Job? = null,
    val fetchMutex: Mutex = Mutex(),
)

/**
 * Pure-Kotlin real-time classroom orchestration engine (`0.3.0`):
 * - Checks into discovered live lessons (`POST /api/v3/lesson/checkin`)
 * - Maintains native OkHttp WebSockets per active lesson with auto-reconnect
 * - Fetches full presentations (`GET /api/v3/lesson/presentation/fetch`) and invokes
 *   [onPresentationFetched] for immediate Room caching
 * - Runs the `pendingUnlocks` race-condition replay queue (default 3 rounds × 3s) so
 *   `unlockproblem` frames arriving ahead of `presentation/fetch` are never dropped
 * - Routes normal (`/problem/answer`) and overdue (`/problem/retry`) submissions using
 *   server-calibrated clock timestamps
 */
class LessonSessionManager(
    private val client: ChangjiangClient,
    private val scope: CoroutineScope,
    private val onPresentationFetched: suspend (LivePresentationSnapshot) -> Unit = {},
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val pendingReplayMaxRounds: Int = 3,
    private val pendingReplayIntervalMs: Long = 3_000L,
    private val wsReconnectDelaysMs: List<Long> = RainWebSocketClient.DEFAULT_RECONNECT_DELAYS_MS,
) {
    private val _sessions = MutableStateFlow<List<LiveClassSession>>(emptyList())
    val sessions: StateFlow<List<LiveClassSession>> = _sessions.asStateFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.AUTHENTICATED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<LessonEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<LessonEvent> = _events.asSharedFlow()

    private val runtimes = LinkedHashMap<String, ActiveLessonRuntime>()
    private val runtimeMutex = Mutex()

    /**
     * Synchronizes the set of currently detected live lessons from `/api/v3/classroom/on-lesson`,
     * attaching check-in + WebSocket for newly discovered classes and cleaning up ended ones.
     */
    suspend fun syncDetectedLiveSessions(
        detected: List<LiveClassSession>,
        userId: String,
    ) {
        val detectedByLesson = detected.associateBy { it.lessonId.ifBlank { it.sessionId } }

        runtimeMutex.withLock {
            // Detach lessons that are no longer live
            val endedLessonIds = runtimes.keys.filter { it !in detectedByLesson }
            endedLessonIds.forEach { detachLessonLocked(it, emitFinished = false) }
        }

        // Merge detected metadata while preserving rich synced state for already-attached lessons
        _sessions.update { existing ->
            val existingByLesson = existing.associateBy { it.lessonId.ifBlank { it.sessionId } }
            detected.map { fresh ->
                val lid = fresh.lessonId.ifBlank { fresh.sessionId }
                val prev = existingByLesson[lid]
                if (prev != null) {
                    prev.copy(
                        courseName = fresh.courseName.ifBlank { prev.courseName },
                        teacher = fresh.teacher.ifBlank { prev.teacher },
                    )
                } else {
                    fresh
                }
            }
        }

        // Attach check-in + WebSocket for each detected lesson not yet attached
        detected.forEach { session ->
            val lid = session.lessonId.ifBlank { session.sessionId }
            attachLesson(session, userId)
        }
        recomputeGlobalConnectionState()
    }

    /**
     * Checks into [session] and establishes its native WebSocket stream if not already attached.
     */
    suspend fun attachLesson(
        session: LiveClassSession,
        userId: String,
    ): Boolean {
        val lessonId = session.lessonId.ifBlank { session.sessionId }
        val alreadyAttached = runtimeMutex.withLock { lessonId in runtimes }
        if (alreadyAttached) return true

        // Ensure session exists in state list
        _sessions.update { list ->
            if (list.any { it.lessonId == lessonId || it.sessionId == session.sessionId }) list else list + session
        }

        val checkinRes = client.checkinLesson(lessonId)
        val checkin = when (checkinRes) {
            is RainApiResult.Success -> checkinRes.data
            is RainApiResult.Unauthorized -> {
                _connectionState.value = ConnectionState.SESSION_EXPIRED
                updateSession(lessonId) { it.copy(wsStatusText = "登录已过期，无法签到") }
                return false
            }
            is RainApiResult.ApiError -> {
                updateSession(lessonId) { it.copy(wsStatusText = "签到失败：${checkinRes.message}") }
                return false
            }
            is RainApiResult.NetworkError -> {
                updateSession(lessonId) { it.copy(wsStatusText = "网络异常：${checkinRes.message}") }
                return false
            }
        }

        val resolvedUserId = checkin.userId.ifBlank { userId }.ifBlank { "0" }
        updateSession(lessonId) {
            it.copy(
                isCheckedIn = true,
                lessonToken = checkin.lessonToken,
                lessonAuthToken = checkin.authToken,
                wsStatusText = "已签到，正在连接课堂长连接…",
            )
        }

        val wsClient = RainWebSocketClient(
            okHttpClient = client.wsOkHttpClient,
            scope = scope,
            urlProvider = { client.resolveWebSocketUrl() },
            lessonId = lessonId,
            userId = resolvedUserId,
            lessonToken = checkin.lessonToken,
            protocolLogStore = client.protocolLogStore,
            reconnectDelaysMs = wsReconnectDelaysMs,
        )

        val runtime = ActiveLessonRuntime(
            lessonId = lessonId,
            wsClient = wsClient,
        )

        runtimeMutex.withLock {
            if (lessonId in runtimes) {
                wsClient.disconnect()
                return true
            }
            runtimes[lessonId] = runtime
        }

        runtime.collectorJobs += scope.launch {
            wsClient.state.collect { wsState ->
                updateSession(lessonId) { s ->
                    s.copy(
                        wsConnected = wsState == WsConnectionState.CONNECTED,
                        wsStatusText = when (wsState) {
                            WsConnectionState.CONNECTED -> "实时同步在线"
                            WsConnectionState.CONNECTING -> "正在握手课堂 WS…"
                            WsConnectionState.RECONNECTING -> "弱网重连中（第 ${wsClient.reconnectAttempt.value} 次）…"
                            WsConnectionState.CLOSED_BY_LESSON_END -> "本节课堂已结束"
                            WsConnectionState.DISCONNECTED -> "课堂长连接已断开"
                        },
                    )
                }
                recomputeGlobalConnectionState()
            }
        }

        runtime.collectorJobs += scope.launch {
            wsClient.messages.collect { message ->
                handleWsMessage(lessonId, runtime, message)
            }
        }

        wsClient.connect()
        return true
    }

    suspend fun detachAll() {
        runtimeMutex.withLock {
            val keys = runtimes.keys.toList()
            keys.forEach { detachLessonLocked(it, emitFinished = false) }
        }
        _sessions.value = emptyList()
        recomputeGlobalConnectionState()
    }

    fun toggleFollowTeacher(sessionId: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId == sessionId) {
                    val next = !s.followTeacher
                    s.copy(
                        followTeacher = next,
                        currentSlidePage = if (next) s.teacherSlidePage else s.currentSlidePage,
                    )
                } else s
            }
        }
    }

    fun jumpToSlide(sessionId: String, pageIndex: Int) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId == sessionId) {
                    s.copy(
                        currentSlidePage = pageIndex,
                        followTeacher = pageIndex == s.teacherSlidePage,
                    )
                } else s
            }
        }
    }

    fun focusProblem(sessionId: String, problemId: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId != sessionId) return@map s
                val target = s.problems.firstOrNull { it.problemId == problemId } ?: return@map s
                applyActiveProblemToSession(s, target, resetDraftsIfDifferent = true)
            }
        }
    }

    fun updateSingleOrJudgeOption(sessionId: String, optionKey: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId == sessionId) {
                    s.copy(
                        selectedOption = optionKey,
                        selectedOptions = setOf(optionKey),
                    )
                } else s
            }
        }
    }

    fun toggleMultiOption(sessionId: String, optionKey: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId != sessionId) return@map s
                val next = s.selectedOptions.toMutableSet()
                if (!next.add(optionKey)) {
                    next.remove(optionKey)
                }
                val sorted = next.sorted()
                s.copy(
                    selectedOptions = next,
                    selectedOption = sorted.joinToString("、"),
                )
            }
        }
    }

    fun updateFillBlank(sessionId: String, blankIndex: Int, value: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId != sessionId) return@map s
                val needed = maxOf(s.activeProblem?.blankCount ?: 1, blankIndex + 1)
                val mutable = MutableList(needed) { idx -> s.fillBlankInputs.getOrElse(idx) { "" } }
                mutable[blankIndex] = value
                s.copy(fillBlankInputs = mutable)
            }
        }
    }

    fun updateSubjectiveText(sessionId: String, text: String) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId == sessionId) s.copy(subjectiveInput = text) else s
            }
        }
    }

    /**
     * Records Answer Engine V2 suggestion metadata onto the matching problem in a live session.
     */
    fun applyAiRecommendation(
        sessionId: String,
        problemId: String,
        suggestedAnswers: List<String>,
        confidence: Float,
        shortReason: String,
    ) {
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId != sessionId) return@map s
                val updatedProblems = s.problems.map { p ->
                    if (p.problemId == problemId) {
                        p.copy(
                            aiSuggestedAnswer = suggestedAnswers,
                            aiConfidence = confidence,
                            aiShortReason = shortReason,
                        )
                    } else p
                }
                val nextActive = s.activeProblem?.let { ap ->
                    if (ap.problemId == problemId) {
                        ap.copy(
                            aiSuggestedAnswer = suggestedAnswers,
                            aiConfidence = confidence,
                            aiShortReason = shortReason,
                        )
                    } else ap
                }
                s.copy(problems = updatedProblems, activeProblem = nextActive)
            }
        }
    }

    /**
     * Pre-fills the student's draft answer controls across all 6 question types from Answer Engine V2.
     */
    fun applyAiDraftAnswer(
        sessionId: String,
        answers: List<String>,
        questionType: QuestionType?,
    ) {
        if (answers.isEmpty()) return
        _sessions.update { list ->
            list.map { s ->
                if (s.sessionId != sessionId) return@map s
                val resolvedType = questionType ?: s.activeProblem?.type ?: QuestionType.SINGLE
                when (resolvedType) {
                    QuestionType.SINGLE, QuestionType.JUDGE -> {
                        val key = answers.first()
                        s.copy(selectedOption = key, selectedOptions = setOf(key))
                    }
                    QuestionType.MULTIPLE, QuestionType.VOTE -> {
                        val set = answers.toSet()
                        s.copy(selectedOptions = set, selectedOption = answers.sorted().joinToString("、"))
                    }
                    QuestionType.FILL -> {
                        val count = maxOf(s.activeProblem?.blankCount ?: 1, answers.size)
                        val filled = List(count) { idx -> answers.getOrElse(idx) { "" } }
                        s.copy(fillBlankInputs = filled)
                    }
                    QuestionType.SUBJECTIVE -> {
                        s.copy(subjectiveInput = answers.joinToString("\n"))
                    }
                }
            }
        }
    }

    /**
     * Submits the currently active (or specified) problem answer via:
     * - `POST /api/v3/lesson/problem/answer` when within server-calibrated deadline
     * - `POST /api/v3/lesson/problem/retry` when expired (or automatically falls back to `retry`
     *   if `/problem/answer` rejects due to timeout while the teacher hasn't closed the problem).
     */
    suspend fun submitActiveProblemAnswer(
        sessionId: String,
        forceRetry: Boolean = false,
    ): RainApiResult<ProblemSubmitResult> {
        val session = _sessions.value.firstOrNull { it.sessionId == sessionId }
            ?: return RainApiResult.ApiError(-1, "未找到进行中的课堂会话")
        val problem = session.activeProblem
            ?: return RainApiResult.ApiError(-1, "当前没有可提交的课堂题目")
        val lessonId = session.lessonId.ifBlank { session.sessionId }

        val payload = buildDraftPayload(session, problem)
        if (!payload.hasValidContent()) {
            return RainApiResult.ApiError(-1, "请先选择或填写答案后再提交")
        }

        updateSession(lessonId) { it.copy(isSubmittingAnswer = true, lastSubmitMessage = null, lastSubmitFailed = false) }

        val serverNow = client.serverNowMs()
        val deadline = ProblemTiming.deadlineFromLimitMs(problem.unlockedAtMs, problem.limitSeconds)
        val isOverdue = ProblemTiming.isExpired(
            deadlineMs = deadline,
            localNowMs = nowProvider(),
            serverClockOffsetMs = client.serverClockOffsetMs.value,
        )
        val shouldRetryDirectly = forceRetry || isOverdue
        val authToken = session.lessonAuthToken.ifBlank { null }

        var result = if (shouldRetryDirectly) {
            client.retryProblemAnswer(payload = payload, authToken = authToken, dtMs = serverNow)
        } else {
            client.submitProblemAnswer(payload = payload, authToken = authToken, dtMs = serverNow)
        }

        // If normal `/answer` failed with an overdue/timeout message while problem is not closed,
        // automatically attempt `/problem/retry` once so the student doesn't lose points on clock edge!
        if (!shouldRetryDirectly && !problem.isClosed && result is RainApiResult.ApiError && isTimeoutError(result.message)) {
            client.protocolLogStore.record(
                direction = "STATE",
                tag = "auto_retry_fallback",
                summary = "answer rejected with timeout; retrying via problem/retry for ${problem.problemId}",
            )
            result = client.retryProblemAnswer(
                payload = payload,
                authToken = authToken,
                dtMs = client.serverNowMs(),
            )
        }

        when (result) {
            is RainApiResult.Success -> {
                val res = result.data
                val answerList = payload.toAnswerList()
                val updatedProblem = problem.copy(
                    submittedAnswer = answerList,
                    submittedAtMs = res.submittedAtMs,
                    submittedViaRetry = res.usedRetryEndpoint,
                )
                updateSession(lessonId) { s ->
                    val updatedProblems = upsertProblem(s.problems, updatedProblem)
                    s.copy(
                        activeProblem = if (s.activeProblem?.problemId == updatedProblem.problemId) updatedProblem else s.activeProblem,
                        problems = updatedProblems,
                        submittedOption = res.submittedSummary,
                        isSubmittingAnswer = false,
                        lastSubmitMessage = res.message,
                        lastSubmitFailed = false,
                    )
                }
            }
            is RainApiResult.Unauthorized -> {
                _connectionState.value = ConnectionState.SESSION_EXPIRED
                updateSession(lessonId) {
                    it.copy(isSubmittingAnswer = false, lastSubmitMessage = result.message, lastSubmitFailed = true)
                }
            }
            is RainApiResult.ApiError -> {
                updateSession(lessonId) {
                    it.copy(isSubmittingAnswer = false, lastSubmitMessage = result.message, lastSubmitFailed = true)
                }
            }
            is RainApiResult.NetworkError -> {
                updateSession(lessonId) {
                    it.copy(isSubmittingAnswer = false, lastSubmitMessage = result.message, lastSubmitFailed = true)
                }
            }
        }
        return result
    }

    private suspend fun handleWsMessage(
        lessonId: String,
        runtime: ActiveLessonRuntime,
        message: RainWsMessage,
    ) {
        when (message) {
            is RainWsMessage.HelloAck -> {
                handleTimelineSync(
                    lessonId = lessonId,
                    runtime = runtime,
                    presentationId = message.presentationId,
                    slideIndex = message.slideIndex,
                    timelineUnlocks = message.unlockedProblems,
                    unlockedIds = message.unlockedProblemIds,
                )
            }
            is RainWsMessage.FetchTimeline -> {
                handleTimelineSync(
                    lessonId = lessonId,
                    runtime = runtime,
                    presentationId = message.presentationId,
                    slideIndex = message.slideIndex,
                    timelineUnlocks = message.unlockedProblems,
                    unlockedIds = message.unlockedProblemIds,
                )
            }
            is RainWsMessage.ShowPresentation -> {
                val session = findSession(lessonId)
                val pid = message.presentationId?.takeIf { it.isNotBlank() } ?: session?.presentationId
                if (!pid.isNullOrBlank() && (message.forceRefreshPresentation || pid != session?.presentationId || (session.slides.size <= 1 && session.slides.firstOrNull()?.id?.startsWith("live_placeholder_") == true))) {
                    fetchAndApplyPresentation(lessonId, runtime, pid, forceRefresh = message.forceRefreshPresentation)
                }
                val nextPage = message.slideIndex
                if (nextPage != null && nextPage > 0) {
                    applySlideNavigation(lessonId, nextPage)
                }
            }
            is RainWsMessage.UnlockProblem -> {
                handleUnlockProblem(lessonId, runtime, message)
            }
            is RainWsMessage.ExtendTime -> {
                handleExtendTime(lessonId, message)
            }
            is RainWsMessage.ProblemFinished -> {
                handleProblemFinished(lessonId, message.problemId)
            }
            is RainWsMessage.LessonFinished -> {
                val ended = findSession(lessonId)
                runtimeMutex.withLock {
                    detachLessonLocked(lessonId, emitFinished = false)
                }
                _sessions.update { list -> list.filterNot { it.lessonId == lessonId } }
                recomputeGlobalConnectionState()
                if (ended != null) {
                    _events.tryEmit(
                        LessonEvent.LessonFinished(
                            sessionId = ended.sessionId,
                            lessonId = lessonId,
                            courseName = ended.courseName,
                        ),
                    )
                }
            }
            RainWsMessage.Ping, is RainWsMessage.Unknown -> Unit
        }
    }

    private suspend fun handleTimelineSync(
        lessonId: String,
        runtime: ActiveLessonRuntime,
        presentationId: String?,
        slideIndex: Int?,
        timelineUnlocks: List<WsTimelineUnlock>,
        unlockedIds: Set<String>,
    ) {
        if (!presentationId.isNullOrBlank()) {
            fetchAndApplyPresentation(lessonId, runtime, presentationId, forceRefresh = false)
        }
        if (slideIndex != null && slideIndex > 0) {
            applySlideNavigation(lessonId, slideIndex)
        }

        // Activate the most recent unlocked problem from timeline if still active
        val latestTimelineUnlock = timelineUnlocks.lastOrNull()
        if (latestTimelineUnlock != null) {
            handleUnlockProblem(
                lessonId = lessonId,
                runtime = runtime,
                unlock = RainWsMessage.UnlockProblem(
                    problemId = latestTimelineUnlock.problemId,
                    presentationId = latestTimelineUnlock.presentationId.ifBlank { presentationId },
                    slideIndex = latestTimelineUnlock.slideIndex,
                    limitSeconds = latestTimelineUnlock.limitSeconds,
                    unlockedAtMs = latestTimelineUnlock.unlockedAtMs,
                ),
            )
        } else if (unlockedIds.isNotEmpty()) {
            val lastId = unlockedIds.last()
            handleUnlockProblem(
                lessonId = lessonId,
                runtime = runtime,
                unlock = RainWsMessage.UnlockProblem(
                    problemId = lastId,
                    presentationId = presentationId,
                    slideIndex = slideIndex,
                    limitSeconds = 60,
                    unlockedAtMs = client.serverNowMs(),
                ),
            )
        }
    }

    private suspend fun fetchAndApplyPresentation(
        lessonId: String,
        runtime: ActiveLessonRuntime,
        presentationId: String,
        forceRefresh: Boolean,
    ) {
        runtime.fetchMutex.withLock {
            val current = findSession(lessonId) ?: return
            val hasRealSlides = current.slides.isNotEmpty() &&
                current.slides.none { it.id.startsWith("live_placeholder_") }
            if (!forceRefresh && current.presentationId == presentationId && hasRealSlides) {
                return
            }

            val res = client.fetchLessonPresentation(
                presentationId = presentationId,
                lessonId = lessonId,
                classroomId = current.classroomId.ifBlank { current.courseId },
                courseName = current.courseName,
                authToken = current.lessonAuthToken.ifBlank { null },
            )
            if (res is RainApiResult.Success) {
                val snapshot = res.data
                updateSession(lessonId) { s ->
                    val mergedProblems = mergePresentationProblems(s.problems, snapshot.problems)
                    val totalPages = snapshot.slides.size.coerceAtLeast(1)
                    val safeTeacherPage = s.teacherSlidePage.coerceIn(1, totalPages)
                    val safeCurrentPage = if (s.followTeacher) {
                        safeTeacherPage
                    } else {
                        s.currentSlidePage.coerceIn(1, totalPages)
                    }
                    // If an active problem was already synthesized, enrich it with real parsed metadata
                    val enrichedActive = s.activeProblem?.let { ap ->
                        mergedProblems.firstOrNull { it.problemId == ap.problemId }?.copy(
                            unlockedAtMs = ap.unlockedAtMs,
                            limitSeconds = if (ap.limitSeconds > 0) ap.limitSeconds else itLimitFallback(mergedProblems, ap.problemId),
                            submittedAnswer = ap.submittedAnswer,
                            submittedAtMs = ap.submittedAtMs,
                            submittedViaRetry = ap.submittedViaRetry,
                            isClosed = ap.isClosed,
                        ) ?: ap
                    }
                    s.copy(
                        presentationId = snapshot.presentationId,
                        presentationTitle = snapshot.title,
                        slides = if (snapshot.slides.isNotEmpty()) snapshot.slides else s.slides,
                        totalSlideCount = totalPages,
                        teacherSlidePage = safeTeacherPage,
                        currentSlidePage = safeCurrentPage,
                        problems = mergedProblems,
                        activeProblem = enrichedActive,
                    )
                }

                // Persist live lecture slides into Room immediately
                runCatching { onPresentationFetched(snapshot) }

                // Replay any pendingUnlocks that arrived before presentation/fetch completed!
                replayPendingUnlocks(lessonId, runtime)
            }
        }
    }

    private fun itLimitFallback(problems: List<ClassroomProblem>, pid: String): Int =
        problems.firstOrNull { it.problemId == pid }?.limitSeconds ?: 60

    private suspend fun handleUnlockProblem(
        lessonId: String,
        runtime: ActiveLessonRuntime,
        unlock: RainWsMessage.UnlockProblem,
    ) {
        val problemId = unlock.problemId.trim()
        if (problemId.isEmpty()) return

        val unlockedAt = unlock.unlockedAtMs ?: client.serverNowMs()
        val session = findSession(lessonId) ?: return
        val knownProblem = session.problems.firstOrNull { it.problemId == problemId }
            ?: unlock.inlineProblemObj?.let { inlineObj ->
                ChangjiangResponseParser.parseProblemObject(
                    probObj = inlineObj,
                    slideIndex = unlock.slideIndex ?: session.teacherSlidePage,
                    presentationId = unlock.presentationId ?: session.presentationId,
                    unlockedAtMs = unlockedAt,
                    fallbackLimitSeconds = unlock.limitSeconds,
                )
            }

        if (knownProblem != null) {
            activateUnlockedProblem(
                lessonId = lessonId,
                runtime = runtime,
                baseProblem = knownProblem,
                unlockSlideIndex = unlock.slideIndex,
                unlockedAtMs = unlockedAt,
                limitSeconds = unlock.limitSeconds,
                recoveredFromPendingQueue = false,
            )
            return
        }

        // Race condition: `unlockproblem` arrived BEFORE `presentation/fetch`!
        // Enqueue into `pendingUnlocks` and schedule up to 3 replay rounds (default every 3s).
        val targetPid = unlock.presentationId?.takeIf { it.isNotBlank() } ?: session.presentationId
        runtime.pendingUnlocks[problemId] = PendingUnlockEntry(
            problemId = problemId,
            presentationId = targetPid,
            slideIndex = unlock.slideIndex,
            limitSeconds = unlock.limitSeconds,
            unlockedAtMs = unlockedAt,
            inlineProblemObj = unlock.inlineProblemObj,
            attempts = 0,
        )
        updateSession(lessonId) { it.copy(pendingUnlockCount = runtime.pendingUnlocks.size) }
        client.protocolLogStore.record(
            direction = "STATE",
            tag = "pendingUnlocks_enqueue",
            summary = "Queued problemId=$problemId (queueSize=${runtime.pendingUnlocks.size}); triggering presentation refetch",
        )

        ensurePendingUnlockReplayLoop(lessonId, runtime)
    }

    private fun ensurePendingUnlockReplayLoop(
        lessonId: String,
        runtime: ActiveLessonRuntime,
    ) {
        if (runtime.replayJob?.isActive == true) return
        runtime.replayJob = scope.launch {
            while (runtime.pendingUnlocks.isNotEmpty()) {
                val entries = runtime.pendingUnlocks.values.toList()
                val pidToFetch = entries.firstNotNullOfOrNull { it.presentationId?.takeIf { p -> p.isNotBlank() } }
                    ?: findSession(lessonId)?.presentationId
                if (!pidToFetch.isNullOrBlank()) {
                    fetchAndApplyPresentation(
                        lessonId = lessonId,
                        runtime = runtime,
                        presentationId = pidToFetch,
                        forceRefresh = true,
                    )
                } else {
                    replayPendingUnlocks(lessonId, runtime)
                }

                if (runtime.pendingUnlocks.isEmpty()) break

                // Increment attempt counters; synthesize fallback if max rounds exceeded so no quiz is ever lost
                val expiredEntries = mutableListOf<PendingUnlockEntry>()
                runtime.pendingUnlocks.keys.toList().forEach { key ->
                    val current = runtime.pendingUnlocks[key] ?: return@forEach
                    val nextAttempt = current.attempts + 1
                    if (nextAttempt >= pendingReplayMaxRounds) {
                        expiredEntries += current
                        runtime.pendingUnlocks.remove(key)
                    } else {
                        runtime.pendingUnlocks[key] = current.copy(attempts = nextAttempt)
                    }
                }
                updateSession(lessonId) { it.copy(pendingUnlockCount = runtime.pendingUnlocks.size) }

                expiredEntries.forEach { entry ->
                    val s = findSession(lessonId)
                    val fallbackSlide = entry.slideIndex ?: s?.teacherSlidePage ?: 1
                    val fallbackProblem = ClassroomProblem(
                        problemId = entry.problemId,
                        slideIndex = fallbackSlide,
                        type = QuestionType.SINGLE,
                        score = 1.0,
                        body = "第 $fallbackSlide 页随堂新题（课件详情暂未同步，请参考画面或稍后刷新）",
                        options = listOf(
                            ProblemOption("A", "选项 A"),
                            ProblemOption("B", "选项 B"),
                            ProblemOption("C", "选项 C"),
                            ProblemOption("D", "选项 D"),
                        ),
                        unlockedAtMs = entry.unlockedAtMs,
                        limitSeconds = entry.limitSeconds,
                        presentationId = entry.presentationId.orEmpty(),
                    )
                    activateUnlockedProblem(
                        lessonId = lessonId,
                        runtime = runtime,
                        baseProblem = fallbackProblem,
                        unlockSlideIndex = entry.slideIndex,
                        unlockedAtMs = entry.unlockedAtMs,
                        limitSeconds = entry.limitSeconds,
                        recoveredFromPendingQueue = true,
                    )
                }

                if (runtime.pendingUnlocks.isNotEmpty()) {
                    delay(pendingReplayIntervalMs)
                }
            }
        }
    }

    private fun replayPendingUnlocks(
        lessonId: String,
        runtime: ActiveLessonRuntime,
    ) {
        if (runtime.pendingUnlocks.isEmpty()) return
        val session = findSession(lessonId) ?: return
        val resolvedIds = mutableListOf<String>()

        runtime.pendingUnlocks.values.toList().forEach { pending ->
            val matched = session.problems.firstOrNull { it.problemId == pending.problemId }
            if (matched != null) {
                resolvedIds += pending.problemId
                client.protocolLogStore.record(
                    direction = "STATE",
                    tag = "pendingUnlocks_replayed",
                    summary = "Resolved queued problemId=${pending.problemId} after presentation fetch",
                )
                activateUnlockedProblem(
                    lessonId = lessonId,
                    runtime = runtime,
                    baseProblem = matched,
                    unlockSlideIndex = pending.slideIndex,
                    unlockedAtMs = pending.unlockedAtMs,
                    limitSeconds = pending.limitSeconds,
                    recoveredFromPendingQueue = true,
                )
            }
        }
        resolvedIds.forEach { runtime.pendingUnlocks.remove(it) }
        updateSession(lessonId) { it.copy(pendingUnlockCount = runtime.pendingUnlocks.size) }
    }

    private fun activateUnlockedProblem(
        lessonId: String,
        runtime: ActiveLessonRuntime,
        baseProblem: ClassroomProblem,
        unlockSlideIndex: Int?,
        unlockedAtMs: Long,
        limitSeconds: Int,
        recoveredFromPendingQueue: Boolean,
    ) {
        val resolvedSlideIndex = unlockSlideIndex ?: baseProblem.slideIndex
        val activated = baseProblem.copy(
            slideIndex = resolvedSlideIndex,
            unlockedAtMs = unlockedAtMs,
            limitSeconds = limitSeconds,
            isClosed = false,
        )
        val deadline = ProblemTiming.deadlineFromLimitMs(activated.unlockedAtMs, activated.limitSeconds)
        val remaining = ProblemTiming.remainingSeconds(
            deadlineMs = deadline,
            localNowMs = nowProvider(),
            serverClockOffsetMs = client.serverClockOffsetMs.value,
        )

        updateSession(lessonId) { s ->
            val updatedProblems = upsertProblem(s.problems, activated)
            val withSlides = if (resolvedSlideIndex > 0) {
                val safePage = resolvedSlideIndex.coerceIn(1, s.totalSlideCount.coerceAtLeast(resolvedSlideIndex))
                s.copy(
                    teacherSlidePage = safePage,
                    currentSlidePage = if (s.followTeacher) safePage else s.currentSlidePage,
                )
            } else {
                s
            }
            applyActiveProblemToSession(
                session = withSlides.copy(
                    problems = updatedProblems,
                    remainingSeconds = remaining,
                ),
                problem = activated,
                resetDraftsIfDifferent = true,
            )
        }

        val freshSession = findSession(lessonId) ?: return
        val shouldNotify = runtime.notifiedProblemIds.add(activated.problemId) && !activated.isSubmitted
        if (shouldNotify) {
            val slideTitle = freshSession.slides.firstOrNull { it.pageIndex == resolvedSlideIndex }?.title
                ?: "第 $resolvedSlideIndex 页"
            _events.tryEmit(
                LessonEvent.ProblemUnlocked(
                    sessionId = freshSession.sessionId,
                    lessonId = lessonId,
                    courseName = freshSession.courseName,
                    problem = activated,
                    slideTitle = slideTitle,
                    recoveredFromPendingQueue = recoveredFromPendingQueue,
                ),
            )
        }
    }

    private fun handleExtendTime(lessonId: String, extend: RainWsMessage.ExtendTime) {
        val session = findSession(lessonId) ?: return
        val targetId = extend.problemId.ifBlank { session.activeProblem?.problemId.orEmpty() }
        if (targetId.isBlank()) return

        var updatedLimit = 0
        updateSession(lessonId) { s ->
            val updatedProblems = s.problems.map { p ->
                if (p.problemId == targetId) {
                    val nextLimit = extend.newLimitSeconds ?: (p.limitSeconds + extend.extraSeconds)
                    updatedLimit = nextLimit
                    p.copy(limitSeconds = nextLimit, isClosed = false)
                } else p
            }
            val nextActive = s.activeProblem?.let { ap ->
                if (ap.problemId == targetId) {
                    val nextLimit = extend.newLimitSeconds ?: (ap.limitSeconds + extend.extraSeconds)
                    updatedLimit = nextLimit
                    ap.copy(limitSeconds = nextLimit, isClosed = false)
                } else ap
            }
            s.copy(problems = updatedProblems, activeProblem = nextActive)
        }

        if (updatedLimit > 0) {
            _events.tryEmit(
                LessonEvent.ProblemTimeExtended(
                    sessionId = session.sessionId,
                    lessonId = lessonId,
                    courseName = session.courseName,
                    problemId = targetId,
                    extraSeconds = extend.extraSeconds,
                    newLimitSeconds = updatedLimit,
                ),
            )
        }
    }

    private fun handleProblemFinished(lessonId: String, problemId: String) {
        val session = findSession(lessonId) ?: return
        val targetId = problemId.ifBlank { session.activeProblem?.problemId.orEmpty() }
        if (targetId.isBlank()) return

        updateSession(lessonId) { s ->
            val updatedProblems = s.problems.map { p ->
                if (p.problemId == targetId) p.copy(isClosed = true) else p
            }
            val nextActive = s.activeProblem?.let { ap ->
                if (ap.problemId == targetId) ap.copy(isClosed = true) else ap
            }
            s.copy(problems = updatedProblems, activeProblem = nextActive)
        }
        _events.tryEmit(
            LessonEvent.ProblemFinished(
                sessionId = session.sessionId,
                lessonId = lessonId,
                problemId = targetId,
            ),
        )
    }

    private fun applySlideNavigation(lessonId: String, slideIndex: Int) {
        val prev = findSession(lessonId) ?: return
        val bounded = slideIndex.coerceIn(1, prev.totalSlideCount.coerceAtLeast(slideIndex))
        val changed = prev.teacherSlidePage != bounded
        updateSession(lessonId) { s ->
            s.copy(
                teacherSlidePage = bounded,
                currentSlidePage = if (s.followTeacher) bounded else s.currentSlidePage,
                totalSlideCount = maxOf(s.totalSlideCount, bounded),
            )
        }
        if (changed) {
            val updated = findSession(lessonId) ?: return
            _events.tryEmit(
                LessonEvent.SlideChanged(
                    sessionId = updated.sessionId,
                    lessonId = lessonId,
                    courseName = updated.courseName,
                    pageIndex = bounded,
                    totalPages = updated.totalSlideCount,
                ),
            )
        }
    }

    private fun applyActiveProblemToSession(
        session: LiveClassSession,
        problem: ClassroomProblem,
        resetDraftsIfDifferent: Boolean,
    ): LiveClassSession {
        val sameProblem = session.activeProblem?.problemId == problem.problemId
        if (sameProblem && !resetDraftsIfDifferent) {
            return session.copy(hasActiveProblem = true, activeProblem = problem)
        }
        val defaultOption = when {
            sameProblem && session.selectedOption.isNotBlank() -> session.selectedOption
            problem.submittedAnswer.isNotEmpty() && problem.type in OPTION_TYPES -> problem.submittedAnswer.joinToString("、")
            problem.type == QuestionType.SINGLE || problem.type == QuestionType.JUDGE ->
                problem.options.firstOrNull()?.key.orEmpty()
            else -> ""
        }
        val defaultMulti = when {
            sameProblem && session.selectedOptions.isNotEmpty() -> session.selectedOptions
            problem.submittedAnswer.isNotEmpty() && problem.type in OPTION_TYPES -> problem.submittedAnswer.toSet()
            problem.type == QuestionType.SINGLE || problem.type == QuestionType.JUDGE ->
                setOfNotNull(defaultOption.takeIf { it.isNotBlank() })
            else -> emptySet()
        }
        val defaultBlanks = when {
            sameProblem && session.fillBlankInputs.isNotEmpty() -> session.fillBlankInputs
            problem.type == QuestionType.FILL -> List(problem.blankCount.coerceAtLeast(1)) { idx ->
                problem.submittedAnswer.getOrElse(idx) { "" }
            }
            else -> emptyList()
        }
        val defaultSubjective = when {
            sameProblem && session.subjectiveInput.isNotBlank() -> session.subjectiveInput
            problem.type == QuestionType.SUBJECTIVE -> problem.submittedAnswer.firstOrNull().orEmpty()
            else -> ""
        }
        return session.copy(
            hasActiveProblem = true,
            activeProblem = problem,
            selectedOption = defaultOption,
            selectedOptions = defaultMulti,
            fillBlankInputs = defaultBlanks,
            subjectiveInput = defaultSubjective,
            submittedOption = if (problem.isSubmitted) problem.formattedSubmittedSummary else null,
            lastSubmitMessage = if (sameProblem) session.lastSubmitMessage else null,
        )
    }

    private fun buildDraftPayload(
        session: LiveClassSession,
        problem: ClassroomProblem,
    ): ProblemAnswerPayload = when (problem.type) {
        QuestionType.SINGLE, QuestionType.JUDGE -> {
            val key = session.selectedOption.ifBlank { session.selectedOptions.firstOrNull().orEmpty() }
            ProblemAnswerPayload(
                problemId = problem.problemId,
                questionType = problem.type,
                rawProblemType = problem.rawProblemType,
                selectedKeys = listOfNotNull(key.takeIf { it.isNotBlank() }),
            )
        }
        QuestionType.MULTIPLE, QuestionType.VOTE -> {
            val keys = session.selectedOptions.ifEmpty {
                setOfNotNull(session.selectedOption.takeIf { it.isNotBlank() })
            }.sorted()
            ProblemAnswerPayload(
                problemId = problem.problemId,
                questionType = problem.type,
                rawProblemType = problem.rawProblemType,
                selectedKeys = keys,
            )
        }
        QuestionType.FILL -> {
            ProblemAnswerPayload(
                problemId = problem.problemId,
                questionType = QuestionType.FILL,
                rawProblemType = problem.rawProblemType,
                fillBlanks = session.fillBlankInputs,
            )
        }
        QuestionType.SUBJECTIVE -> {
            ProblemAnswerPayload(
                problemId = problem.problemId,
                questionType = QuestionType.SUBJECTIVE,
                rawProblemType = problem.rawProblemType,
                subjectiveText = session.subjectiveInput,
            )
        }
    }

    private fun detachLessonLocked(lessonId: String, emitFinished: Boolean) {
        val rt = runtimes.remove(lessonId) ?: return
        rt.replayJob?.cancel()
        rt.collectorJobs.forEach { it.cancel() }
        rt.wsClient.disconnect(byLessonEnd = emitFinished)
    }

    private fun findSession(lessonId: String): LiveClassSession? =
        _sessions.value.firstOrNull { it.lessonId == lessonId || it.sessionId == lessonId }

    private inline fun updateSession(
        lessonId: String,
        crossinline transform: (LiveClassSession) -> LiveClassSession,
    ) {
        _sessions.update { list ->
            list.map { s ->
                if (s.lessonId == lessonId || s.sessionId == lessonId) transform(s) else s
            }
        }
    }

    private fun recomputeGlobalConnectionState() {
        val currentSessions = _sessions.value
        if (currentSessions.isEmpty()) {
            if (_connectionState.value != ConnectionState.SESSION_EXPIRED) {
                _connectionState.value = ConnectionState.AUTHENTICATED
            }
            return
        }
        _connectionState.value = when {
            currentSessions.any { it.wsConnected } -> ConnectionState.CONNECTED
            currentSessions.any { it.isCheckedIn } -> ConnectionState.RECONNECTING
            else -> ConnectionState.AUTHENTICATED
        }
    }

    private fun mergePresentationProblems(
        existing: List<ClassroomProblem>,
        incoming: List<ClassroomProblem>,
    ): List<ClassroomProblem> {
        val byId = LinkedHashMap<String, ClassroomProblem>()
        existing.forEach { byId[it.problemId] = it }
        incoming.forEach { fresh ->
            val prev = byId[fresh.problemId]
            byId[fresh.problemId] = if (prev != null) {
                fresh.copy(
                    unlockedAtMs = prev.unlockedAtMs,
                    limitSeconds = if (prev.limitSeconds > 0) prev.limitSeconds else fresh.limitSeconds,
                    submittedAnswer = prev.submittedAnswer.ifEmpty { fresh.submittedAnswer },
                    submittedAtMs = prev.submittedAtMs ?: fresh.submittedAtMs,
                    submittedViaRetry = prev.submittedViaRetry,
                    isClosed = prev.isClosed,
                )
            } else {
                fresh
            }
        }
        return byId.values.sortedBy { it.slideIndex }
    }

    private fun upsertProblem(
        list: List<ClassroomProblem>,
        problem: ClassroomProblem,
    ): List<ClassroomProblem> {
        val idx = list.indexOfFirst { it.problemId == problem.problemId }
        return if (idx >= 0) {
            list.toMutableList().apply { this[idx] = problem }
        } else {
            (list + problem).sortedBy { it.slideIndex }
        }
    }

    private fun isTimeoutError(message: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("超时") ||
            lower.contains("截止") ||
            lower.contains("已结束") ||
            lower.contains("expire") ||
            lower.contains("timeout") ||
            lower.contains("overtime") ||
            lower.contains("50003")
    }

    companion object {
        private val OPTION_TYPES = setOf(
            QuestionType.SINGLE,
            QuestionType.MULTIPLE,
            QuestionType.JUDGE,
            QuestionType.VOTE,
        )
    }
}
