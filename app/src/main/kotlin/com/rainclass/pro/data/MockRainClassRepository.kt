package com.rainclass.pro.data

import com.rainclass.pro.core.model.AiChatMessage
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.ExtensionSlotDescriptor
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.PdfExportTask
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind

/**
 * Offline realistic Mock data provider for M1 UI development and preview without
 * needing an active live Rain Classroom lecture. Will be replaced by
 * ChangjiangRepository (OkHttp + WebSocket + Room) in M2/M3.
 */
object MockRainClassRepository {

    fun courses(): List<Course> = listOf(
        Course(
            id = "cls_calc_2026",
            name = "微积分 (A)",
            teacher = "陈教授",
            deckCount = 12,
            accentHex = 0xFF2555D4,
            statusBadge = "上课中 · 有题",
            isLiveNow = true,
            skuId = "sku_1001",
            latestNote = "正在讲授：第 4 章 极限、导数与定积分 · P14",
        ),
        Course(
            id = "cls_cn_2026",
            name = "线性代数 (A)",
            teacher = "张教授",
            deckCount = 9,
            accentHex = 0xFF0D9488,
            statusBadge = "上课中",
            isLiveNow = true,
            skuId = "sku_1002",
            latestNote = "正在讲授：第 4 章 特征值与相似矩阵 · P08",
        ),
        Course(
            id = "cls_la_2026",
            name = "大学物理 (A)",
            teacher = "李教授",
            deckCount = 16,
            accentHex = 0xFF6D4AFF,
            statusBadge = "新作业",
            skuId = "sku_1003",
            latestNote = "课后作业：电磁感应与麦克斯韦方程组（本周日截止）",
        ),
        Course(
            id = "cls_os_2026",
            name = "概率论与数理统计",
            teacher = "赵教授",
            deckCount = 8,
            accentHex = 0xFFD97706,
            statusBadge = "有公告",
            skuId = "sku_1004",
            latestNote = "公告：下周三习题课调整至正心 312 教室",
        ),
    )

    fun feedItems(): List<FeedItem> = listOf(
        FeedItem(
            id = "feed_1",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "随堂测验已发布 · 第 14 页单选题",
            subtitle = "点击直达实时课堂作答或一键 AI 解析",
            timeAgo = "刚刚",
            isUrgent = true,
            kind = FeedKind.LIVE_QUIZ,
        ),
        FeedItem(
            id = "feed_2",
            courseId = "cls_cn_2026",
            courseName = "线性代数 (A)",
            title = "已开启实时授课 · 特征值与相似对角化",
            subtitle = "第 8 / 36 页 · 点击直接切入该课堂",
            timeAgo = "5 分钟前",
            isUrgent = false,
            kind = FeedKind.LIVE_START,
        ),
        FeedItem(
            id = "feed_3",
            courseId = "cls_os_2026",
            courseName = "概率论与数理统计",
            title = "课程公告：下周三习题课地点调整",
            subtitle = "由诚意楼 204 调整至正心 312，请携带习题册",
            timeAgo = "28 分钟前",
            kind = FeedKind.ANNOUNCEMENT,
        ),
        FeedItem(
            id = "feed_4",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "第 3 章 微分中值定理与洛必达法则.pptx 已归档",
            subtitle = "班级上传课件 · 56 页 · 已完成内容级去重",
            timeAgo = "1 小时前",
            kind = FeedKind.COURSEWARE,
        ),
        FeedItem(
            id = "feed_5",
            courseId = "cls_la_2026",
            courseName = "大学物理 (A)",
            title = "期中模拟试卷：静电场与恒定磁场（8 题）",
            subtitle = "老师发布了课堂试卷 · 本周日 23:59 截止",
            timeAgo = "2 小时前",
            kind = FeedKind.PAPER,
        ),
        FeedItem(
            id = "feed_6",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "期中随堂测验通知（闭卷 · 90 分钟）",
            subtitle = "下周五 14:00 正式开启，请提前确认网络与学号绑定",
            timeAgo = "昨天",
            isUrgent = true,
            kind = FeedKind.EXAM,
        ),
    )

