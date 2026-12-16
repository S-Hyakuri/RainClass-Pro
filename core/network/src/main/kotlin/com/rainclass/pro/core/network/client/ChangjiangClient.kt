package com.rainclass.pro.core.network.client

import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.LivePresentationSnapshot
import com.rainclass.pro.core.model.ProblemAnswerPayload
import com.rainclass.pro.core.model.ProblemSubmitResult
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.WebLoginCapture
import com.rainclass.pro.core.network.api.ChangjiangApiService
import com.rainclass.pro.core.network.clock.ServerClockSynchronizer
import com.rainclass.pro.core.network.cookie.PersistentCookieJar
import com.rainclass.pro.core.network.debug.ProtocolLogStore
import com.rainclass.pro.core.network.interceptor.ChangjiangHeaderInterceptor
import com.rainclass.pro.core.network.interceptor.DynamicHostInterceptor
import com.rainclass.pro.core.network.interceptor.ServerClockInterceptor
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import com.rainclass.pro.core.network.parser.ClassroomDetailDto
import com.rainclass.pro.core.network.parser.LearnLogBundle
import com.rainclass.pro.core.network.parser.LessonCheckinDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface RainApiResult<out T> {
    data class Success<T>(val data: T) : RainApiResult<T>
    data class Unauthorized(val message: String = "登录凭证已过期，请重新登录") : RainApiResult<Nothing>
    data class ApiError(val code: Int, val message: String) : RainApiResult<Nothing>
    data class NetworkError(val message: String, val cause: Throwable? = null) : RainApiResult<Nothing>
}

/**
 * Pure-Kotlin high-level client for Changjiang Rain Classroom (`changjiang.yuketang.cn`).
 * Coordinates OkHttp 4, Retrofit, Kotlinx Serialization, multi-account persistent cookies,
 * and automatic HTTP `Date` server-clock calibration.
 */
