package com.rainclass.pro.ui.screens

import android.net.Uri
import androidx.compose.ui.draw.clipToBounds
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.content.FileProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTextActionButton
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainResponsive
import com.rainclass.pro.core.designsystem.foundation.rememberIsLargeFontScale
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.continuousSoftShadow
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.designsystem.theme.RainNavChromeStyle
import com.rainclass.pro.core.designsystem.theme.RainSystemBarsSync
import com.rainclass.pro.core.designsystem.theme.TabularNumericTextStyle
import com.rainclass.pro.core.model.AiAttachment
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningCapabilities
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.AiWorkspaceMode
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideSourceMode
import com.rainclass.pro.ui.AiOriginAnchor
import com.rainclass.pro.ui.RainClassUiState
import com.rainclass.pro.ui.resolveAiWidePaneMetrics
import com.rainclass.pro.ui.components.AiVendorIcon
import com.rainclass.pro.ui.components.CodexReasoningEffortSlider
import com.rainclass.pro.ui.components.ReorderableAiProviderModelList
import com.rainclass.pro.ui.components.RichAiContentView
import com.rainclass.pro.ui.components.SlideThumbnailContent
import com.rainclass.pro.ui.components.HistorySessionDeleteButton
import com.rainclass.pro.ui.components.ThinkingDepthFloatingPanel
import com.rainclass.pro.ui.components.ThinkingDepthMorphOverlay
import com.rainclass.pro.ui.components.ThinkingDepthTriggerButton
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.exp

