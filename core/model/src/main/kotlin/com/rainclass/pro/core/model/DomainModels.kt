package com.rainclass.pro.core.model

enum class RainHost(val displayName: String, val host: String) {
    CHANGJIANG("长江雨课堂", "changjiang.yuketang.cn"),
    PRO("荷塘雨课堂", "pro.yuketang.cn"),
    STANDARD("标准雨课堂", "www.yuketang.cn");

    val baseUrl: String
        get() = "https://$host/"

    val loginUrl: String
        get() = "https://$host/v2/web/index"

    companion object {
        fun fromHost(raw: String?): RainHost =
            entries.firstOrNull { it.host.equals(raw?.trim(), ignoreCase = true) } ?: CHANGJIANG
    }
}

enum class DataSourceMode(val label: String) {
    LIVE_ACCOUNT("真实账号"),
    OFFLINE_DEMO("离线演示"),
}

enum class ConnectionState(val label: String) {
    CONNECTED("WS 在线"),
    AUTHENTICATED("已连接"),
    SYNCING("同步中"),
    RECONNECTING("重连中"),
    SESSION_EXPIRED("登录已过期"),
    OFFLINE("离线演示"),
}

/**
 * Canonical question types matching Rain Classroom's Answer Engine V2 semantics
 * (decoupled from legacy numeric 1..5 codes).
 */
enum class QuestionType(val label: String, val classroomCode: Int) {
    SINGLE("单选题", 1),
    MULTIPLE("多选题", 2),
    VOTE("投票题", 3),
    FILL("填空题", 4),
    SUBJECTIVE("主观题", 5),
    JUDGE("判断题", 1);

    companion object {
        private val judgeTokens = setOf("true", "false", "t", "f", "对", "错", "正确", "错误", "√", "×", "是", "否")

        fun fromRainClassroom(
            rawType: Int?,
            rawTypeName: String? = null,
            options: List<ProblemOption> = emptyList(),
        ): QuestionType {
            val lower = rawTypeName?.trim()?.lowercase().orEmpty()
            when {
                lower.contains("judge") || lower.contains("判断") -> return JUDGE
                lower.contains("multiplechoicema") || lower.contains("multi") || lower.contains("多选") -> return MULTIPLE
                lower.contains("fill") || lower.contains("blank") || lower.contains("填空") -> return FILL
                lower.contains("short") || lower.contains("subjective") || lower.contains("主观") || lower.contains("简答") -> return SUBJECTIVE
                lower.contains("poll") || lower.contains("vote") || lower.contains("投票") -> return VOTE
            }
            return when (rawType) {
                2 -> MULTIPLE
                3 -> {
                    if (looksLikeJudge(options)) JUDGE else VOTE
                }
                4 -> FILL
                5 -> SUBJECTIVE
                6 -> JUDGE
                1 -> if (looksLikeJudge(options)) JUDGE else SINGLE
                else -> if (looksLikeJudge(options)) JUDGE else SINGLE
            }
        }

        private fun looksLikeJudge(options: List<ProblemOption>): Boolean {
            if (options.size != 2) return false
            val texts = options.map { it.text.trim().lowercase() }
            val keys = options.map { it.key.trim().lowercase() }
            return texts.all { it in judgeTokens } || keys.all { it == "true" || it == "false" }
        }
    }
}

enum class SlideSourceMode(val label: String) {
    TEACHER("老师当前页"),
    SELECTED("课件选中页"),
}

enum class AiWorkspaceMode(val label: String) {
    SOLVE("快速解题"),
    CHAT("PPT 追问"),
}

enum class DeckSource(val label: String) {
    LIVE_CACHE("课堂实录"),
    CLASS_CARD("班级上传"),
    HISTORY_ARCHIVE("历史归档"),
}

enum class FeedKind(val label: String) {
    LIVE_START("课堂"),
    COURSEWARE("课件"),
    PAPER("试卷"),
    EXAM("考试"),
    ASSIGNMENT("作业"),
    ANNOUNCEMENT("公告"),
    LIVE_QUIZ("随堂测验"),
    CHECKIN("签到"),
}

data class Course(
    val id: String,
    val name: String,
    val teacher: String,
    val deckCount: Int,
    val accentHex: Long,
    val statusBadge: String,
    val isLiveNow: Boolean = false,
    val skuId: String = "",
    val latestNote: String = "",
    val classroomId: String = id,
    val coverUrl: String? = null,
    val termName: String = "",
    val teacherAvatarUrl: String = "",
    val className: String = "",
)

