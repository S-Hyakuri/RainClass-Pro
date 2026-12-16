package com.rainclass.pro.ui

import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiChatSession
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiProviderPreset
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.AiWorkspaceMode
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DataSourceMode
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import androidx.compose.ui.graphics.Color
import com.rainclass.pro.ui.components.AiVendorBrand
import com.rainclass.pro.ui.components.MathNode
import com.rainclass.pro.ui.components.MermaidNodeRole
import com.rainclass.pro.ui.components.RichBlock
import com.rainclass.pro.ui.components.buildInlineRichString
import com.rainclass.pro.ui.components.detectAiVendorBrand
import com.rainclass.pro.ui.components.parseLatexAst
import com.rainclass.pro.ui.components.parseMermaidGraph
import com.rainclass.pro.ui.components.parseRichMarkdownBlocks
import com.rainclass.pro.ui.components.prettifyInlineMath
import com.rainclass.pro.ui.components.resolveCourseAcademicGlyph
import com.rainclass.pro.ui.components.splitStemAndStructuredFormula
import com.rainclass.pro.ui.components.stackedLayerCount
import com.rainclass.pro.ui.screens.aiModePromptText
import com.rainclass.pro.ui.screens.extractDeckChapterNumber
import com.rainclass.pro.ui.screens.formatSlideCoordinateLabel
import com.rainclass.pro.ui.screens.matchesCourseSearch
import com.rainclass.pro.ui.screens.matchesDeckSearch
import com.rainclass.pro.ui.screens.normalizeCoursewareSearchText
import com.rainclass.pro.ui.screens.resolveFeedFilterKinds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RainClassUiStateTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun switchesCleanlyBetweenOfflineDemoAndLiveAccountData() {
        val demoState = RainClassUiState()
        assertFalse(demoState.isLiveAccountMode)
        assertTrue(demoState.courses.isNotEmpty())
        assertEquals(1, demoState.liveSessions.size)

        val account = AccountProfile(
            accountId = "changjiang.yuketang.cn:90001",
            userId = "90001",
            host = RainHost.CHANGJIANG,
            displayName = "测试同学",
            schoolName = "示例大学",
            isActive = true,
        )
        val realCourse = Course(
            id = "99001",
            name = "编译原理",
            teacher = "陈教授",
            deckCount = 3,
            accentHex = 0xFF2555D4,
            statusBadge = "已同步",
            classroomId = "99001",
        )
        val liveSession = LiveClassSession(
            sessionId = "live_777",
            courseId = "99001",
            classroomId = "99001",
            courseName = "编译原理",
            teacher = "陈教授",
            accentHex = 0xFF2555D4,
            slides = listOf(SlideItem(id = "s1", pageIndex = 1, title = "词法分析", subtitle = "")),
            totalSlideCount = 1,
            teacherSlidePage = 1,
        )
        val realDeck = CoursewareDeck(
            id = "deck_real_1",
            courseId = "99001",
            classroomId = "99001",
            courseName = "编译原理",
            title = "01 词法分析器",
            pageCount = 22,
            problemCount = 2,
            source = DeckSource.CLASS_CARD,
            badge = "班级上传",
            remoteCardId = "card_888",
        )

        val liveState = demoState.copy(
            dataSourceMode = DataSourceMode.LIVE_ACCOUNT,
            activeAccount = account,
            liveAccountCourses = listOf(realCourse),
            liveAccountSessions = listOf(liveSession),
            liveAccountDecks = listOf(realDeck),
            openedCoursewareCourseId = "99001",
        )

        assertTrue(liveState.isLiveAccountMode)
        assertEquals(1, liveState.courses.size)
        assertEquals("编译原理", liveState.courses.first().name)
        assertTrue(liveState.courses.first().isLiveNow)
        assertEquals("上课中", liveState.courses.first().statusBadge)
        assertEquals(1, liveState.filteredCourseDecks.size)
        assertEquals("card_888", liveState.filteredCourseDecks.first().remoteCardId)
    }

    @Test
    fun openingCoursewareFromHomeFeedPreservesHomeDestinationOnBack() {
        val vm = MainViewModel(repository = null)
        assertEquals(MainDestination.HOME, vm.uiState.value.selectedDestination)

        val coursewareFeed = FeedItem(
            id = "feed_cw_1",
            courseId = "cls_ds_2026",
            courseName = "数据结构与算法",
            title = "第 5 章 树与二叉树 V2.pptx",
            subtitle = "班级上传课件",
            timeAgo = "1 小时前",
            kind = FeedKind.COURSEWARE,
        )
        vm.openFeedItem(coursewareFeed)

        assertEquals("cls_ds_2026", vm.uiState.value.openedCoursewareCourseId)
        assertEquals(MainDestination.HOME, vm.uiState.value.selectedDestination)

        vm.closeCoursewareDetail()
        assertNull(vm.uiState.value.openedCoursewareCourseId)
        assertEquals(MainDestination.HOME, vm.uiState.value.selectedDestination)
    }

    @Test
    fun feedFilterKindsHidesAssignmentUnlessPresent() {
        val standardFeed = listOf(
            FeedItem(
                id = "f1",
                courseName = "大学物理实验",
                title = "实验绪论课件",
                subtitle = "课件",
                timeAgo = "1 天前",
                kind = FeedKind.COURSEWARE,
            ),
            FeedItem(
                id = "f2",
                courseName = "大学物理实验",
                title = "第一章测验卷",
                subtitle = "试卷",
                timeAgo = "2 天前",
                kind = FeedKind.PAPER,
            ),
        )
        val withoutAssignment = resolveFeedFilterKinds(standardFeed)
        assertEquals(
            listOf(
                FeedKind.LIVE_START,
                FeedKind.COURSEWARE,
                FeedKind.PAPER,
                FeedKind.EXAM,
                FeedKind.ANNOUNCEMENT,
            ),
            withoutAssignment,
        )
        assertFalse(FeedKind.ASSIGNMENT in withoutAssignment)

        val withAssignment = resolveFeedFilterKinds(
            standardFeed + FeedItem(
                id = "f3",
                courseName = "大学物理实验",
                title = "实验报告提交",
                subtitle = "作业",
                timeAgo = "刚刚",
                kind = FeedKind.ASSIGNMENT,
            ),
        )
        assertTrue(FeedKind.ASSIGNMENT in withAssignment)
    }

    @Test
    fun pdfDedupToggleAndSelectionStateUpdateCleanly() {
        val vm = MainViewModel(repository = null)
        assertTrue(vm.uiState.value.pdfDedupEnabled)
        vm.setPdfDedupEnabled(false)
        assertFalse(vm.uiState.value.pdfDedupEnabled)

        vm.openCoursewareForCourse("cls_calc_2026")
        vm.selectAllCourseDecks(onlyUndownloaded = true)
        val undownloaded = vm.uiState.value.filteredCourseDecks.filter { !it.isExportedPdf }
        assertEquals(undownloaded.map { it.id }.toSet(), vm.uiState.value.selectedDeckIds)

        vm.clearSelectedDecks()
        assertTrue(vm.uiState.value.selectedDeckIds.isEmpty())
    }

    @Test
    fun stackedCardLayersMatchPageCountThresholds() {
        assertEquals(1, stackedLayerCount(0))
        assertEquals(1, stackedLayerCount(1))
        assertEquals(1, stackedLayerCount(10))
        assertEquals(2, stackedLayerCount(11))
        assertEquals(2, stackedLayerCount(20))
        assertEquals(3, stackedLayerCount(21))
        assertEquals(3, stackedLayerCount(128))
    }

    @Test
    fun aiProviderPresetsOrderBlankDefaultModelAndVendorIconDetection() {
        assertEquals(
            listOf(
                "DeepSeek（推荐）",
                "阿里云百炼",
                "火山方舟",
                "月之暗面",
                "OpenAI",
                "Google",
                "自定义",
            ),
            AiProviderPreset.entries.map { it.chipLabel },
        )
        AiProviderPreset.entries.forEach { preset ->
            assertEquals("Preset ${preset.chipLabel} must leave defaultModel blank", "", preset.defaultModel)
            assertFalse("Config displayName must not include 本机直连", preset.displayName.contains("本机直连"))
        }

        assertEquals(AiVendorBrand.DEEPSEEK, detectAiVendorBrand("deepseek-v4-pro", "https://api.deepseek.com/v1"))
        assertEquals(AiVendorBrand.GEMINI, detectAiVendorBrand("gemini-2.5-pro", "https://generativelanguage.googleapis.com/v1beta/openai"))
        assertEquals(AiVendorBrand.OPENAI, detectAiVendorBrand("gpt-5.2", "https://openrouter.ai/api/v1"))
        assertEquals(AiVendorBrand.CLAUDE, detectAiVendorBrand("claude-3-7-sonnet", "https://relay.custom.dev/v1"))
        assertEquals(AiVendorBrand.QWEN, detectAiVendorBrand("qwen3-max", "https://dashscope.aliyuncs.com/compatible-mode/v1"))
        assertEquals(AiVendorBrand.VOLCENGINE, detectAiVendorBrand("doubao-seed-1-6", "https://ark.cn-beijing.volces.com/api/v3"))
        assertEquals(AiVendorBrand.MOONSHOT, detectAiVendorBrand("kimi-k2", "https://api.moonshot.cn/v1"))
        assertEquals(AiVendorBrand.GENERIC, detectAiVendorBrand("unknown-local-llm", "http://127.0.0.1:11434/v1"))
    }

    @Test
    fun downloadsManagerAndMultiModelAiProfileStateWorkCleanly() {
        val vm = MainViewModel(repository = null)
        assertFalse(vm.uiState.value.showDownloadsManager)
        vm.openDownloadsManager()
        assertTrue(vm.uiState.value.showDownloadsManager)
        vm.closeDownloadsManager()
        assertFalse(vm.uiState.value.showDownloadsManager)

        val multiProfile = AiProfile(
            id = "ai_ds",
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-flash",
            models = listOf("deepseek-flash", "deepseek-v4-pro"),
            modelDisplayNames = mapOf("deepseek-v4-pro" to "DeepSeek V4 Pro"),
            hasApiKey = true,
        )
        assertEquals(listOf("deepseek-flash", "deepseek-v4-pro"), multiProfile.configuredModels)
        assertEquals("deepseek-flash", multiProfile.effectiveModel)
        assertEquals("DeepSeek Flash", multiProfile.activeModelDisplayName)
        assertEquals("DeepSeek V4 Pro", multiProfile.displayNameForModel("deepseek-v4-pro"))
        assertEquals(AiReasoningEffort.AUTO, multiProfile.reasoningEffort)
    }

    @Test
    fun allFiveVisualStylesHotSwitchCleanlyInViewModel() {
        val vm = MainViewModel(repository = null)
        assertEquals(AppVisualStyle.MATERIAL_3_EXPRESSIVE, vm.uiState.value.themePreferences.style)

        for (style in AppVisualStyle.entries) {
            vm.selectVisualStyle(style)
            assertEquals(style, vm.uiState.value.themePreferences.style)
        }
    }

    @Test
    fun adaptiveLayoutBreakpointsResolveSinglePaneAndDualPaneCleanly() {
        // Portrait phone
        assertEquals(ClassroomLayoutMode.PORTRAIT_SINGLE_PANE, resolveClassroomLayoutMode(widthDp = 412, heightDp = 915))
        assertFalse(shouldUseSideNavRail(widthDp = 412, heightDp = 915))

        // Landscape phone
        assertEquals(ClassroomLayoutMode.WIDE_DUAL_PANE, resolveClassroomLayoutMode(widthDp = 844, heightDp = 390))
        assertTrue(shouldUseSideNavRail(widthDp = 844, heightDp = 390))

        // Compact landscape phone (640 x 360)
        assertEquals(ClassroomLayoutMode.WIDE_DUAL_PANE, resolveClassroomLayoutMode(widthDp = 640, heightDp = 360))
        assertTrue(shouldUseSideNavRail(widthDp = 640, heightDp = 360))

        // Portrait tablet / unfolded foldable (>= 720dp wide)
        assertEquals(ClassroomLayoutMode.WIDE_DUAL_PANE, resolveClassroomLayoutMode(widthDp = 800, heightDp = 1280))
        assertTrue(shouldUseSideNavRail(widthDp = 800, heightDp = 1280))
    }

    @Test
    fun nativeLatexAstAndInlineMathParseLimitsFractionsAndMarkdownCleanly() {
        // Inline \lim_{t \to 0} \frac{\sin t}{t} = 1 must never leave raw "\lim_" backslashes
        val inline = prettifyInlineMath("\\lim_{t \\to 0} \\frac{\\sin t}{t} = 1")
        assertFalse("Must not contain raw backslash: $inline", inline.contains("\\"))
        assertTrue("Must format lim cleanly: $inline", inline.startsWith("lim(t → 0)"))
        assertTrue("Must render sin t / t cleanly: $inline", inline.contains("sin t"))

        // Display math AST: \lim_{x \to 0} \frac{\sin 3x}{x} = 3
        val ast = parseLatexAst("\\lim_{x \\to 0} \\frac{\\sin 3x}{x} = 3")
        assertTrue("Expected Row root AST, got $ast", ast is MathNode.Row)
        val items = (ast as MathNode.Row).items
        assertTrue("Expected stacked UnderOver limit operator", items.any { it is MathNode.UnderOver })
        assertTrue("Expected structured Fraction node", items.any { it is MathNode.Fraction })

        // Multiple display math blocks & quote inside Markdown
        val md = "> 提示：第一重要极限\n\$\$a = 1\$\$\n推导如下：\n\\[b = \\frac{1}{2}\\]"
        val blocks = parseRichMarkdownBlocks(md)
        assertTrue(blocks.any { it is RichBlock.Quote })
        assertEquals(2, blocks.count { it is RichBlock.Math })
    }

    @Test
    fun thinkingAutoCollapsesOnceOnFirstAnswerContentAndManualToggleRemainsIndependent() {
        // Blank or whitespace-only chunks must not collapse live thinking prematurely
        assertFalse(shouldAutoCollapseThinking(alreadyAutoCollapsed = false, streamedContent = ""))
        assertFalse(shouldAutoCollapseThinking(alreadyAutoCollapsed = false, streamedContent = "   \n\t "))

        // First visible answer token triggers one-shot auto-collapse
        assertTrue(shouldAutoCollapseThinking(alreadyAutoCollapsed = false, streamedContent = "解"))

        // Once auto-collapsed, later chunks must never fight the user if they manually re-expand thinking
        assertFalse(shouldAutoCollapseThinking(alreadyAutoCollapsed = true, streamedContent = "解题步骤如下"))

        // ViewModel manual expand/collapse toggle works cleanly
        val vm = MainViewModel(repository = null)
        assertFalse("msg_1" in vm.uiState.value.expandedThinkingIds)
        vm.toggleThinkingExpanded("msg_1")
        assertTrue("msg_1" in vm.uiState.value.expandedThinkingIds)
        vm.toggleThinkingExpanded("msg_1")
        assertFalse("msg_1" in vm.uiState.value.expandedThinkingIds)

        // Unified AI Companion prompt replaces legacy SOLVE / CHAT mode switcher text
        assertEquals("今天想学习什么？", aiModePromptText(AiWorkspaceMode.SOLVE))
        assertEquals("今天想学习什么？", aiModePromptText(AiWorkspaceMode.CHAT))
    }

    @Test
    fun streamingMarkdownLatexAndMermaidNeverFreezeAndRenderCleanly() {
        val sampleResponse = """
            #
            ##
            ###
            ##### 深层标题
            #无空格行

            ```mermaid
            flowchart LR
                A["I = ∫ x² ln(1+x) dx"] --> B["分部积分<br/>u = ln(1+x), dv = x²dx"]
                B --> C["边界项: (x³/3)ln(1+x) |₀¹"]
                B --> D["剩余积分: (1/3)∫ x³/(1+x) dx"]
                D --> E["多项式除法<br/>假分式 → 多项式 + 真分式"]
                E --> F["逐项积分"]
                C --> G["合并得结果"]
                F --> G
            ```

            ## 二、标准解法（分部积分 + 多项式除法）

            ### 第 1 步：分部积分

            取
            $$
            u = \ln(1+x), \quad dv = x^2 dx \Longrightarrow du = \frac{1}{1+x}dx, \quad v = \frac{x^3}{3}
            $$

            由 $\int_a^b u\,dv = [uv]_a^b - \int_a^b v\,du$：
            $$
            \displaystyle \left[ \frac{x^3}{3} \ln(1+x) \right]_0^1 - \frac{1}{3} \int_0^1 \frac{x^3}{1+x} dx = \boxed{\frac{2}{3}\ln 2 - \frac{1}{9}}
            $$
        """.trimIndent()

        // Stress-test EVERY SINGLE character prefix (simulating token-by-token SSE streaming):
        // previously hanging on `#`, `##`, `###`, `#####`, `#无空格行`, or unclosed math/mermaid!
        for (len in 1..sampleResponse.length) {
            val prefix = sampleResponse.substring(0, len)
            val blocks = parseRichMarkdownBlocks(prefix)
            blocks.forEach { block ->
                when (block) {
                    is RichBlock.Math -> parseLatexAst(block.latex)
                    is RichBlock.Mermaid -> parseMermaidGraph(block.source)
                    is RichBlock.Paragraph -> prettifyInlineMath(block.text)
                    else -> Unit
                }
            }
        }

        // Verify Mermaid topological layout & multi-line <br/> label parsing
        val finalBlocks = parseRichMarkdownBlocks(sampleResponse)
        val mermaid = finalBlocks.filterIsInstance<RichBlock.Mermaid>().single()
        assertTrue(mermaid.isClosed)
        val graph = parseMermaidGraph(mermaid.source)
        assertTrue(graph.isHorizontal)
        assertEquals(7, graph.nodes.size)
        assertEquals(7, graph.edges.size)
        val nodeB = graph.nodes.first { it.id == "B" }
        assertTrue("Expected <br/> converted to newline: ${nodeB.label}", nodeB.label.contains("\n"))
        assertFalse("Must not leak raw <br/> tag", nodeB.label.contains("<br"))

        // Verify \Longrightarrow and \displaystyle + \boxed AST nodes
        val mathBlocks = finalBlocks.filterIsInstance<RichBlock.Math>()
        assertEquals(2, mathBlocks.size)
        val ast1 = parseLatexAst(mathBlocks[0].latex)
        assertTrue("Expected Longrightarrow converted to ⟹, got $ast1", ast1.toString().contains("⟹"))
        assertFalse("Must never leak raw Longrightarrow", ast1.toString().contains("Longrightarrow"))

        val ast2 = parseLatexAst(mathBlocks[1].latex)
        assertTrue("Expected Delimited node after \\displaystyle, got $ast2", ast2.toString().contains("Delimited("))
        assertTrue("Expected Boxed node, got $ast2", ast2.toString().contains("Boxed("))

        // Verify inline \int_a^b renders clean Unicode limits (no raw _a^b)
        val inlineInt = prettifyInlineMath("\\int_a^b u\\,dv = [uv]_a^b - \\int_a^b v\\,du")
        assertTrue("Expected ∫ₐᵇ in $inlineInt", inlineInt.contains("∫ₐᵇ"))
        assertFalse("Must not leak raw _a in $inlineInt", inlineInt.contains("_a"))
        assertFalse("Must not leak raw ^b in $inlineInt", inlineInt.contains("^b"))
    }

    @Test
    fun empiricalRuleQuoteNestedBracesBoldMathMermaidRolesAndModelHistoryWorkCleanly() {
        // 1. Nested braces inside \frac and \sqrt must NEVER break into raw \frac...
        val nestedFrac = prettifyInlineMath("\\frac{x^{n+1}}{n+1}")
        assertFalse("Must not leak raw \\frac: $nestedFrac", nestedFrac.contains("frac") || nestedFrac.contains("\\"))
        assertTrue("Expected superscript n+1 and denominator (n+1): $nestedFrac", nestedFrac.contains("ⁿ⁺¹") && nestedFrac.contains("/(n+1)"))

        val nestedSqrt = prettifyInlineMath("\\sqrt{x^{2}+1}")
        assertFalse("Must not leak raw \\sqrt: $nestedSqrt", nestedSqrt.contains("sqrt") || nestedSqrt.contains("\\"))
        assertTrue("Expected √(x²+1): $nestedSqrt", nestedSqrt.contains("√(x²+1)"))

        // 2. Bold wrapping inline $math$ must NEVER leak literal $ or **
        val richBold = buildInlineRichString(
            text = "**经验规律：遇到 \$\\frac{x^{n+1}}{n+1}\$ 与 \$\\int_0^\\infty e^{-x}\\,dx\$ 时优先设 \$u = \\ln(1+x)\$**",
            inkColor = Color.Black,
            accentColor = Color.Blue,
            successColor = Color.Green,
            errorColor = Color.Red,
        )
        assertFalse("Must not leak raw $: ${richBold.text}", richBold.text.contains("$"))
        assertFalse("Must not leak raw **: ${richBold.text}", richBold.text.contains("**"))
        assertFalse("Must not leak raw \\frac: ${richBold.text}", richBold.text.contains("\\frac"))
        assertTrue("Should contain integral symbol: ${richBold.text}", richBold.text.contains("∫"))

        // 3. Recursive Quote card ("经验规律") parses inner headings, lists, and display math blocks
        val empiricalQuote = listOf(
            "> **经验规律（分部积分优先级）**：",
            "> - 优先选 \$\\ln x\$、\$\\arctan x\$ 作为 \$u\$",
            "> \$\$",
            "> \\int_0^1 x^n \\ln x \\, dx = -\\frac{1}{(n+1)^2}",
            "> \$\$",
        ).joinToString("\n")
        val blocks = parseRichMarkdownBlocks(empiricalQuote)
        assertEquals(1, blocks.size)
        val quote = blocks.single() as RichBlock.Quote
        assertTrue("Quote should recursively contain BulletList", quote.blocks.any { it is RichBlock.BulletList })
        assertTrue("Quote should recursively contain Display Math", quote.blocks.any { it is RichBlock.Math })

        // 4. Extended LaTeX commands (\overset, \xrightarrow, \boldsymbol, \leqslant)
        val extAst = parseLatexAst("\\boldsymbol{\\alpha} \\leqslant \\beta \\xrightarrow{\\text{分部积分}} \\overset{?}{=} 1")
        assertTrue("Expected α in AST: $extAst", extAst.toString().contains("α"))
        assertTrue("Expected ≤ in AST: $extAst", extAst.toString().contains("≤"))
        assertTrue("Expected UnderOver in AST: $extAst", extAst.toString().contains("UnderOver("))

        // 5. Mermaid semantic roles & edge labels
        val mermaid = """
            flowchart LR
                A["开始"] -->|条件| B["步骤"]
                B --> C["结论"]
        """.trimIndent()
        val g = parseMermaidGraph(mermaid)
        assertEquals(MermaidNodeRole.START, g.roles["A"])
        assertEquals(MermaidNodeRole.STEP, g.roles["B"])
        assertEquals(MermaidNodeRole.RESULT, g.roles["C"])
        assertEquals("条件", g.edges.first().label)

        // 6. Historical session & message preserve their recorded model independently of active profile switches
        val historicalSession = AiChatSession(
            id = "sess_qwen",
            title = "分部积分求解",
            createdAtMs = 1L,
            updatedAtMs = 2L,
            modelDisplayName = "Qwen4-Max",
            modelId = "qwen-max",
            providerId = "dashscope",
        )
        val historicalReply = AiChatMessage(
            id = "a_1",
            sessionId = "sess_qwen",
            isUser = false,
            content = "解答如下",
            modelDisplayName = "Qwen4-Max",
            modelId = "qwen-max",
            providerId = "dashscope",
        )
        assertEquals("Qwen4-Max", historicalSession.modelDisplayName)
        assertEquals("Qwen4-Max", historicalReply.modelDisplayName)
        assertEquals("qwen-max", historicalReply.modelId)
    }

    @Test
    fun dualCoordinateSlideLabelEliminatesContradictoryFractions() {
        val fullSlides = (1..48).map { p ->
            SlideItem(id = "f_$p", pageIndex = p, title = "Page $p", subtitle = "", hasProblem = (p == 14 || p == 28))
        }
        val p14 = fullSlides[13]
        assertEquals(
            "原课件 P14 · 14/48",
            formatSlideCoordinateLabel(p14, fullSlides, fullSlides, onlyProblemSlides = false),
        )
        val problemOnly = fullSlides.filter { it.hasProblem }
        assertEquals(
            "题目页 1/2 · 原课件 P14",
            formatSlideCoordinateLabel(p14, problemOnly, fullSlides, onlyProblemSlides = true),
        )

        // Non-continuous preview slice (pages 11..16 -> size 6, must NEVER show "第 11 / 6 页")
        val slice = (11..16).map { p ->
            SlideItem(id = "s_$p", pageIndex = p, title = "Slice $p", subtitle = "")
        }
        assertEquals(
            "原课件 P11 · 预览 1/6",
            formatSlideCoordinateLabel(slice.first(), slice, slice, onlyProblemSlides = false),
        )
    }

    @Test
    fun handleNotificationOpenClassroomClearsDownloadsAndLoginOverlays() {
        val vm = MainViewModel(repository = null)
        vm.openDownloadsManager()
        assertTrue(vm.uiState.value.showDownloadsManager)

        vm.handleNotificationOpenClassroom(sessionId = null)
        assertFalse(vm.uiState.value.showDownloadsManager)
        assertFalse(vm.uiState.value.showLoginOverlay)
        assertFalse(vm.uiState.value.showSettings)
        assertEquals(MainDestination.CLASSROOM, vm.uiState.value.selectedDestination)
    }

    @Test
    fun askAiFromReaderPreservesOriginAnchorDraftAndReturnsToOriginalSlide() {
        val vm = MainViewModel(repository = null)
        val deck = vm.uiState.value.decks.first()
        vm.openDeckReader(deck)
        vm.selectReaderSlide(3)

        vm.askAiAboutDeckSlide(deck, pageIndex = 3)
        val aiState = vm.uiState.value
        assertEquals(MainDestination.AI, aiState.selectedDestination)
        assertNull("Reader closes while user asks AI", aiState.openedReaderDeck)
        assertEquals(AiOriginKind.READER, aiState.aiContextAnchor?.kind)
        assertEquals(3, aiState.aiContextAnchor?.slidePageIndex)

        // Draft persists per session even before sending
        val sid = aiState.activeAiSessionId
        vm.updateAiDraft(sid, "请推导本页第 2 个不等式")
        assertEquals("请推导本页第 2 个不等式", vm.uiState.value.aiDraftBySession[sid])

        // Returning via origin breadcrumb restores exact deck & slide coordinate
        vm.returnToAiContextAnchor()
        assertEquals(deck.id, vm.uiState.value.openedReaderDeck?.id)
        assertEquals(3, vm.uiState.value.readerCurrentPageIndex)
    }

    @Test
    fun readerResumesOnlyForMatchingOwnerAndRevision() {
        val vm = MainViewModel(repository = null)
        val deck = vm.uiState.value.decks.first()
        vm.openDeckReader(deck)
        val slides = vm.uiState.value.readerSlides
        val start = slides.first().pageIndex
        val target = slides.last().pageIndex
        assertTrue(target != start)
        vm.selectReaderSlide(target)
        val saved = requireNotNull(vm.uiState.value.readingPosition)
        vm.closeDeckReader()
        vm.openDeckReader(deck)
        assertEquals(target, vm.uiState.value.readerCurrentPageIndex)
        assertEquals(start, saved.restore("account:another", deck, slides))
        assertEquals(start, saved.restore("demo", deck.copy(createdAtMs = deck.createdAtMs + 1), slides))
        assertEquals(start, saved.restore("demo", deck, slides.dropLast(1)))
        vm.openDeckReader(deck, requestedPage = start)
        assertEquals(start, vm.uiState.value.readerCurrentPageIndex)
    }

    @Test
    fun nfkcCoursewareSearchMatchesFullWidthAndHalfWidthDigits() {
        assertEquals("04", normalizeCoursewareSearchText("０４"))
        assertEquals("微积分 (a)", normalizeCoursewareSearchText("微积分 （Ａ）"))

        val calcCourse = Course(
            id = "c1",
            name = "微积分 (A)",
            teacher = "陈教授",
            deckCount = 4,
            accentHex = 0xFF005EC4,
            statusBadge = "上课中",
        )
        val ch04Deck = CoursewareDeck(
            id = "d4",
            courseId = "c1",
            courseName = "微积分 (A)",
            title = "04 第 4 章 极限、导数与定积分",
            pageCount = 48,
            problemCount = 6,
            source = DeckSource.LIVE_CACHE,
            badge = "课堂实录",
        )

        assertTrue(matchesCourseSearch(calcCourse, normalizeCoursewareSearchText("（Ａ）")))
        assertTrue(matchesDeckSearch(ch04Deck, normalizeCoursewareSearchText("04")))
        assertTrue(matchesDeckSearch(ch04Deck, normalizeCoursewareSearchText("０４")))
        assertTrue(matchesDeckSearch(ch04Deck, normalizeCoursewareSearchText("第４章")))
        assertEquals(4, extractDeckChapterNumber(ch04Deck.title))
    }

    @Test
    fun stemFormulaSplitterAndAcademicGlyphWorkSafely() {
        val split = splitStemAndStructuredFormula("计算极限 lim(x→0) (sin 3x) / x 的值为？")
        assertTrue(split.stem.contains("计算极限"))
        assertEquals("\\lim_{x \\to 0} \\frac{\\sin(3x)}{x}", split.latex)

        val plain = splitStemAndStructuredFormula("已知 3 阶方阵 A 的全部特征值为 1、2、-3，则该矩阵的行列式 det(A) 等于？")
        assertNull(plain.latex)
        assertTrue(plain.stem.contains("行列式"))

        assertEquals("∫", resolveCourseAcademicGlyph("微积分 (A)", "陈教授"))
        assertEquals("A⁻¹", resolveCourseAcademicGlyph("线性代数 (A)", "张教授"))
        assertEquals("λ", resolveCourseAcademicGlyph("大学物理 (A)", "李教授"))
        assertEquals("σ", resolveCourseAcademicGlyph("概率论与数理统计", "赵教授"))
    }
}
