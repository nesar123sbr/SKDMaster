package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.AttemptStatus
import id.projectLatihan.skdmaster.domain.model.BinaryCategoryStats
import id.projectLatihan.skdmaster.domain.model.CategoryAggregateInput
import id.projectLatihan.skdmaster.domain.model.LiveTestTrendPoint
import id.projectLatihan.skdmaster.domain.model.SessionAggregateInput
import id.projectLatihan.skdmaster.domain.model.SessionScoreSummary
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.SubCategoryAggregateInput
import id.projectLatihan.skdmaster.domain.model.SubCategoryPerformance
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.model.TkpCategoryStats
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ItemMetadataBackfill(
    val category: String,
    val subCategory: String,
    val maxScore: Int,
)

/**
 * Pure Kotlin statistics aggregator implementing SKD Master V2 counting rules:
 * - Completed attempts are counted in full (including empty answers).
 * - In PRACTICE_TOPIC / MINI_QUIZ, already-checked items (selectedOptionId != null)
 *   count toward question stats even if the session was left unfinished.
 * - Unfinished sessions NEVER enter session score lists (best, average, last, total points, trend).
 * - TKP tracks score distributions (5 / 3-4 / 1-2 / empty) and average score, never right/wrong.
 * - Average time per question is computed across items with recorded timing (fallback to answered/total).
 */
object StatsAggregator {

    private val lenientJson = Json { ignoreUnknownKeys = true }

    fun extractItemMetadataFromResolvedJson(resolvedJson: String): ItemMetadataBackfill? {
        return runCatching {
            val obj = lenientJson.parseToJsonElement(resolvedJson).jsonObject
            val category = obj["category"]?.jsonPrimitive?.content.orEmpty()
            val subCategory = obj["subCategory"]?.jsonPrimitive?.content.orEmpty()
            val maxScore = obj["options"]?.jsonArray
                ?.mapNotNull { it.jsonObject["score"]?.jsonPrimitive?.intOrNull }
                ?.maxOrNull() ?: 5
            if (category.isBlank() || subCategory.isBlank()) {
                null
            } else {
                ItemMetadataBackfill(
                    category = category,
                    subCategory = subCategory,
                    maxScore = maxScore,
                )
            }
        }.getOrNull()
    }

    fun thresholdTotalLine(
        thresholdsJson: String,
        config: SkdConfig,
        profile: ThresholdProfile,
    ): Int? {
        val rule = runCatching {
            lenientJson.decodeFromString(ThresholdRule.serializer(), thresholdsJson)
        }.getOrElse { config.thresholdFor(profile) }
        if (!rule.hasFixedThresholds) return null
        return rule.minTotal ?: ((rule.minTwk ?: 0) + (rule.minTiu ?: 0) + (rule.minTkp ?: 0))
    }

