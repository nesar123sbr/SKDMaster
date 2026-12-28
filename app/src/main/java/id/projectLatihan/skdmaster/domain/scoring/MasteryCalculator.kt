package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.domain.model.AnswerConfidence
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlin.math.roundToInt

/**
 * Target nilai V4 bagian 3 (bukan jaminan lulus):
 * Total >= 440 dari 550 (TWK >= 110/150, TIU >= 135/175, TKP >= 195/225).
 */
object SkdTargets {
    const val TARGET_TWK = 110
    const val TARGET_TIU = 135
    const val TARGET_TKP = 195
    const val TARGET_TOTAL = 440

    const val MAX_TWK = 150
    const val MAX_TIU = 175
    const val MAX_TKP = 225

    fun targetRatioFor(category: TestCategory): Double = when (category) {
        TestCategory.TWK -> TARGET_TWK.toDouble() / MAX_TWK
        TestCategory.TIU -> TARGET_TIU.toDouble() / MAX_TIU
        TestCategory.TKP -> TARGET_TKP.toDouble() / MAX_TKP
    }

    fun categoryWeight(category: TestCategory): Double = when (category) {
        TestCategory.TWK -> MAX_TWK.toDouble()
        TestCategory.TIU -> MAX_TIU.toDouble()
        TestCategory.TKP -> MAX_TKP.toDouble()
    }
}

data class FirstSeenAnswerSample(
    val exposureKey: String,
    val category: TestCategory,
    val subCategory: SubCategory,
    val scoreEarned: Int,
    val maxScore: Int,
    val confidence: AnswerConfidence?,
    val answeredAtEpochMs: Long,
)

data class SubCategoryMastery(
    val category: TestCategory,
    val subCategory: SubCategory,
    val firstSeenCount: Int,
    val masteredCount: Int,
    val guessedCount: Int,
    val scoreEarned: Int,
    val maxScore: Int,
) {
    /** 0..100; answers marked TEBAK do NOT count toward masteredCount/masteryRatio! */
    val masteryRatio: Double
        get() = if (maxScore <= 0) 0.0 else (scoreEarned.toDouble() / maxScore.toDouble()).coerceIn(0.0, 1.0)

    val masteryPercent: Int
        get() = (masteryRatio * 100.0).roundToInt()
}

data class MasteryMap(
    val bySubCategory: Map<SubCategory, SubCategoryMastery> = emptyMap(),
    val totalFirstSeen: Int = 0,
    val totalGuessedExcluded: Int = 0,
) {
    fun masteryFor(sub: SubCategory): SubCategoryMastery? = bySubCategory[sub]
    val hasDiagnosticData: Boolean get() = totalFirstSeen > 0
}

/**
 * Pure-Kotlin mastery map calculator (TUGAS V4 Section 11):
 * - Counts ONLY the earliest answered appearance per exposureKey (never inflated by repeats!).
 * - Any answer tagged [AnswerConfidence.TEBAK] does NOT earn mastery credit (counts as 0 scoreEarned
 *   in mastery numerator while keeping maxScore in denominator so lucky guesses stay honest).
 */
object MasteryCalculator {

    fun calculate(samples: List<FirstSeenAnswerSample>): MasteryMap {
        if (samples.isEmpty()) return MasteryMap()
        // Keep strictly the earliest answered occurrence per exposureKey
        val earliestByKey = LinkedHashMap<String, FirstSeenAnswerSample>()
        for (sample in samples.sortedBy { it.answeredAtEpochMs }) {
            if (sample.exposureKey.isBlank()) continue
            if (sample.exposureKey !in earliestByKey) {
                earliestByKey[sample.exposureKey] = sample
            }
        }

        val grouped = earliestByKey.values.groupBy { it.subCategory }
        var totalGuessed = 0
        val out = LinkedHashMap<SubCategory, SubCategoryMastery>()
        for ((sub, items) in grouped) {
            val cat = items.first().category
            var earned = 0
            var maxTotal = 0
            var mastered = 0
            var guessed = 0
            for (item in items) {
                val isGuess = item.confidence == AnswerConfidence.TEBAK
                maxTotal += item.maxScore.coerceAtLeast(1)
                if (isGuess) {
                    guessed++
                    totalGuessed++
                } else {
                    earned += item.scoreEarned.coerceIn(0, item.maxScore.coerceAtLeast(1))
                    if (item.scoreEarned >= item.maxScore && item.maxScore > 0) mastered++
                }
            }
            out[sub] = SubCategoryMastery(
                category = cat,
                subCategory = sub,
                firstSeenCount = items.size,
                masteredCount = mastered,
                guessedCount = guessed,
                scoreEarned = earned,
                maxScore = maxTotal,
            )
        }
        return MasteryMap(
            bySubCategory = out,
            totalFirstSeen = earliestByKey.size,
            totalGuessedExcluded = totalGuessed,
        )
    }
}

