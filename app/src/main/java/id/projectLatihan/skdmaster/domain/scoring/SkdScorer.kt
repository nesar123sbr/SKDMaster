package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory

data class TkpBreakdown(
    val totalQuestions: Int,
    val answeredCount: Int,
    val emptyCount: Int,
    val score5Count: Int,
    val score3To4Count: Int,
    val score1To2Count: Int,
    val averageScore: Double,
)

data class SubCategoryScoreStats(
    val subCategory: SubCategory,
    val totalQuestions: Int,
    val correctOrBestCount: Int,
    val wrongOrSuboptimalCount: Int,
    val emptyCount: Int,
    val scoreEarned: Int,
    val maxPossibleScore: Int,
)

data class AttemptScoreSummary(
    val scoreTwk: Int,
    val scoreTiu: Int,
    val scoreTkp: Int,
    val totalScore: Int,
    val twkCorrect: Int,
    val twkWrong: Int,
    val twkEmpty: Int,
    val tiuCorrect: Int,
    val tiuWrong: Int,
    val tiuEmpty: Int,
    val tkpBreakdown: TkpBreakdown,
    val passed: Boolean,
    val passedTwk: Boolean,
    val passedTiu: Boolean,
    val passedTkp: Boolean,
    val passedTotal: Boolean,
    val thresholdEvaluated: Boolean = true,
    val subCategoryStats: List<SubCategoryScoreStats>,
    val totalTimeSpentMs: Long,
)

object SkdScorer {

    fun isFullSkdAttempt(
        items: List<AttemptItemRecord>,
        config: SkdConfig? = null,
    ): Boolean {
        val expectedTotal = config?.totalQuestions ?: 110
        if (items.size != expectedTotal) return false
        val counts = items.groupingBy { it.resolved.category }.eachCount()
        return if (config != null) {
            config.categories.all { rule -> (counts[rule.category] ?: 0) == rule.questionCount }
        } else {
            (counts[TestCategory.TWK] ?: 0) == 30 &&
                (counts[TestCategory.TIU] ?: 0) == 35 &&
                (counts[TestCategory.TKP] ?: 0) == 45
        }
    }

    fun scoreAttempt(
        items: List<AttemptItemRecord>,
        thresholdRule: ThresholdRule,
        evaluateThresholds: Boolean = true,
    ): AttemptScoreSummary {
        var scoreTwk = 0
        var scoreTiu = 0
        var scoreTkp = 0

        var twkCorrect = 0
        var twkWrong = 0
        var twkEmpty = 0

        var tiuCorrect = 0
        var tiuWrong = 0
        var tiuEmpty = 0

        var tkpTotal = 0
        var tkpAnswered = 0
        var tkpEmpty = 0
        var tkp5 = 0
        var tkp34 = 0
        var tkp12 = 0

        var totalTimeMs = 0L

        for (item in items) {
            totalTimeMs += item.timeSpentMs.coerceAtLeast(0L)
            val earned = item.resolved.scoreForOption(item.selectedOptionId)
            val answered = item.selectedOptionId != null
            when (item.resolved.category) {
                TestCategory.TWK -> {
                    scoreTwk += earned
                    when {
                        !answered -> twkEmpty++
                        earned >= item.resolved.maxOptionScore && earned > 0 -> twkCorrect++
                        else -> twkWrong++
                    }
                }
                TestCategory.TIU -> {
                    scoreTiu += earned
                    when {
                        !answered -> tiuEmpty++
                        earned >= item.resolved.maxOptionScore && earned > 0 -> tiuCorrect++
                        else -> tiuWrong++
                    }
                }
                TestCategory.TKP -> {
                    tkpTotal++
                    scoreTkp += earned
                    if (!answered) {
                        tkpEmpty++
                    } else {
                        tkpAnswered++
                        when (earned) {
                            5 -> tkp5++
                            3, 4 -> tkp34++
                            1, 2 -> tkp12++
                        }
                    }
                }
            }
        }

        val total = scoreTwk + scoreTiu + scoreTkp
        val thresholdEvaluated = evaluateThresholds && thresholdRule.hasFixedThresholds
        val passedTwk = thresholdEvaluated && (thresholdRule.minTwk?.let { scoreTwk >= it } ?: true)
        val passedTiu = thresholdEvaluated && (thresholdRule.minTiu?.let { scoreTiu >= it } ?: true)
        val passedTkp = thresholdEvaluated && (thresholdRule.minTkp?.let { scoreTkp >= it } ?: true)
        val passedTotal = thresholdEvaluated && (thresholdRule.minTotal?.let { total >= it } ?: true)
        val passed = thresholdEvaluated && passedTwk && passedTiu && passedTkp && passedTotal

        val tkpAvg = if (tkpTotal > 0) scoreTkp.toDouble() / tkpTotal.toDouble() else 0.0

        val subStats = items
            .groupBy { it.resolved.subCategory }
            .entries
            .sortedBy { it.key.ordinal }
            .map { (sub, subItems) ->
                var best = 0
                var wrong = 0
                var empty = 0
                var earnedSum = 0
                var maxSum = 0
                for (si in subItems) {
                    val earned = si.resolved.scoreForOption(si.selectedOptionId)
                    val maxOpt = si.resolved.maxOptionScore
                    earnedSum += earned
                    maxSum += maxOpt
                    when {
                        si.selectedOptionId == null -> empty++
                        earned >= maxOpt && earned > 0 -> best++
                        else -> wrong++
                    }
                }
                SubCategoryScoreStats(
                    subCategory = sub,
                    totalQuestions = subItems.size,
                    correctOrBestCount = best,
                    wrongOrSuboptimalCount = wrong,
                    emptyCount = empty,
                    scoreEarned = earnedSum,
                    maxPossibleScore = maxSum,
                )
            }

        return AttemptScoreSummary(
            scoreTwk = scoreTwk,
            scoreTiu = scoreTiu,
            scoreTkp = scoreTkp,
            totalScore = total,
            twkCorrect = twkCorrect,
            twkWrong = twkWrong,
            twkEmpty = twkEmpty,
            tiuCorrect = tiuCorrect,
            tiuWrong = tiuWrong,
            tiuEmpty = tiuEmpty,
            tkpBreakdown = TkpBreakdown(
                totalQuestions = tkpTotal,
                answeredCount = tkpAnswered,
                emptyCount = tkpEmpty,
                score5Count = tkp5,
                score3To4Count = tkp34,
                score1To2Count = tkp12,
                averageScore = tkpAvg,
            ),
            passed = passed,
            passedTwk = passedTwk,
            passedTiu = passedTiu,
            passedTkp = passedTkp,
            passedTotal = passedTotal,
            thresholdEvaluated = thresholdEvaluated,
            subCategoryStats = subStats,
            totalTimeSpentMs = totalTimeMs,
        )
    }
}
