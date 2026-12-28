package id.projectLatihan.skdmaster.ui.stats

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.AttemptRecord
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.scoring.ReadinessCalculator
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val HistoryDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onOpenResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = state.overview
    val semantic = LocalSemanticColors.current

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text(text = stringResource(R.string.stats_header)) })

        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            return@Column
        }

        if (!overview.hasAnyData) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_statistik_kosong),
                            contentDescription = null,
                            modifier = Modifier.size(132.dp),
                        )
                        Text(
                            text = stringResource(R.string.stats_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.stats_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Overall & Per-Category Question Performance
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_questions_summary_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_overall_worked_time_fmt,
                                overview.totalQuestionsAttempted,
                                overview.overallAvgTimeSeconds,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        HorizontalDivider()
                        Text(
                            text = stringResource(
                                R.string.stats_binary_row_fmt,
                                "TWK",
                                overview.twk.total,
                                overview.twk.correct,
                                overview.twk.wrong,
                                overview.twk.empty,
                                overview.twk.accuracyPercent,
                                overview.twk.avgTimeSeconds,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_binary_row_fmt,
                                "TIU",
                                overview.tiu.total,
                                overview.tiu.correct,
                                overview.tiu.wrong,
                                overview.tiu.empty,
                                overview.tiu.accuracyPercent,
                                overview.tiu.avgTimeSeconds,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        HorizontalDivider()
                        Text(
                            text = stringResource(
                                R.string.stats_tkp_header_fmt,
                                overview.tkp.total,
                                overview.tkp.averageScore,
                                overview.tkp.avgTimeSeconds,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.result_tkp_dist_fmt,
                                overview.tkp.score5Count,
                                overview.tkp.score3To4Count,
                                overview.tkp.score1To2Count,
                                overview.tkp.emptyCount,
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

            // 2. Completed Session Scores Summary
            if (overview.sessionScores.completedCount > 0) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.stats_session_scores_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            ScoreSummaryTable(scores = overview.sessionScores)
                        }
                    }
                }
            }

            // 3. Top 3 Weakest Subcategories
            if (overview.weakestSubCategories.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = semantic.warningContainer),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.stats_weakest_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            overview.weakestSubCategories.forEachIndexed { idx, sub ->
                                Text(
                                    text = stringResource(
                                        R.string.stats_weakest_row_fmt,
                                        idx + 1,
                                        sub.category.name,
                                        sub.subCategory.displayTitle,
                                        sub.scoreRatioPercent,
                                        sub.totalCount,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Live Test Trend Chart (Canvas)
            item {
                val readiness = ReadinessCalculator.evaluateReadiness(overview.liveTestTrend)
                ReadinessTargetCard(
                    readiness = readiness,
                    latest = overview.liveTestTrend.lastOrNull(),
                    activeProfile = state.activeProfile,
                    activeThresholdRule = state.activeThresholdRule,
                )
            }

            item {
                MasteryMapCard(masteryMap = state.masteryMap)
            }

            item {
                MistakeCauseBreakdownCard(countsByCause = state.mistakeCauseCounts)
            }

            item {
                val slowReport = ReadinessCalculator.buildSlowReport(overview.subCategories)
                SlowTempoReportCard(report = slowReport)
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_trend_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (overview.liveTestTrend.isEmpty()) {
                            Text(
                                text = stringResource(R.string.stats_trend_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LiveTestTrendChart(points = overview.liveTestTrend)
                        }
                    }
                }
            }

            // 5. Subcategory Breakdown with Category Filter
            if (overview.subCategories.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.stats_subcategories_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = state.selectedCategoryFilter == null,
                                onClick = { viewModel.selectCategoryFilter(null) },
                                label = { Text(stringResource(R.string.source_all)) },
                            )
                            TestCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = state.selectedCategoryFilter == cat,
                                    onClick = { viewModel.selectCategoryFilter(cat) },
                                    label = { Text(cat.name) },
                                )
                            }
                        }
                    }
                }

                items(state.filteredSubCategories, key = { it.subCategory.name }) { sub ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${sub.category.name} • ${sub.subCategory.displayTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.stats_sub_detail_fmt,
                                    sub.totalCount,
                                    sub.scoreRatioPercent,
                                    sub.scoreEarned,
                                    sub.maxPossibleScore,
                                    sub.avgTimeSeconds,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 6. Completed History List (clickable -> ResultScreen)
            if (overview.completedHistory.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.stats_history_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                items(overview.completedHistory, key = { it.id }) { attempt ->
                    HistoryAttemptCard(
                        attempt = attempt,
                        onClick = { onOpenResult(attempt.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryAttemptCard(
    attempt: AttemptRecord,
    onClick: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val ts = attempt.finishedAt ?: attempt.startedAt
    val dateLabel = Instant.ofEpochMilli(ts)
        .atZone(ZoneId.systemDefault())
        .format(HistoryDateFormatter)

    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = attempt.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.stats_history_score_fmt, attempt.total),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(
                    R.string.stats_history_breakdown_fmt,
                    attempt.scoreTwk,
                    attempt.scoreTiu,
                    attempt.scoreTkp,
                    dateLabel,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (attempt.mode == AttemptMode.LIVE_TEST) {
                val (label, color) = when {
                    attempt.profile == ThresholdProfile.OLAHRAGAWAN_BERPRESTASI ->
                        stringResource(R.string.skd_threshold_none) to MaterialTheme.colorScheme.onSurfaceVariant
                    !attempt.isFullSkd ->
                        stringResource(R.string.result_status_partial) to MaterialTheme.colorScheme.onSurfaceVariant
                    attempt.passed ->
                        stringResource(R.string.result_status_passed) to semantic.success
                    else ->
                        stringResource(R.string.result_status_failed) to MaterialTheme.colorScheme.error
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                )
            }
        }
    }
}