data class TodayPlan(
    val daysUntilExam: Long?,
    val recommendedQuestionCount: Int,
    val focusSubCategories: List<SubCategory>,
    val recommendTryOut: Boolean,
    val isLightReviewHMinus1: Boolean,
    val subtitle: String,
)

/**
 * Generates the daily mixed high-yield plan behind "Latihan Hari Ini" (TUGAS V4 Section 11):
 * - Ranks subcategories by `(targetRatio - masteryRatio) * categoryWeight`.
 * - H-1 -> light 10-question review.
 * - H-2..H-14 -> 20-question mixed drill + recommends full Try Out.
 * - H-15+ -> 15-question high-yield mixed drill.
 */
object TodayPlanCalculator {

    private fun balancedPick(
        scored: List<Pair<SubCategory, Double>>,
        perCategory: Int,
    ): List<SubCategory> = buildList {
        for (cat in TestCategory.entries) {
            addAll(scored.filter { it.first.category == cat }.take(perCategory).map { it.first })
        }
    }

    fun build(
        masteryMap: MasteryMap,
        daysUntilExam: Long?,
        activeSubCategories: List<SubCategory>,
        subCategoryQuotas: Map<SubCategory, Int> = emptyMap(),
    ): TodayPlan {
        val scored = activeSubCategories.map { sub ->
            val current = masteryMap.masteryFor(sub)?.masteryRatio ?: 0.0
            val gap = (SkdTargets.targetRatioFor(sub.category) - current).coerceAtLeast(0.05)
            val weight = subCategoryQuotas[sub]?.toDouble()?.coerceAtLeast(1.0)
                ?: SkdTargets.categoryWeight(sub.category)
            sub to (gap * weight)
        }.sortedByDescending { it.second }

        if (daysUntilExam != null && daysUntilExam == 0L) {
            return TodayPlan(
                daysUntilExam = daysUntilExam,
                recommendedQuestionCount = 6,
                focusSubCategories = balancedPick(scored, 2).ifEmpty { activeSubCategories.take(6) },
                recommendTryOut = false,
                isLightReviewHMinus1 = true,
                subtitle = "Hari ujian: ulasan sangat ringan 6 soal campuran. Tetap tenang dan percaya diri.",
            )
        }
        if (daysUntilExam != null && daysUntilExam == 1L) {
            return TodayPlan(
                daysUntilExam = daysUntilExam,
                recommendedQuestionCount = 10,
                focusSubCategories = balancedPick(scored, 2).ifEmpty { activeSubCategories.take(6) },
                recommendTryOut = false,
                isLightReviewHMinus1 = true,
                subtitle = "H-1: ulasan ringan 10 soal campuran (TWK/TIU/TKP) untuk menjaga ritme.",
            )
        }

        // Cross-category high-yield priority with minimum balance across TWK, TIU, and TKP
        val focus = (balancedPick(scored, 2)).ifEmpty { activeSubCategories.take(6) }

        val recommendTryOut = daysUntilExam != null && daysUntilExam in 2L..21L
        val count = when {
            daysUntilExam != null && daysUntilExam in 2L..14L -> 20
            else -> 15
        }
        val dayPrefix = daysUntilExam?.takeIf { it >= 0 }?.let { "H-$it • " } ?: ""
        val tryOutSuffix = if (recommendTryOut) " + jadwalkan Try Out penuh" else ""
        return TodayPlan(
            daysUntilExam = daysUntilExam,
            recommendedQuestionCount = count,
            focusSubCategories = focus,
            recommendTryOut = recommendTryOut,
            isLightReviewHMinus1 = false,
            subtitle = "${dayPrefix}Campuran $count soal berpotensi poin tertinggi$tryOutSuffix",
        )
    }
}
