package com.rainclass.pro.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainIconTile
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSectionHeader
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTextActionButton
import com.rainclass.pro.core.designsystem.components.RainThinProgressBar
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.rainGroup
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.DeckTitleFormatter
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.rainHeading
import com.rainclass.pro.core.designsystem.foundation.rememberBottomNavContentPadding
import com.rainclass.pro.core.designsystem.foundation.rememberNavigationBarBottomPadding
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.designsystem.theme.TabularNumericTextStyle
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.PdfExportTask
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind
import com.rainclass.pro.core.pdf.PdfShareHelper
import com.rainclass.pro.ui.RainClassUiState
import com.rainclass.pro.ui.components.CourseTeacherAvatar
import com.rainclass.pro.ui.components.SlideThumbnailContent
import com.rainclass.pro.ui.components.StackedSlideCoverPreview
import com.rainclass.pro.ui.deckPreviewCacheKey
import com.rainclass.pro.ui.readingOwner
import kotlinx.coroutines.delay
import java.text.Normalizer
import java.util.Locale

private val CHAPTER_NUMBER_REGEX = Regex("""^(?:0?(\d+))\b|第\s*(\d+)\s*章""")

/**
 * Normalizes query and indexed labels using Unicode NFKC so full-width digits/punctuation
 * (e.g. `０４` or `（Ａ）`) match ASCII `04` / `(A)` seamlessly.
 */
internal fun normalizeCoursewareSearchText(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFKC)
        .trim()
        .lowercase(Locale.ROOT)

internal fun matchesCourseSearch(course: Course, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    val cleanTitle = CourseDisplayFormatter.format(
        rawName = course.name,
        rawClassName = course.className,
        rawTermName = course.termName,
    ).displayTitle
    return normalizeCoursewareSearchText(course.name).contains(normalizedQuery) ||
        normalizeCoursewareSearchText(cleanTitle).contains(normalizedQuery) ||
        normalizeCoursewareSearchText(course.teacher).contains(normalizedQuery)
}

internal fun matchesDeckSearch(deck: CoursewareDeck, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    if (normalizeCoursewareSearchText(deck.title).contains(normalizedQuery)) return true
    if (normalizeCoursewareSearchText(deck.courseName).contains(normalizedQuery)) return true
    val chapterNum = extractDeckChapterNumber(deck.title)
    if (chapterNum != null) {
        val padded = chapterNum.toString().padStart(2, '0')
        if (padded.contains(normalizedQuery) || "第${chapterNum}章".contains(normalizedQuery)) return true
    }
    return false
}

internal fun extractDeckChapterNumber(rawTitle: String): Int? {
    val normalized = Normalizer.normalize(rawTitle.trim(), Normalizer.Form.NFKC)
    val match = CHAPTER_NUMBER_REGEX.find(normalized) ?: return null
    val raw = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
        ?: match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
        ?: return null
    return raw.toIntOrNull()
}

private fun cleanDeckChapterBodyTitle(rawTitle: String, courseName: String): String {
    val formatted = DeckTitleFormatter.format(rawTitle = rawTitle, courseName = courseName).displayTitle
    val stripped = formatted
        .replace(Regex("""^\s*0?\d+\s+"""), "")
        .replace(Regex("""^\s*第\s*\d+\s*章[\s·:：-]*"""), "")
        .trim()
    return stripped.ifBlank { formatted }
}

private fun shortCoverCourseTag(courseName: String): String {
    val base = CourseDisplayFormatter.format(courseName).displayTitle
        .replace(Regex("""\s*[（(][^)）]*[)）]"""), "")
        .trim()
    return if (base.length <= 4) base else base.take(4)
}

/**
 * Level-1 Courseware Hub (Apple Scheme A):
 * - Clean `课件` h1 header + right blue text download action (`已下载 N`)
 * - 49dp surface search input with NFKC full/half-width matching & auto-IME dismiss
 * - Borderless Continue Reading card with 16:9 slide preview, page progress, and 4dp thin bar
 * - Edge-to-edge hairline grouped course list with folder icon tiles
 */