class ChangjiangClient(
    private val authStore: AccountAuthStore,
    private val baseUrlOverride: String? = null,
    private val endpointOverrideProvider: () -> String? = { null },
    val protocolLogStore: ProtocolLogStore = ProtocolLogStore(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val clockSynchronizer: ServerClockSynchronizer = ServerClockSynchronizer()
    val serverClockOffsetMs: StateFlow<Long> get() = clockSynchronizer.offsetMs

    val cookieJar: PersistentCookieJar = PersistentCookieJar(
        authStore = authStore,
        nowProvider = nowProvider,
    )

    fun activeHost(): RainHost =
        cookieJar.currentCredentials()?.host ?: RainHost.CHANGJIANG

    fun activeEndpointOverride(): String? =
        baseUrlOverride?.takeIf { it.isNotBlank() }
            ?: endpointOverrideProvider()?.trim()?.takeIf { it.isNotBlank() }

    fun serverNowMs(): Long = clockSynchronizer.serverNowMs(nowProvider())

    fun resolveWebSocketUrl(): String {
        val override = activeEndpointOverride()?.toHttpUrlOrNull()
        return if (override != null) {
            val wsScheme = if (override.scheme.equals("https", ignoreCase = true)) "wss" else "ws"
            val defaultPort = (wsScheme == "ws" && override.port == 80) || (wsScheme == "wss" && override.port == 443)
            val portPart = if (defaultPort) "" else ":${override.port}"
            "$wsScheme://${override.host}$portPart/wsapp/"
        } else {
            "wss://${activeHost().host}/wsapp/"
        }
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor(DynamicHostInterceptor(::activeHost, endpointOverrideProvider))
        .addInterceptor(ChangjiangHeaderInterceptor(cookieJar, ::activeHost, endpointOverrideProvider))
        .addNetworkInterceptor(ServerClockInterceptor(clockSynchronizer, nowProvider))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /**
     * Dedicated OkHttp client for long-lived Rain Classroom WebSocket (`/wsapp/`):
     * `readTimeout(0)` prevents idle stream kills and `pingInterval(25s)` keeps NAT/Wi-Fi alive.
     */
    val wsOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Dedicated image client for Coil 3 (slides & teacher/user avatars):
     * shares the connection pool & cookies, allows 301/302 CDN redirects, and does not
     * inject Yuketang API headers onto external avatar CDNs (e.g. thirdwx.qlogo.cn).
     */
    val imageOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .apply {
            interceptors().clear()
            networkInterceptors().clear()
        }
        .addInterceptor { chain ->
            val req = chain.request()
            val reqHost = req.url.host.lowercase()
            val builder = req.newBuilder()
                .header("User-Agent", ChangjiangHeaderInterceptor.DESKTOP_CHROME_UA)
            if (reqHost.endsWith("yuketang.cn") || reqHost.endsWith("xuetangx.com")) {
                builder.header("Referer", "https://${activeHost().host}/v2/web/index")
            }
            chain.proceed(builder.build())
        }
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val api: ChangjiangApiService = createApiService(
        client = okHttpClient,
        baseUrl = baseUrlOverride ?: RainHost.CHANGJIANG.baseUrl,
    )

    fun onActiveAccountChanged() {
        cookieJar.invalidateCache()
    }

    /**
     * Verifies a newly captured WebView cookie string in complete isolation before persisting
     * it into the encrypted vault, so adding a second account never disrupts the current session.
     */
    suspend fun verifyCapturedLogin(capture: WebLoginCapture): RainApiResult<Pair<AccountProfile, AccountCredentials>> {
        val tempId = "probe_${capture.host.host}"
        val tempCreds = PersistentCookieJar.buildCredentialsFromCapture(
            accountId = tempId,
            capture = capture,
            nowMs = nowProvider(),
        )
        if (!tempCreds.hasSessionCookie(nowProvider())) {
            return RainApiResult.Unauthorized("尚未检测到有效登录会话（sessionid），请完成登录后重试")
        }

        val tempStore = SingleAccountMemoryStore(tempId, tempCreds)
        val tempJar = PersistentCookieJar(tempStore, nowProvider)
        val tempHttp = OkHttpClient.Builder()
            .cookieJar(tempJar)
            .addInterceptor(ChangjiangHeaderInterceptor(cookieJar = tempJar, activeHostProvider = { capture.host }))
            .addNetworkInterceptor(ServerClockInterceptor(clockSynchronizer, nowProvider))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        val tempApi = createApiService(
            client = tempHttp,
            baseUrl = baseUrlOverride ?: capture.host.baseUrl,
        )

        val profileResult = fetchUserProfileWithApi(tempApi, capture.host)
        return when (profileResult) {
            is RainApiResult.Success -> {
                val profile = profileResult.data
                val finalCreds = (tempStore.loadCredentials(tempId) ?: tempCreds).copy(
                    accountId = profile.accountId,
                    host = capture.host,
                    universityId = profile.universityId.ifBlank { tempCreds.universityId },
                    updatedAtMs = nowProvider(),
                )
                RainApiResult.Success(profile to finalCreds)
            }
            is RainApiResult.Unauthorized -> profileResult
            is RainApiResult.ApiError -> profileResult
            is RainApiResult.NetworkError -> profileResult
        }
    }

    suspend fun fetchCurrentUserProfile(): RainApiResult<AccountProfile> =
        fetchUserProfileWithApi(api, activeHost())

    suspend fun fetchCourses(): RainApiResult<List<Course>> = executeCall {
        val response = api.getCourses(identity = 2)
        handleResponse(response) { root ->
            ChangjiangResponseParser.parseCourses(root, activeHost())
        }
    }

    suspend fun fetchClassroomDetail(classroomId: String): RainApiResult<ClassroomDetailDto> = executeCall {
        val response = api.getClassroomDetail(classroomId = classroomId, role = 5)
        handleResponse(response) { root ->
            ChangjiangResponseParser.parseClassroomDetail(root, classroomId, activeHost())
                ?: ClassroomDetailDto(classroomId, null, null, null, null, null, null)
        }
    }

    suspend fun fetchReceivedFeed(maxPages: Int = 4): RainApiResult<List<FeedItem>> = executeCall {
        val collected = LinkedHashMap<String, FeedItem>()
        var page = 0
        var offset = 0
        var lastId: String? = null
        var lastFailure: RainApiResult<List<FeedItem>>? = null

        while (page < maxPages) {
            val bodyFields = LinkedHashMap<String, JsonElement>().apply {
                put("offset", JsonPrimitive(offset))
                put("limit", JsonPrimitive(20))
                put("page", JsonPrimitive(page))
                put("page_size", JsonPrimitive(20))
                if (!lastId.isNullOrBlank() && page > 0) {
                    put("last_id", JsonPrimitive(lastId))
                }
            }
            val response = api.getReceivedActivities(body = JsonObject(bodyFields))
            val parsed = handleResponse(response) { root ->
                ChangjiangResponseParser.parseReceivedActivitiesPage(
                    root = root,
                    nowMs = clockSynchronizer.serverNowMs(nowProvider()),
                )
            }

            when (parsed) {
                is RainApiResult.Success -> {
                    val before = collected.size
                    parsed.data.items.forEach { item ->
                        collected[item.id] = item
                    }
                    val added = collected.size - before
                    if (added == 0 || !parsed.data.hasMore) break
                    offset = parsed.data.nextOffset?.takeIf { it > offset } ?: collected.size
                    lastId = parsed.data.lastId
                    page += 1
                }
                is RainApiResult.Unauthorized -> return@executeCall parsed
                else -> {
                    if (page == 0 && collected.isEmpty()) {
                        // Retry page 0 once with an empty JSON body for older deployments
                        val fallback = runCatching { api.getReceivedActivities(body = JsonObject(emptyMap())) }.getOrNull()
                        if (fallback != null) {
                            val fbParsed = handleResponse(fallback) { root ->
                                ChangjiangResponseParser.parseReceivedActivitiesPage(
                                    root = root,
                                    nowMs = clockSynchronizer.serverNowMs(nowProvider()),
                                )
                            }
                            if (fbParsed is RainApiResult.Success) {
                                fbParsed.data.items.forEach { collected[it.id] = it }
                                break
                            }
                        }
                        @Suppress("UNCHECKED_CAST")
                        lastFailure = parsed as RainApiResult<List<FeedItem>>
                    }
                    break
                }
            }
        }

        if (collected.isEmpty() && lastFailure != null) {
            lastFailure
        } else {
            RainApiResult.Success(collected.values.toList())
        }
    }

    /**
     * Fetches a page of course learning logs (`GET /v2/api/web/logs/learn/{classroomId}`),
     * yielding both chronological [FeedItem]s (课堂 / 课件 / 试卷 / 考试 / 公告 / 作业)
     * and `type=2` / `type=14` [CoursewareDeck]s in one request.
     */
    suspend fun fetchCourseRecentActivityBundle(
        course: Course,
        page: Int = 0,
        limit: Int = 20,
    ): RainApiResult<LearnLogBundle> = executeCall {
        val classroomId = course.classroomId.ifBlank { course.id }
        val response = api.getLearnLogs(
            classroomId = classroomId,
            actype = -1,
            page = page,
            offset = limit,
            sort = -1,
        )
        handleResponse(response) { root ->
            ChangjiangResponseParser.parseLearnLogsBundle(
                root = root,
                course = course,
                host = activeHost(),
                nowMs = clockSynchronizer.serverNowMs(nowProvider()),
            )
        }
    }

    /**
     * Checks live classes via primary `/api/v3/classroom/on-lesson` with fallback to
     * `/api/v3/classroom/on-lesson-upcoming-exam` and `/mooc-api/v1/lms/user/user-courses/`.
     */
    suspend fun fetchOnLessonSessions(knownCourses: List<Course>): RainApiResult<List<LiveClassSession>> = executeCall {
        val primary = api.getOnLessonClassrooms()
        val primaryParsed = handleResponse(primary) { root ->
            ChangjiangResponseParser.parseOnLessonSessions(root, knownCourses, nowProvider())
        }
        if (primaryParsed is RainApiResult.Unauthorized) return@executeCall primaryParsed
        if (primaryParsed is RainApiResult.Success && primaryParsed.data.isNotEmpty()) {
            return@executeCall primaryParsed
        }

        // Secondary v3 endpoint fallback
        val upcoming = runCatching { api.getOnLessonUpcomingExam() }.getOrNull()
        if (upcoming != null) {
            val upcomingParsed = handleResponse(upcoming) { root ->
                ChangjiangResponseParser.parseOnLessonSessions(root, knownCourses, nowProvider())
            }
            if (upcomingParsed is RainApiResult.Success && upcomingParsed.data.isNotEmpty()) {
                return@executeCall upcomingParsed
            }
        }

        // MOOC-API fallback as documented in architecture-plan.md
        val uvId = cookieJar.currentCredentials()?.universityId?.takeIf { it.isNotBlank() }
        val mooc = runCatching { api.getMoocActiveCourses(uvId = uvId) }.getOrNull()
        if (mooc != null) {
            val moocParsed = handleResponse(mooc) { root ->
                ChangjiangResponseParser.parseOnLessonSessions(root, knownCourses, nowProvider())
            }
            if (moocParsed is RainApiResult.Success) {
                return@executeCall moocParsed
            }
        }

        primaryParsed
    }

    /**
     * Fetches courseware entries (`type=2` class-uploaded cards & `type=14` historical lessons)
     * from `/v2/api/web/logs/learn/{classroomId}`.
     */
    suspend fun fetchCourseDecks(
        course: Course,
        maxPages: Int = 3,
    ): RainApiResult<List<CoursewareDeck>> = executeCall {
        val classroomId = course.classroomId.ifBlank { course.id }
        val collected = LinkedHashMap<String, CoursewareDeck>()
        var page = 0
        var lastError: RainApiResult<List<CoursewareDeck>>? = null

        while (page < maxPages) {
            val response = api.getLearnLogs(
                classroomId = classroomId,
                actype = -1,
                page = page,
                offset = 20,
                sort = -1,
            )
            val parsed = handleResponse(response) { root ->
                ChangjiangResponseParser.parseLearnLogsDecks(root, course, activeHost())
            }
            when (parsed) {
                is RainApiResult.Success -> {
                    val beforeSize = collected.size
                    parsed.data.decks.forEach { deck ->
                        collected[deck.id] = deck
                    }
                    if (!parsed.data.hasMore || parsed.data.decks.isEmpty() || collected.size == beforeSize) {
                        break
                    }
                    page += 1
                }
                is RainApiResult.Unauthorized -> return@executeCall parsed
                else -> {
                    if (collected.isEmpty()) {
                        @Suppress("UNCHECKED_CAST")
                        lastError = parsed as RainApiResult<List<CoursewareDeck>>
                    }
                    break
                }
            }
        }

        if (collected.isEmpty() && lastError != null) {
            lastError
        } else {
            RainApiResult.Success(collected.values.sortedByDescending { it.createdAtMs })
        }
    }

    /**
     * Fetches full high-res slides for a class-uploaded (`type=2`) deck purely via JSON:
     * `GET /v2/api/web/cards/detlist/{cardsId}?classroom_id={cid}`.
     */
    suspend fun fetchClassCardSlides(deck: CoursewareDeck): RainApiResult<List<SlideItem>> = executeCall {
        val cardId = deck.remoteCardId.ifBlank { deck.id }
        val classroomId = deck.classroomId.ifBlank { deck.courseId }
        val response = api.getCardDetList(cardsId = cardId, classroomId = classroomId)
        handleResponse(response) { root ->
            ChangjiangResponseParser.parseCardDetListSlides(
                root = root,
                deck = deck,
                host = activeHost(),
                baseUrlOverride = activeEndpointOverride(),
            )
        }
    }

    /**
     * Direct pure-Kotlin REST probe for historical lesson playback (`type=14`) slides:
     * 1) `GET /api/v3/lesson-summary/student?lesson_id={lessonId}` -> embedded slides or presentation IDs
     * 2) For each presentation ID: `GET /api/v3/lesson-summary/student/presentation` -> fallback `presentation/fetch`
     * 3) Fallback: `GET /v2/api/web/lessonafter/{lessonId}/presentation`
     * 4) Fallback: `GET /v2/api/web/cards/detlist/{lessonId}`
     *
     * Returns `Success(emptyList())` when the campus deployment requires Tier-3 silent headless capture.
     */
    suspend fun fetchHistoryLessonSlides(deck: CoursewareDeck): RainApiResult<List<SlideItem>> = executeCall {
        val lessonId = deck.remoteCardId.ifBlank { deck.id }
        val classroomId = deck.classroomId.ifBlank { deck.courseId }
        val host = activeHost()
        val override = activeEndpointOverride()

        // Step 1: Student lesson summary endpoint (Changjiang v3 standard playback API)
        val summaryResp = runCatching { api.getLessonSummaryStudent(lessonId = lessonId) }.getOrNull()
        if (summaryResp != null) {
            val summaryRes = handleResponse(summaryResp) { root ->
                ChangjiangResponseParser.parseHistoryLessonSummary(
                    root = root,
                    deck = deck,
                    host = host,
                    baseUrlOverride = override,
                )
            }
            if (summaryRes is RainApiResult.Unauthorized) return@executeCall summaryRes
            if (summaryRes is RainApiResult.Success) {
                if (summaryRes.data.embeddedSlides.isNotEmpty()) {
                    return@executeCall RainApiResult.Success(summaryRes.data.embeddedSlides)
                }
                val pids = summaryRes.data.presentationIds
                if (pids.isNotEmpty()) {
                    val collected = mutableListOf<SlideItem>()
                    var cachedAuthToken: String? = null
                    for (pid in pids) {
                        val presResp = runCatching {
                            api.getLessonSummaryPresentation(lessonId = lessonId, presentationId = pid)
                        }.getOrNull()
                        var presSlides = presResp?.let { resp ->
                            val parsed = handleResponse(resp) { root ->
                                ChangjiangResponseParser.parseAnyPresentationSlides(root, deck, host, override)
                            }
                            if (parsed is RainApiResult.Unauthorized) return@executeCall parsed
                            (parsed as? RainApiResult.Success)?.data
                        }.orEmpty()

                        if (presSlides.isEmpty()) {
                            // Try direct presentation/fetch (optionally acquiring Set-Auth via checkin once)
                            if (cachedAuthToken == null) {
                                val checkin = runCatching { checkinLesson(lessonId) }.getOrNull()
                                if (checkin is RainApiResult.Success && checkin.data.authToken.isNotBlank()) {
                                    cachedAuthToken = checkin.data.authToken
                                }
                            }
                            val fetchResp = runCatching {
                                api.fetchLessonPresentation(
                                    presentationId = pid,
                                    authorization = normalizeBearerHeader(cachedAuthToken),
                                )
                            }.getOrNull()
                            presSlides = fetchResp?.let { resp ->
                                val parsed = handleResponse(resp) { root ->
                                    ChangjiangResponseParser.parseAnyPresentationSlides(root, deck, host, override)
                                }
                                (parsed as? RainApiResult.Success)?.data
                            }.orEmpty()
                        }
                        collected += presSlides
                    }
                    if (collected.isNotEmpty()) {
                        return@executeCall RainApiResult.Success(
                            ChangjiangResponseParser.reindexSlides(deck.id, collected),
                        )
                    }
                }
            }
        }

        // Step 2: Legacy v2 lessonafter presentation endpoint
        val afterResp = runCatching {
            api.getLessonAfterPresentation(lessonId = lessonId, classroomId = classroomId)
        }.getOrNull()
        if (afterResp != null) {
            val afterParsed = handleResponse(afterResp) { root ->
                ChangjiangResponseParser.parseAnyPresentationSlides(root, deck, host, override)
            }
            if (afterParsed is RainApiResult.Unauthorized) return@executeCall afterParsed
            if (afterParsed is RainApiResult.Success && afterParsed.data.isNotEmpty()) {
                return@executeCall afterParsed
            }
        }

        // Step 3: Fallback cards/detlist in case courseware_id maps to a card deck
        val cardResp = runCatching {
            api.getCardDetList(cardsId = lessonId, classroomId = classroomId)
        }.getOrNull()
        if (cardResp != null) {
            val cardParsed = handleResponse(cardResp) { root ->
                ChangjiangResponseParser.parseAnyPresentationSlides(root, deck, host, override)
            }
            if (cardParsed is RainApiResult.Success && cardParsed.data.isNotEmpty()) {
                return@executeCall cardParsed
            }
        }

        RainApiResult.Success(emptyList())
    }

    // --- 0.3.0 Live Lesson REST Endpoints ---

    /**
     * Checks into an active lesson (`POST /api/v3/lesson/checkin`), extracting `lessonToken`
     * and the `Set-Auth` Bearer JWT required for `presentation/fetch` and `problem/answer|retry`.
     */
    suspend fun checkinLesson(lessonId: String): RainApiResult<LessonCheckinDto> = executeCall {
        val body = JsonObject(
            mapOf(
                "source" to JsonPrimitive(5),
                "lessonId" to JsonPrimitive(lessonId),
            ),
        )
        val response = api.checkinLesson(body = body)
        val setAuth = response.headers()["Set-Auth"]
        protocolLogStore.recordElement(
            direction = "HTTP",
            tag = "lesson/checkin",
            summary = "HTTP ${response.code()} lessonId=$lessonId hasSetAuth=${!setAuth.isNullOrBlank()}",
            element = response.body(),
            timestampMs = nowProvider(),
        )
        handleResponse(response) { root ->
            ChangjiangResponseParser.parseCheckinResponse(root, setAuth)
                ?: LessonCheckinDto(
                    lessonToken = "",
                    authToken = setAuth.orEmpty(),
                    identityId = "",
                    userId = "",
                )
        }
    }

    /**
     * Fetches the complete slide deck and embedded problems for a live presentation:
     * `GET /api/v3/lesson/presentation/fetch?presentation_id={pid}`.
     */
    suspend fun fetchLessonPresentation(
        presentationId: String,
        lessonId: String,
        classroomId: String,
        courseName: String,
        authToken: String? = null,
    ): RainApiResult<LivePresentationSnapshot> = executeCall {
        val authHeader = normalizeBearerHeader(authToken)
        val response = api.fetchLessonPresentation(
            presentationId = presentationId,
            authorization = authHeader,
        )
        protocolLogStore.recordElement(
            direction = "HTTP",
            tag = "presentation/fetch",
            summary = "HTTP ${response.code()} pid=$presentationId",
            element = response.body(),
            timestampMs = nowProvider(),
        )
        handleResponse(response) { root ->
            ChangjiangResponseParser.parsePresentationFetch(
                root = root,
                lessonId = lessonId,
                classroomId = classroomId,
                courseName = courseName,
                presentationId = presentationId,
                host = activeHost(),
                baseUrlOverride = activeEndpointOverride(),
                nowMs = serverNowMs(),
            )
        }
    }

    /**
     * Submits a student answer on time (`POST /api/v3/lesson/problem/answer`).
     */
    suspend fun submitProblemAnswer(
        payload: ProblemAnswerPayload,
        authToken: String? = null,
        dtMs: Long = serverNowMs(),
    ): RainApiResult<ProblemSubmitResult> = executeCall {
        val body = ChangjiangResponseParser.buildAnswerRequestBody(payload, dtMs)
        val response = api.submitProblemAnswer(
            body = body,
            authorization = normalizeBearerHeader(authToken),
        )
        protocolLogStore.recordElement(
            direction = "HTTP",
            tag = "problem/answer",
            summary = "HTTP ${response.code()} type=${payload.questionType.name}",
            element = response.body(),
            timestampMs = nowProvider(),
        )
        handleResponse(response) {
            ProblemSubmitResult(
                problemId = payload.problemId,
                usedRetryEndpoint = false,
                submittedSummary = payload.toDisplaySummary(),
                submittedAtMs = dtMs,
                message = "答案已提交：${payload.toDisplaySummary()}",
            )
        }
    }

    /**
     * Submits an overdue answer while the problem has not yet been closed by the teacher
     * (`POST /api/v3/lesson/problem/retry`).
     */
    suspend fun retryProblemAnswer(
        payload: ProblemAnswerPayload,
        authToken: String? = null,
        dtMs: Long = serverNowMs(),
    ): RainApiResult<ProblemSubmitResult> = executeCall {
        val body = ChangjiangResponseParser.buildRetryRequestBody(payload, dtMs)
        val response = api.retryProblemAnswer(
            body = body,
            authorization = normalizeBearerHeader(authToken),
        )
        protocolLogStore.recordElement(
            direction = "HTTP",
            tag = "problem/retry",
            summary = "HTTP ${response.code()} type=${payload.questionType.name}",
            element = response.body(),
            timestampMs = nowProvider(),
        )
        handleResponse(response) {
            ProblemSubmitResult(
                problemId = payload.problemId,
                usedRetryEndpoint = true,
                submittedSummary = payload.toDisplaySummary(),
                submittedAtMs = dtMs,
                message = "超时补交成功：${payload.toDisplaySummary()}",
            )
        }
    }

    private fun normalizeBearerHeader(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("Bearer ", ignoreCase = true)) trimmed else "Bearer $trimmed"
    }

    private suspend fun fetchUserProfileWithApi(
        targetApi: ChangjiangApiService,
        host: RainHost,
    ): RainApiResult<AccountProfile> = executeCall {
        val primary = runCatching { targetApi.getUserBasicInfo() }.getOrNull()
        if (primary != null) {
            val parsed = handleResponse(primary) { root ->
                ChangjiangResponseParser.parseUserProfile(root, host, nowProvider())
            }
            if (parsed is RainApiResult.Success && parsed.data != null) {
                return@executeCall RainApiResult.Success(parsed.data)
            }
            if (parsed is RainApiResult.Unauthorized) {
                // Still try v2 fallback in case host only accepts /v2/api/web/userinfo
            }
        }

        val fallback = targetApi.getWebUserInfo()
        val parsedFallback = handleResponse(fallback) { root ->
            ChangjiangResponseParser.parseUserProfile(root, host, nowProvider())
        }
        when (parsedFallback) {
            is RainApiResult.Success -> {
                val profile = parsedFallback.data
                if (profile != null) {
                    RainApiResult.Success(profile)
                } else {
                    RainApiResult.Unauthorized("无法解析账号信息，会话可能尚未建立")
                }
            }
            is RainApiResult.Unauthorized -> parsedFallback
            is RainApiResult.ApiError -> parsedFallback
            is RainApiResult.NetworkError -> parsedFallback
        }
    }

    private fun <T> handleResponse(
        response: Response<JsonElement>,
        mapper: (JsonElement) -> T,
    ): RainApiResult<T> {
        val httpCode = response.code()
        if (httpCode in 300..399) {
            return RainApiResult.Unauthorized("会话已跳转登录页（HTTP $httpCode）")
        }
        if (httpCode == 401 || httpCode == 403) {
            return RainApiResult.Unauthorized("登录凭证已过期（HTTP $httpCode）")
        }
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            return RainApiResult.ApiError(
                code = httpCode,
                message = "接口请求失败（HTTP $httpCode）",
            )
        }
        if (ChangjiangResponseParser.isUnauthorized(httpCode, body)) {
            return RainApiResult.Unauthorized("登录状态已失效，请重新登录")
        }
        val apiErrorMsg = ChangjiangResponseParser.extractErrorMessage(body)
        if (apiErrorMsg != null) {
            return RainApiResult.ApiError(code = httpCode, message = apiErrorMsg)
        }
        return RainApiResult.Success(mapper(body))
    }

    private inline fun <T> executeCall(block: () -> RainApiResult<T>): RainApiResult<T> = try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: IOException) {
        RainApiResult.NetworkError(message = "网络连接失败：${e.message ?: "请检查网络"}", cause = e)
    } catch (e: Exception) {
        RainApiResult.NetworkError(message = "数据解析异常：${e.message ?: "未知错误"}", cause = e)
    }

    private fun createApiService(client: OkHttpClient, baseUrl: String): ChangjiangApiService =
        Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json; charset=UTF-8".toMediaType()))
            .build()
            .create(ChangjiangApiService::class.java)
}

private class SingleAccountMemoryStore(
    private val accountId: String,
    initial: AccountCredentials,
) : AccountAuthStore {
    private var creds: AccountCredentials? = initial
    override fun getActiveAccountId(): String = accountId
    override fun setActiveAccountId(accountId: String?) {}
    override fun loadCredentials(accountId: String): AccountCredentials? =
        if (accountId == this.accountId) creds else null
    override fun saveCredentials(credentials: AccountCredentials) {
        if (credentials.accountId == accountId) creds = credentials
    }
    override fun clearCredentials(accountId: String) {
        if (accountId == this.accountId) creds = null
    }
    override fun loadAllAccountIds(): Set<String> = setOf(accountId)
}
