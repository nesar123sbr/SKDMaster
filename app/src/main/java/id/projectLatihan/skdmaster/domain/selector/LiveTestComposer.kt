package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.AiQuestionProcessor
import kotlin.math.floor
import kotlin.random.Random

enum class LiveTestScope {
    FULL_SKD,
    TWK_ONLY,
    TIU_ONLY,
    TKP_ONLY;

    fun targetCategories(): List<TestCategory> = when (this) {
        FULL_SKD -> listOf(TestCategory.TWK, TestCategory.TIU, TestCategory.TKP)
        TWK_ONLY -> listOf(TestCategory.TWK)
        TIU_ONLY -> listOf(TestCategory.TIU)
        TKP_ONLY -> listOf(TestCategory.TKP)
    }
}

data class CategoryShortage(
    val category: TestCategory,
    val available: Int,
    val required: Int,
)

data class LiveTestAvailability(
    val scope: LiveTestScope,
    val requiredByCategory: Map<TestCategory, Int>,
    val availableByCategory: Map<TestCategory, Int>,
    val shortages: List<CategoryShortage>,
    val fullQuestionCount: Int,
    val fullDurationMinutes: Int,
    val miniByCategory: Map<TestCategory, Int>,
    val miniQuestionCount: Int,
    val miniDurationMinutes: Int,
) {
    val canRunFull: Boolean get() = shortages.isEmpty()
    val canRunMini: Boolean get() = miniQuestionCount > 0
}

data class ComposedLiveTestItem(
    val position: Int,
    val questionId: String,
    val seed: Long,
    val resolved: ResolvedQuestion,
)

sealed interface LiveTestCompositionResult {
    data class Ready(
        val items: List<ComposedLiveTestItem>,
        val durationMinutes: Int,
        val isMiniProportional: Boolean,
    ) : LiveTestCompositionResult

    data class Shortage(
        val availability: LiveTestAvailability,
    ) : LiveTestCompositionResult
}

/**
 * Composes CAT Live Test sessions obeying SKD 2026 rules (Spec Sections 2.1 & 7):
 * - Exact category quotas (TWK 30 / TIU 35 / TKP 45) & subcategory simulation quotas.
 * - Never duplicates questions (checked by ID and renderedDedupKey).
 * - Never boosts weak subcategories (fair exam distribution).
 * - Transparently reports shortages and proposes a proportional mini-simulation instead of silently duplicating.
 */
object LiveTestComposer {

    private fun isLiveTestEligible(q: StoredQuestion): Boolean =
        q.active && !q.reportedWrong && !AiQuestionProcessor.isUnreviewedAiQuestion(q.packId, q.reviewed)

    fun inspectAvailability(
        config: SkdConfig,
        scope: LiveTestScope,
        eligibleQuestions: List<StoredQuestion>,
        useVisualImpairmentDuration: Boolean,
    ): LiveTestAvailability {
        val targetCats = scope.targetCategories()
        val requiredByCat = targetCats.associateWith { config.categoryRule(it).questionCount }
        val activePool = eligibleQuestions.filter(::isLiveTestEligible)
        val availableByCat = targetCats.associateWith { cat ->
            activePool.count { it.category == cat }
        }
        val shortages = targetCats.mapNotNull { cat ->
            val avail = availableByCat[cat] ?: 0
            val req = requiredByCat[cat] ?: 0
            if (avail < req) CategoryShortage(cat, avail, req) else null
        }

        val fullCount = requiredByCat.values.sum()
        val fullDur = if (scope == LiveTestScope.FULL_SKD) {
            config.durationMinutes(useVisualImpairmentDuration)
        } else {
            config.proportionalDurationMinutes(fullCount, useVisualImpairmentDuration)
        }

        val miniByCat = if (shortages.isEmpty()) {
            requiredByCat
        } else {
            val minRatio = targetCats.minOf { cat ->
                val avail = availableByCat[cat] ?: 0
                val req = (requiredByCat[cat] ?: 1).coerceAtLeast(1)
                avail.toDouble() / req.toDouble()
            }
            if (minRatio <= 0.0) {
                targetCats.associateWith { 0 }
            } else {
                targetCats.associateWith { cat ->
                    val req = requiredByCat[cat] ?: 0
                    val avail = availableByCat[cat] ?: 0
                    floor(req * minRatio).toInt().coerceIn(0, avail)
                }
            }
        }
        val miniCount = miniByCat.values.sum()
        val miniDur = if (miniCount > 0) {
            config.proportionalDurationMinutes(miniCount, useVisualImpairmentDuration)
        } else {
            0
        }

        return LiveTestAvailability(
            scope = scope,
            requiredByCategory = requiredByCat,
            availableByCategory = availableByCat,
            shortages = shortages,
            fullQuestionCount = fullCount,
            fullDurationMinutes = fullDur,
            miniByCategory = miniByCat,
            miniQuestionCount = miniCount,
            miniDurationMinutes = miniDur,
        )
    }

