package id.projectLatihan.skdmaster.ui.stats

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.LiveTestTrendPoint
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.scoring.ReadinessStatus
import id.projectLatihan.skdmaster.domain.scoring.SkdTargets
import id.projectLatihan.skdmaster.domain.scoring.SlowSubCategoryReport
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun ReadinessTargetCard(
    readiness: ReadinessStatus,
    latest: LiveTestTrendPoint?,
    activeProfile: ThresholdProfile = ThresholdProfile.UMUM,
    activeThresholdRule: ThresholdRule? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val containerColor = if (readiness.isReady) {
        semantic.successContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(
                        if (readiness.isReady) R.drawable.img_kesiapan_siap else R.drawable.img_kesiapan_belum,
                    ),
                    contentDescription = stringResource(
                        if (readiness.isReady) R.string.cd_img_kesiapan_siap else R.string.cd_img_kesiapan_belum,
                    ),
                    modifier = Modifier.size(76.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (readiness.isReady) {
                            stringResource(R.string.stats_readiness_title_ready)
                        } else {
                            stringResource(R.string.stats_readiness_title_not_ready)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_target_desc_fmt,
                            SkdTargets.TARGET_TOTAL,
                            SkdTargets.TARGET_TWK,
                            SkdTargets.TARGET_TIU,
                            SkdTargets.TARGET_TKP,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Text(
                text = readiness.summaryMessage,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (latest != null) {
                HorizontalDivider()
                Text(
                    text = stringResource(
                        R.string.stats_target_gap_fmt,
                        latest.scoreTwk,
                        readiness.latestTwkGapToTarget ?: 0,
                        latest.scoreTiu,
                        readiness.latestTiuGapToTarget ?: 0,
                        latest.scoreTkp,
                        readiness.latestTkpGapToTarget ?: 0,
                        latest.total,
                        readiness.latestTotalGapToTarget ?: 0,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
                if (activeThresholdRule != null) {
                    Text(
                        text = stringResource(R.string.stats_threshold_vs_target_title, activeProfile.displayTitle),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_threshold_component_row_fmt,
                            "TWK",
                            latest.scoreTwk,
                            activeThresholdRule.minTwk?.let { "≥ $it" } ?: "—",
                            SkdTargets.TARGET_TWK,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_threshold_component_row_fmt,
                            "TIU",
                            latest.scoreTiu,
                            activeThresholdRule.minTiu?.let { "≥ $it" } ?: "—",
                            SkdTargets.TARGET_TIU,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_threshold_component_row_fmt,
                            "TKP",
                            latest.scoreTkp,
                            activeThresholdRule.minTkp?.let { "≥ $it" } ?: "—",
                            SkdTargets.TARGET_TKP,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (activeThresholdRule.minTotal != null) {
                        Text(
                            text = stringResource(
                                R.string.stats_threshold_component_row_fmt,
                                "Total",
                                latest.total,
                                "≥ ${activeThresholdRule.minTotal}",
                                SkdTargets.TARGET_TOTAL,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SlowTempoReportCard(
    report: SlowSubCategoryReport,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_slow_tempo_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (report.items.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_slow_tempo_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                report.items.take(5).forEach { sub ->
                    Text(
                        text = stringResource(
                            R.string.stats_slow_tempo_row_fmt,
                            sub.category.name,
                            sub.subCategory.displayTitle,
                            sub.avgTimeSeconds,
                            sub.totalCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
