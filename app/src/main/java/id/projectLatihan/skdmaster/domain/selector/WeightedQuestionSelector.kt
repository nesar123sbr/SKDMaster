package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.SelectableQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import java.util.PriorityQueue
import kotlin.math.ln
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
    val reviewStage: Int = -1,
)

data class SelectionCriteria(
    val source: QuestionSourceFilter = QuestionSourceFilter.ALL,
    val difficulties: Set<Int> = emptySet(),
    val onlyReviewed: Boolean = false,
    val boostWeakSubCategories: Boolean = false,
    val applyStaticDeck: Boolean = false,
    val enableSpacedRepetition: Boolean = false,
    val excludeSealedForTryOut: Boolean = false,
    val permanentlyExposedKeys: Set<String> = emptySet(),
    val permanentlyExposedFamilyIds: Set<String> = emptySet(),
    val dueReviewConceptIds: Set<String> = emptySet(),
    val allowRepeat: Boolean = false,
)

/**
 * Pure-Kotlin weighted random question selector (Spec Section 7 + V2 Tahap 3):
 * - Excludes reportedWrong and inactive questions ALWAYS.
 * - Deck-of-cards memory for STATIC questions per subcategory (exempt for Pack, Retry Wrong, Wrong/Bookmark filters).
 * - Spaced repetition in Practice: resurfaces missed questions after 1, 3, and 7 days (fresh numbers for generators).
 * - Priority weights: spaced-review due > unseen > lastWasWrong > older seen > seen < 7 days ago.
 * - Optional weak-subcategory boost (ONLY for Practice, NEVER for Live Test).
 * - Never duplicates questions when pool is smaller than requested count.
 */
object WeightedQuestionSelector {

    const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val SEVEN_DAYS_MS = 7L * DAY_MS

    /** Spaced repetition intervals in days: stage 0 -> 1d, stage 1 -> 3d, stage 2 -> 7d. */
    private val SPACED_REVIEW_DAYS = intArrayOf(1, 3, 7)

    fun isDueForSpacedReview(stat: QuestionStatSnapshot?, nowEpochMs: Long): Boolean {
        if (stat == null || stat.timesSeen <= 0) return false
        val stage = stat.reviewStage
        if (stage !in SPACED_REVIEW_DAYS.indices) return false
        val ageMs = (nowEpochMs - stat.lastSeenAt).coerceAtLeast(0L)
        return ageMs >= SPACED_REVIEW_DAYS[stage] * DAY_MS
    }

    fun nextReviewStage(prevStage: Int, isBest: Boolean): Int {
        if (!isBest) return 0 // wrong -> schedule 1-day review
        return when {
            prevStage in 0..2 -> prevStage + 1 // 0->1 (3d), 1->2 (7d), 2->3 (graduated)
            else -> prevStage
        }
    }

    fun <T : SelectableQuestion> filterEligible(
        candidates: List<T>,
        statsById: Map<String, QuestionStatSnapshot>,
        bookmarkedIds: Set<String>,
        criteria: SelectionCriteria,
    ): List<T> {
        return candidates.filter { q ->
            if (!q.active || q.reportedWrong) return@filter false
            if (criteria.onlyReviewed && !q.reviewed) return@filter false
            if (criteria.excludeSealedForTryOut && q.sealedForTryOut) return@filter false
            if (criteria.difficulties.isNotEmpty() && q.difficulty !in criteria.difficulties) return@filter false
            val stat = statsById[q.id]
            // Permanent anti-repeat for STATIC questions across ALL modes unless user explicitly requests repeat/wrong/bookmark
            val explicitRepeatFilter = criteria.allowRepeat ||
                criteria.source == QuestionSourceFilter.WRONG_BEFORE ||
                criteria.source == QuestionSourceFilter.BOOKMARKED
            if (!explicitRepeatFilter && q.kind == QuestionKind.STATIC) {
                if ("STATIC:${q.id}" in criteria.permanentlyExposedKeys) return@filter false
                if (q.familyId.isNotBlank() && q.familyId in criteria.permanentlyExposedFamilyIds) return@filter false
            }
            when (criteria.source) {
                QuestionSourceFilter.ALL -> true
                QuestionSourceFilter.UNSEEN -> stat == null || stat.timesSeen == 0
                QuestionSourceFilter.WRONG_BEFORE -> stat != null && stat.lastWasWrong
                QuestionSourceFilter.BOOKMARKED -> q.id in bookmarkedIds
            }
        }
    }

