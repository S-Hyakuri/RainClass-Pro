package com.rainclass.pro.core.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DEFAULT_AI_SESSION_ID
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val accountId: String,
    val userId: String,
    val host: String,
    val displayName: String,
    val schoolName: String,
    val studentNumber: String,
    val avatarUrl: String,
    val universityId: String,
    val isActive: Boolean,
    val sessionValid: Boolean,
    val lastVerifiedAtMs: Long,
) {
    fun toDomain(): AccountProfile = AccountProfile(
        accountId = accountId,
        userId = userId,
        host = RainHost.fromHost(host),
        displayName = displayName,
        schoolName = schoolName,
        studentNumber = studentNumber,
        avatarUrl = avatarUrl,
        universityId = universityId,
        isActive = isActive,
        sessionValid = sessionValid,
        lastVerifiedAtMs = lastVerifiedAtMs,
    )

    companion object {
        fun fromDomain(profile: AccountProfile): AccountEntity = AccountEntity(
            accountId = profile.accountId,
            userId = profile.userId,
            host = profile.host.host,
            displayName = profile.displayName,
            schoolName = profile.schoolName,
            studentNumber = profile.studentNumber,
            avatarUrl = profile.avatarUrl,
            universityId = profile.universityId,
            isActive = profile.isActive,
            sessionValid = profile.sessionValid,
            lastVerifiedAtMs = profile.lastVerifiedAtMs,
        )
    }
}

@Entity(
    tableName = "courses",
    primaryKeys = ["accountId", "classroomId"],
    indices = [Index(value = ["accountId"])],
)
data class CourseEntity(
    val accountId: String,
    val classroomId: String,
    val name: String,
    val teacher: String,
    val deckCount: Int,
    val accentHex: Long,
    val statusBadge: String,
    val isLiveNow: Boolean,
    val skuId: String,
    val latestNote: String,
    val coverUrl: String?,
    val termName: String,
    val teacherAvatarUrl: String,
    val className: String,
    val sortOrder: Int,
    val updatedAtMs: Long,
) {
    fun toDomain(): Course = Course(
        id = classroomId,
        name = name,
        teacher = teacher,
        deckCount = deckCount,
        accentHex = accentHex,
        statusBadge = statusBadge,
        isLiveNow = isLiveNow,
        skuId = skuId,
        latestNote = latestNote,
        classroomId = classroomId,
        coverUrl = coverUrl,
        termName = termName,
        teacherAvatarUrl = teacherAvatarUrl,
        className = className,
    )

    companion object {
        fun fromDomain(
            accountId: String,
            course: Course,
            sortOrder: Int,
            updatedAtMs: Long = System.currentTimeMillis(),
        ): CourseEntity = CourseEntity(
            accountId = accountId,
            classroomId = course.classroomId.ifBlank { course.id },
            name = course.name,
            teacher = course.teacher,
            deckCount = course.deckCount,
            accentHex = course.accentHex,
            statusBadge = course.statusBadge,
            isLiveNow = course.isLiveNow,
            skuId = course.skuId,
            latestNote = course.latestNote,
            coverUrl = course.coverUrl,
            termName = course.termName,
            teacherAvatarUrl = course.teacherAvatarUrl,
            className = course.className,
            sortOrder = sortOrder,
            updatedAtMs = updatedAtMs,
        )
    }
}

@Entity(
    tableName = "feed_items",
    primaryKeys = ["accountId", "feedId"],
    indices = [Index(value = ["accountId"])],
)
data class FeedItemEntity(
    val accountId: String,
    val feedId: String,
    val courseId: String,
    val courseName: String,
    val title: String,
    val subtitle: String,
    val timeAgo: String,
    val isUrgent: Boolean,
    val kind: String,
    val createdAtMs: Long,
    val actionId: String,
    val sortOrder: Int,
) {
    fun toDomain(): FeedItem = FeedItem(
        id = feedId,
        courseName = courseName,
        title = title,
        subtitle = subtitle,
        timeAgo = timeAgo,
        isUrgent = isUrgent,
        courseId = courseId,
        kind = runCatching { FeedKind.valueOf(kind) }.getOrDefault(FeedKind.COURSEWARE),
        createdAtMs = createdAtMs,
        actionId = actionId,
    )

    companion object {
        fun fromDomain(
            accountId: String,
            item: FeedItem,
            sortOrder: Int,
        ): FeedItemEntity = FeedItemEntity(
            accountId = accountId,
            feedId = item.id,
            courseId = item.courseId,
            courseName = item.courseName,
            title = item.title,
            subtitle = item.subtitle,
            timeAgo = item.timeAgo,
            isUrgent = item.isUrgent,
            kind = item.kind.name,
            createdAtMs = item.createdAtMs,
            actionId = item.actionId,
            sortOrder = sortOrder,
        )
    }
}

