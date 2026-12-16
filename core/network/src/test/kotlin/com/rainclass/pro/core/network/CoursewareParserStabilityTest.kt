package com.rainclass.pro.core.network

import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoursewareParserStabilityTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun normalizeUniqueSlidesDeduplicatesRepeatedIndicesAndIdsWithoutDroppingSlides() {
        val raw = listOf(
            SlideItem(id = "deck_p1", pageIndex = 1, title = "第 1 页", subtitle = "", imageUrl = "https://img/1a.png"),
            SlideItem(id = "deck_p1", pageIndex = 1, title = "第 1 页重复", subtitle = "", imageUrl = "https://img/1b.png"),
            SlideItem(id = "", pageIndex = 0, title = "无页码页", subtitle = "", imageUrl = "https://img/0.png"),
            SlideItem(id = "deck_p2", pageIndex = 2, title = "第 2 页", subtitle = "", imageUrl = "https://img/2.png"),
        )

        val normalized = ChangjiangResponseParser.normalizeUniqueSlides("deck", raw)
        assertEquals(4, normalized.size)
        assertEquals("Every slide must have a unique Compose/Room ID", 4, normalized.map { it.id }.toSet().size)
        assertEquals("Every slide must have a unique positive pageIndex", 4, normalized.map { it.pageIndex }.toSet().size)
        assertTrue(normalized.all { it.pageIndex >= 1 && it.id.isNotBlank() })
    }

    @Test
    fun parsePresentationFetchHandlesDuplicateSlideIndicesAndEmptyPayloadsSafely() {
        val dupPayload = json.parseToJsonElement(
            """
            {
              "code": 0,
              "data": {
                "id": "pres_99",
                "title": "离散数学课件",
                "slides": [
                  { "index": 1, "cover": "//img.yuketang.cn/s1.png" },
                  { "index": 1, "cover": "//img.yuketang.cn/s1_dup.png" },
                  { "index": 0, "cover": "//img.yuketang.cn/s0.png" }
                ]
              }
            }
            """.trimIndent(),
        )
        val snapshot = ChangjiangResponseParser.parsePresentationFetch(
            root = dupPayload,
            lessonId = "lesson_1",
            classroomId = "polygenelubricants", // hashCode == Int.MIN_VALUE -> tests accentColorForKey overflow fix!
            courseName = "离散数学",
            presentationId = "pres_99",
            host = RainHost.CHANGJIANG,
        )
        assertEquals(3, snapshot.slides.size)
        assertEquals(3, snapshot.slides.map { it.id }.toSet().size)
        assertEquals(3, snapshot.slides.map { it.pageIndex }.toSet().size)

        val emptySnapshot = ChangjiangResponseParser.parsePresentationFetch(
            root = json.parseToJsonElement("""{"code":0,"data":{}}"""),
            lessonId = "lesson_empty",
            classroomId = "cls_empty",
            courseName = "空课件",
            presentationId = "pres_empty",
            host = RainHost.CHANGJIANG,
        )
        assertTrue(emptySnapshot.slides.isEmpty())
    }
}