private enum class AiComposerPopup {
    NONE,
    ATTACHMENT,
    THINKING,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCompanionScreen(
    state: RainClassUiState,
    onSetMode: (AiWorkspaceMode) -> Unit = {},
    onSelectAiProfile: (String) -> Unit = {},
    onSelectAiModel: (profileId: String, modelId: String) -> Unit = { _, _ -> },
    onSelectReasoningEffort: (AiReasoningEffort) -> Unit = {},
    onReorderAiProfiles: (List<String>) -> Unit = {},
    onReorderModelsInProfile: (profileId: String, orderedModels: List<String>) -> Unit = { _, _ -> },
    onOpenAiSettings: () -> Unit = {},
    onToggleCollapseThinking: (Boolean) -> Unit = {},
    onToggleAttachCurrentSlide: () -> Unit = {},
    onAttachCurrentSlideForCompanion: () -> Boolean = {
        onToggleAttachCurrentSlide()
        true
    },
    onToggleSlideAttachment: (SlideItem) -> Unit = {},
    onAddLocalPhotoAttachment: (String) -> Unit = {},
    onRemoveAttachment: (String) -> Unit = {},
    onStartNewSession: () -> Unit = {},
    onSelectSession: (String) -> Unit = {},
    onDeleteSession: (String) -> Unit = {},
    onToggleThinking: (String) -> Unit,
    onSendMessage: (String) -> Boolean,
    onUpdateDraft: (String) -> Unit = {},
    onReturnToOrigin: () -> Unit = {},
    onDismissOriginAnchor: () -> Unit = {},
    onRetryLastMessage: () -> Unit = {},
    onStopStreaming: () -> Unit = {},
    onCopiedNotice: (String) -> Unit = {},
    onQuickApplyAnswer: (List<String>, QuestionType?) -> Unit,
    useSideNavRail: Boolean = false,
    isEmbeddedInSplitPane: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val isLargeFont = rememberIsLargeFontScale()
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val draft = state.aiDraftBySession[state.activeAiSessionId].orEmpty()
    var showModelControlSheet by remember { mutableStateOf(false) }
    var showSlidePicker by remember { mutableStateOf(false) }
    var showSessionHistorySheet by remember { mutableStateOf(false) }
    var activePopup by remember { mutableStateOf(AiComposerPopup.NONE) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var composerHeightPx by remember { mutableIntStateOf(0) }
    var zoomedAttachment by remember { mutableStateOf<AttachmentPreviewItem?>(null) }
    val listState = rememberLazyListState()

    BackHandler(enabled = activePopup != AiComposerPopup.NONE) {
        activePopup = AiComposerPopup.NONE
    }

    // Zero-recomposition Layout-phase IME sync matching unified bottom nav dock across all 4 tabs (#15)
    val restingBottomInset = remember(useSideNavRail, tokens.components.navChrome, tokens.density.navBarHeight) {
        if (useSideNavRail) {
            WindowInsets(bottom = 8.dp)
        } else {
            val isFloating = tokens.components.navChrome == RainNavChromeStyle.FLOATING_CAPSULE ||
                tokens.components.navChrome == RainNavChromeStyle.FLOATING_GLASS_DOCK
            val extra = if (isFloating) 20.dp else 4.dp
            WindowInsets(bottom = tokens.density.navBarHeight + extra)
        }
    }
    val bottomInsetsModifier = if (isEmbeddedInSplitPane) {
        Modifier.padding(bottom = 4.dp)
    } else {
        Modifier.windowInsetsPadding(
            WindowInsets.ime.union(WindowInsets.navigationBars.add(restingBottomInset)),
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAddLocalPhotoAttachment(uri.toString())
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val capturedUri = pendingCameraUri
        val capturedFile = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (success && capturedUri != null) {
            onAddLocalPhotoAttachment(capturedUri.toString())
        } else {
            runCatching { capturedFile?.delete() }
        }
    }

    fun launchSystemCameraCapture() {
        runCatching {
            val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(captureDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile,
            )
            pendingCameraFile = photoFile
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraFile?.let { f -> runCatching { f.delete() } }
            pendingCameraFile = null
            pendingCameraUri = null
            onCopiedNotice("无法启动系统相机，请检查相机可用性或改用相册选择")
        }
    }

    val activeProfile = state.activeAiProfile
    val hasConfiguredApi = activeProfile != null && activeProfile.hasApiKey
    val hasLiveSlides = state.activeSession != null && state.liveSlides.isNotEmpty()
    val boundSlide = if (state.slideSourceMode == SlideSourceMode.TEACHER) {
        state.activeSession?.teacherSlide
    } else {
        state.activeSession?.currentSlide
    }
    val activeCurrentSlide = boundSlide
        ?: state.currentReaderSlide
        ?: state.aiContextAnchor?.let { anchor ->
            anchor.slidesSnapshot.firstOrNull { it.pageIndex == anchor.slidePageIndex }
                ?: anchor.slidesSnapshot.firstOrNull()
        }
    val currentSlideAttached = activeCurrentSlide != null && state.aiAttachments.any {
        it.slidePageIndex == activeCurrentSlide.pageIndex && it.localUri == null
    }
    val activeReasoningSpec = remember(
        activeProfile?.baseUrl,
        activeProfile?.effectiveModel,
        activeProfile?.providerId,
        activeProfile?.modelCapabilities,
    ) {
        if (activeProfile == null) {
            null
        } else {
            AiReasoningCapabilities.forChat(
                baseUrl = activeProfile.baseUrl,
                model = activeProfile.effectiveModel,
                providerId = activeProfile.providerId,
                capabilityMeta = activeProfile.capabilityMetaFor(),
            )
        }
    }
    val currentReasoningEffort = remember(activeProfile?.reasoningEffort, activeReasoningSpec) {
        activeReasoningSpec?.resolveEffort(activeProfile?.reasoningEffort ?: AiReasoningEffort.AUTO)
            ?: AiReasoningEffort.AUTO
    }
    LaunchedEffect(activeReasoningSpec?.isAdjustable) {
        if (activePopup == AiComposerPopup.THINKING && activeReasoningSpec?.isAdjustable != true) {
            activePopup = AiComposerPopup.NONE
        }
    }
    val thinkingMorphProgress = remember { Animatable(0f) }
    val attachmentPopupProgress = remember { Animatable(0f) }
    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var miniCapsuleBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var expandedPanelBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var expandedTrackBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(activePopup, activeReasoningSpec?.isAdjustable, perf.isReducedMotion) {
        val showThinking = activePopup == AiComposerPopup.THINKING && activeReasoningSpec?.isAdjustable == true
        val target = if (showThinking) 1f else 0f
        if (perf.isReducedMotion) {
            thinkingMorphProgress.snapTo(target)
        } else {
            thinkingMorphProgress.animateTo(
                targetValue = target,
                animationSpec = if (target > thinkingMorphProgress.value) {
                    RainMotion.morphExpandSpec(false)
                } else {
                    RainMotion.morphCollapseSpec(false)
                },
            )
        }
    }

    LaunchedEffect(activePopup, perf.isReducedMotion) {
        val showAttachment = activePopup == AiComposerPopup.ATTACHMENT
        val target = if (showAttachment) 1f else 0f
        if (perf.isReducedMotion) {
            attachmentPopupProgress.snapTo(target)
        } else {
            attachmentPopupProgress.animateTo(
                targetValue = target,
                animationSpec = if (target > attachmentPopupProgress.value) {
                    RainMotion.popupExpandSpec(false)
                } else {
                    RainMotion.popupCollapseSpec(false)
                },
            )
        }
    }

    val availableSlides = remember(
        state.aiContextAnchor,
        state.liveSlides,
        state.readerSlides,
        state.openedReaderDeck,
        state.activeSession,
    ) {
        when {
            !state.aiContextAnchor?.slidesSnapshot.isNullOrEmpty() -> state.aiContextAnchor!!.slidesSnapshot
            state.readerSlides.isNotEmpty() && state.openedReaderDeck != null -> state.readerSlides
            state.activeSession != null -> state.liveSlides
            else -> emptyList()
        }
    }

    // --- Unified Single-Control-Point Smooth Auto-Scroll Engine (per session) ---
    var autoFollowBottom by androidx.compose.runtime.saveable.rememberSaveable(state.activeAiSessionId) { mutableStateOf(true) }
    var smoothScrollRequestSeq by remember(state.activeAiSessionId) { mutableIntStateOf(0) }
    var hasPositionedInitialSession by remember(state.activeAiSessionId) { mutableStateOf(false) }
    var userMovedDownward by remember(state.activeAiSessionId) { mutableStateOf(false) }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val reArmThresholdPx = with(density) { 24.dp.toPx() }
    val showScrollToBottomThresholdPx = with(density) { 32.dp.toPx() }
    val latestIsStreaming by rememberUpdatedState(state.isAiStreaming)
    val latestMessagesSize by rememberUpdatedState(state.aiMessages.size)
    val latestReducedMotion by rememberUpdatedState(perf.isReducedMotion)

    val scrollMetrics by remember(listState) {
        derivedStateOf { listState.measureAiScrollMetrics() }
    }
    val isFarEnoughFromBottom by remember(showScrollToBottomThresholdPx) {
        derivedStateOf {
            scrollMetrics.totalItemsCount > 0 &&
                (!scrollMetrics.isLastItemVisible || scrollMetrics.distanceToBottomPx > showScrollToBottomThresholdPx)
        }
    }

    // Re-arm ONLY when user intentionally scrolls downward back within ~24dp of true bottom.
    // Content growth / LaTeX expansion never sets userMovedDownward and never steals scroll back.
    LaunchedEffect(
        state.activeAiSessionId,
        isUserDragging,
        listState.isScrollInProgress,
        scrollMetrics.distanceToBottomPx,
        scrollMetrics.isLastItemVisible,
    ) {
        if (!autoFollowBottom && shouldReArmAutoFollow(scrollMetrics, reArmThresholdPx, userMovedDownward)) {
            autoFollowBottom = true
            userMovedDownward = false
        } else if (!isUserDragging && !listState.isScrollInProgress && userMovedDownward) {
            if (shouldReArmAutoFollow(scrollMetrics, reArmThresholdPx, userMovedDownward = true)) {
                autoFollowBottom = true
            }
            userMovedDownward = false
        }
    }

    // Detect intentional upward vs downward user gesture immediately; upward yields control on first pixel.
    val scrollBreakConnection = remember(state.activeAiSessionId) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0.5f) {
                        autoFollowBottom = false
                        userMovedDownward = false
                    } else if (available.y < -0.5f) {
                        userMovedDownward = true
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y > 0.5f || available.y > 0.5f) {
                        autoFollowBottom = false
                        userMovedDownward = false
                    } else if (consumed.y < -0.5f) {
                        userMovedDownward = true
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y > 0f) {
                    autoFollowBottom = false
                    userMovedDownward = false
                } else if (available.y < 0f) {
                    userMovedDownward = true
                }
                return Velocity.Zero
            }
        }
    }

    // Single unified scroll controller per session:
    // - Direct snap on initial load of an existing session (never sweeps 0..N).
    // - Frame-coalesced exponential glide for sends, "回到底部", streaming chunks, LaTeX resize, images, IME.
    // - One post-stream settle correction ONLY if still following; never moves when user scrolled up.
    LaunchedEffect(state.activeAiSessionId) {
        suspend fun snapDirectlyToTrueBottom() {
            val total = listState.layoutInfo.totalItemsCount.takeIf { it > 0 } ?: latestMessagesSize
            if (total <= 0) return
            runCatching { listState.scrollToItem(total - 1, scrollOffset = 0) }
            repeat(5) {
                withFrameNanos { }
                if (!autoFollowBottom || isUserDragging) return
                val m = listState.measureAiScrollMetrics()
                if (m.distanceToBottomPx <= 1 && m.isLastItemVisible) return
                val step = if (m.isLastItemVisible) m.distanceToBottomPx.toFloat() else maxOf(m.viewportHeightPx.toFloat(), 400f)
                runCatching { listState.scrollBy(step) }
            }
        }

        suspend fun glideSmoothlyToTrueBottom() {
            var lastFrameNanos = 0L
            var idleFrames = 0
            while (autoFollowBottom && !isUserDragging) {
                val nowNanos = withFrameNanos { it }
                val dtSec = if (lastFrameNanos == 0L) 0.016f
                else ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastFrameNanos = nowNanos

                if (!autoFollowBottom || isUserDragging) break
                val metrics = listState.measureAiScrollMetrics()
                if (metrics.totalItemsCount <= 0) break

                if (metrics.isLastItemVisible && metrics.distanceToBottomPx <= 1) {
                    idleFrames++
                    if (!latestIsStreaming && idleFrames >= 2) break
                } else {
                    idleFrames = 0
                    val step = computeSmoothScrollStep(
                        remainingPx = metrics.distanceToBottomPx.toFloat(),
                        dtSec = dtSec,
                        viewportHeightPx = metrics.viewportHeightPx,
                        isLastItemVisible = metrics.isLastItemVisible,
                        isReducedMotion = latestReducedMotion,
                    )
                    if (step > 0f) {
                        runCatching { listState.scrollBy(step) }
                    }
                }
            }
        }

        var prevStreaming = latestIsStreaming
        var prevHandledRequestSeq = smoothScrollRequestSeq
        snapshotFlow {
            val m = listState.measureAiScrollMetrics()
            Triple(
                Triple(autoFollowBottom, isUserDragging, latestIsStreaming),
                Triple(m.distanceToBottomPx, m.isLastItemVisible, m.totalItemsCount),
                smoothScrollRequestSeq,
            )
        }.collect { (flags, metricsTuple, reqSeq) ->
            val (following, dragging, streaming) = flags
            val (distancePx, lastVisible, totalItems) = metricsTuple
            val streamJustFinished = prevStreaming && !streaming
            prevStreaming = streaming

            if (totalItems == 0) return@collect

            // First arrival of messages for an existing session: snap straight to bottom once
            if (!hasPositionedInitialSession) {
                hasPositionedInitialSession = true
                if (following && !dragging && !streaming && reqSeq == prevHandledRequestSeq) {
                    snapDirectlyToTrueBottom()
                    return@collect
                }
            }

            val explicitRequest = reqSeq != prevHandledRequestSeq
            if (explicitRequest) {
                prevHandledRequestSeq = reqSeq
            }

            if (streamJustFinished) {
                // Single post-stream correction ONLY if still following
                if (following && !dragging) {
                    repeat(2) { withFrameNanos { } }
                    if (autoFollowBottom && !isUserDragging) {
                        val settled = listState.measureAiScrollMetrics()
                        if (!settled.isLastItemVisible || settled.distanceToBottomPx > 1) {
                            glideSmoothlyToTrueBottom()
                        }
                    }
                }
                return@collect
            }

            if (following && !dragging && (explicitRequest || streaming || !lastVisible || distancePx > 1)) {
                glideSmoothlyToTrueBottom()
            }
        }
    }

    val submitCurrentDraft: () -> Unit = {
        if (!state.isAiStreaming) {
            if (!hasConfiguredApi) {
                activePopup = AiComposerPopup.NONE
                onOpenAiSettings()
            } else {
                val accepted = onSendMessage(draft)
                if (accepted) {
                    activePopup = AiComposerPopup.NONE
                    showModelControlSheet = false
                    showSlidePicker = false
                    showSessionHistorySheet = false
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    autoFollowBottom = true
                    userMovedDownward = false
                    hasPositionedInitialSession = true
                    smoothScrollRequestSeq++
                }
            }
        }
    }

    if (showSlidePicker) {
        MultiSlideAttachmentDialog(
            slides = availableSlides,
            selectedSlidePages = state.aiAttachments.mapNotNull { it.slidePageIndex }.toSet(),
            onToggleSlide = onToggleSlideAttachment,
            onDismiss = { showSlidePicker = false },
        )
    }

    BackHandler(enabled = showModelControlSheet) { showModelControlSheet = false }
    var headerHeightPx by remember { mutableStateOf(0) }
    val modelArrow by animateFloatAsState(
        if (showModelControlSheet) 180f else 0f,
        RainMotion.chevronRotateSpec(perf.isReducedMotion),
        label = "modelMenuChevron",
    )

    if (showSessionHistorySheet) {
        AiSessionHistorySheet(
            sessions = state.aiSessions,
            activeSessionId = state.activeAiSessionId,
            onStartNewSession = {
                showSessionHistorySheet = false
                autoFollowBottom = true
                onStartNewSession()
            },
            onSelectSession = { sessionId ->
                showSessionHistorySheet = false
                autoFollowBottom = true
                onSelectSession(sessionId)
            },
            onDeleteSession = onDeleteSession,
            onDismiss = { showSessionHistorySheet = false },
        )
    }

    zoomedAttachment?.let { previewItem ->
        ZoomableAttachmentViewerDialog(
            item = previewItem,
            onDismiss = { zoomedAttachment = null },
        )
    }

    val historySidebarListState = rememberLazyListState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (isEmbeddedInSplitPane) Modifier else Modifier.statusBarsPadding())
            .then(bottomInsetsModifier),
    ) {
        val widePane = remember(maxWidth, isEmbeddedInSplitPane) {
            resolveAiWidePaneMetrics(
                availableWidthDp = maxWidth.value.toInt(),
                isEmbeddedInSplitPane = isEmbeddedInSplitPane,
            )
        }
        LaunchedEffect(widePane.showPersistentHistorySidebar) {
            if (widePane.showPersistentHistorySidebar && showSessionHistorySheet) {
                showSessionHistorySheet = false
            }
        }

        val columnWidthMod = if (isEmbeddedInSplitPane) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.widthIn(max = 960.dp).fillMaxWidth()
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (widePane.showPersistentHistorySidebar) 16.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (widePane.showPersistentHistorySidebar) 16.dp else 0.dp),
        ) {
            if (widePane.showPersistentHistorySidebar) {
                AiHistorySidebarPane(
                    sessions = state.aiSessions,
                    activeSessionId = state.activeAiSessionId,
                    listState = historySidebarListState,
                    onStartNewSession = {
                        autoFollowBottom = true
                        onStartNewSession()
                    },
                    onSelectSession = { sessionId ->
                        autoFollowBottom = true
                        onSelectSession(sessionId)
                    },
                    onDeleteSession = onDeleteSession,
                    modifier = Modifier
                        .width(widePane.sidebarWidthDp.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = columnWidthMod.fillMaxHeight(),
                ) {
        // 1. Unified AI Header: Session History (narrow) + Model Selector + New Chat (Apple Scheme A)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .onSizeChanged { headerHeightPx = it.height }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!widePane.showPersistentHistorySidebar) {
                RainActionIconButton(
                    onClick = { showModelControlSheet = false; showSessionHistorySheet = true },
                    contentDescription = "历史会话列表",
                ) {
                    Icon(
                        imageVector = RainIcons.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                val headerDisplayName = when {
                    activeProfile == null -> "未配置模型"
                    else -> activeProfile.activeModelDisplayName.ifBlank { activeProfile.name.ifBlank { "未配置模型" } }
                }
                val effortSuffix = activeProfile?.reasoningEffort
                    ?.takeIf { activeReasoningSpec?.isSupported == true && it != AiReasoningEffort.AUTO }
                    ?.let { " · 思考 ${it.label}" }
                    .orEmpty()
                val headerSubtitle = when {
                    activeProfile == null -> "待配置 API 密钥"
                    !activeProfile.hasApiKey -> "${activeProfile.name} · 待配置密钥"
                    activeProfile.name.isNotBlank() && !activeProfile.name.equals(headerDisplayName, ignoreCase = true) ->
                        "${activeProfile.name}$effortSuffix"
                    else -> "AI 伴学已就绪$effortSuffix"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                        .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                        .elasticClickable(
                            pressStyle = RainPressStyle.SCALE_ALPHA,
                            onClick = {
                                focusManager.clearFocus()
                                activePopup = AiComposerPopup.NONE
                                showModelControlSheet = !showModelControlSheet
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(ContinuousRoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (activeProfile == null) {
                            Icon(
                                imageVector = RainIcons.Ai,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        } else {
                            AiVendorIcon(
                                model = activeProfile.effectiveModel,
                                baseUrl = activeProfile.baseUrl,
                                providerId = activeProfile.providerId,
                                size = 21.dp,
                                showSoftContainer = false,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = headerDisplayName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight(650),
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = RainIcons.Down,
                                contentDescription = if (showModelControlSheet) "收起模型选择" else "切换模型与思考深度",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = modelArrow },
                            )
                        }
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val canStartNew = !state.isAiStreaming && state.aiMessages.isNotEmpty()
            RainActionIconButton(
                onClick = {
                    showModelControlSheet = false
                    autoFollowBottom = true
                    onStartNewSession()
                },
                enabled = canStartNew,
                highlighted = false,
                contentDescription = "开启新会话",
            ) {
                Icon(
                    imageVector = RainIcons.Add,
                    contentDescription = null,
                    tint = if (canStartNew) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // 1.5 Perplexity-style Origin Breadcrumb when jumped from Classroom or Courseware Reader
        val originAnchor = state.aiContextAnchor
        AnimatedVisibility(
            visible = originAnchor != null && !isEmbeddedInSplitPane,
            enter = expandVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeIn(),
            exit = shrinkVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeOut(),
        ) {
            if (originAnchor != null) {
                AiOriginBreadcrumbBar(
                    anchor = originAnchor,
                    onReturnToOrigin = onReturnToOrigin,
                    onDismiss = onDismissOriginAnchor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                )
            }
        }

        // 2. Main Chat Area (Clean Empty / No-API-Key State OR Message Stream + Scroll-to-Bottom Button)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (state.aiMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 23.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!hasConfiguredApi) {
                        RainSurfaceCard(
                            contentPadding = 0.dp,
                            cornerRadius = 18.dp,
                            containerColor = tokens.cardSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(ContinuousRoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = RainIcons.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(27.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "配置 AI 模型后即可开始伴学",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight(650),
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "支持 DeepSeek、Gemini、OpenAI 等模型。\n密钥仅加密保存在本机。",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(15.dp))
                                RainPrimaryButton(
                                    text = "前往配置模型",
                                    trailingIcon = RainIcons.Right,
                                    onClick = onOpenAiSettings,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(ContinuousRoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                AiVendorIcon(
                                    model = activeProfile.effectiveModel,
                                    baseUrl = activeProfile.baseUrl,
                                    providerId = activeProfile.providerId,
                                    size = 30.dp,
                                )
                            }
                            Text(
                                text = UNIFIED_AI_WELCOME_TITLE,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(650),
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "随时为你解答学习中的问题",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )

                            // Real contextual study shortcut bound directly to current live classroom slide
                            if (hasLiveSlides && boundSlide != null) {
                                val liveCourseClean = CourseDisplayFormatter.format(state.liveCourseName).displayTitle
                                Spacer(modifier = Modifier.height(4.dp))
                                RainSurfaceCard(
                                    contentPadding = tokens.spacing.compactCardPadding,
                                    onClick = onToggleAttachCurrentSlide,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = RainIcons.Clip,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "当前课堂 · $liveCourseClean",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "第 ${boundSlide.pageIndex} 页 · ${boundSlide.title}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        RainStatusPill(
                                            text = if (currentSlideAttached) "已附带" else "附带此页",
                                            containerColor = if (currentSlideAttached) tokens.successContainer else MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = if (currentSlideAttached) tokens.successContent else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBreakConnection),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 56.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val activeSessionRecord = state.aiSessions.firstOrNull { it.id == state.activeAiSessionId }
                    val lastMessageId = state.aiMessages.lastOrNull()?.id
                    items(state.aiMessages, key = { it.id }) { msg ->
                        val isLastMessage = msg.id == lastMessageId
                        val isLastStreaming = state.isAiStreaming && isLastMessage && !msg.isUser
                        if (msg.isUser) {
                            UserBubble(
                                msg = msg,
                                availableSlides = availableSlides,
                                onPreviewAttachment = { zoomedAttachment = it },
                            )
                        } else {
                            AiResponseCard(
                                msg = msg,
                                sessionRecord = activeSessionRecord,
                                isLastMessage = isLastMessage,
                                isStreaming = isLastStreaming,
                                collapseThinkingEnabled = state.collapseThinkingEnabled,
                                thinkingExpanded = msg.id in state.expandedThinkingIds,
                                onToggleThinking = {
                                    // Expanding or collapsing Deep Thinking must NEVER yank the viewport back down
                                    autoFollowBottom = false
                                    onToggleThinking(msg.id)
                                },
                                onBreakAutoFollow = { autoFollowBottom = false },
                                onCopiedNotice = onCopiedNotice,
                                onApplyAnswer = onQuickApplyAnswer,
                                onRetryLastMessage = {
                                    autoFollowBottom = true
                                    userMovedDownward = false
                                    smoothScrollRequestSeq++
                                    onRetryLastMessage()
                                },
                                onOpenAiSettings = onOpenAiSettings,
                            )
                        }
                    }
                }

                // Floating One-Tap Scroll-to-Bottom Pill parked at BottomEnd so it never covers last lines
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.aiMessages.isNotEmpty() &&
                        isFarEnoughFromBottom &&
                        (!state.isAiStreaming || !autoFollowBottom),
                    enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.88f),
                    exit = fadeOut(tween(130)) + scaleOut(tween(140), targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp),
                ) {
                    val scrollBtnColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                    Surface(
                        onClick = {
                            autoFollowBottom = true
                            userMovedDownward = false
                            smoothScrollRequestSeq++
                        },
                        shape = RoundedCornerShape(tokens.pillRadius),
                        color = scrollBtnColor,
                        shadowElevation = safeSurfaceShadowElevation(tokens.elevation.floatingBar, scrollBtnColor),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "回到底部",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // 3. Visual Thumbnail Preview Strip (directly above composer when photos or PPT slides are attached)
        AnimatedVisibility(
            visible = state.aiAttachments.isNotEmpty(),
            enter = expandVertically(tween(180)) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.aiAttachments, key = { it.id }) { att ->
                    val fallbackSlide = availableSlides.firstOrNull { it.pageIndex == att.slidePageIndex }
                    AttachmentThumbnailPreviewCard(
                        attachment = att,
                        fallbackSlide = fallbackSlide,
                        onPreview = {
                            zoomedAttachment = AttachmentPreviewItem(
                                title = att.label.ifBlank {
                                    if (!att.localUri.isNullOrBlank()) "相册图片" else "PPT 第 ${att.slidePageIndex ?: ""} 页"
                                },
                                imageModel = att.localUri?.takeIf { it.isNotBlank() }
                                    ?: att.sourceUrl?.takeIf { it.isNotBlank() }
                                    ?: fallbackSlide?.imageUrl?.takeIf { it.isNotBlank() },
                                fallbackSlide = fallbackSlide,
                            )
                        },
                        onRemove = { onRemoveAttachment(att.id) },
                    )
                }
            }
        }

        // 4. Unified AI Companion Composer: Dynamic Thinking Trigger + Continuous-Corner Input Box + Leading '+' + Send/Stop
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { composerHeightPx = it.height }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val showThinkingTrigger = activeProfile != null && activeReasoningSpec?.isSupported == true
            AnimatedVisibility(
                visible = showThinkingTrigger,
                enter = expandVertically(RainMotion.morphExpandSpec(perf.isReducedMotion)) +
                    fadeIn(tween(if (perf.isReducedMotion) 1 else RainMotion.QuickFadeMs)),
                exit = shrinkVertically(RainMotion.morphCollapseSpec(perf.isReducedMotion)) +
                    fadeOut(tween(if (perf.isReducedMotion) 1 else RainMotion.QuickFadeMs)),
            ) {
                val spec = activeReasoningSpec
                if (spec != null && spec.isSupported) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        ThinkingDepthTriggerButton(
                            availableLevels = spec.availableLevels,
                            selectedLevel = currentReasoningEffort,
                            expanded = activePopup == AiComposerPopup.THINKING,
                            enabled = spec.isAdjustable,
                            morphProgress = thinkingMorphProgress.value,
                            onCapsuleBoundsInRoot = { miniCapsuleBoundsInRoot = it },
                            onClick = {
                                activePopup = if (activePopup == AiComposerPopup.THINKING) {
                                    AiComposerPopup.NONE
                                } else {
                                    AiComposerPopup.THINKING
                                }
                            },
                        )
                    }
                }
            }

            var inputFocused by remember { mutableStateOf(false) }
            val inputPlaceholder = if (!hasConfiguredApi) {
                "可先写下问题，配置模型后发送…"
            } else {
                "有什么想学习的？"
            }
            val plusRotation by animateFloatAsState(
                targetValue = if (activePopup == AiComposerPopup.ATTACHMENT) 45f else 0f,
                animationSpec = RainMotion.chevronRotateSpec(perf.isReducedMotion),
                label = "composerPlusRotation",
            )
            val composerShape = ContinuousRoundedCornerShape(15.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = composerShape,
                    color = tokens.cardSurface,
                    border = BorderStroke(
                        width = if (inputFocused) 2.dp else 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (inputFocused) 1f else 0.85f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 48.dp)
                                .elasticClickable(
                                    pressedScale = 0.90f,
                                    pressStyle = RainPressStyle.SCALE_ALPHA,
                                    role = Role.Button,
                                    onClick = {
                                        activePopup = if (activePopup == AiComposerPopup.ATTACHMENT) {
                                            AiComposerPopup.NONE
                                        } else {
                                            AiComposerPopup.ATTACHMENT
                                        }
                                    },
                                )
                                .semantics {
                                    contentDescription = if (activePopup == AiComposerPopup.ATTACHMENT) "关闭附件菜单" else "打开附件菜单"
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = RainIcons.Plus,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = plusRotation },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 0.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = inputPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = onUpdateDraft,
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitCurrentDraft() }),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        inputFocused = it.isFocused
                                        if (it.isFocused && activePopup != AiComposerPopup.NONE) {
                                            activePopup = AiComposerPopup.NONE
                                        }
                                    }
                                    .semantics { contentDescription = "AI 草稿" },
                            )
                        }
                    }
                }

                if (state.isAiStreaming) {
                    Surface(
                        onClick = onStopStreaming,
                        shape = composerShape,
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "停止生成"
                                role = Role.Button
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(ContinuousRoundedCornerShape(5.dp))
                                    .background(MaterialTheme.colorScheme.error),
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = submitCurrentDraft,
                        shape = composerShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = if (hasConfiguredApi) "发送" else "去配置 API Key"
                                role = Role.Button
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasConfiguredApi) RainIcons.Send else RainIcons.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
        }

        // 5. Floating Mutually-Exclusive Popups (Attachment Menu & Thinking Morph Panel) — never shift chat or composer!
        // Scrim covers everything above the composer so outside taps dismiss immediately while '+' and '思考深度'
        // can switch directly in a single tap without being swallowed.
        val composerHeightDp = with(density) { composerHeightPx.toDp() }
        if (activePopup != AiComposerPopup.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = composerHeightDp)
                    .pointerInput(Unit) {
                        detectTapGestures { activePopup = AiComposerPopup.NONE }
                    },
            )
        }

        BoxWithConstraints(
            modifier = columnWidthMod
                .fillMaxHeight()
                .onGloballyPositioned { coords -> overlayOriginInRoot = coords.positionInRoot() },
        ) {
            val safePanelMaxWidth = (maxWidth - 28.dp).coerceIn(220.dp, 268.dp)
            val attachP = attachmentPopupProgress.value
            val morphP = thinkingMorphProgress.value

            // Attachment menu driven by continuous progress + outer-clipped soft shadow (zero HWUI gray artifact!)
            if (attachP > 0.005f || activePopup == AiComposerPopup.ATTACHMENT) {
                val liftPx = with(density) { (1f - attachP) * 7.dp.toPx() }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = composerHeightDp + 8.dp)
                        .graphicsLayer {
                            val s = androidx.compose.ui.util.lerp(0.90f, 1f, attachP)
                            scaleX = s
                            scaleY = s
                            translationY = liftPx
                            alpha = (attachP * 1.25f).coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0.08f, 1f)
                        },
                ) {
                    AiAttachmentFloatingMenu(
                        hasCurrentSlide = activeCurrentSlide != null,
                        hasAvailableSlides = availableSlides.isNotEmpty(),
                        shadowProgress = attachP,
                        onTakePhoto = {
                            activePopup = AiComposerPopup.NONE
                            launchSystemCameraCapture()
                        },
                        onPickAlbum = {
                            activePopup = AiComposerPopup.NONE
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onAttachCurrentPage = {
                            activePopup = AiComposerPopup.NONE
                            onAttachCurrentSlideForCompanion()
                        },
                        onOpenMultiPage = {
                            activePopup = AiComposerPopup.NONE
                            if (availableSlides.isNotEmpty()) {
                                showSlidePicker = true
                            } else {
                                onCopiedNotice("当前暂无可选择的课堂或课件页面")
                            }
                        },
                    )
                }
            }

            // Thinking depth panel: mounted whenever expanding/expanded/collapsing so real bounds are measured
            // on frame 0; hands off pixel-identically between morph canvas (0 < p < 1) and interactive panel (p >= 0.995)
            val spec = activeReasoningSpec
            if (spec != null && spec.isAdjustable && (morphP > 0.004f || activePopup == AiComposerPopup.THINKING)) {
                val isInteractiveReady = morphP >= 0.994f
                val originLocal = miniCapsuleBoundsInRoot?.translate(-overlayOriginInRoot)
                val panelLocal = expandedPanelBoundsInRoot?.translate(-overlayOriginInRoot)
                val trackLocal = expandedTrackBoundsInRoot?.translate(-overlayOriginInRoot)
                val canDrawMorph = !isInteractiveReady &&
                    originLocal != null &&
                    panelLocal != null &&
                    trackLocal != null &&
                    panelLocal.width > 10f &&
                    trackLocal.width > 10f

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = composerHeightDp + 8.dp)
                        .graphicsLayer {
                            alpha = when {
                                isInteractiveReady -> 1f
                                canDrawMorph -> 0f
                                else -> morphP.coerceIn(0f, 1f)
                            }
                        },
                ) {
                    ThinkingDepthFloatingPanel(
                        availableLevels = spec.availableLevels,
                        selectedLevel = currentReasoningEffort,
                        onSelectLevel = onSelectReasoningEffort,
                        maxWidth = safePanelMaxWidth,
                        shadowProgress = if (isInteractiveReady) 1f else if (canDrawMorph) 0f else morphP,
                        onPanelBoundsInRoot = { expandedPanelBoundsInRoot = it },
                        onTrackBoundsInRoot = { expandedTrackBoundsInRoot = it },
                    )
                }

                if (canDrawMorph) {
                    ThinkingDepthMorphOverlay(
                        progress = morphP,
                        availableLevels = spec.availableLevels,
                        selectedLevel = currentReasoningEffort,
                        originCapsuleRect = originLocal!!,
                        destPanelRect = panelLocal!!,
                        destTrackRect = trackLocal!!,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        // Keep the anchor in place and clip the moving panel below the measured header.
        Box(Modifier.fillMaxSize().padding(top = with(density) { headerHeightPx.toDp() }).clipToBounds(),
            contentAlignment = Alignment.TopCenter) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showModelControlSheet,
                enter = fadeIn(RainMotion.popupExpandSpec(perf.isReducedMotion)),
                exit = fadeOut(RainMotion.popupCollapseSpec(perf.isReducedMotion)),
            ) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.16f))
                    .pointerInput(Unit) { detectTapGestures { showModelControlSheet = false } })
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showModelControlSheet,
                enter = slideInVertically(RainMotion.popupExpandSpec(perf.isReducedMotion)) { -it },
                exit = slideOutVertically(RainMotion.popupCollapseSpec(perf.isReducedMotion)) { -it },
            ) {
                AiModelAndEffortSheet(
                    profiles = state.aiProfiles,
                    activeProfile = activeProfile,
                    collapseThinkingEnabled = state.collapseThinkingEnabled,
                    onSelectModel = { profileId, modelId ->
                        showModelControlSheet = false
                        onSelectAiModel(profileId, modelId)
                    },
                    onSelectEffort = onSelectReasoningEffort,
                    onReorderProfiles = onReorderAiProfiles,
                    onReorderModels = onReorderModelsInProfile,
                    onCopiedNotice = onCopiedNotice,
                    onToggleCollapseThinking = onToggleCollapseThinking,
                    onOpenAiSettings = {
                        showModelControlSheet = false
                        onOpenAiSettings()
                    },
                )
            }
        }
            }
        }
    }
}