data class FeedItem(
    val id: String,
    val courseName: String,
    val title: String,
    val subtitle: String,
    val timeAgo: String,
    val isUrgent: Boolean = false,
    val courseId: String = "",
    val kind: FeedKind = FeedKind.COURSEWARE,
    val createdAtMs: Long = 0L,
    val actionId: String = "",
)

data class ProblemOption(
    val key: String,
    val text: String,
)

data class ClassroomProblem(
    val problemId: String,
    val slideIndex: Int,
    val type: QuestionType,
    val score: Double,
    val body: String,
    val options: List<ProblemOption>,
    val unlockedAtMs: Long,
    val limitSeconds: Int,
    val submittedAnswer: List<String> = emptyList(),
    val aiSuggestedAnswer: List<String> = emptyList(),
    val aiConfidence: Float? = null,
    val aiShortReason: String = "",
    val blankCount: Int = 1,
    val isAnonymous: Boolean = false,
    val isClosed: Boolean = false,
    val presentationId: String = "",
    val submittedAtMs: Long? = null,
    val submittedViaRetry: Boolean = false,
    val maxSelections: Int? = null,
    val rawProblemType: Int = type.classroomCode,
) {
    val isSubmitted: Boolean
        get() = submittedAnswer.isNotEmpty() || submittedAtMs != null

    val formattedSubmittedSummary: String
        get() = submittedAnswer.filter { it.isNotBlank() }.joinToString("、")
}

enum class SlideVisualKind {
    CONCEPT_FLOW,
    COMPLEXITY_TABLE,
    GRAPH_QUIZ,
    NEGATIVE_CYCLE,
    CODE_PSEUDO,
    SUMMARY_BARS,
}

data class SlideItem(
    val id: String,
    val pageIndex: Int,
    val title: String,
    val subtitle: String,
    val bulletPoints: List<String> = emptyList(),
    val accentHex: Long = 0xFF2555D4,
    val visualKind: SlideVisualKind = SlideVisualKind.CONCEPT_FLOW,
    val hasProblem: Boolean = false,
    val problemId: String? = null,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val width: Int = 1920,
    val height: Int = 1080,
)

