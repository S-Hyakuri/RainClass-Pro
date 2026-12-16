package com.rainclass.pro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainCountdownBadge
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainGroupedListContainer
import com.rainclass.pro.core.designsystem.components.RainGroupedOptionItem
import com.rainclass.pro.core.designsystem.components.RainGroupedOptionList
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainOptionTile
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSectionHeader
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainStateBanner
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTextActionButton
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.ui.components.InlineNativeMathExpression
import com.rainclass.pro.ui.components.splitStemAndStructuredFormula
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.foundation.rainHeading
import com.rainclass.pro.core.designsystem.foundation.rememberBottomNavContentPadding
import com.rainclass.pro.core.designsystem.foundation.rememberIsLargeFontScale
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.ui.ClassroomLayoutMode
import com.rainclass.pro.ui.RainClassUiState
import com.rainclass.pro.ui.components.CourseTeacherAvatar
import com.rainclass.pro.ui.components.SlideFullFrame
import com.rainclass.pro.ui.components.SlideThumbnailContent
import com.rainclass.pro.ui.resolveClassroomLayoutMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private enum class SplitRightPaneTab(val label: String) {
    QUIZ("随堂答题"),
    AI("AI 伴学"),
}

@Composable
fun ClassroomStudioScreen(
    state: RainClassUiState,
    onCycleDemoScenario: () -> Unit,
    onRefreshLiveDetection: () -> Unit = {},
    onSelectLiveSession: (String) -> Unit,
    onToggleFollow: () -> Unit,
    onJumpToSlide: (Int) -> Unit,
    onFocusProblem: (String) -> Unit = {},
    onOpenFullscreen: () -> Unit,
    onSelectOption: (String) -> Unit,
    onToggleMultiOption: (String) -> Unit = {},
    onUpdateFillBlank: (Int, String) -> Unit = { _, _ -> },
    onUpdateSubjective: (String) -> Unit = {},
    onSubmitAnswer: (Boolean) -> Unit,
    onResetTimer: () -> Unit,
    onToggleMockProblem: () -> Unit,
    onCycleDemoQuestionType: () -> Unit = {},
    onScheduleDelayedTestAlert: () -> Unit = {},
    onToggleBackgroundMonitor: (Boolean) -> Unit = {},
    onOpenAiSolve: () -> Unit,
    onOpenAiSolveInSplitPane: () -> Unit = onOpenAiSolve,
    onApplyAiSuggestion: (List<String>, QuestionType?) -> Unit = { _, _ -> },
    onOpenCoursewareForCourse: (Course) -> Unit,
    onOpenCoursewareTab: () -> Unit,
    countdownSecondsFlow: StateFlow<Map<String, Int>> = MutableStateFlow(emptyMap()),
    isLandscapeSplitLocked: Boolean = false,
    onToggleLandscapeSplit: () -> Unit = {},
    useSideNavRail: Boolean = false,
    embeddedAiContent: (@Composable (onAppliedAnswer: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val isLargeFont = rememberIsLargeFontScale()

    val activeSession = state.activeSession
    if (state.liveSessions.isEmpty() || activeSession == null) {
        EmptyClassroomScreenBody(
            state = state,
            onCycleDemoScenario = onCycleDemoScenario,
            onRefreshLiveDetection = onRefreshLiveDetection,
            onOpenCoursewareForCourse = onOpenCoursewareForCourse,
            onOpenCoursewareTab = onOpenCoursewareTab,
            onOpenAiTab = onOpenAiSolve,
            useSideNavRail = useSideNavRail,
            modifier = modifier,
        )
        return
    }

    val problem = state.activeProblem
    val hasActiveQuiz = state.hasActiveProblem
    val hasUnanswered = activeSession.hasUnansweredActiveProblem
    val thumbRowState = rememberLazyListState()
    val portraitListState = rememberLazyListState()
    val dualQuizListState = rememberLazyListState()
    val hasMultipleSessions = state.liveSessions.size > 1
    var sessionDropdownExpanded by remember { mutableStateOf(false) }
    var splitRightTab by rememberSaveable { mutableStateOf(SplitRightPaneTab.QUIZ) }
    var thumbStripManualToggle by rememberSaveable(activeSession.sessionId, hasActiveQuiz) {
        mutableStateOf(!hasActiveQuiz)
    }
    var expandedSlideInQuiz by rememberSaveable(activeSession.sessionId, problem.problemId) {
        mutableStateOf(true)
    }
    var listeningViewOverride by rememberSaveable(activeSession.sessionId, problem.problemId) {
        mutableStateOf(false)
    }
    var userInteractedSlide by rememberSaveable(activeSession.sessionId) { mutableStateOf(false) }
    var dismissedQuizNudgeId by rememberSaveable { mutableStateOf("") }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val effectiveShowQuiz = hasActiveQuiz && !listeningViewOverride
    val matchedCourse = remember(state.courses, activeSession.courseId, activeSession.classroomId) {
        state.courses.firstOrNull {
            it.id == activeSession.courseId || it.classroomId == activeSession.classroomId
        }
    }

    LaunchedEffect(hasMultipleSessions) {
        if (!hasMultipleSessions) sessionDropdownExpanded = false
    }

    LaunchedEffect(state.activeLiveSessionId, state.currentSlidePage) {
        val idx = state.liveSlides.indexOfFirst { it.pageIndex == state.currentSlidePage }
        if (idx >= 0) {
            thumbRowState.animateScrollToItem(index = (idx - 1).coerceAtLeast(0))
        }
    }

    val configuration = LocalConfiguration.current
    val layoutMode = resolveClassroomLayoutMode(configuration.screenWidthDp, configuration.screenHeightDp)
    val screenMaxHeight = configuration.screenHeightDp.dp

    Box(modifier = modifier.fillMaxSize()) {

        if (layoutMode == ClassroomLayoutMode.WIDE_DUAL_PANE) {
            // =========================================================================
            // Adaptive Landscape / Tablet Dual-Pane Split-Screen Classroom Mode
            // Left (~58%): Header + Uncropped Aspect-Fit Zoomable Live PPT + Slide Strip
            // Right (~42%): State-Preserving Segmented Workspace ("随堂答题" <-> "AI 伴学")
            // =========================================================================
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // LEFT PANE (~58%)
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClassroomHeaderSection(
                        state = state,
                        activeSession = activeSession,
                        hasMultipleSessions = hasMultipleSessions,
                        sessionDropdownExpanded = sessionDropdownExpanded,
                        onToggleSessionDropdown = { sessionDropdownExpanded = !sessionDropdownExpanded },
                        onSelectLiveSession = {
                            onSelectLiveSession(it)
                            sessionDropdownExpanded = false
                        },
                        onToggleFollow = {
                            userInteractedSlide = false
                            onToggleFollow()
                        },
                        showThumbStrip = true,
                        onToggleThumbStrip = null,
                        countdownSecondsFlow = countdownSecondsFlow,
                        isDualPane = true,
                        isLandscapeSplitLocked = isLandscapeSplitLocked,
                        onToggleLandscapeSplit = onToggleLandscapeSplit,
                        onOpenFullscreen = onOpenFullscreen,
                        isListeningMode = !effectiveShowQuiz,
                        onToggleListeningMode = {
                            if (hasActiveQuiz) listeningViewOverride = !listeningViewOverride
                            else if (!state.isLiveAccountMode) onToggleMockProblem()
                        },
                        expandedSlideInQuiz = expandedSlideInQuiz,
                        onToggleSlideCollapsed = { expandedSlideInQuiz = !expandedSlideInQuiz },
                        moreMenuExpanded = moreMenuExpanded,
                        onToggleMoreMenu = { moreMenuExpanded = it },
                        onOpenCourseware = {
                            if (matchedCourse != null) onOpenCoursewareForCourse(matchedCourse)
                            else onOpenCoursewareTab()
                        },
                        onOpenAiSolve = onOpenAiSolve,
                        onCycleDemoQuestionType = onCycleDemoQuestionType,
                        onScheduleDelayedTestAlert = onScheduleDelayedTestAlert,
                        onResetTimer = onResetTimer,
                        onToggleMockProblem = onToggleMockProblem,
                    )

                    // Maximized Uncropped Aspect-Fit Zoomable PPT Stage (tactileExtrusion = false + propagateMinConstraints)
                    RainSurfaceCard(
                        contentPadding = 0.dp,
                        cornerRadius = tokens.cardRadius,
                        elevated = true,
                        tactileExtrusion = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(ContinuousRoundedCornerShape(tokens.cardRadius))
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = state.currentSlide,
                                transitionSpec = {
                                    if (perf.isReducedMotion) {
                                        fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                                    } else {
                                        val forward = targetState.pageIndex >= initialState.pageIndex
                                        (slideInHorizontally(
                                            animationSpec = tween(tokens.motion.tabTransitionMs, easing = RainMotion.FlClashEaseOut),
                                            initialOffsetX = { w -> if (forward) (w * 0.20f).toInt() else -(w * 0.20f).toInt() },
                                        ) + fadeIn(tween(170))) togetherWith
                                            (slideOutHorizontally(
                                                animationSpec = tween(165, easing = RainMotion.EmphasizedAccelerate),
                                                targetOffsetX = { w -> if (forward) -(w * 0.14f).toInt() else (w * 0.14f).toInt() },
                                            ) + fadeOut(tween(120)))
                                    }
                                },
                                label = "dualPaneSlideFlip",
                                modifier = Modifier.fillMaxSize(),
                            ) { targetSlide ->
                                SlideFullFrame(
                                    slide = targetSlide,
                                    zoomable = true,
                                    onUserInteract = { userInteractedSlide = true },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    // Compact 16:9 Thumbnail Strip
                    RainSurfaceCard(
                        contentPadding = 0.dp,
                        cornerRadius = tokens.controlRadius,
                        tactileExtrusion = false,
                    ) {
                        LazyRow(
                            state = thumbRowState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(state.liveSlides, key = { idx, slide -> "land_${slide.id}#$idx" }) { _, slide ->
                                SlideTopThumbnailTile(
                                    slide = slide,
                                    selected = slide.pageIndex == state.currentSlidePage,
                                    isTeacherPage = slide.pageIndex == state.teacherSlidePage,
                                    tileHeight = 46.dp,
                                    onClick = {
                                        userInteractedSlide = slide.pageIndex != state.teacherSlidePage
                                        onJumpToSlide(slide.pageIndex)
                                    },
                                )
                            }
                        }
                    }
                }

                // Vertical Hairline Divider
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp)
                        .background(
                            tokens.border.dividerColor.takeIf { it != Color.Transparent }
                                ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                )

                // RIGHT PANE (~42%): Keep-Alive Dual Tabs (Zero Scroll/Draft Loss, Zero Card-in-Card)
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .displayCutoutPadding()
                        .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RainSlidingSegmentedControl(
                        items = SplitRightPaneTab.entries,
                        selectedItem = splitRightTab,
                        labelOf = { tab ->
                            when (tab) {
                                SplitRightPaneTab.QUIZ -> if (hasUnanswered) "随堂答题 · 待答" else "随堂答题"
                                SplitRightPaneTab.AI -> if (state.isAiStreaming) "AI 伴学 · 生成中" else "AI 伴学"
                            }
                        },
                        onSelect = { splitRightTab = it },
                        modifier = Modifier.fillMaxWidth(),
                        height = 36.dp,
                    )

                    // Non-intrusive incoming quiz nudge when student is reading AI tab
                    AnimatedVisibility(
                        visible = splitRightTab == SplitRightPaneTab.AI && hasUnanswered && problem.problemId != dismissedQuizNudgeId,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        IncomingQuizNudgeBar(
                            sessionId = activeSession.sessionId,
                            problem = problem,
                            fallbackRemainingSeconds = state.remainingSeconds,
                            countdownSecondsFlow = countdownSecondsFlow,
                            onJumpToQuiz = { splitRightTab = SplitRightPaneTab.QUIZ },
                            onDismiss = { dismissedQuizNudgeId = problem.problemId },
                        )
                    }

                    // Keep both QUIZ and AI mounted so scroll position & AI draft survive tab switches
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        val quizActive = splitRightTab == SplitRightPaneTab.QUIZ
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (quizActive) 2f else 0f)
                                .graphicsLayer {
                                    alpha = if (quizActive) 1f else 0f
                                    translationX = if (quizActive) 0f else size.width * 2f
                                }
                                .then(
                                    if (!quizActive) {
                                        Modifier
                                            .semantics { hideFromAccessibility() }
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                            .changes
                                                            .forEach { it.consume() }
                                                    }
                                                }
                                            }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            LazyColumn(
                                state = dualQuizListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item(key = "dual_quiz_or_idle") {
                                    ClassroomProblemOrIdleSection(
                                        state = state,
                                        activeSession = activeSession,
                                        problem = problem,
                                        showQuizView = effectiveShowQuiz,
                                        countdownSecondsFlow = countdownSecondsFlow,
                                        showInlineSubmitDock = true,
                                        onReturnToQuiz = { listeningViewOverride = false },
                                        onToggleFollow = {
                                            userInteractedSlide = false
                                            onToggleFollow()
                                        },
                                        onFocusProblem = onFocusProblem,
                                        onSelectOption = onSelectOption,
                                        onToggleMultiOption = onToggleMultiOption,
                                        onUpdateFillBlank = onUpdateFillBlank,
                                        onUpdateSubjective = onUpdateSubjective,
                                        onSubmitAnswer = onSubmitAnswer,
                                        onResetTimer = onResetTimer,
                                        onToggleMockProblem = onToggleMockProblem,
                                        onCycleDemoQuestionType = onCycleDemoQuestionType,
                                        onScheduleDelayedTestAlert = onScheduleDelayedTestAlert,
                                        onJumpToSlide = onJumpToSlide,
                                        onApplyAiSuggestion = onApplyAiSuggestion,
                                        onOpenAiSolve = {
                                            if (embeddedAiContent != null) {
                                                splitRightTab = SplitRightPaneTab.AI
                                                onOpenAiSolveInSplitPane()
                                            } else {
                                                onOpenAiSolve()
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        val aiActive = splitRightTab == SplitRightPaneTab.AI
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (aiActive) 2f else 0f)
                                .graphicsLayer {
                                    alpha = if (aiActive) 1f else 0f
                                    translationX = if (aiActive) 0f else size.width * 2f
                                }
                                .then(
                                    if (!aiActive) {
                                        Modifier
                                            .semantics { hideFromAccessibility() }
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                            .changes
                                                            .forEach { it.consume() }
                                                    }
                                                }
                                            }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            if (embeddedAiContent != null) {
                                // Direct host without redundant cardSurface wrapper (eliminates Card-in-Card)
                                embeddedAiContent {
                                    splitRightTab = SplitRightPaneTab.QUIZ
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    RainTonalButton(
                                        text = "打开 AI 伴学工作台",
                                        leadingIcon = Icons.Rounded.AutoAwesome,
                                        onClick = onOpenAiSolve,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // =========================================================================
            // Portrait Adaptive Stage (Apple Scheme A: Toolbar -> Full 16:9 Slide ->
            // Meta & Warm Timer -> Stem & Formula -> Grouped Options -> AI Hint -> Sticky Submit)
            // =========================================================================
            val bottomNavPadding = rememberBottomNavContentPadding(useSideNavRail = useSideNavRail, extraBottomPadding = 0.dp)
            val useStickySubmitDock = effectiveShowQuiz &&
                !problem.isClosed &&
                screenMaxHeight >= 480.dp &&
                !isLargeFont
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomNavPadding)
                    .imePadding(),
            ) {
                LazyColumn(
                    state = portraitListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(
                        start = tokens.spacing.screenHorizontal,
                        end = tokens.spacing.screenHorizontal,
                        top = 2.dp,
                        bottom = 14.dp,
                    ),
                    verticalArrangement = Arrangement.Top,
                ) {
                    // 1. Apple Scheme A Classroom Toolbar
                    item(key = "classroom_header") {
                        ClassroomHeaderSection(
                            state = state,
                            activeSession = activeSession,
                            hasMultipleSessions = hasMultipleSessions,
                            sessionDropdownExpanded = sessionDropdownExpanded,
                            onToggleSessionDropdown = { sessionDropdownExpanded = !sessionDropdownExpanded },
                            onSelectLiveSession = {
                                onSelectLiveSession(it)
                                sessionDropdownExpanded = false
                            },
                            onToggleFollow = {
                                userInteractedSlide = false
                                onToggleFollow()
                            },
                            showThumbStrip = thumbStripManualToggle,
                            onToggleThumbStrip = { thumbStripManualToggle = !thumbStripManualToggle },
                            countdownSecondsFlow = countdownSecondsFlow,
                            isDualPane = false,
                            isLandscapeSplitLocked = isLandscapeSplitLocked,
                            onToggleLandscapeSplit = onToggleLandscapeSplit,
                            onOpenFullscreen = onOpenFullscreen,
                            isListeningMode = !effectiveShowQuiz,
                            onToggleListeningMode = {
                                if (hasActiveQuiz) listeningViewOverride = !listeningViewOverride
                                else if (!state.isLiveAccountMode) onToggleMockProblem()
                            },
                            expandedSlideInQuiz = expandedSlideInQuiz,
                            onToggleSlideCollapsed = { expandedSlideInQuiz = !expandedSlideInQuiz },
                            moreMenuExpanded = moreMenuExpanded,
                            onToggleMoreMenu = { moreMenuExpanded = it },
                            onOpenCourseware = {
                                if (matchedCourse != null) onOpenCoursewareForCourse(matchedCourse)
                                else onOpenCoursewareTab()
                            },
                            onOpenAiSolve = onOpenAiSolve,
                            onCycleDemoQuestionType = onCycleDemoQuestionType,
                            onScheduleDelayedTestAlert = onScheduleDelayedTestAlert,
                            onResetTimer = onResetTimer,
                            onToggleMockProblem = onToggleMockProblem,
                        )
                    }

                    // 1b. Connection / Sync Banner
                    if (state.isLiveAccountMode && (state.connectionState == ConnectionState.RECONNECTING || state.connectionState == ConnectionState.SESSION_EXPIRED)) {
                        item(key = "classroom_connection_banner") {
                            Spacer(Modifier.height(6.dp))
                            val isExpired = state.connectionState == ConnectionState.SESSION_EXPIRED
                            RainStateBanner(
                                title = if (isExpired) "登录状态已失效" else "课堂连接不稳定，正在尝试重连…",
                                subtitle = if (isExpired) "请前往设置重新登录以恢复实时同步" else "重连期间仍可自由浏览已同步的课件页面",
                                containerColor = if (isExpired) MaterialTheme.colorScheme.errorContainer else tokens.warningContainer,
                                contentColor = if (isExpired) MaterialTheme.colorScheme.onErrorContainer else tokens.warningContent,
                                leadingIcon = Icons.Rounded.ErrorOutline,
                                trailingActionLabel = if (!isExpired) "重试" else null,
                                onTrailingAction = if (!isExpired) onRefreshLiveDetection else null,
                            )
                        }
                    }

                    // 2. Collapsible Thumbnail Strip (toggled via Grid icon or page indicator)
                    item(key = "classroom_thumb_strip") {
                        AnimatedVisibility(
                            visible = thumbStripManualToggle,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(modifier = Modifier.padding(bottom = 10.dp)) {
                                RainSurfaceCard(
                                    contentPadding = 0.dp,
                                    cornerRadius = tokens.controlRadius,
                                    tactileExtrusion = false,
                                ) {
                                    LazyRow(
                                        state = thumbRowState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        itemsIndexed(state.liveSlides, key = { idx, slide -> "port_${slide.id}#$idx" }) { _, slide ->
                                            SlideTopThumbnailTile(
                                                slide = slide,
                                                selected = slide.pageIndex == state.currentSlidePage,
                                                isTeacherPage = slide.pageIndex == state.teacherSlidePage,
                                                onClick = {
                                                    userInteractedSlide = slide.pageIndex != state.teacherSlidePage
                                                    onJumpToSlide(slide.pageIndex)
                                                },
                                            )
                                        }
                                    }
                                }
                                if (!state.followTeacher) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        RainTextActionButton(
                                            text = "回到老师当前页 (P${state.teacherSlidePage})",
                                            onClick = {
                                                userInteractedSlide = false
                                                onToggleFollow()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Full Aspect-Fit Source Slide above question by default (`.slide`, radius 13dp, bottom-right expand)
                    item(key = "classroom_adaptive_slide") {
                        if (!effectiveShowQuiz || expandedSlideInQuiz) {
                            val slideShape = ContinuousRoundedCornerShape(13.dp)
                            val slideBorderColor = if (tokens.isDark) {
                                MaterialTheme.colorScheme.outlineVariant
                            } else {
                                Color(0x55899BB9)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(slideShape)
                                    .border(1.dp, slideBorderColor, slideShape)
                                    .clickable(role = Role.Button, onClick = onOpenFullscreen),
                            ) {
                                SlideFullFrame(
                                    slide = state.currentSlide,
                                    zoomable = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                // Crisp dark bottom-right fullscreen expand button (`.slide .expand`)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .clip(ContinuousRoundedCornerShape(7.dp))
                                        .background(Color(0xE6162B41))
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = RainIcons.Full,
                                        contentDescription = "放大课件",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        } else {
                            // Collapsed compact strip when student intentionally collapsed the slide from overflow menu
                            RainSurfaceCard(
                                contentPadding = 12.dp,
                                cornerRadius = 13.dp,
                                onClick = { expandedSlideInQuiz = true },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(84.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(ContinuousRoundedCornerShape(8.dp))
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, ContinuousRoundedCornerShape(8.dp)),
                                    ) {
                                        SlideThumbnailContent(
                                            slide = state.currentSlide,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "原课件 P${state.currentSlide.pageIndex} · ${state.currentSlide.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "点击展开完整课件",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Icon(
                                        imageVector = RainIcons.Full,
                                        contentDescription = "全屏查看课件",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable(onClick = onOpenFullscreen),
                                    )
                                }
                            }
                        }
                    }

                    // 4. Dynamic Classroom Lower Workspace: Quiz <-> Listening Companion
                    item(key = "classroom_workspace") {
                        ClassroomProblemOrIdleSection(
                            state = state,
                            activeSession = activeSession,
                            problem = problem,
                            showQuizView = effectiveShowQuiz,
                            countdownSecondsFlow = countdownSecondsFlow,
                            showInlineSubmitDock = !useStickySubmitDock,
                            onReturnToQuiz = { listeningViewOverride = false },
                            onToggleFollow = {
                                userInteractedSlide = false
                                onToggleFollow()
                            },
                            onFocusProblem = onFocusProblem,
                            onSelectOption = onSelectOption,
                            onToggleMultiOption = onToggleMultiOption,
                            onUpdateFillBlank = onUpdateFillBlank,
                            onUpdateSubjective = onUpdateSubjective,
                            onSubmitAnswer = onSubmitAnswer,
                            onResetTimer = onResetTimer,
                            onToggleMockProblem = onToggleMockProblem,
                            onCycleDemoQuestionType = onCycleDemoQuestionType,
                            onScheduleDelayedTestAlert = onScheduleDelayedTestAlert,
                            onJumpToSlide = onJumpToSlide,
                            onApplyAiSuggestion = onApplyAiSuggestion,
                            onOpenAiSolve = onOpenAiSolve,
                        )
                    }
                }

                // 5. Sticky Bottom Submit Dock above Bottom Nav Bar (`.submit`, padding 9dp 18dp, top 1dp hairline)
                if (useStickySubmitDock) {
                    val hairlineColor = MaterialTheme.colorScheme.outlineVariant
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tokens.cardSurface)
                            .drawBehind {
                                drawLine(
                                    color = hairlineColor,
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, 0f),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            },
                    ) {
                        QuizSubmitActionRow(
                            state = state,
                            activeSession = activeSession,
                            problem = problem,
                            countdownSecondsFlow = countdownSecondsFlow,
                            onSubmitAnswer = onSubmitAnswer,
                            onResetTimer = onResetTimer,
                            modifier = Modifier.padding(horizontal = tokens.spacing.screenHorizontal, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingQuizNudgeBar(
    sessionId: String,
    problem: ClassroomProblem,
    fallbackRemainingSeconds: Int,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    onJumpToQuiz: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
    val remain = cdMap[sessionId] ?: fallbackRemainingSeconds
    Surface(
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                .elasticClickable(onClick = onJumpToQuiz)
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "收到新题（${problem.type.label}）",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (problem.limitSeconds > 0) {
                RainCountdownBadge(
                    remainingSeconds = remain,
                    minWidth = 58.dp,
                )
            }
            RainStatusPill(
                text = "去作答",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(
                    minWidth = RainAccessibility.MinTouchTarget,
                    minHeight = RainAccessibility.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "暂不切换",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ClassroomHeaderSection(
    state: RainClassUiState,
    activeSession: LiveClassSession,
    hasMultipleSessions: Boolean,
    sessionDropdownExpanded: Boolean,
    onToggleSessionDropdown: () -> Unit,
    onSelectLiveSession: (String) -> Unit,
    onToggleFollow: () -> Unit,
    showThumbStrip: Boolean,
    onToggleThumbStrip: (() -> Unit)?,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    isDualPane: Boolean,
    isLandscapeSplitLocked: Boolean,
    onToggleLandscapeSplit: () -> Unit,
    onOpenFullscreen: () -> Unit,
    isListeningMode: Boolean = false,
    onToggleListeningMode: () -> Unit = {},
    expandedSlideInQuiz: Boolean = true,
    onToggleSlideCollapsed: () -> Unit = {},
    moreMenuExpanded: Boolean = false,
    onToggleMoreMenu: (Boolean) -> Unit = {},
    onOpenCourseware: () -> Unit = {},
    onOpenAiSolve: () -> Unit = {},
    onCycleDemoQuestionType: () -> Unit = {},
    onScheduleDelayedTestAlert: () -> Unit = {},
    onResetTimer: () -> Unit = {},
    onToggleMockProblem: () -> Unit = {},
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val otherSessionHasPendingQuiz = state.liveSessions.any {
        it.sessionId != activeSession.sessionId && it.hasUnansweredActiveProblem
    }
    val formattedCourseTitle = remember(state.liveCourseName) {
        CourseDisplayFormatter.format(rawName = state.liveCourseName).displayTitle
    }
    val liveDotColor = when {
        !state.isLiveAccountMode -> tokens.successContent
        activeSession.wsConnected -> tokens.successContent
        activeSession.isCheckedIn -> tokens.warningContent
        else -> MaterialTheme.colorScheme.outline
    }
    val syncTag = when {
        !state.isLiveAccountMode -> "实时同步"
        activeSession.wsStatusText.isNotBlank() -> activeSession.wsStatusText
            .replace("WS 在线", "实时同步")
            .replace("WS", "实时")
        activeSession.wsConnected -> "实时同步"
        else -> "连接中"
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ContinuousRoundedCornerShape(10.dp))
                    .clickable(
                        onClick = {
                            if (hasMultipleSessions) onToggleSessionDropdown()
                            else onToggleMoreMenu(true)
                        },
                    )
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formattedCourseTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .rainHeading(),
                    )
                    if (otherSessionHasPendingQuiz) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(tokens.warningContent),
                        )
                    }
                    Icon(
                        imageVector = RainIcons.Down,
                        contentDescription = if (hasMultipleSessions) "切换正在授课课程" else "课堂更多操作",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(15.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .then(
                            if (onToggleThumbStrip != null) {
                                Modifier.clickable(onClick = onToggleThumbStrip)
                            } else {
                                Modifier
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(liveDotColor),
                    )
                    Text(
                        text = "$syncTag　${state.currentSlidePage} / ${state.totalSlideCount} 页",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isDualPane) {
                RainTextActionButton(
                    text = if (isListeningMode) "返回答题" else "听课模式",
                    onClick = onToggleListeningMode,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                )
            }

            // Courseware / Slide Strip button (`.toolbar .icon` with RainIcons.Grid)
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RainActionIconButton(
                        onClick = {
                            if (onToggleThumbStrip != null) onToggleThumbStrip()
                            else onOpenCourseware()
                        },
                        highlighted = showThumbStrip && !isDualPane,
                        contentDescription = if (onToggleThumbStrip != null) "查看课件页面" else "查看课程课件",
                    ) {
                        Icon(
                            imageVector = RainIcons.Grid,
                            contentDescription = null,
                            tint = if (showThumbStrip && !isDualPane) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    if (isDualPane) {
                        RainActionIconButton(
                            onClick = onOpenFullscreen,
                            contentDescription = "沉浸全屏 PPT",
                        ) {
                            Icon(
                                imageVector = RainIcons.Full,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    RainActionIconButton(
                        onClick = { onToggleMoreMenu(true) },
                        contentDescription = "课堂更多操作",
                    ) {
                        Icon(
                            imageVector = RainIcons.More,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { onToggleMoreMenu(false) },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (state.followTeacher) "跟随老师（已开启）" else "回到老师当前页 (P${state.teacherSlidePage})") },
                        onClick = {
                            onToggleMoreMenu(false)
                            onToggleFollow()
                        },
                    )
                    if (!isDualPane && state.hasActiveProblem && !isListeningMode) {
                        DropdownMenuItem(
                            text = { Text(if (expandedSlideInQuiz) "收起上方课件" else "展开上方课件") },
                            onClick = {
                                onToggleMoreMenu(false)
                                onToggleSlideCollapsed()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (isDualPane) "切回竖屏模式" else "横屏双栏分屏") },
                        onClick = {
                            onToggleMoreMenu(false)
                            onToggleLandscapeSplit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("查看本课全部课件") },
                        onClick = {
                            onToggleMoreMenu(false)
                            onOpenCourseware()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("AI 深度解析本页") },
                        onClick = {
                            onToggleMoreMenu(false)
                            onOpenAiSolve()
                        },
                    )
                    if (!state.isLiveAccountMode) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text("演示：切换题型") },
                            onClick = {
                                onToggleMoreMenu(false)
                                onCycleDemoQuestionType()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("演示：重置倒计时") },
                            onClick = {
                                onToggleMoreMenu(false)
                                onResetTimer()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("演示：5秒后锁屏推题") },
                            onClick = {
                                onToggleMoreMenu(false)
                                onScheduleDelayedTestAlert()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.hasActiveProblem) "演示：切至无题态" else "演示：模拟推题") },
                            onClick = {
                                onToggleMoreMenu(false)
                                onToggleMockProblem()
                            },
                        )
                    }
                }
            }
        }

        // Non-intrusive Follow-Teacher return strip when manually browsing away from teacher's page
        if (!state.followTeacher && !showThumbStrip) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "自由浏览中 · 老师正在第 ${state.teacherSlidePage} 页",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RainTextActionButton(
                    text = "回老师页",
                    onClick = onToggleFollow,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        // Expandable Multi-Live-Course Panel
        AnimatedVisibility(
            visible = hasMultipleSessions && sessionDropdownExpanded,
            enter = expandVertically(
                animationSpec = tween(if (perf.isReducedMotion) 1 else 160, easing = RainMotion.EmphasizedDecelerate),
            ) + fadeIn(tween(if (perf.isReducedMotion) 1 else 120)),
            exit = shrinkVertically(
                animationSpec = tween(if (perf.isReducedMotion) 1 else 140, easing = RainMotion.EmphasizedAccelerate),
            ) + fadeOut(tween(if (perf.isReducedMotion) 1 else 100)),
        ) {
            RainSurfaceCard(
                contentPadding = tokens.spacing.compactCardPadding,
                cornerRadius = tokens.cardRadius,
                elevated = false,
                tactileExtrusion = false,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Text(
                    text = "正在授课 · 共 ${state.liveSessions.size} 门课程",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                state.liveSessions.forEachIndexed { idx, session ->
                    val selected = session.sessionId == activeSession.sessionId
                    val hasPending = session.hasUnansweredActiveProblem
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                            .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable(onClick = { onSelectLiveSession(session.sessionId) })
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (hasPending) tokens.warningContent else tokens.successContent),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = CourseDisplayFormatter.format(rawName = session.courseName).displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${session.teacher} · 老师第 ${session.teacherSlidePage}/${session.totalSlideCount} 页",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (hasPending) {
                            val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
                            val secs = cdMap[session.sessionId] ?: session.remainingSeconds
                            Text(
                                text = "待答 ${ProblemTiming.formatCountdown(secs)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = tokens.warningContent,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = RainIcons.Check,
                                contentDescription = "当前所在课堂",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < state.liveSessions.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassroomProblemOrIdleSection(
    state: RainClassUiState,
    activeSession: LiveClassSession,
    problem: ClassroomProblem,
    showQuizView: Boolean,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    showInlineSubmitDock: Boolean,
    onReturnToQuiz: () -> Unit,
    onToggleFollow: () -> Unit,
    onFocusProblem: (String) -> Unit,
    onSelectOption: (String) -> Unit,
    onToggleMultiOption: (String) -> Unit,
    onUpdateFillBlank: (Int, String) -> Unit,
    onUpdateSubjective: (String) -> Unit,
    onSubmitAnswer: (Boolean) -> Unit,
    onResetTimer: () -> Unit,
    onToggleMockProblem: () -> Unit,
    onCycleDemoQuestionType: () -> Unit,
    onScheduleDelayedTestAlert: () -> Unit,
    onJumpToSlide: (Int) -> Unit,
    onApplyAiSuggestion: (List<String>, QuestionType?) -> Unit,
    onOpenAiSolve: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    val isLargeFont = rememberIsLargeFontScale()

    if (showQuizView) {
        val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
        val remainingSeconds = cdMap[activeSession.sessionId] ?: state.remainingSeconds
        val isUnlimited = problem.limitSeconds <= 0 || remainingSeconds == Int.MAX_VALUE
        val isExpired = !isUnlimited && remainingSeconds <= 0
        val isUrgentThreshold = !isUnlimited && !problem.isClosed && remainingSeconds in 1..10
        var urgentHapticFired by rememberSaveable(problem.problemId) { mutableStateOf(false) }

        LaunchedEffect(isUrgentThreshold, problem.problemId) {
            if (isUrgentThreshold && !urgentHapticFired && !problem.isSubmitted) {
                urgentHapticFired = true
                performRainHaptic(haptic, tokens, RainHapticLevel.ALERT)
            }
        }

        var aiReasonExpanded by rememberSaveable(problem.problemId) { mutableStateOf(false) }
        val splitStem = remember(problem.body) { splitStemAndStructuredFormula(problem.body) }

        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Meta row (`.spread.meta`, minHeight = 49dp): Type + Score left, plain warm tabular countdown right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 49.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val scoreLabel = when {
                    problem.score <= 0.0 -> if (problem.isAnonymous) "匿名" else "不计分"
                    problem.score % 1.0 == 0.0 -> "${problem.score.toInt()} 分"
                    else -> "${problem.score} 分"
                }
                Text(
                    text = "${problem.type.label}　·　$scoreLabel",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight(650),
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                val (timerLabel, timerColor) = when {
                    problem.isClosed -> "已收题" to MaterialTheme.colorScheme.onSurfaceVariant
                    problem.isSubmitted -> "已提交" to tokens.successContent
                    isUnlimited -> "不限时" to MaterialTheme.colorScheme.onSurfaceVariant
                    isExpired -> "已超时" to MaterialTheme.colorScheme.error
                    else -> "剩余　${ProblemTiming.formatCountdown(remainingSeconds)}" to tokens.warningContent
                }
                Text(
                    text = timerLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight(650),
                        fontFeatureSettings = "tnum",
                    ),
                    color = timerColor,
                    modifier = if (remainingSeconds == 10 || isExpired || problem.isClosed) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier
                    },
                )
            }

            // Multi-problem Switcher Strip (ONLY when > 1 problem exists)
            if (activeSession.problems.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    items(activeSession.problems, key = { it.problemId }) { pItem ->
                        val isCurrent = pItem.problemId == problem.problemId
                        RainFilterChip(
                            selected = isCurrent,
                            onClick = { onFocusProblem(pItem.problemId) },
                            label = "P${pItem.slideIndex} ${pItem.type.label}",
                            leadingIcon = if (pItem.isSubmitted) RainIcons.Check else null,
                        )
                    }
                }
            }

            // 2. Question Stem & Structured Formula (`.flex`, marginBottom = 14dp)
            if (splitStem.latex != null) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (splitStem.stem.isNotBlank()) {
                        Text(
                            text = splitStem.stem,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 17.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight(650),
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    InlineNativeMathExpression(
                        latex = splitStem.latex,
                        fontSizeSp = if (isLargeFont) 23f else 21f,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            } else {
                Text(
                    text = problem.body,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight(650),
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }

            // 3. Unified Apple Scheme A Option Panel / Input Controls
            ProblemAnswerInputSection(
                problem = problem,
                selectedSingle = activeSession.selectedOption,
                selectedMulti = activeSession.selectedOptions,
                fillBlankInputs = activeSession.fillBlankInputs,
                subjectiveInput = activeSession.subjectiveInput,
                enabled = !problem.isClosed,
                onSelectSingle = onSelectOption,
                onToggleMulti = onToggleMultiOption,
                onUpdateFillBlank = onUpdateFillBlank,
                onUpdateSubjective = onUpdateSubjective,
            )

            // 4. AI Suggestion Disclosure Row (`.aiHint`: icon + "AI 建议 C" + "未提交" + "查看解析 ⌄")
            val shortSuggestion = remember(problem) { formatAiShortKeyText(problem) }
            val fullSuggestion = remember(problem) { formatAiRecommendationText(problem) }
            Spacer(modifier = Modifier.height(6.dp))
            if (shortSuggestion.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(ContinuousRoundedCornerShape(10.dp))
                        .clickable { aiReasonExpanded = !aiReasonExpanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = RainIcons.Ai,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "AI 建议　$shortSuggestion",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight(650),
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (problem.isSubmitted) "已提交" else "未提交",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (aiReasonExpanded) "收起解析" else "查看解析",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = RainIcons.Down,
                        contentDescription = if (aiReasonExpanded) "收起解析" else "查看解析",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer { rotationZ = if (aiReasonExpanded) 180f else 0f },
                    )
                }

                if (aiReasonExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val reasonBody = buildString {
                            if (problem.aiShortReason.isNotBlank()) {
                                append(problem.aiShortReason)
                            } else {
                                append("建议选择：$fullSuggestion")
                            }
                            problem.aiConfidence?.let {
                                append("（置信度 ${(it * 100).toInt()}%）")
                            }
                        }
                        Text(
                            text = reasonBody,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp, lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!problem.isClosed) {
                                RainTextActionButton(
                                    text = "填入选项 $shortSuggestion",
                                    onClick = { onApplyAiSuggestion(problem.aiSuggestedAnswer, problem.type) },
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            RainTextActionButton(
                                text = "打开 AI 详解",
                                trailingIcon = RainIcons.Right,
                                onClick = onOpenAiSolve,
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RainTextActionButton(
                        text = "AI 解析本题",
                        leadingIcon = RainIcons.Ai,
                        onClick = onOpenAiSolve,
                    )
                }
            }

            // 5. Inline Submit Error Banner (preserves draft + retry action)
            val submitFeedback = activeSession.lastSubmitMessage
            if (activeSession.lastSubmitFailed && !submitFeedback.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = submitFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (!problem.isClosed) {
                            RainTonalButton(
                                text = "重试提交",
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = { onSubmitAnswer(isExpired) },
                            )
                        }
                    }
                }
            } else if (!submitFeedback.isNullOrBlank() && problem.isClosed) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = submitFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            // 6. Inline Submit Dock (dual-pane, closed review, short windows, or large font)
            if (showInlineSubmitDock || problem.isClosed) {
                Spacer(modifier = Modifier.height(14.dp))
                QuizSubmitActionRow(
                    state = state,
                    activeSession = activeSession,
                    problem = problem,
                    countdownSecondsFlow = countdownSecondsFlow,
                    onSubmitAnswer = onSubmitAnswer,
                    onResetTimer = onResetTimer,
                )
            }
        }
    } else {
        // Listening Mode Companion matching HTML `listen` state cleanly
        var keyPointsExpanded by rememberSaveable(state.currentSlide.id) { mutableStateOf(true) }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 49.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(ContinuousRoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleFollow)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (state.followTeacher) "跟随老师" else "自由浏览 · 点此回老师页",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.followTeacher) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary,
                    )
                }
                RainTextActionButton(
                    text = "AI 讲解本页",
                    leadingIcon = RainIcons.Ai,
                    onClick = onOpenAiSolve,
                )
            }

            if (state.hasActiveProblem) {
                RainSurfaceCard(
                    contentPadding = tokens.spacing.cardPadding,
                    tactileExtrusion = false,
                ) {
                    Text(
                        text = "随堂测验 · ${problem.type.label}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = problem.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    RainPrimaryButton(
                        text = "返回答题",
                        onClick = onReturnToQuiz,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            RainSurfaceCard(
                contentPadding = tokens.spacing.cardPadding,
                tactileExtrusion = false,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                        .clickable { keyPointsExpanded = !keyPointsExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "本页要点 · ${state.currentSlide.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = RainIcons.Down,
                        contentDescription = if (keyPointsExpanded) "收起本页要点" else "展开本页要点",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = if (keyPointsExpanded) 180f else 0f },
                    )
                }

                if (keyPointsExpanded) {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        if (state.currentSlide.subtitle.isNotBlank()) {
                            Text(
                                text = state.currentSlide.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        state.currentSlide.bulletPoints.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }

                val recordedProblems = activeSession.problems.ifEmpty {
                    listOfNotNull(activeSession.activeProblem)
                }
                if (recordedProblems.isNotEmpty() && !state.hasActiveProblem) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recordedProblems.forEach { recorded ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                    .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                                    .background(tokens.subtleSurface)
                                    .clickable {
                                        onJumpToSlide(recorded.slideIndex)
                                        if (state.isLiveAccountMode) onFocusProblem(recorded.problemId)
                                        else onToggleMockProblem()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "本课题目 · P${recorded.slideIndex} ${recorded.type.label}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (recorded.isSubmitted) {
                                            "已提交（${formatSubmittedDisplay(recorded)}）· 点击回顾"
                                        } else {
                                            "点击直达题目页"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = RainIcons.Right,
                                    contentDescription = null,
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
}

/**
 * Apple Scheme A Submit Bar (`.submit`):
 * Left: compact selection summary ("当前选择" / "选项 C").
 * Right: full-weight Primary CTA button ("提交答案" / "更新答案" / "已提交 · 可修改" / "超时补交").
 */
@Composable
private fun QuizSubmitActionRow(
    state: RainClassUiState,
    activeSession: LiveClassSession,
    problem: ClassroomProblem,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    onSubmitAnswer: (Boolean) -> Unit,
    onResetTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
    val remainingSeconds = cdMap[activeSession.sessionId] ?: state.remainingSeconds
    val isUnlimited = problem.limitSeconds <= 0 || remainingSeconds == Int.MAX_VALUE
    val isExpired = !isUnlimited && remainingSeconds <= 0

    val canonicalDraft = activeSession.canonicalDraftAnswers(problem)
    val hasDraft = canonicalDraft.isNotEmpty()
    val draftSummary = computeDraftDisplaySummary(activeSession, problem)
    val alreadySubmittedSame = activeSession.matchesSubmittedDraft(problem)
    val isModifyingSubmitted = !alreadySubmittedSame && (problem.isSubmitted || activeSession.submittedOption != null) && hasDraft
    val submittedDisplay = formatSubmittedDisplay(problem).ifBlank { activeSession.submittedOption.orEmpty() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            problem.isClosed -> {
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius),
                    color = tokens.subtleSurface,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = if (problem.isSubmitted || !activeSession.submittedOption.isNullOrBlank()) {
                                "已收题 · 我的提交 $submittedDisplay"
                            } else {
                                "已收题 · 未作答"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            alreadySubmittedSame -> {
                Column(modifier = Modifier.weight(0.42f, fill = false)) {
                    Text(
                        text = if (problem.submittedViaRetry) "已补交" else "已提交",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.successContent,
                    )
                    Text(
                        text = submittedDisplay.ifBlank { draftSummary },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RainTonalButton(
                    text = "重新提交",
                    containerColor = tokens.successContainer,
                    contentColor = tokens.successContent,
                    loading = activeSession.isSubmittingAnswer,
                    onClick = { onSubmitAnswer(isExpired) },
                    modifier = Modifier.weight(1f),
                )
            }

            isExpired && hasDraft -> {
                Column(modifier = Modifier.weight(0.42f, fill = false)) {
                    Text(
                        text = "当前选择",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = draftSummary,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RainTonalButton(
                    text = if (activeSession.isSubmittingAnswer) "正在补交…" else "超时补交",
                    containerColor = tokens.warningContainer,
                    contentColor = tokens.warningContent,
                    loading = activeSession.isSubmittingAnswer,
                    hapticLevel = RainHapticLevel.CONFIRM,
                    onClick = { onSubmitAnswer(true) },
                    modifier = Modifier.weight(1f),
                )
            }

            else -> {
                val label = when {
                    activeSession.isSubmittingAnswer -> "正在提交…"
                    !hasDraft -> "请先选择答案"
                    isModifyingSubmitted -> "更新答案"
                    else -> "提交答案"
                }
                Column {
                    Text(
                        text = if (problem.type == QuestionType.FILL || problem.type == QuestionType.SUBJECTIVE) {
                            "作答进度"
                        } else {
                            "当前选择"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = draftSummary.ifBlank { "未选择" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RainPrimaryButton(
                    text = label,
                    enabled = hasDraft,
                    loading = activeSession.isSubmittingAnswer,
                    hapticLevel = RainHapticLevel.CONFIRM,
                    onClick = { onSubmitAnswer(false) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun formatAiShortKeyText(problem: ClassroomProblem): String = when (problem.type) {
    QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.VOTE ->
        problem.aiSuggestedAnswer.joinToString("、")
    QuestionType.JUDGE -> problem.aiSuggestedAnswer.joinToString("、") { raw ->
        if (raw.equals("true", true)) "正确" else if (raw.equals("false", true)) "错误" else raw
    }
    QuestionType.FILL -> problem.aiSuggestedAnswer.take(2).joinToString(" / ")
    QuestionType.SUBJECTIVE -> if (problem.aiSuggestedAnswer.isNotEmpty()) "参考要点" else ""
}

private fun formatAiRecommendationText(problem: ClassroomProblem): String = when (problem.type) {
    QuestionType.JUDGE -> problem.aiSuggestedAnswer.joinToString("、") { raw ->
        val matchedOpt = problem.options.firstOrNull { it.key.equals(raw, ignoreCase = true) }
        when {
            raw.equals("true", true) || matchedOpt?.text?.contains("对") == true || matchedOpt?.text?.contains("正确") == true ->
                matchedOpt?.text ?: "正确"
            raw.equals("false", true) || matchedOpt?.text?.contains("错") == true ->
                matchedOpt?.text ?: "错误"
            else -> matchedOpt?.text ?: raw
        }
    }
    QuestionType.FILL -> problem.aiSuggestedAnswer.mapIndexed { idx, v ->
        "第${idx + 1}空：$v"
    }.joinToString(" ｜ ")
    QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.VOTE ->
        problem.aiSuggestedAnswer.joinToString("；") { key ->
            val text = problem.options.firstOrNull { it.key.equals(key, ignoreCase = true) }?.text
            if (!text.isNullOrBlank()) "$key · $text" else "选项 $key"
        }
    QuestionType.SUBJECTIVE -> problem.aiSuggestedAnswer.joinToString("\n")
}

private fun formatSubmittedDisplay(problem: ClassroomProblem): String {
    if (problem.submittedAnswer.isEmpty()) return ""
    return when (problem.type) {
        QuestionType.JUDGE -> {
            val raw = problem.submittedAnswer.first()
            problem.options.firstOrNull { it.key.equals(raw, ignoreCase = true) }?.text
                ?: if (raw.equals("true", true)) "正确" else if (raw.equals("false", true)) "错误" else raw
        }
        QuestionType.FILL -> {
            val filled = problem.submittedAnswer.count { it.isNotBlank() }
            if (filled == 0) "" else "已填 $filled 空"
        }
        QuestionType.SUBJECTIVE -> {
            val txt = problem.submittedAnswer.joinToString("\n").trim()
            if (txt.length > 14) "${txt.take(14)}…" else txt
        }
        else -> problem.formattedSubmittedSummary
    }
}

@Composable
private fun ProblemAnswerInputSection(
    problem: ClassroomProblem,
    selectedSingle: String,
    selectedMulti: Set<String>,
    fillBlankInputs: List<String>,
    subjectiveInput: String,
    enabled: Boolean,
    onSelectSingle: (String) -> Unit,
    onToggleMulti: (String) -> Unit,
    onUpdateFillBlank: (Int, String) -> Unit,
    onUpdateSubjective: (String) -> Unit,
) {
    val tokens = LocalRainTokens.current
    val focusManager = LocalFocusManager.current

    when (problem.type) {
        QuestionType.SINGLE -> {
            RainGroupedOptionList(
                options = problem.options.map { opt ->
                    RainGroupedOptionItem(
                        key = opt.key,
                        label = opt.text,
                        selected = selectedSingle.equals(opt.key, ignoreCase = true),
                        onClick = { onSelectSingle(opt.key) },
                    )
                },
                isMultiSelect = false,
                enabled = enabled,
            )
        }

        QuestionType.JUDGE -> {
            val judgeOptions = problem.options.ifEmpty {
                listOf(
                    com.rainclass.pro.core.model.ProblemOption("true", "正确"),
                    com.rainclass.pro.core.model.ProblemOption("false", "错误"),
                )
            }
            RainGroupedOptionList(
                options = judgeOptions.take(2).mapIndexed { idx, opt ->
                    val isTrueOption = idx == 0 ||
                        opt.key.equals("true", true) ||
                        opt.text.contains("对") ||
                        opt.text.contains("正")
                    RainGroupedOptionItem(
                        key = if (isTrueOption) "对" else "错",
                        label = opt.text,
                        selected = selectedSingle.equals(opt.key, ignoreCase = true),
                        leadingIcon = if (isTrueOption) RainIcons.Check else RainIcons.Close,
                        onClick = { onSelectSingle(opt.key) },
                    )
                },
                isMultiSelect = false,
                enabled = enabled,
            )
        }

        QuestionType.MULTIPLE, QuestionType.VOTE -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (problem.type == QuestionType.MULTIPLE) {
                        "可多选 · 已选 ${if (selectedMulti.isEmpty()) "0 项" else selectedMulti.sorted().joinToString("、")}"
                    } else {
                        "课堂投票${if (problem.isAnonymous) "（匿名）" else ""} · 已选 ${if (selectedMulti.isEmpty()) "0 项" else selectedMulti.sorted().joinToString("、")}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RainGroupedOptionList(
                    options = problem.options.map { opt ->
                        RainGroupedOptionItem(
                            key = opt.key,
                            label = opt.text,
                            selected = opt.key in selectedMulti,
                            onClick = { onToggleMulti(opt.key) },
                        )
                    },
                    isMultiSelect = true,
                    enabled = enabled,
                )
            }
        }

        QuestionType.FILL -> {
            val blankCount = problem.blankCount.coerceIn(1, 12)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "共 $blankCount 个填空，按顺序填写对应答案：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (i in 0 until blankCount) {
                    val value = fillBlankInputs.getOrElse(i) { "" }
                    val isLast = i == blankCount - 1
                    OutlinedTextField(
                        value = value,
                        onValueChange = { onUpdateFillBlank(i, it) },
                        enabled = enabled,
                        label = { Text("第 ${i + 1} 空") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { focusManager.clearFocus() },
                        ),
                        shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        QuestionType.SUBJECTIVE -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = subjectiveInput,
                    onValueChange = onUpdateSubjective,
                    enabled = enabled,
                    label = { Text("输入主观题作答内容") },
                    placeholder = { Text("请输入解题思路与结论，支持直接提交或超时补交…") },
                    minLines = 3,
                    maxLines = 8,
                    shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "已输入 ${subjectiveInput.length} 字",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

private fun computeDraftDisplaySummary(
    session: LiveClassSession,
    problem: ClassroomProblem,
): String = when (problem.type) {
    QuestionType.SINGLE -> if (session.selectedOption.isBlank()) "" else "选项 ${session.selectedOption}"
    QuestionType.JUDGE -> {
        val key = session.selectedOption.trim()
        if (key.isEmpty()) "" else {
            val opt = problem.options.firstOrNull { it.key.equals(key, ignoreCase = true) }
            opt?.text ?: if (key.equals("true", true)) "正确" else if (key.equals("false", true)) "错误" else key
        }
    }
    QuestionType.MULTIPLE, QuestionType.VOTE ->
        if (session.selectedOptions.isEmpty()) "" else "选项 ${session.selectedOptions.sorted().joinToString("、")}"
    QuestionType.FILL -> {
        val filled = session.fillBlankInputs.count { it.isNotBlank() }
        if (filled == 0) "" else "已填 $filled/${problem.blankCount.coerceAtLeast(1)} 空"
    }
    QuestionType.SUBJECTIVE -> {
        val trimmed = session.subjectiveInput.trim()
        if (trimmed.isEmpty()) "" else "${trimmed.length} 字"
    }
}

@Composable
private fun SlideTopThumbnailTile(
    slide: SlideItem,
    selected: Boolean,
    isTeacherPage: Boolean,
    tileHeight: Dp = 56.dp,
    onClick: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val tileShape = ContinuousRoundedCornerShape(tokens.controlRadius)
    val scale by animateFloatAsState(
        targetValue = if (selected && !perf.isReducedMotion) 1.03f else 0.97f,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "topThumbScale",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            slide.hasProblem -> tokens.warningContent.copy(alpha = 0.85f)
            isTeacherPage -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "topThumbBorder",
    )

    Box(
        modifier = Modifier
            .height(tileHeight)
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(tileShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                border = BorderStroke(if (selected) 2.2.dp else if (slide.hasProblem || isTeacherPage) 1.3.dp else 0.75.dp, borderColor),
                shape = tileShape,
            )
            .elasticClickable(pressedScale = 0.93f, onClick = onClick),
    ) {
        SlideThumbnailContent(
            slide = slide,
            modifier = Modifier.fillMaxSize(),
        )

        if (isTeacherPage) {
            Surface(
                shape = RoundedCornerShape(tokens.pillRadius),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp),
            ) {
                Text(
                    text = "师",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        if (slide.hasProblem) {
            // WCAG-safe warningSolid / onWarningSolid (fixes white-on-bright-yellow contrast failure in Dark Mode!)
            Surface(
                shape = RoundedCornerShape(tokens.pillRadius),
                color = tokens.warningSolid,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp),
            ) {
                Text(
                    text = "题",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = tokens.onWarningSolid,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyClassroomScreenBody(
    state: RainClassUiState,
    onCycleDemoScenario: () -> Unit,
    onRefreshLiveDetection: () -> Unit,
    onOpenCoursewareForCourse: (Course) -> Unit,
    onOpenCoursewareTab: () -> Unit,
    onOpenAiTab: () -> Unit,
    useSideNavRail: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val bottomPadding = rememberBottomNavContentPadding(useSideNavRail = useSideNavRail)

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = tokens.spacing.screenHorizontal,
                end = tokens.spacing.screenHorizontal,
                top = 12.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
        ) {
        item(key = "empty_classroom_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "实时课堂",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.rainHeading(),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.isSyncingDashboard) "正在检测是否有正在授课的课程…" else "开课后将自动同步课件与随堂测验",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                RainFilterChip(
                    selected = false,
                    onClick = if (state.isLiveAccountMode) onRefreshLiveDetection else onCycleDemoScenario,
                    label = if (state.isLiveAccountMode) {
                        if (state.isSyncingDashboard) "检测中…" else "检测开课"
                    } else {
                        state.demoLiveScenario.label
                    },
                    leadingIcon = if (state.isLiveAccountMode) Icons.Rounded.Refresh else Icons.Rounded.Tune,
                )
            }
        }

        item(key = "empty_classroom_card") {
            RainSurfaceCard(
                contentPadding = 22.dp,
                cornerRadius = tokens.heroCardRadius,
                tactileExtrusion = false,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(ContinuousRoundedCornerShape(tokens.icon.badgeContainerRadius))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Text(
                        text = "当前没有正在授课的课程",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "RainClass Pro 会自动同步开课信号；老师开始授课时，实时 PPT 与随堂测验将直接呈现于此。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val isLargeFont = rememberIsLargeFontScale()
                    val isDownloading = state.pdfTask.isRunning
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackVertically = isLargeFont || maxWidth < 270.dp
                        if (stackVertically) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ClassroomQuickActionCard(
                                    title = "下载课件",
                                    icon = Icons.Rounded.FolderCopy,
                                    isBusy = isDownloading,
                                    onClick = onOpenCoursewareTab,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                ClassroomQuickActionCard(
                                    title = "AI 伴学",
                                    icon = Icons.Rounded.AutoAwesome,
                                    isBusy = false,
                                    onClick = onOpenAiTab,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ClassroomQuickActionCard(
                                    title = "下载课件",
                                    icon = Icons.Rounded.FolderCopy,
                                    isBusy = isDownloading,
                                    onClick = onOpenCoursewareTab,
                                    modifier = Modifier.weight(1f),
                                )
                                ClassroomQuickActionCard(
                                    title = "AI 伴学",
                                    icon = Icons.Rounded.AutoAwesome,
                                    isBusy = false,
                                    onClick = onOpenAiTab,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.courses.isNotEmpty()) {
            item(key = "empty_classroom_courses") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RainSectionHeader(
                        title = "课后复习",
                        trailing = "全部课件",
                        onTrailingClick = onOpenCoursewareTab,
                    )
                    RainGroupedListContainer(
                        items = state.courses,
                        onItemClick = onOpenCoursewareForCourse,
                    ) { course ->
                        val info = CourseDisplayFormatter.format(
                            rawName = course.name,
                            rawClassName = course.className,
                            rawTermName = course.termName,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CourseTeacherAvatar(
                                course = course,
                                sizeDp = tokens.density.courseAvatarSize.value.toInt(),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info.displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(course.teacher)
                                        if (course.deckCount > 0) append(" · ${course.deckCount} 份课件")
                                        if (info.termLabel.isNotBlank()) append(" · ${info.termLabel}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ClassroomQuickActionCard(
    title: String,
    icon: ImageVector,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = LocalRainTokens.current
    val shape = ContinuousRoundedCornerShape(14.dp)
    val bgColor = if (enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else tokens.subtleSurface
    val contentColor = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Surface(
        shape = shape,
        color = bgColor,
        contentColor = contentColor,
        modifier = modifier
            .height(60.dp)
            .clip(shape)
            .elasticClickable(
                enabled = enabled,
                pressedScale = 0.97f,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ClassroomStudioPreview() {
    RainClassTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ClassroomStudioScreen(
                state = RainClassUiState(),
                onCycleDemoScenario = {},
                onSelectLiveSession = {},
                onToggleFollow = {},
                onJumpToSlide = {},
                onOpenFullscreen = {},
                onSelectOption = {},
                onSubmitAnswer = {},
                onResetTimer = {},
                onToggleMockProblem = {},
                onOpenAiSolve = {},
                onOpenCoursewareForCourse = {},
                onOpenCoursewareTab = {},
            )
        }
    }
}
