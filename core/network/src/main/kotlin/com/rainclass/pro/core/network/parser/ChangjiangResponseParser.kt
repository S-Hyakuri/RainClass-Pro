package com.rainclass.pro.core.network.parser

import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.LivePresentationSnapshot
import com.rainclass.pro.core.model.ProblemAnswerPayload
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

data class LearnLogBundle(
    val decks: List<CoursewareDeck>,
    val feedItems: List<FeedItem>,
    val prevId: Long?,
    val hasMore: Boolean,
)

data class ReceivedFeedPage(
    val items: List<FeedItem>,
    val nextOffset: Int?,
    val lastId: String?,
    val hasMore: Boolean,
)

data class ClassroomDetailDto(
    val classroomId: String,
    val courseName: String?,
    val teacherName: String?,
    val teacherAvatarUrl: String?,
    val className: String?,
    val skuId: String?,
    val termName: String?,
)

data class LearnLogsPage(
    val decks: List<CoursewareDeck>,
    val prevId: Long?,
    val hasMore: Boolean,
)

data class LessonCheckinDto(
    val lessonToken: String,
    val authToken: String,
    val identityId: String,
    val userId: String,
)

data class HistoryLessonSummaryDto(
    val lessonId: String,
    val presentationIds: List<String>,
    val embeddedSlides: List<SlideItem>,
)

/**
 * Defensive JSON parser for Changjiang Rain Classroom (`changjiang.yuketang.cn`) endpoints.
 * Handles schema variations across university deployments without crashing.
 */
object ChangjiangResponseParser {

    private val courseAccentPalette = listOf(
        0xFF2555D4L,
        0xFF0D9488L,
        0xFF6D4AFFL,
        0xFFD97706L,
        0xFF0284C7L,
        0xFFDB2777L,
        0xFF059669L,
        0xFF7C3AEDL,
    )

    private val dateLabelFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
    private val sqlDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    private val unauthorizedCodes = setOf(401, 403, 10001, 50001, 50004, 50005)

    fun isUnauthorized(httpCode: Int, root: JsonElement?): Boolean {
        if (httpCode == 401 || httpCode == 403) return true
        val obj = root as? JsonObject ?: return false
        val code = obj.intVal("errcode", "code", "error_code")
        if (code != null && code in unauthorizedCodes) return true
        val msg = obj.str("errmsg", "msg", "message").orEmpty().lowercase()
        return msg.contains("unauth") ||
            msg.contains("not login") ||
            msg.contains("未登录") ||
            msg.contains("登录失效") ||
            msg.contains("登录已过期")
    }

    fun extractErrorMessage(root: JsonElement?): String? {
        val obj = root as? JsonObject ?: return null
        val code = obj.intVal("errcode", "code", "error_code")
        if (code != null && code != 0 && code != 200) {
            return obj.str("errmsg", "msg", "message") ?: "服务端返回错误码 $code"
        }
        val success = obj.boolVal("success")
        if (success == false) {
            return obj.str("errmsg", "msg", "message") ?: "请求未成功"
        }
        return null
    }

    fun parseUserProfile(
        root: JsonElement,
        host: RainHost,
        nowMs: Long = System.currentTimeMillis(),
    ): AccountProfile? {
        val obj = root as? JsonObject ?: return null
        val dataElem = obj["data"]
        val userObj = when (dataElem) {
            is JsonObject -> dataElem
            is JsonArray -> dataElem.firstOrNull() as? JsonObject
            else -> obj
        } ?: return null

        val userId = userObj.str("user_id", "userId", "id", "uid")
            ?.takeIf { it.isNotBlank() && it != "0" }
            ?: return null
        val displayName = userObj.str("name", "nickname", "user_name", "username", "real_name")
            ?.takeIf { it.isNotBlank() }
            ?: "雨课堂同学"
        val universityObj = userObj.obj("university")
        val schoolName = universityObj?.str("name", "school_name")
            ?: userObj.str("university_name", "school_name", "school")
            ?: ""
        val universityId = universityObj?.str("id", "university_id")
            ?: userObj.str("university_id", "uv_id", "school_id")
            ?: ""
        val studentNumber = userObj.str("school_number", "student_id", "number", "stu_no") ?: ""
        val avatarUrl = normalizeImageUrl(
            userObj.str("avatar", "avatar_url", "headimgurl", "profile_avatar"),
            host,
        ) ?: ""

        return AccountProfile(
            accountId = AccountProfile.buildAccountId(host, userId),
            userId = userId,
            host = host,
            displayName = displayName,
            schoolName = schoolName,
            studentNumber = studentNumber,
            avatarUrl = avatarUrl,
            universityId = universityId,
            isActive = true,
            sessionValid = true,
            lastVerifiedAtMs = nowMs,
        )
    }

    fun parseCourses(root: JsonElement, host: RainHost): List<Course> {
        val obj = root as? JsonObject ?: return emptyList()
        val dataElem = obj["data"]
        val list = when (dataElem) {
            is JsonArray -> dataElem
            is JsonObject -> dataElem.arr("list", "courses", "results", "items")
            else -> obj.arr("list", "courses")
        } ?: return emptyList()

        return list.mapNotNull { elem ->
            val item = elem as? JsonObject ?: return@mapNotNull null
            val courseObj = item.obj("course") ?: item
            val classroomObj = item.obj("classroom")
            val firstTeacherInList = item.arr("teachers")?.firstOrNull() as? JsonObject
                ?: courseObj.arr("teachers")?.firstOrNull() as? JsonObject
            val teacherObj = item.obj("teacher")
                ?: courseObj.obj("teacher")
                ?: firstTeacherInList

            val classroomId = item.str("classroom_id", "classroomId", "id")
                ?: classroomObj?.str("id", "classroom_id")
                ?: courseObj.str("classroom_id", "id")
                ?: return@mapNotNull null
            val name = courseObj.str("name", "course_name", "title")
                ?: item.str("course_name", "name", "classroom_name")
                ?: "未命名课程"
            val rawClassName = item.str("name", "class_name", "classroom_name")
                ?: classroomObj?.str("name")
                ?: ""
            val className = rawClassName.takeIf { it.isNotBlank() && it != name } ?: ""
            val teacher = teacherObj?.str("name", "real_name", "nickname")
                ?: item.str("teacher_name", "teacher", "lecturer")
                ?: courseObj.str("teacher_name", "teacher")
                ?: "授课教师"
            val teacherAvatar = normalizeImageUrl(
                teacherObj?.str("avatar", "avatar_url", "headimgurl", "profile_avatar", "avatar_96")
                    ?: item.str("teacher_avatar", "teacher_avatar_url", "avatar")
                    ?: courseObj.str("teacher_avatar", "avatar"),
                host,
            ) ?: ""
            val skuId = item.str("sku_id", "skuId") ?: courseObj.str("sku_id", "skuId") ?: ""
            val rawTerm = item.str("term", "term_name", "semester")
                ?: courseObj.str("term", "term_name")
                ?: ""
            val termName = formatTermLabel(rawTerm)
            val isArchived = item.boolVal("is_archived", "archived") == true
            val coverUrl = normalizeImageUrl(
                item.str("cover", "course_cover") ?: courseObj.str("cover", "course_cover"),
                host,
            )
            val accentHex = accentColorForKey(classroomId)

            Course(
                id = classroomId,
                name = name,
                teacher = teacher,
                deckCount = item.intVal("deck_count", "courseware_count") ?: 0,
                accentHex = accentHex,
                statusBadge = if (isArchived) "已归档" else "",
                isLiveNow = false,
                skuId = skuId,
                latestNote = className.ifBlank { termName },
                classroomId = classroomId,
                coverUrl = coverUrl,
                termName = termName,
                teacherAvatarUrl = teacherAvatar,
                className = className,
            )
        }
    }