    fun liveSessions(nowMs: Long = System.currentTimeMillis()): List<LiveClassSession> = listOf(
        LiveClassSession(
            sessionId = "sess_calc_live",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            teacher = "陈教授",
            accentHex = 0xFF2555D4,
            slides = liveSlides(),
            totalSlideCount = 48,
            teacherSlidePage = 14,
            currentSlidePage = 14,
            followTeacher = true,
            hasActiveProblem = true,
            activeProblem = activeProblem(nowMs),
            remainingSeconds = 90,
            selectedOption = "C",
        ),
        LiveClassSession(
            sessionId = "sess_cn_live",
            courseId = "cls_cn_2026",
            courseName = "线性代数 (A)",
            teacher = "张教授",
            accentHex = 0xFF0D9488,
            slides = networkLiveSlides(),
            totalSlideCount = 36,
            teacherSlidePage = 8,
            currentSlidePage = 8,
            followTeacher = true,
            hasActiveProblem = false,
            activeProblem = networkProblem(nowMs),
            remainingSeconds = 0,
            selectedOption = "B",
        ),
    )

    fun networkLiveSlides(): List<SlideItem> = listOf(
        SlideItem(
            id = "la_slide_5",
            pageIndex = 5,
            title = "4.1 特征值与特征向量定义",
            subtitle = "Ax = λx 与特征多项式 det(λI - A) = 0",
            bulletPoints = listOf(
                "非零向量 x 满足 Ax = λx",
                "所有特征值之和等于矩阵的迹 tr(A)",
            ),
            accentHex = 0xFF0D9488,
            visualKind = SlideVisualKind.CONCEPT_FLOW,
        ),
        SlideItem(
            id = "la_slide_6",
            pageIndex = 6,
            title = "4.2 相似矩阵的性质",
            subtitle = "B = P⁻¹AP 保持行列式、迹与特征值不变",
            bulletPoints = listOf(
                "相似矩阵具有相同的特征多项式",
                "矩阵可对角化的充要条件是有 n 个线性无关特征向量",
            ),
            accentHex = 0xFF0284C7,
            visualKind = SlideVisualKind.SUMMARY_BARS,
        ),
        SlideItem(
            id = "la_slide_7",
            pageIndex = 7,
            title = "随堂测验 · 矩阵特征值性质",
            subtitle = "单选 · 2 分（特征值乘积与行列式关系）",
            bulletPoints = listOf(
                "三阶方阵特征值为 1, 2, -3，其行列式 det(A) 为？",
            ),
            accentHex = 0xFFD97706,
            visualKind = SlideVisualKind.GRAPH_QUIZ,
            hasProblem = true,
            problemId = "prob_la_07",
        ),
        SlideItem(
            id = "la_slide_8",
            pageIndex = 8,
            title = "4.3 实对称矩阵正交对角化",
            subtitle = "不同特征值对应的特征向量必正交",
            bulletPoints = listOf(
                "实对称矩阵的特征值必为实数",
                "总存在正交矩阵 Q 使得 QᵀAQ = Λ",
            ),
            accentHex = 0xFF6D4AFF,
            visualKind = SlideVisualKind.CODE_PSEUDO,
        ),
        SlideItem(
            id = "la_slide_9",
            pageIndex = 9,
            title = "4.4 二次型与正定矩阵判别",
            subtitle = "顺序主子式全大于零 ⇔ 特征值全正",
            bulletPoints = listOf(
                "配方法与正交变换化标准形",
                "惯性定理：正负惯性指数唯一确定",
            ),
            accentHex = 0xFF2555D4,
            visualKind = SlideVisualKind.COMPLEXITY_TABLE,
        ),
    )

    fun networkProblem(nowMs: Long = System.currentTimeMillis()): ClassroomProblem = ClassroomProblem(
        problemId = "prob_la_07",
        slideIndex = 7,
        type = QuestionType.SINGLE,
        score = 2.0,
        body = "已知 3 阶方阵 A 的全部特征值为 1、2、-3，则该矩阵的行列式 det(A) 等于？",
        options = listOf(
            ProblemOption("A", "0"),
            ProblemOption("B", "-6"),
            ProblemOption("C", "6"),
            ProblemOption("D", "-1"),
        ),
        unlockedAtMs = nowMs,
        limitSeconds = 60,
        aiSuggestedAnswer = listOf("B"),
        aiConfidence = 0.99f,
        aiShortReason = "方阵的行列式等于其全部特征值的乘积：det(A) = 1 × 2 × (-3) = -6。",
    )