@Entity(
    tableName = "courseware_decks",
    primaryKeys = ["accountId", "deckId"],
    indices = [Index(value = ["accountId", "classroomId"])],
)
data class CoursewareDeckEntity(
    val accountId: String,
    val deckId: String,
    val classroomId: String,
    val courseName: String,
    val title: String,
    val pageCount: Int,
    val problemCount: Int,
    val source: String,
    val badge: String,
    val isExportedPdf: Boolean,
    val dedupSavedPages: Int,
    val dateLabel: String,
    val attended: Boolean,
    val remoteCardId: String,
    val coverUrl: String?,
    val createdAtMs: Long,
    val exportedPdfUri: String = "",
    val exportedFileName: String = "",
    val exportedFileSizeBytes: Long = 0L,
    val exportedAtMs: Long = 0L,
) {
    fun toDomain(): CoursewareDeck = CoursewareDeck(
        id = deckId,
        courseId = classroomId,
        courseName = courseName,
        title = title,
        pageCount = pageCount,
        problemCount = problemCount,
        source = runCatching { DeckSource.valueOf(source) }.getOrDefault(DeckSource.CLASS_CARD),
        badge = badge,
        isExportedPdf = isExportedPdf,
        dedupSavedPages = dedupSavedPages,
        dateLabel = dateLabel,
        attended = attended,
        classroomId = classroomId,
        remoteCardId = remoteCardId,
        coverUrl = coverUrl,
        createdAtMs = createdAtMs,
        exportedPdfUri = exportedPdfUri,
        exportedFileName = exportedFileName,
        exportedFileSizeBytes = exportedFileSizeBytes,
        exportedAtMs = exportedAtMs,
    )

    companion object {
        fun fromDomain(accountId: String, deck: CoursewareDeck): CoursewareDeckEntity =
            CoursewareDeckEntity(
                accountId = accountId,
                deckId = deck.id,
                classroomId = deck.classroomId.ifBlank { deck.courseId },
                courseName = deck.courseName,
                title = deck.title,
                pageCount = deck.pageCount,
                problemCount = deck.problemCount,
                source = deck.source.name,
                badge = deck.badge,
                isExportedPdf = deck.isExportedPdf,
                dedupSavedPages = deck.dedupSavedPages,
                dateLabel = deck.dateLabel,
                attended = deck.attended,
                remoteCardId = deck.remoteCardId,
                coverUrl = deck.coverUrl,
                createdAtMs = deck.createdAtMs,
                exportedPdfUri = deck.exportedPdfUri,
                exportedFileName = deck.exportedFileName,
                exportedFileSizeBytes = deck.exportedFileSizeBytes,
                exportedAtMs = deck.exportedAtMs,
            )
    }
}

@Entity(
    tableName = "deck_slides",
    primaryKeys = ["accountId", "deckId", "pageIndex"],
    indices = [Index(value = ["accountId", "deckId"])],
)
data class DeckSlideEntity(
    val accountId: String,
    val deckId: String,
    val slideId: String,
    val pageIndex: Int,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val thumbnailUrl: String?,
    val hasProblem: Boolean,
    val problemId: String?,
    val width: Int,
    val height: Int,
) {
    fun toDomain(): SlideItem = SlideItem(
        id = slideId,
        pageIndex = pageIndex,
        title = title,
        subtitle = subtitle,
        hasProblem = hasProblem,
        problemId = problemId,
        imageUrl = imageUrl,
        thumbnailUrl = thumbnailUrl,
        width = width,
        height = height,
    )

    companion object {
        fun fromDomain(accountId: String, deckId: String, slide: SlideItem): DeckSlideEntity =
            DeckSlideEntity(
                accountId = accountId,
                deckId = deckId,
                slideId = slide.id,
                pageIndex = slide.pageIndex,
                title = slide.title,
                subtitle = slide.subtitle,
                imageUrl = slide.imageUrl,
                thumbnailUrl = slide.thumbnailUrl,
                hasProblem = slide.hasProblem,
                problemId = slide.problemId,
                width = slide.width,
                height = slide.height,
            )
    }
}

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
    @PrimaryKey val sessionId: String,
    val title: String,
    val preview: String,
    val messageCount: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val modelDisplayName: String = "",
    val modelId: String = "",
    val providerId: String = "",
    val providerBaseUrl: String = "",
) {
    fun toDomain(): AiChatSession = AiChatSession(
        id = sessionId,
        title = title,
        preview = preview,
        messageCount = messageCount,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
        modelDisplayName = modelDisplayName,
        modelId = modelId,
        providerId = providerId,
        providerBaseUrl = providerBaseUrl,
    )

    companion object {
        fun fromDomain(session: AiChatSession): AiChatSessionEntity = AiChatSessionEntity(
            sessionId = session.id,
            title = session.title,
            preview = session.preview,
            messageCount = session.messageCount,
            createdAtMs = session.createdAtMs,
            updatedAtMs = session.updatedAtMs,
            modelDisplayName = session.modelDisplayName,
            modelId = session.modelId,
            providerId = session.providerId,
            providerBaseUrl = session.providerBaseUrl,
        )
    }
}

