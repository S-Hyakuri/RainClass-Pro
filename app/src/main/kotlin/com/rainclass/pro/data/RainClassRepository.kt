package com.rainclass.pro.data

import android.content.Context
import android.net.Uri
import com.rainclass.pro.ai.SlideImageCompressor
import com.rainclass.pro.core.ai.AnswerEngineV2
import com.rainclass.pro.core.ai.AnswerSolveExecution
import com.rainclass.pro.core.ai.AvailableModelsResult
import com.rainclass.pro.core.ai.ConnectivityTestResult
import com.rainclass.pro.core.ai.LlmMessageInput
import com.rainclass.pro.core.ai.LlmStreamOutcome
import com.rainclass.pro.core.ai.OpenAiStreamClient
import com.rainclass.pro.core.ai.StreamCancelSignal
import com.rainclass.pro.core.ai.StreamProgress
import com.rainclass.pro.core.database.RainClassDatabase
import com.rainclass.pro.core.database.entities.AccountEntity
import com.rainclass.pro.core.database.entities.AiChatMessageEntity
import com.rainclass.pro.core.database.entities.AiChatSessionEntity
import com.rainclass.pro.core.database.entities.CourseEntity
import com.rainclass.pro.core.database.entities.CoursewareDeckEntity
import com.rainclass.pro.core.database.entities.DeckSlideEntity
import com.rainclass.pro.core.database.entities.FeedItemEntity
import com.rainclass.pro.core.database.vault.EncryptedAccountVault
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.AiAttachment
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningCapabilities
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.LivePresentationSnapshot
import com.rainclass.pro.core.model.ProblemSubmitResult
import com.rainclass.pro.core.model.ProtocolLogEntry
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SimulatorConfig
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.ThemePreferences
import com.rainclass.pro.core.model.WebLoginCapture
import com.rainclass.pro.core.network.client.ChangjiangClient
import com.rainclass.pro.core.network.client.RainApiResult
import com.rainclass.pro.core.network.cookie.PersistentCookieJar
import com.rainclass.pro.core.network.live.LessonSessionManager
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import com.rainclass.pro.core.pdf.NativePdfExporter
import com.rainclass.pro.core.pdf.PdfExportProgress
import com.rainclass.pro.core.pdf.PdfExportResult
import com.rainclass.pro.core.pdf.PdfShareHelper
import com.rainclass.pro.core.pdf.SlideCacheStats
import com.rainclass.pro.pdf.HeadlessHistorySlideCollector
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

sealed interface DashboardSyncResult {
    data class Success(
        val liveSessions: List<LiveClassSession>,
        val courseCount: Int,
        val feedCount: Int,
    ) : DashboardSyncResult

    data class SessionExpired(val message: String) : DashboardSyncResult
    data class Error(val message: String) : DashboardSyncResult
}

/**
 * Coordinates real Changjiang Rain Classroom network data, Room offline cache,
 * and hardware-encrypted multi-account credentials.
 */
