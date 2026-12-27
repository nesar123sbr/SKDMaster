package id.projectLatihan.skdmaster.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.LiveTestTrendPoint
import id.projectLatihan.skdmaster.domain.model.SessionScoreSummary
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@Composable
internal fun LiveTestTrendChart(
    points: List<LiveTestTrendPoint>,
    modifier: Modifier = Modifier,
    maxScore: Int = 550,
) {
    if (points.isEmpty()) return
    val semantic = LocalSemanticColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val thresholdColor = semantic.warning
    val passColor = semantic.success
    val failColor = MaterialTheme.colorScheme.error
    val thresholdValue = points.last().thresholdTotalLine?.coerceIn(0, maxScore)
    val accessibilityDesc = stringResource(
        R.string.stats_trend_cd_fmt,
        points.size,
        points.last().total,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .semantics { contentDescription = accessibilityDesc },
        ) {
            val leftPad = 12f
            val rightPad = 12f
            val topPad = 12f
            val bottomPad = 12f
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun yFor(score: Int): Float {
                val ratio = (score.toFloat() / maxScore.toFloat()).coerceIn(0f, 1f)
                return topPad + chartH * (1f - ratio)
            }

            // Horizontal reference grid lines (0, 275, 550)
            listOf(0, maxScore / 2, maxScore).forEach { level ->
                val y = yFor(level)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + chartW, y),
                    strokeWidth = 1.5f,
                )
            }

            // Dashed threshold reference line (only when profile defines a fixed threshold)
            if (thresholdValue != null) {
                val thresholdY = yFor(thresholdValue)
                drawLine(
                    color = thresholdColor,
                    start = Offset(leftPad, thresholdY),
                    end = Offset(leftPad + chartW, thresholdY),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                )
            }

            // Plot points and connecting polyline
            val offsets = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) {
                    leftPad + chartW / 2f
                } else {
                    leftPad + (chartW * idx.toFloat() / (points.size - 1).toFloat())
                }
                Offset(x, yFor(pt.total))
            }

            if (offsets.size >= 2) {
                val linePath = Path().apply {
                    moveTo(offsets.first().x, offsets.first().y)
                    for (i in 1 until offsets.size) {
                        lineTo(offsets[i].x, offsets[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = primaryColor,
                    style = Stroke(width = 4.5f),
                )
            }

            offsets.forEachIndexed { idx, pos ->
                val pt = points[idx]
                drawCircle(
                    color = if (pt.passed) passColor else failColor,
                    radius = 9f,
                    center = pos,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (thresholdValue != null) {
                    stringResource(R.string.stats_trend_threshold_legend_fmt, thresholdValue)
                } else {
                    stringResource(R.string.stats_trend_no_threshold_legend)
                },
                style = MaterialTheme.typography.labelMedium,
                color = semantic.warning,
            )
            Text(
                text = stringResource(R.string.stats_trend_latest_fmt, points.last().total, maxScore),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun ScoreSummaryTable(
    scores: SessionScoreSummary,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.stats_col_metric),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1.2f),
            )
            Text(
                text = stringResource(R.string.stats_col_best),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.stats_col_avg),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.stats_col_last),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider()
        ScoreSummaryRow("TWK", scores.bestTwk, scores.avgTwk, scores.lastTwk)
        ScoreSummaryRow("TIU", scores.bestTiu, scores.avgTiu, scores.lastTiu)
        ScoreSummaryRow("TKP", scores.bestTkp, scores.avgTkp, scores.lastTkp)
        HorizontalDivider()
        ScoreSummaryRow(
            label = stringResource(R.string.stats_row_total),
            best = scores.bestTotal,
            avg = scores.avgTotal,
            last = scores.lastTotal,
            bold = true,
        )
        Text(
            text = stringResource(
                R.string.stats_all_points_fmt,
                scores.totalPointsAllSessions,
                scores.completedCount,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (scores.nonFullCompletedCount > 0) {
            Text(
                text = stringResource(R.string.stats_non_full_sessions_fmt, scores.nonFullCompletedCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScoreSummaryRow(
    label: String,
    best: Int,
    avg: Double,
    last: Int,
    bold: Boolean = false,
) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = weight,
            modifier = Modifier.weight(1.2f),
        )
        Text(
            text = "$best",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = weight,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "%.1f".format(avg),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = weight,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$last",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = weight,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