    fun compose(
        config: SkdConfig,
        scope: LiveTestScope,
        eligibleQuestions: List<StoredQuestion>,
        statsById: Map<String, QuestionStatSnapshot>,
        nowEpochMs: Long,
        attemptId: String,
        useVisualImpairmentDuration: Boolean,
        allowMiniProportional: Boolean,
        rng: Random,
        blockedVariationFingerprints: Set<String> = emptySet(),
        deckSeenStaticIds: Set<String> = emptySet(),
        seenVariations: Map<String, SeenVariationInfo> = emptyMap(),
        currentSessionSeq: Int = 1,
        resolve: (StoredQuestion, Long) -> ResolvedQuestion?,
    ): LiveTestCompositionResult {
        val availability = inspectAvailability(
            config = config,
            scope = scope,
            eligibleQuestions = eligibleQuestions,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
        )
        if (!availability.canRunFull && !allowMiniProportional) {
            return LiveTestCompositionResult.Shortage(availability)
        }
        val isMini = !availability.canRunFull
        val targetByCat = if (isMini) availability.miniByCategory else availability.requiredByCategory
        val expectedTotal = targetByCat.values.sum()
        if (expectedTotal <= 0) {
            return LiveTestCompositionResult.Shortage(availability)
        }

        val activePool = eligibleQuestions.filter(::isLiveTestEligible)
        val usedIds = HashSet<String>()
        val seenRendered = HashSet<String>()
        val composed = mutableListOf<ComposedLiveTestItem>()

        for (cat in scope.targetCategories()) {
            val catTarget = targetByCat[cat] ?: 0
            if (catTarget <= 0) continue
            val catCandidates = activePool.filter { it.category == cat }
            val catSelected = mutableListOf<ComposedLiveTestItem>()

            // Allocate proportional subcategory quotas inside this category
            val rawSubQuotas = config.quotasFor(cat)
            val fullCatCount = config.categoryRule(cat).questionCount.coerceAtLeast(1)
            val scaledSubQuotas = rawSubQuotas.mapValues { (_, q) ->
                if (!isMini) q else floor(q.toDouble() * catTarget / fullCatCount).toInt()
            }

            // Pass 1: fill each subcategory up to its quota using fair weighted ordering + static deck
            for ((sub, subQuota) in scaledSubQuotas) {
                if (subQuota <= 0 || catSelected.size >= catTarget) continue
                val subPool = catCandidates.filter { it.subCategory == sub && it.id !in usedIds }
                val ordered = WeightedQuestionSelector.selectOrdered(
                    candidates = subPool,
                    statsById = statsById,
                    bookmarkedIds = emptySet(),
                    criteria = SelectionCriteria(
                        boostWeakSubCategories = false,
                        applyStaticDeck = true,
                        enableSpacedRepetition = false,
                    ),
                    nowEpochMs = nowEpochMs,
                    maxCount = subPool.size,
                    rng = rng,
                    deckSeenStaticIds = deckSeenStaticIds,
                )
                var takenForSub = 0
                for (cand in ordered) {
                    if (takenForSub >= subQuota || catSelected.size >= catTarget) break
                    if (cand.id in usedIds) continue
                    val pos = composed.size + catSelected.size
                    val picked = VariationMemoryResolver.resolveWithMemory(
                        candidate = cand,
                        attemptId = attemptId,
                        position = pos,
                        seenRendered = seenRendered,
                        blockedVariationFingerprints = blockedVariationFingerprints,
                        seenVariations = seenVariations,
                        currentSessionSeq = currentSessionSeq,
                        resolve = resolve,
                    ) ?: continue
                    usedIds.add(cand.id)
                    seenRendered.add(picked.second.renderedDedupKey())
                    catSelected.add(ComposedLiveTestItem(pos, cand.id, picked.first, picked.second))
                    takenForSub++
                }
            }

            // Pass 2: fill any remaining slots in this category from sibling subcategories (zero duplicates!)
            if (catSelected.size < catTarget) {
                val remainingPool = catCandidates.filter { it.id !in usedIds }
                val ordered = WeightedQuestionSelector.selectOrdered(
                    candidates = remainingPool,
                    statsById = statsById,
                    bookmarkedIds = emptySet(),
                    criteria = SelectionCriteria(
                        boostWeakSubCategories = false,
                        applyStaticDeck = true,
                        enableSpacedRepetition = false,
                    ),
                    nowEpochMs = nowEpochMs,
                    maxCount = remainingPool.size,
                    rng = rng,
                    deckSeenStaticIds = deckSeenStaticIds,
                )
                for (cand in ordered) {
                    if (catSelected.size >= catTarget) break
                    if (cand.id in usedIds) continue
                    val pos = composed.size + catSelected.size
                    val picked = VariationMemoryResolver.resolveWithMemory(
                        candidate = cand,
                        attemptId = attemptId,
                        position = pos,
                        seenRendered = seenRendered,
                        blockedVariationFingerprints = blockedVariationFingerprints,
                        seenVariations = seenVariations,
                        currentSessionSeq = currentSessionSeq,
                        resolve = resolve,
                    ) ?: continue
                    usedIds.add(cand.id)
                    seenRendered.add(picked.second.renderedDedupKey())
                    catSelected.add(ComposedLiveTestItem(pos, cand.id, picked.first, picked.second))
                }
            }

            if (catSelected.size < catTarget) {
                // Even after resolution, not enough unique valid questions -> report shortage, NEVER duplicate!
                return LiveTestCompositionResult.Shortage(availability)
            }
            composed.addAll(catSelected)
        }

        // Re-index positions sequentially 0..N-1 cleanly
        val finalItems = composed.mapIndexed { idx, item -> item.copy(position = idx) }
        val durationMin = if (isMini) availability.miniDurationMinutes else availability.fullDurationMinutes
        return LiveTestCompositionResult.Ready(
            items = finalItems,
            durationMinutes = durationMin,
            isMiniProportional = isMini,
        )
    }
}
