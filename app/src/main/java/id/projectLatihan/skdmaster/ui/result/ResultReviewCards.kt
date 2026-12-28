package id.projectLatihan.skdmaster.ui.result

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.scoring.AnswerOrderHalfStats
import id.projectLatihan.skdmaster.domain.scoring.AttemptScoreSummary
import id.projectLatihan.skdmaster.ui.components.FiguralPromptView
import id.projectLatihan.skdmaster.ui.components.FigureFromJsonTile
import id.projectLatihan.skdmaster.ui.components.VerificationBadgeRow
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun ResultSummaryCard(
    attempt: AttemptRecord,
    summary: AttemptScoreSummary,
    thresholdRule: ThresholdRule?,
    totalDurationMs: Long,
) {
    val semantic = LocalSemanticColors.current
    val cardBg = when {
        attempt.mode != AttemptMode.LIVE_TEST -> MaterialTheme.colorScheme.primaryContainer
        !summary.thresholdEvaluated -> MaterialTheme.colorScheme.secondaryContainer
        summary.passed -> semantic.successContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val resultIllustration = when {
        attempt.mode == AttemptMode.LIVE_TEST && summary.thresholdEvaluated && summary.passed -> R.drawable.img_hasil_lulus
        attempt.mode == AttemptMode.LIVE_TEST && summary.thresholdEvaluated -> R.drawable.img_hasil_belum
        else -> R.drawable.img_hasil_latihan
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Image(
                painter = painterResource(resultIllustration),
                contentDescription = null,
                modifier = Modifier
                    .size(120.dp)
                    .align(Alignment.CenterHorizontally),
            )
            Text(text = attempt.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.result_total_score_fmt, summary.totalScore),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (attempt.mode == AttemptMode.LIVE_TEST) {
                val statusText = when {
                    thresholdRule != null && !thresholdRule.hasFixedThresholds -> stringResource(R.string.result_status_no_fixed_threshold)
                    !summary.thresholdEvaluated -> stringResource(R.string.result_status_partial)
                    summary.passed -> stringResource(R.string.result_status_passed)
                    else -> stringResource(R.string.result_status_failed)
                }
                Text(text = statusText, style = MaterialTheme.typography.titleMedium)
                if (summary.thresholdEvaluated && summary.passed) {
                    Text(
                        text = stringResource(R.string.livetest_passing_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (summary.thresholdEvaluated && thresholdRule != null) {
                    val targetText = if (thresholdRule.minTotal != null) {
                        stringResource(R.string.skd_threshold_total_fmt, thresholdRule.minTotal, thresholdRule.minTiu ?: 0)
                    } else {
                        stringResource(
                            R.string.skd_threshold_umum_fmt,
                            thresholdRule.minTwk ?: 0,
                            thresholdRule.minTiu ?: 0,
                            thresholdRule.minTkp ?: 0,
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.skd_threshold_label, attempt.profile.displayTitle)}: $targetText",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            val totalSec = (totalDurationMs / 1_000L).coerceAtLeast(0L)
            Text(
                text = stringResource(R.string.result_duration_fmt, totalSec / 60, totalSec % 60),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun ResultCategoryScoresCard(summary: AttemptScoreSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = stringResource(R.string.result_category_scores), style = MaterialTheme.typography.titleMedium)
            if (summary.twkCorrect + summary.twkWrong + summary.twkEmpty > 0) {
                Text(
                    text = stringResource(
                        R.string.result_twk_summary_fmt,
                        summary.scoreTwk, summary.twkCorrect, summary.twkWrong, summary.twkEmpty,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (summary.tiuCorrect + summary.tiuWrong + summary.tiuEmpty > 0) {
                Text(
                    text = stringResource(
                        R.string.result_tiu_summary_fmt,
                        summary.scoreTiu, summary.tiuCorrect, summary.tiuWrong, summary.tiuEmpty,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (summary.tkpBreakdown.totalQuestions > 0) {
                Text(
                    text = stringResource(
                        R.string.result_tkp_summary_fmt,
                        summary.scoreTkp, summary.tkpBreakdown.averageScore,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        R.string.result_tkp_dist_fmt,
                        summary.tkpBreakdown.score5Count,
                        summary.tkpBreakdown.score3To4Count,
                        summary.tkpBreakdown.score1To2Count,
                        summary.tkpBreakdown.emptyCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.result_tkp_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ResultSubCategoryBreakdownCard(summary: AttemptScoreSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = stringResource(R.string.result_subcategories_title), style = MaterialTheme.typography.titleMedium)
            summary.subCategoryStats.forEach { stat ->
                Text(
                    text = stringResource(
                        R.string.result_subcategory_row_fmt,
                        stat.subCategory.displayTitle,
                        stat.correctOrBestCount,
                        stat.totalQuestions,
                        stat.scoreEarned,
                        stat.maxPossibleScore,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
internal fun ResultOrderComparisonCard(
    firstHalf: AnswerOrderHalfStats,
    secondHalf: AnswerOrderHalfStats,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = stringResource(R.string.result_order_compare_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(
                    R.string.result_order_half_fmt,
                    stringResource(R.string.result_order_half_first),
                    firstHalf.count, firstHalf.scoreRatioPercent, firstHalf.avgTimeSeconds,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(
                    R.string.result_order_half_fmt,
                    stringResource(R.string.result_order_half_second),
                    secondHalf.count, secondHalf.scoreRatioPercent, secondHalf.avgTimeSeconds,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun ResultReviewItemCard(
    item: AttemptItemRecord,
    isBookmarked: Boolean,
    isReportedStatic: Boolean,
    isReportedVariation: Boolean,
    onToggleBookmark: () -> Unit,
    onReportWrong: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val resolved = item.resolved
    val selectedIdx = resolved.options.indexOfFirst { it.id == item.selectedOptionId }
    val selectedOpt = selectedIdx.takeIf { it >= 0 }?.let { resolved.options[it] }
    val bestIdx = resolved.options.indices.maxByOrNull { resolved.options[it].score } ?: -1
    val bestOpt = bestIdx.takeIf { it >= 0 }?.let { resolved.options[it] }
    val earned = resolved.scoreForOption(item.selectedOptionId)
    val isReported = isReportedStatic || isReportedVariation
    val isFiguralOptions = resolved.options.any { it.figureJson != null }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "#${item.position + 1} • ${resolved.category.name} • ${resolved.displaySubCategoryTitle} (+$earned)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            VerificationBadgeRow(
                reviewed = resolved.reviewed,
                verificationLevel = resolved.verificationLevel,
                sourceNote = resolved.sourceNote,
                sourceRef = resolved.sourceRef,
            )
            Text(text = resolved.stem, style = MaterialTheme.typography.bodyLarge)
            resolved.figurePromptJson?.let { FiguralPromptView(promptJson = it) }
            if (isFiguralOptions) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val userLetter = selectedIdx.takeIf { it >= 0 }?.let { ('A' + it).toString() }
                        Text(
                            text = if (userLetter != null) {
                                "${stringResource(R.string.result_your_figural_label)} ($userLetter)"
                            } else {
                                stringResource(R.string.result_not_answered)
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                        selectedOpt?.figureJson?.let { fig ->
                            FigureFromJsonTile(figureJson = fig, size = 64.dp, accessibilityDescription = selectedOpt.text)
                        }
                    }
                    bestOpt?.figureJson?.let { fig ->
                        val bestLetter = ('A' + bestIdx).toString()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${stringResource(R.string.result_best_figural_label)} ($bestLetter)",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.success,
                            )
                            FigureFromJsonTile(figureJson = fig, size = 64.dp, accessibilityDescription = bestOpt.text)
                        }
                    }
                }
            } else {
                val userAnswerText = selectedOpt?.text ?: stringResource(R.string.result_not_answered)
                Text(text = stringResource(R.string.result_your_answer_fmt, userAnswerText), style = MaterialTheme.typography.bodyMedium)
                if (bestOpt != null) {
                    Text(
                        text = stringResource(R.string.result_best_answer_fmt, bestOpt.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.success,
                    )
                }
            }
            if (resolved.category == TestCategory.TKP) {
                resolved.options.forEachIndexed { idx, opt ->
                    val letter = ('A' + idx).toString()
                    Text(
                        text = "$letter. ${opt.text} (${stringResource(R.string.session_option_score_fmt, opt.score)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(text = resolved.explanation, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                    )
                    Text(
                        text = if (isBookmarked) stringResource(R.string.result_bookmarked) else stringResource(R.string.result_bookmark_button),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                TextButton(onClick = onReportWrong, enabled = !isReported) {
                    Text(
                        text = when {
                            isReportedVariation -> stringResource(R.string.result_reported_variation_done)
                            isReportedStatic -> stringResource(R.string.result_reported_done)
                            else -> stringResource(R.string.result_report_wrong)
                        },
                    )
                }
            }
        }
    }
}