data class LiveClassSession(
    val sessionId: String,
    val courseId: String,
    val courseName: String,
    val teacher: String,
    val accentHex: Long,
    val slides: List<SlideItem>,
    val totalSlideCount: Int,
    val teacherSlidePage: Int,
    val currentSlidePage: Int = teacherSlidePage,
    val followTeacher: Boolean = true,
    val hasActiveProblem: Boolean = false,
    val activeProblem: ClassroomProblem? = null,
    val remainingSeconds: Int = 0,
    val selectedOption: String = "",
    val submittedOption: String? = null,
    val lessonId: String = "",
    val classroomId: String = courseId,
    val startTimeMs: Long = 0L,
    val presentationId: String = "",
    val presentationTitle: String = "",
    val lessonToken: String = "",
    val lessonAuthToken: String = "",
    val wsConnected: Boolean = false,
    val wsStatusText: String = "",
    val isCheckedIn: Boolean = false,
    val problems: List<ClassroomProblem> = emptyList(),
    val selectedOptions: Set<String> = emptySet(),
    val fillBlankInputs: List<String> = emptyList(),
    val subjectiveInput: String = "",
    val isSubmittingAnswer: Boolean = false,
    val lastSubmitMessage: String? = null,
    val lastSubmitFailed: Boolean = false,
    val pendingUnlockCount: Int = 0,
) {
    val currentSlide: SlideItem
        get() = slides.firstOrNull { it.pageIndex == currentSlidePage }
            ?: slides.firstOrNull { it.pageIndex == teacherSlidePage }
            ?: slides.firstOrNull()
            ?: SlideItem(
                id = "fallback_$sessionId",
                pageIndex = 1,
                title = courseName,
                subtitle = "正在同步课堂课件…",
                accentHex = accentHex,
            )

    val teacherSlide: SlideItem
        get() = slides.firstOrNull { it.pageIndex == teacherSlidePage }
            ?: slides.firstOrNull()
            ?: SlideItem(
                id = "fallback_t_$sessionId",
                pageIndex = 1,
                title = courseName,
                subtitle = "正在同步课堂课件…",
                accentHex = accentHex,
            )

    val hasUnansweredActiveProblem: Boolean
        get() = hasActiveProblem &&
            activeProblem != null &&
            !activeProblem.isClosed &&
            submittedOption == null &&
            !activeProblem.isSubmitted

    /**
     * Canonical protocol-level draft answer values for reliable comparison across all 6 question types
     * (prevents UI display text like "正确" or "已填 2/2 空" from failing to match submitted values).
     */
    fun canonicalDraftAnswers(problem: ClassroomProblem? = activeProblem): List<String> {
        val p = problem ?: return emptyList()
        return when (p.type) {
            QuestionType.SINGLE -> {
                val key = selectedOption.trim().ifBlank { selectedOptions.firstOrNull()?.trim().orEmpty() }
                listOfNotNull(key.takeIf { it.isNotEmpty() })
            }
            QuestionType.JUDGE -> {
                val key = selectedOption.trim().ifBlank { selectedOptions.firstOrNull()?.trim().orEmpty() }
                listOfNotNull(key.takeIf { it.isNotEmpty() }?.let(::normalizeJudgeToken))
            }
            QuestionType.MULTIPLE, QuestionType.VOTE -> {
                val keys = selectedOptions.ifEmpty {
                    setOfNotNull(selectedOption.trim().takeIf { it.isNotEmpty() })
                }
                keys.map { it.trim() }.filter { it.isNotEmpty() }.sorted()
            }
            QuestionType.FILL -> {
                val count = maxOf(p.blankCount.coerceAtLeast(1), fillBlankInputs.size)
                val normalized = List(count) { idx -> fillBlankInputs.getOrElse(idx) { "" }.trim() }
                if (normalized.any { it.isNotEmpty() }) normalized else emptyList()
            }
            QuestionType.SUBJECTIVE -> {
                val trimmed = subjectiveInput.trim()
                listOfNotNull(trimmed.takeIf { it.isNotEmpty() })
            }
        }
    }

    /**
     * Returns true iff the student has already submitted an answer matching the current draft
     * under canonical protocol comparison (works for SINGLE, MULTIPLE, JUDGE, VOTE, FILL, SUBJECTIVE).
     */
    fun matchesSubmittedDraft(problem: ClassroomProblem? = activeProblem): Boolean {
        val p = problem ?: return false
        if (!p.isSubmitted && submittedOption == null) return false
        val draft = canonicalDraftAnswers(p)
        if (draft.isEmpty()) return false
        val submitted = p.submittedAnswer
        if (submitted.isEmpty()) {
            // Legacy fallback when only submittedOption string is present
            val legacy = submittedOption?.trim().orEmpty()
            return if (p.type == QuestionType.JUDGE) {
                legacy.isNotEmpty() && normalizeJudgeToken(legacy) == normalizeJudgeToken(draft.first())
            } else {
                legacy.isNotEmpty() && legacy.equals(draft.joinToString("、"), ignoreCase = true)
            }
        }
        return when (p.type) {
            QuestionType.SINGLE -> {
                val d = draft.first().trim()
                val s = submitted.firstOrNull()?.trim().orEmpty()
                d.equals(s, ignoreCase = true)
            }
            QuestionType.JUDGE -> {
                val d = normalizeJudgeToken(draft.first())
                val s = normalizeJudgeToken(submitted.firstOrNull().orEmpty())
                d.isNotEmpty() && d == s
            }
            QuestionType.MULTIPLE, QuestionType.VOTE -> {
                val dSet = draft.map { it.trim().lowercase() }.toSet()
                val sSet = submitted.flatMap { it.split("、", ",", " ") }
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                dSet == sSet
            }
            QuestionType.FILL -> {
                val count = maxOf(p.blankCount.coerceAtLeast(1), draft.size, submitted.size)
                (0 until count).all { idx ->
                    draft.getOrElse(idx) { "" }.trim() == submitted.getOrElse(idx) { "" }.trim()
                }
            }
            QuestionType.SUBJECTIVE -> {
                draft.first().trim() == submitted.joinToString("\n").trim()
            }
        }
    }

    private fun normalizeJudgeToken(raw: String): String = when (raw.trim().lowercase()) {
        "true", "t", "对", "正确", "yes", "y", "1", "a" -> "true"
        "false", "f", "错", "错误", "no", "n", "0", "b" -> "false"
        else -> raw.trim().lowercase()
    }
}

data class CoursewareDeck(
    val id: String,
    val courseId: String,
    val courseName: String,
    val title: String,
    val pageCount: Int,
    val problemCount: Int,
    val source: DeckSource,
    val badge: String,
    val isExportedPdf: Boolean = false,
    val dedupSavedPages: Int = 0,
    val dateLabel: String = "",
    val attended: Boolean = true,
    val classroomId: String = courseId,
    val remoteCardId: String = "",
    val coverUrl: String? = null,
    val createdAtMs: Long = 0L,
    val exportedPdfUri: String = "",
    val exportedFileName: String = "",
    val exportedFileSizeBytes: Long = 0L,
    val exportedAtMs: Long = 0L,
)