    fun buildOverview(
        categoryRows: List<CategoryAggregateInput>,
        subCategoryRows: List<SubCategoryAggregateInput>,
        sessionAgg: SessionAggregateInput,
        latestCompletedAttempt: AttemptRecord?,
        latestCompletedLiveTest: AttemptRecord?,
        completedLiveTestsAsc: List<AttemptRecord>,
        completedHistory: List<AttemptRecord>,
        config: SkdConfig,
    ): StatsOverview {
        val byCat = categoryRows.associateBy { it.category }
        val twkRow = byCat[TestCategory.TWK.name]
        val tiuRow = byCat[TestCategory.TIU.name]
        val tkpRow = byCat[TestCategory.TKP.name]

        val twk = toBinaryStats(twkRow)
        val tiu = toBinaryStats(tiuRow)
        val tkp = toTkpStats(tkpRow)

        val totalQuestions = categoryRows.sumOf { it.totalCount }
        val totalTimeMs = categoryRows.sumOf { it.totalTimeSpentMs }
        val totalTimed = categoryRows.sumOf { it.timedCount }
        val overallAvgTimeSec = avgTimeSeconds(totalTimeMs, totalTimed, categoryRows.sumOf { it.answeredCount })

        val binTotal = twk.total + tiu.total
        val binCorrect = twk.correct + tiu.correct
        val binWrong = twk.wrong + tiu.wrong
        val binEmpty = twk.empty + tiu.empty
        val binAccuracy = if (binTotal <= 0) 0.0 else (binCorrect.toDouble() * 100.0) / binTotal.toDouble()

        val subPerfs = subCategoryRows.mapNotNull { row ->
            val cat = runCatching { TestCategory.valueOf(row.category) }.getOrNull() ?: return@mapNotNull null
            val sub = SubCategory.fromCodeOrNull(row.subCategory) ?: return@mapNotNull null
            SubCategoryPerformance(
                category = cat,
                subCategory = sub,
                totalCount = row.totalCount,
                answeredCount = row.answeredCount,
                emptyCount = row.emptyCount,
                optimalCount = row.optimalCount,
                wrongCount = row.wrongCount,
                scoreEarned = row.totalScoreEarned,
                maxPossibleScore = row.totalMaxScore,
                avgTimeSeconds = avgTimeSeconds(row.totalTimeSpentMs, row.timedCount, row.answeredCount),
            )
        }.sortedWith(compareBy<SubCategoryPerformance> { it.category.ordinal }.thenBy { it.subCategory.ordinal })

        val weakest = subPerfs
            .filter { it.totalCount > 0 }
            .sortedWith(
                compareBy<SubCategoryPerformance> { it.scoreRatioPercent }
                    .thenByDescending { it.totalCount }
                    .thenBy { it.subCategory.ordinal },
            )
            .take(3)

        val trend = completedLiveTestsAsc.map { att ->
            LiveTestTrendPoint(
                attemptId = att.id,
                title = att.title,
                timestampMs = att.finishedAt ?: att.startedAt,
                scoreTwk = att.scoreTwk,
                scoreTiu = att.scoreTiu,
                scoreTkp = att.scoreTkp,
                total = att.total,
                passed = att.passed,
                profile = att.profile,
                thresholdTotalLine = thresholdTotalLine(att.thresholdsJson, config, att.profile),
            )
        }

        val sessionScores = SessionScoreSummary(
            completedCount = sessionAgg.completedCount,
            nonFullCompletedCount = sessionAgg.nonFullCompletedCount,
            bestTwk = sessionAgg.bestTwk,
            avgTwk = sessionAgg.avgTwk,
            lastTwk = latestCompletedLiveTest?.scoreTwk ?: 0,
            bestTiu = sessionAgg.bestTiu,
            avgTiu = sessionAgg.avgTiu,
            lastTiu = latestCompletedLiveTest?.scoreTiu ?: 0,
            bestTkp = sessionAgg.bestTkp,
            avgTkp = sessionAgg.avgTkp,
            lastTkp = latestCompletedLiveTest?.scoreTkp ?: 0,
            bestTotal = sessionAgg.bestTotal,
            avgTotal = sessionAgg.avgTotal,
            lastTotal = latestCompletedLiveTest?.total ?: 0,
            totalPointsAllSessions = sessionAgg.sumTotal,
        )

        return StatsOverview(
            twk = twk,
            tiu = tiu,
            tkp = tkp,
            totalQuestionsAttempted = totalQuestions,
            overallBinaryCorrect = binCorrect,
            overallBinaryWrong = binWrong,
            overallBinaryEmpty = binEmpty,
            overallBinaryAccuracyPercent = binAccuracy,
            overallAvgTimeSeconds = overallAvgTimeSec,
            sessionScores = sessionScores,
            subCategories = subPerfs,
            weakestSubCategories = weakest,
            liveTestTrend = trend,
            latestLiveTest = latestCompletedLiveTest,
            completedHistory = completedHistory,
        )
    }