    fun liveSlides(): List<SlideItem> = listOf(
        SlideItem(
            id = "slide_11",
            pageIndex = 11,
            title = "4.1 重要极限与等价无穷小",
            subtitle = "lim(x→0) sin(x)/x = 1 与常见等价替换",
            bulletPoints = listOf(
                "x→0 时：sin x ~ x，ln(1+x) ~ x，e^x - 1 ~ x",
                "乘除因子可直接替换，加减项需结合泰勒展开",
            ),
            accentHex = 0xFF0D9488,
            visualKind = SlideVisualKind.CONCEPT_FLOW,
        ),
        SlideItem(
            id = "slide_12",
            pageIndex = 12,
            title = "4.2 洛必达法则与泰勒公式",
            subtitle = "0/0 与 ∞/∞ 未定式求极限标准流程",
            bulletPoints = listOf(
                "满足可导且分子分母同趋 0 或 ∞ 时上下求导",
                "e^x = 1 + x + x²/2! + o(x²)",
            ),
            accentHex = 0xFF6D4AFF,
            visualKind = SlideVisualKind.CODE_PSEUDO,
        ),
        SlideItem(
            id = "slide_13",
            pageIndex = 13,
            title = "4.3 微分中值定理体系对比",
            subtitle = "罗尔定理 → 拉格朗日中值定理 → 柯西中值定理",
            bulletPoints = listOf(
                "闭区间连续、开区间可导是共同前提",
                "罗尔定理额外要求端点值相等 f(a) = f(b)",
            ),
            accentHex = 0xFF2555D4,
            visualKind = SlideVisualKind.COMPLEXITY_TABLE,
        ),
        SlideItem(
            id = "slide_14",
            pageIndex = 14,
            title = "随堂测验 · 重要极限计算",
            subtitle = "单选 · 2 分（lim(x→0) sin(3x)/x）",
            bulletPoints = listOf(
                "计算极限 lim(x→0) (sin 3x) / x 的值为？",
            ),
            accentHex = 0xFFD97706,
            visualKind = SlideVisualKind.GRAPH_QUIZ,
            hasProblem = true,
            problemId = "prob_calc_1014",
        ),
        SlideItem(
            id = "slide_15",
            pageIndex = 15,
            title = "4.4 导数运算与牛顿-莱布尼茨公式",
            subtitle = "复合函数链式求导与定积分基本定理",
            bulletPoints = listOf(
                "链式法则：(f(g(x)))' = f'(g(x)) · g'(x)",
                "∫(a→b) f(x)dx = F(b) - F(a)，其中 F'(x) = f(x)",
            ),
            accentHex = 0xFFDC2626,
            visualKind = SlideVisualKind.NEGATIVE_CYCLE,
        ),
        SlideItem(
            id = "slide_16",
            pageIndex = 16,
            title = "4.5 常用积分方法总结",
            subtitle = "第一/二类换元积分与分部积分法",
            bulletPoints = listOf(
                "分部积分：∫u dv = uv - ∫v du（反对幂指三）",
                "对称区间奇偶性：奇函数积分为 0，偶函数为 2 倍",
            ),
            accentHex = 0xFF0284C7,
            visualKind = SlideVisualKind.SUMMARY_BARS,
        ),
    )

    fun activeProblem(nowMs: Long = System.currentTimeMillis()): ClassroomProblem = ClassroomProblem(
        problemId = "prob_calc_1014",
        slideIndex = 14,
        type = QuestionType.SINGLE,
        score = 2.0,
        body = "计算极限 lim(x→0) (sin 3x) / x 的值为？",
        options = listOf(
            ProblemOption("A", "0"),
            ProblemOption("B", "1"),
            ProblemOption("C", "3"),
            ProblemOption("D", "1/3"),
        ),
        unlockedAtMs = nowMs,
        limitSeconds = 90,
        aiSuggestedAnswer = listOf("C"),
        aiConfidence = 0.99f,
        aiShortReason = "当 x→0 时 sin(3x) ~ 3x，故 (sin 3x)/x = 3·(sin 3x)/(3x) → 3。",
    )

