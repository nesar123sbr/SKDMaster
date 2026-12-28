package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.domain.model.AnswerConfidence
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MasteryAndTodayPlanTest {

    @Test
    fun defaultExamDateIsFeb2_2027() {
        val prefs = UserPreferences()
        val expected = LocalDate.of(2027, 2, 2).toEpochDay()
        assertEquals(expected, prefs.effectiveExamDateEpochDay)
    }

    @Test
    fun masteryMapUsesOnlyFirstSeenAndExcludesGuessedAnswers() {
        val samples = listOf(
            // Same static question answered wrong first, right second -> ONLY first counts!
            FirstSeenAnswerSample("STATIC:q1", TestCategory.TWK, SubCategory.NASIONALISME, 0, 5, AnswerConfidence.YAKIN, 1_000L),
            FirstSeenAnswerSample("STATIC:q1", TestCategory.TWK, SubCategory.NASIONALISME, 5, 5, AnswerConfidence.YAKIN, 2_000L),
            // Correct answer marked TEBAK -> MUST NOT count toward mastery!
            FirstSeenAnswerSample("STATIC:q2", TestCategory.TWK, SubCategory.NASIONALISME, 5, 5, AnswerConfidence.TEBAK, 3_000L),
            // Genuine correct confident answer -> counts!
            FirstSeenAnswerSample("STATIC:q3", TestCategory.TWK, SubCategory.NASIONALISME, 5, 5, AnswerConfidence.YAKIN, 4_000L),
        )
        val map = MasteryCalculator.calculate(samples)
        val nas = map.masteryFor(SubCategory.NASIONALISME)!!
        assertEquals(3, nas.firstSeenCount)
        assertEquals(1, nas.masteredCount)
        assertEquals(1, nas.guessedCount)
        assertEquals(5, nas.scoreEarned)
        assertEquals(15, nas.maxScore)
        assertEquals(33, nas.masteryPercent)
        assertEquals(1, map.totalGuessedExcluded)
    }

    @Test
    fun todayPlanSwitchesToLightReviewOnHMinus1AndRecommendsTryOutWhenClose() {
        val subs = listOf(
            SubCategory.NASIONALISME, SubCategory.INTEGRITAS, SubCategory.BELA_NEGARA,
            SubCategory.BERHITUNG, SubCategory.DERET_ANGKA, SubCategory.SOAL_CERITA,
            SubCategory.PELAYANAN_PUBLIK, SubCategory.JEJARING_KERJA, SubCategory.PROFESIONALISME,
        )
        val h1 = TodayPlanCalculator.build(MasteryMap(), daysUntilExam = 1L, activeSubCategories = subs)
        assertTrue(h1.isLightReviewHMinus1)
        assertEquals(10, h1.recommendedQuestionCount)
        assertFalse(h1.recommendTryOut)

        val h10 = TodayPlanCalculator.build(MasteryMap(), daysUntilExam = 10L, activeSubCategories = subs)
        assertFalse(h10.isLightReviewHMinus1)
        assertEquals(20, h10.recommendedQuestionCount)
        assertTrue(h10.recommendTryOut)
        assertEquals(6, h10.focusSubCategories.size)

        // Exam day (H-0) -> very light balanced review
        val h0 = TodayPlanCalculator.build(
            masteryMap = MasteryMap(),
            daysUntilExam = 0L,
            activeSubCategories = subs,
        )
        assertTrue(h0.isLightReviewHMinus1)
        assertEquals(6, h0.recommendedQuestionCount)
        assertFalse(h0.recommendTryOut)

        // H-1 -> balanced 2 TWK + 2 TIU + 2 TKP
        assertEquals(2, h1.focusSubCategories.count { it.category == TestCategory.TWK })
        assertEquals(2, h1.focusSubCategories.count { it.category == TestCategory.TIU })
        assertEquals(2, h1.focusSubCategories.count { it.category == TestCategory.TKP })
    }
}