    /**
     * Pure-Kotlin reference computation mirroring SQL queries in StatsDao,
     * ideal for verifying exact hand-calculated expectations in unit tests.
     */
    fun computeFromRawRecords(
        attempts: List<AttemptRecord>,
        items: List<AttemptItemRecord>,
        config: SkdConfig,
    ): StatsOverview {
        val attemptsById = attempts.associateBy { it.id }
        val eligibleItems = items.filter { item ->
            val att = attemptsById[item.attemptId] ?: return@filter false
            att.status == AttemptStatus.COMPLETED ||
                (
                    (att.mode == AttemptMode.PRACTICE_TOPIC || att.mode == AttemptMode.MINI_QUIZ) &&
                        item.selectedOptionId != null
                    )
        }

        val catInputs = eligibleItems.groupBy { it.resolved.category.name }.map { (cat, list) ->
            CategoryAggregateInput(
                category = cat,
                totalCount = list.size,
                answeredCount = list.count { it.selectedOptionId != null },
                emptyCount = list.count { it.selectedOptionId == null },
                correctCount = list.count {
                    it.selectedOptionId != null && it.scoreEarned >= it.resolved.maxOptionScore && it.resolved.maxOptionScore > 0
                },
                wrongCount = list.count {
                    it.selectedOptionId != null && it.scoreEarned < it.resolved.maxOptionScore
                },
                tkpScore5Count = list.count { it.selectedOptionId != null && it.scoreEarned == 5 },
                tkpScore3To4Count = list.count { it.selectedOptionId != null && it.scoreEarned in 3..4 },
                tkpScore1To2Count = list.count { it.selectedOptionId != null && it.scoreEarned in 1..2 },
                totalScoreEarned = list.sumOf { it.scoreEarned.toLong() },
                totalTimeSpentMs = list.sumOf { it.timeSpentMs },
                timedCount = list.count { it.timeSpentMs > 0L },
            )
        }

        val subInputs = eligibleItems.groupBy { it.resolved.category.name to it.resolved.subCategory.name }
            .map { (key, list) ->
                SubCategoryAggregateInput(
                    category = key.first,
                    subCategory = key.second,
                    totalCount = list.size,
                    answeredCount = list.count { it.selectedOptionId != null },
                    emptyCount = list.count { it.selectedOptionId == null },
                    optimalCount = list.count {
                        it.selectedOptionId != null && it.scoreEarned >= it.resolved.maxOptionScore && it.resolved.maxOptionScore > 0
                    },
                    wrongCount = list.count {
                        it.selectedOptionId != null && it.scoreEarned < it.resolved.maxOptionScore
                    },
                    totalScoreEarned = list.sumOf { it.scoreEarned },
                    totalMaxScore = list.sumOf { it.resolved.maxOptionScore },
                    totalTimeSpentMs = list.sumOf { it.timeSpentMs },
                    timedCount = list.count { it.timeSpentMs > 0L },
                )
            }

        val itemsByAttempt = items.groupBy { it.attemptId }
        val completed = attempts
            .filter { it.status == AttemptStatus.COMPLETED }
            .map { att ->
                val full = att.mode == AttemptMode.LIVE_TEST &&
                    SkdScorer.isFullSkdAttempt(itemsByAttempt[att.id].orEmpty(), config)
                att.copy(isFullSkd = full)
            }
            .sortedByDescending { it.finishedAt ?: it.startedAt }
        val completedFullLiveAsc = completed
            .filter { it.mode == AttemptMode.LIVE_TEST && it.isFullSkd }
            .sortedBy { it.finishedAt ?: it.startedAt }
        val nonFullCompletedCount = completed.count { !it.isFullSkd }

        val sessionAgg = if (completedFullLiveAsc.isEmpty()) {
            SessionAggregateInput(nonFullCompletedCount = nonFullCompletedCount)
        } else {
            SessionAggregateInput(
                completedCount = completedFullLiveAsc.size,
                nonFullCompletedCount = nonFullCompletedCount,
                bestTwk = completedFullLiveAsc.maxOf { it.scoreTwk },
                avgTwk = completedFullLiveAsc.map { it.scoreTwk }.average(),
                bestTiu = completedFullLiveAsc.maxOf { it.scoreTiu },
                avgTiu = completedFullLiveAsc.map { it.scoreTiu }.average(),
                bestTkp = completedFullLiveAsc.maxOf { it.scoreTkp },
                avgTkp = completedFullLiveAsc.map { it.scoreTkp }.average(),
                bestTotal = completedFullLiveAsc.maxOf { it.total },
                avgTotal = completedFullLiveAsc.map { it.total }.average(),
                sumTotal = completedFullLiveAsc.sumOf { it.total.toLong() },
            )
        }

        return buildOverview(
            categoryRows = catInputs,
            subCategoryRows = subInputs,
            sessionAgg = sessionAgg,
            latestCompletedAttempt = completedFullLiveAsc.lastOrNull(),
            latestCompletedLiveTest = completedFullLiveAsc.lastOrNull(),
            completedLiveTestsAsc = completedFullLiveAsc,
            completedHistory = completed,
            config = config,
        )
    }

    private fun toBinaryStats(row: CategoryAggregateInput?): BinaryCategoryStats {
        if (row == null || row.totalCount <= 0) return BinaryCategoryStats()
        val accuracy = (row.correctCount.toDouble() * 100.0) / row.totalCount.toDouble()
        return BinaryCategoryStats(
            total = row.totalCount,
            correct = row.correctCount,
            wrong = row.wrongCount,
            empty = row.emptyCount,
            accuracyPercent = accuracy,
            avgTimeSeconds = avgTimeSeconds(row.totalTimeSpentMs, row.timedCount, row.answeredCount),
        )
    }

    private fun toTkpStats(row: CategoryAggregateInput?): TkpCategoryStats {
        if (row == null || row.totalCount <= 0) return TkpCategoryStats()
        val avgScore = row.totalScoreEarned.toDouble() / row.totalCount.toDouble()
        return TkpCategoryStats(
            total = row.totalCount,
            score5Count = row.tkpScore5Count,
            score3To4Count = row.tkpScore3To4Count,
            score1To2Count = row.tkpScore1To2Count,
            emptyCount = row.emptyCount,
            averageScore = avgScore,
            avgTimeSeconds = avgTimeSeconds(row.totalTimeSpentMs, row.timedCount, row.answeredCount),
        )
    }

    private fun avgTimeSeconds(totalTimeMs: Long, timedCount: Int, answeredCount: Int): Double {
        if (totalTimeMs <= 0L) return 0.0
        val denom = when {
            timedCount > 0 -> timedCount
            answeredCount > 0 -> answeredCount
            else -> return 0.0
        }
        return (totalTimeMs.toDouble() / 1_000.0) / denom.toDouble()
    }
}
