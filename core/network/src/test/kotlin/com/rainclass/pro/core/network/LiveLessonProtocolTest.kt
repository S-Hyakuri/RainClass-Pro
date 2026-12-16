package com.rainclass.pro.core.network

import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.LessonEvent
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.LivePresentationSnapshot
import com.rainclass.pro.core.model.ProblemAnswerPayload
import com.rainclass.pro.core.model.QuestionType
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.WebLoginCapture
import com.rainclass.pro.core.network.client.ChangjiangClient
import com.rainclass.pro.core.network.client.RainApiResult
import com.rainclass.pro.core.network.cookie.PersistentCookieJar
import com.rainclass.pro.core.network.debug.ProtocolLogStore
import com.rainclass.pro.core.network.debug.ProtocolSanitizer
import com.rainclass.pro.core.network.live.LessonSessionManager
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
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
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LiveLessonProtocolTest {

    private lateinit var server: MockWebServer
    private lateinit var store: InMemoryTestAuthStore
    private lateinit var logStore: ProtocolLogStore
    private lateinit var client: ChangjiangClient
    private lateinit var testScope: CoroutineScope
    private var fakeNowMs: Long = 1_760_000_000_000L

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = InMemoryTestAuthStore()
        logStore = ProtocolLogStore(initialEnabled = true)
        val accountId = "changjiang.yuketang.cn:88001"
        val creds = PersistentCookieJar.buildCredentialsFromCapture(
            accountId = accountId,
            capture = WebLoginCapture(
                host = RainHost.CHANGJIANG,
                rawCookieHeader = "sessionid=test_live_sess; csrftoken=test_csrf; uv_id=2910",
            ),
            nowMs = fakeNowMs,
            explicitDomain = server.hostName,
            hostOnly = true,
        )
        store.saveCredentials(creds)
        store.setActiveAccountId(accountId)

        client = ChangjiangClient(
            authStore = store,
            baseUrlOverride = server.url("/").toString(),
            protocolLogStore = logStore,
            nowProvider = { fakeNowMs },
        )
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        testScope.cancel()
        client.wsOkHttpClient.dispatcher.cancelAll()
        client.wsOkHttpClient.connectionPool.evictAll()
        client.okHttpClient.dispatcher.cancelAll()
        client.okHttpClient.connectionPool.evictAll()
        runCatching { server.shutdown() }
    }

    @Test
    fun checkinWsHelloPresentationFetchFollowAndPendingUnlockReplay() = runBlocking {
        val fetchedSnapshots = CopyOnWriteArrayList<LivePresentationSnapshot>()
        val events = CopyOnWriteArrayList<LessonEvent>()
        val fetchCounter = AtomicInteger(0)
        val serverSockets = CopyOnWriteArrayList<WebSocket>()
        val helloReceived = CountDownLatch(1)
        val receivedAnswerBodies = CopyOnWriteArrayList<Pair<String, String>>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/api/v3/lesson/checkin") -> {
                        val serverDate = DateTimeFormatter.RFC_1123_DATE_TIME
                            .withZone(ZoneOffset.UTC)
                            .format(Instant.ofEpochMilli(fakeNowMs + 5_000L))
                        MockResponse()
                            .setResponseCode(200)
                            .setHeader("Date", serverDate)
                            .setHeader("Set-Auth", "jwt_lesson_auth_030")
                            .setBody("""{"code":0,"data":{"lessonToken":"ltok_999","userId":"88001"}}""")
                    }
                    path.startsWith("/api/v3/lesson/presentation/fetch") -> {
                        val callNum = fetchCounter.incrementAndGet()
                        // Round 1 intentionally omits prob_race_2 to test pendingUnlocks replay!
                        val problemSlideJson = if (callNum >= 2) {
                            """
                            ,{
                              "index": 2,
                              "id": "s_2",
                              "cover": "http://127.0.0.1:8787/slide2.png",
                              "problem": {
                                "problemId": "prob_race_2",
                                "problemType": 2,
                                "body": "以下哪些属于传输层协议？",
                                "score": 200,
                                "options": [
                                  {"key": "A", "value": "TCP"},
                                  {"key": "B", "value": "UDP"},
                                  {"key": "C", "value": "HTTP"},
                                  {"key": "D", "value": "ARP"}
                                ]
                              }
                            }
                            """.trimIndent()
                        } else {
                            ""
                        }
                        MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "code": 0,
                                  "data": {
                                    "id": "pres_100",
                                    "title": "第 3 章 传输层协议",
                                    "width": 1920,
                                    "height": 1080,
                                    "slides": [
                                      {
                                        "index": 1,
                                        "id": "s_1",
                                        "cover": "http://127.0.0.1:8787/slide1.png",
                                        "shapes": [{"text": "3.1 传输层概述"}]
                                      }
                                      $problemSlideJson
                                    ]
                                  }
                                }
                                """.trimIndent(),
                            )
                    }
                    path.startsWith("/api/v3/lesson/problem/answer") -> {
                        receivedAnswerBodies += path to request.body.readUtf8()
                        MockResponse().setResponseCode(200).setBody("""{"code":0,"msg":"ok"}""")
                    }
                    path.startsWith("/api/v3/lesson/problem/retry") -> {
                        receivedAnswerBodies += path to request.body.readUtf8()
                        MockResponse().setResponseCode(200).setBody("""{"code":0,"msg":"retry ok"}""")
                    }
                    path.startsWith("/wsapp/") -> {
                        MockResponse().withWebSocketUpgrade(
                            object : WebSocketListener() {
                                override fun onOpen(webSocket: WebSocket, response: Response) {
                                    serverSockets += webSocket
                                }

                                override fun onMessage(webSocket: WebSocket, text: String) {
                                    if (text.contains("\"op\":\"hello\"")) {
                                        helloReceived.countDown()
                                        // Send hello ack pointing to pres_100 slide 1
                                        webSocket.send("""{"op":"hello","presentation":"pres_100","si":1,"timeline":[]}""")
                                    }
                                }

                                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                                    webSocket.close(code, reason)
                                }
                            },
                        )
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val manager = LessonSessionManager(
            client = client,
            scope = testScope,
            onPresentationFetched = { fetchedSnapshots += it },
            nowProvider = { fakeNowMs },
            pendingReplayMaxRounds = 3,
            pendingReplayIntervalMs = 80L,
            wsReconnectDelaysMs = listOf(60L, 120L),
        )
        val eventJob = testScope.launch {
            manager.events.collect { events += it }
        }

        val baseSession = LiveClassSession(
            sessionId = "live_5566",
            courseId = "cls_1",
            courseName = "计算机网络",
            teacher = "李教授",
            accentHex = 0xFF0D9488,
            slides = listOf(SlideItem("live_placeholder_5566", 1, "Placeholder", "Wait")),
            totalSlideCount = 1,
            teacherSlidePage = 1,
            lessonId = "5566",
            classroomId = "cls_1",
        )

        val attached = manager.attachLesson(baseSession, userId = "88001")
        assertTrue("attachLesson should succeed", attached)
        assertTrue("WS hello should be received", helloReceived.await(3, TimeUnit.SECONDS))

        // Wait for initial presentation fetch to finish
        waitUntil { fetchedSnapshots.isNotEmpty() && manager.sessions.value.firstOrNull()?.wsConnected == true }
        val afterHello = manager.sessions.value.first()
        assertEquals("pres_100", afterHello.presentationId)
        assertEquals("http://127.0.0.1:8787/slide1.png", afterHello.slides.first().imageUrl)
        assertEquals(5_000L, client.serverClockOffsetMs.value)

        // Race condition test: push unlockproblem for prob_race_2 which wasn't in fetch #1!
        val ws = serverSockets.first()
        ws.send(
            """{"op":"unlockproblem","problem":{"prob":"prob_race_2","pres":"pres_100","sid":2,"limit":60,"dt":${fakeNowMs + 5_000L}}}""",
        )

        // pendingUnlocks replay triggers fetch #2 -> finds prob_race_2 -> emits ProblemUnlocked!
        waitUntil(timeoutMs = 3_000L) {
            events.any { it is LessonEvent.ProblemUnlocked && it.problem.problemId == "prob_race_2" }
        }
        val unlockEvent = events.filterIsInstance<LessonEvent.ProblemUnlocked>().first()
        assertTrue(unlockEvent.recoveredFromPendingQueue)
        assertEquals(QuestionType.MULTIPLE, unlockEvent.problem.type)
        assertEquals(2.0, unlockEvent.problem.score, 0.01)

        // Submit multi-choice answer on time -> hits /api/v3/lesson/problem/answer
        manager.toggleMultiOption("live_5566", "A")
        manager.toggleMultiOption("live_5566", "B")
        val submitRes = manager.submitActiveProblemAnswer("live_5566")
        assertTrue(submitRes is RainApiResult.Success)
        val (answerPath, answerBody) = receivedAnswerBodies.first()
        assertEquals("/api/v3/lesson/problem/answer", answerPath)
        val parsedBody = Json.parseToJsonElement(answerBody).jsonObject
        assertEquals("prob_race_2", parsedBody["problemId"]?.jsonPrimitive?.content)
        assertEquals(listOf("A", "B"), parsedBody["result"]?.jsonArray?.map { it.jsonPrimitive.content })

        // Advance clock past 60s limit -> next submit routes automatically to /api/v3/lesson/problem/retry!
        fakeNowMs += 75_000L
        val retryRes = manager.submitActiveProblemAnswer("live_5566")
        assertTrue(retryRes is RainApiResult.Success)
        assertTrue((retryRes as RainApiResult.Success).data.usedRetryEndpoint)
        val (retryPath, retryBody) = receivedAnswerBodies[1]
        assertEquals("/api/v3/lesson/problem/retry", retryPath)
        val retryRoot = Json.parseToJsonElement(retryBody).jsonObject
        assertEquals(1, retryRoot["problems"]?.jsonArray?.size)

        // Test lessonfinished cleans up session cleanly
        ws.send("""{"op":"lessonfinished","lessonid":"5566"}""")
        waitUntil { events.any { it is LessonEvent.LessonFinished } && manager.sessions.value.isEmpty() }

        eventJob.cancel()
    }

    @Test
    fun websocketAutoReconnectsAfterAbnormalDrop() = runBlocking {
        val openCount = AtomicInteger(0)
        val secondHelloLatch = CountDownLatch(2)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/api/v3/lesson/checkin") ->
                        MockResponse().setBody("""{"code":0,"data":{"lessonToken":"ltok_reconn","userId":"88001"}}""")
                    path.startsWith("/wsapp/") -> {
                        MockResponse().withWebSocketUpgrade(
                            object : WebSocketListener() {
                                override fun onOpen(webSocket: WebSocket, response: Response) {
                                    val count = openCount.incrementAndGet()
                                    if (count == 1) {
                                        // Drop first connection shortly after hello
                                        testScope.launch {
                                            delay(60L)
                                            webSocket.close(1011, "simulated_wifi_drop")
                                        }
                                    }
                                }

                                override fun onMessage(webSocket: WebSocket, text: String) {
                                    if (text.contains("\"op\":\"hello\"")) {
                                        secondHelloLatch.countDown()
                                        webSocket.send("""{"op":"hello","timeline":[]}""")
                                    }
                                }

                                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                                    webSocket.close(code, reason)
                                }
                            },
                        )
                    }
                    else -> MockResponse().setResponseCode(200).setBody("""{"code":0,"data":{"slides":[]}}""")
                }
            }
        }

        val manager = LessonSessionManager(
            client = client,
            scope = testScope,
            nowProvider = { fakeNowMs },
            wsReconnectDelaysMs = listOf(80L, 120L),
        )
        val baseSession = LiveClassSession(
            sessionId = "live_reconn",
            courseId = "cls_2",
            courseName = "操作系统",
            teacher = "赵教授",
            accentHex = 0xFFD97706,
            slides = listOf(SlideItem("s1", 1, "OS", "Wait")),
            totalSlideCount = 1,
            teacherSlidePage = 1,
            lessonId = "7788",
        )
        manager.attachLesson(baseSession, userId = "88001")
        assertTrue("Client should reconnect and send hello twice", secondHelloLatch.await(4, TimeUnit.SECONDS))
        assertTrue(openCount.get() >= 2)
        manager.detachAll()
    }

    @Test
    fun allQuestionTypesBuildVerifiedRainClassroomResultPayloads() {
        val fillPayload = ProblemAnswerPayload(
            problemId = "p_fill",
            questionType = QuestionType.FILL,
            fillBlanks = listOf("Dijkstra", "O(E log V)"),
        )
        val fillObj = ChangjiangResponseParser.buildAnswerResultElement(fillPayload) as JsonObject
        assertEquals("Dijkstra", fillObj["1"]?.jsonPrimitive?.content)
        assertEquals("O(E log V)", fillObj["2"]?.jsonPrimitive?.content)

        val subjPayload = ProblemAnswerPayload(
            problemId = "p_subj",
            questionType = QuestionType.SUBJECTIVE,
            subjectiveText = "因为贪心出队后不再回溯",
        )
        val subjObj = ChangjiangResponseParser.buildAnswerResultElement(subjPayload) as JsonObject
        assertEquals("因为贪心出队后不再回溯", subjObj["content"]?.jsonPrimitive?.content)
        assertEquals(0, (subjObj["pics"] as JsonArray).size)

        val judgePayload = ProblemAnswerPayload(
            problemId = "p_judge",
            questionType = QuestionType.JUDGE,
            selectedKeys = listOf("true"),
        )
        val judgeArr = ChangjiangResponseParser.buildAnswerResultElement(judgePayload) as JsonArray
        assertEquals("true", judgeArr.first().jsonPrimitive.content)
    }

    @Test
    fun protocolSanitizerRedactsSecretsAndPreservesSchema() {
        val raw = """
            {
              "op": "hello",
              "auth": "super_secret_lesson_token_12345",
              "userid": 9900000001,
              "student_name": "测试学生",
              "problem": {
                "problemType": 2,
                "body": "这是一段非常长的敏感题目文本内容用于测试脱敏截断长度"
              }
            }
        """.trimIndent()
        val sanitized = ProtocolSanitizer.sanitizeRawJson(raw)
        assertFalse(sanitized.contains("super_secret_lesson_token"))
        assertFalse(sanitized.contains("9900000001"))
        assertFalse(sanitized.contains("测试学生"))
        assertTrue(sanitized.contains("\"op\":\"hello\""))
        assertTrue(sanitized.contains("\"problemType\":2"))
        assertTrue(sanitized.contains("<REDACTED>"))
    }

    private suspend fun waitUntil(timeoutMs: Long = 2_500L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(30L)
        }
        assertNotNull("Condition timed out after ${timeoutMs}ms", if (predicate()) Unit else null)
    }
}

private class InMemoryTestAuthStore : AccountAuthStore {
    private var activeId: String? = null
    private val map = LinkedHashMap<String, AccountCredentials>()
    override fun getActiveAccountId(): String? = activeId
    override fun setActiveAccountId(accountId: String?) { activeId = accountId }
    override fun loadCredentials(accountId: String): AccountCredentials? = map[accountId]
    override fun saveCredentials(credentials: AccountCredentials) { map[credentials.accountId] = credentials }
    override fun clearCredentials(accountId: String) { map.remove(accountId) }
    override fun loadAllAccountIds(): Set<String> = map.keys.toSet()
}
