package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import kotlin.random.Random

enum class QuestionSourceFilter {
    ALL,
    UNSEEN,
    WRONG_BEFORE,
    BOOKMARKED,
}

data class QuestionStatSnapshot(
    val questionId: String,
    val timesSeen: Int,
    val timesBest: Int,
    val lastSeenAt: Long,
    val lastWasWrong: Boolean,
)

data class SelectionCriteria(
    val source: QuestionSourceFilter = QuestionSourceFilter.ALL,
    val difficulties: Set<Int> = emptySet(),
    val onlyReviewed: Boolean = false,
    val boostWeakSubCategories: Boolean = false,
)

/**
 * Pure-Kotlin weighted random question selector (Spec Section 7):
 * - Excludes reportedWrong and inactive questions ALWAYS.
 * - Priority weights: unseen > lastWasWrong > older seen > seen < 7 days ago.
 * - Optional weak-subcategory boost (ONLY for Practice, NEVER for Live Test).
 * - Never duplicates questions when pool is smaller than requested count.
 */
object WeightedQuestionSelector {

    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun filterEligible(
        candidates: List<StoredQuestion>,
        statsById: Map<String, QuestionStatSnapshot>,
        bookmarkedIds: Set<String>,
        criteria: SelectionCriteria,
    ): List<StoredQuestion> {
        return candidates.filter { q ->
            if (!q.active || q.reportedWrong) return@filter false
            if (criteria.onlyReviewed && !q.reviewed) return@filter false
            if (criteria.difficulties.isNotEmpty() && q.difficulty !in criteria.difficulties) return@filter false
            val stat = statsById[q.id]
            when (criteria.source) {
                QuestionSourceFilter.ALL -> true
                QuestionSourceFilter.UNSEEN -> stat == null || stat.timesSeen == 0
                QuestionSourceFilter.WRONG_BEFORE -> stat != null && stat.lastWasWrong
                QuestionSourceFilter.BOOKMARKED -> q.id in bookmarkedIds
            }
        }
    }

    fun computeWeight(
        question: StoredQuestion,
        stat: QuestionStatSnapshot?,
        nowEpochMs: Long,
        boostWeakSubCategories: Boolean,
        subCategoryWeakness: Map<SubCategory, Double>,
    ): Double {
        val base = when {
            stat == null || stat.timesSeen == 0 -> 10.0
            stat.lastWasWrong -> {
                val ageMs = (nowEpochMs - stat.lastSeenAt).coerceAtLeast(0L)
                if (ageMs < SEVEN_DAYS_MS) 4.0 else 7.0
            }
            else -> {
                val ageMs = (nowEpochMs - stat.lastSeenAt).coerceAtLeast(0L)
                if (ageMs < SEVEN_DAYS_MS) {
                    0.5
                } else {
                    val days = ageMs.toDouble() / DAY_MS.toDouble()
                    2.0 + (days / 14.0).coerceAtMost(3.0)
                }
            }
        }
        val weaknessMultiplier = if (boostWeakSubCategories) {
            val weakness = (subCategoryWeakness[question.subCategory] ?: 0.0).coerceIn(0.0, 1.0)
            1.0 + 1.5 * weakness
        } else {
            1.0
        }
        return (base * weaknessMultiplier).coerceAtLeast(0.05)
    }

    /**
     * Weighted random ordering without replacement using injected [rng].
     * Returns at most `eligible.size` distinct items (never silently duplicates).
     */
    fun selectOrdered(
        candidates: List<StoredQuestion>,
        statsById: Map<String, QuestionStatSnapshot>,
        bookmarkedIds: Set<String>,
        criteria: SelectionCriteria,
        nowEpochMs: Long,
        subCategoryWeakness: Map<SubCategory, Double> = emptyMap(),
        maxCount: Int = Int.MAX_VALUE,
        rng: Random,
    ): List<StoredQuestion> {
        val eligible = filterEligible(candidates, statsById, bookmarkedIds, criteria)
        if (eligible.isEmpty() || maxCount <= 0) return emptyList()

        val remaining = eligible.map { q ->
            q to computeWeight(
                question = q,
                stat = statsById[q.id],
                nowEpochMs = nowEpochMs,
                boostWeakSubCategories = criteria.boostWeakSubCategories,
                subCategoryWeakness = subCategoryWeakness,
            )
        }.toMutableList()

        val target = maxCount.coerceAtMost(remaining.size)
        val picked = ArrayList<StoredQuestion>(target)
        var totalWeight = remaining.sumOf { it.second }

        repeat(target) {
            if (remaining.isEmpty()) return@repeat
            val r = rng.nextDouble() * totalWeight
            var acc = 0.0
            var chosenIdx = remaining.lastIndex
            for (i in remaining.indices) {
                acc += remaining[i].second
                if (acc >= r) {
                    chosenIdx = i
                    break
                }
            }
            val (q, w) = remaining.removeAt(chosenIdx)
            totalWeight = (totalWeight - w).coerceAtLeast(0.0)
            picked.add(q)
        }
        return picked
    }

    /**
     * Computes weakness score (0.0 = strong, 1.0 = weak) per SubCategory from QuestionStat history.
     */
    fun computeSubCategoryWeakness(
        questions: List<StoredQuestion>,
        statsById: Map<String, QuestionStatSnapshot>,
    ): Map<SubCategory, Double> {
        val seenBySub = mutableMapOf<SubCategory, Int>()
        val bestBySub = mutableMapOf<SubCategory, Int>()
        for (q in questions) {
            val s = statsById[q.id] ?: continue
            if (s.timesSeen <= 0) continue
            seenBySub[q.subCategory] = (seenBySub[q.subCategory] ?: 0) + s.timesSeen
            bestBySub[q.subCategory] = (bestBySub[q.subCategory] ?: 0) + s.timesBest
        }
        return seenBySub.mapValues { (sub, seen) ->
            val best = bestBySub[sub] ?: 0
            val accuracy = best.toDouble() / seen.toDouble()
            (1.0 - accuracy).coerceIn(0.0, 1.0)
        }
    }
}
