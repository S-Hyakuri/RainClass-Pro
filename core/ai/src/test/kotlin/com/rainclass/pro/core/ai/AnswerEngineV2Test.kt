package com.rainclass.pro.core.ai

import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AnswerParseStage
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.QuestionType
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AnswerEngineV2Test {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun endpointNormalizerPreservesProviderSpecificPaths() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            OpenAiEndpointNormalizer.chatCompletionsUrl("https://api.deepseek.com"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            OpenAiEndpointNormalizer.chatCompletionsUrl("https://api.deepseek.com/v1/"),
        )
        assertEquals(
            "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
            OpenAiEndpointNormalizer.chatCompletionsUrl("https://ark.cn-beijing.volces.com/api/v3"),
        )
        assertEquals(
            "https://ark.cn-beijing.volces.com/api/plan/v3/chat/completions",
            OpenAiEndpointNormalizer.chatCompletionsUrl("https://ark.cn-beijing.volces.com/api/plan/v3/"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
            OpenAiEndpointNormalizer.chatCompletionsUrl("https://generativelanguage.googleapis.com/v1beta/openai"),
        )
    }

    @Test
    fun parserCascadeCoversToolsRegexLegacyAndStrictValidation() {
        val singleProb = ClassroomProblem(
            problemId = "p1",
            slideIndex = 1,
            type = QuestionType.SINGLE,
            score = 2.0,
            body = "Dijkstra 二叉堆复杂度？",
            options = listOf(
                ProblemOption("A", "O(V^2)"),
                ProblemOption("B", "O((V+E)logV)"),
                ProblemOption("C", "O(VE)"),
                ProblemOption("D", "O(1)"),
            ),
            unlockedAtMs = 0L,
            limitSeconds = 60,
        )

        // Stage 1: Tools
        val toolResult = AnswerParserV2.parse(
            problem = singleProb,
            toolCalls = listOf(
                ToolCallCapture("c1", "submit_answer", """{"answers":["B"],"confidence":96,"reasoning":"二叉堆优化"}"""),
            ),
            contentText = "",
        )
        assertTrue(toolResult.isValid)
        assertEquals(AnswerParseStage.TOOLS, toolResult.parseStage)
        assertEquals(listOf("B"), toolResult.answers)
        assertEquals(96, toolResult.confidencePercent)

        // Strict validation rejects invalid option key "E" from tools and falls back cleanly to <answer>B</answer>
        val fallbackResult = AnswerParserV2.parse(
            problem = singleProb,
            toolCalls = listOf(
                ToolCallCapture("c1", "submit_answer", """{"answers":["E"],"confidence":0.99}"""),
            ),
            contentText = "经推导复杂度为 O((V+E)logV)。\n<answer>B</answer>",
        )
        assertEquals(AnswerParseStage.REGEX_TAG, fallbackResult.parseStage)
        assertEquals(listOf("B"), fallbackResult.answers)

        // Stage 3: Legacy text conclusion
        val legacyResult = AnswerParserV2.parse(
            problem = singleProb,
            toolCalls = emptyList(),
            contentText = "综上分析，本题正确答案为 B。",
        )
        assertEquals(AnswerParseStage.LEGACY_TEXT, legacyResult.parseStage)
        assertEquals(listOf("B"), legacyResult.answers)
        assertTrue(legacyResult.confidence <= 0.78f)
    }

    @Test
    fun parserValidatesMultiJudgeFillAndSubjectiveQuestions() {
        val multi = ClassroomProblem(
            problemId = "pm",
            slideIndex = 2,
            type = QuestionType.MULTIPLE,
            score = 3.0,
            body = "负权边算法",
            options = listOf(
                ProblemOption("A", "BF"),
                ProblemOption("B", "Dijkstra"),
                ProblemOption("C", "SPFA"),
                ProblemOption("D", "Floyd"),
            ),
            unlockedAtMs = 0L,
            limitSeconds = 60,
        )
        val multiRes = AnswerParserV2.parse(multi, emptyList(), "答案：<answer>D, A, C, Z</answer>")
        assertEquals(listOf("A", "C", "D"), multiRes.answers)

        val judge = ClassroomProblem(
            problemId = "pj",
            slideIndex = 3,
            type = QuestionType.JUDGE,
            score = 1.0,
            body = "第 V 轮松弛可判负环",
            options = listOf(ProblemOption("true", "正确"), ProblemOption("false", "错误")),
            unlockedAtMs = 0L,
            limitSeconds = 60,
        )
        val judgeRes = AnswerParserV2.parse(judge, emptyList(), "<answer>正确</answer>")
        assertEquals(listOf("true"), judgeRes.answers)

        val fill = ClassroomProblem(
            problemId = "pf",
            slideIndex = 4,
            type = QuestionType.FILL,
            score = 2.0,
            body = "松弛 [填空1] 轮，复杂度 [填空2]",
            options = emptyList(),
            unlockedAtMs = 0L,
            limitSeconds = 60,
            blankCount = 2,
        )
        val fillRes = AnswerParserV2.parse(fill, emptyList(), """<answer>["V-1", "O(VE)"]</answer>""")
        assertEquals(listOf("V-1", "O(VE)"), fillRes.answers)

        val subj = ClassroomProblem(
            problemId = "ps",
            slideIndex = 5,
            type = QuestionType.SUBJECTIVE,
            score = 5.0,
            body = "为何 Dijkstra 不支持负权边？",
            options = emptyList(),
            unlockedAtMs = 0L,
            limitSeconds = 120,
        )
        val subjRes = AnswerParserV2.parse(subj, emptyList(), "<answer>贪心出队锁定距离，负权边破坏最优子结构。</answer>")
        assertTrue(subjRes.isValid)
        assertTrue(subjRes.answers.first().contains("贪心"))
    }

    @Test
    fun sseStreamingParsesReasoningContentFragmentedToolsAndAutoFallback() = runBlocking {
        val calls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val n = calls.incrementAndGet()
                val reqText = request.body.readUtf8()
                if (n == 1 && reqText.contains("\"tools\"")) {
                    // Simulate reasoning endpoint rejecting tools with 400 -> engine should cleanly retry without tools!
                    return MockResponse()
                        .setResponseCode(400)
                        .setBody("""{"error":{"message":"This model does not support tools"}}""")
                }
                val sse = buildString {
                    append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"第一步：分析松弛次数。\"}}]}\n\n")
                    append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"第二步：合并得 O((V+E)logV)。\"}}]}\n\n")
                    append("data: {\"choices\":[{\"delta\":{\"content\":\"使用二叉堆优化时，复杂度为 \$\$O((V+E)\\\\log V)\$\$。\\n<answer>B</answer>\"}}]}\n\n")
                    append("data: [DONE]\n\n")
                }
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "text/event-stream")
                    .setBody(sse)
            }
        }

        val client = OpenAiStreamClient(
            firstTokenTimeoutMs = 5_000L,
            idleChunkTimeoutMs = 3_000L,
        )
        val engine = AnswerEngineV2(client)
        val profile = AiProfile(
            id = "p_test",
            name = "Test Model",
            baseUrl = server.url("/v1").toString(),
            model = "custom-vlm",
            supportsVision = true,
            thinkingEnabled = true,
            hasApiKey = true,
            useToolCalling = true,
        )
        val problem = ClassroomProblem(
            problemId = "prob_sse",
            slideIndex = 14,
            type = QuestionType.SINGLE,
            score = 2.0,
            body = "复杂度？",
            options = listOf(ProblemOption("A", "O(V^2)"), ProblemOption("B", "O((V+E)logV)")),
            unlockedAtMs = 0L,
            limitSeconds = 90,
        )

        val progressSnapshots = mutableListOf<StreamProgress>()
        val execution = engine.solveProblem(
            profile = profile,
            apiKey = "sk-test-123",
            problem = problem,
            onProgress = { progressSnapshots += it },
        )

        assertTrue("Should retry once without tools on 400 unsupported", execution.usedToolsFallback)
        assertEquals(2, calls.get())
        val success = execution.outcome as? LlmStreamOutcome.Success
        assertNotNull(success)
        assertTrue(success!!.thinking.contains("第一步"))
        assertTrue(success.thinking.contains("第二步"))
        assertNotNull(execution.parsedAnswer)
        assertEquals(AnswerParseStage.REGEX_TAG, execution.parsedAnswer!!.parseStage)
        assertEquals(listOf("B"), execution.parsedAnswer!!.answers)
        assertFalse(execution.strippedDisplayContent.contains("<answer>"))
    }

    @Test
    fun twoStageTimeoutAbortsStalledFirstTokenQuickly() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeadersDelay(2, TimeUnit.SECONDS)
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"content":"too late"}}]}"""),
        )

        val client = OpenAiStreamClient(
            firstTokenTimeoutMs = 350L,
            idleChunkTimeoutMs = 350L,
        )
        val profile = AiProfile(
            id = "p_timeout",
            name = "Slow",
            baseUrl = server.url("/v1").toString(),
            model = "slow-model",
            hasApiKey = true,
        )
        val outcome = client.streamChat(
            profile = profile,
            apiKey = "sk-test",
            messages = listOf(LlmMessageInput("user", "hi")),
        )
        assertTrue("Expected TimeoutError, got $outcome", outcome is LlmStreamOutcome.TimeoutError)
        assertEquals(TimeoutStage.FIRST_TOKEN, (outcome as LlmStreamOutcome.TimeoutError).stage)
    }

    @Test
    fun reasoningEffortSendsParamAndFallsBackGracefullyOn400() = runBlocking {
        val calls = AtomicInteger(0)
        val capturedBodies = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val n = calls.incrementAndGet()
                val body = request.body.readUtf8()
                capturedBodies += body
                if (n == 1 && body.contains("reasoning_effort")) {
                    return MockResponse()
                        .setResponseCode(400)
                        .setBody("""{"error":{"message":"Unknown parameter: reasoning_effort"}}""")
                }
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"content":"OK"}}]}""")
            }
        }

        val client = OpenAiStreamClient()
        // Non-reasoning model (gpt-4o) must NOT send fabricated reasoning_effort parameter
        val nonReasoningProfile = AiProfile(
            id = "p_gpt4o",
            name = "Standard Chat",
            baseUrl = server.url("/v1").toString(),
            model = "gpt-4o",
            hasApiKey = true,
            reasoningEffort = com.rainclass.pro.core.model.AiReasoningEffort.HIGH,
        )
        val nonReasoningOut = client.streamChat(nonReasoningProfile, "sk-test", listOf(LlmMessageInput("user", "hi")))
        assertTrue(nonReasoningOut is LlmStreamOutcome.Success)
        assertEquals(1, calls.get())
        assertFalse(capturedBodies[0].contains("reasoning_effort"))

        // Real reasoning model (o3-mini) sends reasoning_effort and gracefully falls back on HTTP 400
        calls.set(0)
        capturedBodies.clear()
        val profile = AiProfile(
            id = "p_effort",
            name = "Reasoning Test",
            baseUrl = server.url("/v1").toString(),
            model = "o3-mini",
            hasApiKey = true,
            reasoningEffort = com.rainclass.pro.core.model.AiReasoningEffort.HIGH,
        )
        val out = client.streamChat(profile, "sk-test", listOf(LlmMessageInput("user", "hi")))
        assertTrue(out is LlmStreamOutcome.Success)
        assertEquals(2, calls.get())
        assertTrue(capturedBodies[0].contains("\"reasoning_effort\":\"high\""))
        assertFalse(capturedBodies[1].contains("reasoning_effort"))
    }

    @Test
    fun omitsDefaultMaxTokensAndDowngradesXHighToHighWhenRejected() = runBlocking {
        val calls = AtomicInteger(0)
        val capturedBodies = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val n = calls.incrementAndGet()
                val body = request.body.readUtf8()
                capturedBodies += body
                if (n == 1 && body.contains("\"xhigh\"")) {
                    return MockResponse()
                        .setResponseCode(400)
                        .setBody("""{"error":{"message":"Invalid value for reasoning_effort: xhigh"}}""")
                }
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"content":"DONE"}}]}""")
            }
        }

        val client = OpenAiStreamClient()
        val profile = AiProfile(
            id = "p_xhigh",
            name = "Deep Model",
            baseUrl = server.url("/v1").toString(),
            model = "gpt-5.2",
            hasApiKey = true,
            reasoningEffort = com.rainclass.pro.core.model.AiReasoningEffort.XHIGH,
            maxTokens = 0,
        )
        val outcome = client.streamChat(
            profile = profile,
            apiKey = "sk-test",
            messages = listOf(LlmMessageInput("user", "solve")),
        )
        assertTrue(outcome is LlmStreamOutcome.Success)
        assertEquals(2, calls.get())
        assertFalse("Should omit max_tokens when 0 so thinking never truncates", capturedBodies[0].contains("max_tokens"))
        assertTrue(capturedBodies[0].contains("\"reasoning_effort\":\"xhigh\""))
        assertTrue("Should downgrade xhigh -> high on 400", capturedBodies[1].contains("\"reasoning_effort\":\"high\""))
    }

    @Test
    fun fillBlankSanitizerStripsChineseAnnotationsButPreservesPureMath() {
        assertEquals("|V|-1", AnswerParserV2.sanitizeFillBlankAnswer("|V|-1 (顶点数减一，即 n-1)"))
        assertEquals("O(VE)", AnswerParserV2.sanitizeFillBlankAnswer("O(VE) (即 O(n·m))"))
        assertEquals("2e^(2x)", AnswerParserV2.sanitizeFillBlankAnswer("\$2e^(2x)\$"))
        assertEquals("sin(x)", AnswerParserV2.sanitizeFillBlankAnswer("第1空：sin(x)（正弦函数）"))
        assertEquals("(0, 1)", AnswerParserV2.sanitizeFillBlankAnswer("(0, 1)"))
        assertEquals("1", AnswerParserV2.sanitizeFillBlankAnswer("答案：1。"))
    }

    @Test
    fun modelsUrlNormalizerAndAutoFetchModelsParseOpenAiAndGemini() = runBlocking {
        assertEquals(
            "https://api.deepseek.com/v1/models",
            OpenAiEndpointNormalizer.modelsUrl("https://api.deepseek.com"),
        )
        assertEquals(
            "https://ark.cn-beijing.volces.com/api/v3/models",
            OpenAiEndpointNormalizer.modelsUrl("https://ark.cn-beijing.volces.com/api/v3/chat/completions"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/openai/models",
            OpenAiEndpointNormalizer.modelsUrl("https://generativelanguage.googleapis.com/v1beta/openai"),
        )

        // 1. OpenAI-compatible `data[].id` response + filtering out embedding/tts noise
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "object": "list",
                      "data": [
                        {"id": "deepseek-chat"},
                        {"id": "deepseek-reasoner"},
                        {"id": "text-embedding-3-large"},
                        {"id": "whisper-1"},
                        {"id": "deepseek-v4-pro"}
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        val client = OpenAiStreamClient()
        val openAiRes = client.fetchAvailableModels(server.url("/v1").toString(), "sk-test")
        assertTrue(openAiRes.ok)
        assertEquals(listOf("deepseek-chat", "deepseek-reasoner", "deepseek-v4-pro"), openAiRes.models)

        // 2. Gemini-style `models[].name` response (`models/gemini-...` prefix stripped cleanly)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "models": [
                        {"name": "models/gemini-2.5-pro"},
                        {"name": "models/gemini-2.5-flash"},
                        {"name": "models/text-embedding-004"}
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        val geminiRes = client.fetchAvailableModels(server.url("/v1beta/openai").toString(), "AIza-test")
        assertTrue(geminiRes.ok)
        assertEquals(listOf("gemini-2.5-flash", "gemini-2.5-pro"), geminiRes.models)
    }

    @Test
    fun reasoningCapabilitiesReflectDynamicRealModelDepthsWithoutFabrication() {
        val gpt5 = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-5.2",
        )
        assertEquals(4, gpt5.availableLevels.size)
        assertEquals(com.rainclass.pro.core.model.AiReasoningEffort.LOW, gpt5.availableLevels.first())
        assertEquals(com.rainclass.pro.core.model.AiReasoningEffort.XHIGH, gpt5.availableLevels.last())

        val o3 = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://api.openai.com/v1",
            model = "o3-mini",
        )
        assertEquals(3, o3.availableLevels.size)

        val dsReasoner = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
        )
        assertEquals(1, dsReasoner.availableLevels.size)
        assertFalse(dsReasoner.isAdjustable)

        val dsChat = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-chat",
        )
        assertTrue(dsChat.availableLevels.isEmpty())
        assertFalse(dsChat.isSupported)

        val customUnknown = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://relay.example.com/v1",
            model = "custom-unknown-model",
        )
        assertTrue(customUnknown.availableLevels.isEmpty())
        assertFalse(customUnknown.isSupported)

        val gemini = com.rainclass.pro.core.model.AiReasoningCapabilities.resolve(
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            model = "gemini-2.5-pro",
        )
        assertEquals(5, gemini.availableLevels.size)
    }

    @Test
    fun partialAndNestedModelDiscoveryPreservesReasoning() {
        val client = OpenAiStreamClient()
        val root = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"data":{"models":[
                {"id":"gpt-5-mini","supported_parameters":["temperature"]},
                {"id":"relay","capabilities":{"reasoning":{"enabled":false,"efforts":[{"value":"high"},"low"]}}},
                {"id":"other","parameters":{"reasoning_effort":{"enum":["medium","high"]}}},
                {"id":"plain","supportsReasoning":false}
            ]}}"""
        )
        val (models, caps) = client.extractModelsAndCapabilitiesFromResponse(root)
        assertEquals(4, models.size)
        fun spec(id: String) = com.rainclass.pro.core.model.AiReasoningCapabilities.forChat(
            "https://example.org/v1", id, capabilityMeta = caps[id],
        )
        assertEquals(4, spec("gpt-5-mini").capsuleCount)
        assertEquals(listOf("low", "high"), spec("relay").availableLevels.map { it.id })
        assertEquals(listOf("medium", "high"), spec("other").availableLevels.map { it.id })
        assertFalse(spec("plain").isSupported)
        assertEquals("auto", spec("unknown").defaultLevel.id)
        assertTrue(spec("unknown").isAdjustable)
        assertEquals(listOf("off","low","high","max"), spec("deepseek-v4-pro").availableLevels.map { it.id })
    }

    @Test
    fun fetchAvailableModelsParsesApiCapabilityMetadata() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "object": "list",
                      "data": [
                        {
                          "id": "custom-think-2",
                          "supported_parameters": ["reasoning_effort"],
                          "reasoning_efforts": ["low", "high"]
                        },
                        {
                          "id": "custom-plain-chat",
                          "capabilities": { "reasoning": false }
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        val client = OpenAiStreamClient()
        val res = client.fetchAvailableModels(server.url("/v1").toString(), "sk-test")
        assertTrue(res.ok)
        val thinkMeta = res.modelCapabilities["custom-think-2"]
        assertNotNull(thinkMeta)
        assertEquals(true, thinkMeta!!.reasoningSupported)
        assertEquals(
            listOf(
                com.rainclass.pro.core.model.AiReasoningEffort.LOW,
                com.rainclass.pro.core.model.AiReasoningEffort.HIGH,
            ),
            thinkMeta.supportedReasoningLevels,
        )
        val plainMeta = res.modelCapabilities["custom-plain-chat"]
        assertNotNull(plainMeta)
        assertEquals(false, plainMeta!!.reasoningSupported)
    }

    @Test
    fun sessionTitleGeneratorSanitizesAndFallsBackWhenReasoningOffRejected() = runBlocking {
        // Pure title sanitizer edge cases
        assertEquals("第一重要极限求解", sanitizeGeneratedSessionTitle("标题：《第一重要极限求解》。"))
        assertEquals("罗尔中值定理应用", sanitizeGeneratedSessionTitle("<think>思考一下标题</think>\n**「罗尔中值定理应用」**！"))
        assertEquals("TCP Congestion Control", sanitizeGeneratedSessionTitle("Title: \"TCP Congestion Control\"."))
        assertEquals(null, sanitizeGeneratedSessionTitle("   "))
        assertEquals(null, sanitizeGeneratedSessionTitle("？"))

        // End-to-end MockWebServer: first request with reasoning_effort="none" rejected (400),
        // client transparently retries once without reasoning param and returns sanitized title.
        val calls = AtomicInteger(0)
        val capturedBodies = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val n = calls.incrementAndGet()
                val body = request.body.readUtf8()
                capturedBodies += body
                if (n == 1 && body.contains("\"reasoning_effort\"")) {
                    return MockResponse()
                        .setResponseCode(400)
                        .setBody("""{"error":{"message":"Unknown parameter: reasoning_effort"}}""")
                }
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"content":"<think>summarize</think>\n「傅里叶变换性质推导」。"}}]}""")
            }
        }

        val client = OpenAiStreamClient()
        val profile = AiProfile(
            id = "p_title",
            name = "DeepSeek",
            baseUrl = server.url("/v1").toString(),
            model = "deepseek-reasoner",
            hasApiKey = true,
        )
        val title = client.generateSessionTitle(
            profile = profile,
            apiKey = "sk-test",
            userMessage = "帮我推导一下连续时间傅里叶变换的时移和频移性质",
            assistantReply = "根据定义 F[f(t-t0)] = e^{-jωt0} F(ω)...",
        )
        assertEquals("傅里叶变换性质推导", title)
        assertEquals(2, calls.get())
        assertTrue(capturedBodies[0].contains("\"reasoning_effort\":\"none\""))
        assertFalse(capturedBodies[1].contains("reasoning_effort"))
    }
}
