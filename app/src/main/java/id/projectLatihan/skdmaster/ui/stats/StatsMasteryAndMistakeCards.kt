package id.projectLatihan.skdmaster.ui.stats

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import id.projectLatihan.skdmaster.domain.model.MistakeCause
import id.projectLatihan.skdmaster.domain.scoring.MasteryMap

@Composable
internal fun MasteryMapCard(
    masteryMap: MasteryMap,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!masteryMap.hasDiagnosticData) {
                Text(
                    text = stringResource(R.string.stats_mastery_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_diagnostik),
                        contentDescription = stringResource(R.string.cd_img_diagnostik),
                        modifier = Modifier.size(80.dp),
                    )
                    Text(
                        text = stringResource(R.string.stats_mastery_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_peta_penguasaan),
                        contentDescription = stringResource(R.string.cd_img_peta_penguasaan),
                        modifier = Modifier.size(64.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_mastery_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_mastery_subtitle_fmt,
                                masteryMap.totalFirstSeen,
                                masteryMap.totalGuessedExcluded,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val sorted = masteryMap.bySubCategory.values.sortedWith(
                    compareBy({ it.masteryRatio }, { it.category.ordinal }, { it.subCategory.displayTitle }),
                )
                sorted.forEach { m ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(
                                R.string.stats_mastery_row_fmt,
                                m.category.name,
                                m.subCategory.displayTitle,
                                m.masteryPercent,
                                m.masteredCount,
                                m.firstSeenCount,
                                m.guessedCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                        LinearProgressIndicator(
                            progress = { m.masteryRatio.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MistakeCauseBreakdownCard(
    countsByCause: Map<MistakeCause?, Int>,
    modifier: Modifier = Modifier,
) {
    val total = countsByCause.values.sum()
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_mistake_causes_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (total == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_buku_kesalahan_kosong),
                        contentDescription = stringResource(R.string.cd_img_buku_kesalahan_kosong),
                        modifier = Modifier.size(64.dp),
                    )
                    Text(
                        text = stringResource(R.string.stats_mistake_causes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                MistakeCause.entries.forEach { cause ->
                    val count = countsByCause[cause] ?: 0
                    Text(
                        text = stringResource(R.string.stats_mistake_cause_row_fmt, cause.labelId, count),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                val untagged = countsByCause[null] ?: 0
                if (untagged > 0) {
                    Text(
                        text = stringResource(
                            R.string.stats_mistake_cause_row_fmt,
                            stringResource(R.string.stats_mistake_cause_untagged),
                            untagged,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