@Composable
fun CoursewareHubScreen(
    state: RainClassUiState,
    onOpenCourseDecks: (String) -> Unit,
    onOpenReader: (CoursewareDeck) -> Unit,
    onOpenDownloads: () -> Unit = {},
    onCancelPdfExport: () -> Unit,
    onSharePdf: (uri: String, fileName: String) -> Unit = { _, _ -> },
    onOpenPdf: (uri: String) -> Unit = {},
    activeSharedCourseId: String? = null,
    isTabActive: Boolean = true,
    useSideNavRail: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val downloadedCountTotal = state.downloadedDecks.size
    val totalDecks = state.decks.size
    val showExportBanner = state.pdfTask.isRunning ||
        state.pdfTask.lastExportedUri.isNotBlank() ||
        state.pdfTask.failedCount > 0
    val bottomPadding = rememberBottomNavContentPadding(useSideNavRail = useSideNavRail, extraBottomPadding = 16.dp)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }

    val decks = state.decks
    val courses = state.courses
    val byCourse = remember(decks) {
        decks.flatMap { deck -> listOf(deck.courseId, deck.classroomId).distinct().map { it to deck } }
            .groupBy({ it.first }, { it.second })
    }
    val normalizedQuery = remember(searchQuery) { normalizeCoursewareSearchText(searchQuery) }
    val filteredCourses = remember(courses, normalizedQuery) {
        if (normalizedQuery.isEmpty()) courses else courses.filter { matchesCourseSearch(it, normalizedQuery) }
    }
    val matches = remember(decks, normalizedQuery) {
        if (normalizedQuery.isEmpty()) emptyList() else decks.filter { matchesDeckSearch(it, normalizedQuery) }
    }
    val bookmark = state.readingPosition
    val recent = remember(bookmark, decks, state.readingOwner) {
        decks.firstOrNull { bookmark?.matches(state.readingOwner, it) == true }
    }
    val recentSlide = remember(recent, bookmark, state.readerSlides, state.liveSlides) {
        if (recent == null) {
            null
        } else {
            val targetPage = bookmark?.page ?: 1
            val matchInReader = state.readerSlides.firstOrNull { it.pageIndex == targetPage }
            val matchInLive = if (recent.courseId == state.activeSession?.courseId) {
                state.liveSlides.firstOrNull { it.pageIndex == targetPage }
            } else {
                null
            }
            matchInReader ?: matchInLive ?: SlideItem(
                id = "recent_preview_${recent.id}_$targetPage",
                pageIndex = targetPage,
                title = cleanDeckChapterBodyTitle(recent.title, recent.courseName),
                subtitle = "${recent.courseName} · 第 $targetPage / ${recent.pageCount.coerceAtLeast(targetPage)} 页",
                bulletPoints = listOf(recent.source.label),
                visualKind = SlideVisualKind.CONCEPT_FLOW,
                imageUrl = recent.coverUrl,
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val useTwoCourseColumns = maxWidth >= 720.dp
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = tokens.spacing.screenHorizontal,
                end = tokens.spacing.screenHorizontal,
                top = 6.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.Top,
        ) {
        // 1. Apple Scheme A Header: 28sp h1 + right blue text download action
        item(key = "hub_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "课件",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(1f)
                        .rainHeading(),
                )
                if (state.pdfTask.isRunning) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 46.dp)
                            .clip(ContinuousRoundedCornerShape(10.dp))
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        RainTextActionButton(
                            text = "下载中",
                            onClick = onOpenDownloads,
                        )
                    }
                } else {
                    RainTextActionButton(
                        text = if (downloadedCountTotal > 0) "已下载 $downloadedCountTotal" else "下载",
                        leadingIcon = RainIcons.Download,
                        onClick = onOpenDownloads,
                    )
                }
            }
        }

        // 2. 49dp Surface Search Bar (.search)
        if (courses.isNotEmpty() || decks.isNotEmpty()) {
            item(key = "courseware_search_bar") {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = ContinuousRoundedCornerShape(13.dp),
                    color = tokens.cardSurface,
                    border = BorderStroke(
                        width = if (searchFocused) 2.dp else 1.dp,
                        color = if (searchFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(49.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 13.dp, end = if (searchQuery.isNotBlank()) 2.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Icon(
                            imageVector = RainIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索课程、教师或章节",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused }
                                    .semantics { contentDescription = "搜索课程、教师或章节" },
                            )
                        }
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = RainIcons.Close,
                                    contentDescription = "清空搜索词",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Active PDF Export Banner (only shown when running / recently finished / failed)
        if (showExportBanner) {
            item(key = "hub_pdf_banner") {
                Spacer(Modifier.height(14.dp))
                BatchPdfStatusCard(
                    pdf = state.pdfTask,
                    onCancel = onCancelPdfExport,
                    onOpenPdf = onOpenPdf,
                    onSharePdf = onSharePdf,
                )
            }
        }

        // 4. Continue Reading Card (.recent — hidden while searching)
        if (normalizedQuery.isEmpty() && recent != null && bookmark != null) {
            item(key = "resume") {
                val cleanCourse = CourseDisplayFormatter.format(recent.courseName).displayTitle
                val cleanDeckTitle = cleanDeckChapterBodyTitle(recent.title, recent.courseName)
                val totalPages = recent.pageCount.coerceAtLeast(bookmark.page)
                val progressFraction = if (totalPages > 0) {
                    (bookmark.page.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val progressPercent = (progressFraction * 100f).toInt().coerceIn(0, 100)

                Spacer(Modifier.height(19.dp))
                RainSectionHeader(title = "继续阅读", trailing = cleanCourse)
                Spacer(Modifier.height(12.dp))
                RainSurfaceCard(
                    onClick = { onOpenReader(recent) },
                    contentPadding = 16.dp,
                    cornerRadius = 18.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ResumeSlideMicroPreview(
                            deck = recent,
                            fallbackSlide = recentSlide,
                            modifier = Modifier.width(136.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Text(
                                text = cleanDeckTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight(650),
                                    lineHeight = 21.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (recent.pageCount > 0) {
                                        "第 ${bookmark.page} / ${recent.pageCount} 页"
                                    } else {
                                        "第 ${bookmark.page} 页"
                                    },
                                    style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$progressPercent%",
                                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumericTextStyle).copy(
                                        fontWeight = FontWeight(650),
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            RainThinProgressBar(progress = progressFraction)
                        }
                    }
                }
            }
        }

        // 5. Browse by Course / Search Results
        item(key = "hub_list_header") {
            Spacer(Modifier.height(19.dp))
            RainSectionHeader(
                title = if (normalizedQuery.isEmpty()) "按课程浏览" else "搜索结果",
                trailing = if (normalizedQuery.isEmpty()) {
                    if (totalDecks > 0) "共 $totalDecks 份" else "点击同步"
                } else {
                    "共 ${filteredCourses.size + matches.size} 项"
                },
            )
            Spacer(Modifier.height(12.dp))
        }

        if (state.courses.isEmpty()) {
            item(key = "hub_empty_courses") {
                RainSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = "暂无已同步课程，返回首页点击刷新或登录雨课堂后即可浏览课件",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (filteredCourses.isEmpty() && matches.isEmpty()) {
            item(key = "hub_empty_search") {
                RainSurfaceCard(contentPadding = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "未找到相关课程或章节",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RainTonalButton(
                            text = "清空搜索",
                            onClick = {
                                searchQuery = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                        )
                    }
                }
            }
        } else {
            if (filteredCourses.isNotEmpty()) {
                if (useTwoCourseColumns) {
                    val coursePairs = filteredCourses.chunked(2)
                    items(coursePairs, key = { pair -> "hub_pair_${pair.joinToString("_") { it.id }}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { course ->
                                RainSurfaceCard(
                                    onClick = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onOpenCourseDecks(course.id)
                                    },
                                    contentPadding = 14.dp,
                                    tactileExtrusion = false,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    CoursewareHubCourseRowContent(
                                        course = course,
                                        courseDecks = byCourse[course.id].orEmpty(),
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    rainGroup(
                        group = "hub",
                        rows = filteredCourses,
                        id = { it.id },
                        onItemClick = { course ->
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onOpenCourseDecks(course.id)
                        },
                    ) { course ->
                        CoursewareHubCourseRowContent(
                            course = course,
                            courseDecks = byCourse[course.id].orEmpty(),
                        )
                    }
                }
            }

            if (matches.isNotEmpty()) {
                if (filteredCourses.isNotEmpty()) {
                    item(key = "hub_search_chapter_spacer") {
                        Spacer(Modifier.height(12.dp))
                    }
                }
                rainGroup(
                    group = "chapter",
                    rows = matches,
                    id = { it.id },
                    onItemClick = { deck ->
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onOpenReader(deck)
                    },
                ) { deck ->
                    val chapterNum = extractDeckChapterNumber(deck.title)
                    val chapterGlyph = chapterNum?.toString()?.padStart(2, '0') ?: "章"
                    val cleanTitle = cleanDeckChapterBodyTitle(deck.title, deck.courseName)
                    val cleanCourse = CourseDisplayFormatter.format(deck.courseName).displayTitle

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RainIconTile(glyph = chapterGlyph)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = cleanTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight(650),
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$cleanCourse · 章节",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = RainIcons.Right,
                            contentDescription = "打开阅读器",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun CoursewareHubCourseRowContent(
    course: Course,
    courseDecks: List<CoursewareDeck>,
) {
    val tokens = LocalRainTokens.current
    val downloadedCount = courseDecks.count { it.isExportedPdf }
    val displayInfo = CourseDisplayFormatter.format(
        rawName = course.name,
        rawClassName = course.className,
        rawTermName = course.termName,
    )
    val allDownloaded = courseDecks.isNotEmpty() && downloadedCount == courseDecks.size
    val subtitleText = if (courseDecks.isEmpty()) {
        course.teacher
    } else {
        "${course.teacher} · ${courseDecks.size} 份课件"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CourseTeacherAvatar(
            course = course,
            sizeDp = 42,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = displayInfo.displayTitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight(650),
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            allDownloaded -> {
                Text(
                    text = "已下全套",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.successContent,
                )
            }
            downloadedCount > 0 -> {
                Text(
                    text = "已下载 $downloadedCount",
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                Icon(
                    imageVector = RainIcons.Right,
                    contentDescription = "进入课件列表",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ResumeSlideMicroPreview(
    deck: CoursewareDeck,
    fallbackSlide: SlideItem?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(ContinuousRoundedCornerShape(10.dp))
            .background(Color.White)
            .border(1.dp, Color(0x55899BB9), ContinuousRoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !deck.coverUrl.isNullOrBlank() -> {
                AsyncImage(
                    model = deck.coverUrl,
                    contentDescription = deck.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            fallbackSlide != null -> {
                SlideThumbnailContent(
                    slide = fallbackSlide,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Text(
                    text = shortCoverCourseTag(deck.courseName),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF172F49),
                )
            }
        }
    }
}

/**
 * Level-2 Course-Specific Courseware Detail Screen (Apple Scheme A):
 * - Clean `subHeader` (`<` + 20sp h2 title + `•••` overflow menu for Downloads, Refresh, Dedup, Only-Problems)
 * - Meta row (`陈教授 · 4 份课件` left + `批量选择` blue text button right)
 * - Continuous 4-segment source bar (`全部` / `课堂实录` / `班级上传` / `历史`)
 * - 111dp grouped rows with 4:5 vertical academic book cover (`80x100dp`), 3-line hierarchy,
 *   and single trailing check/download action button
 */
@Composable
fun CourseCoursewareDetailScreen(
    course: Course,
    state: RainClassUiState,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onRefreshDecks: () -> Unit,
    onOpenDeckReader: (CoursewareDeck) -> Unit,
    onSelectFilter: (DeckSource?) -> Unit,
    onToggleOnlyProblems: () -> Unit,
    onToggleSelectDeck: (String) -> Unit,
    onSelectAllDecks: (onlyUndownloaded: Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onStartBatchExport: () -> Unit,
    onCancelExport: () -> Unit,
    onAskAi: (CoursewareDeck) -> Unit,
    onTogglePdfDedup: (Boolean) -> Unit = {},
    onExportSingleDeck: (CoursewareDeck) -> Unit = {},
    onSharePdf: (uri: String, fileName: String) -> Unit = { _, _ -> },
    onOpenPdf: (uri: String) -> Unit = {},
    onSampleDeckPreview: (CoursewareDeck) -> Unit = {},
    onReLogin: () -> Unit = {},
    sharedOriginTag: String = "courseware",
    isSharedVisible: Boolean = true,
    isCoveredByOverlay: Boolean = false,
    activeReaderDeckId: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val visibleDecks = state.filteredCourseDecks
    val selectedDecks = visibleDecks.filter { it.id in state.selectedDeckIds }
    val selectedPageSum = selectedDecks.sumOf { it.pageCount }
    val allCourseDecks = state.decksForCourse(course.id)
    val courseInfo = CourseDisplayFormatter.format(
        rawName = course.name,
        rawClassName = course.className,
        rawTermName = course.termName,
        skuId = course.skuId,
        classroomId = course.classroomId,
    )

    var isMultiSelectMode by rememberSaveable(course.id) { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    // Show lightweight in-place loading indicator ONLY if initial empty-cache load exceeds ~300ms (zero flash on fast sync!)
    var showDelayedEmptyLoading by remember(course.id) { mutableStateOf(false) }
    LaunchedEffect(state.isSyncingCourseDecks, visibleDecks.isEmpty()) {
        if (state.isSyncingCourseDecks && visibleDecks.isEmpty()) {
            delay(300L)
            showDelayedEmptyLoading = true
        } else {
            showDelayedEmptyLoading = false
        }
    }

    LaunchedEffect(state.selectedDeckIds.isNotEmpty()) {
        if (state.selectedDeckIds.isNotEmpty()) {
            isMultiSelectMode = true
        }
    }

    BackHandler(enabled = isMultiSelectMode && !isCoveredByOverlay) {
        isMultiSelectMode = false
        onClearSelection()
    }

    val hasProblemDecks = remember(allCourseDecks) {
        allCourseDecks.any { it.problemCount > 0 }
    }
    val showBottomBatchBar = isMultiSelectMode || state.pdfTask.isRunning
    val listBottomPadding = rememberNavigationBarBottomPadding(
        extraBottomPadding = if (showBottomBatchBar) 108.dp else 24.dp,
    )

    val sourceFilterItems = remember {
        listOf<DeckSource?>(
            null,
            DeckSource.LIVE_CACHE,
            DeckSource.CLASS_CARD,
            DeckSource.HISTORY_ARCHIVE,
        )
    }

    val accountScopeId = state.activeAccount?.accountId ?: "demo"

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = tokens.spacing.screenHorizontal,
                end = tokens.spacing.screenHorizontal,
                top = 6.dp,
                bottom = listBottomPadding,
            ),
            verticalArrangement = Arrangement.Top,
        ) {
            // 1. Apple Scheme A subHeader: Back + 20sp h2 title + More menu
            item(key = "detail_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RainActionIconButton(
                        onClick = {
                            if (isMultiSelectMode) {
                                isMultiSelectMode = false
                                onClearSelection()
                            } else {
                                onBack()
                            }
                        },
                        contentDescription = if (isMultiSelectMode) "退出批量选择" else "返回课程列表",
                    ) {
                        Icon(
                            imageVector = if (isMultiSelectMode) RainIcons.Close else RainIcons.Back,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Text(
                        text = if (isMultiSelectMode) {
                            if (selectedDecks.isEmpty()) "选择课件" else "已选 ${selectedDecks.size} 份"
                        } else {
                            courseInfo.displayTitle
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        RainActionIconButton(
                            onClick = { showOverflowMenu = true },
                            contentDescription = "更多操作",
                        ) {
                            Icon(
                                imageVector = RainIcons.More,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (state.pdfTask.isRunning) "查看下载进度" else "下载管理") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenDownloads()
                                },
                            )
                            if (state.isLiveAccountMode) {
                                DropdownMenuItem(
                                    text = { Text(if (state.isSyncingCourseDecks) "正在刷新…" else "刷新课程课件") },
                                    enabled = !state.isSyncingCourseDecks,
                                    onClick = {
                                        showOverflowMenu = false
                                        onRefreshDecks()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("智能去重 PDF：${if (state.pdfDedupEnabled) "开启" else "关闭"}") },
                                onClick = {
                                    showOverflowMenu = false
                                    onTogglePdfDedup(!state.pdfDedupEnabled)
                                },
                            )
                            if (hasProblemDecks || state.onlyProblemDecks) {
                                DropdownMenuItem(
                                    text = { Text(if (state.onlyProblemDecks) "显示全部课件" else "仅看含题课件") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleOnlyProblems()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Meta row: Teacher + count on left, Batch Select blue text button on right
            item(key = "detail_meta_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isMultiSelectMode) {
                            "点按任意行切换勾选"
                        } else {
                            "${course.teacher} · ${allCourseDecks.size} 份课件"
                        },
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (allCourseDecks.isNotEmpty()) {
                        RainTextActionButton(
                            text = if (isMultiSelectMode) "完成" else "批量选择",
                            onClick = {
                                if (isMultiSelectMode) {
                                    isMultiSelectMode = false
                                    onClearSelection()
                                } else {
                                    isMultiSelectMode = true
                                }
                            },
                        )
                    }
                }
            }

            // Background sync runs quietly without inserting a fake 0.45f bar or shifting layout (#12)
            if (state.courseDecksSyncError != null && visibleDecks.isNotEmpty() && !state.isSyncingCourseDecks) {
                item(key = "detail_sync_retry_inline") {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.courseDecksSessionExpired) {
                                "登录状态已失效，已保留本地缓存"
                            } else {
                                "更新失败，已保留本地缓存"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (state.courseDecksSessionExpired) {
                                RainTextActionButton(
                                    text = "重新登录",
                                    onClick = onReLogin,
                                    minHeight = 36.dp,
                                )
                            }
                            RainTextActionButton(
                                text = "重试",
                                onClick = onRefreshDecks,
                                minHeight = 36.dp,
                            )
                        }
                    }
                }
            }

            // 3. Live Batch Export Progress Card
            if (state.pdfTask.isRunning || state.pdfTask.lastExportedUri.isNotBlank() || state.pdfTask.failedCount > 0) {
                item(key = "detail_pdf_banner") {
                    Spacer(Modifier.height(10.dp))
                    BatchPdfStatusCard(
                        pdf = state.pdfTask,
                        onCancel = onCancelExport,
                        onOpenPdf = onOpenPdf,
                        onSharePdf = onSharePdf,
                    )
                }
            }

            // 4. Apple Scheme A Continuous 4-Way Segmented Control
            item(key = "detail_source_tabs") {
                Spacer(Modifier.height(10.dp))
                RainSlidingSegmentedControl(
                    items = sourceFilterItems,
                    selectedItem = state.selectedDeckFilter,
                    labelOf = { src ->
                        when (src) {
                            null -> "全部"
                            DeckSource.LIVE_CACHE -> "课堂实录"
                            DeckSource.CLASS_CARD -> "班级上传"
                            DeckSource.HISTORY_ARCHIVE -> "历史"
                        }
                    },
                    onSelect = onSelectFilter,
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
                if (state.onlyProblemDecks) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "已开启「仅看含题课件」筛选",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        RainTextActionButton(
                            text = "显示全部",
                            onClick = onToggleOnlyProblems,
                            minHeight = 36.dp,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // 5. Contextual Multi-Select Toolbar (revealed ONLY in multi-select mode)
            item(key = "detail_multiselect_bar") {
                AnimatedVisibility(
                    visible = isMultiSelectMode,
                    enter = expandVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeIn(),
                    exit = shrinkVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RainTonalButton(
                            text = "全选未下载",
                            onClick = { onSelectAllDecks(true) },
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp),
                        )
                        RainOutlinedButton(
                            text = "全选",
                            onClick = { onSelectAllDecks(false) },
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp),
                        )
                        RainFilterChip(
                            selected = state.pdfDedupEnabled,
                            onClick = { onTogglePdfDedup(!state.pdfDedupEnabled) },
                            leadingIcon = Icons.Rounded.AutoFixHigh,
                            label = if (state.pdfDedupEnabled) "智能去重" else "原样全页",
                        )
                        if (selectedDecks.isNotEmpty()) {
                            TextButton(
                                onClick = onClearSelection,
                                modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                            ) {
                                Text("清空 (${selectedDecks.size})", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 6. Chapter List Panel (Real stacked slide thumbnail stack + 3-line hierarchy + clean loading/empty state)
            if (visibleDecks.isEmpty()) {
                if (state.isSyncingCourseDecks) {
                    if (showDelayedEmptyLoading) {
                        item(key = "detail_loading_inplace") {
                            RainSurfaceCard(contentPadding = 20.dp) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "正在获取课程课件…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "detail_empty") {
                        RainSurfaceCard(contentPadding = 20.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = state.courseDecksSyncError ?: "当前筛选条件下暂无课件",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.courseDecksSessionExpired) {
                                        RainPrimaryButton(
                                            text = "重新登录",
                                            onClick = onReLogin,
                                        )
                                    }
                                    if (state.courseDecksSyncError != null) {
                                        RainTonalButton(
                                            text = "重试同步",
                                            onClick = onRefreshDecks,
                                        )
                                    }
                                    if (state.selectedDeckFilter != null || state.onlyProblemDecks) {
                                        RainTonalButton(
                                            text = "查看全部",
                                            onClick = {
                                                onSelectFilter(null)
                                                if (state.onlyProblemDecks) onToggleOnlyProblems()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                rainGroup(
                    group = "deck",
                    rows = visibleDecks,
                    id = { it.id },
                    minRowHeight = 96.dp,
                    verticalPadding = 12.dp,
                    onItemClick = { deck ->
                        if (isMultiSelectMode) {
                            onToggleSelectDeck(deck.id)
                        } else {
                            onOpenDeckReader(deck)
                        }
                    },
                    onItemLongClick = { deck ->
                        if (!isMultiSelectMode) {
                            isMultiSelectMode = true
                        }
                        onToggleSelectDeck(deck.id)
                    },
                ) { deck ->
                    val cacheKey = deckPreviewCacheKey(accountScopeId, deck.id, deck.createdAtMs)
                    val previewUrls = state.deckPreviewThumbnails[cacheKey].orEmpty()
                    LaunchedEffect(cacheKey, deck.pageCount, isCoveredByOverlay) {
                        if (!isCoveredByOverlay && deck.pageCount > 0) {
                            onSampleDeckPreview(deck)
                        }
                    }
                    DeckListRowContent(
                        deck = deck,
                        accountId = accountScopeId,
                        slidePreviewUrls = previewUrls,
                        courseName = course.name,
                        isMultiSelectMode = isMultiSelectMode,
                        selected = deck.id in state.selectedDeckIds,
                        isExportRunning = state.pdfTask.isRunning,
                        onExportSingle = { onExportSingleDeck(deck) },
                        onOpenPdf = {
                            if (deck.exportedPdfUri.isNotBlank()) onOpenPdf(deck.exportedPdfUri)
                            else onExportSingleDeck(deck)
                        },
                        onSharePdf = {
                            if (deck.exportedPdfUri.isNotBlank()) {
                                onSharePdf(deck.exportedPdfUri, deck.exportedFileName.ifBlank { "${deck.title}.pdf" })
                            } else {
                                onExportSingleDeck(deck)
                            }
                        },
                        onAskAi = { onAskAi(deck) },
                    )
                }
            }
        }

        // Contextual Bottom Batch Export Bar (revealed in multi-select or active export)
        AnimatedVisibility(
            visible = showBottomBatchBar,
            enter = slideInVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) { it } + fadeIn(),
            exit = slideOutVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = ContinuousRoundedCornerShape(18.dp),
                color = tokens.navContainer,
                shadowElevation = safeSurfaceShadowElevation(tokens.elevation.floatingBar, tokens.navContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedDecks.isEmpty()) {
                                "勾选要导出的课件"
                            } else {
                                "已选 ${selectedDecks.size} 份课件"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (selectedDecks.isEmpty()) {
                                "保存至「下载 / RainClassPro」"
                            } else {
                                val pageHint = if (selectedPageSum > 0) "约 $selectedPageSum 页 · " else ""
                                "${pageHint}保存至「下载 / RainClassPro」"
                            },
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumericTextStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (state.pdfTask.isRunning) {
                        RainPrimaryButton(
                            text = "取消下载",
                            onClick = onCancelExport,
                            leadingIcon = RainIcons.Close,
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                        )
                    } else {
                        RainPrimaryButton(
                            text = if (selectedDecks.isEmpty()) "导出选中" else "导出选中 (${selectedDecks.size})",
                            onClick = {
                                onStartBatchExport()
                                isMultiSelectMode = false
                            },
                            enabled = selectedDecks.isNotEmpty(),
                            leadingIcon = RainIcons.Download,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckListRowContent(
    deck: CoursewareDeck,
    accountId: String,
    slidePreviewUrls: Map<Int, String>,
    courseName: String,
    isMultiSelectMode: Boolean,
    selected: Boolean,
    isExportRunning: Boolean,
    onExportSingle: () -> Unit,
    onOpenPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onAskAi: () -> Unit,
) {
    val cleanBodyTitle = remember(deck.title, courseName) {
        cleanDeckChapterBodyTitle(deck.title, courseName)
    }
    var showDeckMenu by remember { mutableStateOf(false) }

    val rowBg = if (isMultiSelectMode && selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedCornerShape(10.dp))
            .background(rowBg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isMultiSelectMode) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = if (selected) "已选中" else "未选中",
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        // Fixed 96x60dp frame with fixed bottom-left P1 anchor & real stacked slide thumbnails (#13, #14)
        StackedSlideCoverPreview(
            deck = deck,
            accountId = accountId,
            slidePreviewUrls = slidePreviewUrls,
        )

        // 3-line hierarchy matching docs/style-lab/detail.png
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = buildString {
                    val extracted = extractDeckChapterNumber(deck.title)
                    if (extracted != null) {
                        append("第 $extracted 章")
                    } else if (deck.dateLabel.isNotBlank()) {
                        append(deck.dateLabel)
                    } else {
                        append(deck.source.label)
                    }
                    if (deck.pageCount > 0) append(" · ${deck.pageCount} 页")
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cleanBodyTitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight(650),
                    lineHeight = 21.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(if (deck.isExportedPdf) "已下载 PDF" else "可下载")
                    if (deck.problemCount > 0) append(" · ${deck.problemCount} 道题")
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Single clean trailing status/action icon button (>= 48dp hit target)
        if (!isMultiSelectMode) {
            Box {
                IconButton(
                    onClick = {
                        if (deck.isExportedPdf) {
                            showDeckMenu = true
                        } else if (!isExportRunning) {
                            onExportSingle()
                        }
                    },
                    enabled = deck.isExportedPdf || !isExportRunning,
                    modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                ) {
                    Icon(
                        imageVector = if (deck.isExportedPdf) RainIcons.Check else RainIcons.Download,
                        contentDescription = if (deck.isExportedPdf) "已下载操作菜单" else "下载 PDF",
                        tint = if (deck.isExportedPdf) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = showDeckMenu,
                    onDismissRequest = { showDeckMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("打开 PDF") },
                        onClick = {
                            showDeckMenu = false
                            onOpenPdf()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("系统分享") },
                        onClick = {
                            showDeckMenu = false
                            onSharePdf()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("AI 提问此课件") },
                        onClick = {
                            showDeckMenu = false
                            onAskAi()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("重新导出 PDF") },
                        enabled = !isExportRunning,
                        onClick = {
                            showDeckMenu = false
                            onExportSingle()
                        },
                    )
                }
            }
        }
    }
}

// DeckBookCover replaced by StackedSlideCoverPreview (#13/#14)

@Composable
internal fun BatchPdfStatusCard(
    pdf: PdfExportTask,
    onCancel: () -> Unit,
    onOpenPdf: (String) -> Unit = {},
    onSharePdf: (String, String) -> Unit = { _, _ -> },
) {
    val tokens = LocalRainTokens.current
    RainSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                pdf.isRunning -> MaterialTheme.colorScheme.primary
                                pdf.failedCount > 0 && pdf.lastExportedUri.isBlank() -> MaterialTheme.colorScheme.error
                                else -> tokens.successContent
                            },
                        ),
                )
                Text(
                    text = when {
                        pdf.isRunning -> {
                            val stageText = pdf.stageLabel.ifBlank { "正在导出 PDF" }
                            if (pdf.batchTotal > 1) "$stageText (${pdf.batchIndex}/${pdf.batchTotal})" else stageText
                        }
                        pdf.failedCount > 0 && pdf.lastExportedUri.isBlank() ->
                            "PDF 导出失败（${pdf.failedCount} 份）"
                        pdf.lastExportedUri.isNotBlank() ->
                            "PDF 已保存至下载目录"
                        else -> "导出任务已完成"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight(650),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (pdf.isRunning || pdf.totalPages > 0) {
                    Text(
                        text = "${(pdf.batchProgress * 100).toInt()}%",
                        style = TabularMonoTextStyle.copy(
                            fontSize = MaterialTheme.typography.labelLarge.fontSize,
                            fontWeight = FontWeight(650),
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (pdf.isRunning) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                    ) {
                        Icon(
                            imageVector = RainIcons.Close,
                            contentDescription = "取消下载",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (pdf.isRunning || pdf.totalPages > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            RainThinProgressBar(progress = pdf.batchProgress)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (pdf.isRunning) {
                    buildString {
                        append(pdf.statusNote.ifBlank { pdf.title })
                        if (pdf.cacheHits > 0) append(" · 缓存命中 ${pdf.cacheHits}")
                    }
                } else if (pdf.lastExportedDisplayPath.isNotBlank()) {
                    val sz = PdfShareHelper.formatFileSize(pdf.lastExportedSizeBytes)
                    if (sz.isNotBlank()) "${pdf.lastExportedDisplayPath} · $sz" else pdf.lastExportedDisplayPath
                } else {
                    pdf.statusNote.ifBlank { "${pdf.title} · 缓存就绪" }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (pdf.skippedDuplicates > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "去重 ${pdf.skippedDuplicates} 页",
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (!pdf.isRunning && pdf.lastExportedUri.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RainPrimaryButton(
                    text = "打开 PDF",
                    onClick = { onOpenPdf(pdf.lastExportedUri) },
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                )
                RainTonalButton(
                    text = "系统分享",
                    onClick = {
                        onSharePdf(
                            pdf.lastExportedUri,
                            pdf.lastExportedFileName.ifBlank { "${pdf.title}.pdf" },
                        )
                    },
                    leadingIcon = Icons.Rounded.Share,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CoursewareHubPreview() {
    RainClassTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CoursewareHubScreen(
                state = RainClassUiState(),
                onOpenCourseDecks = {},
                onOpenReader = {},
                onCancelPdfExport = {},
            )
        }
    }
}
