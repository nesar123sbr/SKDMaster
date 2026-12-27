package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.LiveTestTrendPoint
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.SubCategoryPerformance
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessCalculatorTest {

    private fun pt(idx: Int, twk: Int, tiu: Int, tkp: Int) = LiveTestTrendPoint(
        attemptId = "lt-$idx",
        title = "Try Out #$idx",
        timestampMs = idx * 1_000L,
        scoreTwk = twk,
        scoreTiu = tiu,
        scoreTkp = tkp,
        total = twk + tiu + tkp,
        passed = true,
        profile = ThresholdProfile.UMUM,
        thresholdTotalLine = 311,
    )

    @Test
    fun readyRequiresLastThreeFullTryOutsAllMeetingEveryTarget() {
        assertFalse(ReadinessCalculator.evaluateReadiness(listOf(pt(1, 120, 145, 200), pt(2, 120, 145, 200))).isReady)
        // High total 450, but TWK=105 < 110 -> NOT ready!
        val componentMiss = listOf(
            pt(1, 120, 145, 200),
            pt(2, 120, 145, 200),
            pt(3, 105, 145, 200),
        )
        val rMiss = ReadinessCalculator.evaluateReadiness(componentMiss)
        assertFalse(rMiss.isReady)
        assertEquals(5, rMiss.latestTwkGapToTarget)

        val ready = ReadinessCalculator.evaluateReadiness(
            listOf(pt(1, 100, 120, 180), pt(2, 110, 135, 195), pt(3, 115, 140, 200), pt(4, 120, 145, 205)),
        )
        assertTrue(ready.isReady)
        assertFalse(ready.summaryMessage.contains("jaminan lulus", ignoreCase = true))
        assertTrue(ready.summaryMessage.contains("belum tentu lulus", ignoreCase = true))
    }

    @Test
    fun slowReportFlagsSubCategoriesOver54SecondsSortedDescending() {
        val fast = SubCategoryPerformance(TestCategory.TWK, SubCategory.NASIONALISME, 10, 10, 0, 8, 2, 40, 50, 32.0)
        val slow1 = SubCategoryPerformance(TestCategory.TIU, SubCategory.SOAL_CERITA, 10, 10, 0, 6, 4, 30, 50, 88.5)
        val slow2 = SubCategoryPerformance(TestCategory.TIU, SubCategory.ANALITIS, 10, 10, 0, 7, 3, 35, 50, 65.0)
        val report = ReadinessCalculator.buildSlowReport(listOf(fast, slow2, slow1))
        assertEquals(listOf(SubCategory.SOAL_CERITA, SubCategory.ANALITIS), report.items.map { it.subCategory })
    }

    @Test
    fun compareAnswerOrderSplitsFirstAndSecondHalves() {
        fun item(pos: Int, order: Int, correct: Boolean, sec: Long) = AttemptItemRecord(
            id = "att#$pos",
            attemptId = "att",
            position = pos,
            questionId = "q-$pos",
            seed = 1L,
            resolved = ResolvedQuestion(
                questionId = "q-$pos",
                kind = QuestionKind.STATIC,
                category = TestCategory.TWK,
                subCategory = SubCategory.NASIONALISME,
                difficulty = 2,
                stem = "s",
                options = listOf(ResolvedOption("a", "A", 5), ResolvedOption("b", "B", 0)),
                explanation = "e",
            ),
            selectedOptionId = if (correct) "a" else "b",
            scoreEarned = if (correct) 5 else 0,
            flagged = false,
            timeSpentMs = sec * 1_000L,
            answeredAt = order * 1_000L,
            answerOrderIndex = order,
        )

        assertNull(ReadinessCalculator.compareAnswerOrder(listOf(item(0, 0, true, 30), item(1, 1, false, 40))))
        val comp = ReadinessCalculator.compareAnswerOrder(
            listOf(
                item(0, 2, false, 80),
                item(1, 0, true, 20),
                item(2, 3, false, 60),
                item(3, 1, true, 40),
            ),
        )
        assertNotNull(comp)
        assertEquals(100.0, comp!!.firstHalf.scoreRatioPercent, 0.01)
        assertEquals(30.0, comp.firstHalf.avgTimeSeconds, 0.01)
        assertEquals(0.0, comp.secondHalf.scoreRatioPercent, 0.01)
        assertEquals(70.0, comp.secondHalf.avgTimeSeconds, 0.01)
    }
}