class RainClassRepository(
    private val appContext: Context,
    private val database: RainClassDatabase,
    private val vault: EncryptedAccountVault,
    private val client: ChangjiangClient,
    val lessonSessionManager: LessonSessionManager,
    val openAiStreamClient: OpenAiStreamClient,
    val answerEngineV2: AnswerEngineV2,
    val nativePdfExporter: NativePdfExporter,
    private val headlessHistoryCollector: HeadlessHistorySlideCollector,
    private val onSimulatorConfigChanged: (SimulatorConfig) -> Unit = {},
) {
    private val accountDao = database.accountDao()
    private val courseDao = database.courseDao()
    private val feedDao = database.feedItemDao()
    private val deckDao = database.coursewareDeckDao()
    private val slideDao = database.deckSlideDao()
    private val aiSessionDao = database.aiChatSessionDao()
    private val aiChatDao = database.aiChatMessageDao()

    val serverClockOffsetMs: StateFlow<Long>
        get() = client.serverClockOffsetMs

    val protocolLogs: StateFlow<List<ProtocolLogEntry>>
        get() = client.protocolLogStore.entries

    val protocolLogEnabled: StateFlow<Boolean>
        get() = client.protocolLogStore.enabled

    fun observeAccounts(): Flow<List<AccountProfile>> =
        accountDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeActiveAccount(): Flow<AccountProfile?> =
        accountDao.observeActive().map { it?.toDomain() }

    fun observeCourses(accountId: String): Flow<List<Course>> =
        courseDao.observeByAccount(accountId).map { list -> list.map { it.toDomain() } }

    fun observeFeedItems(accountId: String): Flow<List<FeedItem>> =
        feedDao.observeByAccount(accountId).map { list -> list.map { it.toDomain() } }

    fun observeDecks(accountId: String): Flow<List<CoursewareDeck>> =
        deckDao.observeByAccount(accountId).map { list -> list.map { it.toDomain() } }

    fun loadReadingPosition(owner: String) = vault.loadReadingPosition(owner)
    fun saveReadingPosition(owner: String, revision: String, page: Int) =
        vault.saveReadingPosition(owner, revision, page)

    fun loadThemePreferences(): ThemePreferences = vault.loadThemePreferences()
    fun saveThemePreferences(preferences: ThemePreferences) = vault.saveThemePreferences(preferences)
    fun loadNotifyEnabled(): Boolean = vault.loadNotifyEnabled()
    fun saveNotifyEnabled(enabled: Boolean) = vault.saveNotifyEnabled(enabled)
    fun loadNotifyVolume(): Float = vault.loadNotifyVolume()
    fun saveNotifyVolume(volume: Float) = vault.saveNotifyVolume(volume)
    fun loadAlertTone(): ClassroomAlertTone = vault.loadAlertTone()
    fun saveAlertTone(tone: ClassroomAlertTone) = vault.saveAlertTone(tone)
    fun loadBackgroundMonitorEnabled(): Boolean = vault.loadBackgroundMonitorEnabled()
    fun saveBackgroundMonitorEnabled(enabled: Boolean) = vault.saveBackgroundMonitorEnabled(enabled)
    fun loadProtocolDebugLogEnabled(): Boolean = vault.loadProtocolDebugLogEnabled()
    fun saveProtocolDebugLogEnabled(enabled: Boolean) {
        vault.saveProtocolDebugLogEnabled(enabled)
        client.protocolLogStore.setEnabled(enabled)
    }
    fun clearProtocolLogs() = client.protocolLogStore.clear()
    fun exportProtocolLogsText(): String = client.protocolLogStore.exportAsPlainText()
    fun loadSimulatorConfig(): SimulatorConfig = vault.loadSimulatorConfig()
    fun saveSimulatorConfig(config: SimulatorConfig) {
        vault.saveSimulatorConfig(config)
        onSimulatorConfigChanged(config)
    }

    fun loadCollapseThinkingEnabled(): Boolean = vault.loadCollapseThinkingEnabled()
    fun saveCollapseThinkingEnabled(enabled: Boolean) = vault.saveCollapseThinkingEnabled(enabled)
    fun loadPdfDedupEnabled(): Boolean = vault.loadPdfDedupEnabled()
    fun savePdfDedupEnabled(enabled: Boolean) = vault.savePdfDedupEnabled(enabled)
    fun pdfSlideCacheStats(): SlideCacheStats = nativePdfExporter.diskCache.stats()
    fun clearPdfSlideCache() = nativePdfExporter.diskCache.clearAll()

    // --- 0.4.2 Multi-AI Profiles, Encrypted Keys, Multi-Session Chat History & Streaming Execution ---

    fun loadAiProfiles(): List<AiProfile> = vault.loadProfiles()

    fun loadActiveAiProfileId(): String? = vault.getActiveProfileId()

    fun saveActiveAiProfileId(profileId: String) = vault.setActiveProfileId(profileId)

    fun loadAiApiKey(profileId: String): String = vault.loadApiKey(profileId).orEmpty()

    fun saveAiProfileWithKey(profile: AiProfile, apiKey: String): List<AiProfile> {
        vault.saveApiKey(profile.id, apiKey)
        val hasKey = apiKey.trim().isNotEmpty()
        val updatedProfile = profile.copy(hasApiKey = hasKey)
        val existing = vault.loadProfiles().toMutableList()
        val idx = existing.indexOfFirst { it.id == updatedProfile.id }
        if (idx >= 0) {
            existing[idx] = updatedProfile
        } else {
            existing += updatedProfile
        }
        vault.saveProfiles(existing)
        return existing
    }

    fun deleteAiProfile(profileId: String): List<AiProfile> {
        vault.deleteApiKey(profileId)
        val remaining = vault.loadProfiles().filterNot { it.id == profileId }
        vault.saveProfiles(remaining)
        if (vault.getActiveProfileId() == profileId) {
            vault.setActiveProfileId(remaining.firstOrNull()?.id)
        }
        return vault.loadProfiles()
    }

    suspend fun testAiConnectivity(profile: AiProfile, apiKey: String): ConnectivityTestResult =
        openAiStreamClient.testConnection(profile, apiKey)

    suspend fun fetchAvailableAiModels(baseUrl: String, apiKey: String): AvailableModelsResult =
        openAiStreamClient.fetchAvailableModels(baseUrl, apiKey)

    fun updateAiProfileModelAndEffort(
        profileId: String,
        modelId: String? = null,
        effort: AiReasoningEffort? = null,
    ): List<AiProfile> {
        val existing = vault.loadProfiles().toMutableList()
        val idx = existing.indexOfFirst { it.id == profileId }
        if (idx < 0) return existing

        val current = existing[idx]
        val nextModel = modelId?.trim()?.takeIf { it.isNotBlank() } ?: current.effectiveModel
        val mergedModels = if (nextModel.isNotBlank()) {
            (current.configuredModels + nextModel).distinct()
        } else {
            current.configuredModels
        }
        val caps = AiReasoningCapabilities.forChat(
            baseUrl = current.baseUrl,
            model = nextModel,
            providerId = current.providerId,
            capabilityMeta = current.capabilityMetaFor(nextModel),
        )
        val rawEffort = effort ?: current.reasoningEffort
        val nextEffort = caps.resolveEffort(rawEffort)

        existing[idx] = current.copy(
            model = nextModel,
            models = mergedModels,
            reasoningEffort = nextEffort,
            thinkingEnabled = caps.isSupported && nextEffort != AiReasoningEffort.OFF,
        )
        vault.saveProfiles(existing)
        return existing
    }

    fun reorderAiProfiles(orderedProfileIds: List<String>): Result<List<AiProfile>> = runCatching {
        val current = vault.loadProfiles()
        val reordered = com.rainclass.pro.core.model.reorderAiProfileList(current, orderedProfileIds)
        vault.saveProfiles(reordered)
        reordered
    }

    fun reorderModelsInProfile(
        profileId: String,
        orderedModelIds: List<String>,
    ): Result<List<AiProfile>> = runCatching {
        val current = vault.loadProfiles()
        val updated = current.map { prof ->
            if (prof.id == profileId) {
                com.rainclass.pro.core.model.reorderModelsWithinProfile(prof, orderedModelIds)
            } else {
                prof
            }
        }
        vault.saveProfiles(updated)
        updated
    }

    fun observeAiSessions(): Flow<List<AiChatSession>> =
        aiSessionDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun upsertAiSession(session: AiChatSession) = withContext(Dispatchers.IO) {
        aiSessionDao.upsert(AiChatSessionEntity.fromDomain(session))
    }

    suspend fun updateAiSessionTitle(sessionId: String, title: String) = withContext(Dispatchers.IO) {
        aiSessionDao.updateTitle(sessionId, title)
    }

    suspend fun generateAiSessionTitle(
        profile: AiProfile,
        userMessage: String,
        assistantReply: String,
    ): String? {
        val apiKey = vault.loadApiKey(profile.id).orEmpty()
        if (apiKey.isBlank()) return null
        return openAiStreamClient.generateSessionTitle(
            profile = profile,
            apiKey = apiKey,
            userMessage = userMessage,
            assistantReply = assistantReply,
        )
    }

    /**
     * Copies a user-picked album photo into app-private storage so thumbnail & full-screen zoom
     * remain viewable across app restarts even after temporary photo-picker URI grants expire.
     */
    suspend fun persistLocalAttachmentPhoto(uriString: String): String = withContext(Dispatchers.IO) {
        if (uriString.isBlank() || uriString.startsWith("file://")) return@withContext uriString
        runCatching {
            val parsed = Uri.parse(uriString)
            val dir = File(appContext.filesDir, "ai_attachments").apply { mkdirs() }
            val dest = File(dir, "att_${System.currentTimeMillis()}_${(uriString.hashCode() and 0x7FFF)}.jpg")
            appContext.contentResolver.openInputStream(parsed)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext uriString
            if (!dest.exists() || dest.length() == 0L) {
                dest.delete()
                return@withContext uriString
            }
            // Keep at most 60 cached attachment images to prevent unbounded storage growth
            val existing = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            if (existing.size > 60) {
                existing.drop(60).forEach { runCatching { it.delete() } }
            }
            Uri.fromFile(dest).toString()
        }.getOrDefault(uriString)
    }

    suspend fun deleteAiSession(sessionId: String) = withContext(Dispatchers.IO) {
        aiChatDao.deleteBySession(sessionId)
        aiSessionDao.deleteById(sessionId)
    }

    fun observeAiMessages(sessionId: String): Flow<List<AiChatMessage>> =
        aiChatDao.observeBySession(sessionId).map { list -> list.map { it.toDomain() } }

    suspend fun upsertAiMessage(message: AiChatMessage) = withContext(Dispatchers.IO) {
        aiChatDao.upsert(AiChatMessageEntity.fromDomain(message))
    }

    suspend fun clearAiMessagesForSession(sessionId: String) = withContext(Dispatchers.IO) {
        aiChatDao.deleteBySession(sessionId)
    }

    suspend fun runAnswerEngineSolve(
        profile: AiProfile,
        problem: ClassroomProblem,
        attachments: List<AiAttachment>,
        slideContextText: String,
        extraInstruction: String,
        cancelSignal: StreamCancelSignal? = null,
        onProgress: (StreamProgress) -> Unit,
    ): AnswerSolveExecution {
        if (cancelSignal?.isCancelled == true) {
            throw kotlinx.coroutines.CancellationException("Answer solve cancelled before image prep")
        }
        val apiKey = vault.loadApiKey(profile.id).orEmpty()
        val dedupedAttachments = deduplicateAiAttachments(attachments)
        val compressedImages = if (profile.supportsVision && dedupedAttachments.isNotEmpty()) {
            SlideImageCompressor.compressAttachments(
                context = appContext,
                imageOkHttpClient = client.imageOkHttpClient,
                attachments = dedupedAttachments,
            )
        } else {
            emptyList()
        }
        if (cancelSignal?.isCancelled == true) {
            throw kotlinx.coroutines.CancellationException("Answer solve cancelled before request")
        }
        return answerEngineV2.solveProblem(
            profile = profile,
            apiKey = apiKey,
            problem = problem,
            slideContextText = slideContextText,
            images = compressedImages,
            userExtraInstruction = extraInstruction,
            cancelSignal = cancelSignal,
            onProgress = onProgress,
        )
    }

    suspend fun runAiCompanionChat(
        profile: AiProfile,
        history: List<AiChatMessage>,
        userPrompt: String,
        attachments: List<AiAttachment>,
        cancelSignal: StreamCancelSignal? = null,
        onProgress: (StreamProgress) -> Unit,
    ): LlmStreamOutcome {
        if (cancelSignal?.isCancelled == true) {
            throw kotlinx.coroutines.CancellationException("AI chat cancelled before image prep")
        }
        val apiKey = vault.loadApiKey(profile.id).orEmpty()
        val dedupedAttachments = deduplicateAiAttachments(attachments)
        val compressedImages = if (profile.supportsVision && dedupedAttachments.isNotEmpty()) {
            SlideImageCompressor.compressAttachments(
                context = appContext,
                imageOkHttpClient = client.imageOkHttpClient,
                attachments = dedupedAttachments,
            )
        } else {
            emptyList()
        }
        if (cancelSignal?.isCancelled == true) {
            throw kotlinx.coroutines.CancellationException("AI chat cancelled before request")
        }

        val slideTextSummary = dedupedAttachments
            .mapNotNull { att ->
                att.slideTextContext.takeIf { it.isNotBlank() }?.let { "【${att.label}】\n$it" }
            }
            .distinct()
            .joinToString("\n\n")

        val systemMsg = LlmMessageInput(
            role = "system",
            text = buildString {
                appendLine("你是 RainClass Pro 深度 AI 伴学助手，面向高校理工/人文课程学生。")
                appendLine("请用结构清晰、直观易懂的中文回答；数学公式请规范使用 LaTeX（行内 `\$...\$`、独立块 `\$\$...\$\$`），如需展示算法流程或知识结构可使用 `mermaid` 流程图（`flowchart TD` / `flowchart LR`）。")
            },
        )

        val recentHistory = history
            .filter { (it.content.isNotBlank() || it.thinking.isNotBlank()) && it.errorMessage.isNullOrBlank() }
            .takeLast(8)
            .map { m ->
                val text = m.content.ifBlank { m.thinking.takeLast(1200) }
                LlmMessageInput(
                    role = if (m.isUser) "user" else "assistant",
                    text = text.take(2400),
                )
            }

        val combinedUserText = buildString {
            if (slideTextSummary.isNotBlank()) {
                appendLine("关联课件页面内容：")
                appendLine(slideTextSummary.take(2400))
                appendLine()
            }
            append(userPrompt)
        }

        val payloadMessages = listOf(systemMsg) + recentHistory + LlmMessageInput(
            role = "user",
            text = combinedUserText,
            images = compressedImages,
        )

        return openAiStreamClient.streamChat(
            profile = profile,
            apiKey = apiKey,
            messages = payloadMessages,
            cancelSignal = cancelSignal,
            onProgress = onProgress,
        )
    }

    /**
     * Persists a live lesson presentation fetched via `GET /api/v3/lesson/presentation/fetch`
     * directly into Room (`DeckSource.LIVE_CACHE`), so live slides are immediately cached offline.
     */
    suspend fun persistLivePresentation(snapshot: LivePresentationSnapshot) = withContext(Dispatchers.IO) {
        val accountId = vault.getActiveAccountId() ?: return@withContext
        if (snapshot.slides.isEmpty()) return@withContext
        val cid = snapshot.classroomId.ifBlank { snapshot.lessonId }
        val deckId = "${cid}_live_cache_${snapshot.presentationId}"
        val existingDeck = deckDao.getById(accountId, deckId)
        val deck = CoursewareDeck(
            id = deckId,
            courseId = cid,
            courseName = snapshot.courseName,
            title = snapshot.title.ifBlank { "${snapshot.courseName} · 课堂实录" },
            pageCount = snapshot.slides.size,
            problemCount = snapshot.problems.size,
            source = DeckSource.LIVE_CACHE,
            badge = if (existingDeck?.isExportedPdf == true) "已下载 PDF" else DeckSource.LIVE_CACHE.label,
            isExportedPdf = existingDeck?.isExportedPdf ?: false,
            dedupSavedPages = existingDeck?.dedupSavedPages ?: 0,
            dateLabel = ChangjiangResponseParser.formatShortDate(snapshot.fetchedAtMs),
            attended = true,
            classroomId = cid,
            remoteCardId = snapshot.presentationId,
            coverUrl = snapshot.slides.firstOrNull()?.imageUrl,
            createdAtMs = snapshot.fetchedAtMs,
            exportedPdfUri = existingDeck?.exportedPdfUri.orEmpty(),
            exportedFileName = existingDeck?.exportedFileName.orEmpty(),
            exportedFileSizeBytes = existingDeck?.exportedFileSizeBytes ?: 0L,
            exportedAtMs = existingDeck?.exportedAtMs ?: 0L,
        )
        deckDao.upsertAll(listOf(CoursewareDeckEntity.fromDomain(accountId, deck)))
        slideDao.replaceForDeck(
            accountId = accountId,
            deckId = deckId,
            slides = snapshot.slides.map { DeckSlideEntity.fromDomain(accountId, deckId, it) },
        )
        val totalCourseDecks = deckDao.getByCourse(accountId, cid).size
        courseDao.updateDeckCount(accountId, cid, totalCourseDecks)
    }

    /**
     * Lightweight background poll used by `LessonMonitorService` every 25s to detect newly started
     * classes, auto-check-in, and open native WebSocket streams while the app is in background.
     */
    suspend fun pollOnLessonAndSync() = withContext(Dispatchers.IO) {
        val active = accountDao.getActive()?.toDomain() ?: return@withContext
        if (!active.sessionValid) return@withContext
        if (vault.getActiveAccountId() != active.accountId) {
            vault.setActiveAccountId(active.accountId)
            client.onActiveAccountChanged()
        }
        val knownCourses = courseDao.getByAccount(active.accountId).map { it.toDomain() }
        when (val liveRes = client.fetchOnLessonSessions(knownCourses)) {
            is RainApiResult.Success -> {
                lessonSessionManager.syncDetectedLiveSessions(
                    detected = liveRes.data,
                    userId = active.userId,
                )
            }
            is RainApiResult.Unauthorized -> {
                accountDao.updateSessionStatus(
                    accountId = active.accountId,
                    valid = false,
                    verifiedAtMs = System.currentTimeMillis(),
                )
            }
            else -> Unit
        }
    }

    suspend fun submitLiveProblemAnswer(
        sessionId: String,
        forceRetry: Boolean = false,
    ): Result<ProblemSubmitResult> = withContext(Dispatchers.IO) {
        when (val res = lessonSessionManager.submitActiveProblemAnswer(sessionId, forceRetry)) {
            is RainApiResult.Success -> Result.success(res.data)
            is RainApiResult.Unauthorized -> Result.failure(IllegalStateException(res.message))
            is RainApiResult.ApiError -> Result.failure(IllegalStateException(res.message))
            is RainApiResult.NetworkError -> Result.failure(IllegalStateException(res.message))
        }
    }

    /**
     * Debug-only: connects to a local mock classroom server using an isolated sandboxed account
     * (`simulator:999001`) so real Changjiang cookies are NEVER sent to local/LAN test hosts.
     */
    suspend fun connectLocalSimulator(rawUrl: String): Result<AccountProfile> = withContext(Dispatchers.IO) {
        val normalized = normalizeSimulatorUrl(rawUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("仿真服务器地址无效，请输入如 http://127.0.0.1:8787/"))
        val parsed = normalized.toHttpUrlOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("无法解析服务器 URL：$normalized"))

        lessonSessionManager.detachAll()
        val config = SimulatorConfig(enabled = true, baseUrl = normalized)
        saveSimulatorConfig(config)

        val simAccountId = SIMULATOR_ACCOUNT_ID
        val simCreds = PersistentCookieJar.buildCredentialsFromCapture(
            accountId = simAccountId,
            capture = WebLoginCapture(
                host = RainHost.CHANGJIANG,
                rawCookieHeader = "sessionid=rainclass_sim_sess_030; csrftoken=rainclass_sim_csrf_030; uv_id=2910",
            ),
            nowMs = System.currentTimeMillis(),
            explicitDomain = parsed.host,
            hostOnly = true,
        )
        vault.saveCredentials(simCreds)
        vault.setActiveAccountId(simAccountId)
        client.onActiveAccountChanged()

        // Probe local mock server via real ChangjiangClient pipeline!
        when (val profileRes = client.fetchCurrentUserProfile()) {
            is RainApiResult.Success -> {
                val simProfile = profileRes.data.copy(
                    accountId = simAccountId,
                    isActive = true,
                    sessionValid = true,
                )
                accountDao.upsertAndActivate(AccountEntity.fromDomain(simProfile))
                Result.success(simProfile)
            }
            is RainApiResult.NetworkError -> {
                disconnectLocalSimulatorInternal()
                Result.failure(
                    IllegalStateException(
                        "无法连接本地仿真教室 ($normalized)：${profileRes.message}。" +
                            "请确认已在电脑运行 node server.mjs 且执行 adb reverse tcp:8787 tcp:8787",
                    ),
                )
            }
            is RainApiResult.ApiError -> {
                disconnectLocalSimulatorInternal()
                Result.failure(IllegalStateException("仿真服务返回异常：${profileRes.message}"))
            }
            is RainApiResult.Unauthorized -> {
                disconnectLocalSimulatorInternal()
                Result.failure(IllegalStateException("仿真服务认证失败：${profileRes.message}"))
            }
        }
    }

    suspend fun disconnectLocalSimulator(): AccountProfile? = withContext(Dispatchers.IO) {
        disconnectLocalSimulatorInternal()
    }

    private suspend fun disconnectLocalSimulatorInternal(): AccountProfile? {
        lessonSessionManager.detachAll()
        val currentCfg = vault.loadSimulatorConfig()
        saveSimulatorConfig(currentCfg.copy(enabled = false))

        vault.clearCredentials(SIMULATOR_ACCOUNT_ID)
        slideDao.deleteByAccount(SIMULATOR_ACCOUNT_ID)
        deckDao.deleteByAccount(SIMULATOR_ACCOUNT_ID)
        feedDao.deleteByAccount(SIMULATOR_ACCOUNT_ID)
        courseDao.deleteByAccount(SIMULATOR_ACCOUNT_ID)
        accountDao.deleteById(SIMULATOR_ACCOUNT_ID)

        val fallbackReal = accountDao.getAll().firstOrNull { it.accountId != SIMULATOR_ACCOUNT_ID }
        if (fallbackReal != null) {
            vault.setActiveAccountId(fallbackReal.accountId)
            accountDao.activateAccount(fallbackReal.accountId)
        } else {
            vault.setActiveAccountId(null)
        }
        client.onActiveAccountChanged()
        return fallbackReal?.toDomain()
    }

    private fun normalizeSimulatorUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val withSlash = if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        return withSlash.toHttpUrlOrNull()?.toString()
    }

    companion object {
        const val SIMULATOR_ACCOUNT_ID = "simulator:999001"
    }

    /**
     * Verifies captured WebView cookies in isolation, writes them into EncryptedSharedPreferences,
     * and registers & activates the user profile in Room.
     */
    suspend fun verifyAndSaveLogin(capture: WebLoginCapture): Result<AccountProfile> =
        withContext(Dispatchers.IO) {
            when (val res = client.verifyCapturedLogin(capture)) {
                is RainApiResult.Success -> {
                    val (profile, creds) = res.data
                    vault.saveCredentials(creds)
                    vault.setActiveAccountId(profile.accountId)
                    accountDao.upsertAndActivate(AccountEntity.fromDomain(profile))
                    client.onActiveAccountChanged()
                    Result.success(profile)
                }
                is RainApiResult.Unauthorized -> Result.failure(IllegalStateException(res.message))
                is RainApiResult.ApiError -> Result.failure(IllegalStateException(res.message))
                is RainApiResult.NetworkError -> Result.failure(IllegalStateException(res.message))
            }
        }

    suspend fun switchAccount(accountId: String) = withContext(Dispatchers.IO) {
        val target = accountDao.getById(accountId) ?: return@withContext
        vault.setActiveAccountId(target.accountId)
        accountDao.activateAccount(target.accountId)
        client.onActiveAccountChanged()
    }

    suspend fun removeAccount(accountId: String) = withContext(Dispatchers.IO) {
        vault.clearReadingPosition("account:$accountId")
        vault.clearCredentials(accountId)
        slideDao.deleteByAccount(accountId)
        deckDao.deleteByAccount(accountId)
        feedDao.deleteByAccount(accountId)
        courseDao.deleteByAccount(accountId)
        accountDao.deleteById(accountId)

        val remaining = accountDao.getAll()
        val next = remaining.firstOrNull()
        if (next != null) {
            vault.setActiveAccountId(next.accountId)
            accountDao.activateAccount(next.accountId)
        } else {
            vault.setActiveAccountId(null)
        }
        client.onActiveAccountChanged()
    }

    /**
     * Pulls real courses, live on-lesson detection, and home activity feed for [account]
     * from Changjiang Rain Classroom and persists them to Room.
     */
    suspend fun refreshDashboard(account: AccountProfile): DashboardSyncResult =
        withContext(Dispatchers.IO) {
            // Ensure vault active ID is aligned with Room active account
            if (vault.getActiveAccountId() != account.accountId) {
                vault.setActiveAccountId(account.accountId)
                client.onActiveAccountChanged()
            }

            coroutineScope {
                val profileDeferred = async { client.fetchCurrentUserProfile() }
                val coursesDeferred = async { client.fetchCourses() }
                val feedDeferred = async { client.fetchReceivedFeed() }

                val profileRes = profileDeferred.await()
                val coursesRes = coursesDeferred.await()
                val feedRes = feedDeferred.await()

                val unauth = listOf(profileRes, coursesRes, feedRes)
                    .filterIsInstance<RainApiResult.Unauthorized>()
                    .firstOrNull()
                if (unauth != null) {
                    accountDao.updateSessionStatus(
                        accountId = account.accountId,
                        valid = false,
                        verifiedAtMs = System.currentTimeMillis(),
                    )
                    return@coroutineScope DashboardSyncResult.SessionExpired(unauth.message)
                }

                if (profileRes is RainApiResult.Success) {
                    accountDao.upsert(
                        AccountEntity.fromDomain(
                            profileRes.data.copy(
                                isActive = true,
                                sessionValid = true,
                            ),
                        ),
                    )
                }

                val existingCourses = courseDao.getByAccount(account.accountId).associateBy { it.classroomId }
                val rawCourses = when (coursesRes) {
                    is RainApiResult.Success -> coursesRes.data
                    else -> existingCourses.values.map { it.toDomain() }
                }

                // Enrich courses missing teacher / avatar / className via /v2/api/web/classrooms/{cid}?role=5
                val coursesNeedingDetail = rawCourses
                    .filter {
                        it.teacher == "授课教师" ||
                            it.skuId.isBlank() ||
                            (it.teacherAvatarUrl.isBlank() && existingCourses[it.classroomId.ifBlank { it.id }]?.teacherAvatarUrl.isNullOrBlank())
                    }
                    .take(20)
                val detailMap = LinkedHashMap<String, com.rainclass.pro.core.network.parser.ClassroomDetailDto>()
                coursesNeedingDetail.chunked(5).forEach { batch ->
                    val results = batch.map { course ->
                        async {
                            val cid = course.classroomId.ifBlank { course.id }
                            val res = runCatching { client.fetchClassroomDetail(cid) }.getOrNull()
                            if (res is RainApiResult.Success) cid to res.data else null
                        }
                    }.awaitAll().filterNotNull()
                    results.forEach { (cid, dto) -> detailMap[cid] = dto }
                }

                val enrichedCourses = rawCourses.map { course ->
                    val cid = course.classroomId.ifBlank { course.id }
                    val detail = detailMap[cid]
                    val cached = existingCourses[cid]
                    val cachedDeckCount = cached?.deckCount ?: course.deckCount
                    val resolvedTeacherAvatar = course.teacherAvatarUrl
                        .ifBlank { detail?.teacherAvatarUrl.orEmpty() }
                        .ifBlank { cached?.teacherAvatarUrl.orEmpty() }
                    val resolvedClassName = course.className
                        .ifBlank { detail?.className.orEmpty() }
                        .ifBlank { cached?.className.orEmpty() }
                    val resolvedTerm = course.termName
                        .ifBlank { detail?.termName.orEmpty() }
                        .ifBlank { cached?.termName.orEmpty() }
                    course.copy(
                        teacher = detail?.teacherName?.takeIf { it.isNotBlank() } ?: course.teacher,
                        teacherAvatarUrl = resolvedTeacherAvatar,
                        className = resolvedClassName,
                        skuId = detail?.skuId?.takeIf { it.isNotBlank() } ?: course.skuId,
                        termName = resolvedTerm,
                        latestNote = resolvedClassName.ifBlank { resolvedTerm },
                        deckCount = maxOf(course.deckCount, cachedDeckCount),
                    )
                }

                // Detect currently live classes & attach real-time checkin + WebSocket streams (0.3.0)
                val liveRes = client.fetchOnLessonSessions(enrichedCourses)
                val liveSessions = when (liveRes) {
                    is RainApiResult.Success -> liveRes.data
                    else -> emptyList()
                }
                lessonSessionManager.syncDetectedLiveSessions(
                    detected = liveSessions,
                    userId = account.userId,
                )
                val syncedLiveSessions = lessonSessionManager.sessions.value.ifEmpty { liveSessions }
                val liveCourseIds = syncedLiveSessions.map { it.classroomId.ifBlank { it.courseId } }.toSet()

                val finalCourses = enrichedCourses.map { course ->
                    val cid = course.classroomId.ifBlank { course.id }
                    val isLive = cid in liveCourseIds
                    course.copy(
                        isLiveNow = isLive,
                        statusBadge = if (isLive) "上课中" else course.statusBadge,
                        latestNote = if (isLive) {
                            "检测到正在实时授课 · 点击查看课堂状态"
                        } else {
                            course.latestNote
                        },
                    )
                }

                val primaryFeedItems = when (feedRes) {
                    is RainApiResult.Success -> feedRes.data
                    else -> emptyList()
                }

                // Always merge recent course learn logs when received-feed is small (e.g. server-capped at 10)
                // or lacks rich multi-type classification, preferring logs/learn entries with exact numeric `type`.
                val aggregatedDecksByCourse = LinkedHashMap<String, List<CoursewareDeck>>()
                val needLogEnrichment = finalCourses.isNotEmpty() && (
                    primaryFeedItems.size <= 15 ||
                        primaryFeedItems.map { it.kind }.distinct().size <= 1
                    )
                val logFeedItems = mutableListOf<FeedItem>()
                if (needLogEnrichment) {
                    finalCourses.take(20).chunked(5).forEach { batch ->
                        val bundles = batch.map { course ->
                            async {
                                val res = runCatching {
                                    client.fetchCourseRecentActivityBundle(course, page = 0, limit = 15)
                                }.getOrNull()
                                if (res is RainApiResult.Success) course to res.data else null
                            }
                        }.awaitAll().filterNotNull()

                        bundles.forEach { (course, bundle) ->
                            logFeedItems += bundle.feedItems
                            if (bundle.decks.isNotEmpty()) {
                                val cid = course.classroomId.ifBlank { course.id }
                                aggregatedDecksByCourse[cid] = bundle.decks
                            }
                        }
                    }
                }

                val feedItems = mergeFeedItems(
                    preferredLogs = logFeedItems,
                    receivedFeed = primaryFeedItems,
                    maxCount = 80,
                )

                // Persist aggregated decks & refresh course deck counts as a free bonus
                val coursesWithSyncedCounts = if (aggregatedDecksByCourse.isNotEmpty()) {
                    aggregatedDecksByCourse.forEach { (cid, remoteDecks) ->
                        val existingDecks = deckDao.getByCourse(account.accountId, cid).associateBy { it.deckId }
                        val mergedDecks = remoteDecks.map { remote ->
                            val cached = existingDecks[remote.id]
                            if (cached != null) {
                                remote.copy(
                                    pageCount = if (remote.pageCount > 0) remote.pageCount else cached.pageCount,
                                    problemCount = maxOf(remote.problemCount, cached.problemCount),
                                    isExportedPdf = cached.isExportedPdf,
                                    dedupSavedPages = cached.dedupSavedPages,
                                    coverUrl = remote.coverUrl ?: cached.coverUrl,
                                    badge = if (cached.isExportedPdf) "已下载 PDF" else remote.badge,
                                    exportedPdfUri = cached.exportedPdfUri,
                                    exportedFileName = cached.exportedFileName,
                                    exportedFileSizeBytes = cached.exportedFileSizeBytes,
                                    exportedAtMs = cached.exportedAtMs,
                                )
                            } else {
                                remote
                            }
                        }
                        deckDao.upsertAll(mergedDecks.map { CoursewareDeckEntity.fromDomain(account.accountId, it) })
                    }
                    finalCourses.map { course ->
                        val cid = course.classroomId.ifBlank { course.id }
                        val discoveredCount = aggregatedDecksByCourse[cid]?.size ?: 0
                        if (discoveredCount > course.deckCount) {
                            course.copy(deckCount = discoveredCount)
                        } else {
                            course
                        }
                    }
                } else {
                    finalCourses
                }

                if (coursesRes is RainApiResult.Success) {
                    val now = System.currentTimeMillis()
                    courseDao.replaceForAccount(
                        accountId = account.accountId,
                        courses = coursesWithSyncedCounts.mapIndexed { idx, c ->
                            CourseEntity.fromDomain(account.accountId, c, idx, now)
                        },
                    )
                }

                if (feedItems.isNotEmpty() || feedRes is RainApiResult.Success) {
                    feedDao.replaceForAccount(
                        accountId = account.accountId,
                        items = feedItems.mapIndexed { idx, item ->
                            FeedItemEntity.fromDomain(account.accountId, item, idx)
                        },
                    )
                }

                if (coursesRes !is RainApiResult.Success && feedItems.isEmpty()) {
                    val errMsg = (coursesRes as? RainApiResult.NetworkError)?.message
                        ?: (coursesRes as? RainApiResult.ApiError)?.message
                        ?: (feedRes as? RainApiResult.NetworkError)?.message
                        ?: "刷新失败，请检查网络连接"
                    return@coroutineScope DashboardSyncResult.Error(errMsg)
                }

                accountDao.updateSessionStatus(
                    accountId = account.accountId,
                    valid = true,
                    verifiedAtMs = System.currentTimeMillis(),
                )

                DashboardSyncResult.Success(
                    liveSessions = syncedLiveSessions,
                    courseCount = coursesWithSyncedCounts.size,
                    feedCount = feedItems.size,
                )
            }
        }

    /**
     * Loads an older page of course activities (`page = nextPage`) across saved courses and merges
     * them into the Room feed cache so users can browse well beyond the initial page.
     */
    suspend fun loadMoreFeedHistory(
        account: AccountProfile,
        nextPage: Int,
    ): Result<Int> = withContext(Dispatchers.IO) {
        val courses = courseDao.getByAccount(account.accountId).map { it.toDomain() }
        if (courses.isEmpty()) return@withContext Result.success(0)

        val existing = feedDao.getByAccount(account.accountId).map { it.toDomain() }
        val newlyFetched = mutableListOf<FeedItem>()

        coroutineScope {
            courses.take(20).chunked(5).forEach { batch ->
                val bundles = batch.map { course ->
                    async {
                        val res = runCatching {
                            client.fetchCourseRecentActivityBundle(course, page = nextPage, limit = 20)
                        }.getOrNull()
                        if (res is RainApiResult.Success) res.data else null
                    }
                }.awaitAll().filterNotNull()
                bundles.forEach { newlyFetched += it.feedItems }
            }
        }

        val merged = mergeFeedItems(
            preferredLogs = existing + newlyFetched,
            receivedFeed = emptyList(),
            maxCount = 240,
        )
        val addedCount = (merged.size - existing.size).coerceAtLeast(0)
        if (addedCount > 0) {
            feedDao.replaceForAccount(
                accountId = account.accountId,
                items = merged.mapIndexed { idx, item ->
                    FeedItemEntity.fromDomain(account.accountId, item, idx)
                },
            )
        }
        Result.success(addedCount)
    }

    private fun mergeFeedItems(
        preferredLogs: List<FeedItem>,
        receivedFeed: List<FeedItem>,
        maxCount: Int,
    ): List<FeedItem> {
        val byKey = LinkedHashMap<String, FeedItem>()
        fun dedupKey(item: FeedItem): String = when {
            item.courseId.isNotBlank() && item.actionId.isNotBlank() ->
                "${item.courseId}|act:${item.actionId}"
            else ->
                "${item.courseId.ifBlank { item.courseName }}|${item.title.trim()}|${item.createdAtMs / 60_000L}"
        }
        // Insert logs/learn items first so their verified numeric `type` classification wins on duplicates
        preferredLogs.forEach { item ->
            val key = dedupKey(item)
            if (key !in byKey) byKey[key] = item
        }
        receivedFeed.forEach { item ->
            val key = dedupKey(item)
            if (key !in byKey) byKey[key] = item
        }
        return byKey.values
            .sortedByDescending { it.createdAtMs }
            .take(maxCount)
    }

    /**
     * Pulls `type=2` (class-uploaded courseware) and `type=14` (historical lessons) for [course]
     * from `/v2/api/web/logs/learn/{cid}` and caches them into Room.
     */
    suspend fun refreshCourseDecks(
        accountId: String,
        course: Course,
    ): Result<List<CoursewareDeck>> = withContext(Dispatchers.IO) {
        try {
            val classroomId = course.classroomId.ifBlank { course.id }
            when (val res = client.fetchCourseDecks(course)) {
                is RainApiResult.Success -> {
                    val existing = deckDao.getByCourse(accountId, classroomId).associateBy { it.deckId }
                    val merged = res.data.distinctBy { it.id }.map { remote ->
                        val cached = existing[remote.id]
                        if (cached != null) {
                            remote.copy(
                                pageCount = if (remote.pageCount > 0) remote.pageCount else cached.pageCount,
                                problemCount = maxOf(remote.problemCount, cached.problemCount),
                                isExportedPdf = cached.isExportedPdf,
                                dedupSavedPages = cached.dedupSavedPages,
                                coverUrl = remote.coverUrl ?: cached.coverUrl,
                                badge = if (cached.isExportedPdf) "已下载 PDF" else remote.badge,
                                exportedPdfUri = cached.exportedPdfUri,
                                exportedFileName = cached.exportedFileName,
                                exportedFileSizeBytes = cached.exportedFileSizeBytes,
                                exportedAtMs = cached.exportedAtMs,
                            )
                        } else {
                            remote
                        }
                    }
                    deckDao.upsertAll(merged.map { CoursewareDeckEntity.fromDomain(accountId, it) })
                    courseDao.updateDeckCount(accountId, classroomId, merged.size)
                    Result.success(merged)
                }
                is RainApiResult.Unauthorized -> {
                    runCatching {
                        accountDao.updateSessionStatus(accountId, valid = false, verifiedAtMs = System.currentTimeMillis())
                    }
                    Result.failure(CoursewareSessionExpiredException(res.message))
                }
                is RainApiResult.ApiError -> Result.failure(IllegalStateException(res.message))
                is RainApiResult.NetworkError -> Result.failure(IllegalStateException(res.message))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("同步课程课件失败：${t.message ?: "请稍后重试"}", t))
        }
    }

    /**
     * Loads high-res slide pages for ANY courseware source (`LIVE_CACHE`, `CLASS_CARD` type=2,
     * and `HISTORY_ARCHIVE` type=14):
     * - Tier 1: Room local slide cache (plus matching `LIVE_CACHE` reuse for attended historical classes)
     * - Tier 2: Direct pure-Kotlin Changjiang REST APIs (`cards/detlist` for type=2; `lesson-summary/student`
     *   -> `presentation` -> `lessonafter` for type=14)
     * - Tier 3 (type=14 fallback): Silent offscreen headless collector (never displays a webpage)
     */
    suspend fun loadDeckSlides(
        accountId: String,
        deck: CoursewareDeck,
        forceRefresh: Boolean = false,
        onStatusMessage: (String) -> Unit = {},
    ): Result<List<SlideItem>> = withContext(Dispatchers.IO) {
        try {
            if (!forceRefresh) {
                val cached = ChangjiangResponseParser.normalizeUniqueSlides(
                    deck.id,
                    slideDao.getByDeck(accountId, deck.id).map { it.toDomain() },
                )
                if (cached.isNotEmpty()) {
                    return@withContext Result.success(cached)
                }
            }

            when (deck.source) {
                DeckSource.LIVE_CACHE -> {
                    val cached = ChangjiangResponseParser.normalizeUniqueSlides(
                        deck.id,
                        slideDao.getByDeck(accountId, deck.id).map { it.toDomain() },
                    )
                    if (cached.isNotEmpty()) {
                        return@withContext Result.success(cached)
                    }
                    // Try direct presentation fetch fallback if presentationId is known
                    val pid = deck.remoteCardId.takeIf { it.isNotBlank() }
                    if (pid != null) {
                        when (
                            val fetchRes = client.fetchLessonPresentation(
                                presentationId = pid,
                                lessonId = deck.id,
                                classroomId = deck.classroomId.ifBlank { deck.courseId },
                                courseName = deck.courseName,
                            )
                        ) {
                            is RainApiResult.Success -> {
                                val normalized = ChangjiangResponseParser.normalizeUniqueSlides(deck.id, fetchRes.data.slides)
                                if (normalized.isNotEmpty()) {
                                    persistDeckSlides(accountId, deck.id, normalized)
                                    return@withContext Result.success(normalized)
                                }
                            }
                            is RainApiResult.Unauthorized -> {
                                runCatching {
                                    accountDao.updateSessionStatus(accountId, valid = false, verifiedAtMs = System.currentTimeMillis())
                                }
                                return@withContext Result.failure(CoursewareSessionExpiredException(fetchRes.message))
                            }
                            else -> Unit
                        }
                    }
                    Result.failure(IllegalStateException("该实时课堂缓存尚未同步幻灯片，请重新进入课堂拉取"))
                }

                DeckSource.CLASS_CARD -> {
                    onStatusMessage("正在拉取班级上传原画质课件…")
                    when (val res = client.fetchClassCardSlides(deck)) {
                        is RainApiResult.Success -> {
                            val slides = ChangjiangResponseParser.normalizeUniqueSlides(deck.id, res.data)
                            if (slides.isEmpty()) {
                                Result.failure(IllegalStateException("未在该课件中解析到可浏览的幻灯片页面"))
                            } else {
                                persistDeckSlides(accountId, deck.id, slides)
                                Result.success(slides)
                            }
                        }
                        is RainApiResult.Unauthorized -> {
                            runCatching {
                                accountDao.updateSessionStatus(accountId, valid = false, verifiedAtMs = System.currentTimeMillis())
                            }
                            Result.failure(CoursewareSessionExpiredException(res.message))
                        }
                        is RainApiResult.ApiError -> Result.failure(IllegalStateException(res.message))
                        is RainApiResult.NetworkError -> Result.failure(IllegalStateException(res.message))
                    }
                }

                DeckSource.HISTORY_ARCHIVE -> {
                    // Tier 1b: Reuse local LIVE_CACHE slides if this historical lesson was already attended live
                    if (!forceRefresh) {
                        val reused = findMatchingLiveCacheSlides(accountId, deck)
                        if (reused.isNotEmpty()) {
                            val reindexed = ChangjiangResponseParser.reindexSlides(deck.id, reused)
                            persistDeckSlides(accountId, deck.id, reindexed)
                            return@withContext Result.success(reindexed)
                        }
                    }

                    // Tier 2: Direct Changjiang v3/v2 historical lesson REST API (zero WebView)
                    onStatusMessage("正在通过直连接口采集历史课堂课件…")
                    var directNetworkError: String? = null
                    when (val directRes = client.fetchHistoryLessonSlides(deck)) {
                        is RainApiResult.Unauthorized -> {
                            runCatching {
                                accountDao.updateSessionStatus(accountId, valid = false, verifiedAtMs = System.currentTimeMillis())
                            }
                            return@withContext Result.failure(CoursewareSessionExpiredException(directRes.message))
                        }
                        is RainApiResult.Success -> {
                            val normalized = ChangjiangResponseParser.normalizeUniqueSlides(deck.id, directRes.data)
                            if (normalized.isNotEmpty()) {
                                persistDeckSlides(accountId, deck.id, normalized)
                                return@withContext Result.success(normalized)
                            }
                        }
                        is RainApiResult.NetworkError -> directNetworkError = directRes.message
                        is RainApiResult.ApiError -> directNetworkError = directRes.message
                    }

                    // Tier 3: Silent invisible offscreen headless collector (never pops up raw webpage)
                    onStatusMessage("直连未返回页图，后台静默无头采集中…")
                    val headlessSlides = ChangjiangResponseParser.normalizeUniqueSlides(
                        deck.id,
                        headlessHistoryCollector.collectSlides(
                            accountId = accountId,
                            deck = deck,
                        ),
                    )
                    if (headlessSlides.isNotEmpty()) {
                        persistDeckSlides(accountId, deck.id, headlessSlides)
                        return@withContext Result.success(headlessSlides)
                    }

                    Result.failure(
                        IllegalStateException(
                            directNetworkError
                                ?: "未能从该历史课堂提取到幻灯片（可能本节课未播放 PPT 或校园端限制回放），可稍后重试",
                        ),
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("加载课件失败：${t.message ?: "请检查网络后重试"}", t))
        }
    }

    /**
     * Runs the native zero-margin Android `PdfDocument` exporter for [deck] (supports both real
     * accounts and Offline Demo decks), persisting export metadata & URI into Room for live accounts.
     */
    suspend fun exportDeckToPdf(
        accountId: String?,
        deck: CoursewareDeck,
        preloadedSlides: List<SlideItem>? = null,
        enableDedup: Boolean = loadPdfDedupEnabled(),
        onStatusMessage: (String) -> Unit = {},
        onProgress: (PdfExportProgress) -> Unit = {},
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        val slides = if (!preloadedSlides.isNullOrEmpty()) {
            preloadedSlides
        } else if (!accountId.isNullOrBlank()) {
            val loaded = loadDeckSlides(
                accountId = accountId,
                deck = deck,
                forceRefresh = false,
                onStatusMessage = onStatusMessage,
            )
            loaded.getOrElse { err -> return@withContext Result.failure(err) }
        } else {
            return@withContext Result.failure(IllegalStateException("缺少可导出的幻灯片页面"))
        }

        val exportResult = runCatching {
            nativePdfExporter.exportDeck(
                deck = deck,
                slides = slides,
                enableDedup = enableDedup,
                onProgress = onProgress,
            )
        }

        exportResult.onSuccess { res ->
            if (!accountId.isNullOrBlank()) {
                deckDao.markPdfExported(
                    accountId = accountId,
                    deckId = deck.id,
                    dedupSavedPages = res.skippedDuplicates,
                    badge = "已下载 PDF",
                    exportedPdfUri = res.uriString,
                    exportedFileName = res.fileName,
                    exportedFileSizeBytes = res.fileSizeBytes,
                    exportedAtMs = System.currentTimeMillis(),
                )
            }
        }

        exportResult
    }

    /**
     * Checks whether a local exported PDF URI still exists and is readable (not deleted or trashed
     * via system File Manager).
     */
    fun isPdfUriReadable(uriString: String): Boolean =
        PdfShareHelper.isUriReadable(appContext, uriString)

    /**
     * Reconciles all decks marked as `isExportedPdf = true` in Room against the Android filesystem /
     * MediaStore. Any PDF deleted externally by the user is automatically reverted to un-downloaded.
     */
    suspend fun reconcileExportedPdfs(accountId: String): Int = withContext(Dispatchers.IO) {
        val exported = deckDao.getExportedDecks(accountId)
        var clearedCount = 0
        for (entity in exported) {
            val uri = entity.exportedPdfUri.trim()
            val stillExists = uri.isNotBlank() && PdfShareHelper.isUriReadable(appContext, uri)
            if (!stillExists) {
                val restoredSource = DeckSource.entries.firstOrNull { it.name == entity.source }
                    ?: DeckSource.CLASS_CARD
                deckDao.clearPdfExported(
                    accountId = accountId,
                    deckId = entity.deckId,
                    restoredBadge = restoredSource.label,
                )
                clearedCount++
            }
        }
        clearedCount
    }

    suspend fun loadStackedPreviewThumbnails(
        accountId: String,
        deckIds: List<String>,
    ): Map<String, Map<Int, String>> = withContext(Dispatchers.IO) {
        if (deckIds.isEmpty()) return@withContext emptyMap()
        val out = LinkedHashMap<String, MutableMap<Int, String>>()
        // Chunk IN (:deckIds) queries below SQLite's 999-parameter bind limit
        deckIds.distinct().chunked(500).forEach { chunk ->
            val rows = slideDao.getStackedPreviewSlides(accountId, chunk)
            rows.forEach { entity ->
                val url = entity.imageUrl?.trim().orEmpty()
                if (url.isNotEmpty()) {
                    out.getOrPut(entity.deckId) { LinkedHashMap() }[entity.pageIndex] = url
                }
            }
        }
        out
    }

    /**
     * Lightweight on-demand slide thumbnail URL sampler for a visible Courseware Detail row.
     * Queries only slide metadata JSON (never downloads full PPT/PDF files) and skips 0-page decks.
     */
    suspend fun sampleDeckPreviewThumbnails(
        accountId: String,
        deck: CoursewareDeck,
    ): Map<Int, String> = withContext(Dispatchers.IO) {
        if (deck.pageCount <= 0) return@withContext emptyMap()
        val cached = slideDao.getStackedPreviewSlides(accountId, listOf(deck.id))
            .mapNotNull { entity -> entity.imageUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { entity.pageIndex to it } }
            .toMap()
        val expectedPages = when {
            deck.pageCount <= 10 -> listOf(1)
            deck.pageCount <= 20 -> listOf(1, 11)
            else -> listOf(1, 11, 21)
        }
        if (expectedPages.all { it in cached }) {
            return@withContext cached
        }
        if (deck.source == DeckSource.CLASS_CARD) {
            when (val res = client.fetchClassCardSlides(deck)) {
                is RainApiResult.Success -> {
                    val normalized = ChangjiangResponseParser.normalizeUniqueSlides(deck.id, res.data)
                    if (normalized.isNotEmpty()) {
                        persistDeckSlides(accountId, deck.id, normalized)
                        return@withContext normalized
                            .filter { it.pageIndex in setOf(1, 11, 21) && !it.imageUrl.isNullOrBlank() }
                            .associate { it.pageIndex to it.imageUrl!!.trim() }
                    }
                }
                else -> Unit
            }
        }
        cached
    }

    /**
     * Proactively prefetches Page-1 cover URLs & exact page counts for `CLASS_CARD` (`type=2`)
     * decks missing `coverUrl` so the Courseware download list displays real PPT cover previews
     * with accurate stacked-card depth immediately.
     */
    suspend fun hydrateMissingDeckCovers(
        accountId: String,
        decks: List<CoursewareDeck>,
        maxToFetch: Int = 10,
    ) = withContext(Dispatchers.IO) {
        val candidates = decks
            .filter { it.coverUrl.isNullOrBlank() && (it.source == DeckSource.CLASS_CARD || it.source == DeckSource.LIVE_CACHE) }
            .take(maxToFetch)
        if (candidates.isEmpty()) return@withContext

        coroutineScope {
            candidates.chunked(3).forEach { batch ->
                batch.map { deck ->
                    async {
                        runCatching {
                            val cachedSlides = slideDao.getByDeck(accountId, deck.id).map { it.toDomain() }
                            if (cachedSlides.isNotEmpty()) {
                                deckDao.updateDeckMetrics(
                                    accountId = accountId,
                                    deckId = deck.id,
                                    pageCount = cachedSlides.size,
                                    problemCount = cachedSlides.count { it.hasProblem },
                                    coverUrl = cachedSlides.firstOrNull()?.imageUrl,
                                )
                            } else if (deck.source == DeckSource.CLASS_CARD) {
                                when (val res = client.fetchClassCardSlides(deck)) {
                                    is RainApiResult.Success -> {
                                        if (res.data.isNotEmpty()) {
                                            persistDeckSlides(accountId, deck.id, res.data)
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun persistDeckSlides(
        accountId: String,
        deckId: String,
        slides: List<SlideItem>,
    ) {
        val normalized = ChangjiangResponseParser.normalizeUniqueSlides(deckId, slides)
        slideDao.replaceForDeck(
            accountId = accountId,
            deckId = deckId,
            slides = normalized.map { DeckSlideEntity.fromDomain(accountId, deckId, it) },
        )
        deckDao.updateDeckMetrics(
            accountId = accountId,
            deckId = deckId,
            pageCount = normalized.size,
            problemCount = normalized.count { it.hasProblem },
            coverUrl = normalized.firstOrNull()?.imageUrl,
        )
    }

    private suspend fun findMatchingLiveCacheSlides(
        accountId: String,
        historyDeck: CoursewareDeck,
    ): List<SlideItem> {
        val cid = historyDeck.classroomId.ifBlank { historyDeck.courseId }
        val courseDecks = deckDao.getByCourse(accountId, cid)
        val liveDecks = courseDecks.filter { it.source == DeckSource.LIVE_CACHE.name }
        if (liveDecks.isEmpty()) return emptyList()

        val targetRemoteId = historyDeck.remoteCardId.trim()
        val matchedLive = liveDecks.firstOrNull { live ->
            (targetRemoteId.isNotEmpty() && live.remoteCardId == targetRemoteId) ||
                (live.title.isNotBlank() && live.title == historyDeck.title) ||
                (live.dateLabel.isNotBlank() && live.dateLabel == historyDeck.dateLabel)
        } ?: return emptyList()

        return slideDao.getByDeck(accountId, matchedLive.deckId).map { it.toDomain() }
    }
}

/**
 * Distinct failure marker raised when Rain Classroom returns HTTP 401/403 or session-redirect,
 * enabling courseware screens to present an explicit Re-Login CTA alongside Retry.
 */
class CoursewareSessionExpiredException(message: String) : IllegalStateException(message)

/**
 * Deduplicates AI prompt attachments by canonical attachment identity (local URI, slide image URL,
 * deck + page coordinate, or fallback ID) while preserving selection order.
 */
internal fun deduplicateAiAttachments(attachments: List<AiAttachment>): List<AiAttachment> {
    if (attachments.size <= 1) return attachments
    val seen = LinkedHashSet<String>()
    val result = ArrayList<AiAttachment>(attachments.size)
    for (att in attachments) {
        val identity = aiAttachmentIdentityKey(att)
        if (seen.add(identity)) {
            result += att
        }
    }
    return result
}

internal fun aiAttachmentIdentityKey(att: AiAttachment): String {
    val local = att.localUri?.trim().orEmpty()
    val url = att.sourceUrl?.trim().orEmpty()
    val page = att.slidePageIndex
    return when {
        local.isNotEmpty() -> "local:$local"
        url.isNotEmpty() -> "url:$url"
        page != null -> "slide:${att.deckTitle.orEmpty().trim()}:$page"
        else -> "id:${att.id.trim()}"
    }
}
