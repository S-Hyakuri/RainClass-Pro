package com.rainclass.pro.ui

import com.rainclass.pro.core.model.AiAttachment
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.data.deduplicateAiAttachments
import com.rainclass.pro.ui.components.ThinkingMiniBarVisual
import com.rainclass.pro.ui.components.computeReasoningFractionForX
import com.rainclass.pro.ui.components.computeReasoningStopIndex
import com.rainclass.pro.ui.components.resolveThinkingMiniBarVisual
import com.rainclass.pro.ui.components.stackedPreviewSlidePages
import com.rainclass.pro.ui.screens.computeAiScrollMetrics
import com.rainclass.pro.ui.screens.computeSmoothScrollStep
import com.rainclass.pro.ui.screens.isVisibleCoursewareAttachmentLabel
import com.rainclass.pro.ui.screens.shouldReArmAutoFollow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedbackOptimizationTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── #5: Settings -> Downloads -> Back restores exact Settings layer ──

    @Test
    fun settingsToDownloadsBackStackRestoresSettingsSubPageAndPreventsDuplicatePush() {
        val vm = MainViewModel(repository = null)
        // Enter Settings overview, then open AI_MODELS subpage (mirrors user path via Settings)
        vm.openSettings()
        vm.selectSettingsSubPage(SettingsSubPage.AI_MODELS)
        assertTrue(vm.uiState.value.showSettings)
        assertEquals(SettingsSubPage.AI_MODELS, vm.uiState.value.settingsSubPage)

        // Push Downloads from Settings
        vm.openDownloadsManager(DownloadsOrigin.SETTINGS)
        assertTrue(vm.uiState.value.showDownloadsManager)
        assertTrue("Settings must stay on stack underneath Downloads", vm.uiState.value.showSettings)
        assertEquals(SettingsSubPage.AI_MODELS, vm.uiState.value.settingsSubPage)
        assertEquals(DownloadsOrigin.SETTINGS, vm.uiState.value.downloadsOrigin)

        // Duplicate fast tap while Downloads is already open must be a no-op
        vm.openDownloadsManager(DownloadsOrigin.COURSEWARE_HUB)
        assertTrue(vm.uiState.value.showDownloadsManager)
        assertEquals(DownloadsOrigin.SETTINGS, vm.uiState.value.downloadsOrigin)

        // Back from Downloads restores Settings subpage directly
        vm.closeDownloadsManager()
        assertFalse(vm.uiState.value.showDownloadsManager)
        assertTrue(vm.uiState.value.showSettings)
        assertEquals(SettingsSubPage.AI_MODELS, vm.uiState.value.settingsSubPage)

        // Back from Settings subpage returns to Settings overview, then closes Settings
        vm.navigateBackFromSettings()
        assertTrue(vm.uiState.value.showSettings)
        assertNull(vm.uiState.value.settingsSubPage)
        vm.navigateBackFromSettings()
        assertFalse(vm.uiState.value.showSettings)

        // Direct entry into Settings overview -> Downloads -> Back also restores Settings overview
        vm.openSettings()
        vm.openDownloadsManager(DownloadsOrigin.SETTINGS)
        vm.closeDownloadsManager()
        assertTrue(vm.uiState.value.showSettings)
        assertNull(vm.uiState.value.settingsSubPage)
    }

    @Test
    fun coursewareDetailToDownloadsBackRestoresCourseDetail() {
        val vm = MainViewModel(repository = null)
        vm.selectDestination(MainDestination.COURSEWARE)
        val courseId = vm.uiState.value.courses.first().id
        vm.openCoursewareForCourse(courseId)
        assertEquals(courseId, vm.uiState.value.openedCoursewareCourseId)

        vm.openDownloadsManager(DownloadsOrigin.COURSEWARE_DETAIL)
        assertTrue(vm.uiState.value.showDownloadsManager)
        assertEquals(courseId, vm.uiState.value.openedCoursewareCourseId)

        vm.closeDownloadsManager()
        assertFalse(vm.uiState.value.showDownloadsManager)
        assertEquals(courseId, vm.uiState.value.openedCoursewareCourseId)
        assertEquals(MainDestination.COURSEWARE, vm.uiState.value.selectedDestination)
    }

    // ── #23: AI Companion fresh blank session lifecycle & draft isolation ──

    @Test
    fun aiCompanionStartsBlankAndFreshEntryFromOtherTabPreservesOldDraftsWithoutEmptyHistory() {
        val vm = MainViewModel(repository = null)
        val initialSessionId = vm.uiState.value.activeAiSessionId
        assertTrue("Cold start AI view must have zero messages", vm.uiState.value.aiMessages.isEmpty())

        // Switch from Home -> AI: starts fresh blank session, does NOT insert blank session into history
        val historyCountBefore = vm.uiState.value.aiSessions.size
        vm.selectDestination(MainDestination.AI)
        val firstTabSessionId = vm.uiState.value.activeAiSessionId
        assertEquals(MainDestination.AI, vm.uiState.value.selectedDestination)
        assertTrue(vm.uiState.value.aiMessages.isEmpty())
        assertEquals(historyCountBefore, vm.uiState.value.aiSessions.size)
        assertTrue(vm.uiState.value.aiSessions.none { it.id == firstTabSessionId })

        // Type draft in first session; re-tapping AI tab must NOT reset current session or draft
        vm.updateAiDraft(firstTabSessionId, "请推导特征多项式")
        vm.selectDestination(MainDestination.AI)
        assertEquals(firstTabSessionId, vm.uiState.value.activeAiSessionId)
        assertEquals("请推导特征多项式", vm.uiState.value.aiDraftBySession[firstTabSessionId])

        // Leave to Courseware and come back via main AI tab -> new blank session, old draft kept by old key
        vm.selectDestination(MainDestination.COURSEWARE)
        vm.selectDestination(MainDestination.AI)
        val secondTabSessionId = vm.uiState.value.activeAiSessionId
        assertNotEquals(firstTabSessionId, secondTabSessionId)
        assertTrue(vm.uiState.value.aiMessages.isEmpty())
        assertTrue(vm.uiState.value.aiDraftBySession[secondTabSessionId].isNullOrEmpty())
        assertEquals("请推导特征多项式", vm.uiState.value.aiDraftBySession[firstTabSessionId])
        assertEquals(historyCountBefore, vm.uiState.value.aiSessions.size)
        assertNotEquals("", initialSessionId)
    }

    // ── #24: Stop streaming idempotence ──

    @Test
    fun stopAiStreamingIsSafeAndIdempotentWhenIdleOrRepeated() {
        val vm = MainViewModel(repository = null)
        assertFalse(vm.uiState.value.isAiStreaming)
        vm.stopAiStreaming()
        vm.stopAiStreaming()
        assertFalse(vm.uiState.value.isAiStreaming)
    }

    // ── #25: Unified smooth auto-scroll math & 24dp downward re-arm ──

    @Test
    fun aiScrollMetricsIncludeAfterContentPaddingAndUltraLongSingleItems() {
        // Ultra-long single item: 4000px tall inside a 1000px viewport, offset at -1200, afterContentPadding = 160
        val metrics = computeAiScrollMetrics(
            totalItemsCount = 2,
            lastVisibleIndex = 1,
            lastVisibleOffset = -1200,
            lastVisibleSize = 4000,
            viewportEndOffset = 1000,
            afterContentPadding = 160,
            viewportHeightPx = 1000,
            canScrollForward = true,
        )
        assertTrue(metrics.isLastItemVisible)
        // -1200 + 4000 + 160 - 1000 = 1960px truly remaining to bottom
        assertEquals(1960, metrics.distanceToBottomPx)
    }

    @Test
    fun autoFollowReArmRequiresDownwardUserMotionWithin24dpThreshold() {
        val nearBottom = computeAiScrollMetrics(
            totalItemsCount = 5,
            lastVisibleIndex = 4,
            lastVisibleOffset = 500,
            lastVisibleSize = 510,
            viewportEndOffset = 1000,
            afterContentPadding = 20,
            viewportHeightPx = 1000,
            canScrollForward = true,
        )
        // distance = 500 + 510 + 20 - 1000 = 30px
        assertEquals(30, nearBottom.distanceToBottomPx)

        // Threshold 72px (~24dp at 3x): downward scroll re-arms; upward scroll NEVER re-arms
        assertTrue(shouldReArmAutoFollow(nearBottom, reArmThresholdPx = 72f, userMovedDownward = true))
        assertFalse(shouldReArmAutoFollow(nearBottom, reArmThresholdPx = 72f, userMovedDownward = false))
        // Outside threshold (24px < 30px): does not re-arm
        assertFalse(shouldReArmAutoFollow(nearBottom, reArmThresholdPx = 24f, userMovedDownward = true))
    }

    @Test
    fun smoothScrollStepConvergesSmoothlyAndRespectsReducedMotion() {
        var remaining = 600f
        var steps = 0
        while (remaining > 0f && steps < 60) {
            val step = computeSmoothScrollStep(
                remainingPx = remaining,
                dtSec = 0.016f,
                viewportHeightPx = 1000,
                isLastItemVisible = true,
                isReducedMotion = false,
            )
            assertTrue(step > 0f && step <= remaining)
            remaining -= step
            steps++
        }
        assertEquals(0f, remaining, 0.01f)
        assertTrue("Should smoothly settle in multi-frame glide, not single snap", steps in 5..50)

        // Reduced motion jumps cleanly in 1 step when last item is visible
        val reducedStep = computeSmoothScrollStep(
            remainingPx = 420f,
            dtSec = 0.016f,
            viewportHeightPx = 1000,
            isLastItemVisible = true,
            isReducedMotion = true,
        )
        assertEquals(420f, reducedStep, 0.001f)
    }

    // ── #13/#14: Stacked slide cover preview page selection ──

    @Test
    fun stackedPreviewSlidePagesFollowExactPageCountRules() {
        assertEquals(emptyList<Int>(), stackedPreviewSlidePages(-1))
        assertEquals(emptyList<Int>(), stackedPreviewSlidePages(0))
        assertEquals(listOf(1), stackedPreviewSlidePages(1))
        assertEquals(listOf(1), stackedPreviewSlidePages(10))
        assertEquals(listOf(11, 1), stackedPreviewSlidePages(11))
        assertEquals(listOf(11, 1), stackedPreviewSlidePages(20))
        assertEquals(listOf(21, 11, 1), stackedPreviewSlidePages(21))
        assertEquals(listOf(21, 11, 1), stackedPreviewSlidePages(120))
    }

    // ── #16/#17/#26: Thinking depth trigger bars & slider stop clamping ──

    @Test
    fun thinkingMiniBarDistinguishesOffAutoAndNumericIntensity() {
        val fiveLevels = listOf(
            AiReasoningEffort.OFF,
            AiReasoningEffort.AUTO,
            AiReasoningEffort.LOW,
            AiReasoningEffort.MEDIUM,
            AiReasoningEffort.HIGH,
        )
        assertEquals(
            ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.OFF, 0),
            resolveThinkingMiniBarVisual(fiveLevels, AiReasoningEffort.OFF),
        )
        assertEquals(
            ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.AUTO, 0),
            resolveThinkingMiniBarVisual(fiveLevels, AiReasoningEffort.AUTO),
        )
        assertEquals(
            ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.INTENSITY, 1),
            resolveThinkingMiniBarVisual(fiveLevels, AiReasoningEffort.LOW),
        )
        assertEquals(
            ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.INTENSITY, 2),
            resolveThinkingMiniBarVisual(fiveLevels, AiReasoningEffort.MEDIUM),
        )
        assertEquals(
            ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.INTENSITY, 3),
            resolveThinkingMiniBarVisual(fiveLevels, AiReasoningEffort.HIGH),
        )
    }

    @Test
    fun reasoningSliderClampsTravelRangeAndCrossesMidpointsCleanly() {
        // Track width 200px, thumb radius 20px -> usable range [20, 180]
        assertEquals(0f, computeReasoningFractionForX(xPx = -50f, trackWidthPx = 200f, thumbRadiusPx = 20f), 0.001f)
        assertEquals(0f, computeReasoningFractionForX(xPx = 20f, trackWidthPx = 200f, thumbRadiusPx = 20f), 0.001f)
        assertEquals(0.5f, computeReasoningFractionForX(xPx = 100f, trackWidthPx = 200f, thumbRadiusPx = 20f), 0.001f)
        assertEquals(1f, computeReasoningFractionForX(xPx = 180f, trackWidthPx = 200f, thumbRadiusPx = 20f), 0.001f)
        assertEquals(1f, computeReasoningFractionForX(xPx = 300f, trackWidthPx = 200f, thumbRadiusPx = 20f), 0.001f)

        // 3 levels (0, 1, 2): midpoints at 0.25 and 0.75
        assertEquals(0, computeReasoningStopIndex(0.24f, 3))
        assertEquals(1, computeReasoningStopIndex(0.26f, 3))
        assertEquals(1, computeReasoningStopIndex(0.74f, 3))
        assertEquals(2, computeReasoningStopIndex(0.76f, 3))
        assertEquals(0, computeReasoningStopIndex(0.9f, 1))
    }

    // ── #22 & Design Guide: Attachment deduplication & legacy photo label suppression ──

    @Test
    fun attachmentDedupAndLegacyPhotoLabelSuppressionWorkCleanly() {
        val a1 = AiAttachment(id = "att_1", label = "", localUri = "content://media/picker/101")
        val a1Dup = AiAttachment(id = "att_2", label = "", localUri = "content://media/picker/101")
        val slide3a = AiAttachment(id = "slide_3", label = "PPT 第 3 页", slidePageIndex = 3, sourceUrl = "https://img/3.png")
        val slide3b = AiAttachment(id = "slide_3_again", label = "题目页 P3", slidePageIndex = 3, sourceUrl = "https://img/3.png")

        val deduped = deduplicateAiAttachments(listOf(a1, a1Dup, slide3a, slide3b))
        assertEquals(2, deduped.size)
        assertEquals("att_1", deduped[0].id)
        assertEquals("slide_3", deduped[1].id)

        // Legacy photo placeholder labels must NEVER show as visible bubbles/pills
        assertFalse(isVisibleCoursewareAttachmentLabel(""))
        assertFalse(isVisibleCoursewareAttachmentLabel("相册 1"))
        assertFalse(isVisibleCoursewareAttachmentLabel("相册图片 2"))
        assertFalse(isVisibleCoursewareAttachmentLabel("拍照 1"))
        assertFalse(isVisibleCoursewareAttachmentLabel("图片 3"))
        assertTrue(isVisibleCoursewareAttachmentLabel("PPT 第 12 页"))
        assertTrue(isVisibleCoursewareAttachmentLabel("题目页 P4"))
    }

    @Test
    fun attachCurrentSlideUsesRealContextAndDeduplicatesRepeatedClicks() {
        val vm = MainViewModel(repository = null)
        // Enter live session first (demo state already has activeSession or can enter one)
        val demoLive = vm.uiState.value.liveSessions.first()
        vm.enterLiveSession(demoLive.sessionId)
        vm.selectDestination(MainDestination.AI)

        assertTrue(vm.attachCurrentSlideForCompanion())
        assertEquals(1, vm.uiState.value.aiAttachments.size)
        // Calling again must deduplicate rather than adding a duplicate attachment
        assertTrue(vm.attachCurrentSlideForCompanion())
        assertEquals(1, vm.uiState.value.aiAttachments.size)
    }

    // ── #19: Shared Provider & In-Provider Model Reordering in ViewModel ──

    @Test
    fun viewModelReordersProvidersAndModelsWithoutMutatingActiveSelectionOrAliases() {
        val vm = MainViewModel(repository = null)
        val profA = AiProfile(
            id = "prof_a",
            name = "Provider A",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-5.4-mini",
            models = listOf("gpt-5.4-mini", "o3-mini", "gpt-4o"),
            modelDisplayNames = mapOf("o3-mini" to "自定义 o3"),
            hasApiKey = true,
            providerId = "openai",
            reasoningEffort = AiReasoningEffort.MEDIUM,
        )
        val profB = AiProfile(
            id = "prof_b",
            name = "Provider B",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            models = listOf("deepseek-chat", "deepseek-reasoner"),
            hasApiKey = true,
            providerId = "deepseek",
            reasoningEffort = AiReasoningEffort.HIGH,
        )
        vm.seedAiProfilesForTest(listOf(profA, profB), activeProfileId = profA.id)

        // Reorder providers
        vm.reorderAiProfiles(listOf(profB.id, profA.id))
        assertEquals(listOf(profB.id, profA.id), vm.uiState.value.aiProfiles.map { it.id })
        assertEquals("Active profile selection must remain unchanged", profA.id, vm.uiState.value.activeAiProfileId)

        // Reorder models strictly inside Provider A (attempting cross-provider injection must be ignored)
        vm.reorderModelsInProfile(profA.id, listOf("gpt-4o", "deepseek-chat", "o3-mini", "gpt-5.4-mini"))
        val updatedA = vm.uiState.value.aiProfiles.first { it.id == profA.id }
        assertEquals(listOf("gpt-4o", "o3-mini", "gpt-5.4-mini"), updatedA.configuredModels)
        assertEquals("gpt-5.4-mini", updatedA.effectiveModel)
        assertEquals("自定义 o3", updatedA.displayNameForModel("o3-mini"))
        // Provider B remains completely intact
        val updatedB = vm.uiState.value.aiProfiles.first { it.id == profB.id }
        assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), updatedB.configuredModels)
    }

    // ── #20/#21: Width-aware adaptive layout metrics for landscape & tablets ──

    @Test
    fun adaptiveWidePaneMetricsRespectRealAvailableWidthAndEmbeddedGuard() {
        // Portrait phone (412dp) -> single pane, 1 course column
        assertFalse(resolveAiWidePaneMetrics(availableWidthDp = 412, isEmbeddedInSplitPane = false).showPersistentHistorySidebar)
        assertEquals(1, resolveCourseGridColumns(412))

        // Narrow landscape phone content width (760dp after rail) -> single pane AI, 2 course columns
        assertFalse(resolveAiWidePaneMetrics(availableWidthDp = 760, isEmbeddedInSplitPane = false).showPersistentHistorySidebar)
        assertEquals(2, resolveCourseGridColumns(760))

        // Tablet / wide landscape (940dp after rail) -> 2-pane AI with 240..300dp sidebar & >=560dp chat
        val wide = resolveAiWidePaneMetrics(availableWidthDp = 940, isEmbeddedInSplitPane = false)
        assertTrue(wide.showPersistentHistorySidebar)
        assertTrue(wide.sidebarWidthDp in 240..300)
        assertTrue(940 - wide.sidebarWidthDp - 16 >= 560)

        // Large tablet (1200dp) -> sidebar capped at 300dp
        val xlarge = resolveAiWidePaneMetrics(availableWidthDp = 1200, isEmbeddedInSplitPane = false)
        assertTrue(xlarge.showPersistentHistorySidebar)
        assertEquals(300, xlarge.sidebarWidthDp)

        // Classroom embedded split pane must NEVER open a 3rd history column even on 1200dp width
        assertFalse(resolveAiWidePaneMetrics(availableWidthDp = 1200, isEmbeddedInSplitPane = true).showPersistentHistorySidebar)
    }
}