    fun computeWeight(
        question: SelectableQuestion,
        stat: QuestionStatSnapshot?,
        nowEpochMs: Long,
        boostWeakSubCategories: Boolean,
        subCategoryWeakness: Map<SubCategory, Double>,
        enableSpacedRepetition: Boolean = false,
        dueReviewConceptIds: Set<String> = emptySet(),
    ): Double {
        if (enableSpacedRepetition && isDueForSpacedReview(stat, nowEpochMs)) {
            val stageWeight = when (stat?.reviewStage) {
                0 -> 28.0 // 1-day review
                1 -> 24.0 // 3-day review
                else -> 20.0 // 7-day review
            }
            return stageWeight
        }
        // Concept-level spaced repetition: surface a NEW sibling sharing a due conceptId!
        if (enableSpacedRepetition &&
            question.conceptId.isNotBlank() &&
            question.conceptId != question.subCategory.name &&
            question.conceptId in dueReviewConceptIds
        ) {
            return 24.0
        }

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
     * Enforces deck-of-cards ordering for STATIC questions per subcategory when enabled
     * (and automatically exempt for WRONG_BEFORE / BOOKMARKED filters or due spaced-review items).
     */
    fun <T : SelectableQuestion> selectOrdered(
        candidates: List<T>,
        statsById: Map<String, QuestionStatSnapshot>,
        bookmarkedIds: Set<String>,
        criteria: SelectionCriteria,
        nowEpochMs: Long,
        subCategoryWeakness: Map<SubCategory, Double> = emptyMap(),
        maxCount: Int = Int.MAX_VALUE,
        rng: Random,
        deckSeenStaticIds: Set<String> = emptySet(),
    ): List<T> {
        val eligible = filterEligible(candidates, statsById, bookmarkedIds, criteria)
        if (eligible.isEmpty() || maxCount <= 0) return emptyList()

        val target = maxCount.coerceAtMost(eligible.size)
        val effectiveDeck = criteria.applyStaticDeck &&
            criteria.source != QuestionSourceFilter.WRONG_BEFORE &&
            criteria.source != QuestionSourceFilter.BOOKMARKED

        if (!effectiveDeck) {
            return weightedShuffle(eligible, statsById, criteria, nowEpochMs, subCategoryWeakness, target, rng)
        }

        // Split into Tier 1 (fresh in static deck + all dynamic + due spaced-review items)
        // and Tier 2 (STATIC questions already seen in current subcategory deck cycle).
        val freshTier = mutableListOf<T>()
        val recycledTier = mutableListOf<T>()

        val bySub = eligible.groupBy { it.subCategory }
        for ((_, subItems) in bySub) {
            val staticInSub = subItems.filter { it.kind == QuestionKind.STATIC }
            val anyUnseenStatic = staticInSub.any { it.id !in deckSeenStaticIds }
            for (q in subItems) {
                val isSpacedDue = criteria.enableSpacedRepetition && isDueForSpacedReview(statsById[q.id], nowEpochMs)
                val isHeldBackByDeck = q.kind == QuestionKind.STATIC &&
                    (anyUnseenStatic || !criteria.allowRepeat) &&
                    q.id in deckSeenStaticIds &&
                    !isSpacedDue
                if (isHeldBackByDeck) {
                    recycledTier.add(q)
                } else {
                    freshTier.add(q)
                }
            }
        }

        val firstPick = weightedShuffle(
            pool = freshTier,
            statsById = statsById,
            criteria = criteria,
            nowEpochMs = nowEpochMs,
            subCategoryWeakness = subCategoryWeakness,
            limit = target,
            rng = rng,
        )
        if (firstPick.size >= target || recycledTier.isEmpty() || !criteria.allowRepeat) return firstPick

        val remainder = weightedShuffle(
            pool = recycledTier,
            statsById = statsById,
            criteria = criteria,
            nowEpochMs = nowEpochMs,
            subCategoryWeakness = subCategoryWeakness,
            limit = target - firstPick.size,
            rng = rng,
        )
        return firstPick + remainder
    }

    /**
     * Efraimidis-Spirakis weighted random sampling without replacement in O(n log k) time
     * (replaces old O(n^2) removeAt loop for C9).
     * Key = -ln(u) / w: smaller key = higher selection priority with exact P(i first) = w_i / sum(w).
     */
    private fun <T : SelectableQuestion> weightedShuffle(
        pool: List<T>,
        statsById: Map<String, QuestionStatSnapshot>,
        criteria: SelectionCriteria,
        nowEpochMs: Long,
        subCategoryWeakness: Map<SubCategory, Double>,
        limit: Int,
        rng: Random,
    ): List<T> {
        if (pool.isEmpty() || limit <= 0) return emptyList()
        val target = limit.coerceAtMost(pool.size)
        val topK = PriorityQueue<Pair<Double, T>>(target + 1, compareByDescending { it.first })
        for (q in pool) {
            val w = computeWeight(
                question = q,
                stat = statsById[q.id],
                nowEpochMs = nowEpochMs,
                boostWeakSubCategories = criteria.boostWeakSubCategories,
                subCategoryWeakness = subCategoryWeakness,
                enableSpacedRepetition = criteria.enableSpacedRepetition,
                dueReviewConceptIds = criteria.dueReviewConceptIds,
            )
            val u = rng.nextDouble().coerceAtLeast(1e-12)
            val key = -ln(u) / w
            if (topK.size < target) {
                topK.offer(key to q)
            } else if (key < topK.peek()!!.first) {
                topK.poll()
                topK.offer(key to q)
            }
        }
        val ordered = ArrayList<Pair<Double, T>>(topK.size)
        while (topK.isNotEmpty()) {
            ordered.add(topK.poll()!!)
        }
        ordered.sortBy { it.first }
        return ordered.map { it.second }
    }

    /**
     * Computes weakness score (0.0 = strong, 1.0 = weak) per SubCategory from QuestionStat history.
     */
    fun <T : SelectableQuestion> computeSubCategoryWeakness(
        questions: List<T>,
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