    fun parseClassroomDetail(root: JsonElement, fallbackClassroomId: String, host: RainHost = RainHost.CHANGJIANG): ClassroomDetailDto? {
        val obj = root as? JsonObject ?: return null
        val data = obj.obj("data") ?: obj
        val courseObj = data.obj("course")
        val firstTeacher = data.arr("teachers")?.firstOrNull() as? JsonObject
        val teacherObj = data.obj("teacher") ?: courseObj?.obj("teacher") ?: firstTeacher
        val classroomId = data.str("classroom_id", "id") ?: fallbackClassroomId
        val courseName = courseObj?.str("name", "course_name") ?: data.str("course_name", "name")
        val rawClassName = data.str("name", "class_name", "classroom_name")
        val className = rawClassName?.takeIf { it.isNotBlank() && it != courseName }
        val teacherName = teacherObj?.str("name", "real_name") ?: data.str("teacher_name", "teacher")
        val teacherAvatarUrl = normalizeImageUrl(
            teacherObj?.str("avatar", "avatar_url", "headimgurl", "avatar_96")
                ?: data.str("teacher_avatar", "avatar"),
            host,
        )
        val skuId = data.str("sku_id", "skuId") ?: courseObj?.str("sku_id")
        val rawTerm = data.str("term", "term_name") ?: courseObj?.str("term")
        return ClassroomDetailDto(
            classroomId = classroomId,
            courseName = courseName,
            teacherName = teacherName,
            teacherAvatarUrl = teacherAvatarUrl,
            className = className,
            skuId = skuId,
            termName = rawTerm?.let { formatTermLabel(it) }?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Converts raw Yuketang term codes like `"202601"` -> `"2026 春季学期"`, `"202602"` -> `"2026 秋季学期"`,
     * and suppresses meaningless `"0"` / `"-1"` placeholders.
     */
    fun formatTermLabel(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty() || cleaned == "0" || cleaned == "-1") return ""
        val sixDigit = Regex("^(\\d{4})(\\d{2})$").matchEntire(cleaned)
        if (sixDigit != null) {
            val year = sixDigit.groupValues[1]
            return when (sixDigit.groupValues[2]) {
                "01" -> "$year 春季学期"
                "02" -> "$year 秋季学期"
                "03" -> "$year 夏季学期"
                else -> "$year 第${sixDigit.groupValues[2].toIntOrNull() ?: sixDigit.groupValues[2]}学期"
            }
        }
        return cleaned
    }

    fun parseOnLessonSessions(
        root: JsonElement,
        knownCourses: List<Course>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<LiveClassSession> {
        val obj = root as? JsonObject ?: return emptyList()
        val dataElem = obj["data"]
        val rawArray = when (dataElem) {
            is JsonArray -> dataElem
            is JsonObject -> dataElem.arr(
                "onLessonClassrooms",
                "on_lesson_classrooms",
                "list",
                "classrooms",
                "results",
                "items",
            )
            else -> obj.arr("onLessonClassrooms", "list", "results")
        } ?: return emptyList()

        val courseById = knownCourses.associateBy { it.classroomId.ifBlank { it.id } }

        return rawArray.mapNotNull { elem ->
            val item = elem as? JsonObject ?: return@mapNotNull null
            val status = item.intVal("status", "lesson_status")
            val isOnLesson = item.boolVal("is_on_lesson", "isOnLesson")
            if (status != null && status != 1) return@mapNotNull null
            if (isOnLesson == false) return@mapNotNull null

            val classroomId = item.str("classroomId", "classroom_id", "cid", "course_id")
                ?: return@mapNotNull null
            val lessonId = item.str("lessonId", "lesson_id", "id") ?: classroomId
            val matchedCourse = courseById[classroomId]
            val courseName = item.str("courseName", "course_name", "classroomName", "name", "title")
                ?: matchedCourse?.name
                ?: "正在授课课堂"
            val teacher = item.str("teacherName", "teacher_name", "teacher")
                ?: item.obj("teacher")?.str("name")
                ?: matchedCourse?.teacher
                ?: "授课教师"
            val startTimeMs = ProblemTiming.normalizeTimestampMs(
                item.longVal("startTime", "start_time", "create_time"),
            ) ?: nowMs
            val accentHex = matchedCourse?.accentHex ?: accentColorForKey(classroomId)

            val placeholderSlide = SlideItem(
                id = "live_placeholder_$lessonId",
                pageIndex = 1,
                title = "$courseName · 正在实时授课",
                subtitle = "已通过长江雨课堂检测到进行中课堂（Lesson #$lessonId）",
                bulletPoints = listOf(
                    "授课教师：$teacher",
                    "正在签到并建立原生 WebSocket 长连接，准备同步实时 PPT 与随堂测验…",
                ),
                accentHex = accentHex,
                visualKind = SlideVisualKind.CONCEPT_FLOW,
            )

            LiveClassSession(
                sessionId = "live_$lessonId",
                courseId = classroomId,
                courseName = courseName,
                teacher = teacher,
                accentHex = accentHex,
                slides = listOf(placeholderSlide),
                totalSlideCount = 1,
                teacherSlidePage = 1,
                currentSlidePage = 1,
                followTeacher = true,
                hasActiveProblem = false,
                activeProblem = null,
                remainingSeconds = 0,
                lessonId = lessonId,
                classroomId = classroomId,
                startTimeMs = startTimeMs,
            )
        }
    }

    fun parseReceivedActivitiesPage(
        root: JsonElement,
        nowMs: Long = System.currentTimeMillis(),
    ): ReceivedFeedPage {
        val obj = root as? JsonObject ?: return ReceivedFeedPage(emptyList(), null, null, false)
        val dataElem = obj["data"]
        val dataObj = dataElem as? JsonObject
        val rawList = when (dataElem) {
            is JsonArray -> dataElem
            is JsonObject -> dataElem.arr(
                "activity_list",
                "activities",
                "list",
                "results",
                "items",
                "records",
                "messages",
                "feeds",
                "data",
            ) ?: dataElem.values.firstOrNull { it is JsonArray } as? JsonArray
            else -> obj.arr("activity_list", "list", "activities", "results")
        } ?: return ReceivedFeedPage(emptyList(), null, null, false)

        val items = rawList.mapIndexedNotNull { idx, elem ->
            val item = elem as? JsonObject ?: return@mapIndexedNotNull null
            val contentObj = item.obj("content", "activity", "data")
            val id = item.str("id", "activity_id", "courseware_id", "exam_id", "paper_id", "lesson_id")
                ?: contentObj?.str("id", "activity_id", "courseware_id", "exam_id", "paper_id")
                ?: "feed_$idx"
            val classroomId = item.str("classroom_id", "classroomId", "course_id")
                ?: contentObj?.str("classroom_id", "course_id")
                ?: ""
            val courseName = item.str("course_name", "courseName", "classroom_name", "classroomName")
                ?: item.obj("course")?.str("name")
                ?: contentObj?.str("course_name", "classroom_name")
                ?: "雨课堂课程"
            val rawType = item.intVal("type", "activity_type", "leaf_type", "category_type", "msg_type")
                ?: contentObj?.intVal("type", "activity_type", "leaf_type")
                ?: -1
            val typeLabelHint = listOfNotNull(
                item.str("type_name", "activity_type_name", "category", "kind", "module", "tag", "biz_type"),
                contentObj?.str("type_name", "category", "kind", "module", "tag"),
                // Also inspect string `type` when server sends "exam"/"lesson"/"paper" instead of int
                item.str("type", "activity_type")?.takeIf { it.toIntOrNull() == null },
            ).joinToString(" ")
            val title = item.str("title", "name", "courseware_title", "exam_name", "paper_name")
                ?: contentObj?.str("title", "name", "content")
                ?: defaultTitleForFeedType(rawType)
            val subtitle = item.str("subtitle", "description", "summary", "content_text", "teacher_name")
                ?: contentObj?.str("description", "summary")
                ?: defaultSubtitleForFeedType(rawType, courseName)
            val createdMs = parseFlexibleTimestampMs(item, contentObj)
            val kind = classifyFeedKind(
                rawType = rawType,
                typeHint = typeLabelHint,
                title = title,
                subtitle = subtitle,
                item = item,
                nested = contentObj,
            )
            val actionId = item.str("courseware_id", "cards_id", "lesson_id", "exam_id", "paper_id", "quiz_id", "activity_id")
                ?: contentObj?.str("courseware_id", "lesson_id", "exam_id", "paper_id", "activity_id")
                ?: ""

            FeedItem(
                id = id,
                courseName = courseName,
                title = title,
                subtitle = subtitle,
                timeAgo = if (createdMs > 0L) formatRelativeTime(createdMs, nowMs) else "最近",
                isUrgent = kind == FeedKind.LIVE_QUIZ || kind == FeedKind.LIVE_START || kind == FeedKind.EXAM,
                courseId = classroomId,
                kind = kind,
                createdAtMs = createdMs,
                actionId = actionId,
            )
        }

        val nextOffset = dataObj?.intVal("next_offset", "offset", "next_page")
        val lastId = dataObj?.str("last_id", "next_id", "cursor", "prev_id")
            ?: items.lastOrNull()?.id
        val explicitHasMore = dataObj?.boolVal("has_more", "hasMore", "more")
        val hasMore = explicitHasMore ?: (items.isNotEmpty() && (!dataObj?.str("next").isNullOrBlank() || items.size >= 10))
        return ReceivedFeedPage(
            items = items,
            nextOffset = nextOffset,
            lastId = lastId,
            hasMore = hasMore,
        )
    }

    fun parseReceivedActivities(
        root: JsonElement,
        nowMs: Long = System.currentTimeMillis(),
    ): List<FeedItem> = parseReceivedActivitiesPage(root, nowMs).items

    /**
     * Parses BOTH courseware decks (`type=2` / `type=14`) and all chronological course feed items
     * from a single `GET /v2/api/web/logs/learn/{classroomId}` response.
     */
    fun parseLearnLogsBundle(
        root: JsonElement,
        course: Course,
        host: RainHost,
        nowMs: Long = System.currentTimeMillis(),
    ): LearnLogBundle {
        val obj = root as? JsonObject ?: return LearnLogBundle(emptyList(), emptyList(), null, false)
        val dataObj = obj.obj("data") ?: obj
        val rawList = dataObj.arr("activities", "list", "items", "activity_list")
            ?: (obj["data"] as? JsonArray)
            ?: return LearnLogBundle(emptyList(), emptyList(), null, false)

        val prevId = dataObj.longVal("prev_id", "prevId")
        val classroomId = course.classroomId.ifBlank { course.id }
        val decks = mutableListOf<CoursewareDeck>()
        val feedItems = mutableListOf<FeedItem>()

        rawList.forEachIndexed { idx, elem ->
            val item = elem as? JsonObject ?: return@forEachIndexed
            val rawType = item.intVal("type", "leaf_type", "activity_type") ?: -1
            val remoteId = if (rawType == 14) {
                item.str("lesson_id", "courseware_id", "activity_id", "id")
            } else {
                item.str("courseware_id", "cards_id", "card_id", "lesson_id", "activity_id", "id")
            } ?: "log_${classroomId}_$idx"
            val title = item.str("title", "name", "courseware_title")
                ?.takeIf { it.isNotBlank() }
                ?: defaultTitleForFeedType(rawType)
            val createdMs = parseFlexibleTimestampMs(item, null)
            val pageCount = item.intVal("count", "slide_count", "slides_count", "page_count", "total") ?: 0
            val problemCount = item.intVal("problem_count", "problems_count", "quiz_count") ?: 0
            val completeStatus = item.intVal("complete_status", "finish_status", "status", "attendance")
            val attended = item.boolVal("attended", "is_attended")
                ?: (completeStatus == null || completeStatus > 0)
            val coverUrl = normalizeImageUrl(item.str("cover", "thumbnail", "image"), host)

            val kind = classifyFeedKind(
                rawType = rawType,
                typeHint = item.str("type_name", "category", "tag").orEmpty(),
                title = title,
                subtitle = item.str("subtitle", "description", "summary").orEmpty(),
                item = item,
                nested = null,
            )
            val subtitle = buildString {
                val desc = item.str("subtitle", "description", "summary", "content_text")
                if (!desc.isNullOrBlank()) {
                    append(desc)
                } else {
                    append(course.teacher)
                    if (pageCount > 0) append(" · $pageCount 页")
                    if (problemCount > 0) append(" · $problemCount 题")
                    if (isEmpty() || toString() == course.teacher) {
                        append(" · ${kind.label}")
                    }
                }
            }

            feedItems += FeedItem(
                id = "log_${classroomId}_${rawType}_$remoteId",
                courseName = course.name,
                title = title,
                subtitle = subtitle,
                timeAgo = if (createdMs > 0L) formatRelativeTime(createdMs, nowMs) else "最近",
                isUrgent = kind == FeedKind.LIVE_QUIZ || kind == FeedKind.LIVE_START,
                courseId = classroomId,
                kind = kind,
                createdAtMs = createdMs,
                actionId = remoteId,
            )

            val deckSource = when (rawType) {
                2 -> DeckSource.CLASS_CARD
                14 -> DeckSource.HISTORY_ARCHIVE
                else -> null
            }
            if (deckSource != null) {
                decks += CoursewareDeck(
                    id = "${classroomId}_${deckSource.name.lowercase()}_$remoteId",
                    courseId = classroomId,
                    courseName = course.name,
                    title = title,
                    pageCount = pageCount,
                    problemCount = problemCount,
                    source = deckSource,
                    badge = deckSource.label,
                    isExportedPdf = false,
                    dedupSavedPages = 0,
                    dateLabel = if (createdMs > 0L) formatShortDate(createdMs) else "",
                    attended = attended,
                    classroomId = classroomId,
                    remoteCardId = remoteId,
                    coverUrl = coverUrl,
                    createdAtMs = createdMs,
                )
            }
        }

        val hasMore = prevId != null && prevId > 0L && rawList.isNotEmpty()
        val uniqueDecks = decks.distinctBy { it.id }
        val uniqueFeeds = feedItems.distinctBy { it.id }
        return LearnLogBundle(
            decks = uniqueDecks,
            feedItems = uniqueFeeds,
            prevId = prevId,
            hasMore = hasMore,
        )
    }

    fun parseLearnLogsDecks(
        root: JsonElement,
        course: Course,
        host: RainHost,
    ): LearnLogsPage {
        val bundle = parseLearnLogsBundle(root, course, host)
        return LearnLogsPage(
            decks = bundle.decks,
            prevId = bundle.prevId,
            hasMore = bundle.hasMore,
        )
    }

    fun parseCardDetListSlides(
        root: JsonElement,
        deck: CoursewareDeck,
        host: RainHost,
        baseUrlOverride: String? = null,
    ): List<SlideItem> {
        val obj = root as? JsonObject ?: return emptyList()
        val dataObj = obj.obj("data") ?: obj
        val slidesArray = dataObj.arr("Slides", "slides", "list", "cards")
            ?: obj.arr("Slides", "slides")
            ?: (obj["data"] as? JsonArray)
            ?: return emptyList()

        val accentHex = accentColorForKey(deck.classroomId.ifBlank { deck.courseId })

        return slidesArray.mapIndexedNotNull { idx, elem ->
            val slideObj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val pageIndex = slideObj.intVal("Index", "index", "PageIndex", "page_index") ?: (idx + 1)
            val imageUrl = normalizeImageUrl(
                raw = slideObj.str("Cover", "cover", "CoverAlt", "cover_alt", "Image", "image", "image_url", "url"),
                host = host,
                baseUrlOverride = baseUrlOverride,
            )
            val thumbnailUrl = normalizeImageUrl(
                raw = slideObj.str("Thumbnail", "thumbnail", "Thumb", "thumb"),
                host = host,
                baseUrlOverride = baseUrlOverride,
            ) ?: imageUrl
            val width = (slideObj.intVal("Width", "width") ?: 1920).coerceAtLeast(320)
            val height = (slideObj.intVal("Height", "height") ?: 1080).coerceAtLeast(180)
            val problemObj = slideObj.obj("Problem", "problem")
            val problemId = problemObj?.str("ProblemID", "problem_id", "ProblemId", "problemId", "id")
                ?: slideObj.str("ProblemID", "problem_id", "problemId")
            val hasProblem = problemObj != null || !problemId.isNullOrBlank()

            val extractedLines = extractShapeTexts(slideObj)
            val title = extractedLines.firstOrNull()?.take(48)
                ?: problemObj?.str("Body", "body", "title")?.take(48)
                ?: "${deck.title} · 第 $pageIndex 页"
            val subtitle = extractedLines.getOrNull(1)?.take(80)
                ?: if (hasProblem) "随堂题目页 · 支持双指缩放查看高清原图" else "第 $pageIndex 页 · 课件原画质画面"
            val bullets = extractedLines.drop(2).take(4)

            if (imageUrl == null && extractedLines.isEmpty() && !hasProblem) {
                return@mapIndexedNotNull null
            }

            SlideItem(
                id = "${deck.id}_p$pageIndex",
                pageIndex = pageIndex,
                title = title,
                subtitle = subtitle,
                bulletPoints = bullets,
                accentHex = accentHex,
                visualKind = if (hasProblem) SlideVisualKind.GRAPH_QUIZ else SlideVisualKind.CONCEPT_FLOW,
                hasProblem = hasProblem,
                problemId = problemId,
                imageUrl = imageUrl,
                thumbnailUrl = thumbnailUrl,
                width = width,
                height = height,
            )
        }.let { parsed ->
            normalizeUniqueSlides(deck.id, parsed)
        }
    }

    /**
     * Parses `GET /api/v3/lesson-summary/student?lesson_id={id}` (and similar historical summary
     * payloads) to discover presentation IDs and any directly embedded slide arrays.
     */
    fun parseHistoryLessonSummary(
        root: JsonElement,
        deck: CoursewareDeck,
        host: RainHost,
        baseUrlOverride: String? = null,
    ): HistoryLessonSummaryDto {
        val lessonId = deck.remoteCardId.ifBlank { deck.id }
        val obj = root as? JsonObject ?: return HistoryLessonSummaryDto(lessonId, emptyList(), emptyList())
        val dataObj = obj.obj("data") ?: obj
        val presentationIds = LinkedHashSet<String>()
        val embeddedSlides = mutableListOf<SlideItem>()

        fun collectPresentationArray(arr: JsonArray?) {
            arr?.forEach { elem ->
                when (elem) {
                    is JsonPrimitive -> elem.content.trim().takeIf { it.isNotBlank() && it != "null" }?.let { presentationIds += it }
                    is JsonObject -> {
                        elem.str("id", "presentation_id", "presentationId", "pres", "cid")?.let { presentationIds += it }
                        val nestedSlides = parseCardDetListSlides(elem, deck, host, baseUrlOverride)
                        if (nestedSlides.isNotEmpty()) {
                            embeddedSlides += nestedSlides
                        }
                    }
                    else -> Unit
                }
            }
        }

        collectPresentationArray(
            dataObj.arr("presentations", "presentationList", "presentation_list", "presentationIds", "presentation_ids"),
        )
        dataObj.str("presentation_id", "presentationId", "presentation")?.let { presentationIds += it }

        // Also inspect lesson timeline entries (`{ type: "slide", pres: "...", ... }`)
        dataObj.arr("timeline", "Timeline", "events")?.forEach { elem ->
            val ev = elem as? JsonObject ?: return@forEach
            ev.str("pres", "presentation", "presentation_id", "presentationId")?.let { presentationIds += it }
        }

        // Check if slides are directly embedded at top-level data
        if (embeddedSlides.isEmpty()) {
            val directSlides = parseCardDetListSlides(root, deck, host, baseUrlOverride)
            if (directSlides.isNotEmpty()) {
                embeddedSlides += directSlides
            }
        }

        val normalizedSlides = reindexSlides(deck.id, embeddedSlides)
        return HistoryLessonSummaryDto(
            lessonId = lessonId,
            presentationIds = presentationIds.toList(),
            embeddedSlides = normalizedSlides,
        )
    }

    /**
     * Unified defensive parser for ANY Rain Classroom slide deck JSON payload (`presentation/fetch`,
     * `lesson-summary/student/presentation`, `lessonafter/presentation`, `cards/detlist`, or
     * intercepted headless SPA responses).
     */
    fun parseAnyPresentationSlides(
        root: JsonElement,
        deck: CoursewareDeck,
        host: RainHost,
        baseUrlOverride: String? = null,
    ): List<SlideItem> {
        val summary = parseHistoryLessonSummary(root, deck, host, baseUrlOverride)
        if (summary.embeddedSlides.isNotEmpty()) {
            return summary.embeddedSlides
        }
        val direct = parseCardDetListSlides(root, deck, host, baseUrlOverride)
        if (direct.isNotEmpty()) {
            return reindexSlides(deck.id, direct)
        }
        val snapshot = parsePresentationFetch(
            root = root,
            lessonId = deck.remoteCardId.ifBlank { deck.id },
            classroomId = deck.classroomId.ifBlank { deck.courseId },
            courseName = deck.courseName,
            presentationId = deck.remoteCardId.ifBlank { deck.id },
            host = host,
            baseUrlOverride = baseUrlOverride,
        )
        return reindexSlides(deck.id, snapshot.slides)
    }

    fun reindexSlides(deckId: String, slides: List<SlideItem>): List<SlideItem> {
        if (slides.isEmpty()) return emptyList()
        return slides.mapIndexed { idx, s ->
            val page = idx + 1
            s.copy(
                id = "${deckId}_p$page",
                pageIndex = page,
            )
        }
    }

    /**
     * Guarantees every slide has a positive, unique `pageIndex` and a unique non-blank `id`
     * (preventing Room composite-key collisions and Compose `LazyColumn`/`LazyVerticalGrid`
     * duplicate-key crashes when upstream Rain Classroom payloads omit or repeat `Index`).
     * Valid distinct `pageIndex` values are preserved in ascending order; duplicated or
     * non-positive entries are re-assigned sequentially without dropping slides.
     */
    fun normalizeUniqueSlides(deckId: String, slides: List<SlideItem>): List<SlideItem> {
        if (slides.isEmpty()) return emptyList()
        val sorted = slides.withIndex()
            .sortedWith(
                compareBy<IndexedValue<SlideItem>>(
                    { if (it.value.pageIndex > 0) it.value.pageIndex else Int.MAX_VALUE },
                    { it.index },
                ),
            )
            .map { it.value }
        val usedPages = HashSet<Int>(sorted.size)
        val usedIds = HashSet<String>(sorted.size)
        var nextFallbackPage = 1
        return sorted.map { slide ->
            val resolvedPage = if (slide.pageIndex > 0 && usedPages.add(slide.pageIndex)) {
                slide.pageIndex
            } else {
                while (!usedPages.add(nextFallbackPage)) {
                    nextFallbackPage++
                }
                nextFallbackPage++
            }
            val baseId = slide.id.trim().ifBlank { "${deckId}_p$resolvedPage" }
            val resolvedId = if (usedIds.add(baseId)) {
                baseId
            } else {
                var candidate = "${deckId}_p$resolvedPage"
                var suffix = 2
                while (!usedIds.add(candidate)) {
                    candidate = "${deckId}_p${resolvedPage}_$suffix"
                    suffix++
                }
                candidate
            }
            if (resolvedId == slide.id && resolvedPage == slide.pageIndex) {
                slide
            } else {
                slide.copy(id = resolvedId, pageIndex = resolvedPage)
            }
        }
    }

    fun parseCheckinResponse(
        root: JsonElement,
        setAuthHeader: String?,
    ): LessonCheckinDto? {
        val obj = root as? JsonObject ?: return null
        val data = obj.obj("data") ?: obj
        val lessonToken = data.str("lessonToken", "lesson_token", "token") ?: ""
        val authToken = setAuthHeader?.trim().orEmpty()
            .ifBlank { data.str("auth", "authorization", "jwt", "access_token") ?: "" }
        val identityId = data.str("identityId", "identity_id") ?: ""
        val userId = data.str("userId", "user_id", "uid") ?: ""
        if (lessonToken.isBlank() && authToken.isBlank()) return null
        return LessonCheckinDto(
            lessonToken = lessonToken,
            authToken = authToken,
            identityId = identityId,
            userId = userId,
        )
    }

    /**
     * Parses `GET /api/v3/lesson/presentation/fetch?presentation_id={pid}` into full [SlideItem]s
     * and embedded [ClassroomProblem]s across all Rain Classroom v3 question types.
     */
    fun parsePresentationFetch(
        root: JsonElement,
        lessonId: String,
        classroomId: String,
        courseName: String,
        presentationId: String,
        host: RainHost,
        baseUrlOverride: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): LivePresentationSnapshot {
        val obj = root as? JsonObject
        val dataObj = obj?.obj("data") ?: obj
        val resolvedPid = dataObj?.str("id", "presentation_id", "presentationId")
            ?.takeIf { it.isNotBlank() }
            ?: presentationId
        val title = dataObj?.str("title", "name", "presentation_title")
            ?.takeIf { it.isNotBlank() }
            ?: "$courseName · 实时课堂课件"
        val defaultWidth = (dataObj?.intVal("width", "Width") ?: 1920).coerceAtLeast(320)
        val defaultHeight = (dataObj?.intVal("height", "Height") ?: 1080).coerceAtLeast(180)
        val slidesArray = dataObj?.arr("slides", "Slides", "list")
            ?: obj?.arr("slides", "Slides")
            ?: JsonArray(emptyList())

        val accentHex = accentColorForKey(classroomId.ifBlank { lessonId })
        val slides = mutableListOf<SlideItem>()
        val problems = mutableListOf<ClassroomProblem>()

        slidesArray.forEachIndexed { idx, elem ->
            val slideObj = elem as? JsonObject ?: return@forEachIndexed
            val pageIndex = slideObj.intVal("index", "Index", "pageIndex", "page_index") ?: (idx + 1)
            val slideId = slideObj.str("id", "slideId", "slide_id") ?: "${resolvedPid}_p$pageIndex"
            val imageUrl = normalizeImageUrl(
                raw = slideObj.str("cover", "Cover", "coverAlt", "cover_alt", "image", "Image", "url"),
                host = host,
                baseUrlOverride = baseUrlOverride,
            )
            val thumbnailUrl = normalizeImageUrl(
                raw = slideObj.str("thumbnail", "Thumbnail", "thumb", "Thumb"),
                host = host,
                baseUrlOverride = baseUrlOverride,
            ) ?: imageUrl
            val width = (slideObj.intVal("width", "Width") ?: defaultWidth).coerceAtLeast(320)
            val height = (slideObj.intVal("height", "Height") ?: defaultHeight).coerceAtLeast(180)

            val problemObj = slideObj.obj("problem", "Problem")
            val parsedProblem = if (problemObj != null) {
                parseProblemObject(
                    probObj = problemObj,
                    slideIndex = pageIndex,
                    presentationId = resolvedPid,
                    unlockedAtMs = nowMs,
                    fallbackLimitSeconds = 0,
                )
            } else {
                null
            }
            if (parsedProblem != null) {
                problems += parsedProblem
            }
            val hasProblem = parsedProblem != null || !slideObj.str("problemId", "problem_id", "ProblemID").isNullOrBlank()
            val extractedLines = extractShapeTexts(slideObj)
            val slideTitle = extractedLines.firstOrNull()?.take(56)
                ?: parsedProblem?.body?.take(56)
                ?: "$title · 第 $pageIndex 页"
            val slideSubtitle = extractedLines.getOrNull(1)?.take(88)
                ?: if (parsedProblem != null) {
                    "${parsedProblem.type.label} · ${formatScoreLabel(parsedProblem.score)}"
                } else {
                    "第 $pageIndex 页 · 实时课堂同步画面"
                }
            val bullets = extractedLines.drop(2).take(4)

            slides += SlideItem(
                id = slideId,
                pageIndex = pageIndex,
                title = slideTitle,
                subtitle = slideSubtitle,
                bulletPoints = bullets,
                accentHex = accentHex,
                visualKind = if (hasProblem) SlideVisualKind.GRAPH_QUIZ else SlideVisualKind.CONCEPT_FLOW,
                hasProblem = hasProblem,
                problemId = parsedProblem?.problemId ?: slideObj.str("problemId", "problem_id", "ProblemID"),
                imageUrl = imageUrl,
                thumbnailUrl = thumbnailUrl,
                width = width,
                height = height,
            )
        }

        return LivePresentationSnapshot(
            lessonId = lessonId,
            classroomId = classroomId,
            courseName = courseName,
            presentationId = resolvedPid,
            title = title,
            slides = normalizeUniqueSlides(resolvedPid, slides),
            problems = problems.sortedBy { it.slideIndex },
            fetchedAtMs = nowMs,
        )
    }

    fun parseProblemObject(
        probObj: JsonObject,
        slideIndex: Int,
        presentationId: String = "",
        unlockedAtMs: Long = System.currentTimeMillis(),
        fallbackLimitSeconds: Int = 60,
    ): ClassroomProblem? {
        val problemId = probObj.str("problemId", "problem_id", "ProblemID", "id")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val rawOptions = probObj.arr("options", "Options", "choices", "Choices")
        val parsedOptions = rawOptions?.mapIndexedNotNull { idx, elem ->
            val optObj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val key = optObj.str("key", "Key", "label", "id")
                ?: ('A' + idx).toString()
            val value = optObj.str("value", "Value", "text", "Text", "content") ?: ""
            ProblemOption(key = key, text = value.ifBlank { "选项 $key" })
        }.orEmpty()

        val rawTypeInt = probObj.intVal("problemType", "problem_type", "ProblemType", "type", "Type")
        val rawTypeName = probObj.str("type", "Type", "problemTypeName", "type_name")
            ?.takeIf { it.toIntOrNull() == null }
        val qType = QuestionType.fromRainClassroom(
            rawType = rawTypeInt,
            rawTypeName = rawTypeName,
            options = parsedOptions,
        )

        val finalOptions = when {
            parsedOptions.isNotEmpty() -> parsedOptions
            qType == QuestionType.JUDGE -> listOf(
                ProblemOption("true", "正确"),
                ProblemOption("false", "错误"),
            )
            qType == QuestionType.SINGLE || qType == QuestionType.MULTIPLE || qType == QuestionType.VOTE -> listOf(
                ProblemOption("A", "选项 A"),
                ProblemOption("B", "选项 B"),
                ProblemOption("C", "选项 C"),
                ProblemOption("D", "选项 D"),
            )
            else -> emptyList()
        }

        val body = probObj.str("body", "Body", "title", "stem", "content")
            ?.takeIf { it.isNotBlank() }
            ?: "第 $slideIndex 页随堂${qType.label}（请结合上方 PPT 画面作答）"

        val rawScore = probObj.doubleVal("score", "Score") ?: 1.0
        val normalizedScore = when {
            rawScore <= 0.0 -> 0.0
            rawScore >= 50.0 && rawScore % 10.0 == 0.0 -> rawScore / 100.0
            else -> rawScore
        }

        val blanksArr = probObj.arr("blanks", "Blanks", "answers", "Answers")
        val blankCount = if (qType == QuestionType.FILL) {
            val fromArray = blanksArr?.size?.takeIf { it > 0 }
            val fromBodyMarkers = Regex("\\[填空\\d*]|_{2,}|（\\s*）|\\(\\s*\\)").findAll(body).count()
                .takeIf { it > 0 }
            (fromArray ?: fromBodyMarkers ?: 1).coerceIn(1, 12)
        } else {
            1
        }

        val limit = probObj.intVal("limit", "limitSeconds", "limit_seconds", "timeLimit")
            ?: fallbackLimitSeconds
        val isAnonymous = probObj.boolVal("anonymous", "isAnonymous", "is_anonymous") == true
        val maxSelections = probObj.intVal("maxSelections", "max_selections", "pollingCount")
        val submittedList = extractSubmittedAnswers(probObj)

        return ClassroomProblem(
            problemId = problemId,
            slideIndex = slideIndex,
            type = qType,
            score = normalizedScore,
            body = body,
            options = finalOptions,
            unlockedAtMs = unlockedAtMs,
            limitSeconds = limit,
            submittedAnswer = submittedList,
            blankCount = blankCount,
            isAnonymous = isAnonymous,
            presentationId = presentationId,
            submittedAtMs = if (submittedList.isNotEmpty()) unlockedAtMs else null,
            maxSelections = maxSelections,
            rawProblemType = rawTypeInt ?: qType.classroomCode,
        )
    }

    /**
     * Builds the verified Rain Classroom v3 `result` JSON value for each [QuestionType]:
     * - SINGLE / MULTIPLE / JUDGE / VOTE -> JSON array of option keys `["A", ...]`
     * - FILL -> JSON object `{"1": "ans1", "2": "ans2"}`
     * - SUBJECTIVE -> JSON object `{"content": "text", "pics": []}`
     */
    fun buildAnswerResultElement(payload: ProblemAnswerPayload): JsonElement = when (payload.questionType) {
        QuestionType.SINGLE, QuestionType.JUDGE -> {
            val key = payload.selectedKeys.firstOrNull { it.isNotBlank() }.orEmpty()
            JsonArray(if (key.isNotEmpty()) listOf(JsonPrimitive(key)) else emptyList())
        }
        QuestionType.MULTIPLE, QuestionType.VOTE -> {
            JsonArray(payload.selectedKeys.filter { it.isNotBlank() }.distinct().sorted().map { JsonPrimitive(it) })
        }
        QuestionType.FILL -> {
            val map = LinkedHashMap<String, JsonElement>()
            payload.fillBlanks.forEachIndexed { idx, value ->
                map[(idx + 1).toString()] = JsonPrimitive(value.trim())
            }
            JsonObject(map)
        }
        QuestionType.SUBJECTIVE -> {
            JsonObject(
                mapOf(
                    "content" to JsonPrimitive(payload.subjectiveText.trim()),
                    "pics" to JsonArray(emptyList()),
                ),
            )
        }
    }

    fun buildAnswerRequestBody(
        payload: ProblemAnswerPayload,
        dtMs: Long,
    ): JsonObject = JsonObject(
        mapOf(
            "problemId" to JsonPrimitive(payload.problemId),
            "problemType" to JsonPrimitive(payload.rawProblemType),
            "dt" to JsonPrimitive(dtMs),
            "result" to buildAnswerResultElement(payload),
        ),
    )

    fun buildRetryRequestBody(
        payload: ProblemAnswerPayload,
        dtMs: Long,
    ): JsonObject = JsonObject(
        mapOf(
            "problems" to JsonArray(
                listOf(buildAnswerRequestBody(payload, dtMs)),
            ),
        ),
    )

    private fun extractSubmittedAnswers(probObj: JsonObject): List<String> {
        val resultElem = probObj["result"] ?: probObj["myAnswer"] ?: probObj["my_answer"] ?: return emptyList()
        return when (resultElem) {
            is JsonArray -> resultElem.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
            is JsonObject -> {
                val content = resultElem.str("content")
                if (!content.isNullOrBlank()) {
                    listOf(content)
                } else {
                    resultElem.entries
                        .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                        .mapNotNull { (_, v) -> (v as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
                }
            }
            is JsonPrimitive -> listOfNotNull(resultElem.content.takeIf { it.isNotBlank() })
        }
    }

    private fun formatScoreLabel(score: Double): String =
        if (score <= 0.0) "不计分"
        else if (score % 1.0 == 0.0) "${score.toInt()}分"
        else "${score}分"

    fun normalizeImageUrl(
        raw: String?,
        host: RainHost,
        baseUrlOverride: String? = null,
    ): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val overrideBase = baseUrlOverride?.trim()?.trimEnd('/')?.takeIf { it.isNotBlank() }
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> {
                if (isLocalOrPrivateHttpUrl(trimmed)) trimmed else "https://" + trimmed.removePrefix("http://")
            }
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> {
                if (overrideBase != null) "$overrideBase$trimmed" else "https://${host.host}$trimmed"
            }
            else -> "https://$trimmed"
        }
    }

    private fun isLocalOrPrivateHttpUrl(url: String): Boolean {
        val hostPart = url.removePrefix("http://").removePrefix("HTTP://")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
        return hostPart == "localhost" ||
            hostPart == "127.0.0.1" ||
            hostPart == "10.0.2.2" ||
            hostPart.startsWith("192.168.") ||
            hostPart.startsWith("10.") ||
            hostPart.matches(Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\..*"))
    }

    private fun extractShapeTexts(slideObj: JsonObject): List<String> {
        val shapes = slideObj.arr("Shapes", "shapes") ?: return emptyList()
        val lines = mutableListOf<String>()
        shapes.forEach { shapeElem ->
            val shape = shapeElem as? JsonObject ?: return@forEach
            val directText = shape.str("Text", "text")?.trim()
            if (!directText.isNullOrBlank()) {
                lines += directText
            }
            val paragraphs = shape.arr("Paragraphs", "paragraphs") ?: return@forEach
            paragraphs.forEach { paraElem ->
                val para = paraElem as? JsonObject ?: return@forEach
                val paraLines = para.arr("Lines", "lines") ?: return@forEach
                paraLines.forEach { lineElem ->
                    val lineObj = lineElem as? JsonObject ?: return@forEach
                    val texts = lineObj.arr("Texts", "texts") ?: return@forEach
                    val joined = texts.mapNotNull { t ->
                        (t as? JsonObject)?.str("Text", "text")
                    }.joinToString("").trim()
                    if (joined.isNotBlank()) {
                        lines += joined
                    }
                }
            }
        }
        return lines.distinct()
    }

    private fun parseFlexibleTimestampMs(item: JsonObject, nested: JsonObject?): Long {
        val numeric = item.longVal("create_time", "created_at", "time", "start_time", "update_time", "publish_time")
            ?: nested?.longVal("create_time", "created_at", "time", "start_time")
        val normalized = ProblemTiming.normalizeTimestampMs(numeric)
        if (normalized != null) return normalized

        val rawStr = item.str("create_time", "created_at", "time", "start_time", "update_time")
            ?: nested?.str("create_time", "created_at", "time")
            ?: return 0L
        return runCatching { Instant.parse(rawStr).toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(rawStr.replace('T', ' ').take(19), sqlDateTimeFormatter)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
            ?: 0L
    }

    private fun classifyFeedKind(
        rawType: Int,
        typeHint: String,
        title: String,
        subtitle: String,
        item: JsonObject,
        nested: JsonObject?,
    ): FeedKind {
        val hintLower = typeHint.lowercase()
        val combinedText = "$title $subtitle"

        // 1. Explicit string category / tag / biz_type cues
        when {
            hintLower.contains("exam") || hintLower.contains("考试") -> return FeedKind.EXAM
            hintLower.contains("paper") || hintLower.contains("quiz") || hintLower.contains("试卷") -> return FeedKind.PAPER
            hintLower.contains("lesson") || hintLower.contains("live") || hintLower.contains("课堂") -> return FeedKind.LIVE_START
            hintLower.contains("courseware") || hintLower.contains("slide") || hintLower.contains("ppt") || hintLower.contains("课件") -> return FeedKind.COURSEWARE
            hintLower.contains("homework") || hintLower.contains("assignment") || hintLower.contains("作业") -> return FeedKind.ASSIGNMENT
            hintLower.contains("announcement") || hintLower.contains("notice") || hintLower.contains("公告") -> return FeedKind.ANNOUNCEMENT
            hintLower.contains("checkin") || hintLower.contains("签到") -> return FeedKind.CHECKIN
        }

        // 2. Verified Rain Classroom numeric `type` / `actype` mapping
        when (rawType) {
            14 -> return FeedKind.LIVE_START
            2 -> return FeedKind.COURSEWARE
            5 -> return FeedKind.EXAM
            3, 4 -> return if (combinedText.contains("考试")) FeedKind.EXAM else FeedKind.PAPER
            15 -> return if (combinedText.contains("随堂") || combinedText.contains("测验")) FeedKind.LIVE_QUIZ else FeedKind.ANNOUNCEMENT
            6, 9, 10 -> return if (combinedText.contains("作业")) FeedKind.ASSIGNMENT else FeedKind.ANNOUNCEMENT
            12, 13, 19, 20 -> return when {
                combinedText.contains("考试") -> FeedKind.EXAM
                combinedText.contains("试卷") -> FeedKind.PAPER
                else -> FeedKind.ASSIGNMENT
            }
            17 -> return FeedKind.COURSEWARE
        }

        // 3. Dedicated ID cues on payload objects
        if (item.str("exam_id") != null || nested?.str("exam_id") != null) return FeedKind.EXAM
        if (item.str("paper_id", "quiz_id") != null || nested?.str("paper_id", "quiz_id") != null) return FeedKind.PAPER
        if (item.str("lesson_id") != null || nested?.str("lesson_id") != null) return FeedKind.LIVE_START
        if (item.str("cards_id") != null || nested?.str("cards_id") != null) return FeedKind.COURSEWARE

        // 4. Title / subtitle semantic fallback
        return when {
            combinedText.contains("签到") -> FeedKind.CHECKIN
            combinedText.contains("考试") || combinedText.contains("期中") || combinedText.contains("期末") -> FeedKind.EXAM
            combinedText.contains("试卷") || combinedText.contains("测试卷") || combinedText.contains("小测") -> FeedKind.PAPER
            combinedText.contains("随堂测验") || combinedText.contains("随堂练习") || combinedText.contains("习题") -> FeedKind.LIVE_QUIZ
            combinedText.contains("上课") || combinedText.contains("授课") || combinedText.contains("课堂") || combinedText.contains("直播") -> FeedKind.LIVE_START
            combinedText.contains("公告") || combinedText.contains("通知") -> FeedKind.ANNOUNCEMENT
            combinedText.contains("作业") -> FeedKind.ASSIGNMENT
            else -> FeedKind.COURSEWARE
        }
    }

    private fun defaultTitleForFeedType(type: Int): String = when (type) {
        2 -> "老师上传了新课件"
        3, 4 -> "新试卷已发布"
        5 -> "考试通知"
        14 -> "课堂授课动态"
        15 -> "课程公告"
        17 -> "学习资料更新"
        9, 10 -> "课程公告"
        6, 12, 13, 19 -> "课后作业更新"
        else -> "课程学习动态"
    }

    private fun defaultSubtitleForFeedType(type: Int, courseName: String): String = when (type) {
        2 -> "点击进入「$courseName」原画质课件阅读"
        3, 4 -> "「$courseName」发布了新试卷"
        5 -> "「$courseName」考试安排与状态"
        14 -> "点击查看「$courseName」课堂与课件记录"
        else -> "来自「$courseName」的最新课程通知"
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "刚刚"
            diffSec < 3600L -> "${diffSec / 60L} 分钟前"
            diffSec < 86_400L -> "${diffSec / 3600L} 小时前"
            diffSec < 7 * 86_400L -> "${diffSec / 86_400L} 天前"
            else -> formatShortDate(timestampMs)
        }
    }

    fun formatShortDate(timestampMs: Long): String = runCatching {
        dateLabelFormatter.format(Instant.ofEpochMilli(timestampMs))
    }.getOrDefault("")

    fun accentColorForKey(key: String): Long =
        courseAccentPalette[(key.hashCode() and 0x7fffffff) % courseAccentPalette.size]
}

private fun JsonObject.str(vararg keys: String): String? {
    for (k in keys) {
        val elem = this[k] ?: continue
        if (elem is JsonNull) continue
        val prim = elem as? JsonPrimitive ?: continue
        val content = prim.content
        if (content.isNotBlank() && !content.equals("null", ignoreCase = true)) {
            return content
        }
    }
    return null
}

private fun JsonObject.intVal(vararg keys: String): Int? =
    str(*keys)?.toDoubleOrNull()?.toInt()

private fun JsonObject.doubleVal(vararg keys: String): Double? =
    str(*keys)?.toDoubleOrNull()

private fun JsonObject.longVal(vararg keys: String): Long? =
    str(*keys)?.toDoubleOrNull()?.toLong()

private fun JsonObject.boolVal(vararg keys: String): Boolean? {
    val raw = str(*keys)?.lowercase() ?: return null
    return when (raw) {
        "true", "1" -> true
        "false", "0" -> false
        else -> null
    }
}

private fun JsonObject.obj(vararg keys: String): JsonObject? {
    for (k in keys) {
        val elem = this[k] as? JsonObject
        if (elem != null) return elem
    }
    return null
}

private fun JsonObject.arr(vararg keys: String): JsonArray? {
    for (k in keys) {
        val elem = this[k] as? JsonArray
        if (elem != null) return elem
    }
    return null
}
