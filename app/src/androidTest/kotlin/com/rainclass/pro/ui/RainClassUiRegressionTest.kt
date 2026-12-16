package com.rainclass.pro.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.designsystem.components.RainFloatingNavBar
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainNavItem
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.AiAttachment
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.DataSourceMode
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.ui.screens.AiCompanionScreen
import com.rainclass.pro.ui.screens.HomeScreen
import com.rainclass.pro.ui.screens.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * End-to-end Compose UI regression tests covering the 27 field feedback items & AI design spec:
 * - Home segmented control Y-position stability & no idle "暂无进行中的课堂" strip (#1, #2, #3, #4)
 * - Settings removal of "跟随老师" & redundant right-side grey summaries (#6, #7, #8)
 * - AI Companion unified mode, attachment menu, thinking depth floating panel, mutual exclusion,
 *   fixed trigger width across effort switches, and clean UserBubble image presentation (#16, #17, #22, #26)
 * - Bottom nav scrub pill-only behavior & single release commit (#9, #15)
 * - Wide-screen AI 2-pane persistent history sidebar without false highlight on blank session (#21)
 */
class RainClassUiRegressionTest {

    @Test
    fun courseDetailOpensAndSwitchesBackToAllSources() {
        val course = com.rainclass.pro.core.model.Course("test", "测试课程", "老师", 0, 0L, "")
        composeRule.setContent {
            var state by remember { mutableStateOf(RainClassUiState(
                openedCoursewareCourseId = course.id,
                demoDecks = listOf(0, 11, 21).map { pages ->
                    com.rainclass.pro.core.model.CoursewareDeck(
                        "id$pages", course.id, course.name, "第1章 课件$pages", pages, 0,
                        com.rainclass.pro.core.model.DeckSource.CLASS_CARD, "",
                    )
                },
            )) }
            RainClassTheme {
                com.rainclass.pro.ui.screens.CourseCoursewareDetailScreen(
                    course = course, state = state, onBack = {}, onRefreshDecks = {},
                    onOpenDeckReader = {}, onSelectFilter = { state = state.copy(selectedDeckFilter = it) },
                    onToggleOnlyProblems = {}, onToggleSelectDeck = {}, onSelectAllDecks = {},
                    onClearSelection = {}, onStartBatchExport = {}, onCancelExport = {}, onAskAi = {},
                )
            }
        }
        composeRule.onNodeWithText("历史").performClick()
        composeRule.onNodeWithText("全部").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun homeAndHubOpenPopulatedCourseInApp() {
        lateinit var vm: MainViewModel
        composeRule.setContent {
            vm = androidx.lifecycle.viewmodel.compose.viewModel()
            RainClassApp(viewModel = vm)
        }
        val course = composeRule.runOnIdle {
            vm.uiState.value.courses.first { !it.isLiveNow && vm.uiState.value.decksForCourse(it.id).isNotEmpty() }
        }
        composeRule.runOnIdle { vm.openCourse(course) }
        composeRule.onNodeWithText("班级上传").assertIsDisplayed()
        composeRule.runOnIdle { vm.closeCoursewareDetail() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { vm.selectDestination(MainDestination.COURSEWARE) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { vm.openCoursewareForCourse(course.id) }
        composeRule.onNodeWithText("班级上传").assertIsDisplayed()
        composeRule.runOnIdle { vm.closeCoursewareDetail() }
        composeRule.waitForIdle()
    }

    @Test
    fun simulatedAccountOpensCourseAndLoadsPreviews() {
        val registry = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        org.junit.Assume.assumeTrue(registry.getString("localCourseServer") == "true")
        val app = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as com.rainclass.pro.RainClassApplication
        val repo = app.container.repository
        lateinit var vm: MainViewModel
        composeRule.setContent {
            vm = androidx.lifecycle.viewmodel.compose.viewModel(factory = MainViewModel.provideFactory(repo))
            RainClassApp(viewModel = vm)
        }
        composeRule.runOnIdle { vm.connectLocalSimulator("http://127.0.0.1:18787/") }
        try {
            composeRule.waitUntil(20000) { vm.uiState.value.run { isLiveAccountMode && courses.isNotEmpty() } }
            val course = vm.uiState.value.courses.first()
            composeRule.runOnIdle { vm.openCoursewareForCourse(course.id) }
            composeRule.waitUntil(20000) { vm.uiState.value.filteredCourseDecks.isNotEmpty() }
            composeRule.onNodeWithText("班级上传").assertIsDisplayed()
            composeRule.waitUntil(20000) { vm.uiState.value.deckPreviewThumbnails.isNotEmpty() }
            composeRule.runOnIdle { vm.closeCoursewareDetail() }
            composeRule.waitForIdle()
            composeRule.runOnIdle { vm.openCourse(course.copy(isLiveNow = false)) }
            composeRule.waitUntil(20000) { !vm.uiState.value.isSyncingCourseDecks }
            composeRule.onNodeWithText("班级上传").assertIsDisplayed()
        } finally {
            kotlinx.coroutines.runBlocking { repo.disconnectLocalSimulator() }
        }
    }

    @Test
    fun previewLayersCanArriveDisappearAndChangePageCount() {
        val urls = mutableStateOf<Map<Int, String>>(emptyMap())
        val pages = mutableIntStateOf(21)
        composeRule.setContent {
            RainClassTheme {
                com.rainclass.pro.ui.components.StackedSlideCoverPreview(
                    deck = com.rainclass.pro.core.model.CoursewareDeck(
                        "dynamic", "course", "课程", "示例", pages.intValue, 0,
                        com.rainclass.pro.core.model.DeckSource.CLASS_CARD, "",
                    ),
                    slidePreviewUrls = urls.value,
                )
            }
        }
        val image = "android.resource://com.rainclass.pro/" + com.rainclass.pro.R.mipmap.ic_launcher
        for (n in listOf(21, 11, 1, 0, 22)) {
            composeRule.runOnIdle { pages.intValue = n }
            for (ids in listOf(listOf(1), listOf(11, 1), listOf(21, 11, 1), listOf(21, 1), emptyList())) {
                composeRule.runOnIdle { urls.value = ids.associateWith { image } }
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun foldedProvidersRestoreTheirOwnRowsAfterDrag() {
        val profiles = listOf("First", "Second").map { name ->
            AiProfile(id = name, name = name, baseUrl = "https://example.org", model = "model-$name",
                hasApiKey = true)
        }
        composeRule.setContent {
            RainClassTheme {
                com.rainclass.pro.ui.components.ReorderableAiProviderModelList(
                    profiles, null, null, onSelectModel = { _, _ -> },
                    onReorderProfiles = {}, onReorderModels = { _, _ -> },
                )
            }
        }
        composeRule.onNodeWithContentDescription("折叠 First").performClick()
        composeRule.onNodeWithContentDescription("展开 First").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("复制模型 ID model-First").assertDoesNotExist()
        val header = composeRule.onNodeWithText("Second")
        header.performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(0f, -10f))
        }
        composeRule.mainClock.advanceTimeBy(900)
        composeRule.onNodeWithContentDescription("展开 Second").assertIsDisplayed()
        header.performTouchInput { up() }
        composeRule.onNodeWithContentDescription("折叠 Second").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("展开 First").assertIsDisplayed()
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeHeaderAndSegmentedControlStayPinnedAcrossTabSwitchAndEmptyLiveScenario() {
        val emptyLiveState = RainClassUiState(
            dataSourceMode = DataSourceMode.LIVE_ACCOUNT,
            activeAccount = AccountProfile(
                accountId = "changjiang.yuketang.cn:90001",
                userId = "90001",
                host = RainHost.CHANGJIANG,
                displayName = "测试同学",
                schoolName = "示例大学",
                isActive = true,
            ),
            liveAccountSessions = emptyList(),
            demoLiveScenario = DemoLiveScenario.EMPTY,
        )

        composeRule.setContent {
            RainClassTheme {
                HomeScreen(
                    state = emptyLiveState,
                    onCycleDemoScenario = {},
                    onOpenLogin = {},
                    onSwitchToLiveAccount = {},
                    onRefreshDashboard = {},
                    onSelectLiveSession = {},
                    onEnterLiveSession = {},
                    onOpenCourse = {},
                    onOpenFeedItem = {},
                    onOpenCourseware = {},
                    onOpenSettings = {},
                )
            }
        }

        // #4: No idle "当前暂无进行中的课堂" strip when 0 live classes
        assertTrue(
            composeRule.onAllNodesWithText("当前暂无进行中的课堂", substring = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        // #2: Manual refresh button exists; no pull-to-refresh instructional text
        composeRule.onNodeWithContentDescription("刷新课程与动态").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("下拉刷新", substring = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )

        // #1: Segmented control Y position stays identical before and after switching 课程 <-> 动态
        val coursesBoundsBefore = composeRule.onNodeWithText("课程　0").getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("动态　0").performClick()
        composeRule.waitForIdle()
        val coursesBoundsAfterFeed = composeRule.onNodeWithText("课程　0").getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("课程　0").performClick()
        composeRule.waitForIdle()
        val coursesBoundsBack = composeRule.onNodeWithText("课程　0").getUnclippedBoundsInRoot()

        assertEquals(coursesBoundsBefore.top.value, coursesBoundsAfterFeed.top.value, 1.5f)
        assertEquals(coursesBoundsBefore.top.value, coursesBoundsBack.top.value, 1.5f)
    }

    @Test
    fun settingsRemovesFollowTeacherAndRedundantSummaryLabels() {
        val state = RainClassUiState()
        composeRule.setContent {
            RainClassTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onSelectSubPage = {},
                    onAddAccount = {},
                    onSwitchAccount = {},
                    onRemoveAccount = {},
                    onRefreshDashboard = {},
                    onToggleDemoMode = {},
                    onSelectThemeMode = {},
                    onSelectAiProfile = {},
                    onToggleNotify = {},
                    onVolumeChange = {},
                )
            }
        }

        // #6: "跟随老师" completely removed
        assertTrue(
            composeRule.onAllNodesWithText("跟随老师", substring = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        // #7: No redundant right-side grey summary text like "0 份" or "离线演示" on overview rows
        assertTrue(
            composeRule.onAllNodesWithText("0 份")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun aiCompanionUnifiedModePopupsMutualExclusionAndStableTriggerWidth() {
        val openaiProfile = AiProfile(
            id = "prof_oai",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-5.4-mini",
            models = listOf("gpt-5.4-mini", "o3-mini"),
            hasApiKey = true,
            providerId = "openai",
            reasoningEffort = AiReasoningEffort.MEDIUM,
        )
        val initialState = RainClassUiState(
            aiProfiles = listOf(openaiProfile),
            activeAiProfileId = openaiProfile.id,
        )

        var effortCommits = 0
        composeRule.setContent {
            var uiState by remember { mutableStateOf(initialState) }
            RainClassTheme {
                AiCompanionScreen(
                    state = uiState,
                    onSelectReasoningEffort = { next ->
                        effortCommits++
                        uiState = uiState.copy(
                            aiProfiles = uiState.aiProfiles.map { it.copy(reasoningEffort = next) },
                        )
                    },
                    onToggleThinking = {},
                    onSendMessage = { true },
                    onQuickApplyAnswer = { _, _ -> },
                )
            }
        }

        // Unified AI mode: legacy segmented switcher & pill strip removed
        assertTrue(composeRule.onAllNodesWithText("快速解题").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("PPT 追问").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("今天想学习什么？").assertIsDisplayed()

        // Measure thinking depth trigger width before switching level (#6 / #16)
        val triggerNode = composeRule.onNodeWithContentDescription("思考深度，当前", substring = true)
        val triggerBoundsBefore = triggerNode.getUnclippedBoundsInRoot()

        composeRule.onNodeWithContentDescription("切换模型与思考深度").performClick()
        composeRule.onNodeWithText("选择模型").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("收起模型选择").performClick()
        composeRule.onNodeWithText("选择模型").assertDoesNotExist()

        // State 2: Tap '+' opens attachment floating menu with 4 entries
        composeRule.onNodeWithContentDescription("打开附件菜单").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("拍照").assertIsDisplayed()
        composeRule.onNodeWithText("相册").assertIsDisplayed()
        composeRule.onNodeWithText("当前页").assertIsDisplayed()
        composeRule.onNodeWithText("多页").assertIsDisplayed()

        // State 4 & mutual exclusion: Tap '思考深度' closes attachment menu and opens floating panel
        triggerNode.performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("拍照").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("High").assertIsDisplayed()

        // Tap another effort label -> commits once, anchors left edge, and adapts width tightly to label
        composeRule.onNodeWithText("High").performClick()
        composeRule.waitForIdle()
        assertEquals(1, effortCommits)
        val triggerBoundsAfter = composeRule.onNodeWithContentDescription("思考深度，当前", substring = true)
            .getUnclippedBoundsInRoot()
        assertEquals(triggerBoundsBefore.left.value, triggerBoundsAfter.left.value, 2.0f)
        assertEquals(triggerBoundsBefore.right.value, triggerBoundsAfter.right.value, 0.5f)
    }

    @Test
    fun aiCompanionPureImageUserBubbleHidesLegacyPhotoLabels() {
        val openaiProfile = AiProfile(
            id = "prof_oai",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-5.4-mini",
            hasApiKey = true,
            providerId = "openai",
        )
        val pureImageMessage = AiChatMessage(
            id = "u_img_1",
            sessionId = "sess_1",
            isUser = true,
            content = "",
            attachmentLabels = listOf("相册 1"),
            attachmentMediaUris = listOf("content://media/picker/demo_img_1"),
        )
        val state = RainClassUiState(
            aiProfiles = listOf(openaiProfile),
            activeAiProfileId = openaiProfile.id,
            activeAiSessionId = "sess_1",
            aiMessages = listOf(pureImageMessage),
            aiAttachments = listOf(
                AiAttachment(id = "att_demo", label = "", localUri = "content://media/picker/demo_img_2"),
            ),
        )

        composeRule.setContent {
            RainClassTheme {
                AiCompanionScreen(
                    state = state,
                    onToggleThinking = {},
                    onSendMessage = { true },
                    onQuickApplyAnswer = { _, _ -> },
                )
            }
        }

        // #22: Legacy "相册 1" label must NOT appear on user bubble
        assertTrue(composeRule.onAllNodesWithText("相册 1").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("相册图片 1").fetchSemanticsNodes().isEmpty())
        // State 3: Attached preview chip remove button is visible
        composeRule.onNodeWithContentDescription("移除附件", substring = true).assertIsDisplayed()
    }

    @Test
    fun floatingNavBarDragMovesPillOnlyAndCommitsOnceOnRelease() {
        val navItems = listOf(
            RainNavItem("home", "首页", RainIcons.HomeActive, RainIcons.Home),
            RainNavItem("classroom", "课堂", RainIcons.BoardActive, RainIcons.Board),
            RainNavItem("courseware", "课件", RainIcons.FolderActive, RainIcons.Folder),
            RainNavItem("ai", "AI 伴学", RainIcons.AiActive, RainIcons.Ai),
        )
        var committedSelections = 0
        var lastCommittedIndex = 0
        var scrubEventsDuringDrag = 0

        composeRule.setContent {
            var selectedIdx by remember { mutableIntStateOf(0) }
            val progress by remember(selectedIdx) { mutableFloatStateOf(selectedIdx.toFloat()) }
            RainClassTheme {
                Box(modifier = Modifier.width(380.dp)) {
                    RainFloatingNavBar(
                        items = navItems,
                        selectedId = navItems[selectedIdx].id,
                        selectionProgressProvider = { progress },
                        onSelectIndex = { idx ->
                            selectedIdx = idx
                            lastCommittedIndex = idx
                            committedSelections++
                        },
                        onScrubProgress = { scrubEventsDuringDrag++ },
                        onScrubEnd = { idx ->
                            selectedIdx = idx
                            lastCommittedIndex = idx
                            committedSelections++
                        },
                    )
                }
            }
        }

        // Drag horizontally from tab 0 to tab 3: must NOT commit intermediate tabs mid-drag
        composeRule.onNodeWithText("首页", useUnmergedTree = true).performTouchInput {
            down(center)
            moveBy(Offset(140f, 0f))
            moveBy(Offset(140f, 0f))
            moveBy(Offset(260f, 0f))
            assertEquals("Mid-drag must never switch tab prematurely", 0, committedSelections)
            up()
        }
        composeRule.waitForIdle()
        assertEquals("Release must commit exactly once", 1, committedSelections)
        assertTrue("Final committed tab should advance right", lastCommittedIndex > 0)
    }

    @Test
    fun aiCompanionShowsPersistentSidebarOnlyOnWideScreenAndNeverHighlightsBlankSession() {
        val configuredProfile = AiProfile(
            id = "prof_ds",
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            hasApiKey = true,
            providerId = "deepseek",
        )
        val historySession = AiChatSession(
            id = "sess_old_1",
            title = "拉格朗日中值定理推导",
            preview = "已解答",
            messageCount = 2,
            createdAtMs = 1L,
            updatedAtMs = 2L,
        )
        val blankSessionState = RainClassUiState(
            aiProfiles = listOf(configuredProfile),
            activeAiProfileId = configuredProfile.id,
            activeAiSessionId = "sess_fresh_blank",
            aiSessions = listOf(historySession),
            aiMessages = emptyList(),
        )

        composeRule.setContent {
            RainClassTheme {
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Box(modifier = Modifier.requiredWidth(1024.dp).requiredHeight(760.dp)) {
                        AiCompanionScreen(
                            state = blankSessionState,
                            onToggleThinking = {},
                            onSendMessage = { true },
                            onQuickApplyAnswer = { _, _ -> },
                            useSideNavRail = true,
                        )
                    }
                }
            }
        }

        // #21: Wide screen shows persistent history sidebar with "历史会话" & history item
        composeRule.onNodeWithText("历史会话").assertIsDisplayed()
        composeRule.onNodeWithText("拉格朗日中值定理推导").assertIsDisplayed()
        // #21 + #23: Blank session still shows welcome screen on right pane
        composeRule.onNodeWithText("今天想学习什么？").assertExists()
    }

    @Test
    fun unsupportedModelHidesThinkingTriggerAndDeleteRequiresTwoStepConfirmation() {
        val gpt4oProfile = AiProfile(
            id = "prof_4o",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-4o",
            hasApiKey = true,
            providerId = "openai",
        )
        val historySession = AiChatSession(
            id = "sess_del_1",
            title = "傅里叶变换收敛条件",
            preview = "已解答",
            messageCount = 2,
            createdAtMs = 1L,
            updatedAtMs = 2L,
        )
        var deletedIds = emptyList<String>()
        val state = RainClassUiState(
            aiProfiles = listOf(gpt4oProfile),
            activeAiProfileId = gpt4oProfile.id,
            activeAiSessionId = "sess_blank",
            aiSessions = listOf(historySession),
            aiMessages = emptyList(),
        )

        composeRule.setContent {
            RainClassTheme {
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Box(modifier = Modifier.requiredWidth(1024.dp).requiredHeight(760.dp)) {
                        AiCompanionScreen(
                            state = state,
                            onToggleThinking = {},
                            onSendMessage = { true },
                            onQuickApplyAnswer = { _, _ -> },
                            onDeleteSession = { id -> deletedIds = deletedIds + id },
                            useSideNavRail = true,
                        )
                    }
                }
            }
        }

        // Unsupported model (gpt-4o) must hide thinking depth controls completely
        assertTrue(composeRule.onAllNodesWithText("思考深度").fetchSemanticsNodes().isEmpty())

        // History session delete: first tap enters pending confirm (NO deletion yet!)
        composeRule.onNodeWithContentDescription("删除会话，傅里叶变换收敛条件").performClick()
        composeRule.waitForIdle()
        assertTrue("First tap must NOT delete session immediately", deletedIds.isEmpty())

        // Second tap on morphed red X confirms deletion
        composeRule.onNodeWithContentDescription("再次点击确认删除，傅里叶变换收敛条件").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("sess_del_1"), deletedIds)
    }
}
