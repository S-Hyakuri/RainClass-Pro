package com.rainclass.pro.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProblemTimingTest {

    @Test
    fun normalizeTimestampHandlesSecondsAndMillis() {
        assertEquals(1_700_000_000_000L, ProblemTiming.normalizeTimestampMs(1_700_000_000L))
        assertEquals(1_700_000_000_123L, ProblemTiming.normalizeTimestampMs(1_700_000_000_123L))
        assertNull(ProblemTiming.normalizeTimestampMs(0L))
        assertNull(ProblemTiming.normalizeTimestampMs(null))
    }

    @Test
    fun deadlineAndServerClockOffsetWorkAccurately() {
        val unlockedAt = 1_000_000L
        val deadline = ProblemTiming.deadlineFromLimitMs(unlockedAt, 60)
        assertEquals(1_060_000L, deadline)

        // Local clock is 10s behind server -> serverNow = 1_045_000 -> 15s remaining
        val remaining = ProblemTiming.remainingSeconds(
            deadlineMs = deadline,
            localNowMs = 1_035_000L,
            serverClockOffsetMs = 10_000L,
        )
        assertEquals(15, remaining)
        assertFalse(ProblemTiming.isExpired(deadline, 1_035_000L, 10_000L))
        assertTrue(ProblemTiming.isExpired(deadline, 1_055_000L, 10_000L))
    }

    @Test
    fun visualStyleRegistryIncludesAllFiveThemesWithM3Default() {
        assertEquals(5, AppVisualStyle.entries.size)
        assertEquals(AppVisualStyle.MATERIAL_3_EXPRESSIVE, AppVisualStyle.DEFAULT)
        assertTrue(AppVisualStyle.MATERIAL_3_EXPRESSIVE.isAvailableNow)
        assertEquals(5, AppVisualStyle.entries.count { it.isAvailableNow })
    }

    @Test
    fun matchesSubmittedDraftWorksAcrossAllSixQuestionTypes() {
        fun baseSession(problem: ClassroomProblem) = LiveClassSession(
            sessionId = "s1",
            courseId = "c1",
            courseName = "高等数学",
            teacher = "张教授",
            accentHex = 0xFF2555D4,
            slides = listOf(SlideItem(id = "sl1", pageIndex = 1, title = "P1", subtitle = "", hasProblem = true, problemId = problem.problemId)),
            totalSlideCount = 1,
            teacherSlidePage = 1,
            hasActiveProblem = true,
            activeProblem = problem,
            problems = listOf(problem),
        )

        // 1. SINGLE
        val singleProb = ClassroomProblem(
            problemId = "p_single",
            slideIndex = 1,
            type = QuestionType.SINGLE,
            score = 2.0,
            body = "单选",
            options = listOf(ProblemOption("A", "Opt A"), ProblemOption("B", "Opt B")),
            unlockedAtMs = 1_000_000L,
            limitSeconds = 60,
            submittedAnswer = listOf("B"),
        )
        assertTrue(baseSession(singleProb).copy(selectedOption = "B").matchesSubmittedDraft(singleProb))
        assertFalse(baseSession(singleProb).copy(selectedOption = "A").matchesSubmittedDraft(singleProb))

        // 2. MULTIPLE (order-independent)
        val multiProb = singleProb.copy(
            problemId = "p_multi",
            type = QuestionType.MULTIPLE,
            submittedAnswer = listOf("C", "A"),
        )
        assertTrue(baseSession(multiProb).copy(selectedOptions = setOf("A", "C")).matchesSubmittedDraft(multiProb))
        assertFalse(baseSession(multiProb).copy(selectedOptions = setOf("A")).matchesSubmittedDraft(multiProb))

        // 3. JUDGE (protocol "true"/"false" matches UI "T"/"正确" & "F"/"错误")
        val judgeProb = singleProb.copy(
            problemId = "p_judge",
            type = QuestionType.JUDGE,
            submittedAnswer = listOf("true"),
        )
        assertTrue(baseSession(judgeProb).copy(selectedOption = "true").matchesSubmittedDraft(judgeProb))
        assertTrue(baseSession(judgeProb).copy(selectedOption = "正确").matchesSubmittedDraft(judgeProb))
        assertFalse(baseSession(judgeProb).copy(selectedOption = "false").matchesSubmittedDraft(judgeProb))

        // 4. VOTE
        val voteProb = singleProb.copy(
            problemId = "p_vote",
            type = QuestionType.VOTE,
            submittedAnswer = listOf("A"),
        )
        assertTrue(baseSession(voteProb).copy(selectedOption = "A").matchesSubmittedDraft(voteProb))
        assertFalse(baseSession(voteProb).copy(selectedOption = "B").matchesSubmittedDraft(voteProb))

        // 5. FILL (multi-blank trimming & positional order)
        val fillProb = singleProb.copy(
            problemId = "p_fill",
            type = QuestionType.FILL,
            blankCount = 2,
            submittedAnswer = listOf("2", "pi"),
        )
        assertTrue(baseSession(fillProb).copy(fillBlankInputs = listOf(" 2 ", "pi")).matchesSubmittedDraft(fillProb))
        assertFalse(baseSession(fillProb).copy(fillBlankInputs = listOf("pi", "2")).matchesSubmittedDraft(fillProb))

        // 6. SUBJECTIVE
        val subjProb = singleProb.copy(
            problemId = "p_subj",
            type = QuestionType.SUBJECTIVE,
            submittedAnswer = listOf("利用罗尔定理可证"),
        )
        assertTrue(baseSession(subjProb).copy(subjectiveInput = "  利用罗尔定理可证 ").matchesSubmittedDraft(subjProb))
        assertFalse(baseSession(subjProb).copy(subjectiveInput = "利用拉格朗日中值定理").matchesSubmittedDraft(subjProb))
    }
}
