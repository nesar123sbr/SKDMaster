package id.projectLatihan.skdmaster.domain.scoring

import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.LiveTestTrendPoint
import id.projectLatihan.skdmaster.domain.model.SubCategoryPerformance

data class AnswerOrderHalfStats(
    val count: Int,
    val scoreRatioPercent: Double,
    val avgTimeSeconds: Double,
)

data class AnswerOrderComparison(
    val firstHalf: AnswerOrderHalfStats,
    val secondHalf: AnswerOrderHalfStats,
)

data class ReadinessStatus(
    val fullTryOutCount: Int,
    val lastThreeMeetTarget: Boolean,
    val isReady: Boolean,
    val latestTwkGapToTarget: Int?,
    val latestTiuGapToTarget: Int?,
    val latestTkpGapToTarget: Int?,
    val latestTotalGapToTarget: Int?,
    val summaryMessage: String,
)

data class SlowSubCategoryReport(
    val items: List<SubCategoryPerformance>,
    val targetSecondsPerQuestion: Double = TARGET_SECONDS_PER_QUESTION,
) {
    companion object {
        const val TARGET_SECONDS_PER_QUESTION = 54.0 // 100 menit / 110 soal ≈ 54,5 dtk
    }
}

/**
 * Honest readiness & tempo analyzer (TUGAS V4 Sections 3 & 11):
 * - "Siap" is TRUE ONLY when >= 3 full 110-question Try Outs exist AND the LAST 3 ALL hit:
 *   total >= 440, TWK >= 110, TIU >= 135, TKP >= 195.
 * - NEVER emits "jaminan lulus" or pass probability percentages.
 */
object ReadinessCalculator {

    fun meetsTarget(point: LiveTestTrendPoint): Boolean =
        point.total >= SkdTargets.TARGET_TOTAL &&
            point.scoreTwk >= SkdTargets.TARGET_TWK &&
            point.scoreTiu >= SkdTargets.TARGET_TIU &&
            point.scoreTkp >= SkdTargets.TARGET_TKP

    fun evaluateReadiness(fullLiveTestTrendAsc: List<LiveTestTrendPoint>): ReadinessStatus {
        val count = fullLiveTestTrendAsc.size
        val latest = fullLiveTestTrendAsc.lastOrNull()
        val lastThree = if (count >= 3) fullLiveTestTrendAsc.takeLast(3) else emptyList()
        val lastThreeOk = lastThree.size == 3 && lastThree.all(::meetsTarget)

        val message = when {
            count == 0 -> "Belum ada Try Out penuh 110 soal. Lolos ambang belum tentu lulus."
            count < 3 -> "Baru $count dari 3 Try Out penuh yang dibutuhkan untuk indikator Siap. Lolos ambang belum tentu lulus."
            lastThreeOk -> "Siap: 3 Try Out penuh terakhir mencapai target 440 (TWK≥110, TIU≥135, TKP≥195). Tetap jaga ritme; lolos ambang belum tentu lulus."
            else -> "Belum Siap: 3 Try Out penuh terakhir belum semuanya mencapai target 440 (TWK≥110, TIU≥135, TKP≥195). Lolos ambang belum tentu lulus."
        }
        return ReadinessStatus(
            fullTryOutCount = count,
            lastThreeMeetTarget = lastThreeOk,
            isReady = lastThreeOk,
            latestTwkGapToTarget = latest?.let { (SkdTargets.TARGET_TWK - it.scoreTwk).coerceAtLeast(0) },
            latestTiuGapToTarget = latest?.let { (SkdTargets.TARGET_TIU - it.scoreTiu).coerceAtLeast(0) },
            latestTkpGapToTarget = latest?.let { (SkdTargets.TARGET_TKP - it.scoreTkp).coerceAtLeast(0) },
            latestTotalGapToTarget = latest?.let { (SkdTargets.TARGET_TOTAL - it.total).coerceAtLeast(0) },
            summaryMessage = message,
        )
    }

    fun buildSlowReport(subCategories: List<SubCategoryPerformance>): SlowSubCategoryReport {
        val slow = subCategories
            .filter { it.totalCount > 0 && it.avgTimeSeconds > SlowSubCategoryReport.TARGET_SECONDS_PER_QUESTION }
            .sortedByDescending { it.avgTimeSeconds }
        return SlowSubCategoryReport(items = slow)
    }

    fun compareAnswerOrder(items: List<AttemptItemRecord>): AnswerOrderComparison? {
        val ordered = items
            .filter { it.selectedOptionId != null && it.answerOrderIndex >= 0 }
            .sortedBy { it.answerOrderIndex }
        if (ordered.size < 4) return null
        val mid = ordered.size / 2
        val first = ordered.subList(0, mid)
        val second = ordered.subList(mid, ordered.size)
        return AnswerOrderComparison(
            firstHalf = summarizeHalf(first),
            secondHalf = summarizeHalf(second),
        )
    }

    private fun summarizeHalf(slice: List<AttemptItemRecord>): AnswerOrderHalfStats {
        val earned = slice.sumOf { it.resolved.scoreForOption(it.selectedOptionId) }
        val max = slice.sumOf { it.resolved.maxOptionScore }.coerceAtLeast(1)
        val avgSec = slice.map { it.timeSpentMs / 1_000.0 }.average()
        return AnswerOrderHalfStats(
            count = slice.size,
            scoreRatioPercent = (earned.toDouble() * 100.0) / max.toDouble(),
            avgTimeSeconds = avgSec,
        )
    }
}
