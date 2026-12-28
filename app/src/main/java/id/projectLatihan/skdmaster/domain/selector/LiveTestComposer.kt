package id.projectLatihan.skdmaster.domain.selector

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SelectableQuestion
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

data class SubCategoryStockInfo(
    val subCategory: SubCategory,
    val freshStaticCount: Int,
    val hasDynamic: Boolean,
    val estimatedDays: Double,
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
    val freshTryOutsRemaining: Int = 0,
    val thinnestStockDays: List<SubCategoryStockInfo> = emptyList(),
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

    private fun isLiveTestEligible(q: SelectableQuestion): Boolean =
        q.active && !q.reportedWrong && !AiQuestionProcessor.isUnreviewedAiQuestion(q.packId, q.reviewed)

    private fun staticPoolForSub(
        subItems: List<SelectableQuestion>,
        permanentlyExposedKeys: Set<String>,
        permanentlyExposedFamilyIds: Set<String>,
    ): List<SelectableQuestion> {
        val allStatic = subItems.filter { it.kind == QuestionKind.STATIC }
        val sealedStatic = allStatic.filter { it.sealedForTryOut }
        val pool = if (sealedStatic.isNotEmpty()) sealedStatic else allStatic
        return pool.filter {
            "STATIC:${it.id}" !in permanentlyExposedKeys &&
                (it.familyId.isBlank() || it.familyId !in permanentlyExposedFamilyIds)
        }
    }

    fun computeFreshTryOutsRemaining(
        config: SkdConfig,
        eligibleQuestions: List<SelectableQuestion>,
        permanentlyExposedKeys: Set<String>,
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
    ): Int {
        val activePool = eligibleQuestions.filter(::isLiveTestEligible)
        if (activePool.isEmpty()) return 0
        val quotas = config.allQuotas()
        var minFresh = Int.MAX_VALUE
        for ((sub, quota) in quotas) {
            if (quota <= 0) continue
            val inSub = activePool.filter { it.subCategory == sub }
            val hasDynamic = sub.category == TestCategory.TIU && inSub.any { it.kind != QuestionKind.STATIC }
            if (hasDynamic) continue // TIU dynamic generators supply tens of thousands of fresh variations
            val freshStatic = staticPoolForSub(inSub, permanentlyExposedKeys, permanentlyExposedFamilyIds).size
            val runs = freshStatic / quota
            if (runs < minFresh) minFresh = runs
        }
        return if (minFresh == Int.MAX_VALUE) 999 else minFresh.coerceAtLeast(0)
    }

    fun computeStockBySubCategory(
        config: SkdConfig,
        eligibleQuestions: List<SelectableQuestion>,
        permanentlyExposedKeys: Set<String>,
        dailyTargetQuestions: Int = 20,
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
    ): List<SubCategoryStockInfo> {
        val activePool = eligibleQuestions.filter(::isLiveTestEligible)
        val quotas = config.allQuotas()
        val totalQuota = quotas.values.sum().coerceAtLeast(1)
        val perDay = dailyTargetQuestions.coerceAtLeast(1).toDouble()
        return quotas.entries.map { (sub, quota) ->
            val inSub = activePool.filter { it.subCategory == sub }
            val hasDynamic = sub.category == TestCategory.TIU && inSub.any { it.kind != QuestionKind.STATIC }
            val freshStatic = inSub.count {
                it.kind == QuestionKind.STATIC &&
                    "STATIC:${it.id}" !in permanentlyExposedKeys &&
                    (it.familyId.isBlank() || it.familyId !in permanentlyExposedFamilyIds)
            }
            val subDailyShare = (perDay * quota.toDouble() / totalQuota.toDouble()).coerceAtLeast(0.1)
            val days = if (hasDynamic) 999.0 else freshStatic.toDouble() / subDailyShare
            SubCategoryStockInfo(
                subCategory = sub,
                freshStaticCount = freshStatic,
                hasDynamic = hasDynamic,
                estimatedDays = days,
            )
        }.sortedWith(compareBy<SubCategoryStockInfo> { it.hasDynamic }.thenBy { it.estimatedDays }.thenBy { it.freshStaticCount })
    }

    fun inspectAvailability(
        config: SkdConfig,
        scope: LiveTestScope,
        eligibleQuestions: List<SelectableQuestion>,
        useVisualImpairmentDuration: Boolean,
        permanentlyExposedKeys: Set<String> = emptySet(),
        dailyTargetQuestions: Int = 20,
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
    ): LiveTestAvailability {
        val targetCats = scope.targetCategories()
        val requiredByCat = targetCats.associateWith { config.categoryRule(it).questionCount }
        val activeEligible = eligibleQuestions.filter(::isLiveTestEligible)
        val hasAnySealed = activeEligible.any { it.kind == QuestionKind.STATIC && it.sealedForTryOut }
        val activePool = activeEligible.filter { q ->
            if (q.kind != QuestionKind.STATIC) return@filter true
            val isExposed = "STATIC:${q.id}" in permanentlyExposedKeys ||
                (q.familyId.isNotBlank() && q.familyId in permanentlyExposedFamilyIds)
            if (isExposed) return@filter false
            // Strictly isolate sealed Try Out stock when present in that subcategory
            if (hasAnySealed && q.category != TestCategory.TIU) {
                val subHasSealed = activeEligible.any { it.subCategory == q.subCategory && it.kind == QuestionKind.STATIC && it.sealedForTryOut }
                if (subHasSealed && !q.sealedForTryOut) return@filter false
            }
            true
        }
        val availableByCat = targetCats.associateWith { cat ->
            val catPool = activePool.filter { it.category == cat }
            val hasDynamic = cat == TestCategory.TIU && catPool.any { it.kind != QuestionKind.STATIC }
            val req = requiredByCat[cat] ?: 0
            if (hasDynamic) maxOf(catPool.size, req) else catPool.size
        }
        val freshRuns = computeFreshTryOutsRemaining(
            config,
            eligibleQuestions,
            permanentlyExposedKeys,
            permanentlyExposedFamilyIds,
        )
        val stockInfo = computeStockBySubCategory(
            config,
            eligibleQuestions,
            permanentlyExposedKeys,
            dailyTargetQuestions,
            permanentlyExposedFamilyIds,
        )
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
            freshTryOutsRemaining = freshRuns,
            thinnestStockDays = stockInfo,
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
        permanentlyExposedKeys: Set<String> = emptySet(),
        permanentlyExposedFamilyIds: Set<String> = emptySet(),
        resolve: (StoredQuestion, Long) -> ResolvedQuestion?,
    ): LiveTestCompositionResult {
        val availability = inspectAvailability(
            config = config,
            scope = scope,
            eligibleQuestions = eligibleQuestions,
            useVisualImpairmentDuration = useVisualImpairmentDuration,
            permanentlyExposedKeys = permanentlyExposedKeys,
            permanentlyExposedFamilyIds = permanentlyExposedFamilyIds,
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

        val rawActivePool = eligibleQuestions.filter(::isLiveTestEligible)
        val sealedSubSet = rawActivePool
            .filter { it.kind == QuestionKind.STATIC && it.sealedForTryOut && it.category != TestCategory.TIU }
            .map { it.subCategory }
            .toSet()
        // For static subcategories with sealed Try Out stock, strictly use sealed items in Try Out!
        val activePool = rawActivePool.filter { q ->
            if (q.kind == QuestionKind.STATIC && q.subCategory in sealedSubSet) q.sealedForTryOut else true
        }
        val usedIds = HashSet<String>()
        val usedFamilyIds = HashSet<String>()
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
                        permanentlyExposedKeys = permanentlyExposedKeys,
                        permanentlyExposedFamilyIds = permanentlyExposedFamilyIds + usedFamilyIds,
                        allowRepeat = false,
                    ),
                    nowEpochMs = nowEpochMs,
                    maxCount = subPool.size,
                    rng = rng,
                    deckSeenStaticIds = deckSeenStaticIds,
                )
                var takenForSub = 0
                var round = 0
                val maxRounds = (subQuota + 2).coerceAtLeast(3)
                while (takenForSub < subQuota && catSelected.size < catTarget && round < maxRounds) {
                    var progressInRound = false
                    for (cand in ordered) {
                        if (takenForSub >= subQuota || catSelected.size >= catTarget) break
                        if (cand.kind == QuestionKind.STATIC && cand.id in usedIds) continue
                        if (round > 0 && cand.kind == QuestionKind.STATIC) continue
                        val pos = composed.size + catSelected.size
                        val picked = VariationMemoryResolver.resolveWithMemory(
                            candidate = cand,
                            attemptId = if (round == 0) attemptId else "$attemptId#r$round",
                            position = pos,
                            seenRendered = seenRendered,
                            blockedVariationFingerprints = blockedVariationFingerprints,
                            seenVariations = seenVariations,
                            currentSessionSeq = currentSessionSeq,
                            permanentlyExposedKeys = permanentlyExposedKeys,
                            allowRepeat = false,
                            permanentlyExposedFamilyIds = permanentlyExposedFamilyIds + usedFamilyIds,
                            resolve = resolve,
                        ) ?: continue
                        if (cand.kind == QuestionKind.STATIC) usedIds.add(cand.id)
                        if (picked.second.familyId.isNotBlank()) usedFamilyIds.add(picked.second.familyId)
                        seenRendered.add(picked.second.renderedDedupKey())
                        catSelected.add(ComposedLiveTestItem(pos, cand.id, picked.first, picked.second))
                        takenForSub++
                        progressInRound = true
                    }
                    if (!progressInRound) break
                    round++
                }
            }

            // Pass 2: fill any remaining slots in this category from sibling subcategories (zero duplicates!)
            if (catSelected.size < catTarget) {
                val remainingPool = catCandidates.filter { it.kind != QuestionKind.STATIC || it.id !in usedIds }
                val ordered = WeightedQuestionSelector.selectOrdered(
                    candidates = remainingPool,
                    statsById = statsById,
                    bookmarkedIds = emptySet(),
                    criteria = SelectionCriteria(
                        boostWeakSubCategories = false,
                        applyStaticDeck = true,
                        enableSpacedRepetition = false,
                        permanentlyExposedKeys = permanentlyExposedKeys,
                        permanentlyExposedFamilyIds = permanentlyExposedFamilyIds + usedFamilyIds,
                        allowRepeat = false,
                    ),
                    nowEpochMs = nowEpochMs,
                    maxCount = remainingPool.size,
                    rng = rng,
                    deckSeenStaticIds = deckSeenStaticIds,
                )
                var round = 0
                val maxRounds = (catTarget - catSelected.size + 2).coerceAtLeast(3)
                while (catSelected.size < catTarget && round < maxRounds) {
                    var progressInRound = false
                    for (cand in ordered) {
                        if (catSelected.size >= catTarget) break
                        if (cand.kind == QuestionKind.STATIC && cand.id in usedIds) continue
                        if (round > 0 && cand.kind == QuestionKind.STATIC) continue
                        val pos = composed.size + catSelected.size
                        val picked = VariationMemoryResolver.resolveWithMemory(
                            candidate = cand,
                            attemptId = if (round == 0) attemptId else "$attemptId#p2r$round",
                            position = pos,
                            seenRendered = seenRendered,
                            blockedVariationFingerprints = blockedVariationFingerprints,
                            seenVariations = seenVariations,
                            currentSessionSeq = currentSessionSeq,
                            permanentlyExposedKeys = permanentlyExposedKeys,
                            allowRepeat = false,
                            permanentlyExposedFamilyIds = permanentlyExposedFamilyIds + usedFamilyIds,
                            resolve = resolve,
                        ) ?: continue
                        if (cand.kind == QuestionKind.STATIC) usedIds.add(cand.id)
                        if (picked.second.familyId.isNotBlank()) usedFamilyIds.add(picked.second.familyId)
                        seenRendered.add(picked.second.renderedDedupKey())
                        catSelected.add(ComposedLiveTestItem(pos, cand.id, picked.first, picked.second))
                        progressInRound = true
                    }
                    if (!progressInRound) break
                    round++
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
