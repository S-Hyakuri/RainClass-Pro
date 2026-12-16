package com.rainclass.pro.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalAccessibilityManager
import com.rainclass.pro.core.designsystem.shape.continuousSoftShadow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CastForEducation
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CastForEducation
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rainclass.pro.core.designsystem.components.RainCountdownBadge
import com.rainclass.pro.core.designsystem.components.RainFloatingNavBar
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainNavItem
import com.rainclass.pro.core.designsystem.components.RainSideNavRail
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainThemeBackdrop
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.motion.LocalRainSharedTransitionScope
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.pdf.PdfShareHelper
import com.rainclass.pro.core.service.ClassroomSoundPlayer
import com.rainclass.pro.core.service.LessonMonitorService
import com.rainclass.pro.feature.auth.DisposableLoginScreen
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rainclass.pro.ui.components.FullscreenLandscapeSlideOverlay
import com.rainclass.pro.ui.screens.AiCompanionScreen
import com.rainclass.pro.ui.screens.ClassroomStudioScreen
import com.rainclass.pro.ui.screens.CourseCoursewareDetailScreen
import com.rainclass.pro.ui.screens.CoursewareHubScreen
import com.rainclass.pro.ui.screens.CoursewareReaderScreen
import com.rainclass.pro.ui.screens.DownloadsManagerScreen
import com.rainclass.pro.ui.screens.HomeScreen
import com.rainclass.pro.ui.screens.SettingsScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor

