package com.rainclass.pro.core.ai

import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.ProblemOption
import com.rainclass.pro.core.model.QuestionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Deterministic MockWebServer tests for Section 03 (#24 Stop Streaming):
 * verifies cooperative + forceful OkHttp Call cancellation across every streaming phase:
 * 1. Before first token (waiting for response headers)
 * 2. During thinking chunks
 * 3. During content chunks
 * 4. During AnswerEngineV2 tools-fallback gap (0 extra retries)
 * 5. Immediate re-send after cancellation succeeds cleanly without cross-contamination
 */
class StreamCancellationTest {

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

    private fun testProfile(useTools: Boolean = true): AiProfile = AiProfile(
        id = "test_prof",
        name = "TestModel",
        baseUrl = server.url("/v1").toString(),
        model = "deepseek-reasoner",
        models = listOf("deepseek-reasoner"),
        hasApiKey = true,
        providerId = "deepseek",
        useToolCalling = useTools,
        reasoningEffort = AiReasoningEffort.HIGH,
    )

    @Test
    fun cancelBeforeFirstTokenInterruptsBlockingHeadersWithoutRetry() = runBlocking {
        val requestCount = AtomicInteger(0)
        val requestArrived = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestCount.incrementAndGet()
                requestArrived.countDown()
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "text/event-stream")
                    .setHeadersDelay(15, TimeUnit.SECONDS)
                    .setBody("data: {\"choices\":[{\"delta\":{\"content\":\"late\"}}]}\n\ndata: [DONE]\n\n")
            }
        }

        val client = OpenAiStreamClient()
        val cancelSignal = StreamCancelSignal()
        val receivedAnyChunk = AtomicBoolean(false)

        val job = async(Dispatchers.IO) {
            runCatching {
                client.streamChat(
                    profile = testProfile(useTools = false),
                    apiKey = "sk-test",
                    messages = listOf(LlmMessageInput("user", "hello")),
                    cancelSignal = cancelSignal,
                    onProgress = { receivedAnyChunk.set(true) },
                )
            }
        }

        assertTrue("Request should hit MockWebServer", requestArrived.await(5, TimeUnit.SECONDS))
        val startCancelMs = System.currentTimeMillis()
        cancelSignal.cancel()
        job.cancel(CancellationException("User tapped stop before first token"))

        val outcome = runCatching { job.await() }
        val elapsedMs = System.currentTimeMillis() - startCancelMs

        assertTrue("Cancellation must propagate as CancellationException, got $outcome", outcome.exceptionOrNull() is CancellationException)
        assertTrue("Stop must interrupt blocking call promptly (< 3s), took ${elapsedMs}ms", elapsedMs < 3_000L)
        assertFalse("No tokens should emit after stop before first token", receivedAnyChunk.get())
        assertEquals("Must not trigger any retry after cancellation", 1, requestCount.get())
    }

    @Test
    fun cancelDuringThinkingAndContentStopsGrowthImmediatelyAndAllowsNextRequest() = runBlocking {
        val requestCount = AtomicInteger(0)
        val firstChunkSeen = CountDownLatch(1)
        val stoppedFlag = AtomicBoolean(false)
        val growthAfterStop = AtomicBoolean(false)
        val lastContentBeforeStop = AtomicReference("")
        val lastThinkingBeforeStop = AtomicReference("")

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val n = requestCount.incrementAndGet()
                return if (n == 1) {
                    val slowSse = buildString {
                        append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"Step 1: 推导中...\"}}]}\n\n")
                        append("data: {\"choices\":[{\"delta\":{\"content\":\"第一句回答\"}}]}\n\n")
                        repeat(20) { idx ->
                            append("data: {\"choices\":[{\"delta\":{\"content\":\" 后续片段$idx\"}}]}\n\n")
                        }
                        append("data: [DONE]\n\n")
                    }
                    MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "text/event-stream")
                        .throttleBody(48, 200, TimeUnit.MILLISECONDS)
                        .setBody(slowSse)
                } else {
                    val fastSse = buildString {
                        append("data: {\"choices\":[{\"delta\":{\"content\":\"下一条正常回复\"}}]}\n\n")
                        append("data: [DONE]\n\n")
                    }
                    MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "text/event-stream")
                        .setBody(fastSse)
                }
            }
        }

        val client = OpenAiStreamClient()
        val cancelSignal1 = StreamCancelSignal()

        val firstJob = launch(Dispatchers.IO) {
            client.streamChat(
                profile = testProfile(useTools = false),
                apiKey = "sk-test",
                messages = listOf(LlmMessageInput("user", "slow stream")),
                cancelSignal = cancelSignal1,
                onProgress = { progress ->
                    if (stoppedFlag.get()) {
                        growthAfterStop.set(true)
                    } else {
                        lastThinkingBeforeStop.set(progress.thinking)
                        lastContentBeforeStop.set(progress.content)
                        if (progress.thinking.isNotEmpty() || progress.content.isNotEmpty()) {
                            firstChunkSeen.countDown()
                        }
                    }
                },
            )
        }

        assertTrue("First streaming chunk must arrive", firstChunkSeen.await(5, TimeUnit.SECONDS))
        stoppedFlag.set(true)
        cancelSignal1.cancel()
        firstJob.cancel(CancellationException("User tapped stop mid-stream"))
        firstJob.join()

        delay(250L)
        assertFalse("No tokens may be emitted after cancellation", growthAfterStop.get())
        assertTrue(
            "Partial thinking or content should have been captured before stop",
            lastThinkingBeforeStop.get().isNotEmpty() || lastContentBeforeStop.get().isNotEmpty(),
        )

        // Immediately send next request and verify clean success
        val secondOutcome = client.streamChat(
            profile = testProfile(useTools = false),
            apiKey = "sk-test",
            messages = listOf(LlmMessageInput("user", "next question")),
            cancelSignal = StreamCancelSignal(),
            onProgress = {},
        )
        assertTrue("Next request after stop must succeed, got $secondOutcome", secondOutcome is LlmStreamOutcome.Success)
        assertEquals("下一条正常回复", (secondOutcome as LlmStreamOutcome.Success).content)
        assertEquals("Exactly 2 HTTP calls total (0 retries on cancelled call)", 2, requestCount.get())
    }

    @Test
    fun answerEngineCancelPreventsToolsFallbackRetry() = runBlocking {
        val requestCount = AtomicInteger(0)
        val firstReqArrived = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestCount.incrementAndGet()
                firstReqArrived.countDown()
                return MockResponse()
                    .setResponseCode(400)
                    .setHeadersDelay(5, TimeUnit.SECONDS)
                    .setBody("""{"error":{"message":"tools unsupported"}}""")
            }
        }

        val engine = AnswerEngineV2(OpenAiStreamClient())
        val cancelSignal = StreamCancelSignal()
        val problem = ClassroomProblem(
            problemId = "p_cancel",
            slideIndex = 1,
            type = QuestionType.SINGLE,
            score = 2.0,
            body = "测试题目",
            options = listOf(ProblemOption("A", "选项A"), ProblemOption("B", "选项B")),
            unlockedAtMs = 0L,
            limitSeconds = 60,
        )

        val job = async(Dispatchers.IO) {
            engine.solveProblem(
                profile = testProfile(useTools = true),
                apiKey = "sk-test",
                problem = problem,
                cancelSignal = cancelSignal,
            )
        }

        assertTrue(firstReqArrived.await(5, TimeUnit.SECONDS))
        cancelSignal.cancel()
        job.cancel(CancellationException("Stopped during AnswerEngineV2"))

        val thrown = runCatching { job.await() }.exceptionOrNull()
        assertTrue("AnswerEngineV2 must propagate CancellationException", thrown is CancellationException)
        delay(200L)
        assertEquals("Cancelled tools request must NEVER fall back and send a second HTTP call", 1, requestCount.get())
    }
}
