package com.rainclass.pro.core.network

import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.DeckSource
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.WebLoginCapture
import com.rainclass.pro.core.network.client.ChangjiangClient
import com.rainclass.pro.core.network.client.RainApiResult
import com.rainclass.pro.core.network.cookie.PersistentCookieJar
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class ChangjiangNetworkTest {

    private lateinit var server: MockWebServer
    private lateinit var store: FakeAccountAuthStore
    private lateinit var client: ChangjiangClient
    private var fakeNowMs: Long = 1_760_000_000_000L

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = FakeAccountAuthStore()
        client = ChangjiangClient(
            authStore = store,
            baseUrlOverride = server.url("/").toString(),
            nowProvider = { fakeNowMs },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun verifyCapturedLoginParsesUserProfileAndBuildsCredentials() = runTest {
        val serverDateHeader = DateTimeFormatter.RFC_1123_DATE_TIME
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(fakeNowMs + 12_000L))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Date", serverDateHeader)
                .setBody(
                    """
                    {
                      "code": 0,
                      "msg": "success",
                      "data": {
                        "user_id": 90000001,
                        "name": "测试同学",
                        "school_number": "9900000001",
                        "avatar": "//thirdwx.qlogo.cn/mmopen/avatar.jpg",
                        "university": { "id": 9901, "name": "示例大学" }
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val capture = WebLoginCapture(
            host = RainHost.CHANGJIANG,
            rawCookieHeader = "sessionid=abc123session; csrftoken=csrf999; uv_id=9901",
        )
        val result = client.verifyCapturedLogin(capture)
        assertTrue(result is RainApiResult.Success)
        val (profile, creds) = (result as RainApiResult.Success).data

        assertEquals("changjiang.yuketang.cn:90000001", profile.accountId)
        assertEquals("测试同学", profile.displayName)
        assertEquals("示例大学", profile.schoolName)
        assertEquals("9900000001", profile.studentNumber)
        assertEquals("https://thirdwx.qlogo.cn/mmopen/avatar.jpg", profile.avatarUrl)
        assertEquals("csrf999", creds.csrfToken)
        assertTrue(creds.hasSessionCookie(fakeNowMs))

        // Verify server clock offset calibrated from HTTP Date header (+12s)
        assertEquals(12_000L, client.serverClockOffsetMs.value)

        val recorded = server.takeRequest()
        assertEquals("/api/v3/user/basic-info", recorded.path)
        assertEquals("ykt", recorded.getHeader("xtbz"))
    }

    @Test
    fun receivedFeedOmitsXClientAndInjectsCsrfToken() = runTest {
        activateTestAccount()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "code": 0,
                      "data": {
                        "list": [
                          {
                            "id": "act_1",
                            "classroom_id": 12345,
                            "course_name": "数据结构与算法",
                            "type": 2,
                            "title": "第 6 章 图论课件已上传",
                            "create_time": 1759999900
                          },
                          {
                            "id": "act_2",
                            "classroom_id": 12345,
                            "course_name": "数据结构与算法",
                            "type": 14,
                            "title": "开始上课：图论最短路径",
                            "create_time": 1759999980
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = client.fetchReceivedFeed()
        assertTrue(result is RainApiResult.Success)
        val items = (result as RainApiResult.Success).data
        assertEquals(2, items.size)
        assertEquals(FeedKind.COURSEWARE, items[0].kind)
        assertEquals(FeedKind.LIVE_START, items[1].kind)
        assertEquals("刚刚", items[1].timeAgo)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/v3/activities/received/", recorded.path)
        assertNull("activities/received must NOT include x-client header", recorded.getHeader("x-client"))
        assertEquals("csrf_test_token", recorded.getHeader("X-CSRFToken"))
    }

    @Test
    fun coursesOnLessonLearnLogsAndCardDetListParseCleanly() = runTest {
        activateTestAccount()

        // 1. Courses
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "errcode": 0,
                  "data": {
                    "list": [
                      {
                        "classroom_id": 13522533,
                        "name": "计网 2026春-01班",
                        "sku_id": 88991,
                        "term": "202601",
                        "teacher": {
                          "name": "李教授",
                          "avatar": "//thirdwx.qlogo.cn/mmopen/teacher_li.jpg"
                        },
                        "course": {
                          "id": 98765,
                          "name": "计算机网络"
                        }
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val coursesRes = client.fetchCourses()
        assertTrue(coursesRes is RainApiResult.Success)
        val courses = (coursesRes as RainApiResult.Success).data
        assertEquals(1, courses.size)
        assertEquals("13522533", courses[0].classroomId)
        assertEquals("计算机网络", courses[0].name)
        assertEquals("李教授", courses[0].teacher)
        assertEquals("https://thirdwx.qlogo.cn/mmopen/teacher_li.jpg", courses[0].teacherAvatarUrl)
        assertEquals("计网 2026春-01班", courses[0].className)
        assertEquals("2026 春季学期", courses[0].termName)

        // 2. On-lesson detection
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "code": 0,
                  "data": {
                    "onLessonClassrooms": [
                      {
                        "classroomId": 13522533,
                        "lessonId": 776655,
                        "courseName": "计算机网络",
                        "status": 1
                      },
                      {
                        "classroomId": 999999,
                        "lessonId": 112233,
                        "courseName": "已下课课程",
                        "status": 0
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val liveRes = client.fetchOnLessonSessions(courses)
        assertTrue(liveRes is RainApiResult.Success)
        val sessions = (liveRes as RainApiResult.Success).data
        assertEquals(1, sessions.size)
        assertEquals("776655", sessions[0].lessonId)
        assertEquals("李教授", sessions[0].teacher)

        // 3. Course learn logs (type=2 class card & type=14 history lesson)
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "errcode": 0,
                  "data": {
                    "prev_id": -1,
                    "activities": [
                      {
                        "courseware_id": "556677",
                        "type": 2,
                        "title": "第 3 章 TCP 拥塞控制",
                        "count": 24,
                        "create_time": 1759990000
                      },
                      {
                        "courseware_id": "889900",
                        "type": 14,
                        "title": "10月10日实时课堂",
                        "count": 32,
                        "create_time": 1759900000
                      },
                      {
                        "courseware_id": "111",
                        "type": 4,
                        "title": "作业应被课件列表过滤"
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val decksRes = client.fetchCourseDecks(courses[0])
        assertTrue(decksRes is RainApiResult.Success)
        val decks = (decksRes as RainApiResult.Success).data
        assertEquals(2, decks.size)
        val classCard = decks.first { it.source == DeckSource.CLASS_CARD }
        assertEquals("556677", classCard.remoteCardId)
        assertEquals(24, classCard.pageCount)

        // 3b. Learn logs bundle distinguishes 课堂(14), 课件(2), 试卷(4), 考试(5), 公告(15)
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "errcode": 0,
                  "data": {
                    "activities": [
                      {
                        "activity_id": "9001",
                        "type": 15,
                        "title": "关于期中实验的通知",
                        "create_time": 1759995000
                      },
                      {
                        "activity_id": "9002",
                        "type": 5,
                        "title": "计算机网络期中考试",
                        "create_time": 1759994000
                      },
                      {
                        "activity_id": "9003",
                        "type": 4,
                        "title": "传输层练习试卷",
                        "create_time": 1759993000
                      },
                      {
                        "courseware_id": "556677",
                        "type": 2,
                        "title": "第 3 章 TCP 拥塞控制",
                        "count": 24,
                        "create_time": 1759990000
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val bundleRes = client.fetchCourseRecentActivityBundle(courses[0])
        assertTrue(bundleRes is RainApiResult.Success)
        val bundle = (bundleRes as RainApiResult.Success).data
        assertEquals(4, bundle.feedItems.size)
        assertEquals(FeedKind.ANNOUNCEMENT, bundle.feedItems[0].kind)
        assertEquals(FeedKind.EXAM, bundle.feedItems[1].kind)
        assertEquals(FeedKind.PAPER, bundle.feedItems[2].kind)
        assertEquals(FeedKind.COURSEWARE, bundle.feedItems[3].kind)
        assertEquals(1, bundle.decks.size)

        // 4. Class card detlist slides (type=2 pure JSON HD URLs)
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "errcode": 0,
                  "data": {
                    "Slides": [
                      {
                        "Index": 1,
                        "Cover": "//yangtse-oplat.xuetangx.com/slide_1.jpg",
                        "Width": 1920,
                        "Height": 1080,
                        "Shapes": [
                          {
                            "Paragraphs": [
                              {
                                "Lines": [
                                  { "Texts": [{ "Text": "3.1 拥塞窗口 cwnd" }] }
                                ]
                              }
                            ]
                          }
                        ]
                      },
                      {
                        "Index": 2,
                        "Cover": "http://yangtse-oplat.xuetangx.com/slide_2.jpg",
                        "Problem": { "ProblemID": "p_9001", "Body": "快重传需要几个冗余 ACK？" }
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val slidesRes = client.fetchClassCardSlides(classCard)
        assertTrue(slidesRes is RainApiResult.Success)
        val slides = (slidesRes as RainApiResult.Success).data
        assertEquals(2, slides.size)
        assertEquals("https://yangtse-oplat.xuetangx.com/slide_1.jpg", slides[0].imageUrl)
        assertEquals("3.1 拥塞窗口 cwnd", slides[0].title)
        assertEquals("https://yangtse-oplat.xuetangx.com/slide_2.jpg", slides[1].imageUrl)
        assertTrue(slides[1].hasProblem)
        assertEquals("p_9001", slides[1].problemId)
    }

    @Test
    fun multiAccountCookiePartitionsStayIsolated() {
        val idA = "changjiang.yuketang.cn:1001"
        val idB = "changjiang.yuketang.cn:2002"
        store.saveCredentials(
            PersistentCookieJar.buildCredentialsFromCapture(
                accountId = idA,
                capture = WebLoginCapture(RainHost.CHANGJIANG, "sessionid=sess_A; csrftoken=csrf_A"),
                nowMs = fakeNowMs,
            ),
        )
        store.saveCredentials(
            PersistentCookieJar.buildCredentialsFromCapture(
                accountId = idB,
                capture = WebLoginCapture(RainHost.CHANGJIANG, "sessionid=sess_B; csrftoken=csrf_B"),
                nowMs = fakeNowMs,
            ),
        )

        store.setActiveAccountId(idA)
        client.onActiveAccountChanged()
        assertEquals("sess_A", client.cookieJar.getCookieValue("sessionid"))

        store.setActiveAccountId(idB)
        client.onActiveAccountChanged()
        assertEquals("sess_B", client.cookieJar.getCookieValue("sessionid"))
        assertNotNull(store.loadCredentials(idA))
    }

    @Test
    fun fetchesHistoryLessonSlidesViaSummaryAndLessonafterFallback() = runTest {
        activateTestAccount()
        val historyDeck = com.rainclass.pro.core.model.CoursewareDeck(
            id = "99001_history_archive_882233",
            courseId = "99001",
            classroomId = "99001",
            courseName = "微积分 (A)",
            title = "第 3 章 中值定理历史课堂",
            pageCount = 0,
            problemCount = 0,
            source = DeckSource.HISTORY_ARCHIVE,
            badge = "历史归档",
            remoteCardId = "882233",
        )

        // Path A: /api/v3/lesson-summary/student returns presentation IDs -> /lesson-summary/student/presentation returns slides
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "code": 0,
                  "data": {
                    "presentations": [
                      { "id": "pres_hist_01", "title": "第 3 章 讲义" }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "code": 0,
                  "data": {
                    "slides": [
                      {
                        "index": 1,
                        "cover": "//yangtse-oplat.xuetangx.com/hist_1.jpg",
                        "width": 1920,
                        "height": 1080,
                        "shapes": [{ "text": "3.1 罗尔中值定理" }]
                      },
                      {
                        "index": 2,
                        "cover": "https://yangtse-oplat.xuetangx.com/hist_2.jpg",
                        "problem": { "problemId": "hp_01", "body": "验证罗尔定理条件" }
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val resA = client.fetchHistoryLessonSlides(historyDeck)
        assertTrue(resA is RainApiResult.Success)
        val slidesA = (resA as RainApiResult.Success).data
        assertEquals(2, slidesA.size)
        assertEquals("https://yangtse-oplat.xuetangx.com/hist_1.jpg", slidesA[0].imageUrl)
        assertEquals("3.1 罗尔中值定理", slidesA[0].title)
        assertTrue(slidesA[1].hasProblem)
        assertEquals("hp_01", slidesA[1].problemId)

        // Path B: summary endpoint 404 -> falls back cleanly to /v2/api/web/lessonafter/{id}/presentation
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"code": 404, "msg": "not found"}"""))
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "errcode": 0,
                  "data": {
                    "Slides": [
                      {
                        "Index": 1,
                        "Cover": "//yangtse-oplat.xuetangx.com/after_1.jpg",
                        "Width": 1600,
                        "Height": 900
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        val resB = client.fetchHistoryLessonSlides(historyDeck)
        assertTrue(resB is RainApiResult.Success)
        val slidesB = (resB as RainApiResult.Success).data
        assertEquals(1, slidesB.size)
        assertEquals("https://yangtse-oplat.xuetangx.com/after_1.jpg", slidesB[0].imageUrl)
    }

    private fun activateTestAccount() {
        val accountId = "changjiang.yuketang.cn:40001"
        val creds = PersistentCookieJar.buildCredentialsFromCapture(
            accountId = accountId,
            capture = WebLoginCapture(
                host = RainHost.CHANGJIANG,
                rawCookieHeader = "sessionid=live_sess; csrftoken=csrf_test_token; uv_id=9901",
            ),
            nowMs = fakeNowMs,
        )
        store.saveCredentials(creds)
        store.setActiveAccountId(accountId)
        client.onActiveAccountChanged()
    }
}

private class FakeAccountAuthStore : AccountAuthStore {
    private var activeId: String? = null
    private val map = LinkedHashMap<String, AccountCredentials>()

    override fun getActiveAccountId(): String? = activeId
    override fun setActiveAccountId(accountId: String?) {
        activeId = accountId
    }
    override fun loadCredentials(accountId: String): AccountCredentials? = map[accountId]
    override fun saveCredentials(credentials: AccountCredentials) {
        map[credentials.accountId] = credentials
    }
    override fun clearCredentials(accountId: String) {
        map.remove(accountId)
        if (activeId == accountId) activeId = null
    }
    override fun loadAllAccountIds(): Set<String> = map.keys.toSet()
}