/**
 * Persistent left-side AI conversation history sidebar shown on wide screens (>= 840dp available width,
 * never inside Classroom's split pane). Blank new sessions leave all history rows unselected.
 */
@Composable
private fun AiHistorySidebarPane(
    sessions: List<AiChatSession>,
    activeSessionId: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onStartNewSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    var pendingDeleteSessionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingDeleteSessionId) {
        if (pendingDeleteSessionId != null) {
            kotlinx.coroutines.delay(4000L)
            pendingDeleteSessionId = null
        }
    }
    LaunchedEffect(sessions) {
        if (pendingDeleteSessionId != null && sessions.none { it.id == pendingDeleteSessionId }) {
            pendingDeleteSessionId = null
        }
    }
    DisposableEffect(Unit) {
        onDispose { pendingDeleteSessionId = null }
    }

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    Surface(
        shape = ContinuousRoundedCornerShape(tokens.cardRadius),
        color = tokens.cardSurface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.pointerInput(pendingDeleteSessionId) {
            if (pendingDeleteSessionId != null) {
                detectTapGestures { pendingDeleteSessionId = null }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "历史会话",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RainTonalButton(
                    text = "新建",
                    onClick = {
                        pendingDeleteSessionId = null
                        onStartNewSession()
                    },
                    leadingIcon = Icons.Rounded.Add,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            HorizontalDivider(thickness = dividerThickness, color = dividerColor)

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "发送第一条问题后\n会自动归档到这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Top,
                ) {
                    itemsIndexed(sessions, key = { _, s -> s.id }) { index, session ->
                        val isCurrent = session.id == activeSessionId
                        val isConfirmingDelete = pendingDeleteSessionId == session.id
                        val rowBg = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)
                        } else {
                            Color.Transparent
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                        ) {
                            if (index > 0) {
                                HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SUBTLE_TINT,
                                        role = Role.Button,
                                        onClick = {
                                            pendingDeleteSessionId = null
                                            onSelectSession(session.id)
                                        },
                                    )
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = session.title.ifBlank { "未命名对话" },
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${session.messageCount} 条 · ${formatRelativeSessionTime(session.updatedAtMs)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                HistorySessionDeleteButton(
                                    sessionTitle = session.title,
                                    isConfirming = isConfirmingDelete,
                                    touchSize = 40.dp,
                                    iconSize = 17.dp,
                                    onClick = {
                                        if (isConfirmingDelete) {
                                            pendingDeleteSessionId = null
                                            onDeleteSession(session.id)
                                        } else {
                                            pendingDeleteSessionId = session.id
                                        }
                                    },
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
private fun AiAttachmentFloatingMenu(
    hasCurrentSlide: Boolean,
    hasAvailableSlides: Boolean,
    shadowProgress: Float = 1f,
    onTakePhoto: () -> Unit,
    onPickAlbum: () -> Unit,
    onAttachCurrentPage: () -> Unit,
    onOpenMultiPage: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val surfaceColor = tokens.cardSurface
    val cardShape = ContinuousRoundedCornerShape(18.dp)
    val rimColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)
    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    Surface(
        shape = cardShape,
        color = surfaceColor,
        shadowElevation = 0.dp,
        border = BorderStroke(0.75.dp, rimColor),
        modifier = Modifier
            .widthIn(min = 136.dp, max = 180.dp)
            .continuousSoftShadow(
                shape = cardShape,
                elevation = 10.dp,
                ambientAlpha = if (tokens.isDark) 0.14f else 0.045f,
                spotAlpha = if (tokens.isDark) 0.24f else 0.095f,
                progress = shadowProgress,
            ),
    ) {
        Column(modifier = Modifier.clip(cardShape)) {
            AiAttachmentMenuRow(
                icon = RainIcons.Camera,
                label = "拍照",
                enabledVisual = true,
                onClick = onTakePhoto,
            )
            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
            AiAttachmentMenuRow(
                icon = RainIcons.Photo,
                label = "相册",
                enabledVisual = true,
                onClick = onPickAlbum,
            )
            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
            AiAttachmentMenuRow(
                icon = RainIcons.CurrentPage,
                label = "当前页",
                enabledVisual = hasCurrentSlide,
                onClick = onAttachCurrentPage,
            )
            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
            AiAttachmentMenuRow(
                icon = RainIcons.Layers,
                label = "多页",
                enabledVisual = hasAvailableSlides,
                onClick = onOpenMultiPage,
            )
        }
    }
}

@Composable
private fun AiAttachmentMenuRow(
    icon: ImageVector,
    label: String,
    enabledVisual: Boolean,
    onClick: () -> Unit,
) {
    val tintAlpha = if (enabledVisual) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .elasticClickable(
                pressStyle = RainPressStyle.SUBTLE_TINT,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = tintAlpha),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = tintAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AiOriginBreadcrumbBar(
    anchor: AiOriginAnchor,
    onReturnToOrigin: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val courseLabel = CourseDisplayFormatter.format(anchor.courseName).displayTitle
        .ifBlank { anchor.title }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = RainIcons.Clip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "来源：$courseLabel · 原课件 P${anchor.slidePageIndex}",
                style = MaterialTheme.typography.labelMedium.merge(TabularNumericTextStyle),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            RainTextActionButton(
                text = "返回原页",
                leadingIcon = RainIcons.Back,
                onClick = onReturnToOrigin,
                minHeight = 40.dp,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
            ) {
                Icon(
                    imageVector = RainIcons.Close,
                    contentDescription = "关闭来源条",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

internal const val UNIFIED_AI_WELCOME_TITLE = "今天想学习什么？"

internal fun aiModePromptText(mode: AiWorkspaceMode): String = UNIFIED_AI_WELCOME_TITLE

private val LEGACY_LOCAL_PHOTO_LABEL_REGEX = Regex("^(?:相册图片|拍照图片|相册|拍照|图片)\\s*\\d*$")

internal fun isVisibleCoursewareAttachmentLabel(rawLabel: String): Boolean {
    val clean = rawLabel.trim()
    if (clean.isEmpty()) return false
    if (LEGACY_LOCAL_PHOTO_LABEL_REGEX.matches(clean)) return false
    return true
}

private data class AttachmentPreviewItem(
    val title: String,
    val imageModel: String? = null,
    val fallbackSlide: SlideItem? = null,
    val slidePageBadge: String? = null,
)

@Composable
private fun AttachmentThumbnailPreviewCard(
    attachment: AiAttachment,
    fallbackSlide: SlideItem?,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val isPhoto = !attachment.localUri.isNullOrBlank()
    val thumbWidth = if (isPhoto) 46.dp else 66.dp
    val labelText = if (isPhoto) {
        "图片"
    } else {
        attachment.slidePageIndex?.let { "当前页 · 第 $it 页" }
            ?: attachment.label.ifBlank { "课件" }
    }

    Surface(
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                .padding(start = 5.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = thumbWidth, height = 40.dp)
                    .clip(ContinuousRoundedCornerShape(8.dp))
                    .background(Color(0xFF141926))
                    .elasticClickable(
                        pressStyle = RainPressStyle.SCALE_ALPHA,
                        pressedScale = 0.96f,
                        onClick = onPreview,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !attachment.localUri.isNullOrBlank() -> {
                        AsyncImage(
                            model = attachment.localUri,
                            contentDescription = attachment.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    !attachment.sourceUrl.isNullOrBlank() -> {
                        AsyncImage(
                            model = attachment.sourceUrl,
                            contentDescription = attachment.label,
                            contentScale = ContentScale.Crop,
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
                            text = if (isPhoto) "图" else "P${attachment.slidePageIndex ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }

            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.merge(TabularNumericTextStyle),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 96.dp)
                    .elasticClickable(pressedScale = 0.97f, onClick = onPreview),
            )

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "移除附件 $labelText",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Full-screen interactive attachment lightbox for both album photos and attached PPT slides:
 * supports 2-finger pinch stretch zoom (`1x`..`5x`), bounded drag pan, double-tap zoom/reset,
 * and one-tap chrome toggle or close.
 */
@Composable
private fun ZoomableAttachmentViewerDialog(
    item: AttachmentPreviewItem,
    onDismiss: () -> Unit,
) {
    var scale by remember(item) { mutableFloatStateOf(1f) }
    var offset by remember(item) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        RainSystemBarsSync(isDark = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF2080A0F))
                .onSizeChanged { viewportSize = it }
                .pointerInput(item) {
                    detectTapGestures(
                        onTap = {
                            if (scale <= 1.02f) onDismiss()
                        },
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                                offset = Offset.Zero
                            }
                        },
                    )
                }
                .pointerInput(item) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val hasTransformMotion = pressedCount >= 2 ||
                                (scale > 1.02f && (panChange.getDistance() > 2f || kotlin.math.abs(zoomChange - 1f) > 0.005f))
                            if (hasTransformMotion) {
                                val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                                scale = nextScale
                                if (nextScale > 1.02f) {
                                    val maxX = (viewportSize.width * (nextScale - 1f)) / 2f
                                    val maxY = (viewportSize.height * (nextScale - 1f)) / 2f
                                    offset = Offset(
                                        x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                    )
                                } else {
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    !item.imageModel.isNullOrBlank() -> {
                        AsyncImage(
                            model = item.imageModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    item.fallbackSlide != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .aspectRatio(16f / 9f)
                                .clip(ContinuousRoundedCornerShape(12.dp)),
                        ) {
                            SlideThumbnailContent(
                                slide = item.fallbackSlide,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            // Top bar: title + live zoom level reset pill + close button
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (scale > 1.04f) {
                        Surface(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "${"%.1f".format(scale)}× · 复位",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumericTextStyle),
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭大图预览",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Quiet gesture guide at bottom when at 1x
            androidx.compose.animation.AnimatedVisibility(
                visible = scale <= 1.05f,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.50f),
                ) {
                    Text(
                        text = "双指捏合拉伸放大 · 双击缩放 · 轻触空白关闭",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiSlideAttachmentDialog(
    slides: List<SlideItem>,
    selectedSlidePages: Set<Int>,
    onToggleSlide: (SlideItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
        title = {
            Text(
                text = "选择要附带的课件页面",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            if (slides.isEmpty()) {
                Text(
                    text = "当前暂无可附加的课堂或已打开课件页。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.cardRadius),
                    color = tokens.subtleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(slides, key = { idx, s -> "${s.id}#$idx" }) { idx, slide ->
                            val checked = slide.pageIndex in selectedSlidePages
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = tokens.border.dividerThickness,
                                        color = dividerColor,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .elasticClickable(
                                            pressStyle = RainPressStyle.SUBTLE_TINT,
                                            onClick = { onToggleSlide(slide) },
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleSlide(slide) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "第 ${slide.pageIndex} 页 · ${slide.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (slide.hasProblem) "含随堂题目" else slide.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            RainPrimaryButton(
                text = "完成 (${selectedSlidePages.size})",
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            )
        },
    )
}

@Composable
private fun UserBubble(
    msg: AiChatMessage,
    availableSlides: List<SlideItem> = emptyList(),
    onPreviewAttachment: (AttachmentPreviewItem) -> Unit = {},
) {
    val previewableAttachments = remember(msg.attachmentLabels, msg.attachmentMediaUris, msg.attachedPages, availableSlides) {
        val totalCount = maxOf(msg.attachmentLabels.size, msg.attachmentMediaUris.size)
        if (totalCount == 0) {
            emptyList()
        } else {
            val pageRegex = Regex("""(?:P|第\s*)(\d+)""")
            var pageCursor = 0
            (0 until totalCount).mapNotNull { idx ->
                val rawLabel = msg.attachmentLabels.getOrNull(idx).orEmpty()
                val rawUri = msg.attachmentMediaUris.getOrNull(idx)?.takeIf { it.isNotBlank() }
                val inferredPage = pageRegex.find(rawLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: if (rawLabel.contains("PPT", ignoreCase = true) || rawLabel.contains("页") || rawUri == null) {
                        msg.attachedPages.getOrNull(pageCursor++)
                    } else {
                        null
                    }
                val fallbackSlide = inferredPage?.let { p -> availableSlides.firstOrNull { it.pageIndex == p } }
                val imageModel = rawUri ?: fallbackSlide?.imageUrl?.takeIf { it.isNotBlank() }
                if (imageModel == null && fallbackSlide == null) {
                    null
                } else {
                    AttachmentPreviewItem(
                        title = if (inferredPage != null) "PPT 第 $inferredPage 页" else "已附带图片",
                        imageModel = imageModel,
                        fallbackSlide = fallbackSlide,
                        slidePageBadge = inferredPage?.let { "P$it" },
                    )
                }
            }
        }
    }

    val visibleCoursewareLabels = remember(msg.attachmentLabels, previewableAttachments) {
        if (previewableAttachments.isNotEmpty()) {
            // Slide badges are shown cleanly on their thumbnails; keep only non-image text-only courseware refs
            msg.attachmentLabels.filter { isVisibleCoursewareAttachmentLabel(it) }
                .filterNot { lbl -> previewableAttachments.any { it.slidePageBadge != null && (lbl.contains("PPT", ignoreCase = true) || lbl.contains("页")) } }
        } else {
            msg.attachmentLabels.filter { isVisibleCoursewareAttachmentLabel(it) }
        }
    }
    val hasTextContent = msg.content.isNotBlank()
    val hasOnlyImages = !hasTextContent && visibleCoursewareLabels.isEmpty() && previewableAttachments.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val replyColumnMaxWidth = maxWidth
        val singleImageMaxWidth = (replyColumnMaxWidth * 0.50f).coerceAtLeast(132.dp)
        val multiGridMaxWidth = (replyColumnMaxWidth * 0.78f).coerceAtMost(324.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (previewableAttachments.isNotEmpty()) {
                if (previewableAttachments.size == 1) {
                    val item = previewableAttachments.first()
                    Box(
                        modifier = Modifier
                            .widthIn(min = 84.dp, max = singleImageMaxWidth)
                            .heightIn(min = 68.dp, max = 280.dp)
                            .clip(ContinuousRoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(
                                BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                ContinuousRoundedCornerShape(14.dp),
                            )
                            .elasticClickable(
                                pressStyle = RainPressStyle.SCALE_ALPHA,
                                pressedScale = 0.97f,
                                onClick = { onPreviewAttachment(item) },
                            ),
                    ) {
                        when {
                            !item.imageModel.isNullOrBlank() -> {
                                AsyncImage(
                                    model = item.imageModel,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .widthIn(min = 84.dp, max = singleImageMaxWidth)
                                        .heightIn(min = 68.dp, max = 280.dp),
                                )
                            }
                            item.fallbackSlide != null -> {
                                Box(
                                    modifier = Modifier
                                        .width(singleImageMaxWidth)
                                        .aspectRatio(16f / 9f),
                                ) {
                                    SlideThumbnailContent(
                                        slide = item.fallbackSlide,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                        item.slidePageBadge?.let { badge ->
                            Surface(
                                shape = ContinuousRoundedCornerShape(topEnd = 8.dp),
                                color = Color.Black.copy(alpha = 0.66f),
                                modifier = Modifier.align(Alignment.BottomStart),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.widthIn(max = multiGridMaxWidth),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        previewableAttachments.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowItems.forEach { item ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(4f / 3f)
                                            .clip(ContinuousRoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                            .border(
                                                BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                ContinuousRoundedCornerShape(12.dp),
                                            )
                                            .elasticClickable(
                                                pressStyle = RainPressStyle.SCALE_ALPHA,
                                                pressedScale = 0.96f,
                                                onClick = { onPreviewAttachment(item) },
                                            ),
                                    ) {
                                        when {
                                            !item.imageModel.isNullOrBlank() -> {
                                                AsyncImage(
                                                    model = item.imageModel,
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            item.fallbackSlide != null -> {
                                                SlideThumbnailContent(
                                                    slide = item.fallbackSlide,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        item.slidePageBadge?.let { badge ->
                                            Surface(
                                                shape = ContinuousRoundedCornerShape(topEnd = 7.dp),
                                                color = Color.Black.copy(alpha = 0.66f),
                                                modifier = Modifier.align(Alignment.BottomStart),
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            if (!hasOnlyImages && (hasTextContent || visibleCoursewareLabels.isNotEmpty())) {
                Surface(
                    shape = ContinuousRoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 5.dp,
                    ),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = 324.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (visibleCoursewareLabels.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = RainIcons.Board,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = visibleCoursewareLabels.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight(600),
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (hasTextContent) {
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 25.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun AiResponseCard(
    msg: AiChatMessage,
    sessionRecord: AiChatSession? = null,
    isLastMessage: Boolean = false,
    isStreaming: Boolean,
    collapseThinkingEnabled: Boolean,
    thinkingExpanded: Boolean,
    onToggleThinking: () -> Unit,
    onBreakAutoFollow: () -> Unit = {},
    onCopiedNotice: (String) -> Unit,
    onApplyAnswer: (List<String>, QuestionType?) -> Unit,
    onRetryLastMessage: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
) {
    val tokens = LocalRainTokens.current
    val clipboard = LocalClipboardManager.current

    // Resolve attribution strictly from the message's (or historical session's) own recorded model,
    // NEVER from the live model switcher — so switching models never rewrites past replies!
    val recordedModelName = msg.modelDisplayName.ifBlank {
        msg.modelId.ifBlank {
            sessionRecord?.modelDisplayName.orEmpty().ifBlank { sessionRecord?.modelId.orEmpty() }
        }
    }
    val recordedModelId = msg.modelId.ifBlank { sessionRecord?.modelId.orEmpty() }
    val recordedProviderId = msg.providerId.ifBlank { sessionRecord?.providerId.orEmpty() }
    val recordedBaseUrl = msg.providerBaseUrl.ifBlank { sessionRecord?.providerBaseUrl.orEmpty() }
    val hasRecordedModel = recordedModelName.isNotBlank() || recordedModelId.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedCornerShape(topStart = 5.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
            .background(tokens.cardSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (msg.thinking.isNotBlank()) {
            ThinkingProcessBox(
                thinking = msg.thinking,
                durationSec = msg.thinkingDurationSec,
                isThinkingLive = isStreaming && msg.thinkingDurationSec == null,
                collapseThinkingEnabled = collapseThinkingEnabled,
                expanded = thinkingExpanded,
                onToggleExpanded = onToggleThinking,
                onBreakAutoFollow = onBreakAutoFollow,
            )
        } else if (hasRecordedModel || isStreaming) {
            // Minimal attribution header when no thinking disclosure row is present
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (hasRecordedModel) {
                        AiVendorIcon(
                            model = recordedModelId.ifBlank { recordedModelName },
                            baseUrl = recordedBaseUrl,
                            providerId = recordedProviderId,
                            size = 18.dp,
                        )
                    } else {
                        Icon(
                            imageVector = RainIcons.Ai,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = if (isStreaming && msg.content.isBlank()) {
                            "正在深度思考…"
                        } else {
                            recordedModelName.ifBlank { "AI 伴学" }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        if (msg.content.isNotBlank()) {
            RichAiContentView(
                markdown = msg.content,
                isStreaming = isStreaming,
                onCopiedNotice = onCopiedNotice,
            )
        } else if (isStreaming && msg.thinking.isBlank()) {
            Text(
                text = "正在思考并组织解答…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val formula = msg.formulaHighlight
        if (!formula.isNullOrBlank()) {
            RichAiContentView(
                markdown = "\$\$${formula}\$\$",
                isStreaming = isStreaming,
                onCopiedNotice = onCopiedNotice,
            )
        }

        val errMsg = msg.errorMessage
        if (!errMsg.isNullOrBlank()) {
            Surface(
                shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (!isStreaming) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isLastMessage) {
                                RainTonalButton(
                                    text = "重试本轮",
                                    onClick = onRetryLastMessage,
                                    leadingIcon = Icons.Rounded.Refresh,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.error,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                            TextButton(
                                onClick = onOpenAiSettings,
                                modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                            ) {
                                Text(
                                    text = "检查配置",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apple Scheme A Recommended Answer Banner (.reply .result)
        // Soft blue surface + blue bold summary + right muted "未提交" (never green!)
        val answers = msg.suggestedAnswers.ifEmpty {
            listOfNotNull(msg.suggestedOption?.takeIf { it.isNotBlank() })
        }
        if (answers.isNotEmpty()) {
            val displayLines = msg.suggestedAnswerDisplayLines.ifEmpty {
                formatFallbackAnswerLines(answers, msg.suggestedQuestionType)
            }
            Surface(
                shape = ContinuousRoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    displayLines.forEachIndexed { idx, line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight(650),
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            if (idx == 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "未提交",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isStreaming && msg.isStopped) {
            Text(
                text = "已停止生成",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Apple Scheme A Footer Actions: left Copy + right Apply to Classroom (draft only!)
        if (!isStreaming && (msg.content.isNotBlank() || answers.isNotEmpty())) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (msg.content.isNotBlank()) {
                    RainTextActionButton(
                        text = "复制解析",
                        leadingIcon = RainIcons.Copy,
                        onClick = {
                            clipboard.setText(AnnotatedString(msg.content))
                            onCopiedNotice("已复制完整解析")
                        },
                        minHeight = 44.dp,
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (answers.isNotEmpty()) {
                    RainTextActionButton(
                        text = "填入课堂",
                        trailingIcon = RainIcons.Right,
                        onClick = { onApplyAnswer(answers, msg.suggestedQuestionType) },
                        minHeight = 44.dp,
                    )
                }
            }
        }
    }
}

private fun formatFallbackAnswerLines(
    answers: List<String>,
    questionType: QuestionType?,
): List<String> = when (questionType) {
    QuestionType.JUDGE -> answers.map { raw ->
        when (raw.lowercase()) {
            "true", "t", "对", "正确" -> "正确"
            "false", "f", "错", "错误" -> "错误"
            else -> raw
        }
    }
    QuestionType.FILL -> answers.mapIndexed { idx, v -> "第 ${idx + 1} 空：$v" }
    QuestionType.SUBJECTIVE -> answers
    else -> answers.map { "选项 $it" }
}

/**
 * Collapsible Thinking Chain card:
 * - When [collapseThinkingEnabled] is ON (default): caps internal thought viewport to ~10 lines
 *   (174.dp) with a subtle top fade and vsync-synced smooth scrolling that tracks live tokens
 *   without jumping; tapping "展开全部" reveals full height on demand.
 * - When [collapseThinkingEnabled] is OFF: renders full thinking text when expanded.
 */
@Composable
private fun ThinkingProcessBox(
    thinking: String,
    durationSec: Float?,
    isThinkingLive: Boolean,
    collapseThinkingEnabled: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onBreakAutoFollow: () -> Unit = {},
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    var showFullHeight by remember { mutableStateOf(false) }
    val use10LineWindow = collapseThinkingEnabled && !showFullHeight
    val innerScroll = rememberScrollState()
    val innerIsDragged by innerScroll.interactionSource.collectIsDraggedAsState()
    var innerAutoFollow by remember { mutableStateOf(isThinkingLive) }
    var innerWasDragged by remember { mutableStateOf(false) }

    LaunchedEffect(isThinkingLive) {
        if (!isThinkingLive) {
            innerAutoFollow = false
            innerWasDragged = false
        }
    }

    val innerBreakConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0.5f) {
                    innerAutoFollow = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && (consumed.y > 0.5f || available.y > 0.5f)) {
                    innerAutoFollow = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y > 0f) {
                    innerAutoFollow = false
                }
                return Velocity.Zero
            }
        }
    }

    // Re-arm inner smooth scroll ONLY while thinking is live AND user manually scrolled back to the inner bottom
    LaunchedEffect(innerIsDragged, innerScroll.isScrollInProgress, innerScroll.value, innerScroll.maxValue, isThinkingLive) {
        if (!isThinkingLive) {
            innerAutoFollow = false
            innerWasDragged = false
            return@LaunchedEffect
        }
        val atInnerBottom = innerScroll.value >= (innerScroll.maxValue - 4).coerceAtLeast(0)
        if (innerIsDragged) {
            innerWasDragged = true
            if (!atInnerBottom) innerAutoFollow = false
        } else if (!innerScroll.isScrollInProgress && innerWasDragged) {
            innerWasDragged = false
            if (atInnerBottom) innerAutoFollow = true
        }
    }

    // Frame-rate-independent smooth glide inside the 10-line thinking viewport: ONLY while thinking is actively streaming!
    LaunchedEffect(use10LineWindow, expanded, innerAutoFollow, isThinkingLive) {
        if (!use10LineWindow || !expanded || !innerAutoFollow || !isThinkingLive) return@LaunchedEffect
        var lastNanos = 0L
        while (use10LineWindow && expanded && innerAutoFollow && isThinkingLive) {
            val nowNanos = withFrameNanos { it }
            val dtSec = if (lastNanos == 0L) 0.016f
            else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            lastNanos = nowNanos

            val remaining = innerScroll.maxValue - innerScroll.value
            if (remaining > 1 && !innerIsDragged && !innerScroll.isScrollInProgress) {
                val factor = 1f - exp(-12f * dtSec)
                val step = (remaining * factor).coerceAtLeast(if (remaining > 2) 1.5f else remaining.toFloat())
                runCatching { innerScroll.scrollBy(minOf(step, remaining.toFloat())) }
            }
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "thinkingChevron",
    )

    // Apple Scheme A inline thinking disclosure (.reply details) with bottom hairline
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 36.dp)
                .clip(ContinuousRoundedCornerShape(8.dp))
                .elasticClickable(
                    pressStyle = RainPressStyle.SCALE_ALPHA,
                    onClick = onToggleExpanded,
                )
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = RainIcons.Ai,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = when {
                    durationSec != null -> "已深度思考 ${"%.1f".format(durationSec)} 秒"
                    isThinkingLive -> "正在深度思考…"
                    else -> "思考过程"
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle).copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (expanded && collapseThinkingEnabled && (showFullHeight || innerScroll.maxValue > 0)) {
                Text(
                    text = if (showFullHeight) "收起" else "展开全文",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(ContinuousRoundedCornerShape(6.dp))
                        .elasticClickable(pressStyle = RainPressStyle.SCALE_ALPHA) {
                            onBreakAutoFollow()
                            innerAutoFollow = false
                            showFullHeight = !showFullHeight
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Icon(
                imageVector = RainIcons.Down,
                contentDescription = if (expanded) "折叠思考过程" else "展开思考过程",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeIn(),
            exit = shrinkVertically(RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)) + fadeOut(),
        ) {
            val viewportModifier = if (use10LineWindow) {
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
                    .heightIn(max = 174.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
            }

            Box(
                modifier = viewportModifier.then(
                    if (use10LineWindow) {
                        Modifier
                            .nestedScroll(innerBreakConnection)
                            .verticalScroll(innerScroll)
                    } else {
                        Modifier
                    },
                ),
            ) {
                Text(
                    text = thinking,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiModelAndEffortSheet(
    profiles: List<AiProfile>,
    activeProfile: AiProfile?,
    collapseThinkingEnabled: Boolean,
    onSelectModel: (profileId: String, modelId: String) -> Unit,
    onSelectEffort: (AiReasoningEffort) -> Unit,
    onReorderProfiles: (List<String>) -> Unit = {},
    onReorderModels: (profileId: String, orderedModels: List<String>) -> Unit = { _, _ -> },
    onCopiedNotice: (String) -> Unit = {},
    onToggleCollapseThinking: (Boolean) -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val activeModelId = activeProfile?.effectiveModel.orEmpty()
    val reasoningSpec = remember(
        activeProfile?.baseUrl,
        activeProfile?.effectiveModel,
        activeProfile?.providerId,
        activeProfile?.modelCapabilities,
    ) {
        AiReasoningCapabilities.forChat(
            baseUrl = activeProfile?.baseUrl.orEmpty(),
            model = activeModelId,
            providerId = activeProfile?.providerId.orEmpty(),
            capabilityMeta = activeProfile?.capabilityMetaFor(activeModelId),
        )
    }
    val currentEffort = reasoningSpec.resolveEffort(activeProfile?.reasoningEffort ?: AiReasoningEffort.AUTO)

    val shape = ContinuousRoundedCornerShape(tokens.cardRadius)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .continuousSoftShadow(shape = shape, elevation = 10.dp),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("选择模型", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (profiles.isNotEmpty()) {
                    RainTonalButton(text = "配置 API", onClick = onOpenAiSettings)
                }
            }
            if (activeProfile != null && reasoningSpec.isSupported) {
                val sliderCardShape = ContinuousRoundedCornerShape(tokens.cardRadius)
                Surface(
                    shape = sliderCardShape,
                    color = tokens.cardSurface,
                    border = BorderStroke(
                        width = if (tokens.usesHairlineBorder) tokens.borderWidth else 0.75.dp,
                        color = if (tokens.usesHairlineBorder) tokens.cardBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (reasoningSpec.isAdjustable) {
                        CodexReasoningEffortSlider(
                            availableLevels = reasoningSpec.availableLevels,
                            selectedLevel = currentEffort,
                            familyLabel = reasoningSpec.familyLabel,
                            onSelectLevel = onSelectEffort,
                            modifier = Modifier.padding(14.dp),
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "思考深度",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${currentEffort.label}（固定档位）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (profiles.isEmpty()) {
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.cardRadius),
                    color = tokens.subtleSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "尚未配置可用模型",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "支持一个 API Key 绑定多个模型，并可点击「自动获取」一键拉取可用列表。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        RainPrimaryButton(
                            text = "前往配置 API Key",
                            onClick = onOpenAiSettings,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "已配置模型",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "长按供应商或模型可拖动排序",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        )
                    }
                    RainFilterChip(
                        selected = collapseThinkingEnabled,
                        onClick = { onToggleCollapseThinking(!collapseThinkingEnabled) },
                        label = if (collapseThinkingEnabled) "思考折叠:10行" else "思考:展开全文",
                    )
                }
                ReorderableAiProviderModelList(
                    profiles = profiles,
                    activeProfileId = activeProfile?.id,
                    activeModelId = activeModelId,
                    onSelectModel = onSelectModel,
                    onReorderProfiles = onReorderProfiles,
                    onReorderModels = onReorderModels,
                    onCopiedModelId = onCopiedNotice,
                    showEmptyModelProviders = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiSessionHistorySheet(
    sessions: List<AiChatSession>,
    activeSessionId: String,
    onStartNewSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingDeleteSessionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingDeleteSessionId) {
        if (pendingDeleteSessionId != null) {
            kotlinx.coroutines.delay(4000L)
            pendingDeleteSessionId = null
        }
    }
    LaunchedEffect(sessions) {
        if (pendingDeleteSessionId != null && sessions.none { it.id == pendingDeleteSessionId }) {
            pendingDeleteSessionId = null
        }
    }
    DisposableEffect(Unit) {
        onDispose { pendingDeleteSessionId = null }
    }

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    ModalBottomSheet(
        onDismissRequest = {
            pendingDeleteSessionId = null
            onDismiss()
        },
        sheetState = sheetState,
        shape = ContinuousRoundedCornerShape(topStart = tokens.components.sheetRadius, topEnd = tokens.components.sheetRadius),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(pendingDeleteSessionId) {
                    if (pendingDeleteSessionId != null) {
                        detectTapGestures { pendingDeleteSessionId = null }
                    }
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "历史会话",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "所有对话记录仅保存在本机",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RainTonalButton(
                    text = "新建会话",
                    onClick = {
                        pendingDeleteSessionId = null
                        onStartNewSession()
                    },
                    leadingIcon = Icons.Rounded.Add,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                )
            }

            if (sessions.isEmpty()) {
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.cardRadius),
                    color = tokens.cardSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "暂无历史会话",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "发送第一条问题后会自动归档到这里，支持随时切换回看",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                    itemsIndexed(sessions, key = { _, s -> s.id }) { index, session ->
                        val isCurrent = session.id == activeSessionId
                        val isConfirmingDelete = pendingDeleteSessionId == session.id
                        val topCorner = if (index == 0) tokens.cardRadius else 0.dp
                        val bottomCorner = if (index == sessions.lastIndex) tokens.cardRadius else 0.dp
                        val rowShape = ContinuousRoundedCornerShape(
                            topStart = topCorner,
                            topEnd = topCorner,
                            bottomEnd = bottomCorner,
                            bottomStart = bottomCorner,
                        )
                        val rowBg = if (isCurrent) {
                            lerp(
                                start = tokens.cardSurface,
                                stop = MaterialTheme.colorScheme.primaryContainer,
                                fraction = if (tokens.isDark) 0.40f else 0.55f,
                            )
                        } else {
                            tokens.cardSurface
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clip(rowShape)
                                .background(rowBg),
                        ) {
                            if (index > 0) {
                                HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SUBTLE_TINT,
                                        role = Role.Button,
                                        onClick = {
                                            pendingDeleteSessionId = null
                                            onSelectSession(session.id)
                                        },
                                    )
                                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = session.title.ifBlank { "未命名对话" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isCurrent) {
                                            RainStatusPill(
                                                text = "当前",
                                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                contentColor = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (session.preview.isNotBlank()) {
                                        Text(
                                            text = session.preview,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val sessModelLabel = session.modelDisplayName.ifBlank { session.modelId }
                                        if (sessModelLabel.isNotBlank()) {
                                            Surface(
                                                shape = ContinuousRoundedCornerShape(999.dp),
                                                color = tokens.subtleSurface,
                                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    AiVendorIcon(
                                                        model = session.modelId.ifBlank { sessModelLabel },
                                                        baseUrl = session.providerBaseUrl,
                                                        providerId = session.providerId,
                                                        size = 12.dp,
                                                    )
                                                    Text(
                                                        text = sessModelLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 128.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${session.messageCount} 条消息 · ${formatRelativeSessionTime(session.updatedAtMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                HistorySessionDeleteButton(
                                    sessionTitle = session.title,
                                    isConfirming = isConfirmingDelete,
                                    touchSize = RainAccessibility.MinTouchTarget,
                                    iconSize = 20.dp,
                                    onClick = {
                                        if (isConfirmingDelete) {
                                            pendingDeleteSessionId = null
                                            onDeleteSession(session.id)
                                        } else {
                                            pendingDeleteSessionId = session.id
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeSessionTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "刚刚"
        diffSec < 3600L -> "${diffSec / 60L} 分钟前"
        diffSec < 86400L -> "${diffSec / 3600L} 小时前"
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(timestampMs))
    }
}

@Preview(showBackground = true)
@Composable
private fun AiCompanionPreview() {
    RainClassTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AiCompanionScreen(
                state = RainClassUiState(),
                onSetMode = {},
                onToggleThinking = {},
                onSendMessage = { true },
                onQuickApplyAnswer = { _, _ -> },
            )
        }
    }
}