    fun allDemoProblems(nowMs: Long = System.currentTimeMillis()): List<ClassroomProblem> = listOf(
        activeProblem(nowMs),
        ClassroomProblem(
            problemId = "prob_demo_multi",
            slideIndex = 14,
            type = QuestionType.MULTIPLE,
            score = 3.0,
            body = "【多选演练】以下哪些函数在闭区间 [-1, 1] 上满足罗尔中值定理的全部条件？",
            options = listOf(
                ProblemOption("A", "f(x) = x²"),
                ProblemOption("B", "f(x) = |x|"),
                ProblemOption("C", "f(x) = cos(πx)"),
                ProblemOption("D", "f(x) = x³ - x"),
            ),
            unlockedAtMs = nowMs,
            limitSeconds = 90,
            aiSuggestedAnswer = listOf("A", "C", "D"),
            aiConfidence = 0.99f,
            aiShortReason = "A、C、D 均在 [-1,1] 连续、(-1,1) 可导且 f(-1)=f(1)；B 中 f(x)=|x| 在 x=0 处不可导。",
        ),
        ClassroomProblem(
            problemId = "prob_demo_judge",
            slideIndex = 14,
            type = QuestionType.JUDGE,
            score = 1.0,
            body = "【判断演练】若函数 f(x) 在点 x₀ 处可导，则 f(x) 在点 x₀ 处必定连续。",
            options = listOf(
                ProblemOption("true", "正确"),
                ProblemOption("false", "错误"),
            ),
            unlockedAtMs = nowMs,
            limitSeconds = 45,
            aiSuggestedAnswer = listOf("true"),
            aiConfidence = 0.99f,
            aiShortReason = "微积分基本定理：函数在某点可导必连续，但连续不一定可导（如 |x| 在 0 点）。",
        ),
        ClassroomProblem(
            problemId = "prob_demo_fill",
            slideIndex = 14,
            type = QuestionType.FILL,
            score = 2.0,
            body = "【填空演练】函数 f(x) = e^(2x) 的导数 f'(x) = [填空1]；定积分 ∫(0→1) 3x² dx 的值为 [填空2]。",
            options = emptyList(),
            unlockedAtMs = nowMs,
            limitSeconds = 120,
            blankCount = 2,
            aiSuggestedAnswer = listOf("2e^(2x)", "1"),
            aiConfidence = 0.99f,
            aiShortReason = "链式求导得 (e^(2x))' = 2e^(2x)；定积分 [x³]₀¹ = 1³ - 0³ = 1。",
        ),
        ClassroomProblem(
            problemId = "prob_demo_subj",
            slideIndex = 14,
            type = QuestionType.SUBJECTIVE,
            score = 5.0,
            body = "【主观题演练】请用 1~2 句话简述牛顿-莱布尼茨公式（微积分基本定理）的核心意义。",
            options = emptyList(),
            unlockedAtMs = nowMs,
            limitSeconds = 180,
            aiSuggestedAnswer = listOf("揭示了定积分与原函数之间的内在联系，将连续函数在闭区间 [a, b] 上的定积分转化为原函数在端点处的增量 F(b) - F(a)。"),
            aiConfidence = 0.98f,
            aiShortReason = "核心点：打通微分（原函数）与定积分，把复杂黎曼和转化为端点差值。",
        ),
        ClassroomProblem(
            problemId = "prob_demo_vote",
            slideIndex = 14,
            type = QuestionType.VOTE,
            score = 0.0,
            body = "【投票演练】下节微积分习题课大家希望优先精讲哪部分专题？",
            options = listOf(
                ProblemOption("A", "洛必达法则与泰勒展开求极限"),
                ProblemOption("B", "换元法与分部积分技巧"),
                ProblemOption("C", "中值定理辅助函数构造"),
                ProblemOption("D", "常微分方程求解综合"),
            ),
            unlockedAtMs = nowMs,
            limitSeconds = 60,
            isAnonymous = true,
        ),
    )

    fun decks(): List<CoursewareDeck> = listOf(
        // 微积分 (A)
        CoursewareDeck(
            id = "deck_calc_04",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "04 第 4 章 极限、导数与定积分",
            pageCount = 48,
            problemCount = 6,
            source = DeckSource.LIVE_CACHE,
            badge = "课堂实录",
            dateLabel = "12-07 08:00",
        ),
        CoursewareDeck(
            id = "deck_calc_03",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "03 第 3 章 微分中值定理与洛必达法则",
            pageCount = 56,
            problemCount = 4,
            source = DeckSource.CLASS_CARD,
            badge = "已下载 PDF",
            isExportedPdf = true,
            dedupSavedPages = 4,
            dateLabel = "12-04 08:00",
        ),
        CoursewareDeck(
            id = "deck_calc_02",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "02 第 2 章 导数与微分运算法则",
            pageCount = 62,
            problemCount = 3,
            source = DeckSource.HISTORY_ARCHIVE,
            badge = "历史课堂",
            dedupSavedPages = 5,
            dateLabel = "11-30 08:00",
        ),
        CoursewareDeck(
            id = "deck_calc_01",
            courseId = "cls_calc_2026",
            courseName = "微积分 (A)",
            title = "01 第 1 章 函数、极限与连续性",
            pageCount = 50,
            problemCount = 2,
            source = DeckSource.HISTORY_ARCHIVE,
            badge = "已下载 PDF",
            isExportedPdf = true,
            dedupSavedPages = 3,
            dateLabel = "11-26 08:00",
        ),
        // 线性代数 (A)
        CoursewareDeck(
            id = "deck_cn_03",
            courseId = "cls_cn_2026",
            courseName = "线性代数 (A)",
            title = "04 特征值、特征向量与相似对角化",
            pageCount = 44,
            problemCount = 3,
            source = DeckSource.CLASS_CARD,
            badge = "班级上传",
            dateLabel = "12-06 14:00",
        ),
        CoursewareDeck(
            id = "deck_cn_02",
            courseId = "cls_cn_2026",
            courseName = "线性代数 (A)",
            title = "03 向量空间与线性相关性",
            pageCount = 52,
            problemCount = 4,
            source = DeckSource.HISTORY_ARCHIVE,
            badge = "历史课堂",
            dedupSavedPages = 6,
            dateLabel = "12-02 14:00",
        ),
        // 大学物理 (A)
        CoursewareDeck(
            id = "deck_la_04",
            courseId = "cls_la_2026",
            courseName = "大学物理 (A)",
            title = "04 静电场与高斯定理",
            pageCount = 42,
            problemCount = 5,
            source = DeckSource.CLASS_CARD,
            badge = "班级上传",
            dateLabel = "12-05 10:00",
        ),
        // 概率论与数理统计
        CoursewareDeck(
            id = "deck_os_03",
            courseId = "cls_os_2026",
            courseName = "概率论与数理统计",
            title = "03 大数定律与中心极限定理",
            pageCount = 54,
            problemCount = 3,
            source = DeckSource.HISTORY_ARCHIVE,
            badge = "历史课堂",
            dateLabel = "12-05 15:45",
        ),
    )

