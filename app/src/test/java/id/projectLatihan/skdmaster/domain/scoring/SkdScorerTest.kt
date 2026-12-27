package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkdScorerTest {

    private val umum = ThresholdRule(ThresholdProfile.UMUM, minTwk = 65, minTiu = 80, minTkp = 166)
    private val cumlaude = ThresholdRule(ThresholdProfile.CUMLAUDE_DIASPORA, minTiu = 85, minTotal = 311)
    private val disabilitas = ThresholdRule(ThresholdProfile.DISABILITAS_PAPUA, minTiu = 60, minTotal = 286)

    @Test
    fun maximumScoresMatchOfficialSkdLimits() {
        val items = buildList {
            repeat(30) { i -> add(makeItem("twk-$i", TestCategory.TWK, SubCategory.NASIONALISME, selectedScore = 5)) }
            repeat(35) { i -> add(makeItem("tiu-$i", TestCategory.TIU, SubCategory.BERHITUNG, selectedScore = 5)) }
            repeat(45) { i -> add(makeItem("tkp-$i", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = 5)) }
        }
        val summary = SkdScorer.scoreAttempt(items, umum)
        assertEquals(150, summary.scoreTwk)
        assertEquals(175, summary.scoreTiu)
        assertEquals(225, summary.scoreTkp)
        assertEquals(550, summary.totalScore)
        assertTrue(summary.passed)
        assertEquals(5.0, summary.tkpBreakdown.averageScore, 0.0001)
        assertEquals(45, summary.tkpBreakdown.score5Count)
    }

    @Test
    fun umumThresholdBoundaryPassAndFail() {
        // Exact boundary: TWK 65 (13*5), TIU 80 (16*5), TKP 166 (33*5 + 1*1)
        val exactItems = buildSyntheticScores(twkScore = 65, tiuScore = 80, tkpScore = 166)
        assertTrue(SkdScorer.scoreAttempt(exactItems, umum).passed)

        // TWK below by 5 (60) and by 1 (synthetic 64 via custom score)
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(64, 80, 166), umum).passed)
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(65, 79, 166), umum).passed)
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(65, 80, 165), umum).passed)
    }

    @Test
    fun cumlaudeThresholdBoundaryPassAndFail() {
        assertTrue(SkdScorer.scoreAttempt(buildExactScoreItems(60, 85, 166), cumlaude).passed) // total = 311, TIU = 85
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(59, 85, 166), cumlaude).passed) // total = 310
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(61, 84, 166), cumlaude).passed) // total = 311, TIU = 84
    }

    @Test
    fun disabilitasPapuaThresholdBoundaryPassAndFail() {
        assertTrue(SkdScorer.scoreAttempt(buildExactScoreItems(60, 60, 166), disabilitas).passed) // total = 286, TIU = 60
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(59, 60, 166), disabilitas).passed) // total = 285
        assertFalse(SkdScorer.scoreAttempt(buildExactScoreItems(61, 59, 166), disabilitas).passed) // total = 286, TIU = 59
    }

    @Test
    fun tkpDistributionAndEmptyAnswersComputedAccurately() {
        val items = listOf(
            makeItem("t1", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = 5),
            makeItem("t2", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = 4),
            makeItem("t3", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = 3),
            makeItem("t4", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = 2),
            makeItem("t5", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, selectedScore = null),
        )
        val summary = SkdScorer.scoreAttempt(items, umum)
        assertEquals(14, summary.scoreTkp)
        assertEquals(1, summary.tkpBreakdown.score5Count)
        assertEquals(2, summary.tkpBreakdown.score3To4Count)
        assertEquals(1, summary.tkpBreakdown.score1To2Count)
        assertEquals(1, summary.tkpBreakdown.emptyCount)
        assertEquals(14.0 / 5.0, summary.tkpBreakdown.averageScore, 0.0001)
    }

    @Test
    fun partialAttemptAndNoThresholdProfileDoNotEvaluateFullThresholds() {
        val twkOnly = List(30) { i -> makeItem("twk-$i", TestCategory.TWK, SubCategory.NASIONALISME, 5) }
        assertFalse(SkdScorer.isFullSkdAttempt(twkOnly))
        val partialSummary = SkdScorer.scoreAttempt(twkOnly, umum, evaluateThresholds = false)
        assertFalse(partialSummary.thresholdEvaluated)
        assertFalse(partialSummary.passed)
        assertEquals(150, partialSummary.scoreTwk)

        val full = buildList {
            repeat(30) { i -> add(makeItem("twk-$i", TestCategory.TWK, SubCategory.NASIONALISME, 5)) }
            repeat(35) { i -> add(makeItem("tiu-$i", TestCategory.TIU, SubCategory.BERHITUNG, 5)) }
            repeat(45) { i -> add(makeItem("tkp-$i", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, 5)) }
        }
        assertTrue(SkdScorer.isFullSkdAttempt(full))
        val atletRule = ThresholdRule(ThresholdProfile.OLAHRAGAWAN_BERPRESTASI)
        val atletSummary = SkdScorer.scoreAttempt(full, atletRule, evaluateThresholds = true)
        assertFalse(atletSummary.thresholdEvaluated)
        assertFalse(atletSummary.passed)
        assertEquals(550, atletSummary.totalScore)
    }

    private fun buildSyntheticScores(twkScore: Int, tiuScore: Int, tkpScore: Int): List<AttemptItemRecord> {
        val items = mutableListOf<AttemptItemRecord>()
        repeat(twkScore / 5) { items.add(makeItem("twk-$it", TestCategory.TWK, SubCategory.INTEGRITAS, 5)) }
        repeat(tiuScore / 5) { items.add(makeItem("tiu-$it", TestCategory.TIU, SubCategory.SILOGISME, 5)) }
        var rem = tkpScore
        var idx = 0
        while (rem > 0) {
            val take = rem.coerceAtMost(5)
            items.add(makeItem("tkp-$idx", TestCategory.TKP, SubCategory.PROFESIONALISME, take))
            rem -= take
            idx++
        }
        return items
    }

    private fun buildExactScoreItems(twk: Int, tiu: Int, tkp: Int): List<AttemptItemRecord> = listOf(
        makeDirectScoreItem("twk-direct", TestCategory.TWK, SubCategory.NASIONALISME, twk),
        makeDirectScoreItem("tiu-direct", TestCategory.TIU, SubCategory.BERHITUNG, tiu),
        makeDirectScoreItem("tkp-direct", TestCategory.TKP, SubCategory.PELAYANAN_PUBLIK, tkp),
    )

    private fun makeDirectScoreItem(
        id: String,
        cat: TestCategory,
        sub: SubCategory,
        score: Int,
    ): AttemptItemRecord {
        val resolved = ResolvedQuestion(
            questionId = id,
            kind = QuestionKind.STATIC,
            category = cat,
            subCategory = sub,
            difficulty = 1,
            stem = "Stem $id",
            options = listOf(ResolvedOption("opt", "Opt", score)),
            explanation = "Penjelasan",
        )
        return AttemptItemRecord(
            id = id,
            attemptId = "att-1",
            position = 0,
            questionId = id,
            seed = 1L,
            resolved = resolved,
            selectedOptionId = "opt",
            scoreEarned = score,
            flagged = false,
            timeSpentMs = 1000L,
            answeredAt = 1000L,
        )
    }

    private fun makeItem(
        id: String,
        cat: TestCategory,
        sub: SubCategory,
        selectedScore: Int?,
    ): AttemptItemRecord {
        val options = if (cat == TestCategory.TKP) {
            (1..5).map { s -> ResolvedOption("s$s", "Teks $s", s) }
        } else {
            listOf(
                ResolvedOption("s5", "Benar", 5),
                ResolvedOption("s0", "Salah", 0),
            )
        }
        val selectedId = selectedScore?.let { "s$it" }
        val resolved = ResolvedQuestion(
            questionId = id,
            kind = QuestionKind.STATIC,
            category = cat,
            subCategory = sub,
            difficulty = 1,
            stem = "Soal $id",
            options = options,
            explanation = "Pembahasan",
        )
        return AttemptItemRecord(
            id = id,
            attemptId = "att-1",
            position = 0,
            questionId = id,
            seed = 1L,
            resolved = resolved,
            selectedOptionId = selectedId,
            scoreEarned = selectedScore ?: 0,
            flagged = false,
            timeSpentMs = 500L,
            answeredAt = if (selectedId != null) 500L else null,
        )
    }
}