@android.annotation.SuppressLint(
    "StateFlowValueCalledInComposition",
    "UnusedMaterial3ScaffoldPaddingParameter",
)
@Composable
fun RainClassApp(
    viewModel: MainViewModel = viewModel(),
    onEnsureNotificationPermission: () -> Unit = {},
) {
    val state by viewModel.contentUiState.collectAsStateWithLifecycle()
    val accessibility = LocalAccessibilityManager.current
    var notice by remember { mutableStateOf("") }
    val destinations = remember { MainDestination.entries }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val useSideNavRail = shouldUseSideNavRail(configuration.screenWidthDp, configuration.screenHeightDp)
    var isExitingFullscreen by remember { mutableStateOf(false) }
    var isLandscapeSplitLocked by remember { mutableStateOf(false) }
    var wasLandscapeBeforeFullscreen by remember { mutableStateOf(false) }
    var courseDetailOriginTag by remember { mutableStateOf("courseware") }
    var readerOriginTag by remember { mutableStateOf("course_detail") }

    fun handleSharePdf(uriString: String, fileName: String) {
        PdfShareHelper.sharePdf(context, uriString, fileName).onFailure { err ->
            viewModel.reconcileExportedPdfFiles(showNoticeIfCleared = false)
            viewModel.showSnackbar(err.message ?: "无法调起系统分享，请重新导出 PDF")
        }
    }

    fun handleOpenPdf(uriString: String) {
        PdfShareHelper.openPdf(context, uriString).onFailure { err ->
            viewModel.reconcileExportedPdfFiles(showNoticeIfCleared = false)
            viewModel.showSnackbar(err.message ?: "未找到可用的 PDF 阅读器或文件已移除")
        }
    }

    // Automatically reconcile local exported PDFs whenever the user returns from system Files app
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.reconcileExportedPdfFiles(showNoticeIfCleared = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Taps switch directly via RenderNode graphicsLayer (zero remeasure / zero DisplayList eviction).
    // Drag scrubs smoothly in RenderNode phase without recomposing RainClassApp or any screen.
    val tabState = androidx.compose.runtime.key(state.readingOwner) {
        androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    }
    val initialIdx = remember(viewModel) { viewModel.selectedDestination.value.ordinal }
    val selectedIndexState = remember { mutableIntStateOf(initialIdx) }
    val visitedMaskState = remember(state.readingOwner) { mutableIntStateOf(1 shl initialIdx) }
    LaunchedEffect(viewModel, state.readingOwner) {
        viewModel.selectedDestination.collect { dest ->
            val idx = dest.ordinal
            selectedIndexState.intValue = idx
            val nextMask = visitedMaskState.intValue or (1 shl idx)
            if (nextMask != visitedMaskState.intValue) {
                visitedMaskState.intValue = nextMask
            }
        }
    }
    val dragActiveState = remember { mutableStateOf(false) }
    val dragOffsetState = remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun resetDrag() {
        settleJob?.cancel()
        dragActiveState.value = false
    }

    val openedCoursewareCourse = state.openedCoursewareCourse
    var lastOpenedCoursewareCourse by remember { mutableStateOf<Course?>(null) }
    if (openedCoursewareCourse != null) {
        lastOpenedCoursewareCourse = openedCoursewareCourse
    }
    val openedReaderDeck = state.openedReaderDeck
    var lastOpenedReaderDeck by remember { mutableStateOf<CoursewareDeck?>(null) }
    if (openedReaderDeck != null) {
        lastOpenedReaderDeck = openedReaderDeck
    }
    val hasCoursewareDetail = openedCoursewareCourse != null
    val hasReaderOverlay = openedReaderDeck != null
    val hasAnyPushedLayer = state.showSettings || state.showDownloadsManager || hasCoursewareDetail || hasReaderOverlay || state.showLoginOverlay

    fun toggleLandscapeSplitScreen() {
        val next = !isLandscapeSplitLocked
        isLandscapeSplitLocked = next
        val activity = context.findActivity()
        activity?.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun enterSlideFullscreen(source: FullscreenSource = FullscreenSource.CLASSROOM) {
        isExitingFullscreen = false
        wasLandscapeBeforeFullscreen = isLandscape || isLandscapeSplitLocked
        val activity = context.findActivity()
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        viewModel.openSlideFullscreen(source)
    }

    fun requestExitSlideFullscreen() {
        if (isExitingFullscreen) return
        isExitingFullscreen = true
        val activity = context.findActivity()
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.show(WindowInsetsCompat.Type.systemBars())
        if (wasLandscapeBeforeFullscreen) {
            activity?.requestedOrientation = if (isLandscapeSplitLocked) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            viewModel.closeSlideFullscreen()
            isExitingFullscreen = false
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isExitingFullscreen, isLandscape) {
        if (!isExitingFullscreen) return@LaunchedEffect
        if (!isLandscape) {
            viewModel.closeSlideFullscreen()
            isExitingFullscreen = false
        } else {
            delay(480L)
            viewModel.closeSlideFullscreen()
            isExitingFullscreen = false
        }
    }

    DisposableEffect(context) {
        onDispose {
            val activity = context.findActivity()
            val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        notice = msg
        delay(accessibility?.calculateRecommendedTimeoutMillis(3500L, containsText = true) ?: 3500L)
        viewModel.consumeSnackbar()
    }

    BackHandler(enabled = hasAnyPushedLayer && !state.isSlideFullscreen && !state.showLoginOverlay) {
        when {
            hasReaderOverlay -> viewModel.closeDeckReader()
            state.showDownloadsManager -> viewModel.closeDownloadsManager()
            state.showSettings -> viewModel.navigateBackFromSettings()
            hasCoursewareDetail -> viewModel.closeCoursewareDetail()
        }
    }

    // contentUiState already pins selectedDestination to HOME -> === identity preserved across tab switches
    val contentState = state

    // Stable remembered callbacks so tab screens skip recomposition completely on tab switches
    val stableCallbacks = remember(viewModel, context) {
        RainStableCallbacks(
            openLogin = { viewModel.openLogin(viewModel.uiState.value.host) },
            switchToLive = { viewModel.setDemoModeEnabled(false) },
            refreshDashboard = { viewModel.refreshLiveDashboard(silent = false) },
            openCourseFromHome = { course ->
                courseDetailOriginTag = "home"
                viewModel.openCourse(course)
            },
            openFeedFromHome = { feed ->
                courseDetailOriginTag = "home"
                viewModel.openFeedItem(feed)
            },
            openCoursewareTab = { viewModel.selectDestination(MainDestination.COURSEWARE) },
            openSettings = { viewModel.openSettings() },
            openAiSettings = { viewModel.openSettings(SettingsSubPage.AI_MODELS) },
            openClassroomFullscreen = { enterSlideFullscreen(FullscreenSource.CLASSROOM) },
            openAiSolve = { viewModel.triggerClassroomAiSolve(stayInClassroom = false) },
            openAiSolveInSplit = { viewModel.triggerClassroomAiSolve(stayInClassroom = true) },
            openCoursewareFromClass = { course ->
                courseDetailOriginTag = "classroom"
                viewModel.openCoursewareForCourse(course.id)
            },
            scheduleDelayedAlert = {
                onEnsureNotificationPermission()
                LessonMonitorService.scheduleDelayedTestAlert(context, delaySeconds = 5)
                viewModel.showSnackbar("已预约 5 秒后锁屏推题通知，现在可切后台或按电源键锁屏验证！")
            },
            toggleBgMonitor = { enabled ->
                if (enabled) {
                    onEnsureNotificationPermission()
                    LessonMonitorService.startMonitoring(context)
                } else {
                    LessonMonitorService.stopMonitoring(context)
                }
                viewModel.setBackgroundMonitorEnabled(enabled)
            },
            openReaderFromHub = { deck ->
                readerOriginTag = "courseware"
                viewModel.openDeckReader(deck)
            },
            openCourseDecksFromHub = { courseId ->
                courseDetailOriginTag = "courseware"
                viewModel.openCoursewareForCourse(courseId)
            },
            sendAiMessage = { prompt -> viewModel.sendAiMessage(prompt) },
            updateAiDraft = { text ->
                viewModel.updateAiDraft(viewModel.uiState.value.activeAiSessionId, text)
            },
            toggleLandscape = { toggleLandscapeSplitScreen() },
            sharePdf = ::handleSharePdf,
            openPdf = ::handleOpenPdf,
        )
    }

    RainClassTheme(preferences = state.themePreferences) {
        val activeTokens = LocalRainTokens.current
        val perf = LocalRainPerformanceProfile.current
        val themeTabDurationMs = RainMotion.tabTransitionDurationMs(activeTokens.motion, perf.isReducedMotion)

        CompositionLocalProvider(LocalRainSharedTransitionScope provides null) {
            RainThemeBackdrop(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { _ ->
                    val shellPushProgress by animateFloatAsState(
                        targetValue = if (hasAnyPushedLayer) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = if (perf.isReducedMotion) 1 else themeTabDurationMs,
                            easing = RainMotion.FlClashEaseOut,
                        ),
                        label = "shellPushProgress",
                    )

                    val navItems = remember(state.totalPendingProblemsCount) {
                        listOf(
                            RainNavItem(
                                id = MainDestination.HOME.id,
                                label = MainDestination.HOME.label,
                                selectedIcon = RainIcons.HomeActive,
                                unselectedIcon = RainIcons.Home,
                            ),
                            RainNavItem(
                                id = MainDestination.CLASSROOM.id,
                                label = MainDestination.CLASSROOM.label,
                                selectedIcon = RainIcons.BoardActive,
                                unselectedIcon = RainIcons.Board,
                                badgeCount = state.totalPendingProblemsCount,
                            ),
                            RainNavItem(
                                id = MainDestination.COURSEWARE.id,
                                label = MainDestination.COURSEWARE.label,
                                selectedIcon = RainIcons.FolderActive,
                                unselectedIcon = RainIcons.Folder,
                            ),
                            RainNavItem(
                                id = MainDestination.AI.id,
                                label = MainDestination.AI.label,
                                selectedIcon = RainIcons.AiActive,
                                unselectedIcon = RainIcons.Ai,
                            ),
                        )
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Adaptive four-destination navigation
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (hasAnyPushedLayer || state.isSlideFullscreen) {
                                        Modifier.semantics { hideFromAccessibility() }
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (activeTokens.motion.useBouncySprings && !perf.isReducedMotion) {
                                        Modifier.graphicsLayer {
                                            val s = lerp(1f, 0.96f, shellPushProgress)
                                            scaleX = s
                                            scaleY = s
                                            translationX = -size.width * 0.04f * shellPushProgress
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                if (useSideNavRail) {
                                    SideNavRailBridge(
                                        items = navItems,
                                        selectedDestinationFlow = viewModel.selectedDestination,
                                        onSelectIndex = { targetIdx ->
                                            viewModel.selectDestination(destinations[targetIdx])
                                        },
                                    )
                                }

                                TabStageHost(
                                    destinations = destinations,
                                    visitedMaskState = visitedMaskState,
                                    preferLightweightEffects = perf.preferLightweightEffects,
                                    readingOwner = state.readingOwner,
                                    contentState = contentState,
                                    selectedIndexState = selectedIndexState,
                                    dragActiveState = dragActiveState,
                                    dragOffsetState = dragOffsetState,
                                    useSideNavRail = useSideNavRail,
                                    isLandscapeSplitLocked = isLandscapeSplitLocked,
                                    tabState = tabState,
                                    viewModel = viewModel,
                                    callbacks = stableCallbacks,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }

                            AdaptiveBottomNavDock(
                                useSideNavRail = useSideNavRail,
                                reducedMotion = perf.isReducedMotion,
                                items = navItems,
                                selectedDestinationFlow = viewModel.selectedDestination,
                                selectionProgressProvider = { selectedIndexState.intValue.toFloat() },
                                onSelectIndex = { index ->
                                    resetDrag()
                                    selectedIndexState.intValue = index
                                    val nextMask = visitedMaskState.intValue or (1 shl index)
                                    if (nextMask != visitedMaskState.intValue) visitedMaskState.intValue = nextMask
                                    viewModel.selectDestination(destinations[index])
                                },
                                onScrubProgress = { _ ->
                                    // Decoupled indicator scrub (#9): page content stays stationary and intermediate tabs never pre-load
                                },
                                onScrubEnd = { target ->
                                    if (target in destinations.indices && target != selectedIndexState.intValue) {
                                        resetDrag()
                                        selectedIndexState.intValue = target
                                        val nextMask = visitedMaskState.intValue or (1 shl target)
                                        if (nextMask != visitedMaskState.intValue) visitedMaskState.intValue = nextMask
                                        viewModel.selectDestination(destinations[target])
                                    }
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                            }

                            // Smooth dim scrim under Level-2 pages & Settings — also blocks all touch pass-through
                            val scrimAlpha = shellPushProgress * 0.24f
                            if (scrimAlpha > 0.005f || hasAnyPushedLayer) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = scrimAlpha))
                                        .pointerInput(hasAnyPushedLayer) {
                                            if (hasAnyPushedLayer) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent(PointerEventPass.Initial)
                                                            .changes
                                                            .forEach { it.consume() }
                                                    }
                                                }
                                            }
                                        },
                                )
                            }

                            val isCourseDetailCovered = state.showSettings || state.showDownloadsManager || hasReaderOverlay || state.showLoginOverlay
                            val isSettingsCovered = state.showDownloadsManager || hasReaderOverlay || state.showLoginOverlay
                            val isDownloadsCovered = hasReaderOverlay || state.showLoginOverlay

                            // Level-2 Pushed Page: Course-Specific Courseware Download Manager
                            AnimatedVisibility(
                                visible = hasCoursewareDetail,
                                enter = if (perf.isReducedMotion) {
                                    fadeIn(tween(80))
                                } else {
                                    fadeIn(tween(themeTabDurationMs, easing = RainMotion.FlClashEaseOut)) + slideInHorizontally(
                                        animationSpec = tween(durationMillis = themeTabDurationMs, easing = RainMotion.FlClashEaseOut),
                                        initialOffsetX = { fullWidth -> (fullWidth * 0.14f).toInt() },
                                    )
                                },
                                exit = if (perf.isReducedMotion) {
                                    fadeOut(tween(60))
                                } else {
                                    fadeOut(tween(180, easing = RainMotion.EmphasizedAccelerate)) + slideOutHorizontally(
                                        animationSpec = tween(durationMillis = 200, easing = RainMotion.FlClashEaseOut),
                                        targetOffsetX = { fullWidth -> (fullWidth * 0.14f).toInt() },
                                    )
                                },
                            ) {
                                val displayCourse = openedCoursewareCourse ?: lastOpenedCoursewareCourse
                                if (displayCourse != null) {
                                    RainThemeBackdrop(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (isCourseDetailCovered) {
                                                    Modifier
                                                        .semantics { hideFromAccessibility() }
                                                        .blockLayerTouch()
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    ) {
                                        CourseCoursewareDetailScreen(
                                            course = displayCourse,
                                            state = state,
                                            onBack = viewModel::closeCoursewareDetail,
                                            onOpenDownloads = { viewModel.openDownloadsManager(DownloadsOrigin.COURSEWARE_DETAIL) },
                                            onRefreshDecks = { viewModel.refreshOpenedCourseDecks(silent = false) },
                                            onOpenDeckReader = { deck ->
                                                readerOriginTag = "course_detail"
                                                viewModel.openDeckReader(deck)
                                            },
                                            onSelectFilter = viewModel::setDeckFilter,
                                            onToggleOnlyProblems = viewModel::toggleOnlyProblemDecks,
                                            onToggleSelectDeck = viewModel::toggleDeckSelection,
                                            onSelectAllDecks = viewModel::selectAllCourseDecks,
                                            onClearSelection = viewModel::clearSelectedDecks,
                                            onStartBatchExport = viewModel::startBatchPdfExport,
                                            onCancelExport = viewModel::cancelPdfExport,
                                            onAskAi = viewModel::askAiAboutDeck,
                                            onTogglePdfDedup = viewModel::setPdfDedupEnabled,
                                            onExportSingleDeck = viewModel::exportSingleDeckToPdf,
                                            onSharePdf = ::handleSharePdf,
                                            onOpenPdf = ::handleOpenPdf,
                                            onSampleDeckPreview = viewModel::requestVisibleDeckPreviewSample,
                                            onReLogin = stableCallbacks.openLogin,
                                            sharedOriginTag = courseDetailOriginTag,
                                            isSharedVisible = hasCoursewareDetail,
                                            isCoveredByOverlay = isCourseDetailCovered,
                                            activeReaderDeckId = if (hasReaderOverlay && readerOriginTag == "course_detail") {
                                                openedReaderDeck?.id
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            // Smooth Pushed Settings Overlay (kept mounted underneath Downloads Manager so returning restores exact subpage & scroll)
                            AnimatedVisibility(
                                visible = state.showSettings,
                                enter = if (perf.isReducedMotion) {
                                    fadeIn(tween(80))
                                } else {
                                    slideInHorizontally(
                                        animationSpec = tween(durationMillis = themeTabDurationMs, easing = RainMotion.FlClashEaseOut),
                                        initialOffsetX = { fullWidth -> fullWidth },
                                    )
                                },
                                exit = if (perf.isReducedMotion) {
                                    fadeOut(tween(60))
                                } else {
                                    slideOutHorizontally(
                                        animationSpec = tween(durationMillis = 200, easing = RainMotion.FlClashEaseOut),
                                        targetOffsetX = { fullWidth -> fullWidth },
                                    )
                                },
                            ) {
                                RainThemeBackdrop(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (isSettingsCovered) {
                                                Modifier
                                                    .semantics { hideFromAccessibility() }
                                                    .blockLayerTouch()
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    SettingsScreen(
                                        state = state,
                                        onBack = viewModel::navigateBackFromSettings,
                                        onSelectSubPage = viewModel::selectSettingsSubPage,
                                        onAddAccount = viewModel::openLogin,
                                        onSwitchAccount = viewModel::switchAccount,
                                        onRemoveAccount = viewModel::removeAccount,
                                        onRefreshDashboard = { viewModel.refreshLiveDashboard(silent = false) },
                                        onToggleDemoMode = viewModel::setDemoModeEnabled,
                                        onSelectThemeMode = viewModel::setThemeMode,
                                        onTogglePdfDedup = viewModel::setPdfDedupEnabled,
                                        onSelectAiProfile = viewModel::selectAiProfile,
                                        onSelectAiModel = viewModel::selectActiveAiModel,
                                        onReorderAiProfiles = viewModel::reorderAiProfiles,
                                        onReorderModelsInProfile = viewModel::reorderModelsInProfile,
                                        onLoadAiApiKey = viewModel::loadAiApiKey,
                                        onSaveAiProfile = viewModel::saveAiProfile,
                                        onDeleteAiProfile = viewModel::deleteAiProfile,
                                        onTestAiConnection = viewModel::testAiConnectivity,
                                        onFetchAiModels = viewModel::fetchAvailableAiModels,
                                        onToggleCollapseThinking = viewModel::setCollapseThinkingEnabled,
                                        onToggleNotify = { enabled ->
                                            if (enabled) onEnsureNotificationPermission()
                                            viewModel.setNotifyEnabled(enabled)
                                        },
                                        onVolumeChange = viewModel::setNotifyVolume,
                                        onSelectAlertTone = viewModel::setAlertTone,
                                        onPreviewAlertTone = { tone ->
                                            ClassroomSoundPlayer.playAlert(
                                                context = context,
                                                tone = tone,
                                                volume = state.notifyVolume,
                                                vibrate = false,
                                            )
                                        },
                                        onToggleBackgroundMonitor = { enabled ->
                                            if (enabled) {
                                                onEnsureNotificationPermission()
                                                LessonMonitorService.startMonitoring(context)
                                            } else {
                                                LessonMonitorService.stopMonitoring(context)
                                            }
                                            viewModel.setBackgroundMonitorEnabled(enabled)
                                        },
                                        onScheduleDelayedTestAlert = {
                                            onEnsureNotificationPermission()
                                            LessonMonitorService.scheduleDelayedTestAlert(context, delaySeconds = 5)
                                            viewModel.showSnackbar("已预约 5 秒后锁屏推题演练，现在可按电源键锁屏验证！")
                                        },
                                        onToggleProtocolLog = viewModel::setProtocolDebugLogEnabled,
                                        onClearProtocolLogs = viewModel::clearProtocolLogs,
                                        onExportProtocolLogs = viewModel::exportProtocolLogsText,
                                        onCopiedLogsNotice = {
                                            viewModel.showSnackbar("脱敏协议日志已复制到剪贴板")
                                        },
                                        onShowNotice = viewModel::showSnackbar,
                                        onSimulatorUrlChange = viewModel::updateSimulatorUrlDraft,
                                        onConnectSimulator = { url ->
                                            onEnsureNotificationPermission()
                                            LessonMonitorService.startMonitoring(context)
                                            viewModel.setBackgroundMonitorEnabled(true)
                                            viewModel.connectLocalSimulator(url)
                                        },
                                        onDisconnectSimulator = viewModel::disconnectLocalSimulator,
                                        onOpenDownloads = {
                                            viewModel.openDownloadsManager(DownloadsOrigin.SETTINGS)
                                        },
                                    )
                                }
                            }

                            // Level-2/3 Pushed Page: Dedicated Downloads Manager ("下载管理") — always renders ABOVE Settings & Course Detail
                            AnimatedVisibility(
                                visible = state.showDownloadsManager,
                                enter = if (perf.isReducedMotion) {
                                    fadeIn(tween(80))
                                } else {
                                    slideInHorizontally(
                                        animationSpec = tween(durationMillis = themeTabDurationMs, easing = RainMotion.FlClashEaseOut),
                                        initialOffsetX = { fullWidth -> fullWidth },
                                    )
                                },
                                exit = if (perf.isReducedMotion) {
                                    fadeOut(tween(60))
                                } else {
                                    slideOutHorizontally(
                                        animationSpec = tween(durationMillis = 200, easing = RainMotion.FlClashEaseOut),
                                        targetOffsetX = { fullWidth -> fullWidth },
                                    )
                                },
                            ) {
                                RainThemeBackdrop(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (isDownloadsCovered) {
                                                Modifier
                                                    .semantics { hideFromAccessibility() }
                                                    .blockLayerTouch()
                                            } else {
                                                Modifier.consumeBackgroundTouch()
                                            },
                                        ),
                                ) {
                                    DownloadsManagerScreen(
                                        state = state,
                                        onBack = viewModel::closeDownloadsManager,
                                        onReconcileLocalFiles = {
                                            viewModel.reconcileExportedPdfFiles(showNoticeIfCleared = true)
                                        },
                                        onCancelPdfExport = viewModel::cancelPdfExport,
                                        onOpenDeckReader = { deck ->
                                            readerOriginTag = "downloads"
                                            viewModel.openDeckReader(deck)
                                        },
                                        onOpenPdf = ::handleOpenPdf,
                                        onSharePdf = ::handleSharePdf,
                                        onReExportDeck = viewModel::exportSingleDeckToPdf,
                                        onAskAi = viewModel::askAiAboutDeck,
                                        activeReaderDeckId = if (hasReaderOverlay && readerOriginTag == "downloads") {
                                            openedReaderDeck?.id
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }

                            // Level-3 Pushed Page: Native HD Courseware Slide Viewer (above Downloads & Course Detail)
                            AnimatedVisibility(
                                visible = hasReaderOverlay,
                                enter = fadeIn(tween(if (perf.isReducedMotion) 80 else themeTabDurationMs, easing = RainMotion.FlClashEaseOut)),
                                exit = fadeOut(tween(if (perf.isReducedMotion) 60 else 180, easing = RainMotion.EmphasizedAccelerate)),
                            ) {
                                val displayDeck = openedReaderDeck ?: lastOpenedReaderDeck
                                if (displayDeck != null) {
                                    RainThemeBackdrop(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .consumeBackgroundTouch(),
                                    ) {
                                        CoursewareReaderScreen(
                                            deck = displayDeck,
                                            slides = state.readerSlides,
                                            currentPageIndex = state.readerCurrentPageIndex,
                                            isLoading = state.isLoadingReaderSlides,
                                            errorMessage = state.readerErrorMessage,
                                            onBack = viewModel::closeDeckReader,
                                            onRetry = viewModel::retryLoadReaderDeck,
                                            onSelectSlidePage = viewModel::selectReaderSlide,
                                            onOpenFullscreen = { enterSlideFullscreen(FullscreenSource.READER) },
                                            onAskAi = viewModel::askAiAboutDeckSlide,
                                            isSessionExpired = state.readerSessionExpired,
                                            onReLogin = stableCallbacks.openLogin,
                                            loadingStatus = state.readerLoadingStatus,
                                            isExportingThisDeck = state.pdfTask.isRunning && state.pdfTask.deckId == displayDeck.id,
                                            exportProgress = state.pdfTask.progress,
                                            onExportDeckPdf = viewModel::exportSingleDeckToPdf,
                                            onShareDeckPdf = ::handleSharePdf,
                                            sharedOriginTag = readerOriginTag,
                                            isSharedVisible = hasReaderOverlay,
                                        )
                                    }
                                }
                            }

                    // One-Shot Disposable Login WebView Overlay (Destroyed immediately after credential extraction)
                    AnimatedVisibility(
                        visible = state.showLoginOverlay,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(150)),
                    ) {
                        DisposableLoginScreen(
                            host = state.loginTargetHost,
                            onVerifyCapture = viewModel::verifyWebLogin,
                            onLoginSuccess = viewModel::onWebLoginSuccess,
                            onDismiss = viewModel::closeLogin,
                        )
                    }

                    // In-App Expressive Floating Quiz Alert Capsule Banner (tnum countdown + CTA + swipe-up dismiss + 48dp close)
                    AnimatedVisibility(
                        visible = state.inAppQuizBanner != null && !state.isSlideFullscreen,
                        enter = if (perf.isReducedMotion) {
                            fadeIn(tween(80))
                        } else {
                            slideInVertically(
                                animationSpec = tween(themeTabDurationMs, easing = RainMotion.FlClashEaseOut),
                                initialOffsetY = { -it },
                            ) + fadeIn(tween(180))
                        },
                        exit = if (perf.isReducedMotion) {
                            fadeOut(tween(60))
                        } else {
                            slideOutVertically(
                                animationSpec = tween(180, easing = RainMotion.EmphasizedAccelerate),
                                targetOffsetY = { -it },
                            ) + fadeOut(tween(140))
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .zIndex(20f)
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        val banner = state.inAppQuizBanner
                        if (banner != null) {
                            InAppQuizBannerCard(
                                banner = banner,
                                countdownSecondsFlow = viewModel.countdownSeconds,
                                onOpenClassroom = { viewModel.handleNotificationOpenClassroom(banner.sessionId) },
                                onDismiss = viewModel::dismissInAppQuizBanner,
                            )
                        }
                    }

                    // Fullscreen Landscape Maximized PPT Viewer Overlay (shared by Classroom & HD Courseware Reader)
                    AnimatedVisibility(
                        visible = state.isSlideFullscreen,
                        enter = fadeIn(tween(100)),
                        exit = fadeOut(tween(140)),
                    ) {
                        val isReaderFs = state.fullscreenSource == FullscreenSource.READER && state.readerSlides.isNotEmpty()
                        val fsSlides = if (isReaderFs) state.readerSlides else state.liveSlides
                        val fsCurrent = if (isReaderFs) {
                            state.currentReaderSlide ?: state.readerSlides.firstOrNull() ?: state.currentSlide
                        } else {
                            state.currentSlide
                        }
                        FullscreenLandscapeSlideOverlay(
                            slides = fsSlides,
                            currentSlide = fsCurrent,
                            teacherSlidePage = if (isReaderFs) -1 else state.teacherSlidePage,
                            followTeacher = if (isReaderFs) false else state.followTeacher,
                            isExiting = isExitingFullscreen,
                            onToggleFollow = viewModel::toggleFollowTeacher,
                            onSelectSlide = if (isReaderFs) viewModel::selectReaderSlide else viewModel::jumpToSlide,
                            onDismiss = ::requestExitSlideFullscreen,
                            showFollowButton = !isReaderFs,
                        )
                    }
                }
                // Informational only. No click handler or hit target over the page.
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.snackbarMessage != null,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    enter = fadeIn(RainMotion.popupExpandSpec(perf.isReducedMotion)),
                    exit = fadeOut(RainMotion.popupCollapseSpec(perf.isReducedMotion)),
                ) {
                    val shape = ContinuousRoundedCornerShape(activeTokens.cardRadius)
                    val palette = MaterialTheme.colorScheme
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onPrimaryContainer,
                        modifier = Modifier.widthIn(max = 480.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .continuousSoftShadow(shape = shape, elevation = 6.dp)
                            .background(palette.primaryContainer, shape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Consumes any pointer event on a covered underlying overlay so clicks/drags never leak beneath the top page. */
private fun Modifier.blockLayerTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

/** Stops unhandled taps on empty background areas of a top overlay from passing through to layers below. */
private fun Modifier.consumeBackgroundTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
        }
    }
}

@androidx.compose.runtime.Stable
private class RainStableCallbacks(
    val openLogin: () -> Unit,
    val switchToLive: () -> Unit,
    val refreshDashboard: () -> Unit,
    val openCourseFromHome: (Course) -> Unit,
    val openFeedFromHome: (com.rainclass.pro.core.model.FeedItem) -> Unit,
    val openCoursewareTab: () -> Unit,
    val openSettings: () -> Unit,
    val openAiSettings: () -> Unit,
    val openClassroomFullscreen: () -> Unit,
    val openAiSolve: () -> Unit,
    val openAiSolveInSplit: () -> Unit,
    val openCoursewareFromClass: (Course) -> Unit,
    val scheduleDelayedAlert: () -> Unit,
    val toggleBgMonitor: (Boolean) -> Unit,
    val openReaderFromHub: (CoursewareDeck) -> Unit,
    val openCourseDecksFromHub: (String) -> Unit,
    val sendAiMessage: (String) -> Boolean,
    val updateAiDraft: (String) -> Unit,
    val toggleLandscape: () -> Unit,
    val sharePdf: (String, String) -> Unit,
    val openPdf: (String) -> Unit,
)

/**
 * Isolated 4-tab viewport host:
 * - Keeps visited tabs permanently composed & placed with cached HWUI RenderNodes.
 * - Reads `selectedIndexState`, `dragActiveState`, and `dragOffsetState` strictly inside the
 *   `graphicsLayer` draw/property phase so tab taps and horizontal nav drags cause ZERO
 *   recomposition, ZERO re-measure, ZERO re-layout, and ZERO DisplayList re-recording.
 * - Hidden tabs get `alpha = 0f` (HWUI skips draw completely) and `translationX = 2 * width`
 *   (Compose pointer hit-testing skips off-screen bounds in O(1)).
 */
@Composable
private fun SideNavRailBridge(
    items: List<RainNavItem>,
    selectedDestinationFlow: kotlinx.coroutines.flow.StateFlow<MainDestination>,
    onSelectIndex: (Int) -> Unit,
) {
    val selectedDestination by selectedDestinationFlow.collectAsStateWithLifecycle()
    RainSideNavRail(
        items = items,
        selectedId = selectedDestination.id,
        onSelectIndex = onSelectIndex,
    )
}

@Composable
private fun TabStageHost(
    destinations: List<MainDestination>,
    visitedMaskState: androidx.compose.runtime.State<Int>,
    preferLightweightEffects: Boolean,
    readingOwner: String,
    contentState: RainClassUiState,
    selectedIndexState: androidx.compose.runtime.State<Int>,
    dragActiveState: androidx.compose.runtime.State<Boolean>,
    dragOffsetState: androidx.compose.runtime.State<Float>,
    useSideNavRail: Boolean,
    isLandscapeSplitLocked: Boolean,
    tabState: androidx.compose.runtime.saveable.SaveableStateHolder,
    viewModel: MainViewModel,
    callbacks: RainStableCallbacks,
    modifier: Modifier = Modifier,
) {
    val visitedMask = visitedMaskState.value
    Box(modifier = modifier) {
        destinations.forEachIndexed { pageIndex, destination ->
            val isVisited = if (preferLightweightEffects) {
                selectedIndexState.value == pageIndex
            } else {
                (visitedMask and (1 shl pageIndex)) != 0
            }
            if (isVisited) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Content stays completely stationary during nav bar drag; switches cleanly once on release (#9)
                            val active = pageIndex == selectedIndexState.value
                            alpha = if (active) 1f else 0f
                            translationX = if (active) 0f else size.width * 2f
                        }
                        .semantics {
                            if (selectedIndexState.value != pageIndex) hideFromAccessibility()
                        },
                ) {
                    tabState.SaveableStateProvider("$readingOwner:${destination.id}") {
                        when (destination) {
                            MainDestination.HOME -> HomeScreen(
                                state = contentState,
                                onCycleDemoScenario = viewModel::cycleDemoLiveScenario,
                                onOpenLogin = callbacks.openLogin,
                                onSwitchToLiveAccount = callbacks.switchToLive,
                                onRefreshDashboard = callbacks.refreshDashboard,
                                onLoadMoreFeed = viewModel::loadMoreFeedHistory,
                                onSelectLiveSession = viewModel::selectLiveSession,
                                onEnterLiveSession = viewModel::enterLiveSession,
                                onOpenCourse = callbacks.openCourseFromHome,
                                onOpenFeedItem = callbacks.openFeedFromHome,
                                onOpenCourseware = callbacks.openCoursewareTab,
                                onOpenSettings = callbacks.openSettings,
                                countdownSecondsFlow = viewModel.countdownSeconds,
                                activeSharedCourseId = null,
                                isTabActive = true,
                                useSideNavRail = useSideNavRail,
                            )
                            MainDestination.CLASSROOM -> ClassroomStudioScreen(
                                state = contentState,
                                onCycleDemoScenario = viewModel::cycleDemoLiveScenario,
                                onRefreshLiveDetection = callbacks.refreshDashboard,
                                onSelectLiveSession = viewModel::selectLiveSession,
                                onToggleFollow = viewModel::toggleFollowTeacher,
                                onJumpToSlide = viewModel::jumpToSlide,
                                onFocusProblem = viewModel::focusProblem,
                                onOpenFullscreen = callbacks.openClassroomFullscreen,
                                onSelectOption = viewModel::selectOption,
                                onToggleMultiOption = viewModel::toggleMultiOption,
                                onUpdateFillBlank = viewModel::updateFillBlankInput,
                                onUpdateSubjective = viewModel::updateSubjectiveInput,
                                onSubmitAnswer = viewModel::submitAnswer,
                                onResetTimer = viewModel::resetMockProblemTimer,
                                onToggleMockProblem = viewModel::toggleMockActiveProblem,
                                onCycleDemoQuestionType = viewModel::cycleDemoQuestionType,
                                onScheduleDelayedTestAlert = callbacks.scheduleDelayedAlert,
                                onToggleBackgroundMonitor = callbacks.toggleBgMonitor,
                                onOpenAiSolve = callbacks.openAiSolve,
                                onOpenAiSolveInSplitPane = callbacks.openAiSolveInSplit,
                                onApplyAiSuggestion = viewModel::applyAiAnswersToClassroom,
                                onOpenCoursewareForCourse = callbacks.openCoursewareFromClass,
                                onOpenCoursewareTab = callbacks.openCoursewareTab,
                                countdownSecondsFlow = viewModel.countdownSeconds,
                                isLandscapeSplitLocked = isLandscapeSplitLocked,
                                onToggleLandscapeSplit = callbacks.toggleLandscape,
                                useSideNavRail = useSideNavRail,
                                embeddedAiContent = if (useSideNavRail) {
                                    { onAppliedAnswer ->
                                        AiCompanionScreen(
                                            state = contentState,
                                            onSetMode = viewModel::setAiMode,
                                            onSelectAiProfile = viewModel::selectAiProfile,
                                            onSelectAiModel = viewModel::selectActiveAiModel,
                                            onSelectReasoningEffort = viewModel::setActiveAiReasoningEffort,
                                            onReorderAiProfiles = viewModel::reorderAiProfiles,
                                            onReorderModelsInProfile = viewModel::reorderModelsInProfile,
                                            onOpenAiSettings = callbacks.openAiSettings,
                                            onToggleCollapseThinking = viewModel::setCollapseThinkingEnabled,
                                            onToggleAttachCurrentSlide = viewModel::toggleAttachCurrentSlide,
                                            onAttachCurrentSlideForCompanion = viewModel::attachCurrentSlideForCompanion,
                                            onToggleSlideAttachment = viewModel::toggleSlideAttachment,
                                            onAddLocalPhotoAttachment = viewModel::addLocalPhotoAttachment,
                                            onRemoveAttachment = viewModel::removeAiAttachment,
                                            onStartNewSession = viewModel::startNewAiSession,
                                            onSelectSession = viewModel::selectAiSession,
                                            onDeleteSession = viewModel::deleteAiSession,
                                            onToggleThinking = viewModel::toggleThinkingExpanded,
                                            onSendMessage = callbacks.sendAiMessage,
                                            onUpdateDraft = callbacks.updateAiDraft,
                                            onReturnToOrigin = viewModel::returnToAiContextAnchor,
                                            onDismissOriginAnchor = viewModel::clearAiContextAnchor,
                                            onRetryLastMessage = viewModel::retryLastAiMessage,
                                            onStopStreaming = viewModel::stopAiStreaming,
                                            onCopiedNotice = viewModel::showSnackbar,
                                            onQuickApplyAnswer = { answers, qType ->
                                                viewModel.applyAiAnswersToClassroom(answers, qType)
                                                onAppliedAnswer()
                                            },
                                            useSideNavRail = true,
                                            isEmbeddedInSplitPane = true,
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                            MainDestination.COURSEWARE -> CoursewareHubScreen(
                                state = contentState,
                                onOpenReader = callbacks.openReaderFromHub,
                                onOpenCourseDecks = callbacks.openCourseDecksFromHub,
                                onOpenDownloads = { viewModel.openDownloadsManager(DownloadsOrigin.COURSEWARE_HUB) },
                                onCancelPdfExport = viewModel::cancelPdfExport,
                                onSharePdf = callbacks.sharePdf,
                                onOpenPdf = callbacks.openPdf,
                                activeSharedCourseId = null,
                                isTabActive = true,
                                useSideNavRail = useSideNavRail,
                            )
                            MainDestination.AI -> AiCompanionScreen(
                                state = contentState,
                                onSetMode = viewModel::setAiMode,
                                onSelectAiProfile = viewModel::selectAiProfile,
                                onSelectAiModel = viewModel::selectActiveAiModel,
                                onSelectReasoningEffort = viewModel::setActiveAiReasoningEffort,
                                onReorderAiProfiles = viewModel::reorderAiProfiles,
                                onReorderModelsInProfile = viewModel::reorderModelsInProfile,
                                onOpenAiSettings = callbacks.openAiSettings,
                                onToggleCollapseThinking = viewModel::setCollapseThinkingEnabled,
                                onToggleAttachCurrentSlide = viewModel::toggleAttachCurrentSlide,
                                onAttachCurrentSlideForCompanion = viewModel::attachCurrentSlideForCompanion,
                                onToggleSlideAttachment = viewModel::toggleSlideAttachment,
                                onAddLocalPhotoAttachment = viewModel::addLocalPhotoAttachment,
                                onRemoveAttachment = viewModel::removeAiAttachment,
                                onStartNewSession = viewModel::startNewAiSession,
                                onSelectSession = viewModel::selectAiSession,
                                onDeleteSession = viewModel::deleteAiSession,
                                onToggleThinking = viewModel::toggleThinkingExpanded,
                                onSendMessage = callbacks.sendAiMessage,
                                onUpdateDraft = callbacks.updateAiDraft,
                                onReturnToOrigin = viewModel::returnToAiContextAnchor,
                                onDismissOriginAnchor = viewModel::clearAiContextAnchor,
                                onRetryLastMessage = viewModel::retryLastAiMessage,
                                onStopStreaming = viewModel::stopAiStreaming,
                                onCopiedNotice = viewModel::showSnackbar,
                                onQuickApplyAnswer = viewModel::applyAiAnswersToClassroom,
                                useSideNavRail = useSideNavRail,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Isolates IME bottom-inset observation to the bottom navigation dock only so 120Hz keyboard
 * animations never trigger full-tree recomposition of the 4-tab stage.
 */
@Composable
private fun AdaptiveBottomNavDock(
    useSideNavRail: Boolean,
    reducedMotion: Boolean,
    items: List<RainNavItem>,
    selectedDestinationFlow: kotlinx.coroutines.flow.StateFlow<MainDestination>,
    selectionProgressProvider: () -> Float,
    onSelectIndex: (Int) -> Unit,
    onScrubProgress: (Float) -> Unit,
    onScrubEnd: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedDestination by selectedDestinationFlow.collectAsStateWithLifecycle()
    val selectedId = selectedDestination.id
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    AnimatedVisibility(
        visible = !useSideNavRail && !isImeVisible,
        enter = if (reducedMotion) {
            fadeIn(tween(60))
        } else {
            slideInVertically(
                animationSpec = tween(durationMillis = 160, easing = RainMotion.FlClashEaseOut),
                initialOffsetY = { it },
            ) + fadeIn(tween(140))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(50))
        } else {
            slideOutVertically(
                animationSpec = tween(durationMillis = 120, easing = RainMotion.EmphasizedAccelerate),
                targetOffsetY = { it },
            ) + fadeOut(tween(100))
        },
        modifier = modifier,
    ) {
        // Unified bottom navigation dock across ALL 4 tabs including AI (#15)
        RainFloatingNavBar(
            items = items,
            floatAboveContent = false,
            selectedId = selectedId,
            selectionProgressProvider = selectionProgressProvider,
            onSelectIndex = onSelectIndex,
            onScrubProgress = onScrubProgress,
            onScrubEnd = onScrubEnd,
        )
    }
}

@Composable
private fun InAppQuizBannerCard(
    banner: com.rainclass.pro.core.model.LessonEvent.ProblemUnlocked,
    countdownSecondsFlow: kotlinx.coroutines.flow.StateFlow<Map<String, Int>>,
    onOpenClassroom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val countdownMap by countdownSecondsFlow.collectAsStateWithLifecycle()
    val remaining = countdownMap[banner.sessionId] ?: banner.problem.limitSeconds
    val bannerBg = MaterialTheme.colorScheme.primaryContainer
    var dragAccumY by remember(banner.problem.problemId) { mutableFloatStateOf(0f) }

    Surface(
        shape = ContinuousRoundedCornerShape(tokens.cardRadius),
        color = bannerBg,
        shadowElevation = safeSurfaceShadowElevation(tokens.elevation.floatingBar, bannerBg),
        border = tokens.border.cardColor.takeIf { it != Color.Transparent && tokens.border.cardWidth > 0.dp }
            ?.let { androidx.compose.foundation.BorderStroke(tokens.border.cardWidth, it) },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .pointerInput(banner.problem.problemId) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumY += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccumY < -42f) {
                            onDismiss()
                        }
                        dragAccumY = 0f
                    },
                    onDragCancel = { dragAccumY = 0f },
                )
            }
            .clip(ContinuousRoundedCornerShape(tokens.cardRadius))
            .elasticClickable(onClick = onOpenClassroom),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${banner.courseName} · ${banner.problem.type.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (banner.problem.limitSeconds > 0) {
                        RainCountdownBadge(
                            remainingSeconds = remaining,
                            minWidth = 62.dp,
                        )
                    }
                }
                Text(
                    text = banner.problem.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    contentDescription = "关闭测验提示条",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