    fun initialPdfTask(): PdfExportTask = PdfExportTask(
        deckId = "",
        title = "",
        currentPage = 0,
        totalPages = 0,
        cacheHits = 0,
        skippedDuplicates = 0,
        isRunning = false,
        batchIndex = 1,
        batchTotal = 1,
        completedCount = 0,
        stageLabel = "",
        statusNote = "",
    )

    fun aiProfiles(): List<AiProfile> = listOf(
        AiProfile(
            id = "prof_deepseek",
            name = "DeepSeek-R1（本机直连）",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            supportsVision = false,
            thinkingEnabled = true,
            hasApiKey = true,
        ),
        AiProfile(
            id = "prof_gemini",
            name = "Gemini 2.5 Flash（多模态）",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            model = "gemini-2.5-flash",
            supportsVision = true,
            thinkingEnabled = true,
            hasApiKey = true,
        ),
        AiProfile(
            id = "prof_custom",
            name = "自定义 OpenAI 兼容端点",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            model = "ep-custom-vision",
            supportsVision = true,
            thinkingEnabled = false,
            hasApiKey = false,
        ),
    )

    fun initialAiMessages(): List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "msg_1",
            isUser = true,
            content = "解答第 14 页随堂测验，并直观解释为什么稀疏图不用 O(V²)？",
            attachedSlidePage = 14,
        ),
        AiChatMessage(
            id = "msg_2",
            isUser = false,
            content = "使用二叉最小堆维护未确定最短路的顶点集合，核心开销来自两部分：\n1) 每个顶点出堆一次：V × O(log V)\n2) 每条边松弛时更新堆中权值：至多 E × O(log V)\n\n因此稀疏图（E 远小于 V²）下二叉堆显著优于朴素数组扫描的 O(V²)。",
            thinking = "读取题干：V 个顶点、E 条边的稀疏连通图，二叉堆优化 Dijkstra。\nExtract-Min 执行 V 次 -> O(V log V)；Decrease-Key 最多执行 E 次 -> O(E log V)。\n总时间复杂度 T(V,E) = O((V + E) log V)，对应选项 B，排除 A（朴素实现）、C（Bellman-Ford）、D（冗余形式）。",
            thinkingDurationSec = 1.4f,
            formulaHighlight = "T(V, E) = O((V + E) log V)",
            suggestedOption = "B",
            suggestedConfidence = 96,
        ),
    )

    fun extensionSlots(): List<ExtensionSlotDescriptor> = listOf(
        ExtensionSlotDescriptor(
            id = "slot_assignments",
            title = "作业与考试只读回顾",
            status = "M2/二期规划",
            description = "识别新版/旧版作业与已公布考试，提供题图预览与逐题 AI 解析（只读安全）。",
        ),
        ExtensionSlotDescriptor(
            id = "slot_brush",
            title = "课程进度助手（刷课扩展槽）",
            status = "当前已移除 · 架构预留",
            description = "一期严格不内置刷课逻辑；已通过 CourseFeaturePlugin 接口预留热插拔位置。",
        ),
    )
}
