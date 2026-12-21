package id.projectLatihan.skdmaster.ui.livetest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.ui.home.FoundationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTestScreen(
    modifier: Modifier = Modifier,
    viewModel: FoundationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val config = state.config

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text(text = stringResource(R.string.nav_livetest)) })
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.livetest_header),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.livetest_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.skd_summary_counts,
                                config.totalQuestions,
                                config.defaultDurationMinutes,
                                config.maxTotalScore,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.livetest_duration_normal, config.defaultDurationMinutes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(
                                R.string.livetest_duration_special,
                                config.visualImpairmentDurationMinutes,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.livetest_passing_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(ThresholdProfile.entries) { profile ->
                val rule = config.thresholdFor(profile)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.skd_threshold_label, profile.displayTitle),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val desc = if (rule.minTotal != null) {
                            stringResource(
                                R.string.skd_threshold_total_fmt,
                                rule.minTotal,
                                rule.minTiu ?: 0,
                            )
                        } else {
                            stringResource(
                                R.string.skd_threshold_umum_fmt,
                                rule.minTwk ?: 0,
                                rule.minTiu ?: 0,
                                rule.minTkp ?: 0,
                            )
                        }
                        Text(text = desc, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.skd_quota_disclaimer_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = config.simulationQuotaDisclaimer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}