@Entity(
    tableName = "ai_chat_messages",
    indices = [Index(value = ["sessionId", "createdAtMs"])],
)
data class AiChatMessageEntity(
    @PrimaryKey val messageId: String,
    val sessionId: String = DEFAULT_AI_SESSION_ID,
    val isUser: Boolean,
    val content: String,
    val thinking: String,
    val thinkingDurationSec: Float?,
    val attachedSlidePage: Int?,
    val attachedPagesCsv: String,
    val attachmentLabelsJoined: String,
    val attachmentMediaUrisJoined: String = "",
    val formulaHighlight: String?,
    val suggestedOption: String?,
    val suggestedAnswersJoined: String,
    val suggestedAnswerDisplayJoined: String = "",
    val suggestedQuestionType: String?,
    val suggestedProblemId: String?,
    val suggestedConfidence: Int?,
    val parseStageLabel: String?,
    val errorMessage: String?,
    val createdAtMs: Long,
    val modelDisplayName: String = "",
    val modelId: String = "",
    val providerId: String = "",
    val providerBaseUrl: String = "",
    val isStopped: Boolean = false,
) {
    fun toDomain(): AiChatMessage = AiChatMessage(
        id = messageId,
        sessionId = sessionId,
        isUser = isUser,
        content = content,
        thinking = thinking,
        thinkingDurationSec = thinkingDurationSec,
        attachedSlidePage = attachedSlidePage,
        formulaHighlight = formulaHighlight,
        suggestedOption = suggestedOption,
        suggestedConfidence = suggestedConfidence,
        attachedPages = attachedPagesCsv.split(',').mapNotNull { it.trim().toIntOrNull() },
        attachmentLabels = if (attachmentLabelsJoined.isBlank()) emptyList() else attachmentLabelsJoined.split("\u001F"),
        attachmentMediaUris = if (attachmentMediaUrisJoined.isEmpty()) emptyList() else attachmentMediaUrisJoined.split("\u001F"),
        suggestedAnswers = if (suggestedAnswersJoined.isBlank()) emptyList() else suggestedAnswersJoined.split("\u001F"),
        suggestedAnswerDisplayLines = if (suggestedAnswerDisplayJoined.isBlank()) emptyList() else suggestedAnswerDisplayJoined.split("\u001F"),
        suggestedQuestionType = suggestedQuestionType?.let { runCatching { QuestionType.valueOf(it) }.getOrNull() },
        suggestedProblemId = suggestedProblemId,
        parseStageLabel = parseStageLabel,
        errorMessage = errorMessage,
        createdAtMs = createdAtMs,
        modelDisplayName = modelDisplayName,
        modelId = modelId,
        providerId = providerId,
        providerBaseUrl = providerBaseUrl,
        isStopped = isStopped,
    )

    companion object {
        fun fromDomain(msg: AiChatMessage): AiChatMessageEntity = AiChatMessageEntity(
            messageId = msg.id,
            sessionId = msg.sessionId.ifBlank { DEFAULT_AI_SESSION_ID },
            isUser = msg.isUser,
            content = msg.content,
            thinking = msg.thinking,
            thinkingDurationSec = msg.thinkingDurationSec,
            attachedSlidePage = msg.attachedSlidePage,
            attachedPagesCsv = msg.attachedPages.joinToString(","),
            attachmentLabelsJoined = msg.attachmentLabels.joinToString("\u001F"),
            attachmentMediaUrisJoined = msg.attachmentMediaUris.joinToString("\u001F"),
            formulaHighlight = msg.formulaHighlight,
            suggestedOption = msg.suggestedOption,
            suggestedAnswersJoined = msg.suggestedAnswers.joinToString("\u001F"),
            suggestedAnswerDisplayJoined = msg.suggestedAnswerDisplayLines.joinToString("\u001F"),
            suggestedQuestionType = msg.suggestedQuestionType?.name,
            suggestedProblemId = msg.suggestedProblemId,
            suggestedConfidence = msg.suggestedConfidence,
            parseStageLabel = msg.parseStageLabel,
            errorMessage = msg.errorMessage,
            createdAtMs = if (msg.createdAtMs > 0L) msg.createdAtMs else System.currentTimeMillis(),
            modelDisplayName = msg.modelDisplayName,
            modelId = msg.modelId,
            providerId = msg.providerId,
            providerBaseUrl = msg.providerBaseUrl,
            isStopped = msg.isStopped,
        )
    }
}