data class PdfExportTask(
    val deckId: String,
    val title: String,
    val currentPage: Int,
    val totalPages: Int,
    val cacheHits: Int,
    val skippedDuplicates: Int,
    val isRunning: Boolean,
    val batchIndex: Int = 1,
    val batchTotal: Int = 1,
    val completedCount: Int = 0,
    val statusNote: String = "",
    val stageLabel: String = "",
    val lastExportedUri: String = "",
    val lastExportedFileName: String = "",
    val lastExportedDisplayPath: String = "",
    val lastExportedSizeBytes: Long = 0L,
    val failedCount: Int = 0,
) {
    val progress: Float
        get() = if (totalPages <= 0) 0f else (currentPage.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)

    val batchProgress: Float
        get() = if (batchTotal <= 1) {
            progress
        } else {
            (((batchIndex - 1).coerceAtLeast(0) + progress) / batchTotal.toFloat()).coerceIn(0f, 1f)
        }
}

data class AiProfile(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val supportsVision: Boolean = true,
    val thinkingEnabled: Boolean = true,
    val hasApiKey: Boolean = false,
    val providerId: String = "custom",
    val useToolCalling: Boolean = true,
    val reasoningEffort: AiReasoningEffort = AiReasoningEffort.AUTO,
    val temperature: Float = 0.2f,
    /**
     * 0 = omit `max_tokens` so reasoning models (DeepSeek-R1 / Gemini Thinking / GPT-5 / Claude)
     * use their full native output budget without truncating mid-thinking!
     */
    val maxTokens: Int = 0,
    /**
     * All model IDs configured under this single API Key (e.g. `deepseek-chat`, `deepseek-reasoner`).
     * [model] holds the currently active model ID from this list.
     */
    val models: List<String> = emptyList(),
    /**
     * Optional user-defined display names keyed by Model ID (`modelId -> displayName`).
     * Falls back to the raw Model ID when unset or blank.
     */
    val modelDisplayNames: Map<String, String> = emptyMap(),
    /**
     * Optional per-model capability metadata parsed from provider `/models` responses.
     */
    val modelCapabilities: Map<String, AiModelCapabilityMeta> = emptyMap(),
) {
    val configuredModels: List<String>
        get() {
            val out = LinkedHashSet<String>()
            models.forEach { m -> m.trim().takeIf { it.isNotEmpty() }?.let { out += it } }
            model.trim().takeIf { it.isNotEmpty() }?.let { out += it }
            return out.toList()
        }

    val effectiveModel: String
        get() = model.trim().ifBlank { configuredModels.firstOrNull().orEmpty() }

    fun capabilityMetaFor(modelId: String = effectiveModel): AiModelCapabilityMeta? =
        modelCapabilities[modelId.trim()]

    fun resolvedReasoningSpec(modelId: String = effectiveModel): AiReasoningSpec =
        AiReasoningCapabilities.forChat(
            baseUrl = baseUrl,
            model = modelId,
            providerId = providerId,
            capabilityMeta = capabilityMetaFor(modelId),
        )

    fun displayNameForModel(modelId: String): String {
        val cleanId = modelId.trim()
        val custom = modelDisplayNames[cleanId]?.trim()
        return when {
            !custom.isNullOrEmpty() -> custom
            cleanId.isNotEmpty() -> formatDefaultModelDisplayName(cleanId)
            else -> name
        }
    }

    val activeModelDisplayName: String
        get() = displayNameForModel(effectiveModel)
}

data class AiChatMessage(
    val id: String,
    val sessionId: String = DEFAULT_AI_SESSION_ID,
    val isUser: Boolean,
    val content: String,
    val thinking: String = "",
    val thinkingDurationSec: Float? = null,
    val attachedSlidePage: Int? = null,
    val formulaHighlight: String? = null,
    val suggestedOption: String? = null,
    val suggestedConfidence: Int? = null,
    val attachedPages: List<Int> = emptyList(),
    val attachmentLabels: List<String> = emptyList(),
    val attachmentMediaUris: List<String> = emptyList(),
    val suggestedAnswers: List<String> = emptyList(),
    val suggestedAnswerDisplayLines: List<String> = emptyList(),
    val suggestedQuestionType: QuestionType? = null,
    val suggestedProblemId: String? = null,
    val parseStageLabel: String? = null,
    val errorMessage: String? = null,
    val createdAtMs: Long = 0L,
    val modelDisplayName: String = "",
    val modelId: String = "",
    val providerId: String = "",
    val providerBaseUrl: String = "",
    val isStopped: Boolean = false,
)
