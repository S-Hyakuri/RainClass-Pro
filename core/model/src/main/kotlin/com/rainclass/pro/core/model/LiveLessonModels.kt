package com.rainclass.pro.core.model

/**
 * Custom synthesized or system alert tones for live quiz push notifications.
 */
enum class ClassroomAlertTone(
    val id: String,
    val label: String,
    val description: String,
) {
    CRYSTAL_CHIME("crystal_chime", "清脆风铃", "双音清脆提示，教室环境清晰不刺耳"),
    PULSE_RADAR("pulse_radar", "脉冲强提醒", "三连节奏提示，锁屏/后台穿透力强"),
    SOFT_MARIMBA("soft_marimba", "柔和木琴", "低打扰温和铃声，自习室友好"),
    SYSTEM_DEFAULT("system_default", "系统默认音", "跟随 Android 系统默认通知提示音");

    companion object {
        fun fromId(raw: String?): ClassroomAlertTone =
            entries.firstOrNull { it.id == raw } ?: CRYSTAL_CHIME
    }
}

/**
 * Unified student answer payload covering all Rain Classroom live question types.
 */
data class ProblemAnswerPayload(
    val problemId: String,
    val questionType: QuestionType,
    val rawProblemType: Int = questionType.classroomCode,
    val selectedKeys: List<String> = emptyList(),
    val fillBlanks: List<String> = emptyList(),
    val subjectiveText: String = "",
) {
    fun hasValidContent(): Boolean = when (questionType) {
        QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.JUDGE, QuestionType.VOTE ->
            selectedKeys.any { it.isNotBlank() }
        QuestionType.FILL ->
            fillBlanks.any { it.isNotBlank() }
        QuestionType.SUBJECTIVE ->
            subjectiveText.isNotBlank()
    }

    fun toDisplaySummary(): String = when (questionType) {
        QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.JUDGE, QuestionType.VOTE ->
            selectedKeys.filter { it.isNotBlank() }.joinToString("、")
        QuestionType.FILL ->
            fillBlanks.mapIndexed { idx, v -> "${idx + 1}:${v.trim()}" }.joinToString(" / ")
        QuestionType.SUBJECTIVE ->
            subjectiveText.trim().take(28).let { if (subjectiveText.trim().length > 28) "$it…" else it }
    }

    fun toAnswerList(): List<String> = when (questionType) {
        QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.JUDGE, QuestionType.VOTE ->
            selectedKeys.filter { it.isNotBlank() }
        QuestionType.FILL ->
            fillBlanks.map { it.trim() }
        QuestionType.SUBJECTIVE ->
            listOf(subjectiveText.trim()).filter { it.isNotBlank() }
    }
}

/**
 * Result of submitting a problem answer via normal `/problem/answer` or overdue `/problem/retry`.
 */
data class ProblemSubmitResult(
    val problemId: String,
    val usedRetryEndpoint: Boolean,
    val submittedSummary: String,
    val submittedAtMs: Long,
    val message: String,
)

/**
 * Snapshot emitted when a live presentation is fetched so the app can cache it directly into Room.
 */
data class LivePresentationSnapshot(
    val lessonId: String,
    val classroomId: String,
    val courseName: String,
    val presentationId: String,
    val title: String,
    val slides: List<SlideItem>,
    val problems: List<ClassroomProblem>,
    val fetchedAtMs: Long,
)

/**
 * High-level real-time classroom events emitted by LessonSessionManager for UI & ForegroundService alerts.
 */
sealed interface LessonEvent {
    data class ProblemUnlocked(
        val sessionId: String,
        val lessonId: String,
        val courseName: String,
        val problem: ClassroomProblem,
        val slideTitle: String,
        val recoveredFromPendingQueue: Boolean = false,
    ) : LessonEvent

    data class ProblemTimeExtended(
        val sessionId: String,
        val lessonId: String,
        val courseName: String,
        val problemId: String,
        val extraSeconds: Int,
        val newLimitSeconds: Int,
    ) : LessonEvent

    data class ProblemFinished(
        val sessionId: String,
        val lessonId: String,
        val problemId: String,
    ) : LessonEvent

    data class SlideChanged(
        val sessionId: String,
        val lessonId: String,
        val courseName: String,
        val pageIndex: Int,
        val totalPages: Int,
    ) : LessonEvent

    data class LessonFinished(
        val sessionId: String,
        val lessonId: String,
        val courseName: String,
    ) : LessonEvent
}

/**
 * Local-only sanitized protocol diagnostics record (auto-redacts cookies, tokens, and PII).
 * Never transmitted off-device.
 */
data class ProtocolLogEntry(
    val id: Long,
    val timestampMs: Long,
    val direction: String,
    val tag: String,
    val summary: String,
    val sanitizedSchema: String = "",
)

/**
 * Debug-only configuration for pointing RainClass Pro at a local Rain Classroom mock server
 * (e.g. `http://127.0.0.1:8787/` via `adb reverse tcp:8787 tcp:8787`).
 */
data class SimulatorConfig(
    val enabled: Boolean = false,
    val baseUrl: String = DEFAULT_SIMULATOR_URL,
) {
    companion object {
        const val DEFAULT_SIMULATOR_URL = "http://127.0.0.1:8787/"
        const val EMULATOR_SIMULATOR_URL = "http://10.0.2.2:8787/"
    }
}
